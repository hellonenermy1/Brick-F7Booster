"""One primitive qualification on a newly provisioned Actions emulator only.
No package argument, no retries of the operation, no product dependency.
"""
import hashlib
import window_check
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
    # Exact number/label pairs only. Never accept a bare procState integer.
    return value in {'16 (CACHED_ACTIVITY)', '18 (CACHED_RECENT)', '19 (CACHED_EMPTY)'}

def identities():
    report = (REPORT.parent / 'boundary.txt').read_text()
    matches = re.findall(r'^INSTRUMENTATION_STATUS: f7_fixture=(1[0-9]{4}),([1-9][0-9]*),(1[0-9]{4}),([1-9][0-9]*),([a-f0-9]{64})$',report,re.M)
    require(len(matches)==1 and matches[0][0]!=matches[0][2],'fixture identity missing or ambiguous')
    signer=Path('prebuilt/dist/APK_SIGNATURE.txt').read_text().splitlines()
    require('Signer #1 certificate SHA-256 digest: '+matches[0][4] in signer,'unrecognized signer')
    return matches[0]

def reading(kind):
    line=shell('run-as',TARGET,'cat','files/'+kind)
    require(re.fullmatch(r'[0-9]+(?: [0-9]+){7}',line),'invalid fixture counters')
    print(kind,line,flush=True)
    return line

def fresh_sample(kind,previous):
    # A slow producer can leave its last atomic snapshot in place. Wait only
    # for identical bytes, never resample a distinct low or unsafe observation.
    for attempt in range(4):
        sample=reading(kind)
        if sample!=previous:
            return sample
        if attempt<3 and deadline-time.monotonic()>.8:
            time.sleep(.15)
        else:
            break
    raise RuntimeError("duplicate CPU window")

def policy(identity,uid,before,times,samples,readings,pressure,idle):
    uptime=shell('cat','/proc/uptime').split()[0]
    require(re.fullmatch(r'[0-9]+[.][0-9]+',uptime),'uptime')
    now=int(float(uptime)*1000)

    args=['java','-cp','build/probe-policy','f7.core.FixturePolicy',*identity,uid,
          str(before[0]),str(before[1]),str(times[0]),str(times[1]),*samples,os.environ['F7_TEST_ONCE'],*readings,str(now),*pressure]
    remaining=deadline-time.monotonic()
    require(remaining>0,'policy deadline')
    result=subprocess.run(args,check=True,timeout=remaining,capture_output=True,text=True)
    if idle:
        return result.stdout.strip()=='IDLE_BLOCKED'
    return result.stdout.strip()==f'FIXTURE_ONLY {uid} {before[0]} {before[1]}'

def main():
    global deadline
    require(os.getenv('GITHUB_ACTIONS')=='true' and os.getenv('F7_TEST_ONCE')==TARGET,'explicit CI consent')
    require(shell('getprop','ro.kernel.qemu')=='1' and shell('id','-u')=='2000'
            and shell('am','get-current-user')=='0','emulator shell only')
    apk = Path('app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
    path,uid = installation()
    identity=identities()
    require(identity[2]==uid,'installation no longer approved')
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    require(hashlib.sha256(adb('exec-out','cat',path)).hexdigest()==digest,'fixture APK mismatch')
    try:
        experiment(identity,uid,path,digest)
    finally:
        deadline=None
        shell('am','start','-W','--user','0','-n',APP+'/com.brick.f7booster.MainActivity')
        window_check.controls(shell,APP,TARGET,REPORT.parent/'window-controls.json')

def uptime():
    line=shell("cat","/proc/uptime")
    require(re.fullmatch(r"[0-9]+[.][0-9]{2} [0-9]+[.][0-9]{2}",line),"uptime format")
    return [int(v.replace(".","")) for v in line.split()]

def load_control():
    # Disposable emulator only. The commands produce no files, use no network,
    # and have independent OS deadlines even if the host disconnects.
    require(shell("getprop","ro.kernel.qemu")=="1","emulator required")
    return [subprocess.Popen(["adb","shell","timeout 4 yes > /dev/null"],
            stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL) for _ in range(2)]

def experiment(identity,uid,path,digest):
    global deadline
    idle_control=None
    for kind in ('idle','load'):
        deadline=None
        shell('am','start','-W','--user','0','-n',TARGET+'/com.brick.f7booster.CacheFixtureActivity',
              '--ez','load','true' if kind=='load' else 'false')
        top=state(uid)
        require(re.fullmatch(r'2 +\( *(?:PROCESS_STATE_)?TOP *\)',top) and not cached(top),'foreground refusal')
        before=process()
        shell('am','start','-W','--user','0','-n',APP+'/com.brick.f7booster.MainActivity')
        time.sleep(2)
        if kind=='load':
            workers=load_control()
            time.sleep(.20)
        start=time.monotonic()
        deadline=start+5
        samples,times,readings,pressure=[],[],[],[]
        previous=uptime()
        time.sleep(.22)
        for _ in range(2):
            require(process()==before,'process changed')
            samples.append(state(uid))
            require(cached(samples[-1]),'not cached')
            readings.append(fresh_sample(kind,readings[-1] if readings else None))
            end=uptime()
            interval=end[0]-previous[0]
            idle_ticks=end[1]-previous[1]
            require(interval>=10 and 0<=idle_ticks<=2*interval+4,"invalid counters")
            pressure.append(f"{interval} {idle_ticks}")
            print("uptime and aggregate idle deltas",pressure[-1],flush=True)
            previous=end
            times.append(int((time.monotonic()-start)*1000))
            if len(times)==1:time.sleep(.34)
        require(policy(identity,uid,before,times,samples,readings,pressure,kind=='idle'),'policy blocked')
        if kind=='idle':
            require(process()==before and cached(state(uid)),'idle process changed')
            idle_control=dict(attempted=False,decision='IDLE_BLOCKED',readings=readings,pressure=pressure,pid=before[0])
            # Allow the bounded idle worker to terminate before the second experiment.
            time.sleep(6)
    require(idle_control is not None,'missing control')
    require(installation()==(path,uid) and process()==before,'identity changed')
    windows=window_check.observe(shell,APP)
    require(windows['exclusive_control'],'ambiguous focus or activity tasks')
    require(process()==before,'process changed after policy')
    final_state=state(uid)
    require(cached(final_state),'last cache check')
    require(deadline-time.monotonic()>.6,'insufficient verification time')
    report = dict(windows=windows,policy='InitialCleanup fixture only',sample_ms=times,
                  simulated=['game','safety clearance','caller','journal'],
                  idle=idle_control,readings=readings,pressure=pressure,
                  signer=identity[4],installed_ms=int(identity[3]),attempted=True,accepted=None,effect='unknown',pid=before[0],
                  start_ticks=before[1],uid=uid,apk_sha256=digest,observations=samples,
                  foreground_refused=True,foreground_state=top,final_state=final_state,benefit='unmeasured')
    with REPORT.open('x') as out:
        json.dump(report,out)
    # Background-only OS request. The shell never receives a PID or a user-selected target.
    require(shell('am','kill','--user','0',TARGET)=='','unexpected response')
    report['accepted']=True
    REPORT.write_text(json.dumps(report))
    post=[]
    for _ in range(2):
        time.sleep(.25)
        rows = shell('ps','-A','-o','PID,UID').splitlines()
        require(rows[0].split()==['PID','UID'] and len(rows)>10,'coverage')
        entries = [row.split() for row in rows[1:]]
        control=shell('pidof',APP)
        require(len({r[0] for r in entries})==len(entries),'duplicate process rows')
        require(any(r==[control,identity[0]] for r in entries),'control missing')
        require(all(len(r)==2 and r[0].isdigit() and r[1].isdigit() and r[0]!=str(before[0]) and r[1]!=uid
                    for r in entries),'surviving or replacement process')
        post.append(dict(at_ms=int((time.monotonic()-start)*1000),rows=len(entries),original_absent=True,uid_absent=True))
    require(installation()==(path,uid) and time.monotonic()<deadline,'ambiguous effect')
    report.update(post=post,effect='original process absent twice',elapsed_ms=int((time.monotonic()-start)*1000))
    REPORT.write_text(json.dumps(report,indent=2))
    print(report)
    for worker in workers:worker.wait(timeout=6)

if __name__=='__main__':
    main()
