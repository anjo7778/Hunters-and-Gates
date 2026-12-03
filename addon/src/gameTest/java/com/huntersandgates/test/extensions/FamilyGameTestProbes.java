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
    public static boolean opposingPlayers(PowerCatalog.Ability ability){
        var matches=matching(ability);return !matches.isEmpty()&&matches.getFirst().opposingPlayers(ability);
    }
    public static Runnable cleanupScope(FamilyGameTestProbe.Context context){
        var matches=matching(context.ability());var probe=matches.isEmpty()?null:matches.getFirst();
        return new Runnable(){private boolean closed;@Override public void run(){if(!closed){closed=true;if(probe!=null)probe.cleanup(context);}}};
    }
    public static List<FamilyGameTestProbe.Prerequisite> prerequisites(PowerCatalog.Ability ability){
        var matches=matching(ability);
        return validatePrerequisites(ability,matches.isEmpty()?List.of():matches.getFirst().prerequisites(ability));
    }
    public static List<FamilyGameTestProbe.Prerequisite> validatePrerequisites(PowerCatalog.Ability parent,List<FamilyGameTestProbe.Prerequisite> plan){
        if(parent==null||plan==null||plan.size()>3)throw new IllegalArgumentException("A family may declare at most three native prerequisites");
        var result=List.copyOf(plan);int waits=0;
        for(var prerequisite:result){
            var ability=PowerCatalog.get().abilities().get(prerequisite.abilityId());
            if(ability==null||!ability.family().equals(parent.family())||ability.id().equals(parent.id())||ability.tier().equals("authority"))
                throw new IllegalArgumentException("Prerequisites must be canonical, same-family, non-Authority skills distinct from the tested action");
            waits+=Math.max(1,prerequisite.waitTicks());
        }
        if(waits>1200)throw new IllegalArgumentException("Prerequisite waits exceed the finite test budget");
        return result;
    }
    public static int preparationBudget(PowerCatalog.Ability ability){
        var plan=prerequisites(ability);
        return plan.isEmpty()?0:120+plan.stream().mapToInt(p->Math.max(1,p.waitTicks())+120).sum();
    }
    public static void beforePreparation(FamilyGameTestProbe.Context context){
        var matches=matching(context.ability());if(!matches.isEmpty())matches.getFirst().beforePreparation(context);
    }
    public static void beforeCast(FamilyGameTestProbe.Context context){
        var matches=matching(context.ability());if(!matches.isEmpty())matches.getFirst().beforeCast(context);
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
