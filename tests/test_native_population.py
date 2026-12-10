"""Synthetic parser/rejection controls only; none of these rows is native proof."""
from copy import deepcopy
import gzip
import hashlib
import json
import math
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_population as proof
from verify_native_parking_commission import NbtTag

SOURCE = "a" * 40
COMMISSIONER = "00000000-0000-4000-8000-000000000001"


def nbt(value):
    """Independent bounded standard-NBT writer for synthetic rejection inputs."""
    def string(text):
        raw = text.encode("utf-8")
        return struct.pack(">H", len(raw)) + raw
    def payload(item):
        kind, data = item.kind, item.value
        if kind in {1, 3, 4}:
            return struct.pack({1: ">b", 3: ">i", 4: ">q"}[kind], data)
        if kind == 7:
            return struct.pack(">i", len(data)) + data
        if kind == 8:
            return string(data)
        if kind == 9:
            subtype = data[0].kind if data else 10
            return bytes([subtype]) + struct.pack(">i", len(data)) + b"".join(payload(v) for v in data)
        if kind == 10:
            return b"".join(bytes([v.kind]) + string(k) + payload(v) for k, v in data.items()) + b"\0"
        raise AssertionError(kind)
    return gzip.compress(b"\x0a\0\0" + payload(NbtTag(10, {"data": NbtTag(10, value)})), mtime=0)


def tag(value):
    if type(value) is dict:
        return NbtTag(10, {k: tag(v) for k, v in value.items()})
    if type(value) is list:
        return NbtTag(9, [tag(v) for v in value])
    if type(value) is str:
        return NbtTag(8, value)
    if type(value) is int:
        return NbtTag(3, value)
    return value


def packed(position):
    x, y, z = position
    unsigned = ((z + 20037509) * 40075018 + x + 20037509) * 11472 + y + 640
    return unsigned if unsigned < 2**63 else unsigned - 2**64


def endpoint(kind, chunk, provider):
    cx, cz = chunk
    x, z, y = cx * 16 + 2, cz * 16 + 8, 70
    column = lambda a: {"x": a, "z": z, "surface16": 16*y, "physical": "e"*64}
    fixture = lambda at, block: {"position": NbtTag(4, packed(at)), "block": block, "physical": "d"*64}
    row = {"provider": provider, "lot": f"huntersgates:cityworld/minecraft:overworld/9/lot/{cx}/{cz}",
           "district": "synthetic/control", "chunk_x": cx, "chunk_z": cz, "hint": y-1, "country": 0, "city": 0,
           "door": NbtTag(4, packed((x, y, z))), "outward": "WEST", "facade": "e"*64,
           "inside": column(x+1), "connector": [column(a) for a in (x-1, x-2, x-3)],
           "commissioner": COMMISSIONER, "committed": NbtTag(1, 1)}
    if kind == "HOUSE":
        beds = [{"head": fixture((cx*16+a, y, cz*16+10), "minecraft:red_bed"),
                 "foot": fixture((cx*16+a, y, cz*16+11), "minecraft:red_bed"), "facing": "NORTH"} for a in (6, 9)]
        beds.sort(key=lambda b: b["head"]["position"].value)
        row["use"] = {"version": 1, "kind": "HOUSE", "native_type": "HouseLot", "interior": "", "beds": beds}
    elif kind == "POLICE":
        row["use"] = {"version": 1, "kind": "POLICE", "native_type": "GovernmentBuildingLot", "interior": "Courthouse",
                      "lectern": fixture((cx*16+6, y, z), "minecraft:lectern"), "bell": fixture((cx*16+9, y, z), "minecraft:bell")}
    else:
        row.update({"scale": "CORNER_SHOP", "trade": "HARDWARE", "workshop": {"version": 1,
            "crafting": fixture((cx*16+6, y, z), "minecraft:crafting_table"),
            "furnace": fixture((cx*16+9, y, z), "minecraft:furnace"), "anvil": fixture((cx*16+12, y, z), "minecraft:anvil")}})
    return tag(row).value


def person_name(person_id):
    import uuid
    value = uuid.UUID(person_id).int
    value = ((value >> 96) ^ (value >> 64) ^ (value >> 32) ^ value) & 0xffffffff
    value = value - 2**32 if value >= 2**31 else value
    seed = value % 100000
    first = "Alex Morgan Sam Taylor Jordan Avery Riley Robin Casey Jamie Drew Quinn Reese Cameron Skyler Rowan".split()
    last = "Park Silva Walker Kim Rivera Chen Singh Lee Brown Mori Stone Reed Khan Costa Woods Lin".split()
    return first[seed % 16]+" "+last[(seed//13) % 16], 21+seed % 45, seed


def walk(person_id, home, employer, start, end, first_tick, last_tick, phase, paid=False, previously_paid=False):
    start, end = list(start), list(end)
    count = last_tick-first_tick
    position = lambda t: [a+(b-a)*(t-first_tick)/count for a, b in zip(start, end)]
    distance = math.dist(start, end)
    paid_tick = last_tick if paid and not previously_paid else 0
    samples = []
    for tick in [first_tick]+[t for t in range(first_tick+1, last_tick+1) if t % 20 == 0]:
        settled = previously_paid or paid and tick >= paid_tick
        samples.append({"tick": tick, "position": position(tick), "location": employer["id"] if settled else home["id"],
                        "destination": "" if settled else employer["id"], "routine": "WORKING" if settled else "COMMUTING",
                        "paid_cycle": 7 if settled else -1, "walk_target": {} if settled else {"position": list(employer["entrance"]), "speed": .8, "close_enough": 1},
                        "potential_job_site": "", "job_site": "", "navigation_done": settled, "no_ai": False, "health": 20})
    job = "POLICE" if employer["kind"] == "POLICE" else "ENGINEER"
    result = {"person": person_id, "body_witness": str(__import__("uuid").uuid4()), "workplace": employer["id"], "job": job,
              "first_position": start, "last_position": end, "first_tick": first_tick, "paid_tick": paid_tick,
              "actual_distance": distance, "maximum_step": distance/count, "pending_observed": not previously_paid, "paid": paid,
              "samples": samples[:128], "publication_count": 1,
              "publications": [{"person": person_id, "entity": person_id, "tick": first_tick,
                  "saved_cell": [] if phase == "fresh" else [math.floor(v) for v in start],
                  "spawn_cell": [math.floor(v) for v in start], "position": start, "loaded_bodies": 1}],
              "body_observations": [{"tick": t, "entity": person_id, "loaded_bodies": 1} for t in range(first_tick, last_tick+1)], "arrival": {},
              "checkpoint_cut": {"tick": last_tick, "entity": person_id, "saved_cell": [math.floor(v) for v in end], "position": end, "loaded_bodies": 1}}
    if paid_tick:
        result["arrival"] = {"tick": paid_tick, "entity": person_id, "position": end, "workplace": employer["id"],
                             "ready": True, "loaded_bodies": 1, "location": employer["id"], "destination": "", "routine": "WORKING",
                             "paid_cycle": 7, "employer_total_wages": proof.WAGES[job]}
    return result


def synthetic_fixture(previously_paid=False, civic_alternative=False):
    """Construct checker inputs; names and hashes never claim native provenance."""
    binding = {"schema": 1, "provider": "huntersgates:cityworld", "version": "synthetic_control", "seed": NbtTag(4, 9),
               "dimension": "minecraft:overworld", "configuration": "b"*64}
    provider = proof.binding_fingerprint({k: v.value if isinstance(v, NbtTag) else v for k, v in binding.items()})
    raw_endpoints = [endpoint(kind, chunk, provider) for kind, chunk in (("HOUSE", (0, 0)), ("POLICE", (2, 1) if civic_alternative else (2, 0)), ("WORKSHOP", (0, 3)))]
    endpoints = {row["kind"]: row for row in (proof.endpoint(r, provider) for r in raw_endpoints)}
    home = endpoints["HOUSE"]
    # A deterministic fixture must use two adults eligible in the original
    # founding algorithm; a student is not replaced or reclassified here.
    members = [proof.original_uuid(f"civilian:{home['id']}:0:{i}") for i in range(2)]
    assert all(person_name(p)[2] % 11 != 0 for p in members)
    household = proof.original_uuid("household:"+home["id"]+":0")
    infrastructure = proof.sha(f"native_storefront_base_v1\n9\n{'c'*64}\n{provider}\n")
    root = tag({"schema": 4, "source": "native_storefront_base_v1", "seed": NbtTag(4, 9), "geometry": "c"*64,
                "fingerprint": infrastructure, "binding": binding, "commissioner": COMMISSIONER, "committed": NbtTag(1, 1), "endpoints": []}).value
    raw_endpoints.sort(key=lambda r: proof.endpoint(r, provider)["id"])
    rows = [proof.endpoint(r, provider) for r in raw_endpoints]
    canonical = f"native_storefront_manifest_v3\n{infrastructure}\n{provider}\n"+"".join(r["commissioner"]+"\n"+r["canonical"] for r in rows)
    registry = tag({"schema": 3, "binding": binding, "infrastructure": infrastructure, "fingerprint": proof.sha(canonical),
                    "storefronts": [NbtTag(10, r) for r in raw_endpoints]}).value
    chunks = [[x, z] for z in range(-3, 7) for x in range(-3, 6)]
    metadata = [{"chunk": list(r["chunk"]), "type": r["type"], "interior": r["interior"], "street_level": r["hint"],
                 "nature": .2, "context": "SyntheticControl", "family": "Synthetic", "schematic": "", "road": False} for r in rows]
    bounds = {"basis": "Original inclusive lot footprints only; actual doors remain unqualified", "home_chunk": [0, 0], "police_chunk": [2, 0],
              "workshop_chunk": [0, 3], "declared_rectangle": [-3, -3, 5, 6], "declared_chunks": len(chunks), "actual_door_distance_limit": 96}
    for name, delta in (("police", 2), ("workshop", 3)):
        bounds[f"home_{name}_minimum_distance_squared"] = (16*delta-15)**2
        bounds[f"home_{name}_center_distance_squared"] = 256*delta**2
    if civic_alternative:
        initial = deepcopy(next(row for row in metadata if row["type"] == "GovernmentBuildingLot"))
        initial["chunk"] = [2, 0]
        metadata.append(initial)
    fresh_walks = []
    for i, kind in enumerate(("POLICE", "WORKSHOP")):
        start = (2.5+i*4, 70, 8.5)
        end = proof.center(endpoints[kind]["entrance"]) if previously_paid and i == 0 else (start[0]+(4 if i == 0 else 0), 70, start[2]+(4 if i == 1 else 0))
        fresh_walks.append(walk(members[i], home, endpoints[kind], start, end, 100, 160 if previously_paid else 140,
                                "fresh", paid=previously_paid and i == 0))
    walks = {"fresh": fresh_walks, "reopen": []}
    for i, kind in enumerate(("POLICE", "WORKSHOP")):
        start = proof.center(tuple(math.floor(v) for v in fresh_walks[i]["last_position"]))
        walks["reopen"].append(walk(members[i], home, endpoints[kind], start, proof.center(endpoints[kind]["entrance"]),
                                    200, 600, "reopen", paid=True, previously_paid=previously_paid and i == 0))
    properties = []
    for kind, r in endpoints.items():
        properties.append({"id": r["id"], "kind": kind, "address": "Synthetic control only", "country": 0, "city": 0,
            "price": 12000 if kind == "HOUSE" else 0, "nightlyRent": 60 if kind == "HOUSE" else 0,
            "owner": {"kind": "CIVILIAN" if kind == "HOUSE" else "PUBLIC", "id": members[0] if kind == "HOUSE" else proof.original_uuid("government:0")},
            "listed": False, "locked": kind == "HOUSE", "rentalUntil": -1, "guests": members if kind == "HOUSE" else [], "grade": "E", "equipment": [], "version": 0})
    reports, cities = {}, {}
    for index, phase in enumerate(("fresh", "reopen")):
        people, businesses = [], []
        for i, kind in enumerate(("POLICE", "WORKSHOP")):
            w = walks[phase][i]
            job = w["job"]
            name, age, _ = person_name(members[i])
            people.append({"id": members[i], "household": household, "name": name, "home": home["id"], "country": 0, "city": 0,
                "adultAge": age, "job": job, "workplace": endpoints[kind]["id"], "location": endpoints[kind]["id"] if w["paid"] else home["id"],
                "destination": "" if w["paid"] else endpoints[kind]["id"], "gold": 200+(proof.WAGES[job] if w["paid"] else 0),
                "lastPaidCycle": 7 if w["paid"] else -1, "lastNeedsCycle": -1, "lastRoutineSlot": 2, "nextTravelTick": 0,
                "routine": "WORKING" if w["paid"] else "COMMUTING", "health": 20, "recoveryUntil": -1,
                "position": dict(zip(("x", "y", "z"), (math.floor(v) for v in w["last_position"])))})
            wage = proof.WAGES[job] if w["paid"] else 0
            businesses.append({"facility": endpoints[kind]["id"], "country": 0, "job": job, "cash": 5000-wage-(40 if kind == "WORKSHOP" else 0),
                "employees": [members[i]], "stock": {"IRON_INGOT": 8, "STICK": 8} if kind == "WORKSHOP" else {},
                "lastRestockCycle": 7 if kind == "WORKSHOP" else -1, "totalSales": 0, "totalWages": wage})
        city = {k: [] for k in ("incidents", "reports", "trainingSessions", "recovery", "repairs", "parcels", "hunterJourneys")}
        city.update({k: 0 for k in ("externalInflow", "externalOutflow", "facilityCursor", "personCursor", "incidentCursor", "businessCursor", "parcelCursor", "hunterCursor")})
        city.update({"schema": 1, "infrastructure": infrastructure, "initialCapital": 1000000, "density": 32,
                     "properties": deepcopy(properties), "civilians": people, "households": [{"id": household, "home": home["id"], "members": members}],
                     "businesses": businesses, "publicFunds": [{"country": 0, "amount": 989640}]})
        cities[phase] = city
        reports[phase] = {"schema": 1, "status": "passed", "source": SOURCE, "phase": phase, "session": f"00000000-0000-4000-8000-{index+2:012d}",
            "process_id": index+100, "observed_utc": f"2026-12-09T02:0{index}:00Z", "fixture": proof.FIXTURE,
            "infrastructure": infrastructure, "home_id": home["id"], "police_id": endpoints["POLICE"]["id"], "workshop_id": endpoints["WORKSHOP"]["id"],
            "chunks": deepcopy(chunks), "native_metadata": metadata if phase == "fresh" else [], "declared_furniture": [],
            "checks": sorted(proof.REQUIRED[phase]), "walks": walks[phase], "metadata_search": [], "metadata_elapsed_ms": 10 if phase == "fresh" else 0,
            "metadata_bounds": bounds if phase == "fresh" else {}, "initial_capital": 1000000, "total_gold": 1000000,
            "observed_native_doors": [{"kind": kind, "position": list(r["door"]), "site": "SiteKey[countryId=0, cityId=0]",
                "actual_home_distance_squared": sum((a-b)**2 for a, b in zip(home["door"], r["door"]))} for kind, r in endpoints.items()]}
    if civic_alternative:
        selected = endpoints["POLICE"]
        reports["fresh"]["civic_selection"] = {
            "initial_police_chunk": [2, 0], "selected_police_chunk": [2, 1],
            "declared_rectangle": bounds["declared_rectangle"], "candidate_limit": 16,
            "loaded_chunks_before": len(chunks), "loaded_chunks_after": len(chunks), "forced_chunks_unchanged": True,
            "candidates": [{"chunk": [2, 0], "type": "GovernmentBuildingLot", "interior": "Courthouse",
                            "adjacent_native_roads": [], "outcome": "native_road_missing"},
                           {"chunk": [2, 1], "type": "GovernmentBuildingLot", "interior": "Courthouse",
                            "adjacent_native_roads": [[1, 1]], "outcome": "selected", "same_city": True,
                            "door": list(selected["door"]),
                            "actual_home_distance_squared": sum((a-b)**2 for a, b in zip(home["door"], selected["door"]))}]}
    return {"reports": reports, "cities": cities, "root": root, "binding": tag(binding).value, "registry": registry, "endpoints": endpoints}


def write_fixture(directory, data):
    common = {"huntersgates_city_provider": nbt(data["binding"]), "huntersgates_infrastructure": nbt(data["root"]), "huntersgates_native_storefronts": nbt(data["registry"])}
    for phase, row in data["reports"].items():
        raw = json.dumps(data["cities"][phase], separators=(",", ":"))
        row["city_json"] = raw
        row["infrastructure_primary_sha256"] = hashlib.sha256(common["huntersgates_infrastructure"]).hexdigest()
        row["registry_primary_sha256"] = hashlib.sha256(common["huntersgates_native_storefronts"]).hexdigest()
        path = directory / f"population-{phase}.json"
        path.write_text(json.dumps(row), encoding="utf-8")
        owners = dict(common)
        owners["hunter_society"] = nbt(tag({"huntersgates_society_services": {"citylife": NbtTag(7, raw.encode())}}).value)
        folder = directory / "population-original-owners" / phase
        folder.mkdir(parents=True)
        for name, value in owners.items():
            (folder / (name+".dat")).write_bytes(value)
            if phase == "reopen":
                world = directory / "world/data"
                world.mkdir(parents=True, exist_ok=True)
                (world / (name+".dat")).write_bytes(value)
        stopped = {"schema": 1, "status": "passed", "source": SOURCE, "session": row["session"], "process_id": row["process_id"],
                   "city_json": raw, "report_sha256": proof.digest(path), "owners_sha256": {n: hashlib.sha256(v).hexdigest() for n, v in owners.items()}}
        (directory / f"population-{phase}-stopped.json").write_text(json.dumps(stopped), encoding="utf-8")


def check_owners_and_walks(directory):
    phases = proof.reports(directory, SOURCE)
    states, endpoints = proof.owners(directory, phases)
    return proof.walks(phases, states, endpoints)


class PopulationEvidenceControls(unittest.TestCase):
    def check(self, data):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp)
            write_fixture(path, data)
            return check_owners_and_walks(path)

    def test_synthetic_complete_controls_parse_without_claiming_native_execution(self):
        result = self.check(synthetic_fixture())
        self.assertEqual({"fresh", "reopen"}, set(result))

    def test_optional_successful_wage_receipt_matches_the_actual_paid_owner(self):
        value=synthetic_fixture()
        for person in value['cities']['reopen']['civilians']:person['lastWageCycle']=person['lastPaidCycle']
        self.check(value)
        for receipt in (-1,6,8,True):
            changed=deepcopy(value);changed['cities']['reopen']['civilians'][0]['lastWageCycle']=receipt
            with self.subTest(receipt=receipt),self.assertRaises(ValueError):self.check(changed)

    def test_already_paid_worker_is_restored_without_a_second_wage_or_arrival(self):
        result = self.check(synthetic_fixture(True))
        self.assertEqual(0, next(v for v in result["reopen"].values() if v["row"]["job"] == "POLICE")["distance"])

    def test_actual_failed_furnishing_shape_rejects_before_missing_reopen(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp)
            failure = "Actual native HouseLot at [76, -51] lacks the required complete reachable ground-floor furniture and road access"
            (path / "population-fresh.json").write_text(json.dumps({"status": "failed", "failure": failure}))
            with self.assertRaisesRegex(ValueError, "fresh did not pass.*HouseLot"):
                proof.reports(path, SOURCE)

    def test_same_process_session_or_source_is_rejected(self):
        for field, value in (("process_id", 100), ("session", "00000000-0000-4000-8000-000000000002"), ("source", "b"*40)):
            data = synthetic_fixture(); data["reports"]["reopen"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.check(data)

    def test_missing_publication_body_or_arrival_receipts_are_not_inferred(self):
        for key in ("publications", "publication_count", "body_observations", "maximum_step", "arrival", "checkpoint_cut"):
            data = synthetic_fixture(); del data["reports"]["reopen"]["walks"][0][key]
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.check(data)

    def test_refounded_substituted_or_duplicate_original_people_are_rejected(self):
        for change in ("identity", "duplicate", "household", "employer", "job", "trip"):
            data = synthetic_fixture(); city = data["cities"]["reopen"]
            if change == "identity": city["civilians"][0]["id"] = COMMISSIONER
            elif change == "duplicate": city["civilians"].append(deepcopy(city["civilians"][0]))
            elif change == "household": city["households"][0]["members"].reverse()
            elif change == "employer": city["businesses"][0]["employees"] = [city["civilians"][1]["id"]]
            elif change == "job": city["civilians"][0]["job"] = "ENGINEER"
            else: city["civilians"][0]["trip"] = COMMISSIONER
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_balanced_but_duplicated_salary_or_founding_grant_is_rejected(self):
        for amount in (40, 200):
            data = synthetic_fixture(); city = data["cities"]["reopen"]
            city["civilians"][0]["gold"] += amount
            city["businesses"][0]["cash"] -= amount
            city["businesses"][0]["totalWages"] += amount
            with self.subTest(amount=amount), self.assertRaises(ValueError): self.check(data)

    def test_public_treasury_and_workshop_stock_payments_cannot_disappear(self):
        data = synthetic_fixture(); city = data["cities"]["reopen"]
        city["publicFunds"][0]["amount"] -= 40
        city["businesses"][1]["cash"] += 40
        with self.assertRaises(ValueError): self.check(data)

    def test_repeat_paid_cycle_is_rejected_even_when_total_money_is_conserved(self):
        data = synthetic_fixture(True)
        data["cities"]["reopen"]["civilians"][0]["lastPaidCycle"] = 8
        with self.assertRaises(ValueError): self.check(data)

    def test_premature_wages_and_distant_paid_arrival_are_rejected(self):
        for change in ("sample", "position", "ready", "tick"):
            data = synthetic_fixture(); row = data["reports"]["reopen"]["walks"][0]
            if change == "sample": row["samples"][0]["paid_cycle"] = 7
            elif change == "position": row["arrival"]["position"] = row["first_position"]
            elif change == "ready": row["arrival"]["ready"] = False
            else: row["arrival"]["tick"] -= 1
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_cold_doorway_fallback_cannot_replace_saved_observed_cell(self):
        data = synthetic_fixture(); row = data["reports"]["reopen"]["walks"][0]
        publication = row["publications"][0]
        publication["spawn_cell"] = list(data["endpoints"]["HOUSE"]["door"])
        publication["position"] = list(proof.center(publication["spawn_cell"]))
        with self.assertRaises(ValueError): self.check(data)

    def test_last_probe_frame_does_not_invent_a_coherent_original_owner_cut(self):
        for change in ("missing", "old_tick", "old_cell", "wrong_body", "count", "pose"):
            data = synthetic_fixture(); cut = data["reports"]["fresh"]["walks"][0]["checkpoint_cut"]
            if change == "missing": data["reports"]["fresh"]["walks"][0]["checkpoint_cut"] = {}
            elif change == "old_tick": cut["tick"] -= 1
            elif change == "old_cell": cut["saved_cell"][0] -= 1
            elif change == "wrong_body": cut["entity"] = COMMISSIONER
            elif change == "count": cut["loaded_bodies"] = 0
            else: cut["position"] = [cut["position"][0]-.1, *cut["position"][1:]]
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_duplicate_publication_lookup_uuid_or_loaded_body_is_rejected(self):
        for change in ("publication", "uuid", "count", "disappearance", "skipped_tick"):
            data = synthetic_fixture(); row = data["reports"]["reopen"]["walks"][0]
            if change == "publication": row["publication_count"] = 2
            elif change == "uuid": row["body_observations"][1]["entity"] = COMMISSIONER
            elif change == "count": row["body_observations"][1]["loaded_bodies"] = 2
            elif change == "disappearance": row["body_observations"][1].update(entity="", loaded_bodies=0)
            else: del row["body_observations"][1]
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_carried_diagnostic_marker_or_changed_native_position_is_rejected(self):
        for change in ("marker", "offset", "stopped"):
            data = synthetic_fixture(); row = data["reports"]["reopen"]["walks"][0]
            if change == "marker": row["body_witness"] = data["reports"]["fresh"]["walks"][0]["body_witness"]
            elif change == "offset": row["publications"][0]["position"][0] += .1
            else: data["cities"]["fresh"]["civilians"][0]["position"]["x"] += 1
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_teleport_credit_excessive_step_and_missing_navigation_are_rejected(self):
        for change in ("distance", "step", "sample", "navigation"):
            data = synthetic_fixture(); row = data["reports"]["reopen"]["walks"][0]
            if change == "distance": row["actual_distance"] += 30
            elif change == "step": row["maximum_step"] = 3
            elif change == "sample": row["samples"][1]["position"][0] += 10
            else:
                for s in row["samples"]: s.update(walk_target={}, navigation_done=True)
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_native_scene_or_actual_door_radius_cannot_be_widened(self):
        for change in ("scene", "radius", "door"):
            data = synthetic_fixture(); row = data["reports"]["fresh"]
            if change == "scene": row["chunks"].append([20, 20])
            elif change == "radius": row["metadata_bounds"]["actual_door_distance_limit"] = 128
            else: row["observed_native_doors"][1]["actual_home_distance_squared"] += 1
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_alternate_civic_keeps_original_scene_and_requires_qualified_endpoint(self):
        self.check(synthetic_fixture(civic_alternative=True))
        for change in ("missing", "scene", "limit", "loads", "forced", "skip", "roads", "outside_road", "duplicate_road", "door", "city", "school", "selected"):
            data = synthetic_fixture(civic_alternative=True); row = data["reports"]["fresh"]
            selection = row["civic_selection"]
            if change == "missing": del row["civic_selection"]
            elif change == "scene": selection["declared_rectangle"] = [-4, -3, 5, 6]
            elif change == "limit": selection["candidate_limit"] = 17
            elif change == "loads": selection["loaded_chunks_after"] += 1
            elif change == "forced": selection["forced_chunks_unchanged"] = False
            elif change == "skip": selection["candidates"].pop(0)
            elif change == "roads": selection["candidates"][-1]["adjacent_native_roads"] = []
            elif change == "outside_road": selection["candidates"][-1]["adjacent_native_roads"] = [[20, 20]]
            elif change == "duplicate_road": selection["candidates"][-1]["adjacent_native_roads"] *= 2
            elif change == "door": selection["candidates"][-1]["door"][0] += 1
            elif change == "city": selection["candidates"][-1]["same_city"] = False
            elif change == "school": selection["candidates"][-1]["interior"] = "School"
            else: selection["selected_police_chunk"] = [2, 0]
            with self.subTest(change=change), self.assertRaises(ValueError): self.check(data)

    def test_civic_school_incomplete_bed_fake_retail_and_wrong_packed_codec_are_rejected(self):
        base = synthetic_fixture()
        provider = proof.binding_fingerprint({k: v.value for k, v in base["binding"].items()})
        for change in ("school", "bed", "retail", "packed", "type", "connector"):
            row = endpoint("POLICE" if change in {"school", "type"} else "HOUSE", (0, 0), provider)
            if change == "school": row["use"].value["interior"] = NbtTag(8, "School")
            elif change == "type": row["use"].value["native_type"] = NbtTag(8, "PoliceLot")
            elif change == "bed": row["use"].value["beds"].value.pop()
            elif change == "retail": row["trade"] = NbtTag(8, "HARDWARE")
            elif change == "packed": row["door"] = NbtTag(4, (2 << 38) | (8 << 12) | 70)
            else: row["connector"].value[-1].value["x"] = NbtTag(3, 15)
            with self.subTest(change=change), self.assertRaises(ValueError): proof.endpoint(row, provider)

    def test_owner_hash_report_binding_and_actual_primary_city_bytes_are_required(self):
        for change in ("owner", "report", "primary_city", "world"):
            with self.subTest(change=change), tempfile.TemporaryDirectory() as temp:
                path = Path(temp); write_fixture(path, synthetic_fixture())
                if change == "owner":
                    (path / "population-original-owners/fresh/hunter_society.dat").write_bytes(b"wrong")
                elif change == "report":
                    with (path / "population-fresh.json").open("a") as stream: stream.write(" ")
                elif change == "primary_city":
                    stopped = path / "population-fresh-stopped.json"; row = json.loads(stopped.read_text())
                    row["city_json"] += " "; stopped.write_text(json.dumps(row))
                else: (path / "world/data/hunter_society.dat").write_bytes(b"wrong")
                with self.assertRaises(ValueError): check_owners_and_walks(path)

    def test_duplicate_json_and_symlinked_reports_fail_closed(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp)
            (path / "population-fresh.json").write_text('{"status":"passed","status":"failed"}')
            with self.assertRaisesRegex(ValueError, "Duplicate JSON"):
                proof.reports(path, SOURCE)
            (path / "population-fresh.json").unlink()
            (path / "other.json").write_text('{"status":"passed"}')
            (path / "population-fresh.json").symlink_to(path / "other.json")
            with self.assertRaisesRegex(ValueError, "linked"):
                proof.reports(path, SOURCE)


class WorkshopSelectionControls(unittest.TestCase):
    """Synthetic bounded-selector rejection controls, never gameplay evidence."""
    def fixture(self):
        chunks = [[x, z] for z in range(-3, 5) for x in range(-3, 5)]
        bounds = {"workshop_chunk": [1, 0], "declared_rectangle": [-3, -3, 4, 4]}
        metadata = {p: {"type": "StoreBuildingLot", "interior": "Hardware", "schematic": "",
                        "road": False, "street_level": 69} for p in ((1, 0), (2, 0))}
        endpoints = {"HOUSE": {"chunk": (0, 0), "door": (2, 70, 8)},
                     "WORKSHOP": {"chunk": (2, 0), "door": (34, 70, 8)}}
        selection = {"initial_workshop_chunk": [1, 0], "selected_workshop_chunk": [2, 0],
                     "declared_rectangle": [-3, -3, 4, 4], "candidate_limit": 16,
                     "loaded_chunks_before": 2000, "loaded_chunks_after": 2000, "forced_chunks_unchanged": True,
                     "candidates": [{"chunk": [1, 0], "type": "StoreBuildingLot", "interior": "Hardware",
                                     "outcome": "physical_admission_failed"},
                                    {"chunk": [2, 0], "type": "StoreBuildingLot", "interior": "Hardware",
                                     "outcome": "selected", "door": [34, 70, 8], "home_door": [2, 70, 8],
                                     "same_city": True, "actual_home_distance_squared": 1024}]}
        return selection, bounds, metadata, endpoints, chunks

    def test_original_ordered_prefix_can_select_an_equipped_alternative_inside_the_same_scene(self):
        proof.workshop_selection(*self.fixture())
        args = self.fixture()
        args[0]["candidates"][0].update(outcome="bounded_home_admission_failed", door=[18, 70, 8])
        proof.workshop_selection(*args)

    def test_skipped_duplicate_rebound_or_expanded_workshop_search_is_rejected(self):
        for change in ("skip", "duplicate", "initial", "selected", "rectangle", "limit", "loaded", "forced", "type", "interior", "unknown"):
            args = self.fixture(); row = args[0]
            if change == "skip": row["candidates"].pop(0)
            elif change == "duplicate": row["candidates"].insert(0, deepcopy(row["candidates"][0]))
            elif change == "initial": row["initial_workshop_chunk"] = [2, 0]
            elif change == "selected": row["selected_workshop_chunk"] = [1, 0]
            elif change == "rectangle": row["declared_rectangle"][2] += 1
            elif change == "limit": row["candidate_limit"] = 32
            elif change == "loaded": row["loaded_chunks_after"] += 1
            elif change == "forced": row["forced_chunks_unchanged"] = False
            elif change == "type": row["candidates"][-1]["type"] = "OfficeBuildingLot"
            elif change == "interior": row["candidates"][-1]["interior"] = "invented"
            else: row["extra"] = True
            with self.subTest(change=change), self.assertRaises(ValueError): proof.workshop_selection(*args)

    def test_selected_or_rejected_doorways_cannot_invent_home_geography(self):
        for change in ("door", "home", "distance", "city", "floor", "early", "rejected_door"):
            args = self.fixture(); row = args[0]["candidates"][-1]
            if change == "door": row["door"][0] += 1
            elif change == "home": row["home_door"][0] += 1
            elif change == "distance": row["actual_home_distance_squared"] += 1
            elif change == "city": row["same_city"] = False
            elif change == "floor": row["door"][1] = 80
            elif change == "early": args[0]["candidates"].insert(0, deepcopy(row))
            else: args[0]["candidates"][0].update(outcome="bounded_home_admission_failed", door=[999, 70, 8])
            with self.subTest(change=change), self.assertRaises(ValueError): proof.workshop_selection(*args)


class FrozenInputControls(unittest.TestCase):
    def input_fixture(self, repo):
        command = lambda *args: subprocess.check_output(["git", "-C", str(repo), *args], text=True).strip()
        command("init", "-q"); command("config", "user.email", "synthetic@example.invalid"); command("config", "user.name", "Synthetic control")
        runtime = repo / "runtime"; runtime.mkdir()
        artifact = runtime / "Tellus-neoforge-1.21.1-0.8.4.jar"; artifact.write_bytes(b"synthetic runtime control only")
        pin = {"projectID": 123, "filename": artifact.name, "sha256": proof.digest(artifact), "size": artifact.stat().st_size}
        config = b"synthetic configuration only\n"
        contracts = {"pack.lock.json": {"mods": [pin], "overrides": {"overrides/config/control.toml": hashlib.sha256(config).hexdigest()}},
                     "addon/dependencies.lock.json": {"mods": []}, "addon/modern-city-dependencies.lock.json": {"mods": []}}
        for name in proof.CONTRACTS | {"addon/src/main/java/Original.java", "addon/src/cityProvider/java/Provider.java", "addon/src/cityStorefrontTest/java/Proof.java"}:
            path = repo / name; path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(json.dumps(contracts[name]) if name in contracts else "synthetic source only\n")
        config_source = repo / "overrides/config/control.toml"; config_source.parent.mkdir(parents=True); config_source.write_bytes(config)
        command("add", "."); command("commit", "-qm", "synthetic source inputs")
        source = command("rev-parse", "HEAD")
        _, sources, _ = proof.source_inventory(repo, source)
        directory = repo / "evidence"; directory.mkdir()
        (directory / "config").mkdir(); (directory / "config/control.toml").write_bytes(config)
        build = repo / "build"
        compiled = {}
        for name in proof.REQUIRED_COMPILED:
            source_set, relative = name.split("/", 1)
            path = build / ("classes/java" if name.endswith(".class") else "resources") / source_set / relative
            path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(("synthetic class control: " + name).encode())
            compiled[name] = proof.digest(path)
        built = repo / proof.BUILT_PROVIDER; built.parent.mkdir(parents=True); built.write_bytes(b"synthetic built runtime only")
        manifest = {"schema": 1, "source": source, "storefront_only": True, "population_proof": True, "sources": sources,
                    "compiled": compiled, "runtime": {artifact.name: proof.digest(artifact), built.name: proof.digest(built)}}
        (directory / "population-source.json").write_text(json.dumps(manifest))
        return directory, build, built, source, runtime

    def test_complete_synthetic_input_inventory_is_hash_bound(self):
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp); directory, build, built, source, runtime = self.input_fixture(repo)
            result = proof.verify_inputs(directory, repo, build, built, source, runtime)
            self.assertEqual(len(proof.REQUIRED_COMPILED), result["compiled"])
            self.assertEqual(2, result["runtime"])

    def test_isolated_metadata_output_roots_bind_the_complete_frozen_native_inputs(self):
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp); directory, build, built, source, runtime = self.input_fixture(repo)
            for base in ("classes/java", "resources"):
                old = build / base / "cityProvider"
                if old.exists(): old.rename(old.with_name("cityProvider-metadata"))
            path = directory / "population-source.json"
            manifest = json.loads(path.read_text())
            manifest["schema"] = 2
            manifest["output_directories"] = {name: ["classes/java/" + ("cityProvider-metadata" if name == "cityProvider" else name),
                                                    "resources/" + ("cityProvider-metadata" if name == "cityProvider" else name)]
                                              for name in proof.SETS}
            path.write_text(json.dumps(manifest))
            self.assertEqual(len(proof.REQUIRED_COMPILED), proof.verify_inputs(directory, repo, build, built, source, runtime)["compiled"])

    def test_changed_omitted_or_added_source_compiled_runtime_and_config_fail(self):
        for change in ("source", "extra_source", "source_hash", "omitted_class", "class_bytes", "extra_class", "runtime", "config", "profile"):
            with self.subTest(change=change), tempfile.TemporaryDirectory() as temp:
                repo = Path(temp); directory, build, built, source, runtime = self.input_fixture(repo)
                manifest_path = directory / "population-source.json"
                manifest = json.loads(manifest_path.read_text())
                if change == "source": (repo / "addon/src/main/java/Original.java").write_text("changed")
                elif change == "extra_source": (repo / "addon/src/main/java/Unexpected.java").write_text("extra")
                elif change == "source_hash": manifest["sources"]["addon/build.gradle"] = "f"*64
                elif change == "omitted_class": manifest["compiled"].pop(next(iter(manifest["compiled"])))
                elif change == "class_bytes": next((build / "classes/java").rglob("*.class")).write_bytes(b"changed")
                elif change == "extra_class": (build / "classes/java/main/Unexpected.class").write_bytes(b"extra")
                elif change == "runtime": next(runtime.iterdir()).write_bytes(b"changed")
                elif change == "config": (repo / "overrides/config/control.toml").write_text("changed")
                else: manifest["population_proof"] = False
                manifest_path.write_text(json.dumps(manifest))
                with self.assertRaises(ValueError): proof.verify_inputs(directory, repo, build, built, source, runtime)

    def test_requested_frozen_git_object_does_not_require_the_checker_head(self):
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            command = lambda *args: subprocess.check_output(["git", "-C", str(repo), *args], text=True).strip()
            command("init", "-q")
            command("config", "user.email", "synthetic@example.invalid"); command("config", "user.name", "Synthetic control")
            for name in proof.CONTRACTS | {"addon/src/main/java/Original.java", "addon/src/cityProvider/java/Provider.java", "addon/src/cityStorefrontTest/java/Proof.java"}:
                path = repo / name; path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("{}" if name.endswith(".lock.json") else "original\n")
            command("add", "."); command("commit", "-qm", "synthetic frozen source")
            source = command("rev-parse", "HEAD")
            _, first, _ = proof.source_inventory(repo, source)
            (repo / "checker.txt").write_text("new checker outside original manifest\n")
            command("add", "."); command("commit", "-qm", "newer independent checker")
            self.assertNotEqual(source, command("rev-parse", "HEAD"))
            _, second, _ = proof.source_inventory(repo, source)
            self.assertEqual(first, second)
            self.assertNotIn("checker.txt", second)
            (repo / "addon/src/main/java/Original.java").write_text("different\n")
            self.assertNotEqual(first["addon/src/main/java/Original.java"], proof.digest(repo / "addon/src/main/java/Original.java"))


class SharedHomeSourceBindingControls(unittest.TestCase):
    def test_shared_home_fixture_binds_only_the_actual_original_git_object(self):
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            command = lambda *args: subprocess.check_output(["git", "-C", str(repo), *args], text=True).strip()
            command("init", "-q");command("config", "user.email", "synthetic@example.invalid");command("config", "user.name", "Synthetic control");command("config", "core.autocrlf", "false")
            for name in proof.CONTRACTS | {"addon/src/main/java/Original.java", "addon/src/cityProvider/java/Provider.java", "addon/src/cityStorefrontTest/java/Proof.java"}:
                path = repo / name;path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("{}" if name.endswith(".lock.json") else "synthetic original source\n")
            command("add", ".");command("commit", "-qm", "synthetic original source")
            old = command("rev-parse", "HEAD");_, original, _ = proof.source_inventory(repo, old)
            shared = "addon/src/nativeProofCommon/java/com/huntersandgates/test/city/NativeHomeFurniture.java"
            path = repo / shared;path.parent.mkdir(parents=True);path.write_text("synthetic shared input only\n")
            command("add", ".");command("commit", "-qm", "synthetic shared input")
            current = command("rev-parse", "HEAD");_, newer, _ = proof.source_inventory(repo, current)
            self.assertNotIn(shared, original);self.assertEqual(proof.digest(path), newer[shared])
            self.assertEqual(original, proof.source_inventory(repo, old)[1])
            path.write_text("altered current working input\n")
            self.assertNotEqual(proof.digest(path), newer[shared])
            self.assertEqual(newer, proof.source_inventory(repo, current)[1])


class PlazaAccessControls(unittest.TestCase):
    """Synthetic receipt controls only; no block, navigation or wage evidence."""
    def fixture(self):
        provider = "b" * 64
        row = endpoint("WORKSHOP", (3, 0), provider)
        row["connector"] = tag([{"x": x, "z": 8, "surface16": 1120, "physical": "e" * 64} for x in range(49, 30, -1)])
        prefix = "huntersgates:cityworld/minecraft:overworld/9/lot/"
        row["plaza"] = tag({"version": 1, "lots": [{"x": 2, "z": 0, "id": prefix + "2/0"}],
                            "road": {"x": 1, "z": 0, "id": prefix + "1/0"}})
        return row, provider

    def test_exact_plaza_receipt_keeps_business_identity_and_requires_its_explicit_policy(self):
        row, provider = self.fixture()
        current = proof.endpoint(row, provider)
        original = proof.endpoint(endpoint("WORKSHOP", (3, 0), provider), provider)
        self.assertEqual(current["id"], original["id"])
        self.assertNotEqual(current["canonical"], original["canonical"])
        self.assertTrue(current["canonical"].startswith("native_storefront_workshop_plaza_v1\n"))
        self.assertIn("native_plaza_access_v1\n", current["canonical"])
        row.pop("plaza")
        with self.assertRaises(ValueError): proof.endpoint(row, provider)

    def test_ground_stability_version_is_explicit_and_keeps_original_business_identity(self):
        row, provider = self.fixture()
        old = proof.endpoint(row, provider)
        row["plaza"].value["version"] = tag(2)
        current = proof.endpoint(row, provider)
        self.assertEqual(old["id"], current["id"])
        self.assertNotEqual(old["canonical"], current["canonical"])
        self.assertTrue(current["canonical"].startswith("native_storefront_workshop_plaza_v2\n"))
        self.assertIn("native_plaza_access_v2\n", current["canonical"])
        self.assertEqual(2, current["plaza"]["version"])

    def test_unknown_untraversed_duplicate_foreign_and_overlong_access_is_rejected(self):
        for defect in ("unknown", "version", "duplicate", "foreign", "road_is_plaza", "unused", "wrong_road", "gap", "overlong", "home"):
            row, provider = self.fixture(); access = row["plaza"].value
            if defect == "unknown": access["approved"] = NbtTag(1, 1)
            elif defect == "version": access["version"] = tag(3)
            elif defect == "duplicate": access["lots"].value.append(deepcopy(access["lots"].value[0]))
            elif defect == "foreign": access["lots"].value[0].value["id"] = tag("foreign/lot/2/0")
            elif defect == "road_is_plaza": access["road"] = deepcopy(access["lots"].value[0])
            elif defect == "unused": access["lots"].value.append(tag({"x": 4, "z": 0, "id": "huntersgates:cityworld/minecraft:overworld/9/lot/4/0"}))
            elif defect == "wrong_road": access["road"].value["x"] = tag(0)
            elif defect == "gap": row["connector"].value.pop(4)
            elif defect == "overlong": row["connector"] = tag([{"x": x, "z": 8, "surface16": 1120, "physical": "e" * 64} for x in range(49, 14, -1)])
            elif defect == "home":
                home = endpoint("HOUSE", (3, 0), provider); home["plaza"] = row["plaza"]; row = home
            with self.subTest(defect=defect), self.assertRaises(ValueError): proof.endpoint(row, provider)

    def test_obstruction_control_requires_the_original_head_cell_and_exact_restore(self):
        raw, provider = self.fixture(); value = proof.endpoint(raw, provider)
        row = {"position": [47, 71, 8], "before_block": "minecraft:air", "test_block": "minecraft:stone",
               "loaded_chunks_before": 2000, "loaded_chunks_after": 2000, "matches_before": True,
               "matches_blocked": False, "matches_restored": True, "block_restored_exactly": True,
               "forced_chunks_unchanged": True, "economic_owners_empty_before_and_after": True}
        report = {"plaza_obstruction_control": row, "checks": ["original_plaza_obstruction_rejected_and_exactly_restored_before_registration"]}
        proof.plaza_obstruction_control(report, value, True)
        for defect in ("position", "before_block", "test_block", "matches_before", "matches_blocked", "matches_restored",
                       "block_restored_exactly", "forced_chunks_unchanged", "economic_owners_empty_before_and_after", "loaded_chunks_after", "checks"):
            changed = deepcopy(report)
            if defect == "position": changed["plaza_obstruction_control"][defect] = [31, 71, 8]
            elif defect in {"before_block", "test_block"}: changed["plaza_obstruction_control"][defect] = "minecraft:stone" if defect == "before_block" else "minecraft:air"
            elif defect == "loaded_chunks_after": changed["plaza_obstruction_control"][defect] = 2001
            elif defect == "checks": changed["checks"] = []
            else: changed["plaza_obstruction_control"][defect] = not row[defect]
            with self.subTest(defect=defect), self.assertRaises(ValueError): proof.plaza_obstruction_control(changed, value, True)
        with self.assertRaises(ValueError): proof.plaza_obstruction_control(report, value, False)
        direct = proof.endpoint(endpoint("WORKSHOP", (3, 0), provider), provider)
        with self.assertRaises(ValueError): proof.plaza_obstruction_control(report, direct, True)

    def test_native_type_scene_and_property_boundaries_are_required_in_both_processes(self):
        raw, provider = self.fixture()
        endpoints = {"WORKSHOP": proof.endpoint(raw, provider),
                     "HOUSE": proof.endpoint(endpoint("HOUSE", (0, 0), provider), provider),
                     "POLICE": proof.endpoint(endpoint("POLICE", (1, 1), provider), provider)}
        report = {"declared_furniture": [], "chunks": [[0, 0], [1, 1], [3, 0], [2, 0], [1, 0]],
                  "observed_native_doors": [{"kind": kind, "position": list(e["door"]), "site": "SiteKey[countryId=0, cityId=0]",
                       "actual_home_distance_squared": sum((a-b)**2 for a, b in zip(e["door"], endpoints["HOUSE"]["door"]))} for kind, e in endpoints.items()],
                  "observed_plaza_access": [{"chunk": list(cell), "id": identity, "type": "RoadLot" if index else "ConcreteLot",
                       "road": bool(index), "schematic": "", "interior": "High Street" if index else "", "retail": ""}
                       for index, (cell, identity) in enumerate(endpoints["WORKSHOP"]["plaza"]["lots"] + [endpoints["WORKSHOP"]["plaza"]["road"]])]}
        proof.geometry(report, endpoints, False)
        for defect in ("type", "road", "schematic", "retail", "interior", "identity", "missing", "duplicate", "unknown", "scene", "property"):
            changed = deepcopy(report); owners = deepcopy(endpoints); row = changed["observed_plaza_access"][0]
            if defect == "type": row["type"] = "HouseLot"
            elif defect == "road": row["road"] = True
            elif defect == "schematic": row["schematic"] = "private_building"
            elif defect == "retail": row["retail"] = "CORNER_SHOP:HARDWARE"
            elif defect == "interior": row["interior"] = "School"
            elif defect == "identity": row["id"] = "foreign"
            elif defect == "missing": changed.pop("observed_plaza_access")
            elif defect == "duplicate": changed["observed_plaza_access"][1] = deepcopy(row)
            elif defect == "unknown": row["approved"] = True
            elif defect == "scene": changed["chunks"].remove([2, 0])
            elif defect == "property": owners["HOUSE"]["chunk"] = (2, 0)
            with self.subTest(defect=defect), self.assertRaises(ValueError): proof.geometry(changed, owners, False)


if __name__ == "__main__":
    unittest.main()
