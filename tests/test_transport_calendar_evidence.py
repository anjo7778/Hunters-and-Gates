"""Synthetic reader corruption controls, never a substitute for native travel."""
from copy import deepcopy
from fractions import Fraction
import gzip
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_transport_calendar import PHASES, NATIVE_CASES, calendar, clock, decode_nbt, displayed_clock, named, road_proof, verify_case, verify_xml


def field(kind, value):
    if kind in (1, 3, 4, 5, 6): return struct.pack({1: ">b", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[kind], value)
    if kind == 8:
        encoded = value.encode("utf-8"); return struct.pack(">H", len(encoded)) + encoded
    if kind == 7: return struct.pack(">i", len(value)) + value
    if kind in (11, 12): return struct.pack(">i", len(value)) + b"".join(struct.pack(">i" if kind == 11 else ">q", item) for item in value)
    if kind == 9:
        child, rows = value; return bytes([child]) + struct.pack(">i", len(rows)) + b"".join(field(child, row) for row in rows)
    if kind == 10: return b"".join(bytes([child]) + field(8, key) + field(child, item) for key, (child, item) in value.items()) + b"\0"
    raise AssertionError(kind)


def nbt(value): return gzip.compress(b"\x0a\0\0" + field(10, value), mtime=0)
def identity(value): return 11, struct.unpack(">iiii", uuid.UUID(value).bytes)
def actor(kind, value): return {"kind": (8, kind), "id": identity(value)}
def native_vector(x, y=73., z=.5): return 9, (6, [float(x), float(y), float(z)])
def digest(path): return hashlib.sha256(path.read_bytes()).hexdigest()


def clock_tag(now, enabled=True):
    fraction = Fraction(now, 72000)
    return {"schema": (3, 1), "world_seed": (4, 42), "epoch": (8, str(uuid.UUID(int=9))), "settings_revision": (4, 2 if enabled else 3),
            "settings": (10, {"enabled": (1, int(enabled)), "daylight_minutes": (3, 60), "sunset_minutes": (3, 5), "night_minutes": (3, 35), "sunrise_minutes": (3, 5)}),
            "position": (10, {"solar_day": (4, 0), "phase": (8, "DAYLIGHT"), "numerator": (8, str(fraction.numerator)), "denominator": (8, str(fraction.denominator))}),
            "last_game_time": (4, now), "last_day_time": (4, now // 6), "pause_reason": (8, "NONE"), "ecology": (10, {}), "native_baseline": (10, {})}


def calendar_tag(initial=False):
    return {"schema": (3, 3), "calendar_version": (3, 1), "world_seed": (4, 42), "revision": (4, 3 if initial else 4),
            "country_offsets": (9, (10, [])), "annual_notices": (9, (10, [])), "opening_windows": (9, (10, [{
                "country": (3, 0), "service": (8, "PUBLIC_TRANSPORT"), "weekdays": (3, 127),
                "opens_minute": (3, 970 if initial else 370), "closes_minute": (3, 1030 if initial else 371)}]))}


def fixture(directory, case="physical-journey"):
    owner, other, ticket = [str(uuid.UUID(int=value)) for value in (1, 2, 3)]
    vehicle = named("fleet:" + ticket + ":0"); body_id = named("native:" + vehicle)
    origin, destination = "f/0/0/park/0", "f/0/0/park/1"
    proof = "a" * 32 + "-" + named("[Point[x=0, z=0], Point[x=80, z=0]]")
    route = "road/" + named(origin + ">" + destination + ":TAXI:" + proof)
    report = {"schema": 1, "status": "pass", "case": case, "owner": owner, "other": other, "ticket": ticket, "vehicle": vehicle, "body": body_id,
              "country": 0, "origin": origin, "destination": destination, "route": route, "fare": 1, "route_distance": 80,
              "initial_wallet": 1000, "forced_chunk_prerequisite": 12, "native_phases": {}, "motion": [],
              "booked_at": 1000, "closed_at": 1100, "boarded_at": 1120 if case == "physical-journey" else 0,
              "finished_at": 1400 if case == "physical-journey" else 1100, "final_wallet": 999 if case == "physical-journey" else 1000,
              "final_ticket_status": "ARRIVED" if case == "physical-journey" else "CANCELLED",
              "maximum_native_step": 1 if case == "physical-journey" else 0, "physical_distance_moved": 76 if case == "physical-journey" else 0}
    geometry = {"infrastructure": (10, {"schema": (3, 2), "seed": (4, 42), "facilities": (9, (10, [
        {"id": (8, origin), "country": (3, 0), "min_x": (3, -4), "max_x": (3, 0), "min_z": (3, -2), "max_z": (3, 2), "facing": (8, "EAST"), "y": (3, 72)},
        {"id": (8, destination), "country": (3, 0), "min_x": (3, 80), "max_x": (3, 84), "min_z": (3, -2), "max_z": (3, 2), "facing": (8, "WEST"), "y": (3, 72)},
    ]))}), "roads": (10, {"schema": (3, 1), "dimension": (8, "minecraft:overworld"), "fingerprint": (8, "a" * 64),
                           "vertices": (11, (0, 0, 144, 80, 0, 144))})}
    (directory / "controlled-native-geometry.nbt").write_bytes(nbt(geometry)); report["geometry_sha256"] = digest(directory / "controlled-native-geometry.nbt")
    files = {}
    for index, name in enumerate(PHASES[case]):
        initial = index == 0; moving = name in {"boarded-after-closing", "moving"}; arrived = name in {"arrived", "arrival-replayed"}; refunded = name in {"refunded", "refund-replayed"}
        now = {"closed-before-booking": 1000, "booked": 1000, "closed-with-ticket": 1100, "boarded-after-closing": 1120, "moving": 1200, "arrived": 1400, "arrival-replayed": 1400, "refunded": 1100, "refund-replayed": 1100}[name]
        physical = case == "physical-journey" and index >= 3
        body_tag = {"UUID": identity(body_id), "id": (8, "automobility:automobile"), "Pos": native_vector(2 if name == "boarded-after-closing" else 12 if name == "moving" else 78),
                    "NeoForgeData": (10, {"huntersgates_vehicle": identity(vehicle), "huntersgates_trip": identity(ticket), "huntersgates_generation": (4, 1)})}
        ticket_tag = {"id": identity(ticket), "actor": (10, actor("PLAYER", owner)), "purpose": (8, "PERSONAL"), "origin": (8, origin), "destination": (8, destination),
                      "routes": (9, (8, [route])), "leg": (3, 0), "status": (8, "ARRIVED" if arrived else "CANCELLED" if refunded else "TRAVELLING" if moving else "WAITING"),
                      "created": (4, 50), "departure": (4, 50), "last": (4, now // 20 if moving or arrived or refunded else 50), "elapsed": (4, 10 if arrived else 1 if name == "moving" else 0),
                      "paid": (4, 1), "refund": (4, 0 if arrived or refunded else 1), "cargo": (8, ""), "physical": (1, int(moving)), "completed": (4, now // 20 if arrived or refunded else -1)}
        if moving: ticket_tag["vehicle"] = identity(vehicle)
        route_tag = {"id": (8, route), "origin": (8, origin), "destination": (8, destination), "mode": (8, "TAXI"), "country": (3, 0), "distance": (4, 80),
                     "fare": (4, 1), "duration": (4, 10), "interval": (4, 1), "status": (8, "READY"), "proof": (8, proof),
                     "roads": (9, (8, ["cell/0/0", "point/0/0/0", "point/1/80/0"]))}
        vehicle_tag = {"id": identity(vehicle), "owner": (10, actor("PUBLIC", str(uuid.UUID(int=1)))), "entity": identity(body_id), "trip": identity(ticket), "status": (8, "TRAVELLING"), "model": (8, "huntersgates:city_taxi")}
        transport = {"schema": (3, 2), "clock": (8, "minecraft_game_seconds_v1"), "routes": (9, (10, [route_tag])), "trips": (9, (10, [] if initial else [ticket_tag])),
                     "vehicles": (9, (10, [vehicle_tag] if moving else [])), "refunds": (9, (10, [])), "revenue": (9, (10, [{"country": (3, 0), "amount": (4, 1)}] if arrived else []))}
        country = {"seed": 42, "countries": [{"id": 0, "bounds": {"minX": -1024, "maxX": 1024, "minZ": -1024, "maxZ": 1024}}]}
        phase_files = {"level.dat": {"Data": (10, {"Time": (4, now), "DayTime": (4, now // 6), "WorldGenSettings": (10, {"seed": (4, 42)})})},
                       "data/hunter_society.dat": {"data": (10, {"simulationCycle": (4, 0), "huntersgates_society_services": (10, {"schema": (3, 3), "policy_revision": (4, 0), "transport": (10, transport)})})},
                       "data/huntersgates_calendar_preferences.dat": {"data": (10, calendar_tag(initial))},
                       "data/huntersgates_living_time.dat": {"data": (10, clock_tag(now, not refunded))},
                       "data/huntersgates_countries.dat": {"data": (10, {"schema": (3, 1), "state_json": (7, json.dumps(country).encode())})}}
        for who, gold in ((owner, 1000 if initial or refunded else 999), (other, 1000)):
            player = {"UUID": identity(who), "Dimension": (8, "minecraft:overworld"), "Pos": native_vector(80.5 if arrived and who == owner else -5),
                      "neoforge:attachments": (10, {"sololeveling:player_variables": (10, {"golds": (6, float(gold))})})}
            if moving and who == owner: player["RootVehicle"] = (10, {"Attach": identity(body_id), "Entity": (10, deepcopy(body_tag))})
            phase_files[f"playerdata/{who}.dat"] = player
        if physical: phase_files["observed-native-body.nbt"] = body_tag
        displayed_minute = 360 + (now // 6) * 60 // 1000 if refunded else 360 + now // 100
        report["native_phases"][name] = {"game_time": now, "native_cycle": 0, "local_day": 0, "local_minute": displayed_minute,
                                           "calendar_open": name == "booked", "clock_enabled": not refunded, "files": {}}
        files[name] = phase_files
    if case == "physical-journey":
        for now, x, status in ((1125, 3., "TRAVELLING"), (1200, 12., "TRAVELLING"), (1400, 78., "ARRIVED")):
            report["motion"].append({"game_time": now, "body": body_id, "position": [x, 73., .5], "speed": .3,
                                     "ticket_status": status, "calendar_open": False, "passenger": status == "TRAVELLING"})
    write_fixture(directory, report, files)
    return report, files


def write_fixture(directory, report, files):
    for name, phase_files in files.items():
        for relative, data in phase_files.items():
            path = directory / name / relative; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(nbt(data))
            if name in report["native_phases"]:
                report["native_phases"][name]["files"][relative] = digest(path)
    (directory / "result.json").write_text(json.dumps(report))


class TransportCalendarReaderTests(unittest.TestCase):
    def altered(self, mutation, case="physical-journey"):
        with tempfile.TemporaryDirectory() as name:
            path = Path(name); report, files = fixture(path, case); mutation(report, files)
            write_fixture(path, report, files)
            with self.assertRaises((ValueError, KeyError, TypeError)): verify_case(path)

    def test_both_complete_synthetic_shapes_exercise_the_independent_reader(self):
        for case in PHASES:
            with tempfile.TemporaryDirectory() as name:
                path = Path(name); fixture(path, case); result = verify_case(path)
                self.assertEqual(result["phases"], len(PHASES[case])); self.assertTrue(result["original_gold_conserved"])
                self.assertFalse(result["process_restart_claimed"])

    def test_enabled_exact_fraction_and_disabled_native_integral_display_are_distinct(self):
        enabled = clock(decode_nbt(nbt(clock_tag(400))))
        disabled = clock(decode_nbt(nbt(clock_tag(400, False))))
        level = decode_nbt(nbt({"DayTime": (4, 66)}))
        self.assertEqual(enabled["minute"], 364)
        self.assertEqual(displayed_clock(enabled, level)["minute"], 364)
        self.assertEqual(displayed_clock(disabled, level)["minute"], 363)
        self.assertEqual(disabled["minute"], 364)
        self.assertEqual(disabled["elapsed"], Fraction(400))
        self.assertEqual(disabled["raw"]["position"], enabled["raw"]["position"])

    def test_disabled_native_day_and_midnight_are_derived_without_float_or_tolerance(self):
        point = clock(decode_nbt(nbt(clock_tag(400, False))))
        for native, day, minute in ((0, 0, 360), (66, 0, 363), (67, 0, 364),
                                   (17999, 0, 1439), (18000, 1, 0), (23999, 1, 359), (24000, 1, 360)):
            with self.subTest(native=native):
                displayed = displayed_clock(point, decode_nbt(nbt({"DayTime": (4, native)})))
                self.assertEqual((displayed["civil_day"], displayed["minute"]), (day, minute))
                self.assertEqual((point["civil_day"], point["minute"]), (0, 364))

    def test_disabled_display_requires_native_long_and_supported_calendar_range(self):
        point = clock(decode_nbt(nbt(clock_tag(400, False))))
        maximum_day = ((1 << 63) - 1 - 24000) // 24000
        for value in ({}, {"DayTime": (3, 66)}, {"DayTime": (6, 66.)}, {"DayTime": (4, -1)},
                      {"DayTime": (4, (maximum_day + 1) * 24000)}):
            with self.subTest(value=value), self.assertRaises((ValueError, KeyError, TypeError)):
                displayed_clock(point, decode_nbt(nbt(value)))
        accepted = displayed_clock(point, decode_nbt(nbt({"DayTime": (4, (maximum_day + 1) * 24000 - 1)})))
        self.assertEqual((accepted["civil_day"], accepted["minute"]), (maximum_day + 1, 359))

    def test_disabled_report_cannot_substitute_the_inactive_saved_fraction(self):
        self.altered(lambda r, f: r["native_phases"]["refunded"].update(local_minute=371), "closed-refund")

    def test_enabled_report_cannot_substitute_integer_native_display(self):
        self.altered(lambda r, f: r["native_phases"]["booked"].update(local_minute=369))

    def test_disabled_native_display_cannot_ignore_changed_daytime_or_type(self):
        for value in ((4, 184), (3, 183), (6, 183.), (4, 24183)):
            with self.subTest(value=value):
                self.altered(lambda r, f, v=value: f["refunded"]["level.dat"]["Data"][1].update(DayTime=v), "closed-refund")

    def test_disabled_display_does_not_relax_frozen_rational_or_epoch_guards(self):
        for mutation in (lambda value: value["position"][1].update(numerator=(8, "01")),
                         lambda value: value.update(epoch=(8, str(uuid.UUID(int=77))))):
            with self.subTest(mutation=mutation):
                self.altered(lambda r, f, m=mutation: m(f["refunded"]["data/huntersgates_living_time.dat"]["data"][1]), "closed-refund")

    def rewrite_route(self, report, files, change):
        """Coherently update every saved route/ticket and reported selection."""
        identity = None
        for phase in PHASES[report["case"]]:
            owner = self.transport(files, phase)
            row = owner["routes"][1][1][0]
            change(row)
            identity = "road/" + named(row["origin"][1] + ">" + row["destination"][1] + ":TAXI:" + row["proof"][1])
            row["id"] = (8, identity)
            for trip in owner["trips"][1][1]: trip["routes"] = (9, (8, [identity]))
        report["route"] = identity

    def test_coherent_sha_text_replacement_is_not_an_original_composite_route_proof(self):
        def mutation(report, files):
            self.rewrite_route(report, files, lambda row: row.update(proof=(8, "b" * 64)))
        self.altered(mutation)

    def test_coherent_distance_and_elapsed_rewrite_cannot_replace_original_manhattan_length(self):
        def mutation(report, files):
            self.rewrite_route(report, files, lambda row: row.update(distance=(4, 81), duration=(4, 11)))
            report["route_distance"] = 81
            for phase in ("arrived", "arrival-replayed"):
                self.ticket(files, phase)["elapsed"] = (4, 11)
        self.altered(mutation)

    def test_live_physical_source_is_also_required_in_actual_player_save(self):
        self.altered(lambda r, f: f["moving"][f"playerdata/{r['owner']}.dat"].pop("RootVehicle"))

    def test_reported_success_or_motion_cannot_replace_native_arrival(self):
        self.altered(lambda r, f: self.ticket(f, "arrived").update(status=(8, "TRAVELLING")))

    def test_fare_cannot_be_minted_or_changed_after_native_payment(self):
        self.altered(lambda r, f: self.ticket(f, "closed-with-ticket").update(paid=(4, 2)))

    def test_exact_gold_type_cannot_be_coerced_from_long_to_double(self):
        self.altered(lambda r, f: f["booked"][f"playerdata/{r['owner']}.dat"]["neoforge:attachments"][1]["sololeveling:player_variables"][1].update(golds=(4, 999)))

    def test_unused_refund_must_reach_original_wallet_once(self):
        self.altered(lambda r, f: f["refunded"][f"playerdata/{r['owner']}.dat"]["neoforge:attachments"][1]["sololeveling:player_variables"][1].update(golds=(6, 1001.)), "closed-refund")

    def test_existing_ticket_must_remain_waiting_at_calendar_close(self):
        self.altered(lambda r, f: self.ticket(f, "closed-with-ticket").update(elapsed=(4, 1)))

    def test_wrong_original_elapsed_clock_identifier_is_rejected(self):
        self.altered(lambda r, f: self.transport(f, "booked").update(clock=(8, "civil_calendar_days")))

    def test_coherent_closed_policy_rewrite_cannot_fake_elapsed_calendar_closing(self):
        self.altered(lambda r, f: f["closed-with-ticket"]["data/huntersgates_calendar_preferences.dat"]["data"][1]["opening_windows"][1][1][0].update(weekdays=(3, 1)))

    def test_native_clock_cannot_jump_ahead_while_level_time_is_unchanged(self):
        self.altered(lambda r, f: f["closed-with-ticket"]["data/huntersgates_living_time.dat"].update(data=(10, clock_tag(1200))))

    def test_wrong_seed_or_current_epoch_is_rejected(self):
        for key, value in (("world_seed", (4, 43)), ("epoch", (8, str(uuid.UUID(int=77))))):
            self.altered(lambda r, f, k=key, v=value: f["moving"]["data/huntersgates_living_time.dat"]["data"][1].update({k: v}))

    def test_duplicate_native_ticket_is_rejected(self):
        self.altered(lambda r, f: self.transport(f, "booked")["trips"][1][1].append(deepcopy(self.ticket(f, "booked"))))

    def test_foreign_ticket_actor_and_same_value_wrong_uuid_wire_type_are_rejected(self):
        self.altered(lambda r, f: self.ticket(f, "booked")["actor"][1].update(id=identity(r["other"])))
        self.altered(lambda r, f: self.ticket(f, "booked").update(id=(12, identity(r["ticket"])[1])))

    def test_original_public_vehicle_cannot_be_replaced_by_a_private_owner(self):
        self.altered(lambda r, f: self.transport(f, "moving")["vehicles"][1][1][0].update(owner=(10, actor("PLAYER", r["owner"]))))

    def test_native_body_custody_and_player_root_vehicle_must_match(self):
        self.altered(lambda r, f: f["moving"]["observed-native-body.nbt"]["NeoForgeData"][1].update(huntersgates_trip=identity(r["other"])))
        self.altered(lambda r, f: f["moving"][f"playerdata/{r['owner']}.dat"]["RootVehicle"][1]["Entity"][1].update(Pos=native_vector(70)))

    def test_physical_positions_cannot_be_nonfinite_or_wrong_scalar_type(self):
        self.altered(lambda r, f: f["moving"]["observed-native-body.nbt"].update(Pos=native_vector(float("nan"))))
        self.altered(lambda r, f: f["moving"]["observed-native-body.nbt"].update(Pos=(9, (5, [12., 73., .5]))))

    def test_native_saved_positions_must_show_travel_even_if_motion_report_claims_it(self):
        self.altered(lambda r, f: f["arrived"]["observed-native-body.nbt"].update(Pos=native_vector(2)))

    def test_motion_input_does_not_hide_a_travel_teleport(self):
        self.altered(lambda r, f: r["motion"][0].update(position=[1000., 73., .5]))

    def test_departure_country_identity_and_physical_geography_are_required(self):
        self.altered(lambda r, f: self.transport(f, "booked")["routes"][1][1][0].update(country=(3, 1)))

    def test_replay_cannot_add_revenue_or_advance_the_ticket(self):
        self.altered(lambda r, f: self.transport(f, "arrival-replayed")["revenue"][1][1][0].update(amount=(4, 2)))

    def test_refund_after_closing_cannot_require_clock_reenable(self):
        self.altered(lambda r, f: f["refunded"]["data/huntersgates_living_time.dat"].update(data=(10, clock_tag(1100))), "closed-refund")

    def test_missing_or_reordered_native_phase_cannot_be_a_pass(self):
        self.altered(lambda r, f: r["native_phases"].pop("moving"))

    def test_unknown_mislabeled_or_wrong_type_calendar_is_rejected(self):
        for value in ((3, 2), (3, 4), (4, 3)):
            with self.subTest(value=value):
                self.altered(lambda r, f, v=value: f["booked"]["data/huntersgates_calendar_preferences.dat"]["data"][1].update(schema=v))

    def test_wrong_window_service_duplicate_or_unknown_bits_are_rejected(self):
        self.altered(lambda r, f: f["booked"]["data/huntersgates_calendar_preferences.dat"]["data"][1]["opening_windows"][1][1][0].update(service=(8, "WORKSHOPS")))
        self.altered(lambda r, f: f["booked"]["data/huntersgates_calendar_preferences.dat"]["data"][1]["opening_windows"][1][1][0].update(weekdays=(3, 128)))

    def test_calendar_fraction_requires_canonical_original_values(self):
        raw = clock_tag(1000); raw["position"][1].update(numerator=(8, "2"), denominator=(8, "144"))
        with self.assertRaises(ValueError): clock(decode_nbt(nbt(raw)))

    def test_original_native_xml_requires_both_real_successes_once(self):
        with tempfile.TemporaryDirectory() as name:
            path = Path(name) / "native.xml"
            rows = [f'<testcase name="{case}"/>' for case in NATIVE_CASES]
            path.write_text("<testsuite>" + "".join(rows) + "</testsuite>"); self.assertEqual(verify_xml(path), digest(path))
            for changed in (rows[:1], rows + rows[:1], [rows[0], rows[1].replace('/>', '><skipped/></testcase>')]):
                path.write_text("<testsuite>" + "".join(changed) + "</testsuite>")
                with self.assertRaises(ValueError): verify_xml(path)

    @staticmethod
    def transport(files, phase): return files[phase]["data/hunter_society.dat"]["data"][1]["huntersgates_society_services"][1]["transport"][1]
    @classmethod
    def ticket(cls, files, phase): return cls.transport(files, phase)["trips"][1][1][0]


class OriginalRoadProofTests(unittest.TestCase):
    def original(self):
        points = [(-4096, -4209), (-4096, -4196), (-4136, -4196), (-4136, -4264),
                  (-4200, -4264), (-4200, -4232), (-4224, -4232), (-4224, -4241)]
        plan = {"schema": (3, 1), "dimension": (8, "minecraft:overworld"),
                "fingerprint": (8, "776c1bcf40e9af37a8151c4846ef3aea6f363f58231f76d85486253834c1d0bd"),
                "vertices": (11, tuple(value for x, z in points for value in (x, z, 144)))}
        chosen = {"distance": 250,
                  "proof": "776c1bcf40e9af37a8151c4846ef3aea-90f40fce-93eb-380f-a3ce-4bac2ca0de83",
                  "roads": ["cell/-16/-17", "cell/-17/-17"] + [f"point/{i}/{x}/{z}" for i, (x, z) in enumerate(points)]}
        return chosen, plan, points

    def rejected(self, mutation):
        chosen, plan, _ = self.original()
        mutation(chosen, plan)
        with self.assertRaises(ValueError): road_proof(chosen, decode_nbt(nbt(plan)))

    def test_literal_actual_original_fingerprint_uses_java_points_and_negative_floor_cells(self):
        chosen, plan, points = self.original()
        self.assertEqual(tuple(points), road_proof(chosen, decode_nbt(nbt(plan))))

    def test_saved_original_plan_prefix_is_required(self):
        self.rejected(lambda c, p: p.update(fingerprint=(8, "b" * 64)))

    def test_original_named_uuid_is_derived_from_ordered_points(self):
        self.rejected(lambda c, p: c.update(proof=c["proof"][:-1] + "4"))

    def test_missing_duplicate_or_reordered_point_indices_are_rejected(self):
        for mutation in (lambda c, p: c["roads"].pop(3),
                         lambda c, p: c["roads"].insert(3, c["roads"][2]),
                         lambda c, p: c["roads"].__setitem__(slice(2, 4), list(reversed(c["roads"][2:4])))):
            with self.subTest(mutation=mutation): self.rejected(mutation)

    def test_noncanonical_native_coordinate_text_cannot_select_the_same_integer(self):
        self.rejected(lambda c, p: c["roads"].__setitem__(2, "point/0/-04096/-4209"))

    def test_route_corner_must_exist_in_the_saved_original_plan(self):
        self.rejected(lambda c, p: p.update(vertices=(11, p["vertices"][1][3:])))

    def test_original_vertex_array_wire_type_and_version_are_not_coerced(self):
        self.rejected(lambda c, p: p.update(vertices=(12, p["vertices"][1])))
        self.rejected(lambda c, p: p.update(schema=(4, 1)))
        self.rejected(lambda c, p: p.update(schema=(3, 2)))

    def test_cell_references_are_exact_sorted_original_floor_division_coverage(self):
        for mutation in (lambda c, p: c["roads"].pop(0),
                         lambda c, p: c["roads"].__setitem__(0, "cell/-15/-16"),
                         lambda c, p: c["roads"].insert(0, c["roads"][0]),
                         lambda c, p: c["roads"].__setitem__(slice(0, 2), list(reversed(c["roads"][0:2])))):
            with self.subTest(mutation=mutation): self.rejected(mutation)

    def test_native_manhattan_distance_cannot_be_a_reported_estimate(self):
        self.rejected(lambda c, p: c.update(distance=249))


if __name__ == "__main__": unittest.main()
