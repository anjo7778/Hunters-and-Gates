package com.huntersandgates.monarch;

import com.huntersandgates.policy.AuthorityLedger.Stage;
import com.huntersandgates.policy.PowerHolder;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monarch.MonarchSoloTrialState.*;

class MonarchSoloTrialStateTest {
    private static Visit visit(PowerHolder holder,String monarch,int slot){return new Visit(UUID.randomUUID(),holder,monarch,Stage.PARTIAL,
            holder.npc()?UUID.randomUUID():holder.id(),slot,new ReturnPoint("minecraft:overworld",10,80,10,0,0),50,Status.PREPARING,false);}
    @Test void everySupportedOwnerHasOnePrivateReservationAndMustReturnBeforeReusingIt(){
        for(String monarch:MonarchAuthorityProof.IDENTITIES)for(boolean npc:List.of(false,true)){
            var owner=npc?PowerHolder.nativeHunter(UUID.randomUUID()):PowerHolder.player(UUID.randomUUID());
            if(!MonarchAuthorityProof.supported(owner,monarch))continue;
            var entry=visit(owner,monarch,0);var state=MonarchSoloTrialState.empty().reserve(entry);
            var reserved=state;
            assertThrows(IllegalArgumentException.class,()->reserved.reserve(visit(owner,monarch,1)));
            assertEquals(1,state.availableSlot());
            state=state.transition(entry.instance(),Status.PREPARING,Status.ACTIVE,false)
                    .transition(entry.instance(),Status.ACTIVE,Status.RETURNING,true);
            assertTrue(state.visits().get(entry.instance()).victory());assertEquals(1,state.availableSlot());
            state=state.transition(entry.instance(),Status.RETURNING,Status.CLOSED,true);
            assertEquals(0,state.availableSlot());assertTrue(state.active(owner).isEmpty());
            assertTrue(state.visits().get(entry.instance()).victory());
        }
    }
    @Test void noVictoryCanBeAddedToAnUnstartedOrFailedReturn(){
        var entry=visit(PowerHolder.player(UUID.randomUUID()),"plague",0);
        var reserved=MonarchSoloTrialState.empty().reserve(entry);
        assertThrows(IllegalArgumentException.class,()->reserved.transition(entry.instance(),Status.PREPARING,Status.RETURNING,true));
        var failed=reserved.transition(entry.instance(),Status.PREPARING,Status.RETURNING,false);
        assertThrows(IllegalArgumentException.class,()->failed.transition(entry.instance(),Status.RETURNING,Status.CLOSED,true));
        assertThrows(IllegalArgumentException.class,()->failed.transition(entry.instance(),Status.RETURNING,Status.ACTIVE,false));
        assertFalse(failed.transition(entry.instance(),Status.RETURNING,Status.CLOSED,false).visits().get(entry.instance()).victory());
    }
    @Test void boundedRoomsNeverOverlapOrAcceptAnEscapedOrInvalidBody(){
        var state=MonarchSoloTrialState.empty();
        for(int slot=0;slot<SLOTS;slot++){
            var entry=visit(PowerHolder.nativeHunter(UUID.randomUUID()),"void",slot);state=state.reserve(entry);
            var point=MonarchSoloTrialLayout.entry(slot);
            assertTrue(MonarchSoloTrialLayout.inside(slot,point.x()+.5,point.y(),point.z()+.5));
            for(int other=0;other<SLOTS;other++)if(slot!=other)assertFalse(MonarchSoloTrialLayout.inside(other,point.x()+.5,point.y(),point.z()+.5));
            assertFalse(MonarchSoloTrialLayout.inside(slot,Double.NaN,81,4));
            assertFalse(MonarchSoloTrialLayout.inside(slot,point.x(),79,point.z()));
        }
        assertEquals(-1,state.availableSlot());
        var full=state;assertThrows(IllegalArgumentException.class,()->full.reserve(visit(PowerHolder.nativeHunter(UUID.randomUUID()),"frost",0)));
    }
    @Test void privateDimensionCannotBecomeItsOwnRecoveryDestination(){
        assertThrows(IllegalArgumentException.class,()->new ReturnPoint("huntersgates:monarch_trials",0,81,0,0,0));
        assertThrows(IllegalArgumentException.class,()->new ReturnPoint("minecraft:overworld",Double.POSITIVE_INFINITY,81,0,0,0));
        assertThrows(IllegalArgumentException.class,()->new ReturnPoint("minecraft:overworld",0,81,0,Float.NaN,0));
    }
}
