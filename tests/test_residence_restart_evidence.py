"""Synthetic malformed-reader controls, never native gameplay qualification."""
from __future__ import annotations
import copy
import gzip
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid
import zlib
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_residence_restart import (FACILITY, LAYOUTS, OBSERVER_PROPERTIES, PHASE_TICKS, STABLE_TICKS,
    TEMPLATE, block_state, chunk_key, digest, identity, verify_native, verify_pair)

RUN = "11111111-1111-4111-8111-111111111111"
PLAYER = "44444444-4444-4444-8444-444444444444"
CHUNKS = [[x, z] for z in range(19, 23) for x in range(19, 23)]


def pair():
    families, people, assignments = [], [], []
    for unit in range(12):
        household = identity(f"household:{FACILITY}:{unit}")
        members = [identity(f"civilian:{FACILITY}:{unit}:{i}") for i in range(2)]
        families.append(dict(id=household, home=FACILITY, members=members))
        a, b, c, d, bedx, bedz, sx, sz = LAYOUTS[unit % 4]; y = 81 + unit // 4 * 5
        for member, person in enumerate(members):
            people.append(dict(id=person, household=household, home=FACILITY, location=FACILITY, destination="", workplace="",
                               gold=200, health=20, routine="HOME", country=0, city=0))
            assignments.append(dict(person=person, household=household, unit=unit, bed=[320 + bedx + 3 * member, y, 320 + bedz],
                                    storage=[[320 + sx, y, 320 + sz]], room=[320 + a, y, 320 + b, 320 + c, y + 3, 320 + d]))
    property = dict(id=FACILITY, kind="APARTMENT", locked=True, listed=False,
                    owner=dict(kind="CIVILIAN", id=families[0]["members"][0]), guests=[p["id"] for p in people])
    owners = dict(infrastructure="a" * 64, initialCapital=1_000_000, externalInflow=0, externalOutflow=0,
                  publicFunds=[dict(country=0, amount=995_200)], properties=[property], households=families,
                  businesses=[], density=24, civilians=people)
    base = dict(facility=FACILITY, plan="a" * 64, template=TEMPLATE, money=1_000_000, owners=owners, assignments=assignments, initial_day=18_000)
    def state(tick, day, sleeping, age):
        bodies = [dict(id=r["person"], tick_count=age, position=[r["bed"][0] + .5, r["bed"][1] + .6875, r["bed"][2] + .5],
                       sleeping=True, bed=r["bed"], health=20.0) for r in assignments] if sleeping else []
        return dict(tick=tick, day=day, bodies=bodies, occupied_beds=24 if sleeping else 0, reserved_beds=24 if sleeping else 0,
                    people=24, households=12, money=1_000_000)
    files = {name: "a" * 64 for name in ("level.dat", "data/hunter_society.dat", "data/huntersgates_infrastructure.dat", "data/chunks.dat",
             "playerdata/" + PLAYER + ".dat", "region/r.0.0.mca", "entities/r.0.0.mca", "poi/r.0.0.mca")}
    common = dict(schema=1, run=RUN, world=str(Path("/isolated/native-world").resolve()), native_seed=606, tick_rate=20, phase_tick_limit=PHASE_TICKS,
                  stable_tick_limit=STABLE_TICKS, stable_sleep_ticks=STABLE_TICKS, native_stop_returned=True, native_views_retired=24,
                  native_bed_occupation_released=True, native_poi_tickets_released=True, observer=PLAYER, chunks=CHUNKS,
                  baseline=base, society_file="data/hunter_society.dat", infrastructure_file="data/huntersgates_infrastructure.dat",
                  witness_sha256="b" * 64, owner_sha256=files)
    a = dict(copy.deepcopy(common), stage="checkpoint", status="checkpoint_saved", pid=1001, boot_time=0, prepared_tick=10,
             all_sleeping_tick=45, saved_time=65, saved_day=18_055, fresh_fixture_constructions=1, fresh_night_changes=1, resume_night_changes=0,
             process_started="2026-12-08T12:00:00Z", finished="2026-12-08T12:00:20Z", publications={p["id"]: 30 for p in people},
             sleeping_observation=state(45, 18_035, True, 15), before_retirement=state(65, 18_055, True, 35), after_retirement=state(65, 18_055, False, 0))
    b = dict(copy.deepcopy(common), stage="resume", status="passed", pid=1002, boot_time=65, prepared_tick=65,
             all_sleeping_tick=90, saved_time=110, saved_day=18_100, component_bound_tick=66,
             process_started="2026-12-08T12:00:30Z", finished="2026-12-08T12:00:50Z", publications={p["id"]: 70 for p in people},
             sleeping_observation=state(90, 18_080, True, 20), before_retirement=state(110, 18_100, True, 40), after_retirement=state(110, 18_100, False, 0),
             previous_witness_sha256="b" * 64, exact_saved_citylife_loaded=True, exact_saved_infrastructure_loaded=True, original_forced_chunks_loaded=True,
             native_playerdata_loaded=True, original_bodies_absent=True, exact_native_barrels_loaded=True, native_bed_occupation_loaded_free=True,
             native_poi_tickets_loaded_free=True, native_entity_chunks_ready=True, resume_fixture_constructions=0, resume_chunk_tickets_added=0,
             resume_item_assignments=0, resume_population_assignments=0, resume_night_changes=0)
    for row in (a, b):
        row.update(retirement_owner="native_shutdown_drain", stop_requested_while_all_sleeping=True, explicit_view_discards=0,
                   stop_requested_tick=row["saved_time"], native_removals={p["id"]: "UNLOADED_TO_CHUNK" for p in people})
        row["native_leaves"] = {r["person"]: dict(tick=row["saved_time"], sleeping=True, registered=True, removed=False,
            head_occupied=True, foot_occupied=True, bed=r["bed"], home=r["bed"], health=20.0) for r in assignments}
        row["native_chunk_unloads"] = [dict(chunk=chunk, tick=row["saved_time"], original_chunk=True,
            beds=[dict(head=r["bed"], head_occupied=False, foot_occupied=False, free_tickets=1)
                  for r in assignments if [r["bed"][0] // 16, r["bed"][2] // 16] == chunk]) for chunk in CHUNKS]
    host = dict(schema=1, status="passed", run=RUN, source="a" * 40, source_mode="exact_committed", observer_properties=OBSERVER_PROPERTIES,
                phase_tick_limit=PHASE_TICKS, stable_tick_limit=STABLE_TICKS, checkpoint_pid=1001, resume_pid=1002, checkpoint_exit=0, resume_exit=0,
                checkpoint_timed_out=False, resume_timed_out=False, before_resume_owner_sha256=copy.deepcopy(files))
    return a, b, host


class Ints(list): pass
class Longs(list): pass


def text(value):
    raw = value.encode(); return struct.pack(">H", len(raw)) + raw


def payload(value):
    if type(value) is dict:
        return 10, b"".join(bytes([kind]) + text(key) + raw for key, val in value.items() for kind, raw in [payload(val)]) + b"\0"
    if isinstance(value, Ints): return 11, struct.pack(">i", len(value)) + b"".join(struct.pack(">i", v) for v in value)
    if isinstance(value, Longs): return 12, struct.pack(">i", len(value)) + b"".join(struct.pack(">q", v) for v in value)
    if type(value) is bytes: return 7, struct.pack(">i", len(value)) + value
    if type(value) is str: return 8, text(value)
    if type(value) is int: return (3, struct.pack(">i", value)) if -(2**31) <= value < 2**31 else (4, struct.pack(">q", value))
    if type(value) is float: return 6, struct.pack(">d", value)
    if type(value) is list:
        pairs = [payload(v) for v in value]; kind = pairs[0][0] if pairs else 10
        assert all(k == kind for k, _ in pairs)
        return 9, bytes([kind]) + struct.pack(">i", len(value)) + b"".join(raw for _, raw in pairs)
    raise TypeError(type(value))


def raw_nbt(value): return b"\x0a\0\0" + payload(value)[1]
def uuid_tag(value): return Ints(struct.unpack(">4i", uuid.UUID(value).bytes))


def region(path, chunks):
    header = bytearray(8192); contents = bytearray(); offset = 2
    for (x, z), value in chunks.items():
        compressed = zlib.compress(raw_nbt(value)); entry = struct.pack(">I", len(compressed) + 1) + b"\x02" + compressed
        sectors = (len(entry) + 4095) // 4096; index = 4 * ((x % 32) + 32 * (z % 32))
        header[index:index + 4] = ((offset << 8) | sectors).to_bytes(4, "big")
        contents.extend(entry + b"\0" * (sectors * 4096 - len(entry))); offset += sectors
    path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(header + contents)


def section(y, blocks):
    palette = [{"Name": "minecraft:air"}]; entries = [0] * 4096
    for (x, by, z), state in blocks.items():
        if by // 16 != y: continue
        if state not in palette: palette.append(state)
        entries[(by & 15) * 256 + (z & 15) * 16 + (x & 15)] = palette.index(state)
    bits = max(4, (len(palette) - 1).bit_length()); width = 64 // bits; data = []
    for start in range(0, 4096, width):
        word = sum(entry << (index * bits) for index, entry in enumerate(entries[start:start + width]))
        data.append(word if word < 2**63 else word - 2**64)
    return {"Y": y, "block_states": {"palette": palette, "data": Longs(data)}}


def native_fixture(case, row, prior, mutate=None):
    """Small synthetic native-format bytes are only negative reader inputs."""
    root = case / ("checkpoint-native-files" if prior else "native-world"); base = row["baseline"]
    city = copy.deepcopy(base["owners"]); services = {"citylife": json.dumps(city).encode()}
    rooms = [dict(kind="reception", min_x=323, min_y=81, min_z=323, max_x=330, max_y=84, max_z=330)]
    rooms += [dict(kind="residence", min_x=323, min_y=81 + floor * 5, min_z=323, max_x=348, max_y=84 + floor * 5, max_z=348) for floor in range(3)]
    facility = dict(id=FACILITY, kind="APARTMENT", country=0, city=0, min_x=320, min_z=320, max_x=351, max_z=351,
                    y=80, facing="NORTH", template=TEMPLATE, rooms=rooms)
    infrastructure = dict(schema=2, seed=7, geometry="a" * 64, roads="b" * 64, fingerprint=base["plan"], facilities=[facility], omissions=[], coasts=[], islands=[],
                          completed=Longs(chunk_key(x, z) for x in (20, 21) for z in (20, 21)))
    barrels, beds, blocks = {}, {}, {}
    for unit in range(12):
        row_unit = next(r for r in base["assignments"] if r["unit"] == unit); x, y, z = row_unit["storage"][0]
        barrel = dict(id="minecraft:barrel", x=x, y=y, z=z, Items=[])
        if unit == 0:
            barrel["Items"] = [dict(Slot=0, id="minecraft:paper", count=3, components={
                "minecraft:custom_name": json.dumps({"text": "Residence restart " + RUN}),
                "minecraft:custom_data": dict(run=RUN, household=uuid_tag(identity(f"household:{FACILITY}:0")))})]
        barrels[str(unit)] = barrel; blocks[x, y, z] = {"Name": "minecraft:barrel", "Properties": {"facing": "up", "open": "false"}}
    for assignment in base["assignments"]:
        x, y, head_z = assignment["bed"]
        for offset in (0, 1):
            z = head_z - offset
            state = {"Name": "minecraft:light_blue_bed", "Properties": {"facing": "south", "occupied": "false", "part": "head" if offset == 0 else "foot"}}
            beds[f"{x}, {y}, {z}"] = dict(x=x, y=y, z=z, state=copy.deepcopy(state)); blocks[x, y, z] = state
    observer = dict(id=uuid_tag(PLAYER), name="Synthetic_reader", gold=0, x=335.5, y=81.0, z=321.5, mode=1)
    forced = Longs(chunk_key(x, z) for x, z in CHUNKS)
    witness = dict(run=RUN, stage=row["stage"], seed=606, saved_time=row["saved_time"], saved_day=row["saved_day"], baseline_json=json.dumps(base).encode(),
                   services=services, infrastructure=infrastructure, barrels=barrels, beds=beds, observer=observer, chunks=forced, all_forced_chunks=forced)
    documents = {"level.dat": {"Data": dict(Time=row["saved_time"], DayTime=row["saved_day"], WorldGenSettings=dict(seed=606))},
                 row["society_file"]: {"data": {"huntersgates_society_services": services}}, row["infrastructure_file"]: {"data": infrastructure},
                 "data/chunks.dat": {"data": {"Forced": forced}},
                 "playerdata/" + PLAYER + ".dat": dict(UUID=uuid_tag(PLAYER), Pos=[335.5, 81.0, 321.5], playerGameType=1, Inventory=[])}
    entity_chunks = {(20, 20): {"Position": Ints([20, 20]), "Entities": []}}
    poi_chunks = {}
    for assignment in base["assignments"]:
        head = assignment["bed"]; x, y, z = head
        chunk = poi_chunks.setdefault((x // 16, z // 16), {"Sections": {}})
        saved_section = chunk["Sections"].setdefault(str(y // 16), {"Valid": 1, "Records": []})
        saved_section["Records"].append(dict(pos=Ints(head), type="minecraft:home", free_tickets=1))
    # Only reader controls use this synthetic POI carrier. It is never loaded
    # by a Minecraft process or accepted as the host's gameplay evidence.
    documents["synthetic-poi-controls"] = poi_chunks
    if mutate: mutate(witness, documents, blocks, entity_chunks)
    documents.pop("synthetic-poi-controls")
    for relative, value in documents.items():
        path = root / relative; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(gzip.compress(raw_nbt(value)))
    chunks = {}
    for cx in (20, 21):
        for cz in (20, 21):
            local = {pos: state for pos, state in blocks.items() if pos[0] // 16 == cx and pos[2] // 16 == cz}
            chunks[cx, cz] = dict(xPos=cx, zPos=cz, sections=[section(y, local) for y in sorted({p[1] // 16 for p in local})],
                                 block_entities=[dict(b, keepPacked=0) for b in barrels.values() if b["x"] // 16 == cx and b["z"] // 16 == cz])
    region(root / "region/r.0.0.mca", chunks); region(root / "entities/r.0.0.mca", entity_chunks); region(root / "poi/r.0.0.mca", poi_chunks)
    case.mkdir(parents=True, exist_ok=True); (case / (row["stage"] + ".nbt")).write_bytes(gzip.compress(raw_nbt(witness)))
    row["owner_sha256"] = {path.relative_to(root).as_posix(): digest(path) for path in root.rglob("*") if path.is_file()}
    return root, witness


class ResidenceRestartEvidenceTest(unittest.TestCase):
    def reject(self, mutate):
        a, b, host = pair(); mutate(a, b, host)
        with self.assertRaises(ValueError): verify_pair(a, b, host)

    def test_complete_synthetic_pair_keeps_its_limited_normal_reopen_scope(self):
        result = verify_pair(*pair())
        self.assertEqual(24, result["canonical_people"]); self.assertTrue(result["new_jvm"])
        self.assertTrue(result["automatic_shutdown_of_sleepers"])
        self.assertFalse(result["natural_generation"]); self.assertFalse(result["walking_journey"]); self.assertFalse(result["crash_atomicity"])

    def test_accepts_native_bed_top_settle_and_bounded_horizontal_drift(self):
        a, b, host = pair()
        for phase in (a, b):
            for name in ("sleeping_observation", "before_retirement"):
                for body in phase[name]["bodies"]:
                    bed = body["bed"]
                    body["position"] = [bed[0] + .6338062992, bed[1] + 9 / 16, bed[2] + .6337934651]
        self.assertTrue(verify_pair(a, b, host)["automatic_shutdown_of_sleepers"])

    def test_rejects_sleeping_body_outside_head_or_native_height_envelope(self):
        for offset in ((-.001, 9 / 16, .5), (1.001, 9 / 16, .5),
                       (.5, 9 / 16, -.001), (.5, 9 / 16, 1.001),
                       (.5, 9 / 16 - .001, .5), (.5, 11 / 16 + .001, .5)):
            with self.subTest(offset=offset):
                def mutate(a, b, host):
                    body = b["before_retirement"]["bodies"][0]
                    body["position"] = [value + delta for value, delta in zip(body["bed"], offset)]
                self.reject(mutate)

    def test_rejects_same_process_or_unsaved_stop(self):
        self.reject(lambda a, b, h: (b.update(pid=a["pid"]), h.update(resume_pid=a["pid"])))
        self.reject(lambda a, b, h: b.update(native_stop_returned=False))
        self.reject(lambda a, b, h: h.update(resume_timed_out=True))

    def test_rejects_fixture_retirement_instead_of_automatic_native_shutdown(self):
        self.reject(lambda a, b, h: b.update(retirement_owner="fixture_discard"))
        self.reject(lambda a, b, h: b.update(explicit_view_discards=24))
        self.reject(lambda a, b, h: b.update(stop_requested_while_all_sleeping=False))
        self.reject(lambda a, b, h: next(iter(b["native_leaves"].values())).update(sleeping=False))
        self.reject(lambda a, b, h: next(iter(b["native_leaves"].values())).update(removed=True))
        self.reject(lambda a, b, h: b["native_removals"].update({next(iter(b["native_removals"])): "DISCARDED"}))

    def test_rejects_missing_native_unload_or_bed_release_before_save(self):
        self.reject(lambda a, b, h: b["native_chunk_unloads"].pop())
        self.reject(lambda a, b, h: b["native_chunk_unloads"][0].update(original_chunk=False))
        self.reject(lambda a, b, h: next(v for v in b["native_chunk_unloads"] if v["beds"])["beds"][0].update(foot_occupied=True))
        self.reject(lambda a, b, h: next(v for v in b["native_chunk_unloads"] if v["beds"])["beds"][0].update(free_tickets=0))

    def test_rejects_resume_fixture_or_clock_reconstruction(self):
        for key in ("resume_fixture_constructions", "resume_chunk_tickets_added", "resume_item_assignments", "resume_population_assignments", "resume_night_changes"):
            self.reject(lambda a, b, h, key=key: b.update({key: 1}))
        self.reject(lambda a, b, h: b.update(boot_time=b["boot_time"] + 1))
        self.reject(lambda a, b, h: b.update(saved_day=b["saved_day"] + 1))

    def test_rejects_duplicate_beds_or_new_household(self):
        self.reject(lambda a, b, h: a["baseline"]["assignments"][1].update(bed=a["baseline"]["assignments"][0]["bed"]))
        self.reject(lambda a, b, h: b["baseline"]["owners"]["households"][0].update(home="foreign"))
        self.reject(lambda a, b, h: b["baseline"]["owners"]["civilians"][0].update(gold=201))

    def test_rejects_inactive_bodies_and_shortened_occupation(self):
        self.reject(lambda a, b, h: b["sleeping_observation"]["bodies"][0].update(sleeping=False))
        self.reject(lambda a, b, h: b["before_retirement"]["bodies"][0].update(tick_count=20))
        self.reject(lambda a, b, h: b["after_retirement"].update(occupied_beds=1))
        self.reject(lambda a, b, h: b.update(stable_sleep_ticks=1))

    def test_rejects_missing_publication_and_changed_observer_profile(self):
        self.reject(lambda a, b, h: b["publications"].pop(next(iter(b["publications"]))))
        self.reject(lambda a, b, h: h.update(observer_properties=OBSERVER_PROPERTIES[:-1]))
        self.reject(lambda a, b, h: b.update(phase_tick_limit=PHASE_TICKS + 100))
        self.reject(lambda a, b, h: h["before_resume_owner_sha256"].update({"level.dat": "c" * 64}))

    def test_native_palette_reads_signed_words_and_rejects_truncation(self):
        pos = [15, 95, 15]; expected = {"Name": "minecraft:light_blue_bed"}
        palette = [{"Name": "minecraft:" + name} for name in ("air", "stone", "dirt", "grass_block", "glass", "oak_log", "oak_planks", "bedrock")]
        # Last four-bit cell is palette entry eight in a negative signed long.
        chunk = {"sections": [{"Y": 5, "block_states": {"palette": palette + [expected], "data": [0] * 255 + [-(2**63)]}}]}
        self.assertEqual(expected, block_state(chunk, pos))
        chunk["sections"][0]["block_states"]["data"].pop()
        with self.assertRaises(ValueError): block_state(chunk, pos)

    def test_native_five_bit_palette_starts_a_new_word_without_straddling(self):
        palette = [{"Name": f"reader:entry_{i}"} for i in range(17)]
        words = [0] * 342; words[1] = 16
        chunk = {"sections": [{"Y": 5, "block_states": {"palette": palette, "data": words}}]}
        self.assertEqual(palette[16], block_state(chunk, [12, 80, 0]))

    def test_reads_synthetic_native_bytes_only_as_reader_controls(self):
        for index in (0, 1):
            with tempfile.TemporaryDirectory() as directory:
                row = pair()[index]; case = Path(directory); native_fixture(case, row, index == 0)
                result = verify_native(case, row, index == 0)
                self.assertEqual(48, result["native_released_bed_halves"]); self.assertEqual(3, result["native_component_papers"])
                self.assertEqual(0, result["native_saved_civilian_bodies"])

    def reject_native(self, mutation):
        with tempfile.TemporaryDirectory() as directory:
            row = pair()[1]; case = Path(directory); native_fixture(case, row, False, mutation)
            with self.assertRaises(ValueError): verify_native(case, row, False)

    def test_rejects_actual_native_bed_still_occupied(self):
        def mutate(w, docs, blocks, entities):
            pos = next(iter(w["beds"].values())); blocks[pos["x"], pos["y"], pos["z"]]["Properties"]["occupied"] = "true"
        self.reject_native(mutate)

    def test_rejects_actual_native_bed_poi_still_reserved(self):
        def mutate(w, docs, blocks, entities):
            first = next(iter(docs["synthetic-poi-controls"].values()))
            next(iter(first["Sections"].values()))["Records"][0]["free_tickets"] = 0
        self.reject_native(mutate)

    def test_rejects_actual_container_component_or_quantity_changes(self):
        self.reject_native(lambda w, d, b, e: w["barrels"]["0"]["Items"][0].update(count=4))
        self.reject_native(lambda w, d, b, e: w["barrels"]["0"]["Items"][0]["components"]["minecraft:custom_data"].update(run=PLAYER))
        self.reject_native(lambda w, d, b, e: w["barrels"]["1"]["Items"].append(dict(Slot=0, id="minecraft:paper", count=3)))

    def test_rejects_saved_civilian_even_as_native_passenger(self):
        person = pair()[0]["baseline"]["assignments"][0]["person"]
        self.reject_native(lambda w, d, b, e: e[20, 20]["Entities"].append(dict(id="minecraft:boat", UUID=uuid_tag(PLAYER),
                          Passengers=[dict(id="minecraft:villager", UUID=uuid_tag(person))])))

    def test_rejects_changed_native_rooms_and_clocks(self):
        self.reject_native(lambda w, d, b, e: w["infrastructure"]["facilities"][0].update(template="modern_furnished_v4"))
        self.reject_native(lambda w, d, b, e: w["infrastructure"]["facilities"][0]["rooms"][1].update(max_x=349))
        self.reject_native(lambda w, d, b, e: d["level.dat"]["Data"].update(DayTime=19_000))


if __name__ == "__main__": unittest.main()
