package com.huntersandgates.society.generation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;

class FoundingGuildManifestTest {
    private static final SocietyGenerationPlan PLAN = original(316, null, Era.DEVELOPING, Population.NORMAL);

    @Test void fullManifestSurvivesReloadAndEnumerationChangesWithoutRenaming() {
        var ids = new ArrayList<String>();
        for (int i = 0; i < OriginalSocietyCandidates.GUILD_NAME_CAPACITY; i++) ids.add("guild-" + i);
        var original = FoundingGuildManifest.from(PLAN, FoundingGuildNames.allocate(PLAN, ids, List.of(), List.of()));
        var restored = FoundingGuildManifest.decode(original.encode());
        assertEquals(original, restored);
        assertArrayEquals(original.encode(), restored.encode());
        assertTrue(restored.matches(PLAN));
        assertFalse(restored.matches(original(317, null, Era.DEVELOPING, Population.NORMAL)));
        assertFalse(restored.matches(legacy(316)));
        Collections.shuffle(ids, new Random(316));
        assertEquals(original, FoundingGuildManifest.from(PLAN, FoundingGuildNames.allocate(PLAN, ids, List.of(), List.of())));
        for (String id : ids) assertEquals(original.names().get(id), restored.require(id));
        assertThrows(IllegalArgumentException.class, () -> restored.require("new-unmapped-definition"));
        assertThrows(UnsupportedOperationException.class, () -> restored.names().clear());
    }

    @Test void malformedFutureOrDuplicateDataIsRejected() {
        var names = FoundingGuildNames.allocate(PLAN, List.of("a", "b", "c"), List.of(), List.of());
        byte[] valid = FoundingGuildManifest.from(PLAN, names).encode();
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.decode(null));
        for (int n = 0; n < valid.length; n++) {
            byte[] cut = Arrays.copyOf(valid, n);
            assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.decode(cut));
        }
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.decode(Arrays.copyOf(valid, valid.length + 1)));
        for (int index : new int[]{0, 7, 11, 20}) {
            byte[] damaged = valid.clone(); damaged[index] = (byte) 255;
            assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.decode(damaged));
        }
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.from(PLAN, Map.of(
                "a", new FoundingGuildNames.Names("Twin", "Leader One"),
                "b", new FoundingGuildNames.Names("twin", "Leader Two"))));
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.from(legacy(316), names));
    }

    @Test void explicitEmptyInstitutionSchemaDoesNotReinterpretMalformedLegacyManifest() {
        var empty = FoundingGuildManifest.from(PLAN, Map.of());
        byte[] bytes = empty.encode();
        assertEquals(24, bytes.length);
        assertEquals(2, java.nio.ByteBuffer.wrap(bytes).getInt(4));
        assertEquals(empty, FoundingGuildManifest.decode(bytes));
        assertThrows(IllegalArgumentException.class, () -> empty.require("inactive-native-guild"));
        byte[] legacyZeroCount = bytes.clone();
        java.nio.ByteBuffer.wrap(legacyZeroCount).putInt(4, 1);
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.decode(legacyZeroCount));
        byte[] nonempty = FoundingGuildManifest.from(PLAN,
                Map.of("a", new FoundingGuildNames.Names("Guild A", "Leader A"))).encode();
        assertEquals(1, java.nio.ByteBuffer.wrap(nonempty).getInt(4));
        java.nio.ByteBuffer.wrap(nonempty).putInt(4, 2);
        assertThrows(IllegalArgumentException.class, () -> FoundingGuildManifest.decode(nonempty));
    }
}
