"""Finalize an isolated alpha.2 definition only after the real release is published.

No repository write, network operation, installation, CI dispatch or commit occurs.
Publication provenance must be verified against GitHub before invoking this helper.
"""
from __future__ import annotations

import argparse
import copy
import difflib
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE / "vendor"))
import packlib

VERSION = "0.6.0-alpha.2"
REPOSITORY = "anjo7778/Hunters-and-Gates"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def json_text(value):
    return json.dumps(value, indent=2, ensure_ascii=False) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-root", required=True, type=Path,
                        help="Fresh reviewed main checkout after alpha.2 source merge; read-only")
    parser.add_argument("--released-jar", required=True, type=Path,
                        help="Actual JAR downloaded from the published alpha.2 release URL")
    parser.add_argument("--published-sha256", required=True,
                        help="SHA-256 independently obtained from the published release")
    parser.add_argument("--published-size", required=True, type=int,
                        help="Exact published JAR byte size, not the ZIP/artifact size")
    parser.add_argument("--output", required=True, type=Path,
                        help="New isolated output directory; must not already exist")
    args = parser.parse_args()

    base = args.base_root.resolve(strict=True)
    output = args.output.resolve()
    require(not output.exists(), "Refusing to overwrite an output directory.")
    require(not output.is_relative_to(base), "Output must be outside the reviewed checkout.")
    require(re.fullmatch(r"[0-9a-f]{64}", args.published_sha256) is not None,
            "A real lowercase 64-character release SHA-256 is required.")
    require(0 < args.published_size <= packlib.MAX_FILE, "Invalid published JAR size.")

    provenance = json.loads((HERE / "provenance.json").read_text())
    for name, expected in provenance["baseline_files"].items():
        original = (HERE / "base" / name).read_bytes()
        require(sha(original) == expected, "Prepared baseline changed: " + name)
        require((base / name).read_bytes() == original,
                "Active pack changed since preparation; reconcile current main first: " + name)
    for name, expected in provenance["delivery_code_sha256"].items():
        require(sha((HERE / "vendor" / name).read_bytes()) == expected,
                "Prepared delivery helper changed: " + name)
        require(sha((base / "tools" / name).read_bytes()) == expected,
                "Reviewed main delivery protocol changed: " + name)
    require("mod_version=" + VERSION in (base / "addon/gradle.properties").read_text().splitlines(),
            "Reviewed main must contain the alpha.2 source before activation preparation.")
    base_commit = subprocess.check_output(
        ["git", "rev-parse", "HEAD"], cwd=base, text=True).strip()
    require(re.fullmatch(r"[0-9a-f]{40}", base_commit) is not None, "Invalid base commit.")

    old_manifest = json.loads((HERE / "base/manifest.json").read_text())
    old_lock = json.loads((HERE / "base/pack.lock.json").read_text())
    manifest = json.loads((HERE / "incomplete/manifest.incomplete.json").read_text())
    lock = json.loads((HERE / "incomplete/pack.lock.incomplete.json").read_text())
    pins = {entry["projectID"]: entry for entry in json.loads((HERE / "dependency-pins.json").read_text())}
    require(manifest["files"][:10] == old_manifest["files"] and lock["mods"][:10] == old_lock["mods"],
            "An original alpha.7 CurseForge record changed.")
    require(lock["overrides"] == old_lock["overrides"] and len(lock["overrides"]) == 6,
            "The original override records changed.")
    require(lock["first_party"] == old_lock["first_party"],
            "The incomplete draft must retain the untouched alpha.7 first-party pin.")
    require(lock["schema"] == 3 and manifest["version"] == VERSION, "Invalid prepared target version.")
    require(lock["mods"][10:] == [pins[p] for p in (269024, 266707, 309927)],
            "Prepared CurseForge additions differ from the reviewed records.")
    require(lock["external_runtime"] == [pins[p] for p in (658286, 388908)],
            "Prepared external records differ from the reviewed records.")

    jar = args.released_jar.resolve(strict=True)
    require(jar.is_file() and jar.stat().st_size == args.published_size,
            "Downloaded JAR does not match the published byte size.")
    data = jar.read_bytes()
    require(len(data) == args.published_size and sha(data) == args.published_sha256,
            "Downloaded JAR does not match the published SHA-256/size.")
    pin = copy.deepcopy(old_lock["first_party"][0])
    tag = "huntersgates-v" + VERSION
    filename = "huntersgates-" + VERSION + ".jar"
    pin.update(version=VERSION, tag=tag, filename=filename,
               url="https://github.com/" + REPOSITORY + "/releases/download/" + tag + "/" + filename,
               sha256=args.published_sha256, size=args.published_size)
    packlib._first_party(pin)
    packlib._first_party_metadata(data, pin)
    lock["first_party"] = [pin]

    override_bytes = {}
    for path, expected in lock["overrides"].items():
        content = (base / path).read_bytes()
        require(content == (HERE / "base" / path).read_bytes() and sha(content) == expected,
                "Original override bytes changed: " + path)
        override_bytes[path] = content

    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix=".phase6-alpha2-", dir=output.parent) as temporary:
        candidate = Path(temporary) / "definition"
        candidate.mkdir()
        for name, value in (("manifest.json", manifest), ("pack.lock.json", lock)):
            (candidate / name).write_text(json_text(value))
        for path, content in override_bytes.items():
            target = candidate / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(content)
        checked_manifest, checked_lock = packlib.validate(candidate)
        require(len(packlib.all_mods(checked_lock)) == 16, "Expected exactly sixteen delivered archives.")
        patch = ""
        for name in ("manifest.json", "pack.lock.json"):
            patch += "".join(difflib.unified_diff(
                (HERE / "base" / name).read_text().splitlines(keepends=True),
                (candidate / name).read_text().splitlines(keepends=True),
                fromfile="a/" + name, tofile="b/" + name))
        (candidate / "activation.patch").write_text(patch)
        (candidate / "verified-release-pin.json").write_text(json_text(pin))
        (candidate / "preparation.json").write_text(json_text({
            "status": "READY_FOR_ACTIVATION_CI_NOT_ACTIVATED",
            "base_commit": base_commit,
            "publication_provenance": "Caller must verify the actual published release before invoking this offline helper.",
            "jar_sha256": sha(data), "jar_bytes": len(data),
            "delivered_archives": 16, "preserved_cf_records": 10,
            "preserved_override_files": 6,
            "release_or_ci_dispatched": False, "activation_acceptance": False,
        }))
        require(not output.exists(), "Output appeared during preparation; refusing replacement.")
        candidate.rename(output)
    print(json_text({"output": str(output), "status": "READY_FOR_ACTIVATION_CI_NOT_ACTIVATED",
                     "sha256": args.published_sha256, "bytes": args.published_size,
                     "delivered_archives": 16}))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, subprocess.CalledProcessError, packlib.PackError) as error:
        raise SystemExit("Activation preparation stopped: " + str(error))

