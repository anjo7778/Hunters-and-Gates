package com.huntersandgates.monster;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Session-only requests for existing native response callbacks, never a second deployment roster. */
public final class EmergencyDispatchQueue {
    public static final int MAX_INCIDENTS=128, MAX_ROSTER=32;
    public static final long ACTIVE_TICKS=1200, REQUEST_TICKS=1200, COOLDOWN_TICKS=600;
    public enum Status { UNAVAILABLE, READY, QUEUED, DISPATCHED, NO_ADDITIONAL_TEAM, EXPIRED, CANCELLED }
    public record View(boolean active,boolean canRequest,Status status,int added,List<UUID> roster){
        public View {roster=List.copyOf(roster);}
    }
    private static final class Entry {
        long observed,requested=-1,completed=-1;
        boolean resolved;
        UUID primaryGuild, selectedHunter;
        int added;
        Status status=Status.READY;
        List<UUID> roster=List.of();
    }
    private final Map<UUID,Entry> entries=new HashMap<>();
    private static boolean fresh(Entry e,long now){return e!=null&&!e.resolved&&now>=e.observed&&now-e.observed<=ACTIVE_TICKS;}
    private static void expire(Entry e,long now){
        if(e.status==Status.QUEUED&&(now<e.requested||now-e.requested>=REQUEST_TICKS)){
            e.status=Status.EXPIRED;e.added=0;e.completed=now;
        }
    }
    public void observe(UUID id,long now,boolean resolved,List<UUID> roster){
        observe(id,now,resolved,roster,null);
    }
    public void observe(UUID id,long now,boolean resolved,List<UUID> roster,UUID primaryGuild){
        Objects.requireNonNull(id);Objects.requireNonNull(roster);
        if(now<0)throw new IllegalArgumentException("Invalid response clock");
        var entry=entries.get(id);
        if(entry==null){
            if(entries.size()>=MAX_INCIDENTS)entries.entrySet().removeIf(v->{var e=v.getValue();expire(e,now);return !fresh(e,now)&&e.status!=Status.QUEUED;});
            if(entries.size()>=MAX_INCIDENTS)return;
            entry=new Entry();entries.put(id,entry);
        }
        if(now<entry.observed)return;
        expire(entry,now);entry.observed=now;entry.resolved=resolved;entry.primaryGuild=primaryGuild;
        entry.roster=resolved?List.of():roster.stream().filter(Objects::nonNull).distinct().sorted().limit(MAX_ROSTER).toList();
        if(resolved){entry.status=Status.UNAVAILABLE;entry.added=0;}
        else if(entry.status==Status.UNAVAILABLE)entry.status=Status.READY;
    }
    public View view(UUID id,long now){
        var e=entries.get(id);
        if(e==null)return new View(false,false,Status.UNAVAILABLE,0,List.of());
        expire(e,now);
        boolean active=fresh(e,now);
        if(!active){
            Status status=e.status==Status.QUEUED||e.status==Status.EXPIRED||e.status==Status.CANCELLED?e.status:Status.UNAVAILABLE;
            return new View(false,false,status,0,List.of());
        }
        boolean canRequest=e.status!=Status.QUEUED&&(e.requested<0||now>=e.requested&&now-e.requested>=COOLDOWN_TICKS)
                &&(e.completed<0||now>=e.completed&&now-e.completed>=COOLDOWN_TICKS);
        return new View(true,canRequest,e.status,e.added,e.roster);
    }
    public UUID primaryGuild(UUID id,long now){var e=entries.get(id);return fresh(e,now)?e.primaryGuild:null;}
    public boolean request(UUID id,long now){return request(id,now,null);}
    public boolean request(UUID id,long now,UUID selectedHunter){
        var current=view(id,now);
        if(!current.canRequest()||selectedHunter!=null&&current.roster().contains(selectedHunter))return false;
        var e=entries.get(id);e.requested=now;e.status=Status.QUEUED;e.added=0;e.selectedHunter=selectedHunter;return true;
    }
    /** The exact optional selection, never a fallback to another identity. */
    public UUID requestedHunter(UUID id,long now){return pending(id,now)?entries.get(id).selectedHunter:null;}
    /** Cancel only a still-queued request; never recall a native roster or undo a completed assignment. */
    public boolean cancel(UUID id,long now){
        var e=entries.get(id);if(e==null)return false;
        expire(e,now);
        if(e.status!=Status.QUEUED)return false;
        e.status=Status.CANCELLED;e.added=0;e.completed=now;return true;
    }
    public boolean pending(UUID id,long now){var e=entries.get(id);if(e==null)return false;expire(e,now);return fresh(e,now)&&e.status==Status.QUEUED;}
    public boolean complete(UUID id,long now,int added){
        if(added<0||added>MAX_ROSTER)throw new IllegalArgumentException("Invalid dispatch result");
        if(!pending(id,now))return false;
        var e=entries.get(id);e.added=added;e.completed=now;e.status=added==0?Status.NO_ADDITIONAL_TEAM:Status.DISPATCHED;return true;
    }
}
