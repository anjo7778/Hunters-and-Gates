"""Adversarial reader fixtures are synthetic; they are never rendered-game evidence."""
from contextlib import redirect_stdout
from copy import deepcopy
import hashlib
import io
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import alpha1_profile
import verify_alpha1_rendered as reader


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)


def framebuffer(index, *, width=1280, height=720, blank=False, hud_only=False):
    """Original synthetic pixels; no external PNG or Minecraft output is reused."""
    row = bytes(channel for x in range(width) for channel in (
        (x * 17 + index) % 256, (x * 5 + index * 11) % 256, (x * 3 + index * 7) % 256))
    if blank:
        row = bytes((10, 20, 30)) * width
    rows = []
    colors = set()
    for y in range(height):
        shift = (y * 3) % len(row)
        actual = row[shift:] + row[:shift]
        if hud_only and y >= 170:
            actual = bytes((170, 195, 235)) * width
        rows.append(b"\0" + actual)
        if y % 11 == 0:
            colors.update(actual[x * 3:(x + 1) * 3] for x in range(0, width, 11))
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
           + chunk(b"tEXt", b"Comment\0" + b"synthetic reader negative-control image; " * 40)
           + chunk(b"IDAT", zlib.compress(b"".join(rows))) + chunk(b"IEND", b""))
    return png, len(colors)


class Alpha1RenderedEvidenceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.images = {name: framebuffer(index + 1) for index, name in enumerate(reader.FRAMES)}
        cls.pins = alpha1_profile.runtime_pins(reader.ROOT)

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.base = Path(self.temp.name)
        self.root = self.base / "alpha1-client"
        self.run = str(uuid.uuid4())
        self.directory = self.root / self.run
        self.evidence = self.directory / "alpha1-client-evidence"
        self.evidence.mkdir(parents=True)
        (self.directory / "logs").mkdir()
        self.source = "a" * 40
        self.marker = self.directory / "alpha1-client.marker"
        self.marker.write_text(self.run + "\n", encoding="utf-8")
        self.result_file = self.evidence / "result.json"
        self.runtime_file = self.directory / "alpha1-runtime-inputs.json"
        self.log_file = self.directory / "logs/latest.log"
        self.runtime = {
            "profile": reader.PROFILE, "source_commit": self.source,
            "production_configuration": "profiles/alpha1-awakening/overrides",
            "game_test_profile": reader.PROFILE + "-pack-cities-no-transport-society-legacy-city-provider-food-mods-currency-mod-preserve-baseline-no-tacz",
            "runtime_artifacts": [pin["filename"] for pin in self.pins],
            "third_party": [{key: pin[key] for key in ("filename", "sha256", "size")} for pin in self.pins],
        }
        self.write(self.runtime_file, self.runtime)
        facilities = {
            reader.HUBS[0]: ("ASSOCIATION", [100, 65, 100]), reader.HUBS[1]: ("ASSOCIATION", [420, 65, 420]),
            reader.SHOP: ("SHOP", [140, 65, 100]), reader.WORKSHOP: ("WORKSHOP", [160, 65, 100]),
        }
        observations = {
            "native_animation_cache": {
                "schema": 1, "method": "actual FileLoader contents and existing GeckoLib cache",
                "sololeveling_version": "1.3.3", "geckolib_version": "4.9.5",
                "resources": [{**deepcopy(row),
                               "cached_sequence_names": row["source_sequence_names"][:],
                               **{key: True for key in reader.ANIMATION_COMPARISONS}}
                              for row in reader.ANIMATION_RESOURCES],
                "control": {"id": reader.ANIMATION_DONOR, "source_sha256": reader.ANIMATION_DONOR_SHA,
                            "loaded_sha256": reader.ANIMATION_DONOR_SHA,
                            "cached_sequence_names": [name for name in reader.ANIMATION_RESOURCES[0]["source_sequence_names"] if name != "flyattack"],
                            "native_cache_equal": True, "resource_unchanged": True},
                "fixture_cache_writes": 0, "fixture_resource_writes": 0, "combat_visual_acceptance": "not_claimed",
            },
            "world": {"seed": 9, "preset": "minecraft:normal", "country_count": 1, "country_size": 1024,
                      "regional_sites": 1, "planned_facilities": 24, "plan_fingerprint": "c" * 64,
                      "spawn": [100, 65, 100], "commands": False},
            "original_private_gold": 0.0,
            "initial_hud_settled": {"gui_tick_started": 100, "gui_tick_observed": 340, "waited_gui_ticks": 240,
                                    "title_ticks_remaining": 0, "overlay_ticks_remaining": 0,
                                    "youngest_chat_age_ticks": 220, "retained_chat_messages": 3,
                                    "queued_chat_messages": 0, "native_ui_cleared": False, "hide_gui": False},
            "evaluation": {"session": str(uuid.uuid4()), "phase": 8, "station": [100, 65, 96],
                           "acceptance": "native contact hold and accepted original result",
                           "observed_phases": ["BOOT", "CONTACT", "SCAN", "CLASS_REVEAL", "RANK_REVEAL", "DECISION", "COMPLETE"]},
            "equipment": {"item": "minecraft:iron_sword", "count": 1,
                          "source": "native 3x3 recipe from purchased finite materials", "native_hunter_drop_progression": "not_claimed"},
            "food": {"item": "minecraft:bread", "paid_quantity": 1, "remaining": 0, "hunger_after": 13,
                     "saturation_after": 6.0, "input_hunger": 8},
            "native_warp_cost_policy": {"configuration": "production Alpha disables Waystone costs",
                                        "fixture_xp_grant": 0, "native_xp_before": {"level": 0, "total": 0, "progress": 0.0}},
            "reopen_native_item_components_equal": True,
            "reopen_onboarding_identity_equal": True,
        }
        player = str(uuid.uuid4())
        before = {"native_class": 0, "native_rank": 0, "level": 1.0, "xp": 0.0, "private_gold": 0.0,
                  "public_credits": 0, "native_xp": {"level": 0, "total": 0, "progress": 0.0}, "system": False, "job": 0.0,
                  "initial_complete": False, "rewards_applied": False, "hunter_id_count": 0, "hunter_id_holder": "",
                  "license_count": 0, "license_holder": "", "registered": False, "registered_rank": "", "inventory": {}}
        evaluated = deepcopy(before)
        evaluated.update(native_class=3, native_rank=1, initial_complete=True, rewards_applied=True,
                         hunter_id_count=1, hunter_id_holder=player,
                         inventory={"sololeveling:hunter_id": 1, "sololeveling:fighter_starterpack": 1})
        registered = deepcopy(evaluated)
        registered.update(registered=True, registered_rank="E", license_count=1, license_holder=player)
        registered["inventory"]["huntersgates:hunter_license"] = 1
        observations["onboarding"] = {"player": player, "before": before, "after_evaluation": evaluated, "after_registration": registered,
            "method": "native evaluator mouse hold and buttons; generated Association row controls",
            "fixture_inputs_before": 0, "relocations_before": 0, "explicit_chunk_requests_before": 0, "session_retired": True}
        for name, (kind, at) in facilities.items():
            observations["facility_" + name] = {"kind": kind, "entrance": at, "terminal": [at[0] + 3, at[1], at[2]],
                                                "construction_complete": True, "native_counter": True}
        waystones = {hub: str(uuid.uuid4()) for hub in reader.HUBS}
        for index, hub in enumerate(reader.HUBS):
            observations["discovery_" + str(index)] = {"facility": hub, "native_id": waystones[hub],
                "method": "native client useItemOn block interaction", "api_activation": False}
            at = facilities[hub][1]
            base = [at[0] - 3, at[1], at[2]]
            owner = reader._hub_owner(observations["world"]["plan_fingerprint"], hub)
            observations["native_hub_" + hub] = {
                "native_id": waystones[hub], "lower_native_id": waystones[hub], "upper_native_id": waystones[hub],
                "owner": owner, "lower_owner": owner, "upper_owner": owner, "expected_owner": owner,
                "dimension": "minecraft:overworld", "base": base,
                "anchor": [base[0], base[1] + index, base[2]],
                "lower_block": "waystones:waystone", "upper_block": "waystones:waystone",
                "lower_half": "lower", "upper_half": "upper",
            }
            observations["first_warp" if index == 0 else "reopened_warp"] = {
                "native_id": waystones[hub], "position": [at[0] - 3, at[1], at[2]], "experience_level": 0,
                "experience_unchanged": True, "method": "native discovered Waystone menu"}
        inputs = [{"kind": "test_public_funding", "amount": 1000, "before": 0, "after": 1000, "earned": False}]
        last = [100, 65, 100]
        relocations = [
            ("shop", facilities[reader.SHOP][1]), ("workshop", facilities[reader.WORKSHOP][1]),
            ("native crafting interaction", [164, 65, 100]), ("first Association discovery", facilities[reader.HUBS[0]][1]),
            ("second Association discovery", facilities[reader.HUBS[1]][1]),
        ]
        for reason, at in relocations:
            inputs.append({"kind": "test_observation_relocation", "reason": reason, "from": last, "to": at,
                           "natural_exploration": False})
            last = at
        inputs.append({"kind": "test_hunger_input", "before": 20, "after": 8, "saturation_after": 0, "natural_depletion": False})
        transactions, wallet = [], 1000
        for facility, item, price, stock in ((reader.SHOP, "bread", 4, 8), (reader.WORKSHOP, "iron_ingot", 24, 9),
                                            (reader.WORKSHOP, "iron_ingot", 24, 8), (reader.WORKSHOP, "stick", 2, 16)):
            transactions.append({"facility": facility, "item": "minecraft:" + item, "quantity": 1, "price": price,
                                 "stock_before": stock, "stock_after": stock - 1, "wallet_before": wallet, "wallet_after": wallet - price})
            wallet -= price
        snapshot = {"public_credits": wallet, "inventory": {**registered["inventory"], "minecraft:iron_sword": 1}, "food": 13, "saturation": 6.0,
                    "experience_level": 0, "experience_total": 0, "experience_progress": 0.0}
        observations["before_save"], observations["after_reopen"] = deepcopy(snapshot), deepcopy(snapshot)
        captures = {}
        for index, name in enumerate(reader.FRAMES):
            png, colors = self.images[name]
            (self.evidence / (name + ".png")).write_bytes(png)
            captures[name] = {"filename": name + ".png", "width": 1280, "height": 720,
                              "sha256": hashlib.sha256(png).hexdigest(), "sampled_colors": colors,
                              "render_frame": (index + 1) * 100, "world_frame": index * 50, "screen": reader.SCREENS[name]}
            if index:
                captures[name]["actual_player_position"] = [100, 65, 100]
        captures["10-waystone-arrival"]["actual_player_position"] = observations["first_warp"]["position"][:]
        captures["12-reopened"]["actual_player_position"] = observations["reopened_warp"]["position"][:]
        self.report = {
            "schema": 1, "kind": "alpha1_rendered_settlement_components_v1", "status": "passed",
            "source_commit": self.source, "run_id": self.run, "recorded_at": "2026-12-10T12:00:00Z",
            "world_folder": "alpha1-settlements-" + self.run, "natural_progression": "not_claimed",
            "human_visual_acceptance": "pending", "scope": "Synthetic controlled reader fixture; never a native game run",
            "fixture_inputs": inputs, "observations": observations, "transactions": transactions,
            "required_attestations": list(reader.ATTESTATIONS), "attestations": dict.fromkeys(reader.ATTESTATIONS, True),
            "required_frames": list(reader.FRAMES), "screenshots": captures, "checks": list(reader.CHECKPOINTS),
            "relocations": 5, "relocation_limit": 12, "explicit_chunk_requests": 5, "explicit_chunk_limit": 12,
            "native_waystone_ids": waystones, "versions": dict(reader.VERSIONS),
        }
        self.log = f"[Render thread/INFO]: HUNTERS_GATES_ALPHA1_CLIENT_PASSED: {len(reader.CHECKPOINTS)} checks, 12 frames\n"
        self.log_file.write_text(self.log, encoding="utf-8")
        self.save()

    @staticmethod
    def write(path, document):
        path.write_text(json.dumps(document), encoding="utf-8")

    def save(self):
        self.write(self.result_file, self.report)

    def verify(self):
        return reader.verify(self.directory, self.source)

    def reject_changes(self, changes):
        original = deepcopy(self.report)
        for label, change in changes:
            with self.subTest(label=label):
                self.report = deepcopy(original)
                change(self.report)
                self.save()
                with self.assertRaises(ValueError):
                    self.verify()
        self.report = original
        self.save()

    def test_success_decodes_twelve_actual_pngs_and_remains_component_only(self):
        result = self.verify()
        self.assertEqual((result["frames"], result["attestations"], result["native_purchases"], result["native_waystones"]), (12, 16, 4, 2))
        self.assertFalse(result["qualification"])
        self.assertFalse(result["release_ready"])
        self.assertEqual(result["natural_progression"], "not_claimed")
        self.assertEqual(result["human_visual_acceptance"], "pending")
        self.assertEqual(len(result["original_evidence"]), 16)
        for item in result["original_evidence"]:
            self.assertRegex(item["sha256"], r"^[a-f0-9]{64}$")
            self.assertGreater(item["size"], 0)

    def test_foreign_sources_runs_worlds_versions_and_claimed_acceptance_are_rejected(self):
        changes = [(key, lambda report, k=key, v=value: report.update({k: v})) for key, value in (
            ("source_commit", "b" * 40), ("run_id", str(uuid.uuid4())), ("world_folder", "an-old-save"),
            ("schema", True), ("kind", "legacy_rendered_pass"), ("natural_progression", "passed"),
            ("human_visual_acceptance", "accepted"), ("recorded_at", "2026-12-10T12:00:00"),
            ("accepted", True), ("error", "previous native failure"), ("current_step", "waiting"))]
        changes.append(("provider version", lambda r: r["versions"].update(waystones="other")))
        self.reject_changes(changes)

    def test_running_failed_cancelled_timeout_and_missing_terminal_results_fail(self):
        self.reject_changes([(status, lambda r, value=status: r.update(status=value))
                             for status in ("running", "failed", "cancelled", "incomplete", "blocked", "timeout")])
        self.result_file.unlink()
        with self.assertRaises(ValueError): self.verify()

    def test_all_exact_attestations_and_both_required_inventories_are_mandatory(self):
        self.reject_changes([
            ("missing attestation", lambda r: r["attestations"].pop("clean_shutdown")),
            ("false attestation", lambda r: r["attestations"].update(native_menu_travel=False)),
            ("numeric boolean", lambda r: r["attestations"].update(native_menu_travel=1)),
            ("extra attestation", lambda r: r["attestations"].update(natural_survival=True)),
            ("missing declared key", lambda r: r["required_attestations"].pop()),
            ("repeated declared key", lambda r: r["required_attestations"].append("clean_shutdown")),
            ("changed frame order", lambda r: r["required_frames"].reverse()),
            ("missing screenshot", lambda r: r["screenshots"].pop("12-reopened")),
        ])

    def test_old_failed_terrain_seed_or_configuration_cannot_be_relabelled(self):
        self.reject_changes([(key, lambda r, k=key, v=value: r["observations"]["world"].update({k: v})) for key, value in (
            ("seed", 3), ("country_size", 2048), ("country_count", 2), ("regional_sites", 0), ("planned_facilities", 23),
            ("commands", True), ("commands", 0), ("preset", "minecraft:flat"), ("plan_fingerprint", "0" * 64))])
        with self.assertRaisesRegex(ValueError, "reviewed seed 9"):
            reader.verify(self.directory, self.source, 3)

    def test_generated_facility_and_native_evaluator_evidence_is_required(self):
        self.reject_changes([
            ("missing service", lambda r: r["observations"].pop("facility_" + reader.WORKSHOP)),
            ("unbuilt", lambda r: r["observations"]["facility_" + reader.SHOP].update(construction_complete=False)),
            ("counter", lambda r: r["observations"]["facility_" + reader.SHOP].update(native_counter=1)),
            ("wrong terminal", lambda r: r["observations"]["facility_" + reader.HUBS[0]].update(terminal=[100, 65, 100])),
            ("wrong spawn", lambda r: r["observations"]["world"].update(spawn=[800, 65, 800])),
            ("evaluator session", lambda r: r["observations"]["evaluation"].update(session="not-a-uuid")),
            ("evaluator placement", lambda r: r["observations"]["evaluation"].update(station=[100, 65, 100])),
            ("unearned acceptance", lambda r: r["observations"]["evaluation"].update(acceptance="natural passed")),
        ])

    def test_actual_animation_loader_and_existing_cache_are_mandatory(self):
        self.reject_changes([
            ("missing observation", lambda r: r["observations"].pop("native_animation_cache")),
            ("missing checkpoint", lambda r: r["checks"].remove("verify actual native animation resources and cache")),
            ("late checkpoint", lambda r: r["checks"].append(r["checks"].pop(0))),
            ("helper-only substitute", lambda r: r["observations"]["native_animation_cache"].update(method="production helper unit test")),
            ("wrong GeckoLib", lambda r: r["observations"]["native_animation_cache"].update(geckolib_version="4.9.2")),
            ("cache injected", lambda r: r["observations"]["native_animation_cache"].update(fixture_cache_writes=1)),
            ("resource replaced", lambda r: r["observations"]["native_animation_cache"].update(fixture_resource_writes=1)),
            ("numeric schema", lambda r: r["observations"]["native_animation_cache"].update(schema=True)),
            ("hidden visual claim", lambda r: r["observations"]["native_animation_cache"].update(combat_visual_acceptance="passed")),
            ("extra acceptance", lambda r: r["observations"]["native_animation_cache"].update(accepted=True)),
        ])

    def test_all_twenty_three_native_sequences_and_original_track_provenance_are_required(self):
        def resource(report, index=0):
            return report["observations"]["native_animation_cache"]["resources"][index]
        self.reject_changes([
            ("partial resource inventory", lambda r: r["observations"]["native_animation_cache"]["resources"].pop()),
            ("missing native sequence", lambda r: resource(r)["cached_sequence_names"].remove("attack")),
            ("missing lucid-only flyattack", lambda r: resource(r)["cached_sequence_names"].remove("flyattack")),
            ("missing necromancer sequence", lambda r: resource(r, 1)["cached_sequence_names"].remove("teleport")),
            ("duplicate native sequence", lambda r: resource(r)["cached_sequence_names"].append("attack")),
            ("changed source bytes", lambda r: resource(r).update(source_sha256="d" * 64)),
            ("changed loader bytes", lambda r: resource(r).update(loaded_sha256="d" * 64)),
            ("unhooked actual loader", lambda r: resource(r).update(loaded_sha256=resource(r)["source_sha256"])),
            ("replacement donor story", lambda r: resource(r).update(provenance="guessed native transforms")),
            ("invented necromancer coordinates", lambda r: resource(r, 1).update(restored_static_channels=9, omitted_static_channels=0)),
            ("omitted original keyed track", lambda r: resource(r).update(preserved_keyed_channels=214)),
            ("omitted original static track", lambda r: resource(r).update(preserved_channels=231)),
            ("numeric comparison", lambda r: resource(r).update(native_cache_equal=1)),
            ("missing comparison", lambda r: resource(r).pop("native_preserved_channels_equal")),
        ] + [(key, lambda r, k=key: resource(r).update({k: False})) for key in reader.ANIMATION_COMPARISONS])

    def test_unrelated_authored_donor_is_a_real_unchanged_native_control(self):
        def control(report):
            return report["observations"]["native_animation_cache"]["control"]
        self.reject_changes([
            ("missing native control", lambda r: r["observations"]["native_animation_cache"].pop("control")),
            ("modified donor", lambda r: control(r).update(loaded_sha256="d" * 64)),
            ("invented donor", lambda r: control(r).update(source_sha256="d" * 64)),
            ("donor cache incomplete", lambda r: control(r)["cached_sequence_names"].pop()),
            ("donor cache differs", lambda r: control(r).update(native_cache_equal=False)),
            ("numeric control boolean", lambda r: control(r).update(resource_unchanged=1)),
        ])

    def test_first_spawn_requires_complete_untouched_native_hud_timing(self):
        self.reject_changes([
            ("missing native HUD", lambda r: r["observations"].pop("initial_hud_settled")),
            ("missing native timer", lambda r: r["observations"]["initial_hud_settled"].pop("title_ticks_remaining")),
            ("unknown native field", lambda r: r["observations"]["initial_hud_settled"].update(accepted=True)),
            ("missing settling checkpoint", lambda r: r["checks"].remove("native startup announcements expired")),
        ])

    def test_first_spawn_rejects_unexpired_manipulated_or_inconsistent_hud(self):
        self.reject_changes([(field, lambda r, field=field, value=value: r["observations"]["initial_hud_settled"].update({field: value}))
                             for field, value in (
            ("gui_tick_started", -1), ("gui_tick_started", True), ("gui_tick_observed", 99),
            ("gui_tick_observed", 341), ("waited_gui_ticks", 239), ("waited_gui_ticks", 240.0),
            ("title_ticks_remaining", 1), ("overlay_ticks_remaining", 1), ("title_ticks_remaining", False),
            ("youngest_chat_age_ticks", 199), ("youngest_chat_age_ticks", -1),
            ("retained_chat_messages", 101), ("retained_chat_messages", 0), ("retained_chat_messages", True),
            ("queued_chat_messages", 1), ("native_ui_cleared", True), ("hide_gui", True), ("hide_gui", 0))])

    def test_first_spawn_accepts_an_original_empty_chat_history(self):
        self.report["observations"]["initial_hud_settled"].update(retained_chat_messages=0, youngest_chat_age_ticks=-1)
        self.save()
        self.assertFalse(self.verify()["release_ready"])

    def test_funding_relocations_hunger_and_no_xp_grant_are_explicit(self):
        self.reject_changes([
            ("XP input", lambda r: r["fixture_inputs"].append({"kind": "test_waystone_experience", "amount": 30})),
            ("hidden funding", lambda r: r["fixture_inputs"].pop(0)),
            ("earned claim", lambda r: r["fixture_inputs"][0].update(earned=True)),
            ("funding arithmetic", lambda r: r["fixture_inputs"][0].update(after=1001)),
            ("wrong input amount", lambda r: r["fixture_inputs"][0].update(amount=1001)),
            ("extra funding", lambda r: r["fixture_inputs"].insert(1, deepcopy(r["fixture_inputs"][0]))),
            ("natural relocation", lambda r: r["fixture_inputs"][1].update(natural_exploration=True)),
            ("wrong destination", lambda r: r["fixture_inputs"][1].update(to=[1000, 65, 1000])),
            ("hidden relocation", lambda r: r["fixture_inputs"].pop(1)),
            ("wrong order", lambda r: r["fixture_inputs"].reverse()),
            ("natural hunger", lambda r: r["fixture_inputs"][-1].update(natural_depletion=True)),
            ("hunger grant", lambda r: r["fixture_inputs"][-1].update(after=20)),
            ("chunk undercount", lambda r: r.update(explicit_chunk_requests=4)),
            ("relocation overrun", lambda r: r.update(relocations=13)),
            ("invented budget", lambda r: r.update(relocation_limit=13)),
        ])

    def test_original_onboarding_requires_real_initial_result_before_any_setup(self):
        self.reject_changes([
            ("missing onboarding", lambda r: r["observations"].pop("onboarding")),
            ("missing native phase", lambda r: r["observations"]["evaluation"]["observed_phases"].remove("SCAN")),
            ("pending result", lambda r: r["observations"]["evaluation"].update(phase=6)),
            ("wrong input path", lambda r: r["observations"]["onboarding"].update(method="assigned by fixture")),
            ("supplied funding", lambda r: r["observations"]["onboarding"].update(fixture_inputs_before=1)),
            ("supplied relocation", lambda r: r["observations"]["onboarding"].update(relocations_before=1)),
            ("supplied chunk", lambda r: r["observations"]["onboarding"].update(explicit_chunk_requests_before=True)),
            ("unretired session", lambda r: r["observations"]["onboarding"].update(session_retired=False)),
            ("already awakened", lambda r: r["observations"]["onboarding"]["before"].update(native_class=3)),
            ("already registered", lambda r: r["observations"]["onboarding"]["before"].update(registered=True)),
            ("unearned system", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(system=True)),
            ("unearned job", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(job=1)),
            ("unearned XP", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(xp=1.0)),
            ("unearned level", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(level=40.0)),
            ("private gold grant", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(private_gold=1.0)),
            ("public credit grant", lambda r: r["observations"]["onboarding"]["after_registration"].update(public_credits=1000)),
            ("missing reward marker", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(rewards_applied=False)),
            ("duplicate native ID", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(hunter_id_count=2)),
            ("foreign native ID", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(hunter_id_holder=str(uuid.uuid4()))),
            ("changed class", lambda r: r["observations"]["onboarding"]["after_registration"].update(native_class=2)),
            ("changed rank", lambda r: r["observations"]["onboarding"]["after_registration"].update(registered_rank="S")),
            ("foreign license", lambda r: r["observations"]["onboarding"]["after_registration"].update(license_holder=str(uuid.uuid4()))),
            ("missing license", lambda r: r["observations"]["onboarding"]["after_registration"].update(license_count=0)),
            ("early license", lambda r: r["observations"]["onboarding"]["after_evaluation"].update(license_count=1)),
            ("invented reward", lambda r: r["observations"]["onboarding"]["after_evaluation"]["inventory"].update({"minecraft:diamond": 1})),
            ("missing starter", lambda r: r["observations"]["onboarding"]["after_evaluation"]["inventory"].pop("sololeveling:fighter_starterpack")),
            ("lost reopening identity", lambda r: r["observations"].update(reopen_onboarding_identity_equal=False)),
            ("lost reopening card", lambda r: [r["observations"][name]["inventory"].pop("sololeveling:hunter_id") for name in ("before_save", "after_reopen")]),
        ])

    def test_original_assassin_reward_route_does_not_invent_a_starter_pack(self):
        for name in ("after_evaluation", "after_registration"):
            state = self.report["observations"]["onboarding"][name]
            state["native_class"] = 1
            state["inventory"].pop("sololeveling:fighter_starterpack")
        for name in ("before_save", "after_reopen"):
            self.report["observations"][name]["inventory"].pop("sololeveling:fighter_starterpack")
        self.save()
        self.assertFalse(self.verify()["natural_progression"] == "accepted")

    def test_four_purchase_identity_price_wallet_and_finite_stock_arithmetic(self):
        self.reject_changes([
            ("missing transaction", lambda r: r["transactions"].pop()),
            ("repeat transaction", lambda r: r["transactions"].append(deepcopy(r["transactions"][0]))),
            ("wrong item", lambda r: r["transactions"][0].update(item="minecraft:diamond")),
            ("wrong service", lambda r: r["transactions"][1].update(facility=reader.SHOP)),
            ("quantity", lambda r: r["transactions"][1].update(quantity=2)),
            ("numeric quantity", lambda r: r["transactions"][1].update(quantity=True)),
            ("free price", lambda r: r["transactions"][1].update(price=0)),
            ("negative price", lambda r: r["transactions"][1].update(price=-1)),
            ("wallet debit", lambda r: r["transactions"][1].update(wallet_after=973)),
            ("wallet chain", lambda r: r["transactions"][1].update(wallet_before=997)),
            ("stock decrement", lambda r: r["transactions"][1].update(stock_after=9)),
            ("reused material stock", lambda r: r["transactions"][2].update(stock_before=9, stock_after=8)),
        ])

    def test_save_reopen_conserves_inventory_wallet_food_and_all_native_xp_fields(self):
        changes = [(key, lambda r, k=key, v=value: r["observations"]["after_reopen"].update({k: v})) for key, value in (
            ("public_credits", 947), ("food", 14), ("saturation", 5.0), ("experience_level", 1),
            ("experience_total", 1), ("experience_progress", 0.5), ("inventory", {"minecraft:iron_sword": 2}))]
        changes += [
            ("native components", lambda r: r["observations"].update(reopen_native_item_components_equal=False)),
            ("changed equal wallets", lambda r: [r["observations"][k].update(public_credits=999) for k in ("before_save", "after_reopen")]),
            ("missing XP field", lambda r: r["observations"]["before_save"].pop("experience_total")),
            ("invented refunded material", lambda r: [r["observations"][k]["inventory"].update({"minecraft:iron_ingot": 2}) for k in ("before_save", "after_reopen")]),
        ]
        self.reject_changes(changes)

    def test_paid_recipe_and_actual_meal_cannot_be_replaced_with_grants(self):
        self.reject_changes([
            ("recipe claim", lambda r: r["observations"]["equipment"].update(source="fixture item grant")),
            ("different equipment", lambda r: r["observations"]["equipment"].update(item="minecraft:diamond_sword")),
            ("Hunter drop claim", lambda r: r["observations"]["equipment"].update(native_hunter_drop_progression="passed")),
            ("meal not consumed", lambda r: r["observations"]["food"].update(remaining=1)),
            ("no recovery", lambda r: r["observations"]["food"].update(hunger_after=8)),
            ("bad food", lambda r: r["observations"]["food"].update(hunger_after=21)),
        ])

    def test_both_original_waystone_identities_discovery_menu_arrival_and_free_xp(self):
        self.reject_changes([
            ("missing second ID", lambda r: r["native_waystone_ids"].pop(reader.HUBS[1])),
            ("same ID", lambda r: r["native_waystone_ids"].update({reader.HUBS[1]: r["native_waystone_ids"][reader.HUBS[0]]})),
            ("nil ID", lambda r: r["native_waystone_ids"].update({reader.HUBS[1]: str(uuid.UUID(int=0))})),
            ("activation API", lambda r: r["observations"]["discovery_0"].update(api_activation=True)),
            ("foreign discovered ID", lambda r: r["observations"]["discovery_0"].update(native_id=str(uuid.uuid4()))),
            ("foreign arrival", lambda r: r["observations"]["first_warp"].update(native_id=str(uuid.uuid4()))),
            ("remote arrival", lambda r: r["observations"]["first_warp"].update(position=[600, 65, 600])),
            ("XP budget", lambda r: r["observations"]["native_warp_cost_policy"].update(fixture_xp_grant=30)),
            ("XP changed", lambda r: r["observations"]["first_warp"].update(experience_unchanged=False)),
            ("first XP amount", lambda r: r["observations"]["first_warp"].update(experience_level=1)),
            ("reopen XP amount", lambda r: r["observations"]["reopened_warp"].update(experience_level=1)),
            ("menu bypass", lambda r: r["observations"]["reopened_warp"].update(method="fixture teleport")),
        ])

    def test_native_hubs_accept_either_actual_half_as_the_shared_row_anchor(self):
        for above in (0, 1):
            with self.subTest(above=above):
                for facility in reader.HUBS:
                    hub = self.report["observations"]["native_hub_" + facility]
                    base = hub["base"]
                    hub["anchor"] = [base[0], base[1] + above, base[2]]
                self.save()
                self.assertEqual(self.verify()["native_waystones"], 2)

    def test_native_hubs_require_exactly_two_complete_original_block_pair_proofs(self):
        key = "native_hub_" + reader.HUBS[0]
        self.reject_changes([
            ("missing first pair", lambda r: r["observations"].pop(key)),
            ("missing second pair", lambda r: r["observations"].pop("native_hub_" + reader.HUBS[1])),
            ("extra pair", lambda r: r["observations"].update({"native_hub_foreign": deepcopy(r["observations"][key])})),
            ("missing half proof", lambda r: r["observations"][key].pop("upper_native_id")),
            ("unknown proof field", lambda r: r["observations"][key].update(trusted=True)),
        ])

    def test_native_hub_identity_and_all_owner_fields_are_independently_bound(self):
        key = "native_hub_" + reader.HUBS[0]
        changes = [(field, lambda r, field=field: r["observations"][key].update({field: str(uuid.uuid4())}))
                   for field in ("native_id", "lower_native_id", "upper_native_id", "owner", "lower_owner", "upper_owner", "expected_owner")]
        changes.extend([
            ("other hub's identity", lambda r: r["observations"][key].update(upper_native_id=r["native_waystone_ids"][reader.HUBS[1]])),
            ("forged consistent owner", lambda r: r["observations"][key].update(dict.fromkeys(
                ("owner", "lower_owner", "upper_owner", "expected_owner"), str(uuid.uuid4())))),
            ("changed plan", lambda r: r["observations"]["world"].update(plan_fingerprint="d" * 64)),
        ])
        self.reject_changes(changes)

    def test_native_hub_geometry_blocks_and_half_properties_cannot_be_substituted(self):
        key = "native_hub_" + reader.HUBS[0]
        self.reject_changes([(field, lambda r, field=field, value=value: r["observations"][key].update({field: value}))
                             for field, value in (
            ("dimension", "minecraft:the_nether"), ("base", [100, 65, 100]),
            ("base", [97, True, 100]), ("anchor", [97, 67, 100]), ("anchor", [97, 64, 100]),
            ("anchor", [98, 65, 100]), ("anchor", [97, 65.0, 100]),
            ("lower_block", "minecraft:stone"), ("upper_block", "waystones:mossy_waystone"),
            ("lower_half", "upper"), ("upper_half", "lower"))])

    def test_native_hub_owner_matches_java_name_uuid_without_a_namespace(self):
        self.assertEqual(reader._hub_owner(
            "825a0347ec9067b676e832818e1fa51c22c733c9f13bb5636d727dfc5f8d9d12", reader.HUBS[0]),
            "304c0353-139a-3409-84a0-1dc5ed7970e5")

    def test_runtime_source_missing_duplicate_changed_and_transport_inputs_fail(self):
        original = deepcopy(self.runtime)
        changes = [
            lambda r: r.update(source_commit="b" * 40), lambda r: r.update(profile="legacy"),
            lambda r: r.update(game_test_profile="minimal-no-society"),
            lambda r: r.update(production_configuration="overrides"), lambda r: r["third_party"].pop(),
            lambda r: r["third_party"].append(deepcopy(r["third_party"][0])),
            lambda r: r["third_party"][0].update(sha256="b" * 64), lambda r: r["third_party"][0].update(size=True),
            lambda r: r["runtime_artifacts"].append("mtr-forged.jar"), lambda r: r["runtime_artifacts"].pop(),
            lambda r: r["runtime_artifacts"].append(r["runtime_artifacts"][0]),
        ]
        for index, change in enumerate(changes):
            with self.subTest(index=index):
                self.runtime = deepcopy(original); change(self.runtime); self.write(self.runtime_file, self.runtime)
                with self.assertRaises(ValueError): self.verify()

    def test_log_success_must_be_exact_terminal_and_cannot_hide_a_failure(self):
        for text in ("no terminal marker", self.log + self.log, self.log.replace("12 frames", "11 frames"),
                     self.log + "HUNTERS_GATES_ALPHA1_CLIENT_FAILED at purchase", self.log + "HUNTERS_GATES_CITY_WATCHDOG_FAILED",
                     self.log + "Exception in server tick loop", self.log + "Cannot write Alpha rendered evidence"):
            with self.subTest(text=text):
                self.log_file.write_text(text, encoding="utf-8")
                with self.assertRaises(ValueError): self.verify()

    def test_original_crash_report_prevents_a_pass(self):
        crash = self.directory / "crash-reports/crash.txt"
        crash.parent.mkdir(); crash.write_text("Original native crash", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "native crash"): self.verify()

    def test_missing_repeated_and_out_of_order_native_checkpoints_fail(self):
        self.reject_changes([
            ("missing finite action", lambda r: r["checks"].remove("native bread purchase settled")),
            ("missing second iron", lambda r: r["checks"].remove("native iron_ingot purchase settled")),
            ("repeated completion", lambda r: r["checks"].append("attest terminal result")),
            ("wrong order", lambda r: r["checks"].reverse()),
            ("not terminal", lambda r: r["checks"].append("partial later action")),
            ("missing pre-creation correction", lambda r: r["checks"].remove("apply supported setup before any save creation")),
            ("missing native meal ray", lambda r: r["checks"].remove("native meal use faces clear air")),
        ])

    def test_frame_metadata_must_match_native_screen_order_and_actual_pixels(self):
        self.reject_changes([
            ("path traversal", lambda r: r["screenshots"]["01-creation"].update(filename="../other.png")),
            ("wrong screen", lambda r: r["screenshots"]["03-evaluator"].update(screen=reader.SETTINGS + "SocietyScreen")),
            ("wrong dimensions", lambda r: r["screenshots"]["01-creation"].update(width=640)),
            ("wrong colors", lambda r: r["screenshots"]["01-creation"].update(sampled_colors=33)),
            ("boolean dimensions", lambda r: r["screenshots"]["01-creation"].update(width=True)),
            ("repeated render frame", lambda r: r["screenshots"]["02-first-spawn"].update(render_frame=100)),
            ("world before creation", lambda r: r["screenshots"]["01-creation"].update(world_frame=1)),
            ("no actual world", lambda r: r["screenshots"]["02-first-spawn"].update(world_frame=0)),
            ("insufficient world frames", lambda r: r["screenshots"]["02-first-spawn"].update(world_frame=1)),
            ("wrong original spawn", lambda r: r["screenshots"]["02-first-spawn"].update(actual_player_position=[1000, 65, 1000])),
            ("wrong reopened place", lambda r: r["screenshots"]["12-reopened"].update(actual_player_position=[100, 65, 100])),
        ])

    def test_reused_png_is_rejected_even_with_matching_new_metadata(self):
        data, colors = self.images["01-creation"]
        (self.evidence / "02-first-spawn.png").write_bytes(data)
        self.report["screenshots"]["02-first-spawn"].update(sha256=hashlib.sha256(data).hexdigest(), sampled_colors=colors)
        self.save()
        with self.assertRaisesRegex(ValueError, "duplicate rendered frame"): self.verify()

    def test_reencoding_metadata_cannot_disguise_duplicate_framebuffer_pixels(self):
        original, colors = self.images["01-creation"]
        data = original[:33] + chunk(b"tEXt", b"Changed\0synthetic metadata") + original[33:]
        (self.evidence / "02-first-spawn.png").write_bytes(data)
        self.report["screenshots"]["02-first-spawn"].update(sha256=hashlib.sha256(data).hexdigest(), sampled_colors=colors)
        self.save()
        with self.assertRaisesRegex(ValueError, "Duplicate decoded framebuffer"): self.verify()

    def test_canonical_pixel_identity_retains_all_native_png_filters_and_rgba(self):
        from test_city_evidence import framebuffer_png
        hashes = []
        for channels, filtered in ((3, False), (3, True), (4, True)):
            data, _ = framebuffer_png(channels=channels, filtered=filtered)
            width, height, _ = reader.png_measurements(data)
            hashes.append(reader._pixel_digest(data, width, height))
        self.assertEqual(len(set(hashes)), 1)

    def test_valid_wrong_resolution_and_blank_pixels_do_not_become_rendered_evidence(self):
        for label, options in (("resolution", {"width": 640, "height": 360}), ("blank", {"blank": True})):
            with self.subTest(label=label):
                data, colors = framebuffer(50, **options)
                (self.evidence / "01-creation.png").write_bytes(data)
                self.report["screenshots"]["01-creation"].update(sha256=hashlib.sha256(data).hexdigest(), sampled_colors=colors,
                    width=options.get("width", 1280), height=options.get("height", 720))
                self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_arrival_hud_colors_cannot_disguise_an_empty_world_view(self):
        for name in ("10-waystone-arrival", "12-reopened"):
            with self.subTest(name=name):
                original = deepcopy(self.report["screenshots"][name])
                data, colors = framebuffer(80, hud_only=True)
                self.assertGreater(colors, 32)
                (self.evidence / (name + ".png")).write_bytes(data)
                self.report["screenshots"][name].update(sha256=hashlib.sha256(data).hexdigest(), sampled_colors=colors)
                self.save()
                with self.assertRaisesRegex(ValueError, "Arrival framebuffer lacks visible world detail"):
                    self.verify()
                (self.evidence / (name + ".png")).write_bytes(self.images[name][0])
                self.report["screenshots"][name] = original
                self.save()

    def test_corrupt_or_truncated_pixels_fail_after_their_reported_hash_is_updated(self):
        original = self.images["01-creation"][0]
        for label, data in (("CRC", original[:-1] + bytes([original[-1] ^ 1])), ("truncated", original[:-12]),
                            ("not PNG", b"not-a-PNG" + original[9:])):
            with self.subTest(label=label):
                (self.evidence / "01-creation.png").write_bytes(data)
                self.report["screenshots"]["01-creation"].update(sha256=hashlib.sha256(data).hexdigest())
                self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_missing_extra_or_stale_png_files_cannot_be_ignored(self):
        path = self.evidence / "12-reopened.png"
        raw = path.read_bytes(); path.unlink()
        with self.assertRaisesRegex(ValueError, "PNG frames"): self.verify()
        path.write_bytes(raw)
        (self.evidence / "old-success.png").write_bytes(raw)
        with self.assertRaisesRegex(ValueError, "PNG frames"): self.verify()

    def test_duplicate_json_keys_nonfinite_numbers_and_large_invalid_scalars_fail(self):
        valid = self.result_file.read_text()
        self.result_file.write_text('{"schema":1,' + valid[1:], encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Duplicate JSON"): self.verify()
        for value in (float("nan"), float("inf"), 10 ** 1000):
            with self.subTest(value_type=type(value).__name__):
                self.report["observations"]["original_private_gold"] = value; self.save()
                with self.assertRaises(ValueError): self.verify()

    def test_regular_original_evidence_and_matching_marker_are_required(self):
        self.marker.write_text(str(uuid.uuid4()), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "marker and isolated directory"): self.verify()
        self.marker.write_text(self.run, encoding="utf-8")
        for path in (self.result_file, self.runtime_file, self.marker, self.evidence / "01-creation.png", self.log_file):
            with self.subTest(path=path.name):
                backup = self.base / (path.name + ".original")
                path.rename(backup); path.symlink_to(backup)
                with self.assertRaises(ValueError): self.verify()
                path.unlink(); backup.rename(path)

    def test_exact_expected_source_is_required(self):
        for source in (None, "local", "A" * 40, "a" * 39, "0" * 40):
            with self.subTest(source=source):
                with self.assertRaises(ValueError): reader.verify(self.directory, source)

    def test_cli_writes_only_component_receipt_and_preserves_existing_evidence(self):
        output = self.base / "checks/rendered.json"
        arguments = ["--source", self.source, "--root", str(self.root), "--output", str(output)]
        with redirect_stdout(io.StringIO()): reader.main(arguments)
        recorded = output.read_bytes()
        self.assertFalse(json.loads(recorded)["qualification"])
        with self.assertRaisesRegex(ValueError, "Preserve the previous"):
            reader.main(arguments)
        self.assertEqual(output.read_bytes(), recorded)

    def test_cli_cannot_pick_one_success_and_ignore_another_retained_or_partial_run(self):
        extra = self.root / str(uuid.uuid4()); extra.mkdir()
        output = self.base / "checks.json"
        arguments = ["--source", self.source, "--root", str(self.root), "--output", str(output)]
        with self.assertRaisesRegex(ValueError, "exactly one original run"):
            reader.main(arguments)
        self.assertFalse(output.exists())
        (extra / "alpha1-client.marker").write_text(extra.name, encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "exactly one original run"):
            reader.main(arguments)
        self.assertFalse(output.exists())

    def test_cli_must_not_write_into_original_run_or_emit_pass_for_partial_evidence(self):
        with self.assertRaisesRegex(ValueError, "must not mutate"):
            reader.main(["--source", self.source, "--directory", str(self.directory), "--output", str(self.directory / "new.json")])
        self.report["status"] = "running"; self.save()
        output = self.base / "checks.json"
        with self.assertRaises(ValueError):
            reader.main(["--source", self.source, "--directory", str(self.directory), "--output", str(output)])
        self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()
