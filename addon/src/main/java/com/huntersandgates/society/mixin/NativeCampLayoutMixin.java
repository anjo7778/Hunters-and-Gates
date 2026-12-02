package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.NativeCampProtection;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.saruki.slrdungeons.world.event.CampLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.world.event.CampLayout", remap = false)
public abstract class NativeCampLayoutMixin {
    @WrapOperation(method = "build", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean hg$protectPlacement(ServerLevel level, BlockPos position, BlockState state,
                                                int flags, Operation<Boolean> original) {
        return NativeCampProtection.mayPlace(level, position) && original.call(level, position, state, flags);
    }

    @WrapOperation(method = "undo", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;isLoaded(Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean hg$protectBeforeClearing(ServerLevel level, BlockPos position, Operation<Boolean> original,
                                                   @Local CampLayout.Placed block) {
        return original.call(level, position) && NativeCampProtection.mayRestore(level, position, block.placed());
    }
}
