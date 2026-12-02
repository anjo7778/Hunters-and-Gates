package com.huntersandgates.monster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** All native terrain reads are preceded by getChunkNow; ecology never buys chunk tickets. */
public final class MonsterTerrain {
    private MonsterTerrain() {}
    public static boolean loadedArea(Level level, BlockPos center, int radius) {
        if (radius < 0 || radius > 64) return false;
        int minX = Math.floorDiv(center.getX() - radius,16), maxX = Math.floorDiv(center.getX() + radius,16);
        int minZ = Math.floorDiv(center.getZ() - radius,16), maxZ = Math.floorDiv(center.getZ() + radius,16);
        for (int x=minX;x<=maxX;x++) for (int z=minZ;z<=maxZ;z++)
            if (level.getChunkSource().getChunkNow(x,z) == null) return false;
        return true;
    }
    public static BlockPos surface(ServerLevel level, int x, int z) {
        var chunk = level.getChunkSource().getChunkNow(Math.floorDiv(x,16),Math.floorDiv(z,16));
        if (chunk == null) return null;
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x & 15,z & 15) + 1;
        if (y <= level.getMinBuildHeight() || y >= level.getMaxBuildHeight() - 4) return null;
        return new BlockPos(x,y,z);
    }
    public static boolean place(ServerLevel level, Entity entity, BlockPos pos, MonsterSocietyState.Region home) {
        if (!MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ()).equals(home)
                || !loadedArea(level,pos,3) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)
                || !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()) return false;
        entity.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        return com.huntersandgates.power.PowerCombat.isLoadedAndUnobstructed(level,entity,entity.getBoundingBox());
    }
    /** A bounded 3x3 local surface survey, not a claim that an entire region was exhaustively scanned. */
    public static boolean survey(ServerLevel level, MonsterSocietyState state, MonsterSocietyState.Region home, BlockPos center) {
        if (!loadedArea(level,center,10)) return false;
        int vegetation=0, rock=0, sand=0, blight=0, wet=0;
        for (int dx : new int[] {-8,0,8}) for (int dz : new int[] {-8,0,8}) {
            BlockPos pos = surface(level,center.getX()+dx,center.getZ()+dz);
            if (pos == null) return false;
            var below = level.getBlockState(pos.below());
            if (below.is(BlockTags.DIRT) || below.is(BlockTags.LEAVES) || below.is(Blocks.MOSS_BLOCK)) vegetation++;
            if (below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(Blocks.GRAVEL)) rock++;
            if (below.is(BlockTags.SAND) || below.is(Blocks.TERRACOTTA)) sand++;
            if (below.is(Blocks.SCULK) || below.is(Blocks.MYCELIUM) || below.is(Blocks.SOUL_SAND)) blight++;
            if (!level.getFluidState(pos.below()).isEmpty()) wet++;
        }
        var habitat = blight >= 2 ? MonsterSocietyState.Habitat.BLIGHTED
                : sand >= 4 ? MonsterSocietyState.Habitat.ARID
                : rock >= 5 ? MonsterSocietyState.Habitat.ROCKY
                : vegetation >= 4 ? MonsterSocietyState.Habitat.VERDANT : MonsterSocietyState.Habitat.OPEN;
        int fertility = Math.max(50,Math.min(150,90 + vegetation*5 - sand*4 - wet*3));
        return state.surveyHabitat(home,habitat,fertility,state.colony(home).orElseThrow().lastDay());
    }
}
