package com.huntersandgates.families.shrine.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.shrine.ShrineCuts;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;

public final class ShrineClientProbe implements FamilyClientProbe {
    @Override public String familyId() { return "shrine"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step -> step.text("handler", "").equals("shrine:surface_cuts")); }
    @Override public void beforeCast(Host host, PowerCatalog.Ability ability) {
        if (ability.id().equals("shrine_cleave")) host.serverAction("Place melee fixture inside actual Cleave reach", player -> {
            var targets = com.huntersandgates.platform.PowerTargets.hostiles(player, 24, 1);
            if (!targets.isEmpty()) targets.getFirst().teleportTo(player.getX(), player.getY(), player.getZ()+2.2);
        });
    }
    @Override public void plan(Host host, PowerCatalog.Ability ability) {
        host.await("Observe actual exposed Shrine cut geometry", () -> FamilyRenderAudit.inFrame(ability.id(), "shrine_surface_cuts"));
        host.action("Assert production Shrine renderer callback", () -> host.check(FamilyRenderAudit.inFrame(ability.id(), "shrine_surface_cuts"), "The family renderer drew server-synchronized exposed cut surfaces"));
        host.serverAction("Check canonical Shrine geometry source", player -> {
            var fields = player.serverLevel().getEntitiesOfClass(ShrineCuts.class, player.getBoundingBox().inflate(32),
                    field -> field.ownedBy(player) && field.sourceAbility().equals(ability.id()));
            host.check(fields.size() == 1 && fields.getFirst().leaseValid(), "The visible cuts belong to one live paid source lease");
        });
        host.capture("probe_"+ability.id()+"_surfaces", ability.id(), -1, 0);
    }
}
