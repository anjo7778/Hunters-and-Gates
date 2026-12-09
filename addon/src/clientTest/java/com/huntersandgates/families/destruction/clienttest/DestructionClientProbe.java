package com.huntersandgates.families.destruction.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.destruction.DestructionBreath;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;

public final class DestructionClientProbe implements FamilyClientProbe {
    private boolean drawn;
    public String familyId() { return "destruction"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("monarch_destruction_breath"); }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset sovereign breath render observation", () -> drawn = false);
        host.observeFrames(event -> { if (FamilyRenderAudit.inFrame(ability.id(), "legacy_effect_0")) drawn = true; });
    }
    public void plan(Host host, PowerCatalog.Ability ability) {
        host.await("observe the production charged sovereign breath", () -> drawn);
        host.serverAction("verify real sovereign cone impact", actor -> {
            var fields = actor.serverLevel().getEntitiesOfClass(DestructionBreath.class, actor.getBoundingBox().inflate(30),
                    field -> field.ownedBy(actor) && field.sourceAbility().equals(ability.id()));
            host.check(fields.size() == 1 && fields.getFirst().leaseValid() && fields.getFirst().hits() > 0,
                    "The rendered breath belongs to an actual paid, damaging sovereign controller");
        });
        host.capture("probe_" + ability.id() + "_cone", ability.id(), -1, 0);
    }
}
