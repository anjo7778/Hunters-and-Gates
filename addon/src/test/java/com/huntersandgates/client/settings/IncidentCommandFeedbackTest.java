package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class IncidentCommandFeedbackTest {
    @Test void acknowledgementNeverClaimsNativeExecution(){
        var none=IncidentCommandFeedback.none();
        assertEquals(IncidentCommandFeedback.State.NONE,none.state());
        for(String verb:new String[]{"incident_dispatch","incident_cancel","incident_recall"}){
            var pending=IncidentCommandFeedback.begin(verb);
            assertEquals(IncidentCommandFeedback.State.PENDING,pending.state());
            assertTrue(pending.message().contains("do not resend"));
            assertFalse(pending.needsDetails());
        }
        assertThrows(IllegalArgumentException.class,()->IncidentCommandFeedback.begin("incident_live"));
        var accepted=IncidentCommandFeedback.reply("applied","Queued for the native callback.");
        assertEquals(IncidentCommandFeedback.State.ACCEPTED,accepted.state());
        assertEquals("Queued for the native callback.",accepted.message());
        assertFalse(accepted.needsDetails());
        assertFalse(accepted.label().contains("dispatched"));
    }
    @Test void exactDenialAndUnknownOutcomeRemainReadable(){
        for(String status:new String[]{"denied","conflict","unavailable","invalid","loaded",""}){
            var rejected=IncidentCommandFeedback.reply(status,"Exact server reason "+status);
            assertEquals(IncidentCommandFeedback.State.REJECTED,rejected.state());
            assertEquals("Exact server reason "+status,rejected.message());
            assertTrue(rejected.needsDetails());
        }
        var unknown=IncidentCommandFeedback.timeout();
        assertEquals(IncidentCommandFeedback.State.UNKNOWN,unknown.state());
        assertTrue(unknown.needsDetails());
        assertTrue(unknown.message().contains("Do not automatically resend"));
    }
}
