package com.huntersandgates.entity;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PowerEntities {
    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>, EntityType<PowerConstructEntity>> CONSTRUCT = TYPES.register(
            "power_construct", () -> EntityType.Builder.<PowerConstructEntity>of(PowerConstructEntity::new, MobCategory.MISC)
                    .sized(.4f, .4f).clientTrackingRange(8).updateInterval(1).noSave().noSummon()
                    .build(HuntersGates.ID + ":power_construct"));
    public static final DeferredHolder<EntityType<?>,EntityType<MedicalStretcherEntity>> STRETCHER=TYPES.register(
            "medical_stretcher",()->EntityType.Builder.<MedicalStretcherEntity>of(MedicalStretcherEntity::new,MobCategory.MISC)
                    .sized(2.3f,.75f).clientTrackingRange(6).updateInterval(1).noSave().noSummon().build(HuntersGates.ID+":medical_stretcher"));
    public static final DeferredHolder<EntityType<?>,EntityType<ForgeHammerEntity>> FORGE_HAMMER=TYPES.register(
            "forge_hammer_visual",()->EntityType.Builder.<ForgeHammerEntity>of(ForgeHammerEntity::new,MobCategory.MISC)
            .sized(.05f,.05f).clientTrackingRange(6).updateInterval(1).noSave().noSummon()
            .build(HuntersGates.ID+":forge_hammer_visual"));
    private PowerEntities() {}
    public static final DeferredHolder<EntityType<?>,EntityType<PowerEffectEntity>> EFFECT=TYPES.register(
            "power_effect",()->EntityType.Builder.<PowerEffectEntity>of(PowerEffectEntity::new,MobCategory.MISC)
            .sized(.1f,.1f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().build(HuntersGates.ID+":power_effect"));
    public static final DeferredHolder<EntityType<?>,EntityType<PowerDecoyEntity>> DECOY=TYPES.register("power_decoy",()->EntityType.Builder.<PowerDecoyEntity>of(PowerDecoyEntity::new,MobCategory.MISC).sized(.6f,1.8f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().build(HuntersGates.ID+":power_decoy"));
}
