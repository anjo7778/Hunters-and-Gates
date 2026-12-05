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

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.dungeon.GateSeeding", remap = false)
public abstract class HiddenDungeonSeedMixin {
    @Redirect(method = "seedNear", at = @At(value = "INVOKE", target = "Lfr/saruki/slrdungeons/compat/solocraft/GateOpener;openAt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;FLnet/minecraft/resources/ResourceLocation;Lfr/saruki/slrdungeons/api/DungeonRank;)Z"))
    private static boolean hg$ordinaryVariation(ServerLevel level, BlockPos spot, float yaw, ResourceLocation dungeon, DungeonRank rank) {
        var selected = HiddenDungeonService.select(level, spot, dungeon, rank.name());
        return GateOpener.openAt(level, spot, yaw,
                com.huntersandgates.dungeon.suppression.SuppressionGateRuntime.select(level, spot, selected, rank.name()), rank);
    }
}
