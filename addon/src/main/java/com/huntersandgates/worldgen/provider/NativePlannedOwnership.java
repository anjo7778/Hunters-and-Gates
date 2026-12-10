package com.huntersandgates.worldgen.provider;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.transport.RoadNetworkSavedData;
import com.huntersandgates.transport.roads.ProviderStreetLayout;
import com.huntersandgates.transport.roads.RoadConstructionSavedData;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.transport.service.WaterwayPlan;
import com.huntersandgates.worldgen.CityGenerationQuarantineSavedData;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityStructureOracleSavedData;
import com.huntersandgates.worldgen.WorldCitySavedData;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Read-only reconciliation of already owned native planned worlds. No cache
 * fallback, source adoption, initialization, geometry sampling or save writes. */
final class NativePlannedOwnership {
    private static final long OWNER_BYTES=128L*1024*1024;
    private NativePlannedOwnership(){}
    private static CompoundTag primary(Path data,String name){
        return PrimarySavedDataCheckpoint.read(data.resolve(name+".dat"),OWNER_BYTES)
                .orElseThrow(()->new IllegalStateException("Original native planned primary is unavailable: "+name));
    }
    private static boolean present(Path data,String name){return SaveCheckpointGuard.mayHaveCheckpoint(data,name);}
    record CityOwners(CitySitePlan geometry,com.huntersandgates.worldgen.CityTerrainSurvey.Result terrain){}
    /** Actual original owner codecs and immutable identities; no runtime/world required. */
    static java.util.Optional<CityOwners> cityOwners(CityProviderBinding recorded,CityProviderBinding current,
            CompoundTag providerTag,CompoundTag countryTag,CompoundTag cityTag,String policy,long seed,
            net.minecraft.core.HolderLookup.Provider registries){
        if(recorded==null||current==null)return java.util.Optional.empty();
        try{
            recorded.requireSame(current);
            var owner=CityProviderSavedData.load(providerTag,registries);if(owner.binding==null)return java.util.Optional.empty();owner.binding.requireSame(recorded);
            var countries=CountrySavedData.load(countryTag,registries);var city=WorldCitySavedData.load(cityTag,registries);
            if(!countries.healthy()||countries.state().seed()!=seed||!city.healthy()||!city.usesNativeProvider()||!city.providerPolicy().equals(policy))return java.util.Optional.empty();
            var geometry=CitySitePlan.of(seed,countries.state().countries());if(!city.matches(geometry))return java.util.Optional.empty();
            return java.util.Optional.of(new CityOwners(geometry,city.restoreSurvey(seed,countries.state().countries())));
        }catch(RuntimeException invalid){return java.util.Optional.empty();}
    }
    static boolean compatible(ServerLevel level,Path data,CityProviderBinding recorded,CityGenerationProvider provider){
        return compatible(level,data,recorded,provider,false);
    }
    /** Strict original-primary preflight before geometry restoration. The
     * recorded settings hash is not accepted as current: the admission owner
     * must compare the fully computed current hash before publishing binding. */
    static boolean compatibleBeforePlanning(ServerLevel level,Path data,CityProviderBinding recorded,CityGenerationProvider provider){
        return compatible(level,data,recorded,provider,true);
    }
    private static boolean compatible(ServerLevel level,Path data,CityProviderBinding recorded,CityGenerationProvider provider,boolean beforePlanning){
        if(recorded==null||provider==null)return false;
        try{
            var planning=provider.planning(level).orElse(null);if(planning==null)return false;
            var current=new CityProviderBinding(provider.id().toString(),provider.version(),level.getSeed(),
                    level.dimension().location().toString(),beforePlanning?recorded.configurationHash():provider.configurationHash(level));
            // Observed endpoint catalogues and legacy CARVERS owners cannot
            // become full planned construction merely by selecting a new codec.
            for(var forbidden:List.of(NativeStorefrontSavedData.NAME,CityGenerationQuarantineSavedData.NAME,CityStructureOracleSavedData.NAME))
                if(present(data,forbidden))return false;
            if(SaveCheckpointGuard.mayExist(data.resolve(ModernGenerationQuarantine.FAILURE_MARKER)))return false;
            var owners=cityOwners(recorded,current,primary(data,CityProviderSavedData.NAME),primary(data,CountrySavedData.NAME),
                    primary(data,WorldCitySavedData.NAME),planning.policy(),level.getSeed(),level.registryAccess()).orElse(null);
            if(owners==null)return false;var geometry=owners.geometry();var terrain=owners.terrain();
            boolean full=planning.fullInfrastructure(level);
            if(!full){
                for(var forbidden:List.of(RoadNetworkSavedData.NAME,InfrastructureSavedData.NAME,RoadConstructionSavedData.NAME,
                        "huntersgates_rail_infrastructure","huntersgates_waterway_survey",ModernGenerationQuarantine.NAME))
                    if(present(data,forbidden))return false;
                if(present(data,ModernWorldSavedData.NAME)){
                    var modern=ModernWorldSavedData.load(primary(data,ModernWorldSavedData.NAME),level.registryAccess());
                    if(!modern.healthy()||modern.enabled())return false;
                }
                return true;
            }
            var modern=ModernWorldSavedData.load(primary(data,ModernWorldSavedData.NAME),level.registryAccess());
            var roads=RoadNetworkSavedData.load(primary(data,RoadNetworkSavedData.NAME),level.registryAccess());
            var facilities=InfrastructureSavedData.load(primary(data,InfrastructureSavedData.NAME),level.registryAccess());
            var construction=RoadConstructionSavedData.load(primary(data,RoadConstructionSavedData.NAME),level.registryAccess());
            if(!modern.healthy()||!modern.enabled()||!roads.healthy()||!facilities.healthy()||!construction.healthy()
                    ||facilities.plan().nativePlan())return false;
            var graph=roads.snapshot();var plan=facilities.plan();var pavement=construction.snapshot();
            if(graph.seed()!=level.getSeed()||!graph.geometryFingerprint().equals(geometry.fingerprint())
                    ||!graph.terrainFingerprint().equals(terrain.fingerprint())
                    ||!roads.nativeStreetFingerprint().equals(ProviderStreetLayout.fingerprint(planning.policy(),geometry,terrain))
                    ||plan.seed()!=level.getSeed()||!plan.geometryFingerprint().equals(geometry.fingerprint())
                    ||!plan.roadFingerprint().equals(graph.fingerprint())||!pavement.graph().equals(graph.fingerprint())
                    ||!pavement.geometry().equals(geometry.fingerprint())||!pavement.terrain().equals(terrain.fingerprint()))return false;
            var rail=RailInfrastructureServer.checkpointFingerprint(primary(data,"huntersgates_rail_infrastructure"));
            return rail.isPresent()&&modern.matches(geometry.fingerprint(),graph.fingerprint(),plan.fingerprint(),pavement.fingerprint(),rail.orElseThrow())
                    &&WaterwayPlan.compatibleCheckpoint(primary(data,"huntersgates_waterway_survey"),plan.fingerprint())
                    &&ModernGenerationQuarantine.compatibleCheckpoint(primary(data,ModernGenerationQuarantine.NAME));
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
}
