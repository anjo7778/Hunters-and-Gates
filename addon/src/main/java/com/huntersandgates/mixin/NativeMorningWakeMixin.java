package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.ManualWaitServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Observes this precise original morning-wake branch; generic stopSleep calls are never successful evidence. */
@Mixin(Player.class)
public abstract class NativeMorningWakeMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/event/EventHooks;canEntityContinueSleeping(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/player/Player$BedSleepingProblem;)Z"))
    private boolean huntersgates$morning(LivingEntity sleeper, Player.BedSleepingProblem problem) {
        boolean mayContinue = EventHooks.canEntityContinueSleeping(sleeper, problem);
        if (!mayContinue && problem == Player.BedSleepingProblem.NOT_POSSIBLE_NOW && sleeper instanceof ServerPlayer owner)
            ManualWaitServer.observedNativeMorningWake(owner);
        return mayContinue;
    }
}
