package com.huntersandgates.society.generation;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.OriginalSocietyCandidates.*;

class OriginalSocietyCandidatesTest {
    @Test void completeCountryNamespacesAreUniqueWithoutRetry() {
        var plan = original(123L, null, Era.DEVELOPING, Population.NORMAL);
        var names = new HashSet<String>();
        for (int i = 0; i < PERSON_NAME_CAPACITY; i++)
            assertTrue(names.add(person(plan, Domain.HUNTER, 7, i).name()));
        assertEquals(PERSON_NAME_CAPACITY, names.size());
        var guilds = new HashSet<String>();
        for (int i = GUILD_NAME_CAPACITY - 1; i >= 0; i--)
            assertTrue(guilds.add(guild(plan, 7, i)));
        assertEquals(GUILD_NAME_CAPACITY, guilds.size());
    }

    @Test void frozenCandidatesAndSeedVariation() {
        var a = original(123L, null, Era.DEVELOPING, Population.NORMAL);
        var b = original(124L, null, Era.DEVELOPING, Population.NORMAL);
        assertEquals(new Person("Emil Flintgate", Ambition.PROTECT_OTHERS), person(a, Domain.HUNTER, 7, 0));
        assertEquals("Midnight Reach", guild(a, 7, 0));
        int changed = 0;
        for (int i = 0; i < 1000; i++) {
            var x = person(a, Domain.HUNTER, 7, i);
            if (!x.equals(person(b, Domain.HUNTER, 7, i))) changed++;
            guild(a, 7, i);
            assertEquals(x, person(original(123L, null, Era.DEVELOPING, Population.NORMAL), Domain.HUNTER, 7, i));
        }
        assertTrue(changed > 990);
    }

    @Test void unsupportedDomainExhaustedSlotAndLegacyFailClosed() {
        var plan = original(123L, null, Era.DEVELOPING, Population.NORMAL);
        assertThrows(IllegalArgumentException.class, () -> person(plan, Domain.GUILD, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> person(plan, Domain.HUNTER, 0, PERSON_NAME_CAPACITY));
        assertThrows(IllegalArgumentException.class, () -> guild(plan, 0, GUILD_NAME_CAPACITY));
        assertThrows(IllegalArgumentException.class, () -> guild(plan, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> guild(plan, -1, 0));
        assertThrows(IllegalStateException.class, () -> guild(legacy(0), 0, 0));
    }
}
