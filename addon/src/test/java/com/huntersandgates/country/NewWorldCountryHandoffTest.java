package com.huntersandgates.country;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NewWorldCountryHandoffTest {
    private static final Path WORLD = Path.of("isolated-country-test", "new-world");
    private static final UUID OWNER = new UUID(5, 19);
    @AfterEach void clear() { NewWorldCountryHandoff.cancel(); }

    @Test void geometryDraftReachesOnlyTheConfirmedWorldAndOwnerOnce() {
        var config = new CountryConfig(12, 8192, 5);
        NewWorldCountryHandoff.stage(WORLD, OWNER, config);
        assertEquals(config, NewWorldCountryHandoff.consume(WORLD.toAbsolutePath().normalize(), OWNER).orElseThrow());
        assertTrue(NewWorldCountryHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldCountryHandoff.stage(WORLD, OWNER, config);
        assertTrue(NewWorldCountryHandoff.consume(WORLD.resolveSibling("other-world"), OWNER).isEmpty());
        assertTrue(NewWorldCountryHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldCountryHandoff.stage(WORLD, OWNER, config);
        assertTrue(NewWorldCountryHandoff.consume(WORLD, new UUID(5, 20)).isEmpty());
        assertTrue(NewWorldCountryHandoff.consume(WORLD, OWNER).isEmpty());
    }

    @Test void cancelAndReplacementCannotCarryAnOldDraftIntoLaterCreation() {
        NewWorldCountryHandoff.stage(WORLD, OWNER, new CountryConfig(3, 2048, 1));
        NewWorldCountryHandoff.cancel();
        assertTrue(NewWorldCountryHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldCountryHandoff.stage(WORLD, OWNER, CountryConfig.defaults());
        var latest = new CountryConfig(32, 65536, 8);
        NewWorldCountryHandoff.stage(WORLD, OWNER, latest);
        assertEquals(latest, NewWorldCountryHandoff.consume(WORLD, OWNER).orElseThrow());
    }
}
