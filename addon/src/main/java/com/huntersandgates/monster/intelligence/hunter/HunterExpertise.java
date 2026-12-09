package com.huntersandgates.monster.intelligence.hunter;

import java.util.*;

/** Read-only behavioral interpretation of native personality, strategy and actual service. */
public record HunterExpertise(String personality,String strategy,int discipline,int reliability,
        int bravery,int aggression,long raids,long training,String specialty) {
    public HunterExpertise {
        personality=normalized(personality);strategy=normalized(strategy);specialty=normalized(specialty);
        for(int value:new int[]{discipline,reliability,bravery,aggression})if(value<0||value>100)throw new IllegalArgumentException("Invalid native disposition");
        if(raids<0||training<0)throw new IllegalArgumentException("Invalid native experience");
    }
    public enum Focus { DUELIST,TACTICIAN,COMMANDER,MONSTER_SPECIALIST,VETERAN,SURVIVALIST }
    public Set<Focus> focuses(long directObservations){
        var result=EnumSet.noneOf(Focus.class);
        if(strategy.equals("DUELIST")||strategy.equals("COUNTER_ATTACK"))result.add(Focus.DUELIST);
        if(personality.equals("TACTICAL"))result.add(Focus.TACTICIAN);
        if(reliability>=70&&discipline>=65&&Set.of("FOCUS_FIRE","PROTECTOR","SUPPORT_FIRE","AGGRO_CONTROL").contains(strategy))result.add(Focus.COMMANDER);
        if(directObservations>=24&&raids>=5)result.add(Focus.MONSTER_SPECIALIST);
        if(raids>=20)result.add(Focus.VETERAN);
        if(personality.equals("CAUTIOUS")||Set.of("HIT_AND_RUN","KITE","CONSERVE").contains(strategy))result.add(Focus.SURVIVALIST);
        return Collections.unmodifiableSet(result);
    }
    /** Modest additive utility inside the existing paid, compatible native skill selection. */
    public double preference(HunterKnowledge.Risk risk,String nativeSkillKind,double healthFraction){
        if(risk==null||risk.harmful()<1||risk.confidence()<.5||!Double.isFinite(healthFraction))return 0;
        double evidence=Math.min(1,risk.harmful()/2.0)*(risk.reportedOnly()?.65:1);
        double prepared=4+discipline/20.0+Math.min(4,raids/10.0);
        return switch(normalized(nativeSkillKind)){
            case "DEFENSE" -> Math.min(16,evidence*(prepared+(100-bravery)/20.0));
            case "CONTROL" -> evidence*(3+(personality.equals("TACTICAL")?5:discipline/25.0));
            case "ESCAPE" -> healthFraction<.4?evidence*(8+(100-bravery)/15.0):0;
            case "BUFF","TAUNT" -> reliability>=65&&healthFraction>.4?evidence*3:0;
            default -> 0;
        };
    }
    /** A private caution threshold for the existing movement owner, never an escape or combat result. */
    public boolean shouldWithdraw(HunterKnowledge.Risk risk,double healthFraction){
        if(risk==null||risk.harmful()<2||risk.confidence()<.5||!Double.isFinite(healthFraction)
                ||healthFraction<=0||healthFraction>1)return false;
        double caution=.20+(100-bravery)/500.0+discipline/2000.0-aggression/2000.0;
        if(personality.equals("CAUTIOUS"))caution+=.05;
        else if(personality.equals("TACTICAL"))caution+=.025;
        double threshold=Math.min(.46,Math.max(.18,caution))*Math.min(1,risk.confidence())*(risk.reportedOnly()?.7:1);
        return healthFraction<threshold;
    }
    private static String normalized(String value){return value==null?"":value.trim().toUpperCase(Locale.ROOT);}
}
