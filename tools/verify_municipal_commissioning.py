"""Independent checks for original generated municipal startup observations.

This is a component of the complete rendered reader. Synthetic control data
tests this parser only; it is never native commissioning or rendered evidence.
"""
from __future__ import annotations

import math
import re
from uuid import UUID

from verify_city_smoke import digest, finite_vector, integer, mapping, require
from verify_modern_smoke import BLUEPRINTS

POLICY = "original_generated_municipal_commissioning_v1"
WALK_POLICY = "original_native_on_foot_movement_v1"
OPERATING = {"modern_furnished_v5_utilities", "modern_furnished_v5_utilities_material_repair",
             "modern_furnished_v5_utilities_structural_repair", "modern_furnished_v5_utilities_development"}
SUPPLIERS = {"modern_furnished_v5_utility_supplier", "modern_furnished_v5_primary_supplier"}
ITEM = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+")
MAX = 2 ** 63 - 1
REFILL_JOB_KEYS = ("id", "facility", "work", "observed_cycle", "blocks")


def uuid(value):
    require(type(value) is str and str(UUID(value)) == value, "Original municipal identity is invalid.")
    return value


def position(value):
    result = finite_vector(value, 3, "Original municipal position")
    require(all(abs(n) <= 2_000_001 for n in result), "Municipal position exceeds original world bounds.")
    return result


def flags(value, count, label):
    require(type(value) is list and len(value) == count and all(type(v) is bool for v in value), label)
    return value


def facility(value, kind, site=None):
    value = mapping(value, "Original municipal facility")
    match = re.fullmatch(r"f/(\d{1,2})/(\d)/([a-z_]{1,40})/(\d{1,2})", value.get("id", ""))
    require(match is not None and value.get("kind") == kind and match[3] == kind.lower(), "Original facility identity/kind changed.")
    actual = (integer(value.get("country"), 0, 31, "Facility country"), integer(value.get("city"), 0, 8, "Facility city"))
    require(actual == (int(match[1]), int(match[2])) and (site is None or site == actual), "Municipal source/supplier crossed sites.")
    position(value.get("entrance"))
    bounds = finite_vector(value.get("bounds"), 6, "Original facility reservation")
    require(all(type(v) is int for v in bounds) and all(bounds[i] < bounds[i + 3] for i in range(3)), "Invalid original facility bounds.")
    return value, actual


def inventory(value):
    value = mapping(value, "Observed native inventory")
    position(value.get("position"))
    require(type(value.get("loaded")) is bool, "Native inventory loading was not observed.")
    if not value["loaded"]:
        require("items" not in value and "burn_time" not in value, "An unloaded native owner supplied fabricated inventory.")
        return value
    require(ITEM.fullmatch(value.get("block", "")) is not None and type(value.get("ticking")) is bool, "Native inventory block/ticking observation is missing.")
    items = value.get("items", [])
    require(type(items) is list and len(items) <= 27, "Native inventory exceeds its real slot bound.")
    seen = set()
    for item in items:
        item = mapping(item, "Native item stack")
        slot = integer(item.get("slot"), 0, 2 if value["block"] == "minecraft:furnace" else 26, "Native inventory slot")
        require(slot not in seen and ITEM.fullmatch(item.get("item", "")) is not None, "Duplicate slot or invalid native item.")
        seen.add(slot)
        integer(item.get("count"), 1, 64, "Native stack count")
        integer(item.get("damage"), 0, 10000, "Native tool damage")
        require(type(item.get("plain")) is bool, "Native item component ownership was not observed.")
    if "burn_time" in value:
        require(value["block"] == "minecraft:furnace" and type(value.get("lit")) is bool, "Fuel time belongs to an actual native furnace.")
        integer(value["burn_time"], 0, 32767, "Native remaining burn time")
        integer(value.get("cook_time"), 0, 32767, "Native recipe progress")
    return value


def mask(value):
    require(type(value) is str and re.fullmatch(r"0|[1-9][0-9]{0,18}", value) is not None, "Saved depletion must be an exact bounded integer string.")
    result = int(value)
    require(0 <= result <= MAX, "Saved depletion exceeds the original63 cells.")
    return result


def snapshot(value, cohort, operators, residences):
    value = mapping(value, "Original native municipal observation")
    integer(value.get("game_tick"), 0, MAX, "Native game tick")
    integer(value.get("day_tick"), 0, MAX, "Native day tick")
    integer(value.get("cycle"), 0, MAX, "Existing Society cycle")
    integer(value.get("last_simulation_tick"), 0, value["game_tick"], "Existing Society last simulation tick")
    integer(value.get("initial_world_day"), 0, MAX, "Original native world day")
    require(value.get("world_age_initialized") is True, "Original native Society world age is not initialized.")
    require(value.get("do_daylight_cycle") is False and value.get("mob_griefing") is True,
            "Original commissioning did not retain its declared frozen daylight and native mining permission.")
    for key in ("source_ready", "supplier_ready"):
        require(type(value.get(key)) is bool, "Original commissioning readiness is missing.")
    for key in ("source_stock", "supplier_stock", "filter"):
        inventory(value.get(key))
    furnaces = value.get("furnaces")
    require(type(furnaces) is list and len(furnaces) == 3, "All three original native banks must be observed.")
    for index, bank in enumerate(furnaces):
        inventory(bank)
        require(bank.get("bank") == index and type(bank.get("bank")) is int, "Native furnace bank identity changed.")
        source = cohort["source"]
        require(bank["position"] == [source["bounds"][0] + 16 + 2 * index, source["entrance"][1], source["bounds"][2] + 17], "A furnace observation moved outside its exact authored bank.")
    generation = mapping(value.get("generation"), "Current native cogeneration")
    require(type(generation.get("loaded")) is bool, "Current native ticking was not observed.")
    for key in ("intact_mask", "burning_mask", "active_mask"):
        integer(generation.get(key), 0, 7, key)
    require(generation["active_mask"] == (generation["intact_mask"] & generation["burning_mask"] if generation["loaded"] else 0), "Generation exceeded intact native burning banks.")
    if generation["loaded"]:
        observed = sum(1 << bank["bank"] for bank in furnaces if bank.get("loaded") is True and bank.get("ticking") is True and bank.get("lit") is True and bank.get("burn_time", 0) > 0)
        require(observed == generation["burning_mask"], "Reported native burning mask disagrees with original block entities.")
    for key in ("clean", "waste"):
        require(type(value.get(key)) is list and len(value[key]) == 5, "All five native water vessels must be observed.")
        for level in value[key]:
            integer(level, -1, 3, "Native cauldron level or explicit unloaded marker")
    loaded = flags(value.get("yard_loaded_cells"), 63, "Every original yard cell needs a loaded observation.")
    cells = flags(value.get("yard_original_cells"), 63, "Every original finite yard cell needs a physical observation.")
    depleted = mask(value.get("depletion_mask"))
    require(all(not cells[i] for i in range(63) if loaded[i] and depleted & (1 << i)), "A saved exhausted resource cell regenerated.")
    flags(value.get("reserve_loaded_cells"), 6, "Every original reserve-water cell needs a loaded observation.")
    flags(value.get("reserve_source_cells"), 6, "Every original reserve-water cell needs a physical observation.")
    workers = value.get("workers")
    require(type(workers) is list and len(workers) <= 8, "Municipal worker observation is unbounded.")
    seen = set()
    for worker in workers:
        worker = mapping(worker, "Original municipal employee")
        identity = uuid(worker.get("id"))
        require(identity in operators and identity not in seen and worker.get("home") in residences
                and worker.get("employer") == cohort["supplier"]["id"], "Municipal employee identity/home/employer was substituted.")
        seen.add(identity)
        integer(worker.get("gold"), 0, MAX, "Original worker balance")
        integer(worker.get("health"), 0, 20, "Original worker health")
        for key in ("last_routine_slot", "last_paid_cycle"):
            integer(worker.get(key), -1, MAX, "Original worker clock")
        if worker.get("trip"):
            uuid(worker["trip"])
        body = mapping(worker.get("body"), "Original native worker body")
        if body:
            require(body.get("uuid") == identity and type(body.get("alive")) is bool, "Native body does not belong to the original employee.")
            integer(body.get("entity_id"), 0, 2 ** 31 - 1, "Native entity identity")
            position(body.get("position"))
    accounts = mapping(value.get("accounts"), "Original municipal accounts")
    for key in ("treasury", "supplier_cash", "supplier_sales", "supplier_wages", "total_gold", "initial_capital", "external_inflow", "external_outflow"):
        integer(accounts.get(key), 0, MAX, key)
    require(accounts["total_gold"] == accounts["initial_capital"] + accounts["external_inflow"] - accounts["external_outflow"], "Original municipal gold is not conserved.")
    for key in ("shop", "hospital"):
        utility = mapping(value.get(key), "Live municipal service allocation")
        require(utility.get("facility") == cohort[key]["id"], "Live allocation belongs to another consumer.")
        for resource, upper in (("power", 24), ("water", 15)):
            require(type(utility.get(resource + "_available")) is bool, "Live service availability was not observed.")
            capacity = integer(utility.get(resource + "_capacity"), -1, upper, "Observed source capacity")
            allocated = integer(utility.get(resource + "_allocated"), 0, upper, "Observed allocation")
            require(allocated <= max(0, capacity), "Allocation exceeds its observed finite source.")
            if utility[resource + "_available"]:
                require(utility.get(resource) == "SUPPLIED" and capacity > 0, "A failed or unobserved consumer was labelled supplied.")
                require(generation["loaded"] and generation["active_mask"] > 0, "A live consumer was supplied from unloaded or idle generation.")
                if resource == "power":
                    require(capacity == 8 * generation["active_mask"].bit_count(), "Reported source capacity is not its actual native bank capacity.")
    return value


def native_carrier(observation, identity):
    return any(worker["id"] == identity and worker["body"].get("uuid") == identity and worker["body"].get("alive") is True
               for worker in observation["workers"])


def refill_schedule(value, cohort, entry, latest):
    schedule = mapping(value.get("refill_schedule"), "Original native refill eligibility observation")
    require(schedule.get("policy") == "native_society_refill_eligibility_v2"
            and schedule.get("native_cycle_ticks") == 24000 and schedule.get("stall_timeout_millis") == 240000,
            "Original native refill cadence or wall stall limit changed.")
    start = integer(schedule.get("entry_tick"), entry["game_tick"], latest["game_tick"], "Actual first refill schedule sample")
    deadline = integer(schedule.get("deadline_tick"), start + 24000, start + 24000, "Frozen refill native deadline")
    eligible = integer(schedule.get("eligible_tick"), start, min(deadline, latest["game_tick"]), "Observed refill eligibility tick")
    first_jobs = integer(schedule.get("first_jobs_tick"), start, eligible, "First original pending refill jobs")
    jobs = schedule.get("original_jobs")
    require(type(jobs) is list and 1 <= len(jobs) <= 5, "Original pending refill identities are absent or unbounded.")
    source = cohort["source"]
    cisterns = {(source["bounds"][0] + x, source["entrance"][1], source["bounds"][2] + 16) for x in (8, 10, 12, 14, 22)}
    ids, cells = set(), set()
    for job in jobs:
        job = mapping(job, "Original pending native refill")
        identity = uuid(job.get("id"))
        require(identity not in ids and job.get("facility") == source["id"] and job.get("work") == "WATER_REFILL",
                "Pending refill was replaced or moved to a different original owner.")
        ids.add(identity)
        integer(job.get("observed_cycle"), 0, MAX, "Original immutable refill maturity cycle")
        blocks = job.get("blocks")
        require(type(blocks) is list and len(blocks) == 1, "Native refill no longer owns exactly one original cistern.")
        block = mapping(blocks[0], "Original refill cistern")
        point = tuple(position(block.get("position")))
        require(point in cisterns and point not in cells and block.get("block") == "minecraft:water_cauldron"
                and block.get("properties") == {"level": "3"}, "Refill moved outside its original authored clean cistern.")
        cells.add(point)
    job_ids = [job["id"] for job in jobs]
    progress = schedule.get("progress")
    require(type(progress) is list and 1 <= len(progress) <= 1203, "Native refill progress is absent or unbounded.")
    require(progress[0].get("game_tick") == start and progress[0].get("wall_elapsed_millis") == 0
            and progress[-1].get("game_tick") == eligible, "Refill schedule entry or completion was refreshed or omitted.")
    previous, previous_wall, latched = entry, 0, False
    for index, sample in enumerate(progress):
        sample = mapping(sample, "Original native schedule sample")
        tick = integer(sample.get("game_tick"), start, deadline, "Observed native refill tick")
        day = integer(sample.get("day_tick"), 0, MAX, "Observed native day tick")
        cycle = integer(sample.get("cycle"), previous["cycle"], MAX, "Existing native Society cycle")
        last = integer(sample.get("last_simulation_tick"), 0, tick, "Existing native cycle entry")
        wall = integer(sample.get("wall_elapsed_millis"), previous_wall, 4500000, "Native wait elapsed wall time")
        require(sample.get("entry_tick") == start and sample.get("deadline_tick") == deadline,
                "Finding work or progress refreshed the original refill bound.")
        require(tick >= previous["game_tick"] and day == entry["day_tick"] and sample.get("do_daylight_cycle") is False
                and sample.get("mob_griefing") is True
                and sample.get("world_age_initialized") is True and sample.get("initial_world_day") == entry["initial_world_day"],
                "Original native game clock, frozen day, world age or declared mining permission changed.")
        if cycle == previous["cycle"]:
            require(last == previous["last_simulation_tick"], "Native cycle entry was refreshed without a real Society cycle.")
        else:
            require(last - previous["last_simulation_tick"] >= 24000 * (cycle - previous["cycle"])
                    and last >= previous["game_tick"], "Refill maturity bypassed the original native Society cadence.")
        if index:
            require(tick > previous["game_tick"] or sample.get("job_ids") != previous.get("job_ids"), "Duplicate native progress refreshed a stall timer.")
        present = sample.get("job_ids")
        require("jobs" not in sample and type(present) is list and present == (job_ids if tick >= first_jobs else []),
                "Original pending job references changed during native waiting or mixed inline identities.")
        if present and not latched:
            require(tick == first_jobs and all(job["observed_cycle"] <= cycle for job in jobs), "Pending job observation was backdated or belongs to a future cycle.")
            latched = True
        matured = bool(present) and all(cycle > job["observed_cycle"] for job in jobs)
        require(matured == (index == len(progress) - 1), "Eligibility was bypassed or an already eligible wait was prolonged.")
        previous, previous_wall = sample, wall
    require(latched, "No original pending jobs were observed before eligibility.")
    return {job["id"]: job for job in jobs}, eligible


def validate(result):
    require(result.get("status") == "passed" and result.get("error") is None, "Failed or diagnostic startup cannot qualify a complete rendered run.")
    value = mapping(result.get("municipal_commissioning"), "Generated municipal commissioning")
    require(value.get("schema") == 1 and type(value.get("schema")) is int and value.get("policy") == POLICY, "Missing original generated commissioning policy.")
    require(value.get("infrastructure") == result.get("world", {}).get("identities", {}).get("facilities"), "Commissioning changed the frozen generated plan.")
    digest(value["infrastructure"], "Original infrastructure identity")
    cohort = {}
    cohort["source"], site = facility(value.get("source"), "GOVERNMENT")
    for key, kind in (("supplier", "WORKSHOP"), ("shop", "SUPERMARKET"), ("hospital", "HOSPITAL")):
        cohort[key], _ = facility(value.get(key), kind, site)
    require(all(cohort[key].get("policy") in OPERATING for key in ("source", "shop", "hospital"))
            and cohort["supplier"].get("policy") in SUPPLIERS, "Legacy or substituted reservations cannot stand in for generated operating owners.")
    homes = value.get("residences")
    require(type(homes) is list and 1 <= len(homes) <= 3, "Original inhabited residence reservations are missing.")
    residences = set()
    for home in homes:
        require(home.get("kind") in {"HOUSE", "APARTMENT"}, "Municipal workers require original inhabited residences.")
        home, _ = facility(home, home["kind"], site)
        require(home["id"] not in residences and (home["kind"] != "HOUSE" or home["id"].endswith("/1")), "Duplicate or uninhabited workforce residence.")
        residences.add(home["id"])
    residents, operators = value.get("original_residents"), value.get("original_operators")
    require(type(residents) is list and 1 <= len(residents) <= 64 and len(set(residents)) == len(residents), "Original residents are missing or duplicated.")
    require(type(operators) is list and 1 <= len(operators) <= 8 and len(set(operators)) == len(operators) and set(operators) <= set(residents), "Original workforce was substituted.")
    for identity in residents:
        uuid(identity)
    for key, count in (("yard_positions", 63), ("reserve_positions", 6)):
        positions = value.get(key)
        require(type(positions) is list and len(positions) == count, "Original resource positions are missing.")
        for point in positions:
            position(point)
        require(len({tuple(point) for point in positions}) == count, "Original resource positions are duplicated.")
    bounds, ground = cohort["supplier"]["bounds"], cohort["supplier"]["entrance"][1] - 1
    expected_yard = [[bounds[0] + 16 + i, ground + 1, bounds[2] + 11 + 4 * row] for row in range(4) for i in range(12)]
    expected_yard += [[bounds[0] + 16 + i, ground + 1, bounds[2] + 27] for i in range(7)]
    expected_yard += [[bounds[0] + 20 + i, ground + 1, bounds[2] + 25] for i in range(8)]
    expected_reserve = [[bounds[0] + x, ground - 1, bounds[2] + z] for z in (16, 18) for x in (7, 9, 11)]
    require(value["yard_positions"] == expected_yard and value["reserve_positions"] == expected_reserve, "Finite resources moved away from their exact original authored cells.")
    entry = snapshot(value.get("entry"), cohort, set(operators), residences)
    def read(observation):
        observed = snapshot(observation, cohort, set(operators), residences)
        require(observed["day_tick"] == entry["day_tick"], "Original frozen daylight clock changed after the cold observation.")
        return observed
    latest = read(value.get("latest"))
    require(entry["source_ready"] and entry["supplier_ready"] and entry["clean"] == [0] * 5 and entry["waste"] == [0] * 5
            and mask(entry["depletion_mask"]) == 0 and all(entry["yard_loaded_cells"]) and all(entry["yard_original_cells"])
            and all(entry["reserve_loaded_cells"]) and all(entry["reserve_source_cells"]), "Cold startup requires fully observed original dry tanks and untouched finite resources.")
    for key in ("source_owner", "supplier_owner"):
        owner = mapping(entry.get(key), "Original public equipment owner")
        require(owner.get("kind") == "PUBLIC" and owner.get("locked") is False and owner.get("renter") == "", "Private or leased stock cannot bootstrap a public plant.")
    for bank in entry["furnaces"]:
        require(bank.get("loaded") is True and bank.get("block") == "minecraft:furnace" and bank.get("items") == [] and bank.get("burn_time") == 0 and bank.get("lit") is False, "Fresh furnace inventory or burn time was fabricated before observation.")
    for key in ("source_stock", "filter"):
        require(entry[key].get("loaded") is True and entry[key].get("block") == "minecraft:barrel" and entry[key].get("items") == [], "Cold civic stock/filter was prefilled or unobserved.")
    stock = entry["supplier_stock"]
    require(stock.get("loaded") is True and stock.get("block") == "minecraft:barrel" and stock.get("items") == [
        {"slot": 0, "item": "minecraft:iron_pickaxe", "count": 1, "damage": 0, "plain": True}], "Only the original once-issued plain pickaxe may exist in cold supplier inventory.")
    require(all(owner.get("metadata") == [] for owner in [*entry["furnaces"], entry["source_stock"], entry["filter"], stock]), "Cold original equipment has foreign metadata.")
    require(value.get("sample_interval_ticks") == 20 and value.get("retained_limit") == 32, "Native observation bounds changed.")
    observations = value.get("observations")
    require(type(observations) is list and 1 <= len(observations) <= 32, "Bounded original progress observations are missing.")
    integer(value.get("observations_total"), len(observations), MAX, "Native observation count")
    previous = -1
    for observation in observations:
        read(observation)
        require(previous <= observation["game_tick"] <= latest["game_tick"], "Observed native time moved backwards.")
        previous = observation["game_tick"]
    witnesses = mapping(value.get("witnesses"), "Native custody and production witnesses")
    required = {"finite_extraction", "input_carry", "fuel_carry", "refill_carry", "native_burn", "filled_cistern"}
    require(set(witnesses) == required, "Status alone cannot prove original native mining, custody, burning and refill.")
    for witness in witnesses.values():
        read(witness)
        require(entry["game_tick"] <= witness["game_tick"] <= latest["game_tick"], "Native operation precedes its original cold observation.")
        require(mask(witness["depletion_mask"]) & ~mask(latest["depletion_mask"]) == 0, "Saved finite depletion was reversed.")
    extraction = witnesses["finite_extraction"]
    require(extraction.get("mob_griefing") is True and any(mask(extraction["depletion_mask"]) & (1 << i) and extraction["yard_loaded_cells"][i]
                and not extraction["yard_original_cells"][i] for i in range(63)),
            "Finite startup extraction requires native mining permission, original saved depletion and a loaded physical cell.")
    for key, work in (("input_carry", "INPUT"), ("fuel_carry", "FUEL")):
        witness = witnesses[key]
        jobs = witness.get("plant_jobs")
        require(type(jobs) is list and len(jobs) == 1, "Original plant custody is absent or duplicated.")
        job = jobs[0]
        require(job.get("facility") == cohort["source"]["id"] and job.get("supplier") == cohort["supplier"]["id"]
                and job.get("work") == work and job.get("phase") == "CARRY" and job.get("worker") in operators
                and native_carrier(witness, job["worker"]), "Original source material has no actual living native carrier.")
        integer(job.get("bank"), 0, 2, "Original furnace destination")
        integer(job.get("count"), 1, 1 if work == "FUEL" else 8, "Original finite carried batch")
        spans = {"minecraft:oak_log": range(48, 55), "minecraft:cobblestone": range(55, 63), "minecraft:raw_iron": range(12, 24), "minecraft:raw_copper": range(24, 36), "minecraft:coal": range(36, 48)}
        require(job.get("item") in spans and (work != "FUEL" or job["item"] == "minecraft:coal"), "Cold input/fuel does not come from an original finite yard resource.")
        require(any(mask(witness["depletion_mask"]) & (1 << i) for i in spans[job["item"]]), "Carried material has no original finite extraction receipt.")
    refill = witnesses["refill_carry"]
    require(any(job.get("work") == "WATER_REFILL" and job.get("cargo", {}).get("item") == "minecraft:water_bucket"
                and job["cargo"].get("supplier") == cohort["supplier"]["id"] and job["cargo"].get("carrier") == job.get("worker")
                and native_carrier(refill, job["worker"]) for job in refill.get("repair_jobs", [])), "Refill has no original living worker carrying its actual water bucket.")
    require(any(loaded and not intact for loaded, intact in zip(refill["reserve_loaded_cells"], refill["reserve_source_cells"])), "Unloaded reserve cells cannot prove finite water extraction.")
    pending, eligible_tick = refill_schedule(value, cohort, entry, latest)
    require(refill["game_tick"] >= eligible_tick and any(job.get("id") in pending
            and {key: job.get(key) for key in REFILL_JOB_KEYS} == pending[job["id"]]
            and refill["cycle"] > job["observed_cycle"] and job.get("cargo", {}).get("item") == "minecraft:water_bucket"
            and job["cargo"].get("supplier") == cohort["supplier"]["id"] and job["cargo"].get("carrier") == job.get("worker")
            and native_carrier(refill, job["worker"]) for job in refill.get("repair_jobs", [])),
            "Physical refill custody did not follow eligibility of the exact original pending job.")
    burn = witnesses["native_burn"]
    require(any(bank.get("loaded") is True and bank.get("ticking") is True and bank.get("lit") is True and bank.get("burn_time", 0) > 0 for bank in burn["furnaces"]), "A lit block without native ticking BurnTime cannot prove generation.")
    require(sum(max(0, n) for n in witnesses["filled_cistern"]["clean"]) >= 3, "No original civic cistern was actually filled.")
    movement = mapping(value.get("native_worker_movement"), "Original native worker movement")
    walked = False
    for identity, track in movement.items():
        require(identity in operators, "Movement belongs to a substituted employee.")
        require(track.get("policy") == WALK_POLICY, "Missing original on-foot movement observation policy.")
        samples = track.get("samples")
        require(type(samples) is list and 0 <= len(samples) <= 16, "Native body movement samples are unbounded.")
        observed_distance = 0
        for sample in samples:
            integer(sample.get("entity_id"), 0, 2 ** 31 - 1, "Original movement body")
            integer(sample.get("game_tick"), entry["game_tick"], latest["game_tick"], "Original movement tick")
            require(sample.get("uuid") == identity and sample.get("passenger") is False and sample.get("vehicle") == ""
                    and sample.get("entity_ticking") is True, "A passenger, cold body, or substituted actor cannot prove an original on-foot walk.")
            integer(sample.get("native_ticks"), 0, 2 ** 31 - 1, "Original movement native body tick")
            integer(sample.get("on_foot_segment"), 1, 2 ** 31 - 1, "Original continuous on-foot segment")
            position(sample.get("position"))
        for before, after in zip(samples, samples[1:]):
            require(integer(after.get("game_tick"), 0, MAX, "Movement tick") > integer(before.get("game_tick"), 0, MAX, "Movement tick"), "Movement did not use advancing native ticks.")
            require(before["entity_id"] == after["entity_id"], "A retained movement witness switched native body identities.")
            require(after["native_ticks"] > before["native_ticks"] and before["on_foot_segment"] == after["on_foot_segment"],
                    "An on-foot walk cannot bridge native tick loss, riding, or alighting.")
            observed_distance += math.dist(before["position"], after["position"])
        require(type(track.get("distance")) in (int, float) and math.isfinite(track["distance"]), "Native movement distance is invalid.")
        require(type(track.get("witness_completed")) is bool and type(track.get("witness_distance")) in (int, float)
                and math.isfinite(track["witness_distance"]), "Immutable native movement witness is missing.")
        if track["witness_completed"]:
            require(observed_distance > 4 and math.isclose(track["witness_distance"], observed_distance, rel_tol=1e-9, abs_tol=1e-6)
                    and track["distance"] + 1e-6 >= observed_distance, "Retained coordinates do not prove the claimed original native walk.")
            walked = True
    require(walked, "Loaded chunks or observer relocation cannot substitute for original native worker movement.")
    require(latest["accounts"]["supplier_sales"] > entry["accounts"]["supplier_sales"], "Observed material deliveries never paid the original supplier.")
    readiness = value.get("readiness")
    require(type(readiness) is list and [r.get("phase") for r in readiness] == ["initial generated startup", "before grocery", "before medical"], "Original initial and paid-service readiness observations are missing.")
    for ready in readiness:
        read(ready.get("observation"))
        require(all(ready["observation"][consumer][resource + "_available"] for consumer in ("shop", "hospital") for resource in ("power", "water")), "Source-side readiness did not provide live consumer allocations.")
    services = mapping(value.get("services"), "Original paid municipal services")
    require(set(services) == {"grocery", "medical"}, "Actual grocery and medical transactions are both required.")
    customer = None
    for name, consumer in (("grocery", "shop"), ("medical", "hospital")):
        service = mapping(services[name], "Actual municipal service transaction")
        require(service.get("facility") == cohort[consumer]["id"] and service.get("counter_access") is True, "Actual service was not observed at its original admitted counter.")
        before, after = mapping(service.get("before"), "Original customer before"), mapping(service.get("after"), "Original customer after")
        identity = uuid(before.get("uuid"))
        require(after.get("uuid") == identity and (customer is None or identity == customer), "The paid customer changed.")
        customer = identity
        for observation in (before, after):
            require(observation.get("alive") is True and observation.get("spectator") is False, "The actual paid customer was not a living survival customer.")
            require(all(observation.get(key) is False for key in ("observer_guard_active", "entity_invulnerable", "ability_invulnerable")),
                    "Actual paid services require an unprotected native customer; passive observer isolation cannot qualify treatment.")
            integer(observation.get("gold"), 0, MAX, "Actual customer balance")
            integer(observation.get("bread"), 0, 2304, "Actual customer bread")
            position(observation.get("position"))
        require(integer(after.get("game_tick"), 0, MAX, "Service exit tick") >= integer(before.get("game_tick"), 0, MAX, "Service entry tick"), "Paid service rewound its original clock.")
        for key in ("utilities_before", "utilities_after"):
            read(service.get(key))
        for customer_key, utility_key in (("before", "utilities_before"), ("after", "utilities_after")):
            native, observation = service[customer_key], service[utility_key]
            observer = mapping(observation.get("observer"), "Original counter observer")
            require(native["game_tick"] == observation["game_tick"] and observer.get("uuid") == native["uuid"]
                    and observer.get("position") == native["position"] and observer.get("spectator") is False,
                    "Earlier or differently positioned utility observations cannot qualify an actual counter transaction.")
        require(all(service["utilities_before"][consumer][resource + "_available"] for resource in ("power", "water")), "Utility availability was not rechecked at the actual paid counter.")
        if name == "grocery":
            require(after["bread"] == before["bread"] + 1 and before["gold"] - after["gold"] == 4, "The original one-bread purchase did not deliver exactly one item for four native gold.")
        else:
            require(before["gold"] - after["gold"] == 40 and after.get("health") == after.get("max_health")
                    and after.get("health") > before.get("health", float("inf")), "The original native medical action did not heal and settle exactly40 gold.")
    validate_lamps(result)
    return {"generated_municipal_commissioning": True, "original_municipal_operators": len(operators), "paid_municipal_services": 2}


def validate_lamps(result):
    identity = result.get("services", {}).get("purchased_property")
    scan = mapping(result.get("facilities", {}).get(identity), "Original purchased residential scan")
    require(scan.get("kind") == "PENTHOUSE" and scan.get("normalization") == "exact_authored_v5_residential_lit_only", "Residential comparison must preserve the exact v5 lamp-only scope.")
    bounds, entrance = scan.get("bounds"), scan.get("entrance")
    finite_vector(bounds, 6, "Original residence bounds")
    position(entrance)
    blueprint = BLUEPRINTS["PENTHOUSE"]
    width, depth = blueprint["footprint_blocks"]
    expected = {(bounds[0] + x, entrance[1] - 1 + h, bounds[2] + z)
                for h in range(4, blueprint["floors"] * 5, 5)
                for x in range(4, width - 3, 8) for z in range(4, depth - 3, 8)}
    history = scan.get("lamp_state_history")
    require(type(history) is list and [sample.get("stage") for sample in history] == ["showcase", "reopened"], "Original raw actual-view showcase/reopened lamp evidence is missing.")
    canonical = digest(scan.get("canonical_sha256"), "Exact non-LIT residence hash")
    previous_tick, previous_raw, previous_lit = -1, None, None
    for sample in history:
        digest(sample.get("raw_sha256"), "Original whole-BlockState hash")
        require(sample.get("canonical_sha256") == scan["canonical_sha256"], "A non-LIT block or property changed across the original residence observations.")
        light = mapping(sample.get("lamps"), "Actual authored lamp state")
        require(light.get("facility") == identity and light.get("policy") in OPERATING and light.get("matches_live_supply") is True, "Lamp state belongs to a different policy/facility or did not agree with live supply.")
        observer = mapping(light.get("observer"), "Actual residential viewpoint observer")
        viewpoint = [(bounds[0] + bounds[3]) / 2, entrance[1] - 1 + max(24, blueprint["floors"] * 5 + 12), bounds[2] - 26]
        require(observer.get("uuid") == result["municipal_commissioning"]["services"]["grocery"]["before"]["uuid"]
                and observer.get("spectator") is True and math.dist(position(observer.get("position")), viewpoint) < 2,
                "Residential lamps were not observed at the original customer's actual showcase view.")
        tick = integer(light.get("game_tick"), 0, MAX, "Native lamp observation tick")
        since = integer(light.get("settling_since"), 0, tick, "Original settling entry")
        require(tick - since >= 40 and tick >= previous_tick, "Authored lamps were not allowed their ordinary bounded native settling.")
        previous_tick = tick
        require(type(light.get("power_available")) is bool and light["power_available"] == (light.get("power") == "SUPPLIED"), "Lamp supply status is inconsistent.")
        cells = light.get("cells")
        require(type(cells) is list and len(cells) == len(expected), "An exact authored residential lamp was omitted or added.")
        seen, lit = set(), {}
        for cell in cells:
            point = tuple(position(cell.get("position")))
            require(point in expected and point not in seen and cell.get("block") == "minecraft:redstone_lamp", "Lamp-only normalization widened to another cell or block.")
            require(type(cell.get("lit")) is bool and type(cell.get("native_signal")) is bool
                    and cell["lit"] == (light["power_available"] or cell["native_signal"]), "Observed authored lamp does not follow its live grid/native redstone signal.")
            seen.add(point);lit[point] = cell["lit"]
        if previous_raw is not None:
            require((previous_raw == sample["raw_sha256"]) == (previous_lit == lit), "Raw whole-state hashes changed without an observed authored LIT change.")
        previous_raw, previous_lit = sample["raw_sha256"], lit
    require(scan.get("sha256") == history[-1]["raw_sha256"], "The final raw residential hash was replaced or discarded.")
