package com.huntersandgates.families.sans;

import java.util.Optional;
import java.util.UUID;

/** Bounded owner-menu messages and single-use request sequencing. No combat authority. */
public final class ColossusMenuProtocol {
    public static final int SETTINGS_LIMIT=80, ACTION_LIMIT=24, MESSAGE_LIMIT=160;
    public static final long SESSION_TICKS=6000, REQUEST_INTERVAL=4;
    private ColossusMenuProtocol(){}
    public enum Action {
        REFRESH, SAVE, FOLLOW, GUARD, ATTACK, HOLD, RIDE, LAND, DISMISS,
        CLAW, BITE, TAIL_SWEEP, GROUND_SLAM, GASTER_BEAM, SELECT_NEXT;
        public static Optional<Action> parse(String raw){
            if(raw==null||raw.length()>ACTION_LIMIT)return Optional.empty();
            try{return Optional.of(valueOf(raw));}catch(IllegalArgumentException invalid){return Optional.empty();}
        }
    }
    public static boolean validFields(Action action,String baseline,String draft){
        if(action==null||baseline==null||draft==null||baseline.length()>SETTINGS_LIMIT||draft.length()>SETTINGS_LIMIT)return false;
        return action==Action.SAVE?!baseline.isEmpty()&&!draft.isEmpty():baseline.isEmpty()&&draft.isEmpty();
    }
    public static boolean requiresSource(Action action){
        return action!=null&&action!=Action.REFRESH&&action!=Action.SAVE;
    }
    /** A stale menu may never issue an order to a newly selected or replacement body. */
    public static boolean validSource(Action action,UUID requested,UUID selected){
        if(action==null)return false;
        return requiresSource(action)?requested!=null&&requested.equals(selected):requested==null;
    }
    public enum Admission { ACCEPT, WRONG_TOKEN, EXPIRED, REPLAY, RATE_LIMIT }
    public static final class Gate {
        private final UUID token;
        private long expires,last;
        private int sequence;
        public Gate(UUID token,long now){
            if(token==null||now<0||now>Long.MAX_VALUE-SESSION_TICKS)throw new IllegalArgumentException("Invalid menu session");
            this.token=token;expires=now+SESSION_TICKS;last=now;
        }
        public UUID token(){return token;}
        public boolean live(long now){return now>=last&&now<=expires&&now<=Long.MAX_VALUE-SESSION_TICKS;}
        public Admission admit(UUID requestToken,int next,long now){
            if(!token.equals(requestToken))return Admission.WRONG_TOKEN;
            if(!live(now))return Admission.EXPIRED;
            if(next<=sequence||next<=0||(long)next-sequence>1024)return Admission.REPLAY;
            if(sequence>0&&now-last<REQUEST_INTERVAL)return Admission.RATE_LIMIT;
            sequence=next;last=now;expires=now+SESSION_TICKS;return Admission.ACCEPT;
        }
    }
}
