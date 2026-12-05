package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.NativeSprintControl;
import com.huntersandgates.evolution.time.NativeSprintLease;
import com.huntersandgates.evolution.time.ManualWaitServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes native control changes; never changes normal tick rate or sprint behavior. */
@Mixin(ServerTickRateManager.class)
public abstract class NativeSprintManagerMixin implements NativeSprintControl {
    @Shadow private long remainingSprintTicks;
    @Shadow private long scheduledCurrentSprintTicks;
    @Shadow @Final private MinecraftServer server;
    @Unique private long huntersgates$sprintGeneration;
    @Unique private long huntersgates$quietGeneration = -1;
    @Unique private boolean huntersgates$quietStop;
    @Unique private boolean huntersgates$quietFinish;
    @Override public long hg$sprintGeneration() { return huntersgates$sprintGeneration; }
    @Override public long hg$scheduledSprintTicks() { return scheduledCurrentSprintTicks; }
    @Override public long hg$remainingSprintTicks() { return remainingSprintTicks; }
    @Override public boolean hg$quietOwnedBurst(NativeSprintLease owned) {
        if (owned == null || !ManualWaitServer.ownsBurstFeedback(server, owned)
                || owned.inspect(huntersgates$sprintGeneration, scheduledCurrentSprintTicks, remainingSprintTicks,
                    scheduledCurrentSprintTicks > 0) != NativeSprintLease.Observation.OWNED) return false;
        huntersgates$quietGeneration = huntersgates$sprintGeneration;
        return true;
    }
    @Unique private void huntersgates$controlChanged() {
        huntersgates$quietGeneration = -1;
        huntersgates$sprintGeneration = huntersgates$sprintGeneration < 0 || huntersgates$sprintGeneration == Long.MAX_VALUE
                ? Long.MIN_VALUE : huntersgates$sprintGeneration + 1;
    }
    @Inject(method = "requestGameToSprint", at = @At("HEAD"))
    private void huntersgates$request(int ticks, CallbackInfoReturnable<Boolean> callback) { huntersgates$controlChanged(); }
    @Inject(method = "stopSprinting", at = @At("HEAD"))
    private void huntersgates$stop(CallbackInfoReturnable<Boolean> callback) {
        huntersgates$quietStop = remainingSprintTicks > 0 && huntersgates$quietGeneration == huntersgates$sprintGeneration;
        huntersgates$controlChanged();
    }
    @Inject(method = "stopSprinting", at = @At("RETURN"))
    private void huntersgates$stopped(CallbackInfoReturnable<Boolean> callback) { huntersgates$quietStop = false; }
    @Inject(method = "setFrozen", at = @At("HEAD"))
    private void huntersgates$freeze(boolean frozen, CallbackInfo callback) { huntersgates$controlChanged(); }
    @Inject(method = "setTickRate", at = @At("HEAD"))
    private void huntersgates$rate(float rate, CallbackInfo callback) { huntersgates$controlChanged(); }
    @Inject(method = "finishTickSprint", at = @At("HEAD"))
    private void huntersgates$finish(CallbackInfo callback) {
        huntersgates$quietFinish = huntersgates$quietStop || huntersgates$quietGeneration == huntersgates$sprintGeneration;
    }
    @Redirect(method = "finishTickSprint", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;createCommandSourceStack()Lnet/minecraft/commands/CommandSourceStack;"))
    private CommandSourceStack huntersgates$burstFeedback(MinecraftServer original) {
        var source = original.createCommandSourceStack();
        return huntersgates$quietFinish ? source.withSuppressedOutput() : source;
    }
    @Inject(method = "finishTickSprint", at = @At("RETURN"))
    private void huntersgates$finished(CallbackInfo callback) { huntersgates$quietFinish = false; }
}
