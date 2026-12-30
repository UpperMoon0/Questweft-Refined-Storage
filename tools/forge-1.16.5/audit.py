"""Verify the storage fixture's imported tasks and persisted progress."""
from pathlib import Path
import re

repo = Path(__file__).resolve().parents[2]
proof = repo / 'docs/evidence/1.16.5'
chapter, = (repo / 'forge-1.16.5/examples/chapters').glob('*.snbt')
ledger, = proof.glob('*-*.snbt')
saved = (proof / chapter.name).read_text()
progress = ledger.read_text().split('task_progress: {')[1].split('}')[0]
completed = ledger.read_text().split('completed: {')[1].split('}')[0]
events = (proof / 'storage.log.txt').read_text()
if not __debug__:
    raise SystemExit('Run without -O')
assert 'Saved the game' in events and 'Stopping server' in events
assert 'tick=292 input=1300 output=1300' in events and 'tick=312 input=0 output=0' in events
tasks = chapter.read_text().split('tasks: [{')[1:]
assert len(tasks) in (2, 4)
for section in tasks:
    task = section.split('}]')[0]
    code = re.search(r'id: "([A-F0-9]{16})"', task)[1]
    metric = re.search(r'type: "([^"]+)"', task)[1]
    amount = re.search(r'count: (\d+)L', task)[1]
    assert f'EXAMPLE {code} {metric.split(":")[1]} progress={amount} other=0' in events
    assert re.search(rf'\b{code}: {amount}\b', progress) and f'{code}:' in completed
    stored = saved.split(f'id: "{code}"')[1].split('}]')[0]
    for field in ('type', 'output', 'scope', 'count'):
        assert re.search(rf'{field}: (.*)', task)[0] in stored
    print('PASS', code, metric, amount)

wireless = (proof / 'wireless/events.txt').read_text()
assert 'Connected to a modded server' in wireless and 'WeftA joined the game' in wireless
assert re.findall(r'WIRELESS refined_storage tick=\d+ player=7bbdb0b1-1967-335b-be5d-3c1a10fe3328 menu=(\w+) active=(\d+) other=(\d+)',wireless) == [
    ('PlayerContainer','0','0'), ('GridContainer','1','0'), ('GridContainer','1','0'), ('PlayerContainer','0','0')]
assert 'WIRELESS refined_storage PASS' in wireless and 'Saved the game' in wireless and 'Stopping server' in wireless
print('PASS live GridContainer and control network')

assert re.findall(r'RS_TARGETS tick=(\d+) buses=2 targets=(\d+)', events) == [
    ('100', '1'), ('160', '0'), ('210', '1')]
assert re.findall(r'RS_AMBIGUOUS tick=(\d+) item_stock=unavailable', events) == ['100', '210']
print('PASS shared barrel, removal and replacement')

assert 'RS_PATTERN_COMMAND empty=0 encoded=1' in events
assert 'RS_ALIAS slots=3 unique=2 capacity=2000 matched=1 mismatch=0 invalid=4' in events
assert re.findall(r'RS_REPLACE (.*)', events) == [
    'tick=379 disks=1 detached=unavailable', 'tick=415 disks=2 detached=unavailable']
assert len(set(re.findall(r'questweft_refined_storage:pattern/([a-f0-9-]{36})', events))) == 3
assert 'RS_MATCHED job=1 work=10 glass=1 wrong=0 lava=1' in events
print('PASS disk alias, drive replacement and pattern-specific attribution')

assert re.findall(r'RS_UPTIME tick=(\d+) progress=(\d+) rival=0', events) == [
    ('139', '40'), ('160', '0'), ('225', '40')]
print('PASS linked uptime reset, recovery and competing link rejection')

assert 'RS_PLACE cable=useOn' in events
assert re.findall(r'RS_DISKS tick=(\d+) connected=(\d+)', events) == [('120','2'), ('155','0'), ('175','2')]
assert 'RS_FLUID_RELOAD partial=400 jobs=0 restored=1' in events
assert 'RS_LATE_GLASS inserted=1 network=active' in events
assert 'RS_CRAFTER dispatched=1 detached=unavailable additionalJobs=0' in events
print('PASS player cable repair, partial return reload and replacement crafter')

samples = re.findall(r'RS_SUM tick=(\d+) filter=minecraft:(bread|water) left=(-?\d+) right=(-?\d+) sum=(\d+) targets=(\d+) rival=(\d+)', events)
assert len(samples) == 10
for tick, resource, left, right, total, targets, rival in samples:
    assert rival == '0'
    amount = 32 if resource == 'bread' else 500
    if tick == '390':
        assert (left, right, total, targets) == ("0", "32", "32", "1")
    else:
        assert int(left) == int(right) == amount
        assert int(total) == (amount * 2 if tick == '260' else 0)
        assert int(targets) == (2 if tick == '260' else 1)
assert [t for t, resource, *_ in samples if resource == 'bread'] == ['240', '260', '280', '300', '390', '500']
assert [t for t, resource, *_ in samples if resource == 'water'] == ['240', '260', '280', '300']
print('PASS opposite faces, separate storage, reversed links, fluid and topology controls')
chunks = re.findall(r'RS_CHUNK tick=(\d+) loaded=(\w+) progress=(\d+) rival=0', events)
assert [(tick, loaded) for tick, loaded, _ in chunks] == [('399','true'), ('560','false'), ('710','true')]
assert int(chunks[0][2]) >= 40 and int(chunks[1][2]) == 0 and int(chunks[2][2]) >= 40
print('PASS linked network chunk unload and fresh tile recovery')

assert re.findall(r'RS_CHEST (.*)', events) == [
    'tick=310 left=32 right=32 sum=0 targets=1', 'tick=320 left=32 right=32 sum=64 targets=2']
assert 'RS_BRIDGE ae=unavailable rs=unavailable' in events
print('PASS paired chest halves, separate large inventories and both bridge guards')
