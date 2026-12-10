package com.huntersandgates.integration;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;

/** Exact native carpet/body collision only. The original pathfinder's
 * integer node can ignore a carpet's1/16rise at a two-block ceiling.
 * At most three same-column snapshot reads; no search, chunks or movement. */
public final class ManagedWorkforceClearance {
    private ManagedWorkforceClearance(){}
    public static boolean blockedCarpet(BlockGetter snapshot,Mob actor,BlockPos at){
        if(!ManagedWorkforceBrain.managed(actor)||actor.getBbWidth()>1||actor.getBbHeight()>2)return false;
        var state=snapshot.getBlockState(at);
        if(!(state.getBlock() instanceof CarpetBlock))return false;
        var context=CollisionContext.of(actor);var support=state.getCollisionShape(snapshot,at,context);
        if(support.isEmpty())return false;
        double rise=support.max(net.minecraft.core.Direction.Axis.Y);
        if(!(rise>0&&rise<1))return false;
        double half=actor.getBbWidth()/2.0,feet=at.getY()+rise;
        var box=new AABB(at.getX()+.5-half,feet,at.getZ()+.5-half,
                at.getX()+.5+half,feet+actor.getBbHeight(),at.getZ()+.5+half);
        var body=Shapes.create(box);
        for(int y=at.getY()+1;y<=net.minecraft.util.Mth.floor(box.maxY-1e-7);y++){
            var cell=new BlockPos(at.getX(),y,at.getZ());
            var collision=snapshot.getBlockState(cell).getCollisionShape(snapshot,cell,context);
            if(!collision.isEmpty()&&Shapes.joinIsNotEmpty(body,collision.move(cell.getX(),cell.getY(),cell.getZ()),BooleanOp.AND))return true;
        }
        return false;
    }
}
