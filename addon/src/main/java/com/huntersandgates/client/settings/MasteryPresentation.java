package com.huntersandgates.client.settings;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy.MasteryRule;

/** Policy ceilings, not actual NPC progress or hunter ranks. */
final class MasteryPresentation {
    private MasteryPresentation(){}
    static int itemHeight(boolean dense){return dense?66:84;}
    static int captionY(boolean dense){return dense?27:45;}
    static int stripY(boolean dense){return dense?40:58;}
    static String limit(MasteryRule rule){
        return switch(rule.mode()){
            case RESTRICTED -> "Cap: "+rule.cap().displayName();
            case BALANCED -> "Cap depends on aptitude";
            case UNRESTRICTED -> "All earned stages allowed";
        };
    }
    static int color(MasteryRule rule){
        return switch(rule.mode()){
            case RESTRICTED -> CivicStyle.WARNING;
            case BALANCED -> CivicStyle.ACCENT;
            case UNRESTRICTED -> CivicStyle.GOOD;
        };
    }
    /** 1: permitted by policy; 0: individually determined; -1: above explicit cap. */
    static int stageState(MasteryRule rule,PowerMastery stage){
        return switch(rule.mode()){
            case RESTRICTED -> stage.ordinal()<=rule.cap().ordinal()?1:-1;
            case BALANCED -> 0;
            case UNRESTRICTED -> 1;
        };
    }
    static String shortName(PowerMastery stage){
        return switch(stage){
            case BEGINNER -> "Bgn";
            case INTERMEDIATE -> "Int";
            case ADVANCED -> "Adv";
            case EXPERT -> "Exp";
            case MASTER -> "Mst";
            case TRANSCENDENT -> "Trn";
        };
    }
}
