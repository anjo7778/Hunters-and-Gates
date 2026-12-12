package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.AuthorityLedger;
import java.util.Optional;

/** Bounded initial Authority workloads, not entitlement or payment. Larger
 * design radii remain unavailable until their real regional work is qualified. */
public final class RangedAuthorityRules {
    public enum Mode {
        DOMAIN(RangedLegacyRoutes.Destination.JUDGMENT_HALL,.25),
        GATE(RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT,.35);
        public final RangedLegacyRoutes.Destination destination;
        public final double output;
        Mode(RangedLegacyRoutes.Destination destination,double output){this.destination=destination;this.output=output;}
    }
    public static final int UPKEEP_TICKS=20,GATE_TICKS=200,MAX_TARGETS=16,MAX_RADIUS=32;
    private RangedAuthorityRules(){}
    public static Optional<Mode> mode(String originalRoot){
        var route=RangedLegacyRoutes.route(originalRoot).orElse(null);
        if(route!=null)for(var mode:Mode.values())if(route.destination()==mode.destination)return Optional.of(mode);
        return Optional.empty();
    }
    public static int radius(Mode mode,AuthorityLedger.Stage earned){
        if(mode==null||earned==null||earned==AuthorityLedger.Stage.ATTUNED)return 0;
        return mode==Mode.GATE||earned==AuthorityLedger.Stage.COMPLETE?32:16;
    }
    public static int weight(Mode mode,int radius,int targets){
        if(mode==null||(radius!=16&&radius!=32)||targets<0||targets>MAX_TARGETS)
            throw new IllegalArgumentException("Bounded original Authority workload required");
        return (radius/16)*(radius/16)+(targets+3)/4+(mode==Mode.GATE?2:0);
    }
    static int hallWork(JudgmentHallFootprint<?> hall,int radius,int targets){
        if(hall==null||hall.radius()!=JudgmentHallFootprint.MAX_RADIUS||targets>MAX_TARGETS||targets<hall.originals().size())
            throw new IllegalArgumentException("Missing original Hall observations");
        int extension=weight(Mode.DOMAIN,radius,0)-weight(Mode.DOMAIN,hall.radius(),0);
        return hall.weight()+extension+targets-hall.originals().size();
    }
    /** Enhancement is additive to the original resisted impulse, never a
     * second control interval, damage source or permission to ignore immunity. */
    public static double gravityMultiplier(AuthorityLedger.Stage earned){
        return earned==AuthorityLedger.Stage.COMPLETE?1.35:earned==AuthorityLedger.Stage.PARTIAL?1.25:1;
    }
}
