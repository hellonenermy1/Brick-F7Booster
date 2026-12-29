"""Offline evidence triage. No input can grant access or create a release."""
import hashlib
import json
import math
from pathlib import Path
import re
import sys
from paired_frames import analyze

CASES=('WhatsApp','Instagram','Discord','Telegram','Snapchat','Gmail','Hush','AdGuard','Spotify local',
       'Spotify cast','Call','Download','Navigation','Screen lock','Split screen','Picture in picture',
       'Notification shade','Wireless revocation','Wireless restart','Recovery review')
KEYS=set('MODEL BUILD API PRIMARY_USER INVENTORY WIRELESS_ADB SHELL_UID ADB_TRANSPORT FOREGROUND PACKAGE_STATE APPOPS_READ CPU MEMORY CPU_PSI MEMORY_PSI IO_PSI GPU THERMAL MEDIA SCREEN_LOCK GAME_MODE FRAME_TRACE STORAGE'.split())
STATUS={'SUPPORTED','UNAVAILABLE','DENIED','UNVERIFIED'}
DISABLED={'CACHED_CLEANUP','RESTRICT','RESTORE'}
PIN='OS4.0.3.0.XOLMIXM'


def require(value,why):
    if not value:
        raise ValueError(why)


def validate_comparison(data):
    require(set(data)=={'ranked','systemCpuPressure','closeCount'} and type(data['closeCount']) is int
            and data['closeCount']==0 and data['systemCpuPressure'] in ('UNKNOWN','HEALTHY','ELEVATED'),'comparison')
    rows=data['ranked']
    require(type(rows) is list and 1<=len(rows)<=3,'row count')
    previous=25600
    for row in rows:
        keys={'quality','retried','first','middle','last','decision','focusObserved','wouldClose','cpuStatus'}
        require(type(row['retried']) is bool,'retry flag')
        if row['cpuStatus']=='UNKNOWN':
            require(row['quality'] in ('NO_PROCESS','HIDDEN','UNREADABLE','LIMIT','CHURN','INVALID','TIMING','COUNTER','IDENTITY','REVIEW'),'missing cause')
            if 'partialPercent' in row:
                keys.update(('partialPercent','partialMs'))
                require(type(row['partialPercent']) in (int,float) and 0<=row['partialPercent']<=25600
                    and type(row['partialMs']) is int and 400<=row['partialMs']<=2500,'partial')
        else:
            require(row['quality']==('NO_TICKS' if row['oneCorePercent']==0 else 'ACTIVITY'),'quality')
        states=[row[k] for k in ('first','middle','last')]
        require(all(s in ('TOP','ACTIVE_SERVICE','BACKGROUND','CACHED_HINT','ABSENT','UNKNOWN') for s in states)
                and row['wouldClose'] is False and type(row['focusObserved']) is bool,'state')
        require(row['decision'] in ('PROTECTED','INSUFFICIENT_EVIDENCE'),'decision')
        if row['quality'] in ('IDENTITY','REVIEW'):
            require(states==['UNKNOWN']*3 and row['decision']=='PROTECTED' and 'partialPercent' not in row
                    and 'rssKiB' not in row and not row['retried'] and not row['focusObserved'],'failed review')
        require(states[-1]!='ABSENT' or 'rssKiB' not in row,'absent RSS')
        require('ABSENT' not in states or row['cpuStatus']=='UNKNOWN','absent CPU')
        require(states[1]!='ABSENT' or 'partialPercent' not in row,'absent midpoint')
        if row['focusObserved'] or set(states)&{'TOP','ACTIVE_SERVICE'}:
            require(row['decision']=='PROTECTED','veto')
        if 'rssKiB' in row:
            keys.add('rssKiB')
            require(type(row['rssKiB']) is int and 0<row['rssKiB']<=76800000000,'RSS')
        score=-1
        if row['cpuStatus']=='OBSERVED':
            keys.update(('oneCorePercent','stableProcesses','firstMs','secondMs','earlyPercent','latePercent','windowMs','ticksInBoth'))
            x,y=row['firstMs'],row['secondMs']
            a,b,score=row['earlyPercent'],row['latePercent'],row['oneCorePercent']
            require(all(type(v) is int and 400<=v<=2500 for v in (x,y)) and type(row['windowMs']) is int
                    and x+y==row['windowMs'] and type(row['stableProcesses']) is int and 1<=row['stableProcesses']<=12,'timing')
            require(all(type(v) in (float,int) and 0<=v<=25600 for v in (a,b,score))
                    and math.isclose(score,(a*x+b*y)/(x+y),abs_tol=1e-8)
                    and row['ticksInBoth'] is (a>0 and b>0),'weights')
        else:require(row['cpuStatus']=='UNKNOWN','coverage')
        keys.add('cpuPattern')
        paired='systemFirstPercent' in row or 'systemSecondPercent' in row
        if paired:
            keys.update(('systemFirstPercent','systemSecondPercent'))
            left,right=row.get('systemFirstPercent'),row.get('systemSecondPercent')
            require(all(type(v) in (int,float) and 0<=v<=100 for v in (left,right))
                    and row['quality'] not in ('REVIEW','IDENTITY'),'paired system coverage')
        pattern='INCOMPLETE'
        if row['cpuStatus']=='OBSERVED':
            if paired:require(max(x,y)<=2000,'paired window limit')
            if max(a,b)<8:pattern='BELOW'
            elif min(a,b)<8:pattern='SPIKE'
            elif not paired:pattern='SYSTEM_UNKNOWN'
            elif min(left,right)>=75:pattern='TWO_OVERLAPS'
            elif max(left,right)>=75:pattern='ONE_OVERLAP'
            else:pattern='NO_OVERLAP'
        require(row.get('cpuPattern')==pattern,'CPU pattern disagreement')
        require(set(row)==keys and score<=previous,'redaction or ranking')
        previous=score


def unique(pairs):
    obj=dict(pairs)
    require(len(obj)==len(pairs),'duplicate JSON key')
    return obj


def read(path,limit):
    with Path(path).open('rb') as f:
        data=f.read(limit+1)
    require(len(data)<=limit,'oversize report')
    return json.loads(data,object_pairs_hook=unique,parse_constant=lambda _:require(False,'nonfinite'))


def review(data,digest,cert,frames=None):
    require(data['schema']==1 and data['phase']=='F17' and data['version']==10037
            and data['app']=='com.brick.f7booster.cadencegpu' and data['release']=='BLOCKED','wrong build')
    require(data['crossProfileActions'] is False and type(data['visibleProfiles']) is int
            and data['visibleProfiles']>=-1,'profile guard')
    for key in ('firmwareHash' ,'apkSha256','signer'):
        require(re.fullmatch('[a-f0-9]{64}',data[key]),'malformed digest')
    require(data['apkSha256']==digest and data['signer']==cert,'APK or signer mismatch')
    require(len(data['disabled'])==3 and set(data['disabled'])==DISABLED,'mutation gate mismatch')
    require(set(data['manual'])==set(CASES) and set(data['capabilities'])==KEYS,'missing or extra evidence')
    require(type(data['emulatorHint']) is bool and type(data['api']) is int and data['api']>=33,'platform')
    for k in ('interactive','locked','lowMemory','interrupted','charging'):
        require(type(data[k]) is bool,'invalid flag')
    for k in ('availableBytes','totalBytes','elapsedMs','storageAvailable','capturedUtcMs','scanMs'):
        require(type(data[k]) is int and data[k]>=0,'invalid reading')
    require(data['availableBytes']<=data['totalBytes'] and data['totalBytes']>0 and data['scanMs']<5000,'range')
    issues=[]
    if data['emulatorHint']:issues.append('emulator control')
    if data['brand'].upper()!='POCO' or data['incremental']!=PIN:issues.append('brand or reported firmware differs')
    require(data['recoveryRehearsal'] in ('NOT_RUN','INCOMPLETE','PASSED_SIMULATION'),'invalid rehearsal')
    require(all(type(data[k]) is int for k in ('journalRevision','journalRecords')),'journal metadata')
    if data['journal']=='EMPTY':require(data['journalRecords']==0 and data['journalRevision']>=0,'journal contradiction')
    if data['recoveryRehearsal']=='INCOMPLETE':issues.append('rehearsal incomplete')
    if data['interrupted'] or data['journal']!='EMPTY':issues.append('recovery unresolved')
    if not data['interactive'] or data['locked']:issues.append('screen unavailable')
    if data['thermal']!='NORMAL' or data['lowMemory'] or data['availableBytes']<858993460:
        issues.append('thermal or memory state unsuitable')
    pressure={'CPU_PSI','MEMORY_PSI','IO_PSI'}
    wireless={'CPU','WIRELESS_ADB','ADB_TRANSPORT','SHELL_UID'} | pressure
    threshold=data['osThresholdBytes']
    require(threshold is None or type(threshold) is int and 0<threshold<=data['totalBytes'],'OS threshold')
    expected=('CRITICAL' if data['availableBytes']<858993460 else 'OS_LOW' if data['lowMemory'] else
              'UNKNOWN' if threshold is None else 'AT_OR_BELOW_THRESHOLD' if data['availableBytes']<=threshold else 'ABOVE_THRESHOLD')
    require(data['ramSignal']==expected,'RAM signal mismatch')
    if expected!='ABOVE_THRESHOLD':issues.append('check memory headroom')
    samples=data['visibleAppPssKiB']
    require(type(samples) is list and len(samples)<=12 and all(x is None or type(x) is int and x>0 for x in samples),'PSS samples')
    times=data['monitorAtMs']
    cpu_series=data['appProcessCpuPercentOneCore']
    require(type(times) is list and len(times)==len(samples) and all(type(t) is int and 0<=t<=data['elapsedMs'] for t in times)
            and all(a<b for a,b in zip(times,times[1:])) and (not times or data['elapsedMs']-times[-1]<=600000),'invalid monitor times')
    require(type(cpu_series) is list and len(cpu_series)==max(0,len(samples)-1),'process window count')
    for a,b,v in zip(times,times[1:],cpu_series):
        require(v is None or (type(v) in (int,float) and 0<=v<=102400 and 1000<=b-a<=210000),'invalid process CPU')
    main=data['mainThreadCpuPercentOneCore']
    require(type(main) is list and len(main)==len(cpu_series),'main CPU window count')
    for a,b,v in zip(times,times[1:],main):
        require(v is None or type(v) in (int,float) and 0<=v<=100 and 1000<=b-a<=210000,'invalid main CPU')
    for key in ('sampleGraphicsKiB','sampleWorkerCpuNs','sampleRenderer'):
        values=data[key]
        require(type(values) is list and len(values)==len(samples),'cost sample count')
        for v in values:
            if key=='sampleRenderer':require(v in ('HARDWARE','SOFTWARE'),'invalid renderer')
            else:require(v is None or type(v) is int and v>=0,'invalid sample cost')
    state=data['monitorState']
    kind=data['monitorKind']
    require(state in ('WAITING','STOPPED','NO_NEW_SAMPLE','COMPLETE','RUNNING','CLEARED','EXPIRED','NO_RUN')
            and kind in ('NONE','QUICK','ADAPTIVE') and (kind=='NONE')==(not samples),'monitor status')
    require(state!='COMPLETE' or (kind=='QUICK' and len(samples)==3 and None not in samples),'false completion')
    require(state not in ('EXPIRED','CLEARED','NO_RUN') or not samples,'stale monitor values')
    if state=='COMPLETE':
        require(all(9500<=b-a<=20000 for a,b in zip(times,times[1:])) and times[-1]-times[0]<=35000,'quick check timing')
        require(len(set(data['sampleRenderer']))==1,'renderer changed')
    if not samples:issues.append('no retained monitor samples')
    pss=data.get('appPssKiB')
    require(pss is None or type(pss) is int and pss>0,'app PSS')
    if any(x is not None and x>=35840 for x in [pss]+samples):issues.append('app PSS sample at or above combined goal')
    pending=[]
    for name,item in data['capabilities'].items():
        require(item['status'] in STATUS and type(item['atMs']) is int and 0<=data['elapsedMs']-item['atMs']<=(60000 if name in wireless and 'shell' in data else 5000)
                and type(item['reason']) is str and 0<len(item['reason'])<=200,'stale or invalid capability')
        if item['status']!='SUPPORTED':pending.append(name)
    if pending:issues.append('incomplete capability coverage')
    if 'shell' in data:
        shell=data['shell']
        require(type(shell['user']) is int and type(shell['uid']) is int and shell['uid']==2000 and shell['transport']=='loopback-tls' and shell['user']==0
                and type(shell['atMs']) is int and 0<=data['elapsedMs']-shell['atMs']<=60000,'invalid shell')
        require(set(shell['sources'])==set('CPU SHELL_UID CPU_PSI MEMORY_PSI IO_PSI MEMORY'.split())
                and all(v in STATUS for v in shell['sources'].values()) and shell['sources']['SHELL_UID']=='SUPPORTED'
                and not {'PRIMARY_USER','ADB_TRANSPORT','WIRELESS_ADB','SHELL_UID'}.intersection(pending),'inconsistent shell report')
        source=shell.get("gpuClockSource","UNKNOWN")
        require(source in ("REQUEST","DEVFREQ","TRACE","DENIED","MISSING","IDLE","INVALID","UNKNOWN"),"clock source")
        require(("gpuRequestedClockHz" in shell)==(source=="REQUEST") and ("gpuDriverClockHz" in shell)==(source=="DEVFREQ"),"GPU clock provenance")
        require(("gpuTraceClockHz" in shell)==(source=="TRACE"),"GPU trace provenance")
        if source=="TRACE":
            hz=shell["gpuTraceClockHz"]
            require(type(hz) is int and 1000000<=hz<=3000000000 and "appComparison" not in shell and "appPreview" not in shell,"invalid GPU trace frequency")
        require(("gpuBusyPercent" in shell)==("gpuBusyMethod" in shell),"GPU busy provenance")
        if "gpuBusyPercent" in shell:
            busy=shell["gpuBusyPercent"]
            require(type(busy) in (float,int) and 0<=busy<=100 and bool(shell["gpuBusyMethod"]) and "appComparison" not in shell and "appPreview" not in shell,"invalid GPU busy")
        if source=="DEVFREQ":
            hz=shell["gpuDriverClockHz"]
            require(type(hz) is int and 1000000<=hz<=3000000000 and "appComparison" not in shell and "appPreview" not in shell,"invalid GPU driver frequency")
        if 'gpuRequestedClockHz' in shell:
            hz=shell['gpuRequestedClockHz']
            require(type(hz) is int and 1000000<=hz<=3000000000 and 'appComparison' not in shell and 'appPreview' not in shell,'invalid GPU clock')
        if 'appComparison' in shell: validate_comparison(shell['appComparison'])
        if 'appPreview' in shell:
            item=shell['appPreview']
            fields={'first','last','focusObserved','wouldClose','cpuStatus'}
            states={'TOP','ACTIVE_SERVICE','BACKGROUND','CACHED_HINT','ABSENT','UNKNOWN'}
            require(item['first'] in states and item['last'] in states and item['wouldClose'] is False
                    and type(item['focusObserved']) is bool,'preview state')
            if item['cpuStatus']=='OBSERVED':
                fields.update(('oneCorePercent','windowMs','stableProcesses'))
                value=item['oneCorePercent']
                require(type(value) in (int,float) and 0<=value<=25600
                        and type(item['windowMs']) is int and 400<=item['windowMs']<=2500
                        and type(item['stableProcesses']) is int and 1<=item['stableProcesses']<=12,'preview CPU')
            else:
                require(item['cpuStatus']=='UNKNOWN','preview CPU status')
            require(set(item)==fields,'unexpected preview fields')
        cpu=shell['cpu']
        require(cpu['scope']=='system' and shell['sources']['CPU']==data['capabilities']['CPU']['status'],'CPU scope')
        if shell['sources']['CPU']=='SUPPORTED':
            require(type(cpu['busyPercent']) in (float,int) and 0<=cpu['busyPercent']<=100
                    and type(cpu['windowMs']) is int and 250<=cpu['windowMs']<=2000,'invalid aggregate CPU')
        else:require('busyPercent' not in cpu and 'windowMs' not in cpu,'unknown CPU value')
        require(set(shell['pressure'])==pressure,'missing pressure')
        for k in wireless:
            cap=data['capabilities'][k]
            require(cap['atMs']==shell['atMs'],'shell time mismatch')
            if k not in pressure:continue
            row=shell['pressure'][k]
            require(cap['status']==shell['sources'][k] and type(row['reason']) is str and 0<len(row['reason'])<=100,'pressure mismatch')
            values=set(row)-{'reason'}
            require(values<={'someAvg10Percent','fullAvg10Percent'} and
                    ('someAvg10Percent' in values if cap['status']=='SUPPORTED' else not values),'pressure coverage')
            require(k!='CPU_PSI' or 'fullAvg10Percent' not in values,'system CPU full')
            for field in values:
                v=row[field]
                require(type(v) in (int,float) and 0<=v<=100,'pressure range')
    else:
        require(all(data['capabilities'][k]['status']=='UNVERIFIED' for k in wireless),'unsupported wireless claim')
        issues.append('no recent loopback shell observation')
    require(all(v in ('Untested','Observed OK','Problem','Unavailable') for v in data['manual'].values()),'unknown outcome')
    failed=[n for n in CASES if data['manual'][n]=='Problem']
    untested=[n for n in CASES if data['manual'][n] in ('Untested','Unavailable')]
    if failed:issues.append('manual failures')
    if untested:issues.append('manual checks pending')
    comparison=None
    if frames is None:
        issues.append('no paired gameplay traces')
    else:
        for row in frames:
            require(row['match']['device']==data['model'] and row['match']['firmware']==data['incremental'],
                    'frame device or firmware mismatch')
        comparison=analyze(frames)
        if comparison['missing']:issues.append('incomplete scenario coverage')
        for name,scenario in comparison['scenarios'].items():
            if not scenario['coverage_and_checks'] or len(scenario['pairs'])<5:issues.append(name+' safety or coverage incomplete')
            if scenario['frame_signal'] in ('regression','benefit unproven'):issues.append(name+' performance concern')
            for pair in scenario['pairs']:
                b=pair['B']
                if (b['combined_pss_mib'] is not None and b['combined_pss_mib']>=35 or
                    b['combined_cpu_pct'] is not None and b['combined_cpu_pct']>=.1):
                    issues.append(name+' overhead review')
                    break
    issues.extend(['physical POCO F7 identity and raw evidence require independent review',
                   'privileged backend and recovery unqualified','release signing and P0 closure required'])
    return dict(release='BLOCKED',mutations=False,blockers=issues,unknownCapabilities=sorted(pending),
                failed=failed,untested=untested,benchmark=comparison)


if __name__=='__main__':
    root=Path(sys.argv[1])
    apk=root/'Brick-F7Booster-PhaseF-CadenceGPU.apk'
    digest=hashlib.sha256(apk.read_bytes()).hexdigest()
    cert=re.search('Signer #1 certificate SHA-256 digest: ([0-9a-f]{64})',(root/'APK_SIGNATURE.txt').read_text())[1]
    result=review(read(sys.argv[2],65536),digest,cert,read(sys.argv[3],128*1024*1024) if len(sys.argv)>3 else None)
    print(json.dumps(result,indent=2,allow_nan=False))
