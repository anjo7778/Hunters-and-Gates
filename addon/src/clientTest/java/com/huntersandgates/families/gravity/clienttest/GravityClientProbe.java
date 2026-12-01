package com.huntersandgates.families.gravity.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.gravity.GravityField;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.client.Minecraft;
import java.util.UUID;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;
import com.huntersandgates.power.PowerAbilities;

/** Captures real production field geometry, paired with canonical server outcomes. */
public final class GravityClientProbe implements FamilyClientProbe {
    private boolean rendered;
    private UUID prepared;
    private double exchangeMana;
    @Override public String familyId() { return "gravity"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("gravity") && ability.steps().stream()
                .anyMatch(step -> step.type() == PowerCatalog.Operator.EXTENSION && step.text("handler", "").startsWith("gravity:"));
    }
    @Override public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset Gravity production-render observation", () -> rendered = false);
        if (ability.id().equals("gravity_axis_exchange")) {
            host.serverAction("perform real paid Conjunction prerequisite for Axis Exchange", player -> {
                // Independent gallery fixture only, before the first paid preparation.
                AbilityCooldowns.clear(player, "huntersgates", "gravity_three_field_conjunction");
                HunterAbilityRegistry.cast(player, PowerAbilities.byId("gravity_three_field_conjunction").name());
                var fields = player.serverLevel().getEntitiesOfClass(GravityField.class, player.getBoundingBox().inflate(32), field -> field.ownedBy(player));
                host.check(fields.size() == 1 && AbilityCooldowns.isOnCooldown(player, "huntersgates", "gravity_three_field_conjunction"),
                        "Axis Exchange preparation is a canonical paid native cast");
                prepared = fields.getFirst().getUUID(); exchangeMana = HunterMana.current(player);
            });
            host.serverAwait("retain charged preparation and actual native action readiness", player -> {
                var field = player.serverLevel().getEntity(prepared);
                return field instanceof GravityField gravity && gravity.exchangeReady() && gravity.forceChanges() > 0
                        && !com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player);
            });
        }
        int nodes = ability.steps().getFirst().integer("node_count", 1);
        host.observeFrames(event -> {
            var level = Minecraft.getInstance().level; if (level == null) return;
            for (var entity : level.entitiesForRendering()) if (entity instanceof GravityField field) {
                if (ability.id().equals("gravity_axis_exchange")) {
                    if (field.exchangeSource().equals(ability.id()) && FamilyRenderAudit.inFrame(ability.id(), "gravity_axis_exchange")) rendered = true;
                } else if (field.sourceAbility().equals(ability.id()) && field.anchors().size() == nodes
                        && FamilyRenderAudit.inFrame(ability.id(), "gravity_active_" + nodes)) rendered = true;
            }
        });
    }
    @Override public void plan(Host host, PowerCatalog.Ability ability) {
        if (ability.id().equals("gravity_axis_exchange")) {
            host.await("observe real role-transition ribbons", () -> rendered);
            host.serverAction("assert one paid exchange of the retained canonical field", player -> {
                var entity = player.serverLevel().getEntity(prepared);
                host.check(entity instanceof GravityField field && field.exchanges() == 1 && field.leaseValid()
                                && field.exchangeSource().equals(ability.id()) && HunterMana.current(player) < exchangeMana,
                        "Actual dependent native input pays separately and rotates the original allocation exactly once");
            });
            host.capture("probe_" + ability.id() + "_role_transition", ability.id(), -1, 0);
            return;
        }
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
