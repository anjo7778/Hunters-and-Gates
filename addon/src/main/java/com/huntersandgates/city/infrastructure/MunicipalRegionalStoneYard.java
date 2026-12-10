package com.huntersandgates.city.infrastructure;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;

/** One-time authored finite construction stone stockpile, not a geological
 * vein or generator. Empty cells are never reconstruction assets. */
public final class MunicipalRegionalStoneYard {
    public static final int CELL_COUNT=16;
    private MunicipalRegionalStoneYard(){}
    public static boolean cell(InfrastructurePlan.Facility f,BlockPos p){
        return f.regionalExtraction()&&p.getY()==f.groundY()+1
                &&p.getZ()==f.footprint().minZ()+20
                &&p.getX()>=f.footprint().minX()+12&&p.getX()<f.footprint().minX()+12+CELL_COUNT;
    }
    public static List<BlockPos> cells(InfrastructurePlan.Facility f){
        return !f.regionalExtraction()?List.of():IntStream.range(0,CELL_COUNT)
                .mapToObj(i->new BlockPos(f.footprint().minX()+12+i,f.groundY()+1,f.footprint().minZ()+20)).toList();
    }
}
