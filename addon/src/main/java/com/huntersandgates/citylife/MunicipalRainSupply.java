package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Compatibility entry points for the original rain component regressions.
 * Source selection, admission and every native exchange have one owner. */
final class MunicipalRainSupply {
    private MunicipalRainSupply(){}
    static boolean collect(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var position=MunicipalWaterSupply.task(level,state,source,MunicipalWaterSupply.WATER);
        return position!=null&&MunicipalWaterSupply.collectAt(level,state,source,position);
    }
    static boolean collect(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,BlockPos attended){
        return MunicipalWaterSupply.collectAt(level,state,source,attended);
    }
}
