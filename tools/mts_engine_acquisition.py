"""Acquire the reviewed MTS 24.0.0 engine for inspection only.

Both publisher references must match the exact engine bytes observed in the
passing core smoke test. A matching pin is not native driving approval.
"""
from __future__ import annotations

import hashlib
import io
import re
import zipfile

SOURCES = {
    "curseforge": "https://edge.forgecdn.net/files/7926/606/Immersive%20Vehicles-1.21.1-24.0.0.jar",
    "modrinth": "https://cdn.modrinth.com/data/BCzBuhJ5/versions/B9xnlDrC/Immersive%20Vehicles-1.21.1-24.0.0.jar",
}
MAX_BYTES = 128 * 1024 * 1024
# CI run 47390633513 / core job 145242713843 / artifact 15880427676.
# The receipt, resolved lock, and server result agree on these exact bytes.
CORE_SMOKE_SHA256 = "1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251"
CORE_SMOKE_SIZE = 6131756


def validate_pin(expected_sha256, expected_size):
    if (not isinstance(expected_sha256, str)
            or re.fullmatch(r"[0-9a-f]{64}", expected_sha256) is None
            or type(expected_size) is not int or not 0 < expected_size <= MAX_BYTES):
        raise ValueError("Invalid expected engine pin")


def verify_engine(payload, expected_sha256=CORE_SMOKE_SHA256, expected_size=CORE_SMOKE_SIZE):
    """Reject changed bytes even if both publishers serve the same replacement."""
    validate_pin(expected_sha256, expected_size)
    if (not isinstance(payload, bytes) or len(payload) != expected_size
            or hashlib.sha256(payload).hexdigest() != expected_sha256):
        raise ValueError("Engine bytes do not match the expected smoke-test pin")
    if not zipfile.is_zipfile(io.BytesIO(payload)):
        raise ValueError("Invalid engine archive")



def acquire(fetch, download_errors=(OSError,), *,
            expected_sha256=CORE_SMOKE_SHA256, expected_size=CORE_SMOKE_SIZE):
    """Return bytes and provenance; transport failure alone permits fallback."""
    validate_pin(expected_sha256, expected_size)
    data = None
    sources = []
    unavailable = []
    for name, url in SOURCES.items():
        try:
            payload = fetch(url)
        except download_errors:
            unavailable.append(name)
            continue
        try:
            verify_engine(payload, expected_sha256, expected_size)
        except ValueError as exc:
            raise ValueError(name + ": " + str(exc)) from exc
        if data is not None and payload != data:
            raise ValueError("Publisher engine bytes disagree; explicit review required")
        data = payload
        sources.append(name)
    if data is None:
        raise RuntimeError("Both exact engine download sources unavailable")
    return data, {
        "acquisition_status": ("cross_source_match_not_approved" if len(sources) == 2
                               else "single_source_not_approved"),
        "matches_core_smoke_pin": (expected_sha256 == CORE_SMOKE_SHA256
                                   and expected_size == CORE_SMOKE_SIZE),
        "expected_sha256": expected_sha256,
        "expected_size": expected_size,
        "sources": sources,
        "unavailable_sources": unavailable,
        "sha256": hashlib.sha256(data).hexdigest(),
        "size": len(data),
        "curseforge_file_id": 7926606,
        "modrinth_project_id": "BCzBuhJ5",
        "modrinth_version_id": "B9xnlDrC",
    }
