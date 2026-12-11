package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.JudgmentCompletion;
import com.huntersandgates.policy.LastJudgmentInheritance;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import static com.huntersandgates.policy.JudgmentCompletion.*;

/** Ordinary paid dungeon achievements. There is no arena, extra payment,
 * level gate, fragment roll or imported legacy Authority stage here. Half
 * combinations are transient; only useful fully witnessed achievements are
 * retained by the existing world Authority owner. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class RangedCompletionAchievements {
    private static final int MAX_ACTORS = 64, MAX_MOTIONS = 16;
    private static final IdentityHashMap<ServerPlayer, Context> ACTIVE = new IdentityHashMap<>();
    private static final IdentityHashMap<LivingEntity, Hit> HITS = new IdentityHashMap<>();
    private static final System.Logger LOG = System.getLogger(RangedCompletionAchievements.class.getName());
    public enum Change { ACHIEVEMENT, VICTORY, COMPLETE }
    private RangedCompletionAchievements() {}

    private static boolean physical(ServerPlayer p) {
        return p != null && p.server != null && p.server.isSameThread() && p.isAlive() && !p.isRemoved()
                && !p.isCreative() && !p.isSpectator() && !p.isInvulnerable() && !p.noPhysics && !HunterMana.isFree(p)
                && p.server.getPlayerList().getPlayer(p.getUUID()) == p && p.serverLevel().getEntity(p.getUUID()) == p;
    }
    private static Context context(ServerPlayer owner) {
        if (!physical(owner)) return null;
        var parent = RangedLastJudgmentQualification.returnedParent(owner).orElse(null);
        if (parent == null || owner.server.overworld().getGameTime() <= parent.returned().orElseThrow().at()) return null;
        var saved = PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null);
        if (saved != null && (!saved.matches(parent) || saved.completed())) return null;
        var previous = ACTIVE.get(owner);
        if (previous != null && !previous.live()) { previous.close(); previous = null; }
        if (previous == null) {
            if (ACTIVE.size() >= MAX_ACTORS) return null;
            previous = new Context(owner, parent, saved); ACTIVE.put(owner, previous);
        }
        return previous;
    }

    /** Called before the original FamilyExecution hurt invocation. A copied
     * diagnostic or a manually submitted MasteryEvidence cannot enter here. */
    public static Hit beforeHit(FamilyExecution source, LivingEntity target) {
        if (source == null || !(source.actor() instanceof ServerPlayer owner) || target == null
                || !source.paidSource() || !source.family().equals("sans") || HITS.containsKey(target)
                || HITS.size() >= 128 || source.lease().nativeCastIdentity() == null) return null;
        Attack kind = source.step() == RangedExecutionDefinitions.GASTER ? Attack.GASTER
                : source.step() == RangedExecutionDefinitions.BONES ? Attack.BONES : null;
        if (kind == null) return null;
        var original = context(owner); if (original == null) return null;
        var encounter = RangedCompletionEncounter.capture(owner, target); if (encounter == null) return null;
        var hit = new Hit(original, source, encounter, kind); HITS.put(target, hit); return hit;
    }

    public static final class Hit implements AutoCloseable {
        private final Context original;
        private final FamilyExecution source;
        private final RangedCompletionEncounter encounter;
        private final Attack kind;
        private final int nativeTick;
        private final long at;
        private final RangedManifestationController.CompletionSupport manifestation;
        private final RangedAuthorityController.CompletionSupport gate;
        private FamilyExecution.PaidDamage paid;
        private Death death;
        private boolean nativeHandled, closed, consumed;
        private long clearedAt = -1;
        private Hit(Context original, FamilyExecution source, RangedCompletionEncounter encounter, Attack kind) {
            this.original = original; this.source = source; this.encounter = encounter; this.kind = kind;
            nativeTick = original.owner.server.getTickCount(); at = original.now();
            manifestation = RangedManifestationController.completionSupport(original.owner);
            gate = RangedAuthorityController.completionGate(original.owner, encounter.target, source.lease().nativeCastIdentity());
        }
        private boolean current() {
            return !closed && HITS.get(encounter.target) == this && original.live() && encounter.duringHit()
                    && source.paidSource() && original.owner.server.getTickCount() == nativeTick && original.now() == at;
        }
        /** The same producer's opaque receipt, after its exact native damage
         * sequence. Failed evidence never refunds or repeats that real attack. */
        public void confirm(FamilyExecution.PaidDamage actual) {
            if (consumed || !current() || actual == null || !actual.from(source) || !actual.current() || actual.actor() != original.owner
                    || actual.originalTarget() != encounter.target || actual.nativeServerTick() != nativeTick
                    || !Objects.equals(actual.nativeInvocation(), source.lease().nativeCastIdentity())
                    || !actual.abilityId().equals(source.abilityId()) || actual.entryManaPaid() <= 0
                    || actual.actualHealthAndAbsorptionLost() <= 0) return;
            consumed = true; paid = actual;
            try { original.observe(this); }
            catch (RuntimeException denied) { LOG.log(System.Logger.Level.WARNING, "Complete Authority observation refused", denied); original.close(); }
        }
        private JudgmentCompletion.Hit history() {
            return new JudgmentCompletion.Hit(paid.event(), encounter.target.getUUID(), paid.nativeInvocation(), paid.controller(), kind,
                    paid.abilityId(), encounter.instance.id(), encounter.world.dimension().location().toString(),
                    encounter.instance.dungeonId().toString(), encounter.encounter.key(), at, paid.actualHealthAndAbsorptionLost());
        }
        private boolean confirmedCurrent() { return consumed && paid != null && paid.current() && current(); }
        @Override public void close() { closed = true; HITS.remove(encounter.target, this); }
    }
    private record Death(LivingEntity body, LivingDeathEvent original, UUID event, int tick, long at) {}
    private record Seen(JudgmentCompletion.Hit hit, RangedManifestationController.CompletionSupport manifestation,
                        RangedAuthorityController.CompletionSupport gate) {}
    private record Motion(RangedGravityController.CompletionMotion original, int tick) {}
    private record PendingVictory(Hit original, JudgmentCompletion.Hit fatal) {}

    private static final class Context {
        final ServerPlayer owner;
        final ServerLevel world;
        final LastJudgmentInheritance parent;
        final UUID session, identity;
        final long startedAt;
        final IdentityHashMap<LivingEntity, Motion> motions = new IdentityHashMap<>();
        JudgmentCompletion checkpoint;
        Seen medium, gate;
        Hit confirming;
        PendingVictory pendingVictory;
        RangedCompletionCheckpoint.NativeVictory nativeProof;
        RangedCompletionCheckpoint.PlayerCompletion playerProof;
        NativeChange pending;
        boolean closed;
        int nextRetry;
        Context(ServerPlayer owner, LastJudgmentInheritance parent, JudgmentCompletion existing) {
            this.owner = owner; world = owner.serverLevel(); this.parent = parent; checkpoint = existing;
            session = PowerCombat.castSession(owner); identity = existing == null ? UUID.randomUUID() : existing.identity();
            startedAt = existing == null ? Math.addExact(parent.returned().orElseThrow().at(), 1) : existing.startedAt();
        }
        long now() { return owner.server.overworld().getGameTime(); }
        boolean live() {
            return !closed && ACTIVE.get(owner) == this && physical(owner) && owner.serverLevel() == world
                    && PowerCombat.isCurrentSession(owner, session) && PowerPolicyServer.authorityHealthy(owner.server)
                    && RangedLastJudgmentQualification.returnedParent(owner).orElse(null) == parent
                    && PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null) == checkpoint;
        }
        boolean has(Mechanic kind) { return checkpoint != null && checkpoint.achievements().containsKey(kind); }
        boolean used(UUID event) { return checkpoint != null && checkpoint.achievements().values().stream()
                .flatMap(a -> a.hits().stream()).anyMatch(h -> h.event().equals(event)); }
        boolean roomFor(Achievement achievement) {
            if (has(achievement.mechanic()) || achievement.hits().stream().anyMatch(h -> used(h.event()))) return false;
            if (checkpoint == null || checkpoint.achievements().size() < 2) return true;
            var targets = new java.util.HashSet<UUID>();
            checkpoint.achievements().values().forEach(a -> a.hits().forEach(h -> targets.add(h.target())));
            achievement.hits().forEach(h -> targets.add(h.target())); return targets.size() >= 3;
        }
        boolean publish(Change operation, Achievement achievement, Victory victory) {
            if (!live() || pending != null) return false;
            var change = new NativeChange(this, operation, achievement, victory); pending = change;
            try {
                if (!PowerPolicyServer.publishJudgmentCompletion(change)) return false;
                checkpoint = PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null);
                return checkpoint != null;
            } finally { pending = null; }
        }
        void observe(Hit hit) {
            if (!hit.confirmedCurrent() || confirming != null || checkpoint != null && checkpoint.victory().isPresent()) return;
            confirming = hit;
            try {
                var fact = hit.history(); boolean retained = false;
                var motion = motions.get(hit.encounter.target);
                if (!has(Mechanic.TERRITORIAL_CONTROL) && motion != null && motion.original.encounter().instance == hit.encounter.instance
                        && owner.server.getTickCount() > motion.tick && owner.server.getTickCount() - motion.tick <= CONTROL_FOLLOWUP_TICKS) {
                    var achievement = new Achievement(Mechanic.TERRITORIAL_CONTROL, List.of(fact), motion.original.support().history(), motion.original.history);
                    retained = roomFor(achievement) && publish(Change.ACHIEVEMENT, achievement, null);
                    if (retained) motions.remove(hit.encounter.target);
                }
                if (!retained && !has(Mechanic.SUSTAINED_MANIFESTATION) && hit.manifestation != null
                        && hit.manifestation.current(owner) && hit.paid.manifestation().filter(boost -> boost.current()
                            && boost.source().equals(hit.manifestation.history().source()) && boost.maximumNativeDamage() > boost.originalDamage()).isPresent()) {
                    var next = new Seen(fact, hit.manifestation, null);
                    if (medium != null && medium.manifestation.sameSource(hit.manifestation) && medium.hit.instance().equals(fact.instance())
                            && medium.hit.attack() != fact.attack() && !medium.hit.cast().equals(fact.cast())) {
                        var achievement = new Achievement(Mechanic.SUSTAINED_MANIFESTATION, List.of(medium.hit, fact), medium.manifestation.history(), null);
                        retained = roomFor(achievement) && publish(Change.ACHIEVEMENT, achievement, null);
                    }
                    medium = retained ? null : next;
                }
                if (!retained && !has(Mechanic.GATE_COORDINATION) && hit.gate != null && hit.gate.current(owner)) {
                    var next = new Seen(fact, null, hit.gate);
                    if (gate != null && gate.gate.sameSource(hit.gate) && gate.hit.instance().equals(fact.instance()) && gate.hit.attack() != fact.attack()
                            && !gate.hit.cast().equals(fact.cast()) && !gate.hit.target().equals(fact.target())) {
                        var achievement = new Achievement(Mechanic.GATE_COORDINATION, List.of(gate.hit, fact), gate.gate.history(), null);
                        retained = roomFor(achievement) && publish(Change.ACHIEVEMENT, achievement, null);
                    }
                    gate = retained ? null : next;
                }
                // A source may offer multiple useful features, but one paid
                // hit cannot occupy two separate technique-achievement slots.
                if (checkpoint != null) {
                    if (medium != null && used(medium.hit.event())) medium = null;
                    if (gate != null && used(gate.hit.event())) gate = null;
                }
                if (checkpoint != null && checkpoint.portfolioReady() && checkpoint.victory().isEmpty() && hit.encounter.boss
                        && hit.death != null && hit.nativeHandled && hit.death.body == hit.encounter.target
                        && hit.death.tick == hit.nativeTick && !hit.death.original.isCanceled()
                        && hit.death.original.getSource().getEntity() == owner && !hit.encounter.target.isAlive()
                        && fact.at() >= checkpoint.lastAchievementAt()) pendingVictory = new PendingVictory(hit, fact);
            } finally { confirming = null; }
        }
        boolean validVictory() {
            if (!live() || pendingVictory == null || checkpoint == null || !checkpoint.portfolioReady()) return false;
            var hit = pendingVictory.original; var death = hit.death; int elapsed = owner.server.getTickCount() - hit.nativeTick;
            return elapsed > 0 && elapsed <= 40 && now() > hit.at && hit.nativeHandled && death != null
                    && death.body == hit.encounter.target && death.original.getEntity() == death.body && !death.original.isCanceled()
                    && death.original.getSource().getEntity() == owner && death.tick == hit.nativeTick
                    && hit.paid != null && hit.paid.actor() == owner && hit.paid.originalTarget() == death.body
                    && hit.encounter.completedOriginal();
        }
        void tick() {
            if (!live()) { close(); return; }
            motions.entrySet().removeIf(e -> !e.getKey().isAlive() || e.getKey().isRemoved()
                    || owner.server.getTickCount() - e.getValue().tick > CONTROL_FOLLOWUP_TICKS);
            if (medium != null && !medium.manifestation.current(owner)) medium = null;
            if (gate != null && !gate.gate.current(owner)) gate = null;
            if (pendingVictory != null) {
                var hit = pendingVictory.original;
                if (validVictory()) {
                    nativeProof = RangedCompletionCheckpoint.nativeVictory(hit.encounter);
                    try {
                        if (nativeProof != null) {
                            long clear = hit.clearedAt < 0 ? now() : hit.clearedAt;
                            var victory = new Victory(hit.death.event, pendingVictory.fatal, hit.at, now(), clear, nativeProof.receipt);
                            if (publish(Change.VICTORY, null, victory)) pendingVictory = null;
                        }
                    } finally { nativeProof = null; }
                } else if (owner.server.getTickCount() - hit.nativeTick > 40) pendingVictory = null;
            }
            if (checkpoint != null && checkpoint.victory().isPresent() && !checkpoint.completed() && owner.server.getTickCount() >= nextRetry) {
                nextRetry = owner.server.getTickCount() + 100;
                playerProof = RangedCompletionCheckpoint.player(owner, checkpoint);
                try {
                    if (playerProof != null && publish(Change.COMPLETE, null, null)) {
                        owner.sendSystemMessage(Component.literal("Complete Judgment Authority earned through sustained Manifestation, territorial control, Gate coordination and a native dungeon victory."));
                        close();
                    }
                } finally { playerProof = null; }
            }
        }
        void close() { closed = true; ACTIVE.remove(owner, this); medium = null; gate = null; motions.clear(); pendingVictory = null; }
    }

    /** No public constructor or submitted record. The native saved owner
     * consumes this exact privately pending capability once, at this tick. */
    public static final class NativeChange {
        private final Context original;
        private final AuthorityLedger ledger;
        private final Change operation;
        private final Achievement achievement;
        private final Victory victory;
        private final int tick;
        private final long now;
        private NativeChange(Context original, Change operation, Achievement achievement, Victory victory) {
            this.original = original; this.operation = operation; this.achievement = achievement; this.victory = victory;
            ledger = PowerPolicyServer.authorityLedger(original.owner.server); tick = original.owner.server.getTickCount(); now = original.now();
        }
        public MinecraftServer server() { return original.owner.server; }
        public UUID owner() { return original.owner.getUUID(); }
        public UUID identity() { return original.identity; }
        public long startedAt() { return original.startedAt; }
        public LastJudgmentInheritance parent() { return original.parent; }
        public long now() { return now; }
        public Change operation() { return operation; }
        public Achievement achievement() { return achievement; }
        public Victory victory() { return victory; }
        public UUID completionReceipt() { return original.playerProof == null ? null : original.playerProof.receipt; }
        public boolean authenticates(MinecraftServer server, AuthorityLedger expected) {
            if (server != server() || !server.isSameThread() || ledger != expected || original.pending != this || !original.live()
                    || tick != server.getTickCount() || now != original.now() || PowerPolicyServer.authorityLedger(server) != expected
                    || expected.lastJudgments().get(parent().attempt()) != parent()) return false;
            return switch (operation) {
                case ACHIEVEMENT -> achievement != null && original.confirming != null && original.confirming.confirmedCurrent()
                        && original.roomFor(achievement);
                case VICTORY -> victory != null && original.validVictory() && original.nativeProof != null
                        && original.nativeProof.original == original.pendingVictory.original.encounter && original.nativeProof.current()
                        && victory.checkpoint().equals(original.nativeProof.receipt);
                case COMPLETE -> original.checkpoint != null && original.checkpoint.portfolioReady() && original.checkpoint.victory().isPresent()
                        && original.playerProof != null && original.playerProof.original == original.checkpoint && original.playerProof.current();
            };
        }
    }

    static void gravityObserved(ServerPlayer owner, RangedGravityController.CompletionMotion original) {
        if (original == null || !original.current(owner)) return;
        var context = context(owner);
        if (context == null || context.has(Mechanic.TERRITORIAL_CONTROL) || original.history.appliedAt() < context.startedAt) return;
        if (context.motions.size() >= MAX_MOTIONS && !context.motions.containsKey(original.target())) return;
        context.motions.put(original.target(), new Motion(original, owner.server.getTickCount()));
    }
    /** The pinned native callback has finished its own encounter handling.
     * It observes only a currently executing exact paid hit, never a saved tag. */
    public static void nativeDeathHandled(LivingEntity body) {
        if (body == null || !(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var hit = HITS.get(body);
        if (hit != null && hit.current() && hit.encounter.boss && body.isDeadOrDying()) {
            hit.nativeHandled = true;
            if (hit.encounter.instance.completed() && hit.encounter.encounter.completed()) hit.clearedAt = hit.original.now();
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void died(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !level.getServer().isSameThread() || event.isCanceled()) return;
        var hit = HITS.get(event.getEntity());
        if (hit != null && hit.current() && hit.encounter.boss && hit.death == null && event.getSource().getEntity() == hit.original.owner)
            hit.death = new Death(event.getEntity(), event, UUID.randomUUID(), hit.nativeTick, hit.at);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        for (var context : List.copyOf(ACTIVE.values())) if (context.owner.server == event.getServer()) {
            try { context.tick(); }
            catch (RuntimeException unavailable) { LOG.log(System.Logger.Level.WARNING, "Complete Authority checkpoint paused", unavailable); context.close(); }
        }
        if (event.getServer().getTickCount() % 100 == 0) for (var owner : event.getServer().getPlayerList().getPlayers().stream().limit(MAX_ACTORS).toList()) {
            if (!PowerPolicyServer.authorityHealthy(owner.server)) break;
            var saved = PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null);
            if (saved != null && saved.victory().isPresent() && !saved.completed()) context(owner);
        }
    }
    @SubscribeEvent public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) { var context = ACTIVE.get(owner); if (context != null) context.close(); }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        for (var context : List.copyOf(ACTIVE.values())) if (context.owner.server == event.getServer()) context.close();
        HITS.entrySet().removeIf(e -> e.getValue().original.owner.server == event.getServer());
    }
    static boolean qualified(ServerPlayer owner, LastJudgmentInheritance parent) {
        if (!physical(owner) || parent == null || !PowerPolicyServer.authorityHealthy(owner.server)) return false;
        var record = PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null);
        return record != null && record.matches(parent) && record.completed() && record.portfolioReady()
                && record.completion().filter(c -> c.at() <= owner.server.overworld().getGameTime()).isPresent()
                && RangedCompletionCheckpoint.owns(owner, record);
    }
    public static String status(ServerPlayer owner) {
        var parent = RangedLastJudgmentQualification.returnedParent(owner).orElse(null);
        if (parent == null) return "Complete Authority: defeat the Last Judge and return safely before beginning these combat achievements.";
        var record = PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null);
        if (record != null && qualified(owner, parent)) return "Complete Authority earned. Sustained Manifestation, territorial control, Gate coordination and a qualifying dungeon clear are complete.";
        String medium = record != null && record.achievements().containsKey(Mechanic.SUSTAINED_MANIFESTATION) ? "complete" : "land Gaster and Bone hits while sustaining Medium Manifestation";
        String domain = record != null && record.achievements().containsKey(Mechanic.TERRITORIAL_CONTROL) ? "complete" : "move a hostile with gravity inside your sustained Domain, then follow with Gaster or Bones";
        String gate = record != null && record.achievements().containsKey(Mechanic.GATE_COORDINATION) ? "complete" : "have one sustained Gate land both Gaster and Bone attacks on different hostiles";
        String victory = record != null && record.victory().isPresent() ? "victory retained; finishing your saved completion" : "after those achievements, defeat a native dungeon boss with a paid attack and complete its dungeon";
        return "Complete Authority progress — sustained Manifestation: " + medium + "; territorial control: " + domain
                + "; Gate coordination: " + gate + "; qualifying clear: " + victory + ". Use at least three different dungeon hostiles.";
    }
}
