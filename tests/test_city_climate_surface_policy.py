"""Actual preset policy checks; these do not claim native terrain or visual acceptance."""
import json,unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
class CityClimateSurfacePolicyTests(unittest.TestCase):
    def read(self,relative):return json.loads((ROOT/relative).read_text())
    def full_generators(self):
        for relative in ('addon/src/cityConstruction/resources/data/huntersgates/worldgen/world_preset/modern_civilization.json','addon/src/cityConstructionTest/resources/data/huntersgates/worldgen/world_preset/city_full_native_trial.json'):
            yield self.read(relative)['dimensions']['minecraft:overworld']['generator']['terrain_delegate']
        yield self.read('addon/src/cityConstructionTest/resources/data/huntersgates/dimension/city_tellus_reference.json')['generator']
    def test_actual_full_profile_and_unwrapped_reference_use_the_same_native_settings(self):
        generators=list(self.full_generators());settings=generators[0]['settings']
        self.assertIs(settings['climate_based_built_up_terrain'],True)
        for generator in generators:
            self.assertEqual('tellus:earth',generator['type'])
            self.assertEqual('tellus:earth',generator['biome_source']['type'])
            self.assertEqual(settings,generator['settings'])
            self.assertEqual(settings,generator['biome_source']['settings'])
    def test_surface_option_preserves_existing_water_clock_and_separate_city_owners(self):
        for generator in self.full_generators():
            settings=generator['settings']
            for key in ('enable_roads','enable_buildings','realtime_time','realtime_weather'):
                self.assertIs(settings[key],False,key)
            self.assertIs(settings['enable_water'],True)
            self.assertEqual((30.0,37.5665,126.978,-64,319),(settings['world_scale'],settings['spawn_latitude'],settings['spawn_longitude'],settings['min_altitude'],settings['max_altitude']))
    def test_earlier_terrain_and_placement_profiles_remain_unchanged(self):
        for relative in ('addon/src/cityTerrainTest/resources/data/huntersgates/worldgen/world_preset/modern_city_terrain_trial.json','addon/src/cityCivilizationTest/resources/data/huntersgates/worldgen/world_preset/city_civilization_native_trial.json'):
            generator=self.read(relative)['dimensions']['minecraft:overworld']['generator']['terrain_delegate']
            self.assertNotIn('climate_based_built_up_terrain',generator['settings'])
            self.assertNotIn('climate_based_built_up_terrain',generator['biome_source']['settings'])
if __name__=='__main__':unittest.main()