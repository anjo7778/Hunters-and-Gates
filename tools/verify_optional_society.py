"""Read original legacy GameTests and actual absent-Society runtime observations.

This verifies ten unchanged component cases, not Alpha compatibility or release
acceptance. The native witness must prove absence before and after the original
GameTestServer; a conditional success with Society present cannot qualify.
"""
from __future__ import annotations

import argparse
from collections import Counter
from datetime import datetime, timezone
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import uuid
import xml.etree.ElementTree as ET

import packlib

ROOT = Path(__file__).resolve().parents[1]
INVENTORY = ROOT / "addon/src/gameTest/resources/optional-society-absence-inventory.json"
DIRECTORY = "gametest-without-society"
RUNTIME_PROFILE = "pack-no-cities-no-transport-no-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
SOCIETY_CLASSES = ["com.nexshey.huntersociety.data.HunterSocietySavedData",
                   "com.nexshey.huntersociety.data.SocietyHunterProfile",
                   "com.nexshey.huntersociety.presence.HunterPresenceManager"]
FLAGS = {"fullPackRuntime": "true", "withoutSociety": "true", "alpha1Runtime": "false",
         "cityRuntime": "false", "transportRuntime": "false", "foodRuntime": "false", "currencyRuntime": "false"}
SOURCE = re.compile(r"[a-f0-9]{40}\Z")
MAX_LOG = 16 * 1024 * 1024


def require(condition, message):
    if not condition:
        raise ValueError(message)


def plain(path: Path) -> Path:
    path = Path(path).absolute()
    require(path.resolve() == path and not any(packlib.linked(part) for part in (path, *path.parents)),
            "Original evidence cannot follow a linked or redirected path")
    return path


def raw(path: Path, limit: int = 2 * 1024 * 1024) -> bytes:
    path = plain(path)
    require(path.is_file() and 0 < path.stat().st_size <= limit, "Missing or unbounded original evidence: " + path.name)
    value = path.read_bytes()
    require(len(value) <= limit, "Original evidence grew beyond its bound")
    return value


def document(path: Path) -> dict:
    raw(path)
    value = packlib.read_native_json(path)
    require(type(value) is dict, "Expected one original evidence object")
    return value


def digest(path: Path, limit: int = MAX_LOG) -> str:
    return hashlib.sha256(raw(path, limit)).hexdigest()


def inventory(path: Path = INVENTORY) -> dict:
    value = document(path)
    require(type(value.get("schema")) is int and value["schema"] == 1
            and value.get("kind") == "optional_society_absence_v1" and value.get("profile") == "legacy"
            and value.get("component_only") is True and type(value.get("expected_count")) is int
            and value["expected_count"] == 10 and value.get("runtime_profile") == RUNTIME_PROFILE,
            "Unsupported original absent-Society component inventory")
    cases = value.get("cases")
    require(type(cases) is list and len(cases) == 10, "Every original absent-Society case is required")
    names = []
    for row in cases:
        require(type(row) is dict and set(row) == {"holder", "method", "name", "template", "batch", "timeout_ticks", "setup_ticks"},
                "Original native method metadata is incomplete")
        require(type(row["holder"]) is str and re.fullmatch(r"com\.huntersandgates\.test\.[A-Za-z]+GameTests", row["holder"])
                and type(row["method"]) is str and re.fullmatch(r"[a-z][A-Za-z0-9]+", row["method"])
                and row["name"] == row["method"].lower()
                and row["template"] in {"huntersgates:empty", "huntersgates:formation_arena"}
                and type(row["batch"]) is str and row["batch"]
                and type(row["timeout_ticks"]) is int and 0 < row["timeout_ticks"] <= 100
                and type(row["setup_ticks"]) is int and 0 <= row["setup_ticks"] <= 4,
                "Unexpected original absent-Society method identity")
        names.append(row["name"])
    require(len(set(names)) == 10, "Original absent-Society methods cannot repeat")
    for key in ("required_mods", "absent_mods"):
        ids = value.get(key)
        require(type(ids) is list and ids and len(ids) == len(set(ids))
                and all(type(item) is str and re.fullmatch(r"[a-z][a-z0-9_]+", item) for item in ids),
                "Unexpected original native mod inventory")
    require({"minecraft", "neoforge", "huntersgates", "huntersgates_test", "sololeveling", "slrforge"}.issubset(value["required_mods"])
            and {"hunter_society", "lostcities", "cityworld", "tellus", "roads", "automobility", "mtr", "simpleplanes", "waystones", "balm"}
            .issubset(value["absent_mods"])
            and not set(value["required_mods"]).intersection(value["absent_mods"])
            and value.get("absent_classes") == SOCIETY_CLASSES,
            "Actual optional provider and runtime class absence must remain mandatory")
    return value


def selection(value: dict) -> str:
    return "^(?:" + "|".join(sorted(row["name"] for row in value["cases"])) + ")$"


def source_identity(root: Path, source: str) -> str:
    require(type(source) is str and SOURCE.fullmatch(source), "An independent full source SHA is required")
    head = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
    require(head == source, "Original test source differs from the expected committed source")
    require(not subprocess.check_output(["git", "-C", str(root), "status", "--porcelain", "--untracked-files=all"]),
            "Original absent-Society evidence requires clean committed source")
    return subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD^{tree}"], text=True).strip()


def prepare(root: Path, source: str, directory: Path) -> dict:
    """Claim only a new disposable test folder; never delete an earlier native result."""
    root, directory = plain(root), plain(directory)
    require(directory == root / "addon/build" / DIRECTORY and not directory.exists(),
            "Use the exact fresh absent-Society directory; preserve all earlier evidence")
    tree = source_identity(root, source)
    path = root / INVENTORY.relative_to(ROOT)
    value = inventory(path)
    record = {"schema": 1, "kind": "optional_society_host_v1", "source_commit": source, "source_tree": tree,
              "run_id": str(uuid.uuid4()), "profile": "legacy", "runtime_profile": RUNTIME_PROFILE,
              "prepared_utc": datetime.now(timezone.utc).isoformat(), "inventory_sha256": digest(path),
              "filter": selection(value), "runtime_flags": FLAGS, "component_only": True}
    directory.mkdir(parents=True)
    (directory / "optional-society.marker").write_text(record["run_id"] + "\n", encoding="utf-8")
    packlib.write_json(directory / "optional-society-host.json", record)
    return record


def timestamp(value) -> datetime:
    require(type(value) is str, "Missing original native timestamp")
    parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
    require(parsed.tzinfo is not None, "Original native timestamps must retain their timezone")
    return parsed


def verify(directory: Path, source: str, launch_log: Path, *, source_tree: str,
           inventory_path: Path = INVENTORY) -> dict:
    require(SOURCE.fullmatch(source) and SOURCE.fullmatch(source_tree), "Exact original source and tree are required")
    directory = plain(directory)
    require(directory.name == DIRECTORY, "Wrong original absent-Society runtime directory")
    value = inventory(inventory_path)
    cases, expected = value["cases"], [row["name"] for row in value["cases"]]
    marker = directory / "optional-society.marker"
    run = raw(marker, 128).decode("utf-8").strip()
    require(str(uuid.UUID(run)) == run, "Invalid original native run UUID")
    host_path, witness_path = directory / "optional-society-host.json", directory / "optional-society-runtime.json"
    host, witness = document(host_path), document(witness_path)
    require(type(host.get("schema")) is int and host["schema"] == 1 and host.get("kind") == "optional_society_host_v1"
            and host.get("source_commit") == source and host.get("source_tree") == source_tree
            and host.get("run_id") == run and host.get("profile") == "legacy" and host.get("runtime_profile") == RUNTIME_PROFILE
            and host.get("component_only") is True and host.get("runtime_flags") == FLAGS
            and host.get("filter") == selection(value) and host.get("inventory_sha256") == digest(inventory_path),
            "Original source, runtime selection, inventory and host identity must agree")
    require(type(witness.get("schema")) is int and witness["schema"] == 1 and witness.get("kind") == "optional_society_runtime_v1"
            and witness.get("status") == "stopped" and witness.get("profile") == "legacy"
            and witness.get("source_commit") == source and witness.get("run_id") == run
            and witness.get("component_only") is True and witness.get("runtime_profile") == RUNTIME_PROFILE
            and witness.get("host_sha256") == digest(host_path) and witness.get("inventory_sha256") == digest(inventory_path)
            and witness.get("game_test_server") is True and witness.get("native_profile_loaded") is True
            and witness.get("absence_rechecked_after_tests") is True and not witness.get("error"),
            "A complete original legacy runtime absence witness is required before conditional successes can count")
    require(type(witness.get("pid")) is int and witness["pid"] > 0, "Missing original native server process")
    require(timestamp(host.get("prepared_utc")) <= timestamp(witness.get("started_utc")) <= timestamp(witness.get("stopped_utc")),
            "Original runtime witness chronology differs from its fresh host")
    require(witness.get("selected") == cases
            and all(type(row["timeout_ticks"]) is int and type(row["setup_ticks"]) is int for row in witness["selected"]),
            "Original native selection differs or permits an omitted, repeated or foreign case")
    mods = witness.get("loaded_mods")
    require(type(mods) is dict and set(value["required_mods"]).issubset(mods)
            and not set(value["absent_mods"]).intersection(mods)
            and all(type(key) is str and type(version) is str and version for key, version in mods.items())
            and mods.get("minecraft") == "1.21.1" and mods.get("neoforge") == "21.1.259",
            "Actual native ModList must contain the original core and exclude Society, cities and physical transport")
    require(witness.get("unavailable_classes") == {loader: SOCIETY_CLASSES for loader in ("production", "test", "context")},
            "Society native classes must be unavailable from each actual gameplay/test class loader")

    report_path, native_log = directory / "gametest-results.xml", directory / "logs/latest.log"
    xml = raw(report_path, 8 * 1024 * 1024)
    require(b"<!DOCTYPE" not in xml.upper() and b"<!ENTITY" not in xml.upper(), "External XML entities are unsupported")
    report = ET.fromstring(xml)
    require(report.tag in {"testsuite", "testsuites"}, "Unexpected original native XML root")
    observed = report.findall(".//testcase")
    require(Counter(row.get("name") for row in observed) == Counter(expected),
            "Every exact original native case must appear once in the original final XML")
    require(not any(report.findall(".//" + kind) for kind in ("failure", "error", "skipped")),
            "An original absence case failed, errored or skipped")
    for element in report.iter():
        for key in ("failures", "errors", "skipped", "disabled"):
            require(key not in element.attrib or element.attrib[key] == "0", "An original native summary contains " + key)
    for row in observed:
        duration = float(row.get("time", "nan"))
        require(math.isfinite(duration) and duration >= 0, "Missing original native case duration")
    native = raw(native_log, MAX_LOG).decode("utf-8")
    for phase in ("STARTED", "STOPPED"):
        marker_text = "HG_OPTIONAL_SOCIETY_ABSENCE_" + phase + " run=" + run + " source=" + source + " original_cases=10"
        require(native.count(marker_text) == 1, "The native log lacks its exact original absence lifecycle observation")
    require(native.count("All 10 required tests passed :)") == 1 and native.count("Game test server shutting down") == 1,
            "Original GameTestServer must report all ten required outcomes and its shutdown")
    require(not re.search(r"HG_NATIVE_FAILURE|HG_OPTIONAL_SOCIETY_ABSENCE_FAILED|Game test server crashed|"
                          r"Exception in server tick loop|Encountered an unexpected exception|ModLoadingException|\bFATAL\b", native),
            "Original native runtime reported a crash or failure")
    launch = raw(launch_log, MAX_LOG).decode("utf-8")
    require(len(re.findall(r"Linked [1-9][0-9]* GameTest holders in " + re.escape(RUNTIME_PROFILE)
                           + r" using isolated compiled output\.", launch)) == 1,
            "Original selected source/classpath linkage was not verified in the absent-Society profile")
    originals = {"marker": marker, "host": host_path, "native_runtime": witness_path,
                 "native_xml": report_path, "native_log": native_log, "launch_log": launch_log, "inventory": inventory_path}
    return {"schema": 1, "status": "passed", "qualification": False, "release_ready": False,
            "profile": "legacy", "runtime_profile": RUNTIME_PROFILE, "source_commit": source, "source_tree": source_tree,
            "run_id": run, "pid": witness["pid"], "original_cases": len(expected), "case_names": expected,
            "scope": "Ten original loaded-core legacy components with actual optional Society absence; not Alpha or natural survival acceptance",
            "original_evidence": {key: {"filename": path.name, "sha256": digest(path), "size": path.stat().st_size}
                                  for key, path in originals.items()}}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--directory", type=Path, default=ROOT / "addon/build" / DIRECTORY)
    parser.add_argument("--launch-log", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    tree = source_identity(ROOT, args.source)
    result = verify(args.directory, args.source, args.launch_log, source_tree=tree)
    output = plain(args.output)
    require(not output.exists(), "Preserve previous verification evidence")
    packlib.write_json(output, result)
    print(json.dumps({"status": result["status"], "original_cases": result["original_cases"], "qualification": False}))


if __name__ == "__main__":
    main()
