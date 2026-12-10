import importlib.util
import json
from pathlib import Path
import sys
import tarfile
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
SPEC = importlib.util.spec_from_file_location('city_dev_export', ROOT / 'tools/export_city_preview_world.py')
EXPORTER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(EXPORTER)


class CityDevExportTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.base = Path(self.temporary.name)
        self.game = self.base / 'game'
        self.world = self.game / 'saves' / 'verified-city'
        (self.world / 'data').mkdir(parents=True)
        (self.world / 'level.dat').write_bytes(b'fixture native save')
        (self.world / 'data' / 'provider.dat').write_bytes(b'fixture checkpoint')
        (self.world / 'session.lock').write_bytes(b'not exported')
        evidence = self.game / 'provider-evidence'
        evidence.mkdir()
        (evidence / 'result.json').write_text('{}')
        self.result = dict(world='verified-city', frames=[dict(player_position=[1,70,2],camera_position=[1,71.62,2]) for _ in range(3)], checks=[dict(step='same-provider real disk-save and fresh native server rejoin', checkpoint='provider.dat')])
        self.verification = patch.object(EXPORTER, 'verify', return_value=self.result)
        self.verify = self.verification.start()
        self.addCleanup(self.verification.stop)
        self.output = self.base / 'export'

    def test_export_requires_native_verification_and_keeps_source_world_unchanged(self):
        result = EXPORTER.export(self.game, self.output, 'source', 9)
        self.verify.assert_called_once_with(self.game / 'provider-evidence', 'source', 9)
        self.assertEqual('VERIFIED_GENERATOR_PREVIEW', result['status'])
        self.assertEqual(2, result['file_count'])
        with tarfile.open(self.output / result['archive']) as bundle:
            self.assertEqual({'world/data/provider.dat', 'world/level.dat'}, set(bundle.getnames()))
            self.assertEqual(b'fixture native save', bundle.extractfile('world/level.dat').read())
        self.assertTrue((self.world / 'session.lock').exists())
        self.assertEqual(EXPORTER.digest(self.output / result['archive']), result['archive_sha256'])

    def test_failed_native_evidence_cannot_create_an_export(self):
        self.verify.side_effect = ValueError('failed native preview')
        with self.assertRaisesRegex(ValueError, 'failed native'):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertFalse(self.output.exists())

    def test_missing_or_detached_native_camera_observations_are_rejected(self):
        self.result['frames'][0]['camera_position'] = [1000,70,2]
        with self.assertRaisesRegex(ValueError, 'detached'):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.result['frames'][0].pop('camera_position')
        with self.assertRaisesRegex(ValueError, 'pose'):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertFalse(self.output.exists())

    def test_only_verified_construction_gui_can_precede_a_native_player(self):
        self.result.update(terrain_mode='tellus', civilization_mode='native_construction_2')
        self.result['frames'].extend([dict(name='rural-terrain', player_position=[1,70,2], camera_position=[1,71.62,2]),
                                      dict(name='creation-settings')])
        result = EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertEqual('VERIFIED_GENERATOR_PREVIEW', result['status'])

    def test_creation_name_cannot_hide_a_missing_world_camera_in_another_profile(self):
        self.result['frames'][0] = dict(name='creation-settings')
        with self.assertRaisesRegex(ValueError, 'pose'):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertFalse(self.output.exists())

    def test_escaped_world_names_and_missing_checkpoint_are_rejected(self):
        for name in ('../other', 'C:/world', 'a\\b', '..'):
            self.result['world'] = name
            with self.assertRaises(ValueError):
                EXPORTER.export(self.game, self.output, 'source', 9)
        self.result['world'] = 'verified-city'
        (self.world / 'data' / 'provider.dat').unlink()
        with self.assertRaisesRegex(ValueError, 'provider save'):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertFalse(self.output.exists())

    def test_oversize_is_rejected_before_an_archive_is_written(self):
        with patch.object(EXPORTER, 'MAX_WORLD_BYTES', 1), self.assertRaisesRegex(ValueError, 'Oversized'):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertFalse(self.output.exists())

    def test_an_existing_export_is_preserved(self):
        self.output.mkdir()
        marker = self.output / 'preserve.txt'
        marker.write_text('preserved')
        with self.assertRaises(FileExistsError):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertEqual('preserved', marker.read_text())

    def test_world_file_links_are_rejected(self):
        target = self.base / 'external.dat'
        target.write_bytes(b'external')
        try:
            (self.world / 'linked.dat').symlink_to(target)
        except OSError:
            self.skipTest('Native symlink creation unavailable')
        with self.assertRaisesRegex(ValueError, 'Linked'):
            EXPORTER.export(self.game, self.output, 'source', 9)
        self.assertFalse(self.output.exists())


if __name__ == '__main__':
    unittest.main()
