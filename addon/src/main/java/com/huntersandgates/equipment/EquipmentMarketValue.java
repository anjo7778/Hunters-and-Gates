package com.huntersandgates.equipment;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.ToLongFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static com.huntersandgates.equipment.EquipmentPriceRules.*;

/** Read-only appraisal of exact first-party items; the caller owns native wallet and escrow. */
public final class EquipmentMarketValue {
    // Explicitly reviewed IDs only. No suffix-based pricing of another mod's items.
    private static final Map<String,Profile> COMPONENTS=Map.ofEntries(
        Map.entry("huntersgates:skill_runestone_blink_omega",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_blink_god",new Profile(Grade.GOD,Rarity.DIVINE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_sanctuary_omega",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_sanctuary_god",new Profile(Grade.GOD,Rarity.DIVINE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_cleansing_wave_omega",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_cleansing_wave_god",new Profile(Grade.GOD,Rarity.DIVINE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_shield_pulse_omega",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_shield_pulse_god",new Profile(Grade.GOD,Rarity.DIVINE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_stasis_field_omega",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_stasis_field_god",new Profile(Grade.GOD,Rarity.DIVINE,Kind.RUNESTONE)),
        Map.entry("huntersgates:precision_omega_runestone",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:fury_omega_runestone",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:protection_omega_runestone",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:vitality_god_runestone",new Profile(Grade.GOD,Rarity.DIVINE,Kind.RUNESTONE)),
        Map.entry("huntersgates:swiftness_god_runestone",new Profile(Grade.GOD,Rarity.DIVINE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_fleet_step_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_fleet_step_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_fleet_step_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_fleet_step_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_fleet_step_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_steady_hand_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_steady_hand_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_steady_hand_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_steady_hand_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_steady_hand_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_battle_focus_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_battle_focus_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_battle_focus_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_battle_focus_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_battle_focus_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_brace_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_brace_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_brace_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_brace_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_brace_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_high_step_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_high_step_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_high_step_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_high_step_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_high_step_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_feather_descent_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_feather_descent_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_feather_descent_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_feather_descent_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_feather_descent_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_breath_control_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_breath_control_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_breath_control_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_breath_control_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_breath_control_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_heat_ward_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_heat_ward_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_heat_ward_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_heat_ward_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_heat_ward_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_night_sight_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_night_sight_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_night_sight_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_night_sight_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_night_sight_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_recovery_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_recovery_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_recovery_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_recovery_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_recovery_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_ward_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_ward_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_ward_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_ward_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_ward_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_first_aid_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_first_aid_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_first_aid_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_first_aid_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_first_aid_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_field_medic_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_field_medic_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_field_medic_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_field_medic_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_field_medic_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_rally_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_rally_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_rally_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_rally_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_rally_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_phalanx_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_phalanx_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_phalanx_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_phalanx_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_phalanx_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_dart_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_dart_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_dart_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_dart_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_mana_dart_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_force_pulse_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_force_pulse_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_force_pulse_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_force_pulse_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_force_pulse_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_weakening_mark_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_weakening_mark_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_weakening_mark_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_weakening_mark_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_weakening_mark_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_revealing_mark_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_revealing_mark_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_revealing_mark_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_revealing_mark_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_revealing_mark_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_repulse_c",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_repulse_b",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_repulse_a",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_repulse_s",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:skill_runestone_repulse_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:aetherium_vanguard_helmet_blank",new Profile(Grade.S,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:aetherium_vanguard_chestplate_blank",new Profile(Grade.S,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:aetherium_vanguard_leggings_blank",new Profile(Grade.S,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:aetherium_vanguard_boots_blank",new Profile(Grade.S,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:abyssium_bastion_helmet_blank",new Profile(Grade.SS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:abyssium_bastion_chestplate_blank",new Profile(Grade.SS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:abyssium_bastion_leggings_blank",new Profile(Grade.SS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:abyssium_bastion_boots_blank",new Profile(Grade.SS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:astralite_strider_helmet_blank",new Profile(Grade.SSS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:astralite_strider_chestplate_blank",new Profile(Grade.SSS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:astralite_strider_leggings_blank",new Profile(Grade.SSS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:astralite_strider_boots_blank",new Profile(Grade.SSS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:voidsteel_aegis_helmet_blank",new Profile(Grade.EX,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:voidsteel_aegis_chestplate_blank",new Profile(Grade.EX,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:voidsteel_aegis_leggings_blank",new Profile(Grade.EX,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:voidsteel_aegis_boots_blank",new Profile(Grade.EX,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:primordium_warden_helmet_blank",new Profile(Grade.X,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:primordium_warden_chestplate_blank",new Profile(Grade.X,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:primordium_warden_leggings_blank",new Profile(Grade.X,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:primordium_warden_boots_blank",new Profile(Grade.X,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:mana_crystal_ss",new Profile(Grade.SS,Rarity.EPIC,Kind.COMPONENT)),
        Map.entry("huntersgates:mana_crystal_sss",new Profile(Grade.SSS,Rarity.EPIC,Kind.COMPONENT)),
        Map.entry("huntersgates:mana_crystal_ex",new Profile(Grade.EX,Rarity.LEGENDARY,Kind.COMPONENT)),
        Map.entry("huntersgates:mana_crystal_x",new Profile(Grade.X,Rarity.MYTHICAL,Kind.COMPONENT)),
        Map.entry("huntersgates:mana_crystal_omega",new Profile(Grade.OMEGA,Rarity.MYTHICAL,Kind.COMPONENT)),
        Map.entry("huntersgates:mana_crystal_god",new Profile(Grade.GOD,Rarity.DIVINE,Kind.COMPONENT)),
        Map.entry("huntersgates:aegis_core",new Profile(Grade.OMEGA,Rarity.UNIQUE,Kind.COMPONENT)),
        Map.entry("huntersgates:argentite_ore",new Profile(Grade.D,Rarity.COMMON,Kind.ORE)),
        Map.entry("huntersgates:raw_argentite",new Profile(Grade.D,Rarity.COMMON,Kind.RAW)),
        Map.entry("huntersgates:argentite_ingot",new Profile(Grade.D,Rarity.COMMON,Kind.INGOT)),
        Map.entry("huntersgates:mithril_ore",new Profile(Grade.C,Rarity.COMMON,Kind.ORE)),
        Map.entry("huntersgates:raw_mithril",new Profile(Grade.C,Rarity.COMMON,Kind.RAW)),
        Map.entry("huntersgates:mithril_ingot",new Profile(Grade.C,Rarity.COMMON,Kind.INGOT)),
        Map.entry("huntersgates:adamantite_ore",new Profile(Grade.B,Rarity.COMMON,Kind.ORE)),
        Map.entry("huntersgates:raw_adamantite",new Profile(Grade.B,Rarity.COMMON,Kind.RAW)),
        Map.entry("huntersgates:adamantite_ingot",new Profile(Grade.B,Rarity.COMMON,Kind.INGOT)),
        Map.entry("huntersgates:orichalcum_ore",new Profile(Grade.A,Rarity.COMMON,Kind.ORE)),
        Map.entry("huntersgates:raw_orichalcum",new Profile(Grade.A,Rarity.COMMON,Kind.RAW)),
        Map.entry("huntersgates:orichalcum_ingot",new Profile(Grade.A,Rarity.COMMON,Kind.INGOT)),
        Map.entry("huntersgates:aetherium_ore",new Profile(Grade.S,Rarity.RARE,Kind.ORE)),
        Map.entry("huntersgates:raw_aetherium",new Profile(Grade.S,Rarity.RARE,Kind.RAW)),
        Map.entry("huntersgates:aetherium_ingot",new Profile(Grade.S,Rarity.RARE,Kind.INGOT)),
        Map.entry("huntersgates:abyssium_ore",new Profile(Grade.SS,Rarity.RARE,Kind.ORE)),
        Map.entry("huntersgates:raw_abyssium",new Profile(Grade.SS,Rarity.RARE,Kind.RAW)),
        Map.entry("huntersgates:abyssium_ingot",new Profile(Grade.SS,Rarity.RARE,Kind.INGOT)),
        Map.entry("huntersgates:astralite_ore",new Profile(Grade.SSS,Rarity.RARE,Kind.ORE)),
        Map.entry("huntersgates:raw_astralite",new Profile(Grade.SSS,Rarity.RARE,Kind.RAW)),
        Map.entry("huntersgates:astralite_ingot",new Profile(Grade.SSS,Rarity.RARE,Kind.INGOT)),
        Map.entry("huntersgates:voidsteel_ore",new Profile(Grade.EX,Rarity.EPIC,Kind.ORE)),
        Map.entry("huntersgates:raw_voidsteel",new Profile(Grade.EX,Rarity.EPIC,Kind.RAW)),
        Map.entry("huntersgates:voidsteel_ingot",new Profile(Grade.EX,Rarity.EPIC,Kind.INGOT)),
        Map.entry("huntersgates:primordium_ore",new Profile(Grade.X,Rarity.EPIC,Kind.ORE)),
        Map.entry("huntersgates:raw_primordium",new Profile(Grade.X,Rarity.EPIC,Kind.RAW)),
        Map.entry("huntersgates:primordium_ingot",new Profile(Grade.X,Rarity.EPIC,Kind.INGOT)),
        Map.entry("huntersgates:resonance_crystal",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:flame_crystal",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:frost_crystal",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:corrupted_crystal",new Profile(Grade.A,Rarity.RARE,Kind.COMPONENT)),
        Map.entry("huntersgates:divine_alloy",new Profile(Grade.GOD,Rarity.MYTHICAL,Kind.COMPONENT)),
        Map.entry("huntersgates:mithril_helmet_blank",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:mithril_chestplate_blank",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:mithril_leggings_blank",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:mithril_boots_blank",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:adamantite_helmet_blank",new Profile(Grade.B,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:adamantite_chestplate_blank",new Profile(Grade.B,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:adamantite_leggings_blank",new Profile(Grade.B,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:adamantite_boots_blank",new Profile(Grade.B,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:orichalcum_helmet_blank",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:orichalcum_chestplate_blank",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:orichalcum_leggings_blank",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:orichalcum_boots_blank",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:slime_residue",new Profile(Grade.E,Rarity.COMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:orc_war_sigil",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:young_dragon_scale",new Profile(Grade.A,Rarity.RARE,Kind.COMPONENT)),
        Map.entry("huntersgates:orichalcum_runeblade_core",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:aetherium_blade_focus",new Profile(Grade.S,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:aetherium_blade_core",new Profile(Grade.S,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:abyssium_reaver_focus",new Profile(Grade.SS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:abyssium_reaver_core",new Profile(Grade.SS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:astralite_edge_focus",new Profile(Grade.SSS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:astralite_edge_core",new Profile(Grade.SSS,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:runefrost_lining",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:runeblaze_lining",new Profile(Grade.C,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:adamantite_guardian_lining",new Profile(Grade.B,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:orichalcum_arcanist_lining",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:resonant_a_core",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:dragon_scale_matrix",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:argentite_sword_blade",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:argentite_dagger_blade",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:voidsteel_saber_blade",new Profile(Grade.EX,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:voidsteel_saber_tempered_blade",new Profile(Grade.EX,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:primordium_greatblade_blade",new Profile(Grade.X,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:primordium_greatblade_tempered_blade",new Profile(Grade.X,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("huntersgates:aegis_frame",new Profile(Grade.X,Rarity.MYTHICAL,Kind.COMPONENT)),
        Map.entry("huntersgates:precision_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:protection_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:swiftness_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:precision_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:precision_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:precision_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:precision_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:protection_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:protection_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:protection_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:protection_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:swiftness_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:swiftness_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:swiftness_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:swiftness_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:fury_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:fury_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:fury_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:fury_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:fury_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:impact_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:impact_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:impact_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:impact_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:impact_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:bulwark_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:bulwark_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:bulwark_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:bulwark_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:bulwark_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:vitality_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:vitality_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:vitality_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:vitality_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:vitality_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:tenacity_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:tenacity_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:tenacity_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:tenacity_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:tenacity_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:featherfall_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:featherfall_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:featherfall_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:featherfall_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:featherfall_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE)),
        Map.entry("huntersgates:leap_runestone",new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:leap_b_runestone",new Profile(Grade.B,Rarity.RARE,Kind.RUNESTONE)),
        Map.entry("huntersgates:leap_a_runestone",new Profile(Grade.A,Rarity.EPIC,Kind.RUNESTONE)),
        Map.entry("huntersgates:leap_s_runestone",new Profile(Grade.S,Rarity.LEGENDARY,Kind.RUNESTONE)),
        Map.entry("huntersgates:leap_x_runestone",new Profile(Grade.X,Rarity.MYTHICAL,Kind.RUNESTONE))
    );
    public static Optional<Profile> profile(ItemStack stack){
        if(stack==null||stack.isEmpty())return Optional.empty();
        var gear=GearProfiles.find(stack).orElse(null);
        if(gear!=null)return Optional.of(new Profile(Grade.valueOf(gear.grade()),Rarity.valueOf(gear.rarity()),
            gear.weapon()?Kind.WEAPON:gear.armor()?Kind.ARMOR:Kind.ARTIFACT));
        return Optional.ofNullable(COMPONENTS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()));
    }
    public static Map<String,Profile> components(){return COMPONENTS;}
    /**
     * Empty means outside the reviewed catalogue (use the existing native valuation).
     * Present zero means an invalid or unavailable first-party appraisal. In particular,
     * ordinary commerce must not offer a fabricated price for an unverified unique relic.
     */
    public static OptionalLong appraisal(ItemStack stack,ToLongFunction<ItemStack> nativePrice){
        var p=profile(stack).orElse(null);
        if(p==null)return OptionalLong.empty();
        if(stack.getCount()<1||stack.getCount()>stack.getMaxStackSize()||p.unique())return OptionalLong.of(0);
        var anchor=BuiltInRegistries.ITEM.get(ResourceLocation.parse("sololeveling:mana_crystal_"+p.grade().nativeAnchor()));
        if(anchor==Items.AIR||nativePrice==null)return OptionalLong.of(0);
        int reinforcement=0,evolution=0,condition=10000;
        int socketCount=0;boolean finite=false;
        if(p.kind()==Kind.WEAPON||p.kind()==Kind.ARMOR){
            if(stack.getCount()!=1||!stack.isDamageableItem())return OptionalLong.of(0);
            int damage=stack.getDamageValue(),max=stack.getMaxDamage();
            if(max<1||damage<0||damage>=max)return OptionalLong.of(0);
            condition=(int)((long)(max-damage)*10000/max);
            reinforcement=EquipmentReinforcement.level(stack);
            evolution=EquipmentReinforcement.evolution(stack);
            var socket=EquipmentRunestones.socket(stack);
            if(!socket.valid())return OptionalLong.of(0);
            socketCount=socket.runes().size();
        }else if(p.kind()==Kind.ARTIFACT){
            if(stack.getCount()!=1)return OptionalLong.of(0);
            var kind=java.util.Arrays.stream(ArtifactActivation.Kind.values()).filter(k->stack.is(k.item())).findFirst().orElse(null);
            if(kind==null||kind==ArtifactActivation.Kind.AEGIS)return OptionalLong.of(0);
            int total=switch(kind){
                case GUARDIAN -> GuardianPendantItem.CHARGES;
                case REGENERATION -> RegenerationRingItem.CHARGES;
                case PHANTOM -> PhantomCloakItem.CHARGES;
                case MANA_HEART -> ManaHeartItem.CHARGES;
                case AEGIS -> 0;
            };
            int left=kind.remaining(stack);
            if(total<=0||left<=0||left>total)return OptionalLong.of(0);
            condition=left*10000/total;finite=true;
        }
        return OptionalLong.of(value(p,nativePrice.applyAsLong(new ItemStack(anchor)),stack.getCount(),
            reinforcement,evolution,socketCount,condition,finite));
    }
    private EquipmentMarketValue(){}
}
