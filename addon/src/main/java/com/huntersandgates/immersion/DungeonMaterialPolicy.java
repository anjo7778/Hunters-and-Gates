package com.huntersandgates.immersion;

import java.util.HashSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/** A native instance may be worked autonomously only if its actual bounded roster
 * proves one guild. Unknown, human, mixed or empty rosters have no such authority. */
public final class DungeonMaterialPolicy {
    public static final int MAX_PARTICIPANTS=64, MAX_GUILD_CLAIMS=128;
    public static final int SEARCH_RANGE=12, PICKUP_RANGE=4, MAX_PATH_NODES=48, MAX_PATH_TICKS=200;
    public static boolean within(double squaredDistance,int range){
        return Double.isFinite(squaredDistance)&&squaredDistance>=0
                &&range>0&&range<=SEARCH_RANGE&&squaredDistance<=(long)range*range;
    }
    public static boolean validPathSize(int nodes){return nodes>0&&nodes<=MAX_PATH_NODES;}
    public static boolean expired(long started,long now){
        return started<0||now<started||now-started>=MAX_PATH_TICKS;
    }
    private DungeonMaterialPolicy(){}
    /** Filter other guilds before the expensive native link check. If the
     * relevant set exceeds its budget, uniqueness cannot be established. */
    public static <T> T uniqueClaim(Iterable<T> claims,Predicate<T> belongs,Predicate<T> matches){
        if(claims==null||belongs==null||matches==null)return null;
        int checked=0;T result=null;
        for(T claim:claims){
            if(claim==null||!belongs.test(claim))continue;
            if(++checked>MAX_GUILD_CLAIMS)return null;
            if(!matches.test(claim))continue;
            if(result!=null)return null;
            result=claim;
        }
        return result;
    }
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
