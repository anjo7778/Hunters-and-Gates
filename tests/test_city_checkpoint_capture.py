"""Evidence-archiving denial controls only, never Minecraft acceptance fixtures."""
from pathlib import Path
import importlib.util
import unittest
from unittest.mock import patch

ROOT=Path(__file__).parents[1]
def load(name,path):
    spec=importlib.util.spec_from_file_location(name,path);module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module);return module
M=load('checkpoint_capture',ROOT/'tools/capture_city_civilization_checkpoint.py')
F=load('placement_fixture',ROOT/'tests/test_city_civilization_evidence.py')
class NativeCheckpointCaptureTests(unittest.TestCase):
    def setUp(self):
        self.fixture=F.NativeCityEvidenceTests();self.fixture.setUp();self.addCleanup(self.fixture.doCleanups);self.fixture.verify()
        self.output=self.fixture.root/'fresh-evidence'
    def capture(self):return M.capture(self.fixture.result,self.fixture.world,self.output,'a'*40)
    def test_original_bytes_and_reader_survive_later_original_owner_changes(self):
        manifest=self.capture();self.assertEqual(5,len(manifest['files']))
        (self.fixture.world/'data/huntersgates_countries.dat').write_bytes(b'later independent native state')
        M.READER.verify(self.output/'city-civilization-native-result.json',self.output/'world','a'*40,False)
        with self.assertRaises(ValueError):M.READER.verify(self.fixture.result,self.fixture.world,'a'*40,False)
    def test_stale_or_failed_original_report_cannot_create_a_checkpoint(self):
        (self.fixture.world/'data/huntersgates_countries.dat').write_bytes(b'not the reported original owner')
        with self.assertRaises(ValueError):self.capture()
        self.assertFalse(self.output.exists())
    def test_existing_or_in_world_targets_are_never_overwritten(self):
        self.output.mkdir();(self.output/'keep').write_bytes(b'earlier evidence')
        with self.assertRaises(FileExistsError):self.capture()
        self.assertEqual(b'earlier evidence',(self.output/'keep').read_bytes())
        with self.assertRaises(ValueError):M.capture(self.fixture.result,self.fixture.world,self.fixture.world/'evidence','a'*40)
    def test_changed_original_during_capture_leaves_no_success_manifest(self):
        original=M.READER.verify;calls=0
        def verify(*args,**kwargs):
            nonlocal calls
            calls+=1
            if calls==2:(self.fixture.world/'data/huntersgates_countries.dat').write_bytes(b'changed during capture')
            return original(*args,**kwargs)
        with patch.object(M.READER,'verify',side_effect=verify),self.assertRaises(ValueError):self.capture()
        self.assertTrue(self.output.exists());self.assertFalse((self.output/'checkpoint-manifest.json').exists())
if __name__=='__main__':unittest.main()
