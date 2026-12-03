package com.huntersandgates.monster.intelligence;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.intelligence.model.Observation;
import com.huntersandgates.monster.intelligence.model.TacticalContext.Action;
import com.huntersandgates.platform.PowerOperations;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Learns from native resolved attacks. A vanished charge, canceled projectile,
 * failed path or merely chosen defense is never evidence of a successful dodge.
 * These short-lived watches own no combat damage, movement, cooldown or reward.
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeAttackOutcomes {
    private static final int MAX_ATTACKS = 256, MAX_WITNESSES = 16, MAX_DAMAGE_RECEIPTS = 1024;
    private static final Map<MinecraftServer, State> WORLDS = new WeakHashMap<>();
    private static final ThreadLocal<Entity> CURRENT_ATTACK = new ThreadLocal<>();

    private static final class State {
        final Map<UUID, Attack> attacks = new LinkedHashMap<>();
        final Map<UUID, UUID> events = new LinkedHashMap<>();
        final IdentityHashMap<LivingDamageEvent.Post, Receipt> damageReceipts = new IdentityHashMap<>();
    }

    private record Receipt(UUID id, long tick) {}

    private static final class Attack {
        final Entity entity;
        final UUID event;
        final String cue;
        final long expires;
        final Map<UUID, Watch> witnesses = new LinkedHashMap<>();
        Vec3 previousPosition;
        Attack(Entity entity, UUID event, String cue, long expires) {
            this.entity = entity; this.event = event; this.cue = cue; this.expires = expires;
            previousPosition = entity.position();
        }
    }

    private static final class Watch {
        final Mob observer;
        final UUID opponent;
        final Observation.Point lastKnownSource;
        final AABB witnessedBody;
        Action attempted;
        long attemptedAt = -1;
        Vec3 movementStart;
        boolean resolved, damaged, blocked;
        Watch(Mob observer, UUID opponent, Observation.Point lastKnownSource) {
            this.observer = observer; this.opponent = opponent; this.lastKnownSource = lastKnownSource;
            witnessedBody = observer.getBoundingBox();
        }
    }

    private NativeAttackOutcomes() {}

    private static long now(ServerLevel level) { return level.getServer().overworld().getGameTime(); }
    private static State world(ServerLevel level) {
        return WORLDS.computeIfAbsent(level.getServer(), ignored -> new State());
    }

    /** The runtime calls this only for a genuinely seen source threatening this creature. */
    public static void noticed(Mob observer, Entity attack, UUID attackEvent, UUID knownOpponent,
                               String cue, long expires) {
        if (!(observer.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || attack == null || attack.level() != level || attackEvent == null || knownOpponent == null
                || !MonsterIntelligenceRuntime.canSee(observer, attack)) return;
        long tick = now(level);
        if (expires < tick || expires > tick + 2400) return;
        Observation.validateCue(cue);
        var brain = MonsterIntelligenceRuntime.mind(observer).orElse(null);
        if (brain == null) return;
        var state = world(level);
        var tracked = state.attacks.get(attack.getUUID());
        if (tracked == null) {
            if (state.attacks.size() >= MAX_ATTACKS || state.events.containsKey(attackEvent)) return;
            tracked = new Attack(attack, attackEvent, cue, expires);
            state.attacks.put(attack.getUUID(), tracked);
            state.events.put(attackEvent, attack.getUUID());
        }
        if (tracked.entity != attack || !tracked.event.equals(attackEvent) || !tracked.cue.equals(cue)
                || tracked.witnesses.size() >= MAX_WITNESSES || tracked.witnesses.containsKey(observer.getUUID())) return;
        // Never read an unseen caster's current position when resolving its attack later.
        var remembered = brain.target(knownOpponent, tick, MonsterIntelligenceRuntime.settings(level))
                .map(memory -> memory.position()).orElse(point(attack.position()));
        tracked.witnesses.put(observer.getUUID(), new Watch(observer, knownOpponent, remembered));
    }

    /** A supported defense was actually issued, not merely scored as a possible action. */
    public static void attempted(Mob observer, UUID attackEvent, Action action) {
        if (!(observer.level() instanceof ServerLevel level) || !defense(action)) return;
        var state = WORLDS.get(level.getServer());
        if (state == null) return;
        var tracked = state.attacks.get(state.events.get(attackEvent));
        var watch = tracked == null ? null : tracked.witnesses.get(observer.getUUID());
        if (watch == null || watch.observer != observer || watch.resolved) return;
        watch.attempted = action; watch.attemptedAt = now(level); watch.movementStart = null;
    }

    /** Called only after a reachable native path was successfully installed. */
    public static void movementStarted(Mob observer) {
        if (!(observer.level() instanceof ServerLevel level)) return;
        var state = WORLDS.get(level.getServer());
        if (state == null) return;
        long tick = now(level);
        for (var tracked : state.attacks.values()) {
            var watch = tracked.witnesses.get(observer.getUUID());
            if (watch != null && watch.observer == observer && !watch.resolved
                    && watch.attempted != null && watch.attempted != Action.BLOCK
                    && watch.attemptedAt >= tick - 16 && watch.movementStart == null) {
                watch.movementStart = observer.position();
            }
        }
    }

    /** Preserves the native hit call while attributing its synchronous final damage event to its real source. */
    public static void withDamageSource(Entity attack, Runnable actualNativeHit) {
        Entity previous = CURRENT_ATTACK.get();
        boolean scoped = attack != null && attack.level() instanceof ServerLevel level
                && level.getServer().isSameThread()
                && (attack instanceof PowerConstructEntity || attack instanceof Projectile);
        if (scoped) CURRENT_ATTACK.set(attack);
        try { actualNativeHit.run(); }
        finally {
            if (scoped) {
                if (previous == null) CURRENT_ATTACK.remove(); else CURRENT_ATTACK.set(previous);
            }
        }
    }

    /** Only immutable, final native damage/block values are accepted as an outcome. */
    public static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Mob observer) || !(observer.level() instanceof ServerLevel level)
                || !MonsterIntelligenceRuntime.supported(observer)
                || event.getNewDamage() <= 0 && event.getBlockedDamage() <= 0
                || MonsterIntelligenceRuntime.mind(observer).isEmpty()) return;
        Entity direct = event.getSource().getDirectEntity();
        Entity caster = event.getSource().getEntity();
        if (caster == null) caster = direct;
        if (caster == null || caster.level() != level) return;
        Entity attack = direct;
        Entity scoped = CURRENT_ATTACK.get();
        if (scoped instanceof PowerConstructEntity construct && caster instanceof LivingEntity living
                && construct.level() == level && construct.ownedBy(living)) attack = scoped;
        else if (scoped instanceof Projectile projectile && projectile.level() == level
                && projectile.getOwner() == caster) attack = scoped;

        var state = world(level);
        var tracked = attack == null ? null : state.attacks.get(attack.getUUID());
        var watch = tracked == null ? null : tracked.witnesses.get(observer.getUUID());
        if (watch != null && (watch.observer != observer || watch.damaged
                || watch.blocked && event.getNewDamage() <= 0)) return;
        long tick = now(level);
        boolean visibleCaster = MonsterIntelligenceRuntime.canSee(observer, caster);
        UUID opponent = visibleCaster ? MonsterIntelligenceRuntime.observedIdentity(caster)
                : watch == null ? null : watch.opponent;
        Observation.Point location = visibleCaster ? point(caster.position())
                : watch == null ? point(observer.position()) : watch.lastKnownSource;
        String cue = tracked != null ? tracked.cue : attack instanceof PowerConstructEntity construct
                ? construct.sourceAbility() : attack instanceof Projectile
                ? BuiltInRegistries.ENTITY_TYPE.getKey(attack.getType()).toString() : event.getSource().getMsgId();
        if (cue == null || cue.isBlank()) cue = "native_damage";
        try { Observation.validateCue(cue); }
        catch (IllegalArgumentException invalidExternalCue) { cue = "native_damage"; }

        // An unlocated impact carries personal experience only. Even a scoped
        // projectile cannot disclose its hidden owner's UUID to this creature.
        Observation.Outcome outcome = event.getNewDamage() > 0
                ? opponent != null && watch != null && defense(watch.attempted)
                    ? Observation.Outcome.FAILED_COUNTER : Observation.Outcome.HIT
                : Observation.Outcome.BLOCKED;
        if (opponent == null && outcome != Observation.Outcome.HIT) return;
        UUID receipt;
        if (attack instanceof PowerConstructEntity || attack instanceof Projectile) {
            // A returning projectile can disprove an earlier successful pass.
            // One later factual impact must revise that belief even if a dodge
            // was already recorded; repeated impact callbacks still deduplicate.
            receipt = outcomeId(attack.getUUID(), MonsterIntelligenceRuntime.identity(observer), cue,
                    event.getNewDamage() > 0 ? "impact" : "block");
        } else {
            var existing = state.damageReceipts.get(event);
            if (existing == null) {
                state.damageReceipts.entrySet().removeIf(entry -> entry.getValue().tick() < tick - 2);
                if (state.damageReceipts.size() >= MAX_DAMAGE_RECEIPTS) return;
                existing = new Receipt(UUID.randomUUID(), tick);
                state.damageReceipts.put(event, existing);
            }
            receipt = existing.id();
        }
        if (watch != null) {
            watch.resolved = true;
            watch.damaged |= event.getNewDamage() > 0;
            watch.blocked |= event.getBlockedDamage() > 0;
        }
        MonsterIntelligenceRuntime.record(observer, new Observation(receipt, opponent,
                MonsterIntelligenceRuntime.identity(observer), cue, Observation.Sense.DAMAGE,
                outcome, tick, location, opponent == null ? .45 : .95), tick);
    }

    /** Call after the actual first beam hit loop, with its real clipped segment and hit radius. */
    public static void beamResolved(Entity attack, LivingEntity caster, Vec3 origin, Vec3 actualClippedEnd,
                                    double actualHitRadius) {
        if (!(attack instanceof PowerConstructEntity construct) || !construct.beam()) return;
        resolvePassage(attack, caster, origin, actualClippedEnd, actualHitRadius);
    }

    /** A committed projectile segment must actually cross the previously occupied body. */
    public static void projectileAdvanced(Entity attack, LivingEntity caster, Vec3 from, Vec3 actualCommittedEnd,
                                          double actualHitRadius) {
        if (!(attack instanceof Projectile) && !(attack instanceof PowerConstructEntity construct && construct.flying())) return;
        resolvePassage(attack, caster, from, actualCommittedEnd, actualHitRadius);
    }

    private static void resolvePassage(Entity attack, LivingEntity caster, Vec3 from, Vec3 to, double radius) {
        if (!(attack.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || attack.isRemoved() || !attack.isAlive() || caster == null || caster.level() != level
                || !finite(from) || !finite(to) || !Double.isFinite(radius) || radius <= 0 || radius > 64) return;
        var state = WORLDS.get(level.getServer());
        var tracked = state == null ? null : state.attacks.get(attack.getUUID());
        if (tracked == null || tracked.entity != attack || now(level) > tracked.expires) return;
        for (var watch : tracked.witnesses.values()) {
            Mob observer = watch.observer;
            if (watch.resolved || !observer.isAlive() || observer.isRemoved() || observer.level() != level
                    || !eligible(attack, caster, observer) || watch.attemptedAt < 0 || watch.movementStart == null
                    || MonsterIntelligenceRuntime.mind(observer).isEmpty()
                    || watch.attempted == Action.BLOCK || PowerOperations.movementControlled(observer)
                    || observer.position().distanceToSqr(watch.movementStart) < .0625
                    || watch.witnessedBody.inflate(radius).clip(from, to).isEmpty()
                    || observer.getBoundingBox().inflate(radius).clip(from, to).isPresent()) continue;
            // A genuine attack passed the old occupied body after successful
            // navigation moved it away. Absence of damage alone proves nothing.
            watch.resolved = true;
            long tick = now(level);
            MonsterIntelligenceRuntime.record(observer, new Observation(
                    outcomeId(attack.getUUID(), MonsterIntelligenceRuntime.identity(observer), tracked.cue, "evaded"),
                    watch.opponent, MonsterIntelligenceRuntime.identity(observer), tracked.cue,
                    Observation.Sense.VISUAL, Observation.Outcome.DODGED, tick, watch.lastKnownSource, .85), tick);
        }
    }

    private static boolean eligible(Entity attack, LivingEntity caster, Mob observer) {
        if (observer == caster || observer.isSpectator()) return false;
        return attack instanceof PowerConstructEntity ? NativeHunterAccess.isValidTarget(caster, observer)
                : observer.canBeHitByProjectile();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var state = WORLDS.get(event.getServer());
        if (state == null || event.getServer().overworld() == null) return;
        long tick = event.getServer().overworld().getGameTime();
        for (var tracked : new ArrayList<>(state.attacks.values())) {
            Entity attack = tracked.entity;
            if (attack.isRemoved() || !attack.isAlive() || tracked.expires < tick) {
                state.attacks.remove(attack.getUUID()); state.events.remove(tracked.event); continue;
            }
            tracked.witnesses.entrySet().removeIf(entry -> entry.getValue().observer.isRemoved()
                    || entry.getValue().observer.level() != attack.level());
            if (attack instanceof Projectile projectile && projectile.getOwner() instanceof LivingEntity caster) {
                Vec3 current = attack.position();
                // Native arrows can remain embedded. A stationary or implausibly
                // discontinuous position does not become a traveled attack lane.
                double distance = current.distanceToSqr(tracked.previousPosition);
                double maximum = Math.max(8, attack.getDeltaMovement().length() * 2 + 1);
                if (distance > .000001 && distance <= maximum * maximum) {
                    projectileAdvanced(attack, caster, tracked.previousPosition, current,
                            Math.max(.15, attack.getBbWidth() / 2.0));
                }
                tracked.previousPosition = current;
            }
        }
        state.damageReceipts.entrySet().removeIf(entry -> entry.getValue().tick() < tick - 2);
    }

    @SubscribeEvent
    public static void removed(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var state = WORLDS.get(level.getServer());
        if (state == null) return;
        var attack = state.attacks.remove(event.getEntity().getUUID());
        if (attack != null) state.events.remove(attack.event);
        for (var tracked : state.attacks.values()) tracked.witnesses.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { WORLDS.remove(event.getServer()); CURRENT_ATTACK.remove(); }

    private static boolean defense(Action action) {
        return action == Action.DODGE || action == Action.TAKE_COVER || action == Action.RETREAT || action == Action.BLOCK;
    }
    private static boolean finite(Vec3 point) {
        return point != null && Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }
    private static Observation.Point point(Vec3 vector) { return new Observation.Point(vector.x, vector.y, vector.z); }
    private static UUID outcomeId(UUID source, UUID observer, String cue, String evidence) {
        return UUID.nameUUIDFromBytes(("native_resolved:" + source + ":" + observer + ":" + cue + ":" + evidence)
                .getBytes(StandardCharsets.UTF_8));
    }
}
