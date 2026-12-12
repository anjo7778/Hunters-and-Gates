import hashlib
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
import run_sans_native_journey as runner


class SourceBatchTests(unittest.TestCase):
    def test_git_blob_identity(self):
        source = runner.git('rev-parse', 'HEAD').decode().strip()
        paths = runner.git('ls-tree', '-r', '--name-only', source, 'tools').decode().splitlines()[:35]
        self.assertEqual(len(paths), 35)
        files = {p: hashlib.sha256(runner.git('show', source + ':' + p)).hexdigest() for p in paths}
        runner.verify_source_blobs(source, files)
        files[paths[-1]] = '0'*64
        with self.assertRaisesRegex(ValueError, 'differs'):
            runner.verify_source_blobs(source, files)

    def test_rejects_invalid_or_trailing_data(self):
        payload = b'a\n\x00b'
        correct = b'a'*40 + b' blob 4\n' + payload + b'\n'
        for data in (correct[:-1], correct + b'\n', b'absent missing\n', correct.replace(b'blob', b'tree')):
            with patch.object(runner, 'git', return_value=data), self.assertRaises(ValueError):
                runner.verify_source_blobs('a'*40, {'a file': hashlib.sha256(payload).hexdigest()})
        with self.assertRaisesRegex(ValueError, 'Invalid Git'):
            runner.verify_source_blobs('a'*40, {'one\ntwo': '0'*64})
