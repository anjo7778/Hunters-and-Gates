package com.huntersandgates.families.sealing.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sealing.SealArrayController;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.client.Minecraft;

public final class SealingClientProbe implements FamilyClientProbe {
    private boolean rendered;
    public String familyId() { return "sealing"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(s -> s.text("handler", "").equals("sealing:script")); }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        String mode = ability.steps().getFirst().text("mode", "");
        host.action("reset Sealing graph observation", () -> rendered = false);
        host.observeFrames(event -> {
            var level = Minecraft.getInstance().level; if (level == null) return;
            for (var entity : level.entitiesForRendering()) if (entity instanceof SealArrayController array
                    && array.sourceAbility().equals(ability.id()) && array.activeMask() != 0
                    && FamilyRenderAudit.inFrame(ability.id(), "seal_script_" + mode)) rendered = true;
        });
    }
    public void plan(Host host, PowerCatalog.Ability ability) {
        host.await("observe production Sealing graph", () -> rendered);
        host.action("assert actual Sealing renderer", () -> host.check(rendered, "Source-attributed dependency glyphs were drawn by the production renderer"));
        host.serverAction("assert synchronized Sealing lease", player -> {
            var arrays = player.serverLevel().getEntitiesOfClass(SealArrayController.class, player.getBoundingBox().inflate(12), f -> f.ownedBy(player) && f.sourceAbility().equals(ability.id()));
            host.check(arrays.size() == 1 && arrays.getFirst().leaseValid() && arrays.getFirst().nodes().size() == ability.steps().getFirst().integer("node_count", 0), "One server controller supplies every visible seal node");
        });
        host.capture("probe_" + ability.id() + "_dependency_graph", ability.id(), -1, 0);
    }
}
