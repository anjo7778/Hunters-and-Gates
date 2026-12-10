package com.huntersandgates.mixin;

import com.huntersandgates.integration.ManagedWorkforceClearance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native classification except a genuinely colliding carpet node
 * for an already configured original managed workforce brain. */
@Mixin(WalkNodeEvaluator.class)
public abstract class ManagedWorkforceFloorClearanceMixin {
    @Inject(method="getPathTypeOfMob(Lnet/minecraft/world/level/pathfinder/PathfindingContext;IIILnet/minecraft/world/entity/Mob;)Lnet/minecraft/world/level/pathfinder/PathType;",
            at=@At("RETURN"),cancellable=true)
    private void huntersgates$carpetBodyClearance(PathfindingContext context,int x,int y,int z,Mob actor,
                                                CallbackInfoReturnable<PathType> callback){
        var original=callback.getReturnValue();
        if((original==PathType.OPEN||original==PathType.WALKABLE)
                &&ManagedWorkforceClearance.blockedCarpet(context.level(),actor,new BlockPos(x,y,z)))
            callback.setReturnValue(PathType.BLOCKED);
    }
}
