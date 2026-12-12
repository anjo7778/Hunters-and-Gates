package com.huntersandgates.families.sans.ranged;

import java.util.*;

/** Bounded assignment only. No permission, damage, or payment lives here.
 * Every zone pairs a skull with an offensive bone wave. A voluntary focus
 * restricts the candidate set upstream and cannot be silently substituted. */
final class JudgmentGateLayout {
    static final int ZONES=3, CANDIDATES=32;
    record Contact(UUID id,double x,double y,double z,double remaining,boolean threatening,boolean focused){
        Contact{
            if(id==null||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                    ||!Double.isFinite(remaining)||remaining<0)throw new IllegalArgumentException("Invalid observed contact");
        }
        double squared(Contact other){
            double dx=x-other.x,dy=y-other.y,dz=z-other.z;
            return dx*dx+dy*dy+dz*dz;
        }
    }
    record Zone(UUID target,int occupants,boolean titan,boolean heavy,int index){
        int blasters(){return titan?3:1;}
        int bones(){return heavy?5:3;}
        int fireTick(){return 24+8*index;}
    }
    record Layout(List<Zone> zones){
        Layout{zones=List.copyOf(zones);}
        int blasters(){return zones.stream().mapToInt(Zone::blasters).sum();}
        int bones(){return zones.stream().mapToInt(Zone::bones).sum();}
        int weight(){return zones.size()+blasters()+bones();}
    }
    private JudgmentGateLayout(){}
    static Optional<Layout> plan(List<Contact> input,int freeSkulls,int freeBones,boolean wide,int zoneLimit){
        if(input==null||input.size()>CANDIDATES||freeSkulls<1||freeBones<3||zoneLimit<1||zoneLimit>ZONES)return Optional.empty();
        var seen=new HashSet<UUID>();var candidates=new ArrayList<Contact>();Contact focus=null;
        for(var c:input){
            if(c==null||!seen.add(c.id()))return Optional.empty();
            if(c.focused()){
                if(focus!=null||c.remaining()==0)return Optional.empty();
                focus=c;
            }
            if(c.remaining()>0)candidates.add(c);
        }
        if(focus!=null){candidates.clear();candidates.add(focus);}
        if(candidates.isEmpty())return Optional.empty();
        // Stable threat and uncommitted health order. Rebuild from the live
        // observation on the NEXT cast only. A launched gate never retargets.
        candidates.sort(Comparator.comparing(Contact::threatening).reversed()
                .thenComparing(Comparator.comparingDouble(Contact::remaining).reversed()).thenComparing(Contact::id));
        int max=Math.min(zoneLimit,Math.min(freeSkulls,freeBones/3));
        var seeds=new ArrayList<Contact>();int[] occupants=new int[ZONES];
        for(var c:candidates){
            int index=-1;double best=144;
            for(int i=0;i<seeds.size();i++){
                double d=c.squared(seeds.get(i));
                if(d<=best){index=i;best=d;}
            }
            if(index<0){
                if(seeds.size()>=max)continue;
                index=seeds.size();seeds.add(c);
            }
            occupants[index]++;
        }
        // Reserve the basic cost of all zones BEFORE adapting a concentrate
        // or a dense group to larger attacks. Never borrow a point from
        // another zone or exceed the already free weighted capacity.
        int skullExtra=freeSkulls-seeds.size(),boneExtra=freeBones-3*seeds.size();
        var zones=new ArrayList<Zone>();
        for(int i=0;i<seeds.size();i++){
            var seed=seeds.get(i);
            boolean dense=occupants[i]>=3||seed.remaining()>=80;
            boolean titan=wide&&dense&&skullExtra>=2;
            boolean heavy=(dense||seed.threatening())&&boneExtra>=2;
            if(titan)skullExtra-=2;
            if(heavy)boneExtra-=2;
            zones.add(new Zone(seed.id(),occupants[i],titan,heavy,i));
        }
        return Optional.of(new Layout(zones));
    }
}
