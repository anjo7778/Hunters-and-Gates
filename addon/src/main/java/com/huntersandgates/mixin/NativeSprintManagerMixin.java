package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.NativeSprintControl;
import net.minecraft.server.ServerTickRateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes native control changes; never changes normal tick rate or sprint behavior. */
@Mixin(ServerTickRateManager.class)
public abstract class NativeSprintManagerMixin implements NativeSprintControl {
    @Shadow private long remainingSprintTicks;
    @Shadow private long scheduledCurrentSprintTicks;
    @Unique private long huntersgates$sprintGeneration;
    @Override public long hg$sprintGeneration() { return huntersgates$sprintGeneration; }
    @Override public long hg$scheduledSprintTicks() { return scheduledCurrentSprintTicks; }
    @Override public long hg$remainingSprintTicks() { return remainingSprintTicks; }
    @Unique private void huntersgates$controlChanged() {
        huntersgates$sprintGeneration = huntersgates$sprintGeneration < 0 || huntersgates$sprintGeneration == Long.MAX_VALUE
                ? Long.MIN_VALUE : huntersgates$sprintGeneration + 1;
    }
    @Inject(method = "requestGameToSprint", at = @At("HEAD"))
    private void huntersgates$request(int ticks, CallbackInfoReturnable<Boolean> callback) { huntersgates$controlChanged(); }
    @Inject(method = "stopSprinting", at = @At("HEAD"))
    private void huntersgates$stop(CallbackInfoReturnable<Boolean> callback) { huntersgates$controlChanged(); }
    @Inject(method = "setFrozen", at = @At("HEAD"))
    private void huntersgates$freeze(boolean frozen, CallbackInfo callback) { huntersgates$controlChanged(); }
    @Inject(method = "setTickRate", at = @At("HEAD"))
    private void huntersgates$rate(float rate, CallbackInfo callback) { huntersgates$controlChanged(); }
}
