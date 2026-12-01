package com.huntersandgates.families.time.gametest;

import com.huntersandgates.families.time.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;

public final class TimeNativeProbe implements FamilyGameTestProbe {
    private record Before(float health,UUID prepared,List<TemporalSchedule.Slot> order) {}
    @Override public String familyId() { return "time"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("time") && ability.steps().stream().anyMatch(step -> step.text("handler","").startsWith("time:"));
    }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        return ability.id().equals("time_reorder_moment")?List.of(new Prerequisite("time_temporal_sovereignty",30)):List.of();
    }
    @Override public Object capture(Context context) {
        if(context.ability().id().equals("time_reorder_moment")) {
            var fields=fields(context); context.helper().assertTrue(fields.size()==1 && fields.getFirst().reorderReady(),"A real paid temporal preparation retains at least two future moments");
            var field=fields.getFirst(); return new Before(context.target().getHealth(),field.getUUID(),field.scheduled());
        }
        return new Before(context.target().getHealth(),null,List.of());
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) {
        if(ability.id().equals("time_reorder_moment")) return 30;
        return switch(ability.steps().getFirst().text("mode","")) { case "strike" -> 45; case "sphere" -> 105; default -> 175; };
    }
    private List<ChronalWindow> fields(Context context) {
        return context.helper().getLevel().getEntitiesOfClass(ChronalWindow.class,context.actor().getBoundingBox().inflate(32),field -> field.ownedBy(context.actor()));
    }
    @Override public void afterCast(Context context,Object before) {
        if(!context.ability().id().equals("time_reorder_moment") && !context.ability().steps().getFirst().text("mode","").equals("strike"))
            context.helper().runAfterDelay(25,()->context.helper().assertTrue(PowerOperations.controlled(context.target(),"stasis"),
                    "A scheduled moment produces a real source-owned native stasis while the ordinary world keeps ticking"));
    }
    @Override public void verify(Context context,Object captured) {
        var before=(Before)captured; var fields=fields(context); context.helper().assertTrue(fields.size()==1 && fields.getFirst().leaseValid(),"One real native temporal cast retains one finite leased clock");
        var field=fields.getFirst();
        if(before.prepared()!=null) {
            context.helper().assertTrue(field.getUUID().equals(before.prepared()) && field.reordered()
                    && field.reorderSource().equals(context.ability().id()),"A separately paid native action changes one retained ordering exactly once");
            context.helper().assertTrue(field.scheduled().stream().map(TemporalSchedule.Slot::dueTick).toList().equals(before.order().stream().map(TemporalSchedule.Slot::dueTick).toList())
                    && !field.scheduled().equals(before.order()),"Reordering preserves deadlines and changes event ordering instead of moving the world clock");
            context.helper().assertTrue(new HashSet<>(field.scheduled().stream().map(TemporalSchedule.Slot::action).toList())
                    .equals(new HashSet<>(before.order().stream().map(TemporalSchedule.Slot::action).toList())),"Every original target, action identity and payload is conserved");
        } else {
            context.helper().assertTrue(field.sourceAbility().equals(context.ability().id()) && field.resolved()>=1 && field.resolved()<=3,
                    "Every delayed interaction retains its canonical parent source and finite event budget");
            if(field.mode().equals("strike") || field.mode().equals("sovereign")) context.helper().assertTrue(field.hits()==1
                    && context.target().getHealth()<before.health(),"A delayed native hit causes an actual attributed health delta once");
            if(!field.mode().equals("strike")) context.helper().assertTrue(field.controls()>0,"Native stasis admission confirms actual scheduled control, not a proxy clock animation");
        }
    }
}
