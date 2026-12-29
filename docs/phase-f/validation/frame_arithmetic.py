import sys,random,math,subprocess
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'tools'))
import paired_frames
rng=random.Random(17)
cases=[]
expected=[]
for i in range(5000):
 w=[[rng.randint(2000000,46000000) for j in range(rng.randint(100,125))] for k in range(rng.randint(1,3))]
 cases.append(';'.join(','.join(map(str,x)) for x in w))
 a=sum(w,[])
 # Arithmetic fixture only. This input is never used as field evidence.
 r=paired_frames.frames(dict(source='game-native',verified=True,interval_ms=[n/1e6 for n in a],jank=None,dropped=None))
 expected.append([r[k] for k in ('fps','median','p95','p99','low1')]+[sum(n>33333333 for n in a)])
result=subprocess.check_output(['java','-cp','.','com.brick.f7booster.Test'],text=True,input='\n'.join(cases)+'\n').splitlines()
assert len(result)==len(cases)
for idx,line in enumerate(result):
 vals=list(map(float,line.split()))
 assert len(vals)==6 and all(math.isclose(x,y,rel_tol=1e-10) for x,y in zip(vals,expected[idx])),idx
print('Cross-check passed',len(cases))
