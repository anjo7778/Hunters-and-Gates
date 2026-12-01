package com.huntersandgates.test.extensions;

import com.huntersandgates.platform.PowerCatalog;
import java.util.*;

/** Generated discovery adds family evidence without shared fixture switches. */
public final class FamilyGameTestProbes {
    private static final List<FamilyGameTestProbe> PROBES=List.copyOf(GeneratedFamilyGameTestProbes.create());
    private FamilyGameTestProbes() {}
    private static List<FamilyGameTestProbe> matching(PowerCatalog.Ability ability){
        var matches=PROBES.stream().filter(p->p.familyId().equals(ability.family())&&p.supports(ability)).toList();
        if(matches.size()>1)throw new IllegalStateException("Two native probes claim the same family ability");
        return matches;
    }
    public static int observationBudget(PowerCatalog.Ability ability){
        var matches=matching(ability);int ticks=matches.isEmpty()?0:matches.getFirst().maximumObservationTicks(ability);
        if(ticks<0||ticks>1200)throw new IllegalArgumentException("Unbounded family probe timeout");return ticks;
    }
    public record Evidence(FamilyGameTestProbe probe,FamilyGameTestProbe.Context context,Object before) {
        public int observationTicks(){int ticks=probe.observationTicks(context);if(ticks<1||ticks>observationBudget(context.ability()))throw new IllegalArgumentException("Unbounded family probe observation");return ticks;}
        public void afterCast(){probe.afterCast(context,before);}
        public void verify(){probe.verify(context,before);}
    }
    public static Evidence capture(FamilyGameTestProbe.Context context){
        var matches=matching(context.ability());
        if(matches.isEmpty()){
            if(context.ability().steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION))
                throw new IllegalStateException("Family EXTENSION requires a family-owned native outcome probe: "+context.ability().id());
            return null;
        }
        var probe=matches.getFirst();return new Evidence(probe,context,probe.capture(context));
    }
}
