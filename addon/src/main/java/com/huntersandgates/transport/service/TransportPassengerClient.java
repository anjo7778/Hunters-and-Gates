package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.transport.service.mixin.MtrClientRidingAccessor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class TransportPassengerClient {
    private TransportPassengerClient(){}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        if(ModList.get().isLoaded("mtr"))TransportNativeClockNetwork.receiver(NativeTransportClientClock::receive);
        if(ModList.get().isLoaded("mtr"))TransportPassengerNetwork.receiver(id->{
            if(org.mtr.client.VehicleRidingMovement.isRiding(id)){
                MtrClientRidingAccessor.huntersgates$stopRiding();
            }
            // Native isRiding compares the supplied ID; zero is its unmounted
            // state. Also clear a replay if native code already dismounted,
            // while leaving a different current passenger vehicle alone.
            if(org.mtr.client.VehicleRidingMovement.isRiding(0)){
                // Native movement also queues an absolute-position replay at
                // client-tick end. Its stopRiding clears only the riding IDs;
                // replaying the old cabin position after the server's exit
                // teleport would pull this passenger off the platform again.
                // The pinned native scheduler accepts null as its empty slot.
                org.mtr.MTRClient.scheduleMovePlayer(null);
            }
        });
    }
}
