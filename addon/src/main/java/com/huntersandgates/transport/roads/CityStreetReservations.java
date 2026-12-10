package com.huntersandgates.transport.roads;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.CityStreetProviders;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/** Compatibility facade through the accepted provider-neutral street owner. */
public final class CityStreetReservations {
    private CityStreetReservations(){}
    public static List<RoadConstructionPlan.LocalStreet> create(ServerLevel level,CitySitePlan cities,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads){
        return CityStreetProviders.selected(level).localStreets(level.getSeed(),cities,terrain,roads);
    }
}
