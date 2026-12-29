"""Assemble only after source, APK and both emulator result sets are verified."""
import hashlib
import json
import os
import pathlib
import re
import shutil
import zipfile

root = pathlib.Path(__file__).resolve().parents[1]
collected = root / 'collected'
build = collected / 'phase-f-diagnostics-and-reports' / 'dist'
expected = os.environ['GITHUB_SHA']
assert (build / 'SOURCE_COMMIT.txt').read_text().strip() == expected
build_log = (build / 'BUILD_LOG.txt').read_text()
assert 'PASS: 2188 assertions' in build_log
assert "PASS F17 release interlock" in build_log
assert "PASS native gaming control checks" in build_log
assert "PASS paired CPU thresholds" in build_log
assert 'PASS Phase D 1028 scheduler checks' in build_log
assert 'PASS paired frame arithmetic' in build_log
assert "PASS Phase C 288 checks including 35 journal interruptions" in build_log
assert "PASS disposable restriction scope" in build_log
assert build_log.count('Ran 5 tests')==2
assert 'PASS 1 fullscreen control and 24 window vetoes' in build_log
assert 'PASS duplicate, frozen and low sample controls' in build_log
assert '13 host control-flow cases passed' in build_log
assert 'PASS nine counter denials and idle control' in build_log
assert 'PASS 1 positive and 16 Java bridge denials' in build_log
assert 'PASS 1 identity control and 5 malformed or inconsistent inputs' in build_log
assert 'PASS 500 rounds, 4000 competing submissions' in build_log
assert '64 source paragraphs retained and explicitly scoped' in build_log
for line in (build / 'SHA256SUMS').read_text().splitlines():
    digest, name = line.split(maxsplit=1)
    assert hashlib.sha256((build / pathlib.Path(name).name).read_bytes()).hexdigest() == digest
with zipfile.ZipFile(build / 'PhaseF-Exact-Source.zip') as source:
    assert source.testzip() is None
    for name in source.namelist():
        assert not name.startswith('/') and '..' not in pathlib.PurePosixPath(name).parts
        if not name.endswith('/'):
            assert (root / name).read_bytes() == source.read(name), name
assert "PASS disposable signer continuity" in (build/"SIGNING_TEST.txt").read_text()
for version in (2,3):
    assert f"Verified using v{version} scheme (APK Signature Scheme v{version}): true" in (build/"SIGNING_TEST.txt").read_text()
assert len(json.loads((build/"runtime.cdx.json").read_text())["components"])==4
results = {}
for api in (33, 35):
    reports = collected / f'phase-f-android-smoke-reports-api-{api}'
    gpu_trace=next(reports.rglob("gpu-trace.txt")).read_text().strip()
    assert gpu_trace.startswith("PASS Perfetto query"),gpu_trace
    print(api,gpu_trace)
    installed = list(reports.rglob('installed-apk.sha256'))
    assert len(installed) == 1
    installed_digest = installed[0].read_text().split()[0]
    assert installed_digest == hashlib.sha256((build / 'Brick-F7Booster-PhaseF-CadenceGPU.apk').read_bytes()).hexdigest()
    results[str(api)] = {'installed_apk_sha256': installed_digest}
    probe=json.loads(next(reports.rglob("disposable.json")).read_text())
    assert probe["attempted"] and probe["accepted"] and probe["foreground_refused"] and probe["elapsed_ms"]<5000
    assert probe["effect"]=="original process absent twice" and probe["apk_sha256"]==hashlib.sha256((build/"PhaseF17-AndroidTest.apk").read_bytes()).hexdigest()
    assert probe["policy"]=="InitialCleanup fixture only" and "pressure" not in probe["simulated"]
    assert not probe['idle']['attempted'] and probe['idle']['decision']=='IDLE_BLOCKED'
    assert len(probe['readings'])==len(probe['idle']['readings'])==2
    for line in probe['readings']:
        pid,start,end,cpu,cores,free,quiet,safe=map(int,line.split())
        assert pid==probe['pid'] and cores==2 and quiet==safe==1 and free>=858993460
        assert 250<=end-start<=750 and (cpu-20)*100/(end-start)>=8
    assert len(probe['pressure'])==2
    for raw in probe['pressure']:
        dt,idle=map(int,raw.split())
        assert 10<=dt<=150 and 100*(1-(idle+2)/(2*(dt-1)))>=75
    assert probe["sample_ms"][1]-probe["sample_ms"][0]>=100 and probe["sample_ms"][0]>=100
    assert len(probe["post"])==2 and probe["post"][0]["at_ms"]<probe["post"][1]["at_ms"]<=probe["elapsed_ms"]
    assert all(x["rows"]>=10 and x["original_absent"] and x["uid_absent"] for x in probe["post"])
    assert ("Signer #1 certificate SHA-256 digest: "+probe["signer"]) in (build/"APK_SIGNATURE.txt").read_text().splitlines()
    assert probe["windows"]["exclusive_control"]
    controls=json.loads(next(reports.rglob("window-controls.json")).read_text())
    assert controls["normal"]["exclusive_control"] and controls["restored"]["exclusive_control"]
    assert not controls["shade"]["focused"] and not controls["shade"]["exclusive_control"]
    assert controls["pip"]["focused"] and "pinned" in controls["pip"]["modes"] and not controls["pip"]["exclusive_control"]
    results[str(api)]["window_controls"]=controls
    results[str(api)]["disposable"]=probe
    import field_review
    control=field_review.read(next(reports.rglob('field-control.json')),65536)
    assert control['api']==api and control['emulatorHint'] and 'shell' not in control
    decision=field_review.review(control,installed_digest,probe['signer'])
    assert decision['release']=='BLOCKED' and len(decision['untested'])==20 and not decision['mutations']
    results[str(api)]['field_control']=decision
    from restriction_probe import CLEAR, IGNORE, TARGET
    record=json.loads(next(reports.rglob('restriction.json')).read_text())
    assert record['target']['package']==TARGET and record['target']['apk']==probe['apk_sha256']
    assert record['target']['signer']==probe['signer'] and record['target']['uid']==probe['uid']
    history=record['history']
    assert record['api']==str(api) and record['original']==CLEAR
    if api==35:
        assert record['attempted'] is False and record['reason']=='exact restoration unqualified'
        assert len(history)==1 and history[0]['phase']=='DISABLED' and history[0]['observed']==CLEAR
    else:
        assert api==33 and record['attempted'] is True
        assert [x['phase'] for x in history]==['PREPARED','APPLYING','APPLIED_VERIFIED','RESTORE_PENDING','RESTORED_VERIFIED']
        assert [x['observed'] for x in history]==[CLEAR,CLEAR,IGNORE,IGNORE,CLEAR]
        assert history[2]['pid']!=history[3]['pid'] and record['windows']['exclusive_control']
    results[str(api)]['restriction']=record
    import statistics
    raw=next(reports.rglob('adaptive.txt')).read_text()
    costs=[list(map(int,row.split(','))) for row in re.findall(r'^INSTRUMENTATION_STATUS: f7_cost=([0-9,-]+)$',raw,re.M)]
    assert len(costs)==10
    for k,(pair,pos,on,wall,cpu,pss,heat) in enumerate(costs):
        assert (pair,pos)==divmod(k,2) and on==(pair+pos)%2
        assert 0<=wall<5000000000 and cpu>=-1 and (pss==-1 or on and pss>0)
    pairs=[sorted(costs[k:k+2],key=lambda x:x[2]) for k in range(0,10,2)]
    results[str(api)]['sampler']={'rows':costs,'median_wall_delta_ns':statistics.median(b[3]-a[3] for a,b in pairs),
        'median_cpu_delta_ns':statistics.median(b[4]-a[4] for a,b in pairs) if all(x[4]>=0 for x in costs) else None}
    for name, count in [("field", 63), ("guard", 11), ("assessment", 11), ("rehearsal", 8), ("orbit", 5), ("play", 11), ("apex", 24), ("gpu", 15), ("library", 4), ("adaptive", 3), ('diagnostics', 12), ('interruptions', 3), ('boundary', 4), ('review', 3), ('window', 2), ('before-process-death', 1), ('after-process-death', 1)]:
        matches = list(reports.rglob(name + '.txt'))
        assert len(matches) == 1, (api, name, matches)
        text = matches[0].read_text()
        assert 'FAILURES!!!' not in text and 'INSTRUMENTATION_FAILED' not in text
        assert re.search(r'OK \(' + str(count) + r' tests?\)', text), (api, name)
        assert 'INSTRUMENTATION_CODE: -1' in text
        results[str(api)][name] = {'executed_tests': count, 'sha256': hashlib.sha256(matches[0].read_bytes()).hexdigest()}
output = root / 'final-package'
output.mkdir(exist_ok=True)
for file in build.iterdir():
    if file.is_file():
        shutil.copy2(file, output / file.name)
flat_hashes=[]
for line in (build / 'SHA256SUMS').read_text().splitlines():
    digest,name=line.split(maxsplit=1); flat_hashes.append(digest+'  '+pathlib.Path(name).name)
(output / 'SHA256SUMS').write_text('\n'.join(flat_hashes)+'\n')
for name in ["PHASE_F.md"]:
    shutil.copy2(root / 'docs/phase-f' / name, output / name)
for tool in ("field_review.py","paired_frames.py"):
    shutil.copy2(root / "tools" / tool,output / tool)
shutil.copytree(collected, output / 'ci-reports', dirs_exist_ok=True)
(output / 'VERIFIED_RESULTS.json').write_text(json.dumps({
    'source_commit': expected,
    'workflow_run': os.environ['GITHUB_RUN_ID'],
    'scope': 'Phase F17 read-only field preflight; no real F7/wireless qualification or enabled mutations',
    'jvm_assertions': 2188,
    'restriction_checks': 288,
    'manifest_test_methods': 5,
    'probe_test_methods': 5,
    'master_sections': 19,
    'master_findings': 24,
    'master_source_paragraphs': 64,
    'android_instrumentation': results,
    'same_apk_bytes_tested_on_both_emulators': True,
}, indent=2) + '\n')
hashes = []
for file in sorted(output.rglob('*')):
    if file.is_file() and file.name != 'PACKAGE_SHA256SUMS':
        hashes.append(hashlib.sha256(file.read_bytes()).hexdigest() + '  ' + str(file.relative_to(output)))
(output / 'PACKAGE_SHA256SUMS').write_text('\n'.join(hashes) + '\n')
bundle = root / 'Brick-F7Booster-PhaseF17-Verified-Package.zip'
with zipfile.ZipFile(bundle, 'w', zipfile.ZIP_DEFLATED) as archive:
    for file in sorted(output.rglob('*')):
        if file.is_file():
            archive.write(file, file.relative_to(output))
with zipfile.ZipFile(bundle) as archive:
    assert archive.testzip() is None
# Derive the display count from the same verified suites as the evidence file.
for api, evidence in results.items():
    count = sum(item["executed_tests"] for item in evidence.values()
                if isinstance(item, dict) and "executed_tests" in item)
    print(f"PASS API {api} · {count} Android instrumentation tests")
print("PASS exact source and APK hashes and complete final ZIP")
print('SHA256', hashlib.sha256(bundle.read_bytes()).hexdigest())
