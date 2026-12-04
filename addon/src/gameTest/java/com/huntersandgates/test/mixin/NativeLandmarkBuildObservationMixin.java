package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeLandmarkBuildObservation;
import fr.saruki.slrdungeons.content.Landmarks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.content.Landmarks", remap = false)
abstract class NativeLandmarkBuildObservationMixin {
    @Inject(method = "build", at = @At("HEAD"), remap = false, require = 1)
    private static void huntersgates$observeOriginalBuild(ServerLevel level, BlockPos at,
            Landmarks.Kind kind, CallbackInfo callback) {
        NativeLandmarkBuildObservation.building(level, at, kind);
    }
}
