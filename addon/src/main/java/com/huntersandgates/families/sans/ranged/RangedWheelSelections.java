package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.monarch.input.MonarchInputArbiter.Action;
import com.huntersandgates.monarch.input.MonarchWheelChoiceCommand;
import java.util.Optional;

/** Stable settings field numbers scoped to the Sans profile. Builds one
 * immutable edit; does not persist, unlock, cast, pay or change a live source.
 * The native handler must check the current session and unlock state, then use
 * RangedPreferencesStore's compare-and-set and return the authoritative result. */
public final class RangedWheelSelections {
    public enum Field {
        FORMATION(0,Action.FORMATION),BLASTER_TYPE(1,Action.FORMATION),BLASTER_QUANTITY(2,Action.FORMATION),
        BLASTER_TARGETING(3,Action.FORMATION),PERSISTENCE(4,Action.FORMATION),BLASTER_OUTPUT(5,Action.FORMATION),
        FIRING(6,Action.FIRING),BONE_PATTERN(7,Action.SECONDARY_CAST),BONE_RANDOM(8,Action.SECONDARY_CAST),
        BONE_SIZE(9,Action.SECONDARY_CAST),BONE_COLOR(10,Action.SECONDARY_CAST),BONE_QUANTITY(11,Action.SECONDARY_CAST),
        BONE_OUTPUT(12,Action.SECONDARY_CAST),GRAVITY_ACTION(13,Action.CONTROL),GRAVITY_TARGETS(14,Action.CONTROL),
        GRAVITY_INTENSITY(15,Action.CONTROL),GRAVITY_DURATION(16,Action.CONTROL),UTILITY(17,Action.UTILITY),
        SPENDING(18,Action.UTILITY),RESERVE(19,Action.UTILITY),AUTOMATIC_DODGE(20,Action.UTILITY),AUTHORITY(21,Action.AUTHORITY);
        public final int wireId;
        public final Action wheel;
        Field(int wireId,Action wheel){this.wireId=wireId;this.wheel=wheel;}
        public static Optional<Field> decode(int id){
            for(var field:values())if(field.wireId==id)return Optional.of(field);
            return Optional.empty();
        }
    }
    private RangedWheelSelections(){}
    private static <E> E enumeration(E[] choices,long value){
        if(value<0||value>=choices.length)throw new IllegalArgumentException("Unknown wheel option");
        return choices[(int)value];
    }
    private static int integer(long value,int maximum){
        if(value<0||value>maximum)throw new IllegalArgumentException("Invalid manual wheel value");
        return (int)value;
    }
    private static double fraction(long value){return integer(value,1000)/1000.0;}
    /** Enum values use their current bounded menu index; quantities and durations
     * are exact native integers, output is per-mille, reserve is exact MP.
     * Zero retains the corresponding Automatic setting. Unknown values and
     * fields on the wrong wheel are denied, never silently coerced to Auto. */
    public static Optional<RangedPreferences> prepare(RangedPreferences current,MonarchWheelChoiceCommand command){
        if(current==null||command==null||current.revision()!=command.expectedRevision())return Optional.empty();
        var decoded=Field.decode(command.field());
        if(decoded.isEmpty()||decoded.orElseThrow().wheel!=command.action())return Optional.empty();
        var field=decoded.orElseThrow();long value=command.value();
        var g=current.gaster();var b=current.bones();var gr=current.gravity();
        var formation=g.formation();var firing=g.firing();var type=g.type();int quantity=g.quantity();
        double output=g.outputFraction();var targeting=g.targeting();var persistence=g.persistence();
        var pattern=b.pattern();var random=b.random();var size=b.size();var color=b.color();
        int boneQuantity=b.quantity();double boneOutput=b.outputFraction();
        var gravityAction=gr.action();int targets=gr.targets(),duration=gr.durationTicks();double intensity=gr.intensity();
        var utility=current.utility();var authority=current.authority();var spending=current.spending();
        double reserve=current.reserveMana();boolean automaticDodge=current.automaticDodge();
        try{
            switch(field){
                case FORMATION -> formation=enumeration(RangedPreferences.Formation.values(),value);
                case BLASTER_TYPE -> type=enumeration(RangedPreferences.BlasterType.values(),value);
                case BLASTER_QUANTITY -> quantity=integer(value,72);
                case BLASTER_TARGETING -> targeting=enumeration(RangedPreferences.Targeting.values(),value);
                case PERSISTENCE -> persistence=enumeration(RangedPreferences.Persistence.values(),value);
                case BLASTER_OUTPUT -> output=fraction(value);
                case FIRING -> firing=enumeration(RangedPreferences.Firing.values(),value);
                case BONE_PATTERN -> pattern=enumeration(RangedPreferences.BonePattern.values(),value);
                case BONE_RANDOM -> random=enumeration(RangedPreferences.RandomStyle.values(),value);
                case BONE_SIZE -> size=enumeration(RangedPreferences.BoneSize.values(),value);
                case BONE_COLOR -> color=enumeration(RangedPreferences.BoneColor.values(),value);
                case BONE_QUANTITY -> boneQuantity=integer(value,384);
                case BONE_OUTPUT -> boneOutput=fraction(value);
                case GRAVITY_ACTION -> gravityAction=enumeration(RangedPreferences.GravityAction.values(),value);
                case GRAVITY_TARGETS -> targets=integer(value,16);
                case GRAVITY_INTENSITY -> intensity=fraction(value);
                case GRAVITY_DURATION -> duration=integer(value,200);
                case UTILITY -> utility=enumeration(RangedPreferences.Utility.values(),value);
                case SPENDING -> spending=enumeration(RangedPreferences.Spending.values(),value);
                case RESERVE -> reserve=value;
                case AUTOMATIC_DODGE -> automaticDodge=integer(value,1)==1;
                case AUTHORITY -> authority=enumeration(RangedPreferences.Authority.values(),value);
            }
            return Optional.of(new RangedPreferences(current.revision(),
                    new RangedPreferences.Gaster(formation,firing,type,quantity,output,targeting,persistence),
                    new RangedPreferences.Bones(pattern,random,size,color,boneQuantity,boneOutput),
                    new RangedPreferences.Gravity(gravityAction,targets,intensity,duration),
                    utility,authority,spending,reserve,automaticDodge));
        }catch(IllegalArgumentException failure){return Optional.empty();}
    }
}
