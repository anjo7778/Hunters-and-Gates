package com.huntersandgates.society;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Scoped native HP-write observations. Missing saved health never creates a hostile-wound budget. */
public final class NativeDivineHealthEvidence {
    private static final double MAX_WOUND = 8, MAX_HEAL = 2;
    private static final long WOUND_TICKS = 1_200;
    private record Wound(UUID event, long tick, double remaining) {}
    private static final class State {
        final Map<LivingEntity, Map<NativeDivineEvolutionRuntime.Attempt, Wound>> wounds = new IdentityHashMap<>();
        final Map<LivingEntity, Healing> healing = new IdentityHashMap<>();
        final Map<LivingEntity, Integer> depth = new IdentityHashMap<>();
    }
    private static final Map<MinecraftServer, State> STATES = new IdentityHashMap<>();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private NativeDivineHealthEvidence() {}

    private static State existing(LivingEntity entity) {
        return entity.level() instanceof ServerLevel level && level.getServer().isSameThread() ? STATES.get(level.getServer()) : null;
    }
    private static boolean live(LivingEntity patient, Wound wound) {
        long now = patient.level().getGameTime();
        return patient.isAlive() && !patient.isRemoved() && wound != null && wound.remaining() > 0
                && now >= wound.tick() && now - wound.tick() <= WOUND_TICKS;
    }

    /** Only the native actuallyHurt write wrappers call this, after cancellation, armor and absorption. */
    public static void nativeDamage(LivingEntity patient, DamageSource source, float before, float after) {
        if (!(patient.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !nativeDamageOwner() || !(source.getEntity() instanceof LivingEntity hostile)
                || !Float.isFinite(before) || !Float.isFinite(after)
                || Float.floatToIntBits(after) != Float.floatToIntBits(patient.getHealth())) return;
        NativeDivineEvolutionRuntime.nativeHpLoss(patient, hostile, before, after);
        if (after <= 0 || before <= after || hostile == patient || hostile.level() != level
                || hostile.isAlliedTo(patient) || patient.isAlliedTo(hostile)
                || !NativeHunterAccess.isValidTarget(patient, hostile)
                || patient.getPersistentData().getBoolean("huntersgates_mastery_farm")
                || hostile.getPersistentData().getBoolean("huntersgates_mastery_farm")) return;
        UUID event = null;
        for (var attempt : NativeDivineEvolutionRuntime.forPatient(patient)) {
            if (attempt.support != null || !attempt.bind(hostile)) continue;
            if (event == null) event = UUID.randomUUID();
            var state = STATES.computeIfAbsent(level.getServer(), ignored -> new State());
            state.wounds.computeIfAbsent(patient, ignored -> new IdentityHashMap<>()).put(attempt,
                    new Wound(event, level.getGameTime(), Math.min(MAX_WOUND, before - after)));
        }
    }

    /** Generic healing consumes evidence; raw decreases invalidate it until a new actual native hit. */
    public static void healthChanged(LivingEntity patient, float before, float after) {
        var state = existing(patient); if (state == null || before == after) return;
        var wounds = state.wounds.get(patient); var healing = state.healing.get(patient);
        if (!Float.isFinite(before) || !Float.isFinite(after) || after < before) {
            state.wounds.remove(patient); if (healing != null) healing.invalid = true; return;
        }
        if (wounds != null) {
            wounds.replaceAll((attempt, wound) -> new Wound(wound.event(), wound.tick(), wound.remaining() - (after - before)));
            wounds.entrySet().removeIf(entry -> entry.getKey().retired || !live(patient, entry.getValue()));
            if (wounds.isEmpty()) state.wounds.remove(patient);
        }
    }

    /** The original Aura owner retains its exact heal call; this wrapper observes only that call's native writes. */
    public static void heal(LivingEntity actor, LivingEntity patient, PowerEngine.StepLease lease, float amount) {
        Healing scope = begin(actor, patient, lease);
        try { patient.heal(amount); }
        finally { if (scope != null) scope.close(); }
    }

    private static Healing begin(LivingEntity actor, LivingEntity patient, PowerEngine.StepLease lease) {
        if (lease == null || !lease.abilityId().equals("divine_energy_2") || lease.step().type() != PowerCatalog.Operator.AURA
                || !lease.valid(actor) || !sourceOwner() || actor.level() != patient.level()
                || !PowerTargets.ally(actor, patient) || actor.distanceToSqr(patient) > 25
                || !com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(actor, patient)) return null;
        var attempt = NativeDivineEvolutionRuntime.forBody(actor); var state = existing(patient);
        if (attempt == null || state == null || attempt.support != null || !attempt.currentEncounter(false)
                || patient != attempt.party.body && patient != attempt.party.player || state.healing.containsKey(patient)
                || attempt.paid(lease) == null) return null;
        var wounds = state.wounds.get(patient); var wound = wounds == null ? null : wounds.get(attempt);
        if (!live(patient, wound)) return null;
        var result = new Healing(state, attempt, patient, lease, wound);
        state.healing.put(patient, result); return result;
    }

    private static final class Healing {
        final State state;
        final NativeDivineEvolutionRuntime.Attempt attempt;
        final LivingEntity patient;
        final PowerEngine.StepLease lease;
        final Wound wound;
        final int expectedDepth;
        final float initialHealth;
        double restored;
        boolean invalid, closed;
        Healing(State state, NativeDivineEvolutionRuntime.Attempt attempt, LivingEntity patient,
                PowerEngine.StepLease lease, Wound wound) {
            this.state = state; this.attempt = attempt; this.patient = patient; this.lease = lease; this.wound = wound;
            initialHealth = patient.getHealth(); expectedDepth = state.depth.getOrDefault(patient, 0) + 1;
        }
        void close() {
            if (closed) return; closed = true;
            if (state.healing.remove(patient) != this || invalid || attempt.retired) return;
            double actual = Math.min(restored, patient.getHealth() - initialHealth);
            if (Double.isFinite(actual) && actual > 0)
                NativeDivineEvolutionRuntime.healed(attempt, lease, patient, wound.event(), wound.remaining(), actual);
        }
    }

    public static boolean enterHeal(LivingEntity patient) {
        var state = existing(patient); if (state == null || !state.healing.containsKey(patient)) return false;
        int depth = state.depth.getOrDefault(patient, 0) + 1; state.depth.put(patient, depth);
        if (depth > 8) state.healing.get(patient).invalid = true;
        return true;
    }
    public static void leaveHeal(LivingEntity patient, boolean tracked) {
        if (!tracked) return; var state = existing(patient); if (state == null) return;
        int depth = state.depth.getOrDefault(patient, 1);
        if (depth <= 1) state.depth.remove(patient); else state.depth.put(patient, depth - 1);
    }
    public static final class Write {
        private final Healing healing;
        private final float before;
        private final double budget;
        private boolean consumed;
        private Write(Healing healing, double budget) { this.healing = healing; this.budget = budget; before = healing.patient.getHealth(); }
    }
    public static Write beforeHealWrite(LivingEntity patient) {
        var state = existing(patient); if (state == null) return null;
        var scope = state.healing.get(patient); var wounds = state.wounds.get(patient);
        var wound = scope == null || wounds == null ? null : wounds.get(scope.attempt);
        return scope == null || scope.invalid || !live(patient, wound) || !scope.wound.event().equals(wound.event())
                || state.depth.getOrDefault(patient, 0) != scope.expectedDepth ? null : new Write(scope, wound.remaining());
    }
    public static void afterHealWrite(Write write) {
        if (write == null || write.consumed) return; write.consumed = true;
        var scope = write.healing;
        if (scope.invalid || scope.closed || scope.state.healing.get(scope.patient) != scope) return;
        double actual = scope.patient.getHealth() - write.before;
        if (Double.isFinite(actual) && actual > 0)
            scope.restored = Math.min(MAX_HEAL, scope.restored + Math.min(write.budget, actual));
    }
    static void retire(NativeDivineEvolutionRuntime.Attempt attempt) {
        var state = STATES.get(attempt.party.level.getServer()); if (state == null) return;
        state.wounds.values().forEach(wounds -> wounds.remove(attempt));
        state.wounds.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        state.healing.values().stream().filter(h -> h.attempt == attempt).forEach(h -> h.invalid = true);
        if (state.wounds.isEmpty() && state.healing.isEmpty() && state.depth.isEmpty()) STATES.remove(attempt.party.level.getServer());
    }
    static void stopped(MinecraftServer server) { STATES.remove(server); }
    private static boolean nativeDamageOwner() {
        return WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(c -> c == NativeDivineHealthEvidence.class).findFirst()
                .map(c -> c == LivingEntity.class || c == Player.class).orElse(false));
    }
    private static boolean sourceOwner() {
        return WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(c -> c == NativeDivineHealthEvidence.class || c == SocietyPowerAccess.class)
                .findFirst().map(c -> c.getName().equals("com.huntersandgates.platform.PowerRuntime")).orElse(false));
    }
}
