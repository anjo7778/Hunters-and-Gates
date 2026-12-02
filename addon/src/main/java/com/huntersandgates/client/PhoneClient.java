package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.phone.PhoneNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class PhoneClient {
    private PhoneClient() {}
    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        PhoneWatchClient.clear();
        PhoneNetwork.setWatchReceiver(PhoneWatchClient::receive);
        PhoneNetwork.setPreferencesReceiver(reply->{if(Minecraft.getInstance().screen instanceof PhonePreferencesScreen settings)settings.receive(reply);});
        PhoneNetwork.setChatReceiver(reply->{if(Minecraft.getInstance().screen instanceof PhoneChatScreen chat)chat.receive(reply);});
        PhoneNetwork.setFinanceReceiver(reply->{if(Minecraft.getInstance().screen instanceof PhoneFinanceScreen finance)finance.receive(reply);});
        PhoneNetwork.setTravelReceiver(reply->{if(Minecraft.getInstance().screen instanceof PhoneScreen phone)phone.receiveTravel(reply);});
        PhoneNetwork.setSafetyReceiver(reply->{if(Minecraft.getInstance().screen instanceof PhoneScreen phone)phone.receiveSafety(reply);});
        PhoneNetwork.setCredentialReceiver(reply->{if(Minecraft.getInstance().screen instanceof PhoneScreen phone)phone.receiveCredential(reply);});
        PhoneNetwork.setEstateReceiver(reply -> { if(Minecraft.getInstance().screen instanceof PhoneScreen phone)phone.receiveEstate(reply); });
        PhoneNetwork.setMarketReceiver(reply -> {
            if (Minecraft.getInstance().screen instanceof PhoneScreen phone) phone.receiveMarket(reply);
        });
        PhoneNetwork.setBankReceiver(reply -> {
            if (Minecraft.getInstance().screen instanceof PhoneScreen phone) phone.receiveBank(reply);
        });
        PhoneNetwork.setClientReceiver(view -> {
            var mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null && mc.player.isAlive() && mc.screen == null)
                mc.setScreen(new PhoneScreen(view));
        });
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        PhoneNetwork.setClientReceiver(null);
        PhoneNetwork.setBankReceiver(null);
        PhoneNetwork.setMarketReceiver(null);
        PhoneNetwork.setEstateReceiver(null);
        PhoneNetwork.setCredentialReceiver(null);
        PhoneNetwork.setSafetyReceiver(null);
        PhoneNetwork.setTravelReceiver(null);
        PhoneNetwork.setFinanceReceiver(null);
        PhoneNetwork.setChatReceiver(null);
        PhoneNetwork.setWatchReceiver(null);
        PhoneNetwork.setPreferencesReceiver(null);
        PhoneWatchClient.clear();
    }
}
