package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.solocraft.entity.HunterEntity;

/** Staggered checks of existing loaded bodies. Only changed looks and new tracking are sent. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class WardrobeEvents {
    private static final Map<HunterEntity,WardrobeLook> LAST=new WeakHashMap<>();
    private WardrobeEvents(){}
    private static boolean nativeLoaded(){return ModList.get().isLoaded("hunter_society");}
    private static WardrobeNetwork.Update update(HunterEntity h,WardrobeLook look){
        return new WardrobeNetwork.Update(h.getId(),h.getUUID(),look);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event){
        if(!nativeLoaded()||!(event.getEntity() instanceof ServerPlayer viewer)
                ||!(event.getTarget() instanceof HunterEntity h)
                ||!(h.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var look=NativeWardrobeProjection.look(h);
        // A new viewer may arrive between periodic checks. Broadcast a changed
        // projection to existing viewers as well, so a transient B after A cannot
        // leave the new recipient stuck on B when the next periodic look is A.
        var old=LAST.put(h,look);
        if(old!=null&&!look.equals(old))
            PacketDistributor.sendToPlayersTrackingEntity(h,update(h,look));
        PacketDistributor.sendToPlayer(viewer,update(h,look));
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!nativeLoaded()||!(event.getEntity() instanceof HunterEntity h)
                ||!(h.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||Math.floorMod((long)h.tickCount+h.getId(),40L)!=0)return;
        var look=NativeWardrobeProjection.look(h);
        var old=LAST.put(h,look);
        if(!look.equals(old)&&(old!=null||!look.equals(WardrobeLook.NONE)))
            PacketDistributor.sendToPlayersTrackingEntity(h,update(h,look));
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){LAST.clear();}
}
