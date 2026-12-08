package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.provider.CityPlanningIntegration;
import java.util.ArrayList;
import java.util.Optional;
import me.daddychurchill.CityWorld.worldgen.CitySites;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Compiled only with the separately verified GPL civilization profile. No copied generator/storage owner. */
@EventBusSubscriber(modid="huntersgates_city_provider",bus=EventBusSubscriber.Bus.MOD)
public final class CountryAlignedCityWorld implements CityPlanningIntegration {
    private static final String POLICY="huntersgates:country-aligned-cityworld/v1/native-7.3.1+hg.civilization.1";
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event){
        event.enqueueWork(()->CityWorldProvider.installPlanningAdapter(level->
                level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator city && city.externalCities()
                ? Optional.of(new CountryAlignedCityWorld()) : Optional.empty()));
    }
    @Override public String policy(){return POLICY;}
    @Override public HeightSource captureRawTerrain(ServerLevel level){
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        if(!generator.externalCities())throw new IllegalStateException("Explicit country-aligned native codec is required");
        var random=level.getChunkSource().randomState();
        var height=LevelHeightAccessor.create(level.getMinBuildHeight(),level.getHeight());
        return (x,z,type)->generator.getBaseHeight(x,z,type,height,random);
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
    @Override public void bind(ServerLevel level,CitySitePlan plan,CityTerrainSurvey.Result terrain){
        if(!plan.fingerprint().equals(CitySitePlan.of(terrain.seed(),terrain.countries()).fingerprint()) || terrain.seed()!=level.getSeed())
            throw new IllegalArgumentException("Saved native geometry and terrain decisions disagree");
        var sites=new ArrayList<CitySites.Site>();
        for(var decision:terrain.decisions())if(decision.admitted()){
            int grade=com.huntersandgates.transport.roads.RoadConstructionPlan.initialCityGrade(decision);
            // The native edge wanders by at most 12%; its entire core must fit the HG approved footprint.
            int radius=(int)Math.floor(decision.radius()/1.12);
            sites.add(new CitySites.Site(decision.selectedX(),decision.selectedZ(),radius,grade,
                    Math.max(1,Math.min(32,(int)Math.ceil(radius/80.0))),0,1));
        }
        ((CityWorldChunkGenerator)level.getChunkSource().getGenerator()).bindExternalCities(level,sites);
    }
}
