package com.huntersandgates.worldgen;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CityProviderShutdownPolicyTest {
    private static final String PREFIX="com.huntersandgates.worldgen.lostcities.mixin.";
    @Test void unreviewedOrMissingProvidersCannotEnableVanillaHooks(){
        for(String version:new String[]{null,"7.3.2","7.3.1+unknown","8.0.0"})
            assertFalse(CityGenerationHookPolicy.providerLifecycle(version,"net.minecraft.server.level.ChunkMap",PREFIX+"ChunkMapCityGenerationMixin"));
    }
    @Test void reviewedProvidersCannotEnableForeignOrMismatchedMixins(){
        for(String version:new String[]{"7.3.1","7.3.1+hg.terrain.1","7.3.1+hg.civilization.1"}){
            assertTrue(CityGenerationHookPolicy.providerLifecycle(version,"net.minecraft.server.level.ChunkMap",PREFIX+"ChunkMapCityGenerationMixin"));
            assertTrue(CityGenerationHookPolicy.providerLifecycle(version,"net.minecraft.server.level.ServerChunkCache",PREFIX+"ServerChunkCacheCityGenerationMixin"));
            assertTrue(CityGenerationHookPolicy.providerLifecycle(version,"net.minecraft.server.MinecraftServer",PREFIX+"MinecraftServerCityCleanupMixin"));
            assertFalse(CityGenerationHookPolicy.providerLifecycle(version,"mcjty.lostcities.worldgen.lost.City",PREFIX+"CityFactorMixin"));
            assertFalse(CityGenerationHookPolicy.providerLifecycle(version,"net.minecraft.server.level.ChunkMap",PREFIX+"MinecraftServerCityCleanupMixin"));
        }
    }
    @Test void unlimitedNativeBudgetYieldsWithoutCompletingOrDiscardingQueuedWork(){
        var calls=new AtomicInteger();
        var pass=CityGenerationNativeBudget.limit(()->{calls.incrementAndGet();return true;},512);
        for(int i=0;i<512;i++)assertTrue(pass.getAsBoolean());
        for(int i=0;i<10;i++)assertFalse(pass.getAsBoolean());
        assertEquals(512,calls.get());
        assertTrue(CityGenerationNativeBudget.limit(()->true,512).getAsBoolean());
    }
    @Test void secondaryProviderShutdownIsAllowedWithoutAdoptingUnrelatedGenerators(){
        assertTrue(CityGenerationHookPolicy.providerShutdown("huntersgates:cityworld","7.3.1/adapter-3-architecture-1-roads-2.0.0"));
        assertTrue(CityGenerationHookPolicy.providerShutdown("huntersgates:cityworld","7.3.1+hg.terrain.1/adapter-2-roads-2.0.0"));
        assertTrue(CityGenerationHookPolicy.providerShutdown("huntersgates:cityworld","7.3.1+hg.civilization.1/adapter-2-roads-2.0.0"));
        assertFalse(CityGenerationHookPolicy.providerShutdown("other:cityworld","7.3.1/adapter-3"));
        assertFalse(CityGenerationHookPolicy.providerShutdown("huntersgates:cityworld","7.3.2/adapter-3"));
        assertFalse(CityGenerationHookPolicy.providerShutdown("huntersgates:cityworld",null));
    }
    @Test void nativeEarlyStopIsPreserved(){
        var calls=new AtomicInteger();
        var pass=CityGenerationNativeBudget.limit(()->calls.incrementAndGet()<2,512);
        assertTrue(pass.getAsBoolean());assertFalse(pass.getAsBoolean());
        assertEquals(2,calls.get());
        assertThrows(IllegalArgumentException.class,()->CityGenerationNativeBudget.limit(()->true,0));
    }
}
