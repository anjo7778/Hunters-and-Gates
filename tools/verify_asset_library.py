"""Fail closed on unrecorded art, changed hashes, missing notices or unverified permissions."""
from pathlib import Path, PurePosixPath
import hashlib
import json
import re
import urllib.parse
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PREFIX = "addon/src/main/resources/"
ART_SUFFIXES = {".json", ".png", ".ogg", ".obj", ".mtl"}
FAMILY_PATH = re.compile(r"(?:addon/src/main/resources/assets/huntersgates/families/|asset-library/families/)([a-z][a-z0-9_]*)/")

# Text-only Minecraft localization is not third-party art. Admit the exact
# reviewed combined Sans, equipment and phone key table, never arbitrary
# keys or additional files under lang/. The key set is independent of the manifest.
OSTEOFORGE_LANG = PREFIX + "assets/huntersgates/lang/en_us.json"
OSTEOFORGE_KEYS = {
    'block.huntersgates.abyssium_ore',
    'block.huntersgates.adamantite_ore',
    'block.huntersgates.aetherium_ore',
    'block.huntersgates.argentite_ore',
    'block.huntersgates.astralite_ore',
    'block.huntersgates.mithril_ore',
    'block.huntersgates.orichalcum_ore',
    'block.huntersgates.primordium_ore',
    'block.huntersgates.voidsteel_ore',
    'entity.huntersgates.green_slime',
    'entity.huntersgates.medical_stretcher',
    'entity.huntersgates.orc_warrior',
    'entity.huntersgates.young_dragon',
    'item.huntersgates.abyss_diver_pendant',
    'item.huntersgates.abyss_diver_pendant_focus',
    'item.huntersgates.abyssal_lung',
    'item.huntersgates.abyssal_lung_focus',
    'item.huntersgates.abyssium_bastion_boots',
    'item.huntersgates.abyssium_bastion_boots_blank',
    'item.huntersgates.abyssium_bastion_chestplate',
    'item.huntersgates.abyssium_bastion_chestplate_blank',
    'item.huntersgates.abyssium_bastion_helmet',
    'item.huntersgates.abyssium_bastion_helmet_blank',
    'item.huntersgates.abyssium_bastion_leggings',
    'item.huntersgates.abyssium_bastion_leggings_blank',
    'item.huntersgates.abyssium_boltcaster',
    'item.huntersgates.abyssium_boltcaster_tension_core',
    'item.huntersgates.abyssium_boltcaster_tension_frame',
    'item.huntersgates.abyssium_gravity_maul',
    'item.huntersgates.abyssium_gravity_maul_balanced_haft',
    'item.huntersgates.abyssium_gravity_maul_impact_core',
    'item.huntersgates.abyssium_ingot',
    'item.huntersgates.abyssium_lance',
    'item.huntersgates.abyssium_lance_shaft',
    'item.huntersgates.abyssium_lance_tip_focus',
    'item.huntersgates.abyssium_nightfang',
    'item.huntersgates.abyssium_nightfang_wrap_focus',
    'item.huntersgates.abyssium_nightfang_wrapped_grip',
    'item.huntersgates.abyssium_reaver',
    'item.huntersgates.abyssium_reaver_core',
    'item.huntersgates.abyssium_reaver_focus',
    'item.huntersgates.abyssium_waraxe',
    'item.huntersgates.abyssium_waraxe_haft',
    'item.huntersgates.adamantite_boots_blank',
    'item.huntersgates.adamantite_chestplate_blank',
    'item.huntersgates.adamantite_cleaver',
    'item.huntersgates.adamantite_cleaver_haft',
    'item.huntersgates.adamantite_crimson_edge',
    'item.huntersgates.adamantite_crimson_edge_wrap_focus',
    'item.huntersgates.adamantite_crimson_edge_wrapped_grip',
    'item.huntersgates.adamantite_greatsword',
    'item.huntersgates.adamantite_guardian_boots',
    'item.huntersgates.adamantite_guardian_chestplate',
    'item.huntersgates.adamantite_guardian_helmet',
    'item.huntersgates.adamantite_guardian_leggings',
    'item.huntersgates.adamantite_guardian_lining',
    'item.huntersgates.adamantite_halberd',
    'item.huntersgates.adamantite_halberd_shaft',
    'item.huntersgates.adamantite_halberd_tip_focus',
    'item.huntersgates.adamantite_helmet_blank',
    'item.huntersgates.adamantite_ingot',
    'item.huntersgates.adamantite_leggings_blank',
    'item.huntersgates.adamantite_longbow',
    'item.huntersgates.adamantite_longbow_tension_core',
    'item.huntersgates.adamantite_longbow_tension_frame',
    'item.huntersgates.adamantite_maul',
    'item.huntersgates.adamantite_maul_balanced_haft',
    'item.huntersgates.adamantite_maul_impact_core',
    'item.huntersgates.advanced_gate_scanner',
    'item.huntersgates.aegis_core',
    'item.huntersgates.aegis_frame',
    'item.huntersgates.aegis_frame.desc',
    'item.huntersgates.aetherium_battleaxe',
    'item.huntersgates.aetherium_battleaxe_haft',
    'item.huntersgates.aetherium_blade',
    'item.huntersgates.aetherium_blade_core',
    'item.huntersgates.aetherium_blade_focus',
    'item.huntersgates.aetherium_ingot',
    'item.huntersgates.aetherium_spear',
    'item.huntersgates.aetherium_spear_shaft',
    'item.huntersgates.aetherium_spear_tip_focus',
    'item.huntersgates.aetherium_storm_katana',
    'item.huntersgates.aetherium_storm_katana_wrap_focus',
    'item.huntersgates.aetherium_storm_katana_wrapped_grip',
    'item.huntersgates.aetherium_thunderhammer',
    'item.huntersgates.aetherium_thunderhammer_balanced_haft',
    'item.huntersgates.aetherium_thunderhammer_impact_core',
    'item.huntersgates.aetherium_vanguard_boots',
    'item.huntersgates.aetherium_vanguard_boots_blank',
    'item.huntersgates.aetherium_vanguard_chestplate',
    'item.huntersgates.aetherium_vanguard_chestplate_blank',
    'item.huntersgates.aetherium_vanguard_helmet',
    'item.huntersgates.aetherium_vanguard_helmet_blank',
    'item.huntersgates.aetherium_vanguard_leggings',
    'item.huntersgates.aetherium_vanguard_leggings_blank',
    'item.huntersgates.aetherium_windbow',
    'item.huntersgates.aetherium_windbow_tension_core',
    'item.huntersgates.aetherium_windbow_tension_frame',
    'item.huntersgates.argentite_battleaxe',
    'item.huntersgates.argentite_battleaxe_haft',
    'item.huntersgates.argentite_dagger',
    'item.huntersgates.argentite_dagger_blade',
    'item.huntersgates.argentite_ingot',
    'item.huntersgates.argentite_katana',
    'item.huntersgates.argentite_katana_wrap_focus',
    'item.huntersgates.argentite_katana_wrapped_grip',
    'item.huntersgates.argentite_mace',
    'item.huntersgates.argentite_mace_balanced_haft',
    'item.huntersgates.argentite_mace_impact_core',
    'item.huntersgates.argentite_shortbow',
    'item.huntersgates.argentite_shortbow_tension_core',
    'item.huntersgates.argentite_shortbow_tension_frame',
    'item.huntersgates.argentite_spear',
    'item.huntersgates.argentite_spear_shaft',
    'item.huntersgates.argentite_spear_tip_focus',
    'item.huntersgates.argentite_sword',
    'item.huntersgates.argentite_sword_blade',
    'item.huntersgates.artifact.necklace_hint',
    'item.huntersgates.artifact.ring_hint',
    'item.huntersgates.ashen_refuge',
    'item.huntersgates.ashen_refuge_focus',
    'item.huntersgates.astral_compass',
    'item.huntersgates.astral_compass_focus',
    'item.huntersgates.astralite_cleaver',
    'item.huntersgates.astralite_cleaver_haft',
    'item.huntersgates.astralite_comet_mace',
    'item.huntersgates.astralite_comet_mace_balanced_haft',
    'item.huntersgates.astralite_comet_mace_impact_core',
    'item.huntersgates.astralite_edge',
    'item.huntersgates.astralite_edge_core',
    'item.huntersgates.astralite_edge_focus',
    'item.huntersgates.astralite_halberd',
    'item.huntersgates.astralite_halberd_shaft',
    'item.huntersgates.astralite_halberd_tip_focus',
    'item.huntersgates.astralite_ingot',
    'item.huntersgates.astralite_starbow',
    'item.huntersgates.astralite_starbow_tension_core',
    'item.huntersgates.astralite_starbow_tension_frame',
    'item.huntersgates.astralite_starcleaver',
    'item.huntersgates.astralite_starcleaver_wrap_focus',
    'item.huntersgates.astralite_starcleaver_wrapped_grip',
    'item.huntersgates.astralite_strider_boots',
    'item.huntersgates.astralite_strider_boots_blank',
    'item.huntersgates.astralite_strider_chestplate',
    'item.huntersgates.astralite_strider_chestplate_blank',
    'item.huntersgates.astralite_strider_helmet',
    'item.huntersgates.astralite_strider_helmet_blank',
    'item.huntersgates.astralite_strider_leggings',
    'item.huntersgates.astralite_strider_leggings_blank',
    'item.huntersgates.bank_card',
    'item.huntersgates.bastion_ring',
    'item.huntersgates.bastion_ring_focus',
    'item.huntersgates.breathstone',
    'item.huntersgates.breathstone_focus',
    'item.huntersgates.bulwark_a_runestone',
    'item.huntersgates.bulwark_b_runestone',
    'item.huntersgates.bulwark_emblem',
    'item.huntersgates.bulwark_emblem_focus',
    'item.huntersgates.bulwark_runestone',
    'item.huntersgates.bulwark_s_runestone',
    'item.huntersgates.bulwark_x_runestone',
    'item.huntersgates.celestial_guard_boots',
    'item.huntersgates.celestial_guard_chestplate',
    'item.huntersgates.celestial_guard_helmet',
    'item.huntersgates.celestial_guard_leggings',
    'item.huntersgates.cinderbreak_seal',
    'item.huntersgates.cinderbreak_seal_focus',
    'item.huntersgates.citadel_ring',
    'item.huntersgates.citadel_ring_focus',
    'item.huntersgates.clarity_pendant',
    'item.huntersgates.clarity_pendant_focus',
    'item.huntersgates.corrupted_crystal',
    'item.huntersgates.deepforge_seal',
    'item.huntersgates.deepforge_seal_focus',
    'item.huntersgates.dimensional_ring',
    'item.huntersgates.dimensional_ring_focus',
    'item.huntersgates.divine_alloy',
    'item.huntersgates.dragon_scale_matrix',
    'item.huntersgates.dragonfire_signet',
    'item.huntersgates.dragonfire_signet_focus',
    'item.huntersgates.eclipse_lens',
    'item.huntersgates.eclipse_lens_focus',
    'item.huntersgates.ember_ward',
    'item.huntersgates.ember_ward_focus',
    'item.huntersgates.emberfang_seal',
    'item.huntersgates.emberfang_seal_focus',
    'item.huntersgates.eternal_aegis',
    'item.huntersgates.eternal_aegis.desc',
    'item.huntersgates.eternal_aegis.hint',
    'item.huntersgates.eternal_aegis.inert',
    'item.huntersgates.eternal_aegis.token',
    'item.huntersgates.feather_charm',
    'item.huntersgates.feather_charm_focus',
    'item.huntersgates.featherfall_a_runestone',
    'item.huntersgates.featherfall_b_runestone',
    'item.huntersgates.featherfall_runestone',
    'item.huntersgates.featherfall_s_runestone',
    'item.huntersgates.featherfall_x_runestone',
    'item.huntersgates.field_medic_charm',
    'item.huntersgates.field_medic_charm_focus',
    'item.huntersgates.flame_crystal',
    'item.huntersgates.frost_crystal',
    'item.huntersgates.frost_ward',
    'item.huntersgates.frost_ward_focus',
    'item.huntersgates.frostbind_sigil',
    'item.huntersgates.frostbind_sigil_focus',
    'item.huntersgates.fury_a_runestone',
    'item.huntersgates.fury_b_runestone',
    'item.huntersgates.fury_omega_runestone',
    'item.huntersgates.fury_runestone',
    'item.huntersgates.fury_s_runestone',
    'item.huntersgates.fury_x_runestone',
    'item.huntersgates.gale_strider_ring',
    'item.huntersgates.gale_strider_ring_focus',
    'item.huntersgates.gate_detector',
    'item.huntersgates.gate_scanner',
    'item.huntersgates.gravitic_binding',
    'item.huntersgates.gravitic_binding_focus',
    'item.huntersgates.guardian_pendant',
    'item.huntersgates.guardian_pendant.charges',
    'item.huntersgates.guardian_pendant.desc',
    'item.huntersgates.hunter_license',
    'item.huntersgates.hunter_scanner',
    'item.huntersgates.hunters_mark',
    'item.huntersgates.hunters_mark_focus',
    'item.huntersgates.impact_a_runestone',
    'item.huntersgates.impact_b_runestone',
    'item.huntersgates.impact_runestone',
    'item.huntersgates.impact_s_runestone',
    'item.huntersgates.impact_x_runestone',
    'item.huntersgates.inferno_ward',
    'item.huntersgates.inferno_ward_focus',
    'item.huntersgates.iron_covenant',
    'item.huntersgates.iron_covenant_focus',
    'item.huntersgates.kinetic_gauntlet',
    'item.huntersgates.kinetic_gauntlet_focus',
    'item.huntersgates.leap_a_runestone',
    'item.huntersgates.leap_b_runestone',
    'item.huntersgates.leap_runestone',
    'item.huntersgates.leap_s_runestone',
    'item.huntersgates.leap_x_runestone',
    'item.huntersgates.lifebond_pendant',
    'item.huntersgates.lifebond_pendant_focus',
    'item.huntersgates.lifeweaver_pendant',
    'item.huntersgates.lifeweaver_pendant_focus',
    'item.huntersgates.mana_crystal_ex',
    'item.huntersgates.mana_crystal_god',
    'item.huntersgates.mana_crystal_omega',
    'item.huntersgates.mana_crystal_ss',
    'item.huntersgates.mana_crystal_sss',
    'item.huntersgates.mana_crystal_x',
    'item.huntersgates.mana_heart',
    'item.huntersgates.mana_heart.charges',
    'item.huntersgates.mana_heart.desc',
    'item.huntersgates.mana_heart.hint',
    'item.huntersgates.mercy_pendant',
    'item.huntersgates.mercy_pendant_focus',
    'item.huntersgates.miners_seal',
    'item.huntersgates.miners_seal_focus',
    'item.huntersgates.mithril_boots_blank',
    'item.huntersgates.mithril_chestplate_blank',
    'item.huntersgates.mithril_helmet_blank',
    'item.huntersgates.mithril_ingot',
    'item.huntersgates.mithril_lance',
    'item.huntersgates.mithril_lance_shaft',
    'item.huntersgates.mithril_lance_tip_focus',
    'item.huntersgates.mithril_leggings_blank',
    'item.huntersgates.mithril_moonblade',
    'item.huntersgates.mithril_moonblade_wrap_focus',
    'item.huntersgates.mithril_moonblade_wrapped_grip',
    'item.huntersgates.mithril_repeater',
    'item.huntersgates.mithril_repeater_tension_core',
    'item.huntersgates.mithril_repeater_tension_frame',
    'item.huntersgates.mithril_sword',
    'item.huntersgates.mithril_waraxe',
    'item.huntersgates.mithril_waraxe_haft',
    'item.huntersgates.mithril_warhammer',
    'item.huntersgates.mithril_warhammer_balanced_haft',
    'item.huntersgates.mithril_warhammer_impact_core',
    'item.huntersgates.monarchs_crown',
    'item.huntersgates.nightglass_charm',
    'item.huntersgates.nightglass_charm_focus',
    'item.huntersgates.nullstone_relic',
    'item.huntersgates.nullstrike_bracelet',
    'item.huntersgates.nullstrike_bracelet_focus',
    'item.huntersgates.orc_war_sigil',
    'item.huntersgates.orichalcum_arbalest',
    'item.huntersgates.orichalcum_arbalest_tension_core',
    'item.huntersgates.orichalcum_arbalest_tension_frame',
    'item.huntersgates.orichalcum_arcanist_boots',
    'item.huntersgates.orichalcum_arcanist_chestplate',
    'item.huntersgates.orichalcum_arcanist_helmet',
    'item.huntersgates.orichalcum_arcanist_leggings',
    'item.huntersgates.orichalcum_arcanist_lining',
    'item.huntersgates.orichalcum_boots_blank',
    'item.huntersgates.orichalcum_chestplate_blank',
    'item.huntersgates.orichalcum_executioner',
    'item.huntersgates.orichalcum_executioner_haft',
    'item.huntersgates.orichalcum_glaive',
    'item.huntersgates.orichalcum_glaive_shaft',
    'item.huntersgates.orichalcum_glaive_tip_focus',
    'item.huntersgates.orichalcum_helmet_blank',
    'item.huntersgates.orichalcum_ingot',
    'item.huntersgates.orichalcum_leggings_blank',
    'item.huntersgates.orichalcum_runeblade',
    'item.huntersgates.orichalcum_runeblade_core',
    'item.huntersgates.orichalcum_sun_mace',
    'item.huntersgates.orichalcum_sun_mace_balanced_haft',
    'item.huntersgates.orichalcum_sun_mace_impact_core',
    'item.huntersgates.orichalcum_sunblade',
    'item.huntersgates.orichalcum_sunblade_wrap_focus',
    'item.huntersgates.orichalcum_sunblade_wrapped_grip',
    'item.huntersgates.origin_edge',
    'item.huntersgates.origin_regalia_boots',
    'item.huntersgates.origin_regalia_chestplate',
    'item.huntersgates.origin_regalia_helmet',
    'item.huntersgates.origin_regalia_leggings',
    'item.huntersgates.passport',
    'item.huntersgates.pathfinder_standard',
    'item.huntersgates.pathfinder_standard_focus',
    'item.huntersgates.phantom_cloak',
    'item.huntersgates.phantom_cloak.charges',
    'item.huntersgates.phantom_cloak.desc',
    'item.huntersgates.phantom_cloak.hint',
    'item.huntersgates.precision_a_runestone',
    'item.huntersgates.precision_b_runestone',
    'item.huntersgates.precision_omega_runestone',
    'item.huntersgates.precision_runestone',
    'item.huntersgates.precision_s_runestone',
    'item.huntersgates.precision_x_runestone',
    'item.huntersgates.primordium_earthshaker',
    'item.huntersgates.primordium_earthshaker_balanced_haft',
    'item.huntersgates.primordium_earthshaker_impact_core',
    'item.huntersgates.primordium_greatblade',
    'item.huntersgates.primordium_greatblade_blade',
    'item.huntersgates.primordium_greatblade_tempered_blade',
    'item.huntersgates.primordium_heavens_edge',
    'item.huntersgates.primordium_heavens_edge_wrap_focus',
    'item.huntersgates.primordium_heavens_edge_wrapped_grip',
    'item.huntersgates.primordium_horizonbow',
    'item.huntersgates.primordium_horizonbow_tension_core',
    'item.huntersgates.primordium_horizonbow_tension_frame',
    'item.huntersgates.primordium_ingot',
    'item.huntersgates.primordium_skyspike',
    'item.huntersgates.primordium_skyspike_shaft',
    'item.huntersgates.primordium_skyspike_tip_focus',
    'item.huntersgates.primordium_warden_boots',
    'item.huntersgates.primordium_warden_boots_blank',
    'item.huntersgates.primordium_warden_chestplate',
    'item.huntersgates.primordium_warden_chestplate_blank',
    'item.huntersgates.primordium_warden_helmet',
    'item.huntersgates.primordium_warden_helmet_blank',
    'item.huntersgates.primordium_warden_leggings',
    'item.huntersgates.primordium_warden_leggings_blank',
    'item.huntersgates.primordium_worldsplitter',
    'item.huntersgates.primordium_worldsplitter_haft',
    'item.huntersgates.protection_a_runestone',
    'item.huntersgates.protection_b_runestone',
    'item.huntersgates.protection_omega_runestone',
    'item.huntersgates.protection_runestone',
    'item.huntersgates.protection_s_runestone',
    'item.huntersgates.protection_x_runestone',
    'item.huntersgates.purifying_amulet',
    'item.huntersgates.purifying_amulet_focus',
    'item.huntersgates.purity_seal',
    'item.huntersgates.purity_seal_focus',
    'item.huntersgates.raw_abyssium',
    'item.huntersgates.raw_adamantite',
    'item.huntersgates.raw_aetherium',
    'item.huntersgates.raw_argentite',
    'item.huntersgates.raw_astralite',
    'item.huntersgates.raw_mithril',
    'item.huntersgates.raw_orichalcum',
    'item.huntersgates.raw_primordium',
    'item.huntersgates.raw_voidsteel',
    'item.huntersgates.regeneration_ring',
    'item.huntersgates.regeneration_ring.charges',
    'item.huntersgates.regeneration_ring.desc',
    'item.huntersgates.resonance_crystal',
    'item.huntersgates.resonant_a_core',
    'item.huntersgates.rune_protection.blaze',
    'item.huntersgates.rune_protection.frost',
    'item.huntersgates.runeblaze_boots',
    'item.huntersgates.runeblaze_chestplate',
    'item.huntersgates.runeblaze_helmet',
    'item.huntersgates.runeblaze_leggings',
    'item.huntersgates.runeblaze_lining',
    'item.huntersgates.runefrost_boots',
    'item.huntersgates.runefrost_chestplate',
    'item.huntersgates.runefrost_helmet',
    'item.huntersgates.runefrost_leggings',
    'item.huntersgates.runefrost_lining',
    'item.huntersgates.sanctum_relic',
    'item.huntersgates.sanctum_relic_focus',
    'item.huntersgates.scouts_beacon',
    'item.huntersgates.scouts_beacon_focus',
    'item.huntersgates.skill_runestone_battle_focus_a',
    'item.huntersgates.skill_runestone_battle_focus_b',
    'item.huntersgates.skill_runestone_battle_focus_c',
    'item.huntersgates.skill_runestone_battle_focus_s',
    'item.huntersgates.skill_runestone_battle_focus_x',
    'item.huntersgates.skill_runestone_blink_god',
    'item.huntersgates.skill_runestone_blink_omega',
    'item.huntersgates.skill_runestone_brace_a',
    'item.huntersgates.skill_runestone_brace_b',
    'item.huntersgates.skill_runestone_brace_c',
    'item.huntersgates.skill_runestone_brace_s',
    'item.huntersgates.skill_runestone_brace_x',
    'item.huntersgates.skill_runestone_breath_control_a',
    'item.huntersgates.skill_runestone_breath_control_b',
    'item.huntersgates.skill_runestone_breath_control_c',
    'item.huntersgates.skill_runestone_breath_control_s',
    'item.huntersgates.skill_runestone_breath_control_x',
    'item.huntersgates.skill_runestone_cleansing_wave_god',
    'item.huntersgates.skill_runestone_cleansing_wave_omega',
    'item.huntersgates.skill_runestone_feather_descent_a',
    'item.huntersgates.skill_runestone_feather_descent_b',
    'item.huntersgates.skill_runestone_feather_descent_c',
    'item.huntersgates.skill_runestone_feather_descent_s',
    'item.huntersgates.skill_runestone_feather_descent_x',
    'item.huntersgates.skill_runestone_field_medic_a',
    'item.huntersgates.skill_runestone_field_medic_b',
    'item.huntersgates.skill_runestone_field_medic_c',
    'item.huntersgates.skill_runestone_field_medic_s',
    'item.huntersgates.skill_runestone_field_medic_x',
    'item.huntersgates.skill_runestone_first_aid_a',
    'item.huntersgates.skill_runestone_first_aid_b',
    'item.huntersgates.skill_runestone_first_aid_c',
    'item.huntersgates.skill_runestone_first_aid_s',
    'item.huntersgates.skill_runestone_first_aid_x',
    'item.huntersgates.skill_runestone_fleet_step_a',
    'item.huntersgates.skill_runestone_fleet_step_b',
    'item.huntersgates.skill_runestone_fleet_step_c',
    'item.huntersgates.skill_runestone_fleet_step_s',
    'item.huntersgates.skill_runestone_fleet_step_x',
    'item.huntersgates.skill_runestone_force_pulse_a',
    'item.huntersgates.skill_runestone_force_pulse_b',
    'item.huntersgates.skill_runestone_force_pulse_c',
    'item.huntersgates.skill_runestone_force_pulse_s',
    'item.huntersgates.skill_runestone_force_pulse_x',
    'item.huntersgates.skill_runestone_heat_ward_a',
    'item.huntersgates.skill_runestone_heat_ward_b',
    'item.huntersgates.skill_runestone_heat_ward_c',
    'item.huntersgates.skill_runestone_heat_ward_s',
    'item.huntersgates.skill_runestone_heat_ward_x',
    'item.huntersgates.skill_runestone_high_step_a',
    'item.huntersgates.skill_runestone_high_step_b',
    'item.huntersgates.skill_runestone_high_step_c',
    'item.huntersgates.skill_runestone_high_step_s',
    'item.huntersgates.skill_runestone_high_step_x',
    'item.huntersgates.skill_runestone_mana_dart_a',
    'item.huntersgates.skill_runestone_mana_dart_b',
    'item.huntersgates.skill_runestone_mana_dart_c',
    'item.huntersgates.skill_runestone_mana_dart_s',
    'item.huntersgates.skill_runestone_mana_dart_x',
    'item.huntersgates.skill_runestone_mana_ward_a',
    'item.huntersgates.skill_runestone_mana_ward_b',
    'item.huntersgates.skill_runestone_mana_ward_c',
    'item.huntersgates.skill_runestone_mana_ward_s',
    'item.huntersgates.skill_runestone_mana_ward_x',
    'item.huntersgates.skill_runestone_night_sight_a',
    'item.huntersgates.skill_runestone_night_sight_b',
    'item.huntersgates.skill_runestone_night_sight_c',
    'item.huntersgates.skill_runestone_night_sight_s',
    'item.huntersgates.skill_runestone_night_sight_x',
    'item.huntersgates.skill_runestone_phalanx_a',
    'item.huntersgates.skill_runestone_phalanx_b',
    'item.huntersgates.skill_runestone_phalanx_c',
    'item.huntersgates.skill_runestone_phalanx_s',
    'item.huntersgates.skill_runestone_phalanx_x',
    'item.huntersgates.skill_runestone_rally_a',
    'item.huntersgates.skill_runestone_rally_b',
    'item.huntersgates.skill_runestone_rally_c',
    'item.huntersgates.skill_runestone_rally_s',
    'item.huntersgates.skill_runestone_rally_x',
    'item.huntersgates.skill_runestone_recovery_a',
    'item.huntersgates.skill_runestone_recovery_b',
    'item.huntersgates.skill_runestone_recovery_c',
    'item.huntersgates.skill_runestone_recovery_s',
    'item.huntersgates.skill_runestone_recovery_x',
    'item.huntersgates.skill_runestone_repulse_a',
    'item.huntersgates.skill_runestone_repulse_b',
    'item.huntersgates.skill_runestone_repulse_c',
    'item.huntersgates.skill_runestone_repulse_s',
    'item.huntersgates.skill_runestone_repulse_x',
    'item.huntersgates.skill_runestone_revealing_mark_a',
    'item.huntersgates.skill_runestone_revealing_mark_b',
    'item.huntersgates.skill_runestone_revealing_mark_c',
    'item.huntersgates.skill_runestone_revealing_mark_s',
    'item.huntersgates.skill_runestone_revealing_mark_x',
    'item.huntersgates.skill_runestone_sanctuary_god',
    'item.huntersgates.skill_runestone_sanctuary_omega',
    'item.huntersgates.skill_runestone_shield_pulse_god',
    'item.huntersgates.skill_runestone_shield_pulse_omega',
    'item.huntersgates.skill_runestone_stasis_field_god',
    'item.huntersgates.skill_runestone_stasis_field_omega',
    'item.huntersgates.skill_runestone_steady_hand_a',
    'item.huntersgates.skill_runestone_steady_hand_b',
    'item.huntersgates.skill_runestone_steady_hand_c',
    'item.huntersgates.skill_runestone_steady_hand_s',
    'item.huntersgates.skill_runestone_steady_hand_x',
    'item.huntersgates.skill_runestone_weakening_mark_a',
    'item.huntersgates.skill_runestone_weakening_mark_b',
    'item.huntersgates.skill_runestone_weakening_mark_c',
    'item.huntersgates.skill_runestone_weakening_mark_s',
    'item.huntersgates.skill_runestone_weakening_mark_x',
    'item.huntersgates.skyfall_cloak',
    'item.huntersgates.skyfall_cloak_focus',
    'item.huntersgates.skyrunner_band',
    'item.huntersgates.skyrunner_band_focus',
    'item.huntersgates.slime_residue',
    'item.huntersgates.slumber_elixir',
    'item.huntersgates.smartphone',
    'item.huntersgates.smartwatch',
    'item.huntersgates.snare_seal',
    'item.huntersgates.snare_seal_focus',
    'item.huntersgates.soul_anchor',
    'item.huntersgates.soul_anchor_focus',
    'item.huntersgates.sovereign_blade',
    'item.huntersgates.spatial_compass',
    'item.huntersgates.spatial_compass_focus',
    'item.huntersgates.springheel_ring',
    'item.huntersgates.springheel_ring_focus',
    'item.huntersgates.suppression_bracelet',
    'item.huntersgates.suppression_bracelet_focus',
    'item.huntersgates.swiftness_a_runestone',
    'item.huntersgates.swiftness_b_runestone',
    'item.huntersgates.swiftness_god_runestone',
    'item.huntersgates.swiftness_runestone',
    'item.huntersgates.swiftness_s_runestone',
    'item.huntersgates.swiftness_x_runestone',
    'item.huntersgates.tenacity_a_runestone',
    'item.huntersgates.tenacity_b_runestone',
    'item.huntersgates.tenacity_runestone',
    'item.huntersgates.tenacity_s_runestone',
    'item.huntersgates.tenacity_x_runestone',
    'item.huntersgates.tidal_pendant',
    'item.huntersgates.tidal_pendant_focus',
    'item.huntersgates.titan_gauntlet',
    'item.huntersgates.titan_gauntlet_focus',
    'item.huntersgates.truthseeker_eye',
    'item.huntersgates.truthseeker_eye_focus',
    'item.huntersgates.valor_band',
    'item.huntersgates.valor_band_focus',
    'item.huntersgates.vehicle_key',
    'item.huntersgates.vitality_a_runestone',
    'item.huntersgates.vitality_b_runestone',
    'item.huntersgates.vitality_god_runestone',
    'item.huntersgates.vitality_runestone',
    'item.huntersgates.vitality_s_runestone',
    'item.huntersgates.vitality_x_runestone',
    'item.huntersgates.voidsteel_aegis_boots',
    'item.huntersgates.voidsteel_aegis_boots_blank',
    'item.huntersgates.voidsteel_aegis_chestplate',
    'item.huntersgates.voidsteel_aegis_chestplate_blank',
    'item.huntersgates.voidsteel_aegis_helmet',
    'item.huntersgates.voidsteel_aegis_helmet_blank',
    'item.huntersgates.voidsteel_aegis_leggings',
    'item.huntersgates.voidsteel_aegis_leggings_blank',
    'item.huntersgates.voidsteel_dreadhammer',
    'item.huntersgates.voidsteel_dreadhammer_balanced_haft',
    'item.huntersgates.voidsteel_dreadhammer_impact_core',
    'item.huntersgates.voidsteel_eclipse',
    'item.huntersgates.voidsteel_eclipse_wrap_focus',
    'item.huntersgates.voidsteel_eclipse_wrapped_grip',
    'item.huntersgates.voidsteel_executioner',
    'item.huntersgates.voidsteel_executioner_haft',
    'item.huntersgates.voidsteel_glaive',
    'item.huntersgates.voidsteel_glaive_shaft',
    'item.huntersgates.voidsteel_glaive_tip_focus',
    'item.huntersgates.voidsteel_ingot',
    'item.huntersgates.voidsteel_saber',
    'item.huntersgates.voidsteel_saber_blade',
    'item.huntersgates.voidsteel_saber_tempered_blade',
    'item.huntersgates.voidsteel_voidcaster',
    'item.huntersgates.voidsteel_voidcaster_tension_core',
    'item.huntersgates.voidsteel_voidcaster_tension_frame',
    'item.huntersgates.voidstep_ring',
    'item.huntersgates.voidstep_ring_focus',
    'item.huntersgates.warheart_band',
    'item.huntersgates.warheart_band_focus',
    'item.huntersgates.windstep_ring',
    'item.huntersgates.windstep_ring_focus',
    'item.huntersgates.winterheart_ward',
    'item.huntersgates.winterheart_ward_focus',
    'item.huntersgates.winters_grasp',
    'item.huntersgates.winters_grasp_focus',
    'item.huntersgates.young_dragon_scale',
    'key.categories.huntersgates',
    'key.categories.huntersgates.artifacts',
    'key.categories.huntersgates.osteoforge',
    'key.categories.huntersgates.sans',
    'key.categories.huntersgates.soul',
    'key.huntersgates.appearance',
    'key.huntersgates.artifact.aegis',
    'key.huntersgates.artifact.guardian',
    'key.huntersgates.artifact.manaheart',
    'key.huntersgates.artifact.phantom',
    'key.huntersgates.artifact.regeneration',
    'key.huntersgates.artifact.selected',
    'key.huntersgates.osteoforge_cycle',
    'key.huntersgates.osteoforge_dismiss',
    'key.huntersgates.sans_menu',
    'key.huntersgates.sans_reflex',
    'key.huntersgates.sans_reversal',
    'key.huntersgates.soul_back',
    'key.huntersgates.soul_control',
    'key.huntersgates.soul_down',
    'key.huntersgates.soul_forward',
    'key.huntersgates.soul_left',
    'key.huntersgates.soul_release',
    'key.huntersgates.soul_right',
    'key.huntersgates.soul_up',
    'message.huntersgates.aegis.awakened',
    'message.huntersgates.aegis.offer_received',
    'message.huntersgates.aegis.offer_sent',
    'message.huntersgates.aegis.transfer_denied',
    'message.huntersgates.aegis.transferred',
    'message.huntersgates.aegis.unavailable',
    'message.huntersgates.artifact.activated',
    'message.huntersgates.artifact.cooldown',
    'message.huntersgates.artifact.help',
    'message.huntersgates.artifact.ineligible',
    'message.huntersgates.artifact.not_equipped',
    'message.huntersgates.artifact.unavailable',
    'message.huntersgates.soul_control_inputs',
    'subtitles.huntersgates.ambulance_siren',
    'subtitles.huntersgates.gate_warning',
}


def verify_osteoforge_language(root):
    data = art_bytes(root, OSTEOFORGE_LANG)
    if len(data) > 65_536:
        raise ValueError("Oversized Osteoforge localization")

    def unique_keys(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("Duplicate Osteoforge localization key")
            result[key] = value
        return result

    try:
        values = json.loads(data.decode("utf-8"), object_pairs_hook=unique_keys)
    except (UnicodeError, json.JSONDecodeError) as error:
        raise ValueError("Invalid Osteoforge localization") from error
    if (not isinstance(values, dict) or set(values) != OSTEOFORGE_KEYS
            or any(not isinstance(value, str) or not value.strip()
                   or len(value) > (256 if key == "message.huntersgates.artifact.help" else 128)
                   or not value.isprintable()
                   for key, value in values.items())):
        raise ValueError("Invalid Osteoforge localization keys or values")
    return data



def safe_relative(path):
    if not isinstance(path, str) or not path:
        raise ValueError("Unsafe asset path")
    parts = PurePosixPath(path)
    if (parts.is_absolute() or "\\" in path or ":" in path or ".." in parts.parts
            or parts.as_posix() != path):
        raise ValueError("Unsafe asset path")
    return parts


def art_bytes(root, path):
    parts = safe_relative(path)
    file = root.joinpath(*parts.parts)
    # Check every component, including a linked directory inside the checkout.
    if (not file.is_file() or root not in file.resolve().parents
            or any(parent.is_symlink() for parent in (file, *file.parents) if parent != root)
            or file.stat().st_size > 4_000_000):
        raise ValueError("Missing, linked or oversized art")
    return file.read_bytes()


def checked_hash(data, expected, label):
    if not isinstance(expected, str) or not re.fullmatch(r"[a-f0-9]{64}", expected) or hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(label)


def family_owner(root, section, item):
    match = FAMILY_PATH.match(item["path"])
    if match is None:
        if item["path"].startswith((PREFIX + "assets/huntersgates/families/", "asset-library/families/")):
            raise ValueError("Unsafe family asset namespace")
        return None
    family = match[1]
    authoring = root / "powers/families" / family / "assets.json"
    if not authoring.is_file() or authoring.is_symlink():
        raise ValueError("Missing canonical family asset provenance")
    document = json.loads(authoring.read_text(encoding="utf-8"))
    records = document.get("records", {}).get(section, [])
    if (document.get("schema") != 1 or document.get("family") != family
            or not isinstance(records, list) or sum(record == item for record in records) != 1):
        raise ValueError("Family asset must match its canonical owner record")
    return family


def family_evidence(root, family, item, tracked):
    evidence = item.get("evidence_files", [])
    if not isinstance(evidence, list):
        raise ValueError("Invalid family evidence files")
    seen = set()
    for record in evidence:
        if not isinstance(record, dict) or set(record) != {"path", "sha256"}:
            raise ValueError("Invalid family evidence record")
        path = record["path"]
        parts = safe_relative(path)
        if (not path.startswith("asset-library/families/" + family + "/")
                or parts.suffix.lower() not in {".txt", ".md", ".json"} or path.lower() in seen):
            raise ValueError("Family evidence must stay in its owning source namespace")
        seen.add(path.lower())
        checked_hash(art_bytes(root, path), record["sha256"], "Family evidence integrity mismatch")
        tracked.add(path.lower())
ORIGINAL_SOURCE = "Hunters & Gates original civic concept"
ORIGINAL_PATH = PREFIX + "assets/huntersgates/textures/gui/civic_theme.png"
ORIGINAL_PATHS = {ORIGINAL_PATH, PREFIX + "assets/huntersgates/textures/gui/civic_detail.png",
                  PREFIX + "assets/huntersgates/textures/gui/civic_panorama.png",
                  *(PREFIX + "assets/huntersgates/font/" + name + ".json" for name in ("inter", "rajdhani", "orbitron"))}
MODERN_SOURCE = "Hunters & Gates original modern transport"
MODERN_PATHS = {PREFIX + "assets/huntersgates/automobile_models/frame/" + name + ".json"
                for name in ("city_car", "city_taxi", "city_bus", "ambulance", "delivery_van", "freight_truck")}
MODERN_PATHS.add(PREFIX + "assets/huntersgates/textures/entity/automobile/city_palette.png")
IMMERSION_SOURCE = "Hunters & Gates original immersion props"
IMMERSION_PATHS = {PREFIX + "assets/huntersgates/models/item/hunter_license.json",
                   PREFIX + "assets/huntersgates/lang/en_us.json",
                   PREFIX + "assets/huntersgates/textures/item/hunter_license.png",
                   PREFIX + "assets/huntersgates/models/item/gate_scanner.json",
                   PREFIX + "assets/huntersgates/textures/item/gate_scanner.png",
                   PREFIX + "assets/huntersgates/models/item/slumber_elixir.json",
                   PREFIX + "assets/huntersgates/textures/item/slumber_elixir.png",
                   PREFIX + "assets/huntersgates/models/item/advanced_gate_scanner.json",
                   PREFIX + "assets/huntersgates/textures/item/advanced_gate_scanner.png",
                   PREFIX + "assets/huntersgates/sounds/emergency/gate_warning.ogg"}
MODERN_PATHS.add(PREFIX + "assets/huntersgates/sounds/medical/ambulance_siren.ogg")
PHONE_SOURCE = "Hunters & Gates original smartphone resources"
PHONE_PATHS = {PREFIX + "assets/huntersgates/lang/en_us.json",
               PREFIX + "assets/huntersgates/models/item/smartphone.json",
               PREFIX + "assets/huntersgates/textures/item/device_palette.png"}
PHONE_PATHS.update(PREFIX + "assets/huntersgates/models/item/" + name + ".json"
                   for name in ("hunter_license", "passport", "bank_card", "vehicle_key", "smartwatch", "hunter_scanner", "gate_detector"))
ORIGINAL_TEXT_SOURCE = "Hunters & Gates original appearance localization"
ORIGINAL_TEXT_PATH = OSTEOFORGE_LANG
PROJECT_ORIGINALS = {ORIGINAL_TEXT_SOURCE: {ORIGINAL_TEXT_PATH}, ORIGINAL_SOURCE: ORIGINAL_PATHS, MODERN_SOURCE: MODERN_PATHS, PHONE_SOURCE: PHONE_PATHS, IMMERSION_SOURCE: IMMERSION_PATHS}
NOTICES = {IMMERSION_SOURCE: "Immersion-Original.txt", PHONE_SOURCE: "Smartphone-Original.txt", ORIGINAL_SOURCE: "Civic-Original.txt", MODERN_SOURCE: "Modern-Original.txt", "FxUndertale": "FxUndertale-MIT.txt", "Kenney Particle Pack": "Kenney-CC0.txt", "Quaternius Medieval Weapons": "Quaternius-CC0.txt", "Wings": "Wings-MIT.txt", "Cleannrooster Assets": "Cleannrooster-MIT.txt", "Quaternius Ultimate Monsters": "QuaterniusMonsters-CC0.txt", "Voxel Weapons and Loot": "ZaddyVoxel-CC0.txt", "Polyy Crystal and Ore Sprites": "Polyy-CC0.txt", "Medieval Items": "MedievalItems-CC0.txt"}
FONT_PATHS = {family: PREFIX + "assets/huntersgates/font/" + family.lower() + ".ttf"
              for family in ("Inter", "Rajdhani", "Orbitron")}
NOTICES.update({"Inter": "Inter-OFL.txt", "Rajdhani": "Rajdhani-OFL.txt", "Orbitron": "Orbitron-OFL.txt"})
NOTICES.update({ORIGINAL_TEXT_SOURCE: "Appearance-Original.txt", "Quaternius Animated Animals": "Quaternius-Animated-Animals-CC0.txt"})


def original_asset_allowed(record, path):
    source=record.get('source')
    allowed=PROJECT_ORIGINALS.get(source,set()) if isinstance(source,str) else set()
    return path in allowed and record.get('license')=='PROJECT-ORIGINAL' and record.get('license_verified') is True


def font_asset_allowed(record, path):
    source=record.get('source')
    return (isinstance(source,str) and source in FONT_PATHS and path==FONT_PATHS[source]
            and record.get('license')=='OFL-1.1' and record.get('license_verified') is True)


def verify(root=ROOT, jar=None):
    root = Path(root).resolve()
    manifest = json.loads((root / "asset-library/manifest.json").read_text(encoding="utf-8"))
    if manifest.get("schema") != 1 or not manifest.get("assets"):
        raise ValueError("Missing versioned asset manifest")
    phase6_path = root / "asset-library/phase6-art.json"
    phase6 = json.loads(phase6_path.read_text(encoding="utf-8")) if phase6_path.is_file() else {"schema": 1, "assets": [], "generated_definitions": []}
    if phase6.get("schema") != 1 or not isinstance(phase6.get("assets"), list) or not isinstance(phase6.get("generated_definitions"), list):
        raise ValueError("Invalid Phase 6 asset manifest")
    tracked = set()
    packaged = {}
    for item in manifest["assets"] + phase6["assets"]:
        path = item["path"]
        parts = safe_relative(path)
        family = family_owner(root, "assets", item)
        if (not path.startswith((PREFIX + "assets/huntersgates/", "asset-library/sources/")) and family is None
                or parts.suffix.lower() not in ART_SUFFIXES | {".ttf"} or path.lower() in tracked):
            raise ValueError("Unsafe, duplicate or non-art library path")
        tracked.add(path.lower())
        source = item.get("source")
        original = isinstance(source,str) and source in PROJECT_ORIGINALS
        allowed_original_paths = PROJECT_ORIGINALS.get(source,set()) if isinstance(source,str) else set()
        font_source = isinstance(source,str) and source in FONT_PATHS
        if (item.get("license_verified") is not True or not isinstance(source,str) or not source.strip()
                or family is None and source not in NOTICES
                or original and (path not in allowed_original_paths or item.get("license") != "PROJECT-ORIGINAL")
                or (font_source and not font_asset_allowed(item,path))
                or (not original and not font_source and item.get("license") not in {"MIT", "CC0-1.0"})
                or (parts.suffix.lower() == ".ttf" and not font_source)):
            raise ValueError("Unverified redistribution permission")
        for field in ("author", "source_path", "attribution", "purpose"):
            if not isinstance(item.get(field), str) or not item[field].strip():
                raise ValueError("Incomplete provenance: " + field)
        for field in ("source_url", "license_evidence", "download_file_url"):
            if field not in item:
                if family is not None and field != "download_file_url":
                    raise ValueError("Family art needs permanent source and license evidence")
                continue
            if not isinstance(item[field], str):
                raise ValueError("Invalid provenance URL")
            url = urllib.parse.urlsplit(item[field])
            if url.scheme != "https" or not url.hostname or url.username or url.password or url.query:
                raise ValueError("Provenance must use permanent HTTPS URLs without credentials or signed queries")
        data = art_bytes(root, path)
        checked_hash(data, item.get("sha256"), "Asset integrity mismatch: " + path)
        if family is not None:
            family_evidence(root, family, item, tracked)
        if path.startswith(PREFIX):
            packaged[path.removeprefix(PREFIX)] = data
        if family is not None:
            notice_path = item.get("notice_path")
            safe_relative(notice_path)
            if not re.fullmatch(re.escape(PREFIX + "assets/huntersgates/families/" + family + "/licenses/") + r"[A-Za-z0-9_.-]+\.txt", notice_path):
                raise ValueError("Family license notice must stay in its owning runtime namespace")
            notice_data = art_bytes(root, notice_path)
            if not notice_data.strip():
                raise ValueError("Empty family license notice")
            checked_hash(notice_data, item.get("notice_sha256"), "Family license notice integrity mismatch")
            tracked.add(notice_path.lower())
            packaged[notice_path.removeprefix(PREFIX)] = notice_data
            continue
        notices = [NOTICES[item["source"]]]
        if path == PREFIX + "assets/huntersgates/lang/en_us.json":
            notices.extend(["Appearance-Original.txt", "Immersion-Original.txt", "Smartphone-Original.txt"])
        for notice in notices:
            source_notice = root / "asset-library/licenses" / notice
            packed_notice = root / PREFIX / "META-INF/licenses" / notice
            if not source_notice.is_file() or not packed_notice.is_file() or source_notice.read_bytes() != packed_notice.read_bytes():
                raise ValueError("License notice must be retained verbatim in the addon")
            packaged["META-INF/licenses/" + notice] = packed_notice.read_bytes()
    # Original visual-track assets use a separate, restricted provenance record.
    # No external license is assigned or assumed for the project's own work.
    first_party = manifest.get("first_party_assets", [])
    if not isinstance(first_party, list):
        raise ValueError("Invalid first-party asset catalog")
    original_prefix = PREFIX + "assets/huntersgates/"
    for item in first_party:
        path = item["path"]
        parts = safe_relative(path)
        family = family_owner(root, "first_party_assets", item)
        relative = path.removeprefix(original_prefix)
        source_path = item.get("source_path")
        if family is not None:
            safe_relative(source_path)
            permitted = (parts.suffix.lower() in ART_SUFFIXES
                         and source_path.startswith("asset-library/families/" + family + "/")
                         and PurePosixPath(source_path).suffix.lower() in ART_SUFFIXES)
        else:
            permitted = (path.startswith(original_prefix)
                and re.fullmatch(r"(?:appearance/[a-z0-9_]+\.json|textures/appearance/[a-z0-9_]+/[a-z0-9_]+\.png)", relative)
                and source_path == "visuals/resourcepack/assets/huntersgates/" + relative)
        if (not permitted or path.lower() in tracked
                or not isinstance(item.get("source_commit"), str)
                or not re.fullmatch(r"[a-f0-9]{40}", item["source_commit"])):
            raise ValueError("Unsafe or unrecorded first-party asset path")
        if any(not isinstance(item.get(k), str) or not item[k].strip() for k in ("provenance", "purpose")):
            raise ValueError("Incomplete first-party provenance")
        tracked.add(path.lower())
        data = art_bytes(root, path)
        checked_hash(data, item.get("sha256"), "First-party asset integrity mismatch: " + path)
        if art_bytes(root, source_path) != data:
            raise ValueError("First-party asset integrity mismatch: " + path)
        if family is not None:
            family_evidence(root, family, item, tracked)
            tracked.add(source_path.lower())
        if path.startswith(PREFIX):
            packaged[path.removeprefix(PREFIX)] = data
    # Verify the exact first-party translation table, and compare its bytes
    # in the packaged JAR alongside the tracked artwork. Do not count it as art.
    lang = root / OSTEOFORGE_LANG
    if lang.exists() or lang.is_symlink():
        data = verify_osteoforge_language(root)
        tracked.add(OSTEOFORGE_LANG.lower())
        packaged[OSTEOFORGE_LANG.removeprefix(PREFIX)] = data
    # Explicitly reviewed Phase 6 accessory and weapon-family definitions.
    # Do not derive this allowlist from the manifest being validated.
    additional_phase6_models = {
        'models/item/' + name + '.json' for name in '''
        nightglass_charm
        nightglass_charm_focus
        eclipse_lens
        eclipse_lens_focus
        bastion_ring
        bastion_ring_focus
        citadel_ring
        citadel_ring_focus
        springheel_ring
        springheel_ring_focus
        skyrunner_band
        skyrunner_band_focus
        valor_band
        valor_band_focus
        warheart_band
        warheart_band_focus
        cinderbreak_seal
        cinderbreak_seal_focus
        ashen_refuge
        ashen_refuge_focus
        breathstone
        breathstone_focus
        abyssal_lung
        abyssal_lung_focus
        hunters_mark
        hunters_mark_focus
        truthseeker_eye
        truthseeker_eye_focus
        snare_seal
        snare_seal_focus
        gravitic_binding
        gravitic_binding_focus
        field_medic_charm
        field_medic_charm_focus
        lifebond_pendant
        lifebond_pendant_focus
        purity_seal
        purity_seal_focus
        sanctum_relic
        sanctum_relic_focus
        scouts_beacon
        scouts_beacon_focus
        pathfinder_standard
        pathfinder_standard_focus
        iron_covenant
        iron_covenant_focus
        bulwark_emblem
        bulwark_emblem_focus
        frostbind_sigil
        frostbind_sigil_focus
        winters_grasp
        winters_grasp_focus
        emberfang_seal
        emberfang_seal_focus
        dragonfire_signet
        dragonfire_signet_focus
        soul_anchor
        soul_anchor_focus
        monarchs_crown
        nullstone_relic
        argentite_battleaxe
        argentite_battleaxe_haft
        mithril_waraxe
        mithril_waraxe_haft
        adamantite_cleaver
        adamantite_cleaver_haft
        orichalcum_executioner
        orichalcum_executioner_haft
        aetherium_battleaxe
        aetherium_battleaxe_haft
        abyssium_waraxe
        abyssium_waraxe_haft
        astralite_cleaver
        astralite_cleaver_haft
        voidsteel_executioner
        voidsteel_executioner_haft
        primordium_worldsplitter
        primordium_worldsplitter_haft
        argentite_spear
        argentite_spear_tip_focus
        argentite_spear_shaft
        mithril_lance
        mithril_lance_tip_focus
        mithril_lance_shaft
        adamantite_halberd
        adamantite_halberd_tip_focus
        adamantite_halberd_shaft
        orichalcum_glaive
        orichalcum_glaive_tip_focus
        orichalcum_glaive_shaft
        aetherium_spear
        aetherium_spear_tip_focus
        aetherium_spear_shaft
        abyssium_lance
        abyssium_lance_tip_focus
        abyssium_lance_shaft
        astralite_halberd
        astralite_halberd_tip_focus
        astralite_halberd_shaft
        voidsteel_glaive
        voidsteel_glaive_tip_focus
        voidsteel_glaive_shaft
        primordium_skyspike
        primordium_skyspike_tip_focus
        primordium_skyspike_shaft
        argentite_katana
        argentite_katana_wrap_focus
        argentite_katana_wrapped_grip
        mithril_moonblade
        mithril_moonblade_wrap_focus
        mithril_moonblade_wrapped_grip
        adamantite_crimson_edge
        adamantite_crimson_edge_wrap_focus
        adamantite_crimson_edge_wrapped_grip
        orichalcum_sunblade
        orichalcum_sunblade_wrap_focus
        orichalcum_sunblade_wrapped_grip
        aetherium_storm_katana
        aetherium_storm_katana_wrap_focus
        aetherium_storm_katana_wrapped_grip
        abyssium_nightfang
        abyssium_nightfang_wrap_focus
        abyssium_nightfang_wrapped_grip
        astralite_starcleaver
        astralite_starcleaver_wrap_focus
        astralite_starcleaver_wrapped_grip
        voidsteel_eclipse
        voidsteel_eclipse_wrap_focus
        voidsteel_eclipse_wrapped_grip
        primordium_heavens_edge
        primordium_heavens_edge_wrap_focus
        primordium_heavens_edge_wrapped_grip
        argentite_mace
        argentite_mace_impact_core
        argentite_mace_balanced_haft
        mithril_warhammer
        mithril_warhammer_impact_core
        mithril_warhammer_balanced_haft
        adamantite_maul
        adamantite_maul_impact_core
        adamantite_maul_balanced_haft
        orichalcum_sun_mace
        orichalcum_sun_mace_impact_core
        orichalcum_sun_mace_balanced_haft
        aetherium_thunderhammer
        aetherium_thunderhammer_impact_core
        aetherium_thunderhammer_balanced_haft
        abyssium_gravity_maul
        abyssium_gravity_maul_impact_core
        abyssium_gravity_maul_balanced_haft
        astralite_comet_mace
        astralite_comet_mace_impact_core
        astralite_comet_mace_balanced_haft
        voidsteel_dreadhammer
        voidsteel_dreadhammer_impact_core
        voidsteel_dreadhammer_balanced_haft
        primordium_earthshaker
        primordium_earthshaker_impact_core
        primordium_earthshaker_balanced_haft
        argentite_shortbow
        argentite_shortbow_tension_core
        argentite_shortbow_tension_frame
        mithril_repeater
        mithril_repeater_tension_core
        mithril_repeater_tension_frame
        adamantite_longbow
        adamantite_longbow_tension_core
        adamantite_longbow_tension_frame
        orichalcum_arbalest
        orichalcum_arbalest_tension_core
        orichalcum_arbalest_tension_frame
        aetherium_windbow
        aetherium_windbow_tension_core
        aetherium_windbow_tension_frame
        abyssium_boltcaster
        abyssium_boltcaster_tension_core
        abyssium_boltcaster_tension_frame
        astralite_starbow
        astralite_starbow_tension_core
        astralite_starbow_tension_frame
        voidsteel_voidcaster
        voidsteel_voidcaster_tension_core
        voidsteel_voidcaster_tension_frame
        primordium_horizonbow
        primordium_horizonbow_tension_core
        primordium_horizonbow_tension_frame
        '''.split()
    }
    # Phase 6 first-party JSON resource definitions are individually hash-pinned.
    for item in phase6["generated_definitions"]:
        path = item["path"]
        relative = path.removeprefix(PREFIX + "assets/huntersgates/")
        if not path.startswith(PREFIX + "assets/huntersgates/") or (relative not in additional_phase6_models and not re.fullmatch(r"(?:blockstates/(?:argentite_ore|mithril_ore|adamantite_ore|orichalcum_ore|aetherium_ore|abyssium_ore|astralite_ore|voidsteel_ore|primordium_ore)|models/block/(?:argentite_ore|mithril_ore|adamantite_ore|orichalcum_ore|aetherium_ore|abyssium_ore|astralite_ore|voidsteel_ore|primordium_ore)|models/item/(?:argentite_ore|raw_argentite|argentite_ingot|argentite_sword|resonance_crystal|mithril_ore|raw_mithril|mithril_ingot|mithril_sword|flame_crystal|frost_crystal|corrupted_crystal|(?:raw_)?(?:adamantite|orichalcum)(?:_ore|_ingot)?|(?:raw_(?:aetherium|abyssium|astralite)|(?:aetherium|abyssium|astralite)_(?:ore|ingot)|aetherium_blade|abyssium_reaver|astralite_edge)|(?:runefrost|runeblaze|adamantite_guardian|orichalcum_arcanist)_(?:helmet|chestplate|leggings|boots)|(?:mithril|adamantite|orichalcum)_(?:helmet|chestplate|leggings|boots)_blank|raw_voidsteel|voidsteel_ore|voidsteel_ingot|raw_primordium|primordium_ore|primordium_ingot|divine_alloy|(?:precision|protection|swiftness|fury|impact|bulwark|vitality|tenacity|featherfall|leap)(?:_(?:b|a|s|x))?_runestone|skill_runestone_(?:fleet_step|steady_hand|battle_focus|brace|high_step|feather_descent|breath_control|heat_ward|night_sight|recovery|mana_ward|first_aid|field_medic|rally|phalanx|mana_dart|force_pulse|weakening_mark|revealing_mark|repulse)_(?:c|b|a|s|x)|(?:precision_omega|fury_omega|protection_omega|vitality_god|swiftness_god)_runestone|skill_runestone_(?:blink|sanctuary|cleansing_wave|shield_pulse|stasis_field)_(?:omega|god)|mana_crystal_(?:ss|sss|ex|x|omega|god)|guardian_pendant|regeneration_ring|phantom_cloak|sovereign_blade|origin_edge|(?:celestial_guard|origin_regalia)_(?:helmet|chestplate|leggings|boots)|(?:spatial_compass|astral_compass|dimensional_ring|voidstep_ring|suppression_bracelet|nullstrike_bracelet|kinetic_gauntlet|titan_gauntlet|ember_ward|inferno_ward|tidal_pendant|abyss_diver_pendant|windstep_ring|gale_strider_ring|feather_charm|skyfall_cloak|miners_seal|deepforge_seal|clarity_pendant|purifying_amulet|mercy_pendant|lifeweaver_pendant|frost_ward|winterheart_ward)(?:_focus)?|mana_heart|(?:aetherium_vanguard|abyssium_bastion|astralite_strider|voidsteel_aegis|primordium_warden)_(?:helmet|chestplate|leggings|boots)(?:_blank)?|aegis_frame|aegis_core|eternal_aegis|slime_residue|orc_war_sigil|young_dragon_scale|orichalcum_runeblade_core|aetherium_blade_focus|aetherium_blade_core|abyssium_reaver_focus|abyssium_reaver_core|astralite_edge_focus|astralite_edge_core|runefrost_lining|runeblaze_lining|adamantite_guardian_lining|orichalcum_arcanist_lining|resonant_a_core|dragon_scale_matrix|argentite_(?:sword|dagger)_blade|voidsteel_saber(?:_blade|_tempered_blade)?|primordium_greatblade(?:_blade|_tempered_blade)?)|lang/en_us)\.json", relative)) or path.lower() in tracked:
            raise ValueError("Unsafe or duplicate Phase 6 definition")
        if any(not isinstance(item.get(k), str) or not item[k].strip() for k in ("provenance", "purpose")):
            raise ValueError("Incomplete Phase 6 definition provenance")
        data = art_bytes(root, path)
        if hashlib.sha256(data).hexdigest() != item.get("sha256"):
            raise ValueError("Phase 6 definition integrity mismatch: " + path)
        json.loads(data)
        tracked.add(path.lower())
        packaged[path.removeprefix(PREFIX)] = data
    for folder in (root / PREFIX / "assets/huntersgates", root / "asset-library/sources", root / "asset-library/families"):
        for file in folder.rglob("*"):
            if (file.is_file() and file.relative_to(root).as_posix() != PREFIX + "assets/huntersgates/sounds.json"
                    and file.relative_to(root).as_posix().lower() not in tracked):
                raise ValueError("Unrecorded asset: " + file.relative_to(root).as_posix())
    if jar is not None:
        with zipfile.ZipFile(jar) as archive:
            for name, expected in packaged.items():
                if name not in archive.namelist() or archive.read(name) != expected:
                    raise ValueError("Packaged asset/notice differs from verified source: " + name)
    if (root / "powers/baseline.json").is_file():
        from family_research import assemble, encode
        research=root / "asset-library/research.json"
        expected=encode(assemble(root,manifest))
        if not research.is_file() or research.read_bytes()!=expected:
            raise ValueError("Family research aggregate is missing or stale; regenerate the authored fragments")
    return len(manifest["assets"]) + len(first_party) + len(phase6["assets"]) + len(phase6["generated_definitions"])


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path)
    args = parser.parse_args()
    print(f"Verified {verify(jar=args.jar)} licensed asset records and all packaged notices.")
