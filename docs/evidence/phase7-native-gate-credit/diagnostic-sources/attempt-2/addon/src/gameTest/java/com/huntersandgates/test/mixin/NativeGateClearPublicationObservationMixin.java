package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeGateClearObservation;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.solocraft.procedures.DungeonDimensionPlayerLeavesDimensionProcedure", remap = false)
abstract class NativeGateClearPublicationObservationMixin {
    @Inject(method = "markGateCleared(Lnet/minecraft/world/level/LevelAccessor;Ljava/lang/String;)V",
            at = @At("TAIL"), require = 1, allow = 1, remap = false)
    private static void huntersgates$observeNativePublication(LevelAccessor world, String gate, CallbackInfo callback) {
        NativeGateClearObservation.published(world, gate);
    }
}
