package com.huntersandgates.families.probability.gametest;

import com.huntersandgates.families.probability.FateLedger;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;
import net.minecraft.world.entity.Mob;

/** Observes actual native payment and immutable risk consumption, including legitimate failed draws. */
public final class ProbabilityNativeProbe implements FamilyGameTestProbe {
    private record Before(float health,boolean gravity,boolean physics,boolean noAi,UUID prepared) {}
    @Override public String familyId() { return "probability"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("probability") && ability.steps().stream().anyMatch(step -> step.text("handler","").startsWith("probability:"));
    }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        return ability.id().equals("probability_resolve_outcome")?List.of(new Prerequisite("probability_causal_ledger",30)):List.of();
    }
    @Override public Object capture(Context context) {
        UUID prepared=null;
        if(context.ability().id().equals("probability_resolve_outcome")) {
            var fields=fields(context);
            context.helper().assertTrue(fields.size()==1 && fields.getFirst().pending(context.target().getUUID()) && fields.getFirst().attempts()==0,
                    "A real paid declaration is charged and has never rolled before the dependent action");
            prepared=fields.getFirst().getUUID();
        }
        var actor=context.actor(); return new Before(context.target().getHealth(),actor.isNoGravity(),actor.noPhysics,
                actor instanceof Mob mob && mob.isNoAi(),prepared);
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 50; }
    private List<FateLedger> fields(Context context) {
        return context.helper().getLevel().getEntitiesOfClass(FateLedger.class,context.actor().getBoundingBox().inflate(24),field -> field.ownedBy(context.actor()));
    }
    @Override public void verify(Context context,Object captured) {
        var before=(Before)captured; var fields=fields(context);
        context.helper().assertTrue(fields.size()==1 && fields.getFirst().leaseValid(),"One canonical native cast retains one finite fate window");
        var field=fields.getFirst();
        context.helper().assertTrue(field.sourceFamily().equals("probability") && !field.declaredTargets().isEmpty()
                && field.declaredTargets().size()<=3 && new HashSet<>(field.declaredTargets()).size()==field.declaredTargets().size(),
                "Declarations are finite distinct actually eligible native targets");
        if(before.prepared()!=null) context.helper().assertTrue(field.getUUID().equals(before.prepared()) && field.attempts()==1
                && field.resolveSource().equals(context.ability().id()),"The paid dependent action resolves one original declaration without another allocation");
        else context.helper().assertTrue(field.sourceAbility().equals(context.ability().id())
                && field.slots().size()==context.ability().steps().getFirst().integer("node_count",1),"Logical slots retain their native source and declared allocation cap");
        if(!field.manual() || before.prepared()!=null) {
            context.helper().assertTrue(field.attempts()>=1 && field.attempts()<=field.declaredTargets().size()
                    && field.resolutions().stream().map(value -> value.target()).distinct().count()==field.attempts()
                    && field.resolutions().stream().filter(value -> value.success()).count()<=1,
                    "Each actual target rolls once; neither repeated attempts nor extra successes can be manufactured");
            context.helper().assertTrue(field.confirmedHits()==0 || context.target().getHealth()<before.health(),
                    "A claimed confirmed outcome requires a real native hostile health delta");
            if(field.resolutions().stream().anyMatch(value -> value.success())) context.helper().assertTrue(field.settled()
                    && field.declaredTargets().stream().noneMatch(field::pending),"A winning draw irreversibly forfeits every alternative");
        }
        context.helper().assertTrue(context.actor().isNoGravity()==before.gravity() && context.actor().noPhysics==before.physics()
                && (!(context.actor() instanceof Mob mob) || mob.isNoAi()==before.noAi()),"Probability never takes ownership of native actor flags");
    }
}
