"""Verify a focused, actual registered contributed Monarch Aura fixture.

This supplements the original complete native/rendered gates. A prepared native
selection fixture is not an earned trial or qualification of absent Monarchs.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import tomllib
from uuid import UUID
import zlib

import prepare_hunterlife_mca_policy as mca_config
from verify_hunterlife_native import check_mca_policy, select
from verify_slr_addon_trial import check_runtime_log, directories, expected_ids, reviewed_candidates, version_matches
from verify_slr_system_presentation import CONFIG as DUNGEON_CONFIG, verify_config
from verify_slr_system_routing import bounded, require_order, unique_object

ROOT = Path(__file__).resolve().parents[1]
STAGES = ("auto_before", "manual_red", "auto_restored", "auto_rejoined")
LIFECYCLE = ("client-title", "client-reconnected", "client-completed")
NATIVE_ID = "huntersgates:soul_warden"
NATIVE_KEY = "key.sololeveling.ability_4"
FIXTURE_SCOPE = "prepared native Fighter, level and Sans ownership; synthetic Job Change certificate; actual guarded native Soul Warden selection; not earned progression"
AUTOMATIC_REFRESH_SCOPE = "active registered Soul Warden: native RED to AUTO config change without explicit resync, reload event or new key input"
# Default remains the exact original Soul Warden gate. A supplemental target
# must be selected explicitly by the caller, never from the untrusted receipt.
TARGETS = {
    "soul_warden": ("Soul Warden", "sans", "BLUE"),
    "iron_body": ("Iron Body", "super_strength", "WHITE"),
    "plague": ("Plague", "poison", "BLOOD"),
    "creation": ("Creation", "creation", "YELLOW"),
    "void": ("Void", "dimensional_manipulation", "PURPLE"),
}
SUPPLEMENTAL_FIELDS = ("synthetic_mastery_history_setup", "synthetic_native_job_selection_setup",
                       "direct_assignment_rejected", "supplemental_policy_and_claim_survived_rejoin",
                       "supplemental_policy_value_restored")


def target_contract(target: str) -> tuple[str, str, str, str, str, str]:
    if target not in TARGETS:
        raise ValueError("Unknown reviewed Monarch target")
    label, family, palette = TARGETS[target]
    fixture = FIXTURE_SCOPE if target == "soul_warden" else (
        f"prepared native Fighter, level 100+, {family} ownership and supplied mastery history; "
        f"synthetic native Job Change eligibility; actual guarded native {label} selection; not earned progression")
    refresh = AUTOMATIC_REFRESH_SCOPE if target == "soul_warden" else (
        f"active registered {label}: native RED to AUTO config change without explicit resync, reload event or new key input")
    return "huntersgates:" + target, label, family, palette, fixture, refresh


WISP_RENDERER = "net.slraura.client.aura.HunterAuraFlameRenderer.drawRibbon:submitted_vertex"
SMOKE_RENDERER = "net.slraura.client.particle.BlueSmokeParticle.render"
PINS = {
    "slr_aura": {"filename": "SLR Aura - 1.0.0.jar", "version": "1.2.3", "size": 56_503,
                 "sha256": "4cf324ace098537f1f46a3502c580760efe27913a539d75fb88a77c3f313a84e"},
    "sololeveling": {"filename": "SLR1.3.3.jar", "version": "1.3.3", "size": 42_573_194,
                    "sha256": "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb"},
}
COLOR_MODES = {"AUTO", "BLUE", "PURPLE", "RED", "WHITE", "YELLOW", "BLOOD", "CRIMSON"}
SMOKE_MODES = (COLOR_MODES - {"AUTO"}) | {"MATCH_AURA"}
TRUE_FIELDS = (
    "ordinary_family_does_not_supply_vessel", "injection_installed", "synthetic_certificate_setup",
    "native_claim_performed", "canonical_override_control", "native_claim_settled_before_aura_input",
    "automatic_config_change_without_explicit_resync", "automatic_config_change_without_new_key_or_reload_event",
    "automatic_effective_config_refresh_observed",
    "claimed_progression_preserved", "natural_resource_and_clock_ticks_retained",
    "native_server_aura_cleared_before_save", "actual_saved_world_reopened", "native_claim_survived_rejoin",
    "native_server_aura_cleared_after_rejoin", "complete_native_variables_restored",
    "complete_native_claim_ledger_restored", "fixture_attachments_and_persistent_data_restored",
    "native_gamerules_unchanged", "fixture_state_restored", "ordinary_fallback_restored",
    "native_derived_maxima_restored", "original_native_config_and_camera_restored", "original_client_state_restored",
)


def execution_order(target: str = "soul_warden") -> tuple[str, ...]:
    _, label, _, _, _, _ = target_contract(target)
    names = [
        "prepare ordinary native hunter for Monarch aura fixture", "ordinary native Monarch aura fixture settles",
        "snapshot original native Monarch aura state", "prepare exact native Monarch aura controls",
        f"prepare disclosed native {label} eligibility", f"claim {label} through native Job Change owner",
        f"actual {label} identity synchronizes", "native Monarch claim settles before aura input",
        "retain settled native Monarch claim before aura input", "activate native Monarch aura down",
        "activate native Monarch aura up", "native Monarch aura activates",
    ]
    for stage in STAGES:
        if stage == "manual_red":
            names += ["force native red flames and white smoke"]
        elif stage == "auto_restored":
            names += ["restore native AUTO flames and matched smoke"]
        elif stage == "auto_rejoined":
            names += [
                "native Monarch aura preserves claimed progression", "deactivate native Monarch aura before save down",
                "deactivate native Monarch aura before save up", "native Monarch aura deactivates before save",
                "native Monarch aura server clears before save", "retain actual native Monarch claim before save",
                "save and disconnect actual Monarch aura world", "Monarch aura world fully disconnects",
                "reopen saved Monarch aura world", "saved Monarch aura world rejoins",
                "verify exact Monarch aura runtime after actual rejoin", "actual reload preserves native Monarch claim and identity",
                "saved native Monarch claim resynchronizes", "reactivate saved native Monarch aura down",
                "reactivate saved native Monarch aura up", "saved native Monarch aura activates",
            ]
        names += ["prepare native Monarch aura stage " + stage, "native Monarch aura server palette " + stage,
                  "native Monarch aura stage ready " + stage, "record native Monarch aura stage " + stage,
                  "slr_monarch_" + stage + " screenshot saved"]
    names += [
        "deactivate native Monarch aura after rejoin down", "deactivate native Monarch aura after rejoin up",
        "saved native Monarch aura deactivates", "native Monarch aura server clears after rejoin",
        "restore original native Monarch eligibility and claim state", "ordinary native Monarch fallback resynchronizes",
        "restore original native Aura configuration and camera",
    ]
    if target != "soul_warden":
        names.append("restore original disposable Monarch policy value")
    names += ["verify exact Monarch aura runtime at completion", "clean native Monarch aura shutdown"]
    return tuple(names)


def canonical_uuid(value: object) -> str:
    try:
        result = str(UUID(value))
    except (TypeError, ValueError, AttributeError) as error:
        raise ValueError("Missing canonical native player UUID") from error
    if result != value:
        raise ValueError("Noncanonical native player UUID")
    return result


def verify_stage(value: object, stage: str, player: str, target: str = "soul_warden") -> dict:
    native_id, _, _, automatic_palette, _, _ = target_contract(target)
    palette, smoke = ("RED", "WHITE") if stage == "manual_red" else (automatic_palette, automatic_palette)
    color_mode, smoke_mode = ("RED", "WHITE") if stage == "manual_red" else ("AUTO", "MATCH_AURA")
    if not isinstance(value, dict):
        raise ValueError("Missing native Monarch stage: " + stage)
    expected = {"stage": stage, "player_uuid": player, "frame_owner_uuid": player,
                "native_vessel_id": native_id, "native_vessel_kind": "MONARCH", "palette": palette,
                "smoke_palette": smoke, "force_color": color_mode, "smoke_color": smoke_mode,
                "server_palette": palette, "wisp_renderer": WISP_RENDERER, "smoke_renderer": SMOKE_RENDERER}
    if any(value.get(key) != wanted for key, wanted in expected.items()):
        raise ValueError("Native Aura stage lost its exact owner, palette, config or renderer: " + stage)
    if any(value.get(key) is not True for key in ("registered_object", "server_received", "gameplay_focus", "third_person", "epic_fight_mode")):
        raise ValueError("Missing native Aura owner/input/synchronization witness: " + stage)
    for key in ("frame_wisp_draws", "frame_smoke_draws"):
        if type(value.get(key)) is not int or not 1 <= value[key] <= 100_000:
            raise ValueError("Missing bounded actual native per-frame draw: " + stage)
    alpha = value.get("frame_smoke_min_alpha")
    if type(alpha) not in (int, float) or not math.isfinite(alpha) or not .01 < alpha <= 1:
        raise ValueError("Actual native smoke draw must have positive bounded opacity: " + stage)
    return value


def verify_png(data: bytes) -> tuple[int, int]:
    if len(data) < 1000 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[8:16] != b"\x00\x00\x00\rIHDR":
        raise ValueError("Expected original complete native PNG framebuffer")
    width, height = struct.unpack(">II", data[16:24])
    if width < 640 or height < 360 or width * height > 8_294_400:
        raise ValueError("Native Aura framebuffer dimensions are out of bounds")
    offset, headers, payloads, ended = 8, 0, 0, False
    while offset < len(data):
        if offset + 12 > len(data):
            raise ValueError("Truncated native PNG chunk")
        size = struct.unpack(">I", data[offset:offset + 4])[0]
        end = offset + 12 + size
        if end > len(data):
            raise ValueError("Truncated native PNG payload")
        kind = data[offset + 4:offset + 8]
        content = data[offset + 8:offset + 8 + size]
        crc = struct.unpack(">I", data[offset + 8 + size:end])[0]
        if zlib.crc32(kind + content) & 0xFFFFFFFF != crc:
            raise ValueError("Native PNG chunk checksum mismatch")
        if kind == b"IHDR":
            headers += 1
            if headers != 1 or offset != 8 or size != 13:
                raise ValueError("Unexpected native PNG header")
        elif kind == b"IDAT":
            payloads += size
        elif kind == b"IEND":
            if size != 0 or end != len(data):
                raise ValueError("Unexpected trailing native PNG data")
            ended = True
        offset = end
    if headers != 1 or payloads == 0 or not ended:
        raise ValueError("Incomplete native PNG image")
    return width, height


def verify_result(result: object, evidence: Path, source: str, target: str = "soul_warden") -> dict:
    native_id, _, family, _, fixture, refresh = target_contract(target)
    if not isinstance(source, str) or not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    if (not isinstance(result, dict) or type(result.get("schema")) is not int or result["schema"] != 1
            or result.get("status") != "focused_passed" or result.get("verification_scope") != "focused_monarch_aura"
            or result.get("source_commit") != source or result.get("gallery_selection") != [] or result.get("error") is not None):
        raise ValueError("Expected successful exact-source focused Monarch Aura evidence")
    proof = result.get("native_monarch_aura")
    if (not isinstance(proof, dict) or type(proof.get("schema")) is not int or proof["schema"] != 1
            or proof.get("fixture_scope") != fixture or proof.get("native_key") != NATIVE_KEY
            or proof.get("native_claim_owner") != "net.solocraft.util.JobChangeQuestManager.selectVessel"
            or proof.get("target_native_vessels") != [native_id] or "qualified_native_vessels" in proof
            or proof.get("earned_progression_playthrough") is not False or proof.get("unregistered_monarchs_qualified") is not False
            or proof.get("automatic_identity_death_or_respawn_refresh_qualified") is not False
            or proof.get("automatic_refresh_scope") != refresh
            or proof.get("automatic_config_prior_server_palette") != "RED"
            or not isinstance(proof.get("original_force_color"), str) or proof["original_force_color"] not in COLOR_MODES
            or not isinstance(proof.get("original_smoke_color"), str) or proof["original_smoke_color"] not in SMOKE_MODES):
        raise ValueError("Missing original native claim/key scope or unsupported qualification claim")
    required = TRUE_FIELDS
    if target != "soul_warden":
        required = tuple(key for key in TRUE_FIELDS if key != "synthetic_certificate_setup") + SUPPLEMENTAL_FIELDS
        if (proof.get("supplemental_family") != family or proof.get("disposable_monarch_policy") != "UNIQUE"
                or "synthetic_certificate_setup" in proof):
            raise ValueError("Supplemental Monarch fixture lacks its exact family and disclosed eligibility")
    if any(proof.get(key) is not True for key in required):
        raise ValueError("Incomplete native Monarch owner, reload, preservation or restoration")
    minimum_level = 40 if target == "soul_warden" else 100
    if type(proof.get("prepared_level")) not in (int, float) or not minimum_level <= proof["prepared_level"] <= 1_000_000:
        raise ValueError("Missing bounded disclosed native eligibility level")
    pins = proof.get("archive_pins")
    if not isinstance(pins, dict) or pins != PINS or any(type(pins[key].get("size")) is not int for key in PINS):
        raise ValueError("Native lookup adapter lacks both exact loaded provider identities")
    player = canonical_uuid(proof.get("saved_player_uuid"))
    require_order(result.get("checks"), execution_order(target))
    compatibility = result.get("compatibility_mods")
    if (not isinstance(compatibility, dict) or set(compatibility) != {"epicfight", "wom"}
            or any(value is not True for value in compatibility.values())):
        raise ValueError("The original full-pack combat providers must remain loaded")
    captures = result.get("screenshots")
    expected_names = {"slr_monarch_" + stage for stage in STAGES}
    if not isinstance(captures, dict) or set(captures) != expected_names:
        raise ValueError("Focused Monarch qualification requires exactly its four original captures")
    diagnostics = result.get("capture_diagnostics")
    if not isinstance(diagnostics, dict):
        raise ValueError("Missing original capture diagnostics")
    previous_render = previous_world = 0
    hashes = {}
    for stage in STAGES:
        verify_stage(proof.get(stage), stage, player, target)
        name = "slr_monarch_" + stage
        frame = captures[name]
        if (not isinstance(frame, dict) or frame.get("filename") != name + ".png"
                or type(frame.get("construct_kind")) is not int or frame["construct_kind"] != -1):
            raise ValueError("Unexpected native Monarch capture identity/path")
        verify_stage(frame.get("native_monarch_aura"), stage, player, target)
        render, world = frame.get("render_frame"), frame.get("world_frame")
        if type(render) is not int or type(world) is not int or render <= previous_render or world <= previous_world:
            raise ValueError("Native Monarch captures must be distinct ordered original frames")
        previous_render, previous_world = render, world
        diagnostic = diagnostics.get(name)
        if not isinstance(diagnostic, dict) or diagnostic.get("captured") is not True:
            raise ValueError("Actual donor capture did not pass its original capture gate")
        png = bounded(evidence / frame["filename"], 4_000_000)
        width, height = verify_png(png)
        digest = hashlib.sha256(png).hexdigest()
        if (digest != frame.get("sha256") or (width, height) != (frame.get("width"), frame.get("height"))
                or type(frame.get("sampled_colors")) is not int or frame["sampled_colors"] <= 32):
            raise ValueError("Native Monarch PNG identity, size or original color-diversity guard failed")
        hashes[name] = digest
    if len(set(hashes.values())) != len(STAGES):
        raise ValueError("Native Monarch stages reused a prior framebuffer")
    return {"source_commit": source, "qualified_native_vessels": [native_id], "native_monarch_aura": proof,
            "actual_native_claim_and_render_passed": True, "native_configuration_precedence_passed": True,
            "actual_saved_world_reopened": True, "fixture_state_restored": True, "screenshot_sha256": hashes,
            "full_client_acceptance_passed": False, "earned_unlock_playthrough_passed": False,
            "all_five_monarchs_runtime_qualified": False, "automatic_effective_config_refresh_passed": True,
            "automatic_refresh_scope": refresh, "automatic_identity_death_or_respawn_refresh_qualified": False,
            "approved_for_activation": False}


def verify(source: str, profile: str = "auras", evidence: Path | None = None, root: Path = ROOT, target: str = "soul_warden") -> dict:
    target_contract(target)
    if profile not in ("auras", "both"):
        raise ValueError("Focused native Monarch profile requires Auras or the combined graph")
    audit = json.loads(bounded(root / "addon/slr-addon-trial.audit.json", 2_000_000), object_pairs_hook=unique_object)
    if profile == "both":
        lock = json.loads(bounded(root / "addon/hunterlife-dependency-trial.audit.json", 2_000_000), object_pairs_hook=unique_object)
        items = select(lock, profile, audit)
    else:
        items = reviewed_candidates(audit, profile)
    _, ordinary = directories(items, profile, "pinned")
    directory = ordinary.replace("slr-addon-client-", "slr-monarch-client-", 1)
    if target != "soul_warden":
        directory += "-" + target
    if profile == "both":
        directory += mca_config.directory_suffix(mca_config.OWNED_POPULATION_POLICY)
    evidence = evidence or root / "addon/build" / directory / "client-evidence"
    raw = bounded(evidence / "result.json", 8_000_000)
    result = json.loads(raw, object_pairs_hook=unique_object)
    qualified = verify_result(result, evidence, source, target)
    runtime = result.get("slr_addon_runtime")
    expected = expected_ids(items)
    if not isinstance(runtime, dict) or set(runtime) != set(expected):
        raise ValueError("Focused fixture does not prove every selected native provider")
    for mod_id, (item, version) in expected.items():
        actual = runtime[mod_id]
        if (not isinstance(actual, dict) or actual.get("sha256") != item["sha256"] or actual.get("filename") != item["filename"]
                or actual.get("size") != str(item["size"]) or not version_matches(version, actual.get("version"))):
            raise ValueError("Focused fixture's loaded native provider differs from its original audited archive")
    log = bounded(evidence.parent / "logs/latest.log", 32_000_000).decode("utf-8")
    check_runtime_log(log, items, LIFECYCLE)
    verify_config(tomllib.loads(bounded(root / "overrides" / DUNGEON_CONFIG, 1_000_000).decode("utf-8")),
                  tomllib.loads(bounded(evidence.parent / DUNGEON_CONFIG, 1_000_000).decode("utf-8")), "pinned")
    policy = None
    if profile == "both":
        policy = check_mca_policy(evidence.parent, source, items, log, mca_config.OWNED_POPULATION_POLICY, LIFECYCLE)
    return {"schema": 1, "scope": "focused-native-" + target.replace("_", "-") + "-aura-key-config-draw-save-rejoin",
            "profile": profile, "source_receipt_sha256": hashlib.sha256(raw).hexdigest(),
            "verified_top_level": [item["modIds"] for item in items], "mca_policy_observation": policy, **qualified}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--profile", choices=("auras", "both"), default="auras")
    parser.add_argument("--evidence", type=Path)
    parser.add_argument("--target", choices=tuple(TARGETS), default="soul_warden")
    args = parser.parse_args()
    print(json.dumps(verify(args.source, args.profile, args.evidence, target=args.target), indent=2))
