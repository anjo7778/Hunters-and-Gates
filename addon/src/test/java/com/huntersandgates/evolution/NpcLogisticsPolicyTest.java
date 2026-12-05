package com.huntersandgates.evolution;

import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcLogisticsPolicyTest {
    @Test void defaultReadsAndRepeatedDisableNeverAdoptOrWriteTheNewOption() {
        var saved = new EvolutionPolicyData(); var before = save(saved);
        assertFalse(saved.logisticsConfigured()); assertFalse(saved.policy().npcLogistics());
        assertFalse(saved.change(0, EvolutionPolicy.Feature.NPC_LOGISTICS, false));
        assertEquals(before, save(saved)); assertEquals(2, before.getInt("schema"));
        assertFalse(before.contains("npc_logistics"));
    }

    @Test void everyPriorCanonicalPolicyRetainsItsExactOptionalFieldsAndSchema() {
        var old = new EvolutionPolicyData();
        for (var feature : new EvolutionPolicy.Feature[]{EvolutionPolicy.Feature.NPC_GROWTH, EvolutionPolicy.Feature.NPC_SYSTEMS,
                EvolutionPolicy.Feature.NPC_TALENTS, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, EvolutionPolicy.Feature.PLAYER_PHYSICAL}) {
            old.change(old.policy().revision(), feature, true);
            var bytes = save(old); var reopened = EvolutionPolicyData.load(bytes, null);
            assertTrue(reopened.healthy()); assertFalse(reopened.logisticsConfigured());
            assertFalse(reopened.policy().npcLogistics()); assertEquals(bytes, save(reopened));
        }
    }

    @Test void explicitAdoptionUsesSchemaSevenWithoutEnablingAnyOtherFeature() {
        var saved = new EvolutionPolicyData();
        assertTrue(saved.change(0, EvolutionPolicy.Feature.NPC_LOGISTICS, true));
        var tag = save(saved); assertEquals(7, tag.getInt("schema"));
        assertTrue(saved.logisticsConfigured()); assertTrue(saved.policy().npcLogistics());
        assertFalse(saved.policy().npcGrowth()); assertFalse(saved.policy().npcTalents());
        assertFalse(tag.contains("player_physical")); assertFalse(tag.contains("npc_systems"));
        assertFalse(tag.contains("npc_talents")); assertFalse(tag.contains("npc_divine_evolution"));
        assertEquals(tag, save(EvolutionPolicyData.load(tag, null)));
    }

    @Test void pauseAndReloadRetainPastAdoptionRatherThanReturnToNeverAdopted() {
        var saved = new EvolutionPolicyData(); saved.change(0, EvolutionPolicy.Feature.NPC_LOGISTICS, true);
        saved.change(1, EvolutionPolicy.Feature.NPC_LOGISTICS, false);
        var loaded = EvolutionPolicyData.load(save(saved), null);
        assertTrue(loaded.healthy()); assertTrue(loaded.logisticsConfigured()); assertFalse(loaded.policy().npcLogistics());
        assertEquals(7, save(loaded).getInt("schema")); assertEquals(2, loaded.policy().revision());
        assertFalse(loaded.change(2, EvolutionPolicy.Feature.NPC_LOGISTICS, false));
        assertTrue(loaded.change(2, EvolutionPolicy.Feature.NPC_LOGISTICS, true));
        assertEquals(3, loaded.policy().revision());
    }

    @Test void PhysicalSystemTalentAndDivineAdoptionSurviveIndependentLogisticsEdits() {
        var saved = new EvolutionPolicyData();
        for (var feature : new EvolutionPolicy.Feature[]{EvolutionPolicy.Feature.NPC_SYSTEMS, EvolutionPolicy.Feature.NPC_TALENTS,
                EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, EvolutionPolicy.Feature.PLAYER_PHYSICAL})
            saved.change(saved.policy().revision(), feature, true);
        saved.change(4, EvolutionPolicy.Feature.NPC_LOGISTICS, true); saved.change(5, EvolutionPolicy.Feature.NPC_LOGISTICS, false);
        var loaded = EvolutionPolicyData.load(save(saved), null);
        assertTrue(loaded.policy().npcSystems()); assertTrue(loaded.policy().npcTalents());
        assertTrue(loaded.policy().npcDivineEvolution()); assertTrue(loaded.policy().playerPhysical());
        assertTrue(loaded.logisticsConfigured()); assertFalse(loaded.policy().npcLogistics());
        assertEquals(save(saved), save(loaded));
    }

    @Test void malformedFutureAndMislabeledAdoptionPreserveOriginalRawData() {
        malformed(t -> t.putInt("schema", 8));
        malformed(t -> t.putInt("schema", 6));
        malformed(t -> t.putInt("schema", 5));
        malformed(t -> t.remove("npc_logistics"));
        malformed(t -> t.putInt("npc_logistics", 1));
        malformed(t -> t.putByte("npc_logistics", (byte) 2));
        malformed(t -> t.putString("unknown", "preserve"));
        malformed(t -> t.putLong("revision", -1));
    }

    @Test void failedOrStaleEditsNeverConsumeRevisionOrAdoption() {
        var saved = new EvolutionPolicyData(); var before = save(saved);
        assertThrows(IllegalStateException.class, () -> saved.change(1, EvolutionPolicy.Feature.NPC_LOGISTICS, true));
        assertEquals(before, save(saved)); assertFalse(saved.logisticsConfigured());
        var exhausted = before.copy(); exhausted.putLong("revision", Long.MAX_VALUE);
        var full = EvolutionPolicyData.load(exhausted, null);
        assertThrows(IllegalStateException.class, () -> full.change(Long.MAX_VALUE, EvolutionPolicy.Feature.NPC_LOGISTICS, true));
        assertEquals(exhausted, save(full)); assertFalse(full.logisticsConfigured());
    }

    private static CompoundTag save(EvolutionPolicyData data) { return data.save(new CompoundTag(), null); }
    private static void malformed(Consumer<CompoundTag> edit) {
        var saved = new EvolutionPolicyData(); saved.change(0, EvolutionPolicy.Feature.NPC_LOGISTICS, true);
        var raw = save(saved); edit.accept(raw); var copy = raw.copy();
        var loaded = EvolutionPolicyData.load(raw, null);
        assertFalse(loaded.healthy()); assertFalse(loaded.logisticsConfigured());
        assertEquals(copy, save(loaded)); assertEquals(copy, raw);
    }
}
