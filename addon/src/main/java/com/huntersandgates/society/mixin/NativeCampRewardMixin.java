package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.NativeCampProtection;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.world.event.EscapeeCamps", remap = false)
public abstract class NativeCampRewardMixin {
    @WrapOperation(method = "cleared", at = @At(value = "INVOKE", target =
            "Lfr/saruki/slrdungeons/world/event/EventSupport;placeChest(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/resources/ResourceLocation;Ljava/util/List;)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos hg$campRewardCells(ServerLevel level, BlockPos near, ResourceLocation table,
                                               List<ItemStack> extras, Operation<BlockPos> original) {
        return NativeCampProtection.duringCampReward(level, () -> original.call(level, near, table, extras));
    }
}
