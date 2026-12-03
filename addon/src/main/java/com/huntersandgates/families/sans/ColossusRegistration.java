package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

/** Body infrastructure only. Neither an operator summon nor a granted native skill. */
public final class ColossusRegistration {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>,EntityType<ColossusBody>> BODY=TYPES.register("families/sans/colossus_body",
            ()->EntityType.Builder.<ColossusBody>of(ColossusBody::new,MobCategory.MISC)
                    .sized(ColossusBody.WIDTH,ColossusBody.HEIGHT).clientTrackingRange(10).updateInterval(2)
                    .noSave().noSummon().build(HuntersGates.ID+":families/sans/colossus_body"));
    private ColossusRegistration(){}
    static void register(IEventBus bus){TYPES.register(bus);bus.addListener(ColossusRegistration::attributes);}
    private static void attributes(EntityAttributeCreationEvent e){e.put(BODY.get(),ColossusBody.attributes().build());}
}
