package com.huntersandgates.city.infrastructure;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Finite initial store, not a renewable well or water generator. Only a
 * fresh versioned supplier authors these cells. Native state owns the stock. */
public final class MunicipalWaterReservoir {
    private MunicipalWaterReservoir(){}
    public static List<BlockPos> cells(InfrastructurePlan.Facility facility){
        if(!facility.municipalReservoirSupplier())return List.of();
        var b=facility.footprint();
        return List.of(new BlockPos(b.minX()+12,facility.groundY()+1,b.minZ()+12),
                new BlockPos(b.minX()+14,facility.groundY()+1,b.minZ()+12));
    }
    static BlockState block(InfrastructurePlan.Facility facility,int x,int h,int z){
        return facility.municipalReservoirSupplier()&&h==1&&z==12&&(x==12||x==14)
                ?Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3):null;
    }
}
