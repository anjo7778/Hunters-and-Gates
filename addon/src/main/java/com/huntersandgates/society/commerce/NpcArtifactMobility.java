package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.CatalogArtifactEffects;
import com.huntersandgates.platform.PowerTargets;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** Paid emergency blink away from the currently validated monster, not a new navigation or gate system. */
final class NpcArtifactMobility {
    static Optional<Vec3> prepare(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe){
        if(e.mode()!=CatalogArtifactEffects.Mode.BLINK||!NpcArtifactUse.eligible(actor)
                ||!NpcArtifactCombat.validTarget(actor,foe)||actor.isPassenger()
                ||!actor.onGround()||actor.isUnderWater()||actor.fallDistance>0
                ||actor.getHealth()>actor.getMaxHealth()*.35F||foe.distanceToSqr(actor)>16)return Optional.empty();
        Vec3 away=actor.position().subtract(foe.position()).multiply(1,0,1);
        return CatalogArtifactEffects.sweptDestination(actor,away,e.amount())
            .filter(p->p.distanceToSqr(foe.position())>actor.distanceToSqr(foe)+4);
    }
    static boolean stillValid(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe,Vec3 prepared){
        return prepared!=null&&prepare(actor,e,foe).filter(p->p.distanceToSqr(prepared)<1e-8).isPresent();
    }
    static boolean apply(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe,Vec3 prepared){
        if(!stillValid(actor,e,foe,prepared))return false;
        Vec3 before=actor.position();
        if(!PowerTargets.safeTeleport(actor,prepared))return false;
        // A foreign teleport veto must not count as successful displacement.
        if(actor.position().distanceToSqr(before)<1e-8)return false;
        actor.getNavigation().stop();
        return true;
    }
    static boolean jumpEffect(CatalogArtifactEffects.Effect e){
        return e!=null&&e.mode()==CatalogArtifactEffects.Mode.SELF_STATUS&&MobEffects.JUMP.equals(e.status());
    }
    /** Never create a path, load a destination or launch an actor here.
     * Vanilla remains the sole jump velocity/physics owner. */
    static boolean jumpReady(HunterEntity actor){
        if(actor==null||actor.isNoAi()||!actor.isAlive()||actor.isRemoved()
                ||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!actor.onGround()||actor.isPassenger()||actor.isInWater()||actor.isInLava()
                ||actor.fallDistance>0||actor.hasEffect(MobEffects.JUMP))return false;
        var path=actor.getNavigation().getPath();
        if(path==null||path.isDone())return false;
        int index=path.getNextNodeIndex();
        var feet=actor.blockPosition();
        // The navigator may still be consuming the actor's current node.
        var node=path.getNextNode();
        if(node.x==feet.getX()&&node.y==feet.getY()&&node.z==feet.getZ()&&index+1<path.getNodeCount())
            node=path.getNode(index+1);
        var step=new BlockPos(node.x,node.y,node.z);
        if(step.getY()!=feet.getY()+1||Math.abs(step.getX()-feet.getX())+Math.abs(step.getZ()-feet.getZ())!=1
                ||!level.hasChunkAt(step)||!level.getWorldBorder().isWithinBounds(step))return false;
        if(!level.getBlockState(step.below()).isFaceSturdy(level,step.below(),Direction.UP))return false;
        AABB box=actor.getBoundingBox();
        if(box.getXsize()>2||box.getZsize()>2||box.getYsize()>3)return false;
        // Both reviewed variants need conservative overhead clearance.
        var takeoff=box.expandTowards(0,2.6,0);
        var landing=box.move(step.getX()+.5-actor.getX(),step.getY()-actor.getY(),step.getZ()+.5-actor.getZ())
            .expandTowards(0,1.6,0);
        return loaded(level,takeoff)&&loaded(level,landing)&&level.noCollision(actor,takeoff)&&level.noCollision(actor,landing);
    }
    private static boolean loaded(ServerLevel level,AABB box){
        if(box.minY<level.getMinBuildHeight()||box.maxY>=level.getMaxBuildHeight())return false;
        for(int x=Mth.floor(box.minX)>>4;x<=Mth.floor(box.maxX)>>4;x++)
            for(int z=Mth.floor(box.minZ)>>4;z<=Mth.floor(box.maxZ)>>4;z++)
                if(!level.hasChunkAt(new BlockPos(x<<4,Mth.floor(box.minY),z<<4)))return false;
        return true;
    }
    private NpcArtifactMobility(){}
}
