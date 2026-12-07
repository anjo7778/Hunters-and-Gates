"""Verify focused native System routing only; never qualify full client acceptance."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import struct
import tomllib
from uuid import UUID

from verify_slr_system_presentation import verify_config

ROOT = Path(__file__).resolve().parents[1]
STAGES = ("before_architect", "after_architect", "reopened", "after_rejoin")
STATUS_WINDOW = "com.nexs.sls.client.hud.StatusWindow"
NATIVE_KEY = "key.sololeveling.open_panel"
ORDINARY_SCREEN = "net.solocraft.client.gui.EquippedAbilitiesScreen"
FIXTURE_SCOPE = "test-only System flag and native Dungeon authority grant; no earned-unlock claim"
CONFIG = Path("config/slrdungeons-common.toml")


def bounded(path: Path, maximum: int) -> bytes:
    if path.is_symlink() or not path.is_file() or not 0 < path.stat().st_size <= maximum:
        raise ValueError("Missing, linked or oversized routing evidence: " + str(path))
    return path.read_bytes()


def unique_object(pairs: list[tuple[str, object]]) -> dict:
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate routing evidence field: " + key)
        result[key] = value
    return result


def require_order(checks: object, names: tuple[str, ...]) -> None:
    if not isinstance(checks, list) or not all(isinstance(value, str) for value in checks):
        raise ValueError("Missing native routing execution checks")
    previous = -1
    for name in names:
        if checks.count(name) != 1 or checks.index(name) <= previous:
            raise ValueError("Missing, repeated or out-of-order native routing check: " + name)
        previous = checks.index(name)


def execution_order() -> tuple[str, ...]:
    result = ["snapshot original native System routing state",
              "prepare exact native System key and windows",
              "ordinary hunter screen event retains its native owner",
              "ordinary hunter opens native panel down", "ordinary hunter opens native panel up",
              "ordinary native key retains SLR abilities and System denial",
              "prepare test-only native System eligibility", "native System fixture synchronizes"]
    for stage in STAGES:
        if stage == "after_architect":
            result += ["native status input preserves unrelated progression",
                       "grant test-only Architect authority through native owner",
                       "actual Dungeon authority payload synchronizes",
                       "native awakening cinematic completes without skipping"]
        elif stage == "reopened":
            result += ["explicit Dungeon Expansion screen keeps its own route"]
        elif stage == "after_rejoin":
            result += ["retain native saved System fixture and identity",
                       "save and disconnect actual System routing world",
                       "System routing world fully disconnects", "reopen saved System routing world",
                       "saved System routing world rejoins",
                       "actual reload preserves native System authority and identity",
                       "saved native System state resynchronizes"]
        result += ["prepare actual status key " + stage, "native status key " + stage + " down",
                   "native status key " + stage + " up", "native status window renders exactly once " + stage,
                   "retain actual native System route " + stage, "slr_system_" + stage + " screenshot saved",
                   "close native System window " + stage, "native System closes with gameplay focus " + stage]
    result += ["restore original native System and authority fixture state",
               "original native access and authority denial synchronize",
               "restored ordinary hunter event remains native", "clean native System routing shutdown"]
    return tuple(result)


def verify_stage(value: object, stage: str) -> dict:
    if (not isinstance(value, dict) or value.get("stage") != stage
            or value.get("window") != STATUS_WINDOW
            or type(value.get("windows")) is not int or value["windows"] != 1
            or type(value.get("render_calls")) is not int or value["render_calls"] < 1
            or value.get("gameplay_focus") is not True
            or value.get("dungeon_authority") is not (stage != "before_architect")):
        raise ValueError("Missing actual native status renderer/window/focus/authority evidence: " + stage)
    return value


def verify(evidence: Path, source: str, presentation: str = "pinned", root: Path = ROOT) -> dict:
    if not isinstance(source, str) or not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    if presentation not in ("pinned", "prefer-sls"):
        raise ValueError("Unknown native System presentation profile")
    raw = bounded(evidence / "result.json", 8_000_000)
    result = json.loads(raw, object_pairs_hook=unique_object)
    if (not isinstance(result, dict) or type(result.get("schema")) is not int or result["schema"] != 1
            or result.get("status") != "focused_passed"
            or result.get("verification_scope") != "focused_system_routing"
            or result.get("source_commit") != source or result.get("gallery_selection") != []
            or result.get("error") is not None):
        raise ValueError("Expected successful exact-source focused System routing evidence")
    proof = result.get("native_system_routing")
    if (not isinstance(proof, dict) or proof.get("native_key") != NATIVE_KEY
            or proof.get("ordinary_key_screen") != ORDINARY_SCREEN
            or proof.get("fixture_scope") != FIXTURE_SCOPE):
        raise ValueError("Missing actual native panel key, ordinary screen or explicit fixture scope")
    required = ("ordinary_event_unchanged", "explicit_dungeon_screen_unchanged",
                "restored_ordinary_event_unchanged", "actual_saved_world_reopened",
                "native_progression_preserved", "fixture_state_restored")
    if any(proof.get(key) is not True for key in required):
        raise ValueError("Incomplete routing, saved-world reopen or original state restoration")
    try:
        player_uuid = str(UUID(proof["saved_player_uuid"]))
    except (KeyError, TypeError, ValueError, AttributeError) as error:
        raise ValueError("Missing saved native player identity") from error
    if proof["saved_player_uuid"] != player_uuid:
        raise ValueError("Noncanonical native player identity")
    require_order(result.get("checks"), execution_order())
    managed = tomllib.loads(bounded(root / "overrides" / CONFIG, 1_000_000).decode("utf-8"))
    actual = tomllib.loads(bounded(evidence.parent / CONFIG, 1_000_000).decode("utf-8"))
    verify_config(managed, actual, presentation)
    screenshots = result.get("screenshots")
    expected = {"slr_system_" + stage for stage in STAGES}
    if not isinstance(screenshots, dict) or set(screenshots) != expected:
        raise ValueError("Focused routing requires exactly its four original status captures")
    previous_render = previous_world = 0
    for stage in STAGES:
        observation = verify_stage(proof.get(stage), stage)
        name = "slr_system_" + stage
        capture = screenshots[name]
        if not isinstance(capture, dict) or capture.get("filename") != name + ".png":
            raise ValueError("Unexpected routing screenshot path: " + name)
        at_capture = verify_stage(capture.get("native_system_routing"), stage)
        if (type(at_capture.get("frame_render_calls")) is not int
                or not 1 <= at_capture["frame_render_calls"] <= at_capture["render_calls"]):
            raise ValueError("Native status renderer was not observed in the actual capture frame: " + name)
        if at_capture["render_calls"] < observation["render_calls"]:
            raise ValueError("Routing capture predates its native renderer observation: " + name)
        render, world = capture.get("render_frame"), capture.get("world_frame")
        if (type(render) is not int or type(world) is not int
                or render <= previous_render or world <= previous_world):
            raise ValueError("Routing captures are not ordered original world frames")
        previous_render, previous_world = render, world
        data = bounded(evidence / capture["filename"], 4_000_000)
        if (len(data) < 1000 or data[:8] != b"\x89PNG\r\n\x1a\n"
                or data[8:16] != b"\x00\x00\x00\rIHDR"
                or hashlib.sha256(data).hexdigest() != capture.get("sha256")):
            raise ValueError("Routing screenshot does not match its original source receipt: " + name)
        width, height = struct.unpack(">II", data[16:24])
        if ((width, height) != (capture.get("width"), capture.get("height"))
                or width < 640 or height < 360 or type(capture.get("sampled_colors")) is not int
                or capture["sampled_colors"] < 33):
            raise ValueError("Missing or inconsistent native routing framebuffer: " + name)
    return {"schema": 1, "source_commit": source, "presentation": presentation,
            "scope": "focused-native-system-key-event-render-save-rejoin",
            "source_receipt_sha256": hashlib.sha256(raw).hexdigest(),
            "native_status_key_route_passed": True, "prepared_post_architect_route_passed": True,
            "native_progression_preserved": True, "actual_saved_world_reopened": True,
            "fixture_state_restored": True, "native_system_routing": proof,
            "screenshot_sha256": {name: screenshots[name]["sha256"] for name in sorted(expected)},
            "full_client_acceptance_passed": False, "earned_unlock_playthrough_passed": False,
            "approved_for_activation": False}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--presentation", choices=("pinned", "prefer-sls"), default="pinned")
    parser.add_argument("--evidence", type=Path)
    args = parser.parse_args()
    evidence = args.evidence or ROOT / "addon/build" / ("slr-routing-client-" + args.presentation) / "client-evidence"
    print(json.dumps(verify(evidence, args.source, args.presentation), indent=2))


if __name__ == "__main__":
    main()
