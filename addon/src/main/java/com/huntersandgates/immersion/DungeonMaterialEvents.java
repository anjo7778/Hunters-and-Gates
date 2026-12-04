package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;

@EventBusSubscriber(modid=HuntersGates.ID)
public final class DungeonMaterialEvents {
    private DungeonMaterialEvents(){}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void drops(LivingDropsEvent event){
        if(ModList.get().isLoaded("hunter_society")&&!event.getEntity().level().isClientSide())
            NativeDungeonMaterialWork.observeDrops(event);
    }
    @SubscribeEvent
    public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        if(ModList.get().isLoaded("hunter_society"))NativeDungeonMaterialWork.stopped(event.getServer());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(EntityTickEvent.Post event){
        if(ModList.get().isLoaded("hunter_society")&&event.getEntity() instanceof HunterEntity hunter
                &&hunter.level() instanceof ServerLevel level
                &&Math.floorMod((long)hunter.tickCount+hunter.getId(),NativeDungeonMaterialWork.workCadence(hunter))==0)
            NativeDungeonMaterialWork.tick(hunter,level);
    }
}
