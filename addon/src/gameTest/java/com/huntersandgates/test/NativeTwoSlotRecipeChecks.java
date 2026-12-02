package com.huntersandgates.test;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Test all actual serializers with two physical input stacks, not one slot per ingredient. */
final class NativeTwoSlotRecipeChecks {
    record Stage(String recipe,String output,List<String> inputs,String pattern,int tier,int mana,int time){}
    static final List<Stage> STAGES=List.of(
        new Stage("huntersgates:forgeworks/shaping/argentite_sword_blade","huntersgates:argentite_sword_blade",List.of("huntersgates:argentite_ingot","huntersgates:argentite_ingot"),"slrforge:sword_blade_pattern",2,50,50),
        new Stage("huntersgates:forgeworks/argentite_sword","huntersgates:argentite_sword",List.of("huntersgates:argentite_sword_blade","slrforge:handle_d"),null,2,50,50),
        new Stage("huntersgates:forgeworks/shaping/argentite_dagger_blade","huntersgates:argentite_dagger_blade",List.of("huntersgates:argentite_ingot"),"slrforge:dagger_blade_pattern",2,35,35),
        new Stage("huntersgates:forgeworks/argentite_dagger","huntersgates:argentite_dagger",List.of("huntersgates:argentite_dagger_blade","slrforge:handle_d"),null,2,35,35),
        new Stage("huntersgates:forgeworks/mithril_sword","huntersgates:mithril_sword",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","slrforge:handle_c"),null,3,160,160),
        new Stage("huntersgates:forgeworks/adamantite_greatsword","huntersgates:adamantite_greatsword",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","slrforge:handle_b"),null,4,320,320),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_runeblade_core","huntersgates:orichalcum_runeblade_core",List.of("slrforge:handle_a","huntersgates:resonance_crystal"),null,5,320,320),
        new Stage("huntersgates:forgeworks/orichalcum_runeblade","huntersgates:orichalcum_runeblade",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_runeblade_core"),null,5,320,320),
        new Stage("huntersgates:forgeworks/preparation/aetherium_blade_focus","huntersgates:aetherium_blade_focus",List.of("slrforge:handle_s","huntersgates:resonance_crystal"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/aetherium_blade_core","huntersgates:aetherium_blade_core",List.of("huntersgates:aetherium_blade_focus","sololeveling:mana_crystal_s"),null,6,320,320),
        new Stage("huntersgates:forgeworks/aetherium_blade","huntersgates:aetherium_blade",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_blade_core"),null,6,640,640),
        new Stage("huntersgates:forgeworks/preparation/abyssium_reaver_focus","huntersgates:abyssium_reaver_focus",List.of("slrforge:handle_s","huntersgates:corrupted_crystal"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/abyssium_reaver_core","huntersgates:abyssium_reaver_core",List.of("huntersgates:abyssium_reaver_focus","huntersgates:mana_crystal_ss"),null,6,320,320),
        new Stage("huntersgates:forgeworks/abyssium_reaver","huntersgates:abyssium_reaver",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_reaver_core"),null,6,640,640),
        new Stage("huntersgates:forgeworks/preparation/astralite_edge_focus","huntersgates:astralite_edge_focus",List.of("slrforge:handle_s","minecraft:echo_shard"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/astralite_edge_core","huntersgates:astralite_edge_core",List.of("huntersgates:astralite_edge_focus","huntersgates:mana_crystal_sss"),null,6,320,320),
        new Stage("huntersgates:forgeworks/astralite_edge","huntersgates:astralite_edge",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_edge_core"),null,6,640,640),
        new Stage("huntersgates:forgeworks/shaping/voidsteel_saber_blade","huntersgates:voidsteel_saber_blade",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot"),"slrforge:sword_blade_pattern",6,320,320),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_saber_tempered_blade","huntersgates:voidsteel_saber_tempered_blade",List.of("huntersgates:voidsteel_saber_blade","huntersgates:mana_crystal_ex"),null,6,320,320),
        new Stage("huntersgates:forgeworks/voidsteel_saber","huntersgates:voidsteel_saber",List.of("huntersgates:voidsteel_saber_tempered_blade","slrforge:handle_s"),null,6,640,640),
        new Stage("huntersgates:forgeworks/shaping/primordium_greatblade_blade","huntersgates:primordium_greatblade_blade",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot"),"slrforge:sword_blade_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/preparation/primordium_greatblade_tempered_blade","huntersgates:primordium_greatblade_tempered_blade",List.of("huntersgates:primordium_greatblade_blade","huntersgates:mana_crystal_x"),null,6,640,640),
        new Stage("huntersgates:forgeworks/primordium_greatblade","huntersgates:primordium_greatblade",List.of("huntersgates:primordium_greatblade_tempered_blade","slrforge:handle_s"),null,6,640,640),
        new Stage("huntersgates:forgeworks/preparation/runefrost_lining","huntersgates:runefrost_lining",List.of("slrforge:armor_lining_c","huntersgates:frost_crystal"),null,3,80,80),
        new Stage("huntersgates:forgeworks/shaping/mithril_helmet_blank","huntersgates:mithril_helmet_blank",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot"),"slrforge:helmet_plate_pattern",3,160,160),
        new Stage("huntersgates:forgeworks/runefrost_helmet","huntersgates:runefrost_helmet",List.of("huntersgates:mithril_helmet_blank","huntersgates:runefrost_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/shaping/mithril_chestplate_blank","huntersgates:mithril_chestplate_blank",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot"),"slrforge:chestplate_plate_pattern",3,160,160),
        new Stage("huntersgates:forgeworks/runefrost_chestplate","huntersgates:runefrost_chestplate",List.of("huntersgates:mithril_chestplate_blank","huntersgates:runefrost_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/shaping/mithril_leggings_blank","huntersgates:mithril_leggings_blank",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot"),"slrforge:leggings_plate_pattern",3,160,160),
        new Stage("huntersgates:forgeworks/runefrost_leggings","huntersgates:runefrost_leggings",List.of("huntersgates:mithril_leggings_blank","huntersgates:runefrost_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/shaping/mithril_boots_blank","huntersgates:mithril_boots_blank",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot"),"slrforge:boots_plate_pattern",3,160,160),
        new Stage("huntersgates:forgeworks/runefrost_boots","huntersgates:runefrost_boots",List.of("huntersgates:mithril_boots_blank","huntersgates:runefrost_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/runeblaze_lining","huntersgates:runeblaze_lining",List.of("slrforge:armor_lining_c","huntersgates:flame_crystal"),null,3,80,80),
        new Stage("huntersgates:forgeworks/runeblaze_helmet","huntersgates:runeblaze_helmet",List.of("huntersgates:mithril_helmet_blank","huntersgates:runeblaze_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/runeblaze_chestplate","huntersgates:runeblaze_chestplate",List.of("huntersgates:mithril_chestplate_blank","huntersgates:runeblaze_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/runeblaze_leggings","huntersgates:runeblaze_leggings",List.of("huntersgates:mithril_leggings_blank","huntersgates:runeblaze_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/runeblaze_boots","huntersgates:runeblaze_boots",List.of("huntersgates:mithril_boots_blank","huntersgates:runeblaze_lining"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/adamantite_guardian_lining","huntersgates:adamantite_guardian_lining",List.of("slrforge:armor_lining_b","huntersgates:resonance_crystal"),null,4,160,160),
        new Stage("huntersgates:forgeworks/shaping/adamantite_helmet_blank","huntersgates:adamantite_helmet_blank",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot"),"slrforge:helmet_plate_pattern",4,320,320),
        new Stage("huntersgates:forgeworks/adamantite_guardian_helmet","huntersgates:adamantite_guardian_helmet",List.of("huntersgates:adamantite_helmet_blank","huntersgates:adamantite_guardian_lining"),null,4,160,160),
        new Stage("huntersgates:forgeworks/shaping/adamantite_chestplate_blank","huntersgates:adamantite_chestplate_blank",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot"),"slrforge:chestplate_plate_pattern",4,320,320),
        new Stage("huntersgates:forgeworks/adamantite_guardian_chestplate","huntersgates:adamantite_guardian_chestplate",List.of("huntersgates:adamantite_chestplate_blank","huntersgates:adamantite_guardian_lining"),null,4,160,160),
        new Stage("huntersgates:forgeworks/shaping/adamantite_leggings_blank","huntersgates:adamantite_leggings_blank",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot"),"slrforge:leggings_plate_pattern",4,320,320),
        new Stage("huntersgates:forgeworks/adamantite_guardian_leggings","huntersgates:adamantite_guardian_leggings",List.of("huntersgates:adamantite_leggings_blank","huntersgates:adamantite_guardian_lining"),null,4,160,160),
        new Stage("huntersgates:forgeworks/shaping/adamantite_boots_blank","huntersgates:adamantite_boots_blank",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot"),"slrforge:boots_plate_pattern",4,320,320),
        new Stage("huntersgates:forgeworks/adamantite_guardian_boots","huntersgates:adamantite_guardian_boots",List.of("huntersgates:adamantite_boots_blank","huntersgates:adamantite_guardian_lining"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_arcanist_lining","huntersgates:orichalcum_arcanist_lining",List.of("slrforge:armor_lining_a","huntersgates:resonance_crystal"),null,5,320,320),
        new Stage("huntersgates:forgeworks/shaping/orichalcum_helmet_blank","huntersgates:orichalcum_helmet_blank",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot"),"slrforge:helmet_plate_pattern",5,640,640),
        new Stage("huntersgates:forgeworks/orichalcum_arcanist_helmet","huntersgates:orichalcum_arcanist_helmet",List.of("huntersgates:orichalcum_helmet_blank","huntersgates:orichalcum_arcanist_lining"),null,5,320,320),
        new Stage("huntersgates:forgeworks/shaping/orichalcum_chestplate_blank","huntersgates:orichalcum_chestplate_blank",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot"),"slrforge:chestplate_plate_pattern",5,640,640),
        new Stage("huntersgates:forgeworks/orichalcum_arcanist_chestplate","huntersgates:orichalcum_arcanist_chestplate",List.of("huntersgates:orichalcum_chestplate_blank","huntersgates:orichalcum_arcanist_lining"),null,5,320,320),
        new Stage("huntersgates:forgeworks/shaping/orichalcum_leggings_blank","huntersgates:orichalcum_leggings_blank",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot"),"slrforge:leggings_plate_pattern",5,640,640),
        new Stage("huntersgates:forgeworks/orichalcum_arcanist_leggings","huntersgates:orichalcum_arcanist_leggings",List.of("huntersgates:orichalcum_leggings_blank","huntersgates:orichalcum_arcanist_lining"),null,5,320,320),
        new Stage("huntersgates:forgeworks/shaping/orichalcum_boots_blank","huntersgates:orichalcum_boots_blank",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot"),"slrforge:boots_plate_pattern",5,640,640),
        new Stage("huntersgates:forgeworks/orichalcum_arcanist_boots","huntersgates:orichalcum_arcanist_boots",List.of("huntersgates:orichalcum_boots_blank","huntersgates:orichalcum_arcanist_lining"),null,5,320,320),
        new Stage("huntersgates:forgeworks/preparation/resonant_a_core","huntersgates:resonant_a_core",List.of("huntersgates:resonance_crystal","sololeveling:mana_crystal_a"),null,5,320,320),
        new Stage("huntersgates:forgeworks/preparation/dragon_scale_matrix","huntersgates:dragon_scale_matrix",List.of("huntersgates:young_dragon_scale","huntersgates:orichalcum_ingot"),null,5,160,160),
        new Stage("huntersgates:forgeworks/aegis_frame","huntersgates:aegis_frame",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:resonant_a_core"),null,6,640,640),
        new Stage("huntersgates:forgeworks/phantom_cloak","huntersgates:phantom_cloak",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:resonant_a_core"),null,6,640,640),
        new Stage("huntersgates:forgeworks/regeneration_ring","huntersgates:regeneration_ring",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:resonant_a_core"),null,6,640,640),
        new Stage("huntersgates:forgeworks/guardian_pendant","huntersgates:guardian_pendant",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:resonant_a_core"),null,5,320,320),
        new Stage("huntersgates:forgeworks/mana_crystal_ss","huntersgates:mana_crystal_ss",List.of("sololeveling:mana_crystal_s","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot"),null,6,640,640),
        new Stage("huntersgates:forgeworks/mana_crystal_sss","huntersgates:mana_crystal_sss",List.of("sololeveling:mana_crystal_s","huntersgates:astralite_ingot","huntersgates:astralite_ingot"),null,6,960,960),
        new Stage("huntersgates:forgeworks/mana_crystal_ex","huntersgates:mana_crystal_ex",List.of("sololeveling:mana_crystal_s","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot"),null,6,1280,1280),
        new Stage("huntersgates:forgeworks/mana_crystal_x","huntersgates:mana_crystal_x",List.of("sololeveling:mana_crystal_s","huntersgates:primordium_ingot","huntersgates:primordium_ingot"),null,6,1920,1920),
        new Stage("huntersgates:forgeworks/mana_heart","huntersgates:mana_heart",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:mana_crystal_ss"),null,6,640,640),
        new Stage("huntersgates:forgeworks/shaping/aetherium_vanguard_helmet_blank","huntersgates:aetherium_vanguard_helmet_blank",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot"),"slrforge:helmet_plate_pattern",6,320,320),
        new Stage("huntersgates:forgeworks/aetherium_vanguard_helmet","huntersgates:aetherium_vanguard_helmet",List.of("huntersgates:aetherium_vanguard_helmet_blank","sololeveling:mana_crystal_s"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/aetherium_vanguard_chestplate_blank","huntersgates:aetherium_vanguard_chestplate_blank",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot"),"slrforge:chestplate_plate_pattern",6,320,320),
        new Stage("huntersgates:forgeworks/aetherium_vanguard_chestplate","huntersgates:aetherium_vanguard_chestplate",List.of("huntersgates:aetherium_vanguard_chestplate_blank","sololeveling:mana_crystal_s"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/aetherium_vanguard_leggings_blank","huntersgates:aetherium_vanguard_leggings_blank",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot"),"slrforge:leggings_plate_pattern",6,320,320),
        new Stage("huntersgates:forgeworks/aetherium_vanguard_leggings","huntersgates:aetherium_vanguard_leggings",List.of("huntersgates:aetherium_vanguard_leggings_blank","sololeveling:mana_crystal_s"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/aetherium_vanguard_boots_blank","huntersgates:aetherium_vanguard_boots_blank",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot"),"slrforge:boots_plate_pattern",6,320,320),
        new Stage("huntersgates:forgeworks/aetherium_vanguard_boots","huntersgates:aetherium_vanguard_boots",List.of("huntersgates:aetherium_vanguard_boots_blank","sololeveling:mana_crystal_s"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/abyssium_bastion_helmet_blank","huntersgates:abyssium_bastion_helmet_blank",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot"),"slrforge:helmet_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/abyssium_bastion_helmet","huntersgates:abyssium_bastion_helmet",List.of("huntersgates:abyssium_bastion_helmet_blank","huntersgates:mana_crystal_ss"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/abyssium_bastion_chestplate_blank","huntersgates:abyssium_bastion_chestplate_blank",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot"),"slrforge:chestplate_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/abyssium_bastion_chestplate","huntersgates:abyssium_bastion_chestplate",List.of("huntersgates:abyssium_bastion_chestplate_blank","huntersgates:mana_crystal_ss"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/abyssium_bastion_leggings_blank","huntersgates:abyssium_bastion_leggings_blank",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot"),"slrforge:leggings_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/abyssium_bastion_leggings","huntersgates:abyssium_bastion_leggings",List.of("huntersgates:abyssium_bastion_leggings_blank","huntersgates:mana_crystal_ss"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/abyssium_bastion_boots_blank","huntersgates:abyssium_bastion_boots_blank",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot"),"slrforge:boots_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/abyssium_bastion_boots","huntersgates:abyssium_bastion_boots",List.of("huntersgates:abyssium_bastion_boots_blank","huntersgates:mana_crystal_ss"),null,6,320,320),
        new Stage("huntersgates:forgeworks/shaping/astralite_strider_helmet_blank","huntersgates:astralite_strider_helmet_blank",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot"),"slrforge:helmet_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/astralite_strider_helmet","huntersgates:astralite_strider_helmet",List.of("huntersgates:astralite_strider_helmet_blank","huntersgates:mana_crystal_sss"),null,6,480,480),
        new Stage("huntersgates:forgeworks/shaping/astralite_strider_chestplate_blank","huntersgates:astralite_strider_chestplate_blank",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot"),"slrforge:chestplate_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/astralite_strider_chestplate","huntersgates:astralite_strider_chestplate",List.of("huntersgates:astralite_strider_chestplate_blank","huntersgates:mana_crystal_sss"),null,6,480,480),
        new Stage("huntersgates:forgeworks/shaping/astralite_strider_leggings_blank","huntersgates:astralite_strider_leggings_blank",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot"),"slrforge:leggings_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/astralite_strider_leggings","huntersgates:astralite_strider_leggings",List.of("huntersgates:astralite_strider_leggings_blank","huntersgates:mana_crystal_sss"),null,6,480,480),
        new Stage("huntersgates:forgeworks/shaping/astralite_strider_boots_blank","huntersgates:astralite_strider_boots_blank",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot"),"slrforge:boots_plate_pattern",6,640,640),
        new Stage("huntersgates:forgeworks/astralite_strider_boots","huntersgates:astralite_strider_boots",List.of("huntersgates:astralite_strider_boots_blank","huntersgates:mana_crystal_sss"),null,6,480,480),
        new Stage("huntersgates:forgeworks/shaping/voidsteel_aegis_helmet_blank","huntersgates:voidsteel_aegis_helmet_blank",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot"),"slrforge:helmet_plate_pattern",6,800,800),
        new Stage("huntersgates:forgeworks/voidsteel_aegis_helmet","huntersgates:voidsteel_aegis_helmet",List.of("huntersgates:voidsteel_aegis_helmet_blank","huntersgates:mana_crystal_ex"),null,6,640,640),
        new Stage("huntersgates:forgeworks/shaping/voidsteel_aegis_chestplate_blank","huntersgates:voidsteel_aegis_chestplate_blank",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot"),"slrforge:chestplate_plate_pattern",6,800,800),
        new Stage("huntersgates:forgeworks/voidsteel_aegis_chestplate","huntersgates:voidsteel_aegis_chestplate",List.of("huntersgates:voidsteel_aegis_chestplate_blank","huntersgates:mana_crystal_ex"),null,6,640,640),
        new Stage("huntersgates:forgeworks/shaping/voidsteel_aegis_leggings_blank","huntersgates:voidsteel_aegis_leggings_blank",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot"),"slrforge:leggings_plate_pattern",6,800,800),
        new Stage("huntersgates:forgeworks/voidsteel_aegis_leggings","huntersgates:voidsteel_aegis_leggings",List.of("huntersgates:voidsteel_aegis_leggings_blank","huntersgates:mana_crystal_ex"),null,6,640,640),
        new Stage("huntersgates:forgeworks/shaping/voidsteel_aegis_boots_blank","huntersgates:voidsteel_aegis_boots_blank",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot"),"slrforge:boots_plate_pattern",6,800,800),
        new Stage("huntersgates:forgeworks/voidsteel_aegis_boots","huntersgates:voidsteel_aegis_boots",List.of("huntersgates:voidsteel_aegis_boots_blank","huntersgates:mana_crystal_ex"),null,6,640,640),
        new Stage("huntersgates:forgeworks/shaping/primordium_warden_helmet_blank","huntersgates:primordium_warden_helmet_blank",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot"),"slrforge:helmet_plate_pattern",6,960,960),
        new Stage("huntersgates:forgeworks/primordium_warden_helmet","huntersgates:primordium_warden_helmet",List.of("huntersgates:primordium_warden_helmet_blank","huntersgates:mana_crystal_x"),null,6,960,960),
        new Stage("huntersgates:forgeworks/shaping/primordium_warden_chestplate_blank","huntersgates:primordium_warden_chestplate_blank",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot"),"slrforge:chestplate_plate_pattern",6,960,960),
        new Stage("huntersgates:forgeworks/primordium_warden_chestplate","huntersgates:primordium_warden_chestplate",List.of("huntersgates:primordium_warden_chestplate_blank","huntersgates:mana_crystal_x"),null,6,960,960),
        new Stage("huntersgates:forgeworks/shaping/primordium_warden_leggings_blank","huntersgates:primordium_warden_leggings_blank",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot"),"slrforge:leggings_plate_pattern",6,960,960),
        new Stage("huntersgates:forgeworks/primordium_warden_leggings","huntersgates:primordium_warden_leggings",List.of("huntersgates:primordium_warden_leggings_blank","huntersgates:mana_crystal_x"),null,6,960,960),
        new Stage("huntersgates:forgeworks/shaping/primordium_warden_boots_blank","huntersgates:primordium_warden_boots_blank",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot"),"slrforge:boots_plate_pattern",6,960,960),
        new Stage("huntersgates:forgeworks/primordium_warden_boots","huntersgates:primordium_warden_boots",List.of("huntersgates:primordium_warden_boots_blank","huntersgates:mana_crystal_x"),null,6,960,960),
        new Stage("huntersgates:forgeworks/preparation/spatial_compass_focus","huntersgates:spatial_compass_focus",List.of("sololeveling:mana_crystal_a","minecraft:compass"),null,5,240,240),
        new Stage("huntersgates:forgeworks/spatial_compass","huntersgates:spatial_compass",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:spatial_compass_focus"),null,5,240,240),
        new Stage("huntersgates:forgeworks/preparation/astral_compass_focus","huntersgates:astral_compass_focus",List.of("huntersgates:mana_crystal_ss","minecraft:compass"),null,6,400,400),
        new Stage("huntersgates:forgeworks/astral_compass","huntersgates:astral_compass",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:astral_compass_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/dimensional_ring_focus","huntersgates:dimensional_ring_focus",List.of("sololeveling:mana_crystal_s","minecraft:ender_pearl"),null,6,320,320),
        new Stage("huntersgates:forgeworks/dimensional_ring","huntersgates:dimensional_ring",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:dimensional_ring_focus"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/voidstep_ring_focus","huntersgates:voidstep_ring_focus",List.of("huntersgates:mana_crystal_ex","minecraft:ender_pearl"),null,6,640,640),
        new Stage("huntersgates:forgeworks/voidstep_ring","huntersgates:voidstep_ring",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidstep_ring_focus"),null,6,640,640),
        new Stage("huntersgates:forgeworks/preparation/suppression_bracelet_focus","huntersgates:suppression_bracelet_focus",List.of("sololeveling:mana_crystal_a","minecraft:fermented_spider_eye"),null,5,240,240),
        new Stage("huntersgates:forgeworks/suppression_bracelet","huntersgates:suppression_bracelet",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:suppression_bracelet_focus"),null,5,240,240),
        new Stage("huntersgates:forgeworks/preparation/nullstrike_bracelet_focus","huntersgates:nullstrike_bracelet_focus",List.of("huntersgates:mana_crystal_sss","minecraft:fermented_spider_eye"),null,6,480,480),
        new Stage("huntersgates:forgeworks/nullstrike_bracelet","huntersgates:nullstrike_bracelet",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:nullstrike_bracelet_focus"),null,6,480,480),
        new Stage("huntersgates:forgeworks/preparation/kinetic_gauntlet_focus","huntersgates:kinetic_gauntlet_focus",List.of("sololeveling:mana_crystal_b","minecraft:piston"),null,4,160,160),
        new Stage("huntersgates:forgeworks/kinetic_gauntlet","huntersgates:kinetic_gauntlet",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:kinetic_gauntlet_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/titan_gauntlet_focus","huntersgates:titan_gauntlet_focus",List.of("huntersgates:mana_crystal_x","minecraft:piston"),null,6,960,960),
        new Stage("huntersgates:forgeworks/titan_gauntlet","huntersgates:titan_gauntlet",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:titan_gauntlet_focus"),null,6,960,960),
        new Stage("huntersgates:forgeworks/preparation/ember_ward_focus","huntersgates:ember_ward_focus",List.of("sololeveling:mana_crystal_b","minecraft:magma_cream"),null,4,160,160),
        new Stage("huntersgates:forgeworks/ember_ward","huntersgates:ember_ward",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:ember_ward_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/inferno_ward_focus","huntersgates:inferno_ward_focus",List.of("sololeveling:mana_crystal_s","minecraft:magma_cream"),null,6,320,320),
        new Stage("huntersgates:forgeworks/inferno_ward","huntersgates:inferno_ward",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:inferno_ward_focus"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/tidal_pendant_focus","huntersgates:tidal_pendant_focus",List.of("sololeveling:mana_crystal_c","minecraft:nautilus_shell"),null,3,80,80),
        new Stage("huntersgates:forgeworks/tidal_pendant","huntersgates:tidal_pendant",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:tidal_pendant_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/abyss_diver_pendant_focus","huntersgates:abyss_diver_pendant_focus",List.of("sololeveling:mana_crystal_a","minecraft:nautilus_shell"),null,5,240,240),
        new Stage("huntersgates:forgeworks/abyss_diver_pendant","huntersgates:abyss_diver_pendant",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:abyss_diver_pendant_focus"),null,5,240,240),
        new Stage("huntersgates:forgeworks/preparation/windstep_ring_focus","huntersgates:windstep_ring_focus",List.of("sololeveling:mana_crystal_c","minecraft:sugar"),null,3,80,80),
        new Stage("huntersgates:forgeworks/windstep_ring","huntersgates:windstep_ring",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:windstep_ring_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/gale_strider_ring_focus","huntersgates:gale_strider_ring_focus",List.of("sololeveling:mana_crystal_s","minecraft:sugar"),null,6,320,320),
        new Stage("huntersgates:forgeworks/gale_strider_ring","huntersgates:gale_strider_ring",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:gale_strider_ring_focus"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/feather_charm_focus","huntersgates:feather_charm_focus",List.of("sololeveling:mana_crystal_c","minecraft:phantom_membrane"),null,3,80,80),
        new Stage("huntersgates:forgeworks/feather_charm","huntersgates:feather_charm",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:feather_charm_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/skyfall_cloak_focus","huntersgates:skyfall_cloak_focus",List.of("huntersgates:mana_crystal_ss","minecraft:phantom_membrane"),null,6,400,400),
        new Stage("huntersgates:forgeworks/skyfall_cloak","huntersgates:skyfall_cloak",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:skyfall_cloak_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/miners_seal_focus","huntersgates:miners_seal_focus",List.of("sololeveling:mana_crystal_b","minecraft:clock"),null,4,160,160),
        new Stage("huntersgates:forgeworks/miners_seal","huntersgates:miners_seal",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:miners_seal_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/deepforge_seal_focus","huntersgates:deepforge_seal_focus",List.of("sololeveling:mana_crystal_a","minecraft:clock"),null,5,240,240),
        new Stage("huntersgates:forgeworks/deepforge_seal","huntersgates:deepforge_seal",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:deepforge_seal_focus"),null,5,240,240),
        new Stage("huntersgates:forgeworks/preparation/clarity_pendant_focus","huntersgates:clarity_pendant_focus",List.of("sololeveling:mana_crystal_a","minecraft:honey_bottle"),null,5,240,240),
        new Stage("huntersgates:forgeworks/clarity_pendant","huntersgates:clarity_pendant",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:clarity_pendant_focus"),null,5,240,240),
        new Stage("huntersgates:forgeworks/preparation/purifying_amulet_focus","huntersgates:purifying_amulet_focus",List.of("huntersgates:mana_crystal_x","minecraft:honey_bottle"),null,6,960,960),
        new Stage("huntersgates:forgeworks/purifying_amulet","huntersgates:purifying_amulet",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:purifying_amulet_focus"),null,6,960,960),
        new Stage("huntersgates:forgeworks/preparation/mercy_pendant_focus","huntersgates:mercy_pendant_focus",List.of("sololeveling:mana_crystal_c","minecraft:glistering_melon_slice"),null,3,80,80),
        new Stage("huntersgates:forgeworks/mercy_pendant","huntersgates:mercy_pendant",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mercy_pendant_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/lifeweaver_pendant_focus","huntersgates:lifeweaver_pendant_focus",List.of("sololeveling:mana_crystal_s","minecraft:glistering_melon_slice"),null,6,320,320),
        new Stage("huntersgates:forgeworks/lifeweaver_pendant","huntersgates:lifeweaver_pendant",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:lifeweaver_pendant_focus"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/frost_ward_focus","huntersgates:frost_ward_focus",List.of("sololeveling:mana_crystal_b","minecraft:snowball"),null,4,160,160),
        new Stage("huntersgates:forgeworks/frost_ward","huntersgates:frost_ward",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:frost_ward_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/nightglass_charm_focus","huntersgates:nightglass_charm_focus",List.of("sololeveling:mana_crystal_c","minecraft:golden_carrot"),null,3,80,80),
        new Stage("huntersgates:forgeworks/nightglass_charm","huntersgates:nightglass_charm",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:nightglass_charm_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/eclipse_lens_focus","huntersgates:eclipse_lens_focus",List.of("sololeveling:mana_crystal_a","minecraft:golden_carrot"),null,5,240,240),
        new Stage("huntersgates:forgeworks/eclipse_lens","huntersgates:eclipse_lens",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:eclipse_lens_focus"),null,5,240,240),
        new Stage("huntersgates:forgeworks/preparation/bastion_ring_focus","huntersgates:bastion_ring_focus",List.of("sololeveling:mana_crystal_b","minecraft:shulker_shell"),null,4,160,160),
        new Stage("huntersgates:forgeworks/bastion_ring","huntersgates:bastion_ring",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:bastion_ring_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/citadel_ring_focus","huntersgates:citadel_ring_focus",List.of("huntersgates:mana_crystal_ss","minecraft:shulker_shell"),null,6,400,400),
        new Stage("huntersgates:forgeworks/citadel_ring","huntersgates:citadel_ring",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:citadel_ring_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/springheel_ring_focus","huntersgates:springheel_ring_focus",List.of("sololeveling:mana_crystal_c","minecraft:rabbit_foot"),null,3,80,80),
        new Stage("huntersgates:forgeworks/springheel_ring","huntersgates:springheel_ring",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:springheel_ring_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/skyrunner_band_focus","huntersgates:skyrunner_band_focus",List.of("sololeveling:mana_crystal_s","minecraft:rabbit_foot"),null,6,320,320),
        new Stage("huntersgates:forgeworks/skyrunner_band","huntersgates:skyrunner_band",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:skyrunner_band_focus"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/valor_band_focus","huntersgates:valor_band_focus",List.of("sololeveling:mana_crystal_b","minecraft:blaze_powder"),null,4,160,160),
        new Stage("huntersgates:forgeworks/valor_band","huntersgates:valor_band",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:valor_band_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/warheart_band_focus","huntersgates:warheart_band_focus",List.of("huntersgates:mana_crystal_ss","minecraft:blaze_powder"),null,6,400,400),
        new Stage("huntersgates:forgeworks/warheart_band","huntersgates:warheart_band",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:warheart_band_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/cinderbreak_seal_focus","huntersgates:cinderbreak_seal_focus",List.of("sololeveling:mana_crystal_b","minecraft:wet_sponge"),null,4,160,160),
        new Stage("huntersgates:forgeworks/cinderbreak_seal","huntersgates:cinderbreak_seal",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:cinderbreak_seal_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/ashen_refuge_focus","huntersgates:ashen_refuge_focus",List.of("sololeveling:mana_crystal_s","minecraft:wet_sponge"),null,6,320,320),
        new Stage("huntersgates:forgeworks/ashen_refuge","huntersgates:ashen_refuge",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:ashen_refuge_focus"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/breathstone_focus","huntersgates:breathstone_focus",List.of("sololeveling:mana_crystal_c","minecraft:kelp"),null,3,80,80),
        new Stage("huntersgates:forgeworks/breathstone","huntersgates:breathstone",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:breathstone_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/abyssal_lung_focus","huntersgates:abyssal_lung_focus",List.of("huntersgates:mana_crystal_ss","minecraft:kelp"),null,6,400,400),
        new Stage("huntersgates:forgeworks/abyssal_lung","huntersgates:abyssal_lung",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssal_lung_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/hunters_mark_focus","huntersgates:hunters_mark_focus",List.of("sololeveling:mana_crystal_a","minecraft:spectral_arrow"),null,5,240,240),
        new Stage("huntersgates:forgeworks/hunters_mark","huntersgates:hunters_mark",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:hunters_mark_focus"),null,5,240,240),
        new Stage("huntersgates:forgeworks/preparation/truthseeker_eye_focus","huntersgates:truthseeker_eye_focus",List.of("huntersgates:mana_crystal_ss","minecraft:spectral_arrow"),null,6,400,400),
        new Stage("huntersgates:forgeworks/truthseeker_eye","huntersgates:truthseeker_eye",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:truthseeker_eye_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/snare_seal_focus","huntersgates:snare_seal_focus",List.of("sololeveling:mana_crystal_b","minecraft:cobweb"),null,4,160,160),
        new Stage("huntersgates:forgeworks/snare_seal","huntersgates:snare_seal",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:snare_seal_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/gravitic_binding_focus","huntersgates:gravitic_binding_focus",List.of("huntersgates:mana_crystal_sss","minecraft:cobweb"),null,6,480,480),
        new Stage("huntersgates:forgeworks/gravitic_binding","huntersgates:gravitic_binding",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:gravitic_binding_focus"),null,6,480,480),
        new Stage("huntersgates:forgeworks/preparation/field_medic_charm_focus","huntersgates:field_medic_charm_focus",List.of("sololeveling:mana_crystal_c","minecraft:ghast_tear"),null,3,80,80),
        new Stage("huntersgates:forgeworks/field_medic_charm","huntersgates:field_medic_charm",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:field_medic_charm_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/lifebond_pendant_focus","huntersgates:lifebond_pendant_focus",List.of("sololeveling:mana_crystal_s","minecraft:ghast_tear"),null,6,320,320),
        new Stage("huntersgates:forgeworks/lifebond_pendant","huntersgates:lifebond_pendant",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:lifebond_pendant_focus"),null,6,320,320),
        new Stage("huntersgates:forgeworks/preparation/purity_seal_focus","huntersgates:purity_seal_focus",List.of("sololeveling:mana_crystal_b","minecraft:honeycomb"),null,4,160,160),
        new Stage("huntersgates:forgeworks/purity_seal","huntersgates:purity_seal",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:purity_seal_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/sanctum_relic_focus","huntersgates:sanctum_relic_focus",List.of("huntersgates:mana_crystal_x","minecraft:honeycomb"),null,6,960,960),
        new Stage("huntersgates:forgeworks/sanctum_relic","huntersgates:sanctum_relic",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:sanctum_relic_focus"),null,6,960,960),
        new Stage("huntersgates:forgeworks/preparation/scouts_beacon_focus","huntersgates:scouts_beacon_focus",List.of("sololeveling:mana_crystal_c","minecraft:redstone"),null,3,80,80),
        new Stage("huntersgates:forgeworks/scouts_beacon","huntersgates:scouts_beacon",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:scouts_beacon_focus"),null,3,80,80),
        new Stage("huntersgates:forgeworks/preparation/pathfinder_standard_focus","huntersgates:pathfinder_standard_focus",List.of("huntersgates:mana_crystal_ss","minecraft:redstone"),null,6,400,400),
        new Stage("huntersgates:forgeworks/pathfinder_standard","huntersgates:pathfinder_standard",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:pathfinder_standard_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/iron_covenant_focus","huntersgates:iron_covenant_focus",List.of("sololeveling:mana_crystal_b","minecraft:golden_apple"),null,4,160,160),
        new Stage("huntersgates:forgeworks/iron_covenant","huntersgates:iron_covenant",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:iron_covenant_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/bulwark_emblem_focus","huntersgates:bulwark_emblem_focus",List.of("huntersgates:mana_crystal_sss","minecraft:golden_apple"),null,6,480,480),
        new Stage("huntersgates:forgeworks/bulwark_emblem","huntersgates:bulwark_emblem",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:bulwark_emblem_focus"),null,6,480,480),
        new Stage("huntersgates:forgeworks/preparation/frostbind_sigil_focus","huntersgates:frostbind_sigil_focus",List.of("sololeveling:mana_crystal_b","minecraft:packed_ice"),null,4,160,160),
        new Stage("huntersgates:forgeworks/frostbind_sigil","huntersgates:frostbind_sigil",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:frostbind_sigil_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/winters_grasp_focus","huntersgates:winters_grasp_focus",List.of("huntersgates:mana_crystal_sss","minecraft:packed_ice"),null,6,480,480),
        new Stage("huntersgates:forgeworks/winters_grasp","huntersgates:winters_grasp",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:winters_grasp_focus"),null,6,480,480),
        new Stage("huntersgates:forgeworks/preparation/emberfang_seal_focus","huntersgates:emberfang_seal_focus",List.of("sololeveling:mana_crystal_b","minecraft:fire_charge"),null,4,160,160),
        new Stage("huntersgates:forgeworks/emberfang_seal","huntersgates:emberfang_seal",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:emberfang_seal_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/dragonfire_signet_focus","huntersgates:dragonfire_signet_focus",List.of("huntersgates:mana_crystal_ss","minecraft:fire_charge"),null,6,400,400),
        new Stage("huntersgates:forgeworks/dragonfire_signet","huntersgates:dragonfire_signet",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:dragonfire_signet_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/preparation/argentite_battleaxe_haft","huntersgates:argentite_battleaxe_haft",List.of("slrforge:handle_d","sololeveling:mana_crystal_d"),null,2,60,60),
        new Stage("huntersgates:forgeworks/argentite_battleaxe","huntersgates:argentite_battleaxe",List.of("huntersgates:argentite_ingot","huntersgates:argentite_ingot","huntersgates:argentite_ingot","huntersgates:argentite_battleaxe_haft"),null,2,60,60),
        new Stage("huntersgates:forgeworks/preparation/mithril_waraxe_haft","huntersgates:mithril_waraxe_haft",List.of("slrforge:handle_c","sololeveling:mana_crystal_c"),null,3,100,100),
        new Stage("huntersgates:forgeworks/mithril_waraxe","huntersgates:mithril_waraxe",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_waraxe_haft"),null,3,100,100),
        new Stage("huntersgates:forgeworks/preparation/adamantite_cleaver_haft","huntersgates:adamantite_cleaver_haft",List.of("slrforge:handle_b","sololeveling:mana_crystal_b"),null,4,200,200),
        new Stage("huntersgates:forgeworks/adamantite_cleaver","huntersgates:adamantite_cleaver",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_cleaver_haft"),null,4,200,200),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_executioner_haft","huntersgates:orichalcum_executioner_haft",List.of("slrforge:handle_a","sololeveling:mana_crystal_a"),null,5,320,320),
        new Stage("huntersgates:forgeworks/orichalcum_executioner","huntersgates:orichalcum_executioner",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_executioner_haft"),null,5,320,320),
        new Stage("huntersgates:forgeworks/preparation/aetherium_battleaxe_haft","huntersgates:aetherium_battleaxe_haft",List.of("slrforge:handle_s","sololeveling:mana_crystal_s"),null,6,640,640),
        new Stage("huntersgates:forgeworks/aetherium_battleaxe","huntersgates:aetherium_battleaxe",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_battleaxe_haft"),null,6,640,640),
        new Stage("huntersgates:forgeworks/preparation/abyssium_waraxe_haft","huntersgates:abyssium_waraxe_haft",List.of("slrforge:handle_s","huntersgates:mana_crystal_ss"),null,6,720,720),
        new Stage("huntersgates:forgeworks/abyssium_waraxe","huntersgates:abyssium_waraxe",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_waraxe_haft"),null,6,720,720),
        new Stage("huntersgates:forgeworks/preparation/astralite_cleaver_haft","huntersgates:astralite_cleaver_haft",List.of("slrforge:handle_s","huntersgates:mana_crystal_sss"),null,6,880,880),
        new Stage("huntersgates:forgeworks/astralite_cleaver","huntersgates:astralite_cleaver",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_cleaver_haft"),null,6,880,880),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_executioner_haft","huntersgates:voidsteel_executioner_haft",List.of("slrforge:handle_s","huntersgates:mana_crystal_ex"),null,6,1100,1100),
        new Stage("huntersgates:forgeworks/voidsteel_executioner","huntersgates:voidsteel_executioner",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_executioner_haft"),null,6,1100,1100),
        new Stage("huntersgates:forgeworks/preparation/primordium_worldsplitter_haft","huntersgates:primordium_worldsplitter_haft",List.of("slrforge:handle_s","huntersgates:mana_crystal_x"),null,6,1440,1440),
        new Stage("huntersgates:forgeworks/primordium_worldsplitter","huntersgates:primordium_worldsplitter",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_worldsplitter_haft"),null,6,1440,1440),
        new Stage("huntersgates:forgeworks/preparation/argentite_spear_tip_focus","huntersgates:argentite_spear_tip_focus",List.of("sololeveling:mana_crystal_d","minecraft:flint"),null,2,55,55),
        new Stage("huntersgates:forgeworks/preparation/argentite_spear_shaft","huntersgates:argentite_spear_shaft",List.of("slrforge:handle_d","huntersgates:argentite_spear_tip_focus"),null,2,55,55),
        new Stage("huntersgates:forgeworks/argentite_spear","huntersgates:argentite_spear",List.of("huntersgates:argentite_ingot","huntersgates:argentite_ingot","huntersgates:argentite_spear_shaft"),null,2,55,55),
        new Stage("huntersgates:forgeworks/preparation/mithril_lance_tip_focus","huntersgates:mithril_lance_tip_focus",List.of("sololeveling:mana_crystal_c","minecraft:flint"),null,3,85,85),
        new Stage("huntersgates:forgeworks/preparation/mithril_lance_shaft","huntersgates:mithril_lance_shaft",List.of("slrforge:handle_c","huntersgates:mithril_lance_tip_focus"),null,3,85,85),
        new Stage("huntersgates:forgeworks/mithril_lance","huntersgates:mithril_lance",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_lance_shaft"),null,3,85,85),
        new Stage("huntersgates:forgeworks/preparation/adamantite_halberd_tip_focus","huntersgates:adamantite_halberd_tip_focus",List.of("sololeveling:mana_crystal_b","minecraft:flint"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/adamantite_halberd_shaft","huntersgates:adamantite_halberd_shaft",List.of("slrforge:handle_b","huntersgates:adamantite_halberd_tip_focus"),null,4,160,160),
        new Stage("huntersgates:forgeworks/adamantite_halberd","huntersgates:adamantite_halberd",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_halberd_shaft"),null,4,160,160),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_glaive_tip_focus","huntersgates:orichalcum_glaive_tip_focus",List.of("sololeveling:mana_crystal_a","minecraft:flint"),null,5,260,260),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_glaive_shaft","huntersgates:orichalcum_glaive_shaft",List.of("slrforge:handle_a","huntersgates:orichalcum_glaive_tip_focus"),null,5,260,260),
        new Stage("huntersgates:forgeworks/orichalcum_glaive","huntersgates:orichalcum_glaive",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_glaive_shaft"),null,5,260,260),
        new Stage("huntersgates:forgeworks/preparation/aetherium_spear_tip_focus","huntersgates:aetherium_spear_tip_focus",List.of("sololeveling:mana_crystal_s","minecraft:flint"),null,6,480,480),
        new Stage("huntersgates:forgeworks/preparation/aetherium_spear_shaft","huntersgates:aetherium_spear_shaft",List.of("slrforge:handle_s","huntersgates:aetherium_spear_tip_focus"),null,6,480,480),
        new Stage("huntersgates:forgeworks/aetherium_spear","huntersgates:aetherium_spear",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_spear_shaft"),null,6,480,480),
        new Stage("huntersgates:forgeworks/preparation/abyssium_lance_tip_focus","huntersgates:abyssium_lance_tip_focus",List.of("huntersgates:mana_crystal_ss","minecraft:flint"),null,6,600,600),
        new Stage("huntersgates:forgeworks/preparation/abyssium_lance_shaft","huntersgates:abyssium_lance_shaft",List.of("slrforge:handle_s","huntersgates:abyssium_lance_tip_focus"),null,6,600,600),
        new Stage("huntersgates:forgeworks/abyssium_lance","huntersgates:abyssium_lance",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_lance_shaft"),null,6,600,600),
        new Stage("huntersgates:forgeworks/preparation/astralite_halberd_tip_focus","huntersgates:astralite_halberd_tip_focus",List.of("huntersgates:mana_crystal_sss","minecraft:flint"),null,6,760,760),
        new Stage("huntersgates:forgeworks/preparation/astralite_halberd_shaft","huntersgates:astralite_halberd_shaft",List.of("slrforge:handle_s","huntersgates:astralite_halberd_tip_focus"),null,6,760,760),
        new Stage("huntersgates:forgeworks/astralite_halberd","huntersgates:astralite_halberd",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_halberd_shaft"),null,6,760,760),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_glaive_tip_focus","huntersgates:voidsteel_glaive_tip_focus",List.of("huntersgates:mana_crystal_ex","minecraft:flint"),null,6,950,950),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_glaive_shaft","huntersgates:voidsteel_glaive_shaft",List.of("slrforge:handle_s","huntersgates:voidsteel_glaive_tip_focus"),null,6,950,950),
        new Stage("huntersgates:forgeworks/voidsteel_glaive","huntersgates:voidsteel_glaive",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_glaive_shaft"),null,6,950,950),
        new Stage("huntersgates:forgeworks/preparation/primordium_skyspike_tip_focus","huntersgates:primordium_skyspike_tip_focus",List.of("huntersgates:mana_crystal_x","minecraft:flint"),null,6,1200,1200),
        new Stage("huntersgates:forgeworks/preparation/primordium_skyspike_shaft","huntersgates:primordium_skyspike_shaft",List.of("slrforge:handle_s","huntersgates:primordium_skyspike_tip_focus"),null,6,1200,1200),
        new Stage("huntersgates:forgeworks/primordium_skyspike","huntersgates:primordium_skyspike",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_skyspike_shaft"),null,6,1200,1200),
        new Stage("huntersgates:forgeworks/preparation/argentite_katana_wrap_focus","huntersgates:argentite_katana_wrap_focus",List.of("sololeveling:mana_crystal_d","minecraft:leather"),null,2,65,65),
        new Stage("huntersgates:forgeworks/preparation/argentite_katana_wrapped_grip","huntersgates:argentite_katana_wrapped_grip",List.of("slrforge:handle_d","huntersgates:argentite_katana_wrap_focus"),null,2,65,65),
        new Stage("huntersgates:forgeworks/argentite_katana","huntersgates:argentite_katana",List.of("huntersgates:argentite_ingot","huntersgates:argentite_ingot","huntersgates:argentite_katana_wrapped_grip"),null,2,65,65),
        new Stage("huntersgates:forgeworks/preparation/mithril_moonblade_wrap_focus","huntersgates:mithril_moonblade_wrap_focus",List.of("sololeveling:mana_crystal_c","minecraft:leather"),null,3,100,100),
        new Stage("huntersgates:forgeworks/preparation/mithril_moonblade_wrapped_grip","huntersgates:mithril_moonblade_wrapped_grip",List.of("slrforge:handle_c","huntersgates:mithril_moonblade_wrap_focus"),null,3,100,100),
        new Stage("huntersgates:forgeworks/mithril_moonblade","huntersgates:mithril_moonblade",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_moonblade_wrapped_grip"),null,3,100,100),
        new Stage("huntersgates:forgeworks/preparation/adamantite_crimson_edge_wrap_focus","huntersgates:adamantite_crimson_edge_wrap_focus",List.of("sololeveling:mana_crystal_b","minecraft:leather"),null,4,180,180),
        new Stage("huntersgates:forgeworks/preparation/adamantite_crimson_edge_wrapped_grip","huntersgates:adamantite_crimson_edge_wrapped_grip",List.of("slrforge:handle_b","huntersgates:adamantite_crimson_edge_wrap_focus"),null,4,180,180),
        new Stage("huntersgates:forgeworks/adamantite_crimson_edge","huntersgates:adamantite_crimson_edge",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_crimson_edge_wrapped_grip"),null,4,180,180),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_sunblade_wrap_focus","huntersgates:orichalcum_sunblade_wrap_focus",List.of("sololeveling:mana_crystal_a","minecraft:leather"),null,5,290,290),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_sunblade_wrapped_grip","huntersgates:orichalcum_sunblade_wrapped_grip",List.of("slrforge:handle_a","huntersgates:orichalcum_sunblade_wrap_focus"),null,5,290,290),
        new Stage("huntersgates:forgeworks/orichalcum_sunblade","huntersgates:orichalcum_sunblade",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_sunblade_wrapped_grip"),null,5,290,290),
        new Stage("huntersgates:forgeworks/preparation/aetherium_storm_katana_wrap_focus","huntersgates:aetherium_storm_katana_wrap_focus",List.of("sololeveling:mana_crystal_s","minecraft:leather"),null,6,540,540),
        new Stage("huntersgates:forgeworks/preparation/aetherium_storm_katana_wrapped_grip","huntersgates:aetherium_storm_katana_wrapped_grip",List.of("slrforge:handle_s","huntersgates:aetherium_storm_katana_wrap_focus"),null,6,540,540),
        new Stage("huntersgates:forgeworks/aetherium_storm_katana","huntersgates:aetherium_storm_katana",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_storm_katana_wrapped_grip"),null,6,540,540),
        new Stage("huntersgates:forgeworks/preparation/abyssium_nightfang_wrap_focus","huntersgates:abyssium_nightfang_wrap_focus",List.of("huntersgates:mana_crystal_ss","minecraft:leather"),null,6,680,680),
        new Stage("huntersgates:forgeworks/preparation/abyssium_nightfang_wrapped_grip","huntersgates:abyssium_nightfang_wrapped_grip",List.of("slrforge:handle_s","huntersgates:abyssium_nightfang_wrap_focus"),null,6,680,680),
        new Stage("huntersgates:forgeworks/abyssium_nightfang","huntersgates:abyssium_nightfang",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_nightfang_wrapped_grip"),null,6,680,680),
        new Stage("huntersgates:forgeworks/preparation/astralite_starcleaver_wrap_focus","huntersgates:astralite_starcleaver_wrap_focus",List.of("huntersgates:mana_crystal_sss","minecraft:leather"),null,6,850,850),
        new Stage("huntersgates:forgeworks/preparation/astralite_starcleaver_wrapped_grip","huntersgates:astralite_starcleaver_wrapped_grip",List.of("slrforge:handle_s","huntersgates:astralite_starcleaver_wrap_focus"),null,6,850,850),
        new Stage("huntersgates:forgeworks/astralite_starcleaver","huntersgates:astralite_starcleaver",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_starcleaver_wrapped_grip"),null,6,850,850),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_eclipse_wrap_focus","huntersgates:voidsteel_eclipse_wrap_focus",List.of("huntersgates:mana_crystal_ex","minecraft:leather"),null,6,1050,1050),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_eclipse_wrapped_grip","huntersgates:voidsteel_eclipse_wrapped_grip",List.of("slrforge:handle_s","huntersgates:voidsteel_eclipse_wrap_focus"),null,6,1050,1050),
        new Stage("huntersgates:forgeworks/voidsteel_eclipse","huntersgates:voidsteel_eclipse",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_eclipse_wrapped_grip"),null,6,1050,1050),
        new Stage("huntersgates:forgeworks/preparation/primordium_heavens_edge_wrap_focus","huntersgates:primordium_heavens_edge_wrap_focus",List.of("huntersgates:mana_crystal_x","minecraft:leather"),null,6,1350,1350),
        new Stage("huntersgates:forgeworks/preparation/primordium_heavens_edge_wrapped_grip","huntersgates:primordium_heavens_edge_wrapped_grip",List.of("slrforge:handle_s","huntersgates:primordium_heavens_edge_wrap_focus"),null,6,1350,1350),
        new Stage("huntersgates:forgeworks/primordium_heavens_edge","huntersgates:primordium_heavens_edge",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_heavens_edge_wrapped_grip"),null,6,1350,1350),
        new Stage("huntersgates:forgeworks/preparation/argentite_mace_impact_core","huntersgates:argentite_mace_impact_core",List.of("sololeveling:mana_crystal_d","minecraft:iron_nugget"),null,2,80,80),
        new Stage("huntersgates:forgeworks/preparation/argentite_mace_balanced_haft","huntersgates:argentite_mace_balanced_haft",List.of("slrforge:handle_d","huntersgates:argentite_mace_impact_core"),null,2,80,80),
        new Stage("huntersgates:forgeworks/argentite_mace","huntersgates:argentite_mace",List.of("huntersgates:argentite_ingot","huntersgates:argentite_ingot","huntersgates:argentite_ingot","huntersgates:argentite_mace_balanced_haft"),null,2,80,80),
        new Stage("huntersgates:forgeworks/preparation/mithril_warhammer_impact_core","huntersgates:mithril_warhammer_impact_core",List.of("sololeveling:mana_crystal_c","minecraft:iron_nugget"),null,3,120,120),
        new Stage("huntersgates:forgeworks/preparation/mithril_warhammer_balanced_haft","huntersgates:mithril_warhammer_balanced_haft",List.of("slrforge:handle_c","huntersgates:mithril_warhammer_impact_core"),null,3,120,120),
        new Stage("huntersgates:forgeworks/mithril_warhammer","huntersgates:mithril_warhammer",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_warhammer_balanced_haft"),null,3,120,120),
        new Stage("huntersgates:forgeworks/preparation/adamantite_maul_impact_core","huntersgates:adamantite_maul_impact_core",List.of("sololeveling:mana_crystal_b","minecraft:iron_nugget"),null,4,220,220),
        new Stage("huntersgates:forgeworks/preparation/adamantite_maul_balanced_haft","huntersgates:adamantite_maul_balanced_haft",List.of("slrforge:handle_b","huntersgates:adamantite_maul_impact_core"),null,4,220,220),
        new Stage("huntersgates:forgeworks/adamantite_maul","huntersgates:adamantite_maul",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_maul_balanced_haft"),null,4,220,220),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_sun_mace_impact_core","huntersgates:orichalcum_sun_mace_impact_core",List.of("sololeveling:mana_crystal_a","minecraft:iron_nugget"),null,5,360,360),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_sun_mace_balanced_haft","huntersgates:orichalcum_sun_mace_balanced_haft",List.of("slrforge:handle_a","huntersgates:orichalcum_sun_mace_impact_core"),null,5,360,360),
        new Stage("huntersgates:forgeworks/orichalcum_sun_mace","huntersgates:orichalcum_sun_mace",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_sun_mace_balanced_haft"),null,5,360,360),
        new Stage("huntersgates:forgeworks/preparation/aetherium_thunderhammer_impact_core","huntersgates:aetherium_thunderhammer_impact_core",List.of("sololeveling:mana_crystal_s","minecraft:iron_nugget"),null,6,700,700),
        new Stage("huntersgates:forgeworks/preparation/aetherium_thunderhammer_balanced_haft","huntersgates:aetherium_thunderhammer_balanced_haft",List.of("slrforge:handle_s","huntersgates:aetherium_thunderhammer_impact_core"),null,6,700,700),
        new Stage("huntersgates:forgeworks/aetherium_thunderhammer","huntersgates:aetherium_thunderhammer",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_thunderhammer_balanced_haft"),null,6,700,700),
        new Stage("huntersgates:forgeworks/preparation/abyssium_gravity_maul_impact_core","huntersgates:abyssium_gravity_maul_impact_core",List.of("huntersgates:mana_crystal_ss","minecraft:iron_nugget"),null,6,800,800),
        new Stage("huntersgates:forgeworks/preparation/abyssium_gravity_maul_balanced_haft","huntersgates:abyssium_gravity_maul_balanced_haft",List.of("slrforge:handle_s","huntersgates:abyssium_gravity_maul_impact_core"),null,6,800,800),
        new Stage("huntersgates:forgeworks/abyssium_gravity_maul","huntersgates:abyssium_gravity_maul",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_gravity_maul_balanced_haft"),null,6,800,800),
        new Stage("huntersgates:forgeworks/preparation/astralite_comet_mace_impact_core","huntersgates:astralite_comet_mace_impact_core",List.of("huntersgates:mana_crystal_sss","minecraft:iron_nugget"),null,6,980,980),
        new Stage("huntersgates:forgeworks/preparation/astralite_comet_mace_balanced_haft","huntersgates:astralite_comet_mace_balanced_haft",List.of("slrforge:handle_s","huntersgates:astralite_comet_mace_impact_core"),null,6,980,980),
        new Stage("huntersgates:forgeworks/astralite_comet_mace","huntersgates:astralite_comet_mace",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_comet_mace_balanced_haft"),null,6,980,980),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_dreadhammer_impact_core","huntersgates:voidsteel_dreadhammer_impact_core",List.of("huntersgates:mana_crystal_ex","minecraft:iron_nugget"),null,6,1250,1250),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_dreadhammer_balanced_haft","huntersgates:voidsteel_dreadhammer_balanced_haft",List.of("slrforge:handle_s","huntersgates:voidsteel_dreadhammer_impact_core"),null,6,1250,1250),
        new Stage("huntersgates:forgeworks/voidsteel_dreadhammer","huntersgates:voidsteel_dreadhammer",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_dreadhammer_balanced_haft"),null,6,1250,1250),
        new Stage("huntersgates:forgeworks/preparation/primordium_earthshaker_impact_core","huntersgates:primordium_earthshaker_impact_core",List.of("huntersgates:mana_crystal_x","minecraft:iron_nugget"),null,6,1500,1500),
        new Stage("huntersgates:forgeworks/preparation/primordium_earthshaker_balanced_haft","huntersgates:primordium_earthshaker_balanced_haft",List.of("slrforge:handle_s","huntersgates:primordium_earthshaker_impact_core"),null,6,1500,1500),
        new Stage("huntersgates:forgeworks/primordium_earthshaker","huntersgates:primordium_earthshaker",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_earthshaker_balanced_haft"),null,6,1500,1500),
        new Stage("huntersgates:forgeworks/preparation/argentite_shortbow_tension_core","huntersgates:argentite_shortbow_tension_core",List.of("sololeveling:mana_crystal_d","minecraft:string","minecraft:string"),null,2,75,75),
        new Stage("huntersgates:forgeworks/preparation/argentite_shortbow_tension_frame","huntersgates:argentite_shortbow_tension_frame",List.of("slrforge:handle_d","huntersgates:argentite_shortbow_tension_core"),null,2,75,75),
        new Stage("huntersgates:forgeworks/argentite_shortbow","huntersgates:argentite_shortbow",List.of("huntersgates:argentite_ingot","huntersgates:argentite_ingot","huntersgates:argentite_shortbow_tension_frame"),null,2,75,75),
        new Stage("huntersgates:forgeworks/preparation/mithril_repeater_tension_core","huntersgates:mithril_repeater_tension_core",List.of("sololeveling:mana_crystal_c","minecraft:string","minecraft:string"),null,3,110,110),
        new Stage("huntersgates:forgeworks/preparation/mithril_repeater_tension_frame","huntersgates:mithril_repeater_tension_frame",List.of("slrforge:handle_c","huntersgates:mithril_repeater_tension_core"),null,3,110,110),
        new Stage("huntersgates:forgeworks/mithril_repeater","huntersgates:mithril_repeater",List.of("huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_ingot","huntersgates:mithril_repeater_tension_frame"),null,3,110,110),
        new Stage("huntersgates:forgeworks/preparation/adamantite_longbow_tension_core","huntersgates:adamantite_longbow_tension_core",List.of("sololeveling:mana_crystal_b","minecraft:string","minecraft:string"),null,4,200,200),
        new Stage("huntersgates:forgeworks/preparation/adamantite_longbow_tension_frame","huntersgates:adamantite_longbow_tension_frame",List.of("slrforge:handle_b","huntersgates:adamantite_longbow_tension_core"),null,4,200,200),
        new Stage("huntersgates:forgeworks/adamantite_longbow","huntersgates:adamantite_longbow",List.of("huntersgates:adamantite_ingot","huntersgates:adamantite_ingot","huntersgates:adamantite_longbow_tension_frame"),null,4,200,200),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_arbalest_tension_core","huntersgates:orichalcum_arbalest_tension_core",List.of("sololeveling:mana_crystal_a","minecraft:string","minecraft:string"),null,5,330,330),
        new Stage("huntersgates:forgeworks/preparation/orichalcum_arbalest_tension_frame","huntersgates:orichalcum_arbalest_tension_frame",List.of("slrforge:handle_a","huntersgates:orichalcum_arbalest_tension_core"),null,5,330,330),
        new Stage("huntersgates:forgeworks/orichalcum_arbalest","huntersgates:orichalcum_arbalest",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:orichalcum_arbalest_tension_frame"),null,5,330,330),
        new Stage("huntersgates:forgeworks/preparation/aetherium_windbow_tension_core","huntersgates:aetherium_windbow_tension_core",List.of("sololeveling:mana_crystal_s","minecraft:string","minecraft:string"),null,6,600,600),
        new Stage("huntersgates:forgeworks/preparation/aetherium_windbow_tension_frame","huntersgates:aetherium_windbow_tension_frame",List.of("slrforge:handle_s","huntersgates:aetherium_windbow_tension_core"),null,6,600,600),
        new Stage("huntersgates:forgeworks/aetherium_windbow","huntersgates:aetherium_windbow",List.of("huntersgates:aetherium_ingot","huntersgates:aetherium_ingot","huntersgates:aetherium_windbow_tension_frame"),null,6,600,600),
        new Stage("huntersgates:forgeworks/preparation/abyssium_boltcaster_tension_core","huntersgates:abyssium_boltcaster_tension_core",List.of("huntersgates:mana_crystal_ss","minecraft:string","minecraft:string"),null,6,740,740),
        new Stage("huntersgates:forgeworks/preparation/abyssium_boltcaster_tension_frame","huntersgates:abyssium_boltcaster_tension_frame",List.of("slrforge:handle_s","huntersgates:abyssium_boltcaster_tension_core"),null,6,740,740),
        new Stage("huntersgates:forgeworks/abyssium_boltcaster","huntersgates:abyssium_boltcaster",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:abyssium_boltcaster_tension_frame"),null,6,740,740),
        new Stage("huntersgates:forgeworks/preparation/astralite_starbow_tension_core","huntersgates:astralite_starbow_tension_core",List.of("huntersgates:mana_crystal_sss","minecraft:string","minecraft:string"),null,6,900,900),
        new Stage("huntersgates:forgeworks/preparation/astralite_starbow_tension_frame","huntersgates:astralite_starbow_tension_frame",List.of("slrforge:handle_s","huntersgates:astralite_starbow_tension_core"),null,6,900,900),
        new Stage("huntersgates:forgeworks/astralite_starbow","huntersgates:astralite_starbow",List.of("huntersgates:astralite_ingot","huntersgates:astralite_ingot","huntersgates:astralite_starbow_tension_frame"),null,6,900,900),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_voidcaster_tension_core","huntersgates:voidsteel_voidcaster_tension_core",List.of("huntersgates:mana_crystal_ex","minecraft:string","minecraft:string"),null,6,1200,1200),
        new Stage("huntersgates:forgeworks/preparation/voidsteel_voidcaster_tension_frame","huntersgates:voidsteel_voidcaster_tension_frame",List.of("slrforge:handle_s","huntersgates:voidsteel_voidcaster_tension_core"),null,6,1200,1200),
        new Stage("huntersgates:forgeworks/voidsteel_voidcaster","huntersgates:voidsteel_voidcaster",List.of("huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_ingot","huntersgates:voidsteel_voidcaster_tension_frame"),null,6,1200,1200),
        new Stage("huntersgates:forgeworks/preparation/primordium_horizonbow_tension_core","huntersgates:primordium_horizonbow_tension_core",List.of("huntersgates:mana_crystal_x","minecraft:string","minecraft:string"),null,6,1450,1450),
        new Stage("huntersgates:forgeworks/preparation/primordium_horizonbow_tension_frame","huntersgates:primordium_horizonbow_tension_frame",List.of("slrforge:handle_s","huntersgates:primordium_horizonbow_tension_core"),null,6,1450,1450),
        new Stage("huntersgates:forgeworks/primordium_horizonbow","huntersgates:primordium_horizonbow",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:primordium_horizonbow_tension_frame"),null,6,1450,1450),
        new Stage("huntersgates:forgeworks/preparation/soul_anchor_focus","huntersgates:soul_anchor_focus",List.of("huntersgates:mana_crystal_x","minecraft:echo_shard"),null,6,960,960),
        new Stage("huntersgates:forgeworks/soul_anchor","huntersgates:soul_anchor",List.of("huntersgates:primordium_ingot","huntersgates:primordium_ingot","huntersgates:soul_anchor_focus"),null,6,960,960),
        new Stage("huntersgates:forgeworks/preparation/winterheart_ward_focus","huntersgates:winterheart_ward_focus",List.of("huntersgates:mana_crystal_ss","minecraft:snowball"),null,6,400,400),
        new Stage("huntersgates:forgeworks/winterheart_ward","huntersgates:winterheart_ward",List.of("huntersgates:abyssium_ingot","huntersgates:abyssium_ingot","huntersgates:winterheart_ward_focus"),null,6,400,400),
        new Stage("huntersgates:forgeworks/corrupted_crystal","huntersgates:corrupted_crystal",List.of("huntersgates:resonant_a_core","huntersgates:dragon_scale_matrix"),null,5,160,160)
    );
    static ItemStack stack(GameTestHelper helper,String id){
        var key=ResourceLocation.parse(id);
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(key),"Registered native input "+id);
        return new ItemStack(BuiltInRegistries.ITEM.get(key));
    }
    static List<ItemStack> packed(GameTestHelper helper,Stage stage){
        var counts=new LinkedHashMap<String,Integer>();
        for(String id:stage.inputs())counts.merge(id,1,Integer::sum);
        helper.assertTrue(counts.size()<=2,"Native input budget");
        var result=new ArrayList<ItemStack>(2);
        counts.forEach((id,count)->{
            var item=stack(helper,id);item.setCount(count);result.add(item);
        });
        while(result.size()<2)result.add(ItemStack.EMPTY);
        return result;
    }
    @SuppressWarnings("unchecked")
    static void check(GameTestHelper helper,String group)throws Exception{
        boolean forge=ModList.get().isLoaded("slrforge");
        var manager=helper.getLevel().getRecipeManager();
        var ctor=forge?Class.forName("net.slrforge.recipe.StationRecipeInput").getConstructor(List.class,ItemStack.class):null;
        helper.assertTrue(com.huntersandgates.equipment.NativeStationWorkPlan.stages().size()==STAGES.size(),
            "Exact reviewed production station inventory");
        for(var stage:STAGES){
            var plannedStage=com.huntersandgates.equipment.NativeStationWorkPlan.requirements(ResourceLocation.parse(stage.recipe())).orElseThrow();
            helper.assertTrue(plannedStage.output().equals(stage.output())&&plannedStage.inputs().equals(stage.inputs())
                &&Objects.equals(plannedStage.pattern(),stage.pattern())&&plannedStage.tier()==stage.tier()
                &&plannedStage.mana()==stage.mana()&&plannedStage.time()==stage.time(),
                "Independent exact stage contract: "+stage.recipe());
            String path=ResourceLocation.parse(stage.recipe()).getPath();
            boolean preparation=path.contains("/preparation/"),shaping=path.contains("/shaping/");
            String output=ResourceLocation.parse(stage.output()).getPath();
            boolean weapon=Set.of("argentite_sword","argentite_dagger","mithril_sword","adamantite_greatsword","orichalcum_runeblade","aetherium_blade","abyssium_reaver","astralite_edge","voidsteel_saber","primordium_greatblade").contains(output)
                ||com.huntersandgates.equipment.BattleAxeContent.ownsRecipeOutput(output)
                ||com.huntersandgates.equipment.PolearmContent.ownsRecipeOutput(output)
                ||com.huntersandgates.equipment.KatanaContent.ownsRecipeOutput(output)
                ||com.huntersandgates.equipment.BluntWeaponContent.ownsRecipeOutput(output)
                ||com.huntersandgates.equipment.RangedWeaponContent.ownsRecipeOutput(output);
            boolean artifact=Set.of("guardian_pendant","regeneration_ring","phantom_cloak","mana_heart","aegis_frame","corrupted_crystal").contains(output)
                ||com.huntersandgates.equipment.CatalogArtifactContent.isArtifactId(output)
                ||com.huntersandgates.equipment.CatalogArtifactContent.isFocusId(output);
            boolean crystal=Set.of("mana_crystal_ss","mana_crystal_sss","mana_crystal_ex","mana_crystal_x").contains(output);
            if(group.equals("weapon")&&!weapon||group.equals("artifact")&&!artifact
                ||group.equals("crystal")&&!crystal||group.equals("armor")&&(weapon||artifact||crystal))continue;
            var holder=manager.byKey(ResourceLocation.parse(stage.recipe()));
            helper.assertTrue(holder.isPresent()==forge,"Exclusive native stage: "+stage.recipe());
            if(!preparation&&!shaping){
                helper.assertTrue(manager.byKey(ResourceLocation.parse(stage.output())).isPresent()!=forge,
                    "Exactly one final manufacturing route: "+stage.output());
            }
            if(!forge){
                helper.assertTrue(com.huntersandgates.equipment.NativeStationWorkPlan.plan(helper.getLevel(),
                    ResourceLocation.parse(stage.recipe()),List.of(),ItemStack.EMPTY).isEmpty(),"Missing native station fails closed");
                continue;
            }
            var recipe=(Recipe<RecipeInput>)holder.orElseThrow().value();
            helper.assertTrue(ResourceLocation.parse("slrforge:"+(shaping?"shaping":"assembly")).equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())),
                "Actual native recipe type");
            helper.assertTrue(((Number)recipe.getClass().getMethod("tier").invoke(recipe)).intValue()==stage.tier()
                &&((Number)recipe.getClass().getMethod("mana").invoke(recipe)).intValue()==stage.mana()
                &&((Number)recipe.getClass().getMethod("time").invoke(recipe)).intValue()==stage.time(),"Exact native processing contract");
            var inputs=packed(helper,stage);
            var pattern=stage.pattern()==null?ItemStack.EMPTY:stack(helper,stage.pattern());
            // Split the actual stock into separate one-unit lots, with an
            // unrelated item and an extra unit that must not be consumed.
            var stock=new ArrayList<ItemStack>();
            stock.add(new ItemStack(Items.DIRT));
            for(String item:stage.inputs())stock.add(stack(helper,item));
            stock.add(stack(helper,stage.inputs().getFirst()));
            var snapshots=stock.stream().map(ItemStack::copy).toList();
            var work=com.huntersandgates.equipment.NativeStationWorkPlan.plan(helper.getLevel(),
                ResourceLocation.parse(stage.recipe()),stock,pattern).orElseThrow();
            helper.assertTrue(work.inputs().size()==2&&ItemStack.matches(work.inputs().get(0),inputs.get(0))
                &&ItemStack.matches(work.inputs().get(1),inputs.get(1))&&ItemStack.matches(work.pattern(),pattern)
                &&work.debits().stream().mapToInt(d->d.count()).sum()==stage.inputs().size()
                &&work.debits().stream().allMatch(d->d.stockIndex()>0&&d.stockIndex()<stock.size()-1&&d.count()==1),
                "Production plan reserves exact paid input quantities and reusable pattern: "+stage.recipe());
            for(int i=0;i<stock.size();i++)helper.assertTrue(ItemStack.matches(stock.get(i),snapshots.get(i)),
                "Planning never debits stock");
            var insufficient=new ArrayList<ItemStack>(stock.subList(0,stock.size()-1));insufficient.remove(1);
            helper.assertTrue(com.huntersandgates.equipment.NativeStationWorkPlan.plan(helper.getLevel(),
                ResourceLocation.parse(stage.recipe()),insufficient,pattern).isEmpty(),"Production plan denies missing unit");
            helper.assertTrue(com.huntersandgates.equipment.NativeStationWorkPlan.plan(helper.getLevel(),
                ResourceLocation.parse(stage.recipe()),stock,stage.pattern()==null?new ItemStack(Items.STICK):ItemStack.EMPTY).isEmpty(),
                "Production plan denies wrong or missing native pattern");
            var input=(RecipeInput)ctor.newInstance(inputs,pattern);
            helper.assertTrue(recipe.matches(input,helper.getLevel()),"Native two physical stacks match: "+stage.recipe());
            // The donor selects the first matching recipe, not the most specific.
            // Require an unambiguous candidate across its real cache, including donor recipes.
            var cache=(List<?>)Class.forName("net.slrforge.util.StationRecipes")
                .getMethod("of",Level.class,RecipeType.class).invoke(null,helper.getLevel(),recipe.getType());
            var matching=new ArrayList<Object>();
            for(var candidate:cache)if(((Recipe<RecipeInput>)candidate).matches(input,helper.getLevel()))matching.add(candidate);
            helper.assertTrue(matching.size()==1&&matching.getFirst()==recipe,
                "Exactly one physical native recipe matches "+stage.recipe()+": "+matching.stream()
                    .map(candidate->((Recipe<?>)candidate).getResultItem(helper.getLevel().registryAccess()).toString()).toList());
            helper.assertTrue(ItemStack.matches(recipe.assemble(input,helper.getLevel().registryAccess()),stack(helper,stage.output())),
                "Native exact single output");
            for(int i=0;i<2;i++)if(!inputs.get(i).isEmpty()){
                var missing=new ArrayList<ItemStack>();for(var item:inputs)missing.add(item.copy());
                missing.get(i).shrink(1);
                helper.assertTrue(!recipe.matches((RecipeInput)ctor.newInstance(missing,pattern),helper.getLevel()),
                    "One missing unit denies native packed recipe: "+stage.recipe()+"/"+i);
            }
            // Higher-grade weapon preparation cannot be bypassed using the
            // donor's original S crystal or a different upper-grade catalyst.
            for(int i=0;i<inputs.size();i++){
                String expected=BuiltInRegistries.ITEM.getKey(inputs.get(i).getItem()).toString();
                if(!expected.startsWith("huntersgates:mana_crystal_"))continue;
                for(String wrong:List.of("sololeveling:mana_crystal_s","huntersgates:mana_crystal_ss",
                    "huntersgates:mana_crystal_sss","huntersgates:mana_crystal_ex","huntersgates:mana_crystal_x",
                    "huntersgates:mana_crystal_omega","huntersgates:mana_crystal_god")){
                    if(expected.equals(wrong))continue;
                    var swapped=new ArrayList<ItemStack>();for(var item:inputs)swapped.add(item.copy());
                    swapped.set(i,stack(helper,wrong));
                    helper.assertTrue(!recipe.matches((RecipeInput)ctor.newInstance(swapped,pattern),helper.getLevel()),
                        "Wrong grade does not substitute for exact prepared catalyst: "+stage.recipe()+"/"+wrong);
                }
            }
            if(shaping)helper.assertTrue(!recipe.matches((RecipeInput)ctor.newInstance(inputs,ItemStack.EMPTY),helper.getLevel())
                &&!recipe.matches((RecipeInput)ctor.newInstance(inputs,new ItemStack(Items.STICK)),helper.getLevel()),
                "Real native pattern is required");
        }
    }
    private NativeTwoSlotRecipeChecks(){}
}
