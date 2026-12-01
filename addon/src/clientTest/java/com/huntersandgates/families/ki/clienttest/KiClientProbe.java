package com.huntersandgates.families.ki.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.ki.KiWave;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.client.Minecraft;

/** Observations use the production renderer after normal native SLR hotbar input. */
public final class KiClientProbe implements FamilyClientProbe {
    private boolean charged, released;
    public String familyId() { return "ki"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("ki_focused_lance") || ability.id().equals("ki_spiral_wave"); }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset Ki observations", () -> { charged = false; released = false; });
        host.observeFrames(event -> {
            charged |= FamilyRenderAudit.inFrame(ability.id(), "ki_charge");
            released |= FamilyRenderAudit.inFrame(ability.id(), ability.id().equals("ki_focused_lance") ? "ki_lance" : "ki_spiral");
        });
    }
    public void plan(Host host, PowerCatalog.Ability ability) {
        host.await("observe Ki charge", () -> charged);
        host.action("assert real Ki charge geometry", () -> host.check(charged, "Ki charge was drawn by the production family renderer"));
        host.capture("probe_" + ability.id() + "_charge", ability.id(), -1, 0);
        host.await("observe Ki release", () -> released);
        host.action("assert distinct Ki firing geometry", () -> host.check(released, "Ki lance or travelling double helix was drawn"));
        host.serverAction("assert paid server Ki channel", player -> {
            var waves = player.serverLevel().getEntitiesOfClass(KiWave.class, player.getBoundingBox().inflate(32),
                    wave -> wave.ownedBy(player) && wave.sourceAbility().equals(ability.id()));
            host.check(waves.size() == 1 && waves.getFirst().leaseValid(), "Rendered Ki geometry belongs to one canonical server lease");
        });
        host.capture("probe_" + ability.id() + "_release", ability.id(), -1, 0);
    }
}
