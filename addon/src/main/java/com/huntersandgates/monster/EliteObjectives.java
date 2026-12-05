package com.huntersandgates.monster;

import java.io.*;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Personal intentions of the existing conserved individuals, in their ecology checkpoint.
 * Observations enter only through the authenticated native lease adapter. */
public final class EliteObjectives {
    public static final int MAX_HISTORY=4, MAX_HITS=65_535;
    public static final long LOST_TARGET_TICKS=1_200;
    public enum Goal { PURSUE_INTRUDER, RECOVER }
    public enum Status { ACTIVE, SUSPENDED, COMPLETED, ABANDONED, FALLEN, DISPERSED }
    public record Point(int x,int y,int z) {
        public Point {
            if(Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||y < -2048||y>2048)
                throw new IllegalArgumentException("Invalid observed objective position");
        }
    }
    public record Observation(UUID target,Point point,double distanceSquared) {
        public Observation {
            Objects.requireNonNull(target);Objects.requireNonNull(point);
            if(!Double.isFinite(distanceSquared)||distanceSquared<0||distanceSquared>32*32)
                throw new IllegalArgumentException("Objective observation outside native range");
        }
    }
    public record Plan(UUID individual,Region home,long sequence,Goal goal,Status status,UUID target,Point lastSeen,
                       long started,long observed,long updated,double initialDistanceSquared,double closestDistanceSquared,
                       float initialHealth,float health,int acceptedHits,long lastHit) {
        public Plan {
            Objects.requireNonNull(individual);Objects.requireNonNull(home);Objects.requireNonNull(goal);Objects.requireNonNull(status);
            if(sequence<1||started<0||observed<started||updated<observed||acceptedHits<0||acceptedHits>MAX_HITS
                    ||lastHit < -1||lastHit>updated||lastHit>=0&&lastHit<started||(acceptedHits==0)!=(lastHit==-1)
                    ||!Float.isFinite(initialHealth)||initialHealth<=0||initialHealth>1
                    ||!Float.isFinite(health)||health<=0||health>1
                    ||!Double.isFinite(initialDistanceSquared)||initialDistanceSquared<0||initialDistanceSquared>32*32
                    ||!Double.isFinite(closestDistanceSquared)||closestDistanceSquared<0||closestDistanceSquared>initialDistanceSquared)
                throw new IllegalArgumentException("Invalid individual objective progress");
            if(goal==Goal.PURSUE_INTRUDER&&(target==null||target.equals(individual)||lastSeen==null
                    ||!Region.atBlock(lastSeen.x(),lastSeen.z()).equals(home)))
                throw new IllegalArgumentException("Invalid observed individual target");
            if(goal==Goal.RECOVER&&(target!=null||lastSeen!=null||acceptedHits!=0||initialDistanceSquared!=0||closestDistanceSquared!=0))
                throw new IllegalArgumentException("Recovery cannot contain invented combat");
            if(goal==Goal.RECOVER&&status==Status.COMPLETED&&(health<.85F||health<initialHealth))
                throw new IllegalArgumentException("Recovery outcome lacks restored native health");
        }
        public boolean terminal(){return status!=Status.ACTIVE&&status!=Status.SUSPENDED;}
    }
    private static final class Track {
        Plan current;
        final ArrayDeque<Plan> history=new ArrayDeque<>();
        Track(Plan current){this.current=current;}
    }
    private final NavigableMap<UUID,Track> tracks=new TreeMap<>();
    public Optional<Plan> current(UUID individual){var t=tracks.get(individual);return Optional.ofNullable(t==null?null:t.current);}
    public List<Plan> history(UUID individual){var t=tracks.get(individual);return t==null?List.of():List.copyOf(t.history);}
    public int individuals(){return tracks.size();}
    private static boolean owns(MonsterSocietyState state,MonsterPresences.Lease lease,UUID individual){
        return lease!=null&&lease.role()==MonsterPresences.Role.EXCEPTIONAL
                &&state.presence(lease.home()).filter(lease::equals).isPresent()
                &&state.elite(lease.home()).filter(e->e.alive()&&e.id().equals(individual)).isPresent()
                &&state.presenceVitals(lease.home()).filter(v->v.individualId().equals(individual)).isPresent();
    }
    private static Plan change(Plan p,Status status,Point point,long observed,long now,double closest,float health,int hits,long lastHit){
        return new Plan(p.individual,p.home,p.sequence,p.goal,status,p.target,point,p.started,observed,now,
                p.initialDistanceSquared,closest,p.initialHealth,health,hits,lastHit);
    }
    private boolean replace(Track t,Plan p){if(t.current.equals(p))return false;t.current=p;return true;}
    private boolean begin(UUID individual,Region home,Goal goal,Observation target,float health,long now){
        var t=tracks.get(individual);var previous=t==null?null:t.current;
        if(previous!=null&&(!previous.terminal()||previous.sequence==Long.MAX_VALUE||now<previous.updated))return false;
        long sequence=previous==null?1:previous.sequence+1;
        var p=new Plan(individual,home,sequence,goal,Status.ACTIVE,target==null?null:target.target,
                target==null?null:target.point,now,now,now,target==null?0:target.distanceSquared,
                target==null?0:target.distanceSquared,health,health,0,-1);
        if(t==null){tracks.put(individual,new Track(p));return true;}
        t.history.addLast(previous);while(t.history.size()>MAX_HISTORY)t.history.removeFirst();
        t.current=p;return true;
    }
    /** Health already belongs to the native presence owner; observation never heals or pays. */
    boolean observe(MonsterSocietyState state,MonsterPresences.Lease lease,UUID individual,Observation target,long now){
        if(now<0||!owns(state,lease,individual))return false;
        var colony=state.colony(lease.home()).orElseThrow();
        if(colony.extinct())return false;
        float health=state.presenceHealth(lease.home());
        boolean recovery=health<.55F||colony.stock()<Math.max(1,colony.population());
        if(target!=null&&(!Region.atBlock(target.point.x(),target.point.z()).equals(lease.home())||target.target.equals(individual)))return false;
        var t=tracks.get(individual);var p=t==null?null:t.current;
        if(p!=null&&now<p.updated)return false;
        boolean changed=false;
        if(p!=null&&!p.terminal()){
            if(p.goal==Goal.RECOVER){
                // Healthy supply alone cannot complete an injury goal, and low
                // supply cannot be bypassed by giving the body a fresh lease.
                boolean restored=!recovery&&health>=.85F&&health>=p.initialHealth;
                return replace(t,change(p,restored?Status.COMPLETED:Status.ACTIVE,null,now,now,0,health,0,-1));
            }
            if(recovery){
                changed=replace(t,change(p,Status.ABANDONED,p.lastSeen,p.observed,now,p.closestDistanceSquared,health,p.acceptedHits,p.lastHit));
            }else if(target!=null&&target.target.equals(p.target)){
                return replace(t,change(p,Status.ACTIVE,target.point,now,now,Math.min(p.closestDistanceSquared,target.distanceSquared),health,p.acceptedHits,p.lastHit));
            }else{
                Status status=now-p.observed>=LOST_TARGET_TICKS?Status.ABANDONED:Status.SUSPENDED;
                return replace(t,change(p,status,p.lastSeen,p.observed,now,p.closestDistanceSquared,health,p.acceptedHits,p.lastHit));
            }
        }
        // Observe and settle already accepted objectives above under their original identity.
        // New intentions are prospective Dynamic admissions, including a replacement recovery goal.
        if(!state.difficulty().dynamic())return changed;
        if(recovery)return begin(individual,lease.home(),Goal.RECOVER,null,health,now)||changed;
        if(target!=null){
            // A completed victim cannot be reaccepted from a stale native body
            // snapshot; the short history is not an alternative casualty ledger.
            if(t!=null&&(sameCompleted(t.current,target.target)||t.history.stream().anyMatch(v->sameCompleted(v,target.target))))return changed;
            return begin(individual,lease.home(),Goal.PURSUE_INTRUDER,target,health,now)||changed;
        }
        return changed;
    }
    private static boolean sameCompleted(Plan p,UUID target){return p.goal==Goal.PURSUE_INTRUDER&&p.status==Status.COMPLETED&&p.target.equals(target);}
    boolean acceptedHit(MonsterSocietyState state,MonsterPresences.Lease lease,UUID individual,UUID victim,long now){
        if(!owns(state,lease,individual))return false;
        var t=tracks.get(individual);var p=t==null?null:t.current;
        if(p==null||p.goal!=Goal.PURSUE_INTRUDER||!p.target.equals(victim)||now<p.updated||now<=p.lastHit
                ||p.acceptedHits==MAX_HITS||p.status!=Status.ACTIVE&&p.status!=Status.COMPLETED)return false;
        return replace(t,change(p,p.status,p.lastSeen,p.observed,now,p.closestDistanceSquared,p.health,p.acceptedHits+1,now));
    }
    boolean confirmedKill(MonsterSocietyState state,MonsterPresences.Lease lease,UUID individual,UUID victim,long now){
        if(!owns(state,lease,individual))return false;
        var t=tracks.get(individual);var p=t==null?null:t.current;
        if(p==null||p.terminal()||p.goal!=Goal.PURSUE_INTRUDER||!p.target.equals(victim)||now<p.updated)return false;
        return replace(t,change(p,Status.COMPLETED,p.lastSeen,p.observed,now,p.closestDistanceSquared,p.health,p.acceptedHits,p.lastHit));
    }
    void suspended(UUID individual){
        var t=tracks.get(individual);if(t==null||t.current.terminal())return;
        var p=t.current;t.current=change(p,Status.SUSPENDED,p.lastSeen,p.observed,p.updated,p.closestDistanceSquared,p.health,p.acceptedHits,p.lastHit);
    }
    void retired(UUID individual,boolean dead){
        var t=tracks.get(individual);if(t==null||t.current.terminal())return;
        var p=t.current;t.current=change(p,dead?Status.FALLEN:Status.DISPERSED,p.lastSeen,p.observed,p.updated,p.closestDistanceSquared,p.health,p.acceptedHits,p.lastHit);
    }
    void homeLost(UUID individual,boolean stillPhysical){
        var t=tracks.get(individual);if(t==null||t.current.terminal())return;
        var p=t.current;t.current=change(p,stillPhysical?Status.ABANDONED:Status.DISPERSED,p.lastSeen,p.observed,p.updated,p.closestDistanceSquared,p.health,p.acceptedHits,p.lastHit);
    }
    void write(DataOutputStream out)throws IOException{
        out.writeInt(tracks.size());
        for(var t:tracks.values()){
            out.writeByte(t.history.size());for(var p:t.history)writePlan(out,p);writePlan(out,t.current);
        }
    }
    private static void writePlan(DataOutputStream out,Plan p)throws IOException{
        uuid(out,p.individual);out.writeInt(p.home.x());out.writeInt(p.home.z());out.writeLong(p.sequence);
        out.writeUTF(p.goal.name());out.writeUTF(p.status.name());out.writeBoolean(p.target!=null);
        if(p.target!=null){uuid(out,p.target);out.writeInt(p.lastSeen.x);out.writeInt(p.lastSeen.y);out.writeInt(p.lastSeen.z);}
        out.writeLong(p.started);out.writeLong(p.observed);out.writeLong(p.updated);
        out.writeDouble(p.initialDistanceSquared);out.writeDouble(p.closestDistanceSquared);
        out.writeFloat(p.initialHealth);out.writeFloat(p.health);out.writeInt(p.acceptedHits);out.writeLong(p.lastHit);
    }
    void read(DataInputStream in,MonsterSocietyState state)throws IOException{
        int count=in.readInt();if(count<0||count>MAX_COLONIES*MAX_ELITE_GENERATIONS)throw new IllegalArgumentException("Too many individual objectives");
        for(int index=0;index<count;index++){
            int size=in.readUnsignedByte();if(size>MAX_HISTORY)throw new IllegalArgumentException("Too much individual objective history");
            var entries=new ArrayList<Plan>();for(int n=0;n<=size;n++)entries.add(readPlan(in));
            var current=entries.getLast();var t=new Track(current);long sequence=-1,last=-1;
            for(int n=0;n<entries.size();n++){
                var p=entries.get(n);
                if(!p.individual.equals(current.individual)||!p.home.equals(current.home)||p.sequence<=sequence||p.started<last
                        ||n<size&&!p.terminal())throw new IllegalArgumentException("Invalid individual objective history");
                sequence=p.sequence;last=p.updated;if(n<size)t.history.addLast(p);
            }
            var elite=state.eliteHistory(current.home).stream().filter(e->e.id().equals(current.individual)).findFirst().orElse(null);
            if(elite==null||!elite.alive()&&!current.terminal()
                    ||!current.terminal()&&(state.colony(current.home).orElseThrow().extinct()||state.campaigns().departedElite(current.home))
                    ||tracks.putIfAbsent(current.individual,t)!=null)throw new IllegalArgumentException("Foreign, retired or duplicate objective owner");
        }
    }
    private static Plan readPlan(DataInputStream in)throws IOException{
        UUID individual=uuid(in);Region home=new Region(in.readInt(),in.readInt());long sequence=in.readLong();
        Goal goal=Goal.valueOf(in.readUTF());Status status=Status.valueOf(in.readUTF());
        int marker=in.readUnsignedByte();if(marker>1)throw new IllegalArgumentException("Invalid target marker");
        UUID target=marker==1?uuid(in):null;Point point=marker==1?new Point(in.readInt(),in.readInt(),in.readInt()):null;
        return new Plan(individual,home,sequence,goal,status,target,point,in.readLong(),in.readLong(),in.readLong(),
                in.readDouble(),in.readDouble(),in.readFloat(),in.readFloat(),in.readInt(),in.readLong());
    }
    private static void uuid(DataOutputStream out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID uuid(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
}
