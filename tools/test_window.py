from window_check import classify
component='control/MainActivity'
focus='mCurrentFocus=Window{123 u0 '+component+'}'
resumed='topResumedActivity=ActivityRecord{abc u0 '+component+' t3}'
task='* Task{abc visible=true mode=fullscreen}'
def check(w,t,r=resumed):
    return classify(w,t+'\n'+r,component)['exclusive_control']
assert check(focus,task)
for mode in ['multi-window','split-screen-primary','split-screen-secondary','freeform','pinned','unknown','']:
    assert not check(focus,task.replace('fullscreen',mode))
    assert not check(focus,task+'\n'+task.replace('fullscreen',mode))
for w,t,r in [('',task,resumed),(focus,'',resumed),(focus,task,''),(focus+focus,task,resumed),
              ('mCurrentFocus=NotificationShade',task,resumed),(focus,task,resumed.replace(component,'other/App')),
              (focus,task.replace('true','false'),resumed)]:
    assert not check(w,t,r)
assert not check(focus.replace(component,component+'Extra'),task)
assert not check(focus,task+'\n* Task{visible visible=true}')
assert not check(focus,task,resumed+'\nResumedActivity: other/App')
print('PASS 1 fullscreen control and 24 window vetoes')

row='* Task{abcdef #11 type=standard visible=true mode=fullscreen}'
assert check(focus,row+'\n'+row)
assert not check(focus,row+'\n'+row.replace('#11','#12'))
assert not check(focus,row+'\n'+row.replace('fullscreen','pinned'))
