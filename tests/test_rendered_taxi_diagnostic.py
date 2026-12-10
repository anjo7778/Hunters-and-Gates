"""Synthetic rejection controls only; no native execution or captured frame claim."""
from copy import deepcopy
from pathlib import Path
import sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_rendered_taxi_diagnostic as gate
import verify_modern_journeys as full
from test_modern_journeys import synthetic
SOURCE='a'*40
def sample():
    result=synthetic();result.update(status='diagnostic_passed',fixture_total_limit_millis=1800000,source_commit=SOURCE,fixture='modern_taxi_after_bus_diagnostic',world={'seed':24,'country_size':1024},checks=['diagnostic native shutdown completed'])
    result['journeys']={k:v for k,v in result['journeys'].items() if k in ('bus_journey','border_taxi_journey')}
    taxi=result['journeys']['border_taxi_journey'];taxi.update(gold_before=899990,gold_after=899980)
    return result
class TaxiDiagnosticRejectionTests(unittest.TestCase):
    def test_explicit_partial_shape_cannot_qualify_the_complete_journey_gate(self):
        result=sample();facts=gate.validate(result,SOURCE)
        self.assertEqual(facts['status'],'diagnostic_verified');self.assertIn('NO_MODERN_OR_REGIONAL_ACCEPTANCE',facts['scope'])
        with self.assertRaises(ValueError):full.validate_journeys(result)
    def test_failure_wrong_source_scene_scope_budget_and_missing_stop_are_rejected(self):
        edits=[lambda r:r.update(status='failed'),lambda r:r.update(status='passed'),lambda r:r.update(fixture_total_limit_millis=4500000),lambda r:r.update(source_commit='b'*40),lambda r:r.update(fixture='modern_complete'),lambda r:r['world'].update(seed=25),lambda r:r.update(fixture_total_limit_millis=4500001),lambda r:r.update(checks=[])]
        for edit in edits:
            result=sample();edit(result)
            with self.subTest(edit=edit),self.assertRaises(ValueError):gate.validate(result,SOURCE)
    def test_unpaid_unobserved_replaced_preloaded_and_discontinuous_wallets_are_rejected(self):
        edits=[lambda r:r.update(fare=0),lambda r:r.update(observed_distance=0),lambda r:r.update(native_ticks=0),lambda r:r['samples'][1].update(entity='00000000-0000-0000-0000-000000000099'),lambda r:r.update(route_corridor_preload_requests=1),lambda r:r.update(gold_before=900000,gold_after=899990)]
        for edit in edits:
            result=sample();edit(result['journeys']['border_taxi_journey'])
            with self.subTest(edit=edit),self.assertRaises(ValueError):gate.validate(result,SOURCE)
if __name__=='__main__':unittest.main()
