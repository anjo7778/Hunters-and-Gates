package com.huntersandgates.story;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class StoryProjectionTest {
    @Test void rememberedGateRoundTripsWithoutInventingCurrentAvailability() {
        var memory = new StoryGateMemory(1, UUID.randomUUID(), "minecraft:overworld", 37, 65, -19, 4, 7);
        assertEquals(memory, StoryGateMemory.read(memory.write()).orElseThrow());
        assertEquals("37, 65, -19 (minecraft:overworld)", memory.location());
        assertFalse(memory.write().contains("available"));
    }
    @Test void unknownMalformedAndCoercedGateRecordsAreRejected() {
        String valid = new StoryGateMemory(1, UUID.randomUUID(), "minecraft:overworld", 1, 64, 2, 1, 5).write();
        for (String invalid : List.of("", "null", "[]", "{", " ".repeat(1025),
                valid.replace("\"schema\":1", "\"schema\":2"),
                valid.replace("\"x\":1", "\"x\":4294967297"),
                valid.replace("\"x\":1", "\"x\":1.2"),
                valid.replace("\"x\":1", "\"x\":\"1\""),
                valid.replace("\"instance\":1", "\"instance\":0"),
                valid.replace("\"lastSeenDay\":5", "\"lastSeenDay\":9223372036854775808"),
                valid.replace("{", "{\"schema\":1,"),
                valid.replace("{", "{\"gate\":\"00000000-0000-0000-0000-000000000001\","),
                valid.replace("{", "{\"future\":1,")))
            assertTrue(StoryGateMemory.read(invalid).isEmpty(), invalid);
    }
    @Test void projectionHasStableRoundTripAndDefensiveCopies() {
        var journal = new ArrayList<>(List.of("Day 1 - Began a journal."));
        var view = sample(journal);
        journal.clear();
        assertEquals(1, view.journal().size());
        assertThrows(UnsupportedOperationException.class, () -> view.journal().add("Changed"));
        assertEquals(view, StoryView.read(view.write()).orElseThrow());
    }
    @Test void malformedAndOversizedViewsFailClosed() {
        for (String value : List.of("null", "{}", "[]", "{", "x".repeat(StoryView.MAX_CHARS + 1)))
            assertTrue(StoryView.read(value).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> sample(List.of("Invalid\nrecord")));
        assertThrows(IllegalArgumentException.class, () -> sample(java.util.Collections.nCopies(33, "record")));
        assertFalse(StoryView.unavailable().healthy());
    }
    private static StoryView sample(List<String> journal) {
        return new StoryView(true, true, true, 1, "First Awakening", "Your beginning", "Follow your lead.",
                "Complete real expeditions.", "", "AVAILABLE", "UNDECIDED", "first_awakening_intro",
                List.of(new StoryView.Line("first_awakening_intro_1", "Journal", "Your own journey begins.",
                        "huntersgates:narrator", "huntersgates:story.first_awakening_intro.first_awakening_intro_1")), journal, List.of());
    }
}
