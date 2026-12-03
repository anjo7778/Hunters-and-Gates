package com.huntersandgates.monster;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Fail closed if a missing native incident cannot be reconstructed from complete recorded history. */
public final class WithdrawalRecoveryPlan {
    public static final int HISTORY_LIMIT=32;
    public enum State { HELD, ACTIVE, DEAD, UNVERIFIED }
    public record Participant(UUID id,State state){
        public Participant {Objects.requireNonNull(id);Objects.requireNonNull(state);}
    }
    public record Operation(UUID id,UUID gateId,int rank,String type,String outcome,String note){}
    public record Plan(UUID operation,List<UUID> historical,List<UUID> active){
        public Plan {Objects.requireNonNull(operation);historical=List.copyOf(historical);active=List.copyOf(active);}
    }
    private WithdrawalRecoveryPlan(){}
    public static Optional<Plan> recover(UUID incident,int rank,boolean cleared,List<UUID> history,
                                         List<Participant> evidence,List<Operation> operations){
        if(incident==null||rank<1||rank>9||!cleared||history==null||history.isEmpty()||history.size()>=HISTORY_LIMIT
                ||evidence==null||evidence.size()!=history.size()||operations==null)return Optional.empty();
        var unique=new HashSet<UUID>();
        for(UUID id:history)if(id==null||!unique.add(id))return Optional.empty();
        var observed=new HashSet<UUID>();boolean held=false;var active=new java.util.ArrayList<UUID>();
        for(var p:evidence){
            if(p==null||!unique.contains(p.id())||!observed.add(p.id())||p.state()==State.UNVERIFIED)return Optional.empty();
            if(p.state()==State.HELD)held=true;
            if(p.state()==State.ACTIVE)active.add(p.id());
        }
        if(!held)return Optional.empty();
        // One original, still-open native record only. A successful or ambiguous
        // record is not permission to execute native settlement a second time.
        var matching=operations.stream().filter(o->o!=null&&incident.equals(o.gateId())&&"GATE_BREAK".equalsIgnoreCase(o.type())).toList();
        if(matching.size()!=1)return Optional.empty();
        var o=matching.getFirst();
        if(o.id()==null||o.rank()!=rank||!"ACTIVE".equalsIgnoreCase(o.outcome())||!"REAL_SLR_DUNGEON_BREAK".equals(o.note()))return Optional.empty();
        return Optional.of(new Plan(o.id(),history,active));
    }
}
