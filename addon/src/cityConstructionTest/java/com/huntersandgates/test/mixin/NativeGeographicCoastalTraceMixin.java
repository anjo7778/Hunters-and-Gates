package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeGeographicCoastalTrace;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import java.util.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe the original single survey and its existing calls exactly once. */
@Mixin(value=CoastalSurvey.class,remap=false)
public abstract class NativeGeographicCoastalTraceMixin {
    private static final String SURVEY="survey(Ljava/util/List;Lcom/huntersandgates/worldgen/CitySitePlan;Lcom/huntersandgates/worldgen/CityTerrainSurvey$Result;Lcom/huntersandgates/transport/RoadNetworkPlan;Lcom/huntersandgates/worldgen/CityTerrainSurvey$Sampler;Lcom/huntersandgates/city/infrastructure/FullWaterFootprint$Source;)Ljava/util/List;";
    @WrapMethod(method=SURVEY,require=1)
    private static List<CoastalSurvey.Site> hg$observeOriginalSurvey(List<Country> owners,CitySitePlan cities,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,CityTerrainSurvey.Sampler sampler,FullWaterFootprint.Source water,Operation<List<CoastalSurvey.Site>> original){
        var trace=NativeGeographicCoastalTrace.begin(owners,cities,terrain,roads,sampler,water);List<CoastalSurvey.Site> result=null;Throwable failure=null;
        try{result=original.call(owners,cities,terrain,roads,sampler,water);return result;}
        catch(RuntimeException|Error problem){failure=problem;throw problem;}
        finally{if(trace!=null)try{trace.finish(result,failure);}finally{trace.close();}}
    }
    @WrapOperation(method=SURVEY,at=@At(value="INVOKE",target="Lcom/huntersandgates/city/infrastructure/CoastalSurvey;candidates(Lcom/huntersandgates/worldgen/CitySitePlan$Site;ZZ)Ljava/util/List;"),require=1)
    private static List<InfrastructurePlan.Footprint> hg$observeCandidates(CitySitePlan.Site site,boolean geographic,boolean shelf,Operation<List<InfrastructurePlan.Footprint>> original){
        var result=original.call(site,geographic,shelf);NativeGeographicCoastalTrace.candidates(site,result);return result;
    }
    @WrapOperation(method=SURVEY,at=@At(value="INVOKE",target="Lcom/huntersandgates/city/infrastructure/GeographicCoastAdmission;allows(Lcom/huntersandgates/country/CountryModel$Country;Lcom/huntersandgates/worldgen/CitySitePlan$Site;Lcom/huntersandgates/city/infrastructure/InfrastructurePlan$Footprint;)Z"),require=1)
    private static boolean hg$observeGeography(Country owner,CitySitePlan.Site site,InfrastructurePlan.Footprint box,Operation<Boolean> original){
        boolean result=original.call(owner,site,box);NativeGeographicCoastalTrace.geographic(site,box,result);return result;
    }
    @WrapOperation(method=SURVEY,at=@At(value="INVOKE",target="Lcom/huntersandgates/city/infrastructure/CoastalSurvey;sample(IILjava/util/Map;Lcom/huntersandgates/worldgen/CityTerrainSurvey$Sampler;)Lcom/huntersandgates/worldgen/CityTerrainSurvey$Sample;"),require=2)
    private static CityTerrainSurvey.Sample hg$observeExistingSample(int x,int z,Map<Long,CityTerrainSurvey.Sample> cache,CityTerrainSurvey.Sampler sampler,Operation<CityTerrainSurvey.Sample> original){
        boolean cached=cache.containsKey(((long)x<<32)|(z&0xffffffffL));int before=cache.size();
        var result=original.call(x,z,cache,sampler);NativeGeographicCoastalTrace.sampled(x,z,cached,before,cache.size(),result);return result;
    }
    @WrapOperation(method=SURVEY,at=@At(value="INVOKE",target="Lcom/huntersandgates/city/infrastructure/FullWaterFootprint$Source;inspect(Lcom/huntersandgates/city/infrastructure/InfrastructurePlan$Footprint;II)Ljava/util/Optional;"),require=1)
    private static Optional<FullWaterFootprint.Proof> hg$observeOriginalEnvelope(FullWaterFootprint.Source source,InfrastructurePlan.Footprint box,int waterY,int depth,Operation<Optional<FullWaterFootprint.Proof>> original){
        var result=original.call(source,box,waterY,depth);NativeGeographicCoastalTrace.envelope(box,waterY,depth,result.isPresent());return result;
    }
}
