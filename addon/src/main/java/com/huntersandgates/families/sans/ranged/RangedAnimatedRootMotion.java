package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import yesman.epicfight.api.animation.TransformSheet;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.property.MoveCoordFunctions;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.world.capabilities.entitypatch.mob.ZombiePatch;

/** Read the authored root curve without invoking a native coordinate setter,
 * movement getter, animator tick or AI. The original TRACE_TARGET_DISTANCE
 * contracts its copied curve by at most1; MODEL_COORD removes model scale.
 * A flat loaded native support region with speed factors<=1 bounds the next
 * bounded active contact window by uncontracted cumulative arc lengths. */
final class RangedAnimatedRootMotion {
    record Result(boolean workDenied,Optional<RangedAnimatedRootMotion> motion){}
    private final TransformSheet sheet;private final List<Vec3> coordinates;private final List<Double> reach;
    private final Map<BlockPos,BlockState> cells;private final AABB region;
    private RangedAnimatedRootMotion(TransformSheet sheet,List<Vec3> coordinates,Map<BlockPos,BlockState> cells,AABB region){
        this.sheet=sheet;this.coordinates=List.copyOf(coordinates);reach=RangedRootMotion.reach(coordinates);this.cells=Map.copyOf(cells);this.region=region;
    }
    double reach(int after){return reach.get(after-1);}
    List<Double> observedReach(){return reach;}
    private static boolean audited(AttackAnimation animation){
        return animation.getProperty(ActionAnimationProperty.COORD).isEmpty()
                &&animation.getProperty(ActionAnimationProperty.COORD_SET_BEGIN).orElse(null)==MoveCoordFunctions.TRACE_TARGET_DISTANCE
                &&animation.getProperty(ActionAnimationProperty.COORD_SET_TICK).orElse(null)==MoveCoordFunctions.TRACE_TARGET_DISTANCE
                &&animation.getProperty(ActionAnimationProperty.COORD_GET).orElse(null)==MoveCoordFunctions.MODEL_COORD
                &&!animation.getProperty(ActionAnimationProperty.MOVE_VERTICAL).orElse(false)
                &&!animation.getProperty(ActionAnimationProperty.AFFECT_SPEED).orElse(false);
    }
    private static List<Vec3> coordinates(ZombiePatch<?> patch,TransformSheet sheet,float elapsed,float speed,int ticks){
        var local=new OpenMatrix4f(patch.getArmature().rootJoint.getLocalTransform()).removeTranslation();
        var result=new ArrayList<Vec3>();
        for(int after=0;after<=ticks;after++){
            var coordinate=sheet.getInterpolatedTranslation(elapsed+after*.05f*speed).copy();
            var transformed=OpenMatrix4f.transform3v(local,coordinate,null).toDoubleVector();
            if(!Double.isFinite(transformed.lengthSqr()))return List.of();result.add(transformed);
        }
        return List.copyOf(result);
    }
    boolean current(ServerPlayer owner,Mob body,ZombiePatch<?> patch,AttackAnimation animation,float elapsed,float speed){
        if(!body.onGround()||!audited(animation)||animation.getCoord()!=sheet
                ||!coordinates.equals(coordinates(patch,sheet,elapsed,speed,reach.size())))return false;
        return true;
    }
    /** World queries are charged and repeated at the final native geometry
     * boundaries, before debit and after commit observers. Ordinary opaque
     * identity/funding checks must remain metadata reads rather than spend
     * the same terrain budget again after the bank was already debited. */
    boolean terrainCurrent(ServerPlayer owner){
        if(!RangedWorldWorkBudget.tryUse(owner,region,cells.size()))return false;
        var level=owner.serverLevel();
        for(var entry:cells.entrySet())if(!level.hasChunkAt(entry.getKey())||level.getBlockState(entry.getKey())!=entry.getValue())return false;
        return true;
    }
    static Result capture(ServerPlayer owner,Mob body,ZombiePatch<?> patch,AttackAnimation animation,float elapsed,float speed,int ticks){
        var none=new Result(false,Optional.empty());
        if(ticks<1||ticks>8||!body.onGround()||Math.abs(body.getBoundingBox().minY-Math.rint(body.getBoundingBox().minY))>.001||!audited(animation))return none;
        var sheet=animation.getCoord();
        if(sheet==null||sheet.getClass()!=TransformSheet.class||sheet.getKeyframes().length<2||sheet.getKeyframes().length>64)return none;
        float previous=-1;
        for(var key:sheet.getKeyframes()){
            if(key==null||!Float.isFinite(key.time())||key.time()<=previous||key.time()<0)return none;previous=key.time();
        }
        var coordinates=coordinates(patch,sheet,elapsed,speed,ticks);List<Double> reach;
        try{reach=RangedRootMotion.reach(coordinates);}catch(IllegalArgumentException unsupported){return none;}
        double travel=reach.getLast()+body.getDeltaMovement().horizontalDistance()*ticks;
        if(!Double.isFinite(travel)||travel>4)return none;
        var region=body.getBoundingBox().inflate(travel,0,travel);var level=owner.serverLevel();
        int minX=(int)Math.floor(region.minX),maxX=(int)Math.floor(region.maxX),minZ=(int)Math.floor(region.minZ),maxZ=(int)Math.floor(region.maxZ);
        int floor=(int)Math.round(body.getBoundingBox().minY)-1,top=(int)Math.floor(region.maxY);
        int count=(maxX-minX+1)*(maxZ-minZ+1)*(top-floor+1);
        if(count<1||count>256)return none;
        if(!RangedWorldWorkBudget.tryUse(owner,region,64+3*count))return new Result(true,Optional.empty());
        var cells=new LinkedHashMap<BlockPos,BlockState>();
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)for(int y=floor;y<=top;y++){
            var at=new BlockPos(x,y,z);if(!level.hasChunkAt(at))return none;var state=level.getBlockState(at);cells.put(at,state);
            if(y==floor){
                float factor=state.getBlock().getSpeedFactor();
                if(!state.isCollisionShapeFullBlock(level,at)||!Float.isFinite(factor)||factor<0||factor>1)return none;
            }else if(!state.getCollisionShape(level,at).isEmpty())return none;
        }
        return new Result(false,Optional.of(new RangedAnimatedRootMotion(sheet,coordinates,cells,region)));
    }
}
