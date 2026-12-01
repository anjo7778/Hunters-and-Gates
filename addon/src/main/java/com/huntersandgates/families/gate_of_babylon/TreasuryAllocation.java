package com.huntersandgates.families.gate_of_babylon;

import java.util.*;

/** Conserved aperture/armament channels. This class has no world, inventory or ticking entity. */
public final class TreasuryAllocation {
    public enum Role { READY, SHUTTER, FLIGHT, RETURNING, PINNING, RETIRED }
    public static final class Channel {
        private Role role;
        private int pattern;
        public Channel(Role role,int pattern){this.role=Objects.requireNonNull(role);this.pattern=Math.floorMod(pattern,3);}
        public Role role(){return role;}
        public int pattern(){return pattern;}
        public boolean aperture(){return role==Role.READY||role==Role.SHUTTER;}
        public boolean launch(){if(!aperture())return false;role=Role.FLIGHT;return true;}
        public boolean recall(){if(role!=Role.FLIGHT&&role!=Role.PINNING)return false;role=Role.RETURNING;return true;}
        public boolean returnHome(){if(role!=Role.RETURNING)return false;role=Role.READY;return true;}
        public void pin(){if(role!=Role.FLIGHT)throw new IllegalStateException("A pin requires an allocated weapon");role=Role.PINNING;}
        public boolean retire(){if(role==Role.RETIRED)return false;role=Role.RETIRED;return true;}
        public boolean retask(){if(!aperture())return false;pattern=(pattern+1)%3;role=pattern==2?Role.SHUTTER:Role.READY;return true;}
        public void reserve(boolean guard){if(aperture())role=guard?Role.SHUTTER:Role.READY;}
    }
    private final List<Channel> channels;
    public TreasuryAllocation(int count,boolean guard){
        if(count<1||count>64)throw new IllegalArgumentException("A treasury has 1..64 conserved channels");
        var list=new ArrayList<Channel>();for(int i=0;i<count;i++)list.add(new Channel(guard?Role.SHUTTER:Role.READY,i));channels=List.copyOf(list);
    }
    public List<Channel> channels(){return channels;}
    public int active(){return (int)channels.stream().filter(c->c.role()!=Role.RETIRED).count();}
    public int retask(){int count=0;for(var channel:channels)if(channel.retask())count++;return count;}
}
