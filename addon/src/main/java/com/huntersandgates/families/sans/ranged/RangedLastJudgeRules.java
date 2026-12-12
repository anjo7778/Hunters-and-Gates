package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedProgressionRules;

/** Authored encounter arithmetic only. No player level, class, mastery or
 * resource entitlement is derived from this fixed original-opponent baseline. */
public final class RangedLastJudgeRules {
    public static final int BASELINE=1;
    public static final double MAX_HEALTH=600,RAW_OUTPUT=180;
    public static final int MAX_SOURCES=16,MAX_CUES=96;
    public static final int BLASTER_POINTS=12,BONE_POINTS=96;
    public static final int BEYOND_CLASH=3,SOVEREIGN=4,DIVINE=5;
    /** Fixed reference-derived opponent authoring. Baseline2 is deliberately
     * absent: the pressure room owns ordinary native Husks, not paid Judges.
     * No caller value or player progression scales one of these definitions. */
    public static final class Opponent {
        private final int baseline;private final String name;private final double health,output;
        private Opponent(int baseline,String name,double health,double output){this.baseline=baseline;this.name=name;this.health=health;this.output=output;}
        public int baseline(){return baseline;}public String name(){return name;}
        public double health(){return health;}public double output(){return output;}
        public int capacity(){return (int)UncappedProgressionRules.manaBasis(output);}
    }
    private static final Opponent LAST=new Opponent(BASELINE,"The Last Judge",MAX_HEALTH,RAW_OUTPUT);
    private static final Opponent CLASH=new Opponent(BEYOND_CLASH,"Judgment challenger",160,250);
    private static final Opponent SOVEREIGN_OPPONENT=new Opponent(SOVEREIGN,"Sovereign Judge",700,250);
    private static final Opponent DIVINE_OPPONENT=new Opponent(DIVINE,"Divine Judge",1200,450);
    public enum Phase { JUDGMENT,NO_MERCY,BAD_TIME,SOVEREIGN_JUDGMENT,FINAL_JUDGMENT,EXHAUSTION }
    public enum Action { GASTER,BONES,GRAVITY,PERSISTENT,MANIFESTATION,DOMAIN,GATE,EVASION,UPKEEP }
    private RangedLastJudgeRules(){}
    public static java.util.Optional<Opponent> opponent(int baseline){return java.util.Optional.ofNullable(switch(baseline){
        case BASELINE->LAST;case BEYOND_CLASH->CLASH;case SOVEREIGN->SOVEREIGN_OPPONENT;case DIVINE->DIVINE_OPPONENT;default->null;});}
    public static int capacity(){return (int)UncappedProgressionRules.manaBasis(RAW_OUTPUT);}
    /** Reference Trials.spawnRoom authors next=now+30+slot*9. Only the
     * separate later-trial roster uses this opening stagger; baseline1 keeps
     * its original immediate first action. This is not a balance result. */
    public static int openingDelay(int baseline,int originalSlot){
        if(baseline==BASELINE&&originalSlot==0)return 0;
        if(baseline==BEYOND_CLASH&&originalSlot>=0&&originalSlot<3)return 30+9*originalSlot;
        if((baseline==SOVEREIGN||baseline==DIVINE)&&originalSlot==0)return 30;
        throw new IllegalArgumentException("Exact authored original opponent slot required");
    }
    /** The old reference named low HP alone "exhausted". Here actual spent
     * reserve is mandatory; health never creates fatigue, immunity or a floor. */
    public static Phase phase(Phase previous,double health,double maximum,int mana){
        return phase(BASELINE,previous,health,maximum,mana);
    }
    public static Phase phase(int baseline,Phase previous,double health,double maximum,int mana){
        var fixed=opponent(baseline).orElseThrow(()->new IllegalArgumentException("Unknown authored opponent"));
        if(previous==null||!Double.isFinite(health)||!Double.isFinite(maximum)||health<0||maximum<=0
                ||mana<0||mana>fixed.capacity())throw new IllegalArgumentException("Actual finite boss state required");
        Phase observed=mana<=fixed.capacity()*.22?Phase.EXHAUSTION:
                health/maximum>.8?Phase.JUDGMENT:health/maximum>.62?Phase.NO_MERCY:
                health/maximum>.45?Phase.BAD_TIME:health/maximum>.28?Phase.SOVEREIGN_JUDGMENT:Phase.FINAL_JUDGMENT;
        return observed.ordinal()>previous.ordinal()?observed:previous;
    }
    public static int interval(Phase phase){return switch(phase){
        case JUDGMENT,NO_MERCY->26;case BAD_TIME,SOVEREIGN_JUDGMENT->18;case FINAL_JUDGMENT->12;case EXHAUSTION->32;};}
    public static int quote(Action action,int weightedWork,double output){
        return quote(BASELINE,action,weightedWork,output);
    }
    public static int quote(int baseline,Action action,int weightedWork,double output){
        var fixed=opponent(baseline).orElse(null);
        if(fixed==null||action==null||weightedWork<1||weightedWork>384||!Double.isFinite(output)||output<0||output>fixed.output())return -1;
        if(action==Action.GATE){
            if(weightedWork!=1)return -1;
            // Four finite waves: two Standards, two Titans and twelve bones,
            // plus the gate entry itself. No later free or unbounded volley.
            return 9*quote(baseline,Action.GASTER,1,output)+12*quote(baseline,Action.BONES,1,output);
        }
        var band=switch(action){
            case BONES,UPKEEP->UncappedProgressionRules.Band.NOMINAL;
            case MANIFESTATION,DOMAIN->UncappedProgressionRules.Band.HIGH;
            default->UncappedProgressionRules.Band.LOW;
        };
        return UncappedProgressionRules.quote(band,fixed.output(),output,weightedWork).orElse(-1);
    }
    public static int cooldown(Action action){return switch(action){
        case GASTER->20;case BONES->24;case GRAVITY->60;case PERSISTENT->120;
        case MANIFESTATION,DOMAIN->80;case GATE->400;case EVASION->60;case UPKEEP->20;};}
}
