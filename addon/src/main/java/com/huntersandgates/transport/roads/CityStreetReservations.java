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
    public static List<RoadConstructionPlan.LocalStreet> create(ServerLevel level,CitySitePlan cities,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads){
        if(WorldCityServer.usesNativeProvider(level)){
            var adapter=com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).flatMap(p->p.planning(level)).orElseThrow();
            if(!adapter.fullInfrastructure(level))throw new IllegalStateException("Selected native city profile does not admit physical infrastructure");
            return ProviderStreetLayout.streets(cities,terrain);
        }
        if(!com.huntersandgates.worldgen.lostcities.LostCitiesIntegration.available())throw new IllegalStateException("Saved street provider is unavailable");
        return LostCitiesStreetReservations.create(level.getSeed(),level.dimension().location().toString(),
                com.huntersandgates.worldgen.lostcities.LostCitiesIntegration.selectedProfile(level),cities,terrain,roads);
    }
}
