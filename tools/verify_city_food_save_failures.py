"""Independently verify four actual native POSIX save-failure components.

Every live JSON and original Food/Society NBT snapshot is decoded. This gate
does not turn a declared component arrival into travel, restart, interrupted
write, or power-loss qualification. Synthetic unit fixtures test this reader
only and never constitute native execution evidence.
"""
from __future__ import annotations

import argparse
from copy import deepcopy
from datetime import datetime
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import xml.etree.ElementTree as ET

from verify_native_parking_commission import CITY_FIELDS, parse_json, read_nbt, tag
from verify_workshop_restart import bounded, digest, exact_uuid, require

PHASES = ("reservation", "ready", "receiver", "ack")
SNAPSHOTS = ("baseline", "before", "failed", "repeated", "retried", "completed")
FILES = ("food.dat", "society.dat", "live-food.json", "live-city.json")
OWNER_FILES = {"food": "huntersgates_food_economy.dat", "society": "isolated_city_food_society.dat"}
SOURCE = re.compile(r"[0-9a-f]{40}")
SHA = re.compile(r"[0-9a-f]{64}")
SCOPE = ("Original native Food and Society owners in isolated storage; declared mapping and arrival; "
         "actual POSIX temporary-file creation denial, two failed writes and normal retry; "
         "no physical travel, process restart, interrupted-write or power-loss qualification")
PERMISSIONS = {owner + "_" + mode for owner in ("OWNER", "GROUP", "OTHERS") for mode in ("READ", "WRITE", "EXECUTE")}
COUNTER = {"dimension": "minecraft:overworld", "x": 0, "y": 64, "z": 0}
DOOR = {"dimension": "minecraft:overworld", "x": 10, "y": 64, "z": 0}
MONEY = 1_001_100
BASE_SOURCE, BASE_DRIVER = 998, 102  # Original two-Credit startup wage, not new money.
NOT = ("NOT_RESERVED", "NOT_APPLIED")
PAID = ("RETIRED", "APPLIED")
BEFORE = {"reservation": (NOT, NOT), "ready": (("READY", "NOT_APPLIED"), ("RESERVED", "NOT_APPLIED")),
          "receiver": (("READY", "NOT_APPLIED"), ("READY", "NOT_APPLIED")),
          "ack": (("READY", "APPLIED"), ("READY", "APPLIED"))}
FAILED = {"reservation": (("RESERVED", "NOT_APPLIED"), NOT),
          "ready": (("READY", "NOT_APPLIED"), ("RESERVED", "NOT_APPLIED")),
          "receiver": (("READY", "APPLIED"), ("READY", "NOT_APPLIED")),
          "ack": (PAID, ("READY", "APPLIED"))}


def exact(value, expected, message):
    # JSON canonicalization also rejects bool-for-int or float-for-int forgeries.
    require(json.dumps(value, sort_keys=True, separators=(",", ":")) ==
            json.dumps(expected, sort_keys=True, separators=(",", ":")), message)


def number(value, minimum=0, maximum=2**63 - 1):
    require(type(value) is int and minimum <= value <= maximum, "Invalid bounded original integer")
    return value


def text(value, maximum=1024):
    require(type(value) is str and 0 < len(value) <= maximum and "\0" not in value, "Missing bounded native text")
    return value


def original(root, relative):
    require(type(relative) is str and relative and "\\" not in relative and ":" not in relative
            and not PurePosixPath(relative).is_absolute() and PurePosixPath(relative).as_posix() == relative
            and all(part not in ("", ".", "..") for part in relative.split("/")), "Invalid retained evidence path")
    path = root / relative
    require(path.resolve().is_relative_to(root.resolve()) and path.is_file()
            and not any(p.is_symlink() for p in (path, *path.parents)), "Missing or linked original evidence")
    return path


def read_json(path, limit=8 * 1024 * 1024):
    value = parse_json(bounded(path, limit).decode("utf-8"))
    require(type(value) is dict, "Original JSON must be an object")
    return value


def file_digest(path, limit=8 * 1024 * 1024):
    return hashlib.sha256(bounded(path, limit)).hexdigest()


def manifest(value):
    expected = {"shipment_id": "shipment:1", "sequence": 1, "source": "warehouse", "destination": "f/0/0/shop/0",
                "commodity": "minecraft:bread", "quantity": 8, "payment": 32, "position": DOOR}
    exact(value, expected, "Changed original single-delivery manifest, endpoint or position")
    return expected


def source_manifest(value):
    return {key: part for key, part in value.items() if key != "shipment_id"}


def receipt(value):
    return {"shipmentSequence": value["sequence"], "source": value["source"], "destination": value["destination"],
            "good": "BREAD", "quantity": value["quantity"], "payment": value["payment"]}


def economies(food, city, expected, driver):
    """Classify raw domains and account for the exact shared cargo once."""
    require(type(food) is dict and type(city) is dict, "Missing original domain objects")
    number(food.get("schema"), 1, 1); number(city.get("schema"), 1, 1)
    required = {"now", "mealInterval", "cursor", "shipmentSequence", "orderSequence", "productionCount", "deliveryCount",
                "purchaseCount", "mealCount", "districts", "foods", "recipes", "menuOverrides", "consumptionRemainders",
                "unavailableNamespaces", "businesses", "citizens", "shipments", "orders"}
    require(required.issubset(food) and set(city) == CITY_FIELDS, "Incomplete original domain schema")
    for key in ("orderSequence", "productionCount", "purchaseCount", "mealCount"):
        number(food[key], 0, 0)
    require(type(food["businesses"]) is dict and set(food["businesses"]) == {expected["source"]}
            and type(food["citizens"]) is dict and set(food["citizens"]) == {driver}, "Substituted or additional original Food owner")
    source = food["businesses"][expected["source"]]; actor = food["citizens"][driver]
    require(type(source) is dict and type(actor) is dict and source.get("id") == expected["source"]
            and source.get("kind") == "WAREHOUSE" and source.get("open") is True
            and actor.get("id") == driver and actor.get("kind") == "CIVILIAN" and actor.get("employer") == expected["source"]
            and actor.get("available") is True, "Original warehouse or declared employee identity changed")
    exact(source.get("position"), COUNTER, "Source counter moved")
    exact(actor.get("position"), COUNTER, "Declared component actor moved")
    workers = source.get("workers")
    require(type(workers) is list and len(workers) == 1 and workers[0].get("id") == driver
            and workers[0].get("role") == "DRIVER", "Original paid driver was replaced")
    number(workers[0].get("paidUntil"), 1200, 1200)
    require(source.get("jobs") == source.get("menu") == actor.get("pantry") == food["orders"] == {},
            "Unobserved goods, work, orders or money escrow entered the isolated component")
    require(type(food["foods"]) is dict and food["foods"].get("minecraft:bread", {}).get("wholesalePrice") == 4,
            "Original bread wholesale price changed")
    shipments, acknowledgements = food["shipments"], food.get("citySupplyAcknowledgements", {})
    require(type(shipments) is dict and type(acknowledgements) is dict, "Malformed pending or paid original source records")
    sequence = number(food["shipmentSequence"], 0, 1); completed = number(food["deliveryCount"], 0, 1)
    cargo = 0
    if shipments:
        require(set(shipments) == {expected["shipment_id"]} and acknowledgements == {} and sequence == 1 and completed == 0,
                "Duplicate, retired or foreign pending shipment")
        shipment = shipments[expected["shipment_id"]]
        require(type(shipment) is dict and shipment.get("id") == expected["shipment_id"]
                and shipment.get("from") == expected["source"] and shipment.get("to") == expected["destination"]
                and shipment.get("courier") == driver and shipment.get("item") == expected["commodity"],
                "Original cargo endpoint, driver or commodity changed")
        number(shipment.get("quantity"), 8, 8); number(shipment.get("escrow"), 0, 0)
        exact(shipment.get("citySupply"), source_manifest(expected), "Original cargo manifest changed")
        require(shipment.get("status") in ("WAITING_FOR_PICKUP", "WAITING_FOR_CITY_RECEIPT"), "Unexpected component cargo state")
        source_state = "RESERVED" if shipment["status"] == "WAITING_FOR_PICKUP" else "READY"
        cargo = 8
    elif acknowledgements:
        require(set(acknowledgements) == {expected["destination"]} and sequence == completed == 1,
                "Duplicate, missing or uncounted supplier ACK")
        exact(acknowledgements[expected["destination"]], source_manifest(expected), "Exact supplier ACK changed")
        source_state = "RETIRED"
    else:
        require(sequence == completed == 0, "Missing cargo is not proof of supplier retirement")
        source_state = "NOT_RESERVED"
    source_stock = 16 if source_state == "NOT_RESERVED" else 8
    exact(source.get("stock"), {"minecraft:bread": source_stock}, "Actual original source stock is lost or duplicated")
    source_balance = BASE_SOURCE + (32 if source_state == "RETIRED" else 0)
    number(source.get("balance"), source_balance, source_balance); number(actor.get("balance"), BASE_DRIVER, BASE_DRIVER)
    require(type(city["businesses"]) is list and len(city["businesses"]) == 1 and city["civilians"] == [],
            "Additional city accounts or receivers entered the isolated component")
    shop = city["businesses"][0]
    require(type(shop) is dict and shop.get("facility") == expected["destination"]
            and shop.get("finiteFoodSupplier") == expected["source"] and shop.get("employees") == [],
            "Original enrolled receiver changed")
    number(shop.get("totalSales"), 0, 0); number(shop.get("totalWages"), 0, 0)
    intake = shop.get("lastFoodIntake")
    if intake is not None:
        exact(intake, receipt(expected), "Receiver receipt is not this original exact manifest")
        receiver_state = "APPLIED"
    else:
        receiver_state = "NOT_APPLIED"
    applied = receiver_state == "APPLIED"
    require(not applied or source_state in ("READY", "RETIRED"), "Receiver paid without original ready source evidence")
    require(source_state != "RETIRED" or applied, "Supplier was paid before exact receiver intake")
    receiver_stock, outflow = (24, 32) if applied else (16, 0)
    exact(shop.get("stock"), {"BREAD": receiver_stock, "APPLE": 16, "BAKED_POTATO": 16, "COOKED_BEEF": 16},
          "Actual city inventory is lost, duplicated or unrelated to the one receipt")
    cash = 5000 - outflow
    number(shop.get("cash"), cash, cash); number(city["externalOutflow"], outflow, outflow)
    number(city["initialCapital"], 1_000_000, 1_000_000); number(city["externalInflow"], 0, 0)
    exact(city["publicFunds"], [{"country": 0, "amount": 995_000}], "Original public accounts changed")
    require(city["infrastructure"] == "a" * 64 and type(city["properties"]) is list and len(city["properties"]) == 1
            and city["properties"][0].get("id") == expected["destination"] and city["properties"][0].get("kind") == "SHOP",
            "Original declared city mapping was replaced")
    pending = 32 if applied and source_state != "RETIRED" else 0
    food_total, city_total = source_balance + BASE_DRIVER, cash + 995_000
    money, bread = food_total + city_total + pending, source_stock + cargo + receiver_stock - (8 if pending else 0)
    require(money == MONEY and bread == 32, "Original goods and accounts are not conserved")
    return {"source_state": source_state, "receiver_state": receiver_state, "source_stock": source_stock,
            "receiver_stock": receiver_stock, "source_balance": source_balance, "driver_balance": BASE_DRIVER,
            "shop_cash": cash, "food_total_money": food_total, "city_total_money": city_total, "external_outflow": outflow,
            "completed_deliveries": completed, "shipment_count": len(shipments),
            "pending_manifest": expected if shipments else None, "latest_ack": expected if acknowledgements else None,
            "receiver_receipt": receipt(expected) if applied else None, "pending_receiver_payment": pending,
            "accounted_money": money, "accounted_bread": bread}


def read_owner(path, owner):
    bounded(path, 8 * 1024 * 1024)
    name, root = read_nbt(path, limit=32 * 1024 * 1024, exact_types=True)
    data = tag(root, "data", 10)
    if owner == "food":
        require(tag(data, "schema", 3) == 1 and tag(data, "enabled", 1) == 1, "Original Food owner schema or activation changed")
        require(tag(data, "materialized", 9)[1] == tag(data, "native_hunters", 9)[1] == [],
                "Component evidence cannot invent a materialized or adopted native body")
        payload = parse_json(tag(data, "economy", 7).decode("utf-8")); del data["economy"]
    else:
        services = tag(data, "huntersgates_society_services", 10)
        payload = parse_json(tag(services, "citylife", 7).decode("utf-8")); del services["citylife"]
    require(type(payload) is dict, "Native primary domain is not an object")
    return payload, (name, root)


def snapshot(directory, name, row, expected, driver):
    require(type(row) is dict and set(row) == {"sha256", "live", "primary", "dirty"}, "Missing exact snapshot evidence")
    hashes = row["sha256"]
    require(type(hashes) is dict and set(hashes) == set(FILES), "Snapshot omits original native or live records")
    folder = directory / name
    require(folder.is_dir() and {path.name for path in folder.iterdir()} == set(FILES), "Unexpected original snapshot file set")
    for filename, checksum in hashes.items():
        require(type(checksum) is str and SHA.fullmatch(checksum) and file_digest(original(folder, filename)) == checksum,
                "Original snapshot hash changed: " + name + "/" + filename)
    live_food = read_json(original(folder, "live-food.json")); live_city = read_json(original(folder, "live-city.json"))
    food, food_envelope = read_owner(original(folder, "food.dat"), "food")
    city, city_envelope = read_owner(original(folder, "society.dat"), "society")
    live = economies(live_food, live_city, expected, driver); primary = economies(food, city, expected, driver)
    exact(row["live"], live, "Reported live summary differs from actual serialized domain: " + name)
    exact(row["primary"], primary, "Reported primary summary differs from original NBT: " + name)
    require(type(row["dirty"]) is dict and set(row["dirty"]) == {"food", "society"}
            and all(type(value) is bool for value in row["dirty"].values()), "Missing actual native dirty observations")
    return {"live": live, "primary": primary, "live_food": live_food, "live_city": live_city,
            "food": food, "city": city, "envelopes": (food_envelope, city_envelope), "hashes": hashes, "dirty": row["dirty"]}


def action(name, decision, verified, food=False, city=False, call="advance"):
    return {"name": name, "call": call, "decision": decision, "checkpoint_verified": verified,
            "food_changed": food, "city_changed": city}


def actions_for(phase):
    result = []
    if phase != "reservation": result.append(action("prepare_reservation", "RESERVE", True, food=True, call="admit"))
    if phase in ("receiver", "ack"): result.append(action("prepare_ready", "WAIT_FOR_SOURCE_READY_SAVE", True))
    if phase == "ack": result.append(action("prepare_receiver", "APPLY_RECEIVER", True, city=True))
    first = {"reservation": "RESERVE", "ready": "WAIT_FOR_SOURCE_READY_SAVE", "receiver": "APPLY_RECEIVER", "ack": "ACKNOWLEDGE_SOURCE"}[phase]
    repeat = {"reservation": "WAIT_FOR_ARRIVAL", "ready": "WAIT_FOR_SOURCE_READY_SAVE", "receiver": "WAIT_FOR_RECEIVER_SAVE", "ack": "WAIT_FOR_SOURCE_ACK_SAVE"}[phase]
    result.append(action("failed", first, False, phase in ("reservation", "ack"), phase == "receiver", "admit" if phase == "reservation" else "advance"))
    result.append(action("repeated", repeat, False))
    result.append({"name": "repair", "call": "visitMapped", "operational": phase == "ready",
                   "checkpoint_verified_by_readback": True, "fresh_driver_predicate_called": False, "live_domains_unchanged": True})
    if phase == "reservation": result.append(action("complete_ready", "WAIT_FOR_SOURCE_READY_SAVE", True))
    if phase in ("reservation", "ready"): result.append(action("complete_receiver", "APPLY_RECEIVER", True, city=True))
    if phase != "ack": result.append(action("complete_ack", "ACKNOWLEDGE_SOURCE", True, food=True))
    result.append(action("completed_replay", "COMPLETE", True))
    return result


def verify_failures(directory, row, before):
    permissions = row.get("permissions")
    require(type(permissions) is dict and set(permissions) == {"original", "blocked", "restored"}, "Missing original permission cycle")
    for values in permissions.values():
        require(type(values) is list and values == sorted(set(values)) and set(values) <= PERMISSIONS,
                "Malformed or duplicate POSIX permissions")
    initial = set(permissions["original"])
    require({"OWNER_READ", "OWNER_WRITE", "OWNER_EXECUTE"} <= initial
            and set(permissions["blocked"]) == initial - {"OWNER_WRITE", "GROUP_WRITE", "OTHERS_WRITE"}
            and permissions["restored"] == permissions["original"] and row.get("permissions_restored") is True,
            "Actual POSIX write denial and exact restoration are required")
    preconditions = row.get("preconditions")
    require(type(preconditions) is dict, "Missing native write preconditions")
    exact(preconditions, {"regular_original_primaries": True, "distinct_primary_files": True,
                         "both_primary_force_succeeded": True, "both_primary_reads_succeeded": True,
                         "temporary_creation_exception": "java.nio.file.AccessDeniedException",
                         "owner_sha256": {owner: before[owner + ".dat"] for owner in OWNER_FILES}},
          "Original precondition checks or actual permission canary failed")
    native_directory = text(row.get("native_directory"), 4096)
    native_path = PurePosixPath(native_directory)
    require(native_path.is_absolute() and ".." not in native_path.parts
            and native_directory.endswith("/city-food-save-failures/" + row["phase"] + "/native-data"),
            "Missing actual original isolated native directory")
    failures = row.get("native_failures")
    require(type(failures) is list and len(failures) == 2 and row.get("failed_save_attempts") == 2,
            "Exactly two actual original writer exceptions are required")
    target = row["target_owner"]; writer = "AtomicSocietySave.write" if target == "society" else "IOUtilities.atomicWrite"
    seen = set()
    for index, failure in enumerate(failures, 1):
        require(type(failure) is dict and failure.get("action") == ("failed" if index == 1 else "repeated")
                and failure.get("exception_class") == "java.nio.file.AccessDeniedException"
                and failure.get("original_native_writer") is True and failure.get("writer") == writer,
                "Missing real failed/repeated native writer exception")
        filename = text(failure.get("file"), 4096); path = PurePosixPath(filename)
        require(str(path.parent) == native_directory and filename not in seen
                and failure.get("target_primary") == native_directory + "/" + OWNER_FILES[target],
                "Exception belongs to a foreign or repeated original write")
        seen.add(filename)
        require(path.name.startswith(".hg-society-" if target == "society" else OWNER_FILES[target])
                and path.name.endswith(".tmp" if target == "society" else ".neoforge-tmp"),
                "Permission canary or substitute write is not a native save attempt")
        stack = failure.get("stack")
        require(type(stack) is list and 3 <= len(stack) <= 128, "Missing bounded actual native exception stack")
        for frame in stack: text(frame, 2048)
        require(any("java.nio.file.Files.createTempFile(" in frame for frame in stack)
                and any(("com.huntersandgates.society.AtomicSocietySave.write(" if target == "society"
                         else "net.neoforged.neoforge.common.IOUtilities.atomicWrite(") in frame for frame in stack)
                and any("net.minecraft.world.level.saveddata.SavedData." in frame
                        and ("huntersgates$atomicSocietyFile" if target == "society" else "lambda$save$") in frame for frame in stack),
                "Exception never reached the original native atomic save writer")
        for key in ("logger", "thread", "message"): text(failure.get(key), 4096)
        require(failure.get("log_file") == f"native-failure-{index}.log", "Missing original per-attempt native exception log")
        raw = bounded(original(directory, failure["log_file"]), 256 * 1024)
        require(type(failure.get("log_sha256")) is str and SHA.fullmatch(failure["log_sha256"])
                and hashlib.sha256(raw).hexdigest() == failure["log_sha256"], "Original native exception log changed")
        exact(raw.decode("utf-8").splitlines(), [failure["exception_class"] + ": " + filename, *("\tat " + frame for frame in stack)],
              "Native exception log and actual stack witness disagree")


def verify_phase(directory, phase, expected_source=None, required_os=None):
    row = read_json(original(directory, "result.json"), 2 * 1024 * 1024)
    require(row.get("schema") == 1 and type(row["schema"]) is int and row.get("status") == "passed"
            and row.get("phase") == phase and row.get("game_test") == "huntersgates:city_food_save_failure_" + phase
            and row.get("scope") == SCOPE and "failure" not in row, "Failed, substituted or wrongly scoped native component")
    marker = row.get("source_sha")
    require(type(marker) is str and (marker == "local" or SOURCE.fullmatch(marker)), "Missing native source marker")
    if expected_source is not None:
        require(marker == expected_source and marker != "local", "Local or foreign evidence cannot qualify the required source")
    require(required_os in (None, "Linux") and row.get("os") == "Linux"
            and text(row.get("java"), 128).startswith("21.")
            and row.get("filesystem_provider") == "sun.nio.fs.LinuxFileSystemProvider", "Wrong actual native provider/runtime")
    store = row.get("file_store")
    require(type(store) is dict and set(store) == {"type", "name"}, "Missing actual native file store")
    for value in store.values(): text(value, 1024)
    run, driver = exact_uuid(row.get("run")), exact_uuid(row.get("driver"))
    number(row.get("process_id"), 1)
    for key in ("started", "finished"):
        value = text(row.get(key), 128); require(value.endswith("Z"), "Native timestamp must retain UTC")
    require(datetime.fromisoformat(row["finished"].replace("Z", "+00:00")) >= datetime.fromisoformat(row["started"].replace("Z", "+00:00")),
            "Native completion precedes its own start")
    exact(row.get("owner_files"), OWNER_FILES, "Substituted native SavedData owner basename")
    target = "society" if phase == "receiver" else "food"
    require(row.get("target_owner") == target and row.get("original_owners_retained") is True
            and row.get("arrival_and_mapping_declared") is True and row.get("driver_materialization_claimed") is False,
            "Native component ownership or declared-arrival scope changed")
    number(row.get("initial_accounted_money"), MONEY, MONEY); number(row.get("initial_accounted_bread"), 32, 32)
    exact(row.get("startup_wage"), {"source_before": 1000, "driver_before": 100,
                                    "source_after": BASE_SOURCE, "driver_after": BASE_DRIVER, "amount": 2,
                                    "food_money_before": 1100, "food_money_after": 1100, "paid_until": 1200},
          "Original startup wage was omitted, duplicated or treated as new money")
    expected = manifest(row.get("manifest"))
    require(type(row.get("snapshots")) is dict and set(row["snapshots"]) == set(SNAPSHOTS), "Incomplete native failure snapshot sequence")
    views = {name: snapshot(directory, name, row["snapshots"][name], expected, driver) for name in SNAPSHOTS}
    for name, view in views.items():
        states = (NOT, NOT) if name == "baseline" else BEFORE[phase] if name == "before" else FAILED[phase] if name in ("failed", "repeated") else (FAILED[phase][0],) * 2 if name == "retried" else (PAID, PAID)
        for domain, state in zip(("live", "primary"), states):
            require((view[domain]["source_state"], view[domain]["receiver_state"]) == state, "Wrong raw native boundary: " + phase + "/" + name + "/" + domain)
        dirty = {"food": False, "society": False}
        if name in ("failed", "repeated"): dirty[target] = True
        if name == "before" and phase == "ready": dirty["food"] = True
        exact(view["dirty"], dirty, "Native dirty owner failed to retain or clear its exact retry state")
        require(view["envelopes"] == views["baseline"]["envelopes"], "An unrelated typed native owner field changed")
        for domain in ("food", "live_food"):
            for key in ("foods", "recipes", "districts", "menuOverrides", "unavailableNamespaces"):
                exact(view[domain][key], views["baseline"][domain][key], "Original Food configuration changed during failure recovery")
        for domain in ("city", "live_city"):
            context = deepcopy(view[domain]); context["externalOutflow"] = 0
            shop = context["businesses"][0]; shop["cash"] = 5000; shop["stock"]["BREAD"] = 16; shop.pop("lastFoodIntake", None)
            baseline = deepcopy(views["baseline"][domain]); baseline["businesses"][0].pop("lastFoodIntake", None)
            exact(context, baseline, "An unrelated original city domain field changed")
    for name in ("failed", "repeated"):
        for owner in OWNER_FILES:
            require(views[name]["hashes"][owner + ".dat"] == views["before"]["hashes"][owner + ".dat"],
                    "Failed native save changed an original primary")
    for name in ("repeated", "retried"):
        for filename in ("live-food.json", "live-city.json"):
            require(views[name]["hashes"][filename] == views["failed"]["hashes"][filename], "Retry repeated or changed a live domain transition")
    for owner, live in (("food", "live_food"), ("society", "live_city")):
        payload = "food" if owner == "food" else "city"
        exact(views["retried"][payload], views["failed"][live], "Repaired original primary did not catch up to its exact live payload")
        if owner != target:
            require(views["retried"]["hashes"][owner + ".dat"] == views["before"]["hashes"][owner + ".dat"], "Repair wrote the opposite original owner")
    exact(row.get("actions"), actions_for(phase), "Native calls, decisions or retry eligibility differ from the intended component")
    verify_failures(directory, row, views["before"]["hashes"])
    completed = views["completed"]["hashes"]
    exact(row.get("completed_replay"), {"unchanged": True, "owner_sha256": {owner: completed[owner + ".dat"] for owner in OWNER_FILES},
                                        "live_food_sha256": completed["live-food.json"], "live_city_sha256": completed["live-city.json"]},
          "Completed replay did not retain the exact primary and live bytes")
    for owner, filename in OWNER_FILES.items():
        require(file_digest(original(directory, "native-data/" + filename)) == completed[owner + ".dat"], "Post-replay original primary changed")
    return {"phase": phase, "status": "passed", "run": run, "driver": driver, "source_sha": marker,
            "process_id": row["process_id"], "os": row["os"], "java": row["java"], "file_store": store,
            "filesystem_provider": row["filesystem_provider"], "target_owner": target,
            "result_sha256": file_digest(directory / "result.json", 2 * 1024 * 1024), "failed_native_writes": 2,
            "snapshot_sha256": {name: view["hashes"] for name, view in views.items()},
            "completed": views["completed"]["primary"]}


def verify_xml(path):
    raw = bounded(path, 2 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected native XML declarations")
    document = ET.fromstring(raw); cases = list(document.iter("testcase"))
    expected = {"huntersgates:city_food_save_failure_" + phase for phase in PHASES}
    require(len(cases) == 4 and {case.get("name") for case in cases} == expected
            and all(case.get("classname") == "huntersgates:empty" for case in cases), "Exactly four original native save-failure cases are required")
    require(not any(list(document.iter(key)) for key in ("failure", "error", "skipped")), "A native case failed or was skipped")
    for suite in document.iter("testsuite"):
        require(all(suite.get(key, "0") == "0" for key in ("failures", "errors", "skipped", "disabled")), "Native suite is not passing")
        if suite.get("tests") is not None:
            require(suite.get("tests") == str(len(list(suite.iter("testcase")))), "Native suite count differs from original cases")
    return hashlib.sha256(raw).hexdigest()


def verify_run(root, xml, expected_source=None, required_os=None):
    if expected_source is not None:
        require(type(expected_source) is str and SOURCE.fullmatch(expected_source), "Expected source must be an exact commit SHA")
    try:
        xml_sha = verify_xml(xml)
        phases = [verify_phase(root / phase, phase, expected_source, required_os) for phase in PHASES]
        require(len({row["run"] for row in phases}) == len({row["driver"] for row in phases}) == 4,
                "Independent phase fixtures reused an original run or driver identity")
        for key in ("source_sha", "process_id", "os", "java", "file_store", "filesystem_provider"):
            require(all(row[key] == phases[0][key] for row in phases), "Native runtime/source changed across phase fixtures: " + key)
        return {"schema": 1, "status": "passed", "scope": SCOPE, "source_sha": phases[0]["source_sha"],
                "required_source": expected_source, "source_attribution": "native_report_marker_checked_against_required_commit" if expected_source else "native_report_marker_only",
                "native_cases": 4, "failed_native_writes": 8, "decoded_owner_snapshots": 48, "xml_sha256": xml_sha, "phases": phases}
    except (KeyError, TypeError, AttributeError, OSError, UnicodeError, ET.ParseError) as error:
        raise ValueError("Malformed or incomplete original save-failure artifact: " + str(error)) from error


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    parser.add_argument("--xml", type=Path, required=True)
    parser.add_argument("--source", help="Require this exact native commit marker; local diagnostics cannot satisfy it")
    parser.add_argument("--require-os", choices=("Linux",))
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    require(not args.output.exists(), "Verifier output must be new; original evidence is never overwritten")
    result = verify_run(args.root, args.xml, args.source, args.require_os)
    rendered = json.dumps(result, indent=2) + "\n"
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x", encoding="utf-8") as output: output.write(rendered)
    print(rendered, end="")


if __name__ == "__main__":
    main()
