package com.huntersandgates.monster.intelligence.hunter;

import com.huntersandgates.HuntersGates;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Optional Hunter Society classes are reached only after the installed-mod check. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class HunterKnowledgeEvents {
    private HunterKnowledgeEvents(){}
    @SubscribeEvent public static void damaged(LivingDamageEvent.Post event){
        if(ModList.get().isLoaded("hunter_society"))NativeHunterIntelligence.damaged(event);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        if(ModList.get().isLoaded("hunter_society"))NativeHunterIntelligence.stopped(event.getServer());
    }
}
