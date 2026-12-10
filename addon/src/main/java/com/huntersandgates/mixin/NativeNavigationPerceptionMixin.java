package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only combat-target entity requests are bounded; remembered BlockPos paths and owner-follow remain native. */
@Mixin(PathNavigation.class)
public abstract class NativeNavigationPerceptionMixin {
    @Shadow @Final protected Mob mob;

    @Inject(method = "createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedEntityPath(Entity target, int reach, CallbackInfoReturnable<Path> callback) {
        if (NativePerceptionGate.blocksCombatNavigation(mob, target)) callback.setReturnValue(null);
    }

    @Inject(method = "moveTo(Lnet/minecraft/world/entity/Entity;D)Z", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedEntityPursuit(Entity target, double speed, CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksCombatNavigation(mob, target)) callback.setReturnValue(false);
    }
}
