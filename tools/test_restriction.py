"""Negative controls for the disposable CI host. No ADB is launched."""
from pathlib import Path
import json
import tempfile
from unittest.mock import patch
import restriction_probe as probe

def rejected(fn):
    try:
        fn()
    except (RuntimeError, ValueError, OSError):
        return
    raise AssertionError('unexpected success')

fake = {'uid':'10010'}
with patch.object(probe, 'identity', return_value=fake), patch.object(probe, 'shell') as shell:
    for invalid in ('', 'allow', 'No operations.', 'Default mode: allow', 'default',
                    'Uid mode: '+probe.IGNORE, probe.IGNORE+'\n'+probe.IGNORE, 'x'*4097,
                    probe.OP+': allow', probe.OP+': deny', probe.OP+': default', '拒绝'):
        for pair in ((invalid,probe.CLEAR),(probe.CLEAR,invalid)):
            shell.side_effect=pair
            rejected(lambda:probe.read(fake))
    shell.side_effect=[probe.CLEAR,probe.IGNORE]
    assert probe.read(fake)==probe.IGNORE
    shell.reset_mock()
    rejected(lambda:probe.read({'uid':'10011'}))
    shell.assert_not_called()

with tempfile.TemporaryDirectory() as tmp, patch.object(probe,'LOG',Path(tmp)/'test.json'), \
     patch.object(probe,'shell',return_value='') as shell, patch.object(probe,'read') as read:
    shell.return_value='35'
    read.return_value=probe.CLEAR
    with patch.object(probe, 'identity',return_value=fake):
        probe.apply()
    shell.assert_called_once_with('getprop','ro.build.version.sdk')
    assert json.loads(probe.LOG.read_bytes())['attempted'] is False
    shell.reset_mock()
    assert probe.qualified('33',probe.CLEAR)
    for api in ('32','34','35','36','',None):
        assert not probe.qualified(api,probe.CLEAR)
    for mode in ('allow',probe.IGNORE,probe.OP+': allow',None):
        assert not probe.qualified('33',mode)
    def prepare(phase):
        record=dict(schema=1,api='33',attempted=True,original=probe.CLEAR,expected=probe.CLEAR,requested=probe.IGNORE,target=fake,history=[])
        probe.save(record,phase,probe.CLEAR)
    shell.side_effect=lambda *args: '33' if args[0]=='getprop' else ''
    prepare('PREPARED')
    read.side_effect=[probe.IGNORE]
    rejected(probe.recover)
    prepare('APPLYING')
    read.side_effect=[probe.CLEAR,probe.CLEAR]
    probe.recover()
    assert json.loads(probe.LOG.read_bytes())['history'][-1]['phase']=='RESTORED_VERIFIED'
    rejected(probe.recover)
    prepare('APPLIED_VERIFIED')
    read.side_effect=[probe.IGNORE,probe.CLEAR]
    rejected(probe.recover)
    assert all(call.args[0]=='getprop' for call in shell.call_args_list)
    shell.reset_mock()
    prepare('RESTORE_PENDING')
    read.side_effect=[probe.IGNORE,probe.IGNORE,probe.CLEAR]
    probe.recover()
    assert [call.args for call in shell.call_args_list if call.args[0]!='getprop']==[
        ('cmd','appops','set','--user','0',probe.TARGET,probe.OP,'allow')]
    probe.LOG.write_text('{')
    rejected(probe.recover)
    with patch('os.fsync',side_effect=OSError('disk full')):
        rejected(lambda:prepare('PREPARED'))
    assert probe.LOG.read_text()=='{'
print('PASS disposable restriction scope, identity, conflict, replay and storage controls')
