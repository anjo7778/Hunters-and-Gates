"""Synthetic rejection controls only; no fixture here constitutes gameplay or rendered acceptance."""
import copy
import hashlib
from pathlib import Path
import sys
import tempfile
import unittest
import uuid

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_talent_client import (DISCIPLINES, LABELS, RATE_FIELDS, image_pixels, initial_rates,
                                  native_id, rate, verify_paid_pair, visible_pages)

PUPIL = "00000000-0000-0000-0000-000000000001"
TEACHER = "00000000-0000-0000-0000-000000000002"


def paid_control():
    def profile(who, level, wallet):
        return {"hunterId": who, "level": level, "xp": 0, "trainingSessions": 0, "marketGold": wallet,
                "combatFatigue": 0, "discipline": 0, "potential": 50, "rank": "E",
                "huntersgates_growth": {"schema": 2, "hunter_id": who, "training_sessions": 0,
                    "evolution": {"schema": 1, "level": str(level), "xp": "0", "fractional_xp": 0, "efficiency_permille": 1050}}}
    before, teacher_before = profile(PUPIL, 35, 500), profile(TEACHER, 40, 100)
    after, teacher_after = copy.deepcopy(before), copy.deepcopy(teacher_before)
    entries = {name: {"initial_permille": value, "earned_permille": int(name == "PHYSICAL")}
               for name, value in initial_rates(PUPIL).items()}
    raw, cycle = 40, 41
    event = str(uuid.UUID(bytes=hashlib.md5(f"huntersgates:native-paid-discipline-lesson-v1:{PUPIL}:{TEACHER}:PHYSICAL:{cycle}:1".encode()).digest(), version=3))
    receipt = {"rule": "native-paid-discipline-lesson-v1", "event": event, "hunter": PUPIL, "teacher": TEACHER,
               "discipline": "PHYSICAL", "cycle": cycle, "training_sessions": 1, "tuition": 45, "raw_xp": raw}
    prior = 1050 * initial_rates(PUPIL)["PHYSICAL"] // 1000
    xp, fraction = divmod(raw * prior, 1000)
    after.update(marketGold=455, combatFatigue=8, trainingSessions=1, xp=xp)
    teacher_after.update(marketGold=145, combatFatigue=2)
    after["huntersgates_growth"]["training_sessions"] = 1
    after["huntersgates_growth"]["evolution"].update(schema=3, xp=str(xp), fractional_xp=fraction,
        talents={"schema": 1, "rule": "native-discipline-learning-v1", "hunter": PUPIL,
                 "disciplines": entries, "last_lesson": receipt})
    lesson = {"cycle": cycle, "tuition": 45, "raw_xp": raw, "prior_physical_permille": prior, "receipt": event,
              "same_cycle_replay_denied": True, "mentor_released_after_completion": True}
    return [before, after, teacher_before, teacher_after, PUPIL, TEACHER, lesson]


def pages_control(state="active"):
    paid = verify_paid_pair(*paid_control())
    lines = ["Public original registration", "Owner inspection · Level 35", f"Frozen base learning rate: ×{rate(paid['base_permille'])}",
             "Discipline learning: active for eligible lessons and medical work." if state == "active"
             else "Discipline learning paused · stored rates, currently not applied."]
    lines.extend(f"{label}: ×{rate(paid[field])}" for label, field in zip(LABELS, RATE_FIELDS))
    lines.extend(["Discipline rates include the frozen base; source eligibility still applies.",
                  "Registered rank is separate.", "Another original public row."])
    capacity = 4
    pages = [{"state": state, "native_id": PUPIL,
              "screen": "com.huntersandgates.client.settings.SocietyDetailScreen", "page": index,
              "visible_start": index * capacity, "visible_capacity": capacity, "total_wrapped_lines": len(lines),
              "frame": 20 + 4 * index, "visible_text_lines": lines[index * capacity:(index + 1) * capacity]}
             for index in range((len(lines) + capacity - 1) // capacity)]
    return pages, paid


class TalentNativeEvidence(unittest.TestCase):
    def test_disclosed_paid_control(self):
        self.assertEqual(verify_paid_pair(*paid_control())["base_permille"], 1050)

    def reject(self, mutation):
        values = paid_control(); mutation(values)
        with self.assertRaises((ValueError, TypeError, KeyError)):
            verify_paid_pair(*values)

    def test_free_tuition(self):
        self.reject(lambda v: v[1].__setitem__("marketGold", 500))

    def test_minted_teacher_payment(self):
        self.reject(lambda v: v[3].__setitem__("marketGold", 146))

    def test_missing_teacher_fatigue(self):
        self.reject(lambda v: v[3].__setitem__("combatFatigue", 0))

    def test_duplicate_training_award(self):
        self.reject(lambda v: v[1].__setitem__("trainingSessions", 2))

    def test_duplicate_xp_award(self):
        def change(v):
            v[1]["xp"] += 1; v[1]["huntersgates_growth"]["evolution"]["xp"] = str(v[1]["xp"])
        self.reject(change)

    def test_retroactive_improved_learning_rate(self):
        self.reject(lambda v: v[1]["huntersgates_growth"]["evolution"].__setitem__("fractional_xp", 999))

    def test_other_discipline_invented(self):
        self.reject(lambda v: v[1]["huntersgates_growth"]["evolution"]["talents"]["disciplines"]["HEALING"].__setitem__("earned_permille", 1))

    def test_identity_rerolled(self):
        self.reject(lambda v: v[1]["huntersgates_growth"]["evolution"]["talents"]["disciplines"]["PHYSICAL"].__setitem__("initial_permille", 999))

    def test_receipt_foreign_instructor(self):
        self.reject(lambda v: v[1]["huntersgates_growth"]["evolution"]["talents"]["last_lesson"].__setitem__("teacher", PUPIL))

    def test_missing_replay_observation(self):
        self.reject(lambda v: v[6].__setitem__("same_cycle_replay_denied", False))

    def test_missing_original_growth_training_checkpoint(self):
        self.reject(lambda v: v[1]["huntersgates_growth"].__setitem__("training_sessions", 0))

    def test_prelearned_payload_is_not_real_completion(self):
        self.reject(lambda v: v[0]["huntersgates_growth"]["evolution"].__setitem__("talents", v[1]["huntersgates_growth"]["evolution"]["talents"]))

    def test_public_rank_must_remain_original(self):
        self.reject(lambda v: v[1].__setitem__("rank", "S"))

    def test_exact_native_int_uuid(self):
        self.assertEqual(native_id((0, 0, 0, 1)), PUPIL)
        with self.assertRaises(ValueError): native_id((0, 0, 1))


class TalentVisiblePages(unittest.TestCase):
    def test_actual_visible_slice_controls(self):
        for state in ("active", "paused"):
            pages, rates = pages_control(state)
            self.assertIn("Physical:", visible_pages(pages, state, PUPIL, rates))

    def reject(self, mutation, state="active"):
        pages, rates = pages_control(state); mutation(pages)
        with self.assertRaises((ValueError, TypeError, KeyError)):
            visible_pages(pages, state, PUPIL, rates)

    def test_missing_last_page(self):
        self.reject(lambda pages: pages.pop())

    def test_hidden_full_line_list_cannot_replace_visible_window(self):
        self.reject(lambda pages: pages[0]["visible_text_lines"].extend(pages[1]["visible_text_lines"]))

    def test_stale_different_native_identity(self):
        self.reject(lambda pages: pages[1].__setitem__("native_id", TEACHER))

    def test_reused_frame_before_page_was_drawn(self):
        self.reject(lambda pages: pages[1].__setitem__("frame", pages[0]["frame"]))

    def test_duplicate_page_index(self):
        self.reject(lambda pages: pages[1].__setitem__("page", 0))

    def test_paused_stored_rates_cannot_claim_active_benefit(self):
        self.reject(lambda pages: pages[0]["visible_text_lines"].__setitem__(3, "Discipline learning: active for eligible lessons and medical work."), "paused")

    def test_wrong_original_rate(self):
        self.reject(lambda pages: pages[1]["visible_text_lines"].__setitem__(0, "Physical: ×9.999"))


class TalentPixelEvidence(unittest.TestCase):
    def control(self, directory):
        image = Image.new("RGB", (960, 540), (10, 20, 30)); draw = ImageDraw.Draw(image)
        # These simple rectangles deliberately test the reader, not actual glyphs or a game client.
        draw.rectangle((40, 200, 48, 210), fill=(231, 241, 250))
        path = directory / "active_page_0.png"; image.save(path)
        return {"filename": path.name, "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
                "width": 960, "height": 540, "gui_width": 480, "gui_height": 270, "text_color_rgb": 0xe7f1fa,
                "visible_text_lines": ["Synthetic reader control"],
                "text_rows": [{"text": "Synthetic reader control", "x": 20, "y": 100, "width": 430, "height": 11}]}

    def test_bounded_coordinate_control(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp); page = self.control(directory)
            image_pixels(directory, page, "active_page_0")

    def test_blank_reported_line_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp); page = self.control(directory); page["text_rows"][0]["y"] = 120
            with self.assertRaises(ValueError): image_pixels(directory, page, "active_page_0")

    def test_offscreen_text_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp); page = self.control(directory); page["text_rows"][0]["y"] = 269
            with self.assertRaises(ValueError): image_pixels(directory, page, "active_page_0")

    def test_one_drawn_line_cannot_stand_in_for_two(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp); page = self.control(directory)
            page["visible_text_lines"].append(page["visible_text_lines"][0])
            page["text_rows"].append(dict(page["text_rows"][0]))
            with self.assertRaises(ValueError): image_pixels(directory, page, "active_page_0")

    def test_relabelled_png_hash_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp); page = self.control(directory); page["sha256"] = "0" * 64
            with self.assertRaises(ValueError): image_pixels(directory, page, "active_page_0")


if __name__ == "__main__":
    unittest.main()
