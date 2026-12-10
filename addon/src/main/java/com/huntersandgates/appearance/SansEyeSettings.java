package com.huntersandgates.appearance;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Original cosmetic preference owner, extended with a strict version2 codec.
 * Primary RGB remains in the original SansAppearance EYE palette channel.
 * Never a skill, stat, paid awakened-eye state or Authority certificate.
 * Staged only: BOTH requires the accompanying optional v2 state/render path;
 * it must never be sent as ordinal2 through the original v1 eye packet. */
public record SansEyeSettings(Mode mode,Side side,Pattern pattern,int secondaryRgb,int glowPermille,boolean effects) {
    public static final int DEFAULT_SECONDARY=0xffd45a;
    public static final SansEyeSettings DEFAULT=new SansEyeSettings(Mode.PROGRESSIVE,Side.LEFT);
    public SansEyeSettings(Mode mode,Side side){this(mode,side,Pattern.SOLID,DEFAULT_SECONDARY,1000,true);}
    public enum Mode {
        PROGRESSIVE,CAST_ONLY,COMBAT_ONLY,ALWAYS_ON,OFF;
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
        LEFT,RIGHT,BOTH;
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static List<String> ids(){return Arrays.stream(values()).map(Side::id).toList();}
        public static Side byId(String id){
            return Arrays.stream(values()).filter(v->v.id().equals(id)).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("Unknown eye side."));
        }
    }
    public enum Pattern {
        SOLID,ALTERNATING,DUAL,PULSE;
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static List<String> ids(){return Arrays.stream(values()).map(Pattern::id).toList();}
        public static Pattern byId(String id){
            return Arrays.stream(values()).filter(v->v.id().equals(id)).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("Unknown eye pattern."));
        }
    }
    public SansEyeSettings {
        if(mode==null||side==null||pattern==null||secondaryRgb<0||secondaryRgb>0xffffff||glowPermille<0||glowPermille>1000)
            throw new IllegalArgumentException("Invalid eye preference.");
    }
    public SansEyeSettings withMode(Mode value){return new SansEyeSettings(value,side,pattern,secondaryRgb,glowPermille,effects);}
    public SansEyeSettings withSide(Side value){return new SansEyeSettings(mode,value,pattern,secondaryRgb,glowPermille,effects);}
    public SansEyeSettings withPattern(Pattern value){return new SansEyeSettings(mode,side,value,secondaryRgb,glowPermille,effects);}
    public SansEyeSettings withSecondaryRgb(int value){return new SansEyeSettings(mode,side,pattern,value,glowPermille,effects);}
    public SansEyeSettings withGlowPermille(int value){return new SansEyeSettings(mode,side,pattern,secondaryRgb,value,effects);}
    public SansEyeSettings withEffects(boolean value){return new SansEyeSettings(mode,side,pattern,secondaryRgb,glowPermille,value);}
    public String encode(){
        if(side!=Side.BOTH&&pattern==Pattern.SOLID&&secondaryRgb==DEFAULT_SECONDARY&&glowPermille==1000&&effects)
            return "1:"+mode.id()+":"+side.id();
        return "2:"+mode.id()+":"+side.id()+":"+pattern.id()+":"
                +String.format(Locale.ROOT,"%06x",secondaryRgb)+":"+glowPermille+":"+(effects?1:0);
    }
    /** Empty means preserve/quarantine the original attachment, not overwrite
     * future or malformed settings with this build's cosmetic defaults. */
    public static Optional<SansEyeSettings> decode(String value){
        if(value==null||value.length()>96)return Optional.empty();
        String[] parts=value.split(":",-1);
        try{
            if(parts.length==3&&parts[0].equals("1")){
                var side=Side.byId(parts[2]);if(side==Side.BOTH)return Optional.empty();
                return Optional.of(new SansEyeSettings(Mode.byId(parts[1]),side));
            }
            if(parts.length!=7||!parts[0].equals("2")||!parts[4].matches("[0-9a-f]{6}")
                    ||!parts[5].matches("0|[1-9][0-9]{0,3}")||!parts[6].matches("[01]"))return Optional.empty();
            return Optional.of(new SansEyeSettings(Mode.byId(parts[1]),Side.byId(parts[2]),Pattern.byId(parts[3]),
                    Integer.parseInt(parts[4],16),Integer.parseInt(parts[5]),parts[6].equals("1")));
        }catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}
