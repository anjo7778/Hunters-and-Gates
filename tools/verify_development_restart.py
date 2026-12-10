"""Strict evidence for normal dedicated stop/reopen of one unfinished shop and its unpaid cargo.

The controlled six-facility component is deliberately narrower than generated-world
activation, crash recovery or full-shop completion. No XML completion is invented
for the intentionally unfinished fresh GameTest.
"""
from __future__ import annotations
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import uuid

ROOT = Path(__file__).resolve().parents[1]
SHA = re.compile(r"[0-9a-f]{64}")
PROFILE = "pack-cities-transport-society-legacy-city-provider-no-tacz"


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


def read_object(raw: bytes) -> dict:
    def fields(pairs):
        row = {}
        for key, value in pairs:
            require(key not in row, "Duplicate native evidence field: " + key)
            row[key] = value
        return row
    def nonfinite(value):
        raise ValueError("Nonfinite native evidence value: " + value)
    row = json.loads(raw, object_pairs_hook=fields, parse_constant=nonfinite)
    require(type(row) is dict, "Native evidence must be one original object")
    return row


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    raw = bounded(path, 16 * 1024 * 1024); row = read_object(raw)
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
    require(all(row.get("scenario", "original") == "original" for row in (checkpoint, resume, host)),
            "The original restart cannot accept growth scenario evidence")
    for row in (checkpoint, resume):
        for key, limit in (("build_tick_limit", 23999), ("resume_tick_limit", 2400)):
            if key in row:
                integer(row, key, limit, limit)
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
            and Path(checkpoint["world"]).is_absolute() and Path(checkpoint["world"]).name == "native-world", "The same original native world must reopen")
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


GROWTH_MATERIALS = {"minecraft:" + name: count for name, count in {
    "barrel": 2, "copper_block": 2, "crafting_table": 1, "gray_concrete": 44,
    "iron_bars": 13, "iron_block": 1, "iron_door": 3, "lectern": 2,
    "light_blue_stained_glass": 70, "sea_lantern": 9, "smoker": 1,
    "smooth_quartz": 244, "smooth_quartz_slab": 44, "smooth_quartz_stairs": 1,
    "smooth_stone": 112, "smooth_stone_slab": 5, "white_concrete": 97,
}.items()}
GROWTH_SOURCE = dict(GROWTH_MATERIALS, **{"minecraft:smooth_stone": 78})
GROWTH_ORDER = "db489566046c554a2383bbfd82ef1ce64c2119656188ea6b71dbba4d103a17b3"
GROWTH_NEGATIVE_ORDER = "876a93ba4b8e7648a6e9b11c525a339f3630f3ef9d78f0a6ea11cad3d708fc71"
GROWTH_TARGET, GROWTH_SUPPLIER = "f/0/0/shop/1", "f/0/0/workshop/0"


def same_json(left: object, right: object) -> bool:
    return json.dumps(left, sort_keys=True, allow_nan=False) == json.dumps(right, sort_keys=True, allow_nan=False)


def object_field(row: dict, key: str) -> dict:
    value = row.get(key)
    require(type(value) is dict, "Missing native object: " + key)
    return value


def exact_materials(value: object, expected: dict) -> None:
    require(type(value) is dict and value.keys() == expected.keys(), "Wrong native material bill")
    for item, count in expected.items():
        integer(value, item, count, count)


def native_point(value: object) -> tuple:
    require(type(value) is list and len(value) == 3 and all(type(v) is int for v in value)
            and abs(value[0]) <= 30_000_000 and -64 <= value[1] < 320 and abs(value[2]) <= 30_000_000,
            "Invalid native block position")
    return tuple(value)


def verify_growth_manifest(row: dict) -> None:
    source = hashes(row.get("source_files"), 100); compiled = hashes(row.get("compiled_files"), 100)
    for suffix in ("NativeSocietyGrowthJourneyGameTests.java", "NativeGrowthCycleObservation.java",
                   "InfrastructureGrowthPlanner.java", "InfrastructureSavedData.java", "CityGrowthDevelopment.java",
                   "verify_development_restart.py", "verify_confirmed_cargo_restart.py", "test_growth_restart_evidence.py"):
        require(any(key.endswith("/" + suffix) for key in source), "Growth preparation omits " + suffix)
    for suffix in ("NativeSocietyGrowthJourneyGameTests.class", "InfrastructureGrowthPlanner.class"):
        require(any(key.endswith("/" + suffix) for key in compiled), "Growth preparation did not compile " + suffix)


def verify_growth_identity(checkpoint: dict, resume: dict) -> dict:
    identity = object_field(checkpoint, "growth")
    require(same_json(identity, object_field(resume, "growth")), "Saved annex identity or search state changed")
    for row in (checkpoint, resume, identity):
        require(row.get("target") == GROWTH_TARGET and row.get("supplier") == GROWTH_SUPPLIER
                and row.get("anchor") == GROWTH_SUPPLIER, "The restart substituted the annex, supplier or anchor")
    for key in ("reservation_fingerprint", "project_reservation_fingerprint", "infrastructure_fingerprint",
                "generation_fingerprint", "growth_fingerprint", "road_fingerprint"):
        require(type(identity.get(key)) is str and SHA.fullmatch(identity[key]) is not None, "Invalid saved " + key)
    require(identity["reservation_fingerprint"] == identity["project_reservation_fingerprint"]
            and identity["infrastructure_fingerprint"] == identity["generation_fingerprint"],
            "Growth replaced the original generation or its reservation authority")
    require(identity.get("road_palette") == "legacy_concrete_half_steps_v2"
            and identity.get("facing") == "WEST" and identity.get("template_policy") == "modern_furnished_city_extension_v1",
            "Different original road palette or annex template")
    integer(identity, "growth_reservations", 1, 1)
    cursor = integer(identity, "search_cursor", 0, 8191)
    search = identity.get("growth_search")
    require(type(search) is list and 1 <= len(search) <= 576 and all(type(row) is dict for row in search),
            "Missing bounded original search cursor table")
    keys = set()
    for row in search:
        key = (integer(row, "country", 0, 31), integer(row, "city", 0, 8), row.get("kind"))
        require(key[2] in ("SHOP", "HOUSE") and key not in keys, "Malformed or duplicate saved search cursor")
        integer(row, "cursor", 0, 8191); keys.add(key)
    require(sum(row["country"] == 0 and row["city"] == 0 and row["kind"] == "SHOP" and row["cursor"] == cursor
                for row in search) == 1, "Annex lost the original automatic search cursor")
    require(identity.get("development_ids") == ["f/0/0/shop/0", GROWTH_TARGET], "Original and annex projects must remain separate")
    original = object_field(identity, "original_shop")
    require(original.get("facility") == "f/0/0/shop/0"
            and all(original.get(key) is True for key in ("commissioned", "property", "business")),
            "The separately declared original shop lost its paid ownership")
    for key, expected in {"steps": 393, "cursor": 393, "cargo": 0, "escrow": 0, "observed_sales": 128}.items():
        integer(original, key, expected, expected)
    box = identity.get("footprint")
    require(type(box) is list and len(box) == 4 and all(type(v) is int and abs(v) <= 30_000_000 for v in box)
            and box[2] - box[0] == box[3] - box[1] == 15, "Changed original 16 by 16 annex footprint")
    ground = integer(identity, "ground_y", -64, 313)
    mid = box[1] + box[3]; middle = mid // 2 if mid >= 0 else -((-mid) // 2)
    require(native_point(identity.get("entrance")) == (box[0], ground + 1, middle)
            and native_point(identity.get("frontage")) == (box[0] - 2, ground, middle),
            "Saved annex entrance or original road frontage changed")
    proofs = object_field(checkpoint, "road_chunk_proofs")
    require(0 < len(proofs) <= 4096 and same_json(proofs, object_field(resume, "road_chunk_proofs")),
            "The original native road proof map changed or disappeared")
    for key, value in proofs.items():
        require(type(key) is str and re.fullmatch(r"-?(?:0|[1-9][0-9]*)", key) is not None
                and key == str(int(key)) and -(2**63) <= int(key) < 2**63 and value == identity["road_fingerprint"],
                "Malformed or substituted native road chunk proof")
    return identity


def verify_growth_cells(checkpoint: dict, resume: dict, identity: dict) -> dict:
    before, after = checkpoint.get("native_cells"), resume.get("native_cells")
    require(type(before) is list and type(after) is list and len(before) == len(after) == 654,
            "All 654 original native cells must survive the restart")
    positions, items, groups = set(), [], []
    box = identity["footprint"]; ground = identity["ground_y"]
    for index, (old, new) in enumerate(zip(before, after)):
        require(type(old) is dict and type(new) is dict, "Malformed native cell observation")
        step = integer(old, "step", 0, 650); item = old.get("item")
        require(type(item) is str and item in GROWTH_MATERIALS, "Unknown original native material")
        point = native_point(old.get("position"))
        require(point not in positions and box[0] <= point[0] <= box[2] and box[1] <= point[2] <= box[3]
                and ground <= point[1] <= ground + 6, "Duplicate or foreign native blueprint cell")
        positions.add(point)
        if not groups or step != groups[-1][0]:
            require(step == len(groups), "Original blueprint cells are missing or reordered")
            groups.append((step, item, [point])); items.append(item)
        else:
            require(groups[-1][1] == item, "One paid unit changed its original item")
            groups[-1][2].append(point)
        require(old.get("expected_block") == item, "Original expected block differs from the paid item")
        for key in ("step", "item", "position", "expected_block"):
            require(same_json(old.get(key), new.get(key)), "The restart changed a native blueprint cell")
        for row, cursor in ((old, 1), (new, 34)):
            paid = step < cursor
            require(row.get("paid") is paid and row.get("block") == (item if paid else "minecraft:air")
                    and type(row.get("properties")) is dict and row["properties"] == {}
                    and row.get("block_entity") is False, "Only the exact paid smooth-stone prefix may exist")
            if paid:
                require(item == "minecraft:smooth_stone", "Restart paid an undeclared material")
    require(len(groups) == 651 and Counter(items) == Counter(GROWTH_MATERIALS), "Changed finite annex bill")
    for step, item, points in groups:
        count = 2 if item == "minecraft:iron_door" else 1
        require(len(points) == count and (count == 1 or points[1] == (points[0][0], points[0][1] + 1, points[0][2])),
                "Original paid door must retain exactly two vertical halves")
        if step < 256:
            require(points == [(box[0] + step % 16, ground, box[1] + step // 16)], "Original foundation cells were reordered")
    ordered = hashlib.sha256("".join(item + "\n" for item in items).encode()).hexdigest()
    require(ordered == (GROWTH_NEGATIVE_ORDER if box[1] + box[3] < 0 else GROWTH_ORDER),
            "Original absolute-coordinate template order changed")
    for row in resume["placements"]:
        require(row.get("item") == "minecraft:smooth_stone"
                and native_point(row.get("position")) == groups[row["cursor"] - 1][2][0],
                "Resumed payment lacks its actual original native cell")
    return {"cells": 654, "unchanged_unpaid_cells": 620, "new_paid_cells": 33, "ordered_items_sha256": ordered}


def growth_economy(row: dict, money: int, cycle: int, low: int, high: int) -> dict:
    tick = integer(row, "tick", low, high); owners = object_field(row, "owners")
    integer(owners, "tick", tick, tick)
    require(sum(integer(owners, key, 0, 2**63 - 1) for key in
                ("cityGold", "hunterGold", "viewerGold", "guildGold", "transportHeld", "commerceHeld")) == money,
            "Annex admission altered joined native money")
    integer(row, "whole_money", money, money)
    for key in ("public", "stock_value", "workshop_sales", "workshop_cost", "retail_sales", "retail_cost",
                "supplier_cash", "supplier_wages", "supplier_stock_value", "city_gold", "external_inflow", "external_outflow", "worker_gold"):
        integer(row, key, 0, 2**63 - 1)
    settled = integer(owners, "settledCountryZero", -(2**63), 2**63 - 1)
    integer(row, "settled", settled, settled); integer(row, "city_gold", owners["cityGold"], owners["cityGold"])
    integer(row, "native_cycle_delta", 0, 0); integer(row, "observed_native_cycles", 0, 0)
    integer(row, "native_cycle", cycle, cycle)
    return row


def verify_growth_admission(checkpoint: dict, resume: dict, identity: dict) -> dict:
    admission = object_field(checkpoint, "growth_admission")
    require(same_json(admission, object_field(resume, "growth_admission")), "Stopped automatic admission evidence changed")
    integer(admission, "pickups", 1, 1); integer(admission, "observed_cursor", 1, 1)
    prior = object_field(admission, "prerequisite")
    require(prior.get("facility") == "f/0/0/shop/0" and prior.get("authored_paid_checkpoint") is True
            and prior.get("commissioned") is True, "The original paid prerequisite must remain explicit")
    for key, expected in {"steps": 393, "cells": 396, "cursor": 393, "escrow": 0, "observed_sales": 128}.items():
        integer(prior, key, expected, expected)
    original_bill = dict(GROWTH_MATERIALS); original_bill.pop("minecraft:smooth_stone")
    original_bill["minecraft:smooth_quartz"] -= 144; original_bill["minecraft:barrel"] -= 1; original_bill["minecraft:lectern"] -= 1
    exact_materials(prior.get("materials"), original_bill)
    before_money = integer(prior, "money_before", 1, 2**63 - 1)
    integer(prior, "money_after", before_money, before_money)
    demand = object_field(admission, "demand")
    for key, expected in {"baseline_sales": 128, "required_watermark": 256, "actual_sales": 256, "incremental_paid_sales": 128}.items():
        integer(demand, key, expected, expected)
    started, cut, cycle, money = (checkpoint[key] for key in ("build_started", "saved_time", "build_cycle", "money"))
    demand_tick = integer(demand, "tick", max(0, started - 24000), started - 1)
    reservation = object_field(admission, "reservation"); opening = object_field(admission, "opening")
    reserved = integer(reservation, "tick", started, cut); opened = integer(opening, "tick", reserved + 1, cut)
    for row in (reservation, opening):
        require(row.get("facility") == GROWTH_TARGET and row.get("supplier") == GROWTH_SUPPLIER
                and row.get("anchor") == GROWTH_SUPPLIER, "Automatic admission changed its original site")
        integer(row, "cursor", 0, 0); integer(row, "cargo", 0, 0)
    require(reservation.get("fingerprint") == opening.get("reservation_fingerprint") == identity["reservation_fingerprint"]
            and reservation.get("road_fingerprint") == identity["road_fingerprint"]
            and reservation.get("growth_fingerprint") == identity["growth_fingerprint"], "Saved admission lost its exact original authority")
    integer(reservation, "count", 1, 1); integer(reservation, "installed_cells", 0, 0)
    require(all(reservation.get(key) is False for key in ("property", "business", "ready")), "Annex reservation contains an authored prefix")
    for key, expected in {"observed_sales": 256, "steps": 651, "escrow": 5651}.items():
        integer(opening, key, expected, expected)
    before = growth_economy(object_field(opening, "before"), money, cycle, started, opened - 1)
    after = growth_economy(object_field(opening, "after"), money, cycle, opened, opened)
    require(after["public"] - before["public"] == after["stock_value"] - before["stock_value"]
            + after["settled"] - before["settled"] + after["workshop_cost"] - before["workshop_cost"] - 5651,
            "Automatic annex funding did not debit its original treasury")
    purchases = admission.get("purchases")
    expected = [("baseline_sales", f"f/0/0/{kind}/0", "minecraft:bread", 16) for kind in ("supermarket", "restaurant")]
    expected += [("new_growth_demand", f"f/0/0/{kind}/0", item, 8) for kind in ("supermarket", "restaurant")
                 for item in ("minecraft:apple", "minecraft:baked_potato")]
    require(type(purchases) is list and len(purchases) == 6, "Six actual original retail purchases must cause the admission")
    buyers = {}; total = 0
    for row, (stage, facility, item, quantity) in zip(purchases, expected):
        require(type(row) is dict and (row.get("stage"), row.get("facility"), row.get("item")) == (stage, facility, item),
                "Automatic demand changed its original retail transaction")
        buyer = exact_uuid(row.get("buyer")); require(buyers.setdefault(facility, buyer) == buyer, "Replacement demand customer")
        price = {"minecraft:bread": 4, "minecraft:apple": 3, "minecraft:baked_potato": 5}[item]
        for key, value in {"quantity": quantity, "unit_price": price, "price": price * quantity, "tick": demand_tick}.items():
            integer(row, key, value, value)
        for stem, delta in (("wallet", -price * quantity), ("inventory", quantity), ("stock", -quantity),
                            ("cash", price * quantity), ("sales", price * quantity), ("city", price * quantity),
                            ("inflow", price * quantity), ("outflow", 0), ("whole", 0)):
            old = integer(row, stem + "_before", 1 if stem == "whole" else 0, 2**63 - 1)
            require(old + delta >= 0, "A demand purchase spent absent money or items")
            integer(row, stem + "_after", old + delta, old + delta)
        total += row["price"]
    require(len(set(buyers.values())) == 2 and total == 256, "Different original paid demand")
    events = admission.get("events")
    require(type(events) is list and len(events) == 2 and all(type(row) is dict for row in events), "Only one actual pickup and first paid step qualify")
    previous_tick = opened; snapshots = [after]
    for index, row in enumerate(events):
        expected_event = {"cursor_before": 0, "cursor_after": index, "cargo_before": 0 if index == 0 else 34,
                          "cargo_after": 34 - index, "escrow_before": 5651, "escrow_after": 5651 - index}
        require(row.get("type") == ("pickup" if index == 0 else "placement") and row.get("item") == "minecraft:smooth_stone"
                and row.get("worker") == checkpoint["worker"] and row.get("commissioned") is False, "Changed original first cargo event")
        for key, value in expected_event.items(): integer(row, key, value, value)
        tick = integer(row, "tick", previous_tick, cut); previous_tick = tick
        exact_materials(row.get("source_materials"), GROWTH_SOURCE)
        snapshots.append(growth_economy(object_field(row, "money"), money, cycle, tick, tick))
        if index == 0:
            require("paid_tick" not in row, "A pickup may not claim a paid cell")
        else:
            paid = integer(row, "paid_tick", max(opened, tick - 1), tick)
            integer(checkpoint, "last_placement", paid, paid); integer(row, "native_cell_count", 1, 1)
            cells = row.get("cells")
            require(type(cells) is list and len(cells) == 1 and type(cells[0]) is dict
                    and cells[0].get("state") == "Block{minecraft:smooth_stone}"
                    and native_point(cells[0].get("position")) == native_point(checkpoint["native_cells"][0]["position"]),
                    "First paid foundation step lacks its actual native cell")
    for previous, current, payment in ((snapshots[0], snapshots[1], 0), (snapshots[1], snapshots[2], 1)):
        asset = lambda row: row["supplier_cash"] + row["supplier_wages"] + row["supplier_stock_value"]
        require(asset(current) - asset(previous) == payment + current["workshop_sales"] - previous["workshop_sales"]
                - current["workshop_cost"] + previous["workshop_cost"], "First cargo event changed supplier custody without its exact payment")
    wages = admission.get("wage_receipts")
    require(type(wages) is list and len(wages) == 1 and type(wages[0]) is dict, "Exactly one actual ordinary wage must precede the cut")
    wage = wages[0]; integer(wage, "tick", started, cut)
    require(wage.get("worker") == checkpoint["worker"], "Original wage was paid to a substitute worker")
    for key, value in {"cycle": cycle, "worker_before": 200, "worker_after": 245, "wages_before": 0,
                       "wages_after": 45, "paid_cycle": cycle, "amount": 45}.items(): integer(wage, key, value, value)
    integer(wage, "previous_paid_cycle", -1, cycle - 1)
    return {"original_paid_sales": 128, "additional_paid_sales": 128, "funded_commitment": 5651,
            "actual_pickups": 1, "first_paid_step": 1, "ordinary_wages": 45}


def verify_growth_activation(checkpoint: dict, resume: dict) -> dict:
    saved = object_field(checkpoint, "saved_presence")
    require(set(saved) == {"density", "person_cursor"}
            and same_json(saved, object_field(resume, "saved_presence")), "Original saved presence density or cursor changed")
    integer(saved, "density", 1, 1)
    cursor = integer(saved, "person_cursor", 0, 8192)
    require("native_growth_activation" not in checkpoint, "Deferred native activation belongs only to resume")
    activation = object_field(resume, "native_growth_activation")
    require(set(activation) == {"tick", "wait_ticks", "chunk_count", "entities_loaded", "entity_ticking", "person_cursor",
                                "density", "saved_feet_entities_loaded", "saved_feet_entity_ticking"},
            "Missing or unknown native activation proof fields")
    cut = checkpoint["saved_time"]
    tick = integer(activation, "tick", cut, resume["normal_view_materialized_tick"])
    require(tick - cut < 2400 and tick - checkpoint["build_started"] < 23999,
            "Waiting for actual native sections cannot extend either original deadline")
    integer(activation, "wait_ticks", tick - cut, tick - cut)
    count = integer(activation, "chunk_count", 1, 4096)
    integer(activation, "entities_loaded", count, count); integer(activation, "entity_ticking", count, count)
    integer(activation, "density", 1, 1); integer(activation, "person_cursor", cursor, cursor)
    require(activation.get("saved_feet_entities_loaded") is True and activation.get("saved_feet_entity_ticking") is True,
            "Original saved worker feet must be in a loaded ticking native entity section before attachment")
    return dict(activation)


def verify_growth_native_presence(case: Path, checkpoint: dict, resume: dict) -> dict:
    """Bind readiness and saved presence to the original native witness/owner."""
    # Reuse the existing bounded read-only decoder; this path runs only for the
    # explicit growth mode, after the original receipt and file-hash chain.
    from verify_confirmed_cargo_restart import nbt
    witness_path = case / "checkpoint.nbt"
    require(digest(witness_path) == checkpoint["checkpoint_nbt_sha256"], "Native activation witness bytes changed")
    witness = nbt(witness_path)
    require(witness.get("run") == checkpoint["run"] and witness.get("scenario") == "growth"
            and witness.get("seed") == 606 and witness.get("saved_time") == checkpoint["saved_time"],
            "Native activation proof belongs to another original checkpoint")
    chunks = witness.get("chunks")
    require(type(chunks) is list and 1 <= len(chunks) <= 4096
            and all(type(chunk) is int and -(2**63) <= chunk < 2**63 for chunk in chunks)
            and len(chunks) == len(set(chunks)), "Original checkpoint lacks unique bounded forced chunks")
    activation = verify_growth_activation(checkpoint, resume)
    integer(activation, "chunk_count", len(chunks), len(chunks))
    services = object_field(witness, "services")
    encoded = services.get("citylife")
    require(type(encoded) is bytes, "Original native presence must come from the saved citylife byte-array owner")
    city = read_object(encoded)
    density = integer(city, "density", 1, 1); cursor = integer(city, "personCursor", 0, 8192)
    require(same_json(checkpoint["saved_presence"], {"density": density, "person_cursor": cursor}),
            "Recorded presence substituted the original native density or cursor")
    original_owner = case / "checkpoint-native-files/data/hunter_society.dat"
    require(digest(original_owner) == checkpoint["owner_sha256"]["data/hunter_society.dat"], "Original native presence owner bytes changed")
    native = nbt(original_owner)
    require(object_field(object_field(native, "data"), "huntersgates_society_services") == services,
            "Original native Society owner and checkpoint witness disagree")
    return {"original_forced_chunks": len(chunks), "density": density, "person_cursor": cursor,
            "activation_tick": activation["tick"], "wait_ticks": activation["wait_ticks"],
            "original_services_owner_matches_witness": True}


def verify_growth_pair(checkpoint: dict, resume: dict, host: dict) -> dict:
    """Separate explicit annex contract; original acceptance values never change."""
    require(all(type(row) is dict and row.get("scenario") == "growth" for row in (checkpoint, resume, host)),
            "Growth restart requires explicit matching host and native scenarios")
    run = exact_uuid(checkpoint.get("run")); worker = exact_uuid(checkpoint.get("worker"))
    require(resume.get("run") == host.get("run") == run, "Different original native run identities")
    for stage, row, cursor, cargo, escrow in (("checkpoint", checkpoint, 1, 33, 5650), ("resume", resume, 34, 0, 5617)):
        require(row.get("stage") == stage and row.get("status") == ("checkpoint_saved" if stage == "checkpoint" else "passed"), "Incomplete original native phase")
        require(type(host.get(stage + "_exit")) is int and host[stage + "_exit"] == 0 and host.get(stage + "_timed_out") is False,
                "Both original dedicated processes must stop normally")
        pid = integer(row, "pid", 1, 2**63 - 1); integer(host, stage + "_pid", pid, pid)
        require(row.get("native_stop_returned") is True and type(row.get("process_started")) is str and row["process_started"], "Missing normal native process shutdown")
        for key, value in {"schema": 1, "native_seed": 606, "tick_rate": 20, "build_tick_limit": 23999, "resume_tick_limit": 2400,
                           "cursor": cursor, "cargo": cargo, "escrow": escrow, "source_items": 617, "worker_gold": 245,
                           "wages": 45, "expected_steps": 651, "expected_commitment": 5651}.items(): integer(row, key, value, value)
        require(row.get("worker") == worker and row.get("cargo_item") == ("minecraft:smooth_stone" if cargo else ""), "Wrong original worker or carried item")
        exact_materials(row.get("source_materials"), GROWTH_SOURCE)
        owners = hashes(row.get("owner_sha256"), 8)
        require({"level.dat", "data/hunter_society.dat", "data/huntersgates_infrastructure.dat", "data/huntersgates_road_construction.dat"} <= owners.keys()
                and len([key for key in owners if key.startswith("playerdata/") and key.endswith(".dat")]) == 3
                and any(key.startswith("region/") and key.endswith(".mca") for key in owners), "Missing original native owners or world bytes")
    require(checkpoint["pid"] != resume["pid"] and checkpoint["process_started"] != resume["process_started"], "Same-process reload cannot qualify")
    require(type(checkpoint.get("world")) is str and checkpoint["world"] == resume.get("world")
            and Path(checkpoint["world"]).is_absolute() and Path(checkpoint["world"]).name == "native-world", "The same original world must reopen")
    require(resume.get("same_logical_worker") == worker, "Native worker was replaced after reopening")
    checksum = checkpoint.get("checkpoint_nbt_sha256")
    require(type(checksum) is str and SHA.fullmatch(checksum) is not None and resume.get("checkpoint_nbt_sha256") == checksum,
            "The immutable native checkpoint witness changed")
    for key in ("exact_saved_services_loaded", "exact_saved_infrastructure_loaded", "native_playerdata_loaded", "original_body_absent",
                "exact_saved_growth_loaded", "exact_saved_native_cells_loaded", "loaded_immutable_road_view_reattached", "native_growth_access_ready_after_reload"):
        require(resume.get(key) is True, "Missing original saved recovery witness: " + key)
    for key, value in {"initial_cursor": 1, "initial_cargo": 33, "initial_escrow": 5650}.items(): integer(resume, key, value, value)
    cut = integer(checkpoint, "saved_time", 1, 2**63 - 1); end = integer(resume, "saved_time", cut + 1, cut + 2399)
    began = integer(checkpoint, "build_started", 0, cut); cycle = integer(checkpoint, "build_cycle", 0, 2**63 - 1)
    integer(resume, "boot_time", cut, cut); integer(resume, "build_started", began, began); integer(resume, "build_cycle", cycle, cycle)
    require(end - began < 23999, "Annex restart extended the original total-work deadline")
    view = integer(resume, "normal_view_materialized_tick", cut + 1, end)
    activation = verify_growth_activation(checkpoint, resume)
    money = integer(checkpoint, "money", 1, 2**63 - 1)
    integer(resume, "initial_money", money, money); integer(resume, "money", money, money)
    require(type(resume.get("walked")) in (int, float) and 1 < resume["walked"] < 10000
            and type(resume.get("largest_step")) in (int, float) and 0 < resume["largest_step"] <= 1.5, "Original native walking bound was not retained")
    rows = resume.get("placements")
    require(type(rows) is list and len(rows) == 33 and all(type(row) is dict for row in rows), "All 33 original held items must be installed once")
    paid = integer(checkpoint, "last_placement", began, cut)
    for cursor, row in enumerate(rows, 2):
        tick = integer(row, "tick", view, end); paid = integer(row, "paid_tick", max(paid + 20, tick - 1), tick)
        for key, value in {"cursor": cursor, "cargo": 34 - cursor, "escrow": 5651 - cursor, "money": money}.items(): integer(row, key, value, value)
    integer(resume, "last_placement", paid, paid)
    identity = verify_growth_identity(checkpoint, resume)
    cells = verify_growth_cells(checkpoint, resume, identity)
    admission = verify_growth_admission(checkpoint, resume, identity)
    return {"scenario": "growth", "run": run, "worker": worker, "target": GROWTH_TARGET,
            "checkpoint_time": cut, "resume_end": end, "paid_placements": 33, "remaining_source_items": 617,
            "money": money, "native_cells": cells, "automatic_admission": admission, "native_growth_activation": activation,
            "scope": "Normal dedicated stop/reopen of automatically admitted annex and its 33 held items; authored original prerequisites and finite source inputs; no full-annex or generated-world claim"}


def verify_run(path: Path, expected_source: str | None = None) -> dict:
    root = path.resolve().parent
    host = read_object(bounded(path))
    require(host.get("schema") == 1 and host.get("status") == "passed", "Incomplete development restart host")
    scenario = host.get("scenario", "original")
    require(scenario in ("original", "growth"), "Unknown native restart scenario")
    source = host.get("source")
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source) is not None, "Missing exact source")
    if expected_source is not None:
        require(source == expected_source and host.get("source_mode") == "exact_committed", "Wrong or dirty source cannot qualify")
    manifest = verify_manifest(root / "prepared-source.json")
    if scenario == "growth":
        verify_growth_manifest(read_object(bounded(root / "prepared-source.json", 16 * 1024 * 1024)))
    require(manifest["sha256"] == host.get("prepared_manifest_sha256"), "Manifest changed after compilation")
    case = root / "native-case"
    require(case.is_dir() and not case.is_symlink(), "Missing original native case")
    checkpoint = read_object(bounded(case / "checkpoint-result.json"))
    resume = read_object(bounded(case / "resume-result.json"))
    pair = (verify_growth_pair if scenario == "growth" else verify_pair)(checkpoint, resume, host)
    require(digest(case / "checkpoint.nbt") == checkpoint["checkpoint_nbt_sha256"], "Checkpoint witness bytes changed")
    require(Path(checkpoint["world"]).resolve() == (case / "native-world").resolve(), "Receipt names another world")
    require(host.get("before_resume_owner_sha256") == checkpoint["owner_sha256"], "The host did not verify original saved owner bytes before reopening")
    for relative, checksum in checkpoint["owner_sha256"].items():
        actual = case / "checkpoint-native-files" / relative
        require(actual.resolve().is_relative_to(case.resolve()) and digest(actual) == checksum, "Original stopped native bytes were not retained: " + relative)
    for relative, checksum in resume["owner_sha256"].items():
        actual = case / "native-world" / relative
        require(actual.resolve().is_relative_to(case.resolve()) and digest(actual) == checksum, "Final native world bytes changed: " + relative)
    if scenario == "growth":
        pair["native_presence_witness"] = verify_growth_native_presence(case, checkpoint, resume)
    return {"schema": 1, "status": "passed", "scenario": scenario, "source": source, "source_mode": host["source_mode"], "manifest": manifest, "pair": pair}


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
