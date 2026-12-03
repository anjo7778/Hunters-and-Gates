package com.huntersandgates.society.raid;

/** Public state observed from an actual visible native boss; no inferred attack or invulnerability. */
public record ObservedBossActivity(int phase,boolean transitioning,boolean abilityBusy) {
    public static final ObservedBossActivity UNKNOWN=new ObservedBossActivity(-1,false,false);
    public ObservedBossActivity {
        if(phase< -1||phase== -1&&(transitioning||abilityBusy))throw new IllegalArgumentException("Invalid observed boss activity");
    }
    /** Only add a bounded defensive preference, never suppress native attacks or permit a cast. */
    public int protectionBonus(){return transitioning?20:abilityBusy?10:0;}
}
