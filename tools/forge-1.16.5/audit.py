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
