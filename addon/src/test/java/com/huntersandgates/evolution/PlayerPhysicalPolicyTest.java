package com.huntersandgates.evolution;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PlayerPhysicalPolicyTest {
    @Test void oldConstructorsAndDefaultSaveNeverAdoptPhysicalContinuation() {
        for (var old : List.of(EvolutionPolicy.disabled(), new EvolutionPolicy(1, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true, true, true, true)))
            assertFalse(old.playerPhysical());
        var original = new EvolutionPolicyData().save(new CompoundTag(), null);
        assertEquals(2, original.getInt("schema")); assertFalse(original.contains("player_physical"));
        assertEquals(original, EvolutionPolicyData.load(original, null).save(new CompoundTag(), null));
    }

    @Test void everyLegacyOptionalCombinationKeepsItsExactAbsentFieldAndSchema() {
        for (int choices = 0; choices < 8; choices++) {
            var saved = legacy(choices);
            var original = saved.save(new CompoundTag(), null);
            assertFalse(original.contains("player_physical"));
            var restored = EvolutionPolicyData.load(original, null);
            assertTrue(restored.healthy()); assertFalse(restored.policy().playerPhysical());
            assertEquals(original, restored.save(new CompoundTag(), null));
            assertEquals((choices & 4) != 0 ? 5 : (choices & 2) != 0 ? 4 : (choices & 1) != 0 ? 3 : 2,
                    original.getInt("schema"));
        }
    }

    @Test void explicitFirstEnableAddsOnlyItsOwnSchema6ChoiceAndRevision() {
        for (int choices = 0; choices < 8; choices++) {
            var saved = legacy(choices); var before = saved.policy();
            assertTrue(saved.change(before.revision(), EvolutionPolicy.Feature.PLAYER_PHYSICAL, true));
            var actual = saved.save(new CompoundTag(), null);
            assertEquals(6, actual.getInt("schema")); assertTrue(actual.getBoolean("player_physical"));
            assertEquals((choices & 1) != 0, actual.contains("npc_systems"));
            assertEquals((choices & 2) != 0, actual.contains("npc_talents"));
            assertEquals((choices & 4) != 0, actual.contains("npc_divine_evolution"));
            var restored = EvolutionPolicyData.load(actual, null);
            assertTrue(restored.healthy()); assertTrue(restored.policy().playerPhysical());
            assertEquals(before.revision() + 1, restored.policy().revision());
            for (var feature : EvolutionPolicy.Feature.values()) if (feature != EvolutionPolicy.Feature.PLAYER_PHYSICAL)
                assertEquals(before.enabled(feature), restored.policy().enabled(feature));
            assertEquals(actual, restored.save(new CompoundTag(), null));
        }
    }

    @Test void disablingRetainsAdoptionWhileLaterNpcChoicesRemainIndependent() {
        var saved = new EvolutionPolicyData(); saved.change(0, EvolutionPolicy.Feature.PLAYER_PHYSICAL, true);
        for (var feature : EvolutionPolicy.Feature.values()) if (feature != EvolutionPolicy.Feature.PLAYER_PHYSICAL)
            assertFalse(saved.policy().enabled(feature));
        saved.change(1, EvolutionPolicy.Feature.PLAYER_PHYSICAL, false);
        saved.change(2, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true);
        var tag = saved.save(new CompoundTag(), null);
        assertEquals(6, tag.getInt("schema")); assertFalse(tag.getBoolean("player_physical"));
        assertTrue(tag.getBoolean("npc_divine_evolution"));
        assertFalse(tag.contains("npc_systems")); assertFalse(tag.contains("npc_talents"));
        assertEquals(tag, EvolutionPolicyData.load(tag, null).save(new CompoundTag(), null));
    }

    @Test void repeatedDisabledOrStaleEditsCannotAdoptOrLosePriorChoices() {
        var saved = legacy(4); var original = saved.save(new CompoundTag(), null);
        long revision = saved.policy().revision();
        assertFalse(saved.change(revision, EvolutionPolicy.Feature.PLAYER_PHYSICAL, false));
        assertEquals(original, saved.save(new CompoundTag(), null));
        saved.change(revision, EvolutionPolicy.Feature.PLAYER_PHYSICAL, true);
        assertFalse(saved.change(revision + 1, EvolutionPolicy.Feature.PLAYER_PHYSICAL, true));
        assertThrows(IllegalStateException.class,
                () -> saved.change(revision, EvolutionPolicy.Feature.PLAYER_PHYSICAL, false));
        assertTrue(saved.policy().playerPhysical()); assertTrue(saved.policy().npcDivineEvolution());
        assertEquals(revision + 1, saved.policy().revision());
    }

    @Test void malformedFutureAndDowngradedPolicyPreservesEveryRawFieldReadOnly() {
        var saved = legacy(7); saved.change(saved.policy().revision(), EvolutionPolicy.Feature.PLAYER_PHYSICAL, true);
        var valid = saved.save(new CompoundTag(), null);
        for (int mutation = 0; mutation < 11; mutation++) {
            var bad = valid.copy();
            switch (mutation) {
                case 0 -> bad.putInt("player_physical", 1);
                case 1 -> bad.remove("player_physical");
                case 2 -> bad.putByte("player_physical", (byte) 2);
                case 3 -> bad.putInt("schema", 7);
                case 4 -> bad.putInt("schema", 5);
                case 5 -> bad.putBoolean("future_stat_pool", true);
                case 6 -> bad.putLong("revision", -1);
                case 7 -> bad.remove("npc_growth");
                case 8 -> bad.putInt("npc_divine_evolution", 1);
                case 9 -> bad.putString("npc_talents", "false");
                case 10 -> bad.putInt("revision", 1);
            }
            var restored = EvolutionPolicyData.load(bad, null);
            assertFalse(restored.healthy()); assertEquals(bad, restored.save(new CompoundTag(), null));
            assertThrows(IllegalStateException.class, restored::policy);
        }
    }

    @Test void physicalFieldCannotBeSmuggledIntoAnyOlderSchema() {
        for (int schema = 1; schema <= 5; schema++) {
            var old = legacy(7).save(new CompoundTag(), null);
            old.putInt("schema", schema); old.putBoolean("player_physical", false);
            var loaded = EvolutionPolicyData.load(old, null);
            assertFalse(loaded.healthy()); assertEquals(old, loaded.save(new CompoundTag(), null));
        }
    }

    private static EvolutionPolicyData legacy(int choices) {
        var saved = new EvolutionPolicyData();
        saved.change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
        if ((choices & 1) != 0) saved.change(saved.policy().revision(), EvolutionPolicy.Feature.NPC_SYSTEMS, true);
        if ((choices & 2) != 0) saved.change(saved.policy().revision(), EvolutionPolicy.Feature.NPC_TALENTS, true);
        if ((choices & 4) != 0) saved.change(saved.policy().revision(), EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true);
        return saved;
    }
}
