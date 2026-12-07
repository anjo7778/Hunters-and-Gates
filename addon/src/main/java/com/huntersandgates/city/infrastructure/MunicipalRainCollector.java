package com.huntersandgates.city.infrastructure;

import net.minecraft.core.BlockPos;

/** One explicit new supplier template has an open-air vanilla cauldron.
 * Original saved suppliers receive neither this cell nor an invented water supply. */
public final class MunicipalRainCollector {
    private MunicipalRainCollector(){}
    public static BlockPos position(InfrastructurePlan.Facility facility){
        if(!facility.municipalRainSupplier())throw new IllegalArgumentException("No rain collector in this saved supplier template");
        // One block inside the forecourt, three to the left of the original
        // door axis; avoids the terminal and corner lamps in every orientation.
        return facility.entrance().relative(facility.facing().getOpposite())
                .relative(facility.facing().getCounterClockWise(),3);
    }
}
