"""Verify source-derived native LC tests and their actual personal-bank witness.

This gate accepts only the explicit Lightman's Currency runtime. An optional-mod
absence test, compile success or metadata inspection is not LC gameplay evidence.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import os
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

from prepare_currency_test import validate_lock


ROOT = Path(__file__).resolve().parents[1]
TEST_DIR = Path("addon/src/gameTest/java/com/huntersandgates/test")
LOCK = Path("addon/currency-test.lock.json")
RUNTIME_TEST = "optionalcurrencyprofileattestsactualbankauthority"
COMMIT = re.compile(r"[0-9a-f]{40}")
_JAVA_NON_CODE = re.compile(r'""".*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*.*?\*/', re.S)
_GAME_METHOD = re.compile(r"@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+([A-Za-z_$][\w$]*)\s*\(")


class CurrencyEvidenceError(ValueError):
    pass


def require(condition: bool, message: str) -> None:
    if not condition:
        raise CurrencyEvidenceError(message)


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def bounded_read(path: Path, limit: int) -> bytes:
    require(path.is_file() and not path.is_symlink(), "Missing or symlinked currency evidence: " + str(path))
    require(0 < path.stat().st_size <= limit, "Empty or oversized currency evidence: " + str(path))
    with path.open("rb") as stream:
        raw = stream.read(limit + 1)
    require(0 < len(raw) <= limit, "Currency evidence changed size while reading")
    return raw


def _unique_pairs(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON member: " + str(key))
        result[key] = value
    return result


def read_json(path: Path) -> tuple[dict, bytes]:
    raw = bounded_read(path, 2 * 1024 * 1024)
    try:
        value = json.loads(raw, object_pairs_hook=_unique_pairs,
                           parse_constant=lambda _: (_ for _ in ()).throw(CurrencyEvidenceError("Non-finite JSON value")))
    except (UnicodeDecodeError, json.JSONDecodeError) as failure:
        raise CurrencyEvidenceError("Malformed currency JSON evidence") from failure
    require(type(value) is dict, "Currency evidence must be a JSON object")
    return value, raw


def currency_methods(root: Path) -> dict[str, list[str]]:
    sources = sorted((root / TEST_DIR).glob("Credits*GameTests.java"))
    require(bool(sources), "No current Credits*GameTests sources were found")
    coverage, seen = {}, set()
    for source in sources:
        raw = source.read_text(encoding="utf-8")
        code = _JAVA_NON_CODE.sub(lambda match: re.sub(r"[^\n]", " ", match.group()), raw)
        methods = sorted(name.lower() for name in _GAME_METHOD.findall(code))
        require(bool(methods) and len(methods) == len(re.findall(r"@GameTest\b", code))
                and len(methods) == len(set(methods)),
                "Missing, duplicate or unsupported currency GameTest declaration: " + source.name)
        require(not seen.intersection(methods), "Currency native method names must be globally unique")
        seen.update(methods)
        coverage[source.relative_to(root).as_posix()] = methods
    require(RUNTIME_TEST in seen, "The native currency fixture attestation GameTest is missing")
    return coverage


def _git(root: Path, *arguments: str) -> str | None:
    try:
        result = subprocess.run(["git", "-C", str(root), *arguments], capture_output=True, text=True, timeout=10, check=False)
        return result.stdout.strip() if result.returncode == 0 else None
    except (OSError, subprocess.TimeoutExpired):
        return None


def attribution(root: Path, source_sha: str | None) -> dict:
    ci_sha = os.environ.get("GITHUB_SHA") or None
    head = _git(root, "rev-parse", "HEAD")
    source = source_sha or ci_sha or head
    require(type(source) is str and COMMIT.fullmatch(source) is not None, "A complete 40-character source commit is required")
    require(ci_sha is None or source == ci_sha, "Requested source commit contradicts GITHUB_SHA")
    require(head is None or head == source, "Requested source commit differs from the inspected git HEAD")
    paths = set((root / TEST_DIR).glob("Credits*GameTests.java"))
    paths.update((root / "addon/src/main/java/com/huntersandgates/currency").rglob("*.java"))
    for relative in (LOCK, Path("addon/build.gradle"), Path("tools/prepare_currency_test.py"), Path("tools/verify_currency_results.py")):
        if (root / relative).is_file():
            paths.add(root / relative)
    hashes = {path.relative_to(root).as_posix(): digest(path.read_bytes()) for path in sorted(paths)}
    status = _git(root, "status", "--porcelain", "--untracked-files=normal")
    return {"source_commit": source, "git_head": head, "ci": ci_sha is not None,
            "dirty_worktree": status != "" if status is not None else None,
            "source_files": hashes,
            "source_tree_sha256": digest(json.dumps(hashes, sort_keys=True, separators=(",", ":")).encode())}


def verify_runtime(runtime: dict, pin: dict, source: dict) -> dict:
    require(type(runtime.get("schema")) is int and runtime["schema"] == 1, "Unsupported currency runtime schema")
    require(runtime.get("currency_runtime") is True, "Optional absence is not Lightman's Currency gameplay evidence")
    require(runtime.get("backend") == "lightmanscurrency" and runtime.get("accountAuthority") == "personal_bank"
            and runtime.get("unit") == "Credits" and runtime.get("chain") == "main"
            and type(runtime.get("creditsPerBaseUnit")) is int and runtime["creditsPerBaseUnit"] == 1,
            "Currency runtime must use the fixed native personal-bank Credits authority")
    for key in ("modId", "modVersion", "filename", "sha256"):
        require(runtime.get(key) == pin[key], "Actual loaded currency artifact does not match its exact pin: " + key)
    require(runtime.get("automaticIssuanceDisabled") is True, "Native automatic issuance controls were not verified")
    require(type(runtime.get("builtInMirrorAccounts")) is int and runtime["builtInMirrorAccounts"] == 0,
            "Native personal-bank authority must have no spendable built-in mirror")
    require("currency_tests_only" not in runtime or type(runtime["currency_tests_only"]) is bool,
            "Currency-only attribution flag must be boolean")
    reported = runtime.get("source_commit")
    if reported == source["source_commit"]:
        source.update(reported_source_commit=reported, source_binding="matching-runtime-commit")
    else:
        require(reported == "local" and not source["ci"] and source["git_head"] == source["source_commit"],
                "Native currency evidence is not attributed to the requested source commit")
        source.update(reported_source_commit="local", source_binding="local-worktree-observed-after-run")
    values = ("before", "spent", "after", "nativeBankAfter", "counterpartyBefore", "counterpartyAfter", "totalBefore", "totalAfter", "total")
    for name in values:
        require(type(runtime.get(name)) is int and 0 <= runtime[name] <= 1_000_000_000_000_000,
                "Invalid integer Credits evidence: " + name)
    require(runtime["before"] > runtime["after"] and runtime["spent"] > 0
            and runtime["before"] - runtime["after"] == runtime["spent"]
            and runtime["nativeBankAfter"] == runtime["after"]
            and runtime["counterpartyAfter"] - runtime["counterpartyBefore"] == runtime["spent"]
            and runtime["before"] + runtime["counterpartyBefore"] == runtime["totalBefore"]
            and runtime["after"] + runtime["counterpartyAfter"] == runtime["totalAfter"]
            and runtime["totalBefore"] == runtime["totalAfter"] == runtime["total"],
            "Actual native bank and counterparty deltas must conserve the whole price")
    for name in ("systemGoldBefore", "systemGoldAfter"):
        require(type(runtime.get(name)) in (int, float) and math.isfinite(runtime[name]) and runtime[name] > 0,
                "A finite positive independent System Gold sentinel is required")
    require(runtime.get("systemGoldUnchanged") is True and runtime["systemGoldBefore"] == runtime["systemGoldAfter"],
            "World currency must leave private System Gold unchanged")
    return {name: runtime[name] for name in (*values, "systemGoldBefore", "systemGoldAfter", "systemGoldUnchanged",
                                            "accountAuthority", "unit", "chain", "creditsPerBaseUnit", "builtInMirrorAccounts")}


def verify_native(root: Path, xml: Path, runtime_path: Path, source_sha: str | None = None) -> dict:
    root = root.resolve()
    expected = currency_methods(root)
    source = attribution(root, source_sha)
    lock, lock_raw = read_json(root / LOCK)
    try:
        pin = validate_lock(lock)
    except (ValueError, TypeError, KeyError, AttributeError) as failure:
        raise CurrencyEvidenceError("Invalid isolated currency fixture lock: " + str(failure)) from failure
    raw = bounded_read(xml, 16 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "DTD/entity XML is not accepted")
    try:
        document = ET.fromstring(raw)
    except ET.ParseError as failure:
        raise CurrencyEvidenceError("Malformed native currency XML") from failure
    require(document.tag in {"testsuite", "testsuites"}, "Expected native JUnit testsuite XML")
    cases = list(document.iter("testcase"))
    require(bool(cases), "Currency report contains no individual native testcases")
    for suite in document.iter():
        if suite.tag in {"testsuite", "testsuites"}:
            for field in ("failures", "errors", "skipped", "disabled"):
                require(field not in suite.attrib or re.fullmatch(r"0+", suite.attrib[field]) is not None,
                        "Native report declares failures or skipped cases: " + field)
    by_name: dict[str, list[ET.Element]] = {}
    for case in cases:
        by_name.setdefault(case.get("name", ""), []).append(case)
        require(case.get("status", "run") in {"run", "pass", "passed"}
                and not any(child.tag in {"failure", "error", "skipped", "disabled"} for child in case.iter()),
                "Native report includes a failed, skipped or disabled testcase: " + case.get("name", "<unnamed>"))
    coverage = {}
    for path, methods in expected.items():
        for name in methods:
            matches = by_name.get(name, [])
            require(len(matches) == 1, "Current currency GameTest must pass exactly once: " + name)
            require(matches[0].get("classname", "").startswith("huntersgates:"),
                    "Currency testcase must come from the native Hunters & Gates namespace: " + name)
        coverage[path] = {"expected": len(methods), "passed": len(methods), "methods": methods}
    runtime, runtime_raw = read_json(runtime_path)
    observed = verify_runtime(runtime, pin, source)
    count = sum(len(methods) for methods in expected.values())
    return {"schema": 1, "status": "passed", "mode": "native-lightmanscurrency", "source": source,
            "scope": "Current source-derived Credits*GameTests and native personal bank; rendered client and release approval are separate",
            "expected": count, "passed": count, "total_native_cases": len(cases), "coverage": coverage,
            "fixture": {"lock_file": LOCK.as_posix(), "lock_sha256": digest(lock_raw),
                        "minecraft": lock["minecraft"], "neoforge": lock["neoforge"], "java": lock["java"],
                        "mod": {key: pin[key] for key in ("modId", "modVersion", "filename", "sha256", "size")},
                        "integrationAllowed": False},
            "observations": observed,
            "reports": {"xml": {"file": xml.name, "sha256": digest(raw)},
                        "runtime": {"file": runtime_path.name, "sha256": digest(runtime_raw)}}}


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--xml", type=Path, required=True)
    parser.add_argument("--runtime", type=Path, required=True)
    parser.add_argument("--source-sha")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args(argv)
    try:
        result = verify_native(args.root, args.xml, args.runtime, args.source_sha)
    except (CurrencyEvidenceError, OSError) as failure:
        print("Currency evidence rejected: " + str(failure), file=sys.stderr)
        return 1
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(f"Verified {result['passed']} current native currency tests with actual Lightman's Currency bank authority.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
