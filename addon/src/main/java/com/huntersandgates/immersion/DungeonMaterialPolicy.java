package com.huntersandgates.immersion;

import java.util.HashSet;
import java.util.UUID;
import java.util.function.Function;

/** A native instance may be worked autonomously only if its actual bounded roster
 * proves one guild. Unknown, human, mixed or empty rosters have no such authority. */
public final class DungeonMaterialPolicy {
    public static final int MAX_PARTICIPANTS=64;
    public static final int SEARCH_RANGE=12, PICKUP_RANGE=4, MAX_PATH_NODES=48, MAX_PATH_TICKS=200;
    public static boolean within(double squaredDistance,int range){
        return Double.isFinite(squaredDistance)&&squaredDistance>=0
                &&range>0&&range<=SEARCH_RANGE&&squaredDistance<=(long)range*range;
    }
    public static final int ORE_WORK_REQUIRED=200;
    /** Five units per actual tick, plus one per native Haste level (capped at the two reviewed levels).
     * No effect on drop count. Invalid or unobserved work intervals receive no credit. */
    public static int miningWorkUnits(int ticks,int amplifier){
        if(ticks<1||ticks>10)return 0;
        return ticks*(5+Math.max(0,Math.min(2,amplifier+1)));
    }
    public static boolean validPathSize(int nodes){return nodes>0&&nodes<=MAX_PATH_NODES;}
    public static boolean expired(long started,long now){
        return started<0||now<started||now-started>=MAX_PATH_TICKS;
    }
    /** Global deposit receipt identity plus original coordinate. Disjoint from entity UUIDs
     * by a domain-separated name. No day, miner, metal or random nonce can reset it. */
    public static UUID oreSource(UUID instance,int x,int y,int z){
        if(instance==null||Math.abs((long)x)>30_000_000L||Math.abs((long)z)>30_000_000L||y<-2048||y>2047)
            throw new IllegalArgumentException("Invalid original ore identity");
        return UUID.nameUUIDFromBytes(("huntersgates:original-ore:"+instance+":"+x+":"+y+":"+z)
            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private DungeonMaterialPolicy(){}
    public static UUID unanimousGuild(Iterable<UUID> participants,Function<UUID,UUID> nativeGuild){
        if(participants==null||nativeGuild==null)return null;
        UUID guild=null;var seen=new HashSet<UUID>();
        for(UUID participant:participants){
            if(participant==null||seen.size()>=MAX_PARTICIPANTS||!seen.add(participant))return null;
            UUID owner=nativeGuild.apply(participant);
            if(owner==null||guild!=null&&!guild.equals(owner))return null;
            guild=owner;
        }
        return guild;
    }
}
