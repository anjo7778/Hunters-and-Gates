"""Synthetic parser controls only; these fixtures never count as native Minecraft evidence."""
import importlib.util,json,tempfile,unittest,copy
from pathlib import Path
SPEC=importlib.util.spec_from_file_location('native_input_reader',Path(__file__).parents[1]/'tools/verify_native_terrain_inputs.py');M=importlib.util.module_from_spec(SPEC);SPEC.loader.exec_module(M)
class NativeInputEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup);root=Path(self.tmp.name);self.xml=root/'result.xml';self.report=root/'input.json'
        self.xml.write_text('<testsuite>'+''.join('<testcase name="'+name+'"/>' for name in sorted(M.EXPECTED))+'</testsuite>',encoding='utf-8')
        self.data=dict(schema=1,scope='native_input_comparison_only',source='a'*40,projection='mercator',requested_projection='mercator',world_scale=30,native_tellus='0.8.4',native_cityworld='7.3.1+hg.civilization.2',serial_survey='b'*64,prepared_survey='b'*64,serial_requests=9,prepared_requests=9,serial_coordinates=9,prepared_coordinates=9,serial_columns=9,prepared_columns=9,serial_base_calls=0,prepared_base_calls=0,loaded_before=20,loaded_after=20)
        self.wrapper=root/'native-terrain-wrapper-result.json'
        self.wrapper_data=dict(schema=1,scope='actual_construction_wrapper_input_comparison_only',source='a'*40,projection='mercator',original_survey='b'*64,paired_survey='b'*64,original_requests=9,paired_requests=9,original_coordinates=9,paired_coordinates=9,paired_columns=9,original_wrapper_calls=18,paired_base_calls=0,loaded_before=20,loaded_after=20)
    def check(self):
        self.wrapper.write_text(json.dumps(self.wrapper_data),encoding='utf-8')
        self.report.write_text(json.dumps(self.data),encoding='utf-8');return M.verify(self.xml,self.report,'a'*40,'mercator')
    def test_complete_source_scoped_parser_fixture(self):self.check()
    def test_wrong_source_scope_projection_or_native_version_cannot_pass(self):
        for key,value in [('source','c'*40),('scope','full_city_acceptance'),('projection','legacy'),('requested_projection','legacy'),('native_tellus','0.8.3'),('native_cityworld','7.3.1'),('world_scale',True),('world_scale',float('nan')),('schema',True)]:
            original=self.data;self.data=copy.deepcopy(original);self.data[key]=value
            try:
                with self.subTest(key=key),self.assertRaises(ValueError):self.check()
            finally:self.data=original
    def test_missing_duplicate_skipped_and_failed_native_cases_cannot_pass(self):
        original=self.xml.read_text(encoding='utf-8')
        for altered in [original.replace(sorted(M.EXPECTED)[0],sorted(M.EXPECTED)[1]),original.replace('<testcase','<wrongcase',1),original.replace('/>','><failure/></testcase>',1),original.replace('/>','><skipped/></testcase>',1),original.replace('</testsuite>','<testcase name="extra"/></testsuite>')]:
            self.xml.write_text(altered,encoding='utf-8')
            with self.assertRaises(ValueError):self.check()
        self.xml.write_text(original,encoding='utf-8')
    def test_changed_native_decisions_or_extra_reads_cannot_pass(self):
        for key,value in [('prepared_survey','c'*64),('prepared_requests',10),('prepared_coordinates',True),('prepared_columns',18),('serial_columns',0),('prepared_base_calls',2),('loaded_after',21),('loaded_before',True)]:
            original=self.data;self.data=copy.deepcopy(original);self.data[key]=value
            try:
                with self.subTest(key=key),self.assertRaises(ValueError):self.check()
            finally:self.data=original

    def test_actual_wrapper_cannot_be_bypassed_or_change_geometry_or_reads(self):
        for key,value in [('source','c'*40),('scope','full_city_acceptance'),('projection','legacy'),('paired_survey','c'*64),('original_wrapper_calls',9),('original_wrapper_calls',True),('paired_columns',18),('paired_base_calls',1),('paired_coordinates',True),('loaded_after',21),('loaded_before',True)]:
            original=self.wrapper_data;self.wrapper_data=copy.deepcopy(original);self.wrapper_data[key]=value
            try:
                with self.subTest(key=key),self.assertRaises(ValueError):self.check()
            finally:self.wrapper_data=original
