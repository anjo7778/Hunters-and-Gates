package com.huntersandgates.currency;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NewWorldCurrencyHandoffTest {
    private static final Path WORLD = Path.of("isolated-currency-test", "new-world");
    private static final UUID OWNER = new UUID(16, 42);
    @AfterEach void reset() { NewWorldCurrencyHandoff.cancel(); }

    @Test void confirmedChoiceUsesTheExactOwnerAndCanonicalWorldOnce() {
        NewWorldCurrencyHandoff.stage(WORLD, OWNER, NewWorldCurrencyHandoff.Choice.CREDITS);
        assertEquals(NewWorldCurrencyHandoff.Choice.CREDITS,
                NewWorldCurrencyHandoff.consume(WORLD.toAbsolutePath().normalize(), OWNER, true).orElseThrow());
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD, OWNER, true).isEmpty());
    }
    @Test void existingWorldCannotAcquireAStagedNewWorldCurrencyChoice() {
        NewWorldCurrencyHandoff.stage(WORLD, OWNER, NewWorldCurrencyHandoff.Choice.CREDITS);
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD, OWNER, false).isEmpty());
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD, OWNER, true).isEmpty(), "Rejected existing-world use also discards the stale choice");
    }
    @Test void mismatchOrCancellationCannotLeakIntoAnotherStartup() {
        NewWorldCurrencyHandoff.stage(WORLD, OWNER, NewWorldCurrencyHandoff.Choice.CLASSIC_GOLD);
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD.resolveSibling("other-world"), OWNER, true).isEmpty());
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD, OWNER, true).isEmpty());
        NewWorldCurrencyHandoff.stage(WORLD, OWNER, NewWorldCurrencyHandoff.Choice.CREDITS);
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD, new UUID(17, 43), true).isEmpty());
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD, OWNER, true).isEmpty());
        NewWorldCurrencyHandoff.stage(WORLD, OWNER, NewWorldCurrencyHandoff.Choice.CREDITS);
        NewWorldCurrencyHandoff.cancel();
        assertTrue(NewWorldCurrencyHandoff.consume(WORLD, OWNER, true).isEmpty());
    }
    @Test void classicChoiceRetainsGoldAndCreditsSelectTheActuallyPresentProvider() {
        assertEquals(CreditsLedger.Backend.LEGACY, NewWorldCurrencyHandoff.Choice.CLASSIC_GOLD.authority(false));
        assertEquals(CreditsLedger.Backend.LEGACY, NewWorldCurrencyHandoff.Choice.CLASSIC_GOLD.authority(true));
        assertEquals(CreditsLedger.Backend.BUILTIN, NewWorldCurrencyHandoff.Choice.CREDITS.authority(false));
        assertEquals(CreditsLedger.Backend.LIGHTMANS_CURRENCY, NewWorldCurrencyHandoff.Choice.CREDITS.authority(true));
    }
    @Test void laterConfirmedChoiceReplacesTheEarlierUnconsumedDraft() {
        NewWorldCurrencyHandoff.stage(WORLD, OWNER, NewWorldCurrencyHandoff.Choice.CREDITS);
        NewWorldCurrencyHandoff.stage(WORLD, OWNER, NewWorldCurrencyHandoff.Choice.CLASSIC_GOLD);
        assertEquals(NewWorldCurrencyHandoff.Choice.CLASSIC_GOLD, NewWorldCurrencyHandoff.consume(WORLD, OWNER, true).orElseThrow());
    }
}
