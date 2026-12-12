package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.monarch.input.MonarchInputArbiter.Action;
import java.math.BigDecimal;
import java.util.Locale;

/** Settings-only wire fields beyond the six quick wheels. Each edit still
 * needs its original wheel lease, current native actor and exact revision.
 * No active target, source, entitlement, resource or music is serialized. */
public enum RangedManualFields {
    BLASTER_TYPE(Action.FORMATION,"gaster","type",RangedPreferences.BlasterType.values()),
    BLASTER_QUANTITY(Action.FORMATION,"gaster","quantity",72,1),
    BLASTER_OUTPUT(Action.FORMATION,"gaster","output",1000,1000),
    TARGETING(Action.FORMATION,"gaster","targeting",RangedPreferences.Targeting.values()),
    PERSISTENCE(Action.FORMATION,"gaster","persistence",RangedPreferences.Persistence.values()),
    BONE_VARIETY(Action.SECONDARY_CAST,"bones","random",RangedPreferences.RandomStyle.values()),
    BONE_SIZE(Action.SECONDARY_CAST,"bones","size",RangedPreferences.BoneSize.values()),
    BONE_COLOR(Action.SECONDARY_CAST,"bones","color",RangedPreferences.BoneColor.values()),
    BONE_QUANTITY(Action.SECONDARY_CAST,"bones","quantity",384,1),
    BONE_OUTPUT(Action.SECONDARY_CAST,"bones","output",1000,1000),
    GRAVITY_TARGETS(Action.CONTROL,"gravity","targets",16,1),
    GRAVITY_INTENSITY(Action.CONTROL,"gravity","intensity",1000,1000),
    GRAVITY_DURATION(Action.CONTROL,"gravity","duration",200,1),
    SPENDING(Action.CONTROL,"","spending",RangedPreferences.Spending.values()),
    RESERVE(Action.CONTROL,"","reserve",9_007_199_254_740_991L,1),
    AUTOMATIC_DODGE(Action.CONTROL,"","automatic_dodge",1,1);

    public final Action action;
    private final String section,key;
    private final Enum<?>[] choices;
    private final long maximum;
    private final int scale;
    RangedManualFields(Action action,String section,String key,Enum<?>[] choices){
        this.action=action;this.section=section;this.key=key;this.choices=choices.clone();maximum=choices.length-1;scale=1;
    }
    RangedManualFields(Action action,String section,String key,long maximum,int scale){
        this.action=action;this.section=section;this.key=key;this.maximum=maximum;this.scale=scale;choices=null;
    }
    public int wireId(){return 6+ordinal();}
    public static RangedManualFields fromWire(int id){
        int index=id-6;if(index<0||index>=values().length)throw new IllegalArgumentException("Unknown settings field");return values()[index];
    }
    public boolean selection(){return choices!=null||this==AUTOMATIC_DODGE;}
    public int choiceCount(){return choices!=null?choices.length:this==AUTOMATIC_DODGE?2:0;}
    public long parse(String text){
        if(selection()||text==null||text.length()>32)throw new IllegalArgumentException("A bounded numeric setting is required");
        try{long value=new BigDecimal(text).multiply(BigDecimal.valueOf(scale)).longValueExact();validate(value);return value;}
        catch(ArithmeticException|NumberFormatException invalid){throw new IllegalArgumentException("Invalid exact numeric setting",invalid);}
    }
    private void validate(long value){if(value<0||value>maximum)throw new IllegalArgumentException("Settings value out of range");}
    public String text(RangedPreferences preferences){
        var root=preferences.encode();var tag=section.isEmpty()?root:root.getCompound(section);
        if(choices!=null)return tag.getString(key);
        if(this==AUTOMATIC_DODGE)return tag.getBoolean(key)?"on":"off";
        if(scale!=1||this==RESERVE)return BigDecimal.valueOf(tag.getDouble(key)).stripTrailingZeros().toPlainString();
        return Integer.toString(tag.getInt(key));
    }
    public long selected(RangedPreferences preferences){
        if(this==AUTOMATIC_DODGE)return preferences.automaticDodge()?1:0;
        if(choices==null)throw new IllegalArgumentException("Not a selection");
        String current=text(preferences);for(int i=0;i<choices.length;i++)if(choices[i].name().toLowerCase(Locale.ROOT).equals(current))return i;
        throw new IllegalArgumentException("Unknown saved selection");
    }
    public RangedPreferences apply(RangedPreferences preferences,long value){
        if(preferences==null)throw new IllegalArgumentException("Original saved settings required");validate(value);
        var root=preferences.encode();var tag=section.isEmpty()?root:root.getCompound(section);
        if(choices!=null)tag.putString(key,choices[(int)value].name().toLowerCase(Locale.ROOT));
        else if(this==AUTOMATIC_DODGE)tag.putBoolean(key,value==1);
        else if(scale!=1||this==RESERVE)tag.putDouble(key,value/(double)scale);
        else tag.putInt(key,(int)value);
        // Reuse the strict complete native schema. The store alone may
        // advance revision after its original compare-and-set admission.
        return RangedPreferences.decode(root).orElseThrow(()->new IllegalArgumentException("Invalid complete settings edit"));
    }
}
