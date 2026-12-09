package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource;
import com.huntersandgates.cityprovider.mixin.TellusColumnModeAccess;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/** One original native column for both survey heights. No world/chunks, approximate height or cross-world cache. */
public final class PairedTellusTerrain implements HeightSource {
    private final EarthChunkGenerator terrain;private final LevelHeightAccessor height;private final RandomState random;
    public PairedTellusTerrain(EarthChunkGenerator terrain,LevelHeightAccessor height,RandomState random){this.terrain=terrain;this.height=height;this.random=random;}
    private boolean fast(){return ((TellusColumnModeAccess)(Object)terrain).hg$isFastSpawnMode();}
    @Override public int firstFreeY(int x,int z,Heightmap.Types type){return terrain.getBaseHeight(x,z,type,height,random);}
    @Override public CityTerrainSurvey.Heights pair(int x,int z){
        // The native special spawn path deliberately does not describe its full column.
        // Preserve its original two answers while that path is active.
        if(fast())return HeightSource.super.pair(x,z);
        var column=terrain.getBaseColumn(x,z,height,random);int floor=height.getMinBuildHeight(),surface=floor;
        for(int y=height.getMaxBuildHeight()-1;y>=height.getMinBuildHeight();y--){
            var state=column.getBlock(y);
            if(surface==height.getMinBuildHeight()&&Heightmap.Types.WORLD_SURFACE_WG.isOpaque().test(state))surface=y+1;
            if(Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(state)){floor=y+1;break;}
        }
        return new CityTerrainSurvey.Heights(floor,surface);
    }
    @Override public int baseHeightCallsPerPair(){return fast()?2:0;}
    @Override public int nativeColumnCallsPerPair(){return fast()?0:1;}
}
