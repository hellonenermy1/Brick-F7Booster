"""CI only. Consult focused window and visible activity tasks independently.
Keep only counts and modes. Never request notification or media content.
"""
import json
import re
import time

def classify(focus, activities, component):
    def has_owner(row):
        return bool(re.search(r'(?<![\w./])'+re.escape(component)+r'(?=[ }]|$)',row))
    focused = focus.count('mCurrentFocus=')==1 and has_owner(focus)
    resumed = [row for row in activities.splitlines() if re.search(r'(?:topResumedActivity|mResumedActivity|ResumedActivity)[:=]',row)]
    visible = [row for row in activities.splitlines() if 'Task{' in row and ' visible=true' in row]
    modes = [re.search(r' mode=([a-zA-Z_-]+)',row) for row in visible]
    names = [m.group(1) if m else 'unknown' for m in modes]
    owner = bool(resumed) and all(has_owner(row) for row in resumed)
    return dict(focused=focused,resumed=owner,modes=names,
                exclusive_control=focused and owner and names==['fullscreen'])

def observe(shell,app):
    focus=shell('dumpsys','window','|','grep','mCurrentFocus')
    activities=shell('dumpsys','activity','activities','|','grep','-E',"'Task\\{|ResumedActivity'")
    status=classify(focus,activities,app+'/com.brick.f7booster.MainActivity')
    print('control window',status,flush=True)
    return status

def controls(shell,app,target,report):
    def await_state(predicate):
        end=time.monotonic()+8
        while time.monotonic()<end:
            result=observe(shell,app)
            if predicate(result):return result
            time.sleep(.4)
        raise RuntimeError('window transition was not confirmed')
    normal=await_state(lambda x:x['exclusive_control'])
    try:
        shell('cmd','statusbar','expand-notifications')
        time.sleep(.8)
        shade=await_state(lambda x:not x['focused'] and not x['exclusive_control'])
    finally:
        shell('cmd','statusbar','collapse')
    restored=await_state(lambda x:x['exclusive_control'])
    shell('am','start','-W','--user','0','-n',target+'/com.brick.f7booster.PipFixtureActivity')
    time.sleep(1.8)
    pip=await_state(lambda x:x['focused'] and 'pinned' in x['modes'] and not x['exclusive_control'])
    report.write_text(json.dumps(dict(normal=normal,shade=shade,restored=restored,pip=pip),indent=2))
