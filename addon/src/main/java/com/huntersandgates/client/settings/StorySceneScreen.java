package com.huntersandgates.client.settings;

import com.huntersandgates.client.appearance.LocalAvatarSkins;
import com.huntersandgates.story.StoryView;
import com.huntersandgates.story.voice.StoryVoiceClient;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Skippable original scenes over actual world actors. No playback action completes a quest. */
public final class StorySceneScreen extends Screen {
    private final Screen parent;
    private final String sceneId;
    private final List<StoryView.Line> lines;
    private final StoryView.Stage stage;
    private boolean initialized, ownedCamera, savedHud, automatic = true, cameraObserved;
    private CameraType savedCamera;
    private UUID player;
    private Vec3 start;
    private int lineIndex, elapsed, duration;
    private float yaw;
    private String notice = "Escape returns to your journal";

    public StorySceneScreen(Screen parent, String sceneId, List<StoryView.Line> lines, StoryView.Stage stage) {
        super(Component.literal("Story scene"));
        this.parent = parent; this.sceneId = sceneId; this.lines = List.copyOf(lines); this.stage = stage;
        if (lines.isEmpty() || lines.size() > 12 || !stage.permitted()) throw new IllegalArgumentException("Unavailable scene");
    }

    @Override protected void init() {
        font = CivicTypography.body();
        if (!initialized) {
            initialized = true;
            if (!StorySceneDirector.mayBegin() || !minecraft.level.dimension().location().toString().equals(stage.dimension())) {
                notice = "This scene is unavailable while another encounter is active.";
            } else {
                player = minecraft.player.getUUID(); start = minecraft.player.position(); yaw = minecraft.player.getYRot();
                savedCamera = minecraft.options.getCameraType(); savedHud = minecraft.options.hideGui;
                minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK); minecraft.options.hideGui = true;
                ownedCamera = true;
                play();
            }
        }
        int width = Math.min(180, Math.max(45, (this.width - 32) / 3));
        int left = (this.width - width * 3 - 16) / 2;
        addRenderableWidget(CivicTheme.button(Component.literal(lineIndex + 1 < lines.size() ? "Next line" : "Finish scene"), ignored -> advance())
                .bounds(left, height - 27, width, 20).build());
        addRenderableWidget(CivicTheme.button(Component.literal(automatic ? "Auto: on" : "Auto: off"), ignored -> {
            automatic = !automatic; rebuildWidgets();
        }).bounds(left + width + 8, height - 27, width, 20).build());
        addRenderableWidget(CivicTheme.button(Component.literal("Return"), ignored -> onClose())
                .bounds(left + 2 * (width + 8), height - 27, width, 20).build());
    }

    private void play() {
        elapsed = 0;
        var line = lines.get(lineIndex);
        StoryVoiceClient.cancelScene(sceneId);
        duration = StoryVoiceClient.durationTicks(line.sound(), line.text());
        StoryVoiceClient.playPrivate(sceneId, line.id(), StoryPlayback.next(), line.speaker(), line.text(), line.profile(), line.sound());
        if (line.speaker().equalsIgnoreCase("you") || line.speaker().equalsIgnoreCase(minecraft.player.getName().getString()))
            LocalAvatarSkins.speak(minecraft, line.text().length());
    }

    private void advance() {
        if (!ownedCamera || lineIndex + 1 >= lines.size()) { onClose(); return; }
        lineIndex++; play(); rebuildWidgets();
    }

    @Override public void tick() {
        super.tick();
        if (!ownedCamera) return;
        if (StorySceneDirector.otherDirectorBusy()) {
            // Native ownership takes priority even if its teleport also changed
            // our player/dimension guard in this same tick.
            if (!StorySceneDirector.otherDirectorOwnsCamera()) yieldForNative();
            else if (minecraft.screen == this) minecraft.setScreen(null);
            return;
        }
        if (minecraft.player == null || minecraft.level == null || !minecraft.player.getUUID().equals(player)
                || !minecraft.player.isAlive() || minecraft.player.hurtTime > 0 || minecraft.player.isPassenger()
                || minecraft.player.position().distanceToSqr(start) > 4
                || !minecraft.level.dimension().location().toString().equals(stage.dimension())) {
            abortToWorld(); return;
        }
        elapsed++;
        if (automatic && elapsed >= duration && !StoryVoiceClient.isPlayingAudio()
                && !StoryVoiceClient.isPreparingAudio()) advance();
    }

    Vec3 focus() {
        var actual = speakingActor();
        if (actual != null) return actual.position().add(0, actual.getBbHeight() * .8, 0);
        if (!stage.actors().isEmpty()) {
            var anchor = stage.actors().get(lineIndex % stage.actors().size());
            var observed = minecraft.level.getEntity(anchor.entityId());
            if (observed != null && observed.isAlive() && observed.getUUID().equals(anchor.id())
                    && observed.distanceToSqr(minecraft.player) < 64 * 64)
                return observed.position().add(0, observed.getBbHeight() * .8, 0);
        }
        return minecraft.player.position().add(0, minecraft.player.getBbHeight() * .8, 0);
    }

    public Entity speakingActor() {
        if (minecraft == null || minecraft.level == null || minecraft.player == null || stage.actors().isEmpty()) return null;
        String speaker = lines.get(lineIndex).speaker();
        var anchor = stage.actors().stream().filter(actor -> actor.name().equalsIgnoreCase(speaker)).findFirst().orElse(null);
        if (anchor == null) return null;
        var entity = minecraft.level.getEntity(anchor.entityId());
        return entity != null && entity.getUUID().equals(anchor.id()) && entity.isAlive()
                && entity.distanceToSqr(minecraft.player) <= 64 * 64 ? entity : null;
    }

    float orbitAngle(double partialTick) {
        double fraction = Math.clamp((elapsed + partialTick) / Math.max(1, duration), 0, 1);
        double eased = fraction * fraction * (3 - 2 * fraction);
        return (float) Math.toRadians(yaw + (lineIndex % 2 == 0 ? 55 : 125) + 10 * eased);
    }
    boolean closeShot() { return lineIndex % 2 != 0; }
    boolean cameraActive() { return ownedCamera; }
    void cameraObserved() { cameraObserved = true; }
    public boolean hasRenderedCamera() { return cameraObserved; }
    public String sceneId() { return sceneId; }
    public int lineIndex() { return lineIndex; }

    @Override public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float delta) {
        // The actual world remains visible. Only owned letterbox/subtitle panels are painted.
        gui.fill(0, 0, width, 25, 0xE510141D);
        gui.drawCenteredString(font, "HUNTERS & GATES", width / 2, 9, CivicTheme.BLUE);
        int textWidth = Math.max(60, Math.min(700, width - 40));
        var line = lines.get(lineIndex);
        var wrapped = font.split(Component.literal(line.text()), textWidth);
        int perPage = Math.max(1, Math.min(7, (height - 115) / 11));
        int pages = Math.max(1, (wrapped.size() + perPage - 1) / perPage);
        int page = Math.min(pages - 1, Math.max(0, elapsed) * pages / Math.max(1, duration));
        int first = page * perPage, end = Math.min(wrapped.size(), first + perPage);
        int top = Math.max(30, height - 72 - (end - first) * 11);
        gui.fill(0, top - 12, width, height, 0xE510141D);
        gui.drawCenteredString(font, line.speaker(), width / 2, top - 4, CivicTheme.BLUE);
        for (int i = first; i < end; i++) gui.drawString(font, wrapped.get(i), (width - textWidth) / 2, top + 12 + (i - first) * 11, CivicTheme.TEXT, false);
        gui.drawCenteredString(font, notice, width / 2, height - 41, CivicTheme.MUTED);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() {
        if (minecraft == null || minecraft.screen != this) return;
        if (StorySceneDirector.otherDirectorBusy()) {
            if (!StorySceneDirector.otherDirectorOwnsCamera()) yieldForNative();
            else minecraft.setScreen(null);
        } else minecraft.setScreen(parent);
    }
    private void abortToWorld() {
        StoryVoiceClient.cancelScene(sceneId);
        restoreOwnedPresentation();
        if (minecraft != null && minecraft.screen == this) minecraft.setScreen(null);
    }
    public void yieldForNative() {
        StoryVoiceClient.cancelScene(sceneId);
        restoreOwnedPresentation();
        if (minecraft != null && minecraft.screen == this) minecraft.setScreen(null);
    }
    private void restoreOwnedPresentation() {
        if (!ownedCamera || minecraft == null) return;
        if (minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) minecraft.options.setCameraType(savedCamera);
        if (minecraft.options.hideGui) minecraft.options.hideGui = savedHud;
        ownedCamera = false;
    }
    @Override public void removed() {
        StoryVoiceClient.cancelScene(sceneId);
        if (ownedCamera && minecraft != null) {
            // A native director that already took ownership retains its state.
            if (!StorySceneDirector.otherDirectorOwnsCamera()) {
                restoreOwnedPresentation();
            }
            ownedCamera = false;
        }
        super.removed();
    }
}
