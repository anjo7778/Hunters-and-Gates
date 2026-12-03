package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD)
public final class TransportEngineSetup {
    private TransportEngineSetup(){}
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event){
        if(ModList.get().isLoaded("automobility"))event.enqueueWork(AutomobilityAdapter::initialize);
    }
}
