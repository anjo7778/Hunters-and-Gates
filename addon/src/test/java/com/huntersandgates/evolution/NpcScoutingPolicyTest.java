package com.huntersandgates.evolution;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcScoutingPolicyTest {
    private static final List<EvolutionPolicy.Feature> OPTIONAL = List.of(EvolutionPolicy.Feature.NPC_SYSTEMS,
            EvolutionPolicy.Feature.NPC_TALENTS, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION,
            EvolutionPolicy.Feature.PLAYER_PHYSICAL, EvolutionPolicy.Feature.NPC_LOGISTICS);
    private static EvolutionPolicyData choices(int mask) {
        var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
        for (int i = 0; i < OPTIONAL.size(); i++) if ((mask & 1 << i) != 0)
            data.change(data.policy().revision(), OPTIONAL.get(i), true);
        return data;
    }

    @Test void olderConstructorsAndAllPriorOptionalShapesKeepScoutingAbsent() {
        for (var policy : List.of(EvolutionPolicy.disabled(), new EvolutionPolicy(1, true, true, true),
                new EvolutionPolicy(1, true, true, true, true, true, true, true, true, true, true, true)))
            assertFalse(policy.npcScouting());
        for (int mask = 0; mask < 32; mask++) {
            var old = choices(mask).save(new CompoundTag(), null);
            var loaded = EvolutionPolicyData.load(old, null);
            assertTrue(loaded.healthy()); assertFalse(loaded.policy().npcScouting()); assertFalse(loaded.scoutingConfigured());
            assertFalse(old.contains("npc_scouting")); assertEquals(old, loaded.save(new CompoundTag(), null));
        }
    }

    @Test void explicitAdoptionAndPausePreserveEveryIndependentChoice() {
        for (int mask = 0; mask < 32; mask++) {
            var data = choices(mask); var before = data.policy(); var old = data.save(new CompoundTag(), null);
            assertTrue(data.change(before.revision(), EvolutionPolicy.Feature.NPC_SCOUTING, true));
            var adopted = data.save(new CompoundTag(), null); assertEquals(8, adopted.getInt("schema"));
            assertTrue(adopted.getBoolean("npc_scouting"));
            for (String key : List.of("npc_systems", "npc_talents", "npc_divine_evolution", "player_physical", "npc_logistics"))
                assertEquals(old.contains(key), adopted.contains(key));
            var restored = EvolutionPolicyData.load(adopted, null);
            for (var feature : EvolutionPolicy.Feature.values()) if (feature != EvolutionPolicy.Feature.NPC_SCOUTING)
                assertEquals(before.enabled(feature), restored.policy().enabled(feature));
            restored.change(restored.policy().revision(), EvolutionPolicy.Feature.NPC_SCOUTING, false);
            var paused = restored.save(new CompoundTag(), null); var reloaded = EvolutionPolicyData.load(paused, null);
            assertEquals(8, paused.getInt("schema")); assertTrue(reloaded.scoutingConfigured()); assertFalse(reloaded.policy().npcScouting());
            assertEquals(paused, reloaded.save(new CompoundTag(), null));
        }
    }

    @Test void scoutingAloneDoesNotEnableGrowthOrAnyOtherService() {
        var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_SCOUTING, true);
        for (var feature : EvolutionPolicy.Feature.values()) assertEquals(feature == EvolutionPolicy.Feature.NPC_SCOUTING, data.policy().enabled(feature));
        assertTrue(data.scoutingConfigured()); assertFalse(data.logisticsConfigured());
        var saved = data.save(new CompoundTag(), null); assertFalse(saved.contains("npc_logistics"));
        assertEquals(saved, EvolutionPolicyData.load(saved, null).save(new CompoundTag(), null));
    }

    @Test void noOpAndStaleEditsCannotAdoptResetOrSpendARevision() {
        var data = new EvolutionPolicyData(); var absent = data.save(new CompoundTag(), null);
        assertFalse(data.change(0, EvolutionPolicy.Feature.NPC_SCOUTING, false));
        assertEquals(absent, data.save(new CompoundTag(), null)); assertFalse(data.scoutingConfigured());
        data.change(0, EvolutionPolicy.Feature.NPC_SCOUTING, true);
        assertFalse(data.change(1, EvolutionPolicy.Feature.NPC_SCOUTING, true));
        assertThrows(IllegalStateException.class, () -> data.change(0, EvolutionPolicy.Feature.NPC_SCOUTING, false));
        assertEquals(1, data.policy().revision()); assertTrue(data.scoutingConfigured());
    }

    @Test void malformedAdoptionAndNativeCountryIndependentRawFieldsRemainReadOnly() {
        var data = choices(31); data.change(data.policy().revision(), EvolutionPolicy.Feature.NPC_SCOUTING, true);
        var valid = data.save(new CompoundTag(), null);
        for (int mode = 0; mode < 8; mode++) {
            var bad = valid.copy();
            switch (mode) {
                case 0 -> bad.remove("npc_scouting");
                case 1 -> bad.putInt("npc_scouting", 1);
                case 2 -> bad.putByte("npc_scouting", (byte) 2);
                case 3 -> bad.putInt("schema", 7);
                case 4 -> bad.putInt("schema", 9);
                case 5 -> bad.putString("npc_logistics", "false");
                case 6 -> bad.putInt("future_survey_multiplier", 100);
                case 7 -> bad.putLong("revision", -1);
            }
            var original = bad.copy(); var restored = EvolutionPolicyData.load(bad, null);
            assertFalse(restored.healthy()); assertFalse(restored.scoutingConfigured());
            assertEquals(original, restored.save(new CompoundTag(), null)); assertEquals(original, bad);
        }
    }
}
