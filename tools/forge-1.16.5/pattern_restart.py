"""Run the alternate-layout dedicated fixture twice with one disposable save."""
import argparse
from hashlib import sha256
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time

parser = argparse.ArgumentParser(description=__doc__)
for field in ('template', 'core_tools', 'core', 'adapter', 'work'):
    parser.add_argument(field, type=Path)
parser.add_argument('--java', default='java')
parser.add_argument('--port', type=int, default=25756)
args = parser.parse_args()
sys.path.insert(0, str(args.core_tools.resolve()))
from flat import seed_world, verify_world

root = args.work.resolve()
base = args.template.resolve()
if 'eula=true' not in (base / 'eula.txt').read_text().splitlines():
    raise SystemExit('An EULA-accepted dedicated template is required')
root.mkdir()
mods = root / 'mods'
mods.mkdir()
proof = root / 'proof'
proof.mkdir()
for name in ['eula.txt', 'minecraft_server.1.16.5.jar', 'forge-1.16.5-36.2.42.jar']:
    shutil.copy(base / name, root)
(root / 'libraries').symlink_to(base / 'libraries', target_is_directory=True)
for pattern in ('Refined-Storage.jar', 'ftb-*.jar', 'item-filters-*.jar', 'architectury-*.jar'):
    for resource in (base / 'mods').glob(pattern):
        shutil.copy(resource, mods)
for resource in (args.core, args.adapter):
    shutil.copy(resource, mods)
(proof / 'jars.sha256').write_text(''.join(
    sha256(path.read_bytes()).hexdigest() + '  ' + path.name + '\n'
    for path in sorted(mods.glob('*.jar'))))
(root / 'server.properties').write_text(f"""server-ip=127.0.0.1
server-port={args.port}
online-mode=false
view-distance=3
level-type=default
generate-structures=false
level-seed=1048576
spawn-protection=0
allow-nether=false
enable-rcon=false
enable-query=false
""")
seed_world(root / 'world')


def boot(index, marker, *flags):
    log = root / f'boot{index}.log'
    command = [args.java, '-XX:ActiveProcessorCount=2', '-XX:TieredStopAtLevel=1', '-Xmx1000m',
               '-Dhttp.proxyHost=127.0.0.1', '-Dhttp.proxyPort=1',
               '-Dhttps.proxyHost=127.0.0.1', '-Dhttps.proxyPort=1', *flags,
               '-jar', 'forge-1.16.5-36.2.42.jar', 'nogui']
    with log.open('w') as stream:
        server = subprocess.Popen(command, cwd=root, stdin=subprocess.PIPE,
                                  stdout=stream, stderr=subprocess.STDOUT)
        try:
            for _ in range(480):
                if server.poll() is not None:
                    break
                if marker in log.read_text():
                    server.communicate(b'save-all flush\nstop\n', timeout=60)
                    break
                time.sleep(1)
        finally:
            if server.poll() is None:
                server.terminate()
                server.wait(timeout=30)
    text = log.read_text()
    if server.returncode or not all(x in text for x in (marker, 'Saved the game', 'Stopping server')):
        raise RuntimeError(f'Server failed, see {log}')
    lines = [line for line in text.splitlines()
             if any(x in line for x in ('RS_', 'Saved the game', 'Stopping server',
                                       'Starting minecraft server version', 'Done ('))]
    excerpt = f'boot={index} pid={server.pid} exit=0 ' + verify_world(root / 'world') + '\n' + '\n'.join(lines)
    print(excerpt, flush=True)
    (proof / f'boot{index}.log.txt').write_text(excerpt + '\n')
    shutil.copy(root / 'world/ftbquests/00000000-0000-0010-0000-000000000003.snbt',
                proof / f'progress{index}.snbt')
    return text


checkpoint = boot(1, 'RS_CHECKPOINT')
task, key = re.search(r'RS_CHECKPOINT task=([0-9a-f-]+) key=(\S+) received=400 jobs=0', checkpoint).groups()
chapter = root / 'config/ftbquests/quests/chapters/0000000000B22600.snbt'
shutil.copy(chapter, proof)
boot(2, 'RS_RESTART_PASS', '-Dquestweft.resumePattern=true',
     '-Dquestweft.patternTask=' + task, '-Dquestweft.expectedPattern=' + key)
if chapter.read_bytes() != (proof / chapter.name).read_bytes():
    raise RuntimeError('Saved chapter changed after restart')
