package com.huntersandgates.appearance;

/** Pure, deterministic cosmetic envelopes sampled with authoritative normalized progress. */
public final class EffectMotion {
    private EffectMotion() {}

    public record Frame(double scale,double opacity) {
        public static final Frame HIDDEN=new Frame(0,0);
    }

    /** Returns zero for invalid inputs. Progress is cosmetic, not a timer or combat state. */
    public static Frame charge(PowerEffectStyle style,double progress) {
        if(style==null||!valid(progress))return Frame.HIDDEN;
        double ramp=Math.pow(progress,style.chargeExponent());
        // A bounded pulse that settles at the ends; no dependency on local wall clock.
        double pulse=1-style.pulseStrength()*Math.sin(Math.PI*progress)
                *(.5+.5*Math.sin(2*Math.PI*style.pulseCycles()*progress));
        return new Frame((.18+.82*ramp)*pulse,(.12+.88*ramp)*pulse);
    }

    /** Expanding shockwave that disappears at the end, with no lingering world state. */
    public static Frame impact(double progress) {
        if(!valid(progress)||progress==1)return Frame.HIDDEN;
        double eased=1-Math.pow(1-progress,3);
        return new Frame(.16+.84*eased,Math.pow(1-progress,1.4));
    }

    /** Short, smooth cosmetic soul echo. Both ends are hidden; no looping state. */
    public static Frame soulEcho(double progress) {
        if(!valid(progress)||progress==0||progress==1)return Frame.HIDDEN;
        double envelope=Math.sin(Math.PI*progress);
        // Quick emergence, gentle expansion and collapse into transparency.
        double scale=.35+.45*(1-Math.pow(1-progress,2))+.12*envelope;
        return new Frame(scale,envelope*envelope);
    }

    public static double trailFade(double age,double lifetime) {
        if(!Double.isFinite(age)||!Double.isFinite(lifetime)||age<0
                ||lifetime<=0||lifetime>100||age>=lifetime)return 0;
        double remaining=1-age/lifetime;
        return remaining*remaining;
    }

    public static int opacity(int argb,double opacity) {
        double bounded=Double.isFinite(opacity)?Math.max(0,Math.min(1,opacity)):0;
        return (int)Math.round((argb>>>24)*bounded)<<24 | (argb&0xFFFFFF);
    }

    private static boolean valid(double progress) {
        return Double.isFinite(progress)&&progress>=0&&progress<=1;
    }
}
