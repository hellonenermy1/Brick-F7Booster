"""The host probe must fail closed before sending a background request."""
import os
from unittest import TestCase, main
from unittest.mock import patch
import disposable_probe as probe

class ProbeTests(TestCase):
    def test_no_consent(self):
        with patch.dict(os.environ, {}, clear=True), patch.object(probe,'adb') as adb:
            with self.assertRaises(RuntimeError):
                probe.main()
            adb.assert_not_called()

    def test_mismatched_target(self):
        with patch.dict(os.environ,dict(GITHUB_ACTIONS='true',F7_TEST_ONCE='other.app')), patch.object(probe,'adb') as adb:
            with self.assertRaises(RuntimeError):
                probe.main()
            adb.assert_not_called()

    def test_physical_device_or_root(self):
        for values in [['0'], ['1','0'], ['1','2000','10']]:
            with patch.dict(os.environ,dict(GITHUB_ACTIONS='true',F7_TEST_ONCE=probe.TARGET)), patch.object(probe,'shell',side_effect=values):
                with self.assertRaises(RuntimeError):
                    probe.main()

    def test_fail_closed_state(self):
        self.assertTrue(probe.cached('18 (CACHED_RECENT)'))
        self.assertFalse(probe.cached('18 (CACHED_EMPTY)'))
        self.assertFalse(probe.cached('18 (CACHED_RECENT) trailing'))
        for value in ['', '2 (TOP)', '5 (FOREGROUND_SERVICE)', '16', '19 (TOP)',
                      '16 (CACHED_ACTIVITY)\n2 (TOP)', 'bad', '20 (NONEXISTENT)']:
            self.assertFalse(probe.cached(value))

    def test_multi_process_or_malformed(self):
        for values in [['1 2'], ['1','2 (changed) S'], ['1','1 (bad)']]:
            with patch.object(probe,'shell',side_effect=values), self.assertRaises((RuntimeError,IndexError,ValueError)):
                probe.process()

if __name__=='__main__':
    main()
