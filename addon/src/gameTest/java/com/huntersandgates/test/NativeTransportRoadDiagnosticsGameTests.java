package com.huntersandgates.test;

import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The actual production diagnostic sampler reads real native chunks. It must
 * retain loaded obstacle facts without creating the next road chunk merely
 * because an observer asks why a chauffeur stopped. This is not a journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportRoadDiagnosticsGameTests {
    @GameTest(template="empty",timeoutTicks=200,batch="huntersgates_native_road_diagnostics")
    public static void actualRoadDiagnosticRetainsLoadedObstacleWithoutLoadingAbsentTargetChunk(GameTestHelper helper) throws Throwable {
        var level=helper.getLevel();var position=new ChunkPos(93100,93100);
        var absent=new ChunkPos(position.x+1,position.z);int y=200;
        var source=level.getChunk(position.x,position.z);
        var obstacle=new BlockPos(position.getMaxBlockX(),y,position.getMiddleBlockZ());
        var original=source.getBlockState(obstacle);
        var forced=java.util.Set.copyOf(level.getForcedChunks());
        var box=new AABB(obstacle.getX()-.25,y,obstacle.getZ(),obstacle.getX()+2.25,y+2,obstacle.getZ()+1);
        // Resolve only this signature. Class.getDeclaredMethod also resolves unrelated
        // optional Society signatures on RoadTrafficServer when Society is absent.
        var sampler=MethodHandles.privateLookupIn(RoadTrafficServer.class,MethodHandles.lookup())
                .findStatic(RoadTrafficServer.class,"blockDiagnostics",MethodType.methodType(Map.class,ServerLevel.class,AABB.class));
        try {
            source.setBlockState(obstacle,Blocks.STONE.defaultBlockState(),false);
            helper.assertTrue(level.getChunkSource().getChunkNow(absent.x,absent.z)==null,
                    "The native regression begins with the adjacent target chunk actually absent");
            for(int attempt=0;attempt<3;attempt++){
                @SuppressWarnings("unchecked") var diagnostic=(Map<String,String>)sampler.invokeExact(level,box);
                helper.assertTrue(level.getChunkSource().getChunkNow(absent.x,absent.z)==null,
                        "Reading actual road diagnostics must not load the absent target chunk");
                helper.assertTrue(diagnostic.getOrDefault("rigidBoxBlocks","").contains(obstacle.toShortString()+"=Block{minecraft:stone}"),
                        "Loaded native stone collision facts remain available despite the missing adjacent chunk");
                helper.assertTrue("false".equals(diagnostic.get("rigidBoxBlocksAvailable"))
                                &&diagnostic.getOrDefault("rigidBoxUnloadedChunks","").contains(absent.x+","+absent.z),
                        "A partial diagnostic explicitly reports the missing native target chunk instead of implying clear space");
                helper.assertTrue(source.getBlockState(obstacle).is(Blocks.STONE)
                                &&level.getChunkSource().getChunkNow(position.x,position.z)==source
                                &&java.util.Set.copyOf(level.getForcedChunks()).equals(forced),
                        "The observer preserves the exact loaded chunk, obstacle and existing forced-chunk ownership");
            }
            var loadedBox=new AABB(obstacle.getX()-.25,y,obstacle.getZ(),obstacle.getX()+.75,y+2,obstacle.getZ()+1);
            @SuppressWarnings("unchecked") var complete=(Map<String,String>)sampler.invokeExact(level,loadedBox);
            helper.assertTrue("true".equals(complete.get("rigidBoxBlocksAvailable"))
                            &&"[]".equals(complete.get("rigidBoxUnloadedChunks"))
                            &&complete.getOrDefault("rigidBoxBlocks","").contains("minecraft:stone"),
                    "Fully loaded native observations retain their ordinary collision diagnostics");
            helper.assertTrue(level.getChunkSource().getChunkNow(absent.x,absent.z)==null,
                    "The loaded control also leaves the next chunk absent");
            System.out.println("HG_ROAD_DIAGNOSTIC_NO_LOAD_PASSED loaded="+position+" absent="+absent+" repeated=3 loaded_control="+complete);
            helper.succeed();
        } finally {
            source.setBlockState(obstacle,original,false);
        }
    }
}
