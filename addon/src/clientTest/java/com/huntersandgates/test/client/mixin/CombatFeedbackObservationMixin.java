package com.huntersandgates.test.client.mixin;

import com.huntersandgates.appearance.CombatFeedbackNetwork;
import com.huntersandgates.client.appearance.ClientCombatFeedback;
import com.huntersandgates.test.client.NativeClashFeedbackProbe;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No cancellation, replacement, packet creation, Timeline call or render mutation. */
@Mixin(value = ClientCombatFeedback.class, remap = false)
public abstract class CombatFeedbackObservationMixin {
    @Inject(method = "receive", at = @At("HEAD"))
    private static void packetBefore(CombatFeedbackNetwork.Impact payload, CallbackInfo ci) { NativeClashFeedbackProbe.packetBefore(payload); }
    @Inject(method = "receive", at = @At("RETURN"))
    private static void packetAfter(CombatFeedbackNetwork.Impact payload, CallbackInfo ci) { NativeClashFeedbackProbe.packetAfter(payload); }
    @Inject(method = "camera", at = @At("HEAD"))
    private static void cameraBefore(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) { NativeClashFeedbackProbe.cameraBefore(event); }
    @Inject(method = "camera", at = @At("RETURN"))
    private static void cameraAfter(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) { NativeClashFeedbackProbe.cameraAfter(event); }
    @Inject(method = "frame", at = @At("HEAD"))
    private static void frameBefore(RenderGuiEvent.Post event, CallbackInfo ci) { NativeClashFeedbackProbe.frameBefore(event); }
    @Inject(method = "frame", at = @At("RETURN"))
    private static void frameAfter(RenderGuiEvent.Post event, CallbackInfo ci) { NativeClashFeedbackProbe.frameAfter(event); }
}
