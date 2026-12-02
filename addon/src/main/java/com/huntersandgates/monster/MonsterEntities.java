package com.huntersandgates.monster;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = HuntersGates.ID, bus = EventBusSubscriber.Bus.MOD)
public final class MonsterEntities {
    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>, EntityType<MonsterGuardEntity>> GUARD = TYPES.register(
            "colony_guard", () -> EntityType.Builder.<MonsterGuardEntity>of(MonsterGuardEntity::new, MobCategory.MONSTER)
                    .sized(.6f, 1.95f).clientTrackingRange(8).updateInterval(3).noSave().noSummon()
                    .build(HuntersGates.ID + ":colony_guard"));
    public static final DeferredHolder<EntityType<?>, EntityType<MonsterSettlementEntity>> CORE = TYPES.register(
            "colony_core", () -> EntityType.Builder.<MonsterSettlementEntity>of(MonsterSettlementEntity::new, MobCategory.MISC)
                    .sized(2.8F,2.6F).clientTrackingRange(10).updateInterval(10).noSave().noSummon()
                    .build(HuntersGates.ID + ":colony_core"));
    private MonsterEntities() {}
    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent event) {
        event.put(GUARD.get(), MonsterGuardEntity.attributes().build());
        event.put(CORE.get(), MonsterSettlementEntity.attributes().build());
    }
}
