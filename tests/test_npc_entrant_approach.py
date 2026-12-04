"""Independent corruption controls for original entrant-approach diagnostics."""
import copy
import json
import math
from pathlib import Path
import tempfile
import unittest
from tools.verify_npc_entrant_approach import CAPS, FALSE_KEYS, LIMIT, OUTCOMES, verify_file, verify_receipt

SOURCE = "a"*40


def empty():
    return dict(schema=1, scope="original_native_entrant_approach", source_commit=SOURCE,
        fresh_world_run="00000000-0000-0000-0000-000000000001", diagnostic_only=True, stage=4,
        instance="00000000-0000-0000-0000-000000000002", player="00000000-0000-0000-0000-000000000003",
        finder="00000000-0000-0000-0000-000000000004", lair_min=[-10, 0, -10], lair_max=[10, 10, 10],
        caps=copy.deepcopy(CAPS), calls=0, completed_calls=0, aborted_calls=0, no_candidate_calls=0, selected_calls=0,
        candidate_counts={key: 0 for key in OUTCOMES}, false_guards={key: 0 for key in FALSE_KEYS},
        observation_errors=0, first_no_candidate={}, last_no_candidate={})


def volume(value, core_refused):
    checks = {"room_min:true": 1, "room_max:true": 1}
    if core_refused:
        checks["core_clear:false"] = 1
        return dict(volume=value, checks=checks, first_false_guard=dict(guard="core_clear", original_return=False), original_return=False)
    checks["core_clear:true"] = 1
    chunks = ((math.floor(math.nextafter(value[3], -math.inf)) >> 4) - (math.floor(value[0]) >> 4)+1) * (
        (math.floor(math.nextafter(value[5], -math.inf)) >> 4) - (math.floor(value[2]) >> 4)+1)
    checks.update({"entities_loaded:true": chunks, "entity_ticking:true": chunks, "no_collision:true": 1})
    return dict(volume=value, checks=checks, first_false_guard={}, original_return=True)


def rejected(index, scene, blocked=False):
    position = [5.3, 1, 0] if index == 1 else [2.7, 2.5, -1.3]
    eye = [position[0], position[1]+1.62, position[2]]
    bounds = scene["target_bounds"]
    distance = sum(max(bounds[i]-eye[i], 0, eye[i]-bounds[i+3])**2 for i in range(3))
    body = scene["player_bounds"]
    delta = [a-b for a, b in zip(position, scene["player_position"])]
    endpoint = [body[i]+delta[i % 3] for i in range(6)]
    result = dict(index=index, position=position, eye=eye, range_distance_squared=distance, range_rejected=False,
        endpoint_evaluated=True, sweep_evaluated=blocked, clip_evaluated=blocked,
        outcome="native_clip_blocked" if blocked else "endpoint_volume_refused", endpoint=volume(endpoint, not blocked))
    if blocked:
        sweep = [body[i]+(min(0, delta[i]) if i < 3 else max(0, delta[i-3])) for i in range(6)]
        result["sweep"] = volume(sweep, False)
        end = [4, 3, 0]
        hit = [(a+b)/2 for a, b in zip(eye, end)]
        result["clip"] = {"from": eye, "to": end, "type": "BLOCK", "hit": hit,
            "block": [math.floor(x) for x in hit], "face": "UP", "inside": False}
    return result


def refusal(blocked=False):
    row = empty()
    row.update(stage=5, calls=1, completed_calls=1, no_candidate_calls=1)
    outcome = "native_clip_blocked" if blocked else "endpoint_volume_refused"
    row["candidate_counts"][outcome] = 24
    if not blocked:
        row["false_guards"]["endpoint.core_clear"] = 24
    core = [8, 1, 8] if blocked else [4, 1, 0]
    scene = dict(call=1, failed_call=1, game_time=200, custody_elapsed_ticks=100, player=row["player"],
        target="00000000-0000-0000-0000-000000000005", original_drop="00000000-0000-0000-0000-000000000006",
        player_position=[0, 1, 0], player_bounds=[-.3, 1, -.3, .3, 2.8, .3], player_eye_height=1.62,
        target_position=[4, 1, 0], target_bounds=[3.5, 1, -.5, 4.5, 3, .5], target_type="native:original_target",
        core_position=core, core_bounds=[core[0]-.125, 1, core[2]-.125, core[0]+.125, 1.25, core[2]+.125],
        native_range=3, radius=1.3, candidate_counts=copy.deepcopy(row["candidate_counts"]),
        false_guards=copy.deepcopy(row["false_guards"]), first_blocked_clip={})
    scene["first_rejected"] = rejected(1, scene, blocked)
    scene["last_rejected"] = rejected(24, scene, blocked)
    if blocked:
        scene["first_blocked_clip"] = dict(index=1, position=scene["first_rejected"]["position"], clip=scene["first_rejected"]["clip"])
    row["first_no_candidate"] = scene
    row["last_no_candidate"] = copy.deepcopy(scene)
    return row


class EntrantApproachEvidenceTests(unittest.TestCase):
    def test_zero_calls_and_actual_refusal_diagnostics_are_valid(self):
        verify_receipt(empty(), SOURCE)
        verify_receipt(refusal(), SOURCE)
        verify_receipt(refusal(True), SOURCE)

    def test_candidate_and_false_guard_totals_cannot_be_invented(self):
        for mutate in (
            lambda row: row["candidate_counts"].__setitem__("endpoint_volume_refused", 23),
            lambda row: row["false_guards"].__setitem__("endpoint.no_collision", 1),
            lambda row: row.__setitem__("selected_calls", 1),
            lambda row: row.__setitem__("completed_calls", 2),
        ):
            row = refusal(); mutate(row)
            with self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)

    def test_original_short_circuit_and_core_geometry_are_enforced(self):
        for mode in ("query_after_core", "forged_core", "skipped_endpoint", "invented_clip"):
            row = refusal()
            for sample in (row["first_no_candidate"], row["last_no_candidate"]):
                candidate = sample["first_rejected"]
                if mode == "query_after_core":
                    candidate["endpoint"]["checks"]["no_collision:false"] = 1
                elif mode == "forged_core":
                    sample["core_bounds"] = [8, 1, 8, 8.25, 1.25, 8.25]
                elif mode == "skipped_endpoint":
                    candidate["endpoint_evaluated"] = False
                else:
                    candidate["clip_evaluated"] = True
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)

    def test_first_blocked_clip_and_exact_candidate_indices_are_required(self):
        for mode in ("missing_clip", "fake_miss", "wrong_index"):
            row = refusal(True)
            for sample in (row["first_no_candidate"], row["last_no_candidate"]):
                if mode == "missing_clip":
                    sample["first_blocked_clip"] = {}
                elif mode == "fake_miss":
                    sample["first_blocked_clip"]["clip"]["type"] = "MISS"
                else:
                    sample["last_rejected"]["index"] = 23
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)

    def test_source_caps_errors_and_original_stage_are_strict(self):
        for key, value in (("source_commit", "b"*40), ("observation_errors", 1), ("stage", 4)):
            row = refusal(); row[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt(row, SOURCE)
        row = refusal(); row["caps"]["positions_per_call"] = 25
        with self.assertRaises(ValueError):
            verify_receipt(row, SOURCE)

    def test_original_marker_and_utf8_newline_byte_bound(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory)/"npc-entrant-approach-observation.json"
            path.write_text(json.dumps(empty())+"\n", encoding="utf-8")
            marker = path.with_name("fresh-world.marker")
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            marker.write_text("00000000-0000-0000-0000-000000000099\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            marker.write_text(empty()["fresh_world_run"]+"\n"+" "*128, encoding="utf-8")
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            marker.write_text(empty()["fresh_world_run"]+"\n", encoding="utf-8")
            raw = json.dumps(empty()).encode("utf-8")
            path.write_bytes(raw+b" "*(LIMIT-len(raw)-1)+b"\n")
            verify_file(path, SOURCE)
            path.write_bytes(path.read_bytes()+b"\n")
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            path.write_bytes(raw)
            with self.assertRaises(ValueError):
                verify_file(path, SOURCE)
            path.write_bytes((json.dumps(empty())+"\n").encode("utf-16"))
            with self.assertRaises((ValueError, UnicodeError)):
                verify_file(path, SOURCE)


if __name__ == "__main__":
    unittest.main()
