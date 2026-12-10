"""Bounded complete scans of original native benchmark logs, not log archives."""
from __future__ import annotations

from dataclasses import dataclass
import hashlib
import os
from pathlib import Path
import stat

# Retain the existing 16-MiB whole-log artifact limit. The separate raw scan
# uses the same 128-MiB ceiling as the native diagnostic retention reader.
WHOLE_LOG_BYTES = 16 * 1024 * 1024
SCAN_BYTES = 128 * 1024 * 1024
LINE_BYTES = 128 * 1024
PAYLOAD_BYTES = 64 * 1024
MAX_RECORDS = 4


@dataclass(frozen=True)
class NativeMarkers:
    text: str
    source_bytes: int
    source_sha256: str


def _file_identity(info):
    return (info.st_dev, info.st_ino, info.st_size, info.st_mtime_ns)


def _identity(info):
    return (*_file_identity(info), info.st_ctime_ns)


def read_markers(path: Path, markers: tuple[str, ...]) -> NativeMarkers:
    """Read all original bytes once; never admit a prefix or a dropped marker.

    The returned text contains only the original marker and JSON payload, in
    original order, without unrelated host/thread/log prefixes. It is not a
    full log. Reject an overlong line even if unrelated: scanning part of a
    line could miss a second required marker. No native pass is inferred here.
    """
    if not markers or len(set(markers)) != len(markers) or any(not marker for marker in markers):
        raise ValueError("Invalid native benchmark marker inventory")
    encoded = tuple(marker.encode("ascii") for marker in markers)
    path = Path(path)
    first = path.lstat()
    if not stat.S_ISREG(first.st_mode) or first.st_size > SCAN_BYTES:
        raise ValueError("Missing, linked or oversized native benchmark log")
    digest = hashlib.sha256()
    total = 0
    records = []
    with path.open("rb") as stream:
        before = os.fstat(stream.fileno())
        # Windows Python can expose creation time through path stat and last-write
        # time through handle fstat's deprecated st_ctime. Compare the common file
        # identity across APIs, then retain every timestamp within each API below.
        if _file_identity(first) != _file_identity(before) or not stat.S_ISREG(before.st_mode):
            raise ValueError("Native benchmark log changed before scanning")
        while True:
            line = stream.readline(min(LINE_BYTES + 1, SCAN_BYTES - total + 1))
            if not line:
                break
            total += len(line)
            if total > SCAN_BYTES or len(line) > LINE_BYTES:
                raise ValueError("Native benchmark scan or line bound exceeded")
            digest.update(line)
            # Check all marker occurrences, including repetitions on one line.
            occurrences = sum(line.count(marker) for marker in encoded)
            if not occurrences:
                continue
            if occurrences != 1 or not line.endswith(b"\n"):
                raise ValueError("Ambiguous or incomplete native benchmark marker")
            if len(records) >= MAX_RECORDS:
                raise ValueError("Native benchmark record bound exceeded")
            marker = next(marker for marker in encoded if marker in line)
            payload = line.split(marker, 1)[1].removesuffix(b"\n").removesuffix(b"\r")
            if len(payload) > PAYLOAD_BYTES:
                raise ValueError("Oversized native benchmark payload")
            records.append((marker + payload).decode("utf-8", errors="strict") + "\n")
        after = os.fstat(stream.fileno())
    last = path.lstat()
    if (total != before.st_size or _identity(before) != _identity(after)
            or _identity(first) != _identity(last)
            or _file_identity(after) != _file_identity(last)):
        raise ValueError("Native benchmark log changed during scanning")
    return NativeMarkers("".join(records), total, digest.hexdigest())
