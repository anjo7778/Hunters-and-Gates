package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.StorySceneDirector;
import fr.saruki.slrdungeons.network.CinematicNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Release only our own presentation before the pinned native director captures its state. */
@Mixin(targets = "fr.saruki.slrdungeons.client.cinematic.ClientCinematics", remap = false)
public abstract class StoryNativeCinematicHandoffMixin {
    @Inject(method = "start", at = @At("HEAD"), require = 1, remap = false)
    private static void huntersgates$yieldStoryScene(CinematicNetwork.Play packet, CallbackInfo callback) {
        StorySceneDirector.yieldToNative();
    }
}
