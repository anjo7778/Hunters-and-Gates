package com.huntersandgates.client.settings;

import com.huntersandgates.client.settings.CityTerminalRequestState.Kind;
import com.huntersandgates.client.settings.CityTerminalRequestState.Phase;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityTerminalRequestStateTest {
    private static final long TIMEOUT=CityTerminalRequestState.TIMEOUT_NANOS;

    @Test void pendingRequestCannotBeReplacedOrCompletedByAnUnrelatedReply() {
        var state=new CityTerminalRequestState();
        assertEquals(Phase.READY,state.phase());assertTrue(state.canRead());assertTrue(state.canAct());
        assertFalse(state.acceptReply(0,100));assertFalse(state.begin(-1,Kind.READ,100));
        assertTrue(state.begin(4,Kind.READ,100));
        assertEquals(Phase.PENDING,state.phase());assertFalse(state.canRead());assertFalse(state.canAct());
        assertFalse(state.begin(5,Kind.READ,101));assertFalse(state.begin(6,Kind.MUTATION,102));
        assertFalse(state.acceptReply(3,103));assertFalse(state.acceptReply(5,104));
        assertEquals(Phase.PENDING,state.phase());assertFalse(state.refreshRequired());
        assertTrue(state.acceptReply(4,105));
        assertEquals(Phase.READY,state.phase());assertFalse(state.acceptReply(4,106));
        assertFalse(state.begin(4,Kind.READ,107));assertFalse(state.begin(2,Kind.READ,108));
        assertTrue(state.begin(5,Kind.MUTATION,109),"A rejected pending replacement must not consume its request ID");
    }

    @Test void timelyExactMutationReplyRestoresActionsWithoutAnExtraRead() {
        var state=new CityTerminalRequestState();assertTrue(state.begin(1,Kind.MUTATION,500));
        assertTrue(state.acceptReply(1,500+TIMEOUT-1));
        assertEquals(Phase.READY,state.phase());assertFalse(state.refreshRequired());
        assertTrue(state.canRead());assertTrue(state.canAct());
        assertFalse(state.expire(500+TIMEOUT));
        assertTrue(state.begin(2,Kind.MUTATION,500+TIMEOUT));
    }

    @Test void timeoutUnlocksReadsButKeepsMutationAndShortcutActionsBlockedUntilAReadReply() {
        var state=new CityTerminalRequestState();assertTrue(state.begin(1,Kind.MUTATION,100));
        assertFalse(state.expire(100+TIMEOUT-1));assertEquals(Phase.PENDING,state.phase());
        assertTrue(state.expire(100+TIMEOUT));assertFalse(state.expire(101+TIMEOUT));
        assertEquals(Phase.REFRESH_REQUIRED,state.phase());assertTrue(state.refreshRequired());
        assertTrue(state.canRead());assertFalse(state.canAct());
        assertFalse(state.begin(2,Kind.MUTATION,102+TIMEOUT));
        assertEquals(Phase.REFRESH_REQUIRED,state.phase(),"Expiring a request must not automatically send a replacement");
        assertTrue(state.begin(2,Kind.READ,103+TIMEOUT));
        assertEquals(Phase.PENDING,state.phase());assertTrue(state.refreshRequired());assertFalse(state.canAct());
        assertTrue(state.acceptReply(2,104+TIMEOUT));
        assertEquals(Phase.READY,state.phase());assertFalse(state.refreshRequired());assertTrue(state.canAct());
    }

    @Test void lateMutationReplyCannotClearANewerReadOrItsNeedToRefresh() {
        var state=new CityTerminalRequestState();assertTrue(state.begin(10,Kind.MUTATION,0));
        assertTrue(state.expire(TIMEOUT));assertTrue(state.begin(11,Kind.READ,TIMEOUT+1));
        assertFalse(state.acceptReply(10,TIMEOUT+2));assertFalse(state.acceptReply(12,TIMEOUT+3));
        assertEquals(Phase.PENDING,state.phase());assertTrue(state.refreshRequired());
        assertFalse(state.canRead());assertFalse(state.canAct());
        assertTrue(state.acceptReply(11,TIMEOUT+4));
        assertEquals(Phase.READY,state.phase());assertFalse(state.refreshRequired());
        assertFalse(state.acceptReply(10,TIMEOUT+5));assertFalse(state.acceptReply(11,TIMEOUT+6));
        assertEquals(Phase.READY,state.phase());assertTrue(state.canAct());
    }

    @Test void repeatedReadTimeoutsPreserveRecoveryUntilTheCurrentReadActuallyReplies() {
        var state=new CityTerminalRequestState();assertTrue(state.begin(1,Kind.READ,0));
        assertTrue(state.expire(TIMEOUT));assertTrue(state.refreshRequired());
        assertTrue(state.begin(2,Kind.READ,TIMEOUT));assertTrue(state.refreshRequired());
        assertTrue(state.expire(2*TIMEOUT));
        assertEquals(Phase.REFRESH_REQUIRED,state.phase());assertTrue(state.canRead());assertFalse(state.canAct());
        assertFalse(state.acceptReply(1,2*TIMEOUT+1));
        assertFalse(state.begin(3,Kind.MUTATION,2*TIMEOUT+3));
        assertTrue(state.begin(3,Kind.READ,2*TIMEOUT+4));
        assertFalse(state.acceptReply(2,2*TIMEOUT+5));assertTrue(state.refreshRequired());
        assertTrue(state.acceptReply(3,2*TIMEOUT+6));
        assertEquals(Phase.READY,state.phase());assertTrue(state.canAct());assertFalse(state.refreshRequired());
    }

    @Test void latestLateReadReplyIsAcceptedOnceWithoutDependingOnAScreenTick() {
        var state=new CityTerminalRequestState();assertTrue(state.begin(1,Kind.READ,0));
        assertTrue(state.acceptReply(1,TIMEOUT),"The exact latest reply remains authoritative after the wait expires");
        assertEquals(Phase.READY,state.phase());assertFalse(state.refreshRequired());assertTrue(state.canAct());
        assertFalse(state.acceptReply(1,TIMEOUT+1));assertFalse(state.expire(2*TIMEOUT));
    }

    @Test void latestLateReadReplyRecoversAfterAnExplicitTimeoutAndRejectedMutation() {
        var state=new CityTerminalRequestState();assertTrue(state.begin(4,Kind.READ,100));
        assertTrue(state.expire(100+TIMEOUT));
        assertEquals(Phase.REFRESH_REQUIRED,state.phase());assertTrue(state.canRead());assertFalse(state.canAct());
        assertFalse(state.acceptReply(3,101+TIMEOUT));assertFalse(state.acceptReply(5,102+TIMEOUT));
        assertFalse(state.begin(5,Kind.MUTATION,103+TIMEOUT));
        assertTrue(state.acceptReply(4,104+TIMEOUT),"A rejected action must not retire the outstanding read");
        assertEquals(Phase.READY,state.phase());assertTrue(state.canAct());assertFalse(state.refreshRequired());
        assertFalse(state.acceptReply(4,105+TIMEOUT));
        assertTrue(state.begin(5,Kind.MUTATION,106+TIMEOUT));
    }

    @Test void latestLateMutationReplyIsDisplayedOnceButStillRequiresTheRecoveryRead() {
        for(boolean screenExpiredFirst:new boolean[]{false,true}) {
            var state=new CityTerminalRequestState();assertTrue(state.begin(10,Kind.MUTATION,0));
            if(screenExpiredFirst)assertTrue(state.expire(TIMEOUT));
            assertTrue(state.acceptReply(10,TIMEOUT+1));
            assertEquals(Phase.REFRESH_REQUIRED,state.phase());assertTrue(state.refreshRequired());
            assertTrue(state.canRead());assertFalse(state.canAct());
            assertFalse(state.acceptReply(10,TIMEOUT+2));assertFalse(state.expire(2*TIMEOUT));
            assertFalse(state.begin(11,Kind.MUTATION,2*TIMEOUT+1));
            assertTrue(state.begin(11,Kind.READ,2*TIMEOUT+2));
            assertFalse(state.acceptReply(10,2*TIMEOUT+3));
            assertTrue(state.acceptReply(11,2*TIMEOUT+4));assertTrue(state.canAct());
        }
    }

    @Test void newerReadPermanentlySupersedesExpiredReplyEvenAfterItAlsoTimesOut() {
        var state=new CityTerminalRequestState();assertTrue(state.begin(1,Kind.READ,0));
        assertTrue(state.begin(2,Kind.READ,TIMEOUT));
        assertFalse(state.acceptReply(1,2*TIMEOUT));
        assertEquals(Phase.REFRESH_REQUIRED,state.phase());assertTrue(state.canRead());assertFalse(state.canAct());
        assertFalse(state.acceptReply(3,2*TIMEOUT+1));
        assertTrue(state.acceptReply(2,2*TIMEOUT+2));
        assertFalse(state.acceptReply(1,2*TIMEOUT+3));assertFalse(state.acceptReply(2,2*TIMEOUT+4));
        assertEquals(Phase.READY,state.phase());assertTrue(state.canAct());
    }

    @Test void newRequestEnforcesTheDeadlineWithoutDependingOnAScreenTick() {
        var lateAction=new CityTerminalRequestState();assertTrue(lateAction.begin(1,Kind.MUTATION,0));
        assertFalse(lateAction.begin(2,Kind.MUTATION,TIMEOUT));
        assertEquals(Phase.REFRESH_REQUIRED,lateAction.phase());
        assertTrue(lateAction.begin(2,Kind.READ,TIMEOUT+1));
        assertTrue(lateAction.acceptReply(2,TIMEOUT+2));assertTrue(lateAction.canAct());
    }

    @Test void timeoutUsesElapsedMonotonicTimeAcrossSignedNanoTimeWraparound() {
        long start=Long.MAX_VALUE-TIMEOUT/2;
        var state=new CityTerminalRequestState();assertTrue(state.begin(1,Kind.READ,start));
        assertTrue(start+TIMEOUT<0,"This fixture crosses the signed timestamp boundary");
        assertFalse(state.expire(start+TIMEOUT-1));assertEquals(Phase.PENDING,state.phase());
        assertTrue(state.expire(start+TIMEOUT));assertEquals(Phase.REFRESH_REQUIRED,state.phase());
        assertTrue(state.acceptReply(1,start+TIMEOUT+1));assertEquals(Phase.READY,state.phase());
        assertTrue(state.begin(2,Kind.READ,start+TIMEOUT+1));
        assertTrue(state.acceptReply(2,start+TIMEOUT+2));assertEquals(Phase.READY,state.phase());
    }
}
