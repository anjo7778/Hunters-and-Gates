package com.huntersandgates.test;

import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterSocietyState.Region;
import com.huntersandgates.monster.MonsterSocietyState.Species;
import java.util.Arrays;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native SavedData adapter coverage without seeding the live test world's ecology. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MonsterSocietyGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPreservesPendingBorderWork(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        var west = new Region(0, 0);
        var east = new Region(1, 0);
        var state = new MonsterSocietyState(seed, 0);
        state.found(west, Species.FUNGAL, 0);
        state.found(east, Species.UNDEAD, 0);
        while (state.completedDay() < 6) state.advance(6, 32);
        state.advance(7, 1);
        helper.assertTrue(state.summary().pending(), "A partial day is present");
        var registries = helper.getLevel().registryAccess();
        var saved = new MonsterSocietySavedData(state);
        var encoded = saved.save(new CompoundTag(), registries);
        var restored = MonsterSocietySavedData.load(encoded, registries);
        helper.assertTrue(restored.healthy(seed) && !restored.healthy(seed ^ 1L), "Only the matching world seed is admitted");
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Native NBT preserves the exact cursor");
        while (state.completedDay() < 14) state.advance(14, 32);
        while (restored.state().completedDay() < 14) restored.state().advance(14, 1);
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Resumed work cannot duplicate border contacts");
        helper.assertTrue(restored.state().strategy(west).orElseThrow().contacts() > 0, "Actual simulated border encounters are retained");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPersistsExceptionalGuardIdentity(GameTestHelper helper) {
        var state = new MonsterSocietyState(0, 0);
        state.found(new Region(0, 0), Species.INSECTOID, 0);
        while (state.completedDay() < 120) state.advance(120, 32);
        helper.assertTrue(state.livingElites() > 0, "Seeded mature ecology develops an exceptional guard");
        var registries = helper.getLevel().registryAccess();
        var encoded = new MonsterSocietySavedData(state).save(new CompoundTag(), registries);
        var restored = MonsterSocietySavedData.load(encoded, registries);
        helper.assertTrue(restored.healthy(0), "Schema 3 native NBT is admitted");
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Exceptional identities and assignments survive native save/load");
        for (var colony : restored.state().colonies()) {
            helper.assertTrue(restored.state().castes(colony.region()).total() == colony.guards(), "Specialized guards are not an extra population");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPreservesUnreadableSavedData(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var corrupt = new CompoundTag();
        corrupt.putInt("schema", 1);
        corrupt.putByteArray("state", new byte[] {0, 0, 0, 127});
        var original = corrupt.copy();
        var restored = MonsterSocietySavedData.load(corrupt, registries);
        helper.assertTrue(!restored.healthy(helper.getLevel().getSeed()), "Unknown inner schema is read-only");
        helper.assertTrue(original.equals(restored.save(new CompoundTag(), registries)), "Invalid original bytes are retained");
        boolean denied = false;
        try { restored.state(); } catch (IllegalStateException expected) { denied = true; }
        helper.assertTrue(denied, "Quarantined data cannot enter the scheduler");
        helper.succeed();
    }
}
