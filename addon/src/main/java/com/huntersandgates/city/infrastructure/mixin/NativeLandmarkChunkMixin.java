package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.infrastructure.NativeLandmarkChunks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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

/** Keep the pinned native pending job and ticket through actual native construction.
 * No placement, saved landmark state, actor, geometry, clock or separate queue is owned here.
 */
@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.content.LandmarkHandler", remap = false)
abstract class NativeLandmarkChunkMixin {
    @Shadow private static Landmarks.Kind raising;
    @Shadow private static BlockPos raisingAt;
    @Shadow private static void release(ServerLevel level, BlockPos at) { throw new AssertionError(); }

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

    @WrapOperation(method = "raiseTick", at = @At(value = "INVOKE",
            target = "Lfr/saruki/slrdungeons/content/LandmarkHandler;release(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
            remap = false), require = 1, allow = 1, remap = false)
    private static void huntersgates$retainNativeTicket(ServerLevel level, BlockPos at,
            Operation<Void> original) {
        if (!ModernWorldServer.enabled(level)) original.call(level, at);
    }

    @WrapOperation(method = "raiseTick", at = @At(value = "INVOKE",
            target = "Lfr/saruki/slrdungeons/content/LandmarkHandler;finish(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/content/LandmarkHandler$Data;Lfr/saruki/slrdungeons/content/Landmarks$Kind;Lnet/minecraft/core/BlockPos;)Z",
            remap = false), require = 1, allow = 1, remap = false)
    private static boolean huntersgates$finishWhileNativeTicketIsHeld(ServerLevel level,
            LandmarkHandler.Data data, Landmarks.Kind kind, BlockPos at, Operation<Boolean> original) {
        boolean modern = ModernWorldServer.enabled(level);
        try {
            return original.call(level, data, kind, at);
        } finally {
            if (modern) release(level, at);
        }
    }
}
