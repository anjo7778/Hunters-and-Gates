package com.huntersandgates.monster;

import com.huntersandgates.society.network.IncidentOperationsView;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monster.EmergencyDispatchQueue.Status.*;

final class EmergencyOperationsTest {
    @Test void nativeCallbacksOwnRequestsAndNeverReplay(){
        var q=new EmergencyDispatchQueue();var id=UUID.randomUUID();var a=UUID.randomUUID();
        assertFalse(q.request(id,0));q.observe(id,0,false,List.of(a,a));
        assertEquals(List.of(a),q.view(id,0).roster());assertTrue(q.request(id,0));assertTrue(q.pending(id,0));
        assertFalse(q.request(id,1));assertTrue(q.complete(id,10,1));assertEquals(DISPATCHED,q.view(id,10).status());
        assertEquals(1,q.view(id,10).added());assertFalse(q.complete(id,10,1));assertFalse(q.request(id,609));
        assertTrue(q.request(id,610));q.observe(id,1000,false,List.of(a));assertTrue(q.pending(id,1000));
        assertTrue(q.complete(id,1000,0));assertEquals(NO_ADDITIONAL_TEAM,q.view(id,1000).status());
        assertFalse(q.request(id,1599));assertTrue(q.request(id,1600));q.observe(id,2000,false,List.of());
        assertTrue(q.pending(id,2799));assertFalse(q.pending(id,2800));assertEquals(EXPIRED,q.view(id,2800).status());
        q.observe(id,2900,true,List.of(a));assertFalse(q.view(id,2900).active());
        assertFalse(q.request(id,2900));assertTrue(q.view(id,2900).roster().isEmpty());
    }
    @Test void cancellationCannotRecallAnAssignedRoster(){
        var q=new EmergencyDispatchQueue();var incident=UUID.randomUUID();var hunter=UUID.randomUUID();
        assertFalse(q.cancel(incident,0));q.observe(incident,0,false,List.of(hunter));
        assertTrue(q.request(incident,0));assertTrue(q.cancel(incident,1));
        assertEquals(CANCELLED,q.view(incident,1).status());assertEquals(List.of(hunter),q.view(incident,1).roster());
        assertFalse(q.pending(incident,1));assertFalse(q.cancel(incident,1));assertFalse(q.complete(incident,1,1));
        assertFalse(q.request(incident,600));assertTrue(q.request(incident,601));
        assertTrue(q.complete(incident,602,1));assertFalse(q.cancel(incident,602));
        assertEquals(DISPATCHED,q.view(incident,602).status());assertEquals(1,q.view(incident,602).added());
        var timeout=new EmergencyDispatchQueue();timeout.observe(incident,0,false,List.of(hunter));
        assertTrue(timeout.request(incident,0));assertFalse(timeout.cancel(incident,1200));
        assertEquals(EXPIRED,timeout.view(incident,1201).status());assertFalse(timeout.view(incident,1201).active());
    }
    @Test void targetedRequestsNeverRetargetOrSelectAlreadyAssignedHunters(){
        var q=new EmergencyDispatchQueue();var incident=UUID.randomUUID();var active=UUID.randomUUID();
        var selected=UUID.randomUUID();var other=UUID.randomUUID();var guild=UUID.randomUUID();
        q.observe(incident,0,false,List.of(active),guild);
        assertEquals(guild,q.primaryGuild(incident,0));assertFalse(q.request(incident,0,active));
        assertTrue(q.request(incident,0,selected));assertEquals(selected,q.requestedHunter(incident,0));
        q.observe(incident,5,false,List.of(active,other),guild);
        assertEquals(selected,q.requestedHunter(incident,5));assertFalse(q.request(incident,5,other));
        assertTrue(q.cancel(incident,6));assertNull(q.requestedHunter(incident,6));
        assertFalse(q.request(incident,606,other));
        assertTrue(q.request(incident,606,selected));assertEquals(selected,q.requestedHunter(incident,606));
        q.observe(incident,1000,false,List.of(active,selected),guild);
        assertTrue(q.complete(incident,1000,1));assertNull(q.requestedHunter(incident,1000));
        assertEquals(DISPATCHED,q.view(incident,1000).status());
    }
    @Test void candidateProjectionIsBoundedAndCannotAuthorizeAQueuedCommand(){
        var candidate=new IncidentOperationsView.Candidate(UUID.randomUUID(),"Actual Hunter","A");
        var choices=new ArrayList<>(List.of(candidate));
        var view=new IncidentOperationsView(0,8,8,0,1,0,List.of(),List.of(),IncidentOperationsView.Dispatch.READY,true,0,choices);
        choices.clear();assertEquals(List.of(candidate),view.candidates());
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(0,8,8,0,1,0,List.of(),List.of(),IncidentOperationsView.Dispatch.QUEUED,false,0,List.of(candidate)));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(0,8,8,0,1,0,List.of(),List.of(),IncidentOperationsView.Dispatch.READY,true,0,List.of(candidate,candidate)));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView.Candidate(UUID.randomUUID(),"Bad\nname","A"));
    }
    @Test void recallFreezesCurrentIdentitiesAndCannotUndoAnAssignmentReceipt(){
        var q=new EmergencyDispatchQueue();var id=UUID.randomUUID();var a=UUID.randomUUID();
        var b=UUID.randomUUID();var later=UUID.randomUUID();
        q.observe(id,0,false,List.of(a,b));
        assertTrue(q.request(id,0));assertTrue(q.complete(id,1,1));
        assertTrue(q.view(id,1).canRecall());assertFalse(q.view(id,1).canRequest());
        assertFalse(q.requestRecall(id,1,List.of(later)));assertFalse(q.requestRecall(id,1,List.of(a,a)));
        var chosen=new ArrayList<>(List.of(a,b));
        assertTrue(q.requestRecall(id,1,chosen));chosen.clear();
        q.observe(id,2,false,List.of(a,b,later));
        assertEquals(List.of(a,b),q.recallTargets(id,2));
        assertFalse(q.complete(id,2,1));
        assertThrows(IllegalArgumentException.class,()->q.completeRecall(id,2,3));
        assertTrue(q.completeRecall(id,2,1));assertFalse(q.completeRecall(id,2,1));
        assertEquals(WITHDRAWN,q.view(id,2).status());assertEquals(1,q.view(id,2).withdrawn());
        assertFalse(q.requestRecall(id,100,List.of(later)));assertTrue(q.requestRecall(id,101,List.of(later)));
        assertTrue(q.cancel(id,102));assertTrue(q.recallTargets(id,102).isEmpty());
        assertEquals(CANCELLED,q.view(id,102).status());
    }
    @Test void withdrawnHealthAndReceiptBoundsAreExplicit(){
        var id=UUID.randomUUID();var r=new WithdrawalReservation(id,.5);
        assertEquals(id,r.incident());assertEquals(.5,r.healthRatio());
        for(double invalid:new double[]{0,-1,1.01,Double.NaN,Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->new WithdrawalReservation(id,invalid));
        var view=new IncidentOperationsView(0,8,8,0,1,1,List.of(),
                List.of(new IncidentOperationsView.Responder(0,0)),IncidentOperationsView.Dispatch.WITHDRAWN,false,0,List.of(),1,2,RecallReview.identity(id,List.of(id)));
        assertEquals(1,view.recallable());assertEquals(2,view.withdrawn());
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(0,8,8,0,1,0,List.of(),List.of(),
                IncidentOperationsView.Dispatch.WITHDRAWN,false,0,List.of(),0,0,""));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(0,8,8,0,1,0,List.of(),List.of(),
                IncidentOperationsView.Dispatch.READY,true,0,List.of(),1,0,RecallReview.identity(id,List.of(id))));
    }
    @Test void recallReviewBindsIncidentAndIdentitiesNotJustTeamSize(){
        var id=UUID.randomUUID();var a=UUID.randomUUID();var b=UUID.randomUUID();var c=UUID.randomUUID();
        String review=RecallReview.identity(id,List.of(a,b));
        assertTrue(RecallReview.valid(review));
        assertEquals(review,RecallReview.identity(id,List.of(b,a)));
        assertTrue(RecallReview.matches(id,List.of(b,a),review));
        assertFalse(RecallReview.matches(id,List.of(a,c),review));
        assertFalse(RecallReview.matches(c,List.of(a,b),review));
        assertFalse(RecallReview.matches(id,List.of(a,b,c),review));
        assertFalse(RecallReview.matches(id,List.of(),""));
        assertThrows(IllegalArgumentException.class,()->RecallReview.identity(id,List.of(a,a)));
        var responder=new IncidentOperationsView.Responder(0,0);
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(0,8,8,0,1,1,List.of(),List.of(responder),
                IncidentOperationsView.Dispatch.READY,true,0,List.of(),1,0,""));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(0,8,8,0,1,1,List.of(),List.of(responder),
                IncidentOperationsView.Dispatch.READY,true,0,List.of(),0,0,review));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(0,8,8,0,1,1,List.of(),List.of(responder),
                IncidentOperationsView.Dispatch.READY,true,0,List.of(),1,0,"z".repeat(64)));
    }
    @Test void missingNativeIncidentRequiresCompleteHistoryAndOneOriginalOpenOperation(){
        var id=UUID.randomUUID();var held=UUID.randomUUID();var active=UUID.randomUUID();var dead=UUID.randomUUID();
        var op=UUID.randomUUID();var history=List.of(held,active,dead);
        var evidence=List.of(new WithdrawalRecoveryPlan.Participant(held,WithdrawalRecoveryPlan.State.HELD),
                new WithdrawalRecoveryPlan.Participant(active,WithdrawalRecoveryPlan.State.ACTIVE),
                new WithdrawalRecoveryPlan.Participant(dead,WithdrawalRecoveryPlan.State.DEAD));
        var original=new WithdrawalRecoveryPlan.Operation(op,id,7,"GATE_BREAK","ACTIVE","REAL_SLR_DUNGEON_BREAK");
        var plan=WithdrawalRecoveryPlan.recover(id,7,true,history,evidence,List.of(original)).orElseThrow();
        assertEquals(op,plan.operation());assertEquals(history,plan.historical());assertEquals(List.of(active),plan.active());
        assertTrue(WithdrawalRecoveryPlan.recover(id,7,false,history,evidence,List.of(original)).isEmpty());
        assertTrue(WithdrawalRecoveryPlan.recover(id,7,true,history,evidence,List.of(original,original)).isEmpty());
        assertTrue(WithdrawalRecoveryPlan.recover(id,7,true,history,evidence,List.of(new WithdrawalRecoveryPlan.Operation(
                op,id,7,"GATE_BREAK","SUCCESS","REAL_SLR_DUNGEON_BREAK_RESOLVED"))).isEmpty());
        assertTrue(WithdrawalRecoveryPlan.recover(id,7,true,history,List.of(evidence.getFirst(),
                new WithdrawalRecoveryPlan.Participant(active,WithdrawalRecoveryPlan.State.UNVERIFIED),evidence.getLast()),List.of(original)).isEmpty());
    }
    @Test void staleAndOverCapacityResponseObservationsFailClosed(){
        var q=new EmergencyDispatchQueue();var ids=new ArrayList<UUID>();
        for(int i=0;i<EmergencyDispatchQueue.MAX_INCIDENTS;i++){
            var id=UUID.randomUUID();ids.add(id);q.observe(id,0,false,List.of());
        }
        var extra=UUID.randomUUID();q.observe(extra,1,false,List.of());
        assertFalse(q.view(extra,1).active());assertFalse(q.request(extra,1));
        q.observe(extra,1201,false,List.of());assertTrue(q.view(extra,1201).active());
        assertFalse(q.view(ids.getFirst(),1201).active());
        assertFalse(q.request(ids.getFirst(),1201));
    }
    @Test void terrainSamplesAndResponderBoundsAreImmutableAndExact(){
        var terrain=new ArrayList<IncidentOperationsView.Terrain>();
        terrain.add(new IncidentOperationsView.Terrain(0,64,IncidentOperationsView.Surface.LAND));
        var v=new IncidentOperationsView(20,8,8,0,1,2,terrain,List.of(
                new IncidentOperationsView.Responder(0,0),new IncidentOperationsView.Responder(88,0)),
                IncidentOperationsView.Dispatch.READY,true,0);
        terrain.clear();assertEquals(1,v.terrain().size());assertEquals(-80,v.minX());assertEquals(-80,v.minZ());
        assertEquals(2,v.onMapCount());
        for(int i=-250;i<=250;i++)for(int j=-250;j<=250;j++){
            var r=new IncidentOperationsView.Responder(i,j);assertEquals(i>=-80&&i<96&&j>=-80&&j<96,v.onMap(r));
        }
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView.Terrain(121,0,IncidentOperationsView.Surface.LAND));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView.Responder(Integer.MAX_VALUE,0));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(20,8,8,1,1,0,List.of(),List.of(),
                IncidentOperationsView.Dispatch.READY,true,0));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(20,8,8,0,1,-1,List.of(),
                List.of(new IncidentOperationsView.Responder(0,0)),IncidentOperationsView.Dispatch.UNAVAILABLE,false,0));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(20,8,8,0,1,0,List.of(),List.of(),
                IncidentOperationsView.Dispatch.QUEUED,true,0));
        assertThrows(IllegalArgumentException.class,()->new IncidentOperationsView(20,8,8,0,1,0,List.of(),List.of(),
                IncidentOperationsView.Dispatch.DISPATCHED,false,0));
    }
}
