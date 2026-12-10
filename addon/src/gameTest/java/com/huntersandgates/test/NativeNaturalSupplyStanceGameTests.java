package com.huntersandgates.test;

import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored geometry control only: no original resource census, worker,
 * inventory, production, wage or generated-mine acceptance is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeNaturalSupplyStanceGameTests {
    private NativeNaturalSupplyStanceGameTests(){}
    @GameTest(template="empty",batch="huntersgates_natural_stance",timeoutTicks=100)
    public static void naturalSupplyDefersBuriedCellsAndRejectsUnsafeExposedStances(GameTestHelper h)throws Exception{
        var level=h.getLevel();var target=h.absolutePos(new BlockPos(4,4,4));
        var before=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=-2;y<=3;y++){
            var at=target.offset(x,y,z);
            h.assertTrue(level.hasChunkAt(at),"The entire declared control stays inside already loaded fixture chunks");
            before.put(at,level.getBlockState(at));
        }
        try{
        for(var at:before.keySet())level.setBlock(at,Blocks.STONE.defaultBlockState(),18);
        h.assertTrue(approaches(level,target,target).isEmpty(),
                "A completely enclosed witnessed cell cannot be selected as an accessible natural worksite");
        var feet=target.east().above();
        level.setBlock(target.above(),Blocks.AIR.defaultBlockState(),18);
        level.setBlock(target.above(2),Blocks.AIR.defaultBlockState(),18);
        for(int y=0;y<=2;y++)level.setBlock(feet.above(y),Blocks.AIR.defaultBlockState(),18);
        h.assertTrue(approaches(level,target,target).equals(List.of(feet)),
                "One real clear supported stance and unobstructed native ray reveal exactly the exposed worksite");
        level.setBlock(feet.above(),Blocks.STONE.defaultBlockState(),18);
        h.assertTrue(approaches(level,target,target).isEmpty(),"Actual headroom obstruction defers extraction");
        level.setBlock(feet.above(),Blocks.AIR.defaultBlockState(),18);
        level.setBlock(feet.below(),Blocks.WATER.defaultBlockState(),18);
        h.assertTrue(approaches(level,target,target).isEmpty(),"Fluid in place of real support cannot become a work stance");
        level.setBlock(feet.below(),Blocks.STONE.defaultBlockState(),18);
        h.assertTrue(approaches(level,target.offset(100,0,0),target).isEmpty(),
                "Even an exposed native stance remains inside the existing supplier range");
        h.assertTrue(level.getBlockState(target).is(Blocks.STONE),"Geometry observation never mines or credits the target");
        }finally{before.forEach((at,state)->level.setBlock(at,state,18));}
        h.succeed();
    }
    private static List<?> approaches(ServerLevel level,BlockPos origin,BlockPos target)throws Exception{
        Method method=Class.forName("com.huntersandgates.citylife.MunicipalNaturalSupply")
                .getDeclaredMethod("approaches",ServerLevel.class,BlockPos.class,BlockPos.class,Villager.class);
        method.setAccessible(true);return (List<?>)method.invoke(null,level,origin,target,null);
    }
}
