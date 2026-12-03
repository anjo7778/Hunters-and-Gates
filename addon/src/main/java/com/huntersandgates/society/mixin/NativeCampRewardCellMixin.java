package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.NativeCampProtection;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.world.event.EventSupport", remap = false)
public abstract class NativeCampRewardCellMixin {
    @WrapOperation(method = "chestSpot", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;isLoaded(Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean hg$campRewardCandidate(ServerLevel level, BlockPos position, Operation<Boolean> original) {
        return original.call(level, position) && NativeCampProtection.maySelectRewardCell(level, position);
    }
}
