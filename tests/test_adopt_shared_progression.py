from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import adopt_shared_progression as tool


class AdoptionOperatorTests(unittest.TestCase):
    def setUp(self):
        self.temporary=tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root=Path(self.temporary.name)
        self.world=self.root/'closed-test-world'
        (self.world/'data').mkdir(parents=True)
        (self.world/'session.lock').write_bytes(b'123')
        (self.world/'level.dat').write_bytes(b'opaque native world')
        (self.world/'data'/'policy.dat').write_bytes(b'opaque original policy')
        self.backup=self.root/'complete-backup'

    def test_default_is_read_only_and_does_not_create_a_backup(self):
        calls=[]
        def native(*args):
            calls.append(args)
            return {'status':'PREFLIGHT_ONLY'}
        self.assertEqual(tool.adopt(self.world,self.backup,invoke=native),{'status':'PREFLIGHT_ONLY'})
        self.assertEqual(calls,[(self.world,None,False)])
        self.assertFalse(self.backup.exists())

    def test_apply_makes_a_complete_verified_backup_before_native_write(self):
        def native(world,backup,apply):
            if not apply: return {'status':'PREFLIGHT_ONLY'}
            self.assertEqual(tool.world_backup.verify(backup),tool.world_backup.describe(world,source=True))
            return {'status':'ADOPTED_FOR_NEXT_START'}
        self.assertEqual(tool.adopt(self.world,self.backup,True,invoke=native)['status'],'ADOPTED_FOR_NEXT_START')
        self.assertEqual((self.world/'data'/'policy.dat').read_bytes(),b'opaque original policy')

    def test_missing_backup_and_failed_preflight_never_reach_apply(self):
        calls=[]
        def native(world,backup,apply):
            calls.append(apply)
            return {'status':'PREFLIGHT_ONLY'}
        with self.assertRaises(tool.world_backup.BackupError):
            tool.adopt(self.world,None,True,invoke=native)
        self.assertEqual(calls,[False])
        with self.assertRaises(tool.world_backup.BackupError):
            tool.adopt(self.world,self.backup,True,invoke=lambda *args:{'status':'UNSUPPORTED_VERSION'})
        self.assertFalse(self.backup.exists())

    def test_corrupt_existing_backup_cannot_be_reused_or_overwritten(self):
        tool.world_backup.create(self.world,self.backup)
        (self.backup/'world'/'data'/'policy.dat').write_bytes(b'tampered')
        calls=[]
        def native(world,backup,apply):
            calls.append(apply)
            return {'status':'PREFLIGHT_ONLY'}
        with self.assertRaises(tool.world_backup.BackupError):
            tool.adopt(self.world,self.backup,True,invoke=native)
        self.assertEqual(calls,[False])
        self.assertEqual((self.backup/'world'/'data'/'policy.dat').read_bytes(),b'tampered')

    def test_native_refusal_retains_the_complete_backup_and_source(self):
        def native(world,backup,apply):
            if apply: raise tool.world_backup.BackupError('Native recheck refused changed source')
            return {'status':'PREFLIGHT_ONLY'}
        with self.assertRaises(tool.world_backup.BackupError):
            tool.adopt(self.world,self.backup,True,invoke=native)
        tool.world_backup.verify(self.backup)
        self.assertEqual((self.world/'data'/'policy.dat').read_bytes(),b'opaque original policy')

    def test_repeat_adoption_never_creates_or_rewrites_backup(self):
        calls=[]
        def native(*args):
            calls.append(args)
            return {'status':'ALREADY_ADOPTED'}
        self.assertEqual(tool.adopt(self.world,self.backup,True,invoke=native)['status'],'ALREADY_ADOPTED')
        self.assertEqual(calls,[(self.world,None,False)])
        self.assertFalse(self.backup.exists())

    def test_native_invocation_requires_exactly_one_success_receipt(self):
        from subprocess import CompletedProcess
        for stdout,code in [('BUILD SUCCESSFUL',0),(tool.MARKER+'{}\n'+tool.MARKER+'{}',0),(tool.MARKER+'{}',1)]:
            with self.subTest(stdout=stdout,code=code),patch.object(tool.subprocess,'run',return_value=CompletedProcess([],code,stdout,'')):
                with self.assertRaises(tool.world_backup.BackupError):
                    tool.native(self.world,None,False,java='java')


if __name__=='__main__': unittest.main()
