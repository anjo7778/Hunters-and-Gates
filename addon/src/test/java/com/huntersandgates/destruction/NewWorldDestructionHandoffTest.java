package com.huntersandgates.destruction;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NewWorldDestructionHandoffTest {
    private static final Path WORLD = Path.of("isolated-destruction-test", "new-world");
    private static final UUID OWNER = new UUID(7, 9);
    @AfterEach void cancel() { NewWorldDestructionHandoff.cancel(); }

    @Test void confirmedDraftIsBoundToItsNormalizedWorldAndConsumedExactlyOnce() {
        var policy = DestructionPolicy.defaults().withMode(DestructionPolicy.Mode.REALISTIC).withRepairDelay(48000);
        NewWorldDestructionHandoff.stage(WORLD, OWNER, policy);
        assertEquals(policy, NewWorldDestructionHandoff.consume(WORLD.toAbsolutePath().resolve(".").normalize(), OWNER).orElseThrow());
        assertTrue(NewWorldDestructionHandoff.consume(WORLD, OWNER).isEmpty());
    }
    @Test void wrongWorldOrOwnerConsumesTheStaleDraftWithoutChangingAnotherWorld() {
        var policy = DestructionPolicy.defaults().withMode(DestructionPolicy.Mode.UNRESTRICTED);
        NewWorldDestructionHandoff.stage(WORLD, OWNER, policy);
        assertTrue(NewWorldDestructionHandoff.consume(WORLD.resolveSibling("other-world"), OWNER).isEmpty());
        assertTrue(NewWorldDestructionHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldDestructionHandoff.stage(WORLD, OWNER, policy);
        assertTrue(NewWorldDestructionHandoff.consume(WORLD, new UUID(7, 10)).isEmpty());
        assertTrue(NewWorldDestructionHandoff.consume(WORLD, OWNER).isEmpty());
    }
    @Test void cancelAndReplacementKeepOnlyTheLastConfirmedDraft() {
        var first = DestructionPolicy.defaults().withMode(DestructionPolicy.Mode.REALISTIC);
        var second = first.withMode(DestructionPolicy.Mode.VISUAL);
        NewWorldDestructionHandoff.stage(WORLD, OWNER, first);
        NewWorldDestructionHandoff.cancel();
        assertTrue(NewWorldDestructionHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldDestructionHandoff.stage(WORLD, OWNER, first);
        NewWorldDestructionHandoff.stage(WORLD, OWNER, second);
        assertEquals(second, NewWorldDestructionHandoff.consume(WORLD, OWNER).orElseThrow());
    }
}
