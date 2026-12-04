"""Read-only replay of the retained first-attempt preflight originals; no native run."""
from __future__ import annotations
import hashlib
import json
from pathlib import Path, PurePosixPath
import subprocess
import sys
import zipfile

sys.dont_write_bytecode = True
ROOT = Path("/home/agent/phase6-final-code")
HERE = Path(__file__).resolve().parent
STAGE = Path("/home/agent/phase6-ci-original-preflight-backup/review-inputs")
SOURCE = "d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36"
sys.path.insert(0, str(ROOT / "tools"))
import verify_god_acquisition as god
import verify_npc_aegis_acquisition as npc
import verify_phase6_workshop_preflight as preflight
import verify_phase6_workshop_windows as windows


def digest(path: Path) -> str:
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def replay_acquisition(original: Path, kind: str, alias_root: Path) -> dict:
    verifier = npc if kind == "npc" else god
    folder = alias_root / verifier.WORLD
    folder.mkdir(parents=True, exist_ok=True)
    mappings = {
        "native.xml": "gametest-results.xml",
        "evidence.json": kind + ("-aegis" if kind == "npc" else "") + "-acquisition-evidence.json",
        "fresh-world.marker": "fresh-world.marker",
        "source-manifest.json": kind + ("-aegis" if kind == "npc" else "") + "-acquisition-source.json",
    }
    if kind == "npc":
        mappings.update({
            "native-data/npc-aegis-acquired-inventory.nbt": "npc-aegis-acquired-inventory.nbt",
            "native-data/huntersgates_unique_aegis.dat": "world/data/huntersgates_unique_aegis.dat",
            "native-data/npc-aegis-funded-escrow.nbt": "npc-aegis-funded-escrow.nbt",
            "native-data/npc-aegis-restored-escrow.nbt": "npc-aegis-restored-escrow.nbt",
            "native-data/npc-aegis-restored-ledger.dat": "npc-aegis-restored-ledger.dat",
        })
    else:
        mappings["native-data/god-acquired-inventory.nbt"] = "god-acquired-inventory.nbt"
        mappings.update({"native-data/" + name + ".dat": "world/data/" + name + ".dat" for name in god.LEDGERS})
    for name, relative in mappings.items():
        destination = folder / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        raw = (original / name).read_bytes()
        if destination.exists():
            assert destination.read_bytes() == raw
        else:
            destination.write_bytes(raw)
    # Only copied original artifact bytes occupy these path aliases. This is not a new game world.
    result, files = verifier.verify_run(folder, None)
    hosted = json.loads((original / "result.json").read_bytes())
    assert hosted["source_commit"] == SOURCE and hosted["committed_source_clean"] is True
    assert all(hosted[key] == value for key, value in result.items() if key != "workspace_bytes_verified")
    manifest = json.loads((original / "source-manifest.json").read_bytes())
    mismatches = []
    for relative, expected in manifest["source_files"].items():
        path = ROOT / relative
        if not path.is_file() or path.is_symlink() or digest(path) != expected:
            mismatches.append(relative)
    assert not mismatches, mismatches[:20]
    return {
        "status": result["status"], "expected": result["expected"], "passed": result["passed"],
        "source_commit": SOURCE, "fresh_world_run": result["fresh_world_run"],
        "all_original_input_hashes_reverified": True, "original_input_files": len(files),
        "source_manifest_sha256": result["source_manifest_sha256"],
        "all_source_file_bytes_match_exact_checkout": True,
        "source_files": len(manifest["source_files"]),
        "compiled_manifest_records": len(manifest["compiled_files"]),
        "compiled_bytes_independently_available": False,
        "runtime_profile": result["runtime_profile"],
    }


god.assert_clean_source(ROOT, SOURCE)
expected = preflight.methods(ROOT)
assert len(expected) == 55
results = {}
for provider, archive_name in (
    ("Linux", "linux-15785076880.original.zip"),
    ("Windows", "windows-15784398382.original.zip"),
):
    extracted = STAGE / provider.lower() / "original-members"
    with zipfile.ZipFile(HERE / archive_name) as archive:
        assert archive.testzip() is None
        for entry in archive.infolist():
            relative = PurePosixPath(entry.filename)
            assert not relative.is_absolute() and ".." not in relative.parts and "\\" not in entry.filename
            assert not entry.is_dir()
            destination = extracted / entry.filename
            destination.parent.mkdir(parents=True, exist_ok=True)
            raw = archive.read(entry)
            if destination.exists():
                assert destination.read_bytes() == raw
            else:
                destination.write_bytes(raw)
    native_path = extracted / ("native.xml" if provider == "Linux" else "gametest-results.xml")
    native = preflight.verify_report(native_path, expected)
    hosted_native = json.loads((extracted / ("result.json" if provider == "Linux" else "qualification.json")).read_bytes())
    if provider == "Windows":
        assert hosted_native["source_commit"] == SOURCE
        hosted_native = hosted_native["native"]
    assert all(hosted_native[key] == value for key, value in native.items())
    row = {
        "archive": archive_name, "archive_sha256": digest(HERE / archive_name),
        "native_report_sha256": digest(native_path), "native": native,
        "npc": replay_acquisition(extracted / "npc-aegis-acquisition", "npc", STAGE / provider.lower()),
    }
    if provider == "Linux":
        row["player"] = replay_acquisition(extracted / "god-acquisition", "god", STAGE / provider.lower())
        assert native["status"] == "fail" and native["passed"] == 54
        assert native["failed_or_duplicate"] == ["nativetankerusespaidwornwarhammerwithoutrankgrant"]
    else:
        row["units"] = windows.verify_units(extracted)
        qualification = json.loads((extracted / "qualification.json").read_bytes())
        assert row["units"] == qualification["units"]
        assert native["status"] == "pass" and native["passed"] == 55
    results[provider] = row

receipt = {
    "schema": 1, "kind": "independent_replay_of_original_first_attempt_preflight_artifacts",
    "source_commit": SOURCE,
    "source_tree": subprocess.check_output(["git", "rev-parse", "HEAD^{tree}"], cwd=ROOT, text=True).strip(),
    "original_run": 47227833447, "original_run_attempt": 1,
    "verifier_source_sha256": {name: digest(ROOT / "tools" / name) for name in (
        "verify_god_acquisition.py", "verify_npc_aegis_acquisition.py",
        "verify_phase6_workshop_preflight.py", "verify_phase6_workshop_windows.py",
    )},
    "results": results,
    "limits": [
        "This replays unchanged original artifacts through exact-source Python verifier functions; no Minecraft, JVM, Gradle or new native test ran.",
        "Temporary acquisition directories only map original archive member bytes to the verifier's expected filenames; they are not native worlds.",
        "Every declared source file was independently hashed against clean d9. Compiled class bytes were not retained in these artifacts; their declared manifest and original hosted workspace verification are preserved without a new independent compiled-byte claim.",
        "The original Linux55 lane remains failed. The independently successful Windows execution is separate; the single authorized later Linux attempt is not included here.",
    ],
}
text = json.dumps(receipt, indent=2) + "\n"
(HERE / "original-data-replay-review.json").write_text(text, encoding="utf-8")
print(json.dumps({
    "receipt": str(HERE / "original-data-replay-review.json"),
    "sha256": hashlib.sha256(text.encode()).hexdigest(),
    "Linux_native": results["Linux"]["native"],
    "Windows_native": results["Windows"]["native"],
    "Windows_units": results["Windows"]["units"]["passed"],
    "acquisition_source_counts": {p: {k: row[k]["source_files"] for k in ("npc", "player") if k in row} for p, row in results.items()},
}, indent=2))
