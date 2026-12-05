#!/usr/bin/env python3
"""Bind one compiled checkpoint to its exact published checkout and detect input drift.

Run capture after compilation/resource processing and before the native JVM.
Run verify-unchanged after that JVM. This records inputs; actual native XML and
feature-specific original-file readers remain the execution acceptance gates.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time

PROFILE = "pack-no-cities-no-transport-society-no-tacz"
TRANSPORT_PROFILE = "pack-cities-transport-society-no-tacz"
CLASS_ROOTS = ("addon/build/classes/java/main", "addon/build/classes/java/gameTest-" + PROFILE)
RESOURCE_ROOTS = ("addon/build/resources/main", "addon/build/resources/gameTest")
REQUIRED_CLASSES = (
    CLASS_ROOTS[0] + "/com/huntersandgates/HuntersGates.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/power/NativeManaPayments.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/mixin/NativeManaQuoteObservationMixin.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/NativeManaIntegrityGameTests.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/NativeSocietyPhysiologyGameTests.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/life/HunterPhysiologyState.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/life/HunterPhysiologyCodec.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/life/HunterPhysiologyServer.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/life/NativePhysiologyBridge.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/life/NativePhysiologyCarrier.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/mixin/HunterPhysiologyProfileMixin.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/progression/NpcFireResearch.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/families/fire/FireResearchAccess.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/families/fire/FireResearchDefinition.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/research/NativeFireResearchEvidence.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/research/NativeResearchParty.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/mixin/NativeFireResearchDamageMixin.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/mixin/NativeFireResearchPartyMixin.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/tournament/NativeSparringEvidence.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/NativeSparringReceipt.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/NativeSparringCodec.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/mixin/NativeSparringHitMixin.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/mixin/NativeSparringDamageMixin.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/NativeSocietySparringGameTests.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/mixin/NativeSparringBoutObservationMixin.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/mixin/NativeSparringCastObservationMixin.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/mixin/NativeSparringHealthObservationMixin.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/mixin/NativeSparringHitObservationMixin.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/dungeon/suppression/SuppressionGateRuntime.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/dungeon/suppression/SuppressionGateProfile.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/mixin/SuppressionGateMixin.class",
    CLASS_ROOTS[0] + "/com/huntersandgates/society/mixin/SuppressionSocietyGateMixin.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/NativeSocietySuppressionGateGameTests.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/NativeEpicPhysicalGameTests.class",
    CLASS_ROOTS[1] + "/com/huntersandgates/test/PvpBatchFixture.class",
)
REQUIRED_RESOURCES = (
    RESOURCE_ROOTS[0] + "/META-INF/neoforge.mods.toml",
    RESOURCE_ROOTS[0] + "/huntersgates.mixins.json",
    RESOURCE_ROOTS[0] + "/huntersgates.society.mixins.json",
    RESOURCE_ROOTS[0] + "/huntersgates.epic-physical.mixins.json",
    RESOURCE_ROOTS[0] + "/data/huntersgates/powers/catalog.json",
    RESOURCE_ROOTS[0] + "/data/huntersgates/slr/dungeons/ashglass_vault_v1.json",
    RESOURCE_ROOTS[0] + "/data/huntersgates/structure/gates/ashglass_vault_v1.nbt",
    RESOURCE_ROOTS[1] + "/META-INF/neoforge.mods.toml",
    RESOURCE_ROOTS[1] + "/huntersgates.game_test.sparring.mixins.json",
)
MAX_FILES = 30_000
MAX_FILE_BYTES = 64 * 1024 * 1024
MAX_MANIFEST_BYTES = 16 * 1024 * 1024


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def class_inputs(profile: str) -> tuple[tuple[str, ...], tuple[str, ...]]:
    require(profile in (PROFILE, TRANSPORT_PROFILE), "Unsupported compiled runtime profile")
    if profile == PROFILE:
        return CLASS_ROOTS, REQUIRED_CLASSES
    roots = (CLASS_ROOTS[0], "addon/build/classes/java/gameTest-" + TRANSPORT_PROFILE)
    required = (roots[0] + "/com/huntersandgates/HuntersGates.class",
                roots[0] + "/com/huntersandgates/transport/service/TransportService.class",
                roots[0] + "/com/huntersandgates/transport/service/TransportCalendar.class",
                roots[0] + "/com/huntersandgates/city/ui/CityTerminalPortal.class",
                roots[1] + "/com/huntersandgates/test/NativeTransportCalendarGameTests.class",
                roots[1] + "/com/huntersandgates/test/RoadFurnitureGameTests.class")
    return roots, required


def git(repository: Path, *args: str) -> bytes:
    result = subprocess.run(["git", *args], cwd=repository, capture_output=True, timeout=30, check=False)
    require(result.returncode == 0, "Git source binding rejected: " + " ".join(args[:3]))
    require(len(result.stdout) <= MAX_MANIFEST_BYTES, "Git source listing exceeded its bound")
    return result.stdout


def checksum(path: Path, repository: Path | None = None) -> str:
    require(path.is_file() and not path.is_symlink() and path.stat().st_size <= MAX_FILE_BYTES,
            "Missing, linked or oversized input: " + str(path))
    if repository is not None:
        require(path.resolve().is_relative_to(repository), "Input resolves outside its checkout: " + str(path))
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def source_state(repository: Path, expected: str) -> dict[str, str]:
    require(re.fullmatch(r"[0-9a-f]{40}", expected) is not None, "An exact published commit SHA is required")
    require(git(repository, "rev-parse", "HEAD").decode().strip() == expected,
            "Actual checkout HEAD differs from the requested published commit")
    git(repository, "diff", "--quiet", "HEAD")
    require(not git(repository, "ls-files", "--others", "--exclude-standard", "-z"),
            "Untracked source or acceptance input prevents a published-source claim")
    raw_paths = git(repository, "ls-files", "--cached", "-z")
    paths = [part.decode("utf-8") for part in raw_paths.split(b"\0") if part]
    require(0 < len(paths) <= MAX_FILES and len(set(paths)) == len(paths), "Missing, duplicate or excessive tracked source inputs")
    files = {}
    for relative in sorted(paths):
        path = Path(relative)
        require(not path.is_absolute() and ".." not in path.parts and "\\" not in relative,
                "Unsafe tracked source path")
        absolute = repository / path
        require(absolute.is_file() and not absolute.is_symlink() and absolute.resolve().is_relative_to(repository),
                "Tracked source is missing, linked or outside the checkout: " + relative)
        # Empty source files are legitimate tracked inputs (e.g. package markers).
        require(absolute.stat().st_size <= MAX_FILE_BYTES, "Tracked source file exceeds its bound")
        with absolute.open("rb") as stream:
            files[relative] = hashlib.file_digest(stream, "sha256").hexdigest()
    return files


def outputs(repository: Path, roots: tuple[str, ...], *, classes: bool,
            required: tuple[str, ...] | None = None) -> dict[str, str]:
    files = {}
    for relative_root in roots:
        directory = repository / relative_root
        require(directory.is_dir() and not directory.is_symlink() and directory.resolve().is_relative_to(repository),
                "Selected compiled output directory is absent or linked: " + relative_root)
        count = 0
        for path in sorted(directory.rglob("*")):
            require(not path.is_symlink(), "Compiled output contains a linked input")
            if not path.is_file() or classes and path.suffix != ".class":
                continue
            count += 1
            require(len(files) < MAX_FILES, "Compiled output inventory exceeded its bound")
            relative = path.relative_to(repository).as_posix()
            files[relative] = checksum(path, repository)
            if classes:
                with path.open("rb") as stream:
                    require(stream.read(4) == b"\xca\xfe\xba\xbe", "Selected output is not an actual JVM class: " + relative)
        require(count > 0, "Selected compiled output directory is empty: " + relative_root)
    if required is None:
        required = REQUIRED_CLASSES if classes else REQUIRED_RESOURCES
    require(set(required) <= files.keys(), "Selected checkpoint outputs are incomplete: " + ", ".join(sorted(set(required) - files.keys())))
    return files


def capture(repository: Path, expected: str, profile: str = PROFILE) -> dict:
    repository = repository.resolve()
    class_roots, required_classes = class_inputs(profile)
    sources = source_state(repository, expected)
    classes = outputs(repository, class_roots, classes=True, required=required_classes)
    resources = outputs(repository, RESOURCE_ROOTS, classes=False)
    # Detect source edits during a potentially nontrivial compiled inventory.
    require(source_state(repository, expected) == sources, "Source changed during checkpoint capture")
    return {"schema": 1, "source_mode": "published_commit", "head": expected,
            "capture_phase": "after_compilation_before_native", "captured_unix_ns": time.time_ns(),
            "runtime_profile": profile, "source_scope": "all_tracked_files", "untracked_scope": "all_nonignored_files", "class_roots": list(class_roots),
            "resource_roots": list(RESOURCE_ROOTS), "files": sources, "compiled_files": classes,
            "processed_resources": resources,
            "limits": "Input capture alone is not a native result. Required original XML and feature readers must pass separately."}


def read_manifest(path: Path, profile: str = PROFILE) -> tuple[dict, str]:
    class_roots, _ = class_inputs(profile)
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= MAX_MANIFEST_BYTES,
            "Missing, linked or oversized captured manifest")
    raw = path.read_bytes()
    data = json.loads(raw)
    require(type(data) is dict and set(data) == {"schema", "source_mode", "head", "capture_phase", "captured_unix_ns",
            "runtime_profile", "source_scope", "untracked_scope", "class_roots", "resource_roots", "files", "compiled_files", "processed_resources", "limits"},
            "Captured checkpoint manifest has unknown or missing fields")
    require(type(data["schema"]) is int and data["schema"] == 1 and data["source_mode"] == "published_commit"
            and data["capture_phase"] == "after_compilation_before_native" and data["runtime_profile"] == profile,
            "Wrong checkpoint source mode, capture phase, profile or schema")
    require(data["source_scope"] == "all_tracked_files" and data["untracked_scope"] == "all_nonignored_files" and data["class_roots"] == list(class_roots)
            and data["resource_roots"] == list(RESOURCE_ROOTS), "Captured checkpoint changed its selected input roots")
    require(type(data["captured_unix_ns"]) is int and data["captured_unix_ns"] > 0, "Invalid capture timestamp")
    for key in ("files", "compiled_files", "processed_resources"):
        mapping = data[key]
        require(type(mapping) is dict and 0 < len(mapping) <= MAX_FILES, "Missing or unbounded captured input map")
        for relative, value in mapping.items():
            require(type(relative) is str and not Path(relative).is_absolute() and ".." not in Path(relative).parts
                    and "\\" not in relative and type(value) is str and re.fullmatch(r"[0-9a-f]{64}", value) is not None,
                    "Malformed captured path/hash")
    return data, hashlib.sha256(raw).hexdigest()


def compare(before: dict[str, str], after: dict[str, str]) -> list[dict]:
    return [{"path": path, "before": before.get(path), "after": after.get(path)}
            for path in sorted(before.keys() | after.keys()) if before.get(path) != after.get(path)]


def verify_unchanged(repository: Path, expected: str, manifest: Path, expected_manifest_sha256: str,
                     profile: str = PROFILE) -> dict:
    repository = repository.resolve()
    class_roots, required_classes = class_inputs(profile)
    before, manifest_hash = read_manifest(manifest, profile)
    require(type(expected_manifest_sha256) is str and re.fullmatch(r"[0-9a-f]{64}", expected_manifest_sha256) is not None
            and manifest_hash == expected_manifest_sha256, "Captured manifest changed after the pre-native capture")
    require(before["head"] == expected, "Captured manifest belongs to another published commit")
    sources = source_state(repository, expected)
    classes = outputs(repository, class_roots, classes=True, required=required_classes)
    resources = outputs(repository, RESOURCE_ROOTS, classes=False)
    changed = {"source": compare(before["files"], sources), "compiled": compare(before["compiled_files"], classes),
               "resources": compare(before["processed_resources"], resources)}
    return {"schema": 1, "result": "PASS" if not any(changed.values()) else "FAIL", "source_commit": expected,
            "source_manifest_sha256": manifest_hash, "runtime_profile": profile, "checked_source_files": len(sources),
            "checked_compiled_files": len(classes), "checked_processed_resources": len(resources), "changed": changed,
            "limit": "This is an unchanged-input receipt; it does not replace actual native XML or original-owner verification."}


def write_new(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    # A retry must retain its previous originals under another output path.
    with path.open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(data, stream, indent=2, sort_keys=True)
        stream.write("\n")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("capture", "verify-unchanged"))
    parser.add_argument("--repository", type=Path, default=Path.cwd())
    parser.add_argument("--source", required=True)
    parser.add_argument("--runtime-profile", choices=(PROFILE, TRANSPORT_PROFILE), default=PROFILE,
                        help="Exact compiled profile required independently at capture and verification")
    parser.add_argument("--manifest", type=Path)
    parser.add_argument("--expected-manifest-sha256")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--github-output", type=Path,
                        help="Capture only: append the exact manifest SHA to this GitHub step output file")
    args = parser.parse_args()
    if args.action == "capture":
        require(args.manifest is None and args.expected_manifest_sha256 is None, "Capture does not accept an existing manifest")
        result = capture(args.repository, args.source, args.runtime_profile)
    else:
        require(args.manifest is not None and args.github_output is None,
                "Post-runtime verification needs the original capture manifest and cannot replace capture step outputs")
        result = verify_unchanged(args.repository, args.source, args.manifest, args.expected_manifest_sha256, args.runtime_profile)
    write_new(args.output, result)
    output_sha = checksum(args.output)
    if args.github_output is not None:
        with args.github_output.open("a", encoding="utf-8", newline="\n") as stream:
            stream.write("manifest_sha256=" + output_sha + "\n")
    print(json.dumps({"action": args.action, "result": result.get("result", "CAPTURED"), "output": str(args.output),
                      "sha256": output_sha, "source": args.source}, sort_keys=True))
    return 1 if result.get("result") == "FAIL" else 0


if __name__ == "__main__":
    raise SystemExit(main())
