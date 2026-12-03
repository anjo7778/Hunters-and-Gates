package com.huntersandgates.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.saruki.slrdungeons.content.LandmarkHandler;
import fr.saruki.slrdungeons.content.Landmarks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the pinned Expansion's original asynchronous landmark claim until it
 * can run its original builder without synchronously acquiring missing chunks. */
@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.content.LandmarkHandler", remap = false)
public abstract class NativeLandmarkReadinessMixin {
    @Shadow private static void release(ServerLevel level, BlockPos base) {
        throw new AssertionError("Native landmark ticket release shadow");
    }

    /** This second clock read is reached only when the original chunksReady
     * result is false. Yield that native tick before its 600-tick fallback can
     * clear the claim and enter the synchronous builder. No clock is changed. */
    @Inject(method = "raiseTick(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/content/LandmarkHandler$Data;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getGameTime()J", ordinal = 1),
            cancellable = true, require = 1, allow = 1)
    private static void huntersgates$awaitNativeChunks(ServerLevel level, LandmarkHandler.Data data,
            CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(false);
    }

    /** Only the automatic raiseTick call is deferred. Native reset/abort keeps
     * its original release, and the same ticket is released in the finally below. */
    @Redirect(method = "raiseTick(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/content/LandmarkHandler$Data;)Z",
            at = @At(value = "INVOKE", target = "Lfr/saruki/slrdungeons/content/LandmarkHandler;release(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V"),
            require = 1, allow = 1)
    private static void huntersgates$retainTicketDuringBuild(ServerLevel level, BlockPos base) {
        // The original finish invocation owns this release until its finally.
    }

    @WrapOperation(method = "raiseTick(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/content/LandmarkHandler$Data;)Z",
            at = @At(value = "INVOKE", target = "Lfr/saruki/slrdungeons/content/LandmarkHandler;finish(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/content/LandmarkHandler$Data;Lfr/saruki/slrdungeons/content/Landmarks$Kind;Lnet/minecraft/core/BlockPos;)Z"),
            require = 1, allow = 1)
    private static boolean huntersgates$finishBeforeReleasing(ServerLevel level, LandmarkHandler.Data data,
            Landmarks.Kind kind, BlockPos base, Operation<Boolean> original) {
        try {
            return original.call(level, data, kind, base);
        } finally {
            release(level, base);
        }
    }
}
