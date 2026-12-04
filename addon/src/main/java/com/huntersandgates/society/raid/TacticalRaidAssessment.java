package com.huntersandgates.society.raid;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Provisional planning advice only. No admission, encounter, ability, casualty or reward authority. */
public final class TacticalRaidAssessment {
    public enum Role {
        FIGHTER(110,100,90), TANKER(75,155,70), ASSASSIN(135,65,145),
        MAGE(125,70,120), RANGER(120,75,130), HEALER(55,125,95), UNKNOWN(70,70,70);
        final int offense, endurance, reach;
        Role(int offense, int endurance, int reach) { this.offense=offense; this.endurance=endurance; this.reach=reach; }
    }
    /** Explicit scenario hypotheses; UNKNOWN is the only unscouted native gate adapter. */
    public enum Context {
        UNKNOWN(100,100,100), CLOSE_PRESSURE(100,135,75), RANGED_PRESSURE(90,85,140),
        SWARM(125,115,105), ARMORED(140,100,80);
        final int offense, endurance, reach;
        Context(int offense, int endurance, int reach) { this.offense=offense; this.endurance=endurance; this.reach=reach; }
    }
    public enum Risk { LOW, GUARDED, HIGH, CRITICAL, UNAVAILABLE }
    public record Member(UUID id, Role role, long nativePower, int fatigue, boolean ready) {
        public Member {
            Objects.requireNonNull(id); Objects.requireNonNull(role);
            if (nativePower < 0 || fatigue < 0 || fatigue > 100) throw new IllegalArgumentException("Invalid native capability input");
        }
    }
    public record Report(Risk risk, int ready, int rosterSize, boolean unscouted, List<String> cautions) {
        public Report { cautions = List.copyOf(cautions); }
    }
    private static final long PLANNING_POWER_CAP = 1_000_000_000L;
    private TacticalRaidAssessment() {}

    /** No mandatory class or minimum party size. All axes are approximate planning signals, not combat stats. */
    public static Report assess(List<Member> roster, long nativeTeamPower, Context context) {
        Objects.requireNonNull(roster); Objects.requireNonNull(context);
        if (roster.size() > 50 || nativeTeamPower <= 0 || nativeTeamPower > PLANNING_POWER_CAP)
            throw new IllegalArgumentException("Invalid native raid planning budget");
        var ids = new HashSet<UUID>();
        long offense=0, endurance=0, reach=0;
        int ready=0, unknown=0;
        for (var member : roster) {
            Objects.requireNonNull(member);
            if (!ids.add(member.id())) throw new IllegalArgumentException("Duplicate raid participant");
            if (!member.ready() || member.nativePower()==0) continue;
            ready++;
            if (member.role()==Role.UNKNOWN) unknown++;
            long effective = Math.min(member.nativePower(), PLANNING_POWER_CAP) * (100-member.fatigue()/2) / 100;
            offense += effective * member.role().offense / 100;
            endurance += effective * member.role().endurance / 100;
            reach += effective * member.role().reach / 100;
        }
        var cautions=new ArrayList<String>();
        if (ready==0) return new Report(Risk.UNAVAILABLE,0,roster.size(),context==Context.UNKNOWN,List.of("No ready registered Hunters in this roster."));
        if (ready<roster.size()) cautions.add("Unavailable or exhausted native roster members are excluded.");
        long attackRatio=offense*10_000/(nativeTeamPower*context.offense);
        long enduranceRatio=endurance*10_000/(nativeTeamPower*context.endurance);
        long reachRatio=reach*10_000/(nativeTeamPower*context.reach);
        long weakest=Math.min(attackRatio,Math.min(enduranceRatio,reachRatio));
        Risk risk=weakest<50?Risk.CRITICAL:weakest<90?Risk.HIGH:weakest<135?Risk.GUARDED:Risk.LOW;
        if (attackRatio<100) cautions.add("Estimated offensive coverage is limited.");
        if (enduranceRatio<100) cautions.add("Estimated endurance and protection are limited.");
        if (reachRatio<100) cautions.add("Estimated mobility or reach is limited.");
        if (context==Context.UNKNOWN) {
            if (risk==Risk.LOW) risk=Risk.GUARDED;
            cautions.add("Enemy traits, terrain, boss mechanics and supplies are unverified.");
        }
        if (unknown>0) {
            if (risk.ordinal()<Risk.HIGH.ordinal()) risk=Risk.HIGH;
            cautions.add("Some native combat roles are not reviewed.");
        }
        return new Report(risk,ready,roster.size(),context==Context.UNKNOWN,cautions);
    }
}
