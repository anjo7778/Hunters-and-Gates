package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ColossusMenuNetwork;
import com.huntersandgates.families.sans.ColossusRenewal;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ColossusMenuClient {
    private ColossusMenuClient(){}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->ColossusMenuNetwork.installClientReceiver(ColossusMenuClient::receive));
    }
    private static void receive(ColossusMenuNetwork.State state){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        if(state.open()&&state.sequence()==0){
            ColossusRenewal.Settings.decode(state.encoded()).ifPresent(s->mc.setScreen(new ColossusMenuScreen(state,s)));
        }else if(mc.screen instanceof ColossusMenuScreen screen)screen.receive(state);
    }
}
