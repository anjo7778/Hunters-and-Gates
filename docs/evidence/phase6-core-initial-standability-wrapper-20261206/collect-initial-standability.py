"""Retain exactly two bounded initial-standability sidecars; no acceptance decision."""
import hashlib
import json
import os
from pathlib import Path
import re

commit = os.environ.get("GITHUB_SHA", "")
if not re.fullmatch(r"[0-9a-f]{40}", commit):
    raise ValueError("Exact source commit is required")
source_root = Path("addon/build/modern-native-evidence")
output = Path("test-results/powers/modern-native-evidence")
output.mkdir(parents=True, exist_ok=True)
records = {}
for profile in ("full", "without-society"):
    name = f"{profile}-tournament-initial-standability-observation.json"
    source = source_root / name
    target = output / name
    record = {"status": "missing", "source": source.as_posix()}
    records[profile] = record
    try:
        if any(p.is_symlink() for p in (Path("addon"), Path("addon/build"), source_root, source)):
            record.update(status="unavailable", reason="linked_source")
            continue
        if not source.is_file():
            continue
        with source.open("rb") as stream:
            data = stream.read(8193)
        if len(data) > 8192:
            record.update(status="omitted", reason="exceeds_8192_byte_bound",
                          read_prefix_bytes=len(data), complete_original_retained=False)
            continue
        text = data.decode("utf-8", errors="strict")
        if any(len(line.encode("utf-16-le")) // 2 > 512 for line in re.split(r"\r\n|\r|\n", text)):
            record.update(status="omitted", reason="exceeds_512_UTF16_units_per_line",
                          original_bytes=len(data), complete_original_retained=False)
            continue
        if target.is_symlink():
            record.update(status="unavailable", reason="linked_target")
            continue
        target.write_bytes(data)
        if target.read_bytes() != data:
            raise OSError("Exact sidecar copy readback mismatch")
        record.update(status="copied_original", target=target.as_posix(),
                      original_bytes=len(data), copied_bytes=len(data),
                      sha256=hashlib.sha256(data).hexdigest(),
                      complete_original_retained=True, byte_identical=True)
    except (OSError, UnicodeError) as error:
        record.update(status="unavailable", error_class=type(error).__name__[:80],
                      complete_original_retained=False)
manifest = {
    "schema": 1,
    "kind": "initial_standability_sidecar_collection",
    "source_commit": commit,
    "status": "diagnostic_only_not_acceptance",
    "acceptance": False,
    "member_limit_bytes": 8192,
    "max_line_utf16_units": 512,
    "exact_requested_profiles": ["full", "without-society"],
    "missing_profile_does_not_imply_test_execution": True,
    "existing_result_and_later_observations_unchanged": True,
    "files": records,
}
payload = (json.dumps(manifest, indent=2) + "\n").encode("utf-8")
if len(payload) > 4096 or any(len(line) > 512 for line in payload.decode("utf-8").splitlines()):
    raise ValueError("Fixed collection manifest exceeded its bound")
(output / "initial-standability-collection.json").write_bytes(payload)
print(payload.decode("utf-8"), end="")
