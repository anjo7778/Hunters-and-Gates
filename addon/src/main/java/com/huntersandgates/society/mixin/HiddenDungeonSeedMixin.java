package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.HiddenDungeonService;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.dungeon.GateSeeding", remap = false)
public abstract class HiddenDungeonSeedMixin {
    // 0.34.1-beta retries up to two unloaded columns in findGround.
    // Level.getHeight returns minBuildHeight for those columns. There
    // cannot be a solid floor one block below that sentinel. Reading
    // fluid at the sentinel synchronously generates a chunk on the tick
    // thread just to fail the floor check (49175109478). Never intercept
    // a candidate with a possible floor, or decide any successful placement.
    @Inject(method = "standable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void hg$skipMissingFloor(ServerLevel level, BlockPos feet, CallbackInfoReturnable<Boolean> result) {
        if (feet.getY() <= level.getMinBuildHeight()) result.setReturnValue(false);
    }

    @Redirect(method = "seedNear", at = @At(value = "INVOKE", target = "Lfr/saruki/slrdungeons/compat/solocraft/GateOpener;openAt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;FLnet/minecraft/resources/ResourceLocation;Lfr/saruki/slrdungeons/api/DungeonRank;)Z"))
    private static boolean hg$ordinaryVariation(ServerLevel level, BlockPos spot, float yaw, ResourceLocation dungeon, DungeonRank rank) {
        return GateOpener.openAt(level, spot, yaw, HiddenDungeonService.select(level, spot, dungeon, rank.name()), rank);
    }
}
