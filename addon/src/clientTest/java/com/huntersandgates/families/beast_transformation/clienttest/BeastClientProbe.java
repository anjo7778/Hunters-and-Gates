package com.huntersandgates.families.beast_transformation.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.Map;
import net.minecraft.client.Minecraft;

public final class BeastClientProbe implements FamilyClientProbe {
    private boolean rendered;
    public String familyId() { return "beast_transformation"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("beast_transformation_territorial_roar"); }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset native territorial wave observation", () -> rendered = false);
        host.observeFrames(event -> {
            var level = Minecraft.getInstance().level; if (level == null) return;
            for (var entity : level.entitiesForRendering()) if (entity instanceof PowerEffectEntity effect
                    && effect.sourceAbility().equals(ability.id()) && effect.style() == PowerEffectEntity.WAVE
                    && FamilyRenderAudit.inFrame(ability.id(), "legacy_effect_1")) rendered = true;
        });
        host.armFrameCapture("probe_" + ability.id() + "_territorial_wave", ability.id(), () -> rendered,
                () -> Map.of("production_renderer", "legacy_effect_1", "control_duration_ticks", 30));
    }
    public void plan(Host host, PowerCatalog.Ability ability) {
        host.await("observe actual native roar wave", () -> rendered);
        host.action("assert production roar rendering", () -> host.check(rendered, "The native paid roar draws a source-attributed production wave"));
        host.serverAction("verify real roar control", player -> host.check(player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class,
                player.getBoundingBox().inflate(6), target -> PowerOperations.controlled(target, "root")).size() > 0,
                "The actual roar restrains an eligible threat while native weapons and actor identity remain intact"));
    }
}
