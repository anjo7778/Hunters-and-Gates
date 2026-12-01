package com.huntersandgates.families.ki.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.ki.KiWave;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

/** Observations use the production renderer after normal native SLR hotbar input. */
public final class KiClientProbe implements FamilyClientProbe {
    private boolean charged, released;
    private UUID closeThreat;
    private float pressureBefore;
    public String familyId() { return "ki"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("ki_focused_lance") || ability.id().equals("ki_spiral_wave") || ability.id().equals("ki_pressure_ring"); }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        if (ability.id().equals("ki_pressure_ring")) {
            host.serverAction("prepare a close hostile for the bounded Ki pressure ring", player -> {
                var targets = PowerTargets.hostiles(player, 8, 1);
                host.check(!targets.isEmpty(), "The pressure ring fixture has a real native hostile");
                if (targets.isEmpty()) return;
                var target = targets.getFirst(); closeThreat = target.getUUID(); pressureBefore = target.getHealth();
                target.setPos(player.position().add(PowerTargets.aim(player).multiply(1, 0, 1).normalize().scale(3)));
                target.setDeltaMovement(Vec3.ZERO);
            });
            return;
        }
        host.action("reset Ki observations", () -> { charged = false; released = false; });
        host.observeFrames(event -> {
            charged |= FamilyRenderAudit.inFrame(ability.id(), "ki_charge");
            released |= FamilyRenderAudit.inFrame(ability.id(), ability.id().equals("ki_focused_lance") ? "ki_lance" : "ki_spiral");
        });
    }
    public void plan(Host host, PowerCatalog.Ability ability) {
        if (ability.id().equals("ki_pressure_ring")) {
            host.serverAction("verify real pressure-ring damage inside its authored radius", player -> {
                var target = closeThreat == null ? null : player.serverLevel().getEntity(closeThreat);
                host.check(target instanceof LivingEntity living && living.getHealth() < pressureBefore,
                        "Native pressure-ring input damages the actual close hostile");
            });
            host.capture("probe_ki_pressure_ring_impact", ability.id(), -1, 0);
            return;
        }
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
