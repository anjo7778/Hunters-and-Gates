package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import com.huntersandgates.test.monarch.MonarchLineageFixture;

public final class MonarchJudgmentClientProbe implements FamilyClientProbe {
    private boolean drawn;
    public String familyId() { return "sans"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("monarch_judgment_domain"); }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset sovereign judgment field observation", () -> drawn = false);
        host.observeFrames(event -> { if (FamilyRenderAudit.inFrame(ability.id(), "sans", "effect_" + PowerEffectEntity.DOME)) drawn = true; });
    }
    public void plan(Host host, PowerCatalog.Ability ability) {
        host.serverAction("supply a real hostile damage receipt after judgment payment", actor -> {
            var threats = PowerTargets.hostiles(actor, 7, 1);
            host.check(!threats.isEmpty(), "The original gallery contains an actual permitted hostile inside Judgment");
            host.check(MonarchLineageFixture.hostileHit(actor, threats.getFirst(), Math.min(2, actor.getHealth() / 8)) > 0 && actor.isAlive(),
                    "Real native hostile damage, never a written debt field, supplies the sovereign verdict");
        });
        host.serverAwait("observe actual sovereign verdict damage", actor -> actor.serverLevel().getEntitiesOfClass(MonarchJudgmentDomain.class,
                actor.getBoundingBox().inflate(8), field -> field.ownedBy(actor) && field.sourceAbility().equals(ability.id()))
                .stream().anyMatch(field -> field.leaseValid() && field.discharges() > 0 && field.returned() > 0));
        host.await("observe production sovereign judgment field geometry", () -> drawn);
        host.capture("probe_" + ability.id() + "_verdict", ability.id(), -1, 0);
    }
}
