package com.huntersandgates.families.sans.ranged;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One live actor/session's mechanical capacity. No mana, XP, cooldown,
 * damage or effect authorization. Native funding and controller leases remain
 * independent mandatory checks before a caller may activate effects.
 * Temporary, persistent and Gate sources all use this same ledger. */
public final class RangedCapacityLedger {
    static final int MAX_BLASTER_POINTS=72;
    public record Limits(int blasters,int bones){
        public Limits {if(blasters<0||blasters>MAX_BLASTER_POINTS||bones<0||bones>384)throw new IllegalArgumentException("Unsupported mechanical limits");}
    }
    public record Occupied(int blasters,int bones,int sources,int pending){}
    private enum State { PENDING,ACTIVE,CLOSED }
    public static final class Lease {
        private final RangedCapacityLedger owner;
        private final UUID source;
        private int blasters,bones;
        private long revision;
        private State state=State.ACTIVE;
        private Lease(RangedCapacityLedger owner,UUID source,int blasters,int bones){
            this.owner=owner;this.source=source;this.blasters=blasters;this.bones=bones;
        }
        public UUID source(){return source;}
        public int blasters(){return blasters;}
        public int bones(){return bones;}
        public boolean active(){return state==State.ACTIVE;}
    }
    public static final class Reservation {
        private final RangedCapacityLedger owner;
        private final UUID id,source;
        private final Lease previous;
        private final long previousRevision,expires;
        private final int blasters,bones,heldBlasters,heldBones;
        private State state=State.PENDING;
        private Reservation(RangedCapacityLedger owner,UUID id,UUID source,Lease previous,int blasters,int bones,long now){
            this.owner=owner;this.id=id;this.source=source;this.previous=previous;this.blasters=blasters;this.bones=bones;
            previousRevision=previous==null?0:previous.revision;expires=now+2;
            heldBlasters=Math.max(0,blasters-(previous==null?0:previous.blasters));
            heldBones=Math.max(0,bones-(previous==null?0:previous.bones));
        }
        public UUID id(){return id;}
        public boolean pending(){return state==State.PENDING;}
    }
    /** Read-only same-native-tick view of one already occupied source. A
     * continued firing quote may reuse its own points without releasing them
     * or making those points available to any other source. No lease/mutator,
     * mana, effect, source admission or native payment is exposed here. */
    public static final class Retained {
        private final RangedCapacityLedger owner;private final Lease original;
        private final long tick,revision;private final Occupied occupied;
        private final int blasters,bones;
        private Retained(RangedCapacityLedger owner,Lease original,long tick){
            this.owner=owner;this.original=original;this.tick=tick;revision=original.revision;occupied=owner.occupied();blasters=original.blasters;bones=original.bones;
        }
        public UUID source(){return original.source;}public int blasters(){return blasters;}public int bones(){return bones;}
        boolean belongsTo(RangedCapacityLedger expected){return owner==expected;}
        public boolean current(Limits limits,long now){
            return limits!=null&&!owner.closed&&now==tick&&owner.tick==tick&&original.owner==owner&&original.active()
                    &&owner.active.get(original.source)==original&&original.revision==revision&&original.blasters==blasters&&original.bones==bones
                    &&occupied.equals(owner.occupied())&&occupied.blasters()<=limits.blasters()&&occupied.bones()<=limits.bones();
        }
    }
    private static final int MAX_SOURCES=64;
    private final UUID actor,session;
    private final Map<UUID,Lease> active=new HashMap<>();
    private final Map<UUID,Reservation> pending=new HashMap<>();
    private long tick=-1;
    private boolean closed;
    public RangedCapacityLedger(UUID actor,UUID session){
        this.actor=identity(actor);this.session=identity(session);
    }
    private static UUID identity(UUID id){
        if(id==null||id.equals(new UUID(0,0)))throw new IllegalArgumentException("Live native identity required");return id;
    }
    public boolean matches(UUID actor,UUID session){return !closed&&this.actor.equals(actor)&&this.session.equals(session);}
    public void tick(long now){time(now);}
    private void time(long now){
        if(now<0||now<tick||now>Long.MAX_VALUE-2)throw new IllegalArgumentException("Monotonic native tick required");
        tick=now;
        for(var reservation:new ArrayList<>(pending.values()))if(now>reservation.expires)abort(reservation);
    }
    public Occupied occupied(){
        int blasters=0,bones=0,newSources=0;
        for(var lease:active.values()){blasters+=lease.blasters;bones+=lease.bones;}
        for(var reservation:pending.values()){
            blasters+=reservation.heldBlasters;bones+=reservation.heldBones;if(reservation.previous==null)newSources++;
        }
        return new Occupied(blasters,bones,active.size()+newSources,pending.size());
    }
    public Optional<Reservation> reserve(UUID plan,UUID source,int blasters,int bones,Limits limits,long now){
        return prepare(plan,source,null,blasters,bones,limits,now);
    }
    Optional<Retained> retained(Lease original,Limits limits,long now){
        Objects.requireNonNull(limits);time(now);
        if(closed||original==null||original.owner!=this||!original.active()||active.get(original.source)!=original)return Optional.empty();
        var view=new Retained(this,original,now);return view.current(limits,now)?Optional.of(view):Optional.empty();
    }
    /** Caller may apply a resize only once old committed charges have completed
     * or been legitimately retired. Positive differences remain reserved while
     * old points stay occupied; abort never shrinks the original paid source. */
    public Optional<Reservation> resize(UUID plan,Lease previous,int blasters,int bones,Limits limits,long now){
        return previous==null?Optional.empty():prepare(plan,previous.source,previous,blasters,bones,limits,now);
    }
    /** Non-construct utility still occupies one source in the same64-source
     * envelope. Zero points cannot enter through ordinary construct reserve. */
    public Optional<Reservation> reserveUtility(UUID plan,UUID source,Limits limits,long now){return prepare(plan,source,null,0,0,limits,now,true);}
    private Optional<Reservation> prepare(UUID id,UUID source,Lease previous,int blasters,int bones,Limits limits,long now){return prepare(id,source,previous,blasters,bones,limits,now,false);}
    private Optional<Reservation> prepare(UUID id,UUID source,Lease previous,int blasters,int bones,Limits limits,long now,boolean utility){
        Objects.requireNonNull(limits);identity(id);identity(source);time(now);
        if(closed||pending.containsKey(id)||blasters<0||bones<0||blasters>MAX_BLASTER_POINTS||bones>384||blasters+bones==0&&!utility)return Optional.empty();
        if(previous==null){
            if(active.containsKey(source)||pending.values().stream().anyMatch(r->r.source.equals(source)))return Optional.empty();
        }else if(previous.owner!=this||!previous.active()||active.get(source)!=previous||previous.revision==Long.MAX_VALUE
                ||pending.values().stream().anyMatch(r->r.previous==previous))return Optional.empty();
        var occupied=occupied();
        if(previous==null&&occupied.sources()>=MAX_SOURCES)return Optional.empty();
        int projectedBlasters=occupied.blasters()-(previous==null?0:previous.blasters)+blasters;
        int projectedBones=occupied.bones()-(previous==null?0:previous.bones)+bones;
        if((projectedBlasters>limits.blasters()||projectedBones>limits.bones())&&!draining(previous,blasters,bones))return Optional.empty();
        var reservation=new Reservation(this,id,source,previous,blasters,bones,now);pending.put(id,reservation);
        return Optional.of(reservation);
    }
    public boolean valid(Reservation reservation,Limits liveLimits,long now){
        Objects.requireNonNull(liveLimits);time(now);
        if(closed||reservation==null||reservation.owner!=this||!reservation.pending()||pending.get(reservation.id)!=reservation)return false;
        var previous=reservation.previous;
        if(previous!=null&&(!previous.active()||active.get(previous.source)!=previous||previous.revision!=reservation.previousRevision))return false;
        var occupied=occupied();
        int projectedBlasters=occupied.blasters()-reservation.heldBlasters-(previous==null?0:previous.blasters)+reservation.blasters;
        int projectedBones=occupied.bones()-reservation.heldBones-(previous==null?0:previous.bones)+reservation.bones;
        return projectedBlasters<=liveLimits.blasters()&&projectedBones<=liveLimits.bones()
                ||draining(previous,reservation.blasters,reservation.bones);
    }
    private static boolean draining(Lease previous,int blasters,int bones){
        // Losing a capacity bonus can leave several already-paid sources above
        // the new total. Permit each real source to shrink monotonically even
        // before all the others have drained; never trade an over-limit shrink
        // in one channel for a free expansion in the other.
        return previous!=null&&blasters<=previous.blasters&&bones<=previous.bones
                &&(blasters<previous.blasters||bones<previous.bones);
    }
    /** Capacity bookkeeping only; a native funding token must ALSO authorize
     * the exact controller and plan before effects/presentation can activate. */
    public Optional<Lease> commit(Reservation reservation,Limits liveLimits,long now){
        if(!valid(reservation,liveLimits,now)){abort(reservation);return Optional.empty();}
        pending.remove(reservation.id);reservation.state=State.CLOSED;
        var lease=reservation.previous;
        if(lease==null){lease=new Lease(this,reservation.source,reservation.blasters,reservation.bones);active.put(lease.source,lease);}
        else{lease.blasters=reservation.blasters;lease.bones=reservation.bones;lease.revision++;}
        return Optional.of(lease);
    }
    public void abort(Reservation reservation){
        if(reservation!=null&&reservation.owner==this&&reservation.pending()&&pending.remove(reservation.id,reservation))reservation.state=State.CLOSED;
    }
    public void release(Lease lease){
        if(lease==null||lease.owner!=this||active.get(lease.source)!=lease)return;
        active.remove(lease.source);lease.state=State.CLOSED;
        for(var reservation:new ArrayList<>(pending.values()))if(reservation.previous==lease)abort(reservation);
    }
    public void close(){
        closed=true;
        for(var reservation:new ArrayList<>(pending.values()))abort(reservation);
        for(var lease:new ArrayList<>(active.values()))release(lease);
    }
}
