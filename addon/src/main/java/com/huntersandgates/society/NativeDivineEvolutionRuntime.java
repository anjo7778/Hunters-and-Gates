package com.huntersandgates.society;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.NativeDivineEvolutionState.*;

/**
 * Prospective native producer. Original helper entry, paid invocations, actual HP writes and
 * uncancelled original death/drop events are session capabilities; no saved partial attempt is replayed.
 */
public final class NativeDivineEvolutionRuntime {
    private static final int MAX_ATTEMPTS = 64, MAX_PAYMENTS = 32;
    private static final long MAX_ATTEMPT_TICKS = 24_000, PAYMENT_TICKS = 1_200;
    private static final Map<MinecraftServer, Map<HunterEntity, Attempt>> ATTEMPTS = new IdentityHashMap<>();
    private static final ThreadLocal<ArrayDeque<Hit>> HITS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private NativeDivineEvolutionRuntime() {}

    static final class Attempt {
        final NativeDivineParty party;
        final long policyRevision, evolutionRevision;
        final PowerPolicyServer.Scope policyScope;
        final String fingerprint;
        final NativeDivineEvolutionState before;
        final Map<UUID, NativeCastCommits.Receipt> paid = new LinkedHashMap<>();
        final List<Damage> damage = new ArrayList<>(OFFENSIVE_CASTS);
        NativeCastCommits.Subscription watch;
        long watchUntil;
        LivingEntity boss;
        Admission admission;
        DungeonInstanceSavedData.EncounterState nativeEncounter;
        DungeonInstanceSavedData.EncounterMarker nativeMarker;
        Support support;
        LivingDeathEvent death;
        LivingDropsEvent drops;
        long deathTick = -1, dropsTick = -1;
        boolean retired;

        Attempt(NativeDivineParty party) {
            this.party = party; fingerprint = PowerCatalog.fingerprint();
            policyScope = PowerPolicyServer.captureScope(party.level.getServer(),
                    PowerHolder.nativeHunter(party.owner.profile().hunterId));
            policyRevision = PowerPolicyServer.revision(party.level.getServer());
            evolutionRevision = EvolutionPolicyServer.snapshot(party.level.getServer()).policy().revision();
            before = NativeDivineEvolutionStorage.state(party.owner.profile());
        }

        boolean live(boolean terminal) {
            if (retired) return false;
            long now = party.level.getGameTime();
            boolean valid = now >= party.admittedAt && now - party.admittedAt <= MAX_ATTEMPT_TICKS
                    && party.valid(terminal) && fingerprint.equals(PowerCatalog.fingerprint())
                    && PowerPolicyServer.currentScope(party.level.getServer(), policyScope)
                    && policyRevision <= PowerPolicyServer.revision(party.level.getServer())
                    && evolutionRevision == EvolutionPolicyServer.snapshot(party.level.getServer()).policy().revision()
                    && NativeDivineEvolutionStorage.state(party.owner.profile()) == before
                    && (boss == null || boundEncounter(terminal));
            // An observed invalid identity/session retires this capability immediately. Restoring
            // the prior profile or roster before the cleanup tick cannot resurrect paid evidence.
            if (!valid) retire(this);
            return valid;
        }

        boolean bind(LivingEntity candidate) {
            // An unrelated target is not evidence that the original boss became invalid.
            // Rechecking the bound boss must observe its whole lifetime, including removal.
            if (boss != null) return boss == candidate && currentEncounter(false);
            if (candidate == null || candidate.level() != party.level || !candidate.isAlive() || candidate.isRemoved()
                    || party.level.getEntity(candidate.getUUID()) != candidate || !live(false) || !party.inRooms()
                    || !party.template.bossType().equals(BuiltInRegistries.ENTITY_TYPE.getKey(candidate.getType()).toString())) return false;
            var tag = candidate.getPersistentData();
            if (!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                    || !party.instanceId.toString().equals(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG))) return false;
            var encounterId = tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG);
            var markerId = tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
            var instance = party.instance();
            var encounter = instance == null ? null : instance.encounter(encounterId).orElse(null);
            if (encounter == null || !encounter.activated() || encounter.completed()
                    || !encounter.trackedMobs().contains(candidate.getUUID())) return false;
            var marker = encounter.markers().stream().filter(m -> markerId.equals(m.id())).findFirst().orElse(null);
            var definition = DungeonDataManager.snapshot().room(ResourceLocation.parse(party.template.room())).orElse(null);
            if (marker == null || definition == null || !definition.role().name().equalsIgnoreCase("boss")
                    || instance.rooms().stream().filter(room -> party.template.room().equals(room.roomId())
                        && definition.structure().equals(room.structureId()) && room.bounds().contains(marker.position())
                        && room.bounds().contains(candidate.blockPosition())).count() != 1) return false;
            final Admission original;
            try {
                original = new Admission(party.owner.profile().hunterId, party.body.getUUID(), party.castSession,
                        party.player.getUUID(), party.partyId, party.gateId, party.instanceId, DIMENSION, party.template,
                        encounterId, markerId, candidate.getUUID(), party.admittedAt, fingerprint, policyRevision, evolutionRevision);
            } catch (IllegalArgumentException malformed) { retire(this); return false; }
            boss = candidate; admission = original; nativeEncounter = encounter; nativeMarker = marker; return true;
        }

        boolean currentEncounter(boolean terminal) {
            return boss != null && admission != null && live(terminal) && party.inRooms();
        }

        private boolean boundEncounter(boolean terminal) {
            if (admission == null || nativeEncounter == null || nativeMarker == null || boss.level() != party.level) return false;
            var tag = boss.getPersistentData(); var instance = party.instance();
            if (instance == null || !tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                    || !party.instanceId.toString().equals(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                    || !admission.encounter().equals(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG))
                    || !admission.marker().equals(tag.getString(DungeonMobLevelAdapter.MARKER_TAG))) return false;
            var encounter = instance.encounter(admission.encounter()).orElse(null);
            if (encounter != nativeEncounter || !encounter.activated()
                    || encounter.markers().stream().noneMatch(marker -> marker.equals(nativeMarker))) return false;
            var loaded = party.level.getEntity(boss.getUUID());
            // Original death completion may untrack/remove this exact body before ServerTick.Post.
            // Only an authenticated same-tick native death permits that terminal transition.
            if (terminal && death != null && death.getEntity() == boss && !death.isCanceled()
                    && deathTick == party.level.getGameTime() && boss.isDeadOrDying())
                return loaded == null || loaded == boss;
            return !encounter.completed() && encounter.trackedMobs().contains(boss.getUUID())
                    && boss.isAlive() && !boss.isRemoved() && loaded == boss;
        }

        boolean renewWatch() {
            long now = party.level.getGameTime();
            if (watch != null && now < watchUntil - 40) return true;
            if (watch != null) watch.close();
            watch = NativeCastCommits.observe(party.body, 200, () -> live(false), this::committed).orElse(null);
            watchUntil = now + 200; return watch != null;
        }

        void committed(NativeCastCommits.Receipt receipt) {
            if (!live(death != null) || !paymentMatches(receipt)) return;
            long now = party.level.getGameTime();
            paid.values().removeIf(r -> now < r.tick() || now - r.tick() > PAYMENT_TICKS);
            if (!paid.containsKey(receipt.eventId()) && paid.size() >= MAX_PAYMENTS) return;
            paid.putIfAbsent(receipt.eventId(), receipt);
        }

        boolean paymentMatches(NativeCastCommits.Receipt r) {
            return r != null && r.level() == party.level && r.actorId().equals(party.body.getUUID())
                    && r.castSession().equals(party.castSession) && r.holder().equals(PowerHolder.nativeHunter(party.owner.profile().hunterId))
                    && r.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE && r.paidAmount() > 0 && !r.borrowed()
                    && r.catalogueFingerprint().equals(fingerprint)
                    && PowerPolicyServer.currentScope(party.level.getServer(), policyScope)
                    && r.policyRevision() >= policyRevision && r.policyRevision() <= PowerPolicyServer.revision(party.level.getServer())
                    && r.tick() >= party.admittedAt && r.tick() <= party.level.getGameTime()
                    && r.ability() == PowerCatalog.get().abilities().get(r.abilityId())
                    && List.of("divine_energy_1", "divine_energy_2", "divine_energy_authority").contains(r.abilityId());
        }

        PaidCast paid(PowerEngine.StepLease lease) {
            if (lease == null || !lease.valid(party.body) || lease.nativeCastIdentity() == null) return null;
            var receipt = paid.get(lease.nativeCastIdentity());
            if (!paymentMatches(receipt) || !receipt.abilityId().equals(lease.abilityId())
                    || receipt.ability().steps().stream().noneMatch(step -> step == lease.step())
                    || party.level.getGameTime() - receipt.tick() > PAYMENT_TICKS) return null;
            return projection(receipt);
        }
    }

    private static PaidCast projection(NativeCastCommits.Receipt r) {
        return new PaidCast(r.eventId(), r.actorId(), r.castSession(), r.abilityId(), r.catalogueFingerprint(),
                r.policyRevision(), r.tick(), r.paidAmount());
    }

    /** The injected caller is the original helper owner, not an entry point for retrospective roster scans. */
    public static void nativeHelpersSpawned(ServerPlayer player) {
        if (!caller("com.nexshey.huntersociety.gate.GateEntryManager") || player == null || !player.server.isSameThread()
                || !EvolutionPolicyServer.npcDivineEvolutionEnabled(player.server)) return;
        var rows = player.getPersistentData().getList("hs_active_gate_npcs", Tag.TAG_COMPOUND);
        if (rows.isEmpty() || rows.size() > NativeDivineParty.MAX_ROSTER) return;
        var attempts = ATTEMPTS.computeIfAbsent(player.server, ignored -> new IdentityHashMap<>());
        for (int i = 0; i < rows.size() && attempts.size() < MAX_ATTEMPTS; i++) {
            var row = rows.getCompound(i);
            if (!row.hasUUID("id") || !(player.serverLevel().getEntity(row.getUUID("id")) instanceof HunterEntity body)
                    || attempts.containsKey(body)) continue;
            var party = NativeDivineParty.capture(player, body); if (party == null) continue;
            var prior = NativeDivineEvolutionStorage.state(party.owner.profile());
            if (party.admittedAt <= party.owner.authority().completeCertifiedAt()
                    || prior == null && party.template != Template.ABSOLUTE_BEING
                    || prior != null && (prior.ascension() != null || party.template != Template.RULERS_VIGIL
                        || party.admittedAt <= prior.qualification().completedAt()
                        || party.instanceId.equals(prior.qualification().admission().instance()))) continue;
            var attempt = new Attempt(party); attempts.put(body, attempt);
            if (!attempt.renewWatch()) retire(attempt);
        }
    }

    static Attempt forBody(LivingEntity actor) {
        if (!(actor instanceof HunterEntity body) || !(body.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread()) return null;
        var attempts = ATTEMPTS.get(level.getServer());
        return attempts == null ? null : attempts.get(body);
    }

    static List<Attempt> forPatient(LivingEntity patient) {
        if (!(patient.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return List.of();
        var attempts = ATTEMPTS.get(level.getServer()); if (attempts == null) return List.of();
        return attempts.values().stream().filter(a -> a.party.body == patient || a.party.player == patient).toList();
    }

    public static final class Hit {
        private final Attempt attempt;
        private final LivingEntity target;
        private final PowerEngine.StepLease lease;
        private final long tick, window;
        private double before, after;
        private boolean observed, closed;
        private Hit(Attempt attempt, LivingEntity target, PowerEngine.StepLease lease) {
            this.attempt = attempt; this.target = target; this.lease = lease;
            tick = target.level().getGameTime(); window = DivineAltars.windowTicksLeft(target);
        }
    }

    /** Only the original typed damage path can open this private actual-write observation. */
    public static Hit beforeHit(LivingEntity actor, LivingEntity target, PowerCatalog.Step step, PowerEngine.StepLease lease) {
        if (!caller("com.huntersandgates.platform.PowerTargets") || lease == null || lease.nativeCastIdentity() == null
                || !lease.permits(actor, step) || step.type() != PowerCatalog.Operator.BEAM
                || !(lease.abilityId().equals("divine_energy_1") || lease.abilityId().equals("divine_energy_authority"))) return null;
        var attempt = forBody(actor);
        if (attempt == null || attempt.damage.size() >= OFFENSIVE_CASTS || !attempt.bind(target)
                || !DivineAltars.isOpen(target) || DivineAltars.windowTicksLeft(target) <= 0 || HITS.get().size() >= 8) return null;
        var hit = new Hit(attempt, target, lease); HITS.get().push(hit); return hit;
    }

    /** Called immediately after the actual native actuallyHurt health write, never a posted summary event. */
    static void nativeHpLoss(LivingEntity target, LivingEntity source, float before, float after) {
        var hit = HITS.get().peek();
        if (hit == null || hit.closed || hit.observed || hit.target != target || hit.attempt.party.body != source
                || !Float.isFinite(before) || !Float.isFinite(after) || after < 0 || before <= after
                || target.level().getGameTime() != hit.tick) return;
        hit.before = before; hit.after = after; hit.observed = true;
    }

    public static void afterHit(Hit hit, boolean accepted) {
        if (hit == null || hit.closed) return;
        hit.closed = true; var stack = HITS.get();
        if (stack.peek() != hit) { stack.clear(); HITS.remove(); retire(hit.attempt); return; }
        stack.pop(); if (stack.isEmpty()) HITS.remove();
        if (!accepted || !hit.observed || !hit.attempt.live(hit.attempt.death != null)) return;
        var paid = hit.attempt.paid(hit.lease);
        if (paid != null) acceptHit(hit, paid);
        else NativeCastCommits.afterCommit(hit.attempt.party.body, hit.lease, receipt -> {
            hit.attempt.committed(receipt);
            var committed = hit.attempt.paid(hit.lease); if (committed != null) acceptHit(hit, committed);
        });
    }

    private static void acceptHit(Hit hit, PaidCast paid) {
        var a = hit.attempt;
        if (!a.live(a.death != null) || a.damage.size() >= OFFENSIVE_CASTS || !a.currentEncounter(a.death != null)
                || a.damage.stream().anyMatch(d -> d.cast().identity().equals(paid.identity()))
                || a.support != null && a.support.cast().identity().equals(paid.identity())) return;
        try { a.damage.add(new Damage(paid, hit.target.getUUID(), hit.tick, hit.before, hit.after, hit.window)); }
        catch (IllegalArgumentException invalid) { retire(a); }
    }

    static void healed(Attempt a, PowerEngine.StepLease lease, LivingEntity patient, UUID event,
                        double available, double contributed) {
        if (a == null || a.support != null || a.admission == null || !a.currentEncounter(false)
                || patient != a.party.body && patient != a.party.player) return;
        var paid = a.paid(lease);
        if (paid == null || !paid.ability().equals("divine_energy_2")
                || a.damage.stream().anyMatch(d -> d.cast().identity().equals(paid.identity()))) return;
        try { a.support = new Support(paid, SupportKind.HEAL, patient.getUUID(), a.boss.getUUID(), event,
                a.party.level.getGameTime(), available, contributed); }
        catch (IllegalArgumentException invalid) { retire(a); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !nativeFrame("die")) return;
        var attempts = ATTEMPTS.get(level.getServer()); if (attempts == null) return;
        for (var a : List.copyOf(attempts.values())) {
            if (event.getEntity() == a.party.body || event.getEntity() == a.party.player) { retire(a); continue; }
            if (event.getEntity() != a.boss || event.getSource().getEntity() != a.party.body || a.death != null
                    || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) continue;
            // Actual HP loss and the native tracked boss were authenticated before the lethal event.
            var instance = a.party.instance(); var encounter = instance == null ? null : instance.encounter(a.admission.encounter()).orElse(null);
            if (encounter == null || encounter.completed() || !encounter.activated() || !encounter.trackedMobs().contains(a.boss.getUUID())
                    || level.getEntity(a.boss.getUUID()) != a.boss) { retire(a); continue; }
            a.death = event; a.deathTick = level.getGameTime();
            if (!a.live(true) || !a.party.inRooms()) retire(a);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void drops(LivingDropsEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !nativeFrame("dropAllDeathLoot")) return;
        var attempts = ATTEMPTS.get(level.getServer()); if (attempts == null) return;
        for (var a : List.copyOf(attempts.values())) {
            if (event.getEntity() != a.boss || a.death == null || event.getSource().getEntity() != a.party.body
                    || a.death.isCanceled() || a.drops != null || a.deathTick != level.getGameTime()
                    || !a.boss.isDeadOrDying() || !a.live(true) || !a.party.inRooms()) continue;
            a.drops = event; a.dropsTick = level.getGameTime();
        }
    }

    /** Settlement runs after both native event buses have returned, so later cancellation remains authoritative. */
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var attempts = ATTEMPTS.get(event.getServer()); if (attempts == null) return;
        for (var a : List.copyOf(attempts.values())) {
            if (a.death != null) { settle(a); retire(a); continue; }
            if (!a.live(false) || !a.renewWatch()) retire(a);
        }
        if (attempts.isEmpty()) ATTEMPTS.remove(event.getServer());
    }

    private static void settle(Attempt a) {
        if (a.drops == null || a.death.isCanceled() || a.drops.isCanceled() || !a.live(true)
                || !a.currentEncounter(true) || !a.boss.isDeadOrDying() || a.damage.size() != OFFENSIVE_CASTS || a.support == null
                || a.deathTick != a.dropsTick || a.dropsTick != a.party.level.getGameTime()
                || !a.party.level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        final NativeDivineEvolutionState next;
        try {
            var receipt = new Receipt(a.admission, a.damage, a.support, a.deathTick, a.dropsTick);
            next = a.before == null ? new NativeDivineEvolutionState(a.party.owner.profile().hunterId,
                    a.party.level.getServer().overworld().getSeed(), a.party.owner.authority(), receipt, null)
                    : a.before.withAscension(receipt);
        } catch (IllegalArgumentException | IllegalStateException invalid) { return; }
        var encoded = NativeDivineEvolutionCodec.decode(next.hunter(), NativeDivineEvolutionCodec.write(next));
        if (encoded.quarantined() || !a.live(true)) return;
        var profile = a.party.owner.profile();
        profile.addCareerEvent(a.before == null
                ? "Earned Divine qualification through original paid Divine Energy contributions and an Absolute Being victory."
                : "Earned Divine Ascension through a later Ruler's Vigil victory and original paid Divine Energy contributions.");
        NativeDivineEvolutionStorage.carrier(profile).hg$setDivineEvolution(encoded);
        a.party.owner.data().setDirty();
    }

    static void retire(Attempt a) {
        if (a.retired) return; a.retired = true;
        if (a.watch != null) a.watch.close();
        var attempts = ATTEMPTS.get(a.party.level.getServer()); if (attempts != null) attempts.remove(a.party.body, a);
        a.paid.clear(); NativeDivineHealthEvidence.retire(a);
    }

    @SubscribeEvent public static void left(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var attempts = ATTEMPTS.get(level.getServer()); if (attempts == null) return;
        for (var a : List.copyOf(attempts.values())) {
            var entity = event.getEntity();
            if (entity == a.party.body || entity == a.party.player || entity == a.boss && a.death == null
                    || entity instanceof DatapackGateEntity gate && gate.getUUID().equals(a.party.gateId)
                        && gate.getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK) retire(a);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.server.isSameThread()) return;
        var attempts = ATTEMPTS.get(player.server); if (attempts == null) return;
        for (var a : List.copyOf(attempts.values())) if (a.party.player == player) retire(a);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        var attempts = ATTEMPTS.get(event.getServer());
        if (attempts != null) for (var a : List.copyOf(attempts.values())) retire(a);
        ATTEMPTS.remove(event.getServer()); HITS.remove();
        NativeDivineHealthEvidence.stopped(event.getServer());
    }

    private static boolean caller(String owner) {
        return WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(c -> c == NativeDivineEvolutionRuntime.class).findFirst().map(c -> c.getName().equals(owner)).orElse(false));
    }
    private static boolean nativeFrame(String method) {
        return WALKER.walk(frames -> frames.anyMatch(f -> f.getDeclaringClass() == LivingEntity.class && f.getMethodName().equals(method)));
    }
}
