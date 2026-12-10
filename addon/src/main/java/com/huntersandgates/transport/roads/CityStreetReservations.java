package com.huntersandgates.transport.roads;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/** Only a geometry input adapter; existing road/infrastructure SavedData remain the sole owners. */
public final class CityStreetReservations {
    private CityStreetReservations(){}
    public static List<RoadConstructionPlan.LocalStreet> create(ServerLevel level,CitySitePlan cities,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads){return create(level,cities,terrain,roads,false);}
    public static List<RoadConstructionPlan.LocalStreet> createOwned(ServerLevel level,CitySitePlan cities,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads){return create(level,cities,terrain,roads,true);}
    private static List<RoadConstructionPlan.LocalStreet> create(ServerLevel level,CitySitePlan cities,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,boolean owned){
        if(WorldCityServer.usesNativeProvider(level)){
            var adapter=com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).flatMap(p->p.planning(level)).orElseThrow();
            if(!adapter.fullInfrastructure(level))throw new IllegalStateException("Selected native city profile does not admit physical infrastructure");
            return ProviderStreetLayout.streets(cities,terrain);
        }
        var provider=owned?com.huntersandgates.worldgen.CityStreetProviders.owned(level):com.huntersandgates.worldgen.CityStreetProviders.selected(level);
        return provider.localStreets(level.getSeed(),cities,terrain,roads);
    }
}
