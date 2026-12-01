package com.huntersandgates.families.sealing.gametest;

import com.huntersandgates.families.sealing.SealArrayController;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

public final class SealingNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "sealing"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(s -> s.text("handler", "").equals("sealing:script")); }
    public Object capture(Context context) { return context.target().getHealth(); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return 12; }
    public void verify(Context context, Object before) {
        var fields = context.helper().getLevel().getEntitiesOfClass(SealArrayController.class,
                context.actor().getBoundingBox().inflate(12), f -> f.ownedBy(context.actor()) && f.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size() == 1, "Native Sealing creates one owned controller");
        var field = fields.getFirst();
        context.helper().assertTrue(field.leaseValid() && field.nodes().size() == context.ability().steps().getFirst().integer("node_count", 0), "All authored nodes retain their canonical source lease");
        context.helper().assertTrue(context.target().getHealth() == (Float) before, "Sealing does not invent damage for support mastery");
        if (!field.mode().equals("prepared")) {
            context.helper().assertTrue(field.confirmedBindings() == 1 && PowerOperations.controlled(context.target(), field.mode().equals("living") ? "suppress" : "root"), "A real eligible target is bound once through the native control owner");
        }
    }
}
