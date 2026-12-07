package com.huntersandgates.monarch;

import java.util.HashSet;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AuthorityFragmentRulesTest {
    @Test void rarityHasExactBoundariesAndNeverFallsBackToGuaranteedLoot() {
        for (int chance : new int[]{0, 1, 100, 1_000, 10_000, AuthorityFragmentRules.BASIS}) {
            int found = 0;
            for (int roll = 0; roll < AuthorityFragmentRules.BASIS; roll++)
                if (AuthorityFragmentRules.discovered(roll, chance)) found++;
            assertEquals(chance, found);
        }
        assertThrows(IllegalArgumentException.class, () -> AuthorityFragmentRules.discovered(-1, 100));
        assertThrows(IllegalArgumentException.class, () -> AuthorityFragmentRules.discovered(1_000_000, 100));
        assertThrows(IllegalArgumentException.class, () -> AuthorityFragmentRules.discovered(0, -1));
        assertThrows(IllegalArgumentException.class, () -> AuthorityFragmentRules.discovered(0, 1_000_001));
    }

    @Test void nativeInstanceOwnsOneStableEventAndIndependentOutcome() {
        var random = new Random(8193027L);
        var events = new HashSet<UUID>();
        var kinds = new HashSet<String>();
        for (int i = 0; i < 10_000; i++) {
            var instance = new UUID(random.nextLong(), random.nextLong());
            long seed = random.nextLong();
            int roll = AuthorityFragmentRules.roll(seed, instance);
            assertTrue(roll >= 0 && roll < AuthorityFragmentRules.BASIS);
            assertEquals(roll, AuthorityFragmentRules.roll(seed, instance));
            assertTrue(events.add(AuthorityFragmentRules.event(instance)));
            assertEquals(AuthorityFragmentRules.event(instance), AuthorityFragmentRules.event(instance));
            kinds.add(AuthorityFragmentRules.monarch(seed, instance));
        }
        assertEquals(new HashSet<>(AuthorityFragmentRules.MONARCHS), kinds);
    }
}
