package com.huntersandgates.monarch;

import com.huntersandgates.policy.AuthorityLedger.Stage;
import com.huntersandgates.policy.PowerHolder;
import java.util.*;

/** Private room/return ownership only. A reservation never grants Authority. */
public record MonarchSoloTrialState(long revision,Map<UUID,Visit> visits) {
    public static final int SLOTS=16, MAX_VISITS=100_000;
    public enum Status { PREPARING, ACTIVE, RETURNING, CLOSED }
    public record ReturnPoint(String dimension,double x,double y,double z,float yaw,float pitch){
        public ReturnPoint{
            if(dimension==null||dimension.length()>128||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>29_999_900
                    ||Math.abs(z)>29_999_900||Math.abs(y)>2048||!Float.isFinite(yaw)||!Float.isFinite(pitch))
                throw new IllegalArgumentException("Invalid private trial return point");
            if(dimension.equals("huntersgates:monarch_trials"))throw new IllegalArgumentException("Return must be outside the trial realm");
        }
    }
    public record Visit(UUID instance,PowerHolder holder,String monarch,Stage stage,UUID body,int slot,
                        ReturnPoint home,long startedAt,Status status,boolean victory){
        public Visit{
            Objects.requireNonNull(instance);Objects.requireNonNull(body);Objects.requireNonNull(holder);
            Objects.requireNonNull(home);Objects.requireNonNull(status);
            if(instance.equals(new UUID(0,0))||body.equals(new UUID(0,0))||holder.id().equals(new UUID(0,0))
                    ||!MonarchAuthorityProof.supported(holder,monarch)||(stage!=Stage.PARTIAL&&stage!=Stage.COMPLETE)
                    ||slot<0||slot>=SLOTS||startedAt<0||victory&&(status==Status.PREPARING||status==Status.ACTIVE))
                throw new IllegalArgumentException("Invalid solo trial reservation");
        }
        public boolean open(){return status!=Status.CLOSED;}
        Visit progress(Status next,boolean won){
            boolean allowed=status==Status.PREPARING&&(next==Status.ACTIVE||next==Status.RETURNING)
                    ||status==Status.ACTIVE&&next==Status.RETURNING||status==Status.RETURNING&&next==Status.CLOSED;
            if(!allowed||won&&status!=Status.ACTIVE&&!(victory&&status==Status.RETURNING)||victory&&!won)
                throw new IllegalArgumentException("Invalid solo trial transition");
            return new Visit(instance,holder,monarch,stage,body,slot,home,startedAt,next,won);
        }
    }
    public MonarchSoloTrialState{
        visits=Map.copyOf(visits);
        if(revision<0||visits.size()>MAX_VISITS)throw new IllegalArgumentException("Invalid solo trial ledger");
        var owners=new HashSet<PowerHolder>();var bodies=new HashSet<UUID>();var slots=new HashSet<Integer>();
        for(var entry:visits.entrySet()){
            var visit=entry.getValue();if(!entry.getKey().equals(visit.instance()))throw new IllegalArgumentException("Trial ID mismatch");
            if(visit.open()&&(!owners.add(visit.holder())||!bodies.add(visit.body())||!slots.add(visit.slot())))
                throw new IllegalArgumentException("A solo owner, body or room is already reserved");
        }
    }
    public static MonarchSoloTrialState empty(){return new MonarchSoloTrialState(0,Map.of());}
    public Optional<Visit> active(PowerHolder holder){return visits.values().stream().filter(v->v.open()&&v.holder().equals(holder)).findFirst();}
    public int availableSlot(){
        var busy=new HashSet<Integer>();visits.values().stream().filter(Visit::open).forEach(v->busy.add(v.slot()));
        for(int slot=0;slot<SLOTS;slot++)if(!busy.contains(slot))return slot;return -1;
    }
    public MonarchSoloTrialState reserve(Visit visit){
        if(visit.status()!=Status.PREPARING||visits.containsKey(visit.instance()))throw new IllegalArgumentException("Trial reservation already exists");
        var next=new HashMap<>(visits);next.put(visit.instance(),visit);return advance(next);
    }
    public MonarchSoloTrialState transition(UUID id,Status expected,Status next,boolean victory){
        var visit=visits.get(id);
        if(visit==null||visit.status()!=expected)throw new IllegalArgumentException("Solo return owner changed");
        var records=new HashMap<>(visits);records.put(id,visit.progress(next,victory));return advance(records);
    }
    private MonarchSoloTrialState advance(Map<UUID,Visit> next){
        if(revision==Long.MAX_VALUE)throw new IllegalStateException("Solo trial ledger is read-only");
        return new MonarchSoloTrialState(revision+1,next);
    }
}
