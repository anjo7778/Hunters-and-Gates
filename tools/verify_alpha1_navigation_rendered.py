"""Verify the supplemental native registration/compass rendered components.

Run verify_alpha1_rendered.py separately for the unchanged twelve-frame baseline.
This reader binds the supplement to that terminal baseline and pinned runtime,
decodes every supplemental PNG, and measures actual compass visibility. Neither
reader qualifies natural Survival, combat, the Find Team journey or release.
"""
from __future__ import annotations

import argparse
from datetime import datetime
import hashlib
import json
from pathlib import Path
import re
import struct
import zlib

from verify_alpha1_rendered import (
    LONG_MAX, PROFILE, ROOT, _runtime, document, evidence_digest, identity,
    integer, mapping, number, position, read, require, sha,
)
from verify_city_smoke import _paeth, png_measurements

FRAMES = (
    "01-tablet-scale2", "02-home-scale2", "03-operations-scale2", "04-career-scale2", "05-assignment-scale2",
    "06-compass-scale2", "07-assignment-compact", "08-compass-compact", "09-compass-hidden",
    "10-reopened-hidden", "11-assignment-unavailable",
)
ATTESTATIONS = (
    "authorized_tablet_open", "native_registration_packet", "server_to_client_identity",
    "scale2_controls_in_bounds", "compact_controls_in_bounds", "native_hub_callback",
    "back_navigation", "server_preference_acknowledged", "unavailable_not_cleared",
    "native_cancel_packet", "inventory_restored", "progression_and_money_unchanged",
    "temporary_gate_removed", "preference_and_scale_restored", "client_target_retired",
    "native_ranker_role", "home_operations_continuation", "home_career_continuation", "assignment_native_routes",
    "logout_clears_client_cache", "logout_cancels_registration", "hidden_preference_survives_reopen", "same_world_component_reopen",
)
SETTINGS = "com.huntersandgates.client.settings."
NATIVE_HUB = "com.nexshey.huntersociety.client.HunterSocietyHubScreen"
# Native screen, actual GUI scale, server phase, preference, visible world HUD.
EXPECTED = dict(zip(FRAMES, (
    (SETTINGS + "HunterTabletScreen", 2, "NONE", True, False),
    (NATIVE_HUB, 2, "NONE", True, False),
    (NATIVE_HUB, 2, "NONE", True, False),
    (NATIVE_HUB, 2, "NONE", True, False),
    (SETTINGS + "GateAssignmentScreen", 2, "REGISTERED", True, False),
    ("native_world", 2, "REGISTERED", True, True),
    (SETTINGS + "GateAssignmentScreen", 3, "REGISTERED", True, False),
    ("native_world", 3, "REGISTERED", True, True),
    ("native_world", 2, "REGISTERED", False, False),
    ("native_world", 2, "NONE", False, False),
    (SETTINGS + "GateAssignmentScreen", 2, "UNAVAILABLE", True, False),
)))
TOP_FIELDS = set("schema kind status source_commit run_id recorded_at natural_progression human_visual_acceptance scope player gate fixture_inputs before after native_career_choice reopen inventory_before_sha256 inventory_after_sha256 required_attestations attestations required_frames screenshots".split())
FRAME_FIELDS = set("filename sha256 width height sampled_colors gui_scale gui_width gui_height screen native_tab native_hub_mode home_supported render_frame world_frame hud_expected hud_accent_pixels hud_accent_area status enabled target viewer_dimension player_position player_yaw widgets_in_bounds".split())
STATE_FIELDS = set("native_class native_rank level xp private_gold public_credits system job".split())
PASS_MARKER = "HUNTERS_GATES_ALPHA1_GATE_NAVIGATION_CLIENT_PASSED"


def _target(value, context):
    target = mapping(value, context)
    require(set(target) == {"gate", "dimension", "position"}, "Incomplete or unknown native target: " + context)
    identity(target["gate"], context + " Gate")
    require(target["dimension"] == "minecraft:overworld", "Declared target must retain the original Overworld: " + context)
    position(target["position"], context + " position")
    return target


def _state(value, context):
    state = mapping(value, context)
    require(set(state) == STATE_FIELDS, "Incomplete or unknown native state: " + context)
    integer(state["native_class"], 1, 6, context + " native class")
    integer(state["native_rank"], 1, 6, context + " native rank")
    # The pinned native Level field starts at 0; navigation never grants a level.
    number(state["level"], 0, 1_000_000, context + " level")
    number(state["xp"], 0, 1e18, context + " XP")
    number(state["private_gold"], 0, 1e18, context + " private Gold")
    integer(state["public_credits"], 0, LONG_MAX, context + " public Credits")
    require(state["system"] is False and type(state["job"]) in (int, float) and state["job"] == 0,
            "Navigation component must retain the original ordinary Hunter progression")
    return state


def _inputs(report, target):
    entries = report.get("fixture_inputs")
    require(type(entries) is list and len(entries) == 2, "Exactly two explicitly controlled navigation inputs are required")
    tablet, gate = (mapping(entry, "Controlled navigation input") for entry in entries)
    require(set(tablet) == {"kind", "item", "count", "slot", "earned", "restoration_required"}
            and tablet["kind"] == "temporary_native_tablet" and tablet["item"] == "hunter_society:hunter_tablet"
            and type(tablet["count"]) is int and tablet["count"] == 1 and tablet["earned"] is False
            and tablet["restoration_required"] is True, "Temporary tablet must be explicit, unearned and restored")
    integer(tablet["slot"], 0, 8, "Original selected inventory slot")
    require(set(gate) == {"kind", "entity", "gate", "position", "naturally_generated", "removal_required"}
            and gate["kind"] == "temporary_native_gate" and gate["entity"] == "sololeveling:portal_1"
            and gate["gate"] == target["gate"] and gate["position"] == target["position"]
            and gate["naturally_generated"] is False and gate["removal_required"] is True,
            "Temporary Gate identity/removal must be explicit; it was not naturally generated")


def _pixels(data, width, height, scale):
    """Canonical RGB identity and exact HUD stripe after bounded PNG validation."""
    channels = 3 if data[25] == 2 else 4
    gui_width = (width + scale - 1) // scale
    gui_height = (height + scale - 1) // scale
    hud_x = gui_width - min(184, gui_width - 254) - 8
    hud_y = gui_height // 3 + 8
    offset, compressed = 8, bytearray()
    while offset < len(data):
        length = struct.unpack_from(">I", data, offset)[0]
        if data[offset + 4:offset + 8] == b"IDAT":
            compressed.extend(data[offset + 8:offset + 8 + length])
        offset += length + 12
    # png_measurements already established a complete bounded stream and rows.
    pixels = zlib.decompress(compressed)
    stride, result, accent = width * channels, hashlib.sha256(), 0
    previous = bytearray(stride)
    for y in range(height):
        start = y * (stride + 1)
        mode, row = pixels[start], bytearray(pixels[start + 1:start + stride + 1])
        if mode:
            for index in range(stride):
                left = row[index - channels] if index >= channels else 0
                up, upper_left = previous[index], previous[index - channels] if index >= channels else 0
                predictor = left if mode == 1 else up if mode == 2 else (left + up) // 2 if mode == 3 else _paeth(left, up, upper_left)
                row[index] = (row[index] + predictor) & 255
        if hud_y * scale <= y < (hud_y + 48) * scale:
            accent += sum(row[x * channels:x * channels + 3] == b"\x77\xd9\xe9" for x in range(hud_x * scale, (hud_x + 2) * scale))
        if channels == 3:
            result.update(row)
        else:
            rgb = bytearray(width * 3)
            rgb[0::3], rgb[1::3], rgb[2::3] = row[0::4], row[1::4], row[2::4]
            result.update(rgb)
        previous = row
    return result.hexdigest(), accent


def verify(directory: Path, source: str) -> dict:
    require(type(source) is str and re.fullmatch(r"[a-f0-9]{40}", source) is not None and source != "0" * 40,
            "An exact expected source commit is required")
    directory = Path(directory)
    require(directory.is_dir() and not directory.is_symlink() and directory.parent.name == "alpha1-client"
            and not directory.parent.is_symlink(), "Original isolated alpha1-client run directory is required")
    marker = directory / "alpha1-client.marker"
    run = read(marker, 36, 80).decode("utf-8").strip()
    require(identity(run, "Run marker") == directory.name, "Run marker and isolated directory differ")
    evidence, baseline_dir, logs = (directory / name for name in ("alpha1-navigation-evidence", "alpha1-client-evidence", "logs"))
    require(all(path.is_dir() and not path.is_symlink() for path in (evidence, baseline_dir, logs)),
            "Original supplement, baseline and log directories are required")
    result_file, baseline_file = evidence / "result.json", baseline_dir / "result.json"
    runtime_file, log_file = directory / "alpha1-runtime-inputs.json", logs / "latest.log"
    report, baseline, runtime = document(result_file), document(baseline_file), document(runtime_file)
    require(set(report) == TOP_FIELDS, "Navigation receipt has missing, unknown or failure-only fields")
    require(type(report["schema"]) is int and report["schema"] == 1
            and report["kind"] == "alpha1_gate_navigation_rendered_v1" and report["status"] == "passed",
            "Supplemental native navigation components did not complete")
    require(report["source_commit"] == source and report["run_id"] == run, "Supplement source or run differs from original launch")
    require(baseline.get("kind") == "alpha1_rendered_settlement_components_v1" and baseline.get("status") == "passed"
            and baseline.get("source_commit") == source and baseline.get("run_id") == run
            and baseline.get("natural_progression") == "not_claimed" and baseline.get("human_visual_acceptance") == "pending",
            "Supplement requires the same terminal original baseline; run its separate full verifier as well")
    require(report["natural_progression"] == "not_claimed" and report["human_visual_acceptance"] == "pending",
            "Automated navigation components cannot grant natural or human acceptance")
    require(type(report["scope"]) is str and 0 < len(report["scope"]) <= 1000, "Missing controlled component scope")
    try:
        stamp = datetime.fromisoformat(report["recorded_at"].replace("Z", "+00:00"))
    except (ValueError, AttributeError) as error:
        raise ValueError("Invalid original navigation timestamp") from error
    require(stamp.tzinfo is not None, "Navigation timestamp must retain its timezone")
    identity(report["player"], "Original player")
    target = _target(report["gate"], "Declared native Gate")
    _inputs(report, target)
    require(_state(report["before"], "Before component") == _state(report["after"], "After component"),
            "Navigation changed native progression or money")
    career = mapping(report["native_career_choice"], "Actual native career choice")
    require(set(career) == {"before", "after", "method"} and career["after"] == "RANKER"
            and (career["before"], career["method"]) in (
                ("CHOICE", "original BECOME A RANKER button"), ("RANKER", "existing native Ranker role retained")),
            "Home must use the actual original Ranker choice or previously retained native role")
    reopened = mapping(report["reopen"], "Actual same-world navigation reopen")
    require(set(reopened) == {"native_registration_present", "server_enabled", "fresh_status", "fresh_enabled",
                            "gate_identity_retained", "inventory_components_retained", "player_identity_retained"}
            and reopened["native_registration_present"] is False and reopened["server_enabled"] is False
            and reopened["fresh_status"] == "NONE" and reopened["fresh_enabled"] is False
            and all(reopened[key] is True for key in ("gate_identity_retained", "inventory_components_retained", "player_identity_retained")),
            "Actual leave/reopen must cancel registration, persist hidden preference and retain native identities/inventory")
    require(sha(report["inventory_before_sha256"], "Original native inventory")
            == sha(report["inventory_after_sha256"], "Restored native inventory"), "Navigation did not restore the original native inventory")
    require(report["required_frames"] == list(FRAMES) and report["required_attestations"] == list(ATTESTATIONS),
            "Required navigation frame/attestation inventory changed")
    attestations = mapping(report["attestations"], "Native navigation attestations")
    require(set(attestations) == set(ATTESTATIONS) and all(value is True for value in attestations.values()),
            "Every original navigation attestation must be true")
    _runtime(runtime, source)
    log_raw = read(log_file, 1, 64 * 1024 * 1024)
    log = log_raw.decode("utf-8")
    require(re.findall(PASS_MARKER + r": (\d+) frames, controlled component only", log) == [str(len(FRAMES))],
            "Exactly one matching supplemental terminal log marker is required")
    require("HUNTERS_GATES_ALPHA1_CLIENT_PASSED:" in log and "HUNTERS_GATES_ALPHA1_CLIENT_FAILED" not in log
            and "HUNTERS_GATES_CITY_WATCHDOG_FAILED" not in log, "Original baseline has not reached a clean terminal result")
    require(not any((directory / "crash-reports").glob("*")) and not any(directory.glob("hs_err_pid*.log")),
            "Original run retains a native crash report")
    captures = mapping(report["screenshots"], "Navigation captures")
    require(set(captures) == set(FRAMES), "Every required navigation frame must occur exactly once")
    require({path.name for path in evidence.glob("*.png")} == {name + ".png" for name in FRAMES},
            "Missing, stale or extra supplemental PNG frames")

    # Validate the complete receipt before any expensive pixel decoding.
    last_frame, last_world, first_position = 0, 0, None
    for name in FRAMES:
        capture = mapping(captures[name], name)
        require(set(capture) == FRAME_FIELDS, "Incomplete or unknown framebuffer observation: " + name)
        screen, scale, status, enabled, hud = EXPECTED[name]
        require(capture["filename"] == name + ".png" and capture["screen"] == screen,
                "Navigation frame has a foreign path or native screen: " + name)
        native_tab = {"02-home-scale2": "overview", "03-operations-scale2": "raids", "04-career-scale2": "career"}.get(name, "")
        require(capture["native_tab"] == native_tab and capture["native_hub_mode"] == ("RANKER" if native_tab else "")
                and capture["home_supported"] is (name == "02-home-scale2"),
                "Home/Operations/Career must render the actual permitted native view: " + name)
        require(type(capture["gui_scale"]) is int and capture["gui_scale"] == scale
                and type(capture["gui_width"]) is int and type(capture["gui_height"]) is int
                and (capture["gui_width"], capture["gui_height"]) == ((640, 360) if scale == 2 else (427, 240)),
                "Frame does not use the actual declared normal/compact viewport: " + name)
        require(capture["status"] == status and capture["enabled"] is enabled and capture["hud_expected"] is hud
                and capture["widgets_in_bounds"] is (screen != "native_world"), "Navigation state, controls or visibility differs: " + name)
        require(capture["viewer_dimension"] == target["dimension"], "Cross-dimension navigation evidence is invalid: " + name)
        require(capture["target"] == ({} if status == "NONE" else target), "Displayed target differs from native registration: " + name)
        next_frame = integer(capture["render_frame"], 1, 2_147_483_647, name + " render frame")
        next_world = integer(capture["world_frame"], 1, 2_147_483_647, name + " world frame")
        require(next_frame >= last_frame + 4 and next_world >= last_world, "Native frames are reused or out of order")
        if screen == "native_world":
            require(next_world >= last_world + 4, "HUD capture did not wait for actual world rendering")
        last_frame, last_world = next_frame, next_world
        at = capture["player_position"]
        require(type(at) is list and len(at) == 3, "Actual player position requires three coordinates")
        for value, bound in zip(at, (30_000_000, 2048, 30_000_000)):
            number(value, -bound, bound, name + " player position")
        number(capture["player_yaw"], -1_000_000, 1_000_000, name + " player yaw")
        first_position = at if first_position is None else first_position
        require(sum((a - b) ** 2 for a, b in zip(at, first_position)) <= .25,
                "Navigation component moved the original player")
        area = 96 * scale * scale
        require(type(capture["hud_accent_area"]) is int and capture["hud_accent_area"] == area, "HUD region measurement changed")
        integer(capture["hud_accent_pixels"], 0, area, name + " HUD pixels")

    originals = [evidence_digest(path, read(path, maximum=64 * 1024 * 1024))
                 for path in (result_file, baseline_file, runtime_file, marker, log_file)]
    file_hashes, pixel_hashes = set(), set()
    for name in FRAMES:
        capture, (screen, scale, _, _, hud) = captures[name], EXPECTED[name]
        path = evidence / (name + ".png")
        data = read(path, 1000, 8 * 1024 * 1024)
        actual_hash = hashlib.sha256(data).hexdigest()
        require(actual_hash == sha(capture["sha256"], name) and actual_hash not in file_hashes,
                "PNG hash mismatch or duplicate navigation frame: " + name)
        file_hashes.add(actual_hash)
        width, height, colors = png_measurements(data)
        require((width, height) == (1280, 720) and type(capture["width"]) is int and type(capture["height"]) is int
                and (capture["width"], capture["height"]) == (width, height)
                and type(capture["sampled_colors"]) is int and capture["sampled_colors"] == colors,
                "Navigation PNG dimensions or sampled colors disagree with its receipt: " + name)
        pixels, accent = _pixels(data, width, height, scale)
        require(pixels not in pixel_hashes, "Repeated decoded framebuffer disguised by PNG encoding: " + name)
        pixel_hashes.add(pixels)
        require(capture["hud_accent_pixels"] == accent, "Actual compass region differs from its pixel receipt: " + name)
        if screen == "native_world":
            area = 96 * scale * scale
            require(accent * 10 >= area * 9 if hud else accent * 10 < area,
                    "Decoded world framebuffer disagrees with compass visibility: " + name)
        originals.append(evidence_digest(path, data))
    return {"schema": 1, "status": "passed", "qualification": False, "release_ready": False,
            "profile": PROFILE, "source_commit": source, "run": run, "frames": len(FRAMES),
            "attestations": len(ATTESTATIONS), "gui_scales": [2, 3],
            "baseline_validation": "separate verify_alpha1_rendered.py result required",
            "natural_progression": "not_claimed", "human_visual_acceptance": "pending",
            "scope": "Controlled tablet/native Gate, authorized native Home/routes and registration packets; assignment UI, compass pixels and real save/reopen of hidden preference with cancelled registration. No natural progression, Find Team, combat, clear or release acceptance.",
            "original_evidence": originals}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--root", type=Path, default=ROOT / "addon/build/alpha1-client")
    parser.add_argument("--directory", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args(argv)
    if args.directory is None:
        require(args.root.is_dir() and not args.root.is_symlink(), "Missing original Alpha client run root")
        directories = [path for path in args.root.iterdir() if path.is_dir() or path.is_symlink()]
        require(len(directories) == 1, "Choose exactly one original run; partial failures cannot be silently ignored")
        directory = directories[0]
    else:
        directory = args.directory
    require(not args.output.exists() and not args.output.is_symlink(), "Preserve previous navigation verification receipt")
    require(not args.output.resolve().is_relative_to(directory.resolve()), "Verification must not mutate original run evidence")
    result = verify(directory, args.source)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x", encoding="utf-8") as stream:
        stream.write(json.dumps(result, indent=2, allow_nan=False) + "\n")
    print(json.dumps({"status": "passed", "frames": result["frames"], "qualification": False}))


if __name__ == "__main__":
    main()
