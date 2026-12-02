package com.huntersandgates.transport.service;

import java.util.OptionalLong;
import java.util.UUID;

/** A render cursor over completed native simulation time, with at most one native quantum of interpolation. */
public final class NativeTransportClock {
    public static final long QUANTUM_MILLIS=50;
    private UUID session;
    private long nativeMillis,observedAtNanos,renderedMillis=-1;

    /** A session may only change when the caller resets its world/connection ownership. */
    public boolean observe(UUID owner,long completedNativeMillis,long observedAt){
        if(owner==null||completedNativeMillis<0||completedNativeMillis>Long.MAX_VALUE-QUANTUM_MILLIS)return false;
        if(session!=null&&(!session.equals(owner)||completedNativeMillis<=nativeMillis))return false;
        session=owner;nativeMillis=completedNativeMillis;observedAtNanos=observedAt;return true;
    }

    /** Empty preserves native behavior until this connection supplies an authoritative clock. */
    public OptionalLong elapsed(long nowNanos){
        if(session==null)return OptionalLong.empty();
        long interpolation=Math.min(QUANTUM_MILLIS,Math.max(0,nowNanos-observedAtNanos)/1_000_000);
        long target=nativeMillis+interpolation;
        if(renderedMillis<0){renderedMillis=target;return OptionalLong.of(0);}
        long elapsed=Math.max(0,target-renderedMillis);renderedMillis=Math.max(renderedMillis,target);
        return OptionalLong.of(elapsed);
    }

    public void reset(){session=null;nativeMillis=0;observedAtNanos=0;renderedMillis=-1;}
    public Snapshot snapshot(){return new Snapshot(session,nativeMillis,renderedMillis);}
    public record Snapshot(UUID session,long nativeMillis,long renderedMillis){}

    /** Each received native vehicle is already simulated through its own serialized snapshot time. */
    public static final class VehicleCursor {
        private long renderedMillis;
        public VehicleCursor(long snapshotMillis){renderedMillis=snapshotMillis;}
        public long elapsed(long frameNativeMillis,long fallback){
            if(renderedMillis<0)return fallback;
            if(frameNativeMillis<0){
                // Upstream prediction before clock ownership is still time this
                // exact native body has consumed; acquisition must not replay it.
                renderedMillis+=Math.min(Long.MAX_VALUE-renderedMillis,Math.max(0,fallback));return fallback;
            }
            long elapsed=Math.max(0,frameNativeMillis-renderedMillis);
            renderedMillis=Math.max(renderedMillis,frameNativeMillis);return elapsed;
        }
    }
}
