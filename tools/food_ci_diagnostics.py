#!/usr/bin/env python3
"""Bounded, read-only diagnostics for the isolated food workflow.

Test exit status and verify_food_results.py remain the acceptance gates. This
script exposes original disposable-world captures for remote review when the
reviewer's local executor is unavailable; it never alters evidence or a world.
"""
from __future__ import annotations

import argparse
import base64
import json
from pathlib import Path
import xml.etree.ElementTree as ET

CAPTURES = (
    "01-world-creation-food-options.png",
    "02-relaxed-food-world-selected.png",
    "03-convenience-store-six-hunter-meals.png",
    "04-restaurant-tables-kitchen-menu.png",
    "05-live-convenience-menu.png",
    "06-paid-menu-receipt.png",
    "07-same-store-after-save-rejoin.png",
)

def read_bounded(path: Path, limit: int) -> bytes | None:
    if not path.is_file():
        print(f"Food diagnostic unavailable: {path}")
        return None
    if path.stat().st_size > limit:
        print(f"Food diagnostic exceeds bound: {path}")
        return None
    return path.read_bytes()

def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--xml", type=Path)
    parser.add_argument("--client", type=Path)
    args = parser.parse_args()
    if args.xml:
        unit_dir = args.xml.parents[1] / "test-results" / "test"
        suites = sorted(unit_dir.glob("TEST-*.xml"))
        unit_counts = {"suites": len(suites), "tests": 0, "failures": 0, "errors": 0, "skipped": 0}
        for suite in suites[:300]:
            raw_suite = read_bounded(suite, 4_000_000)
            if raw_suite is None:
                continue
            unit_root = ET.fromstring(raw_suite)
            for key in ("tests", "failures", "errors", "skipped"):
                unit_counts[key] += int(unit_root.get(key, "0"))
        print("FOOD_UNIT_RESULTS " + json.dumps(unit_counts, sort_keys=True))
        raw = read_bounded(args.xml, 4_000_000)
        if raw is not None:
            root = ET.fromstring(raw)
            cases = list(root.iter("testcase"))
            failures = []
            for case in cases:
                for detail in list(case):
                    if detail.tag in {"failure", "error", "skipped"}:
                        failures.append({
                            "test": case.get("name"),
                            "class": case.get("classname"),
                            "kind": detail.tag,
                            "message": detail.get("message"),
                            "detail": (detail.text or "")[:8000],
                        })
            print("FOOD_NATIVE_XML " + json.dumps({
                "tests": len(cases), "failures_errors_skips": failures[:100]
            }, sort_keys=True))
        witness = read_bounded(args.xml.parent / "food-runtime.json", 200_000)
        if witness is not None:
            print("FOOD_NATIVE_RUNTIME " + witness.decode("utf-8"))
    if args.client:
        report = read_bounded(args.client / "result.json", 300_000)
        if report is not None:
            print("FOOD_CLIENT_RESULT " + report.decode("utf-8"))
        for name in CAPTURES:
            raw = read_bounded(args.client / name, 1_500_000)
            if raw is None:
                continue
            if not raw.startswith(b"\x89PNG\r\n\x1a\n"):
                print(f"Food capture has invalid PNG signature: {name}")
                continue
            encoded = base64.b64encode(raw).decode("ascii")
            chunks = [encoded[i:i+48_000] for i in range(0, len(encoded), 48_000)]
            for index, chunk in enumerate(chunks):
                print("FOOD_REVIEW_PNG " + json.dumps({
                    "name": name, "index": index, "count": len(chunks), "data": chunk
                }, separators=(",", ":")))

if __name__ == "__main__":
    main()
