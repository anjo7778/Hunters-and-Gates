package com.huntersandgates.families.super_strength.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchIronDevelopment;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** One real guarded hit and native same-aggressor melee, followed by the production counter burst. */
public final class MonarchIronClientProbe implements FamilyClientProbe {
    private static final String CAPTURE = "probe_monarch_iron_rebuke_counter";
    private volatile UUID aggressor;
    private volatile UUID burst;
    private volatile Map<String, Object> outcome = Map.of();
    private long guardTick;
    private double prevented;
    private boolean drawn;

    public String familyId() { return "super_strength"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals(MonarchTechniques.IRON_REBUKE); }

    public void beforeCast(Host host, PowerCatalog.Ability ability) {
        host.action("reset learned Iron counter observation", () -> {
            aggressor = null; burst = null; outcome = Map.of(); drawn = false;
        });
        host.serverAction("prepare original hostile geometry before Iron payment", actor -> {
            host.check(MonarchIronDevelopment.has(actor, MonarchIronDevelopment.TEMPERED_COUNTER)
                            && MonarchIronDevelopment.has(actor, MonarchIronDevelopment.LIVING_RAMPART)
                            && MonarchIronDevelopment.has(actor, MonarchIronDevelopment.BREACH_COUNTER),
                    "The rendered Iron effect uses explicit learned certificates after native qualification");
            var threats = PowerTargets.hostiles(actor, 8, 1);
            host.check(threats.size() == 1, "The original gallery supplies one actual hostile aggressor");
            var target = threats.getFirst();
            target.setPos(actor.position().add(0, 0, 3)); target.setDeltaMovement(Vec3.ZERO);
            aggressor = target.getUUID();
            host.check(NativeHunterAccess.isValidTarget(actor, target) && actor.hasLineOfSight(target),
                    "The controlled pre-cast scene keeps the native hostile and loaded line of sight");
        });
        host.serverAwait("wait for original native damage immunity before Iron payment", actor -> {
            var target = target(actor);
            return actor.invulnerableTime == 0 && target.invulnerableTime == 0;
        });
        host.observeFrames(event -> {
            if (FamilyRenderAudit.inFrame(ability.id(), "super_strength", "effect_" + PowerEffectEntity.BURST)) drawn = true;
        });
    }

    public void plan(Host host, PowerCatalog.Ability ability) {
        host.awaitCapture("family_" + ability.id());
        // The paid source frame must precede the counter capture that depends on the later hit.
        host.armCasterFrameCapture(CAPTURE, ability.id(), () -> clientBurst() != null
                        && !outcome.isEmpty() && FamilyRenderAudit.inFrame(ability.id(), "super_strength", "effect_" + PowerEffectEntity.BURST),
                this::details);
        host.serverAction("observe one real hostile hit against the paid Iron source", actor -> {
            var target = target(actor);
            host.check(actor.invulnerableTime == 0 && actor.distanceToSqr(target) <= 25,
                    "The guarded hostile hit uses current native immunity and counter range");
            var observed = new LivingIncomingDamageEvent[1];
            float[] incoming = {0};
            Consumer<LivingIncomingDamageEvent> receipt = event -> {
                if (event.getEntity() == actor && event.getSource().getEntity() == target
                        && event.getSource().getDirectEntity() == target) {
                    incoming[0] = event.getAmount(); observed[0] = event;
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, receipt);
            try { actor.hurt(actor.damageSources().mobAttack(target), Math.min(4, actor.getHealth() / 8)); }
            finally { NeoForge.EVENT_BUS.unregister(receipt); }
            prevented = observed[0] == null ? 0 : incoming[0] - observed[0].getAmount();
            guardTick = actor.serverLevel().getGameTime();
            host.check(incoming[0] > 0 && prevented > 0 && actor.isAlive(),
                    "The original native damage event records actual Iron prevention without an immunity or resource reset");
        });
        host.serverAwait("wait for genuine same-aggressor native melee readiness", actor -> {
            host.check(actor.serverLevel().getGameTime() - guardTick < 60,
                    "The real native attack becomes ready within the original finite counter memory");
            var target = target(actor);
            if (actor.distanceToSqr(target) > 25 || !actor.hasLineOfSight(target)) host.check(false,
                    "Native Iron counter geometry was lost while waiting: elapsed=" + (actor.serverLevel().getGameTime() - guardTick)
                            + " distanceSquared=" + actor.distanceToSqr(target) + " visible=" + actor.hasLineOfSight(target)
                            + " nativeImmunity=" + target.invulnerableTime);
            return target.invulnerableTime == 0 && actor.getAttackStrengthScale(.5f) >= .95f
                    && !com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(actor);
        });
        host.serverAction("perform the actual native melee that spends the learned counter", actor -> {
            var target = target(actor);
            host.check(actor.distanceToSqr(target) <= 25 && NativeHunterAccess.isValidTarget(actor, target)
                            && actor.hasLineOfSight(target),
                    "The native counter strikes the same living visible aggressor inside its original range");
            float[] nativeDamage = {0};
            Consumer<LivingDamageEvent.Post> receipt = event -> {
                if (event.getEntity() == target && event.getSource().getEntity() == actor
                        && event.getSource().getDirectEntity() == actor && event.getSource().is(DamageTypes.PLAYER_ATTACK))
                    nativeDamage[0] += event.getNewDamage();
            };
            var before = target.getDeltaMovement();
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, receipt);
            try { actor.attack(target); }
            finally { NeoForge.EVENT_BUS.unregister(receipt); }
            var effects = actor.serverLevel().getEntitiesOfClass(PowerEffectEntity.class, target.getBoundingBox().inflate(4),
                    effect -> effect.ownedBy(actor) && effect.sourceAbility().equals(ability.id())
                            && effect.style() == PowerEffectEntity.BURST && !effect.isRemoved());
            double velocityChange = before.distanceToSqr(target.getDeltaMovement());
            host.check(nativeDamage[0] > 0 && effects.size() == 1 && velocityChange > 1.0e-8,
                    "Positive direct native melee spends earned counter charge and produces a real shove and one production burst");
            burst = effects.getFirst().getUUID();
            outcome = Map.of("aggressor_uuid", aggressor.toString(), "native_prevented_damage", prevented,
                    "native_melee_damage", nativeDamage[0], "velocity_change_squared", velocityChange,
                    "ticks_after_guard", actor.serverLevel().getGameTime() - guardTick,
                    "server_counter_uuid", burst.toString());
        });
        host.awaitCapture(CAPTURE);
        host.action("verify production learned Iron counter renderer", () -> host.check(drawn,
                "The actual same-aggressor Iron counter burst was drawn by the production renderer"));
    }

    private LivingEntity target(ServerPlayer actor) {
        if (!(actor.serverLevel().getEntity(aggressor) instanceof LivingEntity target) || !target.isAlive() || target.isRemoved())
            throw new AssertionError("The original Iron gallery aggressor is no longer alive");
        return target;
    }
    private PowerEffectEntity clientBurst() {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || burst == null) return null;
        return client.level.getEntitiesOfClass(PowerEffectEntity.class, client.player.getBoundingBox().inflate(16),
                effect -> burst.equals(effect.getUUID()) && effect.actor() == client.player
                        && effect.sourceAbility().equals(MonarchTechniques.IRON_REBUKE)
                        && effect.style() == PowerEffectEntity.BURST && !effect.isRemoved()).stream().findFirst().orElse(null);
    }
    private Map<String, Object> details() {
        var client = Minecraft.getInstance();
        var result = new LinkedHashMap<String, Object>(outcome);
        result.put("actor_scope", "player"); result.put("monarch_id", "iron_body");
        result.put("caster_uuid", client.player.getUUID().toString());
        result.put("certificate_setup", "synthetic_earned_certificates");
        result.put("demonstrated_specialization", MonarchIronDevelopment.TEMPERED_COUNTER);
        result.put("render_marker", "super_strength:effect_" + PowerEffectEntity.BURST);
        result.put("render_marker_in_frame", FamilyRenderAudit.inFrame(MonarchTechniques.IRON_REBUKE,
                "super_strength", "effect_" + PowerEffectEntity.BURST));
        result.put("synced_counter_uuid", clientBurst().getUUID().toString());
        result.put("gui_hidden", client.options.hideGui);
        return Map.copyOf(result);
    }
}
