"""Recheck the original retained process pair without starting a JVM or world.

The archive is extracted only into a temporary directory or an explicitly new
evidence directory. Nothing is ever promoted into native game storage.
"""
from __future__ import annotations

import argparse
from collections import Counter
import gzip
import hashlib
import json
from pathlib import Path, PurePosixPath
import subprocess
import sys
import tarfile
import tempfile

SOURCE = "005fb13544fb863a969135554950bb41fa6add3c"
CUT = "retired_food_before_entity_save"
BUNDLE = Path(__file__).resolve().parent
CHECKER_INPUTS = (
    "verify_food_livestock_restart.py", "verify_city_food_restart.py",
    "verify_workshop_restart.py", "verify_native_parking_commission.py",
    "native_parking_profiles.py",
)


def require(value: bool, message: str) -> None:
    if not value:
        raise ValueError(message)


def digest(path: Path) -> str:
    require(path.is_file() and not path.is_symlink(), "Missing or linked evidence: " + str(path))
    value = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(block)
    return value.hexdigest()


def check_bundle() -> dict:
    checksums = BUNDLE / "SHA256SUMS"
    if checksums.exists():
        for line in checksums.read_text().splitlines():
            checksum, name = line.split("  ", 1)
            require(Path(name).name == name and digest(BUNDLE / name) == checksum,
                    "Retained bundle checksum differs: " + name)
    manifest = json.loads((BUNDLE / "original-file-manifest.json").read_text())
    require(manifest["source"] == SOURCE and manifest["member_count"] == 40
            and len(manifest["members"]) == 40 and manifest["uncompressed_bytes"] < 16 * 1024 * 1024,
            "Unexpected retained original file set")
    require(manifest["archive"] == "original-evidence.tar.gz"
            and digest(BUNDLE / manifest["archive"]) == manifest["archive_sha256"],
            "Original evidence archive differs")
    logs = json.loads((BUNDLE / "compressed-log-manifest.json").read_text())
    require(logs["source"] == SOURCE, "Compressed logs belong to a different source")
    for name, row in logs["logs"].items():
        require(Path(name).name == name, "Invalid retained compressed log path")
        with gzip.open(BUNDLE / name, "rb") as stream:
            raw = stream.read(row["uncompressed_bytes"] + 1)
        require(len(raw) == row["uncompressed_bytes"]
                and hashlib.sha256(raw).hexdigest() == row["uncompressed_sha256"],
                "Compressed log does not preserve its original bytes: " + name)
    preparation = json.loads((BUNDLE / "preparation.json").read_text())
    require(preparation["source"] == SOURCE and preparation["exit_code"] == 0 and preparation["clean_after"] is True
            and preparation["log_sha256"] == logs["logs"]["preparation.log.gz"]["uncompressed_sha256"],
            "Original dedicated preparation receipt differs from its log")
    return manifest


def extract_original(root: Path, manifest: dict) -> None:
    seen = set()
    with tarfile.open(BUNDLE / manifest["archive"], "r:gz") as archive:
        for member in archive:
            name = member.name; path = PurePosixPath(name)
            require(member.isfile() and not path.is_absolute() and ".." not in path.parts
                    and "\\" not in name and name in manifest["members"] and name not in seen,
                    "Unexpected, linked or repeated archive entry: " + name)
            expected = manifest["members"][name]
            require(member.size == expected["size"], "Original archive member size differs: " + name)
            source = archive.extractfile(member)
            require(source is not None, "Original archive entry is unavailable")
            raw = source.read(member.size + 1)
            require(len(raw) == member.size and hashlib.sha256(raw).hexdigest() == expected["sha256"],
                    "Original archive member bytes differ: " + name)
            target = root / name; target.parent.mkdir(parents=True, exist_ok=True)
            with target.open("xb") as stream:
                stream.write(raw)
            seen.add(name)
    require(seen == set(manifest["members"]), "Original archive file set is incomplete")
    for name in ("host-result.json", "qualification.json"):
        require(digest(root / name) == digest(BUNDLE / name), "Visible original receipt differs from archive: " + name)
    for name in ("livestock-fault-result.json", "livestock-resume-result.json", "livestock-resume-stopped.json", "gametest-results.xml"):
        require(digest(root / CUT / name) == digest(BUNDLE / name), "Visible native receipt differs from archive: " + name)


def verify(root: Path, checkout: Path, prepared_checkout: Path | None) -> dict:
    prepared = json.loads((root / "prepared-source.json").read_text())
    for name in CHECKER_INPUTS:
        require(digest(checkout / "tools" / name) == prepared["source_files"]["tools/" + name],
                "Use the original source's exact checker dependency: " + name)
    sys.path.insert(0, str(checkout / "tools"))
    import verify_food_livestock_restart as gate
    from verify_native_parking_commission import tag

    result = gate.verify_run(root / "host-result.json", SOURCE)
    require(result == json.loads((root / "qualification.json").read_text()),
            "Independent replay disagrees with the original qualification output")
    case = root / CUT
    fault = json.loads((case / "livestock-fault-result.json").read_text())
    resume = json.loads((case / "livestock-resume-result.json").read_text())
    chunks = sorted({tuple(row["chunk"]) for row in resume["active_disk_joins"]} | {tuple(fault["old_chunk"])})
    require(chunks == [(259, 256), (260, 256), (261, 256)], "Original disk-join witness changed its three native stock entries")
    raw_sets = {}
    for phase in ("interrupted-native-files", "final-native-files"):
        identities = {}
        for x, z in chunks:
            nbt = gate.read_entity_chunk(case / phase / f"entities/r.{x // 32}.{z // 32}.mca", (x, z))
            for value in tag(nbt, "Entities", 9):
                entity = value.value
                if "NeoForgeData" not in entity:
                    continue
                native = tag(entity, "NeoForgeData", 10)
                if "huntersgates_food_livestock" not in native:
                    continue
                identity = gate.nbt_uuid(tag(entity, "UUID", 11))
                require(identity not in identities and tag(native, "huntersgates_food_livestock", 1) == 1,
                        "Original native body is duplicated or lacks its stock marker")
                identities[identity] = {"species": tag(entity, "id", 8), "site": tag(native, "huntersgates_food_site", 8)}
        land = fault["initial_land_members"] if phase == "interrupted-native-files" else resume["active_land_members"]
        require(set(identities) == set(land) | set(fault["initial_fish_members"]), "Original native identity set changed")
        require(all(row["site"] == (fault["livestock_site"] if identity in land else fault["fishery_site"])
                    for identity, row in identities.items()), "Original body changed its owning site")
        raw_sets[phase] = {"members": len(identities), "retired_present": fault["retired_uuid"] in identities,
                           "species": dict(sorted(Counter(row["species"] for row in identities.values()).items()))}
    if prepared_checkout is not None:
        source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=prepared_checkout, text=True).strip()
        require(source == SOURCE, "Prepared checkout is not the exact executed source")
        checked = gate.verify_prepared(prepared_checkout / "addon/build/workshop-restart/prepared-source.json", prepared_checkout)
        require(checked == json.loads((BUNDLE / "independent-review.json").read_text())["prepared_revalidation"],
                "Actual original source, compiled outputs or runtime jars differ from the independent review")
    return {"source": SOURCE, "archive_members_checked": 40, "full_verifier": result,
            "additional_original_native_entries": raw_sets, "native_execution_performed": False}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--checkout", type=Path, default=BUNDLE.parents[2], help="Checkout containing the original checker bytes")
    parser.add_argument("--prepared-checkout", type=Path, help="Optional original prepared checkout for live source/class/jar rehashing")
    parser.add_argument("--extract-to", type=Path, help="Optional new evidence directory; it must not already exist")
    args = parser.parse_args(); manifest = check_bundle()
    if args.extract_to is not None:
        root = args.extract_to.resolve(); root.mkdir(parents=True, exist_ok=False)
        extract_original(root, manifest)
        result = verify(root, args.checkout.resolve(), args.prepared_checkout)
    else:
        with tempfile.TemporaryDirectory(prefix="hg-livestock-retained-") as temporary:
            root = Path(temporary); extract_original(root, manifest)
            result = verify(root, args.checkout.resolve(), args.prepared_checkout)
    print(json.dumps(result, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
