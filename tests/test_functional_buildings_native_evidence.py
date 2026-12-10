"""Synthetic malformed-reader controls, never native gameplay qualification."""
from __future__ import annotations

import copy
import gzip
import json
from pathlib import Path
import shutil
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from test_confirmed_cargo_restart_evidence import Longs, raw_nbt
import verify_city_construction_native as construction
from verify_functional_buildings_native import (DIMENSIONS, KINDS, TEMPLATE, chunk_key, digest,
    expected_fixtures, functional_record, identity, verify)

SOURCE, PLAN = "a" * 40, "b" * 64


class NativeFormatFixture:
    """Small native-format files solely for reader rejection tests."""
    def __init__(self, root: Path):
        self.root, self.world, self.result = root, root / "world", root / "result.json"
        self.world.mkdir(parents=True)
        self.chunks = {}
        facilities, rows, properties, households, civilians, completed = [], [], [], [], [], []
        for index, kind in enumerate(KINDS):
            x, z, y = 96 * index, 0, 80
            width, depth = DIMENSIONS[kind]
            key = f"f/0/0/{kind.lower()}/{1 if kind == 'HOUSE' else 0}"
            facility = dict(id=key, kind=kind, country=0, city=0, template=TEMPLATE if index < 2 else "modern_furnished_v4",
                            min_x=x, min_z=z, max_x=x + width - 1, max_z=z + depth - 1, y=y, facing="NORTH", rooms=[])
            if kind == "TRAINING_CENTER":
                facility["rooms"] = [dict(kind="observation", min_x=x + 13, min_y=81, min_z=13,
                                          max_x=x + 21, max_y=84, max_z=19)]
            facilities.append(facility)
            required = [[cx, cz] for cz in range(z // 16, (z + depth - 1) // 16 + 1)
                        for cx in range(x // 16, (x + width - 1) // 16 + 1)]
            completed += [chunk_key(cx, cz) for cx, cz in required]
            for cx, cz in required:
                self.chunks[cx, cz] = dict(xPos=cx, zPos=cz, Status="minecraft:full", sections=[], block_entities=[])
            families = []
            for unit in range(12 if kind == "APARTMENT" else 1 if kind == "HOUSE" else 0):
                family = identity(f"household:{key}:{unit}")
                members = [identity(f"civilian:{key}:{unit}:{member}") for member in range(2)]
                families.append(dict(id=family, members=members))
                households.append(dict(id=family, home=key, members=members))
                civilians += [dict(id=member, household=family, home=key, country=0, city=0) for member in members]
            prop = dict(id=key, kind=kind, country=0, city=0, listed=False, guests=[member for family in families for member in family["members"]])
            if families:
                prop["owner"] = dict(kind="CIVILIAN", id=identity(f"civilian:{key}:0:0"))
            properties.append(prop)
            fixtures = expected_fixtures(facility)
            rows.append(dict(facility=key, kind=kind, template=facility["template"], country=0, city=0,
                             ready=True, property_registered=True, native_chunks=required,
                             households=sorted(families, key=lambda family: family["id"]), fixtures=fixtures))
            for cell in fixtures:
                px, py, pz = cell["position"]
                chunk = self.chunks[px // 16, pz // 16]
                section = next((section for section in chunk["sections"] if section["Y"] == py // 16), None)
                if section is None:
                    section = {"Y": py // 16, "block_states": {"palette": [{"Name": "minecraft:air"}], "data": Longs([0] * 256)}}
                    chunk["sections"].append(section)
                states = section["block_states"]
                state = dict(Name=cell["block"], Properties=cell["properties"].copy())
                if state not in states["palette"]:
                    states["palette"].append(state)
                palette_index = states["palette"].index(state)
                slot = (py & 15) * 256 + (pz & 15) * 16 + (px & 15)
                states["data"][slot // 16] |= palette_index << ((slot % 16) * 4)
                if cell["kind"] in ("barrel", "lectern"):
                    entity = dict(id=cell["block"], x=px, y=py, z=pz, keepPacked=0)
                    if cell["kind"] == "barrel":
                        entity["Items"] = []
                    chunk["block_entities"].append(entity)
        for chunk in self.chunks.values():
            for section in chunk["sections"]:
                section["block_states"]["data"] = Longs(word if word < 2**63 else word - 2**64 for word in section["block_states"]["data"])
        self.city = dict(schema=1, infrastructure=PLAN, properties=properties, households=households, civilians=civilians)
        self.infrastructure = dict(schema=2, seed=9, geometry="c" * 64, roads="d" * 64, fingerprint=PLAN,
                                   facilities=facilities, omissions=[], coasts=[], islands=[], completed=Longs(completed))
        hospital = "f/0/0/hospital/0"
        checks = [dict(name="existing_owners_and_final_native_grades_active", city_sites=1, admitted=1, facilities=4,
                       roads="d" * 64, rail="e" * 64, infrastructure=PLAN),
                  dict(name="facility_is_not_ready_from_metadata", facility=hospital, required_chunks=1),
                  dict(name="actual_original_hospital_constructed_and_ready", facility=hospital, full_chunks=1,
                       beds=2, doors=2, rooms=2, block_sha256="f" * 64),
                  dict(name="original_native_water_columns_retained", height=384, matching_blocks=384,
                       waterway_probes=0, accepted_connections=0, waterway_fingerprint="f" * 64),
                  dict(name="native_fleet_assignments_reject_disconnected_country_hubs", physical_movement_claim=False),
                  dict(name="actual_native_roads_surface_constructed", block="roads:asphalt", layers=16,
                       head_clear=True, policy="roads_2_0_layered_half_steps_v1", sample=[0, 80, -16])]
        self.data = dict(schema=2, status="passed", mode="fresh", source=SOURCE, native_version="7.3.1+hg.civilization.2",
                         native_stop_completed=True, elapsed_ms=1000, traffic_mode=False, traffic_corners=False, checks=checks,
                         functional_buildings=dict(schema=1, plan_sha256=PLAN, mode="fresh", pid=1001,
                             process_started="2026-12-08T12:00:00Z", fresh_unready=True, facilities=rows))
        self.save_nbt(self.world / "level.dat", {"Data": {"WorldGenSettings": {"seed": 9}}})
        for owner in construction.OWNERS:
            self.save_nbt(self.world / "data" / (owner + ".dat"), {"data": {"synthetic_reader_fixture": "not gameplay evidence"}})
        self.save_owners()
        self.save_regions()
        self.save_report()

    @staticmethod
    def save_nbt(path: Path, value: dict):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(gzip.compress(raw_nbt(value), mtime=0))

    def save_owners(self):
        self.save_nbt(self.world / "data/hunter_society.dat", {"data": {"huntersgates_society_services": {"citylife": json.dumps(self.city).encode()}}})
        self.save_nbt(self.world / "data/huntersgates_infrastructure.dat", {"data": self.infrastructure})
        self.data["saved_owner_sha256"] = {owner + ".dat": digest(self.world / "data" / (owner + ".dat")) for owner in construction.OWNERS}
        self.data["functional_society_sha256"] = digest(self.world / "data/hunter_society.dat")

    def save_regions(self):
        regions = {}
        for (x, z), chunk in self.chunks.items():
            regions.setdefault((x // 32, z // 32), []).append((x, z, chunk))
        for (rx, rz), chunks in regions.items():
            output = bytearray(8192)
            for x, z, chunk in chunks:
                compressed = zlib.compress(raw_nbt(chunk))
                entry = struct.pack(">I", len(compressed) + 1) + b"\x02" + compressed
                sectors = (len(entry) + 4095) // 4096
                offset = 4 * ((x % 32) + 32 * (z % 32))
                output[offset:offset + 4] = (((len(output) // 4096) << 8) | sectors).to_bytes(4, "big")
                output += entry + b"\0" * (sectors * 4096 - len(entry))
            path = self.world / f"region/r.{rx}.{rz}.mca"
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(output)

    def save_report(self):
        self.result.write_text(json.dumps(self.data, indent=2) + "\n")

    def check(self):
        self.save_report()
        return verify(self.result, self.world, SOURCE)

    def reopen(self):
        original = self.root / "fresh"
        shutil.copytree(self.world, original / "world")
        shutil.copy2(self.result, original / "result.json")
        self.data.update(mode="reopen", previous_result_sha256=digest(original / "result.json"))
        self.data["checks"][1]["name"] = "facility_ready_from_actual_previous_construction"
        self.data["checks"].append(dict(name="real_reopen_restores_frozen_city_construction",
                                        same_facility=self.data["checks"][1]["facility"], resurveyed_city_terrain=False))
        self.data["functional_buildings"].update(mode="reopen", pid=1002, process_started="2026-12-08T12:01:00Z", fresh_unready=False)
        self.save_report()
        return original / "result.json", original / "world"


class FunctionalBuildingsNativeEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.fixture = NativeFormatFixture(Path(self.temporary.name))

    def test_reader_accepts_complete_synthetic_format_without_claiming_native_gameplay(self):
        observed = self.fixture.check()
        self.assertEqual((observed["facilities"], observed["households"], observed["civilians"], observed["fixtures"]), (4, 13, 26, 67))
        self.assertIn("no paid-action", observed["scope"])

    def test_original_full_construction_gate_cannot_be_replaced_by_functional_rows(self):
        self.fixture.data["checks"].pop(2)
        with self.assertRaisesRegex(ValueError, "physical construction checks"):
            self.fixture.check()

    def test_stopped_society_bytes_must_match_their_native_stop_hash(self):
        self.fixture.data["functional_society_sha256"] = "0" * 64
        with self.assertRaisesRegex(ValueError, "Society owner hash"):
            self.fixture.check()

    def test_record_rejects_reordered_population_duplicate_cells_and_metadata_only_readiness(self):
        original = copy.deepcopy(self.fixture.data)
        mutations = [lambda r: r["facilities"].reverse(),
                     lambda r: r["facilities"][0]["households"][0]["members"].reverse(),
                     lambda r: r["facilities"][0].update(ready=False),
                     lambda r: r["facilities"][0]["fixtures"].__setitem__(1, copy.deepcopy(r["facilities"][0]["fixtures"][0])),
                     lambda r: r.update(fresh_unready=1)]
        for mutation in mutations:
            with self.subTest(mutation=mutation):
                self.fixture.data = copy.deepcopy(original)
                mutation(self.fixture.data["functional_buildings"])
                with self.assertRaises(ValueError):
                    self.fixture.check()

    def test_actual_full_chunk_and_original_completion_receipts_are_required(self):
        chunk = next(iter(self.fixture.chunks.values()))
        chunk["Status"] = "minecraft:features"
        self.fixture.save_regions()
        with self.assertRaisesRegex(ValueError, "FULL chunk"):
            self.fixture.check()
        chunk["Status"] = "minecraft:full"
        self.fixture.save_regions()
        self.fixture.infrastructure["completed"].pop(0)
        self.fixture.save_owners()
        with self.assertRaisesRegex(ValueError, "completion"):
            self.fixture.check()

    def test_actual_palette_must_contain_the_recorded_free_bed(self):
        section = self.fixture.chunks[0, 0]["sections"][0]
        next(state for state in section["block_states"]["palette"] if state.get("Properties", {}).get("part") == "head")["Properties"]["occupied"] = "true"
        self.fixture.save_regions()
        with self.assertRaisesRegex(ValueError, "palette state"):
            self.fixture.check()

    def test_native_empty_barrel_rejects_contents_deferred_loot_and_components(self):
        barrel = next(entity for chunk in self.fixture.chunks.values() for entity in chunk["block_entities"] if entity["id"] == "minecraft:barrel")
        original = copy.deepcopy(barrel)
        for fields in ({"Items": [dict(id="minecraft:diamond", count=1, Slot=0)]},
                       {"LootTable": "minecraft:chests/simple_dungeon"},
                       {"components": {"minecraft:container": []}}):
            with self.subTest(fields=fields):
                barrel.clear(); barrel.update(copy.deepcopy(original)); barrel.update(fields)
                self.fixture.save_regions()
                with self.assertRaisesRegex(ValueError, "barrel contains"):
                    self.fixture.check()

    def test_actual_lectern_requires_its_original_block_entity(self):
        chunk = next(chunk for chunk in self.fixture.chunks.values() if any(entity["id"] == "minecraft:lectern" for entity in chunk["block_entities"]))
        chunk["block_entities"].clear()
        self.fixture.save_regions()
        with self.assertRaisesRegex(ValueError, "block entity"):
            self.fixture.check()

    def test_saved_society_cannot_borrow_a_property_or_household_from_another_home(self):
        original = copy.deepcopy(self.fixture.city)
        mutations = [lambda c: c["properties"][0].update(kind="HOUSE"),
                     lambda c: c["households"][0].update(home="f/0/0/house/1"),
                     lambda c: c["civilians"][0].update(household=identity("foreign household")),
                     lambda c: c["civilians"].append(copy.deepcopy(c["civilians"][0])),
                     lambda c: c["properties"][0]["owner"].update(id=c["civilians"][1]["id"])]
        for mutation in mutations:
            with self.subTest(mutation=mutation):
                self.fixture.city = copy.deepcopy(original)
                mutation(self.fixture.city)
                self.fixture.save_owners()
                with self.assertRaises(ValueError):
                    self.fixture.check()

    def test_reopen_requires_both_real_format_worlds_and_a_later_distinct_process(self):
        old_result, old_world = self.fixture.reopen()
        self.assertEqual(verify(self.fixture.result, self.fixture.world, SOURCE, True, old_result, old_world)["mode"], "reopen")
        with self.assertRaisesRegex(ValueError, "distinct immutable"):
            verify(self.fixture.result, self.fixture.world, SOURCE, True, old_result, self.fixture.world)
        self.fixture.data["functional_buildings"].update(pid=1001, process_started="2026-12-08T12:00:00Z")
        self.fixture.save_report()
        with self.assertRaisesRegex(ValueError, "distinct later"):
            verify(self.fixture.result, self.fixture.world, SOURCE, True, old_result, old_world)

    def test_reopen_cannot_hide_corrupt_original_stopped_native_bytes(self):
        old_result, old_world = self.fixture.reopen()
        (old_world / "data/hunter_society.dat").write_bytes(b"changed after fresh stop")
        with self.assertRaisesRegex(ValueError, "Society owner hash"):
            verify(self.fixture.result, self.fixture.world, SOURCE, True, old_result, old_world)

    def test_native_owner_fingerprint_and_duplicate_json_are_rejected(self):
        self.fixture.infrastructure["fingerprint"] = "f" * 64
        self.fixture.save_owners()
        with self.assertRaisesRegex(ValueError, "infrastructure owner"):
            self.fixture.check()
        self.fixture.result.write_text('{"schema":2,"schema":2}')
        with self.assertRaisesRegex(ValueError, "Duplicate JSON"):
            verify(self.fixture.result, self.fixture.world, SOURCE)


if __name__ == "__main__":
    unittest.main()
