package com.huntersandgates.city.infrastructure;

import net.minecraft.core.BlockPos;

/** Frozen original native furnace cell; older regional templates cannot
 * acquire production just by placing a furnace in the same coordinates. */
public final class MunicipalRegionalSmelter {
    private MunicipalRegionalSmelter(){}
    public static BlockPos furnace(InfrastructurePlan.Facility facility){
        var b=facility.footprint();
        return new BlockPos(b.minX()+10,facility.groundY()+1,b.maxZ()-4);
    }
    public static boolean cell(InfrastructurePlan.Facility facility,BlockPos position){
        return facility.regionalSmelting()&&furnace(facility).equals(position);
    }
}
