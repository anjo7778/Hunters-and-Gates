package com.huntersandgates.appearance;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Independent, versioned cosmetic preference; never a skill, stat or resource. */
public record SansEyeSettings(Mode mode, Side side) {
    public static final SansEyeSettings DEFAULT = new SansEyeSettings(Mode.PROGRESSIVE, Side.LEFT);
    public enum Mode {
        PROGRESSIVE, CAST_ONLY, COMBAT_ONLY, ALWAYS_ON, OFF;
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static List<String> ids(){return Arrays.stream(values()).map(Mode::id).toList();}
        public static Mode byId(String id){
            return Arrays.stream(values()).filter(v->v.id().equals(id)).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("Unknown eye mode."));
        }
        public boolean allowsPulse(boolean combat){return this!=OFF&&(this!=COMBAT_ONLY||combat);}
        public boolean steady(boolean combat,boolean transcendent){
            return this==ALWAYS_ON||this==COMBAT_ONLY&&combat||this==PROGRESSIVE&&transcendent;
        }
    }
    public enum Side {
        LEFT, RIGHT;
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static List<String> ids(){return Arrays.stream(values()).map(Side::id).toList();}
        public static Side byId(String id){
            return Arrays.stream(values()).filter(v->v.id().equals(id)).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("Unknown eye side."));
        }
    }
    public SansEyeSettings {
        if(mode==null||side==null)throw new IllegalArgumentException("Missing eye preference.");
    }
    public SansEyeSettings withMode(Mode value){return new SansEyeSettings(value,side);}
    public SansEyeSettings withSide(Side value){return new SansEyeSettings(mode,value);}
    public String encode(){return "1:"+mode.id()+":"+side.id();}
    public static Optional<SansEyeSettings> decode(String value){
        if(value==null||value.length()>40)return Optional.empty();
        String[] parts=value.split(":",-1);
        if(parts.length!=3||!parts[0].equals("1"))return Optional.empty();
        try{return Optional.of(new SansEyeSettings(Mode.byId(parts[1]),Side.byId(parts[2])));}
        catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}
