package com.huntersandgates.monarch.input.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.monarch.input.MonarchControlStatePacket;
import com.huntersandgates.monarch.input.MonarchSettingsOpenPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class MonarchControlClientRegistration {
    private MonarchControlClientRegistration(){}
    @SubscribeEvent public static void soundtrack(net.neoforged.neoforge.event.AddPackFindersEvent event){
        ManifestSceneClient.find(event);
    }
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent event){
        MonarchKeyBindings.register(event);MonarchControlStatePacket.installClient(MonarchInputClient::receive);MonarchSettingsOpenPacket.installClient(MonarchInputClient::openSettings);
        com.huntersandgates.monarch.input.RangedHudPacket.installClient(RangedCombatHud::receive);
        com.huntersandgates.monarch.input.ManifestScenePacket.install(ManifestSceneClient::receive);
        com.huntersandgates.families.sans.ranged.RangedFlightInputPacket.installClient(com.huntersandgates.families.sans.client.ranged.RangedFlightInputClient::receive);
        com.huntersandgates.families.sans.ranged.RangedFlightInputPacket.installSupportClient(com.huntersandgates.families.sans.client.ranged.RangedFlightInputClient::receiveSupport);
    }
}
