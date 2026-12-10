"""Strict evidence for finite v5 utilities across three ordinary dedicated JVMs.

Normal saved-stop recovery qualifies only the declared authored component. It
cannot certify generated-city activation, crash atomicity or a rendered client.
"""
from __future__ import annotations
import argparse
import gzip
import hashlib
import io
import json
import math
from pathlib import Path, PurePosixPath, PureWindowsPath
import re
import struct
import uuid
from verify_development_restart import ROOT, SHA, bounded, digest, exact_uuid, hashes, integer, require

PROFILE = "pack-no-cities-no-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
STAGES = ("burning", "exhausted", "reopen")
OBSERVER_PROPERTIES = ["-Dhuntersgates.developmentRestart=false", "-Dhuntersgates.workshopRestart=false",
                       "-Dhuntersgates.repairRestart=false", "-Dhuntersgates.municipalRestart=true"]


class _NbtReader:
    """Read bounded original bytes, preserving NBT types for exact equality."""

    def __init__(self, data: bytes):
        self.data = data; self.offset = 0; self.nodes = 0

    def take(self, size: int) -> bytes:
        require(0 <= size <= len(self.data) - self.offset, "Truncated or unbounded native NBT")
        result = self.data[self.offset:self.offset + size]; self.offset += size
        return result

    def number(self, code: str):
        return struct.unpack(">" + code, self.take(struct.calcsize(">" + code)))[0]

    def string(self) -> str:
        # Java DataInput uses modified UTF-8. Keep surrogate code units intact;
        # all owner keys and UUIDs below are ASCII and byte arrays stay raw.
        return self.take(self.number("H")).replace(b"\xc0\x80", b"\0").decode("utf-8", "surrogatepass")

    def payload(self, kind: int, depth: int = 0):
        self.nodes += 1
        require(depth <= 64 and self.nodes <= 1_000_000, "Native NBT nesting or node bound exceeded")
        if kind in (1, 2, 3, 4, 5, 6):
            return self.number({1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[kind])
        if kind == 7: return self.take(self.number("i"))
        if kind == 8: return self.string()
        if kind == 9:
            element = self.number("B"); size = self.number("i")
            require(0 <= size <= 1_000_000 and (1 <= element <= 12 or size == 0 and element == 0), "Invalid native NBT list")
            return element, [self.payload(element, depth + 1) for _ in range(size)]
        if kind == 10:
            result = {}
            while (child := self.number("B")) != 0:
                key = self.string(); require(key not in result, "Duplicate native NBT compound key")
                result[key] = (child, self.payload(child, depth + 1))
            return result
        if kind in (11, 12):
            size = self.number("i"); require(0 <= size <= 1_000_000, "Unbounded native NBT array")
            return [self.number("i" if kind == 11 else "q") for _ in range(size)]
        raise ValueError("Unknown native NBT type")


def read_nbt(path: Path) -> tuple:
    raw = bounded(path, 16 * 1024 * 1024)
    try:
        with gzip.GzipFile(fileobj=io.BytesIO(raw)) as zipped:
            data = zipped.read(128 * 1024 * 1024 + 1)
        require(len(data) <= 128 * 1024 * 1024, "Unbounded decompressed native NBT")
        reader = _NbtReader(data); kind = reader.number("B"); reader.string()
        require(kind == 10, "Native owner must have a compound root")
        result = kind, reader.payload(kind)
        require(reader.offset == len(data), "Trailing native NBT bytes")
        return result
    except (OSError, EOFError, UnicodeError, struct.error) as error:
        raise ValueError("Unreadable original native NBT: " + str(path)) from error


def tag(node: object, kind: int, label: str):
    require(type(node) is tuple and len(node) == 2 and node[0] == kind, "Wrong native NBT type: " + label)
    return node[1]


def _uuid(node: object, label: str) -> str:
    values = tag(node, 11, label)
    require(len(values) == 4 and all(type(n) is int and -(2**31) <= n < 2**31 for n in values), "Malformed native UUID: " + label)
    return str(uuid.UUID(int=sum((n & 0xffffffff) << (96 - 32 * i) for i, n in enumerate(values))))


def _json_scalars(text: str) -> tuple[dict, dict]:
    """Locate original scalar spans; replacing them preserves every other byte."""
    def invalid_constant(value): raise ValueError("Non-finite native owner JSON: " + value)
    decoder = json.JSONDecoder(parse_constant=invalid_constant); spans = {}; visits = 0

    def skip(index):
        while index < len(text) and text[index] in " \r\n\t": index += 1
        return index

    def visit(index, path, depth):
        nonlocal visits
        visits += 1; require(depth <= 64 and visits <= 1_000_000, "Native JSON structure is unbounded")
        index = skip(index); require(index < len(text), "Truncated native JSON")
        if text[index] == "{":
            index = skip(index + 1); keys = set()
            if index < len(text) and text[index] == "}": return index + 1
            while True:
                key, end = decoder.raw_decode(text, index)
                require(type(key) is str and key not in keys, "Duplicate or invalid native JSON key"); keys.add(key)
                index = skip(end); require(index < len(text) and text[index] == ":", "Invalid native JSON object")
                index = skip(visit(index + 1, (*path, key), depth + 1))
                require(index < len(text), "Truncated native JSON object")
                if text[index] == "}": return index + 1
                require(text[index] == ",", "Invalid native JSON separator"); index = skip(index + 1)
        if text[index] == "[":
            index = skip(index + 1); item = 0
            if index < len(text) and text[index] == "]": return index + 1
            while True:
                index = skip(visit(index, (*path, item), depth + 1)); item += 1
                require(index < len(text), "Truncated native JSON array")
                if text[index] == "]": return index + 1
                require(text[index] == ",", "Invalid native JSON separator"); index = skip(index + 1)
        value, end = decoder.raw_decode(text, index)
        require(type(value) not in (dict, list), "Invalid native JSON scalar")
        spans[path] = index, end, value
        return end

    require(skip(visit(0, (), 0)) == len(text), "Trailing native JSON bytes")
    value = decoder.decode(text); require(type(value) is dict, "Native citylife owner must be a JSON object")
    return value, spans


def project_departure(request: tuple) -> tuple[tuple, dict]:
    """Reproduce only the original tagged operator's native leaving write."""
    envelope = tag(request, 10, "request"); snapshot = tag(envelope.get("snapshot"), 10, "request snapshot")
    saved = tag(snapshot.get("saved_time"), 4, "saved time"); worker = _uuid(snapshot.get("worker"), "saved worker")
    bodies = tag(envelope.get("native_bodies"), 9, "native bodies")
    require(bodies[0] == 10 and len(bodies[1]) == 1, "Exactly the original operator body must bound departure")
    body = bodies[1][0]
    require(_uuid(body.get("logical_id"), "logical body UUID") == _uuid(body.get("native_id"), "native body UUID") == worker,
            "Native departure cannot project another identity")
    for key, value in (("operator", 1), ("civilian_tag", 1), ("alive", 1), ("removed", 0)):
        require(tag(body.get(key), 1, key) == value, "Original native body is not eligible for departure: " + key)
    require(tag(body.get("observed_tick"), 4, "body tick") == saved, "Departure observation is from another native tick")
    position = {}
    for axis in ("x", "y", "z"):
        block = tag(body.get("block_" + axis), 3, "native block " + axis)
        exact = tag(body.get(axis), 6, "native coordinate " + axis)
        low, high = (-64, 4095) if axis == "y" else (-2_000_000, 2_000_000)
        require(type(block) is int and low <= block <= high and type(exact) is float and math.isfinite(exact)
                and math.floor(exact) == block, "Native block position does not match the exact observed body")
        position[axis] = block
    health = tag(body.get("health"), 5, "native health")
    require(type(health) is float and math.isfinite(health) and health > 0, "Missing finite alive native health")
    final_health = max(0, min(20, math.ceil(health)))
    services = tag(snapshot.get("services"), 10, "original services")
    original = tag(services.get("citylife"), 7, "original citylife bytes")
    require(type(original) is bytes and 0 < len(original) <= 8 * 1024 * 1024, "Unbounded original citylife bytes")
    text = original.decode("utf-8"); city, spans = _json_scalars(text)
    people = city.get("civilians")
    require(type(people) is list and 1 <= len(people) <= 65536, "Missing original civilian owners")
    require(all(type(person) is dict for person in people), "Original civilian records must remain objects")
    identities = [exact_uuid(person.get("id")) for person in people]
    require(len(set(identities)) == len(identities), "Original civilian identities must remain unique")
    indices = [i for i, identity in enumerate(identities) if identity == worker]
    require(len(indices) == 1, "Original native departure owner must exist exactly once")
    index = indices[0]; person = people[index]; old_position = person.get("position")
    require(type(old_position) is dict and set(old_position) == {"x", "y", "z"}
            and all(type(value) is int and (-64 <= value <= 4095 if axis == "y" else -2_000_000 <= value <= 2_000_000)
                    for axis, value in old_position.items())
            and type(person.get("health")) is int and 0 <= person["health"] <= 20,
            "Departure must retain the original typed position and health fields")
    updates = {("civilians", index, "position", axis): value for axis, value in position.items()}
    updates[("civilians", index, "health")] = final_health
    replacements = []
    for path, value in updates.items():
        require(path in spans and type(spans[path][2]) is int, "Departure may replace only existing integer scalars")
        begin, end, before = spans[path]
        if before != value: replacements.append((begin, end, str(value)))
    for begin, end, value in sorted(replacements, reverse=True): text = text[:begin] + value + text[end:]
    projected = dict(services); projected["citylife"] = (7, text.encode("utf-8"))
    return (10, projected), {"worker": worker, "observed_tick": saved, "before_position": old_position,
                             "native_position": position, "before_health": person["health"], "native_health": health,
                             "saved_health": final_health, "changed_scalar_count": len(replacements)}


def verify_departure_owners(case: Path, owner_root: Path, row: dict) -> dict:
    def original_file(relative: str) -> Path:
        path = owner_root / relative
        require(relative in row["owner_sha256"] and path.resolve().is_relative_to(owner_root.resolve()),
                "Native departure requires a hashed original owner within this archive")
        return path

    stage = row["stage"]; request_path = case / (stage + "-request.nbt")
    require(row.get("stop_request_artifact") == request_path.name and digest(request_path) == row.get("stop_request_sha256"),
            "Immutable original stop-request bytes changed")
    request = read_nbt(request_path); envelope = tag(request, 10, "request")
    require(tag(envelope.get("schema"), 3, "request schema") == 1
            and tag(envelope.get("run"), 8, "request run") == row["run"]
            and tag(envelope.get("stage"), 8, "request stage") == stage
            and tag(envelope.get("status"), 8, "request status") == "incomplete_stop_request"
            and tag(envelope.get("native_stop_returned"), 1, "request completion") == 0,
            "A stop request is an incomplete observation of this exact native stage")
    snapshot = tag(envelope.get("snapshot"), 10, "request snapshot")
    require(tag(snapshot.get("saved_time"), 4, "snapshot time") == row["saved_time"]
            and tag(snapshot.get("run"), 8, "snapshot run") == row["run"]
            and _uuid(snapshot.get("worker"), "snapshot worker") == row["worker"], "Original snapshot identity or time changed")
    projected, observation = project_departure(request)
    witness = tag(read_nbt(case / (stage + ".nbt")), 10, "completed witness")
    native_data = tag(tag(read_nbt(original_file("data/hunter_society.dat")), 10, "native Society").get("data"), 10, "native Society data")
    native_services = native_data.get("huntersgates_society_services")
    require(projected == witness.get("services") == native_services,
            "Actual stopped services differ beyond the independently observed native departure")
    native_infrastructure = tag(read_nbt(original_file("data/huntersgates_infrastructure.dat")), 10, "native infrastructure").get("data")
    require(snapshot.get("infrastructure") == witness.get("infrastructure") == native_infrastructure,
            "Native departure cannot change the original infrastructure")
    require(type(row.get("saved_services_match_stop_request")) is bool
            and row["saved_services_match_stop_request"] is (native_services == snapshot.get("services")),
            "Reported raw stop-request equality does not match original native bytes")
    native_activation = tag(read_nbt(original_file("data/huntersgates_modern_world.dat")), 10, "native activation").get("data")
    activation = tag(native_activation, 10, "authored generation-off activation")
    identities = ("cities", "roads", "facilities", "construction", "rail")
    require(set(activation) == {"schema", "policy", "enabled", *identities}
            and tag(activation.get("schema"), 3, "activation schema") == 3
            and tag(activation.get("policy"), 8, "activation policy") == "modern_world_v3_ordered_feature_inputs"
            and tag(activation.get("enabled"), 1, "activation enabled") == 0
            and all(tag(activation.get(key), 8, "activation " + key) == "" for key in identities),
            "Authored no-city utilities require the original explicit generation-off checkpoint")
    require(snapshot.get("modern_activation") == witness.get("modern_activation") == native_activation,
            "Native departure cannot invent or change the original generation-off activation")
    native_level = tag(tag(read_nbt(original_file("level.dat")), 10, "native level").get("Data"), 10, "native level data")
    require(tag(native_level.get("Time"), 4, "native time") == row["saved_time"], "Native departure cannot advance the saved clock")
    require(set(witness) == set(snapshot), "Completed witness changed its original field inventory")
    for key, value in snapshot.items():
        if key in ("services", "players"): continue
        require(witness.get(key) == value, "Completed witness changed another original stop-request field: " + key)
    original_players = tag(snapshot.get("players"), 9, "original players")
    saved_players = tag(witness.get("players"), 9, "saved players")
    require(original_players[0] == saved_players[0] == 10 and 1 <= len(original_players[1]) <= 64
            and len(original_players[1]) == len(saved_players[1]), "Original native player inventory changed")
    for original, saved_player in zip(original_players[1], saved_players[1]):
        require(set(saved_player) == {*original, "native_data"} and "native_data" not in original
                and all(saved_player[key] == value for key, value in original.items()),
                "Native player witness changed its original identity, funds or position")
        player = _uuid(original.get("id"), "original observer UUID")
        require(saved_player["native_data"] == read_nbt(original_file("playerdata/" + player + ".dat")),
                "Completed witness omitted the exact original native player data")
    return observation


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    raw = bounded(path, 16 * 1024 * 1024); row = json.loads(raw)
    require(row.get("schema") == 1 and row.get("runtime_profile") == PROFILE, "Wrong compiled native restart profile")
    source = hashes(row.get("source_files"), 100); compiled = hashes(row.get("compiled_files"), 100)
    for suffix in ("NativeSocietyMunicipalRestartGameTests.java", "MunicipalRestartServer.java",
                   "NativeSocietyMunicipalPlantOperationsGameTests.java", "MunicipalGeneration.java", "MunicipalWaterWorks.java", "MunicipalPlantOperations.java", "MunicipalPlantCustody.java", "CityLifeCodec.java",
                   "run_municipal_restart.py", "verify_municipal_restart.py", "test_municipal_restart_evidence.py",
                   "CityCivilianViewPersistenceMixin.java", "NativeStopEvidence.java", "NativeStopEvidenceMixin.java"):
        require(any(key.endswith("/" + suffix) for key in source), "Source manifest omits " + suffix)
    for suffix in ("NativeSocietyMunicipalRestartGameTests.class", "MunicipalRestartServer.class", "NativeSocietyMunicipalPlantOperationsGameTests.class", "MunicipalPlantCustody.class"):
        require(any(key.endswith("/" + suffix) for key in compiled), "Native observer was not compiled: " + suffix)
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


def stack(row: object, item: str, low: int, high: int) -> int:
    require(type(row) is dict and set(row) == {"item", "count"}, "Missing exact native inventory slot")
    count = integer(row, "count", low, high)
    require(row["item"] == (item if count else ""), "Native slot changed its declared finite item")
    return count


def resources(row: object, cut: str) -> dict:
    require(type(row) is dict and set(row) == {"furnaces", "clean", "sewage", "rain", "charcoal", "stock_stone", "cargo_stone"},
            "Missing exact native material custody boundary")
    banks = row["furnaces"]
    require(type(banks) is list and len(banks) == 3, "All three original native furnace banks are required")
    raw = produced = 0
    for bank in banks:
        require(type(bank) is dict and set(bank) == {"input", "fuel", "output", "burn", "cook", "cook_total"}, "Incomplete native furnace observation")
        initial = cut == "initial"; exhausted = cut in ("exhausted", "reopen")
        raw += stack(bank["input"], "minecraft:cobblestone", 9 if initial else 1 if exhausted else 6, 9 if initial else 1 if exhausted else 8)
        stack(bank["fuel"], "minecraft:coal", 1 if initial else 0, 1 if initial else 0)
        produced += stack(bank["output"], "minecraft:stone", 0, 0 if initial else 8)
        integer(bank, "burn", 0 if initial or exhausted else 1, 0 if initial or exhausted else 1599)
        integer(bank, "cook", 0, 0 if initial or exhausted else 199)
        integer(bank, "cook_total", 0 if initial else 200, 200)
    stock = integer(row, "stock_stone", 0, 0 if cut == "initial" else 24)
    cargo = integer(row, "cargo_stone", 1 if cut == "burning" else 0, 0 if cut == "initial" else 8)
    require(raw + produced + stock + cargo == 27, "Finite original cobblestone/output/stock/cargo custody is not conserved")
    if cut in ("exhausted", "reopen"):
        require(produced + stock + cargo == 24, "Native exhausted furnaces must produce exactly twenty-four actual stone")
    expected = {"initial": (2, 1, 1, 2), "burning": (3, 1, 0, 0),
                "exhausted": (0, 4, 0, 0), "reopen": (0, 4, 0, 0)}[cut]
    for key, amount in zip(("clean", "sewage", "rain"), expected):
        vessels = row[key]
        require(type(vessels) is list and len(vessels) == 5
                and all(type(n) is int and 0 <= n <= 3 for n in vessels) and sum(vessels) == amount,
                "Actual native vessel contents changed: " + key)
    integer(row, "charcoal", expected[3], expected[3])
    return row


def operator(row: object, cargo: int, worker: str, source: str) -> dict:
    require(type(row) is dict and set(row) == {"worker", "employer", "worker_gold", "employer_cash", "wages", "last_paid_cycle", "work_cycle", "delivered_batches", "job"},
            "Missing original municipal worker and payment ownership")
    require(exact_uuid(row["worker"]) == worker and type(row["employer"]) is str and row["employer"].endswith("/workshop/0"), "Original operator/employer changed")
    for name in ("worker_gold", "employer_cash", "wages", "work_cycle", "delivered_batches"):
        integer(row, name, 0, 2**63 - 1)
    integer(row, "last_paid_cycle", -1, 2**63 - 1)
    job = row["job"]
    if job is None:
        require(cargo == 0, "No retained material may exist without its saved job")
    else:
        require(type(job) is dict and set(job) == {"facility", "supplier", "worker", "work", "bank", "item", "phase", "count"}, "Malformed retained operation")
        require(job["facility"] == job["supplier"] == source and job["worker"] == worker
                and job["work"] == "OUTPUT" and job["item"] == "minecraft:stone", "A substitute purpose or supplier cannot qualify")
        integer(job, "bank", 0, 2); integer(job, "count", cargo, cargo)
        require(job["phase"] == ("CARRY" if cargo else "PICKUP"), "Output cargo changed its original pending phase")
    return row


def accounts(receipt: dict, baseline_funds: dict, baseline_operator: dict) -> None:
    funds = receipt.get("funds"); operation = receipt.get("operator")
    require(type(funds) is dict and set(funds) == {"money", "public", "initial_capital", "external_inflow", "external_outflow"}, "Missing exact original monetary boundary")
    for name in funds: integer(funds, name, 0, 2**63 - 1)
    batches = operation["delivered_batches"]
    require(0 <= batches <= 24 and funds["public"] == baseline_funds["public"] - batches,
            "Each actual output delivery must settle precisely one existing public work fee")
    require(all(funds[name] == baseline_funds[name] for name in funds if name != "public"), "Native restart changed total finite funds or external inflow/outflow")
    wage = 45 if batches else 0
    require(operation["worker_gold"] == baseline_operator["worker_gold"] + wage
            and operation["wages"] == baseline_operator["wages"] + wage
            and operation["employer_cash"] == baseline_operator["employer_cash"] + batches - wage
            and operation["last_paid_cycle"] == (operation["work_cycle"] if batches else baseline_operator["last_paid_cycle"]),
            "An original work fee or ordinary same-cycle wage was lost or replayed")
    require(batches <= receipt["resources"]["stock_stone"] <= batches * 8 if batches else receipt["resources"]["stock_stone"] == 0,
            "Paid deliveries must correspond to the finite original material actually deposited")


def verify_chain(burning: dict, exhausted: dict, reopen: dict, host: dict) -> dict:
    receipts = (burning, exhausted, reopen)
    require(all(type(row) is dict for row in (*receipts, host)), "All three original native phase receipts are required")
    run = exact_uuid(burning.get("run")); worker = exact_uuid(burning.get("worker"))
    source = burning.get("source_facility"); plan = burning.get("plan")
    require(source == "f/0/1/government/0" and type(plan) is str and SHA.fullmatch(plan), "Wrong original versioned municipal fixture")
    require(host.get("observer_properties") == OBSERVER_PROPERTIES, "The sole municipal observer must be explicitly selected")
    require(host.get("run") == run and host.get("native_stage_tick_budget") == 2000, "Wrong run or original per-stage native tick budget")
    base_funds = burning.get("initial_funds"); base_operator = burning.get("initial_operator")
    require(type(base_funds) is dict and type(base_operator) is dict, "Missing first-process declared finite accounts")
    require(set(base_funds) == {"money", "public", "initial_capital", "external_inflow", "external_outflow"}, "Incomplete first-process finite funds")
    for key in base_funds: integer(base_funds, key, 0, 2**63 - 1)
    operator(base_operator, 0, worker, source)
    require(base_operator["delivered_batches"] == 0 and base_operator["last_paid_cycle"] < base_operator["work_cycle"], "The first real delivery must still own its unpaid native wage")
    require(type(base_funds.get("money")) is int and base_funds["money"] > 0 and type(base_funds.get("public")) is int and base_funds["public"] > 24,
            "Initial finite money is missing")
    resources(burning.get("declared_initial_resources"), "initial")
    require(burning.get("initial_resources") == burning["declared_initial_resources"], "First-process resource declaration was rewritten")
    policy = burning.get("initial_policy")
    require(type(policy) is dict and set(policy) == {"revision", "density", "autonomous_summits", "autonomous_tactics"}
            and type(policy.get("revision")) is int and policy["revision"] >= 1
            and type(policy.get("density")) is int and 0 < policy["density"] <= 64
            and type(policy.get("autonomous_summits")) is bool and type(policy.get("autonomous_tactics")) is bool,
            "Nontrivial original persisted policy and physical operator visibility are required")
    world = burning.get("world")
    require(type(world) is str and recorded_native_path(world).name == "native-world", "One exact native world is required")
    identities = set(); starts = set()
    started = integer(burning, "fuel_started", 0, 2**63 - 1)
    for index, (stage, row) in enumerate(zip(STAGES, receipts)):
        require(row.get("run") == run and row.get("worker") == worker and row.get("source_facility") == source and row.get("plan") == plan,
                "Original worker, world or infrastructure identity changed")
        require(row.get("world") == world and row.get("stage") == stage and row.get("status") == ("passed" if stage == "reopen" else stage + "_saved"), "Incomplete original native stage")
        require(row.get("native_stop_returned") is True and row.get("setup_process_only") is (index == 0), "Only fresh setup and successful actual stopServer return qualify")
        integer(row, "schema", 1, 1); integer(row, "native_seed", 707, 707); integer(row, "tick_rate", 20, 20)
        pid = integer(row, "pid", 1, 2**63 - 1)
        require(type(row.get("process_started")) is str and row["process_started"], "Missing actual process birth identity")
        identities.add(pid); starts.add(row["process_started"])
        require(type(host.get(stage + "_pid")) is int and host.get(stage + "_pid") == pid
                and type(host.get(stage + "_exit")) is int and host.get(stage + "_exit") == 0 and host.get(stage + "_timed_out") is False,
                "Native phase did not stop normally under its original host process")
        boot = integer(row, "boot_time", 0, 2**63 - 1); saved = integer(row, "saved_time", boot + 1, boot + 2000)
        require(row.get("capture_phase") == "stop_request_before_native_shutdown"
                and row.get("native_cells_verified_from_disk") is True
                and row.get("no_native_ticks_after_stop_request") is True
                and row.get("saved_services_match_native_departure_projection") is True
                and row.get("native_departure_projection_verified") is True,
                "Native stop requires an immutable live observation and exact actual stopped-region verification")
        require(row.get("stop_request_artifact") == stage + "-request.nbt"
                and type(row.get("stop_request_sha256")) is str and SHA.fullmatch(row["stop_request_sha256"]),
                "Original native departure request is missing")
        integer(row, "stop_requested_time", saved, saved)
        integer(row, "fuel_started", started, started)
        if index == 0: require(boot <= started and 200 <= saved - started <= 799, "Checkpoint must retain the actual native partial burn")
        else:
            prior = receipts[index - 1]
            require(boot == prior["saved_time"] and saved - boot >= 220, "Reopen must retain the native saved clock and cross another water cadence")
            for field in ("exact_saved_services_loaded", "exact_saved_infrastructure_loaded", "exact_saved_modern_activation_loaded", "exact_saved_native_cells_loaded", "original_forced_tickets_loaded", "native_playerdata_loaded", "original_body_absent"):
                require(row.get(field) is True, "Missing real native load proof: " + field)
            for key in ("resources", "funds", "policy", "operator", "services_sha256", "infrastructure_sha256"):
                require(row.get("initial_" + key) == prior[key], "A native loaded owner was replaced or reconstructed: " + key)
            require(row.get("previous_witness_sha256") == prior.get("witness_sha256"), "The immutable previous witness changed")
            require(row.get("initial_settlements") == prior["settlements"], "A prior utility settlement was replayed on load")
        resources(row.get("resources"), stage)
        operation = operator(row.get("operator"), row["resources"]["cargo_stone"], worker, source)
        require(operation["work_cycle"] == base_operator["work_cycle"], "Resume changed the original native payment cycle")
        require(row.get("policy") == policy, "Original saved municipal policy changed")
        accounts(row, base_funds, base_operator)
        integer(row, "settlements", 1 if index == 0 else 4, 1 if index == 0 else 4)
        integer(row, "denied_settlements", 0 if index == 0 else 1, 0 if index == 0 else 2000)
        integer(row, "power_observation", 7 if index == 0 else 0, 7 if index == 0 else 0)
        integer(row, "water_observation", 3 if index == 0 else 0, 3 if index == 0 else 0)
        for key in ("services_sha256", "infrastructure_sha256", "witness_sha256"):
            require(type(row.get(key)) is str and SHA.fullmatch(row[key]), "Missing exact native witness digest")
        owners = hashes(row.get("owner_sha256"), 5)
        require({"level.dat", "data/hunter_society.dat", "data/huntersgates_infrastructure.dat", "data/huntersgates_modern_world.dat", "data/chunks.dat"}.issubset(owners)
                and any(p.startswith("region/") and p.endswith(".mca") for p in owners)
                and any(p.startswith("playerdata/") and p.endswith(".dat") for p in owners), "Native world, original owners, saved tickets, player and machine region are required")
    require(len(identities) == len(starts) == 3, "An in-process round trip cannot qualify as three native JVMs")
    require(burning["operator"]["job"] is not None and burning["operator"]["job"]["phase"] == "CARRY"
            and burning["operator"]["delivered_batches"] == 0, "The original finite output must still be unpaid carried custody at the first cut")
    require(exhausted.get("first_cargo_delivered") is True and exhausted["operator"]["delivered_batches"] >= 1,
            "The same saved cargo must actually arrive and settle after process restart")
    integer(exhausted, "first_delivery_tick", exhausted["boot_time"] + 1, exhausted["saved_time"])
    integer(exhausted, "normal_view_materialized_tick", exhausted["boot_time"] + 1, exhausted["first_delivery_tick"] - 1)
    for key, minimum, maximum in (("walked", 4, 2000), ("largest_step", 0, 1.5)):
        value = exhausted.get(key)
        require(type(value) in (int, float) and math.isfinite(value) and minimum <= value <= maximum,
                "Saved output needs actual bounded native walking after reopen: " + key)
    require(reopen["operator"]["delivered_batches"] >= exhausted["operator"]["delivered_batches"], "Already paid delivery count cannot rewind")
    return {"run": run, "worker": worker, "native_jvms": 3, "runtime_profile": PROFILE,
            "partial_burn_saved": burning["saved_time"], "exhausted_saved": exhausted["saved_time"], "exhausted_reopen": reopen["saved_time"],
            "native_stone_produced": 24, "finite_clean_settlements": 4, "charcoal_used": 2,
            "original_cargo_delivered_once": True, "ordinary_same_cycle_wages": 45,
            "scope": "Normal stop/reopen of authored v5 native utilities and one original operator; no generated city, crash or rendered client claim"}


def recorded_native_path(value: str):
    """Validate original path spelling without interpreting it as this host's filesystem."""
    require(type(value) is str and value and "\0" not in value, "Missing original native path")
    windows = PureWindowsPath(value)
    result = windows if windows.drive else PurePosixPath(value)
    require(result.is_absolute() and ".." not in result.parts
            and (bool(windows.drive) or "\\" not in value),
            "Original native path must be absolute and unambiguous, without traversal")
    return result


def verify_run(path: Path, expected_source: str | None = None, recorded_run_root: str | Path | None = None) -> dict:
    root = path.resolve().parent; host = json.loads(bounded(path))
    relocation = {"enabled": False, "actual_run_root": str(root), "original_receipts_rewritten": False}
    if recorded_run_root is not None:
        recorded_run_root = recorded_native_path(str(recorded_run_root))
        require(recorded_run_root.parent.name == "runs", "Recorded run root must be an absolute original UUID run directory")
        exact_uuid(recorded_run_root.name)
        relocation.update(enabled=True, recorded_run_root=str(recorded_run_root))
    require(type(host) is dict and host.get("schema") == 1 and type(host["schema"]) is int and host.get("status") == "passed", "Incomplete municipal restart host")
    source = host.get("source")
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source) and host.get("source_mode") == "exact_committed", "Only exact committed source qualifies")
    if expected_source is not None: require(source == expected_source, "Requested source differs from native source")
    manifest = verify_manifest(root / "prepared-source.json")
    require(manifest["sha256"] == host.get("prepared_manifest_sha256"), "Prepared source or compiled manifest changed")
    case = root / "native-case"; require(case.is_dir() and not case.is_symlink(), "Missing actual native case")
    receipts = [json.loads(bounded(case / (stage + "-result.json"))) for stage in STAGES]
    chain = verify_chain(*receipts, host)
    departures = []
    for index, (stage, row) in enumerate(zip(STAGES, receipts)):
        if recorded_run_root is None:
            require(Path(row["world"]).resolve() == (case / "native-world").resolve(), "Receipt names another native world")
        else:
            require(recorded_native_path(row["world"]) == recorded_run_root / "native-case/native-world",
                    "Receipt names another recorded native world")
        require(digest(case / (stage + ".nbt")) == row["witness_sha256"], "Immutable native witness bytes changed")
        if index < 2:
            require(host.get("before_" + STAGES[index + 1] + "_owner_sha256") == row["owner_sha256"], "Host did not verify original disk owners before reopen")
            owner_root = case / (stage + "-native-files")
        else: owner_root = case / "native-world"
        require(owner_root.is_dir() and not owner_root.is_symlink() and owner_root.resolve().is_relative_to(root),
                "Original native owner directory must remain within the actual archive")
        for relative, checksum in row["owner_sha256"].items():
            actual = owner_root / relative
            require(actual.resolve().is_relative_to(owner_root.resolve()) and digest(actual) == checksum, "Missing or changed original saved owner: " + relative)
        departures.append({"stage": stage, **verify_departure_owners(case, owner_root, row)})
    return {"schema": 1, "status": "passed", "source": source, "source_mode": "exact_committed", "manifest": manifest,
            "chain": chain, "independent_native_departures": departures, "relocation": relocation}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__); parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--source"); parser.add_argument("--output", type=Path)
    parser.add_argument("--recorded-run-root", type=str,
                        help="Reader-only original absolute UUID run directory when replaying an unchanged downloaded archive")
    args = parser.parse_args()
    result = verify_run(args.report, args.source, args.recorded_run_root)
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True); args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__": main()
