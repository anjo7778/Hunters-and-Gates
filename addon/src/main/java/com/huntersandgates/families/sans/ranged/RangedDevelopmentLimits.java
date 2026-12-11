package com.huntersandgates.families.sans.ranged;

import java.util.Arrays;
import java.util.Optional;

/** Approved provisional mechanical targets. These grant no stage, skill,
 * resource or controller. Native earned qualification supplies the stage.
 * Numerical stress levels are never translated into these Authority stages. */
public enum RangedDevelopmentLimits {
    BEGINNER("beginner",1,4,20,3,8),
    INTERMEDIATE("intermediate",2,8,15,5,12),
    ADVANCED("advanced",3,16,10,8,20),
    MASTER("master",4,32,6,12,32),
    MONARCH("monarch",8,64,4,16,48),
    PARTIAL_AUTHORITY("partial_authority",12,96,2,20,64),
    COMPLETE_AUTHORITY("complete_authority",16,128,1,24,96),
    TRANSCENDENT("transcendent",32,256,1,32,128),
    // The contract stops the bone and travel target tables at Transcendence.
    // Retain those values at Divine until actual runtime tuning approves more.
    DIVINE("divine",48,256,1,32,128);

    public static final int STANDARD_BLASTER_WEIGHT=1,TITAN_BLASTER_WEIGHT=3;
    public static final int STANDARD_BONE_WEIGHT=1,HEAVY_BONE_WEIGHT=3,COLOSSAL_BONE_WEIGHT=8;
    public static final int STANDARD_CHARGE_TICKS=8,TITAN_CHARGE_TICKS=24;
    public static final double TITAN_VISUAL_SCALE=2.5,TITAN_DAMAGE_MULTIPLIER=2.5;
    public static final double STANDARD_BEAM_WIDTH=1,TITAN_BEAM_WIDTH=4;
    public final String id;
    public final int blasterPoints,bonePoints,dodgeRecoveryTicks,quickShortcutRange,precisionShortcutRange;
    RangedDevelopmentLimits(String id,int blasterPoints,int bonePoints,int recovery,int quick,int precision){
        this.id=id;this.blasterPoints=blasterPoints;this.bonePoints=bonePoints;
        dodgeRecoveryTicks=recovery;quickShortcutRange=quick;precisionShortcutRange=precision;
    }
    public static Optional<RangedDevelopmentLimits> byId(String id){
        return Arrays.stream(values()).filter(value->value.id.equals(id)).findFirst();
    }
    /** Ordinary mastery alone cannot display an inherited Monarch title. */
    public String title(){
        return switch(this){
            case PARTIAL_AUTHORITY,COMPLETE_AUTHORITY -> "Monarch of Judgment";
            case TRANSCENDENT -> "Transcendent Monarch of Judgment";
            case DIVINE -> "God of Judgment";
            default -> "Soul Mage";
        };
    }
    public boolean fitsBlasters(int occupied,int standard,int titan){
        if(occupied<0||standard<0||titan<0)return false;
        long requested=(long)standard+3L*titan;
        return requested>0&&occupied+requested<=blasterPoints;
    }
    public boolean fitsBones(int occupied,int standard,int heavy,int colossal){
        if(occupied<0||standard<0||heavy<0||colossal<0)return false;
        long requested=(long)standard+3L*heavy+8L*colossal;
        return requested>0&&occupied+requested<=bonePoints;
    }
}
