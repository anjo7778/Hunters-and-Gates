package com.huntersandgates.monster;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monster.HunterRescueRequests.*;

class HunterRescueTest {
    private static final UUID GATE=new UUID(7,1), FIRST=new UUID(7,2), SECOND=new UUID(7,3);
    private final MonsterSocietyState state=new MonsterSocietyState(0,0);
    private final MonsterDisasters ledger=state.disasters();

    private MonsterDisasters.Incident escape(UUID body,long day) {
        assertTrue(ledger.observeEscape(GATE,body,MonsterSocietyState.Species.INSECTOID,5,
                "Broken gate",new MonsterDisasters.BlockAnchor(0,64,0),day));
        return ledger.incident(GATE).orElseThrow();
    }

    @Test void observationRequiresCurrentIncidentEpisodeAndLiveSource() {
        var i=escape(FIRST,1);
        assertTrue(tracked(i,GATE,FIRST,0));
        assertFalse(tracked(i,SECOND,FIRST,0));
        assertFalse(tracked(i,GATE,SECOND,0));
        assertFalse(tracked(i,GATE,FIRST,1));
        assertFalse(tracked(null,GATE,FIRST,0));
        escape(SECOND,1);
        assertTrue(ledger.confirmDeath(GATE,FIRST,2));
        assertFalse(tracked(i,GATE,FIRST,0));
        assertTrue(tracked(i,GATE,SECOND,0));
    }

    @Test void reopeningSameGateDoesNotAuthorizeThePreviousObservationAfterReload() {
        escape(FIRST,0);
        assertTrue(ledger.witness(GATE,0));
        assertTrue(ledger.confirmDeath(GATE,FIRST,1));
        ledger.refresh(state,1);
        assertTrue(ledger.canResolve(state,GATE));
        escape(SECOND,2);
        var restored=MonsterSocietyState.decode(state.encode());
        var i=restored.disasters().incident(GATE).orElseThrow();
        assertEquals(1,i.civilEpisode());
        assertFalse(tracked(i,GATE,FIRST,0));
        assertFalse(tracked(i,GATE,SECOND,0));
        assertTrue(tracked(i,GATE,SECOND,1));
        assertFalse(restored.disasters().witness(GATE,2));
    }

    @Test void requestLifetimeUsesElapsedTicksEvenWithLongDays() {
        assertTrue(activeAt(5,5));
        assertTrue(activeAt(5,5+TIMEOUT-1));
        assertFalse(activeAt(5,5+TIMEOUT));
        assertFalse(activeAt(5,4));
        assertFalse(activeAt(-1,0));
        assertFalse(activeAt(0,Long.MAX_VALUE));
    }

    @Test void unavailableOrEarlierCalendarCannotBackdateTheWitness() {
        var i=escape(FIRST,3);
        assertFalse(reportable(i,GATE,FIRST,0,-1));
        assertFalse(reportable(i,GATE,FIRST,0,2));
        assertFalse(i.detected());
        assertTrue(reportable(i,GATE,FIRST,0,3));
        assertTrue(ledger.witness(GATE,3));
        assertFalse(ledger.witness(GATE,4));
        assertEquals(3,i.detectedDay());
        assertEquals(3,i.latestExternalDay());
    }
}
