"""Prepare the isolated Awakening candidate without changing active pack pins.

The generic definition contains only real upstream dependencies. An unpublished
addon is described separately by actual local bytes, never a fictional release
URL, CurseForge file or previously published artifact. This is preparation,
not gameplay acceptance, publication or Test Studio activation.
"""
from __future__ import annotations

import argparse
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import subprocess
import tomllib
import zipfile

import packlib

PROFILE = "alpha1-awakening-v1"
VERSION = "0.7.1-alpha.1"
LOCK = "addon/alpha1-waystones.lock.json"
CONFIGS = "profiles/alpha1-awakening/overrides"
TRANSPORT_PROJECTS = frozenset({266707, 658286, 388908})
PROVIDERS = {245755: (10031522, "waystones", "21.1.48"), 531761: (10032224, "balm", "21.0.68")}
DELIVERY_FIELDS = ("name", "projectID", "fileID", "filename", "url", "sha256", "size", "side", "source")


def require(condition, message):
    if not condition:
        raise packlib.PackError(message)


def encoded(value):
    return (json.dumps(value, indent=2, sort_keys=True, allow_nan=False) + "\n").encode()


def audit(root: Path) -> dict:
    lock = packlib.read_json(Path(root) / LOCK)
    require(type(lock) is dict and type(lock.get("schema")) is int and lock["schema"] == 1
            and lock.get("minecraft") == "1.21.1" and lock.get("neoforge") == "21.1.259"
            and lock.get("profile") == PROFILE and lock.get("scope") == "isolated-alpha1-candidate"
            and lock.get("approvedForActivation") is False, "Unexpected Alpha 1 dependency audit.")
    mods = lock.get("mods")
    require(type(mods) is list and len(mods) == 2, "Alpha 1 requires both reviewed Waystones providers.")
    seen = set()
    for mod in mods:
        identity = mod.get("projectID")
        require(identity in PROVIDERS and identity not in seen, "Unknown or duplicate Alpha 1 provider.")
        seen.add(identity)
        require((mod.get("fileID"), mod.get("modId"), mod.get("modVersion")) == PROVIDERS[identity]
                and mod.get("runtimeGroup") == "alpha1-waystones", "Changed Alpha 1 provider identity.")
        packlib._curseforge({key: mod[key] for key in DELIVERY_FIELDS})
    return lock


def delivery_pins(root: Path) -> list[dict]:
    # Provenance fields are retained in the audit. They are not invented generic
    # runtime groups or a second external-artifact protocol in packlib.
    return [{key: mod[key] for key in DELIVERY_FIELDS} for mod in audit(root)["mods"]]


def verify_archive(path: Path, mod: dict, lock: dict) -> None:
    require(path.is_file() and not path.is_symlink() and path.stat().st_size == mod["size"]
            and packlib.file_hash(path) == mod["sha256"], "Alpha 1 provider bytes differ: " + mod["filename"])
    with zipfile.ZipFile(path) as jar:
        metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())
        mods = metadata.get("mods", [])
        require(len(mods) == 1 and mods[0].get("modId") == mod["modId"]
                and mods[0].get("version") == mod["modVersion"], "Alpha 1 native mod identity differs.")
        actual = {x["modId"]: x["versionRange"] for x in metadata.get("dependencies", {}).get(mod["modId"], [])
                  if x.get("type") == "required"}
        expected = {x["dependency"]: x["range"] for x in lock["requiredEdges"] if x["owner"] == mod["modId"]}
        require(actual == expected, "Alpha 1 transitive dependency requirements differ.")
        for nested in lock["embeddedProviders"]:
            if nested["provider"] != mod["modId"]:
                continue
            data = jar.read(nested["path"])
            require(len(data) == nested["size"] and hashlib.sha256(data).hexdigest() == nested["sha256"],
                    "Alpha 1 embedded dependency differs.")


def prepare_dependencies(root: Path, fetch=None) -> list[Path]:
    root = Path(root).resolve()
    lock = audit(root)
    destination = root / "addon/.runtime-libs"
    cache = root / "addon/.runtime-cache"
    destination.mkdir(parents=True, exist_ok=True)
    result = []
    for mod in lock["mods"]:
        path = packlib.inside(root, destination / mod["filename"])
        if not path.is_file() or path.stat().st_size != mod["size"] or packlib.file_hash(path) != mod["sha256"]:
            pin = {key: mod[key] for key in DELIVERY_FIELDS}
            packlib.atomic(path, packlib.mod_bytes(pin, cache, fetch=fetch or packlib.download))
        verify_archive(path, mod, lock)
        result.append(path)
        print("Verified Alpha 1 compile provider: " + mod["filename"])
    return result


def runtime_pins(root: Path) -> list[dict]:
    _, lock = packlib.validate(root)
    pins = [deepcopy(m) for m in lock["mods"] + lock.get("external_runtime", [])
            if m.get("runtimeGroup") != "transport" and m.get("projectID") not in TRANSPORT_PROJECTS]
    pins.extend(delivery_pins(root))
    require(len({packlib.dependency_identity(m) for m in pins}) == len(pins), "Duplicate Alpha 1 dependency.")
    require(len({m["filename"].casefold() for m in pins}) == len(pins), "Duplicate Alpha 1 archive name.")
    return pins


def definition(root: Path) -> tuple[dict, dict, dict[str, bytes]]:
    root = Path(root).resolve()
    manifest, lock = deepcopy(packlib.validate(root))
    pins = runtime_pins(root)
    manifest["name"] = "Hunters & Gates — Alpha 1: Awakening (candidate)"
    manifest["version"] = VERSION
    lock["schema"] = 3
    lock["mods"] = [pin for pin in pins if "fileID" in pin]
    lock["external_runtime"] = [pin for pin in pins if "fileID" not in pin]
    # Unpublished candidate bytes have a separate local descriptor, below.
    lock["first_party"] = []
    manifest["files"] = [{"projectID":m["projectID"], "fileID":m["fileID"], "required":True} for m in lock["mods"]]
    files = {name: (root/name).read_bytes() for name in lock["overrides"]}
    for path in sorted((root/CONFIGS).rglob("*")):
        if path.is_file():
            files["overrides/" + path.relative_to(root/CONFIGS).as_posix()] = path.read_bytes()
    lock["overrides"] = {name: hashlib.sha256(data).hexdigest() for name, data in files.items()}
    return manifest, lock, files


def prepare_candidate(root: Path, destination: Path, addon: Path) -> dict:
    return _prepare_candidate(root, destination, addon, profile=PROFILE, version=VERSION,
                              definition_builder=definition, runtime_pins_builder=runtime_pins)


def _prepare_candidate(root: Path, destination: Path, addon: Path, *, profile: str, version: str,
                       definition_builder, runtime_pins_builder) -> dict:
    """Prepare one explicitly selected source definition, never a descriptor-selected profile."""
    root = Path(root).resolve()
    destination, addon = Path(destination).absolute(), Path(addon).absolute()
    require(destination.is_relative_to(root/"addon/build") and not destination.exists(),
            "Candidate output must be a new directory under addon/build; existing profiles and saves are never touched.")
    require(addon.is_relative_to(root/"addon/build/libs") and addon.is_file() and not addon.is_symlink(),
            "Use the actual newly built addon from addon/build/libs.")
    destination, addon = packlib.inside(root, destination), packlib.inside(root, addon)
    require(addon.name == "huntersgates-" + version + ".jar",
            "Use the exact versioned production addon filename.")
    import publish_power_release as publication
    addon_bytes = addon.read_bytes()
    publication.inspect_jar(addon_bytes, version, require_provider=True)
    source = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
    tree = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD^{tree}"], text=True).strip()
    require(not subprocess.check_output(["git", "-C", str(root), "status", "--porcelain", "--untracked-files=all"]),
            "Candidate preparation requires clean committed source.")
    manifest, lock, files = definition_builder(root)
    destination.mkdir(parents=True)
    for name, data in {"manifest.json":encoded(manifest), "pack.lock.json":encoded(lock), **files}.items():
        target = destination/name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
    packlib.validate(destination)
    local = destination/"local-addon"/addon.name
    local.parent.mkdir()
    local.write_bytes(addon_bytes)
    record = {"schema":1, "profile":profile, "status":"prepared-not-accepted", "source_commit":source, "source_tree":tree,
              "version":version, "publication_allowed":False, "studio_activation_allowed":False,
              "new_world_only":True, "local_addon":{"path":local.relative_to(destination).as_posix(),
                  "sha256":packlib.file_hash(local), "size":local.stat().st_size},
              "third_party":runtime_pins_builder(root), "definition_sha256":{
                  name:packlib.file_hash(destination/name) for name in ("manifest.json", "pack.lock.json")},
              "pending":["native_reduced_runtime", "natural_survival", "same_world_reopen", "rendered", "windows_singleplayer", "final_acceptance"]}
    (destination/"candidate.json").write_bytes(encoded(record))
    return record


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--fetch", action="store_true")
    parser.add_argument("--candidate", type=Path)
    parser.add_argument("--addon", type=Path)
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    if args.fetch:
        prepare_dependencies(root)
    elif args.candidate and args.addon:
        print(json.dumps(prepare_candidate(root, args.candidate, args.addon), indent=2))
    else:
        print(json.dumps({"profile":PROFILE, "runtime_pins":runtime_pins(root)}, indent=2))
