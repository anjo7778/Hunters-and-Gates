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
        if(ModList.get().isLoaded("mtr"))TransportPassengerNetwork.receiver(id->{
            if(org.mtr.client.VehicleRidingMovement.isRiding(id))MtrClientRidingAccessor.huntersgates$stopRiding();
        });
    }
}
