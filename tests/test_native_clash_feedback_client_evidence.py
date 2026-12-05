"""Synthetic reader controls only; these images and receipts are not gameplay evidence."""
import copy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
import uuid

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_native_clash_feedback_client import CASES, InvalidEvidence, event_for, verify, verify_round


SOURCE = "a" * 40
CATALOGUE = "b" * 64
PLAYER = "00000000-0000-4000-8000-000000000001"


def identity(label):
    return str(uuid.uuid5(uuid.NAMESPACE_DNS, "synthetic-reader-control:" + label))


def locator(path):
    return {"filename": path.name, "sha256": hashlib.sha256(path.read_bytes()).hexdigest()}


def synthetic_round(root, name):
    shake, impact, interruption = CASES[name]
    hunter, profile = identity(name + ":body"), identity(name + ":profile")
    projectiles = [identity(name + ":fire"), identity(name + ":ice")]
    lethal = interruption == "death"
    first_impact, second_impact = (3, 25) if lethal else (12, 5)
    source = {
        "player_uuid": PLAYER, "hunter_uuid": hunter, "profile_uuid": profile,
        "canonical_current_presence": True, "native_aggression_damage_observed": True, "native_ai_enabled": True,
        "mana_before": 40, "mana_after": 35, "fatigue_before": 0, "fatigue_after": 10,
        "skills_before": 0, "skills_after": 1, "first_impact_before": first_impact,
        "second_impact_before": second_impact, "game_tick": 100, "player_health_before": 1 if lethal else 20,
    }
    for key, actor, ability, kind, paid in (
        ("player_receipt", PLAYER, "fire_1", "PLAYER_MANA", 5),
        ("hunter_receipt", hunter, "ice_1", "MANAGED_FATIGUE", 10),
    ):
        source[key] = {
            "event": identity(name + ":" + key), "session": identity(name + ":" + key + ":session"),
            "actor": actor, "ability": ability, "payment_kind": kind, "paid_amount": paid,
            "borrowed": False, "game_tick": 100, "catalogue_fingerprint": CATALOGUE,
        }
    outcome = {"first_clashes": 1, "second_clashes": 1,
               "first_impact_after": first_impact - min(first_impact, second_impact),
               "second_impact_after": second_impact - min(first_impact, second_impact),
               "clash_game_tick": 104, "dimension": "minecraft:overworld"}
    packet = {"event": event_for(*projectiles), "count": 1, "dimension": "minecraft:overworld",
              "position": [0, 82.62, 4], "camera_eye": [0, 82.62, 0], "strength": 100}
    screen = {"none": "none", "menu": "net.minecraft.client.gui.screens.ChatScreen",
              "pause": "net.minecraft.client.gui.screens.PauseScreen",
              "death": "net.minecraft.client.gui.screens.DeathScreen"}[interruption]
    cameras = []
    for frame, elapsed in enumerate((10_000_000, 50_000_000, 80_000_000, 120_000_000, 560_000_000, 800_000_000), 1):
        blocked = interruption != "none" and frame >= 3
        camera = {"frame": frame, "elapsed_nanos": elapsed, "before": [0, 0, 0],
                  "delta": [0, .1 if shake and frame <= 2 else 0, 0],
                  "player_look_unchanged": True, "player_position_unchanged": True,
                  "screen": screen if blocked else "none", "paused": blocked and interruption == "pause",
                  "alive": not (blocked and lethal)}
        cameras.append(camera)
    frames = []
    for index, elapsed in enumerate((20_000_000, 60_000_000, 90_000_000, 130_000_000)):
        before = Image.new("RGB", (640, 360), (112, 126, 143))
        after = before.copy(); changed = 0
        if impact and index < 2:
            alpha = 28 if index == 0 else 14
            colour = tuple(round(channel * (1 - alpha / 255) + tint * alpha / 255)
                           for channel, tint in zip((112, 126, 143), (16, 23, 38)))
            draw = ImageDraw.Draw(after)
            draw.rectangle((0, 0, 639, 7), fill=colour); draw.rectangle((0, 352, 639, 359), fill=colour)
            draw.rectangle((0, 8, 7, 351), fill=colour); draw.rectangle((632, 8, 639, 351), fill=colour)
            changed = 640 * 360 - 624 * 344
        first = root / f"{name}_frame_{index}_before.png"; last = root / f"{name}_frame_{index}_after.png"
        before.save(first); after.save(last); before.close(); after.close()
        frames.append({"frame": index + 1, "elapsed_nanos": elapsed, "width": 640, "height": 360,
                       "border_pixels": 8, "changed_pixels": changed, "interior_changed_pixels": 0,
                       "before": locator(first), "after": locator(last), "screen": screen if index >= 2 else "none"})
    return {"settings": {"shake": shake, "impact": impact}, "interruption": interruption,
            "normal_expiry_observed": True, "interruption_zero_observed": interruption != "none",
            "source": source, "native_outcome": outcome, "packet": packet, "projectile_uuids": projectiles,
            "camera_samples": cameras, "framebuffer_pairs": frames, "positive_frame_count": 2 if impact else 0,
            "real_native_player_death": lethal, "real_residual_damage_observed": lethal,
            "residual_projectile_uuid": projectiles[1] if lethal else "none", "residual_damage_game_tick": 106 if lethal else -1}


class NativeClashFeedbackClientEvidence(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temporary = tempfile.TemporaryDirectory()
        cls.root = Path(cls.temporary.name)
        cls.result = {
            "schema": 1, "status": "passed", "source_commit": SOURCE, "player": PLAYER,
            "default_file_absent": True, "preferences_survive_native_rejoin": True,
            "before_rejoin_game_time": 1000, "after_rejoin_game_time": 1030,
            "rounds": {name: synthetic_round(cls.root, name) for name in CASES},
        }

    @classmethod
    def tearDownClass(cls):
        cls.temporary.cleanup()

    def check_round(self, name="combined", mutate=lambda value: None):
        value = copy.deepcopy(self.result["rounds"][name]); mutate(value)
        return verify_round(name, value, self.root)

    def reject(self, change, name="combined"):
        with self.assertRaises(InvalidEvidence):
            self.check_round(name, change)

    def full(self, mutate=lambda value: None, expected=SOURCE):
        result = copy.deepcopy(self.result); mutate(result)
        (self.root / "result.json").write_text(json.dumps(result))
        return verify(self.root, expected)

    def test_bounded_synthetic_reader_fixture_is_valid_without_claiming_gameplay(self):
        result = self.full()
        self.assertEqual((7, 14, 56, 10), tuple(result[key] for key in (
            "native_pairs", "paid_native_casts", "framebuffer_pngs", "positive_perimeter_frames")))
        self.assertEqual("not_claimed", result["human_visual_acceptance"])

    def test_java_signed_uuid_pair_order_is_used(self):
        lower_signed = "ffffffff-ffff-ffff-ffff-ffffffffffff"
        higher_signed = "00000000-0000-0000-0000-000000000001"
        raw = ("huntersgates:clash-feedback-v1:" + lower_signed + ":" + higher_signed).encode()
        expected = str(uuid.UUID(bytes=hashlib.md5(raw).digest(), version=3))
        self.assertEqual(expected, event_for(higher_signed, lower_signed))
        self.assertEqual(expected, event_for(lower_signed, higher_signed))

    def test_source_commit_and_native_pass_are_required(self):
        for field, changed in (("source_commit", "local"), ("source_commit", "c" * 40), ("status", "running"), ("schema", True)):
            with self.subTest(field=field, changed=changed), self.assertRaises(InvalidEvidence):
                self.full(lambda result: result.__setitem__(field, changed))

    def test_rejoin_must_preserve_preferences_and_run_real_ticks(self):
        for field, changed in (("preferences_survive_native_rejoin", False), ("default_file_absent", False), ("after_rejoin_game_time", 1000)):
            with self.subTest(field=field), self.assertRaises(InvalidEvidence):
                self.full(lambda result: result.__setitem__(field, changed))

    def test_actual_canonical_body_and_original_aggression_are_required(self):
        for field in ("canonical_current_presence", "native_aggression_damage_observed", "native_ai_enabled"):
            with self.subTest(field=field): self.reject(lambda value: value["source"].__setitem__(field, False))

    def test_unpaid_borrowed_or_wrong_owner_receipts_are_rejected(self):
        for field, changed in (("paid_amount", 0), ("paid_amount", True), ("borrowed", True), ("actor", identity("foreign")),
                               ("payment_kind", "HELPER"), ("ability", "ice_1"), ("game_tick", 99)):
            with self.subTest(field=field): self.reject(lambda value: value["source"]["player_receipt"].__setitem__(field, changed))

    def test_real_resource_and_counter_deltas_must_match_the_receipts(self):
        for field, changed in (("mana_after", 36), ("fatigue_after", 9), ("skills_after", 0), ("skills_after", 2)):
            with self.subTest(field=field, changed=changed): self.reject(lambda value: value["source"].__setitem__(field, changed))

    def test_actual_clash_count_conservation_and_flight_window_are_required(self):
        for field, changed in (("first_clashes", True), ("first_clashes", 0), ("first_impact_after", 12),
                               ("second_impact_after", 1), ("clash_game_tick", 141)):
            with self.subTest(field=field): self.reject(lambda value: value["native_outcome"].__setitem__(field, changed))

    def test_packet_must_belong_to_its_exact_original_pair(self):
        for field, changed in (("event", identity("invented-packet")), ("count", 2), ("count", True),
                               ("dimension", "minecraft:the_nether"), ("strength", 101), ("position", [0, 82.62, 32])):
            with self.subTest(field=field): self.reject(lambda value: value["packet"].__setitem__(field, changed))

    def test_camera_offsets_are_bounded_and_cannot_write_actual_player_state(self):
        for field, changed in (("delta", [1.51, 0, 0]), ("player_look_unchanged", False),
                               ("player_position_unchanged", False), ("delta", [float("nan"), 0, 0])):
            with self.subTest(field=field): self.reject(lambda value: value["camera_samples"][0].__setitem__(field, changed))

    def test_disabled_camera_and_expired_envelopes_are_observed(self):
        self.reject(lambda value: value["camera_samples"][0].__setitem__("delta", [0, .1, 0]), "impact_only")
        self.reject(lambda value: value["camera_samples"][-1].__setitem__("delta", [0, .1, 0]))
        self.reject(lambda value: value["camera_samples"].__setitem__(slice(4, None), []))

    def test_menu_pause_and_death_cancel_the_actual_camera_event(self):
        for name in ("menu_cancel", "pause_cancel", "native_death"):
            with self.subTest(name=name):
                self.reject(lambda value: value["camera_samples"][2].__setitem__("delta", [0, .1, 0]), name)
        self.reject(lambda value: [camera.__setitem__("paused", False) for camera in value["camera_samples"]], "pause_cancel")
        self.reject(lambda value: [camera.__setitem__("screen", "none") for camera in value["camera_samples"]], "menu_cancel")

    def test_death_must_be_attributed_to_the_actual_paid_residual_flight(self):
        for field, changed in (("real_native_player_death", False), ("real_residual_damage_observed", False),
                               ("residual_projectile_uuid", identity("unrelated-projectile")), ("residual_damage_game_tick", 99)):
            with self.subTest(field=field): self.reject(lambda value: value.__setitem__(field, changed), "native_death")

    def test_png_bytes_and_local_path_are_bound(self):
        for field, changed in (("sha256", "0" * 64), ("filename", "../combined_frame_0_after.png"), ("filename", "/tmp/source.png")):
            with self.subTest(field=field, changed=changed):
                self.reject(lambda value: value["framebuffer_pairs"][0]["after"].__setitem__(field, changed))

    def altered_image(self, value, location, colour):
        pair = value["framebuffer_pairs"][0]
        with Image.open(self.root / pair["after"]["filename"]) as source:
            altered = source.copy()
        altered.putpixel(location, colour)
        path = self.root / "synthetic_altered.png"; altered.save(path); altered.close()
        pair["after"] = locator(path)

    def test_original_png_pixels_cannot_be_replaced_by_a_full_screen_flash(self):
        def change(value):
            self.altered_image(value, (320, 180), (250, 250, 250))
            value["framebuffer_pairs"][0]["changed_pixels"] += 1
        self.reject(change)

    def test_perimeter_colour_must_match_the_actual_bounded_native_blend(self):
        self.reject(lambda value: self.altered_image(value, (0, 0), (255, 255, 255)))

    def test_changed_pixel_summary_and_frame_age_are_independently_checked(self):
        for field, changed in (("changed_pixels", 0), ("interior_changed_pixels", 1),
                               ("elapsed_nanos", 170_000_000), ("screen", "native-menu")):
            with self.subTest(field=field): self.reject(lambda value: value["framebuffer_pairs"][0].__setitem__(field, changed))

    def test_more_than_two_positive_frames_are_rejected(self):
        def change(value):
            pair = value["framebuffer_pairs"][2]
            source = value["framebuffer_pairs"][1]
            for label in ("before", "after"):
                path = self.root / ("synthetic_third_" + label + ".png")
                path.write_bytes((self.root / source[label]["filename"]).read_bytes())
                pair[label] = locator(path)
            pair["changed_pixels"] = source["changed_pixels"]; value["positive_frame_count"] = 3
        self.reject(change)

    def test_framebuffer_replay_and_disabled_impact_are_rejected(self):
        self.reject(lambda value: value["framebuffer_pairs"].__setitem__(1, copy.deepcopy(value["framebuffer_pairs"][0])))
        def change(value):
            pair = value["framebuffer_pairs"][0]
            with Image.open(self.root / pair["after"]["filename"]) as source:
                image = source.copy()
            image.putpixel((0, 0), (0, 0, 0)); path = self.root / "synthetic_disabled.png"; image.save(path); image.close()
            pair["after"] = locator(path); pair["changed_pixels"] = 1
        self.reject(change, "shake_only")

    def test_source_receipts_and_projectiles_cannot_be_reused_across_cases(self):
        def receipt(result):
            previous = result["rounds"]["default_off"]["source"]["player_receipt"]
            result["rounds"]["shake_only"]["source"]["player_receipt"]["event"] = previous["event"]
        def projectile(result):
            current = result["rounds"]["shake_only"]
            current["projectile_uuids"][0] = result["rounds"]["default_off"]["projectile_uuids"][0]
            current["packet"]["event"] = event_for(*current["projectile_uuids"])
        for change in (receipt, projectile):
            with self.subTest(change=change.__name__), self.assertRaises(InvalidEvidence): self.full(change)


if __name__ == "__main__":
    unittest.main()
