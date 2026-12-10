"""Strict, separately scoped evidence for the isolated Phase 4.19 food feature.

The native mode discovers current annotated Food*GameTests from source. The
client mode checks the native client report and its actual framebuffer PNGs.
Neither mode substitutes for the existing pack/release evidence gates.
"""
from __future__ import annotations

import argparse
from collections import Counter
from datetime import datetime, timezone
import hashlib
import json
import math
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
from uuid import UUID
import xml.etree.ElementTree as ET
import zlib

from prepare_food_test import validate_lock


ROOT = Path(__file__).resolve().parents[1]
TEST_DIR = Path("addon/src/gameTest/java/com/huntersandgates/test")
LOCK = Path("addon/food-test.lock.json")
CURRENCY_LOCK = Path("addon/currency-test.lock.json")
CLIENT_SOURCE = Path("addon/src/clientTest/java/com/huntersandgates/test/client/FoodClientSmoke.java")
CURRENCY_CREATION_SOURCES = tuple(Path(path) for path in (
    CLIENT_SOURCE.as_posix(),
    "addon/src/main/java/com/huntersandgates/client/mixin/CreateWorldScreenMixin.java",
    "addon/src/main/java/com/huntersandgates/client/settings/PowerCreationTab.java",
    "addon/src/main/java/com/huntersandgates/client/settings/PowerSettingsClient.java",
    "addon/src/main/java/com/huntersandgates/currency/client/CurrencyCreationClient.java",
    "addon/src/main/java/com/huntersandgates/currency/NewWorldCurrencyHandoff.java",
    "addon/src/main/java/com/huntersandgates/currency/CurrencySelection.java",
    "addon/src/main/java/com/huntersandgates/currency/WorldCurrencyConfig.java",
    "addon/src/main/java/com/huntersandgates/currency/WorldCurrencyServer.java",
    "addon/src/main/java/com/huntersandgates/currency/WorldCredits.java",
    "addon/src/main/java/com/huntersandgates/currency/WorldCreditsSavedData.java",
    "addon/src/main/resources/huntersgates.client.mixins.json",
))
RUNTIME_TEST = "optionalcuisinesfailclosedoruseregisteredfoodandpaidcontainers"
SHA256 = re.compile(r"[0-9a-f]{64}")
COMMIT = re.compile(r"[0-9a-f]{40}")
_JAVA_NON_CODE = re.compile(r'""".*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*.*?\*/', re.S)
_GAME_METHOD = re.compile(r"@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+([A-Za-z_$][\w$]*)\s*\(")

CAPTURES = (
    "01-world-creation-food-options", "02-relaxed-food-world-selected",
    "03-convenience-store-six-hunter-meals", "04-restaurant-tables-kitchen-menu",
    "05-live-convenience-menu", "06-paid-menu-receipt", "07-same-store-after-save-rejoin",
)
CLIENT_CHECKS = (
    "title screen ready", "open native food world creation", "native creation screen loaded",
    "configure disposable flat fixture", "open actual Hunters and Gates tab",
    "verify default relaxed hunger and isolated disabled food economy",
    "select Classic Gold through the native money control", "capture " + CAPTURES[0],
    "select Credits through the native money control", "enable food with native control",
    "cycle native hunger mode Relaxed", "cycle native hunger mode Normal",
    "cycle native hunger mode Realistic", "cycle native hunger mode Disabled",
    "restore recommended relaxed hunger", "capture " + CAPTURES[1],
    "create actual disposable food world", "food world joins", "retain native owner identity",
    "verify native new-world currency selection before fixture funding",
    "verify exact-world food selection and prepare clear test district",
    "bounded physical district construction completes",
    "frame the real convenience store and six registered Hunter meal icons",
    "allow actual store and items to render", "capture " + CAPTURES[2],
    "frame the functional restaurant tables and kitchen", "allow dining room rendering",
    "capture " + CAPTURES[3], "paid convenience-store staff arrive through native navigation",
    "open real funded convenience-store quote",
    "server menu reaches actual client screen", "check live menu Credits stock and non-pausing behavior",
    "capture " + CAPTURES[4], "buy one serving through the rendered native buy button",
    "paid menu purchase settles in Credits and preserves private System Gold",
    "updated receipt and stock render after the native recipe toast", "capture " + CAPTURES[5], "close actual food shop",
    "record physical store and funds before actual save", "save and disconnect actual food world",
    "food world fully disconnects", "reopen original saved food world", "original saved food world rejoins",
    "verify district Credits private System Gold and purchased item after rejoin",
    "rejoined store renders", "capture " + CAPTURES[6],
)
BUSINESSES = frozenset({
    "FARM", "GREENHOUSE", "LIVESTOCK", "FISHERY", "FOOD_FACTORY", "WAREHOUSE",
    "AGRICULTURAL_CENTER", "SUPERMARKET", "CONVENIENCE_STORE", "KOREAN_RESTAURANT",
    "JAPANESE_RESTAURANT", "FAST_FOOD", "STEAKHOUSE", "CAFE", "BAKERY", "BUTCHER",
    "FISH_MARKET", "HUNTER_CAFETERIA", "GUILD_CAFETERIA",
})
MEALS = frozenset({"hunter_breakfast", "high_protein_meal", "mana_infused_meal",
                   "dungeon_ration", "monster_steak", "pre_raid_feast"})


class FoodEvidenceError(ValueError):
    pass


def require(condition: bool, message: str) -> None:
    if not condition:
        raise FoodEvidenceError(message)


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def bounded_read(path: Path, limit: int) -> bytes:
    require(path.is_file() and not path.is_symlink(), "Missing or symlinked evidence file: " + str(path))
    require(0 < path.stat().st_size <= limit, "Empty or oversized evidence file: " + str(path))
    with path.open("rb") as stream:
        result = stream.read(limit + 1)
    require(0 < len(result) <= limit, "Evidence changed size while reading: " + str(path))
    return result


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
                           parse_constant=lambda value: (_ for _ in ()).throw(FoodEvidenceError("Non-finite JSON value")))
    except (UnicodeDecodeError, json.JSONDecodeError) as error:
        raise FoodEvidenceError("Invalid JSON evidence: " + str(path)) from error
    require(type(value) is dict, "Evidence must contain a JSON object: " + str(path))
    return value, raw


def food_methods(root: Path) -> dict[str, list[str]]:
    """Fail closed when a new annotation is not understood; do not hard-code a test count."""
    sources = sorted((root / TEST_DIR).glob("Food*GameTests.java"))
    require(bool(sources), "No current Food*GameTests sources were found")
    result, seen = {}, set()
    for path in sources:
        raw = path.read_text(encoding="utf-8")
        code = _JAVA_NON_CODE.sub(lambda match: re.sub(r"[^\n]", " ", match.group()), raw)
        methods = sorted(name.lower() for name in _GAME_METHOD.findall(code))
        require(bool(methods) and len(methods) == len(re.findall(r"@GameTest\b", code))
                and len(methods) == len(set(methods)),
                "Missing, duplicate or unsupported @GameTest declaration: " + path.name)
        require(not seen.intersection(methods), "Food GameTest method names must be globally unique")
        seen.update(methods)
        result[path.relative_to(root).as_posix()] = methods
    require(RUNTIME_TEST in seen, "The native food fixture attestation GameTest is missing")
    return result


def _git(root: Path, *arguments: str) -> str | None:
    try:
        value = subprocess.run(["git", "-C", str(root), *arguments], capture_output=True,
                               text=True, timeout=10, check=False)
        return value.stdout.strip() if value.returncode == 0 else None
    except (OSError, subprocess.TimeoutExpired):
        return None


def attribution(root: Path, requested: str | None) -> dict:
    ci_sha = os.environ.get("GITHUB_SHA") or None
    head = _git(root, "rev-parse", "HEAD")
    source = requested or ci_sha or head
    require(type(source) is str and COMMIT.fullmatch(source) is not None,
            "A complete 40-character --source-sha, GITHUB_SHA or git HEAD is required")
    require(ci_sha is None or source == ci_sha, "--source-sha contradicts this CI run's GITHUB_SHA")
    paths = set((root / TEST_DIR).glob("Food*GameTests.java"))
    paths.update((root / "addon/src/main/java/com/huntersandgates/food").rglob("*.java"))
    paths.update((root / "addon/src/main/java/com/huntersandgates/currency").rglob("*.java"))
    for relative in (*CURRENCY_CREATION_SOURCES, CLIENT_SOURCE.with_name("WorldMoneyClientWitness.java"), LOCK,
                     CURRENCY_LOCK, Path("addon/build.gradle"), Path("tools/verify_food_results.py")):
        if (root / relative).is_file():
            paths.add(root / relative)
    hashes = {path.relative_to(root).as_posix(): digest(path.read_bytes()) for path in sorted(paths)}
    status = _git(root, "status", "--porcelain", "--untracked-files=normal")
    return {"source_commit": source, "git_head": head, "ci": ci_sha is not None,
            "dirty_worktree": status != "" if status is not None else None,
            "source_files": hashes,
            "source_tree_sha256": digest(json.dumps(hashes, sort_keys=True, separators=(",", ":")).encode())}


def verify_report_source(reported: object, source: dict) -> dict:
    if reported == source["source_commit"]:
        return {"reported_source_commit": reported, "source_binding": "matching-runtime-commit"}
    require(reported == "local" and not source["ci"] and source["git_head"] == source["source_commit"],
            "Runtime evidence is not attributed to the requested source commit")
    return {"reported_source_commit": "local", "source_binding": "local-worktree-observed-after-run"}


def fixture(root: Path) -> tuple[dict, dict[str, dict]]:
    lock, raw = read_json(root / LOCK)
    try:
        mods = validate_lock(lock)
    except (ValueError, TypeError, KeyError, AttributeError) as error:
        raise FoodEvidenceError("Invalid isolated food fixture lock: " + str(error)) from error
    expected = {mod["modId"]: {key: mod[key] for key in ("modId", "modVersion", "filename", "sha256", "size")}
                for mod in mods}
    return {"lock_file": LOCK.as_posix(), "lock_sha256": digest(raw),
            "minecraft": lock["minecraft"], "neoforge": lock["neoforge"], "java": lock["java"],
            "expected_mods": [expected[key] for key in sorted(expected)]}, expected


def verify_loaded_mods(mods: object, expected: dict[str, dict], without_food: bool) -> list[dict]:
    require(type(mods) is dict and set(mods) == set(expected),
            "Runtime evidence must identify each of the nine fixture mods exactly once")
    loaded = []
    for identity, pin in sorted(expected.items()):
        row = mods[identity]
        require(type(row) is dict and row.get("expected_version") == pin["modVersion"],
                "Runtime compatibility pin does not match the lock: " + identity)
        if without_food:
            require(row.get("status") == "ABSENT" and row.get("version") in (None, "")
                    and not row.get("filename") and not row.get("sha256"),
                    "Optional-absence evidence contains an installed food mod: " + identity)
        else:
            require(row.get("status") == "READY" and row.get("version") == pin["modVersion"]
                    and row.get("filename") == pin["filename"] and row.get("sha256") == pin["sha256"],
                    "Actual loaded food artifact does not match its exact fixture pin: " + identity)
            loaded.append({"modId": identity, "version": row["version"],
                           "filename": row["filename"], "sha256": row["sha256"]})
    return loaded


def verify_native(root: Path, xml: Path, source_sha: str | None = None, without_food: bool = False) -> dict:
    root = root.resolve()
    expected = food_methods(root)
    source = attribution(root, source_sha)
    pins, mod_pins = fixture(root)
    raw = bounded_read(xml, 16 * 1024 * 1024)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "DTD/entity XML is not accepted")
    try:
        document = ET.fromstring(raw)
    except ET.ParseError as error:
        raise FoodEvidenceError("Malformed native GameTest XML") from error
    require(document.tag in {"testsuite", "testsuites"}, "Expected native JUnit testsuite XML")
    cases = list(document.iter("testcase"))
    require(bool(cases), "Native report contains no individual testcases")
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
            require(len(matches) == 1, "Current food GameTest must pass exactly once: " + name)
            require(matches[0].get("classname", "").startswith("huntersgates:"),
                    "Food testcase must come from the native Hunters & Gates namespace: " + name)
        coverage[path] = {"expected": len(methods), "passed": len(methods), "methods": methods}
    runtime_path = xml.parent / "food-runtime.json"
    runtime, runtime_raw = read_json(runtime_path)
    require(type(runtime.get("schema")) is int and runtime["schema"] == 1,
            "Unsupported native runtime attestation schema")
    require(type(runtime.get("food_runtime")) is bool and runtime["food_runtime"] is not without_food,
            "Native foodRuntime attestation contradicts the selected verification mode")
    require("food_tests_only" not in runtime or type(runtime["food_tests_only"]) is bool,
            "Native food-only suite attribution must be boolean")
    source.update(verify_report_source(runtime.get("source_commit"), source))
    loaded = verify_loaded_mods(runtime.get("mods"), mod_pins, without_food)
    count = sum(len(methods) for methods in expected.values())
    require(runtime.get("food_tests_only") is not True or len(cases) == count,
            "The food-only profile loaded unexpected non-food or stale GameTest classes")
    return {"schema": 1, "status": "passed", "mode": "native", "source": source,
            "scope": "Current source-derived native Food*GameTests; rendered client and human visual acceptance are separate",
            "fixture": {**pins, "mode": "without-food" if without_food else "with-food", "loaded_mods": loaded},
            "expected": count, "passed": count, "total_native_cases": len(cases), "coverage": coverage,
            "food_tests_only": runtime.get("food_tests_only", False),
            "reports": {"xml": {"file": xml.name, "sha256": digest(raw)},
                        "runtime": {"file": runtime_path.name, "sha256": digest(runtime_raw)}}}


def verify_png(path: Path) -> dict:
    """Check PNG structure/CRCs, bounded inflation, scanlines and nonblank RGB pixels."""
    raw = bounded_read(path, 16 * 1024 * 1024)
    require(raw[:8] == b"\x89PNG\r\n\x1a\n", "Capture is not a PNG: " + path.name)
    offset, width, height, channels = 8, 0, 0, 0
    compressed = bytearray()
    seen_data = ended_data = ended = False
    while offset < len(raw):
        require(offset + 12 <= len(raw), "Truncated PNG chunk: " + path.name)
        size = struct.unpack_from(">I", raw, offset)[0]
        kind = raw[offset + 4:offset + 8]
        require(offset + size + 12 <= len(raw), "Truncated PNG payload: " + path.name)
        payload = raw[offset + 8:offset + 8 + size]
        crc = struct.unpack_from(">I", raw, offset + size + 8)[0]
        require(zlib.crc32(kind + payload) & 0xFFFFFFFF == crc, "PNG checksum mismatch: " + path.name)
        require(re.fullmatch(rb"[A-Za-z]{4}", kind) is not None, "Invalid PNG chunk type")
        if kind == b"IHDR":
            require(offset == 8 and size == 13 and width == 0, "Invalid PNG header")
            width, height, depth, colour, compression, filtering, interlace = struct.unpack(">IIBBBBB", payload)
            require(640 <= width <= 8192 and 360 <= height <= 8192 and width * height <= 16_777_216
                    and depth == 8 and colour in (2, 6) and compression == filtering == interlace == 0,
                    "Capture must be a bounded native RGB/RGBA framebuffer of at least 640x360")
            channels = 3 if colour == 2 else 4
        else:
            require(width > 0, "PNG header must be the first chunk")
            if kind == b"IDAT":
                require(not ended_data, "Noncontiguous PNG image data")
                seen_data = True
                compressed.extend(payload)
            elif kind == b"IEND":
                require(size == 0 and seen_data and offset + 12 == len(raw), "Invalid PNG end chunk")
                ended = True
            else:
                require(kind[0] & 32 or kind == b"PLTE", "Unsupported critical PNG chunk")
                if seen_data:
                    ended_data = True
        offset += size + 12
    require(ended and bool(compressed), "PNG image data or end marker is missing")
    stride = width * channels
    expected_size = height * (stride + 1)
    inflater = zlib.decompressobj()
    try:
        scanlines = inflater.decompress(compressed, expected_size + 1)
    except zlib.error as error:
        raise FoodEvidenceError("Invalid PNG compressed pixels") from error
    require(len(scanlines) == expected_size and inflater.eof and not inflater.unconsumed_tail and not inflater.unused_data,
            "PNG pixels do not match their declared dimensions")
    previous = bytearray(stride)
    reference = None
    varied = False
    for y in range(height):
        start = y * (stride + 1)
        method = scanlines[start]
        require(method <= 4, "Invalid PNG scanline filter")
        if varied:
            continue
        row = bytearray(scanlines[start + 1:start + stride + 1])
        if method:
            for x, value in enumerate(row):
                left = row[x - channels] if x >= channels else 0
                above = previous[x]
                upper_left = previous[x - channels] if x >= channels else 0
                if method == 1:
                    predictor = left
                elif method == 2:
                    predictor = above
                elif method == 3:
                    predictor = (left + above) // 2
                else:
                    base = left + above - upper_left
                    a, b, c = abs(base - left), abs(base - above), abs(base - upper_left)
                    predictor = left if a <= b and a <= c else above if b <= c else upper_left
                row[x] = (value + predictor) & 255
        if reference is None:
            reference = row[:3]
        varied = any(row[x:x + 3] != reference for x in range(0, stride, channels))
        previous = row
    require(varied, "A uniformly blank PNG does not prove a rendered client scene")
    return {"file": path.name, "width": width, "height": height, "sha256": digest(raw), "bytes": len(raw)}


def verify_client(root: Path, evidence: Path, source_sha: str | None = None, currency_backend: str = "builtin") -> dict:
    root, evidence = root.resolve(), evidence.resolve()
    source = attribution(root, source_sha)
    creation_sources = {}
    for relative in CURRENCY_CREATION_SOURCES:
        path = root / relative
        require(path.is_file() and not path.is_symlink() and relative.as_posix() in source["source_files"],
                "Missing or symlinked new-world currency creation source: " + relative.as_posix())
        creation_sources[relative.as_posix()] = source["source_files"][relative.as_posix()]
    source["new_world_currency_source_files"] = creation_sources
    pins, mod_pins = fixture(root)
    record, raw = read_json(evidence / "result.json")
    require(type(record.get("schema")) is int and record["schema"] == 1 and record.get("status") == "passed"
            and not record.get("error") and not record.get("current_step"),
            "Client evidence must be a completed, error-free schema-1 run")
    source.update(verify_report_source(record.get("source_commit"), source))
    try:
        recorded = datetime.fromisoformat(record.get("recorded_at", "").replace("Z", "+00:00"))
        require(recorded.tzinfo is not None, "Client timestamp must carry its time zone")
    except (ValueError, TypeError, AttributeError) as error:
        raise FoodEvidenceError("Client evidence lacks a valid recording timestamp") from error
    require(type(record.get("frame_count")) is int and 84 <= record["frame_count"] <= 1_000_000,
            "Client report lacks the required framebuffer progression")
    checks = record.get("checks")
    require(type(checks) is list and 0 < len(checks) <= 256
            and all(type(check) is str and 0 < len(check) <= 240 for check in checks), "Invalid client check list")
    counts = Counter(checks)
    require(all(count == 1 for count in counts.values()) and all(counts[check] == 1 for check in CLIENT_CHECKS),
            "Every required client creation, purchase and save/rejoin check must pass exactly once")
    indices = [checks.index(check) for check in CLIENT_CHECKS]
    require(indices == sorted(indices), "Client checks contradict the required purchase/save/rejoin sequence")
    captures = record.get("captures")
    require(type(captures) is dict and set(captures) == set(CAPTURES), "All seven exact client captures are required")
    verified = {}
    for name in CAPTURES:
        entry = captures[name]
        require(type(entry) is dict and entry.get("file") == name + ".png"
                and type(entry.get("width")) is int and type(entry.get("height")) is int
                and type(entry.get("sha256")) is str and SHA256.fullmatch(entry["sha256"]) is not None,
                "Invalid capture identity or metadata: " + name)
        png = verify_png(evidence / (name + ".png"))
        require(all(entry[key] == png[key] for key in ("file", "width", "height", "sha256")),
                "Actual capture bytes/dimensions differ from the recorded evidence: " + name)
        verified[name] = png
    observed = record.get("observations")
    require(type(observed) is dict and observed.get("creation_settings") == {"enabled": True, "hunger": "RELAXED"},
            "The actual new world must retain explicitly enabled food and Relaxed hunger")
    require(observed.get("food_runtime") is True, "Client must attest its actual loaded food fixture")
    loaded = verify_loaded_mods(observed.get("food_mods"), mod_pins, False)
    require(currency_backend in ("builtin", "lightmanscurrency"), "Unknown expected Credits backend")
    require(observed.get("currency_backend") == observed.get("currency_backend_after_rejoin") == currency_backend,
            "The actual selected Credits backend must match this run and survive save/rejoin")
    creation = observed.get("currency_creation")
    credits_label = "Money: Credits (bank)" if currency_backend == "lightmanscurrency" else "Money: Credits"
    require(type(creation) is dict
            and creation.get("screen") == "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen"
            and creation.get("choice_sequence") == ["CREDITS", "CLASSIC_GOLD", "CREDITS"]
            and creation.get("label_sequence") == [credits_label, "Money: Classic Gold", credits_label]
            and type(creation.get("native_selector_clicks")) is int and creation["native_selector_clicks"] == 2,
            "The actual native creation screen must select Classic Gold and then Credits through both visible button clicks")
    configuration = creation.get("configuration")
    allowed_configurations = ("preserve",) if currency_backend == "lightmanscurrency" else ("preserve", "builtin")
    require(configuration in allowed_configurations and creation.get("configuration_after_rejoin") == configuration
            and creation.get("unselected_backend") == ("legacy" if configuration == "preserve" else "builtin"),
            "Native bank selection must be proven under preserve configuration, never masked by a forced Credits backend")
    require(creation.get("authority_before_funding") == creation.get("authority_after_rejoin") == currency_backend
            and creation.get("authority_marker_present_before_funding") is True
            and all(type(creation.get(key)) is int and creation[key] == 0 for key in (
                "public_balance_before_funding", "ledger_revision_before_funding",
                "ledger_accounts_before_funding", "ledger_receipts_before_funding")),
            "Native creation must install an empty Credits authority before fixture funding, without importing legacy money or claims")
    folder = creation.get("world_folder")
    require(type(folder) is str and 0 < len(folder) <= 255 and folder not in (".", "..")
            and not any(character in folder for character in ("/", "\\", "\0"))
            and creation.get("world_absent_before_create") is True and creation.get("exact_world_path") is True
            and creation.get("same_world_after_rejoin") is True and creation.get("same_owner_after_rejoin") is True,
            "The selected authority must belong to a fresh exact world and its same saved owner; existing worlds cannot be replaced")
    owner = creation.get("owner_uuid")
    try:
        require(type(owner) is str and str(UUID(owner)) == owner and UUID(owner).int != 0
                and creation.get("server_owner_uuid") == owner,
                "Currency creation must match the actual integrated-server owner")
    except (ValueError, AttributeError) as error:
        raise FoodEvidenceError("Currency creation must identify the actual integrated-server owner") from error
    currency_version = observed.get("lightmanscurrency_version")
    require(type(currency_version) is str, "The client must report actual Lightman's Currency presence/version")
    currency_fixture = {"currency_backend": currency_backend, "lightmanscurrency_version": currency_version}
    if currency_backend == "lightmanscurrency":
        lock, lock_bytes = read_json(root / CURRENCY_LOCK)
        mods = lock.get("mods")
        require(type(mods) is list, "The currency runtime must have an inspected artifact lock")
        matches = [row for row in mods if type(row) is dict and row.get("modId") == "lightmanscurrency"]
        require(len(matches) == 1 and type(matches[0].get("modVersion")) is str
                and currency_version == matches[0]["modVersion"],
                "The native Lightman's Currency version must exactly match its inspected fixture")
        currency_fixture["currency_lock_sha256"] = digest(lock_bytes)
    for field, expected in (("physical_sites", BUSINESSES), ("meal_items", MEALS)):
        values = observed.get(field)
        require(type(values) is list and len(values) == len(expected) and all(type(value) is str for value in values)
                and set(values) == expected, "Missing, duplicate or unexpected client observation: " + field)
    require(type(observed.get("placed_blocks")) is int and 1000 <= observed["placed_blocks"] <= 1_000_000,
            "Client evidence does not describe the actual physical district")
    purchase = observed.get("purchase")
    require(type(purchase) is dict and type(purchase.get("item")) is str
            and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", purchase["item"]) is not None,
            "Native purchase must identify a registered item")
    require(purchase.get("currency") == "Credits" and observed.get("currency") == "Credits",
            "World food purchases must identify Credits separately from private System Gold")
    require(all(type(purchase.get(key)) is int for key in ("price", "world_credits_before", "world_credits_after", "native_item_count"))
            and 0 < purchase["price"] <= purchase["world_credits_before"] <= 1_000_000_000_000_000
            and purchase["world_credits_after"] == purchase["world_credits_before"] - purchase["price"]
            and 1 <= purchase["native_item_count"] <= 2304,
            "Native purchase must charge its quoted Credits price once and deliver a real inventory stack")
    private_gold = [purchase.get("system_gold_before"), purchase.get("system_gold_after"),
                    observed.get("system_gold_before"), observed.get("system_gold_after"), observed.get("system_gold_after_rejoin")]
    require(all(type(value) in (int, float) and math.isfinite(value) and value > 0 for value in private_gold)
            and all(value == private_gold[0] for value in private_gold),
            "A nonzero private System Gold witness must remain unchanged through purchase and actual save/rejoin")
    require(all(type(observed.get(key)) is int for key in ("world_credits_before", "world_credits_after", "world_credits_after_rejoin"))
            and observed["world_credits_before"] == purchase["world_credits_before"]
            and observed["world_credits_after"] == observed["world_credits_after_rejoin"] == purchase["world_credits_after"],
            "The actual Credits account must preserve its exact paid balance after rejoin")
    require(observed.get("actual_save_rejoin") is True
            and all(type(observed.get(key)) is int and 0 <= observed[key] <= 1_000_000_000_000
                    for key in ("food_money_at_save", "food_money_after_rejoin")),
            "Actual world save/rejoin observations are required")
    require(record.get("human_visual_acceptance") == "not claimed" and record.get("physical_keyboard_input") == "not claimed"
            and type(record.get("scope")) is str and bool(record["scope"])
            and type(record.get("fixture_grants")) is str and bool(record["fixture_grants"]),
            "Client automation must preserve its fixture and human-review limitations")
    return {"schema": 1, "status": "passed", "mode": "client", "source": source,
            "fixture": {**pins, "mode": "with-food", "loaded_mods": loaded, **currency_fixture},
            "scope": record["scope"], "fixture_grants": record["fixture_grants"],
            "human_visual_acceptance": "not claimed", "physical_keyboard_input": "not claimed",
            "recorded_at": record["recorded_at"], "result_sha256": digest(raw),
            "checks_expected": len(CLIENT_CHECKS), "checks_passed": len(CLIENT_CHECKS),
            "checks": checks, "captures_expected": 7, "captures_passed": 7,
            "captures": verified, "observations": observed}


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_subparsers(dest="mode", required=True)
    for name in ("native", "client"):
        mode = modes.add_parser(name)
        mode.add_argument("--root", type=Path, default=ROOT)
        mode.add_argument("--source-sha")
        mode.add_argument("--output", type=Path, required=True)
        if name == "native":
            mode.add_argument("--xml", type=Path, required=True)
            mode.add_argument("--without-food", action="store_true")
        else:
            mode.add_argument("--evidence", type=Path, required=True)
            mode.add_argument("--currency-backend", choices=("builtin", "lightmanscurrency"), default="builtin")
    args = parser.parse_args(argv)
    root = args.root.resolve()
    try:
        if args.mode == "native":
            result = verify_native(root, root / args.xml, args.source_sha, args.without_food)
        else:
            result = verify_client(root, root / args.evidence, args.source_sha, args.currency_backend)
    except (FoodEvidenceError, OSError, UnicodeError) as error:
        result = {"schema": 1, "status": "failed", "mode": args.mode, "error": str(error)}
    result["verified_at"] = datetime.now(timezone.utc).isoformat()
    output = root / args.output
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(result, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    if result["status"] != "passed":
        print("Food evidence failed: " + result["error"], file=sys.stderr)
        return 1
    print("Food " + args.mode + " evidence passed: " + str(output))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
