"""Preserve and independently verify one rendered native boarding diagnostic.

This is deliberately separate from verify_modern_journeys. It cannot grant
flight, arrival, generation-order, owned-aircraft or save/reopen acceptance.
The native before/after counters are recomputed from complete original logs;
the bounded in-game event history is checked only as their exact suffix.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import gzip
import hashlib
import json
import os
from pathlib import Path
import re
import shlex
import shutil
import subprocess
import sys
from uuid import UUID

from verify_city_smoke import (
    _capture, _invalid_constant, _read_file, _unique_object,
    digest, finite_vector, integer, mapping, require,
)

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_EVIDENCE = ROOT / "addon/build/native-boarding-component-diagnostic"
WORLD = ROOT / "addon/build/modern-test-world"
BRANCH = "refs/heads/diagnostic/phase7-boarding-handshake-20261204"
MARKER = "HG_NATIVE_BOARDING_COMPONENT "
MAX_LOG_BYTES = 128 * 1024 * 1024
EXPECTED_MODS = {
    "automobility": "0.5.0.b", "curios": "9.5.1+1.21.1",
    "epicfight": "21.17.3.1", "epicparcool": "21.0.0", "geckolib": "4.9.5",
    "huntersgates": "0.6.0-alpha.1", "huntersgates_client_test": "0.6.0-alpha.1",
    "lostcities": "1.21-8.4.8", "minecraft": "1.21.1", "mtr": "4.1.0-beta.2",
    "neoforge": "21.1.259", "parcool": "3.4.3.3", "playeranimator": "2.0.4+1.21.1",
    "simpleplanes": "5.3.9", "sls": "1.2.0", "hunter_society": "0.17.0.14",
    "slrdungeons": "0.34.1-beta", "slrforge": "1.0.0", "sololeveling": "1.3.3",
    "wom": "2.0.178",
}
SOURCE_PATHS = (
    ".github/workflows/phase7-native-boarding-component-diagnostic.yml",
    "tests/test_native_boarding_component.py",
    "tools/verify_native_boarding_component.py", "tools/verify_city_smoke.py",
    "tools/verify_client_smoke.py", "tools/fetch_addon_dependencies.py", "tools/packlib.py",
    "pack.lock.json", "addon/dependencies.lock.json", "addon/build.gradle",
    "addon/gradle.properties", "addon/settings.gradle",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/CityFixtureWatchdog.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/NativeAirTimetableObservation.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/NativeFlightObservation.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/NativeClientBoardingProbe.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/NativeBoardingAirFixture.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/NativeBoardingComponentDiagnostic.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/BoardingComponentMixinPlugin.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/NativeBoardingGuardObservationMixin.java",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/NativeBoardingMovementObservationMixin.java",
    "addon/src/clientTest/resources/META-INF/neoforge.mods.toml",
    "addon/src/clientTest/resources/huntersgates.client_test.boarding_component.mixins.json",
    "addon/src/testSupport/java/com/huntersandgates/test/NativeBoardingInput.java",
    "addon/src/test/java/com/huntersandgates/test/NativeBoardingInputTest.java",
    "addon/src/main/java/com/huntersandgates/transport/service/PrivateAirService.java",
    "addon/src/main/java/com/huntersandgates/transport/service/MtrTicketGuard.java",
    "addon/src/main/java/com/huntersandgates/transport/service/TransportService.java",
    "addon/src/main/java/com/huntersandgates/transport/service/TransportState.java",
    "addon/src/main/java/com/huntersandgates/transport/service/RailInfrastructureServer.java",
    "addon/src/main/java/com/huntersandgates/transport/service/MtrNativeAdapter.java",
)
INIT_SCRIPT = """import groovy.json.JsonOutput
// The only added game property selects the separate diagnostic entry point.
gradle.projectsEvaluated {
    gradle.rootProject.extensions.getByName('neoForge').runs.getByName('modernClientSmoke')
        .systemProperty('huntersgates.nativeBoardingComponent', 'true')
}
allprojects {
    tasks.withType(JavaExec).configureEach {
        if (name == 'runModernClientSmoke') {
            doFirst {
                def record = [executable: javaLauncher.get().executablePath.asFile.toString(),
                    workingDirectory: gameDirectory.get().asFile.toString(), allJvmArgs: allJvmArgs,
                    mainClass: mainClass.orNull, mainModule: mainModule.orNull,
                    classpath: (classpath.files + classpathProvider.files).collect { it.toString() },
                    args: args, argumentProviders: argumentProviders.collect { it.asArguments().toList() }]
                def output = new File(project.projectDir, 'build/native-boarding-component-diagnostic/native-java-launch.json')
                output.parentFile.mkdirs()
                output.text = JsonOutput.prettyPrint(JsonOutput.toJson(record)) + '\\n'
            }
        }
    }
}
"""


def now():
    return datetime.now(timezone.utc).isoformat()


def load(path, maximum=8_000_000):
    return json.loads(_read_file(Path(path), 2, maximum), object_pairs_hook=_unique_object,
                      parse_constant=_invalid_constant)


def write(path, value):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def file_record(path, relative=None):
    path = Path(path)
    h = hashlib.sha256()
    size = 0
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
            size += len(chunk)
    return {"path": str(relative if relative is not None else path), "bytes": size, "sha256": h.hexdigest()}


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()


def identifier(value, label):
    require(type(value) is str and re.fullmatch(r"[0-9a-f]{40}", value), label + " must be an immutable Git identity.")
    return value


def native_id(value, label):
    require(type(value) is str and re.fullmatch(r"-?[0-9]{1,20}", value), label + " must be a native ID string.")
    require(-(2 ** 63) <= int(value) < 2 ** 63 and int(value) != 0, label + " must be a nonzero signed native ID.")
    return value


def uuid(value, label):
    require(type(value) is str, label + " must be a UUID string.")
    parsed = UUID(value)
    require(str(parsed) == value and parsed.int != 0, label + " must be canonical and nonzero.")
    return value


def prepare(destination, expected_source):
    require(git("rev-parse", "HEAD") == identifier(expected_source, "Expected source"), "Checkout differs from the requested source.")
    require(not git("status", "--porcelain", "--untracked-files=no"), "Tracked source changed before preparation.")
    require(os.environ.get("GITHUB_REF") == BRANCH, "This push-only diagnostic is restricted to its isolated branch.")
    destination.mkdir(parents=True, exist_ok=True)
    files = []
    for name in SOURCE_PATHS:
        raw = subprocess.check_output(["git", "show", expected_source + ":" + name], cwd=ROOT)
        require(raw == (ROOT / name).read_bytes(), "Compiled input differs from the exact committed source: " + name)
        target = destination / "source" / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(raw)
        files.append(file_record(target, name))
    write(destination / "source.json", {
        "schema": 1, "diagnostic_only": True, "full_acceptance": False,
        "source_commit": expected_source, "source_tree": git("rev-parse", "HEAD^{tree}"),
        "ref": BRANCH, "run_id": os.environ.get("GITHUB_RUN_ID"),
        "run_attempt": os.environ.get("GITHUB_RUN_ATTEMPT"), "job_key": os.environ.get("GITHUB_JOB"),
        "repository": os.environ.get("GITHUB_REPOSITORY"), "workflow": os.environ.get("GITHUB_WORKFLOW"),
        "numeric_job_id_binding": "Bound independently from the completed Actions jobs/artifact API; not exposed by the runner environment", "files": files,
        "scope": "One rendered native boarding component; no full Phase 7 acceptance.",
    })
    init = destination / "diagnostic-init.gradle"
    init.write_text(INIT_SCRIPT, encoding="utf-8")
    common = ["./gradlew", "--no-daemon", "--max-workers=2", "-Dorg.gradle.jvmargs=-Xmx1536m",
              "-Dorg.gradle.parallel=false", "-PmodernClientHeapMiB=8192", "-PfullPackRuntime=true",
              "-PcityRuntime=true", "-PtransportRuntime=true", "-PmodernSeed=24"]
    commands = {
        "dependencies": {"working_directory": str(ROOT), "argv": [sys.executable, "tools/fetch_addon_dependencies.py", "--full-pack"]},
        "compile": {"working_directory": str(ROOT / "addon"), "argv": common + ["verifyPinnedDependencies", "compileClientTestJava"]},
        "native": {"working_directory": str(ROOT / "addon"), "argv": ["timeout", "--signal=TERM", "--kill-after=30s", "18m", "xvfb-run", "-a", "-s", "-screen 0 1280x720x24", *common, "-I", str(init), "runModernClientSmoke"]},
    }
    write(destination / "commands.json", {"source_commit": expected_source, "commands": commands,
          "fixture_total_limit_millis": 900000, "process_limit_seconds": 1080, "job_limit_minutes": 30,
          "client_heap_mib": 8192, "profile": "full-pack-cities-transport-society-client",
          "scope": "Original approved modern CI resource profile; isolated component time bounds only."})


def run_phase(destination, phase):
    command = load(destination / "commands.json")["commands"][phase]
    record = {"phase": phase, "started_utc": now(), "argv": command["argv"], "working_directory": command["working_directory"]}
    code = 1
    try:
        with (destination / (phase + "-stdout.log")).open("wb") as log:
            process = subprocess.Popen(command["argv"], cwd=command["working_directory"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
            while chunk := process.stdout.read1(65536):
                log.write(chunk)
                log.flush()
                sys.stdout.buffer.write(chunk)
                sys.stdout.buffer.flush()
            code = process.wait()
        record["returncode"] = code
    except OSError as error:
        record.update(returncode=None, launch_error=str(error))
    finally:
        record["finished_utc"] = now()
        write(destination / (phase + "-exit.json"), record)
    return code if code >= 0 else 128 - code


def compress_original(source, target):
    h = hashlib.sha256()
    size = 0
    with source.open("rb") as stream, target.open("wb") as output:
        with gzip.GzipFile(filename="", fileobj=output, mode="wb", compresslevel=6, mtime=0) as compressed:
            for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                h.update(chunk)
                size += len(chunk)
                compressed.write(chunk)
    check = hashlib.sha256()
    restored = 0
    with gzip.open(target, "rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            check.update(chunk)
            restored += len(chunk)
    require(check.hexdigest() == h.hexdigest() and restored == size, "Lossless log compression failed.")
    return {"source": str(source), "archive": target.name, "original_bytes": size,
            "original_sha256": h.hexdigest(), "compressed": file_record(target, target.name)}


def collect(destination):
    destination.mkdir(parents=True, exist_ok=True)
    logs, copies, errors = [], [], []
    for phase in ("dependencies", "compile", "native"):
        path = destination / (phase + "-stdout.log")
        if path.is_file():
            logs.append(compress_original(path, destination / (path.name + ".gz")))
            path.unlink()  # Only our own log, after byte-for-byte decompression verification.
        else:
            errors.append("Missing original " + phase + " stdout")
    latest = WORLD / "logs/latest.log"
    if latest.is_file():
        logs.append(compress_original(latest, destination / "native-latest.log.gz"))
    else:
        errors.append("Missing original native latest.log")
    sources = [(p, Path("original") / p.name) for p in (WORLD / "modern-evidence").glob("*") if p.is_file()]
    sources += [(p, Path("launch") / p.name) for p in (ROOT / "addon/build/moddev").glob("modernClientSmoke*") if p.is_file()]
    if (WORLD / "options.txt").is_file():
        sources.append((WORLD / "options.txt", Path("launch/options.txt")))
    for source, relative in sorted(sources):
        target = destination / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target)
        copies.append({"source": str(source), **file_record(target, relative.as_posix())})
    try:
        from fetch_addon_dependencies import dependencies
        runtime = []
        for mod in dependencies(ROOT, load(ROOT / "pack.lock.json")):
            path = ROOT / "addon/.runtime-libs" / mod["filename"]
            item = {"filename": mod["filename"], "expected_bytes": mod["size"], "expected_sha256": mod["sha256"]}
            if path.is_file():
                item["actual"] = file_record(path, mod["filename"])
            else:
                errors.append("Missing pinned dependency " + mod["filename"])
            runtime.append(item)
        write(destination / "runtime-files.json", runtime)
    except (OSError, ValueError, RuntimeError) as error:
        errors.append("Dependency inventory: " + str(error))
    write(destination / "originals.json", {"schema": 1, "logs": logs, "copies": copies, "collection_errors": errors})
    return errors


def read_log(destination, name):
    with gzip.open(destination / name, "rb") as stream:
        raw = stream.read(MAX_LOG_BYTES + 1)
    require(len(raw) <= MAX_LOG_BYTES, "Original log exceeds the explicit verification bound.")
    return raw


def native_events(text):
    result = []
    for line in text.splitlines():
        if MARKER in line:
            result.append(json.loads(line.split(MARKER, 1)[1], object_pairs_hook=_unique_object, parse_constant=_invalid_constant))
    require(result and len(result) <= 100000, "Complete original native event stream is absent or unbounded.")
    for number, event in enumerate(result, 1):
        require(type(event) is dict and type(event.get("sequence")) is int and event["sequence"] == number,
                "Original native event sequence is duplicated, truncated or noncontiguous.")
        require(event.get("kind") not in {"observer_error", "not_reproduced"}, "Native mechanism was not reproduced or its observer failed.")
        datetime.fromisoformat(event["recorded_at"].replace("Z", "+00:00"))
    return result


def parse_mods(text):
    lines = text.splitlines()
    headers = [i for i, line in enumerate(lines) if line.strip() == "Mod List:"]
    require(len(headers) == 1, "Exactly one original loaded-mod list is required.")
    mods = {}
    for line in lines[headers[0] + 1:]:
        if not line.strip() or line.strip() == "Name Version (Mod Id)":
            continue
        match = re.fullmatch(r"\s+.+?\s+(\S+)\s+\(([a-z][a-z0-9_]*)\)\s*", line)
        if not match:
            break
        require(match[2] not in mods, "Duplicate actual native mod entry.")
        mods[match[2]] = match[1]
    return mods


def one(events, kind):
    selected = [e for e in events if e.get("kind") == kind]
    require(len(selected) == 1, "Exactly one original " + kind + " event is required.")
    return selected[0]


def payload(event):
    return {k: v for k, v in event.items() if k not in {"kind", "sequence", "recorded_at"}}


def validate_placement_preflight(setup):
    """Require bounded native chunk-index coverage before endpoint mutation."""
    preflight = mapping(setup.get("placement_preflight"), "Original placement preflight")
    require(type(preflight.get("schema")) is int and preflight["schema"] == 1,
            "Placement preflight schema changed.")
    require(type(preflight.get("candidate_limit")) is int and preflight["candidate_limit"] == 3,
            "Placement search must retain its exact three-pair bound.")
    selected = integer(preflight.get("candidate_index"), 0, 2, "Selected original placement candidate")

    def exact_vector(value, expected, label):
        require(type(value) is list and len(value) == len(expected)
                and all(type(x) is int for x in value) and value == expected,
                label + " differs from the fixed production-template placement.")

    exact_vector(preflight.get("candidate_origin_base"), [1231000, 72, 1231000], "Candidate base")
    exact_vector(preflight.get("candidate_stride"), [4096, 0, 4096], "Candidate stride")
    exact_vector(preflight.get("destination_offset"), [1472, 0, 320], "Destination offset")
    require(type(preflight.get("copy_min_y")) is int and preflight["copy_min_y"] == 64,
            "Original endpoint copy volume changed.")
    chosen = mapping(preflight.get("chosen_coordinates"), "Chosen original placement coordinates")
    coordinates = {}
    for role, dx, dz in (("origin", 0, 0), ("destination", 1472, 320)):
        coordinates[role] = [1231000 + selected * 4096 + dx, 72, 1231000 + selected * 4096 + dz]
        exact_vector(chosen.get(role), coordinates[role], "Chosen " + role)
    endpoints = preflight.get("checked_endpoints")
    require(type(endpoints) is list and len(endpoints) == 2
            and [mapping(x, "Checked endpoint").get("role") for x in endpoints] == ["origin", "destination"],
            "Both distinct original endpoint volumes must be checked before construction.")
    for endpoint in endpoints:
        role = endpoint["role"]
        x, _, z = coordinates[role]
        require(endpoint.get("facility_id") == setup.get(role), "Preflight changed an original endpoint identity.")
        exact_vector(endpoint.get("footprint"), [x, z, x + 191, z + 95], "Checked " + role + " footprint")
        for field, expected in (("min_y", 64), ("max_y", 119), ("checked_chunks", 91),
                                ("volume_positions", 1032192), ("conflicting_original_block_entities", 0)):
            require(type(endpoint.get(field)) is int and endpoint[field] == expected,
                    "Incomplete or conflicting original endpoint coverage: " + field)
    require(type(preflight.get("checked_chunks")) is int and preflight["checked_chunks"] == 182,
            "Placement preflight omitted an original endpoint chunk.")
    owned = integer(preflight.get("owned_forced_chunks"), 1, 182, "Selected placement's owned forced chunks")
    require(type(setup.get("endpoint_chunks")) is int and setup["endpoint_chunks"] == owned,
            "Constructed endpoint chunks differ from the retained placement ownership.")
    rejected = preflight.get("rejected_candidates")
    require(type(rejected) is list and len(rejected) == selected,
            "Placement search skipped or omitted a rejected fixed candidate.")
    requested = 182
    for index, value in enumerate(rejected):
        rejection = mapping(value, "Original placement rejection")
        require(type(rejection.get("candidate_index")) is int and rejection["candidate_index"] == index,
                "Placement rejection order changed.")
        role = rejection.get("role")
        require(role in {"origin", "destination"}, "Rejected placement has no original endpoint role.")
        dx, dz = (0, 0) if role == "origin" else (1472, 320)
        x, z = 1231000 + index * 4096 + dx, 1231000 + index * 4096 + dz
        at = rejection.get("position")
        require(type(at) is list and len(at) == 3 and all(type(n) is int for n in at)
                and x <= at[0] <= x + 191 and 64 <= at[1] <= 119 and z <= at[2] <= z + 95,
                "Rejected block entity is outside the original copy volume.")
        kind = rejection.get("block_entity_type")
        require(type(kind) is str and 0 < len(kind) <= 256 and all(c.isprintable() for c in kind),
                "Original block-entity conflict type is absent or unbounded.")
        phase = rejection.get("phase")
        require(phase in {"load", "full_pair_rescan"}, "Original conflict observation phase is absent.")
        if phase == "full_pair_rescan":
            checked = integer(rejection.get("checked_chunks"), 182, 182, "Fully loaded rejected pair")
        else:
            checked = integer(rejection.get("checked_chunks"), 1 if role == "origin" else 92,
                              91 if role == "origin" else 182, "Rejected candidate's inspected chunks")
        requested += checked
        acquired = integer(rejection.get("acquired_forced_chunks"), 0, checked, "Rejected candidate's acquired chunks")
        require(type(rejection.get("released_forced_chunks")) is int
                and rejection["released_forced_chunks"] == acquired
                and type(rejection.get("remaining_owned_forced_chunks")) is int
                and rejection["remaining_owned_forced_chunks"] == 0,
                "Rejected placement retained or changed its owned chunk tickets.")
    require(type(preflight.get("total_full_chunks_requested")) is int
            and preflight["total_full_chunks_requested"] == requested and requested <= 546,
            "Explicit endpoint chunk requests exceed or differ from the fixed placement search.")
    integer(preflight.get("elapsed_millis"), 0, 240000, "Placement time within the original setup-step bound")
    return {"placement_candidate": selected, "preflight_endpoint_chunks": 182,
            "rejected_placement_candidates": len(rejected)}


def validate_result(result, events, evidence, expected_source):
    require(result.get("schema") == 1 and result.get("status") == "passed" and result.get("source_commit") == expected_source,
            "Original result is not a passing record from the exact source.")
    require(result.get("fixture") == "native_boarding_component" and result.get("fixture_total_limit_millis") == 900000,
            "Diagnostic fixture or its15-minute bound changed.")
    require(not result.get("error") and not result.get("watchdog"), "Original result retains an error/watchdog failure.")
    diagnostic = mapping(result.get("native_boarding_component"), "Native boarding component")
    require(diagnostic.get("schema") == 1 and diagnostic.get("diagnostic_only") is True
            and diagnostic.get("outcome") == "mechanism_reproduced_and_boarding_confirmed", "Component outcome is not authenticated.")
    require(diagnostic.get("event_limit") == 192 and diagnostic.get("events") == events[-192:]
            and diagnostic.get("event_total") == len(events) and diagnostic.get("identity_history_truncated") is False,
            "Bounded report history or identity provenance differs from the original stream.")
    for field, kind in (("setup", "setup"), ("before", "before_control"), ("after", "after_control"), ("cleanup", "cleanup")):
        require(diagnostic.get(field) == payload(one(events, kind)), "Summary differs from its original " + kind + " event.")
    setup, before, after, cleanup = (mapping(diagnostic[k], k) for k in ("setup", "before", "after", "cleanup"))
    require(setup.get("link") == "mtr/native_rendered_boarding_component", "Unexpected native component link.")
    require(setup.get("origin") != setup.get("destination") and setup.get("dimension") == "minecraft:overworld",
            "Component endpoints/dimension changed.")
    placement_facts = validate_placement_preflight(setup)
    for key in ("infrastructure_fingerprint", "native_plan_fingerprint"):
        digest(setup.get(key), "Component " + key)
    integer(setup.get("endpoint_chunks"), 1, 512, "Constructed endpoint chunks")
    integer(setup.get("physical_changes"), 1, 2_000_000, "Actual endpoint block changes")
    for key in ("closed", "successful", "native_removal_completed", "original_blocks_restored",
                "restored_rail_owner", "restored_infrastructure_owner", "restored_service_owner"):
        require(cleanup.get(key) is True, "Component cleanup did not restore " + key)
    require(type(cleanup.get("remaining_owned_forced_chunks")) is int and cleanup["remaining_owned_forced_chunks"] == 0,
            "Component retained its owned forced chunks.")
    transaction = mapping(mapping(result.get("ticket_transactions"), "Actual ticket transactions").get("private_charter"), "Actual charter transaction")
    player = uuid(transaction.get("player"), "Paid player")
    tickets = transaction.get("new_player_tickets")
    require(type(tickets) is list and len(tickets) == 1, "Exactly one actually purchased charter ticket is required.")
    ticket = uuid(tickets[0], "Paid charter ticket")
    gold_before = integer(transaction.get("gold_before"), 500, 2 ** 63 - 1, "Original wallet")
    gold_after = integer(transaction.get("gold_after"), 0, 2 ** 63 - 1, "Paid wallet")
    require(gold_before - gold_after == 500 and transaction.get("client_gold") == gold_after and transaction.get("mode") == "CHARTER"
            and transaction.get("other_actor_ticket_count") == 0 and transaction.get("other_actor_tickets") == [], "Charter payment or current-player ownership changed.")
    require({transaction.get("origin"), transaction.get("destination")} == {setup["origin"], setup["destination"]},
            "Paid endpoints differ from the original two-airport component.")
    origin, destination = transaction["origin"], transaction["destination"]
    binding = one(events, "paid_binding")
    vehicle = native_id(binding.get("vehicle"), "Pinned paid aircraft")
    require(all(binding.get(k) == v for k, v in {"player": player, "ticket": ticket, "paid": 500, "wallet_after": gold_after,
            "origin": origin, "destination": destination}.items()), "Original paid binding differs from the actual transaction.")
    mount_sequence = integer(before.get("actual_mount_sequence"), 1, len(events), "Actual original mount sequence")
    hold_sequence = integer(before.get("hold_start_sequence"), mount_sequence, len(events), "Original zero-input hold boundary")
    mount = events[mount_sequence - 1]
    before_event, after_event = one(events, "before_control"), one(events, "after_control")
    require(mount.get("kind") == "original_mount" and mount.get("previous_vehicle") == "0" and mount.get("vehicle") == vehicle
            and binding["sequence"] < mount_sequence <= hold_sequence < before_event["sequence"] < after_event["sequence"], "Original mount/control ordering changed.")
    car = integer(mount.get("car"), 0, 255, "Actual selected native car")
    finite_vector(mount.get("local"), 3, "Original mount-local coordinates")
    moves = [e for e in events if e.get("kind") == "original_move"
             and mount_sequence < e["sequence"] < after_event["sequence"]]
    for event in moves:
        require(event.get("vehicle") == event.get("vehicle_after") == vehicle and event.get("car") == event.get("car_after") == car,
                "Native movement switched the paid aircraft or selected car.")
        finite_vector(event.get("local_before"), 3, "Native movement-local before")
        finite_vector(event.get("local_after"), 3, "Native movement-local after")
        integer(event.get("elapsed_millis"), 0, 900000, "Original movement elapsed time")
        integer(event.get("scheduled_before"), 0, 2 ** 63 - 1, "Original native timer before")
        integer(event.get("scheduled_after"), 0, 2 ** 63 - 1, "Original native timer after")
        finite_vector([event.get("requested_strafe"), event.get("requested_forward")], 2, "Original movement input")
    prior = [e for e in events if mount_sequence < e["sequence"] < before_event["sequence"]]
    zeros = [e for e in moves if hold_sequence < e["sequence"] < before_event["sequence"] and e["elapsed_millis"] > 0
             and abs(e["requested_strafe"]) <= .5 and abs(e["requested_forward"]) <= .5
             and e["scheduled_before"] == e["scheduled_after"] == 0]
    require(len(zeros) >= 2 and before.get("real_zero_input_move_calls") == len(zeros), "Original zero-input native calls are missing or miscounted.")
    require(all(e["requested_strafe"] == 0 and e["requested_forward"] == 0 for e in zeros), "Before-control calls contain nonzero movement input.")
    require(before.get("original_authoritative_boarding") is False and before.get("native_timer") == 0
            and before.get("original_boarding_packets") == 0, "Before control did not preserve the genuine unarmed state.")
    require(not any(e.get("kind") == "original_packet_sent" and e.get("dismount") is False for e in prior), "Native code had already sent a boarding update before the control.")
    server = mapping(before.get("server"), "Original before server state")
    require(server.get("ticket_present") is True and server.get("native_riding") is False
            and server.get("materialized") is False and server.get("ticket_status") == "WAITING", "Original authoritative predicate was already true or lost its paid ticket.")
    integer(server.get("world_tick"), 0, 2 ** 63 - 1, "Original server world tick")
    integer(server.get("native_millis"), 1, 2 ** 63 - 1, "Original native clock")
    later = [e for e in events if before_event["sequence"] < e["sequence"] < after_event["sequence"]]
    arms = [e for e in later if e.get("kind") == "original_move" and e["scheduled_before"] == 0 and e["scheduled_after"] > 0
            and (abs(e["requested_strafe"]) > .5 or abs(e["requested_forward"]) > .5)]
    packets = [e for e in later if e.get("kind") == "original_packet_sent" and e.get("dismount") is False]
    guards = [e for e in later if e.get("kind") == "original_guard_return" and e.get("allowed") is True and e.get("materialized") is True and e.get("submitted_player") == player]
    for key, values in (("original_native_input_arms", arms), ("original_boarding_packets", packets), ("original_allowed_materialized_guard_returns", guards)):
        require(len(values) >= 1 and after.get(key) == len(values), "Original native after-events are missing or miscounted: " + key)
    for key, values in (("native_arm_event", arms), ("native_packet_event", packets), ("native_guard_event", guards)):
        require(after.get(key) in values, "Retained native witness is not an original event: " + key)
    for event in packets:
        require(event.get("vehicle") == vehicle and event.get("car") == car, "Original packet changed the selected body/car.")
    for event in guards:
        require(event.get("vehicle") == vehicle and event.get("player") == player and event.get("ticket_present") is True,
                "Original allowed guard is not the paid current player and aircraft.")
        uuid(event.get("ticket_vehicle"), "Native materialized ticket vehicle")
        expected_record = str(UUID(bytes=hashlib.md5(("mtr:" + setup["dimension"] + ":" + vehicle).encode()).digest(), version=3))
        require(event["ticket_vehicle"] == expected_record, "Original guard materialized a different native body record.")
    require(min(e["sequence"] for e in arms) < min(e["sequence"] for e in packets)
            and min(e["sequence"] for e in arms) < min(e["sequence"] for e in guards), "Original native input scheduling did not precede packet/admission witnesses.")
    # Server guard completion can race the client post-send logger. Do not
    # invent a cross-thread packet-log-before-guard-log ordering requirement.
    require(all(after.get(k) == v for k, v in {"ticket": ticket, "vehicle": vehicle, "paid": 500, "wallet_after": gold_after}.items())
            and after.get("native_riding") is True and after.get("materialized") is True, "After control lacks exact paid authoritative boarding.")
    journey = mapping(mapping(result.get("journeys"), "Component receipts").get("native_boarding_component"), "Original boarded receipt")
    require(journey.get("diagnostic_only") is True and all(journey.get(k) == v for k, v in {
        "ticket": ticket, "native_vehicle": vehicle, "paid": 500, "gold_before": gold_before, "gold_after": gold_after,
        "origin": origin, "destination": destination}.items()), "Original boarded receipt changed the paid identity.")
    for key in ("native_route", "origin_platform", "destination_platform"):
        native_id(journey.get(key), "Boarded " + key)
    require(journey["origin_platform"] != journey["destination_platform"] and journey.get("native_model") == "a320", "Original airport itinerary/model changed.")
    door = mapping(journey.get("door"), "Selected original native door")
    require(door.get("native_platform_validation") is True and door.get("native_model") == journey["native_model"] and door.get("car") == car,
            "Original boarding door lacks native platform/car/model binding.")
    finite_vector(door.get("native_door_box"), 6, "Original native door bounds")
    finite_vector(door.get("world_target"), 3, "Original native doorway target")
    checks = result.get("checks")
    require(type(checks) is list and all(type(x) is str for x in checks), "Original completed checkpoints are absent.")
    for check in ("verify one paid private_charter ticket", "walk through the actual native open doors for private_charter leg 1",
                  "verify authenticated native boarding for private_charter leg 1", "verify and retain the exact native boarding component",
                  "diagnostic integrated server and component cleanup completed", "verify component cleanup receipt"):
        require(checks.count(check) == 1, "Original boarding checkpoint missing or duplicated: " + check)
    captures = mapping(result.get("screenshots"), "Original component frames")
    image_facts = []
    for name, view in (("private_charter_ticket", "CityTerminalScreen"), ("private_charter_leg1_boarded", "native gameplay")):
        capture = _capture(evidence, captures.get(name), name)
        require(capture.get("view") == view and capture["width"] >= 960 and capture["height"] >= 540
                and checks.count(name + " screenshot captured") == 1, "Required original component capture is missing or substituted: " + name)
        image_facts.append({"name": name, "sha256": capture["sha256"], "width": capture["width"], "height": capture["height"]})
    require(not result.get("reload") and "private_charter_journey" not in result["journeys"], "A boarding-only diagnostic must not claim complete flight or reload acceptance.")
    return {**placement_facts, "native_event_count": len(events), "before_zero_input_calls": len(zeros), "after_native_input_arms": len(arms),
            "after_original_boarding_packets": len(packets), "after_allowed_materialized_guards": len(guards),
            "player": player, "ticket": ticket, "vehicle": vehicle, "paid": 500, "captures": image_facts,
            "full_phase7_acceptance": False, "flight_arrival_owned_aircraft_reopen_acceptance": False,
            "scope": "Reproduced genuine original zero-input client mount, then ordinary native input/packet/guard and authoritative paid boarding only."}


def verify(destination, expected_source):
    identifier(expected_source, "Expected source")
    source = load(destination / "source.json")
    require(source.get("source_commit") == expected_source and source.get("ref") == BRANCH and source.get("diagnostic_only") is True
            and source.get("full_acceptance") is False, "Source/diagnostic identity changed.")
    identifier(source.get("source_tree"), "Source tree")
    require({x.get("path") for x in source["files"]} == set(SOURCE_PATHS) and len(source["files"]) == len(SOURCE_PATHS), "Source-input inventory is incomplete or duplicated.")
    for item in source["files"]:
        require(file_record(destination / "source" / item["path"], item["path"]) == item, "Frozen source bytes differ: " + item["path"])
    originals = load(destination / "originals.json")
    require(originals.get("collection_errors") == [], "Original evidence collection failed: " + repr(originals.get("collection_errors")))
    for item in originals["copies"]:
        actual = file_record(destination / item["path"], item["path"])
        require(all(actual[k] == item[k] for k in ("path", "bytes", "sha256")), "Original retained copy changed: " + item["path"])
    logs = {}
    for item in originals["logs"]:
        require(file_record(destination / item["archive"], item["archive"]) == item["compressed"], "Original compressed log changed.")
        raw = read_log(destination, item["archive"])
        require(len(raw) == item["original_bytes"] and hashlib.sha256(raw).hexdigest() == item["original_sha256"], "Original log is not losslessly retained.")
        logs[item["archive"]] = raw.decode("utf-8", errors="strict")
    for phase in ("dependencies", "compile", "native"):
        require(load(destination / (phase + "-exit.json")).get("returncode") == 0, "Original " + phase + " process did not exit successfully.")
    commands = load(destination / "commands.json")
    require(commands.get("source_commit") == expected_source and commands.get("fixture_total_limit_millis") == 900000
            and commands.get("process_limit_seconds") == 1080 and commands.get("job_limit_minutes") == 30 and commands.get("client_heap_mib") == 8192,
            "Diagnostic bounds or original resource profile changed.")
    for phase in ("compile", "native"):
        argv = commands["commands"][phase]["argv"]
        require(all(flag in argv for flag in ("-PfullPackRuntime=true", "-PcityRuntime=true", "-PtransportRuntime=true", "-PmodernClientHeapMiB=8192")), "Actual runtime command lost the complete approved profile.")
        require(load(destination / (phase + "-exit.json"))["argv"] == argv, "Executed command differs from prepared arguments.")
    require("compileClientTestJava" in commands["commands"]["compile"]["argv"] and "verifyPinnedDependencies" in commands["commands"]["compile"]["argv"], "Original client compilation/dependency gate was omitted.")
    common = ["./gradlew", "--no-daemon", "--max-workers=2", "-Dorg.gradle.jvmargs=-Xmx1536m",
              "-Dorg.gradle.parallel=false", "-PmodernClientHeapMiB=8192", "-PfullPackRuntime=true",
              "-PcityRuntime=true", "-PtransportRuntime=true", "-PmodernSeed=24"]
    require(commands["commands"]["compile"]["argv"] == common + ["verifyPinnedDependencies", "compileClientTestJava"],
            "Actual compile arguments differ from the exact approved profile.")
    native_argv = commands["commands"]["native"]["argv"]
    require(native_argv[:8] == ["timeout", "--signal=TERM", "--kill-after=30s", "18m", "xvfb-run", "-a", "-s", "-screen 0 1280x720x24"]
            and native_argv[8:-3] == common and native_argv[-3] == "-I" and native_argv[-1] == "runModernClientSmoke"
            and native_argv[-2].endswith("/native-boarding-component-diagnostic/diagnostic-init.gradle"),
            "Actual native command added or changed diagnostic/resource arguments.")
    require((destination / "diagnostic-init.gradle").read_text() == INIT_SCRIPT, "Diagnostic launch init script changed.")
    locked = load(destination / "source/pack.lock.json")
    extra = load(destination / "source/addon/dependencies.lock.json")
    expected_files = {m["filename"]: (m["size"], m["sha256"]) for m in locked["mods"] + locked.get("external_runtime", []) + extra["mods"]}
    actual_files = load(destination / "runtime-files.json")
    require(type(actual_files) is list and len(actual_files) == len(expected_files)
            and {x.get("filename") for x in actual_files} == set(expected_files), "Pinned dependency inventory is incomplete or duplicated.")
    for item in actual_files:
        require((item.get("expected_bytes"), item.get("expected_sha256")) == expected_files[item["filename"]]
                and item.get("actual", {}).get("bytes") == item["expected_bytes"]
                and item.get("actual", {}).get("sha256") == item["expected_sha256"], "Actual pinned dependency mismatch: " + item["filename"])
    stdout, latest = logs["native-stdout.log.gz"], logs["native-latest.log.gz"]
    events = native_events(stdout)
    require(events == native_events(latest), "Complete original stdout/latest native witnesses differ.")
    mods = parse_mods(stdout)
    require(mods == EXPECTED_MODS, "Actual loaded native client profile differs from the original20-mod profile.")
    launch = load(destination / "native-java-launch.json")
    require(launch.get("mainClass") == "net.neoforged.devlaunch.Main" and str(launch.get("workingDirectory", "")).endswith("/modern-test-world"), "Original modern client launcher changed.")
    vm_file = destination / "launch/modernClientSmokeRunVmArgs.txt"
    program_file = destination / "launch/modernClientSmokeRunProgramArgs.txt"
    vm, program = shlex.split(vm_file.read_text()), shlex.split(program_file.read_text())
    require("-Dhuntersgates.nativeBoardingComponent=true" in vm and "-Dhuntersgates.modernSmoke=true" in vm
            and [x for x in vm if x.startswith("-Xmx")] == ["-Xmx8192m"], "Native component property or approved heap is absent from the actual VM argfile.")
    require(any(str(x).endswith("/modernClientSmokeRunVmArgs.txt") for x in launch.get("allJvmArgs", []))
            and any(str(x).endswith("/modernClientSmokeRunProgramArgs.txt") for x in launch.get("args", [])), "Actual launcher does not reference the retained official argfiles.")
    for flag, value in (("--username", "HG_Modern_Test"), ("--width", "1280"), ("--height", "720")):
        require(flag in program and program[program.index(flag) + 1] == value, "Original native client argument changed: " + flag)
    facts = validate_result(load(destination / "original/result.json"), events, destination / "original", expected_source)
    facts.update(source_commit=expected_source, source_tree=source["source_tree"], actual_mod_versions=mods,
                 independent_original_log_equality=True, original_exit_codes={phase: 0 for phase in ("dependencies", "compile", "native")})
    return facts


def seal(destination):
    paths = sorted(p for p in destination.rglob("*") if p.is_file() and p != destination / "checksums.json")
    write(destination / "checksums.json", {"schema": 1, "files": [file_record(p, p.relative_to(destination).as_posix()) for p in paths],
          "file_count": len(paths), "diagnostic_only": True, "full_acceptance": False})


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("prepare", "run", "collect", "verify"))
    parser.add_argument("--evidence", type=Path, default=DEFAULT_EVIDENCE)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    parser.add_argument("--phase", choices=("dependencies", "compile", "native"))
    args = parser.parse_args()
    destination = args.evidence.resolve()
    if args.action == "prepare":
        prepare(destination, args.expected_source)
    elif args.action == "run":
        require(args.phase is not None, "A named diagnostic phase is required.")
        return run_phase(destination, args.phase)
    elif args.action == "collect":
        errors = collect(destination)
        seal(destination)
        return 1 if errors else 0
    else:
        review = {"schema": 1, "diagnostic_only": True, "full_acceptance": False, "recorded_at": now(), "status": "failed"}
        code = 1
        try:
            review.update(verify(destination, args.expected_source), status="passed")
            code = 0
        except (OSError, ValueError, RuntimeError, KeyError, TypeError, IndexError) as error:
            review["error"] = str(error)
        finally:
            write(destination / "verification.json", review)
            seal(destination)
        print(json.dumps(review, indent=2))
        return code
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
