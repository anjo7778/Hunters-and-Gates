package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.commerce.WorkshopAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Additive direct-interaction protection. Never bypass existing property
 * permission checks. Capability/GUI sessions and native network isolation
 * must be addressed separately before material transfer. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class WorkshopAccessEvents {
    private static boolean available(){
        return ModList.get().isLoaded("hunter_society")&&ModList.get().isLoaded("slrforge");
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!available()||!(event.getEntity() instanceof ServerPlayer player))return;
        if(WorkshopAccess.denies(player.serverLevel(),event.getPos(),false)){
            event.setCanceled(true);
            player.displayClientMessage(Component.literal("This workstation is reserved for a manufacturing job."),true);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent event){
        if(available()&&event.getPlayer() instanceof ServerPlayer player
                &&WorkshopAccess.denies(player.serverLevel(),event.getPos(),true))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void placeBlock(BlockEvent.EntityPlaceEvent event){
        if(available()&&event.getLevel() instanceof ServerLevel level
                &&WorkshopAccess.denies(level,event.getPos(),true))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void explosion(ExplosionEvent.Detonate event){
        if(available()&&event.getLevel() instanceof ServerLevel level)
            event.getAffectedBlocks().removeIf(pos->WorkshopAccess.denies(level,pos,true));
    }
    private WorkshopAccessEvents(){}
}
