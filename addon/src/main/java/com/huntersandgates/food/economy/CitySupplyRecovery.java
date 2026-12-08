package com.huntersandgates.food.economy;

import java.util.Objects;

/** Ordered cross-save settlement decisions. Observations must be for the exact
 * original manifest; durable observations come from independently decoded
 * primary checkpoints, never a dirty flag, in-memory serialization or backup.
 * This policy does not read files, move money, or schedule a world tick. */
public final class CitySupplyRecovery {
    private CitySupplyRecovery() {}
    public enum Source { NOT_RESERVED, RESERVED, READY, RETIRED, CONFLICT, UNAVAILABLE }
    public enum Receiver { NOT_APPLIED, APPLIED, CONFLICT, UNAVAILABLE }
    public enum Decision { WAIT_FOR_ARRIVAL, WAIT_FOR_SOURCE_READY_SAVE, APPLY_RECEIVER,
        WAIT_FOR_RECEIVER_SAVE, ACKNOWLEDGE_SOURCE, WAIT_FOR_SOURCE_ACK_SAVE, COMPLETE, BLOCKED }

    public record Evidence(Source liveSource,Source savedSource,Receiver liveReceiver,
                           Receiver savedReceiver,boolean sourceCanCredit,boolean receiverCanAccept) {
        public Evidence {
            Objects.requireNonNull(liveSource);Objects.requireNonNull(savedSource);
            Objects.requireNonNull(liveReceiver);Objects.requireNonNull(savedReceiver);
        }
    }

    /** At most one transition per observation. After any write, re-read all
     * evidence before another decision. Missing/unreadable checkpoints are
     * UNAVAILABLE, not NOT_RESERVED or NOT_APPLIED. A retired source alone
     * is not proof of a delivery; a matching durable receiver is required. */
    public static Decision next(Evidence e){
        Objects.requireNonNull(e);
        Source live=e.liveSource(),saved=e.savedSource();
        Receiver receiver=e.liveReceiver(),durable=e.savedReceiver();
        if(live==Source.CONFLICT||live==Source.UNAVAILABLE||saved==Source.CONFLICT||saved==Source.UNAVAILABLE
                ||receiver==Receiver.CONFLICT||receiver==Receiver.UNAVAILABLE
                ||durable==Receiver.CONFLICT||durable==Receiver.UNAVAILABLE)return Decision.BLOCKED;
        if(durable==Receiver.APPLIED&&receiver!=Receiver.APPLIED)return Decision.BLOCKED;
        if(live==Source.RETIRED){
            if(receiver!=Receiver.APPLIED||durable!=Receiver.APPLIED)return Decision.BLOCKED;
            if(saved==Source.RETIRED)return Decision.COMPLETE;
            return saved==Source.READY?Decision.WAIT_FOR_SOURCE_ACK_SAVE:Decision.BLOCKED;
        }
        if(live==Source.RESERVED){
            return (saved==Source.NOT_RESERVED||saved==Source.RESERVED)&&receiver==Receiver.NOT_APPLIED
                    ?Decision.WAIT_FOR_ARRIVAL:Decision.BLOCKED;
        }
        if(live!=Source.READY)return Decision.BLOCKED;
        if(saved==Source.NOT_RESERVED||saved==Source.RESERVED){
            return receiver==Receiver.NOT_APPLIED?Decision.WAIT_FOR_SOURCE_READY_SAVE:Decision.BLOCKED;
        }
        if(saved!=Source.READY)return Decision.BLOCKED;
        if(receiver==Receiver.NOT_APPLIED){
            return e.sourceCanCredit()&&e.receiverCanAccept()?Decision.APPLY_RECEIVER:Decision.BLOCKED;
        }
        if(durable!=Receiver.APPLIED)return Decision.WAIT_FOR_RECEIVER_SAVE;
        return e.sourceCanCredit()?Decision.ACKNOWLEDGE_SOURCE:Decision.BLOCKED;
    }
}
