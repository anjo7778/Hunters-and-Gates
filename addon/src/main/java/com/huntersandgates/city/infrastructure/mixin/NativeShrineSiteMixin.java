package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.NativeShrineSites;
import fr.saruki.slrdungeons.world.shrine.ShrineKind;
import fr.saruki.slrdungeons.world.shrine.Shrines;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.world.shrine.Shrines", remap = false)
abstract class NativeShrineSiteMixin {
    @Inject(method = "fits(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lfr/saruki/slrdungeons/world/shrine/ShrineKind;)Z",
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void huntersgates$rejectReservedCandidate(ServerLevel level, BlockPos at, ShrineKind kind,
            CallbackInfoReturnable<Boolean> result) {
        if (!NativeShrineSites.available(level, at, kind.reach(), kind.height())) result.setReturnValue(false);
    }

    // The native public forced-position path bypasses fits; deny it before even
    // selecting a dungeon or consuming the native nextId, never after building.
    @Inject(method = "raise", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void huntersgates$rejectForcedReservedSite(ServerLevel level, Shrines.ShrineData data,
            ServerPlayer player, ShrineKind kind, BlockPos at, CallbackInfoReturnable<Shrines.Shrine> result) {
        if (at != null && !NativeShrineSites.available(level, at, kind.reach(), kind.height())) result.setReturnValue(null);
    }
}
