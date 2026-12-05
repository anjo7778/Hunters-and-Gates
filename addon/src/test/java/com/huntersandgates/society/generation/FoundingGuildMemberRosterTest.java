package com.huntersandgates.society.generation;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;

class FoundingGuildMemberRosterTest {
    @Test void combinedWorldwideNamesRemainUniqueAndIndependentOfEnumeration() {
        var plan = original(316, null, Era.DEVELOPING, Population.LARGE);
        var ids = new ArrayList<String>();
        var quotas = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < 200; i++) { ids.add("guild-" + i); quotas.put(ids.getLast(), 40); }
        var guilds = FoundingGuildManifest.from(plan, FoundingGuildNames.allocate(plan, ids, List.of(), List.of()));
        var leaders = guilds.names().values().stream().map(FoundingGuildNames.Names::leader).toList();
        var independents = FoundingIndependentRoster.plan(plan, 420, leaders);
        var roster = FoundingGuildMemberRoster.plan(plan, guilds, independents, quotas, List.of());
        assertEquals(8000, roster.total());
        var used = new HashSet<>(leaders);
        used.addAll(independents.names());
        for (var names : roster.members().values()) for (String name : names) assertTrue(used.add(name));
        assertEquals(8620, used.size());
        byte[] bytes = roster.encode();
        var restored = FoundingGuildMemberRoster.decode(bytes);
        restored.validateAgainst(plan, guilds, independents);
        assertEquals(roster, restored);
        assertArrayEquals(bytes, restored.encode());
        Collections.reverse(ids);
        var reversed = new LinkedHashMap<String, Integer>();
        for (String id : ids) reversed.put(id, 40);
        assertEquals(roster, FoundingGuildMemberRoster.plan(plan, guilds, independents, reversed, List.of()));
        assertThrows(IllegalArgumentException.class, () -> restored.require("unknown"));
        assertThrows(IllegalArgumentException.class, () -> restored.validateAgainst(
                original(317, null, Era.DEVELOPING, Population.LARGE), guilds, independents));
        for (int index : new int[]{0, 7, 11, 20}) {
            var bad = bytes.clone(); bad[index] = (byte) 255;
            assertThrows(IllegalArgumentException.class, () -> FoundingGuildMemberRoster.decode(bad));
        }
    }

    @Test void rejectsMissingQuotasOverBudgetAndCrossRosterCollisions() {
        var plan = original(316, null, Era.DEVELOPING, Population.SMALL);
        var guilds = FoundingGuildManifest.from(plan, Map.of("a", new FoundingGuildNames.Names("Guild A", "Leader A")));
        var independents = FoundingIndependentRoster.plan(plan, 1, List.of("Leader A"));
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildMemberRoster.plan(plan, guilds, independents, Map.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildMemberRoster.plan(plan, guilds, independents, Map.of("a", 999), List.of()));
        var bad = new FoundingGuildMemberRoster(plan.version(), plan.seed(), Map.of("a", List.of(independents.names().getFirst())));
        assertThrows(IllegalArgumentException.class, () -> bad.validateAgainst(plan, guilds, independents));
    }

    @Test void noGuildEraCanReserveItsEntireNativePopulationWithoutAnyGuildVacancy() {
        var plan = original(316, null, Era.FIRST_AWAKENING, Population.SMALL);
        var guilds = FoundingGuildManifest.from(plan, Map.of());
        var independent = FoundingIndependentRoster.plan(plan, plan.population().target(), List.of());
        var members = FoundingGuildMemberRoster.plan(plan, guilds, independent, Map.of(), List.of());
        members.validateAgainst(plan, guilds, independent);
        assertEquals(0, members.total());
        assertEquals(1000, independent.names().size());
        byte[] bytes = members.encode();
        assertEquals(2, java.nio.ByteBuffer.wrap(bytes).getInt(4));
        assertEquals(members, FoundingGuildMemberRoster.decode(bytes));
        java.nio.ByteBuffer.wrap(bytes).putInt(4, 1);
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildMemberRoster.decode(bytes));
    }
}
