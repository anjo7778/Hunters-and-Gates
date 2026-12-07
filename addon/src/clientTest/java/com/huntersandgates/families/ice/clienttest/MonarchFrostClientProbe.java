package com.huntersandgates.families.ice.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.FrostConstructEntity;
import com.huntersandgates.monarch.MonarchFrostDevelopment;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;

/** Actual paid native bodies and the production block-atlas renderer, with explicit earned-state setup. */
public final class MonarchFrostClientProbe implements FamilyClientProbe {
    private volatile List<UUID> paidBodies = List.of();
    private boolean drawn;

    public String familyId() { return "ice"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals(MonarchTechniques.FROST_DOMAIN)
                || ability.id().equals(MonarchTechniques.FROST_MANIFESTATION);
    }
    private static boolean pillar(PowerCatalog.Ability ability) { return ability.id().equals(MonarchTechniques.FROST_DOMAIN); }
    private static String marker(PowerCatalog.Ability ability) { return pillar(ability) ? "frost_bastion" : "frost_guardian"; }
    private static int expected(PowerCatalog.Ability ability) { return pillar(ability) ? 3 : 1; }
    private static String capture(PowerCatalog.Ability ability) { return "probe_" + ability.id() + "_constructs"; }

    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset learned Frost body observations", () -> { paidBodies = List.of(); drawn = false; });
        host.serverAction("verify explicit advanced Frost certificate fixture", actor -> host.check(
                MonarchFrostDevelopment.has(actor, MonarchFrostDevelopment.GUARDIANS)
                        && MonarchFrostDevelopment.has(actor, MonarchFrostDevelopment.BASTION),
                "The rendered Frost effect uses explicitly supplied learned certificates after native qualification"));
        host.observeFrames(event -> {
            if (FamilyRenderAudit.inFrame(ability.id(), "ice", marker(ability))) drawn = true;
        });
        host.armCasterFrameCapture(capture(ability), ability.id(),
                () -> ready(ability),
                () -> details(ability), pillar(ability) ? -40.6f : 40.6f);
    }

    public void plan(Host host, PowerCatalog.Ability ability) {
        host.serverAction("verify exact paid Frost native bodies", actor -> {
            var bodies = actor.serverLevel().getEntitiesOfClass(FrostConstructEntity.class, actor.getBoundingBox().inflate(24),
                    body -> body.ownedBy(actor) && body.paidLive() && body.sourceAbility().equals(ability.id())
                            && body.pillar() == pillar(ability) && body.isAlive() && !body.isRemoved());
            host.check(bodies.size() == expected(ability), "The original paid Frost source owns its exact bounded native body count");
            float maximum = pillar(ability) ? 16 : 32;
            host.check(bodies.stream().allMatch(body -> body.getMaxHealth() == maximum && body.getHealth() > 0),
                    "Rendered Frost bodies retain their actual finite native health");
            paidBodies = bodies.stream().map(FrostConstructEntity::getUUID).sorted().toList();
        });
        host.awaitCapture(capture(ability));
        host.action("verify production Frost body renderer observed", () -> host.check(drawn,
                "The exact guardian or bastion production renderer submitted geometry in the captured world frame"));
    }

    private boolean ready(PowerCatalog.Ability ability) {
        var bodies = clientBodies(ability);
        float maximum = pillar(ability) ? 16 : 32;
        return paidBodies.size() == expected(ability) && bodies.size() == expected(ability)
                && bodies.stream().allMatch(body -> body.getMaxHealth() == maximum
                        && body.getHealth() > 0 && body.getHealth() <= maximum)
                && FamilyRenderAudit.inFrame(ability.id(), "ice", marker(ability));
    }

    private List<FrostConstructEntity> clientBodies(PowerCatalog.Ability ability) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return List.of();
        return client.level.getEntitiesOfClass(FrostConstructEntity.class, client.player.getBoundingBox().inflate(24),
                body -> paidBodies.contains(body.getUUID()) && body.sourceAbility().equals(ability.id())
                        && body.pillar() == pillar(ability) && body.isAlive() && !body.isRemoved()).stream()
                .sorted(java.util.Comparator.comparing(FrostConstructEntity::getUUID)).toList();
    }

    private Map<String, Object> details(PowerCatalog.Ability ability) {
        var client = Minecraft.getInstance();
        var bodies = clientBodies(ability);
        var result = new LinkedHashMap<String, Object>();
        result.put("actor_scope", "player");
        result.put("caster_uuid", client.player.getUUID().toString());
        result.put("monarch_id", "frost");
        result.put("certificate_setup", "synthetic_earned_certificates");
        result.put("body_kind", pillar(ability) ? "cold_bastion" : "winter_guardian");
        result.put("render_marker", "ice:" + marker(ability));
        result.put("render_marker_in_frame", FamilyRenderAudit.inFrame(ability.id(), "ice", marker(ability)));
        result.put("server_paid_bodies", paidBodies.size() == expected(ability));
        result.put("server_body_uuids", paidBodies.stream().map(UUID::toString).toList());
        result.put("synced_body_uuids", bodies.stream().map(body -> body.getUUID().toString()).toList());
        result.put("synced_body_count", bodies.size());
        result.put("body_health", bodies.stream().map(FrostConstructEntity::getHealth).toList());
        result.put("body_max_health", bodies.stream().map(FrostConstructEntity::getMaxHealth).toList());
        result.put("gui_hidden", client.options.hideGui);
        return Map.copyOf(result);
    }
}
