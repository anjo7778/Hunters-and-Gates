"""The client gate must reject stale evidence, incomplete runs, and changed images."""
from pathlib import Path
from copy import deepcopy
import hashlib
import json
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_client_smoke as client


def png_fixture():
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\0" + bytes((x * 17 + y * 31) % 256 for x in range(640 * 3)) for y in range(360))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b"")


class ClientEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.evidence = self.root / "evidence"
        self.evidence.mkdir()
        data = png_fixture()
        self.result = {"schema": 1, "status": "passed", "source_commit": "abc123", "world_frames": 300,
            "catalog_sha256":client.CATALOG_SHA,
            "compatibility_mods": {"epicfight": True, "wom": True}, "observed_beam_geometry": {"length": 24, "direction": [0, 0, 1]},
            "observed_render_types": [0, 1, 2, 3, 4], "family_native_casts":list(client.GALLERY),
            "family_gameplay":{key:{"mana_before":1000,"mana_after":900,"evolution_eligible":True,"base_scale":1} for key in client.GALLERY},
            "family_native_models":{key:[s["entity"] for s in a["operators"] if s["type"]=="summon"] for key,a in client.GALLERY.items()},
            "family_render_audit":{key:[a["family"]+":effect_4",a["family"]+":beam_firing"] for key,a in client.GALLERY.items()}, "screenshots": {}, "checks": [
                "unawakened command rejects assignment", "native skills synchronize before System unlock",
                "combat off cannot cast", "survival cast consumes native mana", "cooldown repeat does not spend twice",
                "insufficient mana cannot create a cast", "second skill page synchronized", "shortcut moves to supported ground",
                "mantle buffs actual player attributes", "arc damages native-valid target", "family change clears mantle",
                "real damage event credits guard energy", "kinetic release damages target and spends charge",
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
                "native Kinetic family and cooldown survive actual reconnect"],
            "world_settings": {"creation_handoff": True, "owner_authorized": True, "implemented_editable": True,
                "stale_rejected": True, "draft_preserved": True, "owner_packet_apply": True, "save_rejoin_verified": True,
                "selected_start_applied": True, "unique_owner_claim": True, "unique_competitor_rejected": True,
                "pages": ["AVAILABILITY", "AWAKENING", "MASTERY"], "creation_mastery_mode": "RESTRICTED",
                "applied_mastery_mode": "BALANCED", "creation_start_family": "sans", "base_revision": 1,
                "conflict_revision": 2, "applied_revision": 3, "saved_revision": 8, "reconnected_revision": 8},
            "npc_combat": {"family": "sans", "ability": "gaster_blaster", "normal_native_tick": True,
                "caster_entity_uuid": "11111111-1111-4111-8111-111111111111",
                "construct_uuid": "22222222-2222-4222-8222-222222222222",
                "native_fatigue_before": 0, "native_fatigue_after": 18, "native_skill_uses": 1,
                "target_health_before": 200, "target_health_after": 180},
            "npc_kinetic": {"family": "kinetic", "ability": "kinetic_release", "guard_source": "slr_hunter_ai_block",
                "actual_damage_event": True, "guard_event_canceled": True, "normal_native_tick": True,
                "transient_charge_cleared": True, "save_rejoin_verified": True,
                "caster_entity_uuid": "33333333-3333-4333-8333-333333333333",
                "target_entity_uuid": "44444444-4444-4444-8444-444444444444",
                "effect_uuid": "55555555-5555-4555-8555-555555555555",
                "incoming_damage": 12, "blocked_damage": 12, "guard_health_before": 100, "guard_health_after": 100,
                "energy_before": 0, "energy_after_guard": 6, "energy_after_release": 0,
                "defense_cooldown_after_guard": 24, "guard_game_tick": 100, "cast_game_tick": 101,
                "native_fatigue_before": 0, "native_fatigue_after": 10, "native_skill_uses": 1,
                "target_health_before": 200, "target_health_after": 193.1, "ability_ready_at": 201, "global_ready_at": 211}}
        for name in client.REQUIRED:
            (self.evidence / (name + ".png")).write_bytes(data)
            self.result["screenshots"][name] = {"filename": name + ".png", "width": 640, "height": 360,
                "client_actor_scale":2 if name in {"family_titan_1","family_titan_authority"} else 1,
                "sampled_colors": 120, "sha256": hashlib.sha256(data).hexdigest()}
        self.result["screenshots"]["npc_gaster_blaster"].update({"actor": "managed_native_npc",
            "construct_kind": 2, "construct_age": 26, "charge_ticks": 24, "beam_length": 24,
            "construct_uuid": self.result["npc_combat"]["construct_uuid"]})
        self.result["screenshots"]["npc_kinetic_release"].update({"actor": "managed_native_npc", "construct_kind": -3,
            "effect_uuid": self.result["npc_kinetic"]["effect_uuid"], "effect_style": 1,
            "effect_age": 3, "effect_lifetime": 12, "effect_radius": 5.5})
        for name, page in client.SETTINGS_PAGES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_settings", "page": page,
                "creation": name == "settings_creation", "construct_kind": -2,
                "result_status": "draft_applied" if name == "settings_creation" else "conflict" if name == "settings_conflict" else "loaded"})
        self.save()

    def save(self):
        (self.evidence / "result.json").write_text(json.dumps(self.result), encoding="utf-8")

    def test_current_complete_evidence_passes_but_wrong_source_fails(self):
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")
        with self.assertRaisesRegex(ValueError, "current source"):
            client.verify(self.evidence, "different")

    def test_failed_or_incomplete_run_cannot_pass(self):
        for status in ("running", "failed", "not_run"):
            self.result["status"] = status
            self.save()
            with self.assertRaises(ValueError):
                client.verify(self.evidence, "abc123")
        self.result["status"] = "passed"
        self.result["checks"].remove("family and native progress survive actual reconnect")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")

    def test_missing_render_type_or_beam_is_rejected(self):
        self.result["observed_render_types"] = [0, 1]
        self.save()
        with self.assertRaisesRegex(ValueError, "construct models"):
            client.verify(self.evidence, "abc123")
        self.result["observed_render_types"] = [0, 1, 2, 3, 4]
        del self.result["screenshots"]["gaster_beam"]
        self.save()
        with self.assertRaisesRegex(ValueError, "beam"):
            client.verify(self.evidence, "abc123")

    def test_altered_image_and_unexpected_path_are_rejected(self):
        path = self.evidence / "gaster_blaster.png"
        path.write_bytes(path.read_bytes() + b"changed")
        with self.assertRaisesRegex(ValueError, "hash"):
            client.verify(self.evidence, "abc123")
        self.result["screenshots"]["gaster_blaster"]["filename"] = "../outside.png"
        self.save()
        with self.assertRaisesRegex(ValueError, "path"):
            client.verify(self.evidence, "abc123")

    def test_catalogue_entries_and_cooldowns_are_not_render_evidence(self):
        key=next(iter(client.GALLERY))
        del self.result["family_render_audit"][key];self.save()
        with self.assertRaisesRegex(ValueError,"production renderer"):client.verify(self.evidence,"abc123")
        self.result["family_render_audit"][key]=[client.GALLERY[key]["family"]+":effect_4"]
        self.result["family_native_casts"].remove(key);self.save()
        with self.assertRaisesRegex(ValueError,"native skill"):client.verify(self.evidence,"abc123")

    def test_no_effect_cast_and_sigil_without_summon_are_rejected(self):
        key=next(iter(client.GALLERY));self.result["family_gameplay"][key]["mana_after"]=1000;self.save()
        with self.assertRaisesRegex(ValueError,"accepted gameplay"):client.verify(self.evidence,"abc123")
        self.result["family_gameplay"][key]["mana_after"]=900
        summon=next(key for key,a in client.GALLERY.items() if any(s["type"]=="summon" for s in a["operators"]))
        del self.result["family_native_models"][summon];self.save()
        with self.assertRaisesRegex(ValueError,"summon model"):client.verify(self.evidence,"abc123")

    def test_transformation_requires_actual_client_scale(self):
        self.result["screenshots"]["family_titan_1"]["client_actor_scale"]=1;self.save()
        with self.assertRaisesRegex(ValueError,"transformation scale"):client.verify(self.evidence,"abc123")

    def test_diagnostics_are_bounded_and_scrubbed(self):
        logs = self.root / "logs"
        logs.mkdir()
        (logs / "latest.log").write_text("old line\n" * 50000 + "access_token=secret-value --accessToken, game-token admin@example.com 127.0.0.1\n")
        (self.root / "accounts.json").write_text("never copy this")
        client.collect(self.root, self.evidence)
        diagnostic = self.evidence / "diagnostic-latest.log.txt"
        text = diagnostic.read_text()
        self.assertLessEqual(diagnostic.stat().st_size, 270000)
        self.assertNotIn("secret-value", text)
        self.assertNotIn("game-token", text)
        self.assertNotIn("admin@example.com", text)
        self.assertNotIn("127.0.0.1", text)
        self.assertFalse((self.evidence / "accounts.json").exists())

    def test_missing_compatibility_mod_or_invalid_beam_cannot_pass(self):
        self.result["compatibility_mods"]["wom"]=False;self.save()
        with self.assertRaisesRegex(ValueError,"Weapons of Miracles"):client.verify(self.evidence,"abc123")
        self.result["compatibility_mods"]["wom"]=True
        self.result["observed_beam_geometry"]["direction"]=[float("nan"),0,1];self.save()
        with self.assertRaisesRegex(ValueError,"beam geometry"):client.verify(self.evidence,"abc123")

    def test_npc_capture_requires_damage_cost_and_matching_server_construct(self):
        original = deepcopy(self.result)
        for field, value in (("native_fatigue_after", 0), ("native_skill_uses", 2),
                             ("target_health_after", 200), ("normal_native_tick", False)):
            self.result = deepcopy(original)
            self.result["npc_combat"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "NPC"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        self.result["screenshots"]["npc_gaster_blaster"]["construct_uuid"] = original["npc_combat"]["caster_entity_uuid"]
        self.save()
        with self.assertRaisesRegex(ValueError, "NPC"):
            client.verify(self.evidence, "abc123")
        for field, value in (("construct_age", 8), ("beam_length", 0)):
            self.result = deepcopy(original)
            self.result["screenshots"]["npc_gaster_blaster"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "NPC"):
                client.verify(self.evidence, "abc123")


    def test_kinetic_npc_requires_real_guard_charge_cost_and_native_cooldowns(self):
        original = deepcopy(self.result)
        for field, value in (("actual_damage_event", False), ("guard_event_canceled", False),
                             ("guard_source", "damage_canceled"), ("normal_native_tick", False),
                             ("energy_before", 1), ("energy_after_guard", 40), ("energy_after_release", 1),
                             ("blocked_damage", float("nan")), ("guard_health_after", 99),
                             ("defense_cooldown_after_guard", 0), ("native_fatigue_after", 0),
                             ("native_skill_uses", 2), ("target_health_after", 200),
                             ("ability_ready_at", 101), ("global_ready_at", 101),
                             ("transient_charge_cleared", False), ("save_rejoin_verified", False)):
            self.result = deepcopy(original)
            self.result["npc_kinetic"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Kinetic NPC"):
                client.verify(self.evidence, "abc123")

    def test_kinetic_npc_frame_must_match_an_owned_live_wave(self):
        original = deepcopy(self.result)
        for field, value in (("effect_uuid", original["npc_kinetic"]["caster_entity_uuid"]),
                             ("effect_style", 0), ("effect_age", 0), ("effect_age", 12),
                             ("effect_lifetime", 3), ("effect_radius", 6), ("effect_radius", float("nan"))):
            self.result = deepcopy(original)
            self.result["screenshots"]["npc_kinetic_release"][field] = value
            self.save()
            with self.subTest(field=field, value=value), self.assertRaisesRegex(ValueError, "Kinetic NPC"):
                client.verify(self.evidence, "abc123")

    def test_world_settings_require_authority_conflict_and_persistence(self):
        original = deepcopy(self.result)
        for field, value in (("creation_handoff", False), ("owner_packet_apply", False),
                             ("draft_preserved", False), ("selected_start_applied", False),
                             ("unique_owner_claim", False), ("unique_competitor_rejected", False),
                             ("reconnected_revision", 1), ("pages", ["AVAILABILITY"])):
            self.result = deepcopy(original)
            self.result["world_settings"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "world settings"):
                client.verify(self.evidence, "abc123")

    def test_world_settings_frames_must_show_real_pages_and_conflict(self):
        original = deepcopy(self.result)
        for name, field, value in (("settings_creation", "creation", False),
                                   ("settings_mastery", "page", "AVAILABILITY"),
                                   ("settings_conflict", "result_status", "applied")):
            self.result = deepcopy(original)
            self.result["screenshots"][name][field] = value
            self.save()
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "World settings"):
                client.verify(self.evidence, "abc123")


if __name__ == "__main__":
    unittest.main()
