"""Synthetic focused-gallery controls, not actual rendered acceptance evidence."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from test_client_evidence import png_fixture, png_fixture_variant
from test_judgment_authority_evidence import receipt
import verify_client_smoke
import verify_judgment_authority_gallery as gate


class JudgmentAuthorityGalleryTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.evidence = Path(temporary.name)
        self.source = "1" * 40
        self.good = receipt()
        self.good.update(schema=1, status="focused_passed", verification_scope="focused_gallery",
                         source_commit=self.source, catalog_sha256=gate.CATALOG_SHA,
                         gallery_selection=gate.SELECTION[:])
        for index, name in enumerate(gate.CAPTURES):
            raw = png_fixture(index)
            (self.evidence / (name + ".png")).write_bytes(raw)
            self.good["screenshots"][name].update(width=640, height=360, sampled_colors=120,
                                                   sha256=hashlib.sha256(raw).hexdigest())
        self.save(self.good)

    def save(self, result):
        (self.evidence / "result.json").write_text(json.dumps(result), encoding="utf-8")

    def test_nine_actual_pngs_and_five_sources_are_only_focused_presentation_acceptance(self):
        result = gate.verify(self.evidence, self.source)
        self.assertEqual((result["captures"], result["paid_sources"], result["verified_pngs"]), (9, 5, 9))
        self.assertFalse(result["complete_client_acceptance"])
        self.assertFalse(result["progression_playthrough"])
        self.assertFalse(result["human_visual_acceptance"])
        self.assertEqual(result["source_receipt_sha256"],
                         hashlib.sha256((self.evidence / "result.json").read_bytes()).hexdigest())

    def test_exact_source_catalog_success_and_selection_are_required(self):
        changes = {"source_commit": ["local", "2" * 40], "catalog_sha256": ["0" * 64],
                   "schema": [True, 2], "status": ["passed", "failed"], "verification_scope": ["full"],
                   "gallery_selection": [[], "sans_gaster_constellation", ["sans_authority"],
                                         gate.SELECTION * 2, gate.SELECTION + ["sans_authority"]],
                   "error": ["native client failed"]}
        for key, values in changes.items():
            for value in values:
                with self.subTest(key=key, value=value):
                    bad = deepcopy(self.good)
                    bad[key] = value
                    self.save(bad)
                    with self.assertRaises(ValueError):
                        gate.verify(self.evidence, self.source)
        self.save(self.good)
        for source in ("local", "1" * 39, "A" * 40, None):
            with self.subTest(expected=source), self.assertRaises(ValueError):
                gate.verify(self.evidence, source)

    def test_original_semantic_gate_still_rejects_missing_frame_and_free_source(self):
        bad = deepcopy(self.good)
        bad["screenshots"].pop(gate.CAPTURES[-1])
        self.save(bad)
        with self.assertRaisesRegex(ValueError, "Judgment Authority"):
            gate.verify(self.evidence, self.source)
        bad = deepcopy(self.good)
        bad["screenshots"][gate.CAPTURES[1]]["family_phase"]["native_entry_paid"] = 0
        self.save(bad)
        with self.assertRaisesRegex(ValueError, "Judgment Authority"):
            gate.verify(self.evidence, self.source)

    def test_changed_png_cannot_reuse_original_frame_receipt(self):
        (self.evidence / (gate.CAPTURES[-1] + ".png")).write_bytes(png_fixture_variant())
        with self.assertRaisesRegex(ValueError, "actual recorded PNG hash"):
            gate.verify(self.evidence, self.source)

    def test_dimensions_must_match_actual_png_and_every_file_must_exist(self):
        bad = deepcopy(self.good)
        bad["screenshots"][gate.CAPTURES[0]]["width"] = 1280
        self.save(bad)
        with self.assertRaises(ValueError):
            gate.verify(self.evidence, self.source)
        self.save(self.good)
        (self.evidence / (gate.CAPTURES[0] + ".png")).unlink()
        with self.assertRaises(ValueError):
            gate.verify(self.evidence, self.source)

    def test_linked_image_and_malformed_result_are_rejected(self):
        image = self.evidence / (gate.CAPTURES[0] + ".png")
        image.unlink()
        image.symlink_to(self.evidence / (gate.CAPTURES[1] + ".png"))
        with self.assertRaises(ValueError):
            gate.verify(self.evidence, self.source)
        self.save([])
        with self.assertRaises(ValueError):
            gate.verify(self.evidence, self.source)

    def test_full_client_gate_refuses_focused_result_even_after_status_relabel(self):
        self.good["status"] = "passed"
        self.save(self.good)
        with self.assertRaisesRegex(ValueError, "Focused gallery evidence cannot establish complete"):
            verify_client_smoke.verify(self.evidence, self.source)


if __name__ == "__main__":
    unittest.main()
