package com.huntersandgates.worldgen;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NewWorldCityHandoffTest {
    private static final Path WORLD = Path.of("isolated-city-creation", "new-world");
    private static final UUID OWNER = new UUID(812, 19);

    @BeforeEach void startWithoutPendingRequest() { NewWorldCityHandoff.cancel(); }
    @AfterEach void clearPendingRequest() { NewWorldCityHandoff.cancel(); }

    @Test void enabledRequestReachesOnlyTheExactNormalizedWorldAndOwnerOnce() {
        Path equivalent = WORLD.resolve("unused").resolve("..").toAbsolutePath();
        NewWorldCityHandoff.stage(equivalent, OWNER, true);
        assertEquals(Optional.of(true), NewWorldCityHandoff.consume(WORLD.toAbsolutePath().normalize(), OWNER));
        assertTrue(NewWorldCityHandoff.consume(WORLD, OWNER).isEmpty());
        assertFalse(NewWorldCityHandoff.consume(WORLD, OWNER).orElse(false));
    }

    @Test void wrongWorldOrOwnerConsumesTheStaleRequestInsteadOfLeakingItLater() {
        NewWorldCityHandoff.stage(WORLD, OWNER, true);
        assertTrue(NewWorldCityHandoff.consume(WORLD.resolveSibling("another-world"), OWNER).isEmpty());
        assertTrue(NewWorldCityHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldCityHandoff.stage(WORLD, OWNER, true);
        assertTrue(NewWorldCityHandoff.consume(WORLD, new UUID(812, 20)).isEmpty());
        assertTrue(NewWorldCityHandoff.consume(WORLD, OWNER).isEmpty());
    }

    @Test void cancellationExplicitDisableAndLatestDraftKeepTheDefaultOff() {
        assertFalse(NewWorldCityHandoff.consume(WORLD, OWNER).orElse(false));
        NewWorldCityHandoff.stage(WORLD, OWNER, true);
        NewWorldCityHandoff.cancel();
        assertFalse(NewWorldCityHandoff.consume(WORLD, OWNER).orElse(false));
        NewWorldCityHandoff.stage(WORLD, OWNER, true);
        NewWorldCityHandoff.stage(WORLD, OWNER, false);
        assertEquals(Optional.of(false), NewWorldCityHandoff.consume(WORLD, OWNER),
                "An explicit disabled selection is retained as a request, not confused with missing state");
        assertTrue(NewWorldCityHandoff.consume(WORLD, OWNER).isEmpty());
        Path latestWorld = WORLD.resolveSibling("latest-world");
        NewWorldCityHandoff.stage(WORLD, OWNER, true);
        NewWorldCityHandoff.stage(latestWorld, OWNER, false);
        assertEquals(Optional.of(false), NewWorldCityHandoff.consume(latestWorld, OWNER));
        assertFalse(NewWorldCityHandoff.consume(WORLD, OWNER).orElse(false));
    }
}
