#!/usr/bin/env python3
"""Cross-check the task guide against native FTB Quests labels on each target."""
import json
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
guide = (root / 'docs/tasks.md').read_text()
matrix = next(section for section in guide.split('\n\n') if section.startswith('| Tasks |'))
table = [line.split('|')[1:-1] for line in matrix.splitlines()]
reference = set(re.findall(r'^\| `([a-z0-9_]+)`', (root / 'README.md').read_text(), re.M))
targets = [column.strip().lower().replace(' ', '-') for column in table[0][1:]]
assert len(targets) == len(set(targets)), 'duplicate loader column'
assert all(len(row) == len(targets) + 1 for row in table), 'matrix column count'
assert set(targets) == {p.name for p in root.glob('*forge-*') if (p / 'src/main').is_dir()}
all_ids = set()
for column, target in enumerate(targets, start=1):
    expected = set()
    for row in table[2:-1]:
        assert row[column].strip() in ('Yes', 'No')
        if row[column].strip() == 'Yes':
            ids = re.findall(r'`([a-z0-9_]+)`', row[0])
            assert ids, (target, 'empty task row')
            for task_id in ids:
                assert task_id not in expected, (target, 'duplicate task', task_id)
                expected.add(task_id)
    assert len(expected) == int(table[-1][column]), target
    language, = (root / target / 'src/main/resources/assets').glob('*/lang/en_us.*')
    raw = language.read_text()
    keys = json.loads(raw) if language.suffix == '.json' else [line.partition('=')[0] for line in raw.splitlines()]
    actual = {key.split('.')[-1] for key in keys if key.startswith('ftbquests.task.') and key.count('.') == 3}
    assert actual == expected, (target, actual ^ expected)
    all_ids.update(actual)
    print(target, len(expected))
assert reference == all_ids, reference ^ all_ids
