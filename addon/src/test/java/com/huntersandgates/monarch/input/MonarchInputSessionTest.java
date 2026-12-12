package com.huntersandgates.monarch.input;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Action.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Kind.*;

/** Input admission controls only; no native payment/gameplay qualification. */
class MonarchInputSessionTest {
    private static final UUID EPOCH=UUID.fromString("2fb4ec2d-ae89-44f2-85d4-e403d6c2e8ba");
    private final List<MonarchInputArbiter.Intent> events=new ArrayList<>();
    private final AtomicBoolean nativeContext=new AtomicBoolean(true);
    private MonarchInputSession input;
    private long sequence;
    @BeforeEach void start(){input=new MonarchInputSession(EPOCH,nativeContext::get,events::add);}
    private boolean send(MonarchInputArbiter.Action action,MonarchInputArbiter.Kind kind,long gesture,long tick){
        return input.receive(new MonarchInputCommand(EPOCH,++sequence,action.position,kind.ordinal(),gesture),tick);
    }
    @Test void aHeldIntentAttemptsAtMostOncePerTickAndExpiresWithoutHeartbeat(){
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,1,0));
        input.tick(0);input.tick(1);input.tick(1);
        assertEquals(2,events.size());
        input.tick(16);
        assertEquals(CANCEL,events.getLast().kind());
        assertFalse(send(PRIMARY_CAST,HOLD_HEARTBEAT,1,17));
        assertFalse(send(PRIMARY_CAST,HOLD_BEGIN,1,18));
        int before=events.size();input.tick(100);assertEquals(before,events.size());
    }
    @Test void aLateOrWrongEpochPacketCannotReplayOrPoisonTheLiveSequence(){
        assertFalse(input.receive(new MonarchInputCommand(UUID.randomUUID(),Long.MAX_VALUE,12,PRESS.ordinal(),1),0));
        var first=new MonarchInputCommand(EPOCH,1,12,PRESS.ordinal(),1);
        assertTrue(input.receive(first,0));assertFalse(input.receive(first,1));
        sequence=1;assertFalse(send(EMERGENCY,PRESS,1,2));assertTrue(send(EMERGENCY,PRESS,2,3));
    }
    @Test void openingAnInteractionStopsHeldNewCastsAndCannotCastOnItsOwn(){
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,1,0));assertTrue(send(FORMATION,OPEN_WHEEL,2,1));
        assertEquals(List.of(HOLD_BEGIN,CANCEL,OPEN_WHEEL),events.stream().map(MonarchInputArbiter.Intent::kind).toList());
        assertFalse(send(EMERGENCY,PRESS,3,2));input.tick(3);
        assertTrue(send(FORMATION,SAVE_WHEEL,2,4));
        assertEquals(SAVE_WHEEL,events.getLast().kind());
        assertFalse(send(EMERGENCY,PRESS,3,5));
        assertTrue(send(EMERGENCY,PRESS,4,5));
    }
    @Test void rejectedMenuInputIsNotDeferredUntilGameplayResumes(){
        nativeContext.set(false);assertFalse(send(UTILITY,TAP,1,0));
        nativeContext.set(true);assertFalse(send(UTILITY,TAP,1,1));
        assertTrue(send(UTILITY,TAP,2,2));assertEquals(1,events.size());
    }
    @Test void cancellingAnOlderGestureCannotStopANewerHeldSource(){
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,1,0));assertTrue(send(PRIMARY_CAST,HOLD_END,1,1));
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,2,2));assertTrue(send(PRIMARY_CAST,CANCEL,1,3));
        input.tick(4);assertEquals(2,events.getLast().gesture());assertEquals(HOLD_BEGIN,events.getLast().kind());
    }
    @Test void expiredWheelAndPrecisionReleaseCannotCommitASelectionOrTravel(){
        assertTrue(send(MOBILITY,BEGIN_PRECISION,1,0));input.tick(41);
        assertFalse(send(MOBILITY,COMMIT_PRECISION,1,42));
        assertEquals(CANCEL,events.getLast().kind());
    }
    @Test void rateBoundCannotPreventStoppingTheExistingHeldInput(){
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,1,0));
        for(int i=2;i<34;i++)assertTrue(send(EMERGENCY,PRESS,i,1));
        assertFalse(send(EMERGENCY,PRESS,34,1));
        assertTrue(send(PRIMARY_CAST,HOLD_END,1,1));input.tick(2);
        assertEquals(HOLD_END,events.getLast().kind());
    }
    @Test void repeatedReleaseAndBeginCannotBypassTheSessionTickLimit(){
        for(int gesture=1;gesture<=10;gesture++){
            assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,gesture,0));
            assertTrue(send(PRIMARY_CAST,HOLD_END,gesture,0));
        }
        assertEquals(1,events.stream().filter(e->e.kind()==HOLD_BEGIN).count());
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,11,0));input.tick(0);
        assertEquals(1,events.stream().filter(e->e.kind()==HOLD_BEGIN).count());
        input.tick(1);input.tick(1);
        assertEquals(2,events.stream().filter(e->e.kind()==HOLD_BEGIN).count());
    }
    @Test void retirementCannotBeReversedByFreshInputOrHeartbeat(){
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,1,0));input.retire();
        assertFalse(send(PRIMARY_CAST,HOLD_HEARTBEAT,1,1));assertFalse(send(PRIMARY_CAST,HOLD_BEGIN,2,2));
        assertEquals(CANCEL,events.getLast().kind());
    }
    private MonarchWheelChoiceCommand choice(long gesture,long tickRevision){
        return new MonarchWheelChoiceCommand(EPOCH,++sequence,FORMATION.position,gesture,tickRevision,0,1);
    }
    @Test void selectionRequiresTheCurrentMatchingUnexpiredWheelAndSharesSequence(){
        int[] writes={0};
        assertFalse(input.receiveChoice(choice(1,0),0,c->{writes[0]++;return true;}));
        assertTrue(send(FORMATION,OPEN_WHEEL,2,1));
        assertFalse(input.receiveChoice(choice(3,0),2,c->{writes[0]++;return true;}));
        var accepted=choice(2,0);
        assertTrue(input.receiveChoice(accepted,3,c->{writes[0]++;return true;}));
        assertFalse(input.receiveChoice(accepted,4,c->{writes[0]++;return true;}));
        assertFalse(send(FORMATION,SAVE_WHEEL,2,5));
        assertEquals(1,writes[0]);assertEquals(1,events.size());
    }
    @Test void rejectedNativeRevisionStillConsumesTheWheelWithoutCasting(){
        assertTrue(send(FORMATION,OPEN_WHEEL,1,0));
        assertFalse(input.receiveChoice(choice(1,99),1,c->false));
        assertFalse(input.receiveChoice(choice(1,0),2,c->fail("Denied edit cannot retry a finished gesture")));
        assertEquals(List.of(OPEN_WHEEL),events.stream().map(MonarchInputArbiter.Intent::kind).toList());
    }
    @Test void choiceCannotSurviveContextLossExpiryOrRetirement(){
        assertTrue(send(FORMATION,OPEN_WHEEL,1,0));nativeContext.set(false);
        assertFalse(input.receiveChoice(choice(1,0),1,c->fail("Context lost")));
        nativeContext.set(true);assertTrue(send(FORMATION,OPEN_WHEEL,2,2));
        assertFalse(input.receiveChoice(choice(2,0),43,c->fail("Expired wheel")));
        assertTrue(send(FORMATION,OPEN_WHEEL,3,44));input.retire();
        assertFalse(input.receiveChoice(choice(3,0),45,c->fail("Retired session")));
    }
    @Test void wheelEditsShareTheInputFloodBoundAndCannotLeaveACastHeld(){
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,1,0));
        assertTrue(send(FORMATION,OPEN_WHEEL,2,1));
        for(int i=0;i<31;i++)assertTrue(send(FORMATION,HOLD_HEARTBEAT,2,1));
        assertFalse(input.receiveChoice(choice(2,0),1,c->fail("Over message budget")));
        int before=events.size();input.tick(2);assertEquals(before,events.size());
        assertFalse(input.receiveChoice(choice(2,0),3,c->fail("Flooded release already consumed")));
    }
    @Test void nativeChoiceCallbackCannotReenterTheSameLease(){
        assertTrue(send(FORMATION,OPEN_WHEEL,1,0));
        assertTrue(input.receiveChoice(choice(1,0),1,c->{
            assertFalse(input.receiveChoice(choice(1,0),1,nested->fail("Lease must be removed before callback")));
            input.retire();return true;
        }));
        assertFalse(send(FORMATION,OPEN_WHEEL,2,2));
    }
    @Test void floodedInputsAndStopPacketsCannotRepeatNativeAdmissionWork(){
        int[] lookups={0};
        input=new MonarchInputSession(EPOCH,()->{lookups[0]++;return true;},events::add);
        assertTrue(send(PRIMARY_CAST,HOLD_BEGIN,1,0));
        for(int gesture=2;gesture<=33;gesture++)assertTrue(send(EMERGENCY,PRESS,gesture,1));
        int bounded=lookups[0];
        for(int gesture=34;gesture<1034;gesture++)assertFalse(send(EMERGENCY,PRESS,gesture,1));
        assertTrue(send(PRIMARY_CAST,HOLD_END,1,1));
        for(int i=0;i<100;i++)assertTrue(send(PRIMARY_CAST,CANCEL,1,1));
        assertEquals(bounded,lookups[0]);
        assertEquals(HOLD_END,events.getLast().kind());
    }
    @Test void unmatchedAndFloodedChoicesNeverPerformNativeAdmissionOrWrite(){
        int[] lookups={0};
        input=new MonarchInputSession(EPOCH,()->{lookups[0]++;return true;},events::add);
        for(int i=0;i<100;i++)assertFalse(input.receiveChoice(choice(1,0),0,c->fail("No original wheel")));
        assertEquals(0,lookups[0]);
        assertTrue(send(FORMATION,OPEN_WHEEL,2,1));
        for(int i=0;i<31;i++)assertTrue(send(FORMATION,HOLD_HEARTBEAT,2,1));
        int bounded=lookups[0];
        assertFalse(input.receiveChoice(choice(2,0),1,c->fail("Flooded choice")));
        assertEquals(bounded,lookups[0]);
        assertFalse(input.receiveChoice(choice(2,0),2,c->fail("Consumed choice")));
        assertEquals(bounded,lookups[0]);
    }
}
