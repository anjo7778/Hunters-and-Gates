"""Synthetic verifier controls only; these fixtures never qualify a native/rendered run."""
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_integration_diagnostics as verifier


def fixture():
    proof = dict.fromkeys(verifier.FLAGS, True)
    proof.update(mapping_count=128, refresh_request=1, first_tick=100, refresh_tick=200, rejoin_tick=300)
    frames = {}
    for index, (name, (section, page, issues, scale)) in enumerate(verifier.FRAMES.items(), 1):
        frames[name] = dict(screen="huntersgates_integration_diagnostics", construct_kind=-2, section=section,
                page=page, pages=8, issues_only=issues, gui_scale=scale, pending=False, fits=True,
                observed_rows=55, filtered_rows=8, render_frame=index * 10,
                snapshot_tick=300 if name.endswith("rejoined") else 200 if name.endswith("refreshed") else 100,
                filename=name + ".png", sha256=f"{index:064x}")
    return dict(schema=1, status="passed", source_commit="a" * 40, verification_scope="full",
                checks=list(verifier.CHECKS), integration_diagnostics=proof, screenshots=frames)


class DiagnosticEvidenceTests(unittest.TestCase):
    def test_complete_structural_control_has_nine_distinct_views(self):
        self.assertEqual(9, len(verifier.verify_records(fixture(), "a" * 40)))

    def test_partial_stale_or_failed_runs_cannot_supply_diagnostic_proof(self):
        for key, value in (("source_commit", "b" * 40), ("status", "failed"), ("verification_scope", "focused")):
            result = fixture(); result[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)

    def test_each_real_action_and_negative_handler_control_is_required(self):
        for flag in verifier.FLAGS:
            result = fixture(); result["integration_diagnostics"][flag] = False
            with self.subTest(flag=flag), self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)
        for step in verifier.CHECKS:
            result = fixture(); result["checks"].remove(step)
            with self.subTest(step=step), self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)

    def test_stale_snapshots_and_reused_framebuffers_are_rejected(self):
        names = list(verifier.FRAMES)
        for key, value in (("render_frame", 10), ("sha256", f"{1:064x}"), ("snapshot_tick", 99), ("filename", "../other.png")):
            result = fixture(); result["screenshots"][names[1]][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)

    def test_wrong_view_empty_or_pending_ui_does_not_qualify(self):
        for name in verifier.FRAMES:
            for key, value in (("pending", True), ("fits", False), ("filtered_rows", 0), ("observed_rows", 226), ("section", "UNKNOWN")):
                result = fixture(); result["screenshots"][name][key] = value
                with self.subTest(name=name, key=key), self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)

    def test_reordered_or_duplicated_reconnect_cannot_qualify(self):
        result = fixture(); result["checks"][0], result["checks"][-1] = result["checks"][-1], result["checks"][0]
        with self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)
        result = fixture(); result["checks"].append(result["checks"][0])
        with self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)
        for key, value in (("first_tick", 200), ("rejoin_tick", 200), ("refresh_request", 0), ("mapping_count", 2049)):
            result = fixture(); result["integration_diagnostics"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): verifier.verify_records(result, "a" * 40)


if __name__ == "__main__": unittest.main()
