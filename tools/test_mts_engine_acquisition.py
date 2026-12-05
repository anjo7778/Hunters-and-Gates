import hashlib
import io
import unittest
import zipfile

from mts_engine_acquisition import (acquire, verify_engine, SOURCES,
                                    CORE_SMOKE_SHA256, CORE_SMOKE_SIZE)


def jar(value):
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, 'w') as z:
        z.writestr('fixture.txt', value)
    return stream.getvalue()


class AcquisitionTest(unittest.TestCase):
    def fixture_acquire(self, fetch, payload, errors=(OSError,)):
        return acquire(fetch, errors, expected_sha256=hashlib.sha256(payload).hexdigest(),
                       expected_size=len(payload))

    def test_matching_sources(self):
        payload = jar('one')
        data, receipt = self.fixture_acquire(lambda _: payload, payload)
        self.assertEqual(data, payload)
        self.assertEqual(receipt['sha256'], hashlib.sha256(payload).hexdigest())
        self.assertEqual(receipt['sources'], ['curseforge', 'modrinth'])
        self.assertEqual(receipt['acquisition_status'], 'cross_source_match_not_approved')
        self.assertFalse(receipt['matches_core_smoke_pin'])

    def test_either_source_can_be_unavailable(self):
        for unavailable, url in SOURCES.items():
            with self.subTest(unavailable=unavailable):
                payload = jar('one')
                def fetch(current):
                    if current == url:
                        raise OSError('offline')
                    return payload
                data, receipt = self.fixture_acquire(fetch, payload)
                self.assertEqual(data, payload)
                self.assertEqual(receipt['unavailable_sources'], [unavailable])
                self.assertEqual(receipt['acquisition_status'], 'single_source_not_approved')

    def test_different_publisher_bytes_rejected(self):
        payloads = {url: jar(name) for name, url in SOURCES.items()}
        with self.assertRaisesRegex(ValueError, 'expected smoke-test pin'):
            self.fixture_acquire(payloads.__getitem__, payloads[SOURCES['curseforge']])

    def test_bad_archive_is_not_a_transport_failure(self):
        with self.assertRaisesRegex(ValueError, 'Invalid engine archive'):
            self.fixture_acquire(lambda _: b'HTML error page', b'HTML error page')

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
        self.assertEqual(self.fixture_acquire(fetch, payload, (DownloadError,))[1]['sources'], ['modrinth'])

    def test_two_matching_but_unreviewed_archives_cannot_override_real_pin(self):
        payload = jar('unreviewed')
        with self.assertRaisesRegex(ValueError, 'expected smoke-test pin'):
            acquire(lambda _: payload)

    def test_wrong_size_rejected_even_with_correct_hash(self):
        payload = jar('fixture')
        with self.assertRaisesRegex(ValueError, 'expected smoke-test pin'):
            verify_engine(payload, hashlib.sha256(payload).hexdigest(), len(payload) + 1)

    def test_wrong_hash_rejected_even_with_correct_size(self):
        payload = jar('fixture')
        with self.assertRaisesRegex(ValueError, 'expected smoke-test pin'):
            verify_engine(payload, '0' * 64, len(payload))

    def test_bad_pin_rejected(self):
        for digest, size in [('bad', 10), ('a' * 64, -1), ('a' * 64, True)]:
            with self.assertRaisesRegex(ValueError, 'Invalid expected engine pin'):
                verify_engine(b'', digest, size)

    def test_invalid_pin_fails_before_network_or_fallback(self):
        def fetch(_):
            self.fail('Invalid pins must be rejected before any download')
        with self.assertRaisesRegex(ValueError, 'Invalid expected engine pin'):
            acquire(fetch, expected_sha256='bad')

    def test_expected_core_pin_matches_receipt(self):
        import json
        from pathlib import Path
        receipt = json.loads((Path(__file__).resolve().parents[1] /
                              'profiles/global-automotive/core-smoke-pins.json').read_text())
        self.assertEqual(receipt['status'], 'server_smoke_only_not_native_qualified')
        self.assertEqual(len(receipt['packs']), 9)
        engine, = [r for r in receipt['packs'] if r['id'] == 'mts']
        self.assertEqual((engine['sha256'], engine['size']), (CORE_SMOKE_SHA256, CORE_SMOKE_SIZE))


if __name__ == '__main__':
    unittest.main()
