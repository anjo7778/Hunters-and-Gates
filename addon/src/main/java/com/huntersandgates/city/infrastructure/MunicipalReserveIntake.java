package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Bounded original commissioning stock: six separated, enclosed source
 * cells under inspection glass. The redstone lamp and adjacent actual power
 * block form a local pump abstraction, not a district electricity network. */
public final class MunicipalReserveIntake {
    public static final int CELLS=6;
    private MunicipalReserveIntake(){}
    private static boolean cell(int x,int z){return (x==7||x==9||x==11)&&(z==16||z==18);}
    public static BlockPos pump(InfrastructurePlan.Facility f){
        return new BlockPos(f.footprint().minX()+10,f.groundY()+1,f.footprint().minZ()+20);
    }
    public static BlockPos power(InfrastructurePlan.Facility f){return pump(f).east();}
    public static List<BlockPos> waterCells(InfrastructurePlan.Facility f){
        if(!f.municipalReserveSupplier())return List.of();
        var result=new ArrayList<BlockPos>(CELLS);var box=f.footprint();
        for(int z=16;z<=18;z+=2)for(int x=7;x<=11;x+=2)
            result.add(new BlockPos(box.minX()+x,f.groundY()-1,box.minZ()+z));
        return List.copyOf(result);
    }
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!f.municipalReserveSupplier())return null;
        if(cell(x,z)){
            if(h==-1)return Blocks.WATER.defaultBlockState();
            if(h==0)return Blocks.GLASS.defaultBlockState();
        }
        if(h==1&&z==20){
            if(x==10)return Blocks.REDSTONE_LAMP.defaultBlockState();
            if(x==11)return Blocks.REDSTONE_BLOCK.defaultBlockState();
        }
        return null;
    }
}
