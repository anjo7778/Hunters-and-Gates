package com.huntersandgates.transport.service;

import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionLedger.Entry;
import com.huntersandgates.history.CityChronicleSource;
import com.huntersandgates.history.DestructionHistoryProjection;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.integration.WorldIntegrationEvent.DestructionObserved;
import com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadClosure;
import com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadRelease;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.transport.service.DestructionRoadProjection.Surface.*;
import static com.huntersandgates.transport.service.TransportState.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real owner algorithms with pure observations, not generated-world acceptance. */
final class DestructionRoadProjectionTest {
    private static final UUID INCIDENT = new UUID(1, 1), ACTOR = new UUID(2, 1), FUNDER = new UUID(3, 1);
    private static final UUID REGION = new UUID(4, 1);
    private static final String ROAD = "{Name:\"minecraft:gray_concrete\"}", AIR = "{Name:\"minecraft:air\"}";
    private static long position(int x, int y, int z) { return BlockPos.asLong(x,y,z); }
    private static Entry damage(DestructionLedger ledger, int x) {
        var entry = ledger.stageDamage(INCIDENT, ACTOR, new DestructionLedger.Key("minecraft:overworld", position(x,64,2)), ROAD, AIR, 5).orElseThrow();
        assertTrue(ledger.confirmDamage(entry.id())); return ledger.entry(entry.id()).orElseThrow();
    }
    private static DestructionObserved event(DestructionLedger ledger, long id) { return new DestructionObserved(ledger.entry(id).orElseThrow(), ledger.changes(), 100, false); }
    private static void paid(DestructionLedger ledger, Entry entry) {
        var job = ledger.createRepairJob(entry.incident(), FUNDER).orElseThrow();
        assertTrue(ledger.recordCredit(job.id(), DestructionLedger.repairReceipt(job.id(), entry.id()), 1));
        assertTrue(ledger.spendRepair(job.id(), entry.id(), 1));
    }
    private static Route route() { return new Route("road","start","end",Mode.BUS,0,64,4,20,1,ServiceStatus.READY,"proof",List.of("cell/0/0")); }

    @Test void journalCellsFollowNativePositionsAcrossSignedCellBoundaries() {
        int[] coordinates={-30_000_000,-257,-256,-1,0,255,256,805_385,799_983,30_000_000};
        for(int x:coordinates)for(int z:coordinates)for(int y:new int[]{-64,71,319}){
            var ledger=new DestructionLedger();
            var entry=ledger.stageDamage(INCIDENT,ACTOR,new DestructionLedger.Key("minecraft:overworld",position(x,y,z)),ROAD,AIR,5).orElseThrow();
            assertEquals("cell/"+Math.floorDiv(x,256)+"/"+Math.floorDiv(z,256),DestructionRoadProjection.cell(entry));
        }
    }

    @Test void replayCorrectsOnlyItsOwnProjectedCellWithoutRewritingTheJournalOrOtherClosures() {
        var ledger=new DestructionLedger();
        var entry=ledger.stageDamage(INCIDENT,ACTOR,new DestructionLedger.Key("minecraft:overworld",position(805_385,71,799_983)),ROAD,AIR,5).orElseThrow();
        ledger.confirmDamage(entry.id());entry=ledger.entry(entry.id()).orElseThrow();
        byte[] original=ledger.encode();var state=new TransportState();
        String wrong="cell/-126007/43758",correct="cell/3146/3124";UUID source=DestructionRoadProjection.source(entry);
        state.replaceDestructionClosure(source,Set.of(wrong));state.closeRoad(wrong,true);
        IncidentRoadProjection.apply(state,new IncidentRoadClosure(INCIDENT,-32_257_792,11_202_048,0));
        var independent=Set.copyOf(state.closedRoadEdges).stream().filter(key->!key.startsWith("destruction/"+source+"/")).collect(java.util.stream.Collectors.toSet());
        DestructionRoadProjection.apply(state,event(ledger,entry.id()),AFFECTED,false);
        assertFalse(state.closedRoadEdges.contains("destruction/"+source+"/"+wrong));
        assertTrue(state.closedRoadEdges.contains("destruction/"+source+"/"+correct));
        assertTrue(state.closedRoadEdges.containsAll(independent));assertArrayEquals(original,ledger.encode());
        long revision=state.changes();DestructionRoadProjection.apply(state,event(ledger,entry.id()),AFFECTED,false);
        assertEquals(revision,state.changes());
    }

    @Test void combatResolutionCannotReopenJournalDamageAndPaidRepairPreservesEveryOtherSource() {
        var ledger = new DestructionLedger(); var first = damage(ledger,2); var second = damage(ledger,3);
        var state = new TransportState(); state.register(route());
        state.closeRoad("cell/0/0",true);
        IncidentRoadProjection.apply(state,new IncidentRoadClosure(INCIDENT,2,2,0));
        for (var entry : List.of(first,second)) DestructionRoadProjection.apply(state,event(ledger,entry.id()),AFFECTED,false);
        long revision = state.changes();
        DestructionRoadProjection.apply(state,event(ledger,first.id()),AFFECTED,false);
        assertEquals(revision,state.changes());
        IncidentRoadProjection.apply(state,new IncidentRoadRelease(INCIDENT));
        state.clearIncidentClosures(DestructionRoadProjection.source(first));
        assertFalse(state.available(route()),"Even a matching UUID in the incident namespace cannot own a destruction restriction");
        paid(ledger,first); DestructionRoadProjection.apply(state,event(ledger,first.id()),CLEAR,ledger.paidRestoration(first.id()).isPresent());
        assertFalse(state.available(route()));
        paid(ledger,second); DestructionRoadProjection.apply(state,event(ledger,second.id()),CLEAR,ledger.paidRestoration(second.id()).isPresent());
        assertEquals(Set.of("cell/0/0"),state.closedRoadEdges());
        state.closeRoad("cell/0/0",false); assertTrue(state.available(route()));
        assertNotEquals(INCIDENT,DestructionRoadProjection.source(first));
        assertNotEquals(DestructionRoadProjection.source(first),DestructionRoadProjection.source(second));
    }

    @Test void unloadedConflictedAndUnfundedSurfacesNeverBecomeClearance() {
        var ledger = new DestructionLedger(); var entry = damage(ledger,2); var state = new TransportState();
        DestructionRoadProjection.apply(state,event(ledger,entry.id()),UNKNOWN,false);
        assertTrue(state.closedRoadEdges().contains("cell/0/0"));
        assertTrue(ledger.markRestored(entry.id()));
        assertTrue(ledger.paidRestoration(entry.id()).isEmpty());
        DestructionRoadProjection.apply(state,event(ledger,entry.id()),CLEAR,false);
        assertTrue(state.closedRoadEdges().contains("cell/0/0"));
        var another = damage(ledger,3); paid(ledger,another);
        DestructionRoadProjection.apply(state,event(ledger,another.id()),UNKNOWN,true);
        DestructionRoadProjection.apply(state,event(ledger,another.id()),NOT_ROAD,true);
        assertEquals(2,state.closedRoadEdges.size(),"Unavailable or changed road provenance retains each source");
    }

    @Test void abortedUncommittedWriteRequiresItsActualClearOriginalSurface() {
        var ledger = new DestructionLedger();
        var entry = ledger.stageDamage(INCIDENT,ACTOR,new DestructionLedger.Key("minecraft:overworld",position(-1,64,-1)),ROAD,AIR,5).orElseThrow();
        var state = new TransportState(); var abort = new DestructionObserved(entry,ledger.changes(),100,true);
        DestructionRoadProjection.apply(state,abort,UNKNOWN,false);
        assertEquals(Set.of("cell/-1/-1"),state.closedRoadEdges());
        DestructionRoadProjection.apply(state,abort,CLEAR,false); assertTrue(state.closedRoadEdges().isEmpty());
        ledger.confirmDamage(entry.id());
        assertThrows(IllegalArgumentException.class,()->new DestructionObserved(ledger.entry(entry.id()).orElseThrow(),ledger.changes(),100,true));
    }

    @Test void observationAuthenticatesExactJournalRowRevisionAndCurrentServiceCycle() {
        var ledger = new DestructionLedger(); var entry = damage(ledger,2); var observed = event(ledger,entry.id());
        assertTrue(DestructionRoadProjection.current(ledger,observed,100));
        assertFalse(DestructionRoadProjection.current(ledger,observed,101));
        var forged = new Entry(entry.id(),UUID.randomUUID(),entry.actor(),entry.key(),entry.original(),entry.damaged(),entry.createdTick(),entry.lastDamageTick(),entry.status());
        assertFalse(DestructionRoadProjection.current(ledger,new DestructionObserved(forged,ledger.changes(),100,false),100));
        ledger.externalEdit(entry.key(),6);
        assertFalse(DestructionRoadProjection.current(ledger,observed,100));
        assertTrue(DestructionRoadProjection.current(DestructionLedger.decode(ledger.encode()),event(ledger,entry.id()),100));
    }

    @Test void recordedDamageStopsObservedAndOffscreenTravelWithoutSpendingEscrowOrCatchingUp() {
        var ledger = new DestructionLedger(); var state = new TransportState(); state.register(route());
        var actor = new Actor(ActorKind.CIVILIAN,UUID.randomUUID());
        var trip = state.book(UUID.randomUUID(),actor,Purpose.COMMUTE,List.of(route()),0,"");
        state.holdObserved(trip.id(),1000);
        var entry = damage(ledger,2); DestructionRoadProjection.apply(state,event(ledger,entry.id()),AFFECTED,false);
        state.advanceOffscreen(trip.id(),1001);
        assertEquals(Status.DISRUPTED,state.trip(trip.id()).status());
        assertEquals(0,state.trip(trip.id()).elapsed()); assertEquals(4,state.trip(trip.id()).refundable());
        assertEquals(0,state.revenue(0)); assertEquals(0,state.refund(actor));
        paid(ledger,entry); DestructionRoadProjection.apply(state,event(ledger,entry.id()),CLEAR,true);
        state.advanceOffscreen(trip.id(),1002);
        assertEquals(1,state.trip(trip.id()).elapsed()); assertFalse(state.trip(trip.id()).terminal());
        assertEquals(4,state.trip(trip.id()).refundable());
    }

    @Test void startupBarrierDeniesRoadServicesUntilSavedJournalReconciliationCompletes() {
        var state = new TransportState(); state.register(route()); state.destructionProjectionReady(false);
        assertFalse(state.available(route()));
        assertTrue(state.itinerary("start","end",100,100,Set.of(Mode.BUS)).isEmpty());
        state.destructionProjectionReady(true); assertTrue(state.available(route()));
    }

    @Test void closureCapacityFailureIsAtomicAndDeniesUnreconciledRoadServices() {
        var state = new TransportState(); var ledger = new DestructionLedger(); var entry = damage(ledger,2);
        for(int i=0;i<16384;i++)state.closeRoad("manual/"+i,true);
        long revision = state.changes(); var before = Set.copyOf(state.closedRoadEdges);
        assertThrows(IllegalStateException.class,()->DestructionRoadProjection.apply(state,event(ledger,entry.id()),AFFECTED,false));
        assertEquals(before,state.closedRoadEdges); assertEquals(revision,state.changes());
        assertFalse(state.destructionProjectionReady()); assertFalse(state.available(route()));
    }

    @Test void receiptRequiresExactNativePaymentIdentityAndSurvivesTheExistingCodec() {
        var ledger = new DestructionLedger(); var entry = damage(ledger,2);
        var job = ledger.createRepairJob(INCIDENT,FUNDER).orElseThrow();
        ledger.recordCredit(job.id(),UUID.randomUUID(),1); ledger.spendRepair(job.id(),entry.id(),1);
        assertTrue(ledger.paidRestoration(entry.id()).isEmpty(),"An unrelated transfer cannot authenticate the runtime's per-block receipt");
        var second = damage(ledger,3); paid(ledger,second);
        var restored = DestructionLedger.decode(ledger.encode());
        assertEquals(ledger.paidRestoration(second.id()),restored.paidRestoration(second.id()));
        assertTrue(restored.paidRestoration(second.id()).isPresent());
    }

    @Test void boundedJournalObservationVisitsEverySavedEntryWithoutChangingOwnership() {
        var ledger = new DestructionLedger(); for(int x=0;x<67;x++)damage(ledger,x);
        long revision = ledger.changes(); var first = ledger.entriesAfter(0,32); var second = ledger.entriesAfter(first.getLast().id(),32);
        var last = ledger.entriesAfter(second.getLast().id(),32);
        assertEquals(32,first.size()); assertEquals(32,second.size()); assertEquals(3,last.size());
        assertEquals(ledger.lastEntryId(),last.getLast().id()); assertTrue(ledger.entriesAfter(ledger.lastEntryId(),32).isEmpty());
        assertEquals(revision,ledger.changes());
        assertThrows(IllegalArgumentException.class,()->ledger.entriesAfter(0,33));
    }

    @Test void historyRecordsOnlyAuthenticatedActualDamageAndFundedPhysicalRestoration() {
        var history = WorldChronicle.newWorld(9,100,WorldChronicle.Era.FIRST_AWAKENING,List.of(REGION));
        var ledger = new DestructionLedger(); var entry = damage(ledger,2); var observed = event(ledger,entry.id());
        assertFalse(DestructionHistoryProjection.observe(history,ledger,observed,REGION,101,DestructionHistoryProjection.Physical.DAMAGED_AIR).changed());
        assertFalse(DestructionHistoryProjection.observe(history,ledger,observed,REGION,100,DestructionHistoryProjection.Physical.UNAVAILABLE).changed());
        assertTrue(DestructionHistoryProjection.observe(history,ledger,observed,REGION,100,DestructionHistoryProjection.Physical.DAMAGED_AIR).changed());
        assertFalse(DestructionHistoryProjection.observe(history,ledger,observed,REGION,100,DestructionHistoryProjection.Physical.DAMAGED_AIR).changed());
        assertFalse(DestructionHistoryProjection.observe(history,ledger,observed,REGION,100,DestructionHistoryProjection.Physical.ORIGINAL).changed());
        paid(ledger,entry); observed = event(ledger,entry.id());
        assertTrue(DestructionHistoryProjection.observe(history,ledger,observed,REGION,100,DestructionHistoryProjection.Physical.ORIGINAL).changed());
        var completed = CityChronicleSource.identity(DestructionRoadProjection.source(entry),WorldChronicle.Kind.CITY_REPAIR_COMPLETED);
        assertTrue(history.retainedEvent(completed).isPresent());
        var savedHistory = WorldChronicle.restore(history.snapshot()); var savedLedger = DestructionLedger.decode(ledger.encode());
        assertFalse(DestructionHistoryProjection.observe(savedHistory,savedLedger,observed,REGION,100,DestructionHistoryProjection.Physical.ORIGINAL).changed());
        assertEquals(history.snapshot(),savedHistory.snapshot());
    }
}
