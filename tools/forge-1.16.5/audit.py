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
