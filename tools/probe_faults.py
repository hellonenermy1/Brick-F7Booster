"""Emulated host control flow. No adb calls or actual process effects."""
import os, tempfile
from pathlib import Path
from unittest.mock import patch
import disposable_probe as p
def run(fault):
    commands=[]
    def shell(*args):
        commands.append(args)
        cmd=args[:2]
        if cmd[0]=='cat':return 'some avg10=10.0 avg60=1.0 avg300=1.0 total=12'
        if cmd[0]=='getprop': return '1'
        if cmd[0]=='id': return '2000'
        if cmd==('am','get-current-user'):return '0'
        if cmd==('pm','path'):return 'package:/data/app/ABC/base.apk'
        if cmd==('run-as',p.TARGET) and args[2]=='id': return '10010'
        if cmd==('pm','list'):return 'package:'+p.TARGET+' uid:10010'+('\npackage:other uid:10010' if fault=='shared' else '')
        if cmd==('am','start'):return ''
        if cmd==('am','get-uid-state'):
            n=commands.count(args)
            if n in (1,5):return '2 (TOP)'
            if n==8 and fault=='last':return '2 (TOP)'
            if n==7 and fault=='second':return '5 (FOREGROUND_SERVICE)'
            return '19 (CACHED_EMPTY)'
        if cmd==('pidof',p.TARGET):return '111'
        if cmd==('pidof',p.APP):return '222'
        if cmd[0]=='run-as':return '111 (app) S '+'1 '*18+('99' if fault=='reuse' and commands.count(args)>1 else '50')
        if cmd==('dumpsys','activity'):
            return '* Task{abc visible=true mode=fullscreen}\ntopResumedActivity='+p.APP+'/com.brick.f7booster.MainActivity'
        if cmd[0]=='dumpsys':return 'mCurrentFocus=' + ('other' if fault=='focus' else p.APP+'/com.brick.f7booster.MainActivity')
        if cmd==('am','kill'):
            assert args==('am','kill','--user','0',p.TARGET)
            if fault=='timeout':raise TimeoutError
            return ''
        if cmd[0]=='ps':
            if fault=='incomplete':return 'PID UID'
            return 'PID UID\n222 10009\n'+''.join(f'{i} 1\n' for i in range(1,11))+{'still':'111 10010','replacement':'333 10010'}.get(fault,'')
        raise AssertionError(args)
    p.deadline=None
    with tempfile.TemporaryDirectory() as d,patch.dict(os.environ,dict(GITHUB_ACTIONS='true',F7_TEST_ONCE=p.TARGET)),patch.object(p.window_check,'controls'),patch.object(p,'identities',return_value=('10009','2','10011' if fault=='install' else '10010','1','a'*64)),patch.object(p,'load_control',return_value=[]),patch.object(p,'uptime',side_effect=[[10,0],[40,40],[80,90],[100,90],[140,92],[180,94]]),patch.object(p,'reading',side_effect=['a','b','c','d']),patch.object(p,'policy',return_value=fault!='policy'),patch.object(p,'REPORT',Path(d)/'report'),patch.object(p,'shell',side_effect=shell),patch.object(p,'adb',return_value=b'apk'),patch.object(Path,'read_bytes',return_value=b'wrong' if fault=='digest' else b'apk'),patch.object(p.time,'sleep'):
        try:p.main()
        except (RuntimeError,TimeoutError):assert fault
        else:assert not fault
        attempts=sum(c[:2]==('am','kill') for c in commands)
        assert attempts==int(fault in ('','timeout','still','replacement','incomplete'))
        if attempts:
            report=p.REPORT.read_text()
            assert ('original process absent twice' in report)==(not fault)
for f in ['','install','policy','shared','digest','last','second','reuse','focus','timeout','still','replacement','incomplete']:run(f)
print('13 host control-flow cases passed')

with patch.object(p.time,'sleep'):
    p.deadline=p.time.monotonic()+5
    with patch.object(p,'reading',side_effect=['a','a','b']) as read:
        assert p.fresh_sample('load','a')=='b' and read.call_count==3
    with patch.object(p,'reading',return_value='a') as read:
        try:p.fresh_sample('load','a')
        except RuntimeError:assert read.call_count==4
        else:raise AssertionError()
    with patch.object(p,'reading',side_effect=['low','high']) as read:
        assert p.fresh_sample('load','a')=='low' and read.call_count==1
print('PASS duplicate, frozen and low sample controls')
