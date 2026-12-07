package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.appearance.SansEyeStateNetwork;
import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.client.appearance.ClientEyeCues;
import com.huntersandgates.families.sans.clienttest.SansEyeClientProbe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Passive receipt from the unchanged production decoded-packet handler. */
@Mixin(value=ClientEyeCues.class,remap=false)
public abstract class SansEyeWireObservationMixin {
    @Shadow private static ClientLevel level;

    // current() first reads sources, then settings. Observe the actual second Map.get,
    // invoke it exactly once, and retain its unmodified immutable snapshot or null.
    @WrapOperation(method="current(Lnet/minecraft/client/player/AbstractClientPlayer;)Lcom/huntersandgates/appearance/SansEyePulse$Cue;",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=1))
    private static Object huntersgates$observeOriginalSettingsLookup(Map<?,?> map,Object key,Operation<Object> original){
        Object snapshot=original.call(map,key);
        SansEyeClientProbe.actualSettingsLookup(key,snapshot);
        return snapshot;
    }
    @Inject(method="receive",at=@At("RETURN"))
    private static void huntersgates$observeEyeState(SansEyeStateNetwork.State state,CallbackInfo ci){
        SansEyeClientProbe.received(state);
    }
    @Inject(method="current(Lnet/minecraft/client/player/AbstractClientPlayer;)Lcom/huntersandgates/appearance/SansEyePulse$Cue;",at=@At("RETURN"))
    private static void huntersgates$observeActualCue(AbstractClientPlayer player,CallbackInfoReturnable<SansEyePulse.Cue> ci){
        SansEyeClientProbe.returnedCue(player,ci.getReturnValue());
        SansEyeClientProbe.actualCueReturn(player,ci.getReturnValue(),level);
    }
}
