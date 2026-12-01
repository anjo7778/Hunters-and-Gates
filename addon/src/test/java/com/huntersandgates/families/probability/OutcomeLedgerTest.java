package com.huntersandgates.families.probability;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OutcomeLedgerTest {
    @Test void failedInteractionCannotRerollAndUnknownVictimDoesNotConsumeRandomness() {
        var target=UUID.randomUUID(); var other=UUID.randomUUID(); var ledger=new OutcomeLedger(List.of(target,other),.5);
        AtomicInteger samples=new AtomicInteger();
        assertTrue(ledger.resolve(UUID.randomUUID(),()->{samples.incrementAndGet();return .1;}).isEmpty());
        assertFalse(ledger.resolve(target,()->{samples.incrementAndGet();return .9;}).orElseThrow().success());
        assertTrue(ledger.resolve(target,()->{samples.incrementAndGet();return 0;}).isEmpty());
        assertEquals(1,samples.get()); assertEquals(Set.of(other),ledger.pending());
    }
    @Test void oneSuccessConsumesTheWindowAndForfeitsEveryAlternative() {
        var targets=List.of(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID()); var ledger=new OutcomeLedger(targets,.5);
        assertTrue(ledger.resolve(targets.get(1),()->.2).orElseThrow().success()); assertTrue(ledger.settled());
        for(var target:targets) assertTrue(ledger.resolve(target,()->{throw new AssertionError("A settled window must not roll");}).isEmpty());
        assertEquals(1,ledger.attempts()); assertTrue(ledger.pending().isEmpty());
    }
    @Test void evenMaximumEligibleAttemptsCannotForceSuccess() {
        var targets=List.of(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID()); var ledger=new OutcomeLedger(targets,.6);
        for(var target:targets) assertFalse(ledger.resolve(target,()->.999).orElseThrow().success());
        assertTrue(ledger.settled()); assertEquals(3,ledger.attempts()); assertEquals(0,ledger.resolutions().stream().filter(OutcomeLedger.Resolution::success).count());
    }
    @Test void snapshotsAreImmutableAndMalformedDeclarationsFailClosed() {
        var target=UUID.randomUUID(); var input=new ArrayList<>(List.of(target)); var ledger=new OutcomeLedger(input,.5); input.clear();
        assertTrue(ledger.pending(target));
        assertThrows(UnsupportedOperationException.class,()->ledger.pending().clear());
        assertThrows(IllegalArgumentException.class,()->new OutcomeLedger(List.of(target,target),.5));
        assertThrows(IllegalArgumentException.class,()->new OutcomeLedger(List.of(),.5));
        assertThrows(IllegalArgumentException.class,()->new OutcomeLedger(List.of(target),Double.NaN));
        assertThrows(IllegalArgumentException.class,()->ledger.resolve(target,()->Double.NaN));
        assertTrue(ledger.pending(target)); assertEquals(0,ledger.attempts());
    }
}
