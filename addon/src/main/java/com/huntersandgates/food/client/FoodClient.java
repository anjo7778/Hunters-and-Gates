package com.huntersandgates.food.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.food.FoodNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class FoodClient {
    private FoodClient(){}
    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event){
        FoodNetwork.receiver(shop->{
            var mc=Minecraft.getInstance();
            if(mc.player==null||!mc.player.isAlive())return;
            if(mc.screen instanceof FoodShopScreen screen)screen.update(shop);
            else if(mc.screen==null)mc.setScreen(new FoodShopScreen(shop));
        });
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){FoodNetwork.receiver(null);}
}
