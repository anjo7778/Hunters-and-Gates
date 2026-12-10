package com.huntersandgates.city.infrastructure;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Finite native regional iron/coal reserves authored only by the original
 * v12 fresh template. These cells are resource stock, not repairable assets. */
public final class MunicipalRegionalOreYard {
    public enum Resource {
        IRON(Blocks.IRON_ORE,24,8), COAL(Blocks.COAL_ORE,26,4);
        public final Block block;
        final int z,count;
        Resource(Block block,int z,int count){this.block=block;this.z=z;this.count=count;}
    }
    private MunicipalRegionalOreYard(){}
    public static Resource resource(InfrastructurePlan.Facility f,BlockPos p){
        if(!f.regionalOre()||p.getY()!=f.groundY()+1)return null;
        int x=p.getX()-f.footprint().minX()-12,z=p.getZ()-f.footprint().minZ();
        for(var r:Resource.values())if(z==r.z&&x>=0&&x<r.count)return r;
        return null;
    }
    public static List<BlockPos> cells(InfrastructurePlan.Facility f,Resource resource){
        return !f.regionalOre()?List.of():IntStream.range(0,resource.count)
                .mapToObj(i->new BlockPos(f.footprint().minX()+12+i,f.groundY()+1,
                        f.footprint().minZ()+resource.z)).toList();
    }
}
