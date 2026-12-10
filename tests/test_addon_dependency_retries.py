"""Development-only transport retries preserve every published-artifact guard."""
import http.client
import io
from pathlib import Path
import ssl
import tempfile
import unittest
from unittest.mock import call, patch
from urllib.error import HTTPError, URLError

from test_pack import fixture, p
import fetch_addon_dependencies as dependencies


def wrapped(cause):
    error = p.PackError("Download failed; check availability and connection.")
    error.__cause__ = cause
    return error


class DependencyTransferRetryTests(unittest.TestCase):
    def setUp(self):
        self.url = "https://edge.forgecdn.net/files/0/2/fixture.jar"

    def test_observed_tls_peer_reset_retries_the_same_checked_url(self):
        error = wrapped(URLError(ConnectionResetError(104, "Connection reset by peer")))
        with patch.object(p, "download", side_effect=[error, b"complete"]) as fetch, patch.object(dependencies.time, "sleep") as sleep:
            self.assertEqual(dependencies.fetch_with_retries(self.url), b"complete")
        self.assertEqual(fetch.call_args_list, [call(self.url), call(self.url)])
        sleep.assert_called_once_with(1)

    def test_repeated_interruptions_stop_after_three_attempts(self):
        error = wrapped(URLError(ssl.SSLEOFError(8, "EOF")))
        with patch.object(p, "download", side_effect=error) as fetch, patch.object(dependencies.time, "sleep") as sleep:
            with self.assertRaises(p.PackError) as caught:
                dependencies.fetch_with_retries(self.url)
        self.assertIs(caught.exception, error)
        self.assertEqual(fetch.call_count, 3)
        self.assertEqual(sleep.call_args_list, [call(1), call(2)])

    def test_transient_gateway_status_retries_only_the_same_checked_url(self):
        for code in (502, 503, 504):
            error = wrapped(HTTPError(self.url, code, "Transient gateway", {}, io.BytesIO()))
            with self.subTest(status=code), patch.object(p, "download", side_effect=[error, b"complete"]) as fetch, patch.object(dependencies.time, "sleep") as sleep:
                self.assertEqual(dependencies.fetch_with_retries(self.url), b"complete")
            self.assertEqual(fetch.call_args_list, [call(self.url), call(self.url)])
            sleep.assert_called_once_with(1)

    def test_persistent_gateway_failure_keeps_the_original_three_attempt_limit(self):
        error = wrapped(HTTPError(self.url, 504, "Gateway timeout", {}, io.BytesIO()))
        with patch.object(p, "download", side_effect=error) as fetch, patch.object(dependencies.time, "sleep") as sleep:
            with self.assertRaises(p.PackError) as caught:
                dependencies.fetch_with_retries(self.url)
        self.assertIs(caught.exception, error)
        self.assertEqual(fetch.call_count, 3)
        self.assertEqual(sleep.call_args_list, [call(1), call(2)])

    def test_certificate_http_policy_and_unclassified_errors_fail_without_retry(self):
        failures = [
            wrapped(URLError(ssl.SSLCertVerificationError(1, "certificate verify failed"))),
            wrapped(HTTPError(self.url, 404, "Not found", {}, io.BytesIO())),
            *[wrapped(HTTPError(self.url, code, "Non-retryable", {}, io.BytesIO()))
              for code in (400, 401, 403, 429, 500, 501, 505)],
            p.PackError("Download host is not allowed."),
            wrapped(URLError("unclassified failure")),
        ]
        for error in failures:
            with self.subTest(cause=type(error.__cause__).__name__), patch.object(p, "download", side_effect=error) as fetch, patch.object(dependencies.time, "sleep") as sleep:
                with self.assertRaises(p.PackError) as caught:
                    dependencies.fetch_with_retries(self.url)
                self.assertIs(caught.exception, error)
                fetch.assert_called_once_with(self.url)
                sleep.assert_not_called()

    def test_retry_cannot_accept_wrong_bytes_or_populate_verified_cache(self):
        with tempfile.TemporaryDirectory() as temp:
            base = Path(temp).resolve()
            source = base / "definition"
            fixture(source)
            pin = p.read_json(source / "pack.lock.json")["mods"][0]
            error = wrapped(HTTPError(self.url, 504, "Gateway timeout", {}, io.BytesIO()))
            cache = base / "cache"
            with patch.object(p, "download", side_effect=[error, b"wrong"]) as fetch, patch.object(dependencies.time, "sleep"):
                with self.assertRaisesRegex(p.PackError, "SHA-256 / size / ZIP"):
                    p.mod_bytes(pin, cache, fetch=dependencies.fetch_with_retries)
            self.assertEqual(fetch.call_count, 2)
            self.assertFalse(list(cache.glob("*.jar")))

    def test_retry_still_populates_only_verified_content_addressed_cache(self):
        with tempfile.TemporaryDirectory() as temp:
            base = Path(temp).resolve()
            source = base / "definition"
            original = fixture(source)
            pin = p.read_json(source / "pack.lock.json")["mods"][0]
            error = wrapped(http.client.IncompleteRead(b"partial", len(original)))
            with patch.object(p, "download", side_effect=[error, original]) as fetch, patch.object(dependencies.time, "sleep"):
                self.assertEqual(p.mod_bytes(pin, base / "cache", fetch=dependencies.fetch_with_retries), original)
                self.assertEqual(p.mod_bytes(pin, base / "cache", fetch=dependencies.fetch_with_retries), original)
            self.assertEqual(fetch.call_count, 2)
            self.assertEqual((base / "cache" / (pin["sha256"] + ".jar")).read_bytes(), original)

    def test_prepare_uses_bounded_transfer_without_changing_pins(self):
        with tempfile.TemporaryDirectory() as temp:
            source = Path(temp).resolve() / "definition"
            original = fixture(source)
            pin = p.read_json(source / "pack.lock.json")["mods"][0]
            p.write_json(source / "addon/dependencies.lock.json", {"schema": 1, "minecraft": "1.21.1", "mods": []})
            error = wrapped(URLError(TimeoutError("interrupted")))
            with patch.object(dependencies, "REQUIRED_PROJECTS", frozenset({1})), patch.object(p, "download", side_effect=[error, original]) as fetch, patch.object(dependencies.time, "sleep"):
                paths = dependencies.prepare(source)
            self.assertEqual(fetch.call_count, 2)
            self.assertEqual([x.name for x in paths], [pin["filename"]])
            self.assertEqual(paths[0].read_bytes(), original)
            self.assertEqual(p.read_json(source / "pack.lock.json")["mods"][0], pin)
