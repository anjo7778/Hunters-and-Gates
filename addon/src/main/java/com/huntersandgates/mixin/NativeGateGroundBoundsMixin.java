package com.huntersandgates.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve the native false result when no floor can exist below the
 * dimension. Pinned GateSeeding's cold heightmap fallback returns minY;
 * its first fluid read otherwise loads FULL terrain before it rejects the
 * out-of-world floor. No native candidate, random draw or valid terrain rule
 * is replaced. Optional target; no new chunk request or generation ticket. */
@Pseudo
@Mixin(targets="fr.saruki.slrdungeons.dungeon.GateSeeding",remap=false)
public abstract class NativeGateGroundBoundsMixin {
    @Inject(method="standable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z",
            at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$rejectImpossibleFloorBeforeTerrainRead(ServerLevel level,BlockPos here,
            CallbackInfoReturnable<Boolean> result){
        if(level!=null&&here!=null&&here.getY()<=level.getMinBuildHeight())result.setReturnValue(false);
    }
}
