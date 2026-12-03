"""Require original Wukong staff gameplay and real held-render frame receipts.

This isolated gate does not admit a Sans provider. It verifies the original
native staff in a disposable survival client/server world with a stationary
damage target and a disclosed test camera.
"""
from pathlib import Path
import argparse
import hashlib
import json
import math
import os

from verify_native_gui_text import _decode_png

ROOT = Path(__file__).resolve().parents[1]
EVIDENCE = ROOT / "wukong-port-compile/build/client-test-world/client-evidence"
SCOPE = "original native staff client/server acceptance; no Sans provider admission"
CAMERA = "oblique native third-person rear camera; original actor aim unchanged"
ORDINARY = [f"wukong:biped/auto_{index}" for index in range(1, 6)]
COMBOS = {"smash": ORDINARY, "thrust": ORDINARY, "pillar": ORDINARY + ORDINARY[:1],
          "greatsage": [f"wukong:biped/greatsage/basic/auto_{index}" for index in range(1, 6)]}
ATTACKS = {f"combo_{stance}_{index}": animation for stance, combo in COMBOS.items()
           for index, animation in enumerate(combo, 1)}
CAPTURES = {"staff_idle", "staff_dodge", "staff_heavy_scaled", "staff_after_heavy",
            *("stance_" + stance for stance in COMBOS), *ATTACKS}
HEAVY = "wukong:biped/greatsage/xuli4"
TEXTURES = {f"wukong:textures/item/jingubang/jingubang{index}.png" for index in (0, 1, 2, 3, 4, 6)}


def require(value, message):
    if not value:
        raise ValueError(message)


def finite(value):
    return type(value) in (int, float) and math.isfinite(value)


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate staff evidence key: " + key)
        result[key] = value
    return result


def reject_constant(value):
    raise ValueError("Nonfinite staff evidence constant: " + value)


def verify(evidence=EVIDENCE, expected=None):
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    evidence = Path(evidence).resolve()
    raw = (evidence / "result.json").read_bytes()
    require(len(raw) <= 1_000_000, "Oversized staff evidence")
    result = json.loads(raw, object_pairs_hook=unique_object, parse_constant=reject_constant)
    require(result.get("schema") == 1 and result.get("status") == "passed"
            and result.get("source_commit") == expected and result.get("error") is None,
            "Native staff client did not pass for the exact source commit")
    require(result.get("scope") == SCOPE and result.get("camera") == CAMERA,
            "Native staff evidence must disclose its isolated world and camera")
    stances, attacks, captures = (result.get(key) for key in ("stances", "attacks", "screenshots"))
    require(type(stances) is dict and set(stances) == set(COMBOS), "Four original native stances are required")
    require(type(attacks) is dict and set(attacks) == set(ATTACKS), "Every original neutral combo needs both native actors")
    require(type(captures) is dict and set(captures) == CAPTURES, "Missing original staff, combo, scale, or dodge PNG")
    checks = result.get("checks", [])
    require(type(checks) is list and len(checks) == len(set(checks)) and all(type(v) is str for v in checks),
            "Invalid native staff lifecycle checks")
    required_checks = {"native item, stance, passive and dodge synchronize",
                       "Native original staff attacks damage the real target",
                       "Native original attack outcomes earn Focus", "Original dodge consumes native stamina",
                       "Original dodge produces native movement", "native original dodge restored",
                       "Original native charged animation executes on server",
                       "Original native charged attack spends earned Focus"}
    require(required_checks.issubset(checks), "Incomplete native staff lifecycle, Focus, or dodge")
    for stance, combo in COMBOS.items():
        row = stances[stance]
        require(row.get("native_combo") == combo and row.get("native_innate") == f"wukong:{stance}_heavy_attack"
                and row.get("input") == "actual native stance KeyMapping press/release",
                "The native stance does not retain its original combo: " + stance)
        before, after = row.get("focus_before"), row.get("focus_after")
        require(finite(before) and finite(after) and 0 <= before <= 5 and 0 <= after <= 5 and abs(before - after) < .01,
                "Native stance input changed earned Focus: " + stance)
    for capture, animation in ATTACKS.items():
        row = attacks[capture]
        require(row.get("server_animation") == animation and row.get("client_animation") == animation
                and row.get("request") == "native client combo skill request",
                "A combo was not executed by both original native actors: " + capture)
        require(captures[capture].get("native_animation") == animation,
                "Combo PNG was not captured in its actual original animation: " + capture)
    before, after, focus = (result.get(key) for key in ("target_health_before", "target_health_after", "maximum_earned_focus"))
    require(finite(before) and finite(after) and before > after >= 0 and finite(focus) and focus > 0,
            "Original native attacks did not damage the target and earn Focus")
    dodge = result.get("dodge", {})
    require(finite(dodge.get("stamina_before")) and finite(dodge.get("stamina_after"))
            and dodge["stamina_before"] > dodge["stamina_after"] >= 0
            and finite(dodge.get("distance_squared")) and dodge["distance_squared"] > .01
            and str(dodge.get("server_animation", "")).startswith("wukong:biped/dodge/")
            and dodge.get("server_animation") == captures["staff_dodge"].get("native_animation")
            and dodge.get("request") == "native client dodge skill request",
            "Original native dodge needs actual matching motion, movement, and stamina")
    heavy = result.get("heavy", {})
    require(heavy.get("server_animation") == HEAVY and captures["staff_heavy_scaled"].get("native_animation") == HEAVY
            and finite(heavy.get("focus_before")) and finite(heavy.get("focus_after"))
            and heavy["focus_before"] >= 4 and 0 <= heavy["focus_after"] < heavy["focus_before"]
            and heavy.get("request") == "native client skill request and actual heavy KeyMapping hold/release",
            "Original native charged action must consume its actual Focus")
    hashes = set()
    frames = []
    for name, row in captures.items():
        require(row.get("filename") == name + ".png", "Unexpected staff capture path: " + name)
        path = evidence / row["filename"]
        require(path.is_file() and not path.is_symlink() and 1000 <= path.stat().st_size <= 4_000_000,
                "Missing or unbounded actual staff framebuffer: " + name)
        data = path.read_bytes()
        digest = hashlib.sha256(data).hexdigest()
        require(digest == row.get("sha256"), "Staff PNG checksum does not match its receipt: " + name)
        hashes.add(digest)
        width, height, channels, rows = _decode_png(data)
        colors = {bytes(rows[y][x * channels:(x + 1) * channels]) for y in range(0, height, 9) for x in range(0, width, 9)}
        require((width, height) == (row.get("width"), row.get("height")) and len(colors) > 32
                and len(colors) == row.get("sampled_colours"), "Blank or mismatched staff pixels: " + name)
        draw = row.get("draw", {})
        require(draw.get("held_stack_identity") is True and draw.get("perspective") == "THIRD_PERSON_RIGHT_HAND"
                and draw.get("texture") in TEXTURES and draw.get("bones") == 6
                and type(draw.get("frame")) is int and draw["frame"] > 0,
                "Capture lacks the actual held original staff render callback: " + name)
        frames.append(draw["frame"])
        pose, scale = draw.get("pose"), draw.get("scale")
        require(type(pose) is list and len(pose) == 16 and all(finite(value) for value in pose)
                and type(scale) is list and len(scale) == 3 and all(finite(value) and value > 0 for value in scale),
                "Invalid original native staff pose/scale: " + name)
        require(type(draw.get("colour")) is int and type(draw.get("light")) is int
                and type(draw.get("scaling")) is bool, "Missing actual native tint/light/scale: " + name)
        if name == "stance_greatsage":
            require(draw["texture"].endswith("/jingubang6.png") and (draw["colour"] & 0xffffffff) == 0x80ff461e
                    and draw["light"] == 0xf000f0, "Great Sage original texture, red tint, or full light did not render")
        if name == "staff_heavy_scaled":
            require(draw["scaling"] and scale[1] > 1.2, "Charged native staff has no original animated scale")
        if name == "staff_after_heavy":
            require(not draw["scaling"] and scale == [1, 1, 1], "Original staff retained stale charged animation scale")
    require(len(hashes) >= 10 and len(frames) == len(set(frames)), "Native staff evidence reuses frames")
    return {"source_commit": expected, "stances": len(stances), "original_combos": len(attacks),
            "screenshots": len(captures), "native_focus_earned": focus, "scope": SCOPE}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source", default=None)
    args = parser.parse_args()
    print(json.dumps(verify(args.evidence, args.expected_source), indent=2))


if __name__ == "__main__":
    main()
