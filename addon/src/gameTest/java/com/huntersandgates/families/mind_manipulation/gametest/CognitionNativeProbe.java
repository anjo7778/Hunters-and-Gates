package com.huntersandgates.families.mind_manipulation.gametest;

import com.huntersandgates.families.mind_manipulation.CognitionLinks;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.world.entity.Mob;

public final class CognitionNativeProbe implements FamilyGameTestProbe {
    @Override public String familyId() { return "mind_manipulation"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step -> step.text("handler","").equals("mind_manipulation:attention_links")); }
    @Override public void beforeCast(Context context) {
        if (context.target() instanceof Mob mob) { mob.setNoAi(false); mob.setTarget(context.actor()); }
    }
    @Override public Object capture(Context context) {
        return context.target().getHealth();
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 14; }
    @Override public void verify(Context context,Object before) {
        var fields=context.helper().getLevel().getEntitiesOfClass(CognitionLinks.class,context.actor().getBoundingBox().inflate(24),
                field -> field.ownedBy(context.actor()) && field.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size()==1 && fields.getFirst().leaseValid(),"Native cognitive control retains one canonical source/controller");
        var field=fields.getFirst();
        if(field.reading()) context.helper().assertTrue(field.target(0)==context.target() && field.confirmedControls()==0,
                "Mental Reading observes actual native combat intent without damage, private data or fabricated mastery");
        else context.helper().assertTrue(field.confirmedControls()>0 && context.target() instanceof Mob mob && mob.isNoAi(),
                "A real hostile mob intent is interrupted by bounded source-owned control");
        context.helper().assertTrue(context.target().getHealth()==(Float)before,"Cognitive control does not masquerade as a damaging projectile");
    }
}
