package com.huntersandgates.client.settings;

import java.util.Objects;

/** Local presentation of the last authenticated command reply; acceptance is not execution. */
record IncidentCommandFeedback(State state,String message) {
    enum State { NONE, PENDING, ACCEPTED, REJECTED, UNKNOWN }
    IncidentCommandFeedback {Objects.requireNonNull(state);Objects.requireNonNull(message);}
    static IncidentCommandFeedback none(){return new IncidentCommandFeedback(State.NONE,"");}
    static IncidentCommandFeedback begin(String verb){
        String message=switch(verb){
            case "incident_dispatch"->"Submitting the confirmed reinforcement request; do not resend.";
            case "incident_cancel"->"Cancelling the queued request; do not resend.";
            case "incident_recall"->"Submitting the confirmed withdrawal request; do not resend.";
            default->throw new IllegalArgumentException("Not a mutation");
        };
        return new IncidentCommandFeedback(State.PENDING,message);
    }
    static IncidentCommandFeedback reply(String status,String message){
        return new IncidentCommandFeedback("applied".equals(status)?State.ACCEPTED:State.REJECTED,message);
    }
    static IncidentCommandFeedback timeout(){return new IncidentCommandFeedback(State.UNKNOWN,
            "Command reply unavailable. Its outcome is unknown; refresh the native response status. Do not automatically resend it.");}
    boolean needsDetails(){return state==State.REJECTED||state==State.UNKNOWN;}
    String label(){return switch(state){
        case NONE->"No command submitted";
        case PENDING->"Awaiting command reply";
        case ACCEPTED->"Command accepted; check native status";
        case REJECTED->"Command not accepted";
        case UNKNOWN->"Command outcome unknown";
    };}
}
