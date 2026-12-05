package com.huntersandgates.evolution;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcDivineEvolutionPolicyTest {
    @Test void everyOlderConstructorAndSaveLeavesTheIndependentRouteAbsent() {
        for (var old : List.of(EvolutionPolicy.disabled(), new EvolutionPolicy(1, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true, true, true)))
            assertFalse(old.npcDivineEvolution());
        for (int choices = 0; choices < 4; choices++) {
            var saved = new EvolutionPolicyData();
            if ((choices & 1) != 0) saved.change(saved.policy().revision(), EvolutionPolicy.Feature.NPC_SYSTEMS, true);
            if ((choices & 2) != 0) saved.change(saved.policy().revision(), EvolutionPolicy.Feature.NPC_TALENTS, true);
            var tag = saved.save(new CompoundTag(), null);
            assertFalse(tag.contains("npc_divine_evolution"));
            var restored = EvolutionPolicyData.load(tag, null);
            assertTrue(restored.healthy()); assertFalse(restored.policy().npcDivineEvolution());
            assertEquals(tag, restored.save(new CompoundTag(), null));
        }
    }

    @Test void explicitAdoptionAndDisablePreserveEveryOtherChoiceAndOptionalAbsence() {
        for (int choices = 0; choices < 4; choices++) {
            var saved = new EvolutionPolicyData();
            saved.change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
            if ((choices & 1) != 0) saved.change(saved.policy().revision(), EvolutionPolicy.Feature.NPC_SYSTEMS, true);
            if ((choices & 2) != 0) saved.change(saved.policy().revision(), EvolutionPolicy.Feature.NPC_TALENTS, true);
            var before = saved.policy();
            saved.change(before.revision(), EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true);
            var tag = saved.save(new CompoundTag(), null);
            assertEquals(5, tag.getInt("schema")); assertTrue(tag.getBoolean("npc_divine_evolution"));
            assertEquals((choices & 1) != 0, tag.contains("npc_systems"));
            assertEquals((choices & 2) != 0, tag.contains("npc_talents"));
            var restored = EvolutionPolicyData.load(tag, null);
            for (var feature : EvolutionPolicy.Feature.values()) if (feature != EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION)
                assertEquals(before.enabled(feature), restored.policy().enabled(feature));
            assertTrue(restored.policy().npcDivineEvolution());
            restored.change(restored.policy().revision(), EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, false);
            var disabled = restored.save(new CompoundTag(), null);
            assertEquals(5, disabled.getInt("schema")); assertFalse(disabled.getBoolean("npc_divine_evolution"));
            assertEquals(disabled, EvolutionPolicyData.load(disabled, null).save(new CompoundTag(), null));
        }
    }

    @Test void divineOnlyDoesNotEnableCompleteAuthorityOrOtherFacilities() {
        var saved = new EvolutionPolicyData(); saved.change(0, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true);
        assertTrue(saved.policy().npcDivineEvolution());
        for (var feature : EvolutionPolicy.Feature.values()) if (feature != EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION)
            assertFalse(saved.policy().enabled(feature));
        var tag = saved.save(new CompoundTag(), null);
        assertFalse(tag.contains("npc_systems")); assertFalse(tag.contains("npc_talents"));
        saved.change(1, EvolutionPolicy.Feature.NPC_TALENTS, true);
        saved.change(2, EvolutionPolicy.Feature.NPC_SYSTEMS, true);
        var combined = saved.save(new CompoundTag(), null);
        assertEquals(5, combined.getInt("schema"));
        assertEquals(combined, EvolutionPolicyData.load(combined, null).save(new CompoundTag(), null));
    }

    @Test void repeatedDisabledOrStaleEditsCannotAdoptOrResetProvenance() {
        var saved = new EvolutionPolicyData();
        assertFalse(saved.change(0, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, false));
        assertEquals(2, saved.save(new CompoundTag(), null).getInt("schema"));
        saved.change(0, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true);
        assertFalse(saved.change(1, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true));
        assertThrows(IllegalStateException.class, () -> saved.change(0, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, false));
        assertEquals(1, saved.policy().revision()); assertTrue(saved.policy().npcDivineEvolution());
    }

    @Test void malformedOrDowngradedAdoptionStaysReadOnlyAndPreservesRawFields() {
        var saved = new EvolutionPolicyData(); saved.change(0, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true);
        var valid = saved.save(new CompoundTag(), null);
        for (int mutation = 0; mutation < 8; mutation++) {
            var bad = valid.copy();
            switch (mutation) {
                case 0 -> bad.putInt("npc_divine_evolution", 1);
                case 1 -> bad.remove("npc_divine_evolution");
                case 2 -> bad.putInt("schema", 6);
                case 3 -> bad.putInt("schema", 4);
                case 4 -> bad.putBoolean("future_god_admission", true);
                case 5 -> bad.putInt("npc_talents", 0);
                case 6 -> bad.putByte("npc_divine_evolution", (byte) 2);
                case 7 -> bad.putString("npc_systems", "false");
            }
            var restored = EvolutionPolicyData.load(bad, null);
            assertFalse(restored.healthy()); assertEquals(bad, restored.save(new CompoundTag(), null));
        }
    }
}
