package com.huntersandgates.bestiary;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Command-spawnable pilot only. No biome, gate or reward registration. */
public final class MonsterEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
        DeferredRegister.create(Registries.ENTITY_TYPE, HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>, EntityType<GreenSlimeEntity>> GREEN_SLIME =
        TYPES.register("green_slime", () -> EntityType.Builder.of(GreenSlimeEntity::new, MobCategory.MONSTER)
            .sized(.9F, .8F).clientTrackingRange(8).updateInterval(1).build(HuntersGates.ID + ":green_slime"));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcWarriorEntity>> ORC_WARRIOR =
        TYPES.register("orc_warrior", () -> EntityType.Builder.of(OrcWarriorEntity::new, MobCategory.MONSTER)
            .sized(.95F,2.3F).clientTrackingRange(8).updateInterval(1).build(HuntersGates.ID + ":orc_warrior"));

    public static final DeferredHolder<EntityType<?>, EntityType<YoungDragonEntity>> YOUNG_DRAGON =
        TYPES.register("young_dragon", () -> EntityType.Builder.of(YoungDragonEntity::new, MobCategory.MONSTER)
            .sized(1.8F,1.5F).clientTrackingRange(10).updateInterval(1).build(HuntersGates.ID + ":young_dragon"));

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(MonsterEntities::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GREEN_SLIME.get(), GreenSlimeEntity.attributes().build());
        event.put(ORC_WARRIOR.get(), OrcWarriorEntity.attributes().build());
        event.put(YOUNG_DRAGON.get(), YoungDragonEntity.attributes().build());
    }
    private MonsterEntities() {}
}
