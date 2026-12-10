package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents the native null-path fallback from copying the hidden target into pathToPosition. */
@Mixin(WallClimberNavigation.class)
public abstract class NativeClimberPerceptionMixin extends GroundPathNavigation {
    protected NativeClimberPerceptionMixin(Mob mob, Level level) { super(mob, level); }

    @Inject(method = "createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedClimberPath(Entity target, int reach, CallbackInfoReturnable<Path> callback) {
        if (NativePerceptionGate.blocksCombatNavigation(mob, target)) callback.setReturnValue(null);
    }

    @Inject(method = "moveTo(Lnet/minecraft/world/entity/Entity;D)Z", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedClimberPursuit(Entity target, double speed, CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksCombatNavigation(mob, target)) callback.setReturnValue(false);
    }
}
