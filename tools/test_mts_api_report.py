import hashlib
import shutil
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path

from mts_api_report import inspect


@unittest.skipUnless(shutil.which('javac') and shutil.which('javap'), 'JDK required')
class ApiReportTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        src = self.root / 'FixtureVehicle.java'
        src.write_text('package fixture; public class FixtureVehicle { public int steer(double n) { return 0; } private int hidden() { return 1; } static { if (true) throw new RuntimeException("do not execute"); } }')
        subprocess.run(['javac', '-d', str(self.root), str(src)], check=True, capture_output=True)
        self.jar = self.root / 'engine.jar'
        with zipfile.ZipFile(self.jar, 'w') as archive:
            archive.write(self.root / 'fixture/FixtureVehicle.class', 'fixture/FixtureVehicle.class')
        self.digest = hashlib.sha256(self.jar.read_bytes()).hexdigest()

    def test_public_signatures_without_execution(self):
        report = inspect(self.jar, self.digest)
        self.assertEqual(report['sha256'], self.digest)
        self.assertEqual(report['selected_classes'], ['fixture.FixtureVehicle'])
        self.assertIn('public int steer(double);', report['public_signatures'])
        self.assertIn('(D)I', report['public_signatures'])
        self.assertNotIn('hidden', report['public_signatures'])
        self.assertTrue(report['requires_native_verification'])

    def test_digest_mismatch(self):
        with self.assertRaisesRegex(ValueError, 'SHA-256'):
            inspect(self.jar, '0' * 64)

    def test_missing_vehicle_api(self):
        with zipfile.ZipFile(self.jar, 'w') as archive:
            archive.writestr('no-classes.txt', 'fixture')
        with self.assertRaisesRegex(ValueError, 'No vehicle-related'):
            inspect(self.jar, hashlib.sha256(self.jar.read_bytes()).hexdigest())

    def test_duplicate_class_paths(self):
        with zipfile.ZipFile(self.jar, 'a') as archive:
            import warnings
            with warnings.catch_warnings():
                warnings.simplefilter('ignore', UserWarning)
                archive.writestr('fixture/FixtureVehicle.class', b'duplicate')
        with self.assertRaisesRegex(ValueError, 'ambiguous'):
            inspect(self.jar, hashlib.sha256(self.jar.read_bytes()).hexdigest())


if __name__ == '__main__':
    unittest.main()
