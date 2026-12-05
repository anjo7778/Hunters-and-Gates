package com.huntersandgates.tournament;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.society.NativeSparringReceipt;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/**
 * Prospective observations inside the original TRAINING bout. This class never
 * admits a participant, casts a technique, spends fatigue, changes HP or resolves
 * a match. The original producers retain those operations and their failures.
 */
public final class NativeSparringEvidence {
    private static final int MAX_ATTEMPTS = TournamentState.MAX_ACTIVE, MAX_PAYMENTS = 16, MAX_HIT_DEPTH = 16;
    private static final Map<MinecraftServer, Map<UUID, Attempt>> ATTEMPTS = new IdentityHashMap<>();
    private static final ThreadLocal<Hit> HIT = new ThreadLocal<>();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private NativeSparringEvidence() {}

    private record Candidate(HunterEntity body, SocietyHunterProfile profile, NativeGrowthState growth) {}

    private static final class Participant {
        final HunterEntity body;
        final SocietyHunterProfile profile;
        final NativeGrowthState growth;
        final UUID session;
        final PowerPolicyServer.Scope powerScope;
        final Map<UUID, NativeCastCommits.Receipt> paid = new LinkedHashMap<>();
        final Map<String, NativeSparringReceipt.Use> uses = new LinkedHashMap<>();
        NativeCastCommits.Subscription watch;
        long watchUntil;

        Participant(HunterEntity body, SocietyHunterProfile profile, NativeGrowthState growth) {
            this.body = body; this.profile = profile; this.growth = growth;
            session = PowerCombat.castSession(body);
            powerScope = PowerPolicyServer.captureScope(body.getServer(), PowerHolder.nativeHunter(profile.hunterId));
        }

        boolean current(Attempt attempt, boolean requireInitialGrowth) {
            var carrier = (NativeGrowthCarrier) (Object) profile;
            var current = carrier.hg$getGrowth(); var powers = carrier.hg$getPowers();
            return attempt.owner.getHunterProfile(profile.hunterId) == profile
                    && profile.status == HunterLifeStatus.ACTIVE && !profile.canonical && !profile.retirementRequested
                    && profile.injuryDaysRemaining <= 0 && profile.hunterId.equals(growth.hunterId())
                    && body.getUUID().equals(profile.presenceEntityId)
                    && body.level() == attempt.level && body.isAlive() && !body.isRemoved()
                    && attempt.level.getEntity(body.getUUID()) == body && !EntityDepartureCleanup.pending(body)
                    && HunterPresenceManager.profileFor(attempt.owner, body) == profile
                    && PowerCombat.isCurrentSession(body, session)
                    && PowerPolicyServer.currentScope(attempt.server, powerScope)
                    && carrier.hg$getQuarantinedGrowth() == null && current != null && current.evolution() != null
                    && (!requireInitialGrowth || current.equals(growth))
                    && current.trainingSessions() == profile.trainingSessions && current.raids() == profile.raids
                    && current.wins() == profile.wins && profile.trainingSessions == growth.trainingSessions()
                    && profile.raids == growth.raids() && profile.wins == growth.wins()
                    && carrier.hg$getQuarantinedPowers() == null && carrier.hg$getPendingPowers() == null
                    && powers != null && powers.hunterId().equals(profile.hunterId) && powers.portfolio().owns("fire")
                    && TournamentSocietyBridge.activeLicense(body);
        }

        void close() { if (watch != null) { watch.close(); watch = null; } paid.clear(); }
    }

    private static final class Attempt {
        final MinecraftServer server;
        final ServerLevel level;
        final HunterSocietySavedData owner;
        final TournamentSavedData tournamentOwner;
        final TournamentState state;
        final UUID tournament, match;
        final TournamentState.Rules rules;
        final TournamentState.Arena arena;
        final Participant first, second;
        final long started, admittedCycle, evolutionRevision;
        final String fingerprint;
        boolean mayLearn = true, retired, terminal;
        TournamentState.Event resolvedEvent;
        TournamentState.Match resolvedMatch;

        Attempt(MinecraftServer server, TournamentState.Event event, TournamentState.Match match,
                HunterEntity firstBody, HunterEntity secondBody, long tick) {
            this.server = server; level = (ServerLevel) firstBody.level(); owner = HunterSocietySavedData.get(server.overworld());
            tournamentOwner = TournamentService.data(server); state = tournamentOwner.state();
            tournament = event.id(); this.match = match.id(); rules = event.rules(); arena = event.arena(); started = tick;
            admittedCycle = owner.getSimulationCycle(); evolutionRevision = EvolutionPolicyServer.snapshot(server).policy().revision();
            fingerprint = PowerCatalog.fingerprint();
            // Preflight both bodies before either observer acquires a combat session.
            // In particular, absent/unrecognized powers and NoAI are not a reason to
            // manufacture a null-family State which the native Post tick would retire.
            var a = candidate(firstBody, match.first()); var b = candidate(secondBody, match.second());
            first = new Participant(a.body(), a.profile(), a.growth());
            second = new Participant(b.body(), b.profile(), b.growth());
        }

        private Candidate candidate(HunterEntity body, UUID expected) {
            var profile = owner.getHunterProfile(expected);
            if (profile == null || HunterPresenceManager.profileFor(owner, body) != profile
                    || profile.status != HunterLifeStatus.ACTIVE || profile.canonical || profile.retirementRequested
                    || profile.injuryDaysRemaining > 0 || !body.getUUID().equals(profile.presenceEntityId)
                    || body.level() != level || !body.isAlive() || body.isRemoved()
                    || level.getEntity(body.getUUID()) != body || EntityDepartureCleanup.pending(body)
                    || !TournamentSocietyBridge.activeLicense(body))
                throw new IllegalArgumentException("Missing original sparring identity");
            var carrier = (NativeGrowthCarrier) (Object) profile; var growth = carrier.hg$getGrowth();
            if (growth == null || growth.evolution() == null || carrier.hg$getQuarantinedGrowth() != null
                    || !growth.hunterId().equals(profile.hunterId) || growth.trainingSessions() != profile.trainingSessions
                    || growth.raids() != profile.raids || growth.wins() != profile.wins
                    || !NativeSocietyGrowthBridge.evolutionGrowthActive(server, profile))
                throw new IllegalArgumentException("Sparring cannot adopt a native growth owner");
            var powers = carrier.hg$getPowers();
            if (powers == null || carrier.hg$getPendingPowers() != null || carrier.hg$getQuarantinedPowers() != null
                    || !powers.hunterId().equals(profile.hunterId) || !powers.portfolio().owns("fire")
                    || !powers.portfolio().owns(powers.familyId()) || !NativeSocietyPowerBridge.eligible(body))
                throw new IllegalArgumentException("Sparring cannot initialize or repair native power eligibility");
            var primary = PowerFamily.fromId(powers.familyId()).orElse(null);
            // The bound nonempty portfolio above makes the existing eligible query
            // read-only: it cannot enter NativeSocietyPowerBridge's legacy adoption.
            if (primary == null || !PowerCombat.eligible(body, primary) || !PowerPolicyServer.healthy(server))
                throw new IllegalArgumentException("Original native combat family is unavailable");
            return new Candidate(body, profile, growth);
        }

        Participant member(LivingEntity body) { return body == first.body ? first : body == second.body ? second : null; }
        Participant other(Participant member) { return member == first ? second : first; }

        boolean current(boolean terminalAllowed, boolean requireInitialGrowth) {
            if (retired || !server.isSameThread() || server.overworld() == null) return false;
            long now = level.getGameTime();
            var event = state.event(tournament);
            boolean valid = now >= started && now - started <= NativeSparringReceipt.MAX_TICKS
                    && now == server.overworld().getGameTime()
                    && owner == HunterSocietySavedData.get(server.overworld()) && owner.getSimulationCycle() >= admittedCycle
                    && tournamentOwner == TournamentService.data(server) && tournamentOwner.healthy()
                    && tournamentOwner.state() == state && state.enabled()
                    && event != null && event.rules().equals(rules) && event.arena().equals(arena)
                    && Objects.equals(fingerprint, PowerCatalog.fingerprint())
                    && first.current(this, requireInitialGrowth) && second.current(this, requireInitialGrowth);
            if (valid && terminal) valid = terminalAllowed && event == resolvedEvent
                    && event.matches().stream().anyMatch(value -> value == resolvedMatch);
            else if (valid) valid = event.status() == TournamentState.Status.RUNNING
                    && event.matches().stream().anyMatch(value -> value.id().equals(match) && !value.resolved()
                        && value.first().equals(first.profile.hunterId) && value.second().equals(second.profile.hunterId))
                    && TournamentService.participating(first.body) && TournamentService.participating(second.body);
            if (!valid) { retire(this); return false; }
            var evolution = EvolutionPolicyServer.snapshot(server);
            if (!evolution.healthy() || evolution.policy().revision() != evolutionRevision
                    || !evolution.policy().npcTalents()
                    || !NativeSocietyGrowthBridge.evolutionGrowthActive(server, first.profile)
                    || !NativeSocietyGrowthBridge.evolutionGrowthActive(server, second.profile)) mayLearn = false;
            return true;
        }

        boolean renew(Participant member) {
            long now = level.getGameTime();
            if (member.watch != null && now < member.watchUntil - 40) return true;
            if (member.watch != null) member.watch.close();
            member.watch = NativeCastCommits.observe(member.body, 200,
                    () -> current(false, true), receipt -> committed(member, receipt)).orElse(null);
            member.watchUntil = now > Long.MAX_VALUE - 200 ? Long.MAX_VALUE : now + 200;
            return member.watch != null;
        }

        boolean paymentMatches(Participant member, NativeCastCommits.Receipt receipt) {
            if (receipt == null || !NativeSparringReceipt.TECHNIQUES.contains(receipt.abilityId())) return false;
            long now = level.getGameTime();
            return receipt.actorId().equals(member.body.getUUID()) && receipt.castSession().equals(member.session)
                    && receipt.holder().equals(PowerHolder.nativeHunter(member.profile.hunterId)) && receipt.level() == level
                    && receipt.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                    && receipt.paidAmount() > 0 && receipt.paidAmount() <= 100 && !receipt.borrowed()
                    && receipt.catalogueFingerprint().equals(fingerprint) && receipt.tick() >= started
                    && receipt.tick() <= now && now - receipt.tick() <= 1_200
                    && receipt.ability() == PowerCatalog.get().abilities().get(receipt.abilityId())
                    && receipt.ability().family().equals("fire")
                    && receipt.policyRevision() >= 0 && receipt.policyRevision() <= PowerPolicyServer.revision(server)
                    && PowerPolicyServer.currentScope(server, member.powerScope);
        }

        void committed(Participant member, NativeCastCommits.Receipt receipt) {
            if (!current(false, true) || !paymentMatches(member, receipt)) return;
            long now = level.getGameTime();
            member.paid.values().removeIf(value -> now < value.tick() || now - value.tick() > 1_200);
            if (!member.paid.containsKey(receipt.eventId()) && member.paid.size() >= MAX_PAYMENTS) return;
            member.paid.putIfAbsent(receipt.eventId(), receipt);
        }

        NativeCastCommits.Receipt payment(Participant member, PowerEngine.StepLease lease) {
            var receipt = member.paid.get(lease.nativeCastIdentity());
            return paymentMatches(member, receipt) && receipt.abilityId().equals(lease.abilityId())
                    && receipt.ability().steps().stream().anyMatch(step -> step == lease.step()) ? receipt : null;
        }

        NativeSparringReceipt receipt(Participant member) {
            var opponent = other(member);
            return new NativeSparringReceipt(member.profile.hunterId, opponent.profile.hunterId,
                    member.body.getUUID(), opponent.body.getUUID(), member.session, opponent.session,
                    tournament, match, owner.getSimulationCycle(), started, resolvedMatch.resolvedTick(),
                    resolvedMatch.outcome().name(), resolvedMatch.winner(), evolutionRevision, fingerprint,
                    NativeSparringReceipt.TECHNIQUES.stream().map(member.uses::get).toList(),
                    NativeSparringReceipt.TECHNIQUES.stream().map(opponent.uses::get).toList());
        }
    }

    /** Package-owned notification after the original active Bout has been installed. */
    static void admitted(MinecraftServer server, TournamentState.Event event, TournamentState.Match match,
                         LivingEntity first, LivingEntity second, long tick) {
        if (!server.isSameThread() || event.rules().kind() != TournamentState.Kind.TRAINING
                || event.rules().format() != TournamentState.Format.INDIVIDUAL || match.resolved()
                || event.entrant(match.first()).player() || event.entrant(match.second()).player()
                || !(first instanceof HunterEntity a) || !(second instanceof HunterEntity b) || first.level() != second.level()
                || !(first.level() instanceof ServerLevel) || !EvolutionPolicyServer.npcTalentsEnabled(server)
                || !EvolutionPolicyServer.npcGrowthEnabled(server)) return;
        var rows = ATTEMPTS.computeIfAbsent(server, ignored -> new LinkedHashMap<>());
        if (rows.containsKey(event.id()) || rows.size() >= MAX_ATTEMPTS) return;
        Attempt attempt = null;
        try {
            attempt = new Attempt(server, event, match, a, b, tick);
            if (attempt.admittedCycle < 0 || attempt.evolutionRevision < 1 || !attempt.current(false, true)
                    || !attempt.mayLearn || !NativeSocietyPowerBridge.eligible(a) || !NativeSocietyPowerBridge.eligible(b)) return;
            rows.put(event.id(), attempt);
            if (!attempt.renew(attempt.first) || !attempt.renew(attempt.second)) retire(attempt);
        } catch (IllegalArgumentException unavailable) { if (attempt != null) retire(attempt); }
        finally {
            if (attempt != null && rows.get(event.id()) != attempt) { attempt.first.close(); attempt.second.close(); }
            if (rows.isEmpty()) ATTEMPTS.remove(server);
        }
    }

    /** Reuse the original tournament's server tick; no independent activity timer is added. */
    static void observe(MinecraftServer server) {
        var rows = ATTEMPTS.get(server); if (rows == null || !server.isSameThread()) return;
        for (var attempt : List.copyOf(rows.values())) if (attempt.current(false, true)
                && (!attempt.renew(attempt.first) || !attempt.renew(attempt.second))) retire(attempt);
    }

    /** Called only after the exact original Match resolved, before original cleanup clears its cast sessions. */
    static void resolved(MinecraftServer server, TournamentState.Event event, TournamentState.Match match,
                         LivingEntity first, LivingEntity second, long started) {
        var rows = ATTEMPTS.get(server); var attempt = rows == null ? null : rows.get(event.id());
        if (attempt == null) return;
        try {
            if (attempt.first.body != first || attempt.second.body != second || attempt.started != started
                    || !attempt.match.equals(match.id()) || !match.contested() || !match.resolved()
                    || match.outcome() == TournamentState.Outcome.DISQUALIFICATION || match.outcome() == TournamentState.Outcome.BYE
                    || match.resolvedTick() != attempt.level.getGameTime()
                    || match.resolvedTick() - started < NativeSparringReceipt.MIN_TICKS
                    || attempt.first.uses.size() != 2 || attempt.second.uses.size() != 2) return;
            attempt.terminal = true; attempt.resolvedEvent = event; attempt.resolvedMatch = match;
            if (!attempt.current(true, true)) return;
            var a = new Completion(attempt, attempt.first, attempt.receipt(attempt.first));
            var b = new Completion(attempt, attempt.second, attempt.receipt(attempt.second));
            NativeSocietyGrowthBridge.sparringCompleted(a); NativeSocietyGrowthBridge.sparringCompleted(b);
        } catch (IllegalArgumentException malformed) { /* Retain original gameplay and refuse only this new observation. */ }
        finally { retire(attempt); }
    }

    static void retired(MinecraftServer server, UUID tournament) {
        var rows = ATTEMPTS.get(server); if (rows == null) return;
        var attempt = rows.get(tournament); if (attempt != null) retire(attempt);
    }
    static void stopped(MinecraftServer server) {
        var rows = ATTEMPTS.get(server); if (rows != null) for (var attempt : List.copyOf(rows.values())) retire(attempt);
        ATTEMPTS.remove(server);
    }
    private static void retire(Attempt attempt) {
        if (attempt.retired) return;
        attempt.retired = true; attempt.first.close(); attempt.second.close();
        var rows = ATTEMPTS.get(attempt.server);
        if (rows != null) { rows.remove(attempt.tournament, attempt); if (rows.isEmpty()) ATTEMPTS.remove(attempt.server); }
    }

    /** Private issuer, exact saved owner and one-shot consumption; data-only model records cannot mint learning. */
    public static final class Completion {
        private final Attempt attempt;
        private final Participant participant;
        private final NativeSparringReceipt receipt;
        private final NativeGrowthState baseline;
        private boolean consumed;
        private Completion(Attempt attempt, Participant participant, NativeSparringReceipt receipt) {
            this.attempt = attempt; this.participant = participant; this.receipt = receipt;
            baseline = ((NativeGrowthCarrier) (Object) participant.profile).hg$getGrowth();
        }
        public MinecraftServer server() { return attempt.server; }
        public HunterSocietySavedData owner() { return attempt.owner; }
        public SocietyHunterProfile hunter() { return participant.profile; }
        public NativeGrowthState baseline() { return baseline; }
        public boolean mayLearn() { return attempt.mayLearn; }
        public NativeSparringReceipt consume() {
            if (consumed) return null; consumed = true;
            return attempt.terminal && attempt.current(true, false)
                    && ((NativeGrowthCarrier) (Object) participant.profile).hg$getGrowth() == baseline
                    ? receipt : null;
        }
    }

    /** Every typed invocation masks its parent, including an ineligible nested call. */
    public static final class Hit {
        private final Hit parent;
        private final int depth;
        private final Attempt attempt;
        private final Participant participant;
        private final LivingEntity target;
        private final PowerEngine.StepLease lease;
        private final long tick;
        private float before, after;
        private boolean write, useful, closed;
        private Hit(Hit parent, Attempt attempt, Participant participant, LivingEntity target, PowerEngine.StepLease lease) {
            this.parent = parent; depth = parent == null ? 1 : parent.depth + 1; this.attempt = attempt;
            this.participant = participant; this.target = target; this.lease = lease;
            tick = target == null ? -1 : target.level().getGameTime();
        }
    }

    public static Hit beforeHit(LivingEntity actor, LivingEntity target, PowerCatalog.Step step, PowerEngine.StepLease lease) {
        if (!caller(PowerTargets.class) || actor == null || !(actor.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread()) return null;
        // Any actual invocation can observe a replaced original owner. Restoration cannot revive its prior attempt.
        observe(level.getServer());
        var parent = HIT.get();
        if (parent != null && parent.depth >= MAX_HIT_DEPTH) { invalidateHitChain(parent); HIT.remove(); return null; }
        Attempt selected = null; Participant member = null;
        var rows = ATTEMPTS.get(level.getServer());
        if (rows != null && target != null && lease != null && lease.nativeCastIdentity() != null
                && NativeSparringReceipt.TECHNIQUES.contains(lease.abilityId()) && lease.permits(actor, step)
                && (lease.abilityId().equals("fire_1") && step.type() == PowerCatalog.Operator.PROJECTILE
                    || lease.abilityId().equals("fire_2") && step.type() == PowerCatalog.Operator.DOMAIN)) {
            for (var attempt : List.copyOf(rows.values())) {
                var candidate = attempt.member(actor);
                if (candidate != null && attempt.other(candidate).body == target && !candidate.uses.containsKey(lease.abilityId())
                        && attempt.current(false, true) && TournamentService.opponents(actor, target)) {
                    selected = attempt; member = candidate; break;
                }
            }
        }
        var hit = new Hit(parent, selected, member, target, lease); HIT.set(hit); return hit;
    }

    /** Only the original actuallyHurt setHealth call may supply useful damage; no Pre/Post event scalar is trusted. */
    public static void nativeDamage(LivingEntity target, DamageSource source, float before, float after) {
        if (!caller(LivingEntity.class)) return;
        var hit = HIT.get();
        if (hit == null || hit.closed || hit.attempt == null || hit.target != target
                || source.getEntity() != hit.participant.body || target.level().getGameTime() != hit.tick) return;
        if (hit.write) { retire(hit.attempt); return; }
        hit.write = true;
        if (!hit.attempt.current(false, true) || !hit.lease.valid(hit.participant.body)
                || !Float.isFinite(before) || !Float.isFinite(after) || after < 1
                || Float.floatToRawIntBits(after) != Float.floatToRawIntBits(target.getHealth())
                || (double) before - after < 1) return;
        hit.before = before; hit.after = after; hit.useful = true;
    }

    public static void afterHit(Hit hit, boolean accepted) {
        if (hit == null || hit.closed || !caller(PowerTargets.class)) return;
        hit.closed = true;
        if (HIT.get() != hit) { invalidateHitChain(hit); HIT.remove(); return; }
        if (hit.parent == null) HIT.remove(); else HIT.set(hit.parent);
        if (!accepted || !hit.useful || hit.attempt == null || !hit.attempt.current(false, true)
                || !hit.lease.valid(hit.participant.body)) return;
        var payment = hit.attempt.payment(hit.participant, hit.lease);
        if (payment != null) accept(hit, payment);
        else NativeCastCommits.afterCommit(hit.participant.body, hit.lease, receipt -> {
            hit.attempt.committed(hit.participant, receipt);
            var committed = hit.attempt.payment(hit.participant, hit.lease);
            if (committed != null) accept(hit, committed);
        });
    }

    private static void accept(Hit hit, NativeCastCommits.Receipt receipt) {
        if (!hit.attempt.current(false, true) || !hit.lease.valid(hit.participant.body)
                || !hit.attempt.paymentMatches(hit.participant, receipt)
                || hit.participant.uses.containsKey(hit.lease.abilityId())
                || hit.participant.uses.values().stream().anyMatch(value -> value.cast().equals(receipt.eventId()))) return;
        try {
            hit.participant.uses.put(hit.lease.abilityId(), new NativeSparringReceipt.Use(receipt.eventId(), receipt.abilityId(),
                    receipt.tick(), hit.tick, receipt.paidAmount(), receipt.policyRevision(), hit.before, hit.after));
        } catch (IllegalArgumentException malformed) { retire(hit.attempt); }
    }

    private static void invalidateHitChain(Hit hit) {
        for (var frame = hit; frame != null; frame = frame.parent) if (frame.attempt != null) retire(frame.attempt);
    }
    private static boolean caller(Class<?> expected) {
        return WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(owner -> owner == NativeSparringEvidence.class).findFirst().map(owner -> owner == expected).orElse(false));
    }
}
