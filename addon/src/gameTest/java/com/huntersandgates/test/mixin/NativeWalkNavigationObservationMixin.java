package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeWalkNavigationObservation;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe exact original calls on the original native navigation object.
 * No redirect, cancellation, local replacement or extra path query. */
@Mixin(PathNavigation.class)
abstract class NativeWalkNavigationObservationMixin {
    @Shadow @Final protected Mob mob;

    @Inject(method = "createPath(Ljava/util/Set;IZIF)Lnet/minecraft/world/level/pathfinder/Path;", at = @At("HEAD"), require = 1)
    private void huntersgates$beforeOriginalQuery(Set<BlockPos> targets, int padding, boolean above, int accuracy,
            float range, CallbackInfoReturnable<Path> callback) {
        NativeWalkNavigationObservation.query(mob, (PathNavigation)(Object)this, "head", targets, padding, above, accuracy, range, null);
    }
    @Inject(method = "createPath(Ljava/util/Set;IZIF)Lnet/minecraft/world/level/pathfinder/Path;", at = @At("RETURN"), require = 1)
    private void huntersgates$afterOriginalQuery(Set<BlockPos> targets, int padding, boolean above, int accuracy,
            float range, CallbackInfoReturnable<Path> callback) {
        NativeWalkNavigationObservation.query(mob, (PathNavigation)(Object)this, "return", targets, padding, above, accuracy, range, callback.getReturnValue());
    }
    @Inject(method = "moveTo(DDDD)Z", at = @At("HEAD"), require = 1)
    private void huntersgates$beforeOriginalPoint(double x, double y, double z, double speed, CallbackInfoReturnable<Boolean> callback) {
        NativeWalkNavigationObservation.point(mob, (PathNavigation)(Object)this, "moveTo(double,double,double,double)", "head", x, y, z, null, speed, null);
    }
    @Inject(method = "moveTo(DDDD)Z", at = @At("RETURN"), require = 1)
    private void huntersgates$afterOriginalPoint(double x, double y, double z, double speed, CallbackInfoReturnable<Boolean> callback) {
        NativeWalkNavigationObservation.point(mob, (PathNavigation)(Object)this, "moveTo(double,double,double,double)", "return", x, y, z, null, speed, callback.getReturnValue());
    }
    @Inject(method = "moveTo(DDDID)Z", at = @At("HEAD"), require = 1)
    private void huntersgates$beforeOriginalAccuratePoint(double x, double y, double z, int accuracy, double speed, CallbackInfoReturnable<Boolean> callback) {
        NativeWalkNavigationObservation.point(mob, (PathNavigation)(Object)this, "moveTo(double,double,double,int,double)", "head", x, y, z, accuracy, speed, null);
    }
    @Inject(method = "moveTo(DDDID)Z", at = @At("RETURN"), require = 1)
    private void huntersgates$afterOriginalAccuratePoint(double x, double y, double z, int accuracy, double speed, CallbackInfoReturnable<Boolean> callback) {
        NativeWalkNavigationObservation.point(mob, (PathNavigation)(Object)this, "moveTo(double,double,double,int,double)", "return", x, y, z, accuracy, speed, callback.getReturnValue());
    }
    @Inject(method = "moveTo(Lnet/minecraft/world/level/pathfinder/Path;D)Z", at = @At("HEAD"), require = 1)
    private void huntersgates$beforeOriginalSelection(Path path, double speed, CallbackInfoReturnable<Boolean> callback) {
        NativeWalkNavigationObservation.selected(mob, (PathNavigation)(Object)this, "head", path, speed, null);
    }
    @Inject(method = "moveTo(Lnet/minecraft/world/level/pathfinder/Path;D)Z", at = @At("RETURN"), require = 1)
    private void huntersgates$afterOriginalSelection(Path path, double speed, CallbackInfoReturnable<Boolean> callback) {
        NativeWalkNavigationObservation.selected(mob, (PathNavigation)(Object)this, "return", path, speed, callback.getReturnValue());
    }
    @Inject(method = "stop()V", at = @At("HEAD"), require = 1)
    private void huntersgates$beforeOriginalStop(CallbackInfo callback) {
        NativeWalkNavigationObservation.stopped(mob, (PathNavigation)(Object)this, "head");
    }
    @Inject(method = "stop()V", at = @At("RETURN"), require = 1)
    private void huntersgates$afterOriginalStop(CallbackInfo callback) {
        NativeWalkNavigationObservation.stopped(mob, (PathNavigation)(Object)this, "return");
    }
}
