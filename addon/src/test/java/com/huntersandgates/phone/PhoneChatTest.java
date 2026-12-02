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
}
