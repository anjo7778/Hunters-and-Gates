package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native ground override converts an entity into a BlockPos without calling the base entity overload. */
@Mixin(GroundPathNavigation.class)
public abstract class NativeGroundNavigationPerceptionMixin extends PathNavigation {
    protected NativeGroundNavigationPerceptionMixin(Mob mob, Level level) { super(mob, level); }

    @Inject(method = "createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedGroundPath(Entity target, int reach, CallbackInfoReturnable<Path> callback) {
        if (NativePerceptionGate.blocksCombatNavigation(mob, target)) callback.setReturnValue(null);
    }
}
