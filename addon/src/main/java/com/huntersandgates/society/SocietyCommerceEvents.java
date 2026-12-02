package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.DutyArmamentService;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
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
        if (!event.getEntity().level().isClientSide() && ModList.get().isLoaded("hunter_society")){
            CommerceService.entityTick(event.getEntity());
            DutyArmamentService.tick(event.getEntity());
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void noDetachedDutyView(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide()&&ModList.get().isLoaded("hunter_society")
                &&event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity drop
                &&DutyArmamentService.isViewStack(drop.getItem()))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void noDuplicateDutyLoot(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event){
        if(!event.getEntity().level().isClientSide()&&ModList.get().isLoaded("hunter_society"))
            event.getDrops().removeIf(drop->DutyArmamentService.isViewStack(drop.getItem()));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide()&&ModList.get().isLoaded("hunter_society"))
            DutyArmamentService.discardStaleView(event.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void leaving(EntityLeaveLevelEvent event){
        if(!event.getLevel().isClientSide()&&ModList.get().isLoaded("hunter_society"))
            DutyArmamentService.release(event.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide() && ModList.get().isLoaded("hunter_society")){
            DutyArmamentService.release(event.getEntity());
            CommerceService.recordDeath(event.getEntity());
        }
    }
}
