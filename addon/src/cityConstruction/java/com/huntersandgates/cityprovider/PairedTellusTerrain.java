package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.HybridStartupProfile;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/** One original native column for both survey heights. No world/chunks, approximate height or cross-world cache. */
public final class PairedTellusTerrain implements HeightSource {
    private final EarthChunkGenerator terrain;private final LevelHeightAccessor height;private final RandomState random;
    public PairedTellusTerrain(EarthChunkGenerator terrain,LevelHeightAccessor height,RandomState random){this.terrain=terrain;this.height=height;this.random=random;}
    @Override public int firstFreeY(int x,int z,Heightmap.Types type){
        if(!HybridStartupProfile.installed())
            return me.daddychurchill.CityWorld.worldgen.TellusTerrainBridge.baseHeight(terrain,x,z,type,height,random);
        return HybridStartupProfile.measure(HybridStartupProfile.Query.BRIDGE_HEIGHT,
                x,z,()->me.daddychurchill.CityWorld.worldgen.TellusTerrainBridge.baseHeight(terrain,x,z,type,height,random));
    }
    @Override public CityTerrainSurvey.Heights pair(int x,int z){
        // Match CityWorld's original Tellus bridge: early native height queries can be
        // spawn placeholders, whereas the public column contains actual terrain.
        me.daddychurchill.CityWorld.worldgen.TellusTerrainBridge.validate(terrain);
        var column=HybridStartupProfile.installed()
                ? HybridStartupProfile.measure(HybridStartupProfile.Query.PAIRED_COLUMN,
                        x,z,()->terrain.getBaseColumn(x,z,height,random))
                : terrain.getBaseColumn(x,z,height,random);
        int floor=height.getMinBuildHeight(),surface=floor;
        for(int y=height.getMaxBuildHeight()-1;y>=height.getMinBuildHeight();y--){
            var state=column.getBlock(y);
            if(surface==height.getMinBuildHeight()&&Heightmap.Types.WORLD_SURFACE_WG.isOpaque().test(state))surface=y+1;
            if(Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(state)){floor=y+1;break;}
        }
        return new CityTerrainSurvey.Heights(floor,surface);
    }
    @Override public boolean supportsParallelPairs(){return true;}
    @Override public int baseHeightCallsPerPair(){return 0;}
    @Override public int nativeColumnCallsPerPair(){return 1;}
}
