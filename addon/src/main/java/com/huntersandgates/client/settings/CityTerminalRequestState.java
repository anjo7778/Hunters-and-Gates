package com.huntersandgates.client.settings;

import java.util.Objects;

/** Client request lifecycle only. A missing reply never implies that a paid
 * action failed, so recovery requires a fresh read and never resends an action. */
final class CityTerminalRequestState {
    static final long TIMEOUT_NANOS=12_000_000_000L;
    private final String facility;
    private long lastRequest,pending=-1,started;
    private boolean refreshRequired;

    CityTerminalRequestState(String facility){this.facility=Objects.requireNonNull(facility);}
    boolean waiting(){return pending>=0;}
    boolean refreshRequired(){return refreshRequired;}
    boolean ready(){return !waiting()&&!refreshRequired;}

    boolean begin(long request,boolean readOnly,long now){
        if(waiting()||request<=lastRequest||request<=0||refreshRequired&&!readOnly)return false;
        lastRequest=request;pending=request;started=now;return true;
    }
    boolean expire(long now){
        if(!waiting()||now-started<TIMEOUT_NANOS)return false;
        pending=-1;refreshRequired=true;return true;
    }
    boolean accept(String replyFacility,long request){
        if(!facility.equals(replyFacility)||!waiting()||request!=pending)return false;
        pending=-1;refreshRequired=false;return true;
    }
}
