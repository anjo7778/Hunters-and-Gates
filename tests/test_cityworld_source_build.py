import importlib.util
import io
import json
from pathlib import Path
import tarfile
import tempfile
import unittest
from unittest.mock import patch

SPEC = importlib.util.spec_from_file_location('cityworld_terrain_builder', Path(__file__).parents[1] / 'tools/build_cityworld_terrain.py')
BUILDER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(BUILDER)


class CityWorldSourceBuildTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.archive = self.root / 'source.tar'
        self.output = self.root / 'source'

    def write_tar(self, entries):
        with tarfile.open(self.archive, 'w:') as archive:
            for name, data, kind in entries:
                info = tarfile.TarInfo(name)
                if kind == 'file':
                    info.size = len(data)
                    archive.addfile(info, io.BytesIO(data))
                else:
                    info.type = tarfile.SYMTYPE if kind == 'symlink' else tarfile.LNKTYPE
                    info.linkname = '../outside.txt'
                    archive.addfile(info)

    def test_original_bytes_are_extracted_and_existing_destination_is_preserved(self):
        self.write_tar([('src/Main.java', b'original source\n', 'file')])
        BUILDER.extract_source(self.archive, self.output)
        target = self.output / 'src/Main.java'
        self.assertEqual(b'original source\n', target.read_bytes())
        target.write_bytes(b'local WIP')
        with self.assertRaises(FileExistsError):
            BUILDER.extract_source(self.archive, self.output)
        self.assertEqual(b'local WIP', target.read_bytes())

    def test_late_traversal_rejects_archive_before_any_partial_extraction(self):
        outside = self.root / 'outside.txt'
        outside.write_bytes(b'preserve')
        self.write_tar([('src/Good.java', b'valid', 'file'), ('../outside.txt', b'overwrite', 'file')])
        with self.assertRaises(ValueError):
            BUILDER.extract_source(self.archive, self.output)
        self.assertFalse(self.output.exists())
        self.assertEqual(b'preserve', outside.read_bytes())

    def test_symlinks_and_hardlinks_cannot_escape_into_other_work(self):
        for kind in ['symlink', 'hardlink']:
            with self.subTest(kind=kind):
                self.write_tar([('src/link', b'', kind)])
                with self.assertRaises(ValueError):
                    BUILDER.extract_source(self.archive, self.output)
                self.assertFalse(self.output.exists())

    def test_case_aliases_fail_before_windows_can_merge_distinct_source_paths(self):
        self.write_tar([('src/Main.java', b'first', 'file'), ('SRC/main.java', b'second', 'file')])
        with self.assertRaises(ValueError):
            BUILDER.extract_source(self.archive, self.output)
        self.assertFalse(self.output.exists())

    def test_all_native_profiles_have_distinct_complete_verified_source(self):
        default=BUILDER.verified_inputs()
        civilization=BUILDER.verified_inputs(BUILDER.SOURCE.parent/'cityworld-civilization')
        self.assertEqual('7.3.1+hg.terrain.1',default['version'])
        self.assertEqual('7.3.1+hg.civilization.1',civilization['version'])
        self.assertNotEqual(default['patch_sha256'],civilization['patch_sha256'])
        self.assertTrue(set(default['modified_source_sha256']).issubset(civilization['modified_source_sha256']))
        construction=BUILDER.verified_inputs(BUILDER.SOURCE.parent/'cityworld-construction')
        self.assertEqual('7.3.1+hg.civilization.2',construction['version'])
        self.assertNotEqual(civilization['patch_sha256'],construction['patch_sha256'])
        self.assertTrue(set(civilization['modified_source_sha256']).issubset(construction['modified_source_sha256']))
        self.assertIn('src/main/java/me/daddychurchill/CityWorld/worldgen/ExternalConstructionMask.java',construction['modified_source_sha256'])

    def test_changed_patch_is_rejected_against_its_exact_source_manifest(self):
        (self.root / 'terrain.patch').write_bytes(b'changed')
        (self.root / 'source.json').write_text(json.dumps({'revision': '96353dc12247ed15cefcc4385f59e9b03e29149c', 'patch_sha256': '0' * 64}), encoding='utf-8')
        with patch.object(BUILDER, 'SOURCE', self.root), self.assertRaisesRegex(ValueError, 'differs'):
            BUILDER.verified_inputs()


if __name__ == '__main__':
    unittest.main()
