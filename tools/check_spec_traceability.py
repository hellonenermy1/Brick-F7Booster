"""Verify exact master-source retention and one-to-one paragraph tracking.
Coverage is not a claim that every future-phase feature is implemented.
"""
import csv
import hashlib
import pathlib
import re

root = pathlib.Path(__file__).resolve().parents[1]
source = root / 'docs/spec/F7_Booster_V1_Master_Specification_Audited.txt'
assert hashlib.sha256(source.read_bytes()).hexdigest() == 'e37f6ead32c49a2b8615fc8b7f0faf7d740ff7c292cccee7a9268536dbfd61b0'
section = None
paragraphs = []
sections = set()
for line in source.read_text().splitlines():
    match = re.match(r'^(\d\d)\. ', line)
    if match:
        section = int(match.group(1))
        sections.add(section)
    elif section is not None and line.strip():
        paragraphs.append((section, line))
with (root / 'docs/spec/MASTER_TRACE.csv').open(newline='') as file:
    rows = list(csv.DictReader(file))
assert sections == set(range(19))
assert [(int(row['section']), row['exact_source_paragraph']) for row in rows] == paragraphs
assert len({row['id'] for row in rows}) == len(rows)
assert {row['id'] for row in rows if re.fullmatch(r'A\d\d', row['id'])} == {f'A{i:02d}' for i in range(1, 25)}
for row in rows:
    assert hashlib.sha256(row['exact_source_paragraph'].encode()).hexdigest() == row['paragraph_sha256']
    assert row['phase_scope'] and len(row['implementation_or_gate']) > 30
print(f'PASS: exact master SHA, 19 sections, 24 findings and {len(rows)} source paragraphs retained and explicitly scoped')
