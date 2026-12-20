"""CI-only capability test. Never accepts an operator-selected package or mode."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import time
import uuid

from disposable_probe import APP, TARGET, REPORT, adb, shell, require, installation, identities, state, cached, process
import window_check

OP = 'RUN_ANY_IN_BACKGROUND'
CLEAR = 'No operations.\nDefault mode: allow'
IGNORE = OP + ': ignore'
LOG = REPORT.parent / 'restriction.json'


def identity():
    require(os.getenv('GITHUB_ACTIONS') == 'true' and os.getenv('F7_RESTRICT_ONCE') == TARGET,
            'separate disposable test consent required')
    require(shell('getprop','ro.kernel.qemu') == '1' and shell('id','-u') == '2000'
            and shell('am','get-current-user') == '0', 'test emulator only')
    path, uid = installation()
    proof = identities()
    digest = hashlib.sha256(adb('exec-out','cat',path)).hexdigest()
    apk = Path('app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
    require(uid == proof[2] and hashlib.sha256(apk.read_bytes()).hexdigest() == digest, 'fixture changed')
    return dict(user=0, package=TARGET, uid=uid, signer=proof[4], installed=proof[3],
                apk=digest, path=path, boot=shell('cat','/proc/sys/kernel/random/boot_id'))


def read(target):
    require(identity() == target, 'identity mismatch')
    uid = shell('cmd','appops','get','--user','0',target['uid'],OP)
    package = shell('cmd','appops','get','--user','0',TARGET,OP)
    print('fixture AppOps', repr(uid[:160]), repr(package[:160]), flush=True)
    require(uid == CLEAR and package in (CLEAR, IGNORE), 'unknown scope or mode')
    return package


def save(record, phase, observed):
    record['history'].append(dict(phase=phase, observed=observed, ns=time.monotonic_ns(), pid=os.getpid()))
    raw = json.dumps(record, sort_keys=True, indent=2).encode()
    temp = LOG.with_suffix('.tmp')
    with temp.open('xb') as f:
        f.write(raw)
        f.flush()
        os.fsync(f.fileno())
    temp.replace(LOG)
    fd = os.open(LOG.parent, os.O_DIRECTORY)
    try:
        os.fsync(fd)
    finally:
        os.close(fd)
    require(LOG.read_bytes() == raw, 'journal readback')


def apply():
    require(not LOG.exists(), 'prior transaction')
    target = identity()
    require(read(target) == CLEAR, 'original unsupported')
    shell('am','start','-W','--user','0','-n',TARGET+'/com.brick.f7booster.CacheFixtureActivity')
    key = process()
    shell('am','start','-W','--user','0','-n',APP+'/com.brick.f7booster.MainActivity')
    time.sleep(2)
    windows = window_check.observe(shell, APP)
    require(windows['exclusive_control'], 'window veto')
    record = dict(schema=1, session=str(uuid.uuid4()), tx=str(uuid.uuid4()), target=target,
                  original=CLEAR, expected=CLEAR, requested=IGNORE, windows=windows,
                  purpose='disposable capability only', benefit='unmeasured', history=[])
    save(record, 'PREPARED', CLEAR)
    save(record, 'APPLYING', CLEAR)
    require(read(target) == CLEAR and process() == key and cached(state(target['uid'])), 'preflight changed')
    require(shell('cmd','appops','set','--user','0',TARGET,OP,'ignore') == '', 'apply response')
    require(read(target) == IGNORE, 'apply readback')
    save(record, 'APPLIED_VERIFIED', IGNORE)
    os._exit(73)  # no in-process cleanup, recovery must reopen durable evidence


def recover():
    record = json.loads(LOG.read_bytes())
    require(record['schema'] == 1 and record['original'] == record['expected'] == CLEAR
            and record['requested'] == IGNORE and record['history'][-1]['phase'] in
            ('PREPARED','APPLYING','APPLIED_VERIFIED','RESTORE_PENDING'), 'review required')
    target = record['target']
    current = read(target)
    require(current == CLEAR or record['history'][-1]['phase'] != 'PREPARED', 'external conflict')
    save(record, 'RESTORE_PENDING', current)
    if current == IGNORE:
        require(read(target) == IGNORE, 'conflict')
        require(shell('cmd','appops','set','--user','0',TARGET,OP,'allow') == '', 'restore response')
    require(read(target) == CLEAR, 'original not restored')
    save(record, 'RESTORED_VERIFIED', CLEAR)


if __name__ == '__main__':
    if sys.argv[1:] == ['apply']:
        apply()
    else:
        require(not LOG.exists(), 'unresolved journal')
        try:
            result = subprocess.run([sys.executable,__file__,'apply'], timeout=50, check=False)
        finally:
            if LOG.exists():
                recover()
        require(result.returncode == 73, 'expected interrupted worker')
