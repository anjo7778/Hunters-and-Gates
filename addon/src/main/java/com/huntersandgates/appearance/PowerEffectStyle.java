package com.huntersandgates.appearance;

/** Material and animation defaults, not ability durations, damage, ranks or skill definitions. */
public record PowerEffectStyle(int coreRgb,int glowRgb,int trailRgb,int impactRgb,int auraRgb,
                               double pulseCycles,double pulseStrength,double chargeExponent) {
    public PowerEffectStyle {
        for(int color:new int[]{coreRgb,glowRgb,trailRgb,impactRgb,auraRgb})
            if(color<0||color>0xFFFFFF)throw new IllegalArgumentException("Expected opaque RGB");
        if(!Double.isFinite(pulseCycles)||pulseCycles<0||pulseCycles>12
                ||!Double.isFinite(pulseStrength)||pulseStrength<0||pulseStrength>.35
                ||!Double.isFinite(chargeExponent)||chargeExponent<.5||chargeExponent>4)
            throw new IllegalArgumentException("Invalid cosmetic motion parameters");
    }
    public static final PowerEffectStyle LIGHTNING=new PowerEffectStyle(
            0xE8F8FF,0x50BAFF,0x77D9FF,0xD7F5FF,0x15294D,8,.32,.8);
    public static final PowerEffectStyle SPIRIT_ARSENAL=new PowerEffectStyle(
            0xFFF6DA,0xDFB869,0xF6DEA5,0xE9D3AA,0x352D26,1,.08,1.2);
    public static final PowerEffectStyle KINETIC=new PowerEffectStyle(
            0xFFECCB,0xFFAD55,0xF6AA57,0xFFD29A,0x503321,2,.14,2);
    // Future power catalog entry only; there is no Fire ability added here.
    public static final PowerEffectStyle FIRE=new PowerEffectStyle(
            0xFFF3B8,0xFF6320,0xFF9A37,0xFFBD55,0x442017,4,.20,1.5);

    public static PowerEffectStyle sans(SansAppearance palette) {
        return new PowerEffectStyle(palette.readableBeamCoreArgb()&0xFFFFFF,
                palette.rgb(SansAppearance.Channel.CHARGE),palette.rgb(SansAppearance.Channel.SHORTCUT),
                palette.rgb(SansAppearance.Channel.BEAM_GLOW),palette.rgb(SansAppearance.Channel.AURA),
                3,.12,1.6);
    }

    public int coreArgb(){return 0xFF000000|coreRgb;}
    public int glowArgb(){return 0xFF000000|glowRgb;}
    public int trailArgb(){return 0xFF000000|trailRgb;}
    public int impactArgb(){return 0xFF000000|impactRgb;}
}
