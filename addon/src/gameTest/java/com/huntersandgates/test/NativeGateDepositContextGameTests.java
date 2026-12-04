package com.huntersandgates.test;

import com.huntersandgates.equipment.NativeGateDepositContext;
import com.huntersandgates.equipment.NativeExpansionOutcrops;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeGateDepositContextGameTests {
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void repeatedNativeRoomDefinitionsKeepSeparatePlacedIdentity(GameTestHelper helper){
        var structure=ResourceLocation.parse("slrdungeons:demon_kingdom_vault");
        var min=helper.absolutePos(new BlockPos(1,2,1));
        var firstBounds=new DungeonInstanceSavedData.Bounds(min,min.offset(18,10,18));
        var next=min.offset(30,0,0);
        var nextBounds=new DungeonInstanceSavedData.Bounds(next,next.offset(18,10,18));
        var first=new DungeonInstanceSavedData.PlacedRoom("vault",structure,Rotation.NONE,firstBounds);
        var second=new DungeonInstanceSavedData.PlacedRoom("vault",structure,Rotation.CLOCKWISE_90,nextBounds);
        var sameBounds=new DungeonInstanceSavedData.PlacedRoom("different_definition",structure,Rotation.CLOCKWISE_180,firstBounds);
        var a=NativeExpansionOutcrops.placedRoomKey(first);var b=NativeExpansionOutcrops.placedRoomKey(second);
        helper.assertTrue(!a.equals(b)&&a.length()<=160&&b.length()<=160,
            "Repeated native definition is distinct at separate real placed bounds");
        helper.assertTrue(a.equals(NativeExpansionOutcrops.placedRoomKey(sameBounds)),
            "Identical placed bounds stay ambiguous even if template ID or rotation differs");
        helper.succeed();
    }

    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void exactNativeInstanceBoundsAndGenerationResultAuthorizeOnlyFreshCells(GameTestHelper helper){
        var level=helper.getLevel();long now=level.getGameTime();
        var registry=new DungeonInstanceSavedData();
        var id=UUID.randomUUID();
        var dungeon=ResourceLocation.parse("huntersgates:deposit_context_fixture");
        var created=registry.create(id,dungeon,level.dimension(),73L,25,now);
        helper.assertTrue(created.success()&&created.value()!=null,"Use actual native instance API");
        var instance=created.value();
        var base=helper.absolutePos(new BlockPos(1,2,1));
        var start=base.offset(0,1,0);var exit=base.offset(6,1,6);
        helper.assertTrue(instance.setPlayerStart(start)&&instance.setExit(exit),"Native entrance and exit");
        var bounds=new DungeonInstanceSavedData.Bounds(base,base.offset(6,3,6));
        helper.assertTrue(instance.addRoom("mine",ResourceLocation.parse("huntersgates:fixture_mine"),
            Rotation.NONE,bounds),"Native placed room record");
        var cells=new ArrayList<BlockPos>();
        for(int i=1;i<=6;i++)cells.add(base.offset(i,0,2));
        helper.assertTrue(NativeGateDepositContext.matches(instance,level.dimension(),now,base,cells),
            "Real native fresh room bounds accept explicitly approved cells");
        helper.assertTrue(!NativeGateDepositContext.matches(instance,level.dimension(),now+1,base,cells)
            &&!NativeGateDepositContext.matches(instance,Level.NETHER,now,base,cells),"Stale and foreign dimension denied");
        helper.assertTrue(!NativeGateDepositContext.matches(instance,level.dimension(),now,base,List.of(start))
            &&!NativeGateDepositContext.matches(instance,level.dimension(),now,base,List.of(exit)),"Entrance and exit preserved");
        helper.assertTrue(!NativeGateDepositContext.matches(instance,level.dimension(),now,base,List.of(base.offset(7,0,2))),
            "Outside native room denied");
        var result=new DungeonRuntimeGenerator.GenerationResult(true,
            DungeonRuntimeGenerator.GenerationFailure.NONE,"fixture",id,start,exit,Direction.NORTH,25,1,0,73L);
        helper.assertTrue(NativeGateDepositContext.matchesGeneration(instance,result),"Actual native result and instance identity agree");
        var forged=new DungeonRuntimeGenerator.GenerationResult(true,
            DungeonRuntimeGenerator.GenerationFailure.NONE,"fixture",id,start,exit,Direction.NORTH,25,1,0,74L);
        helper.assertTrue(!NativeGateDepositContext.matchesGeneration(instance,forged),"Mismatched generation seed denied");

        var connection=cells.getFirst();
        helper.assertTrue(instance.addCarvedConnection(new DungeonInstanceSavedData.Bounds(connection,connection)),
            "Native connection record");
        helper.assertTrue(!NativeGateDepositContext.matches(instance,level.dimension(),now,base,cells),"Carved connection protected");
        var encounter=instance.createEncounter("fixture",ResourceLocation.parse("huntersgates:fixture_pool"),false,1,25);
        helper.assertTrue(encounter.success()&&encounter.value()!=null,"Native encounter record");
        var marker=cells.get(1);
        helper.assertTrue(encounter.value().addMarker("fixture_marker","normal",marker),"Native encounter marker");
        helper.assertTrue(!NativeGateDepositContext.matches(instance,level.dimension(),now,base,List.of(marker)),
            "Native encounter marker cannot become ore");
        helper.assertTrue(instance.setCompleted(true),"Native completion state");
        helper.assertTrue(!NativeGateDepositContext.matches(instance,level.dimension(),now,base,List.of(cells.getLast()))
            &&!NativeGateDepositContext.matchesGeneration(instance,result),"Completed instance denied");
        helper.assertTrue(!NativeGateDepositContext.verify(level,UUID.randomUUID(),base,cells),"Nonexistent registry identity denied");
        helper.succeed();
    }
}
