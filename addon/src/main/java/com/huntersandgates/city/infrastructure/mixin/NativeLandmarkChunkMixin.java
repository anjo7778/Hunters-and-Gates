package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.infrastructure.NativeLandmarkChunks;
import fr.saruki.slrdungeons.content.Landmarks;
import fr.saruki.slrdungeons.content.LandmarkHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Check the whole native held region without loading chunks in modern worlds.
 * NativeLandmarkReadinessMixin owns the pending job's no-timeout-fallback guard
 * and the ticket release around the original builder. No placement, saved
 * landmark state, actor, geometry, clock or separate queue is owned here.
 */
@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.content.LandmarkHandler", remap = false)
abstract class NativeLandmarkChunkMixin {
    @Shadow private static Landmarks.Kind raising;
    @Shadow private static BlockPos raisingAt;

    @Inject(method = "raiseTick", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void huntersgates$awaitNativeHeldRegion(ServerLevel level, LandmarkHandler.Data data,
            CallbackInfoReturnable<Boolean> result) {
        if (ModernWorldServer.enabled(level) && raising != null && raisingAt != null
                && !NativeLandmarkChunks.ready(level, raisingAt))
            result.setReturnValue(false);
    }

    // The first call creates the pending job after the HEAD check. Apply the same
    // non-loading readiness there, before the original native timeout is considered.
    @Inject(method = "chunksReady", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void huntersgates$checkWholeNativeHeldRegion(ServerLevel level, BlockPos at,
            CallbackInfoReturnable<Boolean> result) {
        if (ModernWorldServer.enabled(level)) result.setReturnValue(NativeLandmarkChunks.ready(level, at));
    }
}
