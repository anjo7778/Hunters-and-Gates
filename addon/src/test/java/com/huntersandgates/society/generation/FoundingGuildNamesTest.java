package com.huntersandgates.society.generation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;

class FoundingGuildNamesTest {
    @Test void worldwideNamespaceIsUniqueAndIndependentOfNativeEnumerationOrder() {
        var a = original(123, null, Era.DEVELOPING, Population.NORMAL);
        var b = original(124, null, Era.DEVELOPING, Population.NORMAL);
        var ids = new ArrayList<String>();
        for (int i = 0; i < OriginalSocietyCandidates.GUILD_NAME_CAPACITY; i++) ids.add("native-" + i);
        var names = FoundingGuildNames.allocate(a, ids, List.of(), List.of());
        assertEquals(ids.size(), names.size());
        assertEquals(ids.size(), names.values().stream().map(FoundingGuildNames.Names::guild).distinct().count());
        assertEquals(ids.size(), names.values().stream().map(FoundingGuildNames.Names::leader).distinct().count());
        Collections.shuffle(ids, new Random(7));
        assertEquals(names, FoundingGuildNames.allocate(a, ids, List.of(), List.of()));
        assertNotEquals(names, FoundingGuildNames.allocate(b, ids, List.of(), List.of()));
        assertThrows(IllegalStateException.class, () -> FoundingGuildNames.allocate(a, ids,
                List.of(names.get("native-0").guild()), List.of()));
    }

    @Test void skipsReservedNamesCaseInsensitivelyWithoutAffectingNativeIDs() {
        var plan = original(123, null, Era.DEVELOPING, Population.NORMAL);
        var ids = List.of("a", "b", "c");
        var before = FoundingGuildNames.allocate(plan, ids, List.of(), List.of());
        var blocked = before.get("a");
        var after = FoundingGuildNames.allocate(plan, ids,
                List.of(" " + blocked.guild().toUpperCase(Locale.ROOT) + " "), List.of(blocked.leader()));
        assertEquals(before.keySet(), after.keySet());
        assertTrue(after.values().stream().noneMatch(n -> n.guild().equals(blocked.guild()) || n.leader().equals(blocked.leader())));
        assertThrows(UnsupportedOperationException.class, () -> after.clear());
    }

    @Test void refusesDuplicateMissingOrLegacyDefinitionRequests() {
        var plan = original(123, null, Era.DEVELOPING, Population.NORMAL);
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildNames.allocate(plan, List.of("a", "a"), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildNames.allocate(plan, List.of(" "), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildNames.allocate(legacy(123), List.of("a"), List.of(), List.of()));
    }
}
