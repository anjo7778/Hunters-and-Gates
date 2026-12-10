package com.huntersandgates.test;

import com.huntersandgates.equipment.NativeDungeonFootprint;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeDungeonFootprintGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void originalRoomAndCarvedCorridorExcludeReservedAndForeignSpace(GameTestHelper helper) {
        var registry=new DungeonInstanceSavedData();
        var dungeon=ResourceLocation.parse("slrdungeons:the_absolute_being");
        var a=registry.create(UUID.randomUUID(),dungeon,helper.getLevel().dimension(),1L,1,0).value();
        var b=registry.create(UUID.randomUUID(),dungeon,helper.getLevel().dimension(),2L,1,0).value();
        var origin=helper.absolutePos(new BlockPos(1,2,1));
        var room=new DungeonInstanceSavedData.Bounds(origin,origin.offset(5,4,5));
        var corridor=new DungeonInstanceSavedData.Bounds(origin.offset(6,0,1),origin.offset(12,3,3));
        var reserved=new DungeonInstanceSavedData.Bounds(origin.offset(13,0,0),origin.offset(20,4,5));
        helper.assertTrue(a.addRoom("room",dungeon,Rotation.NONE,room) && a.addCarvedConnection(corridor)
                        && a.addOccupiedVolume(reserved) && b.addCarvedConnection(reserved),
                "Only actual native API records supply the test's room, carved connector and separate reserved volume");
        helper.assertTrue(NativeDungeonFootprint.contains(a,origin) && NativeDungeonFootprint.contains(a,corridor.min())
                        && NativeDungeonFootprint.contains(a,corridor.max()),
                "The original native room and both connector boundaries remain in one instance footprint");
        helper.assertTrue(!NativeDungeonFootprint.contains(a,reserved.min())
                        && NativeDungeonFootprint.contains(b,reserved.min())
                        && !NativeDungeonFootprint.contains(a,corridor.max().above())
                        && !NativeDungeonFootprint.contains(a,origin.offset(7,0,5))
                        && !NativeDungeonFootprint.contains(null,origin) && !NativeDungeonFootprint.contains(a,null),
                "Reserved space, another instance, the connector's exterior and absent identities do not become native membership");
        helper.assertTrue(NativeDungeonFootprint.containsColumn(a,corridor.min().below(10))
                        && !NativeDungeonFootprint.contains(a,corridor.min().below(10)),
                "The route's column hint never grants an actual position outside the original three-dimensional bounds");
        helper.succeed();
    }
}
