from pathlib import Path
import hashlib
import json
import re

def deps(variant):
    tree=Path('dist/'+variant+'_DEPENDENCIES.txt').read_text()
    return set(re.findall(r'--- ([\w.]+):([\w.-]+):([\d.]+)',tree))

expected={('androidx.annotation','annotation','1.3.0')}
expected.update(('dev.rikka.shizuku',name,'13.1.5') for name in ('api','provider','aidl','shared'))
assert deps('RUNTIME')==deps('RELEASE')==expected
components=[]
for group,name,version in sorted(expected):
    folder=Path.home()/'.gradle/caches/modules-2/files-2.1'/group/name/version
    files=[p for p in folder.glob('*/*') if p.name in (f'{name}-{version}.jar',f'{name}-{version}.aar')]
    assert len(files)==1,(name,files)
    components.append(dict(type='library',group=group,name=name,version=version,
        purl=f'pkg:maven/{group}/{name}@{version}',
        hashes=[{'alg':'SHA-256','content':hashlib.sha256(files[0].read_bytes()).hexdigest()}]))
Path('dist/runtime.cdx.json').write_text(json.dumps(dict(bomFormat='CycloneDX',specVersion='1.5',
    version=1,components=components),indent=2)+'\n')
print('PASS five runtime components, identical debug and release coordinates')
