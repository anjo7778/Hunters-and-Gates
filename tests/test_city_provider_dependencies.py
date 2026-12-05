import hashlib
import importlib.util
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

ROOT=Path(__file__).resolve().parents[1]
spec=importlib.util.spec_from_file_location("city_provider_fetch",ROOT/"tools/fetch_city_provider_dependencies.py")
fetcher=importlib.util.module_from_spec(spec);spec.loader.exec_module(fetcher)

class CityProviderDownloadTests(unittest.TestCase):
    def setUp(self):
        self.directory=tempfile.TemporaryDirectory();self.addCleanup(self.directory.cleanup)
        self.path=Path(self.directory.name)/"generator.jar"
        self.data=b"original verified generator"
        self.pin=dict(size=len(self.data),sha256=hashlib.sha256(self.data).hexdigest(),url="https://example.invalid/original.jar")
    def test_cached_changed_bytes_are_not_accepted(self):
        self.path.write_bytes(b"X"*len(self.data))
        self.assertFalse(fetcher.verify(self.path,self.pin))
    def test_failed_replacement_preserves_existing_file_and_removes_partial(self):
        self.path.write_bytes(b"preserved old bytes")
        with patch.object(fetcher,"urlopen",return_value=io.BytesIO(b"wrong")):
            with self.assertRaises(ValueError):fetcher.fetch(self.pin,self.path)
        self.assertEqual(self.path.read_bytes(),b"preserved old bytes")
        self.assertEqual(list(self.path.parent.iterdir()),[self.path])
    def test_oversized_response_is_bounded_and_not_installed(self):
        with patch.object(fetcher,"urlopen",return_value=io.BytesIO(self.data+b"overflow")):
            with self.assertRaises(ValueError):fetcher.fetch(self.pin,self.path)
        self.assertEqual(list(self.path.parent.iterdir()),[])
    def test_verified_cache_never_contacts_network(self):
        self.path.write_bytes(self.data)
        with patch.object(fetcher,"urlopen",side_effect=AssertionError("unexpected download")):
            fetcher.fetch(self.pin,self.path)
    def test_success_is_verified_before_install(self):
        with patch.object(fetcher,"urlopen",return_value=io.BytesIO(self.data)):
            fetcher.fetch(self.pin,self.path)
        self.assertTrue(fetcher.verify(self.path,self.pin))
        self.assertEqual(list(self.path.parent.iterdir()),[self.path])

if __name__=="__main__":unittest.main()
