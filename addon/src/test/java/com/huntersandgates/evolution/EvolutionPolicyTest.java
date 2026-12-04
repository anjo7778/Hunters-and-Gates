package com.huntersandgates.evolution;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class EvolutionPolicyTest {
    @Test void installationCannotEnableExistingWorldFeatures() {
        var defaults = EvolutionPolicy.disabled();
        for (var feature : EvolutionPolicy.Feature.values()) assertFalse(defaults.enabled(feature));
        assertEquals(0, defaults.revision());
    }
    @Test void editsAreScopedAndRequireCurrentRevision() {
        var first = EvolutionPolicy.disabled().change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
        assertTrue(first.npcGrowth()); assertFalse(first.monsterGrowth()); assertFalse(first.factions());
        assertThrows(IllegalStateException.class, () -> first.change(0, EvolutionPolicy.Feature.FACTIONS, true));
        assertSame(first, first.change(1, EvolutionPolicy.Feature.NPC_GROWTH, true));
        var second = first.change(1, EvolutionPolicy.Feature.FACTIONS, true);
        assertTrue(second.npcGrowth()); assertTrue(second.factions()); assertFalse(second.monsterGrowth());
        var disabled = second.change(2, EvolutionPolicy.Feature.NPC_GROWTH, false);
        assertFalse(disabled.npcGrowth()); assertTrue(disabled.factions()); assertEquals(3, disabled.revision());
    }
    @Test void exhaustedRevisionsRemainReadableWithoutOverflow() {
        var full = new EvolutionPolicy(Long.MAX_VALUE, true, false, false);
        assertSame(full, full.change(Long.MAX_VALUE, EvolutionPolicy.Feature.NPC_GROWTH, true));
        assertThrows(IllegalStateException.class, () -> full.change(Long.MAX_VALUE, EvolutionPolicy.Feature.NPC_GROWTH, false));
        assertThrows(IllegalArgumentException.class, () -> new EvolutionPolicy(-1, false, false, false));
    }
}
