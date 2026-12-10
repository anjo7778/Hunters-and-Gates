"""Qualify the isolated Dungeon Expansion / SLS presentation policy.

This proves exact config isolation and existing rendered coverage, not post-Architect
status-key routing. Never modify the managed config or donor archives.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PROFILES = {"pinned": ("client-test-world", True), "prefer-sls": ("slr-system-client-off", False)}
CONFIG = Path("config/slrdungeons-common.toml")
PROJECTS = {1003429: "slr", 1666256: "sls", 1679201: "dungeons"}
MARKERS = {
    "slr": (b"key.sololeveling.open_panel", b"architect", b"statuspanel"),
    "sls": (b"canUseSystem", b"SystemHudManager", b"openSkillsFromSlrPanel", b"StatusScreen"),
    "dungeons": (b"replaceTheirSystem", b"architect", b"StatusScreen", b"SystemHudManager"),
}


def verify_config(managed: dict, actual: dict, profile: str) -> None:
    import copy
    expected = copy.deepcopy(managed)
    if expected.get("dungeons", {}).get("replaceTheirSystem") is not True:
        raise ValueError("Managed Dungeon Expansion presentation policy is not the pinned true setting")
    wanted = PROFILES[profile][1]
    expected["dungeons"]["replaceTheirSystem"] = wanted
    if actual.get("dungeons", {}).get("replaceTheirSystem") is not wanted:
        raise ValueError("Runtime config does not retain the requested presentation setting")
    if actual != expected:
        raise ValueError("Isolated runtime changed another Dungeon Expansion setting")


def inspect_routes(root: Path) -> dict:
    lock = json.loads((root / "pack.lock.json").read_text(encoding="utf-8"))
    observed = {}
    for project, role in PROJECTS.items():
        matches = [m for m in lock["mods"] if m.get("projectID") == project]
        if len(matches) != 1:
            raise ValueError("Expected unique locked dependency: " + role)
        pin = matches[0]
        jar = root / "addon/.runtime-libs" / pin["filename"]
        if jar.is_symlink() or not jar.is_file() or jar.stat().st_size != pin["size"]:
            raise ValueError("Missing or invalid exact dependency: " + role)
        with jar.open("rb") as stream:
            digest = hashlib.file_digest(stream, "sha256").hexdigest()
        if digest != pin["sha256"]:
            raise ValueError("Dependency hash mismatch: " + role)
        hits = {}
        with zipfile.ZipFile(jar) as archive:
            entries = archive.infolist()
            if len(entries) > 100000:
                raise ValueError("Excessive archive entries: " + role)
            for info in entries:
                if not info.filename.endswith(".class"):
                    continue
                if info.file_size > 4 * 1024 * 1024:
                    raise ValueError("Oversized class: " + role)
                data = archive.read(info)
                found = [marker.decode("ascii") for marker in MARKERS[role]
                         if marker.lower() in data.lower()]
                if found:
                    hits[info.filename[:-6].replace("/", ".")] = found
            if not hits or len(hits) > 1500:
                raise ValueError("Missing or excessive routing candidates: " + role)
        observed[role] = {"file_id": pin["fileID"], "filename": pin["filename"],
                          "sha256": digest, "candidate_classes": dict(sorted(hits.items()))}
    if not any("replaceTheirSystem" in markers for markers in observed["dungeons"]["candidate_classes"].values()):
        raise ValueError("Exact Dungeon Expansion presentation setting is not referenced by any class")
    return {"scope": "read-only-routing-candidate-inventory", "archives": observed,
            "native_key_route_proven": False, "post_architect_route_proven": False}


def verify(profile: str, source: str, root: Path = ROOT) -> dict:
    from verify_client_smoke import verify as verify_rendered
    if not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    directory = root / "addon/build" / PROFILES[profile][0]
    managed_path = root / "overrides" / CONFIG
    actual_path = directory / CONFIG
    managed = tomllib.loads(managed_path.read_text(encoding="utf-8"))
    if actual_path.is_symlink() or not actual_path.is_file():
        raise ValueError("Missing original isolated runtime configuration")
    actual = tomllib.loads(actual_path.read_text(encoding="utf-8"))
    verify_config(managed, actual, profile)
    evidence = directory / "client-evidence"
    result = json.loads((evidence / "result.json").read_text(encoding="utf-8"))
    if result.get("source_commit") != source or result.get("status") != "passed" or result.get("verification_scope") != "full":
        raise ValueError("Expected complete successful exact-source rendered evidence")
    verify_rendered(evidence, expected=source)
    return {"schema": 1, "scope": "isolated-sls-presentation-regression",
            "source_commit": source, "profile": profile,
            "replaceTheirSystem": PROFILES[profile][1],
            "managed_policy_preserved": True,
            "other_dungeon_config_values_unchanged": True,
            "full_rendered_regression_passed": True,
            "native_equipped_window": result["native_sls_window"],
            "native_status_key_route_proven": False,
            "post_architect_route_proven": False,
            "approved_for_activation": False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", choices=PROFILES)
    parser.add_argument("--source")
    parser.add_argument("--inspect-routes", action="store_true")
    args = parser.parse_args()
    if args.inspect_routes:
        if args.profile or args.source:
            parser.error("Routing inventory is separate from rendered qualification")
        result = inspect_routes(ROOT)
    else:
        if not args.profile or not args.source:
            parser.error("Both --profile and --source are required")
        result = verify(args.profile, args.source)
    print(json.dumps(result, indent=2))
