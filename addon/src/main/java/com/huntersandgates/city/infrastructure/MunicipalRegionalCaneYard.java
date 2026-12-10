package com.huntersandgates.city.infrastructure;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Three native irrigated sugar cane stems in a reserved fresh regional
 * interior. Only base plants are authored. All upper growth is native. */
public final class MunicipalRegionalCaneYard {
    private static final List<Integer> ROW=List.of(7,10,13);
    private static final int Z=14;
    private MunicipalRegionalCaneYard(){}
    public static List<BlockPos> roots(InfrastructurePlan.Facility f){
        return !f.regionalCane()?List.of():ROW.stream()
                .map(x->new BlockPos(f.footprint().minX()+x,f.groundY()+1,f.footprint().minZ()+Z)).toList();
    }
    public static BlockPos water(BlockPos root){return root.below().south();}
    public static boolean resource(InfrastructurePlan.Facility f,BlockPos p,BlockState actual){
        return f.regionalCane()&&actual.is(Blocks.SUGAR_CANE)
                &&roots(f).stream().anyMatch(root->p.equals(root)||p.equals(root.above())||p.equals(root.above(2)));
    }
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!f.regionalCane()||!ROW.contains(x)||(z!=Z&&z!=Z+1)||h<0||h>4)return null;
        if(h==0)return z==Z?Blocks.DIRT.defaultBlockState():Blocks.WATER.defaultBlockState();
        if(z==Z&&h==1)return Blocks.SUGAR_CANE.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }
}
