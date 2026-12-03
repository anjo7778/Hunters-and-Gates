package com.huntersandgates.families.sans;

import java.util.List;
import java.util.Optional;

/** Earned capacity and independent durable health. No active entities or paid leases are saved. */
public record ColossusRoster(int earned, List<ColossusRecovery> slots) {
    public static final ColossusRoster INITIAL=new ColossusRoster(1,List.of(ColossusRecovery.INITIAL,ColossusRecovery.INITIAL,ColossusRecovery.INITIAL));
    public ColossusRoster {
        if(earned<1||earned>3||slots==null||slots.size()!=3)throw new IllegalArgumentException("Invalid Colossus roster");
        slots=List.copyOf(slots);
    }
    public int limit(boolean transcendent){return transcendent?earned:1;}
    public ColossusRoster change(int slot,ColossusRecovery value){
        if(slot<0||slot>=earned)throw new IllegalArgumentException("Uncertified slot");
        var copy=new java.util.ArrayList<>(slots);copy.set(slot,value);return new ColossusRoster(earned,copy);
    }
    ColossusRoster certify(int next){
        if(next!=earned+1||next>3)throw new IllegalArgumentException("Certificate must be sequential");
        return new ColossusRoster(next,slots);
    }
    public String encode(){return "3:"+earned+":"+Float.toHexString(slots.get(0).health())+":"+Float.toHexString(slots.get(1).health())+":"+Float.toHexString(slots.get(2).health());}
    public static Optional<ColossusRoster> decode(String raw){
        if(raw==null||raw.length()>96)return Optional.empty();
        if(!raw.startsWith("3:"))return ColossusRecovery.decode(raw).map(old->INITIAL.change(0,old));
        String[] parts=raw.split(":",-1);if(parts.length!=5)return Optional.empty();
        try{
            var roster=new ColossusRoster(Integer.parseInt(parts[1]),List.of(new ColossusRecovery(Float.parseFloat(parts[2])),
                    new ColossusRecovery(Float.parseFloat(parts[3])),new ColossusRecovery(Float.parseFloat(parts[4]))));
            return roster.encode().equals(raw)?Optional.of(roster):Optional.empty();
        }catch(IllegalArgumentException bad){return Optional.empty();}
    }
}
