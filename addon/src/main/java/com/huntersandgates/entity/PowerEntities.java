package com.huntersandgates.entity;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PowerEntities {
    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>,EntityType<com.huntersandgates.families.sans.ranged.RangedLastJudgeBossEntity>> LAST_JUDGE=TYPES.register(
            "last_judge",()->EntityType.Builder.<com.huntersandgates.families.sans.ranged.RangedLastJudgeBossEntity>of(
                    com.huntersandgates.families.sans.ranged.RangedLastJudgeBossEntity::new,MobCategory.MONSTER)
                    .sized(.6f,1.99f).clientTrackingRange(12).updateInterval(1).noSave().noSummon().build(HuntersGates.ID+":last_judge"));
    public static final DeferredHolder<EntityType<?>, EntityType<PowerConstructEntity>> CONSTRUCT = TYPES.register(
            "power_construct", () -> EntityType.Builder.<PowerConstructEntity>of(PowerConstructEntity::new, MobCategory.MISC)
                    .sized(.4f, .4f).clientTrackingRange(8).updateInterval(1).noSave().noSummon()
                    .build(HuntersGates.ID + ":power_construct"));
    public static final DeferredHolder<EntityType<?>,EntityType<MedicalStretcherEntity>> STRETCHER=TYPES.register(
            "medical_stretcher",()->EntityType.Builder.<MedicalStretcherEntity>of(MedicalStretcherEntity::new,MobCategory.MISC)
                    .sized(2.3f,.75f).clientTrackingRange(6).updateInterval(1).noSave().noSummon().build(HuntersGates.ID+":medical_stretcher"));
    private PowerEntities() {}
    public static final DeferredHolder<EntityType<?>,EntityType<PowerArmamentEntity>> ARMAMENT=TYPES.register(
            "armament_controller",()->EntityType.Builder.<PowerArmamentEntity>of(PowerArmamentEntity::new,MobCategory.MISC)
            .sized(.1f,.1f).clientTrackingRange(10).updateInterval(2).noSave().noSummon().build(HuntersGates.ID+":armament_controller"));
    public static final DeferredHolder<EntityType<?>,EntityType<PowerFieldEntity>> FIELD=TYPES.register(
            "power_field",()->EntityType.Builder.<PowerFieldEntity>of(PowerFieldEntity::new,MobCategory.MISC)
            .sized(.1f,.1f).clientTrackingRange(10).updateInterval(2).noSave().noSummon().build(HuntersGates.ID+":power_field"));
    public static final DeferredHolder<EntityType<?>,EntityType<PowerSummonEntity>> SUMMON=TYPES.register(
            "power_summon",()->EntityType.Builder.<PowerSummonEntity>of(PowerSummonEntity::new,MobCategory.MISC)
            .sized(.9f,1.1f).clientTrackingRange(8).updateInterval(2).noSave().noSummon().build(HuntersGates.ID+":power_summon"));
    public static final DeferredHolder<EntityType<?>,EntityType<FrostConstructEntity>> FROST_CONSTRUCT=TYPES.register(
            "frost_construct",()->EntityType.Builder.<FrostConstructEntity>of(FrostConstructEntity::new,MobCategory.MISC)
            .sized(1.25f,2.35f).clientTrackingRange(8).updateInterval(2).noSave().noSummon().build(HuntersGates.ID+":frost_construct"));
    public static final DeferredHolder<EntityType<?>,EntityType<PowerFormationEntity>> FORMATION=TYPES.register(
            "formation_controller",()->EntityType.Builder.<PowerFormationEntity>of(PowerFormationEntity::new,MobCategory.MISC)
            .sized(.1f,.1f).clientTrackingRange(10).updateInterval(2).noSave().noSummon().build(HuntersGates.ID+":formation_controller"));
    public static final DeferredHolder<EntityType<?>,EntityType<PowerEffectEntity>> EFFECT=TYPES.register(
            "power_effect",()->EntityType.Builder.<PowerEffectEntity>of(PowerEffectEntity::new,MobCategory.MISC)
            .sized(.1f,.1f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().build(HuntersGates.ID+":power_effect"));
    public static final DeferredHolder<EntityType<?>,EntityType<PowerDecoyEntity>> DECOY=TYPES.register("power_decoy",()->EntityType.Builder.<PowerDecoyEntity>of(PowerDecoyEntity::new,MobCategory.MISC).sized(.6f,1.8f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().build(HuntersGates.ID+":power_decoy"));
}
