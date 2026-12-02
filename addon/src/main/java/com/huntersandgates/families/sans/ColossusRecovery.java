package com.huntersandgates.families.sans;

import java.util.Optional;

/** Durable health only; defeat never recovers merely because time passes. */
public record ColossusRecovery(float health) {
    public static final float RECONSTRUCTED_HEALTH=.25f;
    public static final ColossusRecovery INITIAL=new ColossusRecovery(1);
    public ColossusRecovery {
        if(!Float.isFinite(health)||health<0||health>1||Float.floatToRawIntBits(health)==0x80000000)
            throw new IllegalArgumentException("Invalid health fraction");
    }
    public boolean defeated(){return health==0;}
    public ColossusRecovery observe(float fraction){
        var next=new ColossusRecovery(fraction);
        return defeated()?this:next;
    }
    /** Only the owning server may call after a paid, completed reconstruction and admitted body. */
    public ColossusRecovery reconstructed(){
        if(!defeated())throw new IllegalStateException("Not defeated");
        return new ColossusRecovery(RECONSTRUCTED_HEALTH);
    }
    public String encode(){return "2:"+Float.toHexString(health);}
    public static Optional<ColossusRecovery> decode(String raw){
        if(raw==null||raw.length()>64)return Optional.empty();
        String[] parts=raw.split(":",-1);
        try{
            if(parts.length==2&&parts[0].equals("2")){
                var state=new ColossusRecovery(Float.parseFloat(parts[1]));
                return state.encode().equals(raw)?Optional.of(state):Optional.empty();
            }
            if(parts.length==3&&parts[0].equals("1")){
                var state=new ColossusRecovery(Float.parseFloat(parts[1]));long deadline=Long.parseLong(parts[2]);
                if(deadline<0||(state.defeated()!=(deadline>0))||!("1:"+Float.toHexString(state.health)+":"+deadline).equals(raw))return Optional.empty();
                return Optional.of(state); // The legacy timer is never permission for free resurrection.
            }
        }catch(IllegalArgumentException invalid){return Optional.empty();}
        return Optional.empty();
    }
}
