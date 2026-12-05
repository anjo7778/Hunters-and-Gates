package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.NativeRestBridge;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Admission runs only after original bed rules, events, pose, stats and respawn handling succeed. */
@Mixin(ServerPlayer.class)
public abstract class NativeBedEntryMixin {
    @Inject(method = "startSleepInBed", at = @At("RETURN"))
    private void huntersgates$entered(BlockPos bed, CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> callback) {
        if (callback.getReturnValue().right().isPresent()) NativeRestBridge.enteredOriginalBed((ServerPlayer) (Object) this);
    }
}
