package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Players retain native ownership through death/respawn. Optional NPC death
 * reconciliation also handles settled simulation deaths and loaded old saves. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchSuccessionEvents {
    private MonarchSuccessionEvents(){}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(server.getTickCount()%200==0&&ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.society.NativeSocietyMonarchAccess.releasePermanentlyDeadClaims(server);
    }
}
