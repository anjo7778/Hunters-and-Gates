package com.huntersandgates.families.sans.ranged;

import java.util.Optional;
import java.util.Set;

/** Explicit new ranged roots. No historical skill identity or payment is
 * reused for these optional utilities. Constants are bounded initial tuning. */
public final class RangedUtilityRules {
    public static final String EYE="sans_awakened_eye",BREAK_FREE="sans_sovereign_break_free";
    public static final int EYE_TICKS=100,SAMPLE_INTERVAL=20,SAMPLES=5,QUERY_LIMIT=32,VISIBLE_LIMIT=8;
    public static final double EYE_RANGE=16;
    public enum Mode {
        EYE(RangedUtilityRules.EYE,"Awakened Eye of Judgment",120),
        BREAK_FREE(RangedUtilityRules.BREAK_FREE,"Sovereign Break-Free",100);
        public final String root,name;public final int cooldown;
        Mode(String root,String name,int cooldown){this.root=root;this.name=name;this.cooldown=cooldown;}
    }
    private static final Set<String> RELEASE=Set.of("root","stasis","tether","soul_lock","pull","metal_pull","lift",
            "blue_soul","soul_slam","gravity_reverse","confuse","interrupt");
    private RangedUtilityRules(){}

    record Impact(int tick,long order,double actual,double submitted){}
    // Input order reflects distance. Use the original paid callback order
    // within this Eye, and never read a body outside the current visible set.
    static <T> Impact lastVisible(java.util.IdentityHashMap<T,Impact> hits,java.util.List<T> visible,int now){
        Impact latest=null;
        for(T body:visible){
            var hit=hits.get(body);
            if(hit==null)continue;
            int age=now-hit.tick();
            if(age>=0&&age<=EYE_TICKS&&(latest==null||hit.order()>latest.order()))latest=hit;
        }
        return latest;
    }
    public static Optional<Mode> mode(String root){return EYE.equals(root)?Optional.of(Mode.EYE):BREAK_FREE.equals(root)?Optional.of(Mode.BREAK_FREE):Optional.empty();}
    public static boolean supportedControl(String mode){return mode!=null&&RELEASE.contains(mode);}
    /** Conservative full native source pressure, not an invented hidden stat.
     * Even maximal native resistance leaves a paid contest; no immunity flag. */
    public static boolean overcomes(double selectedSoul,double opposingSoul,double nativeResistance){
        return Double.isFinite(selectedSoul)&&selectedSoul>0&&Double.isFinite(opposingSoul)&&opposingSoul>=0
                &&Double.isFinite(nativeResistance)&&nativeResistance>=0&&nativeResistance<=1
                &&selectedSoul>=Math.max(1,opposingSoul)*Math.max(.1,1-nativeResistance);
    }
    public static int releaseWork(long remainingTicks){return remainingTicks<1||remainingTicks>200?-1:1+(int)((remainingTicks+39)/40);}
    public static boolean sampleDue(int elapsed,int samples){return elapsed>=0&&elapsed<EYE_TICKS&&samples>=0&&samples<SAMPLES&&elapsed>=samples*SAMPLE_INTERVAL;}
}
