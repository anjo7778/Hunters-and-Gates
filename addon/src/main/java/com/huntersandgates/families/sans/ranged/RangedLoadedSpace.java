package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/** Small loaded-volume collision preflight, preserving vanilla's actual
 * no-spectators/canCollideWith rule without collecting an unlimited crowd.
 * Clear space is not an effect lease, teleport or authority. Staged only. */
final class RangedLoadedSpace {
    enum Result { CLEAR,INVALID,UNAVAILABLE,BLOCKED,CROWDED,WORK_BUDGET }
    private RangedLoadedSpace(){}
    static Result inspect(LivingEntity owner,AABB bounds){
        var terrain=terrain(owner,bounds);if(terrain!=Result.CLEAR)return terrain;
        var entities=RangedNativeEntities.query(owner,bounds.inflate(1e-7),128);
        if(entities.denial()!=RangedNativeEntities.Denial.NONE)return Result.WORK_BUDGET;
        if(!entities.complete())return Result.CROWDED;
        for(var other:entities.entities())if(EntitySelector.NO_SPECTATORS.test(other)&&owner.canCollideWith(other))return Result.BLOCKED;
        return Result.CLEAR;
    }
    /** Fresh loaded terrain only, for an already paid logical muzzle. It
     * cannot admit a new spawn or replace the initial entity-space check. */
    static Result terrain(LivingEntity owner,AABB bounds){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||bounds==null||!Double.isFinite(bounds.minX)||!Double.isFinite(bounds.minY)||!Double.isFinite(bounds.minZ)
                ||!Double.isFinite(bounds.maxX)||!Double.isFinite(bounds.maxY)||!Double.isFinite(bounds.maxZ)
                ||bounds.getXsize()<=0||bounds.getYsize()<=0||bounds.getZsize()<=0
                ||bounds.getXsize()>8||bounds.getYsize()>8||bounds.getZsize()>8)return Result.INVALID;
        if(!RangedWorldWorkBudget.tryUse(owner,bounds,32))return Result.WORK_BUDGET;
        if(bounds.minY<level.getMinBuildHeight()||bounds.maxY>level.getMaxBuildHeight()
                ||!level.getWorldBorder().isWithinBounds(bounds))return Result.UNAVAILABLE;
        int minX=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minX));
        int maxX=SectionPos.blockToSectionCoord((int)Math.floor(Math.nextDown(bounds.maxX)));
        int minZ=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minZ));
        int maxZ=SectionPos.blockToSectionCoord((int)Math.floor(Math.nextDown(bounds.maxZ)));
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(level.getChunkSource().getChunkNow(x,z)==null)return Result.UNAVAILABLE;
        var terrain=PowerCombat.loadedTerrainView(level);
        if(terrain.getBlockCollisions(owner,bounds).iterator().hasNext())return Result.BLOCKED;
        return Result.CLEAR;
    }
}
