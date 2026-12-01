package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.commerce.CommerceService;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Optional native services receive actual equipment, movement and death events. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SocietyCommerceEvents {
    private SocietyCommerceEvents() {}
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(EntityTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide() && ModList.get().isLoaded("hunter_society"))
            CommerceService.entityTick(event.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide() && ModList.get().isLoaded("hunter_society"))
            CommerceService.recordDeath(event.getEntity());
    }
}
