"""Synthetic arithmetic and rejection tests. These are not device data."""
from paired_frames import analyze, frames, MATCH
from copy import deepcopy

def row(pair,arm):
    return dict(scenario='cpu',pair=pair,arm=arm,position=1+(pair+(arm=='A'))%2,
                source='FrameTimeline',verified=True,cooldown=True,match=dict.fromkeys(MATCH,'fixture'),
                interval_ms=[10]*100 if arm=='A' else [8]*125)

rows=[row(i,arm) for i in range(1,6) for arm in 'AB']
out=analyze(rows)['scenarios']['cpu']
assert out['frame_signal']=='target met' and not out['coverage_and_checks']
assert out['change_pct']['fps']['median']==25 and len(out['pairs'])==5
assert analyze(rows[:8])['scenarios']['cpu']['frame_signal']=='insufficient pairs'
assert analyze([dict(x,scenario='baseline') for x in rows])['scenarios']['baseline']['frame_signal']=='within baseline thresholds'
assert analyze([dict(x,scenario='baseline',arm='B' if x['arm']=='A' else 'A') for x in rows])['scenarios']['baseline']['frame_signal']=='regression'
x=frames(dict(rows[0],interval_ms=[10]*99+[50]))
assert x['low1']==20 and x['p99']==10 and x['jank'] is None
for edit in (dict(position=2),dict(arm='B'),dict(verified=False),dict(source='refresh'),
             dict(interval_ms=[float('nan')]*100),dict(interval_ms=[0]*100),dict(match={}),
             dict(interval_ms=[10]*150),dict(cooldown=False),dict(jank=-1),dict(gpu_busy_pct=101),
             dict(scenario='long'),dict(match=dict(rows[0]['match'],network='changed'))):
    copy=deepcopy(rows)
    copy[0].update(edit)
    try:analyze(copy)
    except ValueError:continue
    raise AssertionError(edit)
print('PASS paired frame arithmetic, regression and 13 negative controls')
