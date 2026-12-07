package com.huntersandgates.monarch;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonarchSovereignResistanceRulesTest {
    private MonarchSovereignResistanceRules iron() {
        return new MonarchSovereignResistanceRules(MonarchSovereignResistanceRules.profile("iron_body"));
    }

    @Test void aQuoteDoesNotSpendAndAResponseNeverErasesTheControl() {
        var rules = iron();
        for (int duration = 1; duration <= 200; duration++) {
            int shortened = rules.quote(UUID.randomUUID(), "pull", duration, 20);
            assertEquals(Math.min(20, duration / 2), shortened);
            assertTrue(duration - shortened > 0);
        }
        assertEquals(3, rules.responsesRemaining());
        assertEquals(60, rules.ticksRemaining());
    }

    @Test void oneOriginalHostileCastCannotDrainOrRenewAnotherResponse() {
        var rules = iron(); var source = UUID.randomUUID();
        assertEquals(20, rules.commit(source, "pull", 80, 20));
        assertEquals(0, rules.commit(source, "lift", 120, 40));
        assertEquals(2, rules.responsesRemaining());
        assertEquals(40, rules.ticksRemaining());
        assertEquals(20, rules.commit(UUID.randomUUID(), "gravity_reverse", 200, 80));
        assertEquals(20, rules.commit(UUID.randomUUID(), "metal_pull", 200, 100));
        for (int i = 0; i < 30; i++) assertEquals(0, rules.commit(UUID.randomUUID(), "pull", 200, 100 + i));
        assertEquals(0, rules.responsesRemaining());
        assertEquals(0, rules.ticksRemaining());
    }

    @Test void shortControlsStillConsumeOneOfTheThreeFiniteResponses() {
        var rules = iron();
        for (int i = 0; i < 3; i++) assertEquals(1, rules.commit(UUID.randomUUID(), "pull", 2, i));
        assertEquals(57, rules.ticksRemaining());
        assertEquals(0, rules.commit(UUID.randomUUID(), "pull", 200, 50));
    }

    @Test void unsupportedModesInvalidDurationsAndMissingSourcesCannotSpend() {
        var rules = iron();
        for (String mode : new String[] { "root", "stasis", "suppress", "karma", "soul_dominion", "", null })
            assertEquals(0, rules.commit(UUID.randomUUID(), mode, 100, 1));
        for (int duration : new int[] { Integer.MIN_VALUE, -1, 0, 1, 201, Integer.MAX_VALUE })
            assertEquals(0, rules.commit(UUID.randomUUID(), "pull", duration, 1));
        assertEquals(0, rules.commit(null, "pull", 100, 1));
        assertEquals(3, rules.responsesRemaining());
        assertEquals(60, rules.ticksRemaining());
    }

    @Test void clockReversalOrRetirementCannotRefreshTheOriginalAllowance() {
        var rules = iron();
        assertEquals(20, rules.commit(UUID.randomUUID(), "pull", 100, 20));
        assertEquals(0, rules.commit(UUID.randomUUID(), "pull", 100, 19));
        assertEquals(0, rules.commit(UUID.randomUUID(), "pull", 100, 40));
        assertEquals(0, rules.responsesRemaining());
        var retired = iron(); retired.close(); retired.close();
        assertEquals(0, retired.commit(UUID.randomUUID(), "pull", 100, 40));
        assertEquals(0, retired.ticksRemaining());
    }

    @Test void longClocksCannotOverflowAResponseOrBudget() {
        var rules = iron();
        assertEquals(20, rules.commit(UUID.randomUUID(), "pull", 100, Long.MAX_VALUE - 1));
        assertEquals(20, rules.commit(UUID.randomUUID(), "pull", 100, Long.MAX_VALUE));
        assertEquals(20, rules.ticksRemaining());
        assertEquals(0, rules.commit(UUID.randomUUID(), "pull", 100, Long.MIN_VALUE));
        assertEquals(0, rules.responsesRemaining());
    }

    @Test void allNineProfilesHaveDistinctNativeFormsAndNamedCounterplay() {
        var profiles = MonarchSovereignResistanceRules.profiles();
        assertEquals(9, profiles.size());
        assertEquals(9, profiles.stream().map(MonarchSovereignResistanceRules.Profile::certificate).distinct().count());
        assertEquals(9, profiles.stream().map(MonarchSovereignResistanceRules.Profile::manifestation).distinct().count());
        for (var profile : profiles) {
            assertSame(profile, MonarchSovereignResistanceRules.manifestation(profile.manifestation()));
            assertFalse(profile.modes().isEmpty());
            assertFalse(profile.modes().contains("suppress"));
            assertTrue(profile.counters().contains("suppression"));
            assertFalse(profile.certificate().contains("authority"));
        }
        assertNull(MonarchSovereignResistanceRules.profile("authority"));
        assertNull(MonarchSovereignResistanceRules.manifestation(null));
    }
}
