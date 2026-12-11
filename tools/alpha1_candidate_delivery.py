"""Prepare a new manual client directory from an actual unpublished Alpha 1 build.

This copies inspected local addon bytes, verified original dependencies and the
reviewed configs. It neither installs a launcher/profile nor starts Minecraft,
changes accounts, activates Test Studio or marks a release accepted/published.
"""
from __future__ import annotations

import argparse
from dataclasses import dataclass, field
import io
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import tomllib
import zipfile

import alpha1_profile as alpha
import packlib
import publish_power_release as publication

SOURCE = re.compile(r"[a-f0-9]{40}\Z")
DIGEST = re.compile(r"[a-f0-9]{64}\Z")
RUNTIME_COUNT = 24


def require(condition, message):
    if not condition:
        raise packlib.PackError(message)


def plain_path(path: Path) -> Path:
    path = Path(path).expanduser().absolute()
    require(path.resolve() == path and not any(packlib.linked(part) for part in (path, *path.parents)),
            "Linked or redirected candidate paths are not supported.")
    return path


def new_directory(path: Path, *, candidate: Path | None = None, source_root: Path | None = None,
                  evidence: bool = False) -> Path:
    """Exclusively claim one new directory; never repair or merge an instance."""
    path = plain_path(path)
    require(not path.exists() and path.parent.is_dir(),
            "Choose a new destination inside an existing explicit parent; existing folders are preserved.")
    for part in path.parts:
        token = re.sub(r"[ _-]", "", part.casefold())
        require(part.casefold() not in {"saves", ".minecraft", "instances"}
                and "teststudio" not in token and not token.startswith("mts"),
                "Candidate delivery cannot target a save, managed launcher instance or Test Studio tree.")
    if candidate is not None:
        require(not path.is_relative_to(candidate), "Prepared candidate evidence is read-only.")
    if source_root is not None and path.is_relative_to(source_root):
        require(path.is_relative_to(source_root / "addon/build")
                or evidence and path.is_relative_to(source_root / "test-results"),
                "Inside the source checkout, use a new ignored build directory or a separate evidence directory.")
    path.mkdir(mode=0o700)
    return path


@dataclass(frozen=True)
class Candidate:
    root: Path
    folder: Path
    record: dict
    manifest: dict
    lock: dict
    configs: dict[str, bytes]
    addon: bytes = field(repr=False)
    embedded_provider: dict | None = field(repr=False)


def read_candidate(root: Path, folder: Path, source: str, addon_sha256: str | None = None) -> Candidate:
    """Bind the local build descriptor to independent source and original bytes."""
    return _read_profile_candidate(root, folder, source, addon_sha256, release=alpha, label="Alpha 1")


def _read_profile_candidate(root: Path, folder: Path, source: str, addon_sha256: str | None,
                            *, release, label: str) -> Candidate:
    """Shared byte checks; callers explicitly select their reviewed definition.

    The public Alpha 1 entry point stays fixed to Alpha 1. The descriptor never
    selects a profile implementation or broadens the accepted release identity.
    """
    root, folder = plain_path(root), plain_path(folder)
    require(bool(SOURCE.fullmatch(source)), "An independent full candidate source SHA is required.")
    require(folder.is_dir(), f"The actual prepared {label} candidate directory is required.")
    record = packlib.read_native_json(packlib.inside(folder, folder / "candidate.json"))
    require(type(record) is dict and type(record.get("schema")) is int and record["schema"] == 1
            and record.get("profile") == release.PROFILE and record.get("version") == release.VERSION
            and record.get("status") == "prepared-not-accepted"
            and record.get("publication_allowed") is False and record.get("studio_activation_allowed") is False
            and record.get("new_world_only") is True and record.get("source_commit") == source,
            f"Only the exact prepared, unpublished and unaccepted {label} candidate is admitted.")
    head = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
    tree = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD^{tree}"], text=True).strip()
    require(head == source and record.get("source_tree") == tree,
            "Candidate source and tree must match this exact checkout, not a version label.")
    require(not subprocess.check_output(["git", "-C", str(root), "status", "--porcelain", "--untracked-files=all"]),
            "Candidate qualification requires clean committed source.")
    manifest, lock = packlib.validate(folder)
    expected_manifest, expected_lock, configs = release.definition(root)
    require(tomllib.loads(configs.get("overrides/config/huntersgates-release.toml", b"").decode()).get("profile") == release.PROFILE
            and tomllib.loads(configs.get("overrides/config/waystones-common.toml", b"").decode()).get("teleports", {}).get("enableCosts") is False,
            f"The source must contain the actual reviewed {label} runtime configuration.")
    require(manifest == expected_manifest and lock == expected_lock and not lock.get("first_party"),
            f"Candidate definition must match the reviewed {label} profile with no fictional published addon pin.")
    require(record.get("definition_sha256") == {name: packlib.file_hash(folder / name)
                                               for name in ("manifest.json", "pack.lock.json")},
            "Original candidate definition hashes do not match.")
    pins = release.runtime_pins(root)
    ordered = lambda values: sorted(values, key=lambda value: value["filename"].casefold())
    require(record.get("third_party") == pins and ordered(packlib.all_mods(lock)) == ordered(pins)
            and len(pins) == RUNTIME_COUNT and all(pin["side"] == "both" for pin in pins),
            "The complete reviewed twenty-four original dependencies are required.")
    for name, data in configs.items():
        require((folder / name).read_bytes() == data, "Candidate configuration differs from its exact source: " + name)
    local = record.get("local_addon")
    require(type(local) is dict and set(local) == {"path", "sha256", "size"} and type(local.get("path")) is str
            and type(local.get("sha256")) is str and bool(DIGEST.fullmatch(local["sha256"]))
            and type(local.get("size")) is int and 0 < local["size"] <= publication.MAX_JAR,
            "The candidate must describe bounded actual local addon bytes.")
    relative = packlib.relative(local["path"])
    require(relative.parts == ("local-addon", "huntersgates-" + release.VERSION + ".jar"),
            "Only the actual prepared production addon path is admitted.")
    path = packlib.inside(folder, folder.joinpath(*relative.parts))
    require(path.is_file() and path.stat().st_size == local["size"] and packlib.file_hash(path) == local["sha256"],
            "The actual local addon does not match its original candidate size/hash.")
    if addon_sha256 is not None:
        require(bool(DIGEST.fullmatch(addon_sha256)) and addon_sha256 == local["sha256"],
                "The candidate addon differs from the independently supplied build digest.")
    addon = path.read_bytes()
    embedded = publication.inspect_jar(addon, release.VERSION, require_provider=True)
    with zipfile.ZipFile(io.BytesIO(addon)) as jar:
        require({"com/huntersandgates/release/Alpha1Profile.class",
                 "com/huntersandgates/release/Alpha1Policy.class",
                 "com/huntersandgates/integration/waystones/Alpha1Waystones.class"}.issubset(jar.namelist()),
                f"The built production addon must actually contain its {label} admission and travel owners.")
    return Candidate(root, folder, record, manifest, lock, configs, addon, embedded)


def install_payload(candidate: Candidate, destination: Path, cache: Path, *, fetch=packlib.download) -> dict:
    """Populate a caller-owned new directory, retaining exact downloaded identities."""
    return _install_profile_payload(candidate, destination, cache, release=alpha, fetch=fetch)


def _install_profile_payload(candidate: Candidate, destination: Path, cache: Path,
                             *, release, fetch=packlib.download) -> dict:
    """Use the same explicit definition for candidate admission and installation."""
    destination, cache = plain_path(destination), plain_path(cache)
    require(destination.is_dir() and not any(destination.iterdir()),
            "Payload installation requires the newly claimed, empty destination.")
    require(candidate.record.get("profile") == release.PROFILE and candidate.record.get("version") == release.VERSION,
            "Candidate identity differs from the explicit delivery profile.")
    mods = destination / "mods"
    mods.mkdir()
    receipt = {"profile": release.PROFILE, "source_commit": candidate.record["source_commit"],
               "source_tree": candidate.record["source_tree"], "version": release.VERSION,
               "candidate_descriptor_sha256": packlib.file_hash(candidate.folder / "candidate.json"),
               "definition_sha256": candidate.record["definition_sha256"], "mods": [], "files": {},
               "publication_allowed": False, "studio_activation_allowed": False, "new_world_only": True}
    audit = release.audit(candidate.root)
    for pin in packlib.all_mods(candidate.lock):
        data = packlib.mod_bytes(pin, cache, fetch=fetch)
        path = packlib.inside(destination, mods / pin["filename"])
        packlib.atomic(path, data)
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            descriptor = "META-INF/neoforge.mods.toml" if "META-INF/neoforge.mods.toml" in jar.namelist() else "META-INF/mods.toml"
            metadata = tomllib.loads(jar.read(descriptor).decode("utf-8"))
        receipt["mods"].append({"filename": pin["filename"], "sha256": pin["sha256"], "size": pin["size"],
                                "url": pin["url"], "side": pin["side"],
                                "mod_ids": [item["modId"] for item in metadata.get("mods", [])]})
        for audited in audit["mods"]:
            if audited["filename"] == pin["filename"]:
                release.verify_archive(path, audited, audit)
        receipt["files"]["mods/" + pin["filename"]] = {"sha256": packlib.file_hash(path), "size": path.stat().st_size}
    filename = "huntersgates-" + release.VERSION + ".jar"
    packlib.atomic(mods / filename, candidate.addon)
    receipt["local_addon"] = {"filename": filename, "sha256": packlib.file_hash(mods / filename),
                               "size": (mods / filename).stat().st_size, "embedded_provider": candidate.embedded_provider}
    receipt["files"]["mods/" + filename] = {key: receipt["local_addon"][key] for key in ("sha256", "size")}
    for name, data in candidate.configs.items():
        target = packlib.inside(destination, destination / name.removeprefix("overrides/"))
        packlib.atomic(target, data)
        receipt["files"][target.relative_to(destination).as_posix()] = {"sha256": packlib.file_hash(target), "size": target.stat().st_size}
    verify_archives(destination, receipt)
    return receipt


def verify_archives(destination: Path, receipt: dict) -> None:
    expected = {name: value for name, value in receipt["files"].items() if name.startswith("mods/")}
    actual = {path.relative_to(destination).as_posix() for path in (destination / "mods").iterdir()}
    require(actual == set(expected), "Installed candidate must retain exactly its original twenty-five archives.")
    for name, identity in expected.items():
        path = packlib.inside(destination, destination / name)
        require(path.is_file() and path.stat().st_size == identity["size"] and packlib.file_hash(path) == identity["sha256"],
                "Installed archive changed: " + name)


def prepare_client(root: Path, folder: Path, destination: Path, source: str, addon_sha256: str | None = None) -> dict:
    candidate = read_candidate(root, folder, source, addon_sha256)
    destination = new_directory(destination, candidate=candidate.folder, source_root=candidate.root)
    result = {"schema": 1, "profile": alpha.PROFILE, "status": "failed", "source_commit": source,
              "scope": "prepared manual client files only; not installed-loader, launch, gameplay or release acceptance",
              "client_gameplay": "not-tested", "publication_allowed": False, "studio_activation_allowed": False}
    try:
        with tempfile.TemporaryDirectory(prefix="hunters-gates-alpha1-downloads-") as directory:
            result["installed"] = install_payload(candidate, destination, Path(directory))
        result["manual_loader"] = {"minecraft": "1.21.1", "neoforge": candidate.lock["neoforge"], "java_major": 21,
                                   "game_directory": str(destination)}
        instructions = (
            "Hunters & Gates — Alpha 1: Awakening candidate\n\n"
            "Prepared from source " + source + ". This candidate is awaiting acceptance.\n"
            "Required client: Minecraft 1.21.1, NeoForge " + candidate.lock["neoforge"] + ", Java 21.\n"
            "Use your existing launcher account. Create a separate manual NeoForge client profile\n"
            "whose game directory is this new folder. This tool has not installed or changed a launcher.\n"
            "Create a NEW normal Survival world with generated structures. Seed 9 is the qualification scenario.\n"
            "Keep earlier saves and Test Studio profiles in their original locations.\n"
            "Prepared files do not prove launch, native gameplay, rendering or release acceptance.\n"
        )
        packlib.atomic(destination / "ALPHA1-CLIENT.txt", instructions.encode("utf-8"))
        result["status"] = "prepared-not-accepted"
    except Exception as error:
        result["error"] = str(error)
        raise
    finally:
        packlib.write_json(destination / "alpha1-candidate-install.json", result)
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate", type=Path, required=True)
    parser.add_argument("--destination", type=Path, required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--addon-sha256")
    args = parser.parse_args()
    try:
        result = prepare_client(Path(__file__).resolve().parents[1], args.candidate, args.destination,
                                args.source, args.addon_sha256)
        print(json.dumps(result, indent=2))
        return 0
    except Exception as error:
        print("Alpha 1 client preparation failed: " + str(error), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
