package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A fresh, explicitly versioned, initially dry concrete work cell. The
 * template supplies containment only. Native owned buckets and powder must
 * supply every runtime liquid and product. Legacy workshops have no yard. */
public final class MunicipalConstructionYard {
    private MunicipalConstructionYard(){}
    public static boolean supports(InfrastructurePlan.Facility f){return f.municipalConstructionWorkshop();}
    private static BlockPos point(InfrastructurePlan.Facility f,int x,int h,int z){
        return new BlockPos(f.footprint().minX()+x,f.groundY()+h,f.footprint().minZ()+z);
    }
    public static BlockPos water(InfrastructurePlan.Facility f){return point(f,6,1,20);}
    public static BlockPos work(InfrastructurePlan.Facility f){return point(f,7,1,20);}
    /** The real one-block rim provides a reachable supported stance with
     * native line of sight into both contained cells. */
    public static BlockPos approach(InfrastructurePlan.Facility f){return point(f,8,2,20);}
    public static List<BlockPos> shell(InfrastructurePlan.Facility f){
        if(!supports(f))return List.of();
        var cells=new ArrayList<BlockPos>();
        for(int z=19;z<=21;z++)for(int x=5;x<=8;x++){
            cells.add(point(f,x,0,z));
            if(x==5||x==8||z==19||z==21)cells.add(point(f,x,1,z));
        }
        return List.copyOf(cells);
    }
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!supports(f)||x<5||x>8||z<19||z>21||h<0||h>2)return null;
        return h==0||h==1&&(x==5||x==8||z==19||z==21)
                ?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.AIR.defaultBlockState();
    }
}
