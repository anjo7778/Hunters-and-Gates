package com.huntersandgates.monarch.input;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Action.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Kind.*;

class MonarchInputArbiterTest {
    private final List<MonarchInputArbiter.Intent> events=new ArrayList<>();
    private MonarchInputArbiter input;
    @BeforeEach void start(){
        input=new MonarchInputArbiter(events::add);
        for(var action:MonarchInputArbiter.Action.values())input.update(action,false,0,true);
    }
    private List<MonarchInputArbiter.Kind> kinds(){return events.stream().map(MonarchInputArbiter.Intent::kind).toList();}
    private void frame(long tick,boolean focused,boolean allowed,MonarchInputArbiter.Action... physicallyDown){
        var keys=List.of(physicallyDown);
        for(var action:MonarchInputArbiter.Action.values())input.update(action,focused&&keys.contains(action),tick,allowed,focused);
    }
    @Test void repeatedUnfocusedTicksCannotResumeAPreviouslyHeldImmediateInput(){
        frame(1,true,true,EMERGENCY);
        frame(2,false,false,EMERGENCY);frame(3,false,false,EMERGENCY);
        frame(4,true,true,EMERGENCY);frame(9,true,true,EMERGENCY);
        assertEquals(List.of(PRESS,CANCEL),kinds());
        frame(10,true,true);frame(11,true,true,EMERGENCY);
        assertEquals(List.of(PRESS,CANCEL,PRESS),kinds());
        assertEquals(events.getFirst().gesture()+1,events.getLast().gesture());
    }
    @Test void keysFirstPressedWhileUnfocusedRequireAnObservedFocusedRelease(){
        frame(1,false,false);
        frame(2,false,false,MonarchInputArbiter.Action.values());frame(3,false,false,MonarchInputArbiter.Action.values());
        frame(4,true,true,MonarchInputArbiter.Action.values());frame(10,true,true,MonarchInputArbiter.Action.values());
        assertTrue(events.isEmpty());
        frame(11,true,true);assertTrue(events.isEmpty());
        frame(12,true,true,EMERGENCY);
        assertEquals(List.of(PRESS),kinds());assertEquals(1,events.getFirst().gesture());
    }
    @Test void unavailableFocusOverridesCachedGameplayAdmissionWithoutARelease(){
        frame(1,true,true,PRIMARY_CAST);
        frame(2,false,true,PRIMARY_CAST);frame(3,false,true);
        frame(4,true,true,PRIMARY_CAST);frame(10,true,true,PRIMARY_CAST);
        assertEquals(List.of(HOLD_BEGIN,CANCEL),kinds());
        frame(11,true,true);frame(12,true,true,PRIMARY_CAST);
        assertEquals(List.of(HOLD_BEGIN,CANCEL,HOLD_BEGIN),kinds());
    }
    @Test void focusedMenuReleaseStillClearsSuppressionBeforeTheNextGameplayPress(){
        frame(1,true,true,EMERGENCY);frame(2,false,false,EMERGENCY);frame(3,false,false,EMERGENCY);
        frame(4,true,false);frame(5,true,true,EMERGENCY);
        assertEquals(List.of(PRESS,CANCEL,PRESS),kinds());
    }
    @Test void focusLossCancelsAnExpandedWheelWithoutSavingOrTappingOnReturn(){
        frame(1,true,true,SECONDARY_CAST);frame(6,true,true,SECONDARY_CAST);
        frame(7,false,false,SECONDARY_CAST);frame(8,false,false,SECONDARY_CAST);
        frame(9,true,true,SECONDARY_CAST);frame(10,true,true);
        assertEquals(List.of(OPEN_WHEEL,CANCEL),kinds());
        frame(11,true,true,SECONDARY_CAST);frame(12,true,true);
        assertEquals(List.of(OPEN_WHEEL,CANCEL,TAP),kinds());
    }
    @Test void settingsAndPhysicalEdgesShareOneGestureNamespaceAcrossTheReplayWindow(){
        var epoch=java.util.UUID.randomUUID();long[] packet={0};long[] clock={0};
        var accepted=new ArrayList<MonarchInputArbiter.Intent>();
        var server=new MonarchInputSession(epoch,()->true,accepted::add);
        var client=new MonarchInputArbiter(intent->assertTrue(server.receive(new MonarchInputCommand(epoch,++packet[0],
                intent.action().position,intent.kind().ordinal(),intent.gesture()),clock[0])));
        for(var action:MonarchInputArbiter.Action.values())client.update(action,false,clock[0],true);
        client.update(PRIMARY_CAST,true,++clock[0],true);client.update(PRIMARY_CAST,false,++clock[0],true);
        long first=accepted.getFirst().gesture();
        for(int edit=0;edit<300;edit++){
            long gesture=client.newGesture();clock[0]++;
            assertTrue(server.receive(new MonarchInputCommand(epoch,++packet[0],FORMATION.position,OPEN_WHEEL.ordinal(),gesture),clock[0]));
            assertTrue(server.receiveChoice(new MonarchWheelChoiceCommand(epoch,++packet[0],FORMATION.position,gesture,edit,0,0),clock[0],choice->true));
        }
        client.update(PRIMARY_CAST,true,++clock[0],true);client.update(PRIMARY_CAST,false,++clock[0],true);
        assertEquals(first+301,accepted.getLast().gesture());
        assertEquals(2,accepted.stream().filter(e->e.kind()==HOLD_BEGIN).count());
    }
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
