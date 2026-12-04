package com.huntersandgates.client.settings;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class CityTerminalClient {
    private CityTerminalClient(){}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        CityTerminalNetwork.setReceiver(reply->{
            var minecraft=Minecraft.getInstance();if(minecraft.player==null)return;
            if(reply.request()==0)minecraft.setScreen(new CityTerminalScreen(reply.snapshot()));
            else if(minecraft.screen instanceof CityTerminalScreen screen)screen.receive(reply);
        });
    }
}
