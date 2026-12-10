"""Prepare, fetch and verify the separate native parking definition.

This tool never activates a profile. Staging requires both real published assets
and their independently verified direct-tag/source receipts. The installer is
the exact Studio library; only its bounded immutable definition reader is
adapted here so this repository does not need to ship Studio's UI.
"""
from __future__ import annotations

import argparse
import base64
from copy import deepcopy
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

import city_provider_inspector as inspector
import native_city_profile as native
import packlib as pack
import publish_city_provider_release as publication

REPOSITORY = native.REPOSITORY
VERSION = native.CORE_VERSION + "-native-city-parking.1"
STUDIO = {"repository":"anjo7778/Minecraft-Test-Studio", "version":"0.5.5",
          "revision":"6bb0c14c1042334989d1d7e2de4f4ed07fcc4a55",
          "tree":"1736a8b5dc2db17dc30b601e405deeafd288718d"}
MIRRORS = {
    "tools/packlib.py":"c763a50d68b1a2dd71f1218f5426f3ef626b86ad2504a14fcf5047866598da43",
    "tools/native_city_profile.py":"c2209ac988e62d327d3f49ed303de9961c92803cc1f1a3812fd68c7f9604b8ad",
    "tools/city_provider_inspector.py":"83a1696dcfee3e6f97f5410435b68c47e667d9f8f120a80b32d52f8df8ace288",
    "tools/patch_automobility.py":"0d1cdadd3edefb56dbab876fcf14b9a2c43fbec77fef2f37428909c36e97df1b",
}
SOURCE_FILES = ("manifest.json", "pack.lock.json", "addon/dependencies.lock.json", inspector.LOCK)
DEFINITION_FILE_LIMIT = 2 * 1024 * 1024
DEFINITION_TOTAL_LIMIT = 32 * 1024 * 1024
DEFINITION_FILE_COUNT = 3000
DEFINITION_API_LIMIT = 3 * 1024 * 1024


def require(condition, message):
    if not condition:
        raise pack.PackError(message)


def encoded(value):
    return (json.dumps(value, sort_keys=True, indent=2, allow_nan=False) + "\n").encode("utf-8")


def parsed(data):
    try:
        return inspector._json(data)
    except (ValueError, UnicodeError, TypeError) as error:
        raise pack.PackError("Invalid or ambiguous native definition JSON.") from error


def blob_id(data):
    return hashlib.sha1(b"blob " + str(len(data)).encode("ascii") + b"\0" + data).hexdigest()


def read_bounded(path, limit=DEFINITION_FILE_LIMIT):
    path = Path(path)
    pack.inside(path.parent, path)
    require(path.is_file() and path.stat().st_size <= limit, "Missing or oversized input: " + str(path))
    with path.open("rb") as stream:
        data = stream.read(limit + 1)
    require(len(data) <= limit, "Input changed beyond its read bound.")
    return data


def verify_mirrors(root):
    root = Path(root).resolve()
    receipt = parsed(read_bounded(root/"tools/studio-delivery-source.json"))
    require(type(receipt) is dict and set(receipt) == {"schema", "upstream", "files"}
            and type(receipt["schema"]) is int and receipt["schema"] == 1
            and receipt["upstream"] == STUDIO and type(receipt["files"]) is dict
            and set(receipt["files"]) == set(MIRRORS), "Unreviewed Studio delivery mirror source.")
    for name, checksum in MIRRORS.items():
        data = read_bounded(root/name)
        expected = {"upstream_path":Path(name).name, "sha256":checksum,
                    "git_blob":blob_id(data), "size":len(data)}
        require(pack.digest(data) == checksum and receipt["files"][name] == expected,
                "Shared Studio delivery code or its source receipt changed: " + name)
    return receipt


def git(root, *arguments):
    completed = subprocess.run(["git", "-C", str(root), *arguments], check=False,
                               stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=30)
    require(completed.returncode == 0, "Immutable Git source could not be read: " + " ".join(arguments[:2]))
    return completed.stdout


def source_state(root, expected):
    require(type(expected) is str and bool(inspector.REVISION.fullmatch(expected)), "A full exact source commit is required.")
    head = git(root, "rev-parse", "HEAD").decode("ascii").strip()
    status = git(root, "status", "--porcelain", "--untracked-files=all")
    require(head == expected and not status, "Delivery proof requires the same clean source commit before and after execution.")
    return {"commit":head, "tree":git(root, "rev-parse", "HEAD^{tree}").decode("ascii").strip(), "clean":True}


class GitSource:
    """Read original tracked blobs at the independently published source/tree."""
    def __init__(self, root, commit, tree):
        require(all(type(value) is str and bool(inspector.REVISION.fullmatch(value)) for value in (commit, tree)),
                "Published source commit and tree must be exact Git identities.")
        self.root, self.commit, self.tree = Path(root).resolve(), commit, tree
        actual = git(self.root, "rev-parse", commit + "^{tree}").decode("ascii").strip()
        require(actual == tree, "Published pair source tree differs from the original Git commit.")
        self.hashes = {}

    def entries(self, prefix):
        pack.relative(prefix)
        raw = git(self.root, "ls-tree", "-rz", "--full-tree", self.commit, "--", prefix)
        require(len(raw) <= DEFINITION_API_LIMIT, "Source file inventory exceeds its unchanged bound.")
        result = {}
        for row in raw.split(b"\0"):
            if not row:
                continue
            metadata, separator, name = row.partition(b"\t")
            require(bool(separator), "Malformed source tree entry.")
            parts = metadata.decode("ascii").split()
            name = name.decode("utf-8")
            pack.relative(name)
            require(len(parts) == 3 and parts[0] in {"100644", "100755"} and parts[1] == "blob"
                    and bool(inspector.REVISION.fullmatch(parts[2])) and name.casefold() not in {key.casefold() for key in result},
                    "Unsafe or ambiguous source file.")
            result[name] = parts[2]
        require(len(result) <= DEFINITION_FILE_COUNT, "Source file count exceeds its unchanged bound.")
        return result

    def read(self, name):
        pack.relative(name)
        entries = self.entries(name)
        require(set(entries) == {name}, "Missing original source file: " + name)
        identity = entries[name]
        size = int(git(self.root, "cat-file", "-s", identity))
        require(0 <= size <= DEFINITION_FILE_LIMIT, "Original source file exceeds its unchanged bound.")
        data = git(self.root, "cat-file", "blob", identity)
        require(len(data) == size and blob_id(data) == identity, "Original Git blob identity changed.")
        self.hashes[name] = pack.digest(data)
        return data


@dataclass(frozen=True)
class PublishedPair:
    """The result of the real download + independent read-only API verifier."""
    pins: dict
    release: dict
    files: dict[str, bytes]
    downloads: list[dict]


def acquire_published_pair(client, fetch=pack.download):
    """Read only fixed published URLs; no tag, release or installed-file writes."""
    base = f"https://github.com/{REPOSITORY}/releases/download/"
    files, downloads = {}, []

    def get(tag, name, limit):
        url = base + tag + "/" + name
        data = fetch(url, limit)
        require(type(data) is bytes and 0 < len(data) <= limit, "Published asset exceeds its exact read bound.")
        key = tag + "/" + name
        require(key not in files, "Published asset fetched twice under an ambiguous identity.")
        files[key] = data
        downloads.append({"url":url, "sha256":pack.digest(data), "size":len(data)})
        return data

    receipt = get(publication.TAG, publication.RECEIPT, publication.MAX_RECEIPT)
    record = parsed(receipt)
    try:
        publication.validate_record(record, historical_provider=True)
        require(receipt == publication.encoded(record), "Published provider receipt is not canonical.")
        for row in (record, record["paired_core"]):
            checksums = get(row["tag"], publication.CHECKSUMS, 1024)
            require(checksums == publication.checksum_bytes(row), "Published checksum file differs from its release receipt.")
            data = get(row["tag"], row["filename"], row["size"])
            require(len(data) == row["size"] and pack.digest(data) == row["sha256"], "Published JAR bytes do not match their checksum and exact size.")
            if row is record:
                inspector.inspect_provider(data, record["provider_provenance"])
            else:
                publication.core.inspect_jar(data, row["version"], require_provider=True)
        pins = publication.verify_published_pair(client, record, receipt, historical_provider=True)
        native.validate_pair({**pins, "native_runtime":deepcopy(native.REVIEWED_NATIVE_RUNTIME)})
    except (ValueError, KeyError, TypeError, publication.ReleaseError) as error:
        raise pack.PackError("Published paired assets or independent release provenance were rejected: " + str(error)) from error
    return PublishedPair(pins, record, files, downloads)


def assemble(pair, source):
    """Build the complete accepted runtime, preserving original override bytes."""
    require(type(pair) is dict and set(pair) == {"first_party", "city_provider"}, "Definition requires the exact verified pair fields.")
    pack._native_call(native.validate_pair, {**pair, "native_runtime":deepcopy(native.REVIEWED_NATIVE_RUNTIME)})
    core = pair["first_party"][0]
    require((source.commit, source.tree) == (core["sourceCommit"], core["sourceTree"]), "Definition source differs from the independent published pair.")
    inputs = {name:source.read(name) for name in SOURCE_FILES}
    manifest, original, addon, modern = (parsed(inputs[name]) for name in SOURCE_FILES)
    require(all(type(value) is dict for value in (manifest, original, addon, modern)), "Original dependency inputs are not objects.")
    overrides = original.get("overrides")
    require(type(overrides) is dict and len(overrides) + 2 <= DEFINITION_FILE_COUNT, "Original overrides must be bounded and explicit.")
    require(set(source.entries("overrides")) == set(overrides), "Original overrides have missing or unlisted tracked files.")
    config = {name:source.read(name) for name in overrides}
    require(sum(map(len, config.values())) + sum(map(len, inputs.values())) <= DEFINITION_TOTAL_LIMIT, "Original definition exceeds its unchanged total bound.")
    with tempfile.TemporaryDirectory(prefix="hg-native-source-") as temporary:
        folder = Path(temporary)
        for name, data in {"manifest.json":inputs["manifest.json"], "pack.lock.json":inputs["pack.lock.json"], **config}.items():
            pack.atomic(folder/name, data)
        pack.validate(folder)  # Preserve the original complete legacy contract.
    require(addon.get("schema") == 1 and type(addon.get("schema")) is int and addon.get("minecraft") == "1.21.1"
            and type(addon.get("mods")) is list and 0 < len(addon["mods"]) <= 150, "Unreviewed ordinary addon dependency input.")
    require(pack.digest(inputs[inspector.LOCK]) == inspector.LOCK_SHA256
            and modern.get("mods") == pair["city_provider"]["provenance"]["native_dependencies"], "Native source dependencies differ from the qualified original three.")
    for name, expected in pair["city_provider"]["provenance"]["source"]["inputs_sha256"].items():
        require(pack.digest(source.read(name)) == expected, "Provider release provenance differs from its actual original source: " + name)
    ordinary = {}
    for pin in [*original["mods"], *original.get("external_runtime", []), *addon["mods"]]:
        require(type(pin) is dict, "Malformed ordinary runtime pin.")
        if "fileID" in pin:
            pack._curseforge(pin)
        else:
            pack._external_runtime(pin)
        key = pack.dependency_identity(pin)
        require(key not in ordinary or ordinary[key] == pin, "Root/addon dependencies conflict for an original project.")
        ordinary[key] = deepcopy(pin)
    require(("curseforge", 269024) in ordinary, "Expected original Lost Cities dependency is absent; source composition needs review.")
    # Match the runtime exercised by the packaged parking qualification. Its
    # replacement generator and baseline economy exclude Lost Cities and the
    # opt-in food/Credits stack. Validate every source pin and disagreement
    # above before selecting this closed runtime.
    ordinary = {key: pin for key, pin in ordinary.items()
                if key != ("curseforge", 269024) and pin.get("runtimeGroup") not in {"food", "currency"}}
    require(not set(ordinary).intersection(pack.dependency_identity(pin) for pin in native.REVIEWED_NATIVE_RUNTIME),
            "A native dependency was duplicated in the ordinary runtime.")
    mods = sorted((pin for pin in ordinary.values() if "fileID" in pin), key=lambda pin:pin["projectID"])
    external = sorted((pin for pin in ordinary.values() if "fileID" not in pin), key=lambda pin:pack.dependency_identity(pin))
    result_manifest = {**deepcopy(manifest), "name":native.NAME, "version":VERSION,
                       "files":[{"projectID":pin["projectID"], "fileID":pin["fileID"], "required":True} for pin in mods]}
    result_lock = {"schema":4, "profile":native.PROFILE, "definition_path":native.DEFINITION_PATH,
                   "minecraft":"1.21.1", "neoforge":"21.1.259", "mods":mods,
                   "external_runtime":external, **deepcopy(pair),
                   "native_runtime":deepcopy(native.REVIEWED_NATIVE_RUNTIME), "overrides":deepcopy(overrides)}
    files = {"manifest.json":encoded(result_manifest), "pack.lock.json":encoded(result_lock), **config}
    with tempfile.TemporaryDirectory(prefix="hg-native-definition-") as temporary:
        folder = Path(temporary)
        for name, data in files.items():
            pack.atomic(folder/name, data)
        pack.validate(folder, profile=native.PROFILE)
    return files


def stage(root, output, published):
    """Create a reviewable candidate outside the repository; never install it."""
    root, output = Path(root).resolve(), Path(output).absolute()
    pack.inside(output.parent, output)
    require(not output.is_relative_to(root) and not output.exists(), "Stage into a new directory outside the repository; active definitions are not written.")
    require(isinstance(published, PublishedPair), "Staging requires the completed published-pair acquisition result.")
    allowed = {publication.TAG+"/"+name for name in (publication.RECEIPT, publication.CHECKSUMS, inspector.FILENAME)}
    allowed |= {publication.CORE_TAG+"/"+name for name in (publication.CHECKSUMS, publication.CORE_FILENAME)}
    require(set(published.files) == allowed, "Staged publication evidence must have the exact five original files.")
    mirror = verify_mirrors(root)
    core = published.pins["first_party"][0]
    source = GitSource(root, core["sourceCommit"], core["sourceTree"])
    files = assemble(published.pins, source)
    output.mkdir(parents=True)
    for name, data in files.items():
        pack.atomic(pack.inside(output, output/native.DEFINITION_PATH/name), data)
    for name, data in published.files.items():
        pack.atomic(pack.inside(output, output/"published-assets"/name), data)
    receipt = {"schema":1, "status":"staged_only", "profile":native.PROFILE, "definition_path":native.DEFINITION_PATH,
               "source_commit":source.commit, "source_tree":source.tree, "source_inputs_sha256":source.hashes,
               "studio":mirror, "published_downloads":published.downloads,
               "files_sha256":{name:pack.digest(data) for name,data in files.items()},
               "installation":"unexecuted", "windows_published_byte_qualification":"unexecuted"}
    pack.write_json(output/"native-city-definition-stage.json", receipt)
    return receipt


# These four routines preserve Studio 0.5.5's selective Git tree/blob algorithm
# and all original bounds. Only the explicit native profile is exposed here.
def _git_json(endpoint, fetch):
    raw = fetch(f"https://api.github.com/repos/{REPOSITORY}/git/{endpoint}", DEFINITION_API_LIMIT)
    require(type(raw) is bytes and len(raw) <= DEFINITION_API_LIMIT, "Pack definition response exceeds limits.")
    value = parsed(raw)
    require(type(value) is dict, "Invalid pack definition response.")
    return value


def _definition_tree(tree, fetch, recursive=False):
    value = _git_json("trees/" + tree + ("?recursive=1" if recursive else ""), fetch)
    entries = value.get("tree")
    require(value.get("truncated") is False and type(entries) is list and len(entries) <= DEFINITION_FILE_COUNT,
            "Pack definition tree is incomplete or exceeds limits.")
    result, folded = {}, set()
    for entry in entries:
        require(type(entry) is dict and type(entry.get("path")) is str, "Invalid pack definition tree entry.")
        name = str(pack.relative(entry["path"]))
        require(name.casefold() not in folded and type(entry.get("sha")) is str and bool(inspector.REVISION.fullmatch(entry["sha"])),
                "Ambiguous pack definition tree entry.")
        folded.add(name.casefold())
        result[name] = entry
    return result


def _definition_blob(entry, fetch):
    require(entry.get("type") == "blob" and entry.get("mode") in {"100644", "100755"}
            and type(entry.get("size")) is int and 0 <= entry["size"] <= DEFINITION_FILE_LIMIT,
            "Unsafe or oversized pack definition file.")
    value = _git_json("blobs/" + entry["sha"], fetch)
    require(value.get("sha") == entry["sha"] and type(value.get("size")) is int and value["size"] == entry["size"]
            and value.get("encoding") == "base64" and type(value.get("content")) is str, "Pack definition blob identity changed.")
    try:
        data = base64.b64decode("".join(value["content"].splitlines()), validate=True)
    except (ValueError, UnicodeError) as error:
        raise pack.PackError("Invalid pack definition blob encoding.") from error
    require(len(data) == entry["size"] and blob_id(data) == entry["sha"], "Pack definition blob hash mismatch.")
    return data


def definition(root, commit, fetch=pack.download):
    """Fetch only an exact committed native manifest/lock/declared overrides."""
    require(type(commit) is str and bool(inspector.REVISION.fullmatch(commit)), "Invalid source commit.")
    root = Path(root)
    destination = pack.inside(root, root/"sources"/native.PROFILE/commit)
    root.mkdir(parents=True, exist_ok=True)
    with pack.exclusive(root):
        pack.profile_root(root, native.PROFILE, create=True)
        if (destination/"pack.lock.json").is_file():
            _, lock = pack.validate(destination, profile=native.PROFILE)
            pack.verify_definition_identity(destination, lock, commit)
            return destination
        require(not destination.exists(), "An incomplete cached pack definition exists; no installed files were changed.")
        tree = _definition_tree(commit, fetch)
        for name in native.DEFINITION_PATH.split("/"):
            directory = tree.get(name, {})
            require(directory.get("type") == "tree" and directory.get("mode") == "040000",
                    "Missing or unsafe explicit native profile definition directory.")
            tree = _definition_tree(directory["sha"], fetch)
        selected = {}
        for name in ("manifest.json", "pack.lock.json"):
            require(name in tree, "Incomplete pack definition: missing " + name)
            selected[name] = _definition_blob(tree[name], fetch)
        lock = parsed(selected["pack.lock.json"])
        overrides = lock.get("overrides") if type(lock) is dict else None
        require(type(overrides) is dict and len(overrides) + 2 <= DEFINITION_FILE_COUNT, "Incomplete pack definition: bounded overrides are required.")
        paths, folded = [], set()
        for name, expected in overrides.items():
            require(type(name) is str, "Unsafe pack definition override.")
            path = pack.relative(name)
            require(len(path.parts) >= 2 and path.parts[0] == "overrides" and name.casefold() not in folded
                    and type(expected) is str and bool(pack.HEX.fullmatch(expected)), "Unsafe pack definition override.")
            folded.add(name.casefold())
            paths.append((name, "/".join(path.parts[1:]), expected))
        if paths:
            directory = tree.get("overrides", {})
            require(directory.get("type") == "tree" and directory.get("mode") == "040000", "Missing or unsafe pack overrides directory.")
            entries = _definition_tree(directory["sha"], fetch, recursive=True)
            for name, relative, expected in paths:
                require(relative in entries, "Incomplete pack definition: missing " + name)
                parts = relative.split("/")
                for index in range(1, len(parts)):
                    directory = entries.get("/".join(parts[:index]), {})
                    require(directory.get("type") == "tree" and directory.get("mode") == "040000", "Unsafe pack override directory.")
                data = _definition_blob(entries[relative], fetch)
                require(pack.digest(data) == expected, "Pack definition override SHA-256 mismatch.")
                selected[name] = data
                require(sum(map(len, selected.values())) <= DEFINITION_TOTAL_LIMIT, "Pack definition exceeds its total size limit.")
        destination.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix=".definition-", dir=destination.parent) as temporary:
            staged = Path(temporary)
            for name, data in selected.items():
                pack.atomic(pack.inside(root, staged/name), data)
            pack.validate(staged, profile=native.PROFILE)
            pack.write_json(staged/".mts-definition.json", {
                "schema":1, "profile":native.PROFILE, "definition_path":native.DEFINITION_PATH,
                "commit":commit, "files":{name:pack.digest(data) for name,data in selected.items()}})
            pack.verify_definition_identity(staged, lock, commit)
            os.rename(staged, destination)
        return destination


def availability(root, commit):
    """Absent is unexecuted; a partial or invalid committed profile is a failure."""
    require(type(commit) is str and bool(inspector.REVISION.fullmatch(commit)), "Invalid immutable definition commit.")
    tree = git(root, "rev-parse", commit + "^{tree}").decode("ascii").strip()
    source = GitSource(root, commit, tree)
    entries = source.entries(native.DEFINITION_PATH)
    if not entries:
        return {"schema":1, "status":"unexecuted", "definition_commit":commit, "profile":native.PROFILE,
                "reason":"No complete committed native profile definition; published-byte Windows qualification has not run."}
    required = {native.DEFINITION_PATH + "/" + name for name in ("manifest.json", "pack.lock.json")}
    require(required <= entries.keys(), "A partial native definition cannot bypass published-byte qualification.")
    # Definition bytes are validated independently again by the actual network reader.
    return {"schema":1, "status":"ready", "definition_commit":commit, "profile":native.PROFILE,
            "files_sha256":{name:pack.digest(source.read(name)) for name in sorted(required)}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("mirrors", "availability", "stage"))
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--source-sha")
    parser.add_argument("--output", type=Path)
    arguments = parser.parse_args()
    root = arguments.root.resolve()
    if arguments.command == "mirrors":
        result = verify_mirrors(root)
    elif arguments.command == "availability":
        source_state(root, arguments.source_sha)
        result = availability(root, arguments.source_sha)
    else:
        require(arguments.output is not None, "A new staging directory outside the repository is required.")
        source_state(root, arguments.source_sha)
        published = acquire_published_pair(publication.GitHub(os.environ.get("GH_TOKEN", "")))
        result = stage(root, arguments.output, published)
        source_state(root, arguments.source_sha)
    if arguments.output is not None and arguments.command != "stage":
        pack.write_json(arguments.output, result)
    print(encoded(result).decode("utf-8"), end="")


if __name__ == "__main__":
    main()
