package com.huntersandgates.transport.service;

/** Connection-local denial after an actual server rejection. This never grants
 * a native ride, changes a ticket or owns a gameplay cooldown. */
public final class NativeMountRevocation {
    public static final long DURATION_NANOS=3_000_000_000L;
    private long vehicle, rejectedAt;
    public void reject(long id,long now){if(id!=0){vehicle=id;rejectedAt=now;}}
    public boolean blocks(long id,long now){
        if(id==0||id!=vehicle)return false;
        long elapsed=now-rejectedAt;
        return elapsed<0||elapsed<DURATION_NANOS;
    }
    public void reset(){vehicle=0;rejectedAt=0;}
}
