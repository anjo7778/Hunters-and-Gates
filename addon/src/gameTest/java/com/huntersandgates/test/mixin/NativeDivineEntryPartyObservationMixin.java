package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeDivineEntryObservation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.huntersandgates.society.NativeDivineParty", remap = false)
public abstract class NativeDivineEntryPartyObservationMixin {
    @Inject(method = "capture", at = @At("RETURN"))
    private static void hg$captureReturn(ServerPlayer player, HunterEntity body, CallbackInfoReturnable<Object> callback) {
        NativeDivineEntryObservation.captured(player, body, callback.getReturnValue());
    }
}
