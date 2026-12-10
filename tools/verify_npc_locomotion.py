"""Require actual, current-source NPC motion and completed framebuffer evidence."""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import os
from pathlib import Path
import re
import struct
import subprocess
import uuid


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_DIRECTORY = ROOT / "addon/build/npc-locomotion-world/npc-locomotion-evidence"
STAGES = {
    "HUNTER_IDLE": ("npc_hunter_idle", "hunter_uuid", "IDLE"),
    "HUNTER_WALK": ("npc_hunter_walk", "hunter_uuid", "WALK"),
    "HUNTER_RUN": ("npc_hunter_run", "hunter_uuid", "RUN"),
    "HUNTER_STOP": ("npc_hunter_stopped", "hunter_uuid", "IDLE"),
    "UNMANAGED_HUNTER_WALK": ("npc_unmanaged_hunter_walk", "unmanaged_hunter_uuid", "WALK"),
    "SECRETARY_IDLE": ("npc_secretary_idle", "secretary_uuid", "IDLE"),
}
RENDERER = "com.huntersandgates.client.epic.NativeHumanLocomotionRenderer"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def number(value: object, label: str, minimum: float = 0) -> float:
    require(isinstance(value, (int, float)) and not isinstance(value, bool)
            and math.isfinite(value) and value >= minimum, f"Invalid {label}")
    return float(value)


def verify(report: dict, directory: Path, expected_source: str) -> dict:
    require(re.fullmatch(r"[0-9a-f]{40}", expected_source) is not None,
            "Expected source must be an exact commit SHA")
    require(report.get("status") == "passed", "NPC locomotion run did not pass")
    require(report.get("source_commit") == expected_source, "NPC evidence is from another source")
    require(number(report.get("world_frames"), "world frame count") >= 8,
            "No completed native world frames")
    evidence = report.get("npc_locomotion", {})
    server = evidence.get("server", {})
    captures = evidence.get("screenshots", {})
    server_stages = server.get("stages", {})
    client_stages = evidence.get("client", {}).get("stages", {})
    for flag in ("native_goals_preserved", "cleanup_complete", "equipment_preserved", "stats_preserved"):
        require(server.get(flag) is True, f"Missing native preservation/cleanup: {flag}")
    identities = {}
    for key in ("hunter_uuid", "unmanaged_hunter_uuid", "secretary_uuid", "profile_uuid"):
        try:
            identities[key] = str(uuid.UUID(server.get(key, "")))
        except (ValueError, TypeError, AttributeError) as error:
            raise ValueError(f"Missing actual native identity: {key}") from error
    require(len({identities[k] for k in ("hunter_uuid", "unmanaged_hunter_uuid", "secretary_uuid")}) == 3,
            "Different native actors share an evidence identity")
    require(isinstance(server.get("original_hunter_texture"), str)
            and bool(server["original_hunter_texture"]), "Missing original Hunter texture")
    require(set(server_stages) == set(STAGES), "Incomplete or unexpected server motion stages")
    require(set(captures) == {value[0] for value in STAGES.values()}, "Incomplete native captures")
    require(client_stages == captures, "Client stages and completed captures disagree")

    for stage, (capture_name, identity_key, motion) in STAGES.items():
        capture = captures[capture_name]
        observed = server_stages[stage]
        identity = identities[identity_key]
        require(capture.get("stage") == stage and capture.get("entity_uuid") == identity
                and observed.get("entity_uuid") == identity, f"Wrong live actor in {stage}")
        require(observed.get("native_goals_preserved") is True
                and observed.get("base_speed_preserved") is True, f"Native movement owner changed in {stage}")
        number(observed.get("native_tick_count"), f"native ticks for {stage}", 1)
        animation = f"epicfight:biped/living/{motion.lower()}"
        require(capture.get("animation") == animation and capture.get("expected_animation") == animation
                and capture.get("motion") == motion and capture.get("expected_motion") == motion,
                f"Wrong actual native animation in {stage}")
        require(capture.get("renderer") == RENDERER, f"Original live NPC was not drawn by the new renderer in {stage}")
        number(capture.get("completed_native_draws"), f"completed NPC draws for {stage}", 8)
        number(capture.get("completed_draw_frame"), f"completed NPC frame for {stage}", 1)
        joints = capture.get("leg_joints")
        require(isinstance(joints, list) and len(set(joints)) >= 2
                and all(isinstance(joint, str) for joint in joints), f"Missing actual articulated leg pose in {stage}")
        require(isinstance(capture.get("mesh"), str) and capture["mesh"].startswith("yesman.epicfight."),
                f"Missing native weighted mesh in {stage}")
        moving = motion in {"WALK", "RUN"}
        number(observed.get("server_displacement"), f"server displacement for {stage}", .75 if moving else 0)
        number(capture.get("client_displacement"), f"client displacement for {stage}", .4 if moving else 0)
        if moving:
            require(observed.get("path_accepted") is True and observed.get("no_ai") is False,
                    f"No actual native AI navigation in {stage}")
            number(capture.get("distinct_leg_poses"), f"changing native leg poses for {stage}", 3)
            require(observed.get("sprinting") is (motion == "RUN"), f"Wrong native sprint state in {stage}")
        if identity_key == "hunter_uuid":
            require(capture.get("original_renderer_texture") == server["original_hunter_texture"]
                    and capture.get("main_hand") == "minecraft:iron_sword", f"Native Hunter appearance changed in {stage}")
        if stage in {"HUNTER_WALK", "HUNTER_RUN", "HUNTER_STOP"}:
            require(capture.get("chest") == "minecraft:iron_chestplate", f"Missing actual equipped armor in {stage}")
            number(capture.get("animated_armor_events"), f"native animated armor draws for {stage}", 1)
        if stage == "SECRETARY_IDLE":
            require(observed.get("no_ai") is True, "Native stationary secretary behavior was changed")
        if stage == "UNMANAGED_HUNTER_WALK":
            number(capture.get("completed_overlay_draws"), "completed native clothing draws", 8)
            number(capture.get("overlay_distinct_pose_matrices"), "changing native clothing transforms", 3)
            textures = capture.get("overlay_textures")
            require(isinstance(textures, list) and len(set(textures)) >= 3
                    and all(isinstance(texture, str) and texture.startswith("sololeveling:") for texture in textures),
                    "Original native clothing and face textures were not drawn")

        filename = capture.get("file")
        require(filename == f"{capture_name}.png", f"Unexpected capture path in {stage}")
        path = directory / filename
        require(path.is_file() and not path.is_symlink(), f"Missing native framebuffer in {stage}")
        image = path.read_bytes()
        require(len(image) >= 24 and image[:8] == b"\x89PNG\r\n\x1a\n" and image[12:16] == b"IHDR",
                f"Capture is not a PNG framebuffer in {stage}")
        width, height = struct.unpack(">II", image[16:24])
        require(width >= 960 and height >= 540
                and capture.get("width") == width and capture.get("height") == height,
                f"Invalid framebuffer dimensions in {stage}")
        require(capture.get("sha256") == hashlib.sha256(image).hexdigest(), f"Capture hash mismatch in {stage}")
    return {"status": "passed", "source_commit": expected_source, "stages": len(STAGES),
            "native_actors": 3, "captures": len(captures)}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence-dir", type=Path, default=DEFAULT_DIRECTORY)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA"))
    args = parser.parse_args()
    expected = args.expected_source
    if expected is None:
        expected = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    try:
        path = args.evidence_dir / "result.json"
        require(path.is_file(), "NPC locomotion result was not written")
        report = json.loads(path.read_text(encoding="utf-8"))
        require(isinstance(report, dict), "Invalid NPC locomotion report")
        print(json.dumps(verify(report, args.evidence_dir, expected), indent=2))
        return 0
    except (ValueError, OSError, TypeError, KeyError) as error:
        print(f"NPC locomotion evidence rejected: {error}")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
