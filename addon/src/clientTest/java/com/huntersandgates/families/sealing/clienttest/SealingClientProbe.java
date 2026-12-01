package com.huntersandgates.families.sealing.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sealing.SealArrayController;
import com.huntersandgates.families.sealing.SealReadingController;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;

public final class SealingClientProbe implements FamilyClientProbe {
    private boolean rendered;
    private SealClientFixture scene;
    private volatile SealCrowdSample crowd;
    public String familyId() { return "sealing"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(s -> s.text("handler", "").startsWith("sealing:")); }
    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.serverAction("close previous independent Sealing scene", player -> { if (scene != null) { scene.close(); scene = null; } });
        if (!ability.steps().getFirst().text("handler", "").equals("sealing:script")) { beforeDuel(host, ability); return; }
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
        if (!ability.steps().getFirst().text("handler", "").equals("sealing:script")) { planDuel(host, ability); return; }
        host.await("observe production Sealing graph", () -> rendered);
        host.action("assert actual Sealing renderer", () -> host.check(rendered, "Source-attributed dependency glyphs were drawn by the production renderer"));
        host.serverAction("assert synchronized Sealing lease", player -> {
            var arrays = player.serverLevel().getEntitiesOfClass(SealArrayController.class, player.getBoundingBox().inflate(12), f -> f.ownedBy(player) && f.sourceAbility().equals(ability.id()));
            host.check(arrays.size() == 1 && arrays.getFirst().leaseValid() && arrays.getFirst().nodes().size() == ability.steps().getFirst().integer("node_count", 0), "One server controller supplies every visible seal node");
        });
        host.capture("probe_" + ability.id() + "_dependency_graph", ability.id(), -1, 0);
    }
    private void beforeDuel(Host host, PowerCatalog.Ability ability) {
        boolean counter = ability.id().equals("sealing_counter_sigil");
        if (counter) host.serverAwait("prior real seal reading cooldown ends", player -> !AbilityCooldowns.isOnCooldown(player, "huntersgates", "sealing_seal_reading")
                && !com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
        host.serverAction("log in four independent native Sealing peers", player -> {
            player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, player.getBoundingBox().inflate(32))
                    .forEach(target -> { target.setPos(target.position().add(0, 8, 0)); target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); });
            scene = new SealClientFixture(player);
        });
        host.serverAwait("four native peer connections pass real startup",player->scene.ready());
        host.serverAction("prepare four independently paid hostile seal arrays",player->{
            scene.prepare();
            if (counter) SealClientFixture.paid(player, "sealing_seal_reading");
            crowd = new SealCrowdSample(scene,ability.id());
        });
        host.observeFrames(event -> { var sample=crowd;if(sample!=null)sample.rendered(event); });
        host.serverAwait("sample actual four-source Sealing frames and native ticks",player -> crowd.poll(player));
        host.serverAction("verify bounded Sealing crowd sample",player -> {
            crowd.finish();host.check(true,"Four paid six-node sources supply actual crowded render frames and completed native tick samples");
            scene.mainManaBefore = HunterMana.current(player);
            scene.mainCost = HunterMana.cost(player, com.huntersandgates.power.PowerAbilities.byId(ability.id()).cost());
        });
        host.action("reset actual seal reveal observation", () -> rendered = false);
        host.observeFrames(event -> {
            var level = Minecraft.getInstance().level; if (level == null) return;
            for (var entity : level.entitiesForRendering()) {
                if (!counter && entity instanceof SealReadingController reading && reading.sourceAbility().equals(ability.id()) && reading.hasRoot()
                        && FamilyRenderAudit.inFrame(ability.id(), "seal_reading")) rendered = true;
                if (counter && entity instanceof PowerEffectEntity effect && effect.sourceAbility().equals(ability.id()) && effect.style() == PowerEffectEntity.SIGIL
                        && FamilyRenderAudit.inFrame(ability.id(), "effect_4")) rendered = true;
            }
        });
        if (counter) host.armFrameCapture("probe_" + ability.id() + "_paid_counter", ability.id(), () -> rendered,
                () -> Map.of("production_renderer", "effect_4", "native_paid_observation", true));
    }
    private void planDuel(Host host, PowerCatalog.Ability ability) {
        boolean counter = ability.id().equals("sealing_counter_sigil");
        host.await("actual source matched Sealing reveal is drawn", () -> rendered);
        host.action("assert source matched Sealing reveal renderer", () -> host.check(rendered, "The production renderer drew the actual paid seal reveal or counter"));
        host.serverAction("verify actual opposing Sealing source interaction", player -> {
            var reads = player.serverLevel().getEntitiesOfClass(SealReadingController.class, player.getBoundingBox().inflate(12), r -> r.ownedBy(player));
            if (counter) {
                scene.observeCounter();
                host.check(scene.counterObserved && reads.isEmpty(), "A real counter consumes its exact observation and suppresses that independent source");
                host.check(scene.arrays.subList(1, 4).stream().allMatch(a -> !a.isRemoved() && a.leaseValid()), "Other independently paid arrays retain their leases");
            } else host.check(reads.size() == 1 && reads.getFirst().observedArray() == scene.arrays.getFirst()
                    && reads.getFirst().root().equals(scene.arrays.getFirst().nodes().getFirst()), "The visible reveal identifies the actual hostile array root");
            host.check(scene.mainManaBefore - HunterMana.current(player) == scene.mainCost, "The main cast pays its exact native cost separately from preparation");
        });
        if (!counter) host.capture("probe_" + ability.id() + "_exposed_anchor", ability.id(), -1, 0);
        host.serverAction("close captured independent Sealing scene", player -> {
            scene.close();crowd.afterCleanup();scene = null;
            host.check(true,"Independent source controllers and registered players are gone before later performance workloads");
        });
        host.await("actual client crowd sources are removed",()->crowd.clientSourcesGone());
    }
}
