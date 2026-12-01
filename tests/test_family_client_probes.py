from pathlib import Path
import sys
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_client_smoke import verify_family_probes,formation_steps


class FamilyClientProbeTests(unittest.TestCase):
    def test_new_family_extensions_require_independently_discovered_client_assertions(self):
        catalog={'abilities':[{'id':'water_contract_probe','operators':[{'type':'extension'}]}]}
        verify_family_probes(catalog,{'family_probe_checks':{'water_contract_probe':['actual nine-node production renderer observed']}})
        for checks in (None,[],[''],['x'*257],['observed']*33,True):
            with self.subTest(checks=checks),self.assertRaises(ValueError):
                verify_family_probes(catalog,{'family_probe_checks':{'water_contract_probe':checks}})
        with self.assertRaises(ValueError):verify_family_probes(catalog,{})

    def test_existing_native_operators_do_not_require_synthetic_provider_assertions(self):
        verify_family_probes({'abilities':[{'id':'old','operators':[{'type':'beam'}]}]}, {})

    def test_custom_node_data_does_not_require_an_unrelated_legacy_formation_renderer(self):
        beam={'type':'beam','node_count':9}
        ability={'operators':[beam,{'type':'extension','node_count':9},
                              {'type':'field','node_count':9},{'type':'formation','behavior':'armament','node_count':9}]}
        self.assertEqual(formation_steps(ability),[beam])
