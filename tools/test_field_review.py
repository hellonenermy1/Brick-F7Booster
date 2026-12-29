"""Synthetic rejection fixtures only. No phone qualification."""
from copy import deepcopy
from field_review import review,KEYS,CASES,DISABLED,PIN,unique
digest,cert='0'*64,'1'*64
base=dict(recoveryRehearsal='NOT_RUN',journalRecords=0,journalRevision=0,visibleProfiles=2,crossProfileActions=False,schema=1,phase='F17',version=10037,app='com.brick.f7booster.cadencegpu',release='BLOCKED',
          firmwareHash='2'*64,apkSha256=digest,signer=cert,disabled=list(DISABLED),brand='POCO',model='fixture',
          incremental=PIN,api=35,emulatorHint=False,interactive=True,locked=False,charging=False,interrupted=False,
          lowMemory=False,thermal='NORMAL',journal='EMPTY',availableBytes=2000000000,totalBytes=8000000000,
          elapsedMs=70000,storageAvailable=9000000000,capturedUtcMs=1,scanMs=10,
          capabilities={k:dict(status='SUPPORTED',atMs=69999,reason='fixture') for k in KEYS},
          manual=dict.fromkeys(CASES,'Observed OK'),shell=dict(uid=2000,user=0,transport='loopback-tls',atMs=69999,
          sources=dict.fromkeys('CPU SHELL_UID CPU_PSI MEMORY_PSI IO_PSI MEMORY'.split(),'SUPPORTED')))
wireless=set('CPU WIRELESS_ADB ADB_TRANSPORT SHELL_UID CPU_PSI MEMORY_PSI IO_PSI'.split())
base.update(mainThreadCpuPercentOneCore=[],sampleGraphicsKiB=[],sampleWorkerCpuNs=[],sampleRenderer=[],visibleAppPssKiB=[],monitorAtMs=[],appProcessCpuPercentOneCore=[],monitorKind='NONE',monitorState='NO_RUN')
base['osThresholdBytes']=500000000
base['ramSignal']='ABOVE_THRESHOLD'
base['shell']['cpu']=dict(scope='system',busyPercent=40,windowMs=300)
base['shell']['pressure']={k:dict(reason='fixture',someAvg10Percent=0) for k in ('CPU_PSI','MEMORY_PSI','IO_PSI')}
def check(x):
    result=review(x,digest,cert)
    assert result['release']=='BLOCKED' and not result['mutations']
    return result
assert check(base)['untested']==[]
for k in CASES:
    x=deepcopy(base);x['manual'][k]='Problem'
    assert check(x)['failed']==[k]
for k in KEYS:
    x=deepcopy(base);x.pop('shell')
    for name in wireless|{k}:x['capabilities'][name]['status']='UNVERIFIED'
    assert check(x)['unknownCapabilities']==sorted(wireless|{k})
for extra in [dict(gpuBusyPercent=1),dict(gpuBusyMethod='BUSY'),dict(gpuBusyPercent=101,gpuBusyMethod='BUSY'),dict(gpuBusyPercent=True,gpuBusyMethod='BUSY'),dict(gpuClockSource='TRACE',gpuTraceClockHz=0),dict(gpuTraceClockHz=600000000)]:
    x=deepcopy(base);x['shell'].update(extra)
    try:check(x)
    except ValueError:continue
    raise AssertionError('invalid GPU record accepted')
x=deepcopy(base);x['shell'].update(gpuBusyPercent=0,gpuBusyMethod='BUSY',gpuTraceClockHz=640000000,gpuClockSource='TRACE')
assert check(x)['untested']==[]
for key,bad in [('journalRecords',1),('journalRevision',-1),('recoveryRehearsal','RESTORED'),('signer',digest),('apkSha256',cert),('release','PASS'),('api',32),('crossProfileActions',True),('visibleProfiles',False),('journal',None),
                ('schema',2),('manual',{}),('capabilities',{}),('disabled',[]),('scanMs',5000),
                ('elapsedMs',80000),('availableBytes',-1),('locked',0),('emulatorHint',None),
                ('shell',dict(base['shell'],gpuRequestedClockHz=True)),('shell',dict(base['shell'],gpuRequestedClockHz=3000000001)),('shell',dict(base['shell'],user=999)),('shell',dict(base['shell'],uid=0)),('shell',dict(base['shell'],atMs=1))]:
    x=dict(base);x[key]=bad
    try:result=check(x)
    except (ValueError,TypeError,KeyError):continue
    assert key=='journal' and 'recovery unresolved' in result['blockers']
x=deepcopy(base)
x['shell']['atMs']=10000
for name in wireless:x['capabilities'][name]['atMs']=10000
check(x)
for invalid in [True,None,-1,101,float('nan'),'0']:
    y=deepcopy(x);y['shell']['pressure']['IO_PSI']['someAvg10Percent']=invalid
    try:check(y)
    except ValueError:continue
    raise AssertionError('invalid pressure')
for name in wireless:
    y=deepcopy(x);y['capabilities'][name]['atMs']+=1
    try:check(y)
    except ValueError:continue
    raise AssertionError('mixed timestamps')
for key,value in [('scope','package'),('busyPercent',True),('busyPercent',101),('windowMs',249),('windowMs',2001)]:
    y=deepcopy(base);y['shell']['cpu'][key]=value
    try:check(y)
    except ValueError:continue
    raise AssertionError('bad CPU estimate')
for key,value in [('ramSignal','CRITICAL'),('visibleAppPssKiB',[1]*13),('osThresholdBytes',False)]:
    y=deepcopy(base);y[key]=value
    try:check(y)
    except ValueError:continue
    raise AssertionError('bad memory evidence')
series=dict(base,mainThreadCpuPercentOneCore=[0.04,0.06],sampleGraphicsKiB=[None,0,4],
            sampleWorkerCpuNs=[1,2,3],sampleRenderer=['SOFTWARE']*3,visibleAppPssKiB=[31000,31500,31800],monitorAtMs=[1000,11000,21000],
            appProcessCpuPercentOneCore=[0.1,0.2],monitorKind='QUICK',monitorState='COMPLETE')
check(series)
for key,value in [('monitorAtMs',[1,1,2]),('monitorAtMs',[1,2,70001]),('monitorKind','NONE'),
                  ('monitorState','EXPIRED'),('visibleAppPssKiB',[1,None,1]),('appProcessCpuPercentOneCore',[True,0]),
                  ('appProcessCpuPercentOneCore',[1]),('appProcessCpuPercentOneCore',[1,float('nan')])]:
    try:check(dict(series,**{key:value}))
    except ValueError:continue
    raise AssertionError('invalid monitor data')
for key,value in [('monitorAtMs',[1,2,3]),('mainThreadCpuPercentOneCore',[0,101]),
                  ('sampleRenderer',['SOFTWARE','HARDWARE','HARDWARE']),('sampleWorkerCpuNs',[1,False,3]),
                  ('sampleGraphicsKiB',[0,-1,2]),('mainThreadCpuPercentOneCore',[0])]:
    try:check(dict(series,**{key:value}))
    except ValueError:continue
    raise AssertionError('invalid cost evidence')
try:unique([('a',0),('a',1)])
except ValueError:pass
else:raise AssertionError('duplicate accepted')
print('PASS F17 release interlock, 20 manual failures, 23 missing capabilities and malformed controls')

probe=deepcopy(base)
row=dict(first='TOP',last='BACKGROUND',focusObserved=False,wouldClose=False,cpuStatus='UNKNOWN')
probe['shell']['appPreview']=row
check(probe)
for override in [dict(wouldClose=True),dict(pkg='private'),dict(oneCorePercent=0),dict(first='BAD'),dict(focusObserved=1)]:
    probe['shell']['appPreview']=dict(row,**override)
    try:check(probe)
    except ValueError:continue
    raise AssertionError(override)
probe['shell']['appPreview']=dict(row,cpuStatus='OBSERVED',oneCorePercent=0,windowMs=700,stableProcesses=1)
check(probe)
print('PASS preview redaction, blocked cleanup and unknown CPU controls')

from field_review import validate_comparison
unseen=dict(row,cpuPattern='INCOMPLETE',quality='HIDDEN',retried=False,middle='UNKNOWN',decision='PROTECTED')
known=dict(unseen,cpuPattern='BELOW',quality='ACTIVITY',cpuStatus='OBSERVED',firstMs=500,secondMs=1000,windowMs=1500,earlyPercent=4,
           latePercent=1,ticksInBoth=True,oneCorePercent=2,rssKiB=1,stableProcesses=2)
def group(rows):return dict(ranked=rows,closeCount=0,systemCpuPressure='UNKNOWN')
validate_comparison(group([known,unseen]))
for rows in [[dict(known,middle='ABSENT')],[dict(unseen,last='ABSENT',rssKiB=1)],
             [dict(unseen,quality='REVIEW')],[dict(unseen,quality='IDENTITY',partialPercent=1,partialMs=900)],
             [],[known]*4,[unseen,known]]+[[dict(known,**change)] for change in
        [dict(quality='NO_TICKS'),dict(retried=1),dict(partialPercent=2),dict(pkg='secret'),dict(firstMs=0),dict(oneCorePercent=3),dict(rssKiB=-1),dict(wouldClose=True),
         dict(ticksInBoth=False),dict(decision='INSUFFICIENT_EVIDENCE'),dict(stableProcesses=0)]]:
    try:validate_comparison(group(rows))
    except ValueError:continue
    raise AssertionError(rows)
print('PASS comparison weights, privacy, protective veto and missing data')

busy=dict(known,earlyPercent=8,latePercent=8,oneCorePercent=8,cpuPattern='TWO_OVERLAPS',
          systemFirstPercent=75,systemSecondPercent=75)
validate_comparison(group([busy]))
validate_comparison(group([dict(busy,systemFirstPercent=74,cpuPattern='ONE_OVERLAP')]))
for change in [dict(cpuPattern='BELOW'),dict(systemFirstPercent=74),dict(systemSecondPercent=101),
               dict(systemSecondPercent=True),dict(systemFirstPercent=None),dict(wouldClose=True)]:
    try:validate_comparison(group([dict(busy,**change)]))
    except ValueError:continue
    raise AssertionError(change)
print('PASS paired CPU thresholds, incomplete signals, redaction and no action')
