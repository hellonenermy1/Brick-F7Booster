"""One primitive qualification on a newly provisioned Actions emulator only.
No package argument, no retries of the operation, no product dependency.
"""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time

APP = 'com.brick.f7booster.diagnostics'
TARGET = APP + '.test'
REPORT = Path('app/build/outputs/androidTest-results/direct/disposable.json')
deadline = None

def require(condition, reason):
    if not condition:
        raise RuntimeError(reason)

def adb(*args):
    remaining = 12 if deadline is None else deadline - time.monotonic()
    require(remaining > 0, 'expired')
    return subprocess.run(['adb', *args], check=True, timeout=remaining,
                          stdout=subprocess.PIPE).stdout

def shell(*args):
    return adb('shell', *args).decode().strip()

def installation():
    path = shell('pm','path','--user','0',TARGET)
    require(re.fullmatch(r'package:/data/app/[a-zA-Z0-9_./=~+-]+/base.apk',path), 'APK path')
    uid = shell('run-as',TARGET,'id','-u')
    require(re.fullmatch('1[0-9]{4}',uid), 'ordinary UID')
    peers = shell('pm','list','packages','--uid',uid)
    require(peers in ('package:'+TARGET, 'package:'+TARGET+' uid:'+uid),'UID ambiguity '+repr(peers))
    return path[8:],uid

def process():
    pid = shell('pidof',TARGET)
    require(re.fullmatch('[1-9][0-9]*',pid),'single fixture PID')
    stat = shell('run-as',TARGET,'cat','/proc/'+pid+'/stat')
    require(stat.startswith(pid+' (') and ')' in stat,'stat')
    fields=stat.rsplit(')',1)[1].split()
    require(len(fields)>=20,'truncated stat')
    ticks=int(fields[19])
    require(ticks > 0,'start ticks')
    return int(pid),ticks

def state(uid):
    value = shell('am','get-uid-state',uid)
    print('fixture state',value,flush=True)
    return value

def cached(value):
    return bool(re.fullmatch(r'(?:16 +\( *(?:PROCESS_STATE_)?(?:CACHED_ACTIVITY|CAC) *\)|19 +\( *(?:PROCESS_STATE_)?(?:CACHED_EMPTY|CEM) *\))', value))

def main():
    global deadline
    require(os.getenv('GITHUB_ACTIONS')=='true' and os.getenv('F7_TEST_ONCE')==TARGET,'explicit CI consent')
    require(shell('getprop','ro.kernel.qemu')=='1' and shell('id','-u')=='2000'
            and shell('am','get-current-user')=='0','emulator shell only')
    apk = Path('app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
    path,uid = installation()
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    require(hashlib.sha256(adb('exec-out','cat',path)).hexdigest()==digest,'fixture APK mismatch')
    shell('am','start','-W','--user','0','-n',TARGET+'/com.brick.f7booster.CacheFixtureActivity')
    top = state(uid)
    require(re.fullmatch(r'2 +\( *(?:PROCESS_STATE_)?TOP *\)',top) and not cached(top),'foreground refusal')
    before = process()
    shell('am','start','-W','--user','0','-n',APP+'/com.brick.f7booster.MainActivity')
    # Wait for lifecycle transitions outside the bounded observation/attempt window.
    time.sleep(3)
    start = time.monotonic()
    deadline = start + 5
    samples = []
    for _ in range(2):
        require(process()==before,'process changed')
        samples.append(state(uid))
        require(cached(samples[-1]),'not cached')
        time.sleep(.12)
    require(installation()==(path,uid) and process()==before,'identity changed')
    focus = shell('dumpsys','window','displays','|','grep','mCurrentFocus')
    print('focus',focus,flush=True)
    require(focus.count('mCurrentFocus')==1 and APP+'/com.brick.f7booster.MainActivity' in focus,'focus changed')
    require(cached(state(uid)),'last cache check')
    report = dict(attempted=True,accepted=None,effect='unknown',pid=before[0],
                  start_ticks=before[1],uid=uid,apk_sha256=digest,observations=samples,
                  foreground_refused=True,benefit='unmeasured')
    REPORT.write_text(json.dumps(report))
    # Background-only OS request. The shell never receives a PID or a user-selected target.
    require(shell('am','kill','--user','0',TARGET)=='','unexpected response')
    report['accepted']=True
    REPORT.write_text(json.dumps(report))
    for _ in range(2):
        time.sleep(.25)
        rows = shell('ps','-A','-o','PID,UID,NAME').splitlines()
        require(rows[0].split()==['PID','UID','NAME'] and len(rows)>10,'coverage')
        entries = [row.split() for row in rows[1:]]
        control=shell('pidof',APP)
        require(any(r[0]==control for r in entries),'control missing')
        require(all(len(r)>=3 and r[0]!=str(before[0]) and r[1]!=uid and not r[2].startswith(TARGET)
                    for r in entries),'surviving or replacement process')
    require(installation()==(path,uid) and time.monotonic()<deadline,'ambiguous effect')
    report.update(effect='original process absent twice',elapsed_ms=int((time.monotonic()-start)*1000))
    REPORT.write_text(json.dumps(report,indent=2))
    print(report)

if __name__=='__main__':
    main()
