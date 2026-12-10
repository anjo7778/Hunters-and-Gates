"""Freeze and independently verify native commissioning and paid-parking processes.

Receipt tests are checker controls, not generated-world or paid-service evidence.
The original world, compiled inputs, native owners and process reports are kept.
"""
from __future__ import annotations

import argparse
from datetime import datetime
from fractions import Fraction
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import subprocess
import uuid

import verify_native_parking_commission as commissioning
import native_parking_profiles as profiles
import packaged_parking_runtime as packaged
from packlib import dependency_identity

ROOT = Path(__file__).resolve().parents[1]
PROFILE = profiles.LOOSE
SOURCE_SETS = ("main", "cityProvider", "cityParkingTest")
COMPILED_OUTPUTS = {"main": "main", "cityProvider": "cityProvider-metadata", "cityParkingTest": "cityParkingTest"}
SHA = re.compile(r"[a-f0-9]{40}")
DIGEST = re.compile(r"[a-f0-9]{64}")
ENDPOINT = re.compile(r"native-parking/[a-f0-9]{64}")
OWNER_NAMES = {"data/huntersgates_city_provider.dat", "data/huntersgates_infrastructure.dat", "data/hunter_society.dat",
               "data/huntersgates_living_time.dat"}
REOPEN_LAUNCH = "city-parking-reopen-launch.json"
BUILT_PROVIDER = "wukong-port-compile/build/libs/wukong-native-staff-1.0.0-neoforge-staff-port.1.jar"
REQUIRED = {
    "fresh": {"original_parking_commissioned", "owner_permission_denied", "idempotent_public_bootstrap",
              "source_binding_and_manifest", "native_endpoint_damage_denied", "cold_observation_no_load",
              "paid_taxi_outbound", "paid_taxi_return", "original_parcel_escrow", "native_freight_midjourney_saved",
              "living_time_owner_enabled", "living_time_transport_clock_independent"},
    "reopen": {"distinct_process_reopened", "same_endpoint_manifest", "same_public_bootstrap",
               "same_native_funds_parcel_ticket_vehicle", "offscreen_native_freight_held",
               "original_freight_physically_arrived", "recipient_service_access_enforced",
               "original_parcel_claimed_once", "cold_observation_no_load", "living_time_cold_continuity"},
}
REQUIRED_COMPILED = {
    "addon/build/classes/java/main/com/huntersandgates/transport/service/TransportService.class",
    "addon/build/classes/java/main/com/huntersandgates/transport/service/NativeRoadNavigation.class",
    "addon/build/classes/java/main/com/huntersandgates/transport/vehicle/RoadTrafficServer.class",
    "addon/build/classes/java/main/com/huntersandgates/citylife/CityFreightService.class",
    "addon/build/classes/java/main/com/huntersandgates/city/infrastructure/InfrastructureServer.class",
    "addon/build/classes/java/main/com/huntersandgates/evolution/time/LivingTimeServer.class",
    "addon/build/classes/java/main/com/huntersandgates/evolution/time/LivingTimeSavedData.class",
    "addon/build/classes/java/cityProvider-metadata/com/huntersandgates/cityprovider/CityWorldProvider.class",
    "addon/build/classes/java/cityParkingTest/com/huntersandgates/test/city/NativeParkingTransportProof.class",
    "addon/build/classes/java/cityParkingTest/com/huntersandgates/test/city/NativeParkingCommissionCutProbe.class",
    "addon/build/classes/java/cityParkingTest/com/huntersandgates/test/city/mixin/NativeParkingCommissionCutMixin.class",
    "addon/build/resources/cityParkingTest/META-INF/neoforge.mods.toml",
    "addon/build/resources/cityParkingTest/huntersgates.city-parking-test.cuts.mixins.json",
    "addon/build/resources/cityParkingTest/data/huntersgates_city_parking_test/worldgen/world_preset/native_parking.json",
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def digest(path: Path) -> str:
    require(path.is_file() and not path.is_symlink(), f"Missing or linked native input/evidence: {path}")
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def read(path: Path, limit: int = 8 * 1024 * 1024) -> dict:
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= limit,
            f"Missing, linked or unbounded native evidence: {path}")
    value = json.loads(path.read_text(encoding="utf-8"))
    require(type(value) is dict, f"Native evidence is not an object: {path}")
    return value


def git(*args: str) -> str:
    return subprocess.check_output(["git", "-C", str(ROOT), *args], text=True).strip()


def exact_source(source: str) -> str:
    require(bool(SHA.fullmatch(source)) and git("rev-parse", "HEAD") == source,
            "Native paid acceptance requires the exact current full GITHUB_SHA")
    require(not git("status", "--porcelain", "--untracked-files=normal"),
            "Native paid acceptance requires clean committed source")
    return git("rev-parse", "HEAD^{tree}")


def runtime_pins() -> tuple[dict, dict]:
    pack = read(ROOT / "pack.lock.json")
    mods = {dependency_identity(m): m for m in pack["mods"] + pack.get("external_runtime", [])}
    for pin in read(ROOT / "addon/dependencies.lock.json")["mods"]:
        identity = dependency_identity(pin)
        prior = mods.get(identity)
        require(prior is None or all(prior.get(k) == pin.get(k) for k in
                ("filename", "url", "sha256", "size", "side", "fileID", "runtimeGroup", "sourceArtifact",
                 "compatibilityPatch", "modId", "modVersion", "modrinthProjectID", "modrinthVersionID")),
                "Pack and addon runtime identities disagree")
        mods[identity] = pin
    # Match the explicit baseline selected by Gradle: Society and transport,
    # replacement cities, no opt-in food or currency runtime.
    ordinary = {p["filename"]: p for key, p in mods.items()
                if key != ("curseforge", 269024) and p.get("runtimeGroup") not in {"food", "currency"}}
    provider = {p["filename"]: p for p in read(ROOT / "addon/modern-city-dependencies.lock.json")["mods"]}
    return ordinary, provider


def source_manifest(source: str, profile: str) -> dict:
    profiles.selected(profile)
    tree = exact_source(source)
    if profile == profiles.PACKAGED:
        return packaged.source_manifest(ROOT, source, tree, *runtime_pins())
    compiled = {}
    for kind in ("classes/java", "resources"):
        for name in SOURCE_SETS:
            directory = ROOT / "addon/build" / kind / COMPILED_OUTPUTS[name]
            files = sorted(p for p in directory.rglob("*") if p.is_file()) if directory.is_dir() else []
            require(bool(files), f"Missing actual compiled source-set output: {directory}")
            for path in files:
                compiled[path.relative_to(ROOT).as_posix()] = digest(path)
    require(REQUIRED_COMPILED <= compiled.keys(), "Paid fixture or original production classes were not compiled")
    ordinary, provider = runtime_pins()
    inventories = []
    for pins in (ordinary, provider):
        inventory = {}
        for name, pin in sorted(pins.items()):
            path = ROOT / "addon/.runtime-libs" / name
            require(digest(path) == pin["sha256"] and path.stat().st_size == pin["size"],
                    f"Changed original pinned native dependency: {name}")
            inventory[name] = pin["sha256"]
        inventories.append(inventory)
    inputs = [ROOT / p for p in ("addon/build.gradle", "addon/gradle.properties", "pack.lock.json",
              "addon/dependencies.lock.json", "addon/modern-city-dependencies.lock.json",
              "tools/verify_native_parking_transport.py", "tools/verify_native_parking_commission.py",
              "tools/run_native_parking_transport.py", "tools/native_parking_profiles.py")]
    for name in SOURCE_SETS:
        inputs.extend(p for p in (ROOT / "addon/src" / name).rglob("*") if p.is_file())
    return {"schema": 1, "source_commit": source, "source_tree": tree, "runtime_profile": profile,
            "source_sha256": {p.relative_to(ROOT).as_posix(): digest(p) for p in sorted(inputs)},
            "compiled_sha256": compiled, "runtime_sha256": inventories[0], "provider_sha256": inventories[1],
            "built_runtime_sha256": {BUILT_PROVIDER: digest(ROOT / BUILT_PROVIDER)}}


def proof_directory(directory: Path, runtime_profile: str = PROFILE) -> Path:
    profiles.selected(runtime_profile)
    root = (ROOT / "addon/build").resolve()
    resolved = directory.resolve()
    stem = profiles.DIRECTORIES[runtime_profile]
    suffix = r"(?:-[a-z0-9_-]{1,48})?" if runtime_profile == PROFILE else r"-[a-z0-9_-]{1,48}"
    require(resolved.parent == root and bool(re.fullmatch(re.escape(stem) + suffix, resolved.name)),
            "Use the selected isolated addon/build/" + stem + " directory")
    require(not any(p.is_symlink() for p in (directory, *directory.parents)), "Native proof cannot follow linked directories")
    return resolved


def world_file(directory: Path, name: str) -> Path:
    require(type(name) is str and name and "\\" not in name and not Path(name).is_absolute()
            and ".." not in Path(name).parts, "Invalid relative native owner path")
    root = directory / "world"
    path = root / name
    require(path.resolve().is_relative_to(root.resolve()) and not any(p.is_symlink() for p in (path, *path.parents)),
            "Native owner path escaped its original world")
    return path


def stopped_checkpoint(directory: Path, source: str, live_boundary: bool = False,
                       *, runtime_profile: str = PROFILE) -> tuple[dict, dict, dict]:
    """Read the original successful fresh stop, optionally requiring all six live files."""
    manifest = read(directory / "city-parking-source.json")
    fresh = read(directory / "city-parking-fresh.json")
    stopped = read(directory / "city-parking-fresh-stopped.json")
    profiles.selected(runtime_profile)
    require(manifest.get("source_commit") == source and identity(manifest.get("run_id"))
            and manifest.get("runtime_profile") == runtime_profile,
            "Ordinary reopen requires the exact original source/run manifest")
    commissioning.verify_files(directory, source, fresh=fresh)
    for value in (fresh, stopped):
        require(integer(value.get("schema"), 1, 1) and value.get("status") == "passed" and value.get("source") == source
                and value.get("phase") == "fresh" and value.get("run_id") == manifest["run_id"]
                and value.get("failure") is None and "error" not in value
                and identity(value.get("session")) and integer(value.get("process_id"), 1),
                "Reopen requires the same exact fresh process to pass and stop normally")
    require(stopped["session"] == fresh["session"] and stopped["process_id"] == fresh["process_id"]
            and stopped.get("report_sha256") == digest(directory / "city-parking-fresh.json"),
            "Original fresh report or process identity changed after the native stop")
    if runtime_profile == profiles.PACKAGED:
        packaged.verify_receipt_binding(directory, "fresh", fresh, stopped)
    actor = mapping(mapping(fresh.get("custody")).get("saved")).get("actor")
    infrastructure = mapping(fresh.get("infrastructure"))
    require(identity(actor) and actor == infrastructure.get("commissioner")
            and commissioning.checksum(infrastructure.get("fingerprint")), "Missing original paid actor/native manifest")
    owners = stopped.get("owners_sha256")
    require(hash_inventory(owners) and set(owners) == OWNER_NAMES | {"playerdata/" + actor + ".dat"}
            and commissioning.checksum(stopped.get("level_file_sha256")),
            "Ordinary reopen requires the exact original five owners and native level checkpoint")
    if live_boundary:
        for name, checksum in {**owners, "level.dat": stopped["level_file_sha256"]}.items():
            require(digest(world_file(directory, name)) == checksum,
                    "Original saved native owner changed before reopen: " + name)
    return manifest, fresh, stopped


def verify_reopen_launch(directory: Path, source: str, live_boundary: bool = False,
                         *, runtime_profile: str = PROFILE) -> dict:
    manifest, fresh, stopped = stopped_checkpoint(directory, source, live_boundary, runtime_profile=runtime_profile)
    launch = commissioning.read(directory / REOPEN_LAUNCH)
    keys = set(("schema status phase source run_id world_relative manifest actor predecessor_sha256 "
                "captured_utc host_process_id level_sha256 owners_sha256").split())
    require(set(launch) == keys and integer(launch.get("schema"), 1, 1) and launch.get("status") == "verified"
            and launch.get("phase") == "reopen" and launch.get("source") == source
            and launch.get("run_id") == manifest["run_id"] and launch.get("world_relative") == "world"
            and launch.get("manifest") == fresh["infrastructure"]["fingerprint"]
            and launch.get("actor") == fresh["custody"]["saved"]["actor"]
            and launch.get("predecessor_sha256") == digest(directory / "city-parking-fresh-stopped.json")
            and integer(launch.get("host_process_id"), 1)
            and launch.get("level_sha256") == stopped["level_file_sha256"]
            and launch.get("owners_sha256") == stopped["owners_sha256"],
            "Missing exact stopped-bound ordinary reopen launch observation")
    require(commissioning.timestamp_micros(launch.get("captured_utc")) >= commissioning.timestamp_micros(fresh.get("started_utc")),
            "Ordinary reopen launch observation predates the original paid process")
    return launch


def verify_reopen_startup(directory: Path, source: str, fresh_stop: dict, reopen: dict, host: dict,
                          *, runtime_profile: str = PROFILE) -> None:
    launch = verify_reopen_launch(directory, source, runtime_profile=runtime_profile)
    startup = reopen.get("startup")
    require(type(startup) is dict and set(startup) == {"launch_sha256", "input_level_sha256", "startup_level_sha256", "captured_utc"}
            and startup.get("launch_sha256") == commissioning.digest(directory / REOPEN_LAUNCH)
            and startup.get("input_level_sha256") == launch["level_sha256"] == fresh_stop["level_file_sha256"]
            and commissioning.checksum(startup.get("startup_level_sha256")),
            "Ordinary native reopen lost the exact original launch/startup hash chain")
    folder = directory / "original-native-startup"
    require(commissioning.digest(folder / "level.dat_old") == startup["input_level_sha256"]
            and commissioning.digest(folder / "level.dat") == startup["startup_level_sha256"],
            "Actual ordinary startup primary/backup level bytes changed")
    commissioning.verify_startup_level(folder / "level.dat_old", folder / "level.dat",
                                       launch["captured_utc"], startup["captured_utc"])
    rows = host.get("processes")
    require(type(rows) is list and len(rows) == 4 and rows[2].get("phase") == "fresh" and rows[3].get("phase") == "reopen"
            and rows[3].get("launch_receipt_sha256") == startup["launch_sha256"],
            "The fourth actual host process lacks its immutable stopped-bound launch receipt")
    require(commissioning.timestamp_micros(rows[2].get("finished_utc")) <= commissioning.timestamp_micros(launch["captured_utc"])
            <= commissioning.timestamp_micros(rows[3].get("started_utc"))
            <= commissioning.timestamp_micros(startup["captured_utc"])
            <= commissioning.timestamp_micros(rows[3].get("finished_utc")),
            "Ordinary native startup observation is outside its actual stopped/launch/process interval")


def prepare(directory: Path, source: str, phase: str, profile: str) -> None:
    directory = proof_directory(directory, profile)
    require(phase in ("prepared", "economics", "recovered", "reopen"), "Unknown native parking preparation phase")
    manifest = source_manifest(source, profile)
    if phase == "prepared":
        require(not any((directory / name).exists() for name in ("world", "city-parking-native.marker",
                "city-parking-source.json", "city-parking-fresh.json", "city-parking-reopen.json",
                REOPEN_LAUNCH, *commissioning.FILES.values(), *commissioning.LAUNCH_FILES.values())),
                "Preserve the previous paid world/evidence and select a new run label")
        directory.mkdir(parents=True, exist_ok=True)
        manifest["run_id"] = str(uuid.uuid4())
        (directory / "city-parking-native.marker").write_text(manifest["run_id"] + "\n", encoding="utf-8")
        (directory / "city-parking-source.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
        if profile == profiles.PACKAGED:
            packaged.retain_artifacts(directory, ROOT, manifest)
        for name, expected in read(ROOT / "pack.lock.json")["overrides"].items():
            relative = Path(name)
            require(name.startswith("overrides/") and ".." not in relative.parts and digest(ROOT / name) == expected,
                    f"Changed original pack override: {name}")
            target = directory / relative.relative_to("overrides")
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes((ROOT / name).read_bytes())
        (directory / "eula.txt").write_text("eula=true\n", encoding="utf-8")
        (directory / "server.properties").write_text(
            "server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nenable-query=false\nenable-rcon=false\n"
            "level-name=world\nlevel-seed=9\nlevel-type=" + profiles.PRESETS[profile] + "\n"
            "view-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n", encoding="utf-8")
    else:
        saved = read(directory / "city-parking-source.json")
        manifest["run_id"] = saved.get("run_id")
        require(saved == manifest, "Source, classes or native runtime changed between paid processes")
        if profile == profiles.PACKAGED:
            packaged.verify_retained_artifacts(directory, manifest)
        require(identity(saved.get("run_id")) and (directory/"city-parking-native.marker").read_text().strip() == saved["run_id"],
                "Original native commissioning world marker changed")
        if phase in ("economics", "recovered"):
            prior = "prepared" if phase == "economics" else "economics"
            commissioning.verify_files(directory, source, through=prior, live_boundary=True)
            commissioning.verify_launch(directory, source, phase, live_boundary=True)
            if profile == profiles.PACKAGED:
                packaged.verify_completed_prefix(directory, manifest, prior)
            require(not any((directory/name).exists() for name in (commissioning.FILES[phase], "city-parking-fresh-stopped.json",
                    "city-parking-reopen.json", "city-parking-reopen-stopped.json")),
                    "Cut recovery cannot replace later evidence or treat a normal stopped run as an interruption")
            return
        verify_reopen_launch(directory, source, live_boundary=True, runtime_profile=profile)
        if profile == profiles.PACKAGED:
            packaged.verify_completed_prefix(directory, manifest, "fresh")
        stopped = read(directory / "city-parking-fresh-stopped.json")
        for name, checksum in {**stopped["owners_sha256"], "level.dat": stopped["level_file_sha256"]}.items():
            target = directory / "original-native-owners" / name
            require(not any(p.is_symlink() for p in (target, *target.parents)), "Original owner evidence cannot follow links")
            if target.exists():
                require(digest(target) == checksum, "Previously retained original owner evidence changed: " + name)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(world_file(directory, name).read_bytes())
                require(digest(target) == checksum, "Original owner evidence copy differs: " + name)
        require(not any((directory / name).exists() for name in ("city-parking-reopen.json", "city-parking-reopen-stopped.json")),
                "Original reopen evidence cannot be overwritten by a rerun")


def integer(value, minimum: int = 0, maximum: int = 2**63 - 1) -> bool:
    return type(value) is int and minimum <= value <= maximum


def finite(value) -> bool:
    return type(value) in (int, float) and math.isfinite(value)


def point(value, dimensions: int = 3) -> bool:
    return type(value) is list and len(value) == dimensions and all(finite(v) and abs(v) <= 30_000_000 for v in value)


def identity(value) -> bool:
    try:
        parsed = uuid.UUID(value)
        return type(value) is str and str(parsed) == value and parsed.int != 0
    except (TypeError, ValueError, AttributeError):
        return False


def hash_inventory(value) -> bool:
    return (type(value) is dict and bool(value) and all(type(k) is str and k and ".." not in Path(k).parts
            and not Path(k).is_absolute() and "\\" not in k and type(v) is str and DIGEST.fullmatch(v)
            for k, v in value.items()))


def timestamp(value) -> bool:
    try:
        return type(value) is str and datetime.fromisoformat(value.replace("Z", "+00:00")).utcoffset() is not None
    except ValueError:
        return False


def binding_fingerprint(binding: dict) -> str:
    data = bytearray()
    def text(value):
        raw = value.encode("utf-8"); data.extend(struct.pack(">i", len(raw))); data.extend(raw)
    text("huntersgates:native_road_navigation:v1"); data.extend(struct.pack(">i", 1))
    text(binding["provider"]); text(binding["version"]); data.extend(struct.pack(">q", binding["seed"]))
    text(binding["dimension"]); text(binding["configuration"])
    return hashlib.sha256(data).hexdigest()


def mapping(value) -> dict:
    return value if type(value) is dict else {}


def living_sample(sample: dict) -> tuple[Fraction, int]:
    """Independently derive the original calendar/native-float projections."""
    require(type(sample) is dict and sample.get("healthy") is True and sample.get("enabled") is True
            and sample.get("paused") is False and sample.get("calendar_published") is True
            and sample.get("daylight_cycle") is True, "Living Time lacks its actual enabled, healthy original owner")
    require(integer(sample.get("game_time")) and integer(sample.get("day_time"))
            and sample.get("transport_seconds") == sample["game_time"] // 20
            and identity(sample.get("epoch")) and integer(sample.get("settings_revision"), 1)
            and integer(sample.get("ecology_day")), "Native elapsed/solar/epoch/ecology observations are invalid")
    position = mapping(sample.get("position"))
    phases = {"DAYLIGHT": (0, 72000, 0, 12000, 1042983595), "SUNSET": (72000, 6000, 12000, 1000, 1042983595),
              "NIGHT": (78000, 42000, 13000, 10000, 1047777085), "SUNRISE": (120000, 6000, 23000, 1000, 1042983595)}
    require(position.get("phase") in phases and integer(position.get("solar_day"), 0, ((2**63-1)-24000)//24000),
            "Missing bounded original solar position")
    for key in ("numerator", "denominator"):
        require(type(position.get(key)) is str and bool(re.fullmatch(r"0|[1-9][0-9]{0,77}", position[key])),
                "Native phase fraction is not a canonical bounded decimal")
    numerator, denominator = int(position["numerator"]), int(position["denominator"])
    require(0 <= numerator < denominator and numerator.bit_length() <= 256 and denominator.bit_length() <= 256
            and math.gcd(numerator, denominator) == 1, "Native phase fraction is not exact reduced original state")
    offset, duration, solar_offset, span, rate_bits = phases[position["phase"]]
    solar = position["solar_day"] * 24000 + solar_offset + numerator * span // denominator
    remainder = numerator * span % denominator
    projected_bits = min(0x3f7fffff, struct.unpack(">I", struct.pack(">f", float(remainder) / float(denominator)))[0])
    require(sample["day_time"] == solar and integer(sample.get("native_rate_bits"), 0, 0x7fffffff)
            and sample["native_rate_bits"] == rate_bits and integer(sample.get("native_fraction_bits"), 0, 0x7fffffff)
            and sample["native_fraction_bits"] == projected_bits,
            "Original exact phase does not match actual native day time/rate/fraction")
    coordinate = Fraction(position["solar_day"] * 126000 + offset) + Fraction(numerator, denominator) * duration
    civil_day = position["solar_day"] + int(solar % 24000 >= 18000)
    return coordinate, civil_day


def validate_living_time(fresh: dict, fresh_stop: dict, reopen: dict, reopen_stop: dict) -> list[str]:
    try:
        first = mapping(fresh.get("living_time")); second = mapping(reopen.get("living_time"))
        require(first.get("command_permission_level") == 4 and first.get("duration_command_result") == 1
                and first.get("enable_command_result") == 1
                and first.get("settings") == {"daylight_minutes": 60, "night_minutes": 35, "sunrise_minutes": 5, "sunset_minutes": 5},
                "Living Time lacks real level-four enable and exact selected duration commands")
        samples = [first.get(key) for key in ("start", "after_motion", "before_stop")]
        samples += [second.get(key) for key in ("cold_start", "after_reopen_ticks")]
        derived = [living_sample(sample) for sample in samples]
        denial = mapping(first.get("permission_denial"))
        require(denial.get("permission_level") == 2 and denial.get("command") == "hunterclock enable"
                and denial.get("rejected") is True and denial.get("before") == denial.get("after"),
                "Actual lower-permission command did not preserve the original Living Time owner")
        denial_coordinate, _ = living_sample(denial.get("before"))
        require(denial["before"]["epoch"] == samples[0]["epoch"]
                and denial["before"]["settings_revision"] == samples[0]["settings_revision"]
                and derived[0][0] - denial_coordinate == samples[0]["game_time"] - denial["before"]["game_time"] >= 0,
                "Permission denial observation belongs to another or changed clock owner")
        require(all(sample["epoch"] == samples[0]["epoch"] and sample["settings_revision"] == samples[0]["settings_revision"]
                    for sample in samples), "Original Living Time epoch/settings revision changed")
        require(samples[2] == samples[3] == fresh_stop.get("living_time")
                and samples[4] == reopen_stop.get("living_time"),
                "Real stop/cold-start native owner or fractional calendar state advanced offline or changed")
        for index in range(1, len(samples)):
            delta = samples[index]["game_time"] - samples[index-1]["game_time"]
            require(delta >= 0 and derived[index][0] - derived[index-1][0] == delta,
                    "Exact enabled calendar did not advance by the unchanged native elapsed ticks")
            require(samples[index]["ecology_day"] - samples[index-1]["ecology_day"] == derived[index][1] - derived[index-1][1],
                    "Original migrated ecology counter did not retain its civil-midnight domain")
        movement_ticks = first.get("movement_ticks")
        require(integer(movement_ticks, 1, 4000) and samples[1]["game_time"] - samples[0]["game_time"] == movement_ticks
                and 0 <= samples[1]["day_time"] - samples[0]["day_time"] < movement_ticks
                and samples[4]["game_time"] > samples[3]["game_time"],
                "Actual vehicle movement/native elapsed clock was rescaled with the slower solar display")
        return []
    except (ValueError, KeyError, TypeError, OverflowError) as failure:
        return [str(failure)]


def validate(manifest: dict, fresh: dict, fresh_stop: dict, reopen: dict, reopen_stop: dict,
             source: str, report_hashes: dict | None = None, *, runtime_profile: str = PROFILE) -> list[str]:
    errors = []
    if any(type(row) is not dict for row in (manifest, fresh, fresh_stop, reopen, reopen_stop)):
        return ["Every original native manifest/report/stop must be a JSON object"]
    def check(condition, reason):
        if not condition: errors.append(reason)
    try: profiles.selected(runtime_profile)
    except ValueError as failure: return [str(failure)]
    schema = 2 if runtime_profile == profiles.PACKAGED else 1
    check(type(source) is str and bool(SHA.fullmatch(source)) and integer(manifest.get("schema"), schema, schema) and manifest.get("source_commit") == source
          and bool(SHA.fullmatch(str(manifest.get("source_tree", "")))) and manifest.get("runtime_profile") == runtime_profile,
          "Wrong exact committed native parking source/profile")
    check(identity(manifest.get("run_id")), "Missing original disposable world identity")
    for field in ("source_sha256", "compiled_sha256", "runtime_sha256", "provider_sha256"):
        check(hash_inventory(manifest.get(field)), "Missing frozen original native inputs: " + field)
    if runtime_profile == profiles.PACKAGED:
        fixture = {name for name in REQUIRED_COMPILED if any(name.startswith(base + "/") for base in packaged.FIXTURE_ROOTS)}
        fixture.add("addon/build/classes/java/cityParkingTest/com/huntersandgates/test/city/NativeParkingPackagedRuntime.class")
        errors.extend(packaged.validate_manifest(manifest, fixture))
    else:
        check(hash_inventory(manifest.get("built_runtime_sha256")), "Missing frozen original native inputs: built_runtime_sha256")
        check(REQUIRED_COMPILED <= mapping(manifest.get("compiled_sha256")).keys(), "Missing actual paid fixture/production class outputs")
        check(set(mapping(manifest.get("built_runtime_sha256"))) == {BUILT_PROVIDER}, "Missing exact source-built native staff artifact")
    ordinary, provider = runtime_pins()
    check(manifest.get("runtime_sha256") == {k: v["sha256"] for k, v in ordinary.items()}, "Original full native runtime pins changed")
    check(manifest.get("provider_sha256") == {k: v["sha256"] for k, v in provider.items()}, "Original native provider pins changed")
    for phase, report, stop in (("fresh", fresh, fresh_stop), ("reopen", reopen, reopen_stop)):
        for kind, row in (("report", report), ("stop", stop)):
            check(integer(row.get("schema"), 1, 1) and row.get("status") == "passed" and row.get("failure") is None
                  and "error" not in row and row.get("phase") == phase and row.get("source") == source
                  and row.get("run_id") == manifest.get("run_id"), phase + " " + kind + " is not original passing evidence")
            check(row.get("runtime_profile", PROFILE) == runtime_profile,
                  phase + " " + kind + " belongs to a different native runtime profile")
            if runtime_profile == profiles.PACKAGED:
                check(all(commissioning.checksum(row.get(name)) for name in ("runtime_attestation_sha256", "generator_attestation_sha256")),
                      phase + " " + kind + " lacks actual packaged process/generator binding")
            check(integer(row.get("process_id"), 1) and identity(row.get("session")), phase + " lacks real process/session identity")
        check(report.get("process_id") == stop.get("process_id") and report.get("session") == stop.get("session"),
              phase + " stop belongs to another native process")
        check(timestamp(report.get("started_utc")), phase + " lacks its actual native process start timestamp")
        checks = report.get("checks")
        check(type(checks) is list and all(type(v) is str for v in checks) and len(checks) == len(REQUIRED[phase])
              and set(checks) == REQUIRED[phase], phase + " lacks the complete physical/custody checks")
        check(bool(DIGEST.fullmatch(str(stop.get("level_file_sha256", "")))) and hash_inventory(stop.get("owners_sha256")),
              phase + " did not save/stop with actual native world owners")
        check(bool(DIGEST.fullmatch(str(stop.get("report_sha256", "")))), phase + " stop lacks original report hash")
        if report_hashes is not None:
            check(stop.get("report_sha256") == report_hashes.get(phase), phase + " report changed after native ServerStopped")
    check(fresh.get("process_id") != reopen.get("process_id") and fresh.get("session") != reopen.get("session"),
          "Paid reopen must use a distinct actual process and session")
    startup = mapping(reopen.get("startup"))
    check(set(startup) == {"launch_sha256", "input_level_sha256", "startup_level_sha256", "captured_utc"}
          and all(commissioning.checksum(startup.get(key)) for key in ("launch_sha256", "input_level_sha256", "startup_level_sha256"))
          and startup.get("input_level_sha256") == fresh_stop.get("level_file_sha256")
          and timestamp(startup.get("captured_utc")), "Paid reopen lacks its actual stopped-bound native startup observation")
    binding = mapping(fresh.get("binding"))
    valid_binding = (type(binding) is dict and binding == reopen.get("binding") and binding.get("provider") == "huntersgates:cityworld"
                     and binding.get("dimension") == "minecraft:overworld" and binding.get("seed") == 9
                     and type(binding.get("version")) is str and 0 < len(binding["version"]) <= 80
                     and bool(DIGEST.fullmatch(str(binding.get("configuration", "")))))
    check(valid_binding, "Missing unchanged admitted CityWorld Overworld binding")
    chunks = fresh.get("chunks")
    valid_chunks = (type(chunks) is list and 1 <= len(chunks) <= 49 and chunks == reopen.get("chunks")
                    and all(point(v, 2) and all(type(n) is int for n in v) for v in chunks))
    check(valid_chunks and len({tuple(v) for v in chunks}) == len(chunks) if valid_chunks else False,
          "Original generated chunk identity/bound changed")
    infrastructure = mapping(fresh.get("infrastructure"))
    endpoints = infrastructure.get("endpoints", []) if type(infrastructure) is dict else []
    check(type(infrastructure) is dict and infrastructure == reopen.get("infrastructure")
          and infrastructure.get("source") == "native_parking_endpoint_v1" and infrastructure.get("schema") == 3
          and bool(DIGEST.fullmatch(str(infrastructure.get("fingerprint", "")))) and identity(infrastructure.get("commissioner")),
          "Original admitted endpoint manifest/commissioner changed")
    good_endpoints = type(endpoints) is list and len(endpoints) == 2 and all(type(e) is dict for e in endpoints)
    check(good_endpoints, "Exactly two original generated ParkingLot endpoints are required")
    endpoint_ids = []
    countries = set()
    if good_endpoints:
        for endpoint in endpoints:
            endpoint_ids.append(str(endpoint.get("id", "")))
            if integer(endpoint.get("country")): countries.add(endpoint["country"])
            check(bool(ENDPOINT.fullmatch(str(endpoint.get("id", "")))) and endpoint.get("native_type") == "ParkingLot"
                  and bool(re.fullmatch(r"huntersgates:cityworld/minecraft:overworld/9/lot/-?[0-9]+/-?[0-9]+", str(endpoint.get("lot_id", ""))))
                  and integer(endpoint.get("country")) and integer(endpoint.get("city")) and point(endpoint.get("chunk"), 2)
                  and valid_chunks and endpoint.get("chunk") in chunks and point(endpoint.get("service")) and point(endpoint.get("berth"))
                  and bool(DIGEST.fullmatch(str(endpoint.get("evidence", "")))), "Endpoint is not an original loaded native ParkingLot")
        check(len(set(endpoint_ids)) == 2 and endpoints[0].get("lot_id") != endpoints[1].get("lot_id"), "Endpoint identities were duplicated")
        check(infrastructure.get("initial_capital") == 1_000_000 * len(countries), "Original public bootstrap capital was recreated or changed")
    journeys = fresh.get("journeys")
    good_journeys = type(journeys) is list and len(journeys) == 2 and all(type(j) is dict for j in journeys)
    check(good_journeys and journeys == reopen.get("journeys"), "Original completed paid taxi receipts changed after restart")
    fares = 0
    if good_journeys:
        check(journeys[0].get("ticket") != journeys[1].get("ticket"), "Return trip reused an original taxi ticket")
        outward = [journeys[0].get("origin"), journeys[0].get("destination")]
        check(all(type(value) is str for value in outward) and sorted(outward) == sorted(endpoint_ids)
              and journeys[1].get("origin") == outward[1] and journeys[1].get("destination") == outward[0],
              "Two real taxi legs must travel out and back between the original endpoints")
        balance = 1000
        for index, journey in enumerate(journeys):
            distance = journey.get("route_distance"); fare = journey.get("fare")
            check(all(identity(journey.get(k)) for k in ("ticket", "vehicle", "entity")) and integer(distance, 16, 128)
                  and bool(re.fullmatch(r"native-[a-f0-9]{64}", str(journey.get("path_fingerprint", ""))))
                  and type(journey.get("route")) is str and bool(journey["route"]), "Paid taxi lacks original ticket/path/body identity")
            valid_fare = integer(fare, 1, 1000)
            check(valid_fare and journey.get("balance_before") == balance
                  and journey.get("balance_after") == balance - fare, "Actual native taxi wallet does not conserve the original fare")
            if valid_fare: balance -= fare; fares += fare
            check(integer(journey.get("ticks"), 1, 4000) and finite(journey.get("travelled")) and journey["travelled"] > 0
                  and integer(distance, 16, 128) and journey["travelled"] >= distance - 12
                  and finite(journey.get("maximum_step")) and 0 <= journey["maximum_step"] < 2
                  and journey.get("arrival_status") == "ARRIVED" and journey.get("rider_continuous") is True
                  and point(journey.get("start_position")) and point(journey.get("end_position")),
                  "Taxi receipt lacks bounded continuous native travel with its original rider and real arrival")
    custody = mapping(fresh.get("custody")); reopened_custody = mapping(reopen.get("custody"))
    saved = mapping(custody.get("saved")); final = mapping(reopened_custody.get("final"))
    check(type(saved) is dict and bool(saved) and saved == reopened_custody.get("saved") and custody.get("final") is None,
          "Original freight custody/ticket/body snapshot changed across restart")
    actor = saved.get("actor")
    check(all(identity(saved.get(k)) for k in ("actor", "parcel", "freight_ticket", "vehicle", "entity"))
          and actor == infrastructure.get("commissioner") and integer(saved.get("generation"), 1)
          and saved.get("manifest") == infrastructure.get("fingerprint")
          and bool(DIGEST.fullmatch(str(saved.get("manifest", "")))), "Missing exact original player/parcel/ticket/vehicle custody")
    freight_fare = saved.get("freight_fare")
    check(integer(freight_fare, 1, 1000) and saved.get("initial_wallet") == 1000
          and saved.get("charged_fares") == fares + freight_fare and saved.get("balance") == 1000 - fares - freight_fare
          and saved.get("escrow") == freight_fare, "Original freight escrow/native wallet is not exactly funded once")
    distance = saved.get("route_distance"); progress = saved.get("progress")
    check(integer(distance, 16, 128) and finite(progress) and 0 < progress < distance and integer(saved.get("elapsed"))
          and saved.get("trip_status") == "TRAVELLING" and saved.get("parcel_status") == "IN_TRANSIT"
          and point(saved.get("position")), "Fresh world did not stop with an actual materialized midjourney parcel")
    references = saved.get("route_references")
    valid_references = type(references) is list and 5 <= len(references) <= 512 and all(type(v) is str and len(v) <= 160 for v in references)
    check(valid_references and len(set(references)) == len(references), "Missing exact bounded original native route references")
    check(bool(re.fullmatch(r"native-[a-f0-9]{64}", str(saved.get("route_fingerprint", "")))), "Freight lacks its original measured path identity")
    if valid_binding and valid_references:
        check("native-road/v1/" + binding_fingerprint(binding) + "/3" in references
              and "native-surface/v1/" + str(saved.get("route_fingerprint", "")).removeprefix("native-") in references,
              "Freight references do not bind the admitted provider and original physical surface")
    expected_stack = {"item": "minecraft:diamond", "count": 13, "name": "Native parking parcel " + str(manifest.get("run_id"))}
    check(saved.get("parcel_stack") == expected_stack and type(saved.get("parcel_item")) is str
          and 0 < len(saved["parcel_item"]) <= 16_384, "Original cargo is not the exact thirteen named native diamonds")
    owners = mapping(fresh_stop.get("owners_sha256")); loaded = mapping(reopen.get("loaded_owner_sha256"))
    required_owners = OWNER_NAMES | ({"playerdata/" + actor + ".dat"} if identity(actor) else set())
    check(hash_inventory(owners) and set(owners) == required_owners and loaded == owners,
          "Reopened process did not load every exact original native owner/player file before recovery writes")
    for name in ("data/huntersgates_city_provider.dat", "data/huntersgates_infrastructure.dat"):
        check(owners.get(name) == mapping(reopen_stop.get("owners_sha256")).get(name), "Immutable native binding/endpoint bytes changed: " + name)
    check(hash_inventory(reopen_stop.get("owners_sha256")) and set(reopen_stop["owners_sha256"]) == required_owners,
          "Final native stop did not preserve the same original owner inventory")
    hold = mapping(reopen.get("offscreen_hold"))
    check(type(hold) is dict and hold.get("ticks") == 40 and hold.get("players") == 0
          and hold.get("entity") == saved.get("entity") and hold.get("vehicle") == saved.get("vehicle"),
          "Missing forty actual observer-free native hold ticks with the same body")
    for key, original in (("progress", progress), ("elapsed", saved.get("elapsed")),
                          ("escrow", saved.get("escrow")), ("balance", saved.get("balance"))):
        check(hold.get("before_" + key) == hold.get("after_" + key) == original,
              "Offscreen freight changed original " + key)
    before_position, after_position = hold.get("before_position"), hold.get("after_position")
    check(point(before_position) and point(after_position) and point(saved.get("position"))
          and all(abs(a-b) <= 1e-7 for a, b in zip(before_position, saved["position"]))
          and all(abs(a-b) <= 1e-7 for a, b in zip(before_position, after_position))
          and finite(hold.get("final_speed")) and abs(hold["final_speed"]) < .02, "Offscreen native vehicle moved or failed to settle")
    check(type(final) is dict and final.get("balance") == saved.get("balance") and final.get("escrow") == 0
          and final.get("parcel_status") == "CLAIMED" and final.get("parcel_item") == ""
          and final.get("claimed_stack") == saved.get("parcel_item") and final.get("claimed_stack_summary") == expected_stack
          and final.get("duplicate_claim_denied") is True and final.get("trip_retired") is True
          and final.get("trip_status") == "ARRIVED" and final.get("entity") == saved.get("entity")
          and final.get("vehicle") == saved.get("vehicle"), "Final claim duplicated/lost original cargo, escrow, funds, trip or native body")
    check(finite(final.get("travelled")) and final["travelled"] > 0 and integer(distance, 16, 128)
          and final["travelled"] + (progress if finite(progress) else 0) >= distance - 12
          and finite(final.get("maximum_step")) and 0 <= final["maximum_step"] < 2,
          "Original freight did not finish through actual continuous native motion")
    errors.extend(validate_living_time(fresh, fresh_stop, reopen, reopen_stop))
    return errors


def verify_files(directory: Path, source: str, require_host_passed: bool = True,
                 *, runtime_profile: str = PROFILE) -> dict:
    manifest = read(directory / "city-parking-source.json")
    reports = [read(directory / f"city-parking-{name}.json") for name in ("fresh", "fresh-stopped", "reopen", "reopen-stopped")]
    errors = validate(manifest, *reports, source,
                      {phase: digest(directory / f"city-parking-{phase}.json") for phase in ("fresh", "reopen")}, runtime_profile=runtime_profile)
    try:
        current = source_manifest(source, runtime_profile); current["run_id"] = manifest.get("run_id")
        require(current == manifest, "Source/classes/runtime changed during the native paid proof")
        commissioning.verify_files(directory, source, fresh=reports[0], reopen=reports[2])
        host = commissioning.verify_host(directory, source, reports[0], reports[2], require_passed=require_host_passed,
                                         runtime_profile=runtime_profile)
        verify_reopen_startup(directory, source, reports[1], reports[2], host, runtime_profile=runtime_profile)
        if runtime_profile == profiles.PACKAGED:
            packaged.verify_retained_artifacts(directory, manifest)
            native = [read(directory / commissioning.FILES[phase]) for phase in ("prepared", "economics")] + [reports[0], reports[2]]
            packaged.verify_attestations(directory, manifest, native, host)
            for phase, related in (("prepared", [read(directory / commissioning.FILES["start"])]),
                                   ("fresh", [read(directory / commissioning.FILES["recovered"]), reports[1]]),
                                   ("reopen", [reports[3]])):
                packaged.verify_receipt_binding(directory, phase, *related)
        for phase, stop, folder in (("fresh", reports[1], "original-native-owners"), ("reopen", reports[3], "world")):
            for name, checksum in {**stop["owners_sha256"], "level.dat": stop["level_file_sha256"]}.items():
                require(digest(directory / folder / name) == checksum, phase + " original native file differs: " + name)
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as failure:
        errors.append(str(failure))
    return {"schema": 1, "status": "blocked" if errors else "passed", "source": source,
            "run_id": manifest.get("run_id"), "runtime_profile": runtime_profile, "errors": errors,
            "scope": "original native commissioning across two abrupt cuts, committed paid taxi/freight and strict stopped-world reopen"}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--runtime-profile", choices=tuple(profiles.TASKS), default=PROFILE)
    parser.add_argument("--prepare", choices=("prepared", "economics", "recovered", "reopen"))
    args = parser.parse_args()
    if args.prepare:
        prepare(args.directory, args.expected_source, args.prepare, args.runtime_profile)
        print(f"Prepared exact native paid parking {args.prepare} process for {args.expected_source}")
    else:
        result = verify_files(args.directory, args.expected_source, runtime_profile=args.runtime_profile)
        print(json.dumps(result, indent=2))
        if result["status"] != "passed": raise SystemExit(1)


if __name__ == "__main__":
    main()
