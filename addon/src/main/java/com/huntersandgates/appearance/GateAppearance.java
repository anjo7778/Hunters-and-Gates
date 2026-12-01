package com.huntersandgates.appearance;

import java.util.Locale;
import java.util.Objects;

/**
 * Cosmetic adapter for a known gate snapshot. No rank assignment, spawning,
 * timer, teleport, permissions or difficulty decisions are made here.
 */
public record GateAppearance(Rank rank, Kind kind, State state) {
    public GateAppearance {
        Objects.requireNonNull(rank);
        Objects.requireNonNull(kind);
        Objects.requireNonNull(state);
    }

    // Proposed rank accents, separate from the actual gate's core/type.
    public enum Rank {
        E(0xA9BBCD,1), D(0x7AD9C9,2), C(0x72DD8D,3),
        B(0x51B9FF,4), A(0xA68DFF,5), S(0xFFDA78,6),
        SS(0xFFB45E,7), SSS(0xFF8EE0,8), EX(0xD7BDFF,9),
        X(0xF7F5FF,10), OMEGA(0xE4AEFF,0), UNKNOWN(0x9BA5B4,0);
        private final int rgb, pips;
        Rank(int rgb,int pips){this.rgb=rgb;this.pips=pips;}
        public int argb(){return 0xFF000000|rgb;}
        public int pips(){return pips;}
        public boolean omega(){return this==OMEGA;}
        public String label(){return this==UNKNOWN?"?":this==OMEGA?"\u03A9":name();}
    }

    public enum Kind {
        STANDARD(0x2767CE,0x73DAFF,"Standard gate"),
        RED(0xB91E3D,0xFF5269,"Red Gate"),
        WORLD(0x346A79,0x7BF0DE,"World gate"),
        UNKNOWN(0x414C62,0xB8C4D6,"Unknown gate type");
        private final int core, energy;
        private final String label;
        Kind(int core,int energy,String label){this.core=core;this.energy=energy;this.label=label;}
        public int coreArgb(){return 0xFF000000|core;}
        public int energyArgb(){return 0xFF000000|energy;}
        public String label(){return label;}
    }

    // Red Gate is a type, not an emergency state. Shapes are independent of hue.
    public enum State {
        STABLE("STABLE",0,0xB9E4FF,true),
        UNSTABLE("UNSTABLE",1,0xFFD06A,true),
        BREAK("DUNGEON BREAK",2,0xFF6A68,true),
        CLOSED("CLOSED",0,0xB6BECA,false),
        UNKNOWN("STATE UNKNOWN",1,0xD1D5DF,true);
        private final String label;
        private final int warnings,rgb;
        private final boolean surface;
        State(String label,int warnings,int rgb,boolean surface){
            this.label=label;this.warnings=warnings;this.rgb=rgb;this.surface=surface;
        }
        public String label(){return label;}
        public int warningMarkers(){return warnings;}
        public int markerArgb(){return 0xFF000000|rgb;}
        public boolean surfaceVisible(){return surface;}
    }

    public static GateAppearance of(String rank,String kind,String state){
        Rank parsed=rank!=null&&rank.trim().equalsIgnoreCase("\u03A9")?Rank.OMEGA:parse(Rank.class,rank,Rank.UNKNOWN);
        return new GateAppearance(parsed,
                parse(Kind.class,kind,Kind.UNKNOWN),parse(State.class,state,State.UNKNOWN));
    }
    private static <T extends Enum<T>> T parse(Class<T> type,String text,T fallback){
        if(text==null||text.length()>40)return fallback;
        try{return Enum.valueOf(type,text.trim().toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException unknown){return fallback;}
    }
    public String caption(){return rank.label()+" | "+kind.label()+" | "+state.label();}

    /** Slow deterministic motion, driven by caller-provided render ticks. */
    public Motion motion(double ticks){
        if(!Double.isFinite(ticks))return new Motion(0,.8);
        double phase=((ticks%160)+160)%160/160.0;
        double strength=switch(state){case UNSTABLE -> .10;case BREAK -> .14;default -> .06;};
        double pulse=.86+strength*Math.sin(phase*Math.PI*2);
        return new Motion(phase*Math.PI*2,pulse);
    }
    public record Motion(double angle,double pulse){}

    /** Caller-driven decorative transition; never changes authoritative state. */
    public static Stabilization stabilization(double progress){
        if(!Double.isFinite(progress)||progress<=0||progress>=1)return new Stabilization(1,0);
        double remaining=1-progress;
        // Stabilization is a decorative outer pulse, not a replacement for
        // the rank rim. Keep its luminous cyan band away from the independent
        // violet Omega rim so bloom/tonemapping cannot blend the two directly.
        return new Stabilization(1.32+.24*remaining*remaining,.64*Math.sin(Math.PI*progress));
    }
    public record Stabilization(double radiusMultiplier,double opacity){}
}
