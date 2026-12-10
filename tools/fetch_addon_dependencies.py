"""Fetch only hash-pinned external mods for the addon's isolated development runs."""
from __future__ import annotations

import argparse
import http.client
import ssl
import time
from urllib.error import URLError
from pathlib import Path

import packlib


REQUIRED_PROJECTS = frozenset({1003429, 388172, 405076, 1686831, 269024, 658286, 266707, 388908, 482378, 472521})  # Native gameplay and optional city/transport/traversal/currency compile APIs.


def dependencies(root: Path, lock: dict) -> list[dict]:
    extra = packlib.read_json(root / "addon" / "dependencies.lock.json")
    if type(extra.get("schema")) is not int or extra["schema"] != 1 or extra.get("minecraft") != lock["minecraft"]:
        raise packlib.PackError("Unsupported addon dependency lock.")
    combined = {packlib.dependency_identity(m): m for m in lock["mods"] + lock.get("external_runtime", [])}
    additions = extra.get("mods")
    if not isinstance(additions, list) or len(additions) > 150:
        raise packlib.PackError("Invalid addon dependency list.")
    seen = set()
    for mod in additions:
        if isinstance(mod, dict) and "fileID" in mod:
            packlib._curseforge(mod)
        else:
            packlib._external_runtime(mod)
        project = packlib.dependency_identity(mod)
        if project in seen:
            raise packlib.PackError("Duplicate addon dependency project.")
        seen.add(project)
        existing = combined.get(project)
        identity = ("filename", "url", "sha256", "size", "side", "fileID", "runtimeGroup", "sourceArtifact", "compatibilityPatch", "modId", "modVersion", "modrinthProjectID", "modrinthVersionID")
        if existing is not None and any(existing.get(key) != mod.get(key) for key in identity):
            raise packlib.PackError("Pack and addon dependency locks disagree: " + mod["name"])
        combined[project] = mod
    result = list(combined.values())
    if len({m["filename"].lower() for m in result}) != len(result):
        raise packlib.PackError("Duplicate addon dependency filename.")
    return result


def _interrupted_transfer(error: BaseException) -> bool:
    # packlib wraps transport failures; inspect typed causes, never error text.
    # Certificate, HTTP, redirect-policy and integrity failures are not retried.
    seen = set()
    for _ in range(8):
        if id(error) in seen:
            return False
        seen.add(id(error))
        if isinstance(error, ssl.SSLCertVerificationError):
            return False
        if isinstance(error, (ConnectionResetError, ConnectionAbortedError, TimeoutError,
                              ssl.SSLEOFError, http.client.RemoteDisconnected, http.client.IncompleteRead)):
            return True
        following = error.reason if isinstance(error, URLError) else error.__cause__
        if not isinstance(following, BaseException):
            return False
        error = following
    return False


def fetch_with_retries(url: str) -> bytes:
    """At most three identical, policy-checked transfers for a connection interruption."""
    for attempt in range(3):
        try:
            return packlib.download(url)
        except packlib.PackError as error:
            if attempt == 2 or not _interrupted_transfer(error):
                raise
            print(f"Native dependency transfer interrupted; retry {attempt + 2}/3.")
            time.sleep(attempt + 1)
    raise AssertionError("Unreachable bounded dependency retry")



def prepare(root: Path, full_pack: bool = False) -> list[Path]:
    root = Path(root).resolve()
    _, lock = packlib.validate(root)
    selected = [m for m in dependencies(root, lock) if full_pack or m.get("projectID") in REQUIRED_PROJECTS]
    if not REQUIRED_PROJECTS.issubset({m.get("projectID") for m in selected}):
        raise packlib.PackError("Pinned native gameplay and optional city/transport/traversal compile dependencies are required for development.")

    destination = packlib.inside(root, root / "addon" / ".runtime-libs")
    cache = packlib.inside(root, root / "addon" / ".runtime-cache")
    destination.mkdir(parents=True, exist_ok=True)
    prepared = []
    for mod in selected:
        path = packlib.inside(root, destination / mod["filename"])
        if (not path.is_file() or path.stat().st_size != mod["size"]
                or packlib.file_hash(path) != mod["sha256"]):
            packlib.atomic(path, packlib.mod_bytes(mod, cache, fetch=fetch_with_retries))
        prepared.append(path)
        print(f"Verified {mod['filename']} ({mod['sha256']})")
    # Optional compile API only. Existing runtime profiles still omit these JARs;
    # the explicit Alpha 1 Gradle profile owns their native runtime inclusion.
    if (root / "addon" / "alpha1-waystones.lock.json").is_file():
        import alpha1_profile
        prepared.extend(alpha1_profile.prepare_dependencies(root, fetch=fetch_with_retries))
    return prepared


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--full-pack", action="store_true", help="Include all locked mods in development runs.")
    args = parser.parse_args()
    prepare(Path(__file__).resolve().parents[1], args.full_pack)
