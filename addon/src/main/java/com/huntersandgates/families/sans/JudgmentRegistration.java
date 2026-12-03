package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

public final class JudgmentRegistration {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>,EntityType<JudgmentColossus>> BOSS=TYPES.register("families/sans/judgment_colossus",
            ()->EntityType.Builder.<JudgmentColossus>of(JudgmentColossus::new,MobCategory.MONSTER)
                    .sized(ColossusBody.WIDTH,ColossusBody.HEIGHT).clientTrackingRange(10).updateInterval(2)
                    .noSave().noSummon().build(HuntersGates.ID+":families/sans/judgment_colossus"));
    private JudgmentRegistration(){}
    static void register(IEventBus bus){
        TYPES.register(bus);bus.addListener(JudgmentRegistration::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent event){event.put(BOSS.get(),JudgmentColossus.attributes().build());}
}
