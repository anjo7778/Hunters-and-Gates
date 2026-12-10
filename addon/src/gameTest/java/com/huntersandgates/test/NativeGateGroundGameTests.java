package com.huntersandgates.test;

import java.lang.reflect.InvocationTargetException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Calls the actual pinned private dungeon probe, not a replacement algorithm.
 * This component diagnostic never replaces the original integration journeys. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeGateGroundGameTests {
    private static boolean nativeStandable(ServerLevel level,BlockPos pos){
        try{
            var method=Class.forName("fr.saruki.slrdungeons.dungeon.GateSeeding")
                    .getDeclaredMethod("standable",ServerLevel.class,BlockPos.class);
            method.setAccessible(true);return (boolean)method.invoke(null,level,pos);
        }catch(InvocationTargetException failure){throw new AssertionError("Actual native ground probe failed",failure.getCause());}
        catch(ReflectiveOperationException failure){throw new AssertionError("Pinned native ground probe signature changed",failure);}
    }
    @GameTest(template="formation_arena",timeoutTicks=200)
    public static void nativeGateBottomProbeKeepsColdChunkUnloaded(GameTestHelper h){
        var level=h.getLevel();var origin=h.absolutePos(BlockPos.ZERO);
        var cold=new BlockPos(2_000_000+origin.getX(),level.getMinBuildHeight(),-2_000_000+origin.getZ());
        int x=cold.getX()>>4,z=cold.getZ()>>4;
        h.assertTrue(level.getChunkSource().getChunkNow(x,z)==null,"Actual disposable probe starts in an unloaded native chunk");
        h.assertTrue(!nativeStandable(level,cold),"Native bottom-height candidate has no possible solid floor below the dimension");
        h.assertTrue(level.getChunkSource().getChunkNow(x,z)==null,
                "Rejecting impossible ground must not synchronously generate a cold full chunk");
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80)
    public static void nativeGateValidGroundStillUsesOriginalTerrainRules(GameTestHelper h){
        var feet=new BlockPos(3,3,3);h.setBlock(feet.below(),Blocks.STONE);
        h.setBlock(feet,Blocks.AIR);h.setBlock(feet.above(),Blocks.AIR);h.setBlock(feet.above(2),Blocks.AIR);
        h.assertTrue(nativeStandable(h.getLevel(),h.absolutePos(feet)),"Real loaded solid floor and clear native headroom remain eligible");
        h.setBlock(feet,Blocks.WATER);
        h.assertTrue(!nativeStandable(h.getLevel(),h.absolutePos(feet)),"Actual native fluid rejection remains intact");
        h.setBlock(feet,Blocks.AIR);h.setBlock(feet.above(),Blocks.STONE);
        h.assertTrue(!nativeStandable(h.getLevel(),h.absolutePos(feet)),"Actual native obstruction rejection remains intact");
        h.succeed();
    }
}
