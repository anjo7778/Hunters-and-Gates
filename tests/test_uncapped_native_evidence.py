import sys
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from uncapped_native_evidence import MARKER, SOURCES, expected_methods, verify

class UncappedNativeCoverageTests(unittest.TestCase):
    def setUp(self):
        self.directory=tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root=Path(self.directory.name)
        marker=self.root/MARKER; marker.parent.mkdir(parents=True); marker.write_text('candidate')
        folder=self.root/'addon/src/gameTest/java/com/huntersandgates/test'; folder.mkdir(parents=True)
        for index,name in enumerate(SOURCES):
            (folder/(name+'.java')).write_text('@GameTest(template="formation_arena") public static void case'+str(index)+'(GameTestHelper h) {}')
        self.full=self.root/'full.xml'; self.absent=self.root/'absent.xml'
        self.methods=expected_methods(self.root)
        self.report(self.full); self.report(self.absent)
    def report(self,path,omit=None,duplicate=None,failure=None,namespace='huntersgates:formation_arena'):
        suite=ET.Element('testsuite')
        for name in self.methods:
            if name==omit: continue
            case=ET.SubElement(suite,'testcase',{'name':name,'classname':namespace})
            if name==failure: ET.SubElement(case,'failure',{'message':'actual native failure'})
            if name==duplicate: ET.SubElement(suite,'testcase',case.attrib)
        ET.ElementTree(suite).write(path)
    def test_requires_both_complete_profiles(self):
        self.assertEqual('pass',verify(self.root,self.full,self.absent)['status'])
        self.absent.unlink()
        self.assertEqual('fail',verify(self.root,self.full,self.absent)['status'])
    def test_missing_case_in_either_profile_is_not_a_pass(self):
        for path in [self.full,self.absent]:
            self.report(path,omit=self.methods[0])
            self.assertEqual('fail',verify(self.root,self.full,self.absent)['status'])
            self.report(path)
    def test_duplicate_failed_skipped_and_foreign_cases_are_not_a_pass(self):
        for option in [{'duplicate':self.methods[0]},{'failure':self.methods[0]},{'namespace':'minecraft:empty'}]:
            self.report(self.full,**option)
            self.assertEqual('fail',verify(self.root,self.full,self.absent)['status'])
        self.report(self.full)
        document=ET.parse(self.full); ET.SubElement(document.getroot()[0],'skipped'); document.write(self.full)
        self.assertEqual('fail',verify(self.root,self.full,self.absent)['status'])
    def test_new_regression_automatically_strengthens_coverage(self):
        path=self.root/'addon/src/gameTest/java/com/huntersandgates/test'/(SOURCES[0]+'.java')
        path.write_text(path.read_text()+'\n@GameTest(template="formation_arena") public static void addedRegression(GameTestHelper h) {}')
        result=verify(self.root,self.full,self.absent)
        self.assertEqual('fail',result['status'])
        self.assertIn('addedregression',result['profiles']['full']['missing'])
    def test_comments_cannot_invent_fixture_coverage(self):
        path=self.root/'addon/src/gameTest/java/com/huntersandgates/test'/(SOURCES[0]+'.java')
        path.write_text('// @GameTest(template="empty") public static void fake(GameTestHelper h) {}')
        self.assertEqual('fail',verify(self.root,self.full,self.absent)['status'])
    def test_missing_source_and_unknown_annotation_shape_fail(self):
        path=self.root/'addon/src/gameTest/java/com/huntersandgates/test'/(SOURCES[0]+'.java')
        path.write_text('@GameTestGenerator public static void unsupported() {}')
        self.assertEqual('fail',verify(self.root,self.full,self.absent)['status'])
        path.unlink()
        self.assertEqual('fail',verify(self.root,self.full,self.absent)['status'])
    def test_missing_component_is_not_applicable_to_older_trees(self):
        (self.root/MARKER).unlink()
        self.assertIsNone(verify(self.root,self.full,self.absent))

if __name__=='__main__': unittest.main()
