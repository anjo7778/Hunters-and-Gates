package com.huntersandgates.monster.intelligence.group;

import com.huntersandgates.monster.intelligence.model.CognitionTraits;
import java.util.*;

/** Tactical roles partition actual visible allies; this planner creates no members, resources or abilities. */
public final class GroupTactics {
    public enum Role { LEADER, SCOUT, DEFENDER, STRIKER, RANGED, SUPPORT, WITHDRAW }
    public enum Order { HOLD, ADVANCE, SPREAD, FLANK, COVER_RETREAT, WITHDRAW }
    public record Member(UUID id,CognitionTraits traits,double healthFraction,
                         boolean mobile,boolean ranged,boolean support,boolean canGuard,
                         boolean canCommunicate,boolean threatened) {
        public Member {
            Objects.requireNonNull(id);Objects.requireNonNull(traits);
            if (!Double.isFinite(healthFraction)||healthFraction<=0||healthFraction>1)
                throw new IllegalArgumentException("Invalid living group member");
        }
    }
    public record Assignment(UUID member,Role role,Order order) {}
    public record Plan(Optional<UUID> commander,List<Assignment> assignments,int cohesion,boolean succession) {
        public Plan { commander=Objects.requireNonNull(commander);assignments=List.copyOf(assignments); }
        public Optional<Assignment> forMember(UUID id) { return assignments.stream().filter(a->a.member().equals(id)).findFirst(); }
    }
    private GroupTactics() {}

    /** The adapter includes only genuinely perceived/communicating members and witnessed losses. */
    public static Plan plan(List<Member> knownMembers,UUID priorCommander,int witnessedLosses,
                            boolean observedAreaThreat,boolean defendingHome) {
        Objects.requireNonNull(knownMembers);
        if (knownMembers.size()>32||witnessedLosses<0||witnessedLosses>32)
            throw new IllegalArgumentException("Group planning exceeds bounded local knowledge");
        List<Member> members=knownMembers.stream().sorted(Comparator.comparing(Member::id)).toList();
        if (members.stream().map(Member::id).distinct().count()!=members.size()) throw new IllegalArgumentException("Duplicate group member");
        if (members.isEmpty()) return new Plan(Optional.empty(),List.of(),0,false);
        Comparator<Member> leadership=Comparator.comparingInt((Member m)->m.traits().leadership()*2
                +m.traits().discipline()+m.traits().experience()).thenComparing(Member::id,Comparator.reverseOrder());
        Member leader=members.stream().filter(m->m.canCommunicate()&&m.healthFraction()>.15&&m.traits().cooperation()>=20)
                .max(leadership).orElse(null);
        int average=members.stream().mapToInt(m->(m.traits().discipline()+m.traits().cooperation()+m.traits().courage())/3).sum()/members.size();
        boolean lostCommander=priorCommander!=null&&members.stream().noneMatch(m->m.id().equals(priorCommander));
        int cohesion=Math.max(0,Math.min(100,average-witnessedLosses*8-(lostCommander?15:0)
                +(leader==null?0:leader.traits().leadership()/10)));
        List<Assignment> assignments=new ArrayList<>();
        int flankIndex=0;
        for (Member m:members) {
            boolean withdraw=m.mobile()&&m.threatened()&&(m.healthFraction()<.2+m.traits().selfPreservation()/500.0
                    ||cohesion<20&&m.traits().courage()<60);
            Role role=withdraw?Role.WITHDRAW:m==leader?Role.LEADER:m.support()?Role.SUPPORT:m.ranged()?Role.RANGED:
                    m.canGuard()&&defendingHome?Role.DEFENDER:m.mobile()&&m.traits().perception()>65?Role.SCOUT:Role.STRIKER;
            Order order;
            if (withdraw) order=Order.WITHDRAW;
            else if (observedAreaThreat&&m.mobile()) order=Order.SPREAD;
            else if (defendingHome||!m.mobile()||!m.canCommunicate()) order=Order.HOLD;
            else if (witnessedLosses>0&&m.canGuard()&&cohesion>=35) order=Order.COVER_RETREAT;
            else if (role==Role.SUPPORT||role==Role.RANGED) order=Order.HOLD;
            else if (m.traits().cooperation()>=40&&m.traits().creativity()>=40&&cohesion>=35&&flankIndex++%2==1) order=Order.FLANK;
            else order=Order.ADVANCE;
            assignments.add(new Assignment(m.id(),role,order));
        }
        return new Plan(Optional.ofNullable(leader).map(Member::id),assignments,cohesion,lostCommander&&leader!=null);
    }
}
