package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeLandmarkTestControl;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.saruki.slrdungeons.content.Landmarks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only the development GameTest mod contains these callbacks. */
@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.content.LandmarkHandler", remap = false)
public abstract class NativeLandmarkTestMixin {
    @WrapOperation(method = "finish",
            at = @At(value = "INVOKE", target = "Lfr/saruki/slrdungeons/content/Landmarks;build(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lfr/saruki/slrdungeons/content/Landmarks$Kind;)V"),
            require = 1, allow = 1)
    private static void huntersgates$observeOriginalBuilder(ServerLevel level, BlockPos base,
            Landmarks.Kind kind, Operation<Void> original) {
        NativeLandmarkTestControl.build(level, base, kind, () -> original.call(level, base, kind));
    }

    @WrapMethod(method = "onLevelTick", require = 1)
    private static void huntersgates$observeOriginalTick(LevelTickEvent.Post event, Operation<Void> original) {
        NativeLandmarkTestControl.levelTick(() -> original.call(event));
    }
}
