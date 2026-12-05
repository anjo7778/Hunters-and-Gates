package com.huntersandgates.evolution;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcTalentsPolicyTest {
    @Test void installationAndEveryEarlierConstructorLeaveTalentsOff() {
        assertFalse(EvolutionPolicy.disabled().npcTalents());
        assertFalse(new EvolutionPolicy(1, true, true, true).npcTalents());
        assertFalse(new EvolutionPolicy(1, true, true, true, true, true, true).npcTalents());
        assertFalse(new EvolutionPolicy(1, true, true, true, true, true, true, true).npcTalents());
        var data = new EvolutionPolicyData(); var tag = data.save(new CompoundTag(), null);
        assertEquals(2, tag.getInt("schema")); assertFalse(tag.contains("npc_talents"));
        assertFalse(EvolutionPolicyData.load(tag, null).policy().npcTalents());
        assertEquals(tag, EvolutionPolicyData.load(tag, null).save(new CompoundTag(), null));
    }

    @Test void systemOnlySchemaNeverAdoptsTalents() {
        var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_SYSTEMS, true);
        var tag = data.save(new CompoundTag(), null);
        assertEquals(3, tag.getInt("schema")); assertFalse(tag.contains("npc_talents"));
        var restored = EvolutionPolicyData.load(tag, null);
        assertTrue(restored.policy().npcSystems()); assertFalse(restored.policy().npcTalents());
        assertEquals(tag, restored.save(new CompoundTag(), null));
    }

    @Test void talentOnlyAdoptionAndDisableDoNotAdoptSystemsOrGrowth() {
        var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_TALENTS, true);
        var tag = data.save(new CompoundTag(), null);
        assertEquals(4, tag.getInt("schema")); assertTrue(tag.getBoolean("npc_talents")); assertFalse(tag.contains("npc_systems"));
        var restored = EvolutionPolicyData.load(tag, null);
        assertTrue(restored.policy().npcTalents()); assertFalse(restored.policy().npcGrowth()); assertFalse(restored.policy().npcSystems());
        restored.change(1, EvolutionPolicy.Feature.NPC_TALENTS, false);
        var disabled = restored.save(new CompoundTag(), null);
        assertEquals(4, disabled.getInt("schema")); assertFalse(disabled.getBoolean("npc_talents")); assertFalse(disabled.contains("npc_systems"));
        assertEquals(disabled, EvolutionPolicyData.load(disabled, null).save(new CompoundTag(), null));
    }

    @Test void eitherAdoptionOrderPreservesBothIndependentChoicesAndAllOtherFlags() {
        for (boolean systemsFirst : new boolean[] {true, false}) {
            var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
            data.change(1, systemsFirst ? EvolutionPolicy.Feature.NPC_SYSTEMS : EvolutionPolicy.Feature.NPC_TALENTS, true);
            data.change(2, systemsFirst ? EvolutionPolicy.Feature.NPC_TALENTS : EvolutionPolicy.Feature.NPC_SYSTEMS, true);
            var tag = data.save(new CompoundTag(), null); var restored = EvolutionPolicyData.load(tag, null);
            assertEquals(4, tag.getInt("schema")); assertTrue(restored.policy().npcSystems()); assertTrue(restored.policy().npcTalents());
            assertTrue(restored.policy().npcGrowth()); assertFalse(restored.policy().monsterGrowth());
            restored.change(3, EvolutionPolicy.Feature.NPC_TALENTS, false);
            assertTrue(restored.policy().npcSystems()); assertTrue(restored.policy().npcGrowth());
            assertEquals(4, restored.save(new CompoundTag(), null).getInt("schema"));
        }
    }

    @Test void repeatedAndStaleChangesCannotConsumeRevisionsOrResetState() {
        var data = new EvolutionPolicyData(); assertFalse(data.change(0, EvolutionPolicy.Feature.NPC_TALENTS, false));
        assertEquals(2, data.save(new CompoundTag(), null).getInt("schema"));
        data.change(0, EvolutionPolicy.Feature.NPC_TALENTS, true);
        assertFalse(data.change(1, EvolutionPolicy.Feature.NPC_TALENTS, true));
        assertThrows(IllegalStateException.class, () -> data.change(0, EvolutionPolicy.Feature.NPC_TALENTS, false));
        assertEquals(1, data.policy().revision()); assertTrue(data.policy().npcTalents());
    }

    @Test void malformedFutureOrDowngradedPolicyPreservesItsExactRawQuarantine() {
        var data = new EvolutionPolicyData(); data.change(0, EvolutionPolicy.Feature.NPC_TALENTS, true);
        var valid = data.save(new CompoundTag(), null);
        for (int mutation = 0; mutation < 7; mutation++) {
            var bad = valid.copy();
            switch (mutation) {
                case 0 -> bad.putInt("npc_talents", 1);
                case 1 -> bad.remove("npc_talents");
                case 2 -> bad.putInt("schema", 5);
                case 3 -> bad.putInt("schema", 3);
                case 4 -> bad.putBoolean("future_talent_control", true);
                case 5 -> bad.putInt("npc_systems", 0);
                case 6 -> bad.putByte("npc_talents", (byte) 2);
            }
            var restored = EvolutionPolicyData.load(bad, null);
            assertFalse(restored.healthy()); assertEquals(bad, restored.save(new CompoundTag(), null));
        }
    }
}
