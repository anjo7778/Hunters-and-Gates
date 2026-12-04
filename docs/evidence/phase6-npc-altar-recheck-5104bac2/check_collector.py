"""Execute the unchanged workflow collectors against bounded synthetic logs.

This validates diagnostic transport only, never native gameplay or acceptance.
Usage: python check_collector.py REPOSITORY VERIFIER_WORKTREE OUTPUT_JSON
"""
from __future__ import annotations

import hashlib
import importlib.util
import json
import os
from pathlib import Path
import sys
import tempfile

import yaml


def run(repo, verifier_repo):
    sys.path.insert(0, str(verifier_repo))
    sys.path.insert(0, str(repo / "tools"))
    from compatibility import scrub
    spec = importlib.util.spec_from_file_location("altar_synthetic_parser_control", verifier_repo / "tests/test_npc_aegis_evidence.py")
    controls = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(controls)
    snapshot = controls.observed_altar_geometry_wait()["first_unavailable_altar_geometry"]
    marker = "HG_NPC_FIRST_UNAVAILABLE_ALTAR_GEOMETRY "
    block = marker + json.dumps(snapshot, indent=2) + "\n"
    failure = "HG_NATIVE_FAILURE fixture stopped; altarGeometryUnavailable=4999 altarGeometryRecoveries=1\n"
    assert max(len(line) for line in block.splitlines()) < 1024
    bodies = []
    for name in (".github/workflows/powers.yml", ".github/workflows/phase6-workshop-preflight.yml"):
        raw = (repo / name).read_bytes()
        document = yaml.safe_load(raw)
        for job_name, job in document["jobs"].items():
            for step in job.get("steps", []):
                if step.get("name") == "Retain bounded original NPC acquisition receipts and scrubbed failure log":
                    bodies.append((name, job_name, step["run"], hashlib.sha256(raw).hexdigest()))
    assert len(bodies) == 3
    assert len({body for _, _, body, _ in bodies}) == 1
    original_cwd = Path.cwd()
    receipts = []
    padding = "ordinary diagnostic filler\n" * 100_000
    cases = {
        "multiline_failure": block + ("X" * 1025) + "\n" + failure,
        "marker_inside_2MiB_tail": "OLD_PREFIX_SENTINEL\n" + padding + block + failure,
        "marker_outside_2MiB_tail": block + padding + failure,
    }
    try:
        for name, job, body, source_hash in bodies:
            for case, log in cases.items():
                with tempfile.TemporaryDirectory(prefix="altar-collector-") as temporary:
                    base = Path(temporary)
                    native = base / "addon/build/gametest-npc-aegis-acquisition"
                    (native / "logs").mkdir(parents=True)
                    (native / "logs/latest.log").write_text(log)
                    os.chdir(base)
                    os.environ["NPC_EVIDENCE_OUTPUT"] = "collected"
                    os.environ["EXACT_SOURCE"] = "5104bac256f1be819b15b711eafb3b8a7960bb83"
                    exec(compile(body, name + ":" + job, "exec"), {"__name__": "bounded_collector_control"})
                    diagnostics = json.loads((base / "collected/diagnostics.json").read_text())
                    retained = (base / "collected/latest.scrubbed.log").read_text()
                    expected_presence = case != "marker_outside_2MiB_tail"
                    assert (marker in retained) is expected_presence
                    if expected_presence:
                        value, _ = json.JSONDecoder().raw_decode(retained.split(marker, 1)[1])
                        assert value == json.loads(scrub(json.dumps(snapshot)))
                    assert "altarGeometryUnavailable=4999 altarGeometryRecoveries=1" in retained
                    assert diagnostics["status"] == "diagnostic_only"
                    assert diagnostics["unavailable"]["evidence.json"] == "missing_or_linked"
                    assert diagnostics["log"]["retained_tail_bytes"] <= 2 * 1024 * 1024
                    assert diagnostics["log"]["scrubbed_bytes"] <= 2 * 1024 * 1024
                    assert diagnostics["log"]["omitted_overlong_lines"] == (1 if case == "multiline_failure" else 0)
                    assert "OLD_PREFIX_SENTINEL" not in retained
                    receipts.append({"workflow": name, "job": job, "workflow_sha256": source_hash,
                                     "collector_body_sha256": hashlib.sha256(body.encode()).hexdigest(),
                                     "case": case, "status": "pass", "marker_retained": expected_presence,
                                     "observed_log_bounds": diagnostics["log"]})
    finally:
        os.chdir(original_cwd)
    return {"schema": 1, "scope": "Synthetic execution of unchanged collectors; no native/JVM acceptance",
            "controls_passed": len(receipts), "controls_expected": 9,
            "snapshot_longest_line_characters": max(len(line) for line in block.splitlines()),
            "collector_bounds_unchanged": {"tail_bytes": 2 * 1024 * 1024, "line_characters": 1024},
            "retention_limit": "All multiline JSON survives when inside the existing tail. Deliberately earlier data outside that tail is omitted. Failure counters remain in the terminal status; no global retention beyond the existing bound is claimed.",
            "controls": receipts}


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    result = run(Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve())
    Path(sys.argv[3]).write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps({"passed": result["controls_passed"], "expected": result["controls_expected"],
                      "scope": result["scope"]}))
