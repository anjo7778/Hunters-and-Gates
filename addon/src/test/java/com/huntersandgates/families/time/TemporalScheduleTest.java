package com.huntersandgates.families.time;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemporalScheduleTest {
    @Test void nativeCallbackReentryAndRepeatedPollingCannotDuplicateAnAction() {
        var target=UUID.randomUUID(); var queue=new TemporalSchedule(List.of(new TemporalSchedule.Slot(30,new TemporalSchedule.Action(0,target,TemporalSchedule.Kind.STRIKE))));
        assertTrue(queue.takeDue(29).isEmpty()); assertEquals(1,queue.takeDue(30).size());
        assertTrue(queue.takeDue(30).isEmpty()); assertTrue(queue.takeDue(1000).isEmpty()); assertEquals(1,queue.resolved());
        assertTrue(queue.takeDue(-1).isEmpty());
    }
    @Test void reorderingPreservesIdentitiesDeadlinesAndEverySettledAction() {
        var target=UUID.randomUUID();
        var queue=new TemporalSchedule(List.of(new TemporalSchedule.Slot(20,new TemporalSchedule.Action(0,target,TemporalSchedule.Kind.STASIS)),
                new TemporalSchedule.Slot(60,new TemporalSchedule.Action(1,target,TemporalSchedule.Kind.STRIKE)),
                new TemporalSchedule.Slot(100,new TemporalSchedule.Action(2,target,TemporalSchedule.Kind.STASIS))));
        assertEquals(0,queue.takeDue(20).getFirst().id());
        assertTrue(queue.reorderPending(30)); assertFalse(queue.reorderPending(30));
        assertEquals(List.of(20,60,100),queue.slots().stream().map(TemporalSchedule.Slot::dueTick).toList());
        assertEquals(List.of(0,2,1),queue.slots().stream().map(slot -> slot.action().id()).toList());
        assertTrue(queue.takeDue(30).isEmpty()); assertEquals(2,queue.takeDue(60).getFirst().id());
        assertEquals(1,queue.takeDue(100).getFirst().id()); assertEquals(3,queue.resolved());
    }
    @Test void invalidGraphsAndAlreadyDueEventsCannotBeReopened() {
        var target=UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,()->new TemporalSchedule(List.of()));
        assertThrows(IllegalArgumentException.class,()->new TemporalSchedule(List.of(new TemporalSchedule.Slot(181,new TemporalSchedule.Action(0,target,TemporalSchedule.Kind.STRIKE)))));
        var queue=new TemporalSchedule(List.of(new TemporalSchedule.Slot(20,new TemporalSchedule.Action(0,target,TemporalSchedule.Kind.STRIKE)),
                new TemporalSchedule.Slot(40,new TemporalSchedule.Action(1,target,TemporalSchedule.Kind.STASIS))));
        assertFalse(queue.reorderPending(20)); assertEquals(2,queue.takeDue(40).size()); assertFalse(queue.reorderPending(41));
    }
}
