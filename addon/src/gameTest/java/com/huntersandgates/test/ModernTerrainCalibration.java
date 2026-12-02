package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.CoastalSurvey;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.IslandSurvey;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.HarborAccessAdmission;
import com.huntersandgates.transport.roads.LostCitiesStreetReservations;
import com.huntersandgates.transport.roads.RoadGradeAdmission;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.huntersandgates.worldgen.lostcities.LostCitiesRoadCandidates;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Opt-in, bounded native seed diagnostics. Every tested outcome is retained;
 * this fixture neither changes admission rules nor generates test cities. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class ModernTerrainCalibration {
    private ModernTerrainCalibration() {}

    @SubscribeEvent public static void started(ServerStartedEvent event) {
        if(!Boolean.getBoolean("huntersgates.modernTerrainCalibration")) return;
        var level=event.getServer().overworld();
        var output=FMLPaths.GAMEDIR.get().resolve("modern-terrain-evidence/result.json");
        var report=new LinkedHashMap<String,Object>();
        var cases=new ArrayList<Map<String,Object>>();
        int count=Integer.getInteger("huntersgates.modernTerrainSeeds",128);
        long first=Long.getLong("huntersgates.modernTerrainFirstSeed",0L);
        var config=new CountryConfig(Integer.getInteger("huntersgates.modernTerrainCountries",2),
                Integer.getInteger("huntersgates.modernTerrainCountrySize",4096),
                Integer.getInteger("huntersgates.modernTerrainRegionals",1));
        report.put("schema",1);report.put("scope","Bounded raw native noise and pre-generation planning only; no rendered, generated-block or passenger proof");
        report.put("source",System.getProperty("huntersgates.modernTerrainSource","local"));
        report.put("startedAt",Instant.now().toString());report.put("firstSeed",first);report.put("seedCount",count);report.put("config",config);
        report.put("cases",cases);report.put("status","running");
        try {
            if(count<1||count>512)throw new IllegalArgumentException("Calibration seed count must be 1–512");
            Files.createDirectories(output.getParent());
            for(long seed=first;seed<Math.addExact(first,count);seed++) {
                var row=calibrate(level,seed,config);cases.add(row);
                Files.writeString(output,new GsonBuilder().setPrettyPrinting().create().toJson(report));
                LogUtils.getLogger().info("Modern calibration seed {}: {} capitals, {} regionals, {} accepted coasts, {} islands, {} native water links, {} facilities",seed,row.get("capitals"),row.get("regionals"),row.getOrDefault("acceptedCoasts",List.of()),row.getOrDefault("acceptedIslands",List.of()),row.getOrDefault("nativeWaterLinks",List.of()),row.getOrDefault("facilityCount",0));
            }
            report.put("status","completed");
        } catch(Throwable error) {
            report.put("status","failed");report.put("failure",error.toString());LogUtils.getLogger().error("Modern calibration failed",error);
        } finally {
            report.put("finishedAt",Instant.now().toString());
            try {Files.writeString(output,new GsonBuilder().setPrettyPrinting().create().toJson(report));}
            catch(Exception error){LogUtils.getLogger().error("Could not save native calibration",error);}
            event.getServer().halt(false);
        }
    }

    private static Map<String,Object> calibrate(ServerLevel level,long seed,CountryConfig config) {
        long began=System.nanoTime();
        var registries=level.registryAccess();
        var settings=registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var generator=new NoiseBasedChunkGenerator(WorldPresets.getNormalOverworld(registries).generator().getBiomeSource(),settings);
        var random=RandomState.create(settings.value(),registries.registryOrThrow(Registries.NOISE).asLookup(),seed);
        var sampler=CityTerrainSampler.fromGenerationInputs(generator,random,settings.value().noiseSettings().minY(),settings.value().noiseSettings().height());
        var terrain=CityTerrainSurvey.survey(seed,CountryModel.generate(seed,config),sampler);
        long capitals=terrain.decisions().stream().filter(CityTerrainSurvey.Decision::admitted).filter(d->d.cityId()==0).count();
        long regionals=terrain.decisions().stream().filter(CityTerrainSurvey.Decision::admitted).filter(d->d.cityId()!=0).count();
        var row=new LinkedHashMap<String,Object>();row.put("seed",seed);row.put("capitals",capitals);row.put("regionals",regionals);
        row.put("terrainFingerprint",terrain.fingerprint());row.put("decisions",terrain.decisions());
        if(capitals+regionals>=1) {
            var countries=terrain.countries();var cities=CitySitePlan.of(seed,countries);
            var hints=LostCitiesRoadCandidates.candidates(seed,Level.OVERWORLD.location().toString(),LostCitiesIntegration.PROFILE,cities,terrain);
            var roads=RoadNetworkPlan.create(seed,countries,cities,terrain,hints.anchors());
            var coasts=CoastalSurvey.survey(countries,cities,terrain,roads,sampler);row.put("rawCoasts",coasts);
            if(capitals+regionals>=1) {
                try {
                    var streets=LostCitiesStreetReservations.create(seed,Level.OVERWORLD.location().toString(),LostCitiesIntegration.PROFILE,cities,terrain,roads);
                    var admission=HarborAccessAdmission.admit(seed,countries,cities,terrain,roads,streets,coasts);
                    var facilities=InfrastructurePlan.create(seed,countries,cities,terrain,roads,admission.accepted())
                            .withCoastalRejections(admission.rejected().stream().map(HarborAccessAdmission.Rejection::city).toList());
                    facilities=RoadGradeAdmission.fit(facilities,roads,cities,terrain,streets,countries);
                    // Match fresh InfrastructureServer initialization exactly: ordinary
                    // road/grade admission precedes the bounded optional offshore survey.
                    var ordinaryAccess=com.huntersandgates.transport.roads.RoadAccessPlanner.create(roads,streets,facilities,countries,terrain);
                    var islands=IslandSurvey.survey(seed,countries,cities,terrain,roads,facilities,ordinaryAccess,sampler);
                    facilities=facilities.withIslands(islands.sites(),islands.rejected());
                    row.put("facilitiesFingerprint",facilities.fingerprint());row.put("facilityCount",facilities.facilities().size());
                    row.put("acceptedCoasts",facilities.coasts());row.put("omissions",facilities.omissions());
                    row.put("acceptedIslands",facilities.islands());row.put("islandRejections",islands.rejected());
                    row.put("coastalRejections",admission.rejected());
                    var endpoints=facilities.facilities().stream().filter(com.huntersandgates.transport.service.WaterwayPlan::ferryFacility).toList();
                    row.put("ferryEndpoints",endpoints.stream().map(f->Map.of("id",f.id(),"footprint",f.footprint(),"groundY",f.groundY(),"facing",f.facing().name(),"dock",com.huntersandgates.transport.service.WaterwayPlan.dock(f).boarding())).toList());
                    if(endpoints.size()>=2){
                        var access=com.huntersandgates.transport.roads.RoadAccessPlanner.create(roads,streets,facilities,countries,terrain);
                        var physical=com.huntersandgates.transport.roads.RoadConstructionPlan.create(roads,cities,terrain,access,streets,sampler::sample);
                        var water=com.huntersandgates.transport.service.WaterwayPlan.survey(facilities,(x,z,y)->{
                            if(physical.surface(x,z).isPresent())return false;
                            var column=generator.getBaseColumn(x,z,level,random);
                            for(int below=1;below<=4;below++)if(!column.getBlock(y-below).getFluidState().is(net.minecraft.tags.FluidTags.WATER))return false;
                            for(int up=0;up<=6;up++)if(!column.getBlock(y+up).isAir())return false;
                            return true;
                        });
                        row.put("nativeWaterLinks",water.connections().stream().map(c->Map.of("from",c.from(),"to",c.to(),"distance",c.distance())).toList());
                        row.put("nativeWaterExclusions",water.exclusions());row.put("nativeWaterColumns",water.probes().size());
                        row.put("nativeWaterRejectedColumns",water.probes().stream().filter(p->!p.navigable()).toList());
                    }
                } catch(RuntimeException planningFailure){row.put("planningFailure",planningFailure.toString());}
            }
        }
        row.put("nativeDiagnostics",sampler.diagnostics());row.put("elapsedNanos",System.nanoTime()-began);return row;
    }
}
