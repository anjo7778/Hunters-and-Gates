package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.provider.CityPlanningIntegration;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.transport.service.RailInfrastructurePlan;
import java.util.ArrayList;
import java.util.Optional;
import java.util.HexFormat;
import me.daddychurchill.CityWorld.worldgen.CitySites;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.ExternalConstructionMask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Optional typed geometry adapter; every saved owner remains in HG. */
@EventBusSubscriber(modid="huntersgates_city_provider",bus=EventBusSubscriber.Bus.MOD)
public final class CountryAlignedCityWorld implements CityPlanningIntegration {
    private final boolean construction;
    private CountryAlignedCityWorld(boolean construction){this.construction=construction;}
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event){
        event.enqueueWork(()->{
            CityWorldProvider.installCreationAdapter(generator->generator instanceof CityWorldChunkGenerator city&&city.externalCities()
                    ?Optional.of(new com.huntersandgates.worldgen.provider.CityGenerationProvider.CreationSelection(
                            city.externalConstruction()?"Tellus + CityWorld with HG infrastructure (development)":"Tellus + CityWorld country cities (development)",city.externalConstruction())):Optional.empty());
            CityWorldProvider.installPlanningAdapter(level->
                level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator city && city.externalCities()
                ? Optional.of(new CountryAlignedCityWorld(city.externalConstruction())) : Optional.empty());
        });
    }
    @Override public String policy(){return "huntersgates:country-aligned-cityworld/v2/native-7.3.1+hg.civilization.2/"+(construction?"infrastructure/"+com.huntersandgates.transport.roads.RoadSurfacePalette.ROADS_POLICY+"/generation_region_biomes_v1/"+CityWorldTellusLifecycle.POLICY:"cities");}
    @Override public boolean fullInfrastructure(ServerLevel level){return construction;}
    @Override public com.huntersandgates.transport.roads.RoadSurfacePalette roadSurfacePalette(ServerLevel level){
        if(!construction)throw new IllegalStateException("Native geometry-only profiles do not admit road construction");
        return com.huntersandgates.transport.roads.RoadSurfacePalette.roadsLayered();
    }
    @Override public HeightSource captureRawTerrain(ServerLevel level){
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        if(!generator.externalCities())throw new IllegalStateException("Explicit native civilization codec is required");
        var random=level.getChunkSource().randomState();var height=LevelHeightAccessor.create(level.getMinBuildHeight(),level.getHeight());
        return (x,z,type)->generator.getBaseHeight(x,z,type,height,random);
    }
    @Override public Optional<ColumnSource> captureRawColumns(ServerLevel level){
        if(!construction)return Optional.empty();
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        // CityWorld's own base-column method describes its vanilla shaper. Water must use
        // the actual decoded Tellus delegate, including its native fluid/air blocks.
        var terrain=generator.terrainDelegate().orElseThrow(()->new IllegalStateException("Native water corridors require their reviewed Tellus terrain delegate"));
        var random=level.getChunkSource().randomState();var height=LevelHeightAccessor.create(level.getMinBuildHeight(),level.getHeight());
        return Optional.of((x,z)->terrain.getBaseColumn(x,z,height,random));
    }
    @Override public java.util.OptionalInt captureStreetLevel(ServerLevel level,net.minecraft.world.level.ChunkPos chunk){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Native grade capture belongs to the owning server thread");
        var context=((CityWorldChunkGenerator)level.getChunkSource().getGenerator()).getContext(level);
        // External CitySites is the frozen policy already bound by the original
        // country/terrain owner. This lookup never plans or requests chunks.
        var site=context.citySites.siteAt(chunk.getMiddleBlockX(),chunk.getMiddleBlockZ());
        return site==null?java.util.OptionalInt.empty():java.util.OptionalInt.of(site.level());
    }
    @Override public int streetLevel(ServerLevel level,net.minecraft.world.level.ChunkPos chunk,int logicalNativeHeight){
        return captureStreetLevel(level,chunk).orElse(logicalNativeHeight);
    }
    private void bindSites(ServerLevel level,CitySitePlan plan,CityTerrainSurvey.Result terrain,RoadConstructionPlan roads){
        if(!plan.fingerprint().equals(CitySitePlan.of(terrain.seed(),terrain.countries()).fingerprint())||terrain.seed()!=level.getSeed())
            throw new IllegalArgumentException("Saved native geometry and original terrain decisions disagree");
        var sites=new ArrayList<CitySites.Site>();
        for(var decision:terrain.decisions())if(decision.admitted()){
            int grade=roads==null?RoadConstructionPlan.initialCityGrade(decision):roads.cityGrade(decision.countryId(),decision.cityId()).orElseThrow();
            int radius=(int)Math.floor(decision.radius()/1.12);
            sites.add(new CitySites.Site(decision.selectedX(),decision.selectedZ(),radius,grade,Math.max(1,Math.min(32,(int)Math.ceil(radius/80.0))),0,1));
        }
        ((CityWorldChunkGenerator)level.getChunkSource().getGenerator()).bindExternalCities(level,sites);
    }
    @Override public void bind(ServerLevel level,CitySitePlan plan,CityTerrainSurvey.Result terrain){
        if(!construction)bindSites(level,plan,terrain,null);
        // Full mode stays natively unplannable until the existing construction transaction solves final grades.
    }
    @Override public void bindInfrastructure(ServerLevel level){
        if(!construction)throw new IllegalStateException("The selected native codec did not request infrastructure");
        ConstructionBinding.bind(this,level);
    }
    /** Optional MTR-bearing types load only after the exact full runtime/codec admission. */
    private static final class ConstructionBinding {
        private static void bind(CountryAlignedCityWorld owner,ServerLevel level){
            var geometry=WorldCityServer.planFor(level).orElseThrow();var terrain=WorldCityServer.terrainFor(level).orElseThrow();
            var roads=com.huntersandgates.transport.roads.RoadConstructionServer.planFor(level).orElseThrow();
            var facilities=com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(level).orElseThrow();
            var rail=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElseThrow();
            owner.bindSites(level,geometry,terrain,roads);
            String text=owner.policy()+"\n"+geometry.fingerprint()+"\n"+roads.fingerprint()+"\n"+facilities.fingerprint()+"\n"+rail.fingerprint();
            try{
                String fingerprint=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                ((CityWorldChunkGenerator)level.getChunkSource().getGenerator()).bindExternalConstruction(level,new Mask(fingerprint,roads,facilities,rail));
            }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        }
        /** No world or mutable actor/service/completion state is captured by planning workers. */
        private record Mask(String fingerprint,RoadConstructionPlan roads,InfrastructurePlan facilities,RailInfrastructurePlan rail) implements ExternalConstructionMask {
            @Override public boolean blocksBuildings(int x,int z){return roads.reservesChunk(x,z)||facilities.reservesChunk(x,z)||rail.reservesChunk(x,z);}
            @Override public boolean blocksRoads(int x,int z){return !roads.reservesChunk(x,z)||facilities.reservesChunk(x,z);}
            @Override public boolean forcedRoad(int x,int z){return roads.reservesChunk(x,z)&&!facilities.reservesChunk(x,z);}
        }
    }
}
