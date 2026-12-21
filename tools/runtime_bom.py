from pathlib import Path
import hashlib
import json
import re

def deps(variant):
    tree=Path('dist/'+variant+'_DEPENDENCIES.txt').read_text()
    return set(re.findall(r'--- ([\w.]+):([\w.-]+):([\d.]+)',tree))

expected={('org.conscrypt','conscrypt-android','2.5.3'),('org.bouncycastle','bcprov-jdk15to18','1.81')}
assert deps('RUNTIME')==deps('RELEASE')==expected
components=[]
for group,name,version in sorted(expected):
    folder=Path.home()/'.gradle/caches/modules-2/files-2.1'/group/name/version
    files=[p for p in folder.glob('*/*') if p.name in (f'{name}-{version}.jar',f'{name}-{version}.aar')]
    assert len(files)==1,(name,files)
    components.append(dict(type='library',group=group,name=name,version=version,
        purl=f'pkg:maven/{group}/{name}@{version}',
        hashes=[{'alg':'SHA-256','content':hashlib.sha256(files[0].read_bytes()).hexdigest()}]))
for name,version in [('libadb-android','c849886ebc6d48e7b46d967e78a6bb65c90c3b74'),('spake2-java','7615ddd680b990e14513ebb66eac4cb0dbf82464')]:
    components.append(dict(type='library',group='MuntashirAkon',name=name,version=version,purl=f'pkg:github/MuntashirAkon/{name}@{version}'))
rev=Path('build/wireless/native-revision').read_text().strip()
assert re.fullmatch('[0-9a-f]{40}',rev)
components.append(dict(type='library',group='MuntashirAkon',name='spake2-c',version=rev,purl=f'pkg:github/MuntashirAkon/spake2-c@{rev}'))
Path('dist/runtime.cdx.json').write_text(json.dumps(dict(bomFormat='CycloneDX',specVersion='1.5',
    version=1,components=components),indent=2)+'\n')
print('PASS five runtime components, identical debug and release coordinates')
