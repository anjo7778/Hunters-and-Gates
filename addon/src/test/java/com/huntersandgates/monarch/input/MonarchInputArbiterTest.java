package com.huntersandgates.monarch.input;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Action.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Kind.*;

class MonarchInputArbiterTest {
    @Test void nativeSessionRejectsReusedSettingsGestureButAcceptsSharedSequencePrimary(){
        var epoch=java.util.UUID.randomUUID();var wire=new java.util.concurrent.atomic.AtomicLong();
        var actual=new ArrayList<MonarchInputArbiter.Intent>();var host=new MonarchInputSession(epoch,()->true,actual::add);
        long edit=wire.incrementAndGet();
        assertTrue(host.receive(new MonarchInputCommand(epoch,edit,FORMATION.position,OPEN_WHEEL.ordinal(),edit),0));
        assertTrue(host.receiveChoice(new MonarchWheelChoiceCommand(epoch,wire.incrementAndGet(),FORMATION.position,edit,0,0,1),0,choice->true));
        assertFalse(host.receive(new MonarchInputCommand(epoch,wire.incrementAndGet(),PRIMARY_CAST.position,HOLD_BEGIN.ordinal(),edit),1),
                "The original server replay guard correctly rejects the former independent local gesture1 after a settings edit");
        long[] tick={2};var fresh=new MonarchInputArbiter(intent->{
            assertTrue(host.receive(new MonarchInputCommand(epoch,wire.incrementAndGet(),intent.action().position,intent.kind().ordinal(),intent.gesture()),tick[0]));
        },wire::incrementAndGet);
        fresh.update(PRIMARY_CAST,false,1,true);fresh.update(PRIMARY_CAST,true,2,true);
        var pressed=actual.getLast();assertEquals(HOLD_BEGIN,pressed.kind());assertTrue(pressed.gesture()>edit);
        tick[0]=3;fresh.update(PRIMARY_CAST,false,3,true);assertEquals(HOLD_END,actual.getLast().kind());assertEquals(pressed.gesture(),actual.getLast().gesture());
        tick[0]=4;fresh.update(PRIMARY_CAST,true,4,true);assertEquals(HOLD_BEGIN,actual.getLast().kind());assertTrue(actual.getLast().gesture()>pressed.gesture());
    }
    @Test void aDelayedWheelKeepsItsGlobalGestureWhileOtherMessagesAdvance(){
        var wire=new java.util.concurrent.atomic.AtomicLong(100);var seen=new ArrayList<MonarchInputArbiter.Intent>();
        var fresh=new MonarchInputArbiter(seen::add,wire::incrementAndGet);
        fresh.update(FORMATION,false,0,true);fresh.update(FORMATION,true,1,true);wire.addAndGet(20);
        fresh.update(FORMATION,true,6,true);fresh.update(FORMATION,false,7,true);
        assertEquals(List.of(OPEN_WHEEL,SAVE_WHEEL),seen.stream().map(MonarchInputArbiter.Intent::kind).toList());
        assertEquals(101,seen.getFirst().gesture());assertEquals(seen.getFirst().gesture(),seen.getLast().gesture());
        fresh.update(FORMATION,true,8,true);fresh.update(FORMATION,true,13,true);assertEquals(122,seen.getLast().gesture());
    }
    @Test void anExternalGestureClockCannotRepeatOrReverseAnId(){
        var seen=new ArrayList<MonarchInputArbiter.Intent>();var fresh=new MonarchInputArbiter(seen::add,()->1);
        fresh.update(FOCUS,false,0,true);fresh.update(FOCUS,true,1,true);fresh.update(FOCUS,false,2,true);
        assertThrows(IllegalStateException.class,()->fresh.update(FOCUS,true,3,true));assertEquals(1,seen.size());
    }
    private final List<MonarchInputArbiter.Intent> events=new ArrayList<>();
    private MonarchInputArbiter input;
    @BeforeEach void start(){
        input=new MonarchInputArbiter(events::add);
        for(var action:MonarchInputArbiter.Action.values())input.update(action,false,0,true);
    }
    private List<MonarchInputArbiter.Kind> kinds(){return events.stream().map(MonarchInputArbiter.Intent::kind).toList();}
    @Test void primaryAuthorizesOneHeldSourceAndEndsWithoutAnotherTap(){
        input.update(PRIMARY_CAST,true,1,true);
        input.update(PRIMARY_CAST,true,6,true);
        input.update(PRIMARY_CAST,false,7,true);
        assertEquals(List.of(HOLD_BEGIN,HOLD_HEARTBEAT,HOLD_END),kinds());
        assertEquals(1,events.stream().map(MonarchInputArbiter.Intent::gesture).distinct().count());
    }
    @Test void wheelReleaseSavesWithoutDispatchingItsTapCast(){
        input.update(SECONDARY_CAST,true,1,true);
        input.update(SECONDARY_CAST,true,6,true);
        input.update(SECONDARY_CAST,false,7,true);
        assertEquals(List.of(OPEN_WHEEL,SAVE_WHEEL),kinds());
        events.clear();input.update(SECONDARY_CAST,true,8,true);input.update(SECONDARY_CAST,false,9,true);
        assertEquals(List.of(TAP),kinds());
    }
    @Test void focusLossCannotResumeAStillHeldCast(){
        input.update(PRIMARY_CAST,true,1,true);
        input.update(PRIMARY_CAST,true,2,false);
        input.update(PRIMARY_CAST,true,3,true);
        input.update(PRIMARY_CAST,true,15,true);
        assertEquals(List.of(HOLD_BEGIN,CANCEL),kinds());
        input.update(PRIMARY_CAST,false,16,true);input.update(PRIMARY_CAST,true,17,true);
        assertEquals(List.of(HOLD_BEGIN,CANCEL,HOLD_BEGIN),kinds());
        assertNotEquals(events.getFirst().gesture(),events.getLast().gesture());
    }
    @Test void initialHeldInputRequiresAReleaseBeforeAnyAuthorization(){
        var fresh=new MonarchInputArbiter(events::add);
        fresh.update(EMERGENCY,true,0,true);fresh.update(EMERGENCY,true,100,true);
        assertTrue(events.isEmpty());
        fresh.update(EMERGENCY,false,101,true);fresh.update(EMERGENCY,true,102,true);
        assertEquals(List.of(PRESS),kinds());
    }
    @Test void missingHoldPresentationCannotBecomeAnUnintendedTap(){
        input.update(AUTHORITY,true,1,true);input.update(AUTHORITY,false,30,true);
        assertEquals(List.of(CANCEL),kinds());
    }
    @Test void openingWheelStopsHeldCastIntentAndDoesNotResumeOnWheelClose(){
        input.update(PRIMARY_CAST,true,1,true);input.update(FORMATION,true,1,true);
        input.update(FORMATION,true,6,true);input.update(FORMATION,false,7,true);
        input.update(PRIMARY_CAST,true,8,true);input.update(PRIMARY_CAST,false,9,true);
        assertEquals(List.of(HOLD_BEGIN,CANCEL,OPEN_WHEEL,SAVE_WHEEL),kinds());
    }
    @Test void escapeCancelsSelectionAndReleaseCannotCast(){
        input.update(CONTROL,true,1,true);input.update(CONTROL,true,6,true);
        input.dismissWheel();input.update(CONTROL,false,7,true);
        assertEquals(List.of(OPEN_WHEEL,CANCEL),kinds());
    }
    @Test void precisionAndRecallHoldHaveExactlyTheirOwnReleaseBehavior(){
        input.update(MOBILITY,true,1,true);input.update(MOBILITY,true,6,true);input.update(MOBILITY,false,7,true);
        assertEquals(List.of(BEGIN_PRECISION,COMMIT_PRECISION),kinds());events.clear();
        input.update(RECALL,true,8,true);input.update(RECALL,true,13,true);input.update(RECALL,false,14,true);
        assertEquals(List.of(DISMISS_ALL),kinds());
    }
    @Test void aFormationTapNeverCastsAndEmergencyRespondsOnPressOnly(){
        input.update(FORMATION,true,1,true);input.update(FORMATION,false,2,true);
        assertTrue(events.isEmpty());
        input.update(EMERGENCY,true,3,true);input.update(EMERGENCY,true,4,true);input.update(EMERGENCY,false,5,true);
        assertEquals(List.of(PRESS),kinds());
    }
    @Test void closingANativeScreenMayReenterCancellationWithoutRecursionOrDuplicateIntents(){
        var ref=new java.util.concurrent.atomic.AtomicReference<MonarchInputArbiter>();
        var observed=new ArrayList<MonarchInputArbiter.Intent>();
        var fresh=new MonarchInputArbiter(intent->{observed.add(intent);if(intent.kind()==CANCEL)ref.get().cancel();});
        ref.set(fresh);for(var action:MonarchInputArbiter.Action.values())fresh.update(action,false,0,true);
        fresh.update(PRIMARY_CAST,true,1,true);fresh.cancel();
        assertEquals(List.of(HOLD_BEGIN,CANCEL),observed.stream().map(MonarchInputArbiter.Intent::kind).toList());
    }
    @Test void cancellationDuringPriorScreenTeardownCannotReopenTheNewWheel(){
        var ref=new java.util.concurrent.atomic.AtomicReference<MonarchInputArbiter>();
        var observed=new ArrayList<MonarchInputArbiter.Intent>();
        var fresh=new MonarchInputArbiter(intent->{observed.add(intent);
            if(intent.action()==PRIMARY_CAST&&intent.kind()==CANCEL)ref.get().cancel();});
        ref.set(fresh);for(var action:MonarchInputArbiter.Action.values())fresh.update(action,false,0,true);
        fresh.update(PRIMARY_CAST,true,1,true);fresh.update(FORMATION,true,1,true);fresh.update(FORMATION,true,6,true);
        assertFalse(observed.stream().anyMatch(e->e.kind()==OPEN_WHEEL));
        assertEquals(2,observed.stream().filter(e->e.kind()==CANCEL).count());
    }
    @Test void noClockReversalCanReplayAPriorGesture(){
        input.update(UTILITY,true,10,true);
        assertThrows(IllegalArgumentException.class,()->input.update(UTILITY,false,9,true));
    }
}
