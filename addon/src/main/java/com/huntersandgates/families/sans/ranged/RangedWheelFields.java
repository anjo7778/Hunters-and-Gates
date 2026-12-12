package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.monarch.input.MonarchInputArbiter.Action;

/** Settings-only edits. A selected value never supplies an effect, unlock,
 * stage or cast. The native host separately checks the live wheel/session. */
public enum RangedWheelFields {
    FORMATION(Action.FORMATION,RangedPreferences.Formation.values()),
    FIRING(Action.FIRING,RangedPreferences.Firing.values()),
    BONES(Action.SECONDARY_CAST,RangedPreferences.BonePattern.values()),
    GRAVITY(Action.CONTROL,RangedPreferences.GravityAction.values()),
    UTILITY(Action.UTILITY,RangedPreferences.Utility.values()),
    AUTHORITY(Action.AUTHORITY,RangedPreferences.Authority.values());
    public final Action action;
    private final Enum<?>[] choices;
    RangedWheelFields(Action action,Enum<?>[] choices){this.action=action;this.choices=choices.clone();}
    public int size(){return choices.length;}
    public String label(int value){if(value<0||value>=size())throw new IllegalArgumentException("Invalid wheel choice");return choices[value].name();}
    public static RangedWheelFields forAction(Action action){for(var field:values())if(field.action==action)return field;throw new IllegalArgumentException("Not a settings wheel");}
    public int selected(RangedPreferences p){return switch(this){
        case FORMATION->p.gaster().formation().ordinal();case FIRING->p.gaster().firing().ordinal();
        case BONES->p.bones().pattern().ordinal();case GRAVITY->p.gravity().action().ordinal();
        case UTILITY->p.utility().ordinal();case AUTHORITY->p.authority().ordinal();
    };}
    public RangedPreferences apply(RangedPreferences p,long value){
        if(p==null||value<0||value>=size())throw new IllegalArgumentException("Invalid exact settings edit");
        int v=(int)value;var g=p.gaster();var b=p.bones();var gravity=p.gravity();var utility=p.utility();var authority=p.authority();
        switch(this){
            case FORMATION->g=new RangedPreferences.Gaster(RangedPreferences.Formation.values()[v],g.firing(),g.type(),g.quantity(),g.outputFraction(),g.targeting(),g.persistence());
            case FIRING->g=new RangedPreferences.Gaster(g.formation(),RangedPreferences.Firing.values()[v],g.type(),g.quantity(),g.outputFraction(),g.targeting(),g.persistence());
            case BONES->b=new RangedPreferences.Bones(RangedPreferences.BonePattern.values()[v],b.random(),b.size(),b.color(),b.quantity(),b.outputFraction());
            case GRAVITY->gravity=new RangedPreferences.Gravity(RangedPreferences.GravityAction.values()[v],gravity.targets(),gravity.intensity(),gravity.durationTicks());
            case UTILITY->utility=RangedPreferences.Utility.values()[v];case AUTHORITY->authority=RangedPreferences.Authority.values()[v];
        }
        return new RangedPreferences(p.revision(),g,b,gravity,utility,authority,p.spending(),p.reserveMana(),p.automaticDodge());
    }
}
