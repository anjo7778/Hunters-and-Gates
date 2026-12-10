"""Install an inspected local Alpha 1 candidate into a fresh disposable server.

Reuse the original two-JVM native save/reopen qualification unchanged. This is
installed dedicated-server compatibility, not natural survival, client rendering,
Windows singleplayer, release publication or Test Studio activation. Never upload
the temporary runtime, dependency archives or generated world as evidence.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import time
import tomllib

import alpha1_candidate_delivery as delivery
import alpha1_profile as alpha
import compatibility
import packlib
from verify_native_parking_commission import read_nbt, tag


def identity(path: Path) -> dict:
    require = delivery.require
    path = delivery.plain_path(path)
    require(path.is_file(), "Original compatibility evidence file is missing: " + path.name)
    return {"sha256": packlib.file_hash(path), "size": path.stat().st_size}


def java_identity(requested: str | None) -> tuple[str, dict]:
    binary = shutil.which(requested or "java")
    delivery.require(binary is not None, "Java 21 is required for the actual installed candidate.")
    binary = str(Path(binary).resolve(strict=True))
    version = subprocess.run([binary, "-version"], capture_output=True, timeout=20, text=True, encoding="utf-8", errors="replace")
    output = version.stdout + version.stderr
    delivery.require(version.returncode == 0 and re.search(r'(?:openjdk|java) version "21(?:[.\-+"]|$)', output),
                     "The actual server executable must be Java 21.")
    return binary, {"binary_sha256": packlib.file_hash(Path(binary)), "version": compatibility.scrub(output.strip()),
                    "inherited_option_sha256": {key: hashlib.sha256(os.environ[key].encode()).hexdigest()
                                                  for key in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS")
                                                  if os.environ.get(key)}}


def install_loader(java: str, work: Path, output: Path, version: str, result: dict, *, fetch=packlib.download) -> Path:
    url = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{version}/neoforge-{version}-installer.jar"
    installer = fetch(url)
    checksum = fetch(url + ".sha256", 1024).decode("ascii").strip().split()[0]
    delivery.require(re.fullmatch(r"[a-fA-F0-9]{64}", checksum) and hashlib.sha256(installer).hexdigest() == checksum.lower(),
                     "Original NeoForge installer digest differs from its official checksum.")
    packlib.atomic(work / "installer.jar", installer)
    result["installer"] = {"url": url, "checksum_url": url + ".sha256", "sha256": checksum.lower(), "size": len(installer)}
    command = [java, "-jar", "installer.jar", "--installServer"]
    completed = subprocess.run(command, cwd=work, capture_output=True, timeout=300)
    logfile = output / "installer.log"
    packlib.atomic(logfile, compatibility.scrub(completed.stdout.decode(errors="replace")
                                               + completed.stderr.decode(errors="replace")).encode("utf-8"))
    result["installer"].update(exit_code=completed.returncode, command=command, log=logfile.name, log_identity=identity(logfile))
    delivery.require(completed.returncode == 0, "Original NeoForge server installation failed; see installer.log.")
    argfile = packlib.inside(work, work / "libraries/net/neoforged/neoforge" / version
                            / ("win_args.txt" if os.name == "nt" else "unix_args.txt"))
    result["launcher"] = {"argument_file": argfile.relative_to(work).as_posix(), **identity(argfile),
                           "server_arguments": [java, "-Xms1G", "-Xmx4G", "@" + str(argfile), "nogui"]}
    result["stages"]["loader_install"] = "pass"
    return argfile


def verify_original_world(work: Path) -> dict:
    """Read only the real saved Overworld and profile after the second native shutdown."""
    world = packlib.inside(work, work / compatibility.WORLD_NAME)
    level_file = world / "level.dat"
    data = tag(read_nbt(level_file), "Data", 10)
    generation = tag(data, "WorldGenSettings", 10)
    dimensions = tag(generation, "dimensions", 10)
    overworld = tag(dimensions, "minecraft:overworld", 10)
    generator = tag(overworld, "generator", 10)
    delivery.require(tag(generation, "seed", 4) == 9 and tag(generator, "type", 8) == "minecraft:noise"
                     and tag(generator, "settings", 8) == "minecraft:overworld" and tag(data, "GameType", 3) == 0,
                     "The original retained level must be the actual normal seed-9 Survival world.")
    marker = world / "data/huntersgates_release_profile.dat"
    saved_profile = tag(read_nbt(marker, limit=1_048_576), "data", 10)
    delivery.require(set(saved_profile) == {"schema", "profile"} and tag(saved_profile, "schema", 3) == 1
                     and tag(saved_profile, "profile", 8) == alpha.PROFILE,
                     "The real reopened world did not retain its original Alpha 1 native profile owner.")
    source_config = tomllib.loads((work / "config/huntersgates-release.toml").read_text(encoding="utf-8"))
    waystones = tomllib.loads((work / "config/waystones-common.toml").read_text(encoding="utf-8"))
    delivery.require(source_config.get("profile") == alpha.PROFILE
                     and waystones.get("teleports", {}).get("enableCosts") is False
                     and waystones["teleports"].get("transportPets") == "DISABLED"
                     and waystones["teleports"].get("transportLeashed") == "DISABLED"
                     and waystones.get("inventoryButton", {}).get("inventoryButton") == "NONE",
                     "Native-expanded profile and Waystones configs must retain the reviewed runtime policy.")
    native_data = {}
    for file in sorted((world / "data").glob("*.dat")):
        delivery.require(len(native_data) < 2000 and file.stat().st_size <= packlib.MAX_FILE,
                         "Original native data inventory exceeded its evidence bound.")
        native_data[file.relative_to(world).as_posix()] = identity(file)
    return {"world": compatibility.WORLD_NAME, "level": identity(level_file), "profile_marker": identity(marker),
            "seed": 9, "generator": "minecraft:noise", "settings": "minecraft:overworld", "gametype": "survival",
            "native_data_after_reopen": native_data,
            "runtime_config_identity": {name: identity(work / name) for name in
                                         ("config/huntersgates-release.toml", "config/waystones-common.toml")}}


def run(root: Path, folder: Path, output: Path, source: str, *, eula: bool = False,
        seconds: int = 600, java: str | None = None, addon_sha256: str | None = None) -> bool:
    delivery.require(eula, "Minecraft EULA acceptance is required for an actual server qualification.")
    delivery.require(type(seconds) is int and 60 <= seconds <= 1200, "Use a bounded server pass timeout from 60 to 1200 seconds.")
    candidate = delivery.read_candidate(root, folder, source, addon_sha256)
    output = delivery.new_directory(output, candidate=candidate.folder, source_root=candidate.root, evidence=True)
    # An OS-created empty directory is the only runtime destination. There is no
    # option to supply a pre-existing server, save, launcher or Test Studio path.
    work = Path(tempfile.mkdtemp(prefix="hunters-gates-alpha1-installed-")).resolve()
    started = time.monotonic()
    result = {"schema": 1, "profile": alpha.PROFILE, "source_commit": source,
              "source_tree": candidate.record["source_tree"], "status": "fail", "stages": {},
              "minecraft": "1.21.1", "neoforge": candidate.lock["neoforge"], "version": alpha.VERSION,
              "scope": "installed production candidate; two native dedicated JVMs in the same normal world",
              "client_gameplay": "not-tested", "natural_survival": "not-tested", "rendered": "not-tested",
              "windows_singleplayer": "not-tested", "release_acceptance": "pending",
              "publication_allowed": False, "studio_activation_allowed": False,
              "runtime_directory": str(work), "runtime_must_not_be_uploaded": True,
              "tool_sha256": {name: packlib.file_hash(Path(__file__).resolve().with_name(name)) for name in
                              ("alpha1_installed_compatibility.py", "alpha1_candidate_delivery.py", "alpha1_profile.py",
                               "compatibility.py", "packlib.py", "publish_power_release.py", "verify_native_parking_commission.py")}}
    try:
        with tempfile.TemporaryDirectory(prefix="hunters-gates-alpha1-downloads-") as cache:
            result["installed"] = delivery.install_payload(candidate, work, Path(cache))
        result["stages"]["exact_installed_artifacts"] = "pass"
        java, result["jvm"] = java_identity(java)
        argfile = install_loader(java, work, output, candidate.lock["neoforge"], result)
        packlib.atomic(work / "eula.txt", b"eula=true\n")
        properties = (
            "server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\n"
            "level-name=" + compatibility.WORLD_NAME + "\nlevel-seed=9\nlevel-type=minecraft:normal\n"
            "gamemode=survival\ndifficulty=normal\nview-distance=3\nsimulation-distance=3\n"
            "max-players=1\nenable-query=false\nenable-rcon=false\nspawn-protection=0\nmax-tick-time=180000\n"
        )
        packlib.atomic(work / "server.properties", properties.encode("utf-8"))
        result["server_properties"] = {"sha256": packlib.file_hash(work / "server.properties"), "text": properties}
        # The original helper does not reinstall/copy/reset anything between its
        # first clean shutdown and a second process reading the same witness.
        compatibility.qualify_same_world(java, argfile, work, output, seconds, result)
        delivery.verify_archives(work, result["installed"])
        delivery.require(identity(argfile)["sha256"] == result["launcher"]["sha256"],
                         "Original loader launch arguments changed across the two native processes.")
        result["retained_world"] = verify_original_world(work)
        result["stages"]["native_alpha1_normal_world"] = "pass"
        result["stages"]["unchanged_installed_archives"] = "pass"
        result["status"] = "pass"
    except Exception as error:
        result["error"] = compatibility.scrub(str(error))
    finally:
        for folder_name, pattern in (("logs", "*.log"), ("crash-reports", "crash-*.txt")):
            for file in (work / folder_name).glob(pattern):
                if file.is_file() and not packlib.linked(file) and file.stat().st_size <= compatibility.MAX_LOG_BYTES:
                    target = output / folder_name / file.name
                    packlib.atomic(target, compatibility.scrub(file.read_text(errors="replace")).encode("utf-8"))
        result["elapsed_seconds"] = round(time.monotonic() - started, 2)
        packlib.write_json(output / "result.json", result)
        from xml.etree.ElementTree import tostring
        packlib.atomic(output / "junit.xml", tostring(compatibility.junit(result), encoding="utf-8"))
    print(json.dumps(result, indent=2))
    return result["status"] == "pass"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--addon-sha256")
    parser.add_argument("--accept-eula", action="store_true")
    parser.add_argument("--timeout", type=int, default=600)
    parser.add_argument("--java")
    args = parser.parse_args()
    try:
        return 0 if run(Path(__file__).resolve().parents[1], args.candidate, args.output, args.source,
                        eula=args.accept_eula, seconds=args.timeout, java=args.java, addon_sha256=args.addon_sha256) else 1
    except Exception as error:
        print("Alpha 1 installed compatibility refused: " + compatibility.scrub(str(error)), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
