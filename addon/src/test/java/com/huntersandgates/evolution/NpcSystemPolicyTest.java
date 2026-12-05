package com.huntersandgates.evolution;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcSystemPolicyTest {
    @Test void absentAndLegacyPoliciesNeverEnableNpcSystems() {
        var state = new EvolutionPolicyData(); var legacy = state.save(new CompoundTag(), null);
        assertEquals(2, legacy.getInt("schema")); assertFalse(legacy.contains("npc_systems"));
        assertFalse(EvolutionPolicyData.load(legacy, null).policy().npcSystems());
        assertEquals(legacy, EvolutionPolicyData.load(legacy, null).save(new CompoundTag(), null));
    }
    @Test void explicitIndependentAdoptionAndDisablePreserveOtherChoicesAndVersion() {
        var state = new EvolutionPolicyData(); state.change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
        assertTrue(state.change(1, EvolutionPolicy.Feature.NPC_SYSTEMS, true));
        var adopted = state.save(new CompoundTag(), null);
        assertEquals(3, adopted.getInt("schema")); assertTrue(adopted.getBoolean("npc_systems"));
        var restored = EvolutionPolicyData.load(adopted, null);
        assertTrue(restored.policy().npcGrowth()); assertTrue(restored.policy().npcSystems());
        restored.change(2, EvolutionPolicy.Feature.NPC_SYSTEMS, false);
        var disabled = restored.save(new CompoundTag(), null);
        assertEquals(3, disabled.getInt("schema")); assertFalse(disabled.getBoolean("npc_systems"));
        assertTrue(restored.policy().npcGrowth()); assertFalse(restored.policy().npcPartialAuthority());
    }
    @Test void wrongTypedMissingAndUnknownPolicyFieldsPreserveTheirOriginalQuarantine() {
        var state = new EvolutionPolicyData(); state.change(0, EvolutionPolicy.Feature.NPC_SYSTEMS, true);
        var valid = state.save(new CompoundTag(), null);
        for (int mutation = 0; mutation < 5; mutation++) {
            var bad = valid.copy();
            switch (mutation) {
                case 0 -> bad.putInt("npc_systems", 1);
                case 1 -> bad.remove("npc_systems");
                case 2 -> bad.putInt("schema", 4);
                case 3 -> bad.putInt("schema", 2);
                case 4 -> bad.putBoolean("future_system_facility", true);
            }
            var loaded = EvolutionPolicyData.load(bad, null);
            assertFalse(loaded.healthy()); assertEquals(bad, loaded.save(new CompoundTag(), null));
        }
    }
}
