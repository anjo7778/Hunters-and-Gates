package com.huntersandgates.families.chakra.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.chakra.ChakraWeave;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class ChakraClientProbe implements FamilyClientProbe {
    private boolean drawn;
    private UUID victim;
    private float health;
    private boolean closeCapture,cameraInstalled;
    public String familyId() { return "chakra"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals("chakra_thread_net") || ability.id().equals("chakra_lattice")
                || ability.id().equals("chakra_spiral_palm") || ability.id().equals("chakra_clone");
    }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("install scoped native Chakra capture camera", () -> {
            if(cameraInstalled)return;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,false,
                    net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent.class,
                    event -> {if(closeCapture)event.setDistance(5.5f);});
            cameraInstalled=true;
        });
        host.action("reset Chakra renderer observation", () -> drawn = false);
        if (ability.id().equals("chakra_spiral_palm")) {
            host.serverAction("position an actual hostile within native palm contact", player -> {
                var targets = PowerTargets.hostiles(player, 8, 1);
                host.check(!targets.isEmpty(), "Spiral Palm has a real hostile contact fixture");
                if (targets.isEmpty()) return;
                var target = targets.getFirst(); victim = target.getUUID(); health = target.getHealth();
                target.setPos(player.position().add(PowerTargets.aim(player).multiply(1, 0, 1).normalize().scale(3)));
                target.setDeltaMovement(Vec3.ZERO);
            });
        }
        host.observeFrames(event -> drawn |= FamilyRenderAudit.inFrame(ability.id(),
                ability.id().equals("chakra_clone") ? "owner_image" : ability.id().equals("chakra_spiral_palm") ? "chakra_palm" : "chakra_threads"));
    }
    public void plan(Host host, PowerCatalog.Ability ability) {
        host.await("observe actual Chakra geometry", () -> drawn);
        host.action("assert source-matched Chakra rendering", () -> host.check(drawn,
                "The production Chakra renderer draws actual source/target geometry"));
        if (ability.id().equals("chakra_spiral_palm")) {
            host.serverAwait("observe actual native palm damage", player -> {
                var target = victim == null ? null : player.serverLevel().getEntity(victim);
                return target instanceof LivingEntity living && living.getHealth() < health;
            });
            host.serverAction("assert native contact damage", player -> {
                var target = victim == null ? null : player.serverLevel().getEntity(victim);
                host.check(target instanceof LivingEntity living && living.getHealth() < health,
                        "The rendered palm has real native hostile damage");
            });
        } else if (ability.id().equals("chakra_clone")) {
            host.serverAction("assert one native Chakra clone", player -> {
                var clones = player.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerDecoyEntity.class,
                        player.getBoundingBox().inflate(16), d -> d.ownerId().equals(player.getUUID())
                                && d.sourceAbility().equals(ability.id()));
                host.check(clones.size() == 1, "The native-owner appearance is backed by one real temporary clone");
            });
        } else {
            host.serverAction("assert real source-owned Chakra threads", player -> {
                var weaves = player.serverLevel().getEntitiesOfClass(ChakraWeave.class,
                        player.getBoundingBox().inflate(24), w -> w.ownedBy(player) && w.sourceAbility().equals(ability.id()));
                host.check(weaves.size() == 1 && weaves.getFirst().leaseValid() && weaves.getFirst().bindings() > 0,
                        "The visible strands are backed by one paid native control lease");
            });
        }
        if(!ability.id().equals("chakra_clone"))host.action("use native close Chakra view",()->closeCapture=true);
        host.capture("probe_" + ability.id() + "_active", ability.id(), -1, 0);
        host.action("release scoped Chakra camera",()->closeCapture=false);
    }
}
