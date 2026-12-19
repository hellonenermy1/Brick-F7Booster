import subprocess, os,sys, tempfile
from pathlib import Path
import disposable_probe as probe
base=['10001','1','10002','2','a'*64,'10002','333','789','150','350','18 (CACHED_RECENT)','18 (CACHED_RECENT)',probe.TARGET]
def run(values):
 return subprocess.run(['java','-cp',sys.argv[1],'f7.core.FixturePolicy',*values],capture_output=True,text=True,timeout=4)
r=run(base)
assert r.returncode==0 and r.stdout.strip()=='FIXTURE_ONLY 10002 333 789'
cases=[(0,'10002'),(1,'0'),(2,'2000'),(3,'0'),(4,'bad'),(5,'10003'),(6,'0'),(7,'-1'),(8,'99'),(9,'249'),(9,'5000'),(9,'2300'),(10,'2 (TOP)'),(11,'5 (FOREGROUND_SERVICE)'),(11,'18 (CACHED_EMPTY)'),(12,probe.APP)]
for i,val in cases:
 row=base.copy()
 row[i]=val
 r=run(row)
 assert r.returncode!=0 and 'FIXTURE_ONLY' not in r.stdout,(i,val)
print('PASS 1 positive and',len(cases),'Java bridge denials')
with tempfile.TemporaryDirectory() as d:
 os.chdir(d)
 Path('prebuilt/dist').mkdir(parents=True)
 Path('prebuilt/dist/APK_SIGNATURE.txt').write_text('Signer #1 certificate SHA-256 digest: '+'a'*64+'\n')
 probe.REPORT=Path('fixture.json')
 line='INSTRUMENTATION_STATUS: f7_fixture='+','.join(base[:5])+'\n'
 Path('boundary.txt').write_text(line)
 assert list(probe.identities())==base[:5]
 for text in ['',line*2,line.replace('10002','10001'),line.replace('a'*64,'b'*64),line.rstrip()+' !']:
  Path('boundary.txt').write_text(text)
  try:probe.identities()
  except RuntimeError:pass
  else:raise AssertionError()
 print('PASS 1 identity control and 5 malformed or inconsistent inputs')
