package com.huntersandgates.worldgen.provider;

import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** Optional native geometry adapter. HG's existing country/survey owner retains every saved decision. */
public interface CityPlanningIntegration {
    /** Stable native implementation and policy identity, saved alongside the original terrain decisions. */
    String policy();
    /** Explicit fresh-world country geometry, through the existing saved country owner. Empty preserves legacy generation. */
    default java.util.Optional<java.util.List<com.huntersandgates.country.CountryModel.Country>> initialCountries(ServerLevel level,long seed,com.huntersandgates.country.CountryConfig config){return java.util.Optional.empty();}
    /** Captures detached generator/random/height inputs; must never retain a world or request chunks. */
    HeightSource captureRawTerrain(ServerLevel level);
    /** Original unmodified terrain block columns. Height-only/metadata adapters do not admit water corridors. */
    default java.util.Optional<ColumnSource> captureRawColumns(ServerLevel level){return java.util.Optional.empty();}
    @FunctionalInterface interface ColumnSource {
        net.minecraft.world.level.NoiseColumn column(int x,int z);
    }
    /** Installs only the validated, saved HG geometry before any native planning or loaded chunks. */
    void bind(ServerLevel level, CitySitePlan plan, CityTerrainSurvey.Result terrain);
    /** Only an explicit full native codec can opt into the existing infrastructure transaction. */
    default boolean fullInfrastructure(ServerLevel level){return false;}
    /** Explicit construction material policy; existing providers retain their original concrete roads. */
    default com.huntersandgates.transport.roads.RoadSurfacePalette roadSurfacePalette(ServerLevel level){
        return com.huntersandgates.transport.roads.RoadSurfacePalette.legacy();
    }
    /** Pure final geometry from the existing construction owners, before any native lot is planned. */
    default void bindInfrastructure(ServerLevel level){throw new IllegalStateException("Native construction integration is unsupported");}
    /** Actual shifted native grade, never an unshifted logical lot height. */
    default int streetLevel(ServerLevel level,net.minecraft.world.level.ChunkPos chunk,int logicalNativeHeight){return logicalNativeHeight;}
    @FunctionalInterface interface HeightSource {
        int firstFreeY(int x,int z,Heightmap.Types type);
        default CityTerrainSurvey.Heights pair(int x,int z){
            return new CityTerrainSurvey.Heights(firstFreeY(x,z,Heightmap.Types.OCEAN_FLOOR_WG),firstFreeY(x,z,Heightmap.Types.WORLD_SURFACE_WG));
        }
        /** Opt-in only for detached, immutable inputs whose original native column API supports concurrent calls. */
        default boolean supportsParallelPairs(){return false;}
        default int baseHeightCallsPerPair(){return 2;}
        default int nativeColumnCallsPerPair(){return 0;}
    }
}
