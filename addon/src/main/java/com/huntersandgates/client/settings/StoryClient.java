package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.story.StoryNetwork;
import com.huntersandgates.story.voice.StoryVoiceClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class StoryClient {
    private StoryClient() {}
    public static void open(Screen parent) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null && mc.player.isAlive() && !StorySceneDirector.otherDirectorBusy())
            mc.setScreen(new StoryScreen(parent, null));
    }
    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        StoryVoiceClient.register();
        StoryNetwork.setClientReceiver(reply -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || !mc.player.isAlive()) return;
            StoryScore.update(reply.view());
            if (mc.screen instanceof StoryScreen screen) screen.receive(reply);
            else if (reply.requestId() == 0 && mc.screen == null && !StorySceneDirector.otherDirectorBusy())
                mc.setScreen(new StoryScreen(null, reply.view()));
        });
        StoryNetwork.setSnapshotReceiver(snapshot -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || !mc.player.isAlive()) return;
            StoryScore.update(snapshot.view());
            if (mc.screen instanceof StoryScreen screen) screen.liveUpdate(snapshot.view());
            if (snapshot.speak()) StoryConversation.begin(snapshot.view().quest(), snapshot.view().stage());
        });
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        StoryNetwork.setClientReceiver(null);
        StoryNetwork.setSnapshotReceiver(null);
        StoryConversation.clear(); StoryScore.clear();
        StoryVoiceClient.clear();
    }
}
