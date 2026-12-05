package com.huntersandgates.test.city;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Read-only normal-server startup witness. Never installed in a user instance. */
@Mod(value=CityPlayerPackageSmoke.ID,dist=Dist.DEDICATED_SERVER)
@EventBusSubscriber(modid=CityPlayerPackageSmoke.ID,value=Dist.DEDICATED_SERVER)
public final class CityPlayerPackageSmoke {
    public static final String ID="huntersgates_city_package_smoke";
    public CityPlayerPackageSmoke(){}
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.playerPackageSmoke"))return;
        var server=event.getServer();var result=new LinkedHashMap<String,Object>();
        result.put("schema",1);result.put("source",System.getProperty("huntersgates.playerPackageSource","missing"));
        result.put("scope","Actual normal-server opening of an isolated copy with immutable player runtime and ordinary resource JAR; not transport/NPC/full-world acceptance.");
        try{
            if(!server.isDedicatedServer()||!Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-player-package-smoke.marker")))
                throw new IllegalStateException("A fresh marked dedicated smoke copy is required");
            if(!ModList.get().isLoaded("huntersgates_city_preview")||!ModList.get().isLoaded("cityworld")||!ModList.get().isLoaded("roads")||!ModList.get().isLoaded("tellus"))
                throw new IllegalStateException("The real player resource and terrain mods must be discovered");
            var level=server.overworld();var provider=CityGenerationProviders.forWorld(level).orElseThrow();
            var binding=CityProviderServer.bindingFor(level).orElseThrow();
            binding.requireSame(new CityProviderBinding(provider.id().toString(),provider.version(),level.getSeed(),level.dimension().location().toString(),provider.configurationHash(level)));
            String expectedVersion=System.getProperty("huntersgates.playerPackageExpectedProviderVersion","");
            boolean healthy=CountryServer.data(server).healthy();
            boolean selectedVersion=expectedVersion.isEmpty()?provider.version().contains("hg.terrain.1"):
                    expectedVersion.equals("7.3.1+hg.civilization.2/adapter-5-architecture-3-roads-2.0.0")&&provider.version().equals(expectedVersion);
            result.put("actual_provider_version",provider.version());result.put("expected_provider_version",expectedVersion);
            result.put("actual_seed",level.getSeed());result.put("saved_country_healthy",healthy);
            if(level.getSeed()!=9||!selectedVersion||!healthy)
                throw new IllegalStateException("The actual player world lost its selected terrain or saved geography");
            var origin=provider.countryOrigin(level).orElseThrow();var spawn=level.getSharedSpawnPos();
            var country=CountryServer.data(server).state().config();
            if(origin.x()!=spawn.getX()||origin.z()!=spawn.getZ()||origin.x()!=country.originX()||origin.z()!=country.originZ())
                throw new IllegalStateException("Native spawn and saved country origin changed");
            result.put("status","PASSED");result.put("native_resource_mod_discovered",true);result.put("binding",binding.toString());
            result.put("spawn",List.of(spawn.getX(),spawn.getY(),spawn.getZ()));
        }catch(Throwable failure){result.put("status","FAILED");result.put("error",failure.toString());}
        try{Files.writeString(FMLPaths.GAMEDIR.get().resolve("player-package-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
        catch(Exception failure){throw new IllegalStateException("Cannot retain normal player-package startup evidence",failure);}
        finally{server.halt(false);}
    }
}
