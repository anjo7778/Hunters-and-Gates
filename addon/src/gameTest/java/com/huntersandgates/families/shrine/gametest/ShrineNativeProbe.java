package com.huntersandgates.families.shrine.gametest;

import com.huntersandgates.families.shrine.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

public final class ShrineNativeProbe implements FamilyGameTestProbe {
    @Override public String familyId() { return "shrine"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step -> step.text("handler", "").equals("shrine:surface_cuts")); }
    @Override public Object capture(Context context) {
        if (context.ability().id().equals("shrine_cleave"))
            context.target().teleportTo(context.actor().getX(), context.actor().getY(), context.actor().getZ()+2.2);
        return context.target().getHealth();
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 14; }
    @Override public void verify(Context context, Object before) {
        var fields = context.helper().getLevel().getEntitiesOfClass(ShrineCuts.class,
                context.actor().getBoundingBox().inflate(32), field -> field.ownedBy(context.actor()) && field.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size() == 1, "A paid native Shrine cast owns exactly one surface controller");
        var field = fields.getFirst();
        context.helper().assertTrue(field.leaseValid() && field.worldCuts().size() <= 5, "Every cut is bounded by its canonical family lease");
        if (field.pattern() == CutLattice.Pattern.READING)
            context.helper().assertTrue(field.observedId().equals(context.target().getUUID()) && field.confirmedHits() == 0, "Reading retains a real hostile surface without manufacturing damage or mastery");
        else context.helper().assertTrue(field.confirmedHits() > 0 && context.target().getHealth() < (Float) before,
                "Actual native health changed only on an exposed cut surface");
    }
}
