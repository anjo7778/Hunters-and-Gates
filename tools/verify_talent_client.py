#!/usr/bin/env python3
"""Read original paid-lesson NBT and actual owner-card pages from an isolated client run.

This reader never creates a lesson, payload or screenshot. Its synthetic rejection
tests are verifier controls, not native or rendered acceptance. Pixel checks confirm
text was drawn in the reported original renderer regions; they are not OCR or human
visual acceptance.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import uuid

from PIL import Image

from verify_calendar_client import native_provider_pins, native_provider_roster
from verify_offline_calendar_restart import NbtReader, PROFILE, bounded, digest, identifier, require, sha

ROOT = Path(__file__).resolve().parents[1]
DISCIPLINES = ("PHYSICAL", "WEAPON_TECHNIQUE", "ARCANE", "HEALING")
RATE_FIELDS = ("physical_permille", "weapon_technique_permille", "arcane_permille", "healing_permille")
LABELS = ("Physical", "Weapon / technique", "Arcane", "Healing")
MASK = (1 << 64) - 1
SALTS = (0x7d26b41f9a086c13, 0x51abf62d0e38c749, 0x2e618f5ac93740bd, 0x6c3a290d8157e4fb)


def integer(value, minimum: int = 0, maximum: int = (1 << 63) - 1) -> int:
    require(type(value) is int and minimum <= value <= maximum, "Expected bounded original integer")
    return value


def native_id(value) -> str:
    if type(value) is str:
        identifier(value)
        return value
    require(type(value) in (tuple, list) and len(value) == 4, "Original UUID needs its native four-int encoding")
    result = 0
    for word in value:
        integer(word, -(1 << 31), (1 << 31) - 1)
        result = (result << 32) | (word & 0xffffffff)
    return str(uuid.UUID(int=result))


def initial_rates(hunter: str) -> dict[str, int]:
    """Independent exact unsigned interpretation of the authored identity-only rule."""
    value = uuid.UUID(native_id(hunter)).int
    def mix(word):
        word = ((word ^ (word >> 30)) * 0xbf58476d1ce4e5b9) & MASK
        word = ((word ^ (word >> 27)) * 0x94d049bb133111eb) & MASK
        return (word ^ (word >> 31)) & MASK
    low = mix(value & MASK)
    rotated = ((low << 23) | (low >> 41)) & MASK
    return {name: 850 + 10 * (mix(mix(value >> 64) ^ rotated ^ salt) % 31)
            for name, salt in zip(DISCIPLINES, SALTS)}


def evolution(profile: dict, hunter: str) -> dict:
    require(type(profile) is dict and native_id(profile.get("hunterId")) == hunter, "Native profile identity changed")
    growth = profile.get("huntersgates_growth", {})
    require(growth.get("schema") == 2 and growth.get("hunter_id") == hunter, "Missing original adopted inline growth")
    value = growth.get("evolution")
    require(type(value) is dict and value.get("schema") in (1, 3), "Unexpected original continuation schema")
    integer(value.get("efficiency_permille"), 1, 10_000)
    for name in ("level", "xp"):
        text = value.get(name)
        require(type(text) is str and re.fullmatch(r"0|[1-9][0-9]{0,64}", text), "Noncanonical native progression")
    integer(value.get("fractional_xp"), 0, 999)
    return value


def verify_paid_pair(before: dict, after: dict, teacher_before: dict, teacher_after: dict,
                     pupil: str, teacher: str, lesson: dict) -> dict:
    require(pupil != teacher, "Original pupil and instructor must be distinct")
    old, new = evolution(before, pupil), evolution(after, pupil)
    evolution(teacher_before, teacher); evolution(teacher_after, teacher)
    require("talents" not in old and old["schema"] == 1 and new["schema"] == 3,
            "The reader cannot accept prelearned or silently relabelled talent state")
    require(before["level"] == 35 and teacher_before["level"] == 40 and before["xp"] == 0
            and before["trainingSessions"] == 0 and before["marketGold"] == 500 and teacher_before["marketGold"] == 100
            and before["combatFatigue"] == teacher_before["combatFatigue"] == 0
            and before["discipline"] == teacher_before["discipline"] == 0,
            "Native lesson prerequisite differs from the disclosed controlled actors")
    base = integer(old["efficiency_permille"], 1, 10_000)
    require(base == new["efficiency_permille"] == 850 + 4 * before["potential"], "Frozen original base changed")
    talents = new.get("talents", {})
    require(talents.get("schema") == 1 and talents.get("rule") == "native-discipline-learning-v1"
            and talents.get("hunter") == pupil and set(talents) == {"schema", "rule", "hunter", "disciplines", "last_lesson"},
            "Unknown, missing or foreign original discipline owner")
    entries = talents["disciplines"]; require(set(entries) == set(DISCIPLINES), "Four named original disciplines required")
    initial = initial_rates(pupil); rates = {}
    for name, field in zip(DISCIPLINES, RATE_FIELDS):
        entry = entries[name]
        require(set(entry) == {"initial_permille", "earned_permille"} and entry["initial_permille"] == initial[name]
                and entry["earned_permille"] == (1 if name == "PHYSICAL" else 0),
                "A single original physical lesson cannot reroll identity or improve another discipline")
        rates[field] = min(10_000, max(1, base * (entry["initial_permille"] + entry["earned_permille"]) // 1000))
    receipt = talents["last_lesson"]
    require(set(receipt) == {"rule", "event", "hunter", "teacher", "discipline", "cycle", "training_sessions", "tuition", "raw_xp"}
            and receipt["rule"] == "native-paid-discipline-lesson-v1" and receipt["hunter"] == pupil
            and receipt["teacher"] == teacher and receipt["discipline"] == "PHYSICAL", "Wrong original paid lesson provenance")
    cycle = integer(receipt["cycle"]); raw = integer(receipt["raw_xp"], 1, 1_000_000)
    tuition = integer(receipt["tuition"], 6, 105)
    event_text = f"huntersgates:native-paid-discipline-lesson-v1:{pupil}:{teacher}:PHYSICAL:{cycle}:{receipt['training_sessions']}"
    event = str(uuid.UUID(bytes=hashlib.md5(event_text.encode()).digest(), version=3))
    require(receipt["event"] == event == lesson.get("receipt") and lesson.get("cycle") == cycle
            and lesson.get("raw_xp") == raw and lesson.get("tuition") == tuition == 45
            and lesson.get("same_cycle_replay_denied") is True and lesson.get("mentor_released_after_completion") is True,
            "Original paid source and observed replay evidence disagree")
    require(after["marketGold"] == before["marketGold"] - tuition
            and teacher_after["marketGold"] == teacher_before["marketGold"] + tuition
            and after["combatFatigue"] == before["combatFatigue"] + 8
            and teacher_after["combatFatigue"] == teacher_before["combatFatigue"] + 2
            and after["trainingSessions"] == before["trainingSessions"] + 1 == receipt["training_sessions"]
            and after["huntersgates_growth"]["training_sessions"] == after["trainingSessions"],
            "Original finite tuition, fatigue or one-training settlement is missing")
    prior_rate = min(10_000, max(1, base * initial["PHYSICAL"] // 1000))
    require(lesson.get("prior_physical_permille") == prior_rate, "Lesson used a later earned rate retroactively")
    awarded, fraction = divmod(raw * prior_rate + old["fractional_xp"], 1000)
    level, xp = int(old["level"]), int(old["xp"]) + awarded
    for _ in range(20):
        cost = 2 * level * level + 35 * level + 100
        if xp < cost:
            break
        xp -= cost; level += 1
    else:
        raise ValueError("Unexpected lesson level range")
    require(new["level"] == str(level) and new["xp"] == str(xp) and new["fractional_xp"] == fraction
            and after["level"] == level and after["xp"] == xp,
            "Original single XP award was duplicated, lost or recomputed using improved talent")
    require(evolution(teacher_before, teacher) == evolution(teacher_after, teacher)
            and before["rank"] == after["rank"], "Owner inspection cannot award instructor XP or rewrite public rank")
    return {"base_permille": base, **rates, "native_rank": after["rank"], "talents": talents}


def artifact(root: Path, detail: dict, expected: str, limit: int) -> Path:
    require(type(detail) is dict and set(detail) == {"filename", "bytes", "sha256"}
            and detail["filename"] == expected, "Unsafe or unexpected original artifact locator")
    path = (root / expected).resolve()
    require(path.is_relative_to(root.resolve()) and not (root / expected).is_symlink(), "Native artifact escaped evidence")
    raw = bounded(path, limit)
    require(len(raw) == integer(detail["bytes"], 1, limit) and digest(path) == sha(detail["sha256"]), "Original artifact bytes changed")
    return path


def snapshot(root: Path, value: dict, label: str, pupil: str, teacher: str, active: bool) -> tuple[dict, dict, dict]:
    names = {"hunter_society.dat", "huntersgates_evolution_policy.dat", "pupil.nbt", "teacher.nbt"}
    require(type(value) is dict and value.get("original_factory_reopen") is True and set(value.get("files", {})) == names,
            "Missing actual original native storage/reopen evidence")
    decoded = {}
    for name in names:
        path = artifact(root, value["files"][name], label + "/" + name, 16 * 1024 * 1024)
        decoded[name] = NbtReader(path.read_bytes(), level=True).root()
    native = decoded["hunter_society.dat"]["data"]; policy = decoded["huntersgates_evolution_policy.dat"]["data"]
    require(native.get("simulationCycle") == integer(value.get("native_cycle"))
            and policy.get("schema") == 4 and policy.get("npc_growth") == 1 and policy.get("npc_talents") == int(active),
            "Original native cycle or independent policy disagrees with the observed state")
    integer(value.get("game_time"))
    pending = [native]; found = {pupil: [], teacher: []}; visited = 0
    while pending:
        item = pending.pop(); visited += 1
        require(visited <= 1_000_000, "Excessive original owner nesting")
        if type(item) is dict:
            growth = item.get("huntersgates_growth")
            if type(growth) is dict and growth.get("hunter_id") in found:
                found[growth["hunter_id"]].append(item)
            pending.extend(item.values())
        elif type(item) is list:
            pending.extend(item)
    for who, name in ((pupil, "pupil.nbt"), (teacher, "teacher.nbt")):
        require(len(found[who]) == 1 and found[who][0] == decoded[name],
                "The full original native save does not contain this exact unique profile snapshot")
    return decoded["pupil.nbt"], decoded["teacher.nbt"], policy


def rate(value: int) -> str:
    integer(value, 1, 10_000)
    return f"{value // 1000}.{value % 1000:03d}"


def visible_pages(pages: list[dict], state: str, pupil: str, rates: dict) -> str:
    require(state in ("active", "paused") and type(pages) is list and 1 <= len(pages) <= 8, "Missing bounded actual detail pages")
    capacity = integer(pages[0].get("visible_capacity"), 1, 64)
    total = integer(pages[0].get("total_wrapped_lines"), 1, 64)
    require(len(pages) == math.ceil(total / capacity), "Uncaptured original detail pages")
    text = []; last_frame = -1
    for index, page in enumerate(pages):
        require(page.get("state") == state and page.get("native_id") == pupil
                and page.get("screen") == "com.huntersandgates.client.settings.SocietyDetailScreen"
                and page.get("page") == index and page.get("visible_start") == index * capacity
                and page.get("visible_capacity") == capacity and page.get("total_wrapped_lines") == total,
                "Visible text came from another identity, screen, hidden list or page range")
        frame = integer(page.get("frame"), 1); require(frame >= last_frame + 4, "Page captured before four rendered frames")
        last_frame = frame
        lines = page.get("visible_text_lines")
        require(type(lines) is list and len(lines) == min(capacity, total - index * capacity)
                and all(type(line) is str and 0 < len(line) <= 512 for line in lines), "Invalid actual renderer text slice")
        text.extend(lines)
    rendered = " ".join(" ".join(text).split())
    for label, key in zip(LABELS, RATE_FIELDS):
        require(f"{label}: ×{rate(rates[key])}" in rendered, "One original discipline rate was not visibly rendered")
    require(f"Frozen base learning rate: ×{rate(rates['base_permille'])}" in rendered
            and "Discipline rates include the frozen base; source eligibility still applies." in rendered,
            "Frozen base or source restriction is missing from actual visible pages")
    active = "Discipline learning: active for eligible lessons and medical work."
    paused = "Discipline learning paused · stored rates, currently not applied."
    require((active if state == "active" else paused) in rendered and (paused if state == "active" else active) not in rendered,
            "Stored paused rates were misrepresented as active benefit")
    return rendered


def image_pixels(root: Path, page: dict, name: str) -> None:
    require(page.get("filename") == name + ".png", "Unexpected actual screenshot filename")
    path = root / page["filename"]
    require(not path.is_symlink() and len(bounded(path, 8 * 1024 * 1024)) > 64 and digest(path) == sha(page.get("sha256")),
            "Actual PNG bytes changed")
    with Image.open(path) as source:
        require(source.format == "PNG" and source.size == (page.get("width"), page.get("height"))
                and 640 <= source.width <= 3840 and 360 <= source.height <= 2160, "Invalid bounded original framebuffer")
        image = source.convert("RGB")
    gui_w, gui_h = integer(page.get("gui_width"), 200, image.width), integer(page.get("gui_height"), 160, image.height)
    sx, sy = image.width / gui_w, image.height / gui_h
    require(abs(sx - sy) <= 0.02, "Original framebuffer and GUI scale disagree")
    color = integer(page.get("text_color_rgb"), 0, 0xffffff)
    require(color == 0xe7f1fa, "The source-pinned original owner text color changed")
    rgb = (color >> 16, (color >> 8) & 255, color & 255)
    rows = page.get("text_rows")
    require(type(rows) is list and len(rows) == len(page["visible_text_lines"]), "Missing original visible text coordinates")
    first = None
    for index, (line, row) in enumerate(zip(page["visible_text_lines"], rows)):
        require(type(row) is dict and set(row) == {"text", "x", "y", "width", "height"} and row["text"] == line,
                "Reported pixels were detached from actual visible text")
        x, y = integer(row["x"], 0, gui_w), integer(row["y"], 0, gui_h)
        w, h = integer(row["width"], 1, gui_w), integer(row["height"], 1, 32)
        if first is None:
            first = (x, y, w, h)
        require((x, y, w, h) == (first[0], first[1] + index * first[3], first[2], first[3]),
                "Visible renderer rows must have distinct consecutive native line positions")
        require(x + w <= gui_w and y + h <= gui_h, "A reported text row lies outside the actual framebuffer")
        region = image.crop((math.floor(x * sx), math.floor(y * sy), math.ceil((x + w) * sx), math.ceil((y + h) * sy)))
        pixels = tuple(region.get_flattened_data())
        matches = sum(all(abs(a - b) <= 3 for a, b in zip(pixel, rgb)) for pixel in pixels)
        require(matches >= 3 and len(set(pixels)) > 1, "Reported visible line has no original text pixels")


def source_manifest(root: Path, source: str | None, result: dict) -> None:
    if source is not None:
        require(re.fullmatch(r"[0-9a-f]{40}", source) and result.get("source_commit") == source
                and subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip() == source,
                "Rendered evidence is for another committed source")
        paths = ("addon", "tools", "tests", ".github/workflows", "pack.lock.json", "manifest.json", "overrides", "powers", "asset-library")
        clean = subprocess.run(["git", "diff", "--quiet", "HEAD", "--", *paths], cwd=ROOT)
        untracked = subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", *paths], cwd=ROOT, text=True)
        require(clean.returncode == 0 and not untracked.strip(), "Rendered qualification inputs are not the committed source")
    manifest = json.loads(bounded(root / "source-manifest.json", 4 * 1024 * 1024))
    require(manifest.get("schema") == 1 and manifest.get("runtime_profile") == PROFILE, "Wrong original native provider profile")
    identifier(manifest.get("fresh_run"))
    for group in ("source_files", "compiled_files"):
        values = manifest.get(group)
        require(type(values) is dict and len(values) > 100, "Incomplete source/class manifest")
        for relative, expected in values.items():
            path = (ROOT / relative).resolve()
            require(path.is_relative_to(ROOT) and digest(path) == sha(expected), "Changed rendered source/class input: " + relative)
    required = {"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedTalentClient.java",
                "addon/src/clientTest/java/com/huntersandgates/test/client/NativeTalentClientProbe.java",
                "addon/src/main/java/com/huntersandgates/client/settings/EvolutionInspectionLines.java",
                "tools/verify_talent_client.py", "tests/test_talent_client_evidence.py"}
    require(required <= set(manifest["source_files"]), "Talent source or independent reader omitted from manifest")
    required_classes = {"addon/build/classes/java/clientTest/com/huntersandgates/test/client/RenderedTalentClient.class",
                        "addon/build/classes/java/clientTest/com/huntersandgates/test/client/NativeTalentClientProbe.class",
                        "addon/build/classes/java/main/com/huntersandgates/client/settings/EvolutionInspectionLines.class"}
    require(required_classes <= set(manifest["compiled_files"]), "Actual talent renderer/probe classes omitted from manifest")
    pins = native_provider_pins(ROOT); native_provider_roster(manifest.get("native_mods"), pins)
    for mod in manifest["native_mods"]:
        require(digest(ROOT / "addon/.runtime-libs" / mod["name"]) == pins[mod["name"]], "Original runtime provider bytes changed")


def verify(root: Path, source: str | None) -> dict:
    result = json.loads(bounded(root / "result.json", 4 * 1024 * 1024))
    require(result.get("schema") == 1 and result.get("status") == "passed" and result.get("human_visual_acceptance") == "not_claimed",
            "Actual connected rendered run did not finish")
    source_manifest(root, source, result)
    native = result.get("native_evidence", {}); pupil, teacher = native_id(native.get("pupil")), native_id(native.get("teacher"))
    require(native_id(native.get("owner")) == native_id(result.get("player"))
            and native.get("adoption") == "original_bounded_post_tick_reconciliation"
            and integer(native.get("adopted_game_time")) > integer(native.get("created_game_time")),
            "Original connected identity or prospective native adoption was not observed")
    before, teacher_before, active_policy = snapshot(root, native["before"], "native-before", pupil, teacher, True)
    after, teacher_after, after_policy = snapshot(root, native["after"], "native-after", pupil, teacher, True)
    paused, _, paused_policy = snapshot(root, native["paused_native"], "native-paused", pupil, teacher, False)
    rates = verify_paid_pair(before, after, teacher_before, teacher_after, pupil, teacher, native["lesson"])
    require(native["before"]["game_time"] == native["after"]["game_time"]
            and native["before"]["native_cycle"] == native["after"]["native_cycle"] == native["lesson"]["cycle"]
            and native["paused_native"]["game_time"] >= native["after"]["game_time"]
            and active_policy == after_policy and paused_policy["revision"] == active_policy["revision"] + 1
            and evolution(paused, pupil)["talents"] == rates["talents"]
            and evolution(paused, pupil)["efficiency_permille"] == rates["base_permille"],
            "The native source transaction or stored paused rates changed")
    cards, shots = result.get("cards", {}), result.get("screenshots", {})
    require(set(cards) == {"active", "paused"} and type(shots) is dict and 2 <= len(shots) <= 16, "Missing actual owner card states")
    used = set(); summaries = {}
    for state in ("active", "paused"):
        expected, card = native[state], cards[state]
        for key in ("base_permille", *RATE_FIELDS):
            require(expected.get(key) == rates[key], "Server view disagrees with independently decoded original rates")
        require(expected.get("owner_readonly") is True and expected.get("growth_active") is True
                and expected.get("active") is (state == "active") and card.get("active") is (state == "active")
                and card.get("native_id") == pupil and card.get("source") == "ordinary_authenticated_directory_reply"
                and card.get("query") == native["pupil_name"] and card.get("registered") is True
                and card.get("registered_rank") == rates["native_rank"] and card.get("base_rate") == rate(rates["base_permille"])
                and card.get("growth_active") is True and integer(card.get("row_line_count"), 0, 5) <= 5
                and all(card.get(key) == rates[key] for key in RATE_FIELDS), "Actual received typed owner card is not the original authorized projection")
        pages = [page for _, page in sorted(shots.items()) if page.get("state") == state]
        summaries[state] = visible_pages(pages, state, pupil, rates)
        for page in pages:
            name = state + "_page_" + str(page["page"]); require(shots.get(name) is page, "Incorrect or duplicate screenshot key")
            image_pixels(root, page, name); used.add(name)
    require(used == set(shots) and integer(cards["paused"].get("request_id"), 1) > integer(cards["active"].get("request_id"), 1),
            "The paused card reused an old reply or an unrelated screenshot")
    require("final native save and shutdown complete" in result.get("checks", []), "Original integrated shutdown did not complete")
    return {"schema": 1, "status": "verified", "source_commit": result["source_commit"], "pupil": pupil,
            "lesson": native["lesson"]["receipt"], "rates": {key: rates[key] for key in ("base_permille", *RATE_FIELDS)},
            "pages": len(shots), "visible_text": summaries, "human_visual_acceptance": "not_claimed"}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", type=Path, default=ROOT / "addon/build/talent-client-world/talent-client-evidence")
    parser.add_argument("--source")
    args = parser.parse_args(); summary = verify(args.directory, args.source)
    (args.directory / "verified.json").write_text(json.dumps(summary, indent=2) + "\n")
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
