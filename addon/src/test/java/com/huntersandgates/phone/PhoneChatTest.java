package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneChatTest{
    private static final UUID OWNER=new UUID(0,1),PEER=new UUID(0,2),MSG=new UUID(0,3);
    @Test void queuedMessageWaitsForActualAvailabilityAndNeverReplays(){
        var state=PhoneChat.send(PhoneChat.empty(OWNER),PEER,PhoneChat.Topic.AVAILABILITY,100,MSG).orElseThrow();
        assertTrue(PhoneChat.send(state,PEER,PhoneChat.Topic.GREETING,2000,new UUID(0,4)).isEmpty());
        assertEquals(0,PhoneChat.advance(state,299,e->fail("Early delivery")).answered());
        assertEquals(state,PhoneChat.advance(state,300,e->null).state());
        var delivered=PhoneChat.advance(state,400,e->new PhoneChat.Answer(PhoneChat.Status.ANSWERED,"Available to talk"));
        assertEquals(1,delivered.answered());
        assertEquals(PhoneChat.Status.ANSWERED,delivered.state().entries().getFirst().status());
        assertEquals(0,PhoneChat.advance(delivered.state(),500,e->fail("Replayed reply")).answered());
        assertEquals(delivered.state(),PhoneChat.read(OWNER,PhoneChat.encode(delivered.state())).orElseThrow());
        assertTrue(PhoneChat.read(PEER,PhoneChat.encode(delivered.state())).isEmpty());
    }
    @Test void expiryAndGlobalRateLimitAreBounded(){
        var state=PhoneChat.send(PhoneChat.empty(OWNER),PEER,PhoneChat.Topic.GREETING,100,MSG).orElseThrow();
        assertTrue(PhoneChat.send(state,new UUID(0,5),PhoneChat.Topic.GREETING,299,new UUID(0,4)).isEmpty());
        assertTrue(PhoneChat.send(state,OWNER,PhoneChat.Topic.GREETING,400,new UUID(0,4)).isEmpty());
        assertEquals(PhoneChat.Status.EXPIRED,PhoneChat.advance(state,24100,e->fail("Expired reply")).state().entries().getFirst().status());
        assertTrue(PhoneChat.read(OWNER,"{\"schema\":2}").isEmpty());
    }
    @Test void publicCrisisAlertsSeedQuietlyAndOnlyNotifyRealChanges(){
        var first=new PhoneCrisisCheckpoint.Mark(MSG,"BREACH",3);
        var baseline=PhoneCrisisCheckpoint.observe(PhoneCrisisCheckpoint.empty(),List.of(first),true);
        assertEquals(0,baseline.alerts());
        assertEquals(0,PhoneCrisisCheckpoint.observe(baseline.state(),List.of(first),true).alerts());
        var changed=new PhoneCrisisCheckpoint.Mark(MSG,"EVACUATION",4);
        var next=PhoneCrisisCheckpoint.observe(baseline.state(),List.of(changed),true);
        assertEquals(1,next.alerts());
        assertEquals(0,PhoneCrisisCheckpoint.observe(next.state(),List.of(first),true).alerts());
        assertEquals(next.state(),PhoneCrisisCheckpoint.read(PhoneCrisisCheckpoint.encode(next.state())).orElseThrow());
        var quiet=PhoneCrisisCheckpoint.observe(next.state(),List.of(new PhoneCrisisCheckpoint.Mark(MSG,"RECOVERY",5)),false);
        assertEquals(0,quiet.alerts());
        assertEquals(0,PhoneCrisisCheckpoint.observe(quiet.state(),quiet.state().marks(),true).alerts());
    }

    @Test void localAppointmentsRequireRealNewConversationAndExpireWithoutIt(){
        var state=PhoneChat.send(PhoneChat.empty(OWNER),PEER,PhoneChat.Topic.APPOINTMENT,100,MSG).orElseThrow();
        assertTrue(PhoneChat.completeAppointment(state,PEER,200,5).isEmpty());
        assertTrue(PhoneChat.send(state,PEER,PhoneChat.Topic.CANCEL_APPOINTMENT,200,new UUID(0,9)).isEmpty());
        assertTrue(PhoneChat.cancelAppointment(state,new UUID(0,8)).isEmpty());
        var playerCancelled=PhoneChat.cancelAppointment(state,PEER).orElseThrow();
        assertEquals(PhoneChat.Status.CANCELLED,playerCancelled.entries().getFirst().status());
        assertTrue(PhoneChat.cancelAppointment(playerCancelled,PEER).isEmpty());
        assertEquals(state,PhoneChat.advance(state,300,e->null).state());
        var accepted=PhoneChat.advance(state,400,e->PhoneChat.meetingAccepted(400,4)).state();
        assertEquals(PhoneChat.Status.SCHEDULED,accepted.entries().getFirst().status());
        var cancelledAfterAcceptance=PhoneChat.cancelAppointment(accepted,PEER).orElseThrow();
        assertEquals(PhoneChat.Status.CANCELLED,cancelledAfterAcceptance.entries().getFirst().status());
        assertTrue(PhoneChat.completeAppointment(cancelledAfterAcceptance,PEER,500,5).isEmpty());
        assertEquals(accepted,PhoneChat.read(OWNER,PhoneChat.encode(accepted)).orElseThrow());
        assertTrue(PhoneChat.send(accepted,PEER,PhoneChat.Topic.GREETING,2000,new UUID(0,9)).isEmpty());
        assertTrue(PhoneChat.completeAppointment(accepted,new UUID(0,8),500,5).isEmpty());
        assertTrue(PhoneChat.completeAppointment(accepted,PEER,500,4).isEmpty());
        assertTrue(PhoneChat.completeAppointment(accepted,PEER,399,5).isEmpty());
        assertTrue(PhoneChat.completeAppointment(accepted,PEER,6400,5).isEmpty());
        var complete=PhoneChat.completeAppointment(accepted,PEER,6399,5).orElseThrow();
        assertEquals(PhoneChat.Status.COMPLETED,complete.entries().getFirst().status());
        assertTrue(PhoneChat.completeAppointment(complete,PEER,6399,5).isEmpty());
        var cancelled=PhoneChat.advance(accepted,600,e->new PhoneChat.Answer(PhoneChat.Status.CANCELLED,"Native duties")).state();
        assertEquals(PhoneChat.Status.CANCELLED,cancelled.entries().getFirst().status());
        assertTrue(PhoneChat.completeAppointment(cancelled,PEER,601,5).isEmpty());
        var expired=PhoneChat.advance(accepted,6400,e->fail("Expired window must not query contact")).state();
        assertEquals(PhoneChat.Status.EXPIRED,expired.entries().getFirst().status());
        assertThrows(IllegalArgumentException.class,()->PhoneChat.advance(accepted,600,
                e->new PhoneChat.Answer(PhoneChat.Status.COMPLETED,"Fake completion")));
    }

    @Test void nativeGuildInterviewInvitationIsDistinctAndOwnerBound(){
        UUID guild=new UUID(0,12);
        var initial=PhoneChat.empty(OWNER);
        var invite=PhoneChat.incomingRecruitment(initial,PEER,5,6,1000,MSG,guild,"Existing guild").orElseThrow();
        assertEquals(PhoneChat.Topic.GUILD_INVITATION,invite.entries().getFirst().topic());
        assertEquals(PhoneChat.Status.INVITED,invite.entries().getFirst().status());
        assertEquals(invite,PhoneChat.read(OWNER,PhoneChat.encode(invite)).orElseThrow());
        assertTrue(PhoneChat.read(PEER,PhoneChat.encode(invite)).isEmpty());
        assertFalse(PhoneChat.Topic.GUILD_INVITATION.outgoing());
        assertTrue(PhoneChat.send(invite,PEER,PhoneChat.Topic.GUILD_INVITATION,3000,new UUID(0,9)).isEmpty());
        assertTrue(PhoneChat.send(invite,PEER,PhoneChat.Topic.ACCEPT_INVITATION,3000,new UUID(0,9)).isEmpty());
        assertTrue(PhoneChat.send(invite,PEER,PhoneChat.Topic.APPOINTMENT,3000,new UUID(0,9)).isEmpty());
        assertTrue(PhoneChat.acceptInvitation(invite,PEER,new UUID(0,13),6,1200,5).isEmpty());
        assertTrue(PhoneChat.acceptInvitation(invite,PEER,guild,9,1200,5).isEmpty());
        assertTrue(PhoneChat.acceptInvitation(invite,PEER,guild,6,1200,6).isEmpty());
        var accepted=PhoneChat.acceptInvitation(invite,PEER,guild,6,1200,5).orElseThrow();
        assertEquals(PhoneChat.Status.SCHEDULED,accepted.entries().getFirst().status());
        assertTrue(PhoneChat.acceptInvitation(accepted,PEER,guild,6,1300,5).isEmpty());
        assertEquals(guild,accepted.entries().getFirst().recruitment().guild());
        var completed=PhoneChat.completeAppointment(accepted,PEER,1500,6).orElseThrow();
        assertEquals(PhoneChat.Status.COMPLETED,completed.entries().getFirst().status());
        assertTrue(completed.entries().getFirst().reply().contains("native guild service"));
        var declined=PhoneChat.declineInvitation(invite,PEER).orElseThrow();
        assertTrue(PhoneChat.acceptInvitation(declined,PEER,guild,6,1200,5).isEmpty());
        assertTrue(PhoneChat.incomingRecruitment(declined,PEER,5,7,5000,new UUID(0,9),guild,"Existing guild").isEmpty());
        assertEquals(PhoneChat.Status.EXPIRED,PhoneChat.advance(invite,4000,
                e->new PhoneChat.Answer(PhoneChat.Status.EXPIRED,"Invitation expired")).state().entries().getFirst().status());
    }

    @Test void incomingFollowupsRequireNewNativeEncounterAndDoNotReplay(){
        var state=PhoneChat.empty(OWNER);
        assertTrue(PhoneChat.incoming(state,PEER,5,5,1000,MSG).isEmpty());
        assertTrue(PhoneChat.incoming(state,PEER,1,5,1000,MSG).isEmpty());
        var sent=PhoneChat.incoming(state,PEER,5,6,1000,MSG).orElseThrow();
        assertEquals(PhoneChat.Topic.FOLLOW_UP,sent.entries().getFirst().topic());
        assertEquals(PhoneChat.Status.ANSWERED,sent.entries().getFirst().status());
        assertFalse(PhoneChat.Topic.FOLLOW_UP.outgoing());
        assertTrue(PhoneChat.send(sent,PEER,PhoneChat.Topic.FOLLOW_UP,3000,new UUID(0,8)).isEmpty());
        assertTrue(PhoneChat.incoming(sent,PEER,5,7,3000,new UUID(0,8)).isEmpty());
        assertTrue(PhoneChat.incoming(sent,new UUID(0,9),5,6,3000,new UUID(0,8)).isEmpty());
        var loaded=PhoneChat.read(OWNER,PhoneChat.encode(sent)).orElseThrow();
        assertEquals(sent,loaded);
        assertTrue(PhoneChat.incoming(loaded,PEER,5,7,3000,new UUID(0,8)).isEmpty());
        var pruned=new PhoneChat.State(1,OWNER,List.of(),loaded.followups(),loaded.lastIncomingCycle());
        assertTrue(PhoneChat.incoming(pruned,PEER,5,7,3000,new UUID(0,8)).isEmpty());
        assertTrue(PhoneChat.incoming(pruned,PEER,6,7,3000,new UUID(0,8)).isPresent());
    }
}
