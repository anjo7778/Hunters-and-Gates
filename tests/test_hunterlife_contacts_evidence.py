"""Corruption controls use synthetic frames; these are not Minecraft observations."""
import copy
import hashlib
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import zlib

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from hunterlife_contacts_evidence import verify_contacts, TRUE_FIELDS, LOCK, CONTACTS


def png_fixture():
    def chunk(name, payload):
        return struct.pack(">I", len(payload)) + name + payload + struct.pack(">I", zlib.crc32(name + payload))
    rows = b"".join(b"\0" + bytes((x + y) % 256 for x in range(640 * 3)) for y in range(360))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))


class NativeContactsEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name)
        self.result = {"screenshots": {}, "capture_diagnostics": {}, "checks": [], "hunterlife_contacts_ui": {
            "schema": 1, "scope": "native-owned-handset-contacts-ui", "stages": {}}}
        raw = png_fixture()
        for index, (stage, hand) in enumerate((("first", "MAIN_HAND"), ("rejoined", "OFF_HAND"))):
            data = {key: True for key in TRUE_FIELDS}
            data.update(owner_uuid="12345678-1234-1234-1234-123456789abc", hand=hand,
                        lock_screen=LOCK, contacts_screen=CONTACTS, native_handset_present=False,
                        native_book_contacts=0, native_contacts_count=0, captures={})
            self.result["hunterlife_contacts_ui"]["stages"][stage] = data
            for offset, (page, screen) in enumerate((("lock", LOCK), ("contacts", CONTACTS))):
                name = "hunterlife_phone_" + page + "_" + stage
                binding = {"render_frame": 10 + index * 20 + offset, "world_frame": 5 + index * 20 + offset,
                           "native_screen_instance": 100 + index * 20 + offset}
                data["captures"][name] = dict(binding)
                self.result["capture_diagnostics"][name] = {"captured": True, "construct_kind": -2}
                self.result["screenshots"][name] = {**binding, "filename": name + ".png",
                    "screen": "hunterlife_phone", "screen_class": screen, "stage": stage,
                    "page": page.upper(), "non_pausing": True, "help_list_matches_native_book": True,
                    "native_contacts_count": 0, "gui_width": 320, "gui_height": 180,
                    "width": 640, "height": 360, "sampled_colors": 256, "construct_kind": -2,
                    "sha256": hashlib.sha256(raw).hexdigest()}
                (self.directory / (name + ".png")).write_bytes(raw)
            self.result["checks"] += [
                "snapshot real HunterLife phone owner " + stage,
                "open native HunterLife contacts from actual HG action " + stage,
                "observe original native HunterLife response and lock " + stage,
                "hunterlife_phone_lock_" + stage + " native screen captured",
                "unlock actual HunterLife phone through its native widget " + stage,
                "select actual HunterLife contacts navigation " + stage,
                "hunterlife_phone_contacts_" + stage + " native screen captured",
                "native contacts leave owner book hands and progression unchanged " + stage,
                "close actual native HunterLife contacts " + stage,
                "normal registered handset use returns from HunterLife " + stage,
                "verify native contacts round trip " + stage,
            ]

    def check(self):
        return verify_contacts(self.result, self.directory)

    def test_complete_empty_native_book_is_a_valid_ui_route_without_an_unlock_claim(self):
        value = self.check()
        self.assertTrue(value["native_contacts_ui_passed"])
        self.assertFalse(value["earned_relationship_unlock_playthrough"])

    def test_missing_or_changed_rejoined_owner_is_rejected(self):
        stages = self.result["hunterlife_contacts_ui"]["stages"]
        saved = stages.pop("rejoined")
        with self.assertRaises(ValueError): self.check()
        stages["rejoined"] = saved
        saved["owner_uuid"] = "00000000-0000-0000-0000-000000000000"
        with self.assertRaises(ValueError): self.check()

    def test_device_bypass_and_missing_unchanged_state_proofs_are_rejected(self):
        stage = self.result["hunterlife_contacts_ui"]["stages"]["first"]
        original = copy.deepcopy(stage)
        for key, value in [("native_handset_present", True), *((key, False) for key in TRUE_FIELDS),
                           ("hand", "OFF_HAND"), ("native_book_contacts", True)]:
            with self.subTest(key=key):
                stage.clear(); stage.update(copy.deepcopy(original)); stage[key] = value
                with self.assertRaises(ValueError): self.check()

    def test_native_actions_must_be_unique_and_in_order(self):
        original = list(self.result["checks"])
        for changed in (original[1:], original + original[:1], list(reversed(original))):
            self.result["checks"] = changed
            with self.assertRaises(ValueError): self.check()

    def test_frame_metadata_cannot_relabel_another_screen_or_weaken_pixels(self):
        frame = self.result["screenshots"]["hunterlife_phone_contacts_first"]
        original = dict(frame)
        for key, value in (("screen", "hunter_society_hub"), ("screen_class", LOCK),
                           ("stage", "rejoined"), ("page", "HOME"), ("sampled_colors", 32),
                           ("native_contacts_count", 1), ("non_pausing", False),
                           ("filename", "../borrowed.png"), ("native_screen_instance", 999)):
            with self.subTest(key=key):
                frame.clear(); frame.update(original); frame[key] = value
                with self.assertRaises(ValueError): self.check()

    def test_missing_corrupt_and_linked_original_pngs_are_rejected(self):
        path = self.directory / "hunterlife_phone_lock_first.png"
        raw = path.read_bytes()
        path.unlink()
        with self.assertRaises(ValueError): self.check()
        path.write_bytes(raw + b"changed")
        with self.assertRaises(ValueError): self.check()
        path.unlink()
        other = self.directory / "other.png"; other.write_bytes(raw)
        path.symlink_to(other)
        with self.assertRaises(ValueError): self.check()

    def test_bound_frames_cannot_be_reused_or_changed_to_boolean_aliases(self):
        capture = self.result["hunterlife_contacts_ui"]["stages"]["first"]["captures"]["hunterlife_phone_lock_first"]
        capture["render_frame"] = True
        with self.assertRaises(ValueError): self.check()
        capture["render_frame"] = 10
        self.result["screenshots"]["hunterlife_phone_contacts_first"]["render_frame"] = 10
        self.result["hunterlife_contacts_ui"]["stages"]["first"]["captures"]["hunterlife_phone_contacts_first"]["render_frame"] = 10
        with self.assertRaises(ValueError): self.check()

    def test_original_capture_engine_diagnostics_are_required(self):
        name = "hunterlife_phone_contacts_first"
        self.result["capture_diagnostics"][name]["captured"] = False
        with self.assertRaises(ValueError): self.check()
        self.result["capture_diagnostics"][name]["captured"] = True
        self.result["capture_diagnostics"].pop(name)
        with self.assertRaises(ValueError): self.check()


if __name__ == "__main__":
    unittest.main()
