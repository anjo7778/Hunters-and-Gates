"""Strict evidence for normal dedicated stop/reopen of one unfinished shop and its unpaid cargo.

The controlled six-facility component is deliberately narrower than generated-world
activation, crash recovery or full-shop completion. No XML completion is invented
for the intentionally unfinished fresh GameTest.
"""
from __future__ import annotations
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath, PureWindowsPath
import re
import uuid

ROOT = Path(__file__).resolve().parents[1]
SHA = re.compile(r"[0-9a-f]{64}")
PROFILE = "pack-cities-transport-society-legacy-city-provider-no-tacz"


def original_native_world(value):
    if type(value) is not str or not value or "\x00" in value:return False
    posix=PurePosixPath(value);windows=PureWindowsPath(value)
    return (posix.is_absolute() or windows.is_absolute()) and ".." not in posix.parts and ".." not in windows.parts \
        and PurePosixPath(value.replace("\\","/")).name=="native-world"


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


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    raw = bounded(path, 16 * 1024 * 1024); row = json.loads(raw)
    require(row.get("schema") == 1 and row.get("runtime_profile") == PROFILE, "Wrong compiled native restart profile")
    source = hashes(row.get("source_files"), 100); compiled = hashes(row.get("compiled_files"), 100)
    for suffix in ("NativeSocietyDevelopmentRestartGameTests.java", "DevelopmentRestartServer.java",
                   "NativeSocietyDevelopmentJourneyGameTests.java", "CityDevelopment.java", "CityLifeCodec.java",
                   "CityCivilianViewPersistenceMixin.java", "NativeStopEvidence.java", "NativeStopEvidenceMixin.java"):
        require(any(key.endswith("/" + suffix) for key in source), "Source manifest omits " + suffix)
    require(any(key.endswith("/NativeSocietyDevelopmentRestartGameTests.class") for key in compiled), "Native scenario was not compiled")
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


def verify_pair(checkpoint: dict, resume: dict, host: dict) -> dict:
    """Read-only acceptance; a report with missing phases or claims cannot pass."""
    require(type(checkpoint) is dict and type(resume) is dict and type(host) is dict, "Both original process receipts are required")
    run = exact_uuid(checkpoint.get("run"))
    require(resume.get("run") == run == host.get("run"), "Different native world identities")
    require(checkpoint.get("status") == "checkpoint_saved" and checkpoint.get("stage") == "checkpoint"
            and resume.get("status") == "passed" and resume.get("stage") == "resume", "Incomplete native phase")
    for stage, receipt in (("checkpoint", checkpoint), ("resume", resume)):
        require(host.get(stage + "_exit") == 0 and host.get(stage + "_timed_out") is False, "Native process did not stop normally: " + stage)
        pid = integer(receipt, "pid", 1, 2**63 - 1)
        require(host.get(stage + "_pid") == pid, "The report belongs to another process")
        require(receipt.get("native_stop_returned") is True and integer(receipt, "tick_rate", 20, 20) == 20,
                "Only successful normal native shutdown and unchanged 20-TPS clock qualify")
        for name, expected in {"schema": 1, "native_seed": 606, "cursor": 2 if stage == "checkpoint" else 19,
                               "cargo": 17 if stage == "checkpoint" else 0,
                               "escrow": 5391 if stage == "checkpoint" else 5374}.items():
            integer(receipt, name, expected, expected)
        integer(receipt, "build_cycle", 0, 2**63 - 1)
        require(type(receipt.get("process_started")) is str and receipt["process_started"], "Missing original process start")
        require(integer(receipt, "source_items", 0, 393) == 374, "Retained source stock changed across the cut")
        require(integer(receipt, "worker_gold", 0, 2**63 - 1) == 245 and integer(receipt, "wages", 0, 2**63 - 1) == 45,
                "Recovery may not replay the original ordinary wage")
        owners = hashes(receipt.get("owner_sha256"), 8)
        require("level.dat" in owners and "data/hunter_society.dat" in owners
                and "data/huntersgates_infrastructure.dat" in owners and "data/huntersgates_road_construction.dat" in owners
                and len([p for p in owners if p.startswith("playerdata/") and p.endswith(".dat")]) == 3
                and any(p.startswith("region/") and p.endswith(".mca") for p in owners), "Missing native owner, player or region bytes")
    require(checkpoint["pid"] != resume["pid"] and checkpoint["process_started"] != resume["process_started"], "A same-process reload is not a restart")
    require(checkpoint.get("world") == resume.get("world") and type(checkpoint.get("world")) is str
            and original_native_world(checkpoint["world"]), "The same original native world must reopen")
    require(checkpoint.get("native_seed") == resume.get("native_seed") == 606, "Native world seed changed")
    worker = exact_uuid(checkpoint.get("worker"))
    require(resume.get("worker") == worker == str(resume.get("same_logical_worker")), "A substitute worker cannot qualify")
    require(checkpoint.get("cursor") == 2 and checkpoint.get("cargo") == 17
            and checkpoint.get("cargo_item") == "minecraft:white_concrete" and checkpoint.get("escrow") == 5391,
            "The real second pickup is the only declared checkpoint")
    for name, expected in {"initial_cursor": 2, "initial_cargo": 17, "initial_escrow": 5391}.items():
        integer(resume, name, expected, expected)
    require(resume.get("initial_cursor") == 2 and resume.get("initial_cargo") == 17 and resume.get("initial_escrow") == 5391
            and resume.get("cursor") == 19 and resume.get("cargo") == 0 and resume.get("cargo_item") == "" and resume.get("escrow") == 5374,
            "The exact saved stack must become 17 real paid cells with no extra pickup")
    for key in ("exact_saved_services_loaded", "exact_saved_infrastructure_loaded", "native_playerdata_loaded", "original_body_absent"):
        require(resume.get(key) is True, "Missing real recovery witness: " + key)
    checksum = checkpoint.get("checkpoint_nbt_sha256")
    require(type(checksum) is str and SHA.fullmatch(checksum) is not None and resume.get("checkpoint_nbt_sha256") == checksum,
            "Both JVMs must observe the same immutable checkpoint witness")
    cut_time = integer(checkpoint, "saved_time", 1, 2**63 - 1)
    end_time = integer(resume, "saved_time", cut_time + 1, cut_time + 2399)
    began = integer(checkpoint, "build_started", 0, cut_time)
    require(integer(resume, "boot_time", cut_time, cut_time) == cut_time
            and integer(resume, "build_started", began, began) == began and end_time - began < 23999,
            "Native saved clock and original build deadline must survive reopening")
    require(checkpoint.get("build_cycle") == resume.get("build_cycle"), "Recovery changed the original native cycle")
    view_tick = integer(resume, "normal_view_materialized_tick", cut_time + 1, end_time)
    money = integer(checkpoint, "money", 1, 2**63 - 1)
    require(integer(resume, "initial_money", money, money) == money == integer(resume, "money", money, money),
            "Joined original currency custodians do not conserve money")
    require(type(resume.get("walked")) in (int, float) and 1 < resume["walked"] < 10000
            and type(resume.get("largest_step")) in (int, float) and 0 < resume["largest_step"] <= 1.5,
            "Actual walking must respect the original native movement bound")
    rows = resume.get("placements")
    require(type(rows) is list and len(rows) == 17, "All 17 single-step payment observations are required")
    paid = integer(checkpoint, "last_placement", began, cut_time)
    for index, row in enumerate(rows, 3):
        tick = integer(row, "tick", view_tick, end_time)
        next_paid = integer(row, "paid_tick", paid + 20, tick)
        require(next_paid >= tick - 1 and integer(row, "cursor", index, index) == index
                and integer(row, "cargo", 19 - index, 19 - index) == 19 - index
                and integer(row, "escrow", 5393 - index, 5393 - index) == 5393 - index
                and integer(row, "money", money, money) == money,
                "An actual resumed payment, material or cadence receipt is inconsistent")
        paid = next_paid
    require(integer(resume, "last_placement", paid, paid) == paid, "Final saved placement does not match the observed native work")
    return {"run": run, "worker": worker, "checkpoint_time": cut_time, "resume_end": end_time,
            "paid_placements": 17, "remaining_source_items": 374, "money": money,
            "scope": "Normal dedicated stop/reopen of authored partial shop and unpaid cargo; no full-shop or generated-world claim"}


def verify_run(path: Path, expected_source: str | None = None) -> dict:
    root = path.resolve().parent
    host = json.loads(bounded(path))
    require(host.get("schema") == 1 and host.get("status") == "passed", "Incomplete development restart host")
    source = host.get("source")
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source) is not None, "Missing exact source")
    if expected_source is not None:
        require(source == expected_source and host.get("source_mode") == "exact_committed", "Wrong or dirty source cannot qualify")
    manifest = verify_manifest(root / "prepared-source.json")
    require(manifest["sha256"] == host.get("prepared_manifest_sha256"), "Manifest changed after compilation")
    case = root / "native-case"
    require(case.is_dir() and not case.is_symlink(), "Missing original native case")
    checkpoint = json.loads(bounded(case / "checkpoint-result.json"))
    resume = json.loads(bounded(case / "resume-result.json"))
    pair = verify_pair(checkpoint, resume, host)
    require(digest(case / "checkpoint.nbt") == checkpoint["checkpoint_nbt_sha256"], "Checkpoint witness bytes changed")
    require(Path(checkpoint["world"]).resolve() == (case / "native-world").resolve(), "Receipt names another world")
    require(host.get("before_resume_owner_sha256") == checkpoint["owner_sha256"], "The host did not verify original saved owner bytes before reopening")
    for relative, checksum in checkpoint["owner_sha256"].items():
        actual = case / "checkpoint-native-files" / relative
        require(actual.resolve().is_relative_to(case.resolve()) and digest(actual) == checksum, "Original stopped native bytes were not retained: " + relative)
    for relative, checksum in resume["owner_sha256"].items():
        actual = case / "native-world" / relative
        require(actual.resolve().is_relative_to(case.resolve()) and digest(actual) == checksum, "Final native world bytes changed: " + relative)
    return {"schema": 1, "status": "passed", "source": source, "source_mode": host["source_mode"], "manifest": manifest, "pair": pair}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--source")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = verify_run(args.report, args.source)
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
