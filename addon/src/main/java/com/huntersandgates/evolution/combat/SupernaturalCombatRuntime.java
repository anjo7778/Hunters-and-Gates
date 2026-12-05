package com.huntersandgates.evolution.combat;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerProgression;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Uses original paid casts, domains, statuses and attributes; never grants power, XP, or a resource balance. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SupernaturalCombatRuntime {
    public static final String LIMIT_BREAK = "reinforcement_limit_break";
    private static final Set<String> PRESSURE = Set.of("reinforcement_presence", "ki_presence", "soul_manipulation_presence");
    private static final int MAX_TRACKED = 256, RECOVERY_TICKS = 80;
    private record Wound(float damage, long tick) {}
    private record Danger(ServerLevel level, UUID session, LivingEntity enemy, List<Wound> wounds, long tick) {
        float damageAt(long now) {
            return (float) wounds.stream().filter(w -> now >= w.tick() && now - w.tick() <= 100)
                    .mapToDouble(Wound::damage).sum();
        }
    }
    private static final Map<LivingEntity, Danger> DANGER = new IdentityHashMap<>();
    private static final Map<LivingEntity, Recovery> RECOVERY = new IdentityHashMap<>();
    private static final class Recovery {
        final PowerEngine.StepLease lease; final ServerLevel level; final long until, recoverUntil;
        boolean began;
        Recovery(LivingEntity actor, PowerEngine.StepLease lease, long until) {
            this.lease = lease; level = (ServerLevel) actor.level(); this.until = until;
            recoverUntil = until + RECOVERY_TICKS + 1;
        }
    }
    /** Opaque observation of a real prior enemy hit; it grants no cast or effect permission. */
    public static final class BreakOpportunity {
        private final LivingEntity actor;
        private final Danger evidence;
        private BreakOpportunity(LivingEntity actor, Danger evidence) { this.actor = actor; this.evidence = evidence; }
    }
    private SupernaturalCombatRuntime() {}

    public static boolean enabled(LivingEntity actor) {
        return actor != null && actor.level() instanceof ServerLevel level && level.getServer().isSameThread()
                && EvolutionPolicyServer.supernaturalEnabled(level.getServer());
    }
    public static boolean pressure(String id) { return id != null && PRESSURE.contains(id); }
    public static boolean limitBreak(String id) { return LIMIT_BREAK.equals(id); }

    /** Acquisition and casting both use PowerEvolution. Existing skills retain their original gates. */
    public static boolean techniqueAllowed(LivingEntity actor, PowerCatalog.Ability ability) {
        if (ability == null) return false;
        if (ManaConcealmentRuntime.technique(ability.id())) return ability.family().equals("nen") && enabled(actor);
        if (limitBreak(ability.id())) return ability.family().equals("reinforcement") && enabled(actor);
        if (pressure(ability.id())) return ability.id().equals(ability.family() + "_presence") && enabled(actor);
        return true;
    }
    public static boolean paid(LivingEntity actor, PowerEngine.StepLease lease) {
        return enabled(actor) && lease != null && NativeCastCommits.paidLease(actor, lease);
    }

    public static boolean canStartPressure(LivingEntity actor, PowerEngine.StepLease lease) {
        return enabled(actor) && lease != null && pressure(lease.abilityId()) && lease.valid(actor)
                && PowerTargets.hostiles(actor, lease.step().number("radius", 6), 6).stream()
                    .anyMatch(target -> !target.hasEffect(MobEffects.WEAKNESS) && pressureCandidate(actor, target, lease));
    }

    /** An aware, actively hostile, weaker opponent may be disrupted; nobody is automatically stunned. */
    public static boolean pressureTarget(LivingEntity actor, LivingEntity target, PowerEngine.StepLease lease) {
        return paid(actor, lease) && PowerRuntime.ownsTimedLease(actor, lease) && pressureCandidate(actor, target, lease);
    }
    private static boolean pressureCandidate(LivingEntity actor, LivingEntity target, PowerEngine.StepLease lease) {
        var ability = PowerCatalog.get().abilities().get(lease.abilityId());
        if (ability == null || !pressure(ability.id()) || !enabled(actor) || !lease.valid(actor)
                || PowerProgression.effective(actor, ability.family()).ordinal() < PowerMastery.EXPERT.ordinal()
                || target == null || !target.isAlive() || target.level() != actor.level()
                || actor.isInvisible() || target.isInvisible() || actor.hasEffect(MobEffects.INVISIBILITY) || target.hasEffect(MobEffects.INVISIBILITY)
                || !NativeHunterAccess.isValidTarget(actor, target) || PowerTargets.ally(actor, target)
                || !PowerCombat.hasLoadedLineOfSight(actor, target) || !PowerCombat.hasLoadedLineOfSight(target, actor)
                || target.distanceToSqr(actor) > Math.pow(lease.step().number("radius", 6), 2)
                || !activelyHostile(actor, target)) return false;
        double resolve = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE) == null ? 0
                : Math.max(0, Math.min(1, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
        int allies = Math.max(0, PowerTargets.allies(target, 6).size() - 1);
        return SupernaturalCombatRules.pressureOvercomes(physicalStrength(actor), physicalStrength(target), resolve, allies);
    }

    /** Only the overlap of real opposing paid Fire and Ice domains is attenuated. */
    public static double domainFraction(LivingEntity actor, LivingEntity target, PowerEngine.StepLease lease) {
        if (pressure(lease.abilityId())) return pressureTarget(actor, target, lease) ? 1 : 0;
        if (!paid(actor, lease)) return 1;
        var ability = PowerCatalog.get().abilities().get(lease.abilityId());
        if (ability == null || !Set.of("fire", "ice").contains(ability.family()) || lease.step().number("damage", 0) <= 0) return 1;
        double own = domainStrength(actor, lease), opposition = 0;
        for (var other : PowerRuntime.domainsNear(actor)) {
            var origin = PowerCatalog.get().abilities().get(other.lease().abilityId());
            if (origin == null || other.lease().step().number("damage", 0) <= 0
                    || !SupernaturalCombatRules.opposingDomains(ability.family(), origin.family())
                    || other.actor() == actor || !paid(other.actor(), other.lease())
                    || !NativeHunterAccess.isValidTarget(actor, other.actor())
                    || !NativeHunterAccess.isValidTarget(other.actor(), actor)
                    || !PowerCombat.hasLoadedLineOfSight(actor, other.actor())
                    || !PowerCombat.hasLoadedLineOfSight(other.actor(), target)
                    || target.distanceToSqr(other.actor()) > other.radius() * other.radius()) continue;
            opposition = Math.max(opposition, domainStrength(other.actor(), other.lease()));
        }
        return SupernaturalCombatRules.domainRemainder(own, opposition);
    }
    private static double domainStrength(LivingEntity actor, PowerEngine.StepLease lease) {
        var ability = PowerCatalog.get().abilities().get(lease.abilityId());
        int mastery = ability == null ? 0 : PowerProgression.effective(actor, ability.family()).ordinal();
        return Math.max(1, PowerEngine.damage(actor, Math.max(1, lease.step().number("damage", 1)))) * (1 + mastery * .1);
    }

    public static BreakOpportunity breakOpportunity(LivingEntity actor) {
        Danger evidence = DANGER.get(actor);
        return breakEligible(actor, evidence) ? new BreakOpportunity(actor, evidence) : null;
    }
    private static boolean breakEligible(LivingEntity actor, Danger evidence) {
        if (!enabled(actor) || evidence == null || !actor.isAlive() || actor.isRemoved()
                || actor.level() != evidence.level() || !PowerCombat.isCurrentSession(actor, evidence.session())
                || !evidence.enemy().isAlive() || !NativeHunterAccess.isValidTarget(actor, evidence.enemy())
                || PowerTargets.ally(actor, evidence.enemy()) || !PowerCombat.hasLoadedLineOfSight(actor, evidence.enemy())
                || actor.distanceToSqr(evidence.enemy()) > 32 * 32 || actor.getMaxHealth() <= 0) return false;
        return SupernaturalCombatRules.limitBreak(actor.getHealth() / actor.getMaxHealth(), evidence.damageAt(actor.level().getGameTime()) / actor.getMaxHealth(),
                actor.level().getGameTime() - evidence.tick(), PowerProgression.earned(actor, "reinforcement").ordinal(), RECOVERY.containsKey(actor));
    }

    /** Called by the original runtime after its real native payment, before applying its own timed buff. */
    public static boolean consumeBreak(LivingEntity actor, BreakOpportunity opportunity,
                                       PowerEngine.StepLease lease, NativeCastCommits.Receipt receipt) {
        if (opportunity == null || opportunity.actor != actor || DANGER.get(actor) != opportunity.evidence
                || !breakEligible(actor, opportunity.evidence) || !limitBreak(lease.abilityId()) || !paid(actor, lease)
                || receipt == null || !receipt.eventId().equals(lease.nativeCastIdentity()) || receipt.paidAmount() < 1
                || receipt.borrowed() || RECOVERY.size() >= MAX_TRACKED) return false;
        DANGER.remove(actor);
        return true;
    }
    public static void breakStarted(LivingEntity actor, PowerEngine.StepLease lease) {
        if (!limitBreak(lease.abilityId()) || !paid(actor, lease) || !PowerRuntime.ownsTimedLease(actor, lease)
                || RECOVERY.containsKey(actor) || RECOVERY.size() >= MAX_TRACKED) return;
        long now = actor.level().getGameTime(), duration = lease.step().integer("duration_ticks", 80);
        if (now > Long.MAX_VALUE - duration - RECOVERY_TICKS - 1) return;
        RECOVERY.put(actor, new Recovery(actor, lease, now + duration));
    }
    public static boolean ownsRecovery(LivingEntity actor, PowerEngine.StepLease lease) {
        var state = RECOVERY.get(actor);
        return state != null && state.lease == lease && state.began && enabled(actor) && actor.level() == state.level
                && actor.level().getGameTime() < state.recoverUntil && paid(actor, lease);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void injured(LivingDamageEvent.Post event) {
        LivingEntity actor = event.getEntity();
        if (!enabled(actor) || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || !(event.getSource().getEntity() instanceof LivingEntity enemy) || enemy == actor
                || !PowerProgression.owns(actor, "reinforcement") || RECOVERY.containsKey(actor)
                || !NativeHunterAccess.isValidTarget(actor, enemy) || PowerTargets.ally(actor, enemy)
                || !activelyHostile(actor, enemy) || !PowerCombat.hasLoadedLineOfSight(actor, enemy)) return;
        if (!DANGER.containsKey(actor) && DANGER.size() >= MAX_TRACKED) return;
        long now = actor.level().getGameTime(); var previous = DANGER.get(actor);
        var wounds = new java.util.ArrayList<Wound>();
        if (previous != null && previous.level() == actor.level() && now >= previous.tick() && now - previous.tick() <= 100
                && PowerCombat.isCurrentSession(actor, previous.session()))
            previous.wounds().stream().filter(w -> now >= w.tick() && now - w.tick() <= 100).forEach(wounds::add);
        float actual = Math.min(actor.getMaxHealth() * 2, event.getNewDamage());
        if (!wounds.isEmpty() && wounds.getLast().tick() == now) actual += wounds.removeLast().damage();
        if (wounds.size() >= 32) wounds.removeFirst();
        wounds.add(new Wound(Math.min(actor.getMaxHealth() * 2, actual), now));
        DANGER.put(actor, new Danger((ServerLevel) actor.level(), PowerCombat.castSession(actor), enemy,
                List.copyOf(wounds), now));
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        DANGER.entrySet().removeIf(entry -> entry.getKey().getServer() == server &&
                (!enabled(entry.getKey()) || !entry.getKey().isAlive() || entry.getKey().isRemoved()
                        || entry.getKey().level() != entry.getValue().level()
                        || entry.getKey().level().getGameTime() - entry.getValue().tick() > 100
                        || !PowerCombat.isCurrentSession(entry.getKey(), entry.getValue().session())));
        for (var entry : List.copyOf(RECOVERY.entrySet())) {
            LivingEntity actor = entry.getKey(); Recovery state = entry.getValue();
            if (actor.getServer() != server) continue;
            long now = actor.level().getGameTime();
            if (!enabled(actor) || !actor.isAlive() || actor.isRemoved() || actor.level() != state.level
                    || !paid(actor, state.lease) || now >= state.recoverUntil
                    || now < state.until && !PowerRuntime.ownsTimedLease(actor, state.lease)) {
                RECOVERY.remove(actor); PowerRuntime.releaseStatuses(actor, state.lease); continue;
            }
            // One full tick follows natural expiry, so the original timed owner
            // has settled its own statuses before this separate recovery phase.
            if (now > state.until && !state.began) {
                state.began = true;
                // Existing native status ownership preserves external effects and
                // vetoes. Four seconds of recovery accompany the original paid
                // two-minute cooldown; neither awards progression.
                PowerRuntime.applyStatus(actor, actor, new MobEffectInstance(MobEffects.WEAKNESS, RECOVERY_TICKS, 1), state.lease);
            }
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        DANGER.entrySet().removeIf(entry -> entry.getKey().getServer() == event.getServer());
        RECOVERY.entrySet().removeIf(entry -> entry.getKey().getServer() == event.getServer());
    }

    private static boolean activelyHostile(LivingEntity actor, LivingEntity other) {
        if (other instanceof Mob mob && mob.getTarget() == actor) return true;
        if (actor instanceof Mob mob && mob.getTarget() == other) return true;
        return actor.getLastHurtByMob() == other && actor.tickCount - actor.getLastHurtByMobTimestamp() >= 0
                && actor.tickCount - actor.getLastHurtByMobTimestamp() <= 100
                || other.getLastHurtByMob() == actor && other.tickCount - other.getLastHurtByMobTimestamp() >= 0
                && other.tickCount - other.getLastHurtByMobTimestamp() <= 100;
    }
    private static double physicalStrength(LivingEntity actor) {
        double attack = actor.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 1 : actor.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double armor = actor.getAttribute(Attributes.ARMOR) == null ? 0 : actor.getAttributeValue(Attributes.ARMOR);
        double value = actor.getMaxHealth() + Math.max(0, attack) * 5 + Math.max(0, armor) * 3;
        return Double.isFinite(value) ? Math.max(1, Math.min(1_000_000, value)) : 0;
    }
}
