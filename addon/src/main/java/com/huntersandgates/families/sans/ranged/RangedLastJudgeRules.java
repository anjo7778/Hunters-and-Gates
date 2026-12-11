package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedProgressionRules;

/** Authored encounter arithmetic only. No player level, class, mastery or
 * resource entitlement is derived from this fixed original-opponent baseline. */
public final class RangedLastJudgeRules {
    public static final int BASELINE=1;
    public static final double MAX_HEALTH=600,RAW_OUTPUT=180;
    public static final int MAX_SOURCES=16,MAX_CUES=96;
    public static final int BLASTER_POINTS=12,BONE_POINTS=96;
    public enum Phase { JUDGMENT,NO_MERCY,BAD_TIME,SOVEREIGN_JUDGMENT,FINAL_JUDGMENT,EXHAUSTION }
    public enum Action { GASTER,BONES,GRAVITY,PERSISTENT,MANIFESTATION,DOMAIN,GATE,EVASION,UPKEEP }
    private RangedLastJudgeRules(){}
    public static int capacity(){return (int)UncappedProgressionRules.manaBasis(RAW_OUTPUT);}
    /** The old reference named low HP alone "exhausted". Here actual spent
     * reserve is mandatory; health never creates fatigue, immunity or a floor. */
    public static Phase phase(Phase previous,double health,double maximum,int mana){
        if(previous==null||!Double.isFinite(health)||!Double.isFinite(maximum)||health<0||maximum<=0
                ||mana<0||mana>capacity())throw new IllegalArgumentException("Actual finite boss state required");
        Phase observed=mana<=capacity()*.22?Phase.EXHAUSTION:
                health/maximum>.8?Phase.JUDGMENT:health/maximum>.62?Phase.NO_MERCY:
                health/maximum>.45?Phase.BAD_TIME:health/maximum>.28?Phase.SOVEREIGN_JUDGMENT:Phase.FINAL_JUDGMENT;
        return observed.ordinal()>previous.ordinal()?observed:previous;
    }
    public static int interval(Phase phase){return switch(phase){
        case JUDGMENT,NO_MERCY->26;case BAD_TIME,SOVEREIGN_JUDGMENT->18;case FINAL_JUDGMENT->12;case EXHAUSTION->32;};}
    public static int quote(Action action,int weightedWork,double output){
        if(action==null||weightedWork<1||weightedWork>384||!Double.isFinite(output)||output<0||output>RAW_OUTPUT)return -1;
        if(action==Action.GATE){
            if(weightedWork!=1)return -1;
            // Four finite waves: two Standards, two Titans and twelve bones,
            // plus the gate entry itself. No later free or unbounded volley.
            return 9*quote(Action.GASTER,1,output)+12*quote(Action.BONES,1,output);
        }
        var band=switch(action){
            case BONES,UPKEEP->UncappedProgressionRules.Band.NOMINAL;
            case MANIFESTATION,DOMAIN->UncappedProgressionRules.Band.HIGH;
            default->UncappedProgressionRules.Band.LOW;
        };
        return UncappedProgressionRules.quote(band,RAW_OUTPUT,output,weightedWork).orElse(-1);
    }
    public static int cooldown(Action action){return switch(action){
        case GASTER->20;case BONES->24;case GRAVITY->60;case PERSISTENT->120;
        case MANIFESTATION,DOMAIN->80;case GATE->400;case EVASION->60;case UPKEEP->20;};}
}
