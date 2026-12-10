package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.AbilityExecutor;
import net.solocraft.api.skill.HunterAbility;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Learnable ordinary native techniques, independent from exclusive awakening families. */
public final class SkillRunestoneContent {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public enum Mode { SELF_STATUS, SELF_HEAL, ALLY_HEAL, PARTY_STATUS, AIMED_DAMAGE, AREA_DAMAGE, TARGET_STATUS, KNOCKBACK, BLINK, GROUP_HEAL, CLEANSE, AREA_STATUS }
    public enum Family {
        FLEET_STEP("fleet_step","Fleet Step",Mode.SELF_STATUS,"minecraft:sugar","Temporary native movement speed"),
        STEADY_HAND("steady_hand","Steady Hand",Mode.SELF_STATUS,"minecraft:clock","Temporary native mining haste"),
        BATTLE_FOCUS("battle_focus","Battle Focus",Mode.SELF_STATUS,"minecraft:blaze_powder","Temporary native strength"),
        BRACE("brace","Brace",Mode.SELF_STATUS,"minecraft:shield","Temporary resistance I"),
        HIGH_STEP("high_step","High Step",Mode.SELF_STATUS,"minecraft:rabbit_foot","Temporary native jump boost"),
        FEATHER_DESCENT("feather_descent","Feather Descent",Mode.SELF_STATUS,"minecraft:phantom_membrane","Slow falling"),
        BREATH_CONTROL("breath_control","Breath Control",Mode.SELF_STATUS,"minecraft:pufferfish","Water breathing"),
        HEAT_WARD("heat_ward","Heat Ward",Mode.SELF_STATUS,"minecraft:magma_cream","Brief fire resistance"),
        NIGHT_SIGHT("night_sight","Night Sight",Mode.SELF_STATUS,"minecraft:glow_ink_sac","Night vision"),
        RECOVERY("recovery","Recovery",Mode.SELF_STATUS,"minecraft:ghast_tear","Regeneration I"),
        MANA_WARD("mana_ward","Mana Ward",Mode.SELF_STATUS,"minecraft:golden_apple","Absorption I"),
        FIRST_AID("first_aid","First Aid",Mode.SELF_HEAL,"minecraft:glistering_melon_slice","Restore a bounded amount of missing health"),
        FIELD_MEDIC("field_medic","Field Medic",Mode.ALLY_HEAL,"minecraft:honey_bottle","Heal one nearby native ally"),
        RALLY("rally","Rally",Mode.PARTY_STATUS,"minecraft:goat_horn","Apply brief speed to a bounded native allied group"),
        PHALANX("phalanx","Phalanx",Mode.PARTY_STATUS,"minecraft:iron_block","Apply brief resistance I to a bounded allied group"),
        MANA_DART("mana_dart","Mana Dart",Mode.AIMED_DAMAGE,"minecraft:amethyst_shard","Deal native attributed magic damage to a visible target"),
        FORCE_PULSE("force_pulse","Force Pulse",Mode.AREA_DAMAGE,"minecraft:wind_charge","Deal bounded native damage to nearby visible hostiles"),
        WEAKENING_MARK("weakening_mark","Weakening Mark",Mode.TARGET_STATUS,"minecraft:fermented_spider_eye","Briefly weaken a visible hostile"),
        REVEALING_MARK("revealing_mark","Revealing Mark",Mode.TARGET_STATUS,"minecraft:glowstone_dust","Reveal one visible hostile with native glowing"),
        REPULSE("repulse","Repulse",Mode.KNOCKBACK,"minecraft:piston","Push one visible hostile without adding direct damage"),
        BLINK("blink","Blink",Mode.BLINK,"","Move through a checked loaded path to supported ground"),
        SANCTUARY("sanctuary","Sanctuary",Mode.GROUP_HEAL,"","Heal a bounded group of nearby native allies"),
        CLEANSING_WAVE("cleansing_wave","Cleansing Wave",Mode.CLEANSE,"","Remove at most one negative native effect per nearby ally"),
        SHIELD_PULSE("shield_pulse","Shield Pulse",Mode.PARTY_STATUS,"","Apply finite native absorption to nearby allies without refreshing existing wards"),
        STASIS_FIELD("stasis_field","Stasis Field",Mode.AREA_STATUS,"","Slow a bounded group of visible native hostiles");
        final String id,title,catalyst,detail;
        final Mode mode;
        Family(String id,String title,Mode mode,String catalyst,String detail){this.id=id;this.title=title;this.mode=mode;this.catalyst=catalyst;this.detail=detail;}
        public String id(){return id;}
        public Mode mode(){return mode;}
        Holder<MobEffect> effect(){return switch(this){
            case FLEET_STEP -> MobEffects.MOVEMENT_SPEED;
            case STEADY_HAND -> MobEffects.DIG_SPEED;
            case BATTLE_FOCUS -> MobEffects.DAMAGE_BOOST;
            case BRACE -> MobEffects.DAMAGE_RESISTANCE;
            case HIGH_STEP -> MobEffects.JUMP;
            case FEATHER_DESCENT -> MobEffects.SLOW_FALLING;
            case BREATH_CONTROL -> MobEffects.WATER_BREATHING;
            case HEAT_WARD -> MobEffects.FIRE_RESISTANCE;
            case NIGHT_SIGHT -> MobEffects.NIGHT_VISION;
            case RECOVERY -> MobEffects.REGENERATION;
            case MANA_WARD -> MobEffects.ABSORPTION;
            case RALLY -> MobEffects.MOVEMENT_SPEED;
            case PHALANX -> MobEffects.DAMAGE_RESISTANCE;
            case WEAKENING_MARK -> MobEffects.WEAKNESS;
            case REVEALING_MARK -> MobEffects.GLOWING;
            case SHIELD_PULSE -> MobEffects.ABSORPTION;
            case STASIS_FIELD -> MobEffects.MOVEMENT_SLOWDOWN;
            default -> null;
        };}
    }
    public record Definition(Family family,EquipmentPriceRules.Grade grade,String rarity,AbilityCost cost,String crystal,
        String id,String itemId,String name,int duration,double amount,int amplifier,int cooldown,int targetLimit,String previous){
        public String familyKey(){return "technique_family_"+family.id();}
        public String catalyst(){return family.catalyst;}
        public boolean ordinary(){return !grade.discoveryOnly();}
        public String detail(){return family.detail+"; grade "+grade+"; "+(previous==null?"requires awakening":"requires the preceding grade");}
    }
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition(Family.FLEET_STEP,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_fleet_step_c","skill_runestone_fleet_step_c","HG Fleet Step C",80,0,0,160,1,null),
        new Definition(Family.FLEET_STEP,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_fleet_step_b","skill_runestone_fleet_step_b","HG Fleet Step B",110,0,0,210,1,"technique_fleet_step_c"),
        new Definition(Family.FLEET_STEP,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_fleet_step_a","skill_runestone_fleet_step_a","HG Fleet Step A",140,0,0,260,1,"technique_fleet_step_b"),
        new Definition(Family.FLEET_STEP,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_fleet_step_s","skill_runestone_fleet_step_s","HG Fleet Step S",170,0,1,310,1,"technique_fleet_step_a"),
        new Definition(Family.FLEET_STEP,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_fleet_step_x","skill_runestone_fleet_step_x","HG Fleet Step X",200,0,1,360,1,"technique_fleet_step_s"),
        new Definition(Family.STEADY_HAND,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_steady_hand_c","skill_runestone_steady_hand_c","HG Steady Hand C",100,0,0,180,1,null),
        new Definition(Family.STEADY_HAND,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_steady_hand_b","skill_runestone_steady_hand_b","HG Steady Hand B",135,0,0,235,1,"technique_steady_hand_c"),
        new Definition(Family.STEADY_HAND,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_steady_hand_a","skill_runestone_steady_hand_a","HG Steady Hand A",170,0,0,290,1,"technique_steady_hand_b"),
        new Definition(Family.STEADY_HAND,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_steady_hand_s","skill_runestone_steady_hand_s","HG Steady Hand S",205,0,1,345,1,"technique_steady_hand_a"),
        new Definition(Family.STEADY_HAND,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_steady_hand_x","skill_runestone_steady_hand_x","HG Steady Hand X",240,0,1,400,1,"technique_steady_hand_s"),
        new Definition(Family.BATTLE_FOCUS,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_battle_focus_c","skill_runestone_battle_focus_c","HG Battle Focus C",60,0,0,140,1,null),
        new Definition(Family.BATTLE_FOCUS,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_battle_focus_b","skill_runestone_battle_focus_b","HG Battle Focus B",80,0,0,180,1,"technique_battle_focus_c"),
        new Definition(Family.BATTLE_FOCUS,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_battle_focus_a","skill_runestone_battle_focus_a","HG Battle Focus A",100,0,0,220,1,"technique_battle_focus_b"),
        new Definition(Family.BATTLE_FOCUS,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_battle_focus_s","skill_runestone_battle_focus_s","HG Battle Focus S",120,0,1,260,1,"technique_battle_focus_a"),
        new Definition(Family.BATTLE_FOCUS,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_battle_focus_x","skill_runestone_battle_focus_x","HG Battle Focus X",140,0,1,300,1,"technique_battle_focus_s"),
        new Definition(Family.BRACE,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_brace_c","skill_runestone_brace_c","HG Brace C",60,0,0,140,1,null),
        new Definition(Family.BRACE,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_brace_b","skill_runestone_brace_b","HG Brace B",80,0,0,180,1,"technique_brace_c"),
        new Definition(Family.BRACE,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_brace_a","skill_runestone_brace_a","HG Brace A",100,0,0,220,1,"technique_brace_b"),
        new Definition(Family.BRACE,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_brace_s","skill_runestone_brace_s","HG Brace S",120,0,0,260,1,"technique_brace_a"),
        new Definition(Family.BRACE,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_brace_x","skill_runestone_brace_x","HG Brace X",140,0,0,300,1,"technique_brace_s"),
        new Definition(Family.HIGH_STEP,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_high_step_c","skill_runestone_high_step_c","HG High Step C",80,0,0,160,1,null),
        new Definition(Family.HIGH_STEP,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_high_step_b","skill_runestone_high_step_b","HG High Step B",110,0,0,210,1,"technique_high_step_c"),
        new Definition(Family.HIGH_STEP,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_high_step_a","skill_runestone_high_step_a","HG High Step A",140,0,0,260,1,"technique_high_step_b"),
        new Definition(Family.HIGH_STEP,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_high_step_s","skill_runestone_high_step_s","HG High Step S",170,0,1,310,1,"technique_high_step_a"),
        new Definition(Family.HIGH_STEP,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_high_step_x","skill_runestone_high_step_x","HG High Step X",200,0,1,360,1,"technique_high_step_s"),
        new Definition(Family.FEATHER_DESCENT,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_feather_descent_c","skill_runestone_feather_descent_c","HG Feather Descent C",100,0,0,180,1,null),
        new Definition(Family.FEATHER_DESCENT,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_feather_descent_b","skill_runestone_feather_descent_b","HG Feather Descent B",140,0,0,240,1,"technique_feather_descent_c"),
        new Definition(Family.FEATHER_DESCENT,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_feather_descent_a","skill_runestone_feather_descent_a","HG Feather Descent A",180,0,0,300,1,"technique_feather_descent_b"),
        new Definition(Family.FEATHER_DESCENT,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_feather_descent_s","skill_runestone_feather_descent_s","HG Feather Descent S",220,0,0,360,1,"technique_feather_descent_a"),
        new Definition(Family.FEATHER_DESCENT,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_feather_descent_x","skill_runestone_feather_descent_x","HG Feather Descent X",260,0,0,420,1,"technique_feather_descent_s"),
        new Definition(Family.BREATH_CONTROL,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_breath_control_c","skill_runestone_breath_control_c","HG Breath Control C",160,0,0,240,1,null),
        new Definition(Family.BREATH_CONTROL,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_breath_control_b","skill_runestone_breath_control_b","HG Breath Control B",220,0,0,320,1,"technique_breath_control_c"),
        new Definition(Family.BREATH_CONTROL,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_breath_control_a","skill_runestone_breath_control_a","HG Breath Control A",280,0,0,400,1,"technique_breath_control_b"),
        new Definition(Family.BREATH_CONTROL,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_breath_control_s","skill_runestone_breath_control_s","HG Breath Control S",340,0,0,480,1,"technique_breath_control_a"),
        new Definition(Family.BREATH_CONTROL,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_breath_control_x","skill_runestone_breath_control_x","HG Breath Control X",400,0,0,560,1,"technique_breath_control_s"),
        new Definition(Family.HEAT_WARD,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_heat_ward_c","skill_runestone_heat_ward_c","HG Heat Ward C",80,0,0,160,1,null),
        new Definition(Family.HEAT_WARD,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_heat_ward_b","skill_runestone_heat_ward_b","HG Heat Ward B",110,0,0,210,1,"technique_heat_ward_c"),
        new Definition(Family.HEAT_WARD,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_heat_ward_a","skill_runestone_heat_ward_a","HG Heat Ward A",140,0,0,260,1,"technique_heat_ward_b"),
        new Definition(Family.HEAT_WARD,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_heat_ward_s","skill_runestone_heat_ward_s","HG Heat Ward S",170,0,0,310,1,"technique_heat_ward_a"),
        new Definition(Family.HEAT_WARD,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_heat_ward_x","skill_runestone_heat_ward_x","HG Heat Ward X",200,0,0,360,1,"technique_heat_ward_s"),
        new Definition(Family.NIGHT_SIGHT,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_night_sight_c","skill_runestone_night_sight_c","HG Night Sight C",260,0,0,340,1,null),
        new Definition(Family.NIGHT_SIGHT,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_night_sight_b","skill_runestone_night_sight_b","HG Night Sight B",320,0,0,420,1,"technique_night_sight_c"),
        new Definition(Family.NIGHT_SIGHT,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_night_sight_a","skill_runestone_night_sight_a","HG Night Sight A",380,0,0,500,1,"technique_night_sight_b"),
        new Definition(Family.NIGHT_SIGHT,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_night_sight_s","skill_runestone_night_sight_s","HG Night Sight S",440,0,0,580,1,"technique_night_sight_a"),
        new Definition(Family.NIGHT_SIGHT,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_night_sight_x","skill_runestone_night_sight_x","HG Night Sight X",500,0,0,660,1,"technique_night_sight_s"),
        new Definition(Family.RECOVERY,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_recovery_c","skill_runestone_recovery_c","HG Recovery C",60,0,0,140,1,null),
        new Definition(Family.RECOVERY,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_recovery_b","skill_runestone_recovery_b","HG Recovery B",80,0,0,180,1,"technique_recovery_c"),
        new Definition(Family.RECOVERY,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_recovery_a","skill_runestone_recovery_a","HG Recovery A",100,0,0,220,1,"technique_recovery_b"),
        new Definition(Family.RECOVERY,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_recovery_s","skill_runestone_recovery_s","HG Recovery S",120,0,0,260,1,"technique_recovery_a"),
        new Definition(Family.RECOVERY,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_recovery_x","skill_runestone_recovery_x","HG Recovery X",140,0,0,300,1,"technique_recovery_s"),
        new Definition(Family.MANA_WARD,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_mana_ward_c","skill_runestone_mana_ward_c","HG Mana Ward C",80,0,0,160,1,null),
        new Definition(Family.MANA_WARD,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_mana_ward_b","skill_runestone_mana_ward_b","HG Mana Ward B",105,0,0,205,1,"technique_mana_ward_c"),
        new Definition(Family.MANA_WARD,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_mana_ward_a","skill_runestone_mana_ward_a","HG Mana Ward A",130,0,0,250,1,"technique_mana_ward_b"),
        new Definition(Family.MANA_WARD,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_mana_ward_s","skill_runestone_mana_ward_s","HG Mana Ward S",155,0,0,295,1,"technique_mana_ward_a"),
        new Definition(Family.MANA_WARD,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_mana_ward_x","skill_runestone_mana_ward_x","HG Mana Ward X",180,0,0,340,1,"technique_mana_ward_s"),
        new Definition(Family.FIRST_AID,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_first_aid_c","skill_runestone_first_aid_c","HG First Aid C",0,2,0,120,1,null),
        new Definition(Family.FIRST_AID,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_first_aid_b","skill_runestone_first_aid_b","HG First Aid B",0,3,0,140,1,"technique_first_aid_c"),
        new Definition(Family.FIRST_AID,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_first_aid_a","skill_runestone_first_aid_a","HG First Aid A",0,4,0,160,1,"technique_first_aid_b"),
        new Definition(Family.FIRST_AID,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_first_aid_s","skill_runestone_first_aid_s","HG First Aid S",0,5,0,180,1,"technique_first_aid_a"),
        new Definition(Family.FIRST_AID,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_first_aid_x","skill_runestone_first_aid_x","HG First Aid X",0,6,0,200,1,"technique_first_aid_s"),
        new Definition(Family.FIELD_MEDIC,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_field_medic_c","skill_runestone_field_medic_c","HG Field Medic C",0,2,0,120,1,null),
        new Definition(Family.FIELD_MEDIC,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_field_medic_b","skill_runestone_field_medic_b","HG Field Medic B",0,3,0,140,1,"technique_field_medic_c"),
        new Definition(Family.FIELD_MEDIC,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_field_medic_a","skill_runestone_field_medic_a","HG Field Medic A",0,4,0,160,1,"technique_field_medic_b"),
        new Definition(Family.FIELD_MEDIC,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_field_medic_s","skill_runestone_field_medic_s","HG Field Medic S",0,5,0,180,1,"technique_field_medic_a"),
        new Definition(Family.FIELD_MEDIC,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_field_medic_x","skill_runestone_field_medic_x","HG Field Medic X",0,6,0,200,1,"technique_field_medic_s"),
        new Definition(Family.RALLY,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_rally_c","skill_runestone_rally_c","HG Rally C",60,0,0,140,1,null),
        new Definition(Family.RALLY,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_rally_b","skill_runestone_rally_b","HG Rally B",80,0,0,180,2,"technique_rally_c"),
        new Definition(Family.RALLY,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_rally_a","skill_runestone_rally_a","HG Rally A",100,0,0,220,3,"technique_rally_b"),
        new Definition(Family.RALLY,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_rally_s","skill_runestone_rally_s","HG Rally S",120,0,0,260,4,"technique_rally_a"),
        new Definition(Family.RALLY,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_rally_x","skill_runestone_rally_x","HG Rally X",140,0,0,300,5,"technique_rally_s"),
        new Definition(Family.PHALANX,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_phalanx_c","skill_runestone_phalanx_c","HG Phalanx C",40,0,0,120,1,null),
        new Definition(Family.PHALANX,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_phalanx_b","skill_runestone_phalanx_b","HG Phalanx B",60,0,0,160,2,"technique_phalanx_c"),
        new Definition(Family.PHALANX,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_phalanx_a","skill_runestone_phalanx_a","HG Phalanx A",80,0,0,200,3,"technique_phalanx_b"),
        new Definition(Family.PHALANX,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_phalanx_s","skill_runestone_phalanx_s","HG Phalanx S",100,0,0,240,4,"technique_phalanx_a"),
        new Definition(Family.PHALANX,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_phalanx_x","skill_runestone_phalanx_x","HG Phalanx X",120,0,0,280,5,"technique_phalanx_s"),
        new Definition(Family.MANA_DART,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_mana_dart_c","skill_runestone_mana_dart_c","HG Mana Dart C",0,3,0,120,1,null),
        new Definition(Family.MANA_DART,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_mana_dart_b","skill_runestone_mana_dart_b","HG Mana Dart B",0,4.5,0,140,1,"technique_mana_dart_c"),
        new Definition(Family.MANA_DART,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_mana_dart_a","skill_runestone_mana_dart_a","HG Mana Dart A",0,6,0,160,1,"technique_mana_dart_b"),
        new Definition(Family.MANA_DART,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_mana_dart_s","skill_runestone_mana_dart_s","HG Mana Dart S",0,7.5,0,180,1,"technique_mana_dart_a"),
        new Definition(Family.MANA_DART,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_mana_dart_x","skill_runestone_mana_dart_x","HG Mana Dart X",0,9,0,200,1,"technique_mana_dart_s"),
        new Definition(Family.FORCE_PULSE,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_force_pulse_c","skill_runestone_force_pulse_c","HG Force Pulse C",0,2,0,120,1,null),
        new Definition(Family.FORCE_PULSE,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_force_pulse_b","skill_runestone_force_pulse_b","HG Force Pulse B",0,3,0,140,2,"technique_force_pulse_c"),
        new Definition(Family.FORCE_PULSE,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_force_pulse_a","skill_runestone_force_pulse_a","HG Force Pulse A",0,4,0,160,3,"technique_force_pulse_b"),
        new Definition(Family.FORCE_PULSE,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_force_pulse_s","skill_runestone_force_pulse_s","HG Force Pulse S",0,5,0,180,4,"technique_force_pulse_a"),
        new Definition(Family.FORCE_PULSE,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_force_pulse_x","skill_runestone_force_pulse_x","HG Force Pulse X",0,6,0,200,5,"technique_force_pulse_s"),
        new Definition(Family.WEAKENING_MARK,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_weakening_mark_c","skill_runestone_weakening_mark_c","HG Weakening Mark C",60,0,0,140,1,null),
        new Definition(Family.WEAKENING_MARK,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_weakening_mark_b","skill_runestone_weakening_mark_b","HG Weakening Mark B",80,0,0,180,1,"technique_weakening_mark_c"),
        new Definition(Family.WEAKENING_MARK,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_weakening_mark_a","skill_runestone_weakening_mark_a","HG Weakening Mark A",100,0,0,220,1,"technique_weakening_mark_b"),
        new Definition(Family.WEAKENING_MARK,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_weakening_mark_s","skill_runestone_weakening_mark_s","HG Weakening Mark S",120,0,0,260,1,"technique_weakening_mark_a"),
        new Definition(Family.WEAKENING_MARK,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_weakening_mark_x","skill_runestone_weakening_mark_x","HG Weakening Mark X",140,0,0,300,1,"technique_weakening_mark_s"),
        new Definition(Family.REVEALING_MARK,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_revealing_mark_c","skill_runestone_revealing_mark_c","HG Revealing Mark C",80,0,0,160,1,null),
        new Definition(Family.REVEALING_MARK,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_revealing_mark_b","skill_runestone_revealing_mark_b","HG Revealing Mark B",110,0,0,210,1,"technique_revealing_mark_c"),
        new Definition(Family.REVEALING_MARK,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_revealing_mark_a","skill_runestone_revealing_mark_a","HG Revealing Mark A",140,0,0,260,1,"technique_revealing_mark_b"),
        new Definition(Family.REVEALING_MARK,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_revealing_mark_s","skill_runestone_revealing_mark_s","HG Revealing Mark S",170,0,0,310,1,"technique_revealing_mark_a"),
        new Definition(Family.REVEALING_MARK,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_revealing_mark_x","skill_runestone_revealing_mark_x","HG Revealing Mark X",200,0,0,360,1,"technique_revealing_mark_s"),
        new Definition(Family.REPULSE,EquipmentPriceRules.Grade.C,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_c","technique_repulse_c","skill_runestone_repulse_c","HG Repulse C",0,0.25,0,120,1,null),
        new Definition(Family.REPULSE,EquipmentPriceRules.Grade.B,"RARE",AbilityCost.LOW,"sololeveling:mana_crystal_b","technique_repulse_b","skill_runestone_repulse_b","HG Repulse B",0,0.37,0,140,1,"technique_repulse_c"),
        new Definition(Family.REPULSE,EquipmentPriceRules.Grade.A,"EPIC",AbilityCost.MEDIUM,"sololeveling:mana_crystal_a","technique_repulse_a","skill_runestone_repulse_a","HG Repulse A",0,0.49,0,160,1,"technique_repulse_b"),
        new Definition(Family.REPULSE,EquipmentPriceRules.Grade.S,"LEGENDARY",AbilityCost.HIGH,"sololeveling:mana_crystal_s","technique_repulse_s","skill_runestone_repulse_s","HG Repulse S",0,0.61,0,180,1,"technique_repulse_a"),
        new Definition(Family.REPULSE,EquipmentPriceRules.Grade.X,"MYTHICAL",AbilityCost.APEX,"huntersgates:mana_crystal_x","technique_repulse_x","skill_runestone_repulse_x","HG Repulse X",0,0.73,0,200,1,"technique_repulse_s"),
        new Definition(Family.BLINK,EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",AbilityCost.APEX,"","technique_blink_omega","skill_runestone_blink_omega","HG Blink OMEGA",0,4,0,300,1,"technique_fleet_step_x"),
        new Definition(Family.BLINK,EquipmentPriceRules.Grade.GOD,"DIVINE",AbilityCost.APEX,"","technique_blink_god","skill_runestone_blink_god","HG Blink GOD",0,6,0,420,1,"technique_blink_omega"),
        new Definition(Family.SANCTUARY,EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",AbilityCost.APEX,"","technique_sanctuary_omega","skill_runestone_sanctuary_omega","HG Sanctuary OMEGA",0,6,0,360,3,"technique_field_medic_x"),
        new Definition(Family.SANCTUARY,EquipmentPriceRules.Grade.GOD,"DIVINE",AbilityCost.APEX,"","technique_sanctuary_god","skill_runestone_sanctuary_god","HG Sanctuary GOD",0,8,0,480,5,"technique_sanctuary_omega"),
        new Definition(Family.CLEANSING_WAVE,EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",AbilityCost.APEX,"","technique_cleansing_wave_omega","skill_runestone_cleansing_wave_omega","HG Cleansing Wave OMEGA",0,0,0,360,3,"technique_recovery_x"),
        new Definition(Family.CLEANSING_WAVE,EquipmentPriceRules.Grade.GOD,"DIVINE",AbilityCost.APEX,"","technique_cleansing_wave_god","skill_runestone_cleansing_wave_god","HG Cleansing Wave GOD",0,0,0,480,5,"technique_cleansing_wave_omega"),
        new Definition(Family.SHIELD_PULSE,EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",AbilityCost.APEX,"","technique_shield_pulse_omega","skill_runestone_shield_pulse_omega","HG Shield Pulse OMEGA",100,0,0,320,3,"technique_mana_ward_x"),
        new Definition(Family.SHIELD_PULSE,EquipmentPriceRules.Grade.GOD,"DIVINE",AbilityCost.APEX,"","technique_shield_pulse_god","skill_runestone_shield_pulse_god","HG Shield Pulse GOD",160,0,1,440,5,"technique_shield_pulse_omega"),
        new Definition(Family.STASIS_FIELD,EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",AbilityCost.APEX,"","technique_stasis_field_omega","skill_runestone_stasis_field_omega","HG Stasis Field OMEGA",60,0,1,300,3,"technique_mana_dart_x"),
        new Definition(Family.STASIS_FIELD,EquipmentPriceRules.Grade.GOD,"DIVINE",AbilityCost.APEX,"","technique_stasis_field_god","skill_runestone_stasis_field_god","HG Stasis Field GOD",100,0,2,420,5,"technique_stasis_field_omega")
    );
    private static final Map<String,Definition> BY_ID=DEFINITIONS.stream()
        .collect(java.util.stream.Collectors.toUnmodifiableMap(Definition::id,d->d));
    private static final Map<String,DeferredHolder<Item,SkillRuneItem>> REGISTERED=new LinkedHashMap<>();
    private static boolean registeredAbilities;
    static{
        for(var definition:DEFINITIONS){
            var rarity=definition.grade().ordinal()>=EquipmentPriceRules.Grade.A.ordinal()?Rarity.EPIC:Rarity.RARE;
            REGISTERED.put(definition.id(),ITEMS.register(definition.itemId(),()->new SkillRuneItem(definition,new Item.Properties().rarity(rarity).stacksTo(16))));
        }
    }
    public static List<Definition> all(){return DEFINITIONS;}
    public static List<Definition> ordinary(){return DEFINITIONS.stream().filter(Definition::ordinary).toList();}
    public static Optional<Definition> find(String id){return Optional.ofNullable(BY_ID.get(id));}
    public static Item item(Definition definition){return REGISTERED.get(definition.id()).get();}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(SkillRunestoneContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            for(var d:ordinary())event.accept(item(d));
    }
    /** Use SLR's actual contributed registry, learning list, mana costs and native hotbar. */
    public static void registerAbilities(){
        if(registeredAbilities)return;
        for(var d:DEFINITIONS){
            if(HunterAbilityRegistry.byName(d.name()).isPresent())throw new IllegalStateException("Conflicting native technique name "+d.name());
            var owner=requiredRole(d.family()).map(role->ResourceLocation.parse(role.nativeId())).orElse(null);
            var ability=HunterAbility.instant(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,d.id()),d.name(),
                d.family().detail,d.detail(),ChatFormatting.AQUA,d.cost(),d.cooldown(),owner);
            HunterAbilityRegistry.register(ability,context->cast(context,d));
        }
        registeredAbilities=true;
    }
    /** Basic travel/first-aid utilities stay shared; combat and party spells belong to a native class. */
    public static Optional<com.huntersandgates.classes.HunterRole> requiredRole(Family family){
        return switch(family){
            case BATTLE_FOCUS,FORCE_PULSE -> Optional.of(com.huntersandgates.classes.HunterRole.FIGHTER);
            case BRACE,MANA_WARD,PHALANX,REPULSE,SHIELD_PULSE -> Optional.of(com.huntersandgates.classes.HunterRole.TANKER);
            case MANA_DART,STASIS_FIELD -> Optional.of(com.huntersandgates.classes.HunterRole.MAGE);
            case FLEET_STEP,WEAKENING_MARK,BLINK -> Optional.of(com.huntersandgates.classes.HunterRole.ASSASSIN);
            case REVEALING_MARK -> Optional.of(com.huntersandgates.classes.HunterRole.RANGER);
            case RECOVERY,FIELD_MEDIC,RALLY,SANCTUARY,CLEANSING_WAVE -> Optional.of(com.huntersandgates.classes.HunterRole.HEALER);
            case STEADY_HAND,HIGH_STEP,FEATHER_DESCENT,BREATH_CONTROL,HEAT_WARD,NIGHT_SIGHT,FIRST_AID -> Optional.empty();
        };
    }
    public static boolean classAllows(ServerPlayer player,Definition definition){
        return definition!=null&&requiredRole(definition.family())
                .map(role->com.huntersandgates.classes.HunterClassAccess.role(player).filter(role::equals).isPresent()).orElse(true);
    }
    private static boolean eligible(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
            &&player.isAlive()&&!player.isRemoved()&&!player.isSpectator()&&!player.getAbilities().instabuild
            &&NativeHunterAccess.isAwakened(player)
            &&!com.huntersandgates.tournament.TournamentSuppression.limited(player)
            &&!com.huntersandgates.tournament.TournamentService.protectedEntity(player);
    }
    private static boolean prerequisites(ServerPlayer player,Definition d){
        // Require the entire earlier chain, even when an external learned-list edit removes one prerequisite.
        var previous=d.previous();
        while(previous!=null){
            var prior=BY_ID.get(previous);
            if(prior==null||!NativeHunterAccess.hasLearned(player,prior.name()))return false;
            previous=prior.previous();
        }
        return true;
    }
    public static boolean mayEquip(ServerPlayer player,Definition d){
        return eligible(player)&&d!=null&&classAllows(player,d)&&NativeHunterAccess.hasLearned(player,d.name())&&prerequisites(player,d);
    }
    public static boolean learn(ServerPlayer player,InteractionHand hand,Definition d){
        if(!eligible(player)||d==null||!classAllows(player,d)||BY_ID.get(d.id())!=d||!prerequisites(player,d)
            ||NativeHunterAccess.hasLearned(player,d.name())||!HunterAbilityRegistry.isContributed(d.name()))return false;
        var before=player.getItemInHand(hand).copy();
        if(!before.is(item(d))||before.getCount()<1||before.getCount()>before.getMaxStackSize())return false;
        var after=before.copy();after.shrink(1);
        // Debit the actual hand first. Only restore that exact slot on a known
        // failed native learning transaction. Unknown callback failure fails closed.
        try{
            if(!ItemStack.matches(player.getItemInHand(hand),before))return false;
            player.setItemInHand(hand,after.copy());
            if(!ItemStack.matches(player.getItemInHand(hand),after))return false;
            NativeHunterAccess.learn(player,d.name());
            if(!NativeHunterAccess.hasLearned(player,d.name())){
                if(ItemStack.matches(player.getItemInHand(hand),after))player.setItemInHand(hand,before);
                return false;
            }
            NativeHunterAccess.equipFirstFree(player,d.name());
            return true;
        }catch(RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().error("Native technique learning transaction failed; preserving its paid state",failure);
            return NativeHunterAccess.hasLearned(player,d.name());
        }
    }
    private static void cast(AbilityExecutor.AbilityContext context,Definition d){
        var player=context.player();
        if(!mayEquip(player,d)||EpicFightGuardBridge.isActionLocked(player)||PowerOperations.suppressed(player)
            ||PowerOperations.phasing(player)||AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,d.familyKey())){
            context.noEffect();return;
        }
        boolean applied=perform(player,d);
        if(!applied){context.noEffect();return;}
        // Native registry owns the actual cost and per-skill deadline. A second
        // native key shares cooldown across grades, not a separate mana engine.
        AbilityCooldowns.set(player,HuntersGates.ID,d.familyKey(),d.cooldown());
        context.level().sendParticles(ParticleTypes.ENCHANT,player.getX(),player.getY()+1,player.getZ(),8,.35,.35,.35,.1);
    }
    private static boolean status(LivingEntity target,Definition d){
        var effect=d.family().effect();
        if(effect==null||!target.isAlive()||target.hasEffect(effect))return false;
        if(effect.equals(MobEffects.ABSORPTION)&&target.getAbsorptionAmount()>0)return false;
        return target.addEffect(new MobEffectInstance(effect,d.duration(),d.amplifier()));
    }
    private static boolean heal(LivingEntity target,Definition d){
        if(target==null||!target.isAlive()||target.getHealth()>=target.getMaxHealth())return false;
        float before=target.getHealth();target.heal((float)d.amount());return target.getHealth()>before;
    }
    private static boolean perform(ServerPlayer player,Definition d){
        return switch(d.family().mode()){
            case SELF_STATUS -> status(player,d);
            case SELF_HEAL -> heal(player,d);
            case ALLY_HEAL -> PowerTargets.allies(player,8).stream()
                .filter(t->t!=player&&t.distanceToSqr(player)<=64&&t.getHealth()<t.getMaxHealth())
                .min(Comparator.comparingDouble(t->t.getHealth()/Math.max(1,t.getMaxHealth())))
                .map(t->heal(t,d)).orElse(false);
            case PARTY_STATUS -> {
                boolean changed=false;
                for(var ally:PowerTargets.allies(player,8).stream().filter(t->t.distanceToSqr(player)<=64).limit(d.targetLimit()).toList())
                    changed|=status(ally,d);
                yield changed;
            }
            case AIMED_DAMAGE -> {
                var target=PowerTargets.aimed(player,12);
                yield target!=null&&NativeHunterAccess.hurt(player,target,(float)d.amount());
            }
            case AREA_DAMAGE -> {
                boolean changed=false;
                for(var target:PowerTargets.hostiles(player,4,d.targetLimit()))
                    changed|=NativeHunterAccess.hurt(player,target,(float)d.amount());
                yield changed;
            }
            case TARGET_STATUS -> {
                var target=PowerTargets.aimed(player,12);
                yield target!=null&&status(target,d);
            }
            case BLINK -> {
                var forward=player.getLookAngle().multiply(1,0,1);
                if(forward.lengthSqr()<.001||player.isPassenger())yield false;
                var direction=forward.normalize();
                // No chunk generation, wall bypass, or movement into unsupported ground.
                double distance=d.amount();boolean safe=true;
                for(double step=.25;step<=distance;step+=.25){
                    var body=player.getBoundingBox().move(direction.scale(step));
                    if(!com.huntersandgates.power.PowerCombat.isLoadedAndUnobstructed(player.serverLevel(),player,body.deflate(.01))){
                        safe=false;break;
                    }
                }
                var destination=player.position().add(direction.scale(distance));
                if(!safe||!PowerTargets.standable(player,destination))yield false;
                yield PowerTargets.safeTeleport(player,destination);
            }
            case GROUP_HEAL -> {
                boolean changed=false;
                for(var ally:PowerTargets.allies(player,8).stream().filter(t->t.distanceToSqr(player)<=64)
                    .filter(t->t.getHealth()<t.getMaxHealth()).limit(d.targetLimit()).toList())changed|=heal(ally,d);
                yield changed;
            }
            case CLEANSE -> {
                boolean changed=false;
                for(var ally:PowerTargets.allies(player,8).stream().filter(t->t.distanceToSqr(player)<=64)
                    .limit(d.targetLimit()).toList()){
                    var effect=ally.getActiveEffects().stream().filter(e->!e.getEffect().value().isBeneficial()).findFirst().orElse(null);
                    if(effect!=null)changed|=ally.removeEffect(effect.getEffect());
                }
                yield changed;
            }
            case AREA_STATUS -> {
                boolean changed=false;
                for(var target:PowerTargets.hostiles(player,6,d.targetLimit()))changed|=status(target,d);
                yield changed;
            }
            case KNOCKBACK -> {
                var target=PowerTargets.aimed(player,5);
                if(target==null)yield false;
                var prior=target.getDeltaMovement();
                target.knockback(d.amount(),player.getX()-target.getX(),player.getZ()-target.getZ());
                yield target.getDeltaMovement().distanceToSqr(prior)>1e-8;
            }
        };
    }
    private static final class SkillRuneItem extends Item{
        private final Definition definition;
        SkillRuneItem(Definition d,Properties properties){super(properties);definition=d;}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            if(level.isClientSide)return InteractionResultHolder.success(player.getItemInHand(hand));
            if(!(player instanceof ServerPlayer server))return InteractionResultHolder.fail(player.getItemInHand(hand));
            boolean learned=learn(server,hand,definition);
            server.displayClientMessage(Component.literal(learned?"Learned "+definition.name():
                "Technique unavailable: requires the matching hunter class, awakening, earlier grades, and an unlearned skill."),true);
            return learned?InteractionResultHolder.consume(server.getItemInHand(hand)):InteractionResultHolder.fail(server.getItemInHand(hand));
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
            lines.add(Component.literal(definition.name()+" | "+definition.rarity()).withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal(requiredRole(definition.family()).map(role->"Class: "+role.displayName())
                    .orElse("Shared utility technique")).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal(definition.detail()).withStyle(ChatFormatting.GRAY));
            if(definition.duration()>0)lines.add(Component.literal("Duration: "+definition.duration()/20.0+" seconds").withStyle(ChatFormatting.GRAY));
            if(definition.amount()>0)lines.add(Component.literal("Magnitude: "+definition.amount()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Native mana: "+definition.cost()+" | Cooldown: "+definition.cooldown()/20.0+" seconds").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Right-click to learn once; use native slots or /hgtechnique equip.").withStyle(ChatFormatting.DARK_AQUA));
            if(!definition.ordinary())lines.add(Component.literal("Exceptional discovery only.").withStyle(ChatFormatting.GOLD));
        }
    }
    private SkillRunestoneContent(){}
}
