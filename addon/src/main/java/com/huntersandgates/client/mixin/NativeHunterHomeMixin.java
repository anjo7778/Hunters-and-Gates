package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeHunterHomePanel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the authorized tablet's ordinary Hunter Home body changes; all native state remains read-only. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.client.HunterSocietyHubScreen", remap = false)
public abstract class NativeHunterHomeMixin {
    @Shadow private CompoundTag snapshot;
    @Shadow private int contentX;
    @Shadow private int contentY;
    @Shadow private int contentW;
    @Shadow private int panelY;
    @Shadow private int panelH;

    @Inject(method = "renderOverview", at = @At("HEAD"), cancellable = true, require = 1)
    private void huntersgates$taskFocusedHome(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo callback) {
        int x = contentX + 10, y = contentY + 10, width = contentW - 20, bottom = panelY + panelH - 38;
        if (!NativeHunterHomePanel.supports((Screen) (Object) this, snapshot, width, bottom - y)) return;
        NativeHunterHomePanel.render(graphics, snapshot, x, y, width, bottom, mouseX, mouseY);
        callback.cancel();
    }

    @Inject(method = "clickOverview", at = @At("HEAD"), cancellable = true, require = 1)
    private void huntersgates$taskFocusedHomeClick(double mouseX, double mouseY, CallbackInfoReturnable<Boolean> callback) {
        int x = contentX + 10, y = contentY + 10, width = contentW - 20, bottom = panelY + panelH - 38;
        var screen = (Screen) (Object) this;
        if (!NativeHunterHomePanel.supports(screen, snapshot, width, bottom - y)) return;
        callback.setReturnValue(NativeHunterHomePanel.click(screen, snapshot, x, y, width, bottom, mouseX, mouseY));
    }
}
