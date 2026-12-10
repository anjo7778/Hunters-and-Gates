"""Synthetic discovery controls only; no metadata/physical/native acceptance."""
from copy import deepcopy
from pathlib import Path
import sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_native_regional_food as gate
from test_native_regional_food import original_metadata_nomination
def fallback():
    meta=original_metadata_nomination();meta.update(cached_city_selection_mode='observed_source_shop_nominate_existing_bounded_find_calls',cached_city_survey_hypotheses=[],
        cached_city_find_nomination={'site_rank':0,'source':[0,0],'store':[3,0],'distinct_parking_pair_observed':False,'physical_scene_approved':False},
        original_lot_metadata_observations=[{'chunk':[0,0],'known':True,'native_type':'ParkingLot','schematic':False},{'chunk':[1,0],'known':True,'road':True},{'chunk':[3,0],'known':True,'native_type':'StoreBuildingLot','shop':True}])
    return meta
class OriginalBoundedFindNominationTests(unittest.TestCase):
    def test_both_original_nomination_shapes_still_require_real_bounded_find_results(self):
        for meta in (original_metadata_nomination(),fallback()):gate.verify_metadata_discovery({'metadata_scene_selection':meta})
    def test_cached_source_cannot_invent_a_second_parking_find_call_or_physical_approval(self):
        edits=[lambda m:m.update(parking_chunks=[[0,0]]),lambda m:m.update(parking_chunks=[[0,0],[0,0]]),lambda m:m.update(storefront_chunks=[]),lambda m:m.update(parking_query_count=2),lambda m:m.update(original_bounded_find_pair_observed=False),lambda m:m['cached_city_find_nomination'].update(physical_scene_approved=True),lambda m:m['cached_city_find_nomination'].update(distinct_parking_pair_observed=True)]
        for edit in edits:
            meta=fallback();edit(meta)
            with self.subTest(edit=edit),self.assertRaises(ValueError):gate.verify_metadata_discovery({'metadata_scene_selection':meta})
    def test_missing_foreign_or_unread_original_city_source_road_and_shop_are_rejected(self):
        edits=[lambda m:m.update(original_lot_metadata_observations=[]),lambda m:m['original_lot_metadata_observations'][0].update(known=False),lambda m:m['original_lot_metadata_observations'][1].update(chunk=[2,0]),lambda m:m['original_lot_metadata_observations'][2].update(shop=False),lambda m:m['cached_city_find_nomination'].update(site_rank=1),lambda m:m.update(selected_cached_site_rank=1)]
        for edit in edits:
            meta=fallback();edit(meta)
            with self.subTest(edit=edit),self.assertRaises(ValueError):gate.verify_metadata_discovery({'metadata_scene_selection':meta})
    def test_unknown_scope_extra_search_and_extended_budget_are_rejected(self):
        for key,value in [('cached_city_selection_mode','prepared_metadata'),('additional_metadata_queries',1025),('metadata_elapsed_ms',120001),('lot_search_radius',513),('nearest_city_radius',4097),('maximum_candidate_cases',65)]:
            meta=fallback();meta[key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):gate.verify_metadata_discovery({'metadata_scene_selection':meta})
if __name__=='__main__':unittest.main()
