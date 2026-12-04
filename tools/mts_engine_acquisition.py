"""Acquire the reviewed MTS 24.0.0 engine for inspection only.

Two publisher release references, not a substitute for approved lock pins.
Never silently select different bytes when both publishers respond.
"""
from __future__ import annotations

import hashlib
import io
import zipfile

SOURCES = {
    "curseforge": "https://edge.forgecdn.net/files/7926/606/Immersive%20Vehicles-1.21.1-24.0.0.jar",
    "modrinth": "https://cdn.modrinth.com/data/BCzBuhJ5/versions/B9xnlDrC/Immersive%20Vehicles-1.21.1-24.0.0.jar",
}
MAX_BYTES = 128 * 1024 * 1024


def acquire(fetch, download_errors=(OSError,)):
    """Return bytes and provenance; transport failure alone permits fallback."""
    data = None
    sources = []
    unavailable = []
    for name, url in SOURCES.items():
        try:
            payload = fetch(url)
        except download_errors:
            unavailable.append(name)
            continue
        if (not isinstance(payload, bytes) or not 0 < len(payload) <= MAX_BYTES
                or not zipfile.is_zipfile(io.BytesIO(payload))):
            raise ValueError("Invalid engine archive from " + name)
        if data is not None and payload != data:
            raise ValueError("Publisher engine bytes disagree; explicit review required")
        data = payload
        sources.append(name)
    if data is None:
        raise RuntimeError("Both exact engine download sources unavailable")
    return data, {
        "acquisition_status": ("cross_source_match_not_approved" if len(sources) == 2
                               else "single_source_not_approved"),
        "sources": sources,
        "unavailable_sources": unavailable,
        "sha256": hashlib.sha256(data).hexdigest(),
        "size": len(data),
        "curseforge_file_id": 7926606,
        "modrinth_project_id": "BCzBuhJ5",
        "modrinth_version_id": "B9xnlDrC",
    }
