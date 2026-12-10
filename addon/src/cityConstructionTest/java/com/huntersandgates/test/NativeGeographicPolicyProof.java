package com.huntersandgates.test;

import com.huntersandgates.country.CountryGeography;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.util.*;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.server.level.ServerLevel;

/** Reads the original saved geographic owners without requesting or mutating chunks. */
final class NativeGeographicPolicyProof {
    private NativeGeographicPolicyProof(){}
    static Map<String,Object> observe(ServerLevel level){
        int loaded=level.getChunkSource().getLoadedChunksCount();
        if(!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator city)
                ||!(city.terrainDelegate().orElseThrow() instanceof com.yucareux.tellus.worldgen.EarthChunkGenerator earth))
            throw new IllegalStateException("Geographic proof needs its actual decoded original native generators");
        var projection=new CountryGeography.Projection(com.yucareux.tellus.worldgen.EarthProjection.projectionModeId(),earth.settings().worldScale());
        var saved=CountryServer.data(level.getServer());if(!saved.healthy())throw new IllegalStateException("Original country owner is unreadable");
        var countries=saved.state().countries();
        if(countries.isEmpty()||countries.size()>32||CountryGeography.catalogue().size()!=242)
            throw new IllegalStateException("Missing bounded original geographic catalogue/selection");
        var geometry=WorldCityServer.planFor(level).orElseThrow();var terrain=WorldCityServer.terrainFor(level).orElseThrow();
        var references=new ArrayList<Map<String,Object>>();var footprints=new ArrayList<Map<String,Object>>();
        Set<Integer> ids=new HashSet<>();Set<String> codes=new HashSet<>();
        for(var country:countries){
            var reference=country.geography();
            if(reference==null||!projection.equals(reference.projection())||!CountryGeography.CATALOGUE_SHA256.equals(reference.catalogueSha256())
                    ||!ids.add(country.id())||!codes.add(reference.code())||!reference.bounds().equals(country.bounds()))
                throw new IllegalStateException("Saved country lacks its exact original native projection/catalogue/bounds");
            var row=new LinkedHashMap<String,Object>();row.put("country",country.id());row.put("code",reference.code());
            row.put("catalogue_sha256",reference.catalogueSha256());references.add(Collections.unmodifiableMap(row));
            for(var site:geometry.sites())if(site.countryId()==country.id()&&terrain.admitted(site.countryId(),site.cityId())){
                int x0=site.centerX()-site.radius(),z0=site.centerZ()-site.radius(),x1=site.centerX()+site.radius(),z1=site.centerZ()+site.radius();
                if(!reference.containsRectangle(x0,z0,x1,z1))throw new IllegalStateException("An admitted whole city crosses its original country polygon, hole or coastline");
                footprints.add(Map.of("country",country.id(),"city",site.cityId(),"bounds",List.of(x0,z0,x1,z1)));
            }
        }
        if(footprints.isEmpty()||footprints.size()!=terrain.admittedSiteCount()||level.getChunkSource().getLoadedChunksCount()!=loaded)
            throw new IllegalStateException("Geographic observation did not account for every admitted city without requesting chunks");
        references.sort(Comparator.comparingInt(value->(Integer)value.get("country")));
        footprints.sort(Comparator.comparingInt((Map<String,Object> value)->(Integer)value.get("country")).thenComparingInt(value->(Integer)value.get("city")));
        var out=new LinkedHashMap<String,Object>();out.put("name","validated_offline_geographic_country_and_city_footprints");
        out.put("catalogue_sha256",CountryGeography.CATALOGUE_SHA256);out.put("catalogue_entries",242);
        out.put("projection",projection.mode());out.put("world_scale",projection.worldScale());out.put("countries",references);out.put("admitted_city_footprints",footprints);
        out.put("provider_configuration_hash",CityProviderServer.bindingFor(level).orElseThrow().configurationHash());
        out.put("geometry_sha256",geometry.fingerprint());out.put("terrain_sha256",terrain.fingerprint());
        return Collections.unmodifiableMap(out);
    }
}
