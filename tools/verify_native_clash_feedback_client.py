#!/usr/bin/env python3
"""Independently verify actual-clash receipts, render deltas and paired PNG pixels.

This validates a rendered-run artifact; it never launches Minecraft or supplies
an impact packet. Unit fixtures for this reader are deliberately synthetic and
are not gameplay qualification.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import uuid

from PIL import Image

CASES = {
    "default_off": (0, 0, "none"),
    "shake_only": (100, 0, "none"),
    "impact_only": (0, 100, "none"),
    "combined": (100, 100, "none"),
    "menu_cancel": (100, 100, "menu"),
    "pause_cancel": (100, 100, "pause"),
    "native_death": (100, 100, "death"),
}
HEX64 = re.compile(r"[0-9a-f]{64}\Z")
HEX40 = re.compile(r"[0-9a-f]{40}\Z")


class InvalidEvidence(ValueError):
    pass


def require(condition: bool, message: str) -> None:
    if not condition:
        raise InvalidEvidence(message)


def number(value, label: str) -> float:
    require(type(value) in (int, float) and math.isfinite(value), f"{label}: finite number required")
    return value


def integer(value, label: str, minimum: int = 0) -> int:
    require(type(value) is int and value >= minimum, f"{label}: bounded integer required")
    return value


def native_uuid(value, label: str) -> uuid.UUID:
    require(isinstance(value, str), f"{label}: UUID string required")
    try:
        parsed = uuid.UUID(value)
    except (ValueError, AttributeError) as error:
        raise InvalidEvidence(f"{label}: invalid UUID") from error
    require(str(parsed) == value, f"{label}: canonical original UUID required")
    return parsed


def java_order(value: uuid.UUID):
    # java.util.UUID.compareTo compares both signed long words.
    def signed(word):
        return word if word < 1 << 63 else word - (1 << 64)
    return signed(value.int >> 64), signed(value.int & ((1 << 64) - 1))


def event_for(first: str, second: str) -> str:
    values = [native_uuid(first, "first projectile"), native_uuid(second, "second projectile")]
    require(values[0] != values[1], "Two distinct original projectile identities required")
    values.sort(key=java_order)
    digest = hashlib.md5(("huntersgates:clash-feedback-v1:" + ":".join(map(str, values))).encode()).digest()
    return str(uuid.UUID(bytes=digest, version=3))


def image_file(root: Path, detail, label: str):
    require(isinstance(detail, dict) and set(detail) == {"filename", "sha256"}, f"{label}: exact image locator required")
    filename, digest = detail["filename"], detail["sha256"]
    require(isinstance(filename, str) and re.fullmatch(r"[a-z0-9_]+\.png", filename), f"{label}: unsafe filename")
    require(isinstance(digest, str) and HEX64.fullmatch(digest), f"{label}: exact SHA-256 required")
    path = root / filename
    require(path.is_file() and not path.is_symlink() and path.stat().st_size <= 8_000_000, f"{label}: bounded ordinary PNG required")
    require(hashlib.sha256(path.read_bytes()).hexdigest() == digest, f"{label}: image bytes do not match SHA-256")
    with Image.open(path) as image:
        require(image.format == "PNG" and 640 <= image.width <= 3840 and 360 <= image.height <= 2160,
                f"{label}: actual bounded framebuffer dimensions required")
        return image.convert("RGB")


def verify_round(name: str, item: dict, root: Path) -> dict:
    require(name in CASES and isinstance(item, dict), "Unknown rendered case")
    shake, impact, interruption = CASES[name]
    settings = item.get("settings")
    require(settings == {"shake": shake, "impact": impact} and all(type(value) is int for value in settings.values()),
            f"{name}: independent settings differ")
    require(item.get("interruption") == interruption and item.get("normal_expiry_observed") is True, f"{name}: lifecycle/expiry evidence absent")
    source, outcome, packet = item.get("source"), item.get("native_outcome"), item.get("packet")
    require(all(isinstance(x, dict) for x in (source, outcome, packet)), f"{name}: actual source/packet/outcome absent")
    player = str(native_uuid(source.get("player_uuid"), f"{name}: player"))
    hunter = str(native_uuid(source.get("hunter_uuid"), f"{name}: native body"))
    profile = str(native_uuid(source.get("profile_uuid"), f"{name}: original profile"))
    require(player != hunter and profile != hunter, f"{name}: original body/profile/player identities collapsed")
    require(source.get("canonical_current_presence") is True and source.get("native_aggression_damage_observed") is True
            and source.get("native_ai_enabled") is True, f"{name}: original native actor/hostility absent")
    receipts = []
    for key, actor, ability, kind in (("player_receipt", player, "fire_1", "PLAYER_MANA"), ("hunter_receipt", hunter, "ice_1", "MANAGED_FATIGUE")):
        receipt = source.get(key)
        require(isinstance(receipt, dict), f"{name}: {key} absent")
        native_uuid(receipt.get("event"), key + " event"); native_uuid(receipt.get("session"), key + " session")
        require(receipt.get("actor") == actor and receipt.get("ability") == ability and receipt.get("payment_kind") == kind
                and receipt.get("borrowed") is False, f"{name}: native receipt attribution changed")
        require(type(receipt.get("paid_amount")) is int and receipt["paid_amount"] > 0, f"{name}: genuine positive payment absent")
        require(type(receipt.get("game_tick")) is int and receipt["game_tick"] >= 0
                and receipt["game_tick"] == source.get("game_tick"), f"{name}: casts did not commit in their observed native tick")
        require(isinstance(receipt.get("catalogue_fingerprint"), str) and HEX64.fullmatch(receipt["catalogue_fingerprint"]), f"{name}: catalog identity absent")
        receipts.append(receipt)
    require(receipts[0]["event"] != receipts[1]["event"] and receipts[0]["session"] != receipts[1]["session"], f"{name}: two sources reused one cast proof")
    require(receipts[0]["catalogue_fingerprint"] == receipts[1]["catalogue_fingerprint"], f"{name}: source catalogs differ")
    require(math.isclose(number(source.get("mana_before"), "mana before") - number(source.get("mana_after"), "mana after"),
                         receipts[0]["paid_amount"], rel_tol=0, abs_tol=1e-6), f"{name}: player payment is not the actual debit")
    require(number(source.get("fatigue_after"), "fatigue after") - number(source.get("fatigue_before"), "fatigue before") == receipts[1]["paid_amount"],
            f"{name}: managed payment is not the actual fatigue debit")
    require(number(source.get("skills_after"), "skills after") == number(source.get("skills_before"), "skills before") + 1,
            f"{name}: original native skill counter did not commit exactly once")
    a, b = number(source.get("first_impact_before"), "first impact"), number(source.get("second_impact_before"), "second impact")
    require(a > 0 and b > 0 and integer(outcome.get("first_clashes"), "first clash count") == 1
            and integer(outcome.get("second_clashes"), "second clash count") == 1, f"{name}: actual original pair did not clash once")
    require(math.isclose(number(outcome.get("first_impact_after"), "first residual"), a - min(a, b), abs_tol=1e-5)
            and math.isclose(number(outcome.get("second_impact_after"), "second residual"), b - min(a, b), abs_tol=1e-5), f"{name}: impact conservation changed")
    require(type(outcome.get("clash_game_tick")) is int and source["game_tick"] <= outcome["clash_game_tick"] <= source["game_tick"] + 40,
            f"{name}: native clash did not occur in the original flight")
    projectiles = item.get("projectile_uuids")
    require(isinstance(projectiles, list) and len(projectiles) == 2 and packet.get("event") == event_for(*projectiles), f"{name}: packet does not belong to the exact original pair")
    require(integer(packet.get("count"), "packet count") == 1 and packet.get("dimension") == outcome.get("dimension") == "minecraft:overworld", f"{name}: packet replay/dimension mismatch")
    position, eye = packet.get("position"), packet.get("camera_eye")
    require(isinstance(position, list) and isinstance(eye, list) and len(position) == len(eye) == 3, f"{name}: actual received position absent")
    distance = math.sqrt(sum((number(a, "coordinate") - number(b, "eye")) ** 2 for a, b in zip(position, eye)))
    require(distance < 32 and type(packet.get("strength")) is int and 1 <= packet["strength"] <= 100, f"{name}: local bounded packet invalid")
    cameras = item.get("camera_samples")
    require(isinstance(cameras, list) and 4 <= len(cameras) <= 64, f"{name}: actual bounded camera events absent")
    moving = False; expired = False; interrupted = False; last_camera_frame = -1; last_camera_time = -1
    for camera in cameras:
        require(isinstance(camera, dict), f"{name}: original camera event required")
        delta = camera.get("delta"); elapsed = integer(camera.get("elapsed_nanos"), "camera elapsed")
        camera_frame = integer(camera.get("frame"), "camera frame")
        require(camera_frame >= last_camera_frame and elapsed >= last_camera_time, f"{name}: native camera event order changed")
        last_camera_frame, last_camera_time = camera_frame, elapsed
        require(isinstance(delta, list) and len(delta) == 3 and elapsed >= 0, f"{name}: camera event malformed")
        require(type(camera.get("alive")) is bool and type(camera.get("paused")) is bool
                and isinstance(camera.get("screen"), str) and 0 < len(camera["screen"]) < 256,
                f"{name}: actual camera lifecycle context absent")
        for value, bound in zip(delta, (1.5001, .8001, 1.2001)):
            require(abs(number(value, "camera offset")) <= bound, f"{name}: camera amplitude exceeds limit")
        require(camera.get("player_look_unchanged") is True and camera.get("player_position_unchanged") is True, f"{name}: actual player state changed during presentation")
        nonzero = sum(map(abs, delta)) > 1e-5; moving |= nonzero
        require(shake > 0 or not nonzero, f"{name}: camera disabled but actual event moved")
        if elapsed >= 550_000_000:
            require(not nonzero, f"{name}: camera envelope did not expire"); expired = True
        blocked = camera.get("screen") != "none" or camera.get("paused") is True or camera.get("alive") is False
        if blocked:
            require(not nonzero, f"{name}: unavailable context retained camera movement"); interrupted = True
        if interruption == "none":
            require(not blocked, f"{name}: ordinary source case unexpectedly lost its native camera context")
    require(expired and (shake == 0 or moving), f"{name}: enabled/expired native camera proof incomplete")
    if interruption != "none":
        require(interrupted and item.get("interruption_zero_observed") is True, f"{name}: actual lifecycle cancellation absent")
        if interruption == "pause":
            require(any(c.get("paused") is True for c in cameras), f"{name}: no actual paused camera event")
        if interruption == "menu":
            require(any(c.get("screen") == "net.minecraft.client.gui.screens.ChatScreen" for c in cameras),
                    f"{name}: no actual native chat screen event")
        if interruption == "death":
            require(any(c.get("alive") is False for c in cameras) and item.get("real_native_player_death") is True
                    and item.get("real_residual_damage_observed") is True and b > a and source.get("player_health_before") == 1,
                    f"{name}: death was not proved by the real hostile residual")
            require(item.get("residual_projectile_uuid") == projectiles[1]
                    and type(item.get("residual_damage_game_tick")) is int
                    and outcome["clash_game_tick"] <= item["residual_damage_game_tick"] <= source["game_tick"] + 40,
                    f"{name}: actual death lacks its original residual-flight attribution")
    pairs = item.get("framebuffer_pairs")
    require(isinstance(pairs, list) and len(pairs) == 4, f"{name}: four bounded actual framebuffer pairs required")
    expected_alpha = math.floor(32 * (1 - distance / 32) * packet["strength"] / 100 * impact / 100 + .5)
    positives = 0; filenames = set(); last_frame = -1
    for pair in pairs:
        require(isinstance(pair, dict), f"{name}: actual framebuffer pair required")
        require(type(pair.get("frame")) is int and pair["frame"] > last_frame, f"{name}: framebuffer frame order changed")
        last_frame = pair["frame"]
        before = image_file(root, pair.get("before"), name + " before"); after = image_file(root, pair.get("after"), name + " after")
        require(before.size == after.size == (pair.get("width"), pair.get("height")), f"{name}: paired framebuffer size mismatch")
        for key in ("before", "after"):
            filename = pair[key]["filename"]; require(filename not in filenames, f"{name}: repeated framebuffer file"); filenames.add(filename)
        border = pair.get("border_pixels")
        require(type(border) is int and 1 <= border <= 24, f"{name}: bounded actual perimeter width required")
        integer(pair.get("elapsed_nanos"), "frame elapsed")
        integer(pair.get("changed_pixels"), "changed pixel count"); integer(pair.get("interior_changed_pixels"), "interior pixel count")
        changed = 0; interior_changed = 0; alpha = expected_alpha if positives == 0 else expected_alpha // 2
        before_pixels, after_pixels = before.load(), after.load()
        for y in range(before.height):
            for x in range(before.width):
                old, new = before_pixels[x, y], after_pixels[x, y]
                if old == new:
                    continue
                changed += 1
                if border <= x < before.width - border and border <= y < before.height - border:
                    interior_changed += 1
                expected = tuple(round(channel * (1 - alpha / 255) + tint * alpha / 255) for channel, tint in zip(old, (16, 23, 38)))
                require(max(abs(a - b) for a, b in zip(new, expected)) <= 3, f"{name}: actual pixels are not the bounded original perimeter blend")
        require(interior_changed == 0 and pair.get("interior_changed_pixels") == 0, f"{name}: framebuffer changed outside the perimeter")
        require(changed == pair.get("changed_pixels"), f"{name}: changed-pixel summary does not match actual PNGs")
        require(impact > 0 or changed == 0, f"{name}: disabled impact changed actual pixels")
        if changed:
            require(pair.get("screen") == "none" and number(pair.get("elapsed_nanos"), "frame elapsed") <= 160_000_000,
                    f"{name}: unavailable or stale perimeter draw")
            positives += 1
        before.close(); after.close()
    require(positives == integer(item.get("positive_frame_count"), "positive frame count") and positives <= 2 and (impact == 0 or positives > 0), f"{name}: native impact frame count invalid")
    return {"event": packet["event"], "player": player, "hunter": hunter, "profile": profile,
            "cast_events": [r["event"] for r in receipts], "cast_sessions": [r["session"] for r in receipts],
            "catalogue": receipts[0]["catalogue_fingerprint"], "projectiles": projectiles,
            "positive_frames": positives, "filenames": filenames}


def verify(root: Path, expected_source: str | None = None) -> dict:
    root = root.resolve(); result_path = root / "result.json"
    require(result_path.is_file() and not result_path.is_symlink() and result_path.stat().st_size <= 4_000_000, "Bounded original result.json required")
    result = json.loads(result_path.read_text())
    require(isinstance(result, dict) and type(result.get("schema")) is int and result["schema"] == 1
            and result.get("status") == "passed", "Actual rendered native run has not passed")
    source = result.get("source_commit")
    require(isinstance(source, str) and HEX40.fullmatch(source), "Exact source commit required; local/unbound reports are not release proof")
    if expected_source is not None:
        require(HEX40.fullmatch(expected_source) is not None and source == expected_source, "Rendered evidence belongs to another source commit")
    require(result.get("default_file_absent") is True and result.get("preferences_survive_native_rejoin") is True,
            "Actual off-default persistence/rejoin proof absent")
    require(number(result.get("after_rejoin_game_time"), "after rejoin") > number(result.get("before_rejoin_game_time"), "before rejoin"),
            "Native world did not execute real ticks after reopening")
    rounds = result.get("rounds"); require(isinstance(rounds, dict) and set(rounds) == set(CASES), "Exact seven rendered native cases required")
    events, casts, sessions, projectiles, hunters, profiles, filenames = (set() for _ in range(7))
    players, catalogues = set(), set(); positive = 0
    for name in CASES:
        evidence = verify_round(name, rounds[name], root)
        require(evidence["event"] not in events and evidence["hunter"] not in hunters and evidence["profile"] not in profiles,
                "An old native event or prepared actor was reused across independent cases")
        require(not casts.intersection(evidence["cast_events"]) and not sessions.intersection(evidence["cast_sessions"])
                and not projectiles.intersection(evidence["projectiles"]) and not filenames.intersection(evidence["filenames"]),
                "Original cast receipt or framebuffer was reused across cases")
        events.add(evidence["event"]); casts.update(evidence["cast_events"]); hunters.add(evidence["hunter"]); profiles.add(evidence["profile"])
        sessions.update(evidence["cast_sessions"]); projectiles.update(evidence["projectiles"]); catalogues.add(evidence["catalogue"])
        filenames.update(evidence["filenames"]); players.add(evidence["player"]); positive += evidence["positive_frames"]
    require(players == {result.get("player")}, "Rendered rounds do not belong to one actual connected owner")
    require(len(catalogues) == 1, "One native rendered run cannot silently replace its original power catalogue")
    return {"status": "verified", "source_commit": source, "native_pairs": len(events), "paid_native_casts": len(casts),
            "framebuffer_pngs": len(filenames), "positive_perimeter_frames": positive, "human_visual_acceptance": "not_claimed"}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("evidence", type=Path); parser.add_argument("--expected-source", required=True)
    args = parser.parse_args()
    try:
        print(json.dumps(verify(args.evidence, args.expected_source), indent=2)); return 0
    except (InvalidEvidence, KeyError, TypeError, ValueError, OSError) as error:
        print(json.dumps({"status": "rejected", "error": str(error)})); return 1


if __name__ == "__main__":
    raise SystemExit(main())
