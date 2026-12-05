package com.huntersandgates.evolution;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcResearchPolicyTest {
    private static final List<EvolutionPolicy.Feature> OPTIONAL = List.of(EvolutionPolicy.Feature.NPC_SYSTEMS,
            EvolutionPolicy.Feature.NPC_TALENTS, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION,
            EvolutionPolicy.Feature.PLAYER_PHYSICAL, EvolutionPolicy.Feature.NPC_LOGISTICS, EvolutionPolicy.Feature.NPC_SCOUTING);
    private static EvolutionPolicyData choices(int mask) {
        var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
        for (int i = 0; i < OPTIONAL.size(); i++) if ((mask & 1 << i) != 0)
            data.change(data.policy().revision(), OPTIONAL.get(i), true);
        return data;
    }

    @Test void everyEarlierOptionalShapeAndConstructorRetainsAbsentResearch() {
        for (var policy : List.of(EvolutionPolicy.disabled(), new EvolutionPolicy(1, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true, true, true, true, true, true, true)))
            assertFalse(policy.npcResearch());
        for (int mask = 0; mask < 64; mask++) {
            var original = choices(mask).save(new CompoundTag(), null); var loaded = EvolutionPolicyData.load(original, null);
            assertTrue(loaded.healthy()); assertFalse(loaded.policy().npcResearch()); assertFalse(loaded.researchConfigured());
            assertFalse(original.contains("npc_research")); assertEquals(original, loaded.save(new CompoundTag(), null));
        }
    }

    @Test void explicitAdoptionAndPausePreserveAllIndependentExistingChoices() {
        for (int mask = 0; mask < 64; mask++) {
            var data = choices(mask); var old = data.save(new CompoundTag(), null); var before = data.policy();
            assertTrue(data.change(before.revision(), EvolutionPolicy.Feature.NPC_RESEARCH, true));
            var adopted = data.save(new CompoundTag(), null); assertEquals(9, adopted.getInt("schema"));
            assertTrue(adopted.getBoolean("npc_research"));
            for (String key : List.of("npc_systems", "npc_talents", "npc_divine_evolution", "player_physical", "npc_logistics", "npc_scouting"))
                assertEquals(old.contains(key), adopted.contains(key));
            var restored = EvolutionPolicyData.load(adopted, null); assertTrue(restored.healthy());
            for (var feature : EvolutionPolicy.Feature.values()) if (feature != EvolutionPolicy.Feature.NPC_RESEARCH)
                assertEquals(before.enabled(feature), restored.policy().enabled(feature));
            restored.change(restored.policy().revision(), EvolutionPolicy.Feature.NPC_RESEARCH, false);
            var paused = restored.save(new CompoundTag(), null); var reloaded = EvolutionPolicyData.load(paused, null);
            assertEquals(9, paused.getInt("schema")); assertTrue(reloaded.researchConfigured()); assertFalse(reloaded.policy().npcResearch());
            assertEquals(paused, reloaded.save(new CompoundTag(), null));
        }
    }

    @Test void researchAloneDoesNotAdoptOtherServicesOrGrowth() {
        var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_RESEARCH, true);
        for (var feature : EvolutionPolicy.Feature.values()) assertEquals(feature == EvolutionPolicy.Feature.NPC_RESEARCH, data.policy().enabled(feature));
        var saved = data.save(new CompoundTag(), null); assertEquals(9, saved.getInt("schema"));
        assertFalse(saved.contains("npc_scouting")); assertFalse(saved.contains("npc_logistics"));
        assertEquals(saved, EvolutionPolicyData.load(saved, null).save(new CompoundTag(), null));
    }

    @Test void noOpOrStaleEditsCannotAdoptOrConsumeARevision() {
        var data = new EvolutionPolicyData(); var absent = data.save(new CompoundTag(), null);
        assertFalse(data.change(0, EvolutionPolicy.Feature.NPC_RESEARCH, false)); assertFalse(data.researchConfigured());
        assertEquals(absent, data.save(new CompoundTag(), null)); data.change(0, EvolutionPolicy.Feature.NPC_RESEARCH, true);
        assertFalse(data.change(1, EvolutionPolicy.Feature.NPC_RESEARCH, true));
        assertThrows(IllegalStateException.class, () -> data.change(0, EvolutionPolicy.Feature.NPC_RESEARCH, false));
        assertEquals(1, data.policy().revision());
    }

    @Test void WrongTypesUnknownFieldsAndFutureAdoptionPreserveOriginalRawBytes() {
        var data = choices(63); data.change(data.policy().revision(), EvolutionPolicy.Feature.NPC_RESEARCH, true);
        var valid = data.save(new CompoundTag(), null);
        for (int mode = 0; mode < 8; mode++) {
            var bad = valid.copy();
            switch (mode) {
                case 0 -> bad.remove("npc_research");
                case 1 -> bad.putInt("npc_research", 1);
                case 2 -> bad.putByte("npc_research", (byte) 2);
                case 3 -> bad.putInt("schema", 8);
                case 4 -> bad.putInt("schema", 10);
                case 5 -> bad.putString("npc_scouting", "false");
                case 6 -> bad.putInt("future_research_multiplier", 100);
                case 7 -> bad.putLong("revision", -1);
            }
            var original = bad.copy(); var loaded = EvolutionPolicyData.load(bad, null);
            assertFalse(loaded.healthy()); assertFalse(loaded.researchConfigured());
            assertEquals(original, loaded.save(new CompoundTag(), null)); assertEquals(original, bad);
        }
    }
}
