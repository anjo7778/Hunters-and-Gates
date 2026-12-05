package com.huntersandgates.test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeDungeonPositionGameTests {
    @GameTest(template = "empty", batch = "native_dungeon_positions", timeoutTicks = 40)
    public static void originalDungeonPositionReaderRetainsWrittenArraysAndRejectsMalformedCoordinates(GameTestHelper helper) throws Exception {
        var budgetType = Class.forName("net.solocraft.dungeon.runtime.DungeonInstanceSavedData$LoadBudget");
        Constructor<?> constructor = budgetType.getDeclaredConstructor(); constructor.setAccessible(true);
        Method read = DungeonInstanceSavedData.class.getDeclaredMethod("readPosition", CompoundTag.class, String.class, budgetType);
        read.setAccessible(true);
        Field sanitized = budgetType.getDeclaredField("sanitized"); sanitized.setAccessible(true);
        for (var position : new BlockPos[] {new BlockPos(24_000, 80, 24_000), BlockPos.ZERO,
                new BlockPos(30_000_000, 4_096, -30_000_000), new BlockPos(-30_000_000, -4_096, 30_000_000)}) {
            var input = new CompoundTag(); input.put("position", NbtUtils.writeBlockPos(position));
            var before = input.copy(); Object budget = constructor.newInstance();
            helper.assertTrue(input.contains("position", Tag.TAG_INT_ARRAY)
                            && position.equals(read.invoke(null, input, "position", budget))
                            && !sanitized.getBoolean(budget) && input.equals(before),
                    "The actual original reader retains its writer's exact legal position without rewriting source NBT");
        }
        for (int[] coordinates : new int[][] {{1, 2}, {1, 2, 3, 4}, {30_000_001, 0, 0},
                {0, 0, -30_000_001}, {0, 4_097, 0}, {0, -4_097, 0}}) {
            var input = new CompoundTag(); input.putIntArray("position", coordinates);
            var before = input.copy(); Object budget = constructor.newInstance();
            helper.assertTrue(read.invoke(null, input, "position", budget) == null
                            && sanitized.getBoolean(budget) && input.equals(before),
                    "Original array-length and world-coordinate checks still reject and mark malformed native data");
        }
        for (var wrong : new Tag[] {new CompoundTag(), net.minecraft.nbt.StringTag.valueOf("24000,80,24000")}) {
            var input = new CompoundTag(); input.put("position", wrong);
            var before = input.copy();
            helper.assertTrue(read.invoke(null, input, "position", constructor.newInstance()) == null && input.equals(before),
                    "Foreign position types remain unaccepted and untouched");
        }
        helper.assertTrue(read.invoke(null, new CompoundTag(), "position", constructor.newInstance()) == null,
                "An absent optional native position stays absent");
        helper.succeed();
    }

    private NativeDungeonPositionGameTests() {}
}
