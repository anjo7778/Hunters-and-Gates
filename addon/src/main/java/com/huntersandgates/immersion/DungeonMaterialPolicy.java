package com.huntersandgates.immersion;

import java.util.HashSet;
import java.util.UUID;
import java.util.function.Function;

/** A native instance may be worked autonomously only if its actual bounded roster
 * proves one guild. Unknown, human, mixed or empty rosters have no such authority. */
public final class DungeonMaterialPolicy {
    public static final int MAX_PARTICIPANTS=64;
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
