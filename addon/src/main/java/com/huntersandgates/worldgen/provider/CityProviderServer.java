package com.huntersandgates.worldgen.provider;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import java.nio.file.Files;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Persists only explicit native generator selection; does not activate incomplete city services. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityProviderServer {
    public static final String CHECKPOINT=CityProviderSavedData.NAME;
    private static final Map<ServerLevel,CityProviderBinding> ACTIVE=new ConcurrentHashMap<>();
    private CityProviderServer(){}
    public static Optional<CityProviderBinding> bindingFor(ServerLevel level){return Optional.ofNullable(ACTIVE.get(level));}
    // Bind after city geometry, before the full coordinator durably saves its activation.
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void loaded(LevelEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level)||!Level.OVERWORLD.equals(level.dimension()))return;
        CountryServer.requireThread(level.getServer());ACTIVE.remove(level);
        var factory=new SavedData.Factory<CityProviderSavedData>(CityProviderSavedData::unreadable,CityProviderSavedData::load,null);
        var saved=level.getDataStorage().get(factory,CityProviderSavedData.NAME);
        var data=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        boolean exists=Files.exists(data.resolve(CityProviderSavedData.NAME+".dat"))||Files.exists(data.resolve(CityProviderSavedData.NAME+".dat_old"));
        var provider=CityGenerationProviders.forWorld(level);
        if((saved==null&&exists)||(saved!=null&&saved.binding==null))
            throw new IllegalStateException("Saved city provider data is unreadable. Original data is preserved; generation cannot fall back.");
        if(saved!=null&&provider.isEmpty())
            throw new IllegalStateException("This save requires its recorded city provider. No replacement generator is admitted.");
        if(provider.isEmpty())return;
        var selected=provider.orElseThrow();
        var binding=new CityProviderBinding(selected.id().toString(),selected.version(),level.getSeed(),level.dimension().location().toString(),selected.configurationHash(level));
        if(saved!=null)saved.binding.requireSame(binding);
        else {
            // Existing third-party worlds are not silently adopted or rewritten.
            for(String legacy:new String[]{com.huntersandgates.worldgen.WorldCitySavedData.NAME,com.huntersandgates.city.infrastructure.ModernWorldSavedData.NAME})
                if(Files.exists(data.resolve(legacy+".dat"))||Files.exists(data.resolve(legacy+".dat_old")))throw new IllegalStateException("Existing modern geography cannot be rebound to a different generator");
            if(((ServerLevelData)level.getLevelData()).isInitialized())return;
            level.getDataStorage().set(CityProviderSavedData.NAME,CityProviderSavedData.create(binding));
        }
        ACTIVE.put(level,binding);
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)ACTIVE.remove(level);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(level->level.getServer()==event.getServer());}
}
