"""Reconcile trusted, downloaded integration CI receipts for one reviewed candidate.

This checks receipt contents, not artifact provenance. Obtain both artifacts
from their original GitHub Actions runs and independently verify run conclusions
and current PR identity. A match is not release or activation authorization.
"""
import argparse
import json
from pathlib import Path
import sys

from integration_acceptance import SCOPES, SHA


IDENTITY_FIELDS = ("base", "head", "checkout", "tree", "pull_request")


def positive_int(value):
    return type(value) is int and value > 0


def validate_pair(powers, compatibility, expected):
    errors = []
    if (not isinstance(expected, dict)
            or set(expected) != set(IDENTITY_FIELDS)
            or not all(isinstance(expected[k], str) and SHA.fullmatch(expected[k])
                       for k in IDENTITY_FIELDS[:-1])
            or not positive_int(expected["pull_request"])):
        return ["Invalid reviewed candidate identity"]
    run_ids = []
    for scope, receipt in (("powers", powers), ("compatibility", compatibility)):
        _, receipt_scope, _, jobs, _ = SCOPES[scope]
        if not isinstance(receipt, dict):
            errors.append(f"{scope}: receipt must be an object")
            continue
        if (type(receipt.get("schema")) is not int or receipt["schema"] != 1
                or receipt.get("scope") != receipt_scope):
            errors.append(f"{scope}: invalid receipt schema or scope")
        if receipt.get("status") != "passed" or receipt.get("errors") != []:
            errors.append(f"{scope}: receipt did not pass")
        if receipt.get("required_jobs") != sorted(jobs):
            errors.append(f"{scope}: incomplete or changed required-job inventory")
        for field in IDENTITY_FIELDS:
            value = receipt.get(field)
            if type(value) is not type(expected[field]) or value != expected[field]:
                errors.append(f"{scope}: wrong candidate {field}")
        if not positive_int(receipt.get("run_id")) or not positive_int(receipt.get("attempt")):
            errors.append(f"{scope}: invalid run identity")
        else:
            run_ids.append(receipt["run_id"])
    if len(run_ids) == 2 and run_ids[0] == run_ids[1]:
        errors.append("Powers and compatibility must come from distinct workflow runs")
    return errors


def validate_combined(powers, compatibility, slr, expected):
    """All three independent CI receipts, not packaged-byte acceptance."""
    errors = validate_pair(powers, compatibility, expected)
    if errors:
        return errors
    _, scope, _, jobs, _ = SCOPES["slr"]
    if not isinstance(slr, dict):
        return ["slr: receipt must be an object"]
    if type(slr.get("schema")) is not int or slr["schema"] != 1 or slr.get("scope") != scope:
        errors.append("slr: invalid receipt schema or scope")
    if slr.get("status") != "passed" or slr.get("errors") != []:
        errors.append("slr: receipt did not pass")
    if slr.get("required_jobs") != sorted(jobs):
        errors.append("slr: incomplete or changed required-job inventory")
    for field in IDENTITY_FIELDS:
        value = slr.get(field)
        if type(value) is not type(expected[field]) or value != expected[field]:
            errors.append(f"slr: wrong candidate {field}")
    if not positive_int(slr.get("run_id")) or not positive_int(slr.get("attempt")):
        errors.append("slr: invalid run identity")
    elif slr["run_id"] in {powers["run_id"], compatibility["run_id"]}:
        errors.append("SLR must come from a third distinct workflow run")
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--powers", type=Path, required=True)
    parser.add_argument("--compatibility", type=Path, required=True)
    parser.add_argument("--slr", type=Path, help="require the independent combined SLR qualification receipt")
    for key in IDENTITY_FIELDS[:-1]:
        parser.add_argument("--" + key, required=True)
    parser.add_argument("--pull-request", type=int, required=True)
    args = parser.parse_args()
    expected = {key: getattr(args, key) for key in IDENTITY_FIELDS}
    report = {"schema": 1, "scope": ("integration-receipt-triple-content-only" if args.slr
                        else "integration-receipt-pair-content-only"),
              "candidate": expected, "status": "blocked", "errors": []}
    try:
        powers = json.loads(args.powers.read_text(encoding="utf-8"))
        compatibility = json.loads(args.compatibility.read_text(encoding="utf-8"))
        slr = json.loads(args.slr.read_text(encoding="utf-8")) if args.slr else None
        report["errors"] = (validate_combined(powers, compatibility, slr, expected) if args.slr
                            else validate_pair(powers, compatibility, expected))
        if not report["errors"]:
            report["status"] = "matched"
            report["runs"] = {"powers": powers["run_id"], "compatibility": compatibility["run_id"]}
            if args.slr:
                report["runs"]["slr"] = slr["run_id"]
    except (OSError, ValueError, TypeError) as exc:
        report["errors"].append(str(exc))
    print(json.dumps(report, indent=2))
    return 0 if report["status"] == "matched" else 1


if __name__ == "__main__":
    sys.exit(main())
