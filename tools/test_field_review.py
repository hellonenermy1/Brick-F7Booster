"""Synthetic rejection fixtures only. No phone qualification."""
from copy import deepcopy
from field_review import review,KEYS,CASES,DISABLED,PIN,unique
digest,cert='0'*64,'1'*64
base=dict(visibleProfiles=2,crossProfileActions=False,schema=1,phase='F6',version=10019,app='com.brick.f7booster.meter',release='BLOCKED',
          firmwareHash='2'*64,apkSha256=digest,signer=cert,disabled=list(DISABLED),brand='POCO',model='fixture',
          incremental=PIN,api=35,emulatorHint=False,interactive=True,locked=False,charging=False,interrupted=False,
          lowMemory=False,thermal='NORMAL',journal='EMPTY',availableBytes=2000000000,totalBytes=8000000000,
          elapsedMs=70000,storageAvailable=9000000000,capturedUtcMs=1,scanMs=10,
          capabilities={k:dict(status='SUPPORTED',atMs=69999,reason='fixture') for k in KEYS},
          manual=dict.fromkeys(CASES,'Observed OK'),shell=dict(uid=2000,user=0,transport='loopback-tls',atMs=69999,
          sources=dict.fromkeys('SHELL_UID CPU_PSI MEMORY_PSI IO_PSI MEMORY'.split(),'SUPPORTED')))
wireless=set('WIRELESS_ADB ADB_TRANSPORT SHELL_UID CPU_PSI MEMORY_PSI IO_PSI'.split())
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
for key,bad in [('signer',digest),('apkSha256',cert),('release','PASS'),('api',32),('crossProfileActions',True),('visibleProfiles',False),('journal',None),
                ('schema',2),('manual',{}),('capabilities',{}),('disabled',[]),('scanMs',5000),
                ('elapsedMs',80000),('availableBytes',-1),('locked',0),('emulatorHint',None),
                ('shell',dict(base['shell'],user=999)),('shell',dict(base['shell'],uid=0)),('shell',dict(base['shell'],atMs=1))]:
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
try:unique([('a',0),('a',1)])
except ValueError:pass
else:raise AssertionError('duplicate accepted')
print('PASS F6 release interlock, 20 manual failures, 23 missing capabilities and malformed controls')
