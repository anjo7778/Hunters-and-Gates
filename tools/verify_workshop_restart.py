"""Require all six genuine native-world interruption/restart pairs and their original reports."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import uuid
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
CUTS = ("furnishing_intent", "fuel_witness", "staged_witness", "collecting_intent", "capture_witness", "released_markers")
SHA = re.compile(r"[0-9a-f]{64}")
PROFILE = "pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
MODERN_POLICY_OWNER = "data/huntersgates_modern_world.dat"
DISABLED_MODERN_POLICY = {"schema": 3, "policy": "modern_world_v3_ordered_feature_inputs", "enabled": False,
                          "healthy": True, "cities": "", "roads": "", "facilities": "", "construction": "", "rail": ""}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def bounded(path: Path, limit: int = 8 * 1024 * 1024) -> bytes:
    require(path.is_file() and not path.is_symlink(), "Missing or linked original evidence: " + str(path))
    require(0 < path.stat().st_size <= limit, "Empty or oversized original evidence: " + str(path))
    return path.read_bytes()


def digest(path: Path) -> str:
    require(path.is_file() and not path.is_symlink(), "Missing or linked hashed file: " + str(path))
    result = hashlib.sha256()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            result.update(block)
    return result.hexdigest()


def exact_uuid(value: object) -> str:
    require(isinstance(value, str), "Missing native UUID")
    try:
        parsed = uuid.UUID(value)
    except (ValueError, AttributeError) as error:
        raise ValueError("Malformed native UUID") from error
    require(str(parsed) == value and parsed.int != 0, "Noncanonical native UUID")
    return value


def integer(row: dict, name: str, minimum: int, maximum: int) -> int:
    value = row.get(name)
    require(type(value) is int and minimum <= value <= maximum, "Invalid native observation: " + name)
    return value


def hashes(value: object, minimum: int = 1) -> dict:
    require(type(value) is dict and len(value) >= minimum, "Missing original owner hashes")
    for path, checksum in value.items():
        require(type(path) is str and path and not Path(path).is_absolute()
                and ".." not in Path(path).parts and "\\" not in path, "Invalid relative evidence path")
        require(type(checksum) is str and SHA.fullmatch(checksum) is not None, "Invalid original hash")
    return value


def verify_pair(fault: dict, resume: dict, host: dict, required_os: str | None = None) -> dict:
    """Pure negative-testable evidence gate; never creates a native result."""
    require(type(fault) is dict and type(resume) is dict and type(host) is dict, "Missing native process evidence")
    cut = fault.get("cut")
    require(cut in CUTS and resume.get("cut") == cut and host.get("cut") == cut, "Wrong interruption boundary")
    run = exact_uuid(fault.get("run"))
    require(resume.get("run") == run and host.get("run") == run, "Different worlds/runs cannot form a recovery pair")
    require(fault.get("schema") == resume.get("schema") == 1, "Unknown native evidence schema")
    require(fault.get("stage") == "fault" and resume.get("stage") == "resume", "Wrong dedicated server stages")
    require(fault.get("status") == "interrupted_at_verified_barrier" and resume.get("status") == "passed",
            "An interrupted, failed or partial native run is not recovery qualification")
    require(host.get("fault_exit") == fault.get("halt_code") == 73 and fault.get("graceful_shutdown") is False,
            "The first JVM must halt at the actual barrier without graceful saving")
    require(host.get("resume_exit") == 0 and host.get("fault_timed_out") is False and host.get("resume_timed_out") is False,
            "Both native processes must finish their intended bounded outcomes")
    identities = []
    for stage, row in (("fault", fault), ("resume", resume)):
        pid = integer(row, "pid", 1, 2**63 - 1)
        require(host.get(stage + "_pid") == pid, "Host did not launch the reported native process")
        began = row.get("process_started")
        require(type(began) is str and "T" in began and began.endswith("Z"), "Missing JVM start identity")
        identities.append((pid, began))
        require(type(row.get("provider")) is str and "FileSystemProvider" in row["provider"], "Missing actual filesystem provider")
        require(type(row.get("file_store")) is str and row["file_store"], "Missing actual native filesystem type")
        require(str(row.get("java", "")).startswith("21."), "Pinned Java 21 is required")
        require(row.get("world") == fault.get("world") and row["world"], "The second JVM must reopen the same native world path")
        if required_os == "Windows":
            require(str(row.get("os", "")).startswith("Windows"), "A real Windows provider is required")
        elif required_os == "Linux":
            require(row.get("os") == "Linux", "A real Linux provider is required")
        checks = row.get("checkpoint_observations")
        require(type(checks) is list and len(checks) <= 256, "Missing or unbounded checkpoint observations")
        for check in checks:
            require(check.get("owner") in {"society", "machines"} and type(check.get("success")) is bool,
                    "Malformed actual checkpoint observation")
            integer(check, "tick", 0, 2**63 - 1)
            integer(check, "nanos", 1, 10**13)
    require(identities[0] != identities[1], "Recovery must occur in a separate JVM")
    for field in ("provider", "file_store", "os", "java", "native_seed"):
        require(fault.get(field) == resume.get(field), "Native runtime/provider changed across restart: " + field)
    baseline = integer(fault, "baseline_time", 0, 2**63 - 1)
    require(resume.get("baseline_time") == resume.get("boot_time") == baseline,
            "Resume did not load the original saved level.dat clock")
    cut_time = integer(fault, "interruption_time", baseline, 2**63 - 1)
    require(resume.get("interruption_time") == cut_time, "Lost original interruption clock")
    require(integer(resume, "finished_tick", 0, 2**63 - 1) >= cut_time,
            "Native world ticks did not recover the original custody clock")
    for field in ("same_native_world", "exact_native_owners_loaded", "exact_controller_checkpoint_loaded",
                  "supplier_playerdata_loaded", "supplier_observer_loaded", "original_body_loaded", "modern_policy_loaded_exactly"):
        require(resume.get(field) is True, "Missing actual reload proof: " + field)
    for row in (fault, resume):
        policy = row.get("modern_generation_policy")
        require(type(policy) is dict and policy == DISABLED_MODERN_POLICY
                and type(policy.get("schema")) is int and policy.get("enabled") is False and policy.get("healthy") is True,
                "Missing exact healthy disabled modern generation policy")
    require(fault.get("modern_policy_saved_before_work") is True,
            "Controlled physical setup did not retain its original generation policy before work")
    for field in ("original_hunter", "original_body", "original_supplier"):
        require(exact_uuid(fault.get(field)) == exact_uuid(resume.get(field)), "Native identity changed during restart: " + field)
    if cut not in {"furnishing_intent", "fuel_witness"}:
        require(exact_uuid(fault.get("original_job")) == exact_uuid(resume.get("original_job")), "Original reservation identity changed")
    lots = fault.get("original_lots")
    require(type(lots) is list and len(lots) == 3 and len({exact_uuid(value) for value in lots}) == 3
            and lots == resume.get("original_lots"), "Paid original lot identities changed")
    original = hashes(fault.get("fault_owner_sha256"), 8)
    require("level.dat" in original and any(key.startswith("playerdata/") for key in original)
            and "data/huntersgates_countries.dat" in original and "data/huntersgates_infrastructure.dat" in original
            and MODERN_POLICY_OWNER in original
            and any(key.startswith("region/") for key in original) and any(key.startswith("entities/") for key in original),
            "Missing native world, player, country, infrastructure or generation policy owner")
    baseline_owners = hashes(fault.get("baseline_owner_sha256"), 8)
    require(baseline_owners.get(MODERN_POLICY_OWNER) == original[MODERN_POLICY_OWNER],
            "Original generation policy changed before the custody interruption")
    require(original == hashes(host.get("before_resume_owner_sha256"), 8),
            "Original native files were changed or replaced before the second JVM opened them")
    loaded = hashes(resume.get("resume_owner_sha256"), 8)
    require(original.keys() == loaded.keys()
            and all(checksum == loaded[name] for name, checksum in original.items() if name != "level.dat"),
            "Original native owner, player or region files changed during actual reload")
    # Normal dedicated startup rewrites Data.LastPlayed in level.dat. The native
    # probe compares both complete decoded tags with only that timestamp removed;
    # clock, seed, rules and every other field must remain exactly equal.
    startup = resume.get("level_dat_startup")
    require(type(startup) is dict and startup.get("native_data_unchanged") is True
            and startup.get("original_sha256") == original["level.dat"]
            and startup.get("loaded_sha256") == loaded["level.dat"],
            "Missing exact native level.dat comparison across dedicated startup")
    last_played = integer(startup, "original_last_played", 1, 2**63 - 1)
    integer(startup, "loaded_last_played", last_played, 2**63 - 1)
    verified = hashes(resume.get("verified_pre_shutdown_owner_sha256"), 8)
    shutdown = hashes(host.get("after_resume_owner_sha256"), 6)
    require(verified.get(MODERN_POLICY_OWNER) == shutdown.get(MODERN_POLICY_OWNER) == original[MODERN_POLICY_OWNER],
            "Original disabled generation policy changed during recovery or native shutdown")
    require(SHA.fullmatch(str(fault.get("fault_nbt_sha256", ""))) is not None
            and SHA.fullmatch(str(resume.get("result_nbt_sha256", ""))) is not None, "Missing original custody NBT receipt")
    integer(resume, "hunter_gold", 997, 997); integer(resume, "supplier_gold", 503, 503); integer(resume, "combat_xp", 0, 0)
    minimum_ticks = 400 if cut == "furnishing_intent" else 300
    replay_ticks = integer(resume, "no_replay_ticks", minimum_ticks, 6000)
    if cut != "furnishing_intent":
        require(resume["finished_tick"] - replay_ticks >= cut_time,
                "Replay observation began before the original custody clock was recovered")
    integer(resume, "observed_resume_ticks", minimum_ticks, 6000)
    if cut == "furnishing_intent":
        require(resume.get("outcome") == "protected_incomplete_furnishing", "Incomplete installation may not be silently rebuilt")
        integer(resume, "production_count", 0, 0); integer(resume, "remaining_mana", 0, 0)
        require(fault.get("checkpoint_owner") == "society", "Furnishing cut must follow the actual Society intent barrier")
    else:
        require(resume.get("outcome") == "completed_exactly_once", "Positive physical custody must recover to one real product")
        integer(resume, "production_count", 1, 1)
        peak = integer(resume, "peak_mana", 1, 10000)
        cost = integer(resume, "recipe_mana", 1, peak)
        require(integer(resume, "remaining_mana", 0, 10000) == peak - cost, "Native energy was duplicated or lost")
        require(fault.get("checkpoint_owner") == ("society" if cut == "collecting_intent" else "machines"),
                "Interruption did not follow the intended original native save owner")
    return {"cut": cut, "run": run, "outcome": resume["outcome"], "provider": resume["provider"],
            "file_store": resume["file_store"], "production_count": resume["production_count"],
            "native_resume_ticks": resume["observed_resume_ticks"], "no_replay_ticks": resume["no_replay_ticks"]}


def verify_xml(path: Path) -> str:
    raw = bounded(path, 2 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected XML declarations")
    document = ET.fromstring(raw)
    cases = list(document.iter("testcase"))
    require(len(cases) == 1 and cases[0].get("name") == "huntersgates:workshop_restart_resume"
            and cases[0].get("classname") == "huntersgates:empty", "Expected exactly one genuine dedicated recovery GameTest")
    require(not any(list(document.iter(tag)) for tag in ("failure", "error", "skipped")), "Native recovery XML failed or skipped")
    for suite in document.iter("testsuite"):
        require(all(suite.get(key, "0") == "0" for key in ("failures", "errors", "skipped", "disabled")), "Native suite records non-passing recovery")
    return hashlib.sha256(raw).hexdigest()


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    raw = bounded(path, 16 * 1024 * 1024); row = json.loads(raw)
    require(row.get("schema") == 1 and row.get("runtime_profile") == PROFILE, "Wrong compiled native restart profile")
    source = hashes(row.get("source_files"), 100); compiled = hashes(row.get("compiled_files"), 100)
    for suffix in ("NativeSocietyWorkshopRestartGameTests.java", "WorkshopRestartServer.java", "WorkshopRestartProbe.java",
                   "WorkshopRestartCheckpointMixin.java", "WorkshopScheduler.java", "WorkshopSaveCheckpoint.java", "AtomicSocietySave.java"):
        require(any(key.endswith("/" + suffix) for key in source), "Source manifest omits " + suffix)
    require(any(key.endswith("/NativeSocietyWorkshopRestartGameTests.class") for key in compiled), "Native scenario was not compiled")
    mods = row.get("runtime_mods")
    require(type(mods) is list and len(mods) >= 10 and len({mod.get("name") for mod in mods}) == len(mods), "Missing pinned native runtime")
    require(any(mod.get("name") == "SLR1.3.3.jar" for mod in mods)
            and any(mod.get("name") == "SLHS-1.0.11.jar" for mod in mods), "Wrong original SLR/Society runtime")
    for mod in mods:
        require(type(mod.get("name")) is str and Path(mod["name"]).name == mod["name"]
                and SHA.fullmatch(str(mod.get("sha256", ""))) is not None, "Malformed pinned runtime digest")
    launch = row.get("launch")
    require(type(launch) is dict and launch.get("main_class") == "net.neoforged.devlaunch.Main",
            "Missing canonical ModDev dedicated launcher")
    classpath = launch.get("classpath")
    require(type(classpath) is list and len(classpath) >= 10 and all(type(path) is str and path for path in classpath),
            "Missing canonical Gradle run classpath")
    providers = launch.get("jvm_provider_arguments")
    require(type(providers) is list and all(type(arg) is str for arg in providers), "Missing Gradle run argument providers")
    folders = [arg.removeprefix("-Dfml.modFolders=") for arg in providers if arg.startswith("-Dfml.modFolders=")]
    require(len(folders) == 1 and folders[0] == launch.get("mod_classes") and "huntersgates%%" in folders[0]
            and "huntersgates_test%%" in folders[0], "Wrong compiled native mod folders")
    argument_files = hashes(launch.get("argument_files_sha256"), 2)
    if repository is not None:
        repository = repository.resolve()
        for relative, checksum in {**source, **compiled, **argument_files}.items():
            actual = (repository / relative).resolve()
            require(actual.is_relative_to(repository) and digest(actual) == checksum, "Source/compiled bytes changed after preparation: " + relative)
        for mod in mods:
            require(digest(repository / "addon/.runtime-libs" / mod["name"]) == mod["sha256"], "Loaded native dependency changed: " + mod["name"])
            require(str(repository / "addon/.runtime-libs" / mod["name"]) in classpath,
                    "Canonical run classpath omits selected pinned native jar: " + mod["name"])
    return {"sha256": hashlib.sha256(raw).hexdigest(), "source_files": len(source), "compiled_files": len(compiled), "native_jars": len(mods)}


def verify_run(path: Path, expected_source: str | None = None, required_os: str | None = None) -> dict:
    root = path.resolve().parent; host = json.loads(bounded(path))
    require(host.get("schema") == 1 and host.get("status") == "passed", "Incomplete six-cut host qualification")
    require(re.fullmatch(r"[0-9a-f]{40}", str(host.get("source", ""))) is not None, "Missing source commit context")
    if expected_source is not None:
        require(host.get("source_mode") == "exact_committed" and host.get("source") == expected_source,
                "Only this clean exact committed source may qualify hosted activation")
    manifest = verify_manifest(root / "prepared-source.json")
    require(host.get("prepared_manifest_sha256") == manifest["sha256"], "Host and compiled manifest differ")
    cases = host.get("cases")
    require(type(cases) is list and len(cases) == len(CUTS) and {row.get("cut") for row in cases} == set(CUTS),
            "All six boundaries must execute exactly once; no missing, duplicate or substitute cases")
    results = []
    for row in cases:
        directory = root / row["cut"]
        require(directory.resolve().parent == root and not directory.is_symlink(), "Invalid native case path")
        fault = json.loads(bounded(directory / "fault-result.json")); resume = json.loads(bounded(directory / "resume-result.json"))
        results.append(verify_pair(fault, resume, row, required_os))
        require(digest(directory / "fault.nbt") == fault["fault_nbt_sha256"]
                and digest(directory / "result.nbt") == resume["result_nbt_sha256"], "Original custody NBT was replaced")
        require(digest(directory / "startup-level.nbt") == resume["level_dat_startup"]["loaded_sha256"],
                "Original post-startup level.dat bytes were not retained")
        for relative, checksum in fault["fault_owner_sha256"].items():
            original = directory / "interrupted-native-files" / relative
            require(original.resolve().is_relative_to(directory.resolve()) and digest(original) == checksum,
                    "Original interrupted native owner/region bytes were not retained: " + relative)
        require(verify_xml(directory / "gametest-results.xml") == row.get("xml_sha256"), "Original recovery XML was replaced")
    require(len({row["run"] for row in results}) == len(CUTS), "Each boundary requires its own fresh original world")
    return {"schema": 1, "status": "passed", "source": host["source"], "source_mode": host["source_mode"],
            "cases": results, "expected": 6, "passed": 6, "manifest": manifest,
            "scope": "Actual abrupt-process native world recovery on the recorded provider; not hardware power-loss atomicity"}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--source")
    parser.add_argument("--require-os", choices=("Linux", "Windows"))
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = verify_run(args.report, args.source, args.require_os)
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
