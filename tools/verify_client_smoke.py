"""Verify current rendered-client evidence and retain bounded scrubbed diagnostics."""
from pathlib import Path
import argparse
import hashlib
import json
import math
import os
import re
import struct
from uuid import UUID

from compatibility import scrub

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/client-test-world"
EVIDENCE = CLIENT / "client-evidence"
LEGACY = {"bone_barrage", "shortcut", "gaster_blaster", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release"}
CATALOG=json.loads((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_text(encoding="utf-8"))
CATALOG_SHA=hashlib.sha256((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_bytes()).hexdigest()
GALLERY={a["id"]:a for a in CATALOG["abilities"] if a["id"] not in LEGACY}
BEAMS={key for key,a in GALLERY.items() if any(s["type"]=="beam" for s in a["operators"])}
REQUIRED = LEGACY | {"gaster_beam","reconnected","phase_wall_passage"} | {"family_"+key for key in GALLERY} | {"firing_"+key for key in BEAMS}
SETTINGS_PAGES = {"settings_creation": "MASTERY", "settings_availability": "AVAILABILITY",
                  "settings_awakening": "AWAKENING", "settings_mastery": "MASTERY", "settings_conflict": "AWAKENING"}
REQUIRED |= SETTINGS_PAGES.keys() | {"npc_gaster_blaster"}
REQUIRED.add("npc_kinetic_release")


def collect(client=CLIENT, evidence=EVIDENCE):
    """Copy just recent log tails and crash text, never worlds/accounts/options."""
    evidence.mkdir(parents=True, exist_ok=True)
    sources = [client / "logs/latest.log"]
    sources += sorted((client / "crash-reports").glob("crash-*.txt"))[-3:]
    for source in sources:
        if not source.is_file():
            continue
        with source.open("rb") as stream:
            stream.seek(max(0, source.stat().st_size - 256 * 1024))
            text = stream.read(256 * 1024).decode("utf-8", errors="replace")
        text = scrub(text)
        text = re.sub(r"(?i)((?:--)?(?:access[_-]?token|refresh[_-]?token)(?:[\s,=:]+))[^\s,]+", r"\1[REDACTED]", text)
        text = text.replace("\r\n", "\n").replace("\r", "\n")
        (evidence / ("diagnostic-" + source.name + ".txt")).write_text(text, encoding="utf-8", newline="\n")


def verify(evidence=EVIDENCE, expected=None):
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    result = json.loads((evidence / "result.json").read_text(encoding="utf-8"))
    if result.get("schema") != 1 or result.get("status") != "passed" or result.get("source_commit") != expected:
        raise ValueError("Rendered client did not pass for the current source commit.")
    if result.get("catalog_sha256")!=CATALOG_SHA:
        raise ValueError("Rendered client tested different kit definitions.")
    if result.get("observed_render_types") != [0, 1, 2, 3, 4] or result.get("world_frames", 0) < 20:
        raise ValueError("Missing actual world-frame evidence for the native and family construct models.")
    screenshots = result.get("screenshots", {})
    if not REQUIRED.issubset(screenshots):
        raise ValueError("Client evidence is missing an ability, beam, or reconnect screenshot.")
    if set(result.get("family_native_casts",[]))!=set(GALLERY):
        raise ValueError("Every family ability must cast through the native skill interface.")
    audit=result.get("family_render_audit",{})
    for key,a in GALLERY.items():
        gameplay=result.get("family_gameplay",{}).get(key,{})
        if not gameplay.get("mana_after",0)<gameplay.get("mana_before",0) or gameplay.get("evolution_eligible") is not True:
            raise ValueError("Native gallery ability had no accepted gameplay effect: "+key)
        if not audit.get(key) or any(not value.startswith(a["family"]+":") for value in audit[key]):
            raise ValueError("Missing the actual production renderer for "+key)
        if key in BEAMS and a["family"]+":beam_firing" not in audit[key] and a["family"]!="sans":
            raise ValueError("Family beam never rendered its firing stage: "+key)
        expected_models={s["entity"] for s in a["operators"] if s["type"]=="summon"}
        if not expected_models.issubset(result.get("family_native_models",{}).get(key,[])):
            raise ValueError("Missing rendered native summon model: "+key)
        scales=[s["scale"] for s in a["operators"] if s["type"]=="transformation" and "scale" in s]
        if scales:
            actual=screenshots["family_"+key].get("client_actor_scale",0)
            baseline=gameplay.get("base_scale",0)
            if not math.isfinite(actual) or baseline<=0 or abs(actual-baseline*scales[0])>.01:
                raise ValueError("Missing synchronized client transformation scale: "+key)
    for name in REQUIRED:
        entry = screenshots[name]
        if entry.get("filename") != name + ".png":
            raise ValueError("Unexpected screenshot path in client evidence.")
        data = (evidence / entry["filename"]).read_bytes()
        if not (1000 <= len(data) <= 4_000_000) or data[:8] != b"\x89PNG\r\n\x1a\n":
            raise ValueError("Missing or invalid client screenshot.")
        if hashlib.sha256(data).hexdigest() != entry.get("sha256"):
            raise ValueError("Client screenshot does not match its recorded hash.")
        width, height = struct.unpack(">II", data[16:24])
        if (width, height) != (entry.get("width"), entry.get("height")) or width < 640 or height < 360 or entry.get("sampled_colors", 0) <= 32:
            raise ValueError("Blank or inconsistent framebuffer capture.")
    required_checks = {
        "unawakened command rejects assignment", "native skills synchronize before System unlock",
        "combat off cannot cast", "survival cast consumes native mana",
        "cooldown repeat does not spend twice", "insufficient mana cannot create a cast",
        "second skill page synchronized", "shortcut moves to supported ground",
        "mantle buffs actual player attributes", "arc damages native-valid target",
        "family change clears mantle", "real damage event credits guard energy",
        "kinetic release damages target and spends charge",
        "family and native progress survive actual reconnect", "clean singleplayer shutdown",
        "phase native movement crosses solid wall", "phase restores native collision and gravity", "phase client collision restores",
        "native NPC growth saved with native profile", "native NPC growth survives actual reconnect",
        "native NPC casts through existing combat AI", "native NPC beam damages target with native fatigue cost",
        "native NPC family and cooldown survive actual reconnect",
        "creation power draft reaches the real server", "open world settings through pause entry",
        "implemented power settings are editable", "unapplied settings never change the server",
        "stale settings response preserves the unsaved draft", "stale payload cannot overwrite current world settings",
        "explicit settings reload adopts current revision", "owner payload commits the displayed world settings",
        "world power settings survive actual reconnect",
        "actual native NPC guard earns Kinetic energy", "native NPC Kinetic AI spends charge and native fatigue",
        "native NPC Kinetic wave rendered screenshot", "native Kinetic state saved without transient charge",
        "native Kinetic family and cooldown survive actual reconnect",
    }
    if not required_checks.issubset(result.get("checks", [])):
        raise ValueError("Rendered client evidence is missing a required behavior check.")
    if result.get("compatibility_mods") != {"epicfight": True, "wom": True}:
        raise ValueError("Compatibility evidence requires Epic Fight and Weapons of Miracles loaded together.")
    beam=result.get("observed_beam_geometry", {})
    direction=beam.get("direction", [])
    if (not 0 < beam.get("length", 0) <= 64 or len(direction) != 3
            or any(type(v) not in (int, float) or not math.isfinite(v) for v in direction)
            or abs(sum(v*v for v in direction)-1) > .001):
        raise ValueError("Missing bounded synchronized beam geometry.")
    npc = result.get("npc_combat", {})
    capture = screenshots["npc_gaster_blaster"]
    try:
        caster_id, construct_id = (str(UUID(npc.get(key, "")))
                                   for key in ("caster_entity_uuid", "construct_uuid"))
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing actual native NPC cast identity.") from error
    before, after = npc.get("target_health_before"), npc.get("target_health_after")
    fatigue_before, fatigue_after = npc.get("native_fatigue_before"), npc.get("native_fatigue_after")
    beam_length, charge_ticks = capture.get("beam_length"), capture.get("charge_ticks")
    if (npc.get("family") != "sans" or npc.get("ability") != "gaster_blaster"
            or npc.get("normal_native_tick") is not True or caster_id == construct_id
            or type(npc.get("native_skill_uses")) is not int or npc["native_skill_uses"] != 1
            or type(fatigue_before) is not int or type(fatigue_after) is not int
            or not 0 <= fatigue_before < fatigue_after <= 100
            or any(type(value) not in (int, float) or not math.isfinite(value) for value in (before, after))
            or not 0 <= after < before
            or capture.get("actor") != "managed_native_npc"
            or capture.get("construct_kind") != 2 or type(charge_ticks) is not int
            or not 1 <= charge_ticks <= 1200 or capture.get("construct_age", 0) < charge_ticks
            or type(beam_length) not in (int, float) or not math.isfinite(beam_length)
            or not 0 < beam_length <= 64
            or capture.get("construct_uuid") != construct_id):
        raise ValueError("Missing native NPC damage, resource cost, or matching rendered cast evidence.")
    kinetic = result.get("npc_kinetic", {})
    wave = screenshots["npc_kinetic_release"]
    try:
        kinetic_ids = [str(UUID(kinetic.get(key, ""))) for key in ("caster_entity_uuid", "target_entity_uuid", "effect_uuid")]
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing actual native Kinetic NPC identities.") from error
    kinetic_flags = ("actual_damage_event", "guard_event_canceled", "normal_native_tick",
                     "transient_charge_cleared", "save_rejoin_verified")
    measurements = [kinetic.get(key) for key in ("incoming_damage", "blocked_damage", "guard_health_before",
                    "guard_health_after", "energy_before", "energy_after_guard", "energy_after_release",
                    "target_health_before", "target_health_after")]
    deadlines = [kinetic.get(key) for key in ("guard_game_tick", "cast_game_tick", "ability_ready_at", "global_ready_at")]
    fatigue = [kinetic.get(key) for key in ("native_fatigue_before", "native_fatigue_after")]
    if (kinetic.get("family") != "kinetic" or kinetic.get("ability") != "kinetic_release"
            or kinetic.get("guard_source") != "slr_hunter_ai_block" or len(set(kinetic_ids)) != 3
            or any(kinetic.get(flag) is not True for flag in kinetic_flags)
            or any(type(value) not in (int, float) or not math.isfinite(value) for value in measurements)
            or any(type(value) is not int or value < 0 for value in deadlines)
            or any(type(value) is not int for value in fatigue)
            or type(kinetic.get("native_skill_uses")) is not int or kinetic["native_skill_uses"] != 1
            or type(kinetic.get("defense_cooldown_after_guard")) is not int
            or not 0 < kinetic["defense_cooldown_after_guard"] <= 26):
        raise ValueError("Missing native Kinetic NPC guard, cost, damage, or persistence evidence.")
    incoming, blocked, health_before, health_after, empty, earned, spent, target_before, target_after = measurements
    guard_tick, cast_tick, ability_ready, global_ready = deadlines
    if (not 0 < blocked <= incoming or not 0 < health_before == health_after
            or empty != 0 or not math.isclose(earned, min(40, blocked * .5), rel_tol=1e-6, abs_tol=1e-4)
            or earned < 1 or spent != 0 or not 0 <= target_after < target_before
            or not 0 <= fatigue[0] < fatigue[1] <= 100
            or not guard_tick <= cast_tick < min(ability_ready, global_ready)):
        raise ValueError("Native Kinetic NPC evidence must earn real guard charge and spend it with native resources.")
    age, life, radius = wave.get("effect_age"), wave.get("effect_lifetime"), wave.get("effect_radius")
    if (wave.get("actor") != "managed_native_npc" or wave.get("construct_kind") != -3
            or wave.get("effect_uuid") != kinetic_ids[2] or wave.get("effect_style") != 1
            or type(age) is not int or type(life) is not int or not 2 <= age <= 8 or not age < life <= 40
            or type(radius) not in (int, float) or not math.isfinite(radius) or not 0 < radius <= 5.5):
        raise ValueError("Native Kinetic NPC frame must show the matching live synchronized wave.")
    settings = result.get("world_settings", {})
    flags = ("creation_handoff", "owner_authorized", "implemented_editable", "stale_rejected",
             "draft_preserved", "owner_packet_apply", "save_rejoin_verified",
             "selected_start_applied", "unique_owner_claim", "unique_competitor_rejected")
    revisions = [settings.get(name) for name in ("base_revision", "conflict_revision", "applied_revision", "saved_revision", "reconnected_revision")]
    if (any(settings.get(flag) is not True for flag in flags)
            or settings.get("pages") != ["AVAILABILITY", "AWAKENING", "MASTERY"]
            or settings.get("creation_mastery_mode") != "RESTRICTED"
            or settings.get("applied_mastery_mode") != "BALANCED"
            or settings.get("creation_start_family") != "sans"
            or any(type(value) is not int or value < 0 for value in revisions)
            or not revisions[0] < revisions[1] < revisions[2] <= revisions[3] <= revisions[4]):
        raise ValueError("Missing authoritative world settings, conflict, or save/rejoin evidence.")
    for name, page in SETTINGS_PAGES.items():
        capture = screenshots[name]
        if (capture.get("screen") != "huntersgates_settings" or capture.get("page") != page
                or capture.get("creation") is not (name == "settings_creation")
                or capture.get("construct_kind") != -2):
            raise ValueError("World settings evidence must capture each actual native screen page.")
    if (screenshots["settings_creation"].get("result_status") != "draft_applied"
            or screenshots["settings_conflict"].get("result_status") != "conflict"):
        raise ValueError("World settings frames are missing the committed creation draft or rejected stale edit.")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--collect-only", action="store_true")
    args = parser.parse_args()
    collect()
    if not args.collect_only:
        result = verify()
        print(f"Rendered client passed {len(result['checks'])} steps; {len(GALLERY)+len(LEGACY)} abilities and every firing beam, native NPC casts, settings and reconnect have current frame evidence.")


if __name__ == "__main__":
    main()
