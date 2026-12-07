"""Strict three-process evidence for one recorded door/support repair on the original authored street.

This reader does not certify generated-world startup, crash atomicity, upstream
materials or continuity of the intentionally transient native civilian body.
"""
from __future__ import annotations
import argparse
import json
import math
from pathlib import Path
import re
from verify_development_restart import (ROOT, SHA, bounded, digest, exact_uuid,
                                        hashes, integer, require,
                                        verify_manifest as development_manifest)

STAGES = ("cargo", "support", "complete")
OBSERVER_PROPERTIES = ["-Dhuntersgates.developmentRestart=false",
                       "-Dhuntersgates.workshopRestart=false", "-Dhuntersgates.repairRestart=true"]
BASE_KEYS = ("money", "treasury", "supplier_value", "stock_value", "sales", "worker_gold", "wages",
             "last_paid_cycle", "wage", "transport_settlement", "external_inflow", "external_outflow")
EVENTS = ("published", "pickup", "booked", "arrived", "delivered", "support_paid", "door_paid")


def number(row: dict, name: str, minimum: float, maximum: float) -> float:
    value = row.get(name)
    require(type(value) in (int, float) and math.isfinite(value) and minimum <= value <= maximum,
            "Invalid native movement observation: " + name)
    return value


def verify_manifest(path: Path, repository: Path | None = None) -> dict:
    result = development_manifest(path, repository)
    row = json.loads(bounded(path, 16 * 1024 * 1024))
    source = row["source_files"]; compiled = row["compiled_files"]
    for suffix in ("NativeSocietyRepairRestartGameTests.java", "RepairRestartServer.java",
                   "NativeSocietyMunicipalJourneyGameTests.java", "CityReconstruction.java",
                   "CityRepairCrew.java", "CityRepairProcurement.java", "MunicipalRepairSelection.java",
                   "MunicipalRepairUnit.java", "MunicipalRepairSupply.java", "CityLifeState.java",
                   "RoadConstructionSavedData.java", "RoadConstructionServer.java", "CityWalking.java",
                   "run_repair_restart.py", "verify_repair_restart.py", "test_repair_restart_evidence.py"):
        require(any(key.endswith("/" + suffix) for key in source), "Repair source manifest omits " + suffix)
    for suffix in ("NativeSocietyRepairRestartGameTests.class", "RepairRestartServer.class"):
        require(any(key.endswith("/" + suffix) for key in compiled), "Repair native observer was not compiled: " + suffix)
    return result


def positions(rows: object, label: str) -> list:
    require(type(rows) is list and len(rows) == 3, "Three exact original cells are required: " + label)
    result = []
    for row in rows:
        require(type(row) is dict and set(row) == {"position", "block", "properties"}, "Malformed native cell: " + label)
        p = row["position"]
        require(type(p) is list and len(p) == 3 and all(type(n) is int and -30_000_000 <= n <= 30_000_000 for n in p),
                "Invalid native cell coordinate")
        require(type(row["block"]) is str and type(row["properties"]) is dict
                and all(type(k) is str and type(v) is str for k, v in row["properties"].items()), "Invalid original native block state")
        result.append(p)
    x, y, z = result[0]
    require(result == [[x, y, z], [x, y + 1, z], [x, y - 1, z]], "Original lower/upper/support order or exact dependency changed")
    return result


def native_cells(receipt: dict, cut: str) -> None:
    original = receipt.get("original_records"); actual = receipt.get("native_cells")
    require(positions(original, "immutable records") == positions(actual, "native cells"), "Native cells changed their original recorded positions")
    require([row["block"] for row in original] == ["minecraft:iron_door", "minecraft:iron_door", "minecraft:smooth_quartz"],
            "The declared native doorway or finite floor input changed")
    require(original[2]["properties"] == {}, "The original full quartz support has no alternate slab quantity")
    lower, upper = original[0]["properties"], original[1]["properties"]
    require(set(lower) == set(upper) == {"facing", "half", "hinge", "open", "powered"}
            and lower["facing"] == upper["facing"] == "north" and lower["hinge"] == upper["hinge"] == "left"
            and lower["half"] == "lower" and upper["half"] == "upper"
            and all(p[key] in ("true", "false") for p in (lower, upper) for key in ("open", "powered")),
            "The actual original template door pair is not preserved")
    for index, cell in enumerate(actual):
        present = cut == "complete" or cut == "support" and index == 2
        if not present:
            require(cell["block"] == "minecraft:air" and cell["properties"] == {}, "A checkpoint cannot hide early completion or a foreign fragment")
        elif index == 2:
            require(cell == original[index], "The paid support must be exactly the original native full block")
        else:
            require(cell["block"] == original[index]["block"] and set(cell["properties"]) == set(original[index]["properties"]), "Missing original native door half")
            require(all(cell["properties"][key] == value for key, value in original[index]["properties"].items() if key not in ("open", "powered"))
                    and all(cell["properties"][key] in ("true", "false") for key in ("open", "powered")), "A mismatched fixed door property cannot qualify")


def financial_state(row: dict, baseline: dict, delivered: bool, fees: int, cycle: int) -> None:
    require(type(baseline) is dict and set(baseline) == set(BASE_KEYS), "Missing exact initial financial boundary")
    for name in BASE_KEYS:
        integer(baseline, name, -1 if name == "last_paid_cycle" else 0, 2**63 - 1)
    integer(baseline, "worker_gold", 0, 0); integer(baseline, "wage", 45, 45)
    require(baseline["money"] > 0 and baseline["last_paid_cycle"] < cycle, "Initial finite money or unpaid work cycle is invalid")
    for name in BASE_KEYS:
        if name != "wage": integer(row, name, -1 if name == "last_paid_cycle" else 0, 2**63 - 1)
    price = 12 if delivered else 0
    settlement = row["transport_settlement"] - baseline["transport_settlement"]
    require(row["money"] == baseline["money"]
            and row["treasury"] == baseline["treasury"] + row["stock_value"] - baseline["stock_value"] - price - fees + settlement
            and row["supplier_value"] == baseline["supplier_value"] + price + fees
            and row["sales"] == baseline["sales"] + price
            and row["external_inflow"] == baseline["external_inflow"] + settlement
            and row["external_outflow"] == baseline["external_outflow"], "Material, labor, original stock or fare accounting does not conserve the actual ledgers")
    wage = 45 if fees else 0
    require(row["worker_gold"] == baseline["worker_gold"] + wage and row["wages"] == baseline["wages"] + wage
            and row["last_paid_cycle"] == (cycle if fees else baseline["last_paid_cycle"]), "A saved wage was lost or replayed")


def state(row: object, cut: str, identity: tuple, baseline: dict) -> dict:
    require(type(row) is dict, "Missing actual saved repair state")
    job, worker, ticket = identity
    require(exact_uuid(row.get("job")) == job and exact_uuid(row.get("worker")) == worker, "A replacement job or worker cannot qualify")
    if cut not in ("published", "pickup"):
        require(exact_uuid(row.get("ticket")) == ticket, "The original walking ticket changed")
    else:
        require(row.get("ticket") in (None, ticket), "An undeclared early ticket cannot qualify")
    phase = "complete" if cut == "door_paid" else "support" if cut == "support_paid" else cut
    carried = phase in ("cargo", "pickup", "booked", "arrived")
    support_done = phase in ("support", "complete")
    complete = phase == "complete"
    expected = {"cursor": 3 if complete else 0, "restored": 2 if complete else 0,
                "support_index": -1 if support_done else 2, "cargo": 1 if carried else 0,
                "cargo_index": 2 if carried else -1, "source_quartz": 1 if phase == "published" else 0,
                "worksite_quartz": 1 if phase == "delivered" else 0, "source_doors": 0,
                "worksite_doors": 0 if complete else 1, "source_gold_ingots": 5}
    for key, value in expected.items(): integer(row, key, value, value)
    require(row.get("paid_ahead") == ([2] if phase == "support" else [])
            and all(type(index) is int for index in row["paid_ahead"]), "Original paid support receipt changed")
    require(row.get("cargo_item") == ("minecraft:smooth_quartz" if carried else "")
            and row.get("repair_worker") == ("" if complete else worker), "Original input or assigned worker custody changed")
    require(row.get("baseline") == baseline, "A later phase rewrote the financial starting boundary")
    cycle = integer(row, "work_cycle", 1, 2**63 - 1)
    integer(row, "observed_cycle", cycle - 1, cycle - 1)
    financial_state(row, baseline, phase in ("delivered", "support", "complete"), 2 if complete else 1 if support_done else 0, cycle)
    for key in ("plan", "road"):
        require(type(row.get(key)) is str and SHA.fullmatch(row[key]) is not None, "Missing frozen geometry identity: " + key)
    route = row.get("route")
    require(type(route) is str and len(route) == 69 and route[:33] == row["road"][:32] + "-",
            "Native road route must retain the original road-prefix plus UUID fingerprint")
    exact_uuid(route[33:])
    integer(row, "route_distance", 108, 108)
    integer(row, "tick", 1, 2**63 - 1)
    for key in ("pickup_tick", "booked_tick", "arrival_tick", "delivery_tick", "support_tick", "completion_tick"):
        integer(row, key, -1, row["tick"])
    return row


def verify_chain(cargo: dict, support: dict, complete: dict, host: dict) -> dict:
    receipts = (cargo, support, complete)
    require(all(type(row) is dict for row in (*receipts, host)), "Three original process receipts and the host are required")
    run = exact_uuid(cargo.get("run")); require(host.get("run") == run, "Host run identity changed")
    require(host.get("observer_properties") == OBSERVER_PROPERTIES, "Only the explicit sole repair observer may run")
    integer(host, "cumulative_journey_ticks", 2400, 2400)
    first = cargo.get("state"); require(type(first) is dict, "Missing first native custody cut")
    identity = tuple(exact_uuid(first.get(name)) for name in ("job", "worker", "ticket")); baseline = first.get("baseline")
    world = cargo.get("world")
    require(type(world) is str and Path(world).is_absolute() and Path(world).name == "native-world", "Only the same original native world qualifies")
    pids, starts = set(), set(); prior = None; all_events = []
    began = integer(first, "journey_started", 1, 2**63 - 1)
    wait = integer(first, "cycle_wait_started", 0, began)
    require(began - wait <= 24000, "The original mature-cycle wait was extended")
    for phase, receipt in zip(STAGES, receipts):
        require(receipt.get("schema") == 1 and type(receipt["schema"]) is int and receipt.get("run") == run
                and receipt.get("stage") == phase and receipt.get("status") == ("passed" if phase == "complete" else phase + "_saved"), "Missing or unfinished native phase: " + phase)
        require(host.get(phase + "_exit") == 0 and type(host[phase + "_exit"]) is int and host.get(phase + "_timed_out") is False, "Native process did not stop normally")
        pid = integer(receipt, "pid", 1, 2**63 - 1)
        require(type(host.get(phase + "_pid")) is int and host[phase + "_pid"] == pid and pid not in pids, "Three distinct launched JVMs are required")
        pids.add(pid); started = receipt.get("process_started")
        require(type(started) is str and started and started not in starts, "Repeated process start cannot prove a new JVM"); starts.add(started)
        require(receipt.get("world") == world and receipt.get("native_stop_returned") is True, "A replacement world or failed native stop cannot qualify")
        integer(receipt, "native_seed", 606, 606); integer(receipt, "tick_rate", 20, 20)
        row = state(receipt.get("state"), phase, identity, baseline)
        require(receipt.get("stopped_state") == row, "Shutdown changed the observed native cut")
        end = integer(receipt, "saved_time", began + 1, began + 2399)
        integer(row, "tick", end, end); integer(row, "journey_started", began, began); integer(row, "cycle_wait_started", wait, wait)
        require(row["work_cycle"] == first["work_cycle"] and all(row[key] == first[key] for key in ("plan", "road", "route")), "Original cycle or admitted physical geometry changed")
        number(row, "walked", 1, 10000); number(row, "process_walked", 0, 10000); number(row, "largest_step", 0.000001, 1.5)
        integer(row, "road_samples", 2 if phase == "cargo" else 11, 2399)
        require(number(row, "walked", 1, 10000) > (0 if prior is None else prior["state"]["walked"] - 0.000001), "Observed walking progress cannot rewind")
        previous_walked = 0 if prior is None else prior["state"]["walked"]
        require(abs(row["walked"] - previous_walked - row["process_walked"]) < 0.000001, "Cross-process materialization was counted as native walking")
        if phase != "complete": require(row["process_walked"] > 1, "Actual walking is required on both sides of the cargo checkpoint")
        owners = hashes(receipt.get("owner_sha256"), 9)
        require(len(owners) <= 1024 and {"level.dat", "data/hunter_society.dat", "data/huntersgates_infrastructure.dat", "data/huntersgates_road_construction.dat", "data/chunks.dat"} <= set(owners)
                and any(p.startswith("region/") and p.endswith(".mca") for p in owners), "Native service, road, forced-ticket and actual region files are mandatory")
        viewers = receipt.get("players")
        require(type(viewers) is list and len(viewers) == 3 and len({exact_uuid(v) for v in viewers}) == 3
                and {p for p in owners if p.startswith("playerdata/")} == {"playerdata/" + v + ".dat" for v in viewers}, "The three actual saved native viewers must persist")
        for key in ("source_barrel_position", "worksite_barrel_position"):
            require(type(receipt.get(key)) is list and len(receipt[key]) == 3 and all(type(n) is int for n in receipt[key]), "Missing actual native barrel position")
        require(receipt["source_barrel_position"] != receipt["worksite_barrel_position"], "Source and destination must be separate original barrels")
        integer(receipt, "road_proof_count", 1, 4096); integer(receipt, "retained_chunks", receipt["road_proof_count"], 4096)
        checksum = receipt.get("witness_sha256"); require(type(checksum) is str and SHA.fullmatch(checksum) is not None, "Missing immutable native checkpoint witness")
        native_cells(receipt, phase)
        if prior is not None:
            integer(receipt, "boot_time", prior["saved_time"], prior["saved_time"])
            require(end > prior["saved_time"] and receipt.get("previous_witness_sha256") == prior["witness_sha256"], "The actual previous stopped world must reopen")
            for key in ("exact_saved_services_loaded", "exact_saved_infrastructure_loaded", "exact_saved_road_view_loaded", "exact_native_barrels_loaded", "exact_native_cells_loaded",
                        "native_playerdata_loaded", "original_body_absent", "original_forced_chunks_loaded"):
                require(receipt.get(key) is True, "Missing native recovery witness: " + key)
            require(receipt.get("same_logical_worker") == identity[1], "A substitute biography cannot resume repair")
            initial = receipt.get("initial_state"); require(type(initial) is dict, "Missing exact loaded initial state")
            require({k: v for k, v in initial.items() if k != "process_walked"} == {k: v for k, v in prior["state"].items() if k != "process_walked"}
                    and type(initial.get("process_walked")) in (int, float) and initial["process_walked"] == 0, "A resume hydrated, advanced or replaced saved repair state")
            require(receipt.get("initial_native_cells") == prior["native_cells"] and receipt["original_records"] == prior["original_records"], "Native saved cells or immutable record order changed at reopen")
            for key in ("players", "source_barrel_position", "worksite_barrel_position", "road_proof_count", "retained_chunks"):
                require(receipt[key] == prior[key], "Resume rebuilt original fixture inputs: " + key)
            integer(receipt, "normal_view_materialized_tick", prior["saved_time"] + 1, end)
        rows = receipt.get("events"); require(type(rows) is list and len(rows) == (3 if phase != "complete" else 1), "Missing original native work transitions")
        all_events.extend(rows); prior = receipt
    require([row.get("event") for row in all_events] == list(EVENTS), "Missing, duplicated or replayed repair transition")
    last_tick = began
    for event in all_events:
        name = event.get("event"); state(event, name, identity, baseline)
        tick = integer(event, "tick", last_tick, complete["saved_time"]); last_tick = tick
        require(event.get("journey_started") == began and event.get("work_cycle") == first["work_cycle"], "Event reset the original work window")
    final = complete["state"]
    ticks = [integer(final, key, began, complete["saved_time"]) for key in ("pickup_tick", "booked_tick", "arrival_tick", "delivery_tick", "support_tick", "completion_tick")]
    require(ticks[0] <= ticks[1] < ticks[2] <= ticks[3] < ticks[4] < ticks[5]
            and ticks[1] <= cargo["saved_time"] < ticks[2] and ticks[4] == support["saved_time"]
            and ticks[5] == complete["saved_time"], "Native pickup, actual arrival, delivery and two distinct work commits are out of order")
    require(cargo["state"]["arrival_tick"] == cargo["state"]["delivery_tick"] == cargo["state"]["support_tick"] == cargo["state"]["completion_tick"] == -1
            and support["state"]["completion_tick"] == -1, "An early checkpoint claimed later work")
    for event, tick in zip(all_events[1:], ticks): require(event["tick"] == tick, "Saved transition time does not match its actual observed event")
    require(final["walked"] > 32, "Original nontrivial native street journey is required")
    return {"run": run, "job": identity[0], "worker": identity[1], "ticket": identity[2], "journey_started": began,
            "cargo_saved": cargo["saved_time"], "support_saved": support["saved_time"], "completed": complete["saved_time"],
            "native_jvms": 3, "delivery_gold": 12, "labor_gold": 2, "ordinary_wages": 45, "money": baseline["money"],
            "scope": "Normal dedicated save/reopen of authored recorded repair; real finite cargo and paid support; no generated-world, crash or upstream-production claim"}


def verify_run(path: Path, expected_source: str | None = None) -> dict:
    root = path.resolve().parent; host = json.loads(bounded(path))
    require(type(host) is dict and host.get("schema") == 1 and type(host["schema"]) is int and host.get("status") == "passed", "Incomplete repair restart host")
    source = host.get("source")
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source) is not None and host.get("source_mode") == "exact_committed", "Only exact committed source qualifies")
    if expected_source is not None: require(source == expected_source, "Requested source differs from native source")
    manifest = verify_manifest(root / "prepared-source.json")
    require(manifest["sha256"] == host.get("prepared_manifest_sha256"), "Prepared source or compiled manifest changed")
    case = root / "native-case"; require(case.is_dir() and not case.is_symlink(), "Missing actual native case")
    receipts = [json.loads(bounded(case / (stage + "-result.json"))) for stage in STAGES]
    chain = verify_chain(*receipts, host)
    for index, (stage, receipt) in enumerate(zip(STAGES, receipts)):
        require(Path(receipt["world"]).resolve() == (case / "native-world").resolve(), "Receipt names a different native world")
        require(digest(case / (stage + ".nbt")) == receipt["witness_sha256"], "Immutable native checkpoint witness changed")
        if index < 2:
            require(host.get("before_" + STAGES[index + 1] + "_owner_sha256") == receipt["owner_sha256"], "Host did not hash native saved files before reopen")
            owner_root = case / (stage + "-native-files")
        else: owner_root = case / "native-world"
        for relative, checksum in receipt["owner_sha256"].items():
            actual = owner_root / relative
            require(actual.resolve().is_relative_to(owner_root.resolve()) and digest(actual) == checksum, "Missing or changed actual native owner bytes: " + relative)
    return {"schema": 1, "status": "passed", "source": source, "source_mode": "exact_committed", "manifest": manifest, "chain": chain}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__); parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--source"); parser.add_argument("--output", type=Path); args = parser.parse_args()
    result = verify_run(args.report, args.source)
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True); args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__": main()
