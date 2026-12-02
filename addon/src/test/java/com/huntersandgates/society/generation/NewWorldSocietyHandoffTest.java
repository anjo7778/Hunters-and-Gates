package com.huntersandgates.society.generation;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.SocietyGenerationSettings.EventIntensity;

class NewWorldSocietyHandoffTest {
    private static final UUID OWNER = new UUID(316, 1);
    private static final Path WORLD = Path.of("worlds", "original");
    private static final SocietyGenerationDraft DRAFT = new SocietyGenerationDraft(Mode.ORIGINAL, null,
            Era.FIRST_AWAKENING, Population.SMALL, true, true, true, EventIntensity.NORMAL, true);

    @AfterEach void clear() { NewWorldSocietyHandoff.cancel(); }

    @Test void oneShotOnlyForExactWorldOwnerAndFreshLevel() {
        NewWorldSocietyHandoff.stage(WORLD, OWNER, DRAFT);
        assertEquals(DRAFT, NewWorldSocietyHandoff.consume(WORLD.resolve("."), OWNER, true).orElseThrow());
        assertTrue(NewWorldSocietyHandoff.consume(WORLD, OWNER, true).isEmpty());
    }

    @Test void staleWrongOwnerWrongWorldAndCancellationCannotLeak() {
        NewWorldSocietyHandoff.stage(WORLD, OWNER, DRAFT);
        assertTrue(NewWorldSocietyHandoff.consume(WORLD, OWNER, false).isEmpty());
        assertTrue(NewWorldSocietyHandoff.consume(WORLD, OWNER, true).isEmpty());
        NewWorldSocietyHandoff.stage(WORLD, OWNER, DRAFT);
        assertTrue(NewWorldSocietyHandoff.consume(WORLD, new UUID(316, 2), true).isEmpty());
        assertTrue(NewWorldSocietyHandoff.consume(WORLD, OWNER, true).isEmpty());
        NewWorldSocietyHandoff.stage(WORLD, OWNER, DRAFT);
        assertTrue(NewWorldSocietyHandoff.consume(Path.of("worlds", "other"), OWNER, true).isEmpty());
        assertTrue(NewWorldSocietyHandoff.consume(WORLD, OWNER, true).isEmpty());
        NewWorldSocietyHandoff.stage(WORLD, OWNER, DRAFT);
        NewWorldSocietyHandoff.cancel();
        assertTrue(NewWorldSocietyHandoff.consume(WORLD, OWNER, true).isEmpty());
    }

    @Test void worldSeedResolvedOnlyOnServerAndExplicitZeroIsPreserved() {
        assertNotEquals(DRAFT.resolve(1).plan().seed(), DRAFT.resolve(2).plan().seed());
        var explicit = new SocietyGenerationDraft(Mode.ORIGINAL, 0L, Era.VETERAN, Population.LARGE,
                true, false, true, EventIntensity.OFF, false);
        assertEquals(0L, explicit.resolve(99).plan().seed());
        assertEquals(explicit.resolve(99), explicit.resolve(-7));
        assertThrows(IllegalArgumentException.class, () -> new SocietyGenerationDraft(Mode.LEGACY, 0L,
                Era.DEVELOPING, Population.SMALL, true, true, true, EventIntensity.NORMAL, true));
    }
}
