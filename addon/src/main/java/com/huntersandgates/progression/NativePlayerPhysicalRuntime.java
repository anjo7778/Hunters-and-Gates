package com.huntersandgates.progression;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.EvolutionCombatMath;
import com.huntersandgates.society.EvolutionCombatScaling;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Original attributes and a synchronous original-hit witness; no persistent stat or health owner. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativePlayerPhysicalRuntime {
    private static final ThreadLocal<Attack> ATTACK = new ThreadLocal<>();
    private static final ThreadLocal<Hit> HIT = new ThreadLocal<>();
    private static final Map<ServerPlayer, Long> LAST_NOTICE = new WeakHashMap<>();
    private static final String UNSUPPORTED = "Physical continuation is unavailable for a native attribute or strike "
            + "that cannot be represented safely. Native combat and saved stats retain their original behavior.";

    private static final class Attack {
        final Attack parent;
        final ServerPlayer actor;
        final Entity primary;
        final long policyRevision;
        DamageSource source;
        NativePlayerPhysicalMath.Projection attribute;
        float cooledAttribute, attackStrength, sweepingRatio;
        float criticalMultiplier = 1;
        boolean attributeSeen, baseSeen, cooldownSeen, criticalSeen, sweepSeen, primaryUsed, invalid, unsupported, closed;
        Attack(Attack parent, ServerPlayer actor, Entity primary, long policyRevision) {
            this.parent = parent; this.actor = actor; this.primary = primary; this.policyRevision = policyRevision;
        }
    }

    private static final class Hit {
        final Attack attack;
        final LivingEntity target;
        final DamageSource source;
        final double outputLog2;
        DamageContainer container;
        boolean consumed, closed;
        Hit(Attack attack, LivingEntity target, DamageSource source, double outputLog2) {
            this.attack = attack; this.target = target; this.source = source; this.outputLog2 = outputLog2;
        }
    }

    @SubscribeEvent public static void started(ServerStartedEvent event) {
        EvolutionCombatScaling.registerContextResolver(event.getServer(), "huntersgates:player_physical",
                NativePlayerPhysicalRuntime::resolve);
    }

    /** Called only around the complete exact original Player.attack method. */
    public static void originalAttack(Player player, Entity primary, Runnable original) {
        Attack previous = ATTACK.get();
        ServerPlayer admitted = null;
        long revision = -1;
        if (player instanceof ServerPlayer actor) {
            // Entry itself is an observation. A rejected native nested attack
            // may return before creating any damage container or Pre event.
            if (!canonical(actor) || !NativeHunterAccess.isAwakened(actor)) {
                invalidateObservedActor(actor);
            } else {
                var policy = EvolutionPolicyServer.snapshot(actor.server);
                if (!policy.healthy() || !policy.policy().playerPhysical()) {
                    invalidateObservedActor(actor);
                } else if (primary instanceof LivingEntity target && target != actor && target.level() == actor.level()
                        && target.isAlive() && !target.isRemoved()) {
                    admitted = actor; revision = policy.policy().revision();
                }
            }
        }
        // Retain the synchronous invocation chain even for an unqualified
        // nested call. An invalid session observed there must also retire a
        // suspended earlier call for that exact actor, not revive it on return.
        Attack next = new Attack(previous, admitted, primary, revision);
        ATTACK.set(next);
        try { original.run(); }
        finally {
            next.closed = true;
            if (next.unsupported && next.actor != null) report(next.actor);
            if (previous == null) ATTACK.remove(); else ATTACK.set(previous);
        }
    }

    /** The exact original attack-attribute read has already completed its native modifiers and clamp. */
    public static void attackAttribute(Player player, Holder<Attribute> type, double returnedValue) {
        var current = current(player); if (current == null) return;
        if (current.attributeSeen || !type.equals(Attributes.ATTACK_DAMAGE)) { current.invalid = true; return; }
        current.attributeSeen = true;
        current.attribute = observed(current.actor, Attributes.ATTACK_DAMAGE, returnedValue);
        if (!current.attribute.supported()) { current.invalid = true; current.unsupported = true; }
    }

    public static void attackStrength(Player player, float value) {
        var current = current(player); if (current == null) return;
        if (current.cooldownSeen || !Float.isFinite(value) || value < 0 || value > 1) current.invalid = true;
        if (!Float.isFinite(value) || value < 0 || value > 1) current.unsupported = true;
        current.cooldownSeen = true; current.attackStrength = value;
    }

    /** The native item callback receives the cooled attribute component before adding its own bonus. */
    public static void beforeItemBonus(Player player, Entity primary, DamageSource source, float cooledAttribute) {
        var current = current(player); if (current == null) return;
        if (current.baseSeen || primary != current.primary || !originalSource(current.actor, source)
                || !Float.isFinite(cooledAttribute) || cooledAttribute < 0) current.invalid = true;
        if (!Float.isFinite(cooledAttribute) || cooledAttribute < 0) current.unsupported = true;
        current.baseSeen = true; current.source = source; current.cooledAttribute = cooledAttribute;
    }

    /** Observe the one multiplier actually returned to the original critical-hit branch. */
    public static void criticalMultiplier(Player player, float multiplier) {
        var current = current(player); if (current == null) return;
        if (current.criticalSeen || !Float.isFinite(multiplier) || multiplier < 0) current.invalid = true;
        if (!Float.isFinite(multiplier) || multiplier < 0) current.unsupported = true;
        current.criticalSeen = true; current.criticalMultiplier = multiplier;
    }

    public static void sweepingRatio(Player player, Holder<Attribute> type, double value) {
        var current = current(player); if (current == null) return;
        float projected = (float) value;
        if (current.sweepSeen || !type.equals(Attributes.SWEEPING_DAMAGE_RATIO)
                || !Double.isFinite(value) || !Float.isFinite(projected) || projected < 0) current.invalid = true;
        if (!Double.isFinite(value) || !Float.isFinite(projected) || projected < 0) current.unsupported = true;
        current.sweepSeen = true; current.sweepingRatio = projected;
    }

    public static boolean originalPrimaryHit(Player player, Entity target, DamageSource source,
                                             float amount, BooleanSupplier original) {
        var current = current(player);
        boolean available = ready(current) && !current.primaryUsed && target == current.primary && source == current.source;
        if (current != null) current.primaryUsed = true;
        var projection = available ? NativePlayerPhysicalMath.physicalOutput(amount,
                NativePlayerPhysicalMath.primaryPart(current.cooledAttribute, current.criticalMultiplier),
                current.attribute.excessLog2()) : NativePlayerPhysicalMath.Projection.IDENTITY;
        return originalHit(current, available, target, source, projection, original);
    }

    public static boolean originalSweepHit(Player player, LivingEntity target, DamageSource source,
                                           float amount, BooleanSupplier original) {
        var current = current(player);
        boolean available = ready(current) && current.primaryUsed && current.sweepSeen && target != current.primary
                && target != current.actor && source == current.source;
        var projection = available ? NativePlayerPhysicalMath.physicalOutput(amount,
                NativePlayerPhysicalMath.sweepPart(current.cooledAttribute, current.criticalMultiplier,
                        current.sweepingRatio, current.attackStrength), current.attribute.excessLog2())
                : NativePlayerPhysicalMath.Projection.IDENTITY;
        return originalHit(current, available, target, source, projection, original);
    }

    private static boolean originalHit(Attack attack, boolean available, Entity target, DamageSource source,
                                       NativePlayerPhysicalMath.Projection projection, BooleanSupplier original) {
        Hit previous = HIT.get();
        Hit next = available && projection.supported() && projection.excessLog2() > 0 && target instanceof LivingEntity living
                ? new Hit(attack, living, source, projection.excessLog2()) : null;
        if (available && !projection.supported()) report(attack.actor);
        // A nested unsupported/foreign strike cannot inherit its caller's witness.
        HIT.set(next);
        try { return original.getAsBoolean(); }
        finally {
            if (next != null) next.closed = true;
            if (previous == null) HIT.remove(); else HIT.set(previous);
        }
    }

    /**
     * Observe the real container before the original incoming-damage callback
     * can dispatch listeners. A nested extra hit gets another native container
     * and cannot replace this binding, even if it reuses the source object.
     */
    public static void incomingNativeContainer(LivingEntity target, DamageContainer container) {
        var hit = HIT.get();
        if (hit == null || container == null || hit.closed || hit.container != null || hit.target != target
                || hit.source != container.getSource() || !ready(hit.attack)) return;
        hit.container = container;
    }

    private static EvolutionCombatMath.Scale resolve(LivingEntity entity, LivingDamageEvent.Pre event) {
        if (!(entity instanceof ServerPlayer actor)) return null;
        if (!canonical(actor) || !NativeHunterAccess.isAwakened(actor)
                || !EvolutionPolicyServer.playerPhysicalEnabled(actor.server)) {
            invalidateObservedActor(actor); return null;
        }
        var health = observed(actor, Attributes.MAX_HEALTH, Double.NaN);
        if (!Float.isFinite(actor.getHealth())) health = NativePlayerPhysicalMath.Projection.UNSUPPORTED;
        if (!health.supported()) report(actor);
        double output = 0;
        var hit = HIT.get();
        if (hit != null && !hit.closed && !hit.consumed && hit.attack.actor == actor && ready(hit.attack)
                && hit.target == event.getEntity() && hit.source == event.getSource()
                && hit.container != null && hit.container == event.getContainer()) {
            hit.consumed = true; output = hit.outputLog2;
        }
        return new EvolutionCombatMath.Scale(output, health.supported() ? health.excessLog2() : 0);
    }

    private static void invalidateObservedActor(ServerPlayer actor) {
        if (actor == null) return;
        NativePhysicalObservations.invalidActor(actor);
        for (var scope = ATTACK.get(); scope != null; scope = scope.parent)
            if (scope.actor == actor && !scope.closed) scope.invalid = true;
        var hit = HIT.get();
        if (hit != null && hit.attack.actor == actor) hit.closed = true;
    }

    private static Attack current(Player player) {
        var current = ATTACK.get();
        return current != null && current.actor != null && current.actor == player && !current.closed ? current : null;
    }

    private static boolean ready(Attack current) {
        if (current == null || ATTACK.get() != current || current.closed || current.invalid || !current.attributeSeen || !current.baseSeen
                || !current.cooldownSeen || current.attribute == null || !current.attribute.supported()) return false;
        if (!canonical(current.actor) || !NativeHunterAccess.isAwakened(current.actor)) {
            invalidateObservedActor(current.actor); return false;
        }
        if (!originalSource(current.actor, current.source)) {
            current.invalid = true; return false;
        }
        var policy = EvolutionPolicyServer.snapshot(current.actor.server);
        if (!policy.healthy() || !policy.policy().playerPhysical() || policy.policy().revision() != current.policyRevision) {
            invalidateObservedActor(current.actor); return false;
        }
        return true;
    }

    private static boolean originalSource(ServerPlayer actor, DamageSource source) {
        // Epic Fight also delegates to Player.attack, but replaces this source
        // with its own subclass and later applies a separate damage calculator.
        // This first slice admits only the unchanged ordinary native source.
        return source != null && source.getClass() == DamageSource.class && source.is(DamageTypes.PLAYER_ATTACK)
                && source.getEntity() == actor && source.getDirectEntity() == actor;
    }

    private static NativePlayerPhysicalMath.Projection observed(ServerPlayer player, Holder<Attribute> type,
                                                                 double expectedValue) {
        var attribute = player.getAttribute(type);
        if (attribute == null || !((Object) attribute instanceof NativeAttributeProjection observation))
            return NativePlayerPhysicalMath.Projection.UNSUPPORTED;
        double value = attribute.getValue(); // Original cache/calculation; no attribute is changed.
        var sample = observation.hg$physicalProjection();
        if (sample == null || Double.doubleToRawLongBits(value) != Double.doubleToRawLongBits(sample.sanitized())
                || !Double.isNaN(expectedValue) && Double.doubleToRawLongBits(value) != Double.doubleToRawLongBits(expectedValue))
            return NativePlayerPhysicalMath.Projection.UNSUPPORTED;
        return NativePlayerPhysicalMath.attribute(sample.unsanitized(), sample.sanitized());
    }

    public static int reportStatus(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || !canonical(player)) {
            source.sendFailure(Component.literal("Inspect physical continuation as the current player.")); return 0;
        }
        source.sendSuccess(() -> Component.literal(status(player)), false); return 1;
    }

    /** Read only; current native stats and resources remain with their original owner. */
    public static String status(ServerPlayer player) {
        if (!canonical(player) || !NativeHunterAccess.isAwakened(player))
            return "Physical continuation requires the current awakened Hunter.";
        if (!EvolutionPolicyServer.playerPhysicalEnabled(player.server)) return "Player physical continuation is disabled.";
        var attack = observed(player, Attributes.ATTACK_DAMAGE, Double.NaN);
        var health = observed(player, Attributes.MAX_HEALTH, Double.NaN);
        if (!attack.supported() || !health.supported() || !Float.isFinite(player.getHealth())) return UNSUPPORTED;
        return "Player physical continuation is enabled. "
                + (health.excessLog2() > 0 ? "Native vitality exceeds its physical health representation. " : "Native vitality fits its physical health representation. ")
                + (attack.excessLog2() > 0 ? "Supported native physical strikes can carry excess physical strength. " : "Original strike strength fits its physical representation. ")
                + "Native skills keep their own admission, damage calculations, and costs.";
    }

    private static void report(ServerPlayer player) {
        if (!canonical(player)) return;
        long now = player.server.overworld().getGameTime();
        synchronized (LAST_NOTICE) {
            Long previous = LAST_NOTICE.get(player);
            if (previous != null && now >= previous && now - previous >= 0 && now - previous < 1_200) return;
            LAST_NOTICE.put(player, now);
        }
        player.sendSystemMessage(Component.literal(UNSUPPORTED));
    }

    private static boolean canonical(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && player.isAlive() && !player.isRemoved();
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        ATTACK.remove(); HIT.remove();
        synchronized (LAST_NOTICE) { LAST_NOTICE.keySet().removeIf(player -> player.getServer() == event.getServer()); }
    }

    private NativePlayerPhysicalRuntime() {}
}
