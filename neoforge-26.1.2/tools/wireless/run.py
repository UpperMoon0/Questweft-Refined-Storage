"""Use Questweft's Gradle-generated dev commands, isolated from their project and saves."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile

base = Path(sys.argv[1]).resolve(strict=True)
core = Path(sys.argv[2]).resolve(strict=True)
pack = [Path(name).resolve(strict=True) for name in sys.argv[3:]]
here = Path(__file__).resolve().parent
root = Path(tempfile.mkdtemp())
print(root, flush=True)
classes = root / 'fixture'
with zipfile.ZipFile(core) as archive:
    archive.extractall(classes)
children = {}


def command(client):
    path = base / ('runClient.json' if client else 'runGameTestServer.json')
    args = json.loads(path.read_text())
    option = next(arg for arg in args if arg.startswith('-Dfml.modFolders=questweft%%'))
    dirs = [d.split('%%', 1)[1] for d in option.split(':')]
    args[args.index(option)] = '-Dfml.modFolders=questweft%%' + str(classes)
    cp = args.index('-cp') + 1
    args[cp] = ':'.join([str(classes)] + [d for d in args[cp].split(':') if d not in dirs])
    vm = next(a.replace('RunProgramArgs.txt', 'RunVmArgs.txt') for a in args if 'RunProgramArgs.txt' in a)
    if vm not in args:
        args.insert(1, vm)
    args[1:1] = ['-Dquestweft.radio=' + str(root), '-XX:ActiveProcessorCount=1',
                 '-XX:TieredStopAtLevel=1', '-Xmx2g']
    return args


server, client = command(False), command(True)
classpath = ':'.join([client[client.index('-cp') + 1]] + list(map(str, pack)))
library = next(path for path in classpath.split(':') if Path(path).name.startswith('ftb-library-neoforge-'))
with zipfile.ZipFile(library) as archive:
    classpath += ':' + archive.extract('META-INF/jarjar/json5-java-3.0.0.jar', root)
subprocess.run([str(Path(client[0]).with_name('javac')), '-J-XX:ActiveProcessorCount=1',
                '-J-XX:TieredStopAtLevel=1', '-proc:none', '-cp', classpath, '-d', str(classes),
                *map(str, here.glob('*.java'))], check=True)
if os.environ.get('COMPILE_ONLY'):
    sys.exit(0)


def start(name, args):
    cwd = root / name
    (cwd / 'mods').mkdir(parents=True)
    for mod in pack:
        shutil.copy2(mod, cwd / 'mods')
    if name == 'WeftA':
        (cwd / 'config').mkdir()
        (cwd / 'config/fml.toml').write_text('earlyWindowControl = false\n')
        (cwd / 'options.txt').write_text('onboardAccessibility:false\nrenderDistance:3\nsimulationDistance:5\nmaxFps:15\nguiScale:2\n')
        args += ['--username', name, '--width', '800', '--height', '480',
                 '--quickPlayMultiplayer', '127.0.0.1:25687']
    with (root / (name + '.log')).open('w') as log:
        children[name] = subprocess.Popen(args, cwd=cwd, stdout=log, stderr=subprocess.STDOUT,
                                         env=dict(os.environ, LP_NUM_THREADS='1', ALSOFT_DRIVERS='null'))


def wait(marker):
    deadline = time.monotonic() + 800
    while time.monotonic() < deadline:
        if marker in (root / 'server.log').read_text(errors='replace'):
            return
        if any(process.poll() is not None for process in children.values()):
            raise RuntimeError('Exited before ' + marker)
        time.sleep(1)
    raise TimeoutError(marker)


try:
    start('server', server)
    wait('RADIO_READY')
    start('WeftA', client)
    wait('RADIO_PASS')
    if children['server'].wait(timeout=120):
        raise RuntimeError('GameTest failed')
    for name in ('rs',):
        print((root / name).read_text())
finally:
    for process in children.values():
        if process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
