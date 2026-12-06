package com.huntersandgates.client.settings;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class CityTerminalRequestStateTest {
    private static final String SHOP="f/0/0/shop/0";

    @Test void onlyTheExactOutstandingReplyReleasesControls(){
        var state=new CityTerminalRequestState(SHOP);
        assertTrue(state.ready());
        assertTrue(state.begin(1,false,100));
        assertFalse(state.ready());
        assertFalse(state.begin(2,true,101));
        assertFalse(state.accept("f/0/0/hospital/0",1));
        assertFalse(state.accept(SHOP,0));
        assertFalse(state.accept(SHOP,2));
        assertTrue(state.waiting());
        assertTrue(state.accept(SHOP,1));
        assertTrue(state.ready());
        assertFalse(state.accept(SHOP,1));
    }

    @Test void timeoutRequiresAnExplicitFreshReadBeforeAnotherMutation(){
        var state=new CityTerminalRequestState(SHOP);
        assertTrue(state.begin(10,false,500));
        assertFalse(state.expire(500+CityTerminalRequestState.TIMEOUT_NANOS-1));
        assertTrue(state.expire(500+CityTerminalRequestState.TIMEOUT_NANOS));
        assertFalse(state.waiting());
        assertTrue(state.refreshRequired());
        assertFalse(state.ready());
        assertFalse(state.accept(SHOP,10));
        assertFalse(state.begin(11,false,20_000_000_000L));
        assertTrue(state.begin(11,true,20_000_000_000L));
        assertFalse(state.accept(SHOP,10));
        assertTrue(state.waiting());
        assertTrue(state.accept(SHOP,11));
        assertFalse(state.refreshRequired());
        assertTrue(state.begin(12,false,20_000_000_001L));
    }

    @Test void aLostRefreshRemainsReadOnlyAndCannotResendThePurchase(){
        var state=new CityTerminalRequestState(SHOP);
        assertTrue(state.begin(1,false,0));
        assertTrue(state.expire(CityTerminalRequestState.TIMEOUT_NANOS));
        assertTrue(state.begin(2,true,CityTerminalRequestState.TIMEOUT_NANOS));
        assertTrue(state.expire(2*CityTerminalRequestState.TIMEOUT_NANOS));
        assertFalse(state.accept(SHOP,1));
        assertFalse(state.accept(SHOP,2));
        assertFalse(state.begin(3,false,2*CityTerminalRequestState.TIMEOUT_NANOS));
        assertTrue(state.begin(3,true,2*CityTerminalRequestState.TIMEOUT_NANOS));
        assertTrue(state.accept(SHOP,3));
        assertTrue(state.ready());
    }

    @Test void aNewScreenDoesNotAcceptAnOldScreensReply(){
        var state=new CityTerminalRequestState(SHOP);
        assertFalse(state.accept(SHOP,40));
        assertTrue(state.begin(41,true,0));
        assertFalse(state.accept(SHOP,40));
        assertTrue(state.accept(SHOP,41));
    }

    @Test void requestIdsCannotReplayAfterAnAcceptedOrTimedOutRequest(){
        var state=new CityTerminalRequestState(SHOP);
        assertFalse(state.begin(0,true,0));
        assertFalse(state.begin(-1,true,0));
        assertTrue(state.begin(7,true,0));
        assertTrue(state.accept(SHOP,7));
        assertFalse(state.begin(7,false,1));
        assertFalse(state.begin(6,true,1));
        assertTrue(state.begin(8,false,1));
        assertTrue(state.expire(1+CityTerminalRequestState.TIMEOUT_NANOS));
        assertFalse(state.begin(8,true,2*CityTerminalRequestState.TIMEOUT_NANOS));
    }

    @Test void elapsedTimeHandlesTheMonotonicClockWrapping(){
        var state=new CityTerminalRequestState(SHOP);
        long started=Long.MAX_VALUE-100;
        assertTrue(state.begin(1,true,started));
        assertFalse(state.expire(started+CityTerminalRequestState.TIMEOUT_NANOS-1));
        assertTrue(state.expire(started+CityTerminalRequestState.TIMEOUT_NANOS));
        assertTrue(state.refreshRequired());
    }

    @Test void idleScreensDoNotExpire(){
        var state=new CityTerminalRequestState(SHOP);
        assertFalse(state.expire(Long.MAX_VALUE));
        assertTrue(state.begin(1,true,0));
        assertTrue(state.accept(SHOP,1));
        assertFalse(state.expire(Long.MAX_VALUE));
        assertTrue(state.ready());
    }
}
