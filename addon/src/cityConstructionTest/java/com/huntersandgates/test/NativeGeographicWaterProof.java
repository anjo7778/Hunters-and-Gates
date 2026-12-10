package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import java.util.*;
import net.minecraft.server.level.ServerLevel;

/** Rechecks every admitted original raw vessel envelope. This proves neither
 * constructed ports nor operational travel, and an empty plan is not coverage. */
final class NativeGeographicWaterProof {
    private NativeGeographicWaterProof(){}
    static Map<String,Object> observe(ServerLevel level){
        int loaded=level.getChunkSource().getLoadedChunksCount();
        var planning=CityGenerationProviders.forWorld(level).orElseThrow().planning(level).orElseThrow();
        if(!planning.fullInfrastructure(level))throw new IllegalStateException("Raw water proof requires explicit full native planning");
        var original=planning.captureRawColumns(level).orElseThrow();
        var source=new FullWaterFootprint.Source(FullWaterFootprint.nativeColumns(original),level.getMinBuildHeight(),level.getMaxBuildHeight());
        var plan=InfrastructureServer.planFor(level).orElseThrow();
        var rows=new ArrayList<Map<String,Object>>();
        for(var coast:plan.coasts())rows.add(recheck(level,source,plan,coast.city(),coast.footprint(),coast.waterY(),4,coast.fullWater(),FacilityKind.PORT,"harbor"));
        for(var island:plan.islands())rows.add(recheck(level,source,plan,island.city(),island.footprint(),island.waterY(),5,island.fullWater(),FacilityKind.ISLAND_ESTATE,"offshore_estate"));
        rows.sort(Comparator.comparing(row->(String)row.get("facility")));
        if(level.getChunkSource().getLoadedChunksCount()!=loaded)throw new IllegalStateException("Raw vessel replay requested world chunks");
        var result=new LinkedHashMap<String,Object>();
        result.put("name","validated_complete_original_native_coastal_water_admission");
        result.put("scope","original_native_raw_water_only");result.put("physical_ready_claim",false);result.put("operational_route_claim",false);
        result.put("infrastructure",plan.fingerprint());result.put("policy",FullWaterFootprint.POLICY);
        result.put("harbors",plan.coasts().size());result.put("offshore_estates",plan.islands().size());
        result.put("rechecked_columns",rows.stream().mapToInt(row->(Integer)row.get("columns")).sum());
        result.put("footprints",List.copyOf(rows));return Collections.unmodifiableMap(result);
    }
    private static Map<String,Object> recheck(ServerLevel level,FullWaterFootprint.Source source,InfrastructurePlan plan,
            SiteKey key,InfrastructurePlan.Footprint box,int waterY,int depth,FullWaterFootprint.Proof proof,FacilityKind kind,String category){
        if(proof==null)throw new IllegalStateException("A geographic waterfront lacks its original complete native water proof");
        var country=CountryServer.data(level.getServer()).state().country(key.countryId());
        var city=WorldCityServer.planFor(level).orElseThrow().sites().stream()
                .filter(site->site.countryId()==key.countryId()&&site.cityId()==key.cityId()).findFirst().orElseThrow();
        if(country.geography()==null||!GeographicCoastAdmission.allows(country,city,box))
            throw new IllegalStateException("Waterfront no longer attaches to its original geographic landmass");
        var facilities=plan.facilities().stream().filter(f->f.kind()==kind&&f.countryId()==key.countryId()
                &&f.cityId()==key.cityId()&&f.footprint().equals(box)).toList();
        if(facilities.size()!=1)throw new IllegalStateException("Original vessel envelope does not bind exactly one canonical facility");
        source.requireReplay(box,waterY,depth,proof);
        var result=new LinkedHashMap<String,Object>();result.put("kind",category);result.put("facility",facilities.getFirst().id());
        result.put("country",key.countryId());result.put("city",key.cityId());
        result.put("bounds",List.of(box.minX(),box.minZ(),box.maxX(),box.maxZ()));result.put("water_y",waterY);
        result.put("minimum_depth",proof.minimumWaterDepth());result.put("clearance",proof.clearance());
        result.put("columns",proof.columns());result.put("sha256",proof.sha256());return Collections.unmodifiableMap(result);
    }
}
