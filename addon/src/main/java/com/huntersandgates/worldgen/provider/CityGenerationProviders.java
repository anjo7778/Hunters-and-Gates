package com.huntersandgates.worldgen.provider;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** Providers register at mod construction; selecting one never changes the world's actual generator. */
public final class CityGenerationProviders {
    private static final Map<ResourceLocation,CityGenerationProvider> PROVIDERS=new LinkedHashMap<>();
    private CityGenerationProviders(){}
    public static synchronized void register(CityGenerationProvider provider){
        if(provider==null||provider.id()==null||provider.version()==null||provider.version().isBlank())
            throw new IllegalArgumentException("Invalid city generation provider");
        if(PROVIDERS.putIfAbsent(provider.id(),provider)!=null)
            throw new IllegalStateException("A city generation provider cannot replace an existing registration: "+provider.id());
    }
    public static synchronized Optional<CityGenerationProvider> forWorld(ServerLevel level){
        CityGenerationProvider selected=null;
        for(var provider:PROVIDERS.values())if(provider.supports(level)){
            if(selected!=null)throw new IllegalStateException("Multiple city providers claim this world's generator");
            selected=provider;
        }
        return Optional.ofNullable(selected);
    }
}
