package com.huntersandgates.client.appearance;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import java.nio.file.Path;
import java.util.List;

/** Uses native configurable controls and does not replace any Hunter System screen. */
public final class AppearanceScreen extends Screen {
    private final Screen parent;
    private PlayerSkin.Model chosen;
    private String status = "Drop one Minecraft UV-mapped PNG here.";
    public AppearanceScreen(Screen parent) {
        super(Component.literal("Hunters & Gates | Appearance"));
        this.parent = parent;
    }

    @Override protected void init() {
        if (chosen == null) chosen = LocalAvatarSkins.size() > 0 ? LocalAvatarSkins.model()
                : minecraft.player == null ? PlayerSkin.Model.SLIM : minecraft.player.getSkin().model();
        int w = Math.min(200, width - 16);
        int x = (width - w) / 2;
        addRenderableWidget(Button.builder(Component.literal("Arm model: " + (chosen == PlayerSkin.Model.SLIM ? "Slim" : "Classic")), b -> {
            var next = chosen == PlayerSkin.Model.SLIM ? PlayerSkin.Model.WIDE : PlayerSkin.Model.SLIM;
            try {
                LocalAvatarSkins.changeModel(minecraft, next);
                chosen = next;
                b.setMessage(Component.literal("Arm model: " + (chosen == PlayerSkin.Model.SLIM ? "Slim" : "Classic")));
                status = "Arm model selected.";
            } catch (Exception ex) { status = "Model not changed: " + message(ex); }
        }).bounds(x, height / 2 - 28, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Restore account skin"), b -> {
            try {
                LocalAvatarSkins.reset(minecraft);
                chosen = minecraft.player.getSkin().model();
                status = "Account skin restored.";
                rebuildWidgets();
            } catch (Exception ex) { status = "Reset failed: " + message(ex); }
        }).bounds(x, height / 2 - 4, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(x, height / 2 + 20, w, 20).build());
    }

    @Override public void onFilesDrop(List<Path> files) {
        if (files.size() != 1) { status = "Drop exactly one PNG."; return; }
        try {
            LocalAvatarSkins.importSkin(minecraft, files.getFirst(), chosen);
            status = "Imported " + LocalAvatarSkins.size() + " x " + LocalAvatarSkins.size() + ".";
        } catch (Exception ex) { status = "Import rejected: " + message(ex); }
    }

    private static String message(Exception e) { return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(); }
    @Override public void tick() { if (!LocalAvatarSkins.allowed(minecraft)) onClose(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, title, width / 2, Math.max(4, height / 2 - 72), 0xffffff);
        String active = LocalAvatarSkins.size() == 0 ? "Account skin" : LocalAvatarSkins.size() + " x " + LocalAvatarSkins.size() + " active";
        g.drawCenteredString(font, active, width / 2, Math.max(15, height / 2 - 56), 0x9dcfe4);
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, font.plainSubstrByWidth(status, Math.max(1, width - 12)), width / 2, height / 2 + 48, 0xffffff);
        g.drawCenteredString(font, "Local only; 8K requires up to 256 MiB decoded texture memory.", width / 2, height / 2 + 60, 0xaaaaaa);
    }
}
