package com.huntersandgates.families.sans;

import java.util.Optional;

/** Durable health fraction; a removed or resummoned body is never a free heal. */
public record ColossusRecovery(float health,long recoveryAt) {
    public static final int DEFEAT_RECOVERY_TICKS=1200;
    public static final float RECOVERED_HEALTH=.25f;
    public static final ColossusRecovery INITIAL=new ColossusRecovery(1,0);
    public ColossusRecovery {
        if(!Float.isFinite(health)||health<0||health>1||recoveryAt<0
                ||(health==0)!=(recoveryAt>0))throw new IllegalArgumentException("Invalid recovery state");
    }
    public float available(long now){
        if(now<0)return 0;
        return health>0?health:now>=recoveryAt?RECOVERED_HEALTH:0;
    }
    /** Call only with the actual health of an admitted body. */
    public ColossusRecovery observe(float fraction,long now){
        if(!Float.isFinite(fraction)||fraction<0||fraction>1||now<0||now>Long.MAX_VALUE-DEFEAT_RECOVERY_TICKS)
            throw new IllegalArgumentException("Invalid health observation");
        if(fraction==0)return health==0?this:new ColossusRecovery(0,now+DEFEAT_RECOVERY_TICKS);
        // A stale body cannot make a defeated summon recover early.
        if(available(now)==0)return this;
        return new ColossusRecovery(fraction,0);
    }
    public String encode(){return "1:"+Float.toHexString(health)+":"+recoveryAt;}
    public static Optional<ColossusRecovery> decode(String raw){
        if(raw==null||raw.length()>64)return Optional.empty();
        String[] parts=raw.split(":",-1);
        if(parts.length!=3||!parts[0].equals("1"))return Optional.empty();
        try{
            ColossusRecovery value=new ColossusRecovery(Float.parseFloat(parts[1]),Long.parseLong(parts[2]));
            return value.encode().equals(raw)?Optional.of(value):Optional.empty();
        }catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}
