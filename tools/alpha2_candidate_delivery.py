"""Qualify an actual unpublished Alpha 2 foundation in a disposable installed server.

Reuse the original native startup, fifteen-second tick, save and process-reopen
observer. Read the real saved release marker and world-power versions after
each successful shutdown, retaining bounded copies of the original policy.
Profile refusal controls use separate copies of that genuinely saved world.
This does not qualify advanced gameplay, a client, natural Survival or a release.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import re
import secrets
import shutil
import sys
import tempfile
import time
import tomllib
from xml.etree.ElementTree import Element, SubElement, tostring

import alpha1_candidate_delivery as delivery
import alpha1_installed_compatibility as installed
import alpha2_profile as alpha
import compatibility
import packlib
from verify_native_parking_commission import read_nbt, tag


PROFILE = "alpha2-age-of-monarchs-v1"
VERSION = "0.8.0-alpha.1"
MARKER = "data/huntersgates_release_profile.dat"
COMMAND_STORAGE = "data/command_storage_huntersgates_release.dat"
POWER_POLICY = "data/huntersgates_world_powers.dat"
MAX_POWER_POLICY_BYTES = 16 * 1024 * 1024
MAX_POWER_POLICY_NBT_BYTES = 64 * 1024 * 1024
CONFIG = "config/huntersgates-release.toml"
SAVED_REFUSAL = "This save requires Alpha 2: Age of Monarchs. Reopen it with the matching candidate profile."
UNKNOWN_REFUSAL = "Unknown Hunters & Gates release profile. Use its exact supported identifier."
REFUSALS = (
    ("alpha1", "alpha1-awakening-v1", SAVED_REFUSAL),
    ("legacy", "legacy", SAVED_REFUSAL),
    ("unknown", "alpha2-age-of-monarchs-v999", UNKNOWN_REFUSAL),
)


def read_candidate(root: Path, folder: Path, source: str, addon_sha256: str | None = None) -> delivery.Candidate:
    delivery.require(alpha.PROFILE == PROFILE and alpha.VERSION == VERSION,
                     "This installed qualification is bound to the explicit Alpha 2 foundation definition.")
    return delivery._read_profile_candidate(root, folder, source, addon_sha256, release=alpha, label="Alpha 2")


def install_payload(candidate: delivery.Candidate, destination: Path, cache: Path, *, fetch=packlib.download) -> dict:
    return delivery._install_profile_payload(candidate, destination, cache, release=alpha, fetch=fetch)


def profile_marker(work: Path) -> dict:
    path = packlib.inside(work, work / compatibility.WORLD_NAME / MARKER)
    saved = tag(read_nbt(path, limit=1_048_576), "data", 10)
    delivery.require(set(saved) == {"schema", "profile"} and tag(saved, "schema", 3) == 1
                     and tag(saved, "profile", 8) == PROFILE,
                     "The actual saved world must contain exactly the Alpha 2 schema-1 release marker.")
    return {"schema": 1, "profile": PROFILE, **installed.identity(path)}


def world_power_policy(work: Path) -> dict:
    """Observe persisted activation metadata, without claiming any earned stage."""
    path = packlib.inside(work, work / compatibility.WORLD_NAME / POWER_POLICY)
    delivery.require(path.is_file() and 0 < path.stat().st_size <= MAX_POWER_POLICY_BYTES,
                     "Missing or oversized original Alpha 2 world-power checkpoint.")
    original = installed.identity(path)
    saved = tag(read_nbt(path, limit=MAX_POWER_POLICY_NBT_BYTES), "data", 10)
    versions = {name: tag(saved, name, 3) for name in
                ("schema", "shared_progression_version", "sans_ranged_version")}
    delivery.require(versions == {"schema": 2, "shared_progression_version": 1, "sans_ranged_version": 1},
                     "The actual Alpha 2 world-power checkpoint must retain schema 2 and both version-1 markers.")
    revision = tag(saved, "revision", 4)
    holdings = tag(saved, "holdings", 9)
    delivery.require(revision >= 0 and tag(saved, "legacy_unique_blocked", 1) in (0, 1)
                     and 0 < len(tag(saved, "policy_json", 8)) <= 262_144
                     and len(holdings) <= 100_000 and all(row.kind == 10 for row in holdings),
                     "The original native world-power owner is incomplete or malformed.")
    delivery.require(installed.identity(path) == original,
                     "Original Alpha 2 world-power bytes changed while being observed.")
    return {**versions, "revision": revision, "ownership_records": len(holdings),
            "authority_extension_present": "authority_v1" in saved, **original}


def retain_world_power_policy(work: Path, output: Path, phase: str) -> dict:
    """Copy selected original bytes after shutdown; never reconstruct an NBT file."""
    delivery.require(phase in ("initial", "reopen"), "Unknown original world-power observation phase.")
    source = packlib.inside(work, work / compatibility.WORLD_NAME / POWER_POLICY)
    delivery.require(source.is_file() and 0 < source.stat().st_size <= MAX_POWER_POLICY_BYTES,
                     "Missing or oversized original Alpha 2 world-power checkpoint.")
    original = installed.identity(source)
    with source.open("rb") as stream:
        raw = stream.read(MAX_POWER_POLICY_BYTES + 1)
    delivery.require(0 < len(raw) <= MAX_POWER_POLICY_BYTES and len(raw) == original["size"],
                     "Original world-power checkpoint changed during bounded retention.")
    target = packlib.inside(output, output / "saved-world-power-policy" / (phase + ".dat"))
    delivery.require(not target.exists(), "Preserve the previously retained original world-power checkpoint.")
    packlib.atomic(target, raw)
    delivery.require(installed.identity(target) == original and installed.identity(source) == original,
                     "Retained world-power bytes differ from the original native checkpoint.")
    return {"path": target.relative_to(output).as_posix(), **original}


def retained_world(work: Path) -> dict:
    world = packlib.inside(work, work / compatibility.WORLD_NAME)
    level_file = world / "level.dat"
    data = tag(read_nbt(level_file), "Data", 10)
    generation = tag(data, "WorldGenSettings", 10)
    dimensions = tag(generation, "dimensions", 10)
    generator = tag(tag(dimensions, "minecraft:overworld", 10), "generator", 10)
    delivery.require(tag(generation, "seed", 4) == 9 and tag(generator, "type", 8) == "minecraft:noise"
                     and tag(generator, "settings", 8) == "minecraft:overworld" and tag(data, "GameType", 3) == 0,
                     "The retained world must be the actual normal seed-9 Survival world.")
    configuration = tomllib.loads((work / CONFIG).read_text(encoding="utf-8"))
    waystones = tomllib.loads((work / "config/waystones-common.toml").read_text(encoding="utf-8"))
    delivery.require(configuration.get("profile") == PROFILE
                     and waystones.get("teleports", {}).get("enableCosts") is False
                     and waystones["teleports"].get("transportPets") == "DISABLED"
                     and waystones["teleports"].get("transportLeashed") == "DISABLED"
                     and waystones.get("inventoryButton", {}).get("inventoryButton") == "NONE",
                     "Native-expanded release and Waystones configs must retain the reviewed Alpha 2 policy.")
    return {"world": compatibility.WORLD_NAME, "level": installed.identity(level_file),
            "profile_marker": profile_marker(work), "world_power_policy": world_power_policy(work),
            "seed": 9, "generator": "minecraft:noise",
            "settings": "minecraft:overworld", "gametype": "survival",
            "runtime_config_identity": {name: installed.identity(work / name) for name in
                                        (CONFIG, "config/waystones-common.toml")}}


def qualify_same_profile(java: str, argfile: Path, work: Path, output: Path, seconds: int, result: dict) -> None:
    delivery.require(not (work / compatibility.WORLD_NAME).exists(),
                     "Alpha 2 startup requires a fresh disposable world.")
    witness = secrets.token_hex(16)
    initial = {}
    result["server_passes"] = [initial]
    compatibility.boot_server(java, argfile, work, output, "initial", witness, seconds, initial)
    marker = profile_marker(work)
    result["profile_marker_after_initial_shutdown"] = marker
    result["stages"]["initial_start_marker"] = "pass"
    retained = result["retained_world_power_policy"] = {}
    retained["initial"] = retain_world_power_policy(work, output, "initial")
    policy = world_power_policy(work)
    result["world_power_policy_after_initial_shutdown"] = policy
    result["stages"]["initial_world_power_policy"] = "pass"
    saved = compatibility.saved_world_snapshot(work)
    result["saved_world_after_initial_shutdown"] = saved
    # Observation only: no copied/replaced world, reset, install or config change
    # occurs between these two actual production JVMs.
    delivery.require(profile_marker(work) == marker, "Original Alpha 2 marker changed before reopen.")
    delivery.require(world_power_policy(work) == policy, "Original Alpha 2 world-power checkpoint changed before reopen.")
    reopened = {}
    result["server_passes"].append(reopened)
    compatibility.boot_server(java, argfile, work, output, "reopen", witness, seconds, reopened, saved=saved)
    after = profile_marker(work)
    delivery.require(after == marker, "The original Alpha 2 marker bytes changed across same-profile reopen.")
    result["profile_marker_after_reopen_shutdown"] = after
    retained["reopen"] = retain_world_power_policy(work, output, "reopen")
    reopened_policy = world_power_policy(work)
    delivery.require(reopened_policy["revision"] >= policy["revision"],
                     "The original world-power revision regressed across same-profile reopen.")
    result["world_power_policy_after_reopen_shutdown"] = reopened_policy
    result["stages"]["reopened_world_power_policy"] = "pass"
    result["saved_world_after_reopen_shutdown"] = compatibility.saved_world_snapshot(work)
    result["retained_world"] = retained_world(work)
    result["stages"]["same_profile_reopen"] = "pass"


def require_refusal(receipt: dict, failure: str | None, console: str, expected: str) -> None:
    """A crash, timeout, echoed input or successful startup is never a refusal pass."""
    delivery.require(failure == "Dedicated server failed startup or clean shutdown; see logs / crash reports."
                     and receipt.get("status") == "fail" and receipt.get("startup") is False
                     and receipt.get("commands") == [] and receipt.get("native_storage_write") is False
                     and receipt.get("native_witness_confirmed") is False
                     and receipt.get("native_save_confirmed") is False
                     and type(receipt.get("exit_code")) is int and receipt["exit_code"] in (0, 1),
                     "A refusal requires natural process completion before native startup or commands; crashes/timeouts do not pass.")
    exception = r"(?:^|\n)(?:Caused by: )?java\.lang\.IllegalStateException: " + re.escape(expected) + r"(?:\r?\n|$)"
    delivery.require(re.search(exception, console) is not None
                     and "com.huntersandgates.release.Alpha1Policy." in console,
                     "The actual production profile owner did not report the exact expected refusal.")


def retain_native_logs(work: Path, output: Path) -> dict:
    retained = {}
    for folder_name, pattern in (("logs", "*.log"), ("crash-reports", "crash-*.txt")):
        for file in (work / folder_name).glob(pattern):
            if file.is_file() and not packlib.linked(file) and file.stat().st_size <= compatibility.MAX_LOG_BYTES:
                target = output / folder_name / file.name
                packlib.atomic(target, compatibility.scrub(file.read_text(errors="replace")).encode("utf-8"))
                retained[target.relative_to(output).as_posix()] = installed.identity(target)
    return retained


def qualify_refusals(java: str, argfile: Path, work: Path, output: Path, seconds: int, result: dict) -> None:
    original_marker = profile_marker(work)
    original_policy = world_power_policy(work)
    original_world = compatibility.saved_world_snapshot(work)
    original_config = installed.identity(work / CONFIG)
    cases = result["refusal_controls"] = []
    for name, configured, expected in REFUSALS:
        evidence = output / ("refusal-" + name)
        evidence.mkdir()
        record = {"case": name, "configured_profile": configured, "saved_profile": PROFILE,
                  "expected_refusal": expected, "status": "fail", "evidence_directory": evidence.name,
                  "scope": "disposable copy of the real Alpha 2 world"}
        cases.append(record)
        with tempfile.TemporaryDirectory(prefix="hunters-gates-alpha2-refusal-") as directory:
            copied = Path(directory).resolve()
            # The original positive installation and world remain untouched.
            # Copies are sequential and removed after their bounded process.
            shutil.copytree(work, copied, dirs_exist_ok=True, symlinks=True)
            copied_args = delivery.plain_path(copied / argfile.relative_to(work))
            delivery.require(installed.identity(copied_args) == installed.identity(argfile),
                             "Copied native loader arguments differ from the positive installation.")
            delivery.verify_archives(copied, result["installed"])
            before = profile_marker(copied)
            policy_before = world_power_policy(copied)
            delivery.require(before == original_marker and policy_before == original_policy
                             and compatibility.saved_world_snapshot(copied) == original_world,
                             "Refusal control must begin with an exact copy of the genuinely saved Alpha 2 world.")
            record["profile_marker_before"] = before
            record["world_power_policy_before"] = policy_before
            record["saved_world_before_refusal"] = original_world
            packlib.atomic(copied / CONFIG, ('profile = ' + json.dumps(configured) + '\n').encode("utf-8"))
            process = record["native_process"] = {}
            failure = None
            try:
                try:
                    compatibility.boot_server(java, copied_args, copied, evidence, "initial", secrets.token_hex(16), seconds, process)
                except packlib.PackError as error:
                    failure = str(error)
                record["observed_process_failure"] = failure
                console_path = evidence / "server-console.log"
                delivery.require(console_path.is_file() and console_path.stat().st_size <= compatibility.MAX_LOG_BYTES,
                                 "Original bounded refusal console is missing.")
                require_refusal(process, failure, console_path.read_text(encoding="utf-8"), expected)
                after = profile_marker(copied)
                delivery.require(after == before, "Refused startup changed the original saved profile marker bytes.")
                policy_after = world_power_policy(copied)
                delivery.require(policy_after == policy_before,
                                 "Refused startup changed the original world-power checkpoint bytes.")
                saved_after = compatibility.saved_world_snapshot(copied)
                delivery.require(saved_after[COMMAND_STORAGE] == original_world[COMMAND_STORAGE],
                                 "Refused startup changed the original command-storage witness bytes.")
                actual = tomllib.loads((copied / CONFIG).read_text(encoding="utf-8")).get("profile")
                delivery.require(type(actual) is str and actual == configured,
                                 "The requested refusal profile was silently corrected or replaced.")
                delivery.verify_archives(copied, result["installed"])
                record.update(profile_marker_after=after, actual_configured_profile=actual,
                              world_power_policy_after=policy_after,
                              saved_world_after_refusal=saved_after,
                              preserved_saved_files=[MARKER, COMMAND_STORAGE, POWER_POLICY], status="pass")
            finally:
                record["native_logs"] = retain_native_logs(copied, evidence)
        result["stages"]["refuses_" + name] = "pass"
    delivery.require(profile_marker(work) == original_marker
                     and world_power_policy(work) == original_policy
                     and compatibility.saved_world_snapshot(work) == original_world
                     and installed.identity(work / CONFIG) == original_config,
                     "Refusal controls changed the original successful installation or world.")


def junit(result: dict) -> Element:
    names = ("exact_installed_artifacts", "initial_start_marker", "initial_world_power_policy",
             "reopened_world_power_policy", "same_profile_reopen",
             *("refuses_" + name for name, _, _ in REFUSALS), "unchanged_installed_archives")
    failures = sum(result.get("stages", {}).get(name) != "pass" for name in names)
    suite = Element("testsuite", name="Alpha 2 installed profile foundation", tests=str(len(names)), failures=str(failures))
    for name in names:
        case = SubElement(suite, "testcase", name=name)
        if result.get("stages", {}).get(name) != "pass":
            SubElement(case, "failure", message=result.get("error", "Native foundation check did not complete."))
    return suite


def run(root: Path, folder: Path, output: Path, source: str, *, eula: bool = False, seconds: int = 600,
        java: str | None = None, addon_sha256: str | None = None) -> bool:
    delivery.require(eula, "Minecraft EULA acceptance is required for an actual server qualification.")
    delivery.require(type(seconds) is int and 60 <= seconds <= 1200,
                     "Use a bounded server pass timeout from 60 to 1200 seconds.")
    candidate = read_candidate(root, folder, source, addon_sha256)
    output = delivery.new_directory(output, candidate=candidate.folder, source_root=candidate.root, evidence=True)
    work = Path(tempfile.mkdtemp(prefix="hunters-gates-alpha2-installed-")).resolve()
    started = time.monotonic()
    result = {"schema": 1, "profile": PROFILE, "version": VERSION, "source_commit": source,
              "source_tree": candidate.record["source_tree"], "status": "fail", "stages": {},
              "minecraft": "1.21.1", "neoforge": candidate.lock["neoforge"],
              "scope": "installed production Alpha 2 foundation; two native JVMs in one new world and three refusal controls on copies",
              "client_gameplay": "not-tested", "natural_survival": "not-tested", "rendered": "not-tested",
              "advanced_alpha2_gameplay": "not-tested", "windows_singleplayer": "not-tested", "release_acceptance": "pending",
              "advanced_alpha2_gameplay_qualified": False, "progression_metadata_is_gameplay_evidence": False,
              "publication_allowed": False, "studio_activation_allowed": False,
              "runtime_directory": str(work), "runtime_must_not_be_uploaded": True,
              "tool_sha256": {name: packlib.file_hash(Path(__file__).resolve().with_name(name)) for name in
                              ("alpha2_candidate_delivery.py", "alpha2_profile.py", "alpha1_candidate_delivery.py",
                               "alpha1_installed_compatibility.py", "alpha1_profile.py", "compatibility.py", "packlib.py",
                               "publish_power_release.py", "verify_native_parking_commission.py")}}
    try:
        with tempfile.TemporaryDirectory(prefix="hunters-gates-alpha2-downloads-") as cache:
            result["installed"] = install_payload(candidate, work, Path(cache))
        result["stages"]["exact_installed_artifacts"] = "pass"
        java, result["jvm"] = installed.java_identity(java)
        argfile = installed.install_loader(java, work, output, candidate.lock["neoforge"], result)
        packlib.atomic(work / "eula.txt", b"eula=true\n")
        properties = (
            "server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\n"
            "level-name=" + compatibility.WORLD_NAME + "\nlevel-seed=9\nlevel-type=minecraft:normal\n"
            "gamemode=survival\ndifficulty=normal\nview-distance=3\nsimulation-distance=3\n"
            "max-players=1\nenable-query=false\nenable-rcon=false\nspawn-protection=0\nmax-tick-time=60000\n"
        )
        packlib.atomic(work / "server.properties", properties.encode("utf-8"))
        result["server_properties"] = {**installed.identity(work / "server.properties"), "text": properties}
        qualify_same_profile(java, argfile, work, output, seconds, result)
        delivery.verify_archives(work, result["installed"])
        delivery.require(installed.identity(argfile)["sha256"] == result["launcher"]["sha256"],
                         "Original loader arguments changed across the two native processes.")
        qualify_refusals(java, argfile, work, output, seconds, result)
        delivery.verify_archives(work, result["installed"])
        result["stages"]["unchanged_installed_archives"] = "pass"
        result["status"] = "pass"
    except Exception as error:
        result["error"] = compatibility.scrub(str(error))
    finally:
        result["native_logs"] = retain_native_logs(work, output)
        result["elapsed_seconds"] = round(time.monotonic() - started, 2)
        packlib.write_json(output / "result.json", result)
        packlib.atomic(output / "junit.xml", tostring(junit(result), encoding="utf-8"))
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
        print("Alpha 2 installed foundation refused: " + compatibility.scrub(str(error)), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
