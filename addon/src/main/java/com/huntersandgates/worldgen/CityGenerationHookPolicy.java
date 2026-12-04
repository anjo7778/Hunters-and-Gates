package com.huntersandgates.worldgen;

/** Only reviewed provider versions may reuse the existing vanilla lifecycle hooks. */
public final class CityGenerationHookPolicy {
    private static final String PREFIX="com.huntersandgates.worldgen.lostcities.mixin.";
    private CityGenerationHookPolicy(){}
    public static boolean providerShutdown(String id,String version){
        return "huntersgates:cityworld".equals(id)&&version!=null
                &&(version.startsWith("7.3.1/")||version.startsWith("7.3.1+hg.terrain.1/")||version.startsWith("7.3.1+hg.civilization.1/")||version.startsWith("7.3.1+hg.civilization.2/"));
    }
    public static boolean providerLifecycle(String version,String target,String mixin){
        if(!"7.3.1".equals(version)&&!"7.3.1+hg.terrain.1".equals(version)&&!"7.3.1+hg.civilization.1".equals(version)&&!"7.3.1+hg.civilization.2".equals(version))return false;
        return switch(target){
            case "net.minecraft.server.level.ChunkMap" -> (PREFIX+"ChunkMapCityGenerationMixin").equals(mixin);
            case "net.minecraft.server.level.ServerChunkCache" -> (PREFIX+"ServerChunkCacheCityGenerationMixin").equals(mixin);
            case "net.minecraft.server.MinecraftServer" -> (PREFIX+"MinecraftServerCityCleanupMixin").equals(mixin);
            case "net.minecraft.server.level.GenerationChunkHolder" -> "7.3.1+hg.civilization.2".equals(version)
                    &&(PREFIX+"GenerationChunkHolderCityGenerationMixin").equals(mixin);
            default -> false;
        };
    }
}
