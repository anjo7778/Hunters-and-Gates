"""Prepare or verify one source-bound manual Alpha development client.

This never launches Minecraft, creates a world, edits a save or accepts a test.
The Gradle client starts normally with only its passive test-source observer.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tomllib

import alpha1_profile as alpha
import packlib

RUN = re.compile(r"[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\Z")
SOURCE = re.compile(r"[a-f0-9]{40}\Z")
MARKER = "alpha1-natural-client.json"
USERNAME = "HG_Alpha1_Play"
RUNTIME_PROFILE = ("alpha1-awakening-v1-pack-cities-no-transport-society-legacy-city-provider"
                   "-food-mods-currency-mod-preserve-baseline-no-tacz")
PACK_DIRECTORIES = ("city-pack-fixture", "dungeon-pack-fixture", "slr-art-fixture",
                    "forgeworks-art-fixture", "combat-art-fixture", "society-art-fixture")


def require(condition, message):
    if not condition:
        raise packlib.PackError(message)


def plain(path: Path) -> Path:
    path = Path(path).absolute()
    require(path.resolve() == path and not any(packlib.linked(p) for p in (path, *path.parents)),
            "Linked or redirected natural-client paths are refused.")
    return path


def game_directory(root: Path, run: str) -> Path:
    require(bool(RUN.fullmatch(run)), "Use the complete lowercase natural-client UUID, not a path.")
    root = plain(root)
    for part in root.parts:
        token = re.sub(r"[ _-]", "", part.casefold())
        require(part.casefold() not in {"saves", ".minecraft", "instances"}
                and "teststudio" not in token and not token.startswith("mts"),
                "Natural clients cannot use old saves, managed launcher instances or Test Studio trees.")
    return plain(root / "addon/build/alpha1-natural" / run)


def source_tree(root: Path, source: str) -> str:
    require(bool(SOURCE.fullmatch(source)), "GITHUB_SHA must bind the complete source commit.")
    def git(*arguments):
        return subprocess.check_output(["git", "-C", str(root), *arguments], text=True).strip()
    require(git("rev-parse", "HEAD") == source, "Natural client source differs from this checkout.")
    require(not git("status", "--porcelain", "--untracked-files=all"),
            "Natural clients require clean committed source; keep local work in its own checkout.")
    return git("rev-parse", "HEAD^{tree}")


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def reviewed_inputs(root: Path, runtime_files: list[str], runtime_profile: str) -> tuple[dict, dict[str, bytes]]:
    require(runtime_profile == RUNTIME_PROFILE, "Manual observation requires the unchanged reduced Alpha runtime profile.")
    pins = alpha.runtime_pins(root)
    expected = {p["filename"]: {"size": p["size"], "sha256": p["sha256"]} for p in pins}
    require(type(runtime_files) is list and len(runtime_files) == len(expected)
            and all(type(name) is str for name in runtime_files) and set(runtime_files) == set(expected),
            "Selected runtime archives differ from the reviewed reduced Alpha dependencies.")
    for name, identity in expected.items():
        artifact = plain(root / "addon/.runtime-libs" / name)
        require(artifact.is_file() and artifact.stat().st_size == identity["size"]
                and packlib.file_hash(artifact) == identity["sha256"], "Changed original runtime pin: " + name)
    _, _, configs = alpha.definition(root)
    files = {name.removeprefix("overrides/"): data for name, data in configs.items()}
    require(all(name.startswith("overrides/") for name in configs), "Unexpected Alpha configuration source.")
    # Match the Alpha runners' preserve selection without altering an existing world.
    files["defaultconfigs/huntersgates-currency-server.toml"] = b'[worldCurrency]\nbackend = "preserve"\n'
    for folder in PACK_DIRECTORIES:
        generated = plain(root / "addon/build" / folder)
        archives = sorted(generated.glob("*.zip"))
        require(archives, "Generate the original client resource packs before launch: " + folder)
        for artifact in archives:
            plain(artifact)
            name = "resourcepacks/" + artifact.name
            require(artifact.is_file() and name not in files, "Missing or duplicate generated resource pack: " + name)
            files[name] = artifact.read_bytes()
    return expected, files


def unlinked_tree(directory: Path) -> None:
    # Check before Minecraft can write through a linked save/config directory.
    pending = [directory]
    while pending:
        for child in pending.pop().iterdir():
            require(not packlib.linked(child), "Linked files inside a retained natural client are refused.")
            if child.is_dir():
                pending.append(child)


def no_additional_mods(directory: Path) -> None:
    mods = directory / "mods"
    if not mods.exists():
        return
    require(mods.is_dir(), "The natural client's mods location must remain a directory.")
    # Pinned FML 4.0.45 ModsFolderLocator lists this directory, lowercases the
    # filename, and admits regular *.jar files. It does not recurse into it.
    require(not any(path.is_file() and path.name.lower().endswith(".jar") for path in mods.iterdir()),
            "Additional JARs in the natural client's mods directory would change its pinned development runtime.")


def includes(actual, expected) -> bool:
    # NeoForge may add defaults/comments to a config. Every reviewed value must remain.
    if isinstance(expected, dict):
        return isinstance(actual, dict) and all(key in actual and includes(actual[key], value)
                                                for key, value in expected.items())
    return type(actual) is type(expected) and actual == expected


def verify_retained_file(directory: Path, name: str, original: bytes) -> None:
    target = plain(directory / name)
    require(target.is_file(), "Missing retained Alpha input: " + name)
    if name in packlib.CURRENCY_TEXT_SETTINGS:
        # The native LC parser does not have TOML's whitespace semantics.
        packlib._currency_text_settings(name, target.read_bytes())
    elif name.endswith(".toml"):
        require(includes(tomllib.loads(target.read_text(encoding="utf-8")), tomllib.loads(original.decode())),
                "Reviewed Alpha configuration changed: " + name)
    else:
        require(packlib.file_hash(target) == digest(original), "Retained Alpha input changed: " + name)


def prepare(root: Path, source: str, run: str, runtime_files: list[str], runtime_profile: str,
            *, resume: bool = False) -> dict:
    root = plain(root)
    directory = game_directory(root, run)
    tree = source_tree(root, source)
    pins, files = reviewed_inputs(root, runtime_files, runtime_profile)
    marker = {"schema": 1, "profile": alpha.PROFILE, "mode": "manual-observation-dev-client",
              "source_commit": source, "source_tree": tree, "run": run, "game_directory": str(directory),
              "username": USERNAME, "runtime_profile": runtime_profile, "third_party": pins,
              "original_inputs": {name: digest(data) for name, data in sorted(files.items())},
              "natural_survival_accepted": False, "packaged_client_qualified": False}
    if resume:
        require(directory.is_dir(), "Resume requires this launcher's retained natural-client directory.")
        unlinked_tree(directory)
        no_additional_mods(directory)
        require(packlib.read_native_json(directory / MARKER) == marker,
                "Resume marker differs: use the same exact source, UUID, profile and original inputs.")
        for name, original in files.items():
            verify_retained_file(directory, name, original)
        # No writes on resume: retain options, native configs, logs, saves and all observations.
    else:
        require(not directory.exists(), "Retain the existing natural client; select its UUID with explicit resume or start a new UUID.")
        directory.parent.mkdir(parents=True, exist_ok=True)
        directory.mkdir()
        for name, data in files.items():
            target = directory / name
            target.parent.mkdir(parents=True, exist_ok=True)
            with target.open("xb") as output:
                output.write(data)
        with (directory / MARKER).open("xb") as output:
            output.write(alpha.encoded(marker))
    return {"status": "ready-for-manual-observation", "run": run, "source_commit": source,
            "game_directory": str(directory), "resumed": resume, "natural_survival_accepted": False,
            "scope": "development sources and passive observation only; create/play/reopen the world through native controls"}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--run", required=True)
    parser.add_argument("--runtime-files", required=True)
    parser.add_argument("--runtime-profile", required=True)
    parser.add_argument("--resume", action="store_true")
    args = parser.parse_args()
    try:
        result = prepare(Path(__file__).resolve().parents[1], args.source, args.run,
                         json.loads(args.runtime_files), args.runtime_profile, resume=args.resume)
        print(json.dumps(result, indent=2))
        return 0
    except (packlib.PackError, OSError, ValueError, subprocess.CalledProcessError) as failure:
        print("Alpha 1 natural client refused: " + str(failure), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
