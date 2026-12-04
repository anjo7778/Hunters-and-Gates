import hashlib
import io
import unittest
import zipfile

from mts_engine_acquisition import acquire, SOURCES


def jar(value):
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, 'w') as z:
        z.writestr('fixture.txt', value)
    return stream.getvalue()


class AcquisitionTest(unittest.TestCase):
    def test_matching_sources(self):
        payload = jar('one')
        data, receipt = acquire(lambda _: payload)
        self.assertEqual(data, payload)
        self.assertEqual(receipt['sha256'], hashlib.sha256(payload).hexdigest())
        self.assertEqual(receipt['sources'], ['curseforge', 'modrinth'])
        self.assertEqual(receipt['acquisition_status'], 'cross_source_match_not_approved')

    def test_either_source_can_be_unavailable(self):
        for unavailable, url in SOURCES.items():
            with self.subTest(unavailable=unavailable):
                payload = jar('one')
                def fetch(current):
                    if current == url:
                        raise OSError('offline')
                    return payload
                data, receipt = acquire(fetch)
                self.assertEqual(data, payload)
                self.assertEqual(receipt['unavailable_sources'], [unavailable])
                self.assertEqual(receipt['acquisition_status'], 'single_source_not_approved')

    def test_different_publisher_bytes_rejected(self):
        payloads = {url: jar(name) for name, url in SOURCES.items()}
        with self.assertRaisesRegex(ValueError, 'disagree'):
            acquire(payloads.__getitem__)

    def test_bad_archive_is_not_a_transport_failure(self):
        with self.assertRaisesRegex(ValueError, 'Invalid engine archive'):
            acquire(lambda _: b'HTML error page')

    def test_both_unavailable(self):
        def fetch(_):
            raise OSError('offline')
        with self.assertRaisesRegex(RuntimeError, 'Both exact engine'):
            acquire(fetch)

    def test_unexpected_errors_are_not_swallowed(self):
        def fetch(_):
            raise ValueError('bad configuration')
        with self.assertRaisesRegex(ValueError, 'bad configuration'):
            acquire(fetch)

    def test_existing_downloader_error_type_supported(self):
        class DownloadError(Exception):
            pass
        payload = jar('one')
        def fetch(url):
            if url == SOURCES['curseforge']:
                raise DownloadError('offline')
            return payload
        self.assertEqual(acquire(fetch, (DownloadError,))[1]['sources'], ['modrinth'])


if __name__ == '__main__':
    unittest.main()
