package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.story.StoryView;
import com.huntersandgates.story.voice.StoryVoiceClient;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Private, interruptible replies from a physically present NPC the player actually addressed. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class StoryConversation {
    private static String sceneId;
    private static StoryView.Stage stage;
    private static List<StoryView.Line> lines = List.of();
    private static int index, elapsed, duration;
    private StoryConversation() {}

    public static void begin(StoryView.Quest quest, StoryView.Stage anchors) {
        clear();
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.screen != null
                || quest.dialogue().isEmpty() || !quest.sceneId().startsWith("npc_")
                || StorySceneDirector.otherDirectorBusy() || !mc.level.dimension().location().toString().equals(anchors.dimension())) return;
        sceneId = quest.sceneId(); stage = anchors; lines = quest.dialogue(); index = 0;
        if (speaker() == null) { clear(); return; }
        play();
    }
    private static void play() {
        var line = lines.get(index); elapsed = 0;
        duration = StoryVoiceClient.durationTicks(line.sound(), line.text());
        StoryVoiceClient.playPrivate(sceneId, line.id(), StoryPlayback.next(), line.speaker(), line.text(), line.profile(), line.sound());
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (sceneId == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.hurtTime > 0 || mc.screen != null
                || !mc.level.dimension().location().toString().equals(stage.dimension()) || StorySceneDirector.otherDirectorBusy()
                || speaker() == null) { clear(); return; }
        elapsed++;
        if (elapsed >= duration && !StoryVoiceClient.isPlayingAudio() && !StoryVoiceClient.isPreparingAudio()) {
            if (++index >= lines.size()) clear(); else play();
        }
    }
    public static Entity speaker() {
        var mc = Minecraft.getInstance();
        if (sceneId == null || stage == null || index >= lines.size() || mc.level == null || mc.player == null) return null;
        String name = lines.get(index).speaker();
        for (var actor : stage.actors()) {
            if (!actor.name().equalsIgnoreCase(name)) continue;
            Entity entity = mc.level.getEntity(actor.entityId());
            if (entity != null && entity.isAlive() && entity.getUUID().equals(actor.id()) && entity.distanceToSqr(mc.player) < 24 * 24)
                return entity;
        }
        return null;
    }
    public static void clear() {
        if (sceneId != null) StoryVoiceClient.cancelScene(sceneId);
        sceneId = null; stage = null; lines = List.of(); index = 0; elapsed = 0;
    }
}
