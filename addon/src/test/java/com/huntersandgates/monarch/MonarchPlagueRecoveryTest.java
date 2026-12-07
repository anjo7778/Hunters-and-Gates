package com.huntersandgates.monarch;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchPlagueRecoveryTest {
    @Test void extinctionWaitsAndCannotReusePreviousCarriers() {
        var recovery = new MonarchPlagueRecovery();
        var old = UUID.randomUUID();
        var fresh = UUID.randomUUID();
        recovery.recordCarrier(old);
        recovery.observe(100, true, false);
        assertFalse(recovery.canReseed(200, fresh));
        recovery.observe(200, true, true);
        assertFalse(recovery.canReseed(239, fresh));
        assertFalse(recovery.canReseed(240, old));
        assertTrue(recovery.canReseed(240, fresh));
        recovery.consume();
        recovery.recordCarrier(fresh);
        recovery.observe(300, true, true);
        assertFalse(recovery.canReseed(400, UUID.randomUUID()));
    }

    @Test void clockRollbackOrRestoredCarrierRestartsTheWait() {
        var recovery = new MonarchPlagueRecovery();
        var fresh = UUID.randomUUID();
        recovery.observe(100, false, true);
        assertFalse(recovery.canReseed(200, fresh));
        recovery.observe(200, true, true);
        recovery.observe(210, true, false);
        recovery.observe(215, true, true);
        assertFalse(recovery.canReseed(240, fresh));
        recovery.observe(100, true, true);
        assertFalse(recovery.canReseed(139, fresh));
        assertTrue(recovery.canReseed(140, fresh));
    }

    @Test void historyNeverForgetsOldCarriersToCreateNewRecoveryPrivileges() {
        var recovery = new MonarchPlagueRecovery();
        for (int i = 0; i < MonarchPlagueRecovery.HISTORY_LIMIT; i++) recovery.recordCarrier(new UUID(1, i));
        recovery.observe(0, true, true);
        assertTrue(recovery.canReseed(40, new UUID(2, 0)));
        recovery.recordCarrier(new UUID(1, 0));
        assertTrue(recovery.canReseed(40, new UUID(2, 0)));
        recovery.recordCarrier(new UUID(2, 0));
        assertFalse(recovery.canReseed(40, new UUID(3, 0)));
        assertFalse(recovery.canReseed(40, null));
    }
}
