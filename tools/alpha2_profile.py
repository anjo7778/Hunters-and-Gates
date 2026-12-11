"""Prepare the isolated Age of Monarchs development candidate.

This foundation reuses the exact Awakening dependencies and reduced-world
configuration. Only its display/version and new-world release identity differ.
It does not activate advanced routes, qualify gameplay or publish an addon.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import tomllib

import alpha1_profile as awakening
import packlib

PROFILE = "alpha2-age-of-monarchs-v1"
VERSION = "0.8.0-alpha.1"
CONFIGS = "profiles/alpha2-age-of-monarchs/overrides"
RELEASE_CONFIG = "overrides/config/huntersgates-release.toml"

# These remain the original reviewed provider audit and delivery identities.
# Alpha 2 does not relabel the audit as new provider approval or duplicate pins.
audit = awakening.audit
runtime_pins = awakening.runtime_pins
verify_archive = awakening.verify_archive


def definition(root: Path) -> tuple[dict, dict, dict[str, bytes]]:
    root = Path(root).resolve()
    manifest, lock, files = awakening.definition(root)
    config = packlib.inside(root, root / CONFIGS / "config/huntersgates-release.toml")
    awakening.require(sorted(path for path in (root / CONFIGS).rglob("*") if path.is_file()) == [config],
                      "Alpha 2 foundation overrides only its release profile configuration.")
    data = config.read_bytes()
    awakening.require(tomllib.loads(data.decode()) == {"profile": PROFILE},
                      "Alpha 2 requires its separate new-world release profile identity.")
    manifest["name"] = "Hunters & Gates — Alpha 2: Age of Monarchs (development candidate)"
    manifest["version"] = VERSION
    files[RELEASE_CONFIG] = data
    lock["overrides"][RELEASE_CONFIG] = hashlib.sha256(data).hexdigest()
    return manifest, lock, files


def prepare_candidate(root: Path, destination: Path, addon: Path) -> dict:
    return awakening._prepare_candidate(root, destination, addon, profile=PROFILE, version=VERSION,
                                         definition_builder=definition, runtime_pins_builder=runtime_pins)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate", type=Path)
    parser.add_argument("--addon", type=Path)
    args = parser.parse_args()
    if bool(args.candidate) != bool(args.addon):
        parser.error("--candidate and --addon must be supplied together")
    root = Path(__file__).resolve().parents[1]
    if args.candidate:
        print(json.dumps(prepare_candidate(root, args.candidate, args.addon), indent=2))
    else:
        print(json.dumps({"profile": PROFILE, "version": VERSION, "runtime_pins": runtime_pins(root)}, indent=2))
