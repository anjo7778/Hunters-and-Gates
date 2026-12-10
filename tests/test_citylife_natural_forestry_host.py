"""Host refusal controls; synthetic receipts never qualify native forestry."""
import copy
import importlib.util
from pathlib import Path
import sys
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
spec=importlib.util.spec_from_file_location('natural_forestry_host',ROOT/'tools/run_citylife_natural_forestry_ci.py')
host=importlib.util.module_from_spec(spec);spec.loader.exec_module(host)


class NaturalForestryHostControls(unittest.TestCase):
    def setUp(self):
        self.native={'pid':37,'status':'passed','native_stop_returned':True,
                     'natural_native_test_passed':True,'tick_rate':20,'random_tick_speed':3,
                     'daylight_cycle':True,'weather_cycle':True,'world_seed':606}
        self.life={'passed':True,'natural_growth':True,'work_limit':8000,
                   'work_started':9000,'finished_tick':9703,
                   'actual_firm_with_wages_stock':5001,'baseline_firm_with_wages_stock':5000,
                   'actual_sales':0,'baseline_sales':0,'market_problem':None}

    def test_each_missing_native_boundary_is_refused(self):
        for key in self.native:
            with self.subTest(key=key):
                value=self.native.copy();del value[key]
                with self.assertRaises(RuntimeError):host.accepted(value,self.life,37)

    def test_changed_native_rules_process_and_stop_are_refused(self):
        changes={'pid':38,'status':'running','native_stop_returned':False,
                 'natural_native_test_passed':False,'tick_rate':200,'random_tick_speed':0,
                 'daylight_cycle':False,'weather_cycle':False,'world_seed':607}
        for key,value in changes.items():
            with self.subTest(key=key):
                native=self.native.copy();native[key]=value
                with self.assertRaises(RuntimeError):host.accepted(native,self.life,37)

    def test_grower_component_cannot_qualify_natural_lifecycle(self):
        for key,value in [('natural_growth',False),('passed',False),('work_limit',8001),
                          ('work_started',-1),('finished_tick',17000),
                          ('actual_firm_with_wages_stock',5002),('actual_sales',1),
                          ('market_problem','unaccounted credit')]:
            with self.subTest(key=key):
                life=self.life.copy();life[key]=value
                with self.assertRaises(RuntimeError):host.accepted(self.native,life,37)

    def test_original_boundary_allows_reader_to_evaluate_complete_receipt(self):
        host.accepted(self.native,self.life,37)

    def test_native_gson_null_omission_is_not_a_market_error(self):
        del self.life['market_problem']
        host.accepted(self.native,self.life,37)

    def test_compiled_input_and_main_authority_are_pinned(self):
        with tempfile.TemporaryDirectory(prefix='citylife-natural-host-')as temporary:
            root=Path(temporary).resolve();build=root/'build';prepared=build/'municipal-conduit-restart';prepared.mkdir(parents=True)
            observer=build/'classes/NativeSocietyForestryNaturalDedicatedGameTests.class';observer.parent.mkdir();observer.write_bytes(b'not-native-proof')
            vm=build/'moddev/vm.txt';vm.parent.mkdir();vm.write_text('-Dhuntersgates.developmentRestart=true')
            program=vm.with_name('program.txt');program.write_text('forgeserverdev')
            manifest={'purpose':'municipal_physical_continuity_restart_v1',
                      'runtime_profile':'pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz',
                      'compiled_root':str(build),'source_files':{},'compiled_files':{'classes/'+observer.name:host.sha(observer)},'runtime_mods':[],
                      'launch':{'vm_file':str(vm),'program_file':str(program),
                                'argument_files_sha256':{str(vm):host.sha(vm),str(program):host.sha(program)}}}
            host.verify_inputs(root,prepared,manifest)
            changed=copy.deepcopy(manifest);changed['compiled_files']['classes/'+observer.name]='0'*64
            with self.assertRaisesRegex(RuntimeError,'input changed'):host.verify_inputs(root,prepared,changed)
            changed=copy.deepcopy(manifest);changed['launch']['argument_files_sha256'][str(root/'foreign')]='0'*64
            with self.assertRaisesRegex(RuntimeError,'authority'):host.verify_inputs(root,prepared,changed)
            vm.write_text('-Dhuntersgates.developmentRestart=true -Dneoforge.gameTestServer=true')
            manifest['launch']['argument_files_sha256'][str(vm)]=host.sha(vm)
            with self.assertRaisesRegex(RuntimeError,'Ordinary dedicated'):host.verify_inputs(root,prepared,manifest)


if __name__=='__main__':unittest.main()
