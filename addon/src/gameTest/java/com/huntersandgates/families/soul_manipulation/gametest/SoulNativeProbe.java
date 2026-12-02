package com.huntersandgates.families.soul_manipulation.gametest;

import com.huntersandgates.families.soul_manipulation.SoulLinks;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

public final class SoulNativeProbe implements FamilyGameTestProbe {
    @Override public String familyId() { return "soul_manipulation"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("soul_manipulation:soul_links")); }
    @Override public Object capture(Context context) { return context.target().getUUID(); }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 14; }
    @Override public void verify(Context context,Object before) {
        var fields=context.helper().getLevel().getEntitiesOfClass(SoulLinks.class,context.actor().getBoundingBox().inflate(24),
                link->link.ownedBy(context.actor())&&link.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size()==1&&fields.getFirst().leaseValid(),"Exactly one finite canonical soul link exists");
        var links=fields.getFirst();
        context.helper().assertTrue(links.subject(0)==context.target()&&context.target().getUUID().equals(before),"The native character's original identity is preserved");
        if(links.mode().equals("reading")||links.mode().equals("trace"))
            context.helper().assertTrue(links.confirmedPins()==0&&links.point(0,1).distanceToSqr(context.target().getBoundingBox().getCenter())<.01,"Only actually observed visible position is traced");
        else context.helper().assertTrue(links.confirmedPins()>0&&PowerOperations.controlled(context.target(),"soul_lock"),"Prepared native soul pin admits actual source-owned restraint");
    }
}
