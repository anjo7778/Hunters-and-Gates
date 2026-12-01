package com.huntersandgates.families.gravity.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.gravity.GravityField;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.client.Minecraft;

/** Captures real production field geometry, paired with canonical server outcomes. */
public final class GravityClientProbe implements FamilyClientProbe {
    private boolean rendered;
    @Override public String familyId() { return "gravity"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("gravity") && ability.steps().stream()
                .anyMatch(step -> step.type() == PowerCatalog.Operator.EXTENSION && step.text("handler", "").startsWith("gravity:"));
    }
    @Override public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset Gravity production-render observation", () -> rendered = false);
        int nodes = ability.steps().getFirst().integer("node_count", 1);
        host.observeFrames(event -> {
            var level = Minecraft.getInstance().level; if (level == null) return;
            for (var entity : level.entitiesForRendering()) if (entity instanceof GravityField field
                    && field.sourceAbility().equals(ability.id()) && field.anchors().size() == nodes
                    && FamilyRenderAudit.inFrame(ability.id(), "gravity_active_" + nodes)) rendered = true;
        });
    }
    @Override public void plan(Host host, PowerCatalog.Ability ability) {
        host.await("observe charged synchronized Gravity axes", () -> rendered);
        host.action("assert actual Gravity production renderer", () -> host.check(rendered,
                "The registered production renderer drew the synchronized charged field allocation"));
        host.serverAwait("observe actual Gravity force or impact", player -> !player.serverLevel()
                .getEntitiesOfClass(GravityField.class, player.getBoundingBox().inflate(32), field -> field.ownedBy(player)
                        && field.sourceAbility().equals(ability.id()) && field.forceChanges() > 0).isEmpty());
        host.serverAction("assert canonical Gravity controller and source", player -> {
            var fields = player.serverLevel().getEntitiesOfClass(GravityField.class, player.getBoundingBox().inflate(32),
                    field -> field.ownedBy(player) && field.sourceAbility().equals(ability.id()));
            host.check(fields.size() == 1 && fields.getFirst().leaseValid() && fields.getFirst().forceChanges() > 0,
                    "Rendered Gravity anchors belong to one live leased server controller that applied actual admitted force");
        });
        host.capture("probe_" + ability.id() + "_active_axes", ability.id(), -1, 0);
    }
}
