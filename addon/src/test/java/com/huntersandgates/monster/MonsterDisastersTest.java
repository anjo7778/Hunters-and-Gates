package com.huntersandgates.monster;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;
import static com.huntersandgates.monster.MonsterDisasters.*;

/** Real provenance counts, reversible interruption, public evidence and honest clearance semantics. */
final class MonsterDisastersTest {
    private static final UUID INCIDENT = new UUID(1,2);
    private static final Region HOME = new Region(0,0);
    private static final BlockAnchor ANCHOR = new BlockAnchor(8,64,8);
    private static UUID creature(int i) { return new UUID(2,i+1); }
    private static MonsterSocietyState seeded(int members, int rank) {
        var state = new MonsterSocietyState(0,0);
        for (int i=0;i<members;i++) assertTrue(state.disasters().observeEscape(INCIDENT,creature(i),Species.INSECTOID,rank,"Broken gate",ANCHOR,0));
        return state;
    }
    private static void establish(MonsterSocietyState state, int members) {
        for (int i=0;i<members;i++) assertTrue(state.disasters().transfer(state,INCIDENT,creature(i),HOME,2));
        while (state.completedDay()<2) state.advance(2,32);
    }
    @Test void externalActorsRemainCountedAcrossUnloadReloadAndOnlyActualDeathClears() {
        var state=seeded(3,5); var ledger=state.disasters();
        assertEquals(0,state.summary().population());
        assertEquals(3,ledger.incident(INCIDENT).orElseThrow().population());
        assertFalse(ledger.canResolve(state,INCIDENT));
        var reloaded=MonsterSocietyState.decode(state.encode());
        assertFalse(reloaded.disasters().canResolve(reloaded,INCIDENT));
        reloaded.advance(100,32); // No observed entities is deliberately not a death report.
        assertFalse(reloaded.disasters().canResolve(reloaded,INCIDENT));
        assertFalse(reloaded.disasters().confirmDeath(INCIDENT,UUID.randomUUID(),100));
        for(int i=0;i<3;i++) assertTrue(reloaded.disasters().confirmDeath(INCIDENT,creature(i),100));
        assertFalse(reloaded.disasters().confirmDeath(INCIDENT,creature(0),100));
        assertTrue(reloaded.disasters().canResolve(reloaded,INCIDENT));
        reloaded.disasters().refresh(reloaded,100);
        assertEquals(Phase.RECLAMATION,reloaded.disasters().incident(INCIDENT).orElseThrow().phase());
        reloaded.disasters().response(INCIDENT,List.of(new UUID(3,1)),true,100);
        reloaded.disasters().refresh(reloaded,100);
        assertEquals(Phase.RECOVERY,reloaded.disasters().incident(INCIDENT).orElseThrow().phase());
        reloaded.disasters().advance(reloaded,103);
        assertEquals(Phase.RESOLVED,reloaded.disasters().incident(INCIDENT).orElseThrow().phase());
    }
    @Test void verifiedTransfersConserveEverySourceIdentityAndCannotAdoptIntoDebugOrDifferentOrigins() {
        var state=seeded(9,7);
        assertFalse(state.disasters().transfer(state,INCIDENT,creature(0),HOME,1));
        establish(state,9);
        assertEquals(9,state.summary().population());
        assertEquals(0,state.disasters().incident(INCIDENT).orElseThrow().tracked());
        assertEquals(9,state.disasters().incident(INCIDENT).orElseThrow().population());
        assertFalse(state.disasters().transfer(state,INCIDENT,creature(0),HOME,2));
        assertFalse(state.disasters().confirmDeath(INCIDENT,creature(0),2));
        assertTrue(state.disasters().transferred(INCIDENT,creature(0)));
        var restored=MonsterSocietyState.decode(state.encode());
        assertTrue(restored.disasters().transferred(INCIDENT,creature(0)));
        assertEquals(9,restored.summary().population());
        UUID different=new UUID(10,10);
        assertFalse(restored.disasters().observeEscape(different,creature(0),Species.INSECTOID,7,"Other",ANCHOR,2));
        assertTrue(restored.disasters().observeEscape(different,new UUID(11,11),Species.INSECTOID,7,"Other",ANCHOR,2));
        assertFalse(restored.disasters().transfer(restored,different,new UUID(11,11),HOME,4));
        var debug=new Region(1,0); restored.found(debug,Species.INSECTOID,2);
        assertFalse(restored.disasters().transfer(restored,different,new UUID(11,11),debug,4));
        assertFalse(restored.disasters().hasBreach(debug));
    }
    @Test void detectionNeedsWitnessOrNativeResponderAndDisasterHistoryTracksActualDeclineAndBreakout() {
        var state=seeded(100,7); var ledger=state.disasters();
        var incident=ledger.incident(INCIDENT).orElseThrow();
        assertFalse(incident.detected());
        ledger.refresh(state,7);
        assertEquals(Phase.DISASTER,incident.phase());
        assertFalse(incident.detected());
        assertTrue(ledger.witness(INCIDENT,7)); assertFalse(ledger.witness(INCIDENT,7));
        assertTrue(ledger.response(INCIDENT,List.of(new UUID(3,1),new UUID(3,1)),false,7));
        assertEquals(1,incident.responders().size());
        for(int i=0;i<30;i++) assertTrue(ledger.confirmDeath(INCIDENT,creature(i),8));
        ledger.refresh(state,8);
        assertEquals(Phase.CONTAINMENT,incident.phase());
        for(int i=100;i<125;i++) assertTrue(ledger.observeEscape(INCIDENT,creature(i),Species.INSECTOID,7,"Broken gate",ANCHOR,9));
        ledger.refresh(state,9);
        assertEquals(Phase.EVACUATION,incident.phase());
        assertEquals(1,incident.setbacks());
        assertEquals(0,incident.civilEpisode(),"Containment setbacks must keep the ongoing city evacuation ID");
        assertTrue(incident.events().stream().anyMatch(e->e.kind()==EventKind.BREAKOUT));
        assertTrue(incident.events().size()<=MAX_EVENTS);
        assertEquals(30,incident.confirmedLosses());
    }
    @Test void civilianEpisodesReopenOnlyAfterActualClearanceAndSurviveReload() {
        var state=seeded(1,5); var ledger=state.disasters();
        assertTrue(ledger.witness(INCIDENT,0));
        assertTrue(ledger.confirmDeath(INCIDENT,creature(0),1));
        ledger.refresh(state,1);
        assertTrue(ledger.canResolve(state,INCIDENT));
        assertEquals(Phase.RECLAMATION,ledger.incident(INCIDENT).orElseThrow().phase());
        assertEquals(0,ledger.incident(INCIDENT).orElseThrow().civilEpisode());
        assertTrue(ledger.observeEscape(INCIDENT,creature(1),Species.INSECTOID,5,"Broken gate",ANCHOR,2));
        assertEquals(1,ledger.incident(INCIDENT).orElseThrow().civilEpisode());
        assertFalse(ledger.observeEscape(INCIDENT,creature(1),Species.INSECTOID,5,"Broken gate",ANCHOR,2));
        assertTrue(ledger.observeEscape(INCIDENT,creature(2),Species.INSECTOID,5,"Broken gate",ANCHOR,2));
        assertEquals(1,ledger.incident(INCIDENT).orElseThrow().civilEpisode(),"Additional living escapees belong to the same reopened evacuation");
        state=MonsterSocietyState.decode(state.encode()); ledger=state.disasters();
        assertEquals(1,ledger.incident(INCIDENT).orElseThrow().civilEpisode());
        assertTrue(ledger.confirmDeath(INCIDENT,creature(1),3));
        assertTrue(ledger.confirmDeath(INCIDENT,creature(2),3));
        ledger.refresh(state,3);
        assertTrue(ledger.response(INCIDENT,List.of(),true,3)); ledger.refresh(state,3);
        assertEquals(Phase.RECOVERY,ledger.incident(INCIDENT).orElseThrow().phase());
        assertTrue(ledger.observeEscape(INCIDENT,creature(3),Species.INSECTOID,5,"Broken gate",ANCHOR,4));
        assertEquals(2,ledger.incident(INCIDENT).orElseThrow().civilEpisode());
        assertArrayEquals(state.encode(),MonsterSocietyState.decode(state.encode()).encode());
    }
    @Test void committedEcologyExpansionInheritsOnlyRealLineageAndIsPartitionIndependent() {
        var first=seeded(9,6); establish(first,9);
        first.disasters().witness(INCIDENT,2);
        var second=MonsterSocietyState.decode(first.encode());
        while(first.completedDay()<120) first.advance(120,32);
        int steps=0;
        while(second.completedDay()<120) {
            second.advance(120,7);
            if(++steps%13==0) second=MonsterSocietyState.decode(second.encode());
        }
        assertArrayEquals(first.encode(),second.encode());
        assertTrue(first.disasters().territories(INCIDENT).size()>1,"Funded insectoid colony must establish descendants");
        for(var colony:first.colonies()) assertTrue(first.disasters().hasBreach(colony.region()));
        assertFalse(first.disasters().canResolve(first,INCIDENT));
        assertTrue(first.disasters().incident(INCIDENT).orElseThrow().events().stream().anyMatch(e->e.kind()==EventKind.EXPANSION));
    }
    @Test void delayedFactsKeepTheirOriginalDatesAndMonotonicRecordingIdentity() {
        var state=seeded(9,5); establish(state,9);
        state.disasters().response(INCIDENT,List.of(new UUID(3,1)),false,80);
        state.disasters().combatLoss(INCIDENT,new UUID(5,1),80);
        while(state.completedDay()<90) { state.advance(90,3); state=MonsterSocietyState.decode(state.encode()); }
        var events=state.disasters().incident(INCIDENT).orElseThrow().events();
        for(int i=1;i<events.size();i++) assertTrue(events.get(i).sequence()>events.get(i-1).sequence());
    }
    @Test void nativeCombatSamplesAndPublicKnowledgeSurviveReloadWithoutDuplicateResponseWrites() {
        var state=seeded(2,7); var ledger=state.disasters();
        assertTrue(ledger.transfer(state,INCIDENT,creature(0),HOME,2,new CombatProfile(1000,120,.2,8)));
        assertTrue(ledger.transfer(state,INCIDENT,creature(1),HOME,2,new CombatProfile(2000,240,.3,16)));
        assertFalse(ledger.transfer(state,INCIDENT,creature(0),HOME,2,new CombatProfile(9999,999,.9,99)));
        while(state.completedDay()<2) state.advance(2,32);
        state=MonsterSocietyState.decode(state.encode()); ledger=state.disasters();
        var profile=ledger.combatProfile(HOME).orElseThrow();
        assertEquals(1500,profile.health()); assertEquals(180,profile.damage());
        assertEquals(.25,profile.speed(),1e-10); assertEquals(12,profile.armor());
        assertTrue(ledger.response(INCIDENT,List.of(new UUID(3,1)),false,2));
        assertEquals(Phase.BREACH,ledger.reportedPhase(INCIDENT),"Responders do not reveal unseen colony territory");
        byte[] checkpoint=state.encode();
        assertFalse(ledger.response(INCIDENT,List.of(new UUID(3,1)),false,80));
        assertArrayEquals(checkpoint,state.encode(),"An unchanged response must not mutate an unmarked checkpoint");
        assertTrue(ledger.observeTerritory(HOME,2));
        assertEquals(Phase.INFESTATION,ledger.reportedPhase(INCIDENT));
        assertEquals(List.of(HOME),MonsterSocietyState.decode(state.encode()).disasters().knownTerritories(INCIDENT));
    }
    @Test void aLateResponseRetainsItsWitnessButCannotResolveUsingALaterLoss() {
        var state = seeded(1, 2);
        var ledger = state.disasters();
        assertTrue(ledger.confirmDeath(INCIDENT, creature(0), 7));
        assertTrue(ledger.canResolve(state, INCIDENT));
        // The current population is empty, but the day-6 callback predates the confirmed loss.
        assertTrue(ledger.response(INCIDENT, List.of(new UUID(3, 1)), true, 6));
        state = MonsterSocietyState.decode(state.encode());
        ledger = state.disasters();
        var incident = ledger.incident(INCIDENT).orElseThrow();
        assertEquals(1, incident.responders().size());
        assertEquals(6, incident.detectedDay());
        assertFalse(incident.nativeResolved());
        ledger.refresh(state, 7);
        assertEquals(Phase.RECLAMATION, incident.phase());
        assertTrue(ledger.response(INCIDENT, List.of(), true, 7));
        ledger.refresh(state, 7);
        assertEquals(Phase.RECOVERY, incident.phase());
    }

    @Test void delayedRefreshCannotRestartTheRecoveryWindowOrEmitDuplicateResolution() {
        var state = seeded(1, 2);
        var ledger = state.disasters();
        assertTrue(ledger.confirmDeath(INCIDENT, creature(0), 2));
        assertTrue(ledger.response(INCIDENT, List.of(new UUID(3, 1)), true, 2));
        ledger.refresh(state, 2);
        ledger.refresh(state, 2 + RECOVERY_DAYS);
        state = MonsterSocietyState.decode(state.encode());
        ledger = state.disasters();
        var incident = ledger.incident(INCIDENT).orElseThrow();
        assertEquals(Phase.RESOLVED, incident.phase());
        byte[] settled = state.encode();
        assertFalse(ledger.refresh(state, 2 + RECOVERY_DAYS - 1));
        assertFalse(ledger.refresh(state, 2 + RECOVERY_DAYS));
        assertArrayEquals(settled, state.encode());
        assertEquals(1, incident.events().stream().filter(e -> e.kind() == EventKind.RECOVERED).count());
        assertTrue(ledger.observeEscape(INCIDENT, creature(1), Species.INSECTOID, 2,
                "Broken gate", ANCHOR, 3 + RECOVERY_DAYS));
        assertEquals(1, incident.civilEpisode());
        assertFalse(ledger.response(INCIDENT, List.of(), true, 2 + RECOVERY_DAYS));
        assertFalse(incident.nativeResolved());
    }

    @Test void delayedLossAfterCatchUpDoesNotBackdateRecoveryToTheLossDay() {
        var state = seeded(1, 2);
        state.advance(7, 1);
        state = MonsterSocietyState.decode(state.encode());
        assertEquals(7, state.completedDay());
        var ledger = state.disasters();
        assertTrue(ledger.confirmDeath(INCIDENT, creature(0), 2));
        assertTrue(ledger.canResolve(state, INCIDENT));
        assertFalse(ledger.response(INCIDENT, List.of(), true, 2));
        assertFalse(ledger.refresh(state, 2));
        assertTrue(ledger.response(INCIDENT, List.of(), true, 7));
        assertTrue(ledger.refresh(state, 7));
        var i = ledger.incident(INCIDENT).orElseThrow();
        assertEquals(Phase.RECOVERY, i.phase());
        state.advance(7 + RECOVERY_DAYS - 1, 1);
        assertEquals(Phase.RECOVERY, i.phase());
        state.advance(7 + RECOVERY_DAYS, 1);
        assertEquals(Phase.RESOLVED, i.phase());
    }

    @Test void delayedSnapshotDoesNotDowngradeAnActiveDisasterOrReplayEscalation() {
        var state = seeded(96, 2);
        state.disasters().refresh(state, 7);
        state = MonsterSocietyState.decode(state.encode());
        assertEquals(Phase.DISASTER, state.disasters().incident(INCIDENT).orElseThrow().phase());
        byte[] escalated = state.encode();
        assertFalse(state.disasters().refresh(state, 6));
        assertFalse(state.disasters().refresh(state, 7));
        assertArrayEquals(escalated, state.encode());
    }

    @Test void fullIncidentOwnerDoesNotDuplicateOrEvictAnActiveBreachAcrossRestart() {
        var state = new MonsterSocietyState(0, 0);
        for (int n = 0; n < MAX_INCIDENTS; n++)
            assertTrue(state.disasters().observeEscape(new UUID(5, n), creature(n), Species.INSECTOID,
                    2, "Breach", ANCHOR, 0));
        state = MonsterSocietyState.decode(state.encode());
        byte[] full = state.encode();
        assertFalse(state.disasters().observeEscape(new UUID(5, 0), creature(0), Species.INSECTOID,
                2, "Breach", ANCHOR, 0));
        assertFalse(state.disasters().observeEscape(new UUID(5, MAX_INCIDENTS), creature(MAX_INCIDENTS),
                Species.INSECTOID, 2, "Breach", ANCHOR, 1));
        assertEquals(MAX_INCIDENTS, state.disasters().incidents().size());
        assertArrayEquals(full, state.encode());
    }

    @Test void capsAndStrictCodecFailClosedWithoutInventingOrTruncatingMembers() throws Exception {
        var state=seeded(MAX_MEMBERS_PER_INCIDENT,7);
        assertFalse(state.disasters().observeEscape(INCIDENT,creature(200),Species.INSECTOID,7,"Broken gate",ANCHOR,0));
        assertEquals(MAX_MEMBERS_PER_INCIDENT,state.disasters().incident(INCIDENT).orElseThrow().members().size());
        assertArrayEquals(state.encode(),MonsterSocietyState.decode(state.encode()).encode());
        byte[] future=state.encode().clone(); ByteBuffer.wrap(future).putInt(99);
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(future));
        var out=new ByteArrayOutputStream(); state.disasters().write(new DataOutputStream(out)); byte[] bytes=out.toByteArray();
        ByteBuffer.wrap(bytes).putInt(8,MAX_INCIDENTS+1);
        assertThrows(IllegalArgumentException.class,()->MonsterDisasters.read(new DataInputStream(new ByteArrayInputStream(bytes)),state));
    }
}
