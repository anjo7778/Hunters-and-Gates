package com.huntersandgates.city.infrastructure;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Two finite native stores. The separate fresh rain policy exposes them to
 * ordinary precipitation; the world owns the weather and cauldron levels.
 * Earlier finite-store policies retain their original roof and every cell. */
public final class MunicipalWaterReservoir {
    private MunicipalWaterReservoir(){}
    public static List<BlockPos> cells(InfrastructurePlan.Facility facility){
        if(!facility.municipalWaterSupplier())return List.of();
        var b=facility.footprint();
        return List.of(new BlockPos(b.minX()+12,facility.groundY()+1,b.minZ()+12),
                new BlockPos(b.minX()+14,facility.groundY()+1,b.minZ()+12));
    }
    static BlockState block(InfrastructurePlan.Facility facility,int x,int h,int z){
        if(!facility.municipalWaterSupplier()||z!=12||(x!=12&&x!=14))return null;
        if(h==1)return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3);
        // These two narrow shafts remove no floor or walking surface. The
        // original one-floor workshop keeps its entrances and circulation.
        // No runtime code fills a catcher or opens a saved legacy roof.
        return facility.municipalRainWaterSupplier()&&h>1?Blocks.AIR.defaultBlockState():null;
    }
}
