package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.JudgmentAscension;
import com.huntersandgates.policy.JudgmentCompletion;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.release.Alpha1Profile;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import static com.huntersandgates.policy.JudgmentAscension.*;

/** Ordered third and fourth major trials. Original native Complete admits
 * Beyond; its returned descendant admits Divine. Useful paid mechanics and
 * every original body death precede a durable return. No character wallet. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class RangedAscensionTrials {
    private static final String TAG = "huntersgates_judgment_ascension";
    private static final int CUSTODY_TICKS = 1200, ENCOUNTER_TICKS = 36_000;
    private static final IdentityHashMap<MinecraftServer, Session> ACTIVE = new IdentityHashMap<>();
    private static final System.Logger LOG = System.getLogger(RangedAscensionTrials.class.getName());
    // All authored spawn points are within 12 blocks of (.5,.5). Block data
    // alone does not guarantee tracking for a newly inserted persistent body.
    private static final List<ChunkPos> SPAWNS = List.of(new ChunkPos(-1,-1), new ChunkPos(-1,0),
            new ChunkPos(0,-1), new ChunkPos(0,0));
    private static final TicketType<UUID> ROSTER = TicketType.create("huntersgates_ascension_roster",
            UUID::compareTo, 2 * CUSTODY_TICKS + ENCOUNTER_TICKS + 1);
    // Immediate retry can otherwise race the entity unload queued by the
    // previous return. Keep just the four fixed spawn cells briefly warm.
    // Native expiry, one key per position, no player or encounter reference.
    private static final TicketType<ChunkPos> TURNAROUND = TicketType.create(
            "huntersgates_ascension_turnaround", Comparator.comparingLong(ChunkPos::toLong), 80);
    private RangedAscensionTrials() {}
    private enum Step { RESERVE, BUILD, CUSTODY, JOIN, COMBAT, RETURN }
    public enum Change { RESERVE, ARM, ROOM, FAIL, RETURN }

    /** Only the original reserved room constructs an opponent capability. */
    public static final class EnemyPermit implements RangedJudgmentOpponentPermit {
        private final Session original;
        private final Body body;
        private final int baseline, slot;
        private EnemyPermit(Session original, Body body) {
            this.original = original; this.body = body; baseline = original.baseline(); slot = original.bodies.size() - 1;
        }
        @Override public Mob boss() { return body.original; }
        @Override public ServerPlayer challenger() { return original.owner; }
        @Override public UUID attempt() { return original.attempt; }
        @Override public int baseline() { return baseline; }
        public int originalSlot() { return slot; }
        @Override public boolean current() {
            return original.live() && original.bodies.get(body.original.getUUID()) == body && body.permit == this
                    && physical(original.owner) && original.owner.serverLevel() == original.level
                    && body.original.level() == original.level && body.original.isAlive() && !body.original.isRemoved()
                    && !body.original.noPhysics && !body.original.isInvulnerable() && !body.original.isNoAi()
                    && original.parentsCurrent() && (original.step == Step.CUSTODY || original.step == Step.JOIN || original.step == Step.COMBAT)
                    && (!body.added || original.level.getEntity(body.original.getUUID()) == body.original);
        }
        @Override public boolean mayAct() {
            return current() && original.step == Step.COMBAT && body.added && original.combatCurrent()
                    && RangedJobTrial.inside(body.original.position());
        }
    }
    public static Optional<EnemyPermit> enemyPermit(LivingEntity original) {
        if (original == null || !(original.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return Optional.empty();
        var session = ACTIVE.get(level.getServer()); var body = session == null ? null : session.bodies.get(original.getUUID());
        return body != null && body.original == original && body.permit != null && body.permit.current()
                ? Optional.of(body.permit) : Optional.empty();
    }
    private record DeathWitness(Mob body, LivingDeathEvent original, UUID identity, long at, int tick) {}
    private record PaidWitness(FamilyExecution.PaidDamage original, Paid history, DeathWitness fatal) {}
    private static final class Body {
        final Mob original; EnemyPermit permit; boolean added;
        DeathWitness death; PaidWitness paid; Defeat defeated;
        Body(Mob original) { this.original = original; }
    }

    /** Private synchronously pending publication; public records are readouts. */
    public static final class NativeChange {
        private final Session original; private final Change operation; private final AuthorityLedger ledger;
        private final long now; private final int tick;
        private NativeChange(Session original, Change operation, AuthorityLedger ledger) {
            this.original = original; this.operation = operation; this.ledger = ledger;
            now = original.now(); tick = original.server.getTickCount();
        }
        public MinecraftServer server() { return original.server; }
        public Change operation() { return operation; }
        public UUID owner() { return original.owner.getUUID(); }
        public UUID attempt() { return original.attempt; }
        public UUID session() { return original.actorSession; }
        public Kind kind() { return original.kind; }
        public JudgmentCompletion completionParent() { return original.completion; }
        public JudgmentAscension beyondParent() { return original.beyond; }
        public long now() { return now; }
        public double homeX() { return original.home.x; } public double homeY() { return original.home.y; }
        public double homeZ() { return original.home.z; } public float homeYaw() { return original.yaw; }
        public float homePitch() { return original.pitch; }
        public List<UUID> roster() { return List.copyOf(original.bodies.keySet()); }
        public RoomVictory roomVictory() { return original.roomProof; }
        public UUID returnReceipt() { return original.returnProof == null ? null : original.returnProof.receipt; }
        public boolean authenticates(MinecraftServer server, AuthorityLedger expected) {
            if (server != original.server || !server.isSameThread() || expected != ledger || original.pending != this
                    || tick != server.getTickCount() || now != original.now() || !original.live() || !physical(original.owner)
                    || !PowerPolicyServer.authorityHealthy(server) || !RangedJobTrial.adopted(original.owner)
                    || PowerPolicyServer.authorityLedger(server) != expected
                    || expected.judgmentAscensions().get(original.attempt) != original.checkpoint
                    || expected.judgmentCompletions().get(owner()) != original.completion
                    || original.beyond != null && expected.judgmentAscensions().get(original.beyond.attempt()) != original.beyond) return false;
            return switch (operation) {
                case RESERVE -> original.step == Step.RESERVE && original.checkpoint == null && original.parentsCurrent()
                        && original.bodies.isEmpty() && original.owner.serverLevel() == server.overworld()
                        && original.owner.position().equals(original.home) && RangedJobTrial.safe(server.overworld(), original.owner, original.home)
                        && expected.judgmentAscensions().values().stream().noneMatch(record -> record.owner().equals(owner())
                            && (record.returnPending() || record.kind() == kind() && record.returnedVictory()));
                case ARM -> original.step == Step.CUSTODY && original.checkpoint != null && original.checkpoint.state() == State.RESERVED
                        && original.parentsCurrent() && original.solo() && original.ready()
                        && PowerCombat.isCurrentSession(original.owner, original.actorSession) && original.originalRosterPrepared();
                case ROOM -> original.step == Step.COMBAT && original.checkpoint != null && original.checkpoint.state() == State.ARMED
                        && original.roomProof != null && original.roomProof.at() == now && original.confirmedRoom();
                case FAIL -> original.step == Step.RETURN && original.checkpoint != null
                        && (original.checkpoint.state() == State.RESERVED || original.checkpoint.state() == State.ARMED);
                case RETURN -> original.step == Step.RETURN && original.checkpoint != null
                        && (original.checkpoint.state() == State.QUALIFIED || original.checkpoint.state() == State.FAILED_RETURN_PENDING)
                        && original.returnProof != null && original.returnProof.original == original.checkpoint
                        && original.returnProof.owner == original.owner && original.returnProof.current();
            };
        }
    }
    private static boolean physical(ServerPlayer owner) {
        return owner != null && owner.server != null && owner.server.isSameThread() && owner.isAlive() && !owner.isRemoved()
                && !owner.isCreative() && !owner.isSpectator() && !owner.isInvulnerable() && !owner.noPhysics && !HunterMana.isFree(owner)
                && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner && owner.serverLevel().getEntity(owner.getUUID()) == owner;
    }
    public static boolean active(ServerPlayer owner) {
        if (owner == null || owner.server == null || !owner.server.isSameThread()) return false;
        var original = ACTIVE.get(owner.server); return original != null && original.owner == owner;
    }
    public static boolean ownsReturn(ServerPlayer owner) {
        return owner != null && owner.server != null && owner.server.isSameThread() && (active(owner)
                || RangedJobTrial.adopted(owner) && PowerPolicyServer.authorityHealthy(owner.server) && pending(owner).isPresent());
    }
    private static Optional<JudgmentAscension> pending(ServerPlayer owner) {
        return PowerPolicyServer.pendingJudgmentAscension(owner.server, owner.getUUID());
    }
    public record Observation(String step, Kind kind, UUID attempt, int room, List<UUID> roster,
                              Set<Mechanic> useful, boolean control, boolean evasion, int defeated, String reason) {}
    public static Optional<Observation> observe(ServerPlayer owner) {
        if (!active(owner)) return Optional.empty(); var original = ACTIVE.get(owner.server);
        return Optional.of(new Observation(original.step.name(), original.kind, original.attempt, original.room(),
                List.copyOf(original.bodies.keySet()), Set.copyOf(original.useful.keySet()), original.control != null,
                original.evasion != null, (int) original.bodies.values().stream().filter(body -> body.defeated != null).count(), original.reason));
    }
    public static String enter(ServerPlayer owner, Kind kind) {
        if (kind == null || !Alpha1Profile.permitsNewAdvancement("judgment")) return "This Judgment trial is unavailable in the release profile.";
        if (!physical(owner) || !RangedJobTrial.adopted(owner) || !PowerPolicyServer.authorityHealthy(owner.server))
            return "A current native Survival hunter and healthy original Authority history are required.";
        if (pending(owner).isPresent()) { recover(owner); return "Settle the original Judgment ascension return before entering another trial."; }
        var completion = RangedAscensionQualification.completeParent(owner).orElse(null);
        if (completion == null) return "Earn Complete Judgment Authority through the original Last Judgment and ordinary paid dungeon achievements first.";
        var beyond = kind == Kind.DIVINE ? RangedAscensionQualification.beyondParent(owner, completion).orElse(null) : null;
        if (kind == Kind.DIVINE && beyond == null) return "Complete Beyond the Sovereign and return safely before divine qualification.";
        if (!RangedAscensionQualification.supports(kind)) return "The authored original opponent baseline is unavailable.";
        if (PowerPolicyServer.judgmentAscension(owner.server, owner.getUUID(), kind).isPresent())
            return "This original Judgment ascension has already been earned.";
        if (owner.serverLevel() != owner.server.overworld() || owner.isPassenger() || owner.isVehicle()
                || !RangedJobTrial.safe(owner.serverLevel(), owner, owner.position())) return "Enter from safe supported Overworld ground.";
        var level = owner.server.getLevel(RangedJobTrial.DIMENSION);
        if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return "The native hostile Judgment arena is unavailable.";
        if (ACTIVE.containsKey(owner.server) || RangedJudgmentArena.busy(owner.server) || !level.players().isEmpty())
            return "An original solo Judgment encounter or return already owns the arena.";
        var original = new Session(owner, level, kind, completion, beyond, null);
        if (!original.acquire()) return "The original arena and already-loaded home could not be reserved.";
        ACTIVE.put(owner.server, original);
        if (!LastJudgmentNativeCheckpoint.player(owner) || !original.publish(Change.RESERVE)) {
            original.close(); return "Original native admission checkpoints did not settle; no trial or ascension was granted.";
        }
        original.step = Step.BUILD;
        return title(kind) + " admission reserved. Original paid combat, solo custody and ordinary death apply.";
    }
    public static String leave(ServerPlayer owner, boolean abandon) {
        if (active(owner)) { ACTIVE.get(owner.server).returning(abandon ? "Ascension abandoned; no new qualification granted." : "Original ascension return requested."); return "Original ascension return requested."; }
        recover(owner); return "Original ascension return checked.";
    }
    public static String status(ServerPlayer owner) {
        if (owner == null || owner.server == null || !owner.server.isSameThread() || !PowerPolicyServer.authorityHealthy(owner.server))
            return "Original ascension history is unavailable and preserved.";
        if (active(owner)) {
            var s = ACTIVE.get(owner.server);
            return title(s.kind) + ": " + s.step + ", room " + (Math.min(s.room(), s.kind.rooms() - 1) + 1) + "/" + s.kind.rooms() + ". " + s.reason;
        }
        if (pending(owner).isPresent()) return "Original ascension return pending; return to safe Overworld ground to settle it.";
        var earned = RangedAscensionQualification.earned(owner).orElse(null);
        if (earned == RangedDevelopmentLimits.DIVINE) return "God of Judgment: original divine encounter and safe return recorded.";
        if (earned == RangedDevelopmentLimits.TRANSCENDENT) return "Beyond the Sovereign: original three-room victory and safe return recorded. Divine qualification is available.";
        return RangedAscensionQualification.completeParent(owner).isPresent()
                ? "Beyond the Sovereign is available: army pressure, sovereign clash and the original sovereign opponent."
                : "Beyond the Sovereign requires the original earned Complete Authority.";
    }
    private static String title(Kind kind) { return kind == Kind.BEYOND_SOVEREIGN ? "Beyond the Sovereign" : "Divine qualification"; }
    private static final class Session {
        final ServerPlayer owner; final MinecraftServer server; final ServerLevel level;
        final Kind kind; final UUID attempt; final JudgmentCompletion completion; final JudgmentAscension beyond;
        final Vec3 home; final float yaw, pitch;
        final LinkedHashMap<UUID, Body> bodies = new LinkedHashMap<>();
        final EnumMap<Mechanic, Paid> useful = new EnumMap<>(Mechanic.class);
        UUID actorSession; JudgmentAscension checkpoint; RangedJudgmentArena.Lease arena;
        RangedJudgmentHomeCustody.Lease homeCustody; Step step = Step.RESERVE;
        int started, combatStarted = -1, buildCursor; boolean enteredArena, closed, retired;
        String reason = ""; Control control; Evasion evasion; RoomVictory roomProof;
        FamilyDamageObservations.Subscription outcomes; NativeChange pending; RangedAscensionCheckpoint.ReturnProof returnProof;
        Session(ServerPlayer owner, ServerLevel level, Kind kind, JudgmentCompletion completion,
                JudgmentAscension beyond, JudgmentAscension checkpoint) {
            this.owner = owner; server = owner.server; this.level = level; this.kind = kind; this.completion = completion;
            this.beyond = beyond; this.checkpoint = checkpoint;
            attempt = checkpoint == null ? UUID.randomUUID() : checkpoint.attempt();
            actorSession = checkpoint == null ? PowerCombat.castSession(owner) : checkpoint.session();
            home = checkpoint == null ? owner.position() : new Vec3(checkpoint.homeX(), checkpoint.homeY(), checkpoint.homeZ());
            yaw = checkpoint == null ? owner.getYRot() : checkpoint.homeYaw(); pitch = checkpoint == null ? owner.getXRot() : checkpoint.homePitch();
            started = server.getTickCount(); enteredArena = checkpoint != null && owner.serverLevel() == level;
        }
        long now() { return server.overworld().getGameTime(); }
        int room() { return checkpoint == null ? 0 : checkpoint.nextRoom(); }
        int baseline() { return kind == Kind.DIVINE ? 5 : room() == 0 ? 2 : room() == 1 ? 3 : 4; }
        boolean acquire() {
            var type = kind == Kind.DIVINE ? RangedJudgmentArena.Kind.DIVINE : RangedJudgmentArena.Kind.BEYOND_SOVEREIGN;
            arena = RangedJudgmentArena.acquire(owner, attempt, type, this::originalBody).orElse(null);
            if (arena == null) return false;
            try { homeCustody = (checkpoint == null ? RangedJudgmentHomeCustody.admit(owner, attempt, home)
                    : RangedJudgmentHomeCustody.recover(owner, checkpoint)).orElse(null); }
            catch (RuntimeException unavailable) { LOG.log(System.Logger.Level.WARNING, "Original ascension home custody is unavailable", unavailable); }
            if (homeCustody != null) return true; arena.close(); arena = null; return false;
        }
        boolean live() { return !closed && server.isSameThread() && ACTIVE.get(server) == this && arena != null && arena.current(); }
        boolean originalBody(Mob body) { var stored = bodies.get(body.getUUID()); return live() && stored != null && stored.original == body; }
        boolean solo() { return owner.serverLevel() == level && level.players().size() == 1 && level.players().getFirst() == owner; }
        boolean ready() { return RangedPlayerSessions.ready(owner).filter(r -> r.current(owner)).isPresent(); }
        boolean parentsCurrent() {
            return RangedAscensionQualification.completeParent(owner).orElse(null) == completion
                    && (kind == Kind.BEYOND_SOVEREIGN || RangedAscensionQualification.beyondParent(owner, completion).orElse(null) == beyond);
        }
        boolean parentRecordsCurrent() {
            var ledger = PowerPolicyServer.authorityLedger(server);
            return ledger.judgmentCompletions().get(owner.getUUID()) == completion
                    && (beyond == null || ledger.judgmentAscensions().get(beyond.attempt()) == beyond)
                    && RangedJobTrial.completedNativeJob(owner);
        }
        boolean combatCurrent() {
            return live() && step == Step.COMBAT && physical(owner) && solo() && RangedJobTrial.inside(owner.position())
                    && parentsCurrent() && ready() && PowerCombat.isCurrentSession(owner, actorSession)
                    && PowerPolicyServer.authorityHealthy(server) && checkpoint != null && checkpoint.state() == State.ARMED
                    && PowerPolicyServer.authorityLedger(server).judgmentAscensions().get(attempt) == checkpoint;
        }
        boolean publish(Change operation) {
            if (!live() || pending != null || !PowerPolicyServer.authorityHealthy(server)) return false;
            pending = new NativeChange(this, operation, PowerPolicyServer.authorityLedger(server));
            try {
                if (!PowerPolicyServer.publishJudgmentAscension(pending)) return false;
                checkpoint = PowerPolicyServer.authorityLedger(server).judgmentAscensions().get(attempt); return checkpoint != null;
            } finally { pending = null; }
        }
        boolean originalRosterPrepared() {
            return bodies.size() == kind.rosterSize(room()) && bodies.values().stream().allMatch(body -> !body.added
                    && body.original.isAlive() && !body.original.isRemoved() && body.original.level() == level
                    && !body.original.noPhysics && !body.original.isNoAi() && !body.original.isInvulnerable()
                    && (baseline() == 2 || body.permit != null && body.permit.current()));
        }
        boolean prepareRoom() {
            if (!bodies.isEmpty()) return originalRosterPrepared();
            int count = kind.rosterSize(room());
            for (int i = 0; i < count; i++) {
                Mob actor = baseline() == 2 ? EntityType.HUSK.create(level) : RangedLastJudgeBoss.create(level);
                if (actor == null) return false;
                actor.setUUID(UUID.randomUUID()); actor.setPersistenceRequired(); actor.setCanPickUpLoot(false); actor.setTarget(owner);
                actor.getPersistentData().putUUID(TAG, attempt); actor.getPersistentData().putBoolean("huntersgates_mastery_farm", true);
                if (baseline() == 2) {
                    var health = actor.getAttribute(Attributes.MAX_HEALTH); if (health == null) return false;
                    health.setBaseValue(160); actor.setHealth(actor.getMaxHealth());
                }
                var body = new Body(actor); bodies.put(actor.getUUID(), body);
                if (baseline() != 2) body.permit = new EnemyPermit(this, body);
                boolean placed = false;
                for (int candidate = 0; candidate < 24 && !placed; candidate++) {
                    double angle = (i + .5 + (candidate % 8) / 8.0) * Math.PI * 2 / count;
                    double radius = 12 - 4 * (candidate / 8);
                    actor.moveTo(.5 + Math.cos(angle) * radius, RangedJobTrial.FEET, .5 + Math.sin(angle) * radius, 0, 0);
                    var toward = owner.position().subtract(actor.position());
                    float facing = (float) (Math.toDegrees(Math.atan2(toward.z, toward.x)) - 90);
                    actor.setYRot(facing); actor.setYBodyRot(facing); actor.setYHeadRot(facing);
                    placed = level.noCollision(actor, actor.getBoundingBox()) && !level.containsAnyLiquid(actor.getBoundingBox())
                            && PowerCombat.hasLoadedBlockSupport(level, actor) && RangedJobTrial.inside(actor.position())
                            && bodies.values().stream().allMatch(other -> other == body || !other.original.getBoundingBox().intersects(actor.getBoundingBox()));
                }
                if (!placed) return false;
            }
            return originalRosterPrepared();
        }
        void paid(FamilyExecution.PaidDamage paid) {
            if (!combatCurrent() || paid == null || !paid.current() || paid.actor() != owner || paid.entryManaPaid() <= 0
                    || paid.nativeInvocation() == null || paid.controller() == null || !Double.isFinite(paid.actualHealthAndAbsorptionLost())
                    || paid.actualHealthAndAbsorptionLost() <= 0) return;
            var body = bodies.get(paid.originalTarget().getUUID());
            if (body == null || body.original != paid.originalTarget() || level.getEntity(body.original.getUUID()) != body.original) return;
            var route = RangedLegacyRoutes.route(paid.abilityId()).orElse(null);
            if (route == null || !Set.of(RangedLegacyRoutes.Destination.GASTER_DOMINION, RangedLegacyRoutes.Destination.BONE_DOMINION,
                    RangedLegacyRoutes.Destination.SOUL_GRAVITY, RangedLegacyRoutes.Destination.FINAL_VERDICT).contains(route.destination())) return;
            var fact = new Paid(paid.event(), paid.controller(), paid.nativeInvocation(), paid.abilityId(), body.original.getUUID(),
                    paid.entryManaPaid(), paid.actualHealthAndAbsorptionLost(), now());
            var fatal = !body.original.isAlive() && body.death != null && body.death.body == body.original
                    && body.death.tick == paid.nativeServerTick() && !body.death.original.isCanceled()
                    && body.death.original.getSource().getEntity() == owner ? body.death : null;
            body.paid = new PaidWitness(paid, fact, fatal);
            Mechanic mechanic = switch (route.destination()) {
                case GASTER_DOMINION -> Mechanic.GASTER; case BONE_DOMINION -> Mechanic.BONES;
                case FINAL_VERDICT -> Mechanic.JUDGMENT; default -> null;
            };
            if (mechanic != null && requiredMechanics(kind, room()).contains(mechanic)) useful.putIfAbsent(mechanic, fact);
        }
        boolean confirmed(Body body) {
            var paid = body.paid; var death = body.death;
            return combatCurrent() && paid != null && death != null && paid.fatal == death && death.body == body.original
                    && death.original.getEntity() == body.original && !death.original.isCanceled()
                    && death.original.getSource().getEntity() == owner && death.at == paid.history.at() && now() > death.at
                    && !body.original.isAlive() && body.original.deathTime > 0 && !body.original.isRemoved()
                    && level.getEntity(body.original.getUUID()) == body.original && paid.original.actor() == owner
                    && paid.original.originalTarget() == body.original && paid.original.nativeServerTick() == death.tick;
        }
        boolean mechanicsComplete() {
            return useful.keySet().equals(requiredMechanics(kind, room())) && (!requiresControl(kind, room()) || control != null)
                    && (!requiresEvasion(kind, room()) || evasion != null);
        }
        boolean confirmedRoom() {
            return combatCurrent() && bodies.size() == kind.rosterSize(room()) && mechanicsComplete()
                    && bodies.values().stream().allMatch(body -> body.defeated != null && !body.original.isAlive()
                        && (level.getEntity(body.original.getUUID()) == null || level.getEntity(body.original.getUUID()) == body.original));
        }
        void tick() {
            if (!live()) return;
            if (!physical(owner) || !PowerPolicyServer.authorityHealthy(server) || checkpoint == null
                    || PowerPolicyServer.authorityLedger(server).judgmentAscensions().get(attempt) != checkpoint) { close(); return; }
            // Real dimension travel temporarily retires native cast custody.
            // Keep the exact durable parents while CUSTODY waits for Ready;
            // ARM and all combat still recheck full current qualification.
            if (step != Step.RETURN && !parentRecordsCurrent()) { returning("Original native qualification changed; return retained."); return; }
            int tick = server.getTickCount();
            if (step != Step.COMBAT && step != Step.RETURN && tick - started > CUSTODY_TICKS) { returning("Original encounter custody did not settle."); return; }
            if (step != Step.RETURN && combatStarted >= 0 && tick - combatStarted > ENCOUNTER_TICKS) { returning("The authored thirty-minute encounter deadline expired."); return; }
            switch (step) {
                case RESERVE -> returning("Original ascension admission was interrupted.");
                case BUILD -> buildArena(tick);
                case CUSTODY -> armRoom(tick);
                case JOIN -> finishJoin(tick);
                case COMBAT -> combat(tick);
                case RETURN -> finishReturn();
            }
        }
        void buildArena(int tick) {
            if (!homeCustody.ready()) { reason = homeCustody.reason(); return; }
            if (!level.players().isEmpty()) { returning("Solo arena custody changed during preparation."); return; }
            // Acquire the fixed native spawn cells before writing the arena.
            // Never transport the player into a room that cannot track its roster.
            if (!spawnReady()) { reason = "Waiting for the native spawn area before arena construction."; return; }
            reason = "Building the original trial arena.";
            buildCursor = RangedJobTrial.build(level, buildCursor);
            if (buildCursor < (2 * RangedJobTrial.RADIUS + 1) * (2 * RangedJobTrial.RADIUS + 1) * 18) return;
            if (owner.serverLevel() != server.overworld() || !owner.position().equals(home) || !RangedJobTrial.safe(server.overworld(), owner, home)) {
                returning("Original admission position changed."); return;
            }
            if (!ready()) { reason = "Waiting for player readiness before arena travel."; return; }
            reason = "";
            PowerCombat.clear(owner); owner.stopRiding(); owner.teleportTo(level, .5, RangedJobTrial.FEET, -10.5, 0, 0);
            if (owner.serverLevel() != level) { returning("Original ascension travel did not complete."); return; }
            enteredArena = true; owner.setDeltaMovement(Vec3.ZERO); owner.fallDistance = 0; step = Step.CUSTODY; started = tick;
        }
        final Set<ChunkPos> held = new LinkedHashSet<>();
        boolean spawnReady() {
            for (var chunk : SPAWNS) {
                if (held.add(chunk)) level.getChunkSource().addRegionTicket(ROSTER, chunk, 2, attempt);
            }
            for (var chunk : SPAWNS) {
                if (!level.areEntitiesLoaded(chunk.toLong())
                        || !level.isPositionEntityTicking(chunk.getMiddleBlockPosition(RangedJobTrial.FEET))) return false;
            }
            return true;
        }
        void releaseSpawns() {
            var source = level.getChunkSource();
            try {
                if (enteredArena && step == Step.RETURN && live() && !server.isStopped()
                        && owner.serverLevel() == level && held.size() == SPAWNS.size()) {
                    for (var chunk : held) source.addRegionTicket(TURNAROUND, chunk, 2, chunk);
                }
            } finally {
                for (var chunk : held) source.removeRegionTicket(ROSTER, chunk, 2, attempt);
                held.clear();
            }
        }
        void armRoom(int tick) {
            if (!solo() || !RangedJobTrial.inside(owner.position())) { returning("Original solo arena custody changed."); return; }
            if (!ready()) return;
            if (!spawnReady()) { reason = "Waiting for native opponent spawn chunks to tick."; return; }
            if (tick - started < 40) return;
            if (room() == 0) actorSession = PowerCombat.castSession(owner);
            else if (!PowerCombat.isCurrentSession(owner, actorSession)) { returning("Original room session changed."); return; }
            if (!prepareRoom()) { returning("The original authored roster has no clear native spawn positions."); return; }
            if (!publish(Change.ARM)) { close(); return; }
            for (var body : bodies.values()) {
                if (body.permit != null && !RangedLastJudgeBoss.initialize(body.permit)
                        || !level.noCollision(body.original, body.original.getBoundingBox()) || level.containsAnyLiquid(body.original.getBoundingBox())
                        || !level.addFreshEntity(body.original)) { returning("An original authored opponent could not enter native custody."); return; }
                body.added = true;
            }
            // Native insertion is one operation; tracked visibility may settle
            // on a later tick. The existing custody budget covers that wait.
            // No body/resource is reconstructed, reinitialized or inserted twice.
            step = Step.JOIN; finishJoin(tick);
        }
        void finishJoin(int tick) {
            if (!solo() || !RangedJobTrial.inside(owner.position()) || !PowerCombat.isCurrentSession(owner, actorSession)
                    || bodies.size() != kind.rosterSize(room())) {
                returning("Original actor or roster custody changed during native join."); return;
            }
            boolean waiting = false;
            for (var body : bodies.values()) {
                var original = body.original;
                if (!body.added || !original.isAlive() || original.isRemoved() || original.level() != level
                        || !RangedJobTrial.inside(original.position()) || original.isNoAi() || original.noPhysics || original.isInvulnerable()) {
                    returning("An original opponent did not retain its native join custody."); return;
                }
                var tracked = level.getEntity(original.getUUID());
                if (tracked != null && tracked != original) { returning("An original opponent was replaced during native join."); return; }
                if (tracked == null || !level.isPositionEntityTicking(original.blockPosition())) waiting = true;
            }
            if (waiting) { reason = "Waiting for the original roster's native entity tracking."; return; }
            if (!ready()) { reason = "Waiting for original actor custody after the native roster join."; return; }
            if (!parentsCurrent() || bodies.values().stream().anyMatch(body -> baseline() != 2 && (body.permit == null || !body.permit.current()))) {
                returning("Original earned parents or opponent permits changed during native join."); return;
            }
            step = Step.COMBAT; started = tick; reason = ""; if (combatStarted < 0) combatStarted = tick;
            outcomes = FamilyDamageObservations.open(owner, this::combatCurrent,
                    target -> target instanceof Mob mob && originalBody(mob), this::paid).orElse(null);
            if (outcomes == null) { returning("Original paid room observation is unavailable."); return; }
            tell(owner, roomInstruction(kind, room()));
        }
        void combat(int tick) {
            if (!combatCurrent()) { returning("Original solo actor or combat custody changed."); return; }
            for (var body : bodies.values()) {
                if (body.death != null && body.death.original.isCanceled()) body.death = null;
                if (body.defeated != null) {
                    if (body.original.isAlive() || level.getEntity(body.original.getUUID()) != null
                            && level.getEntity(body.original.getUUID()) != body.original) { returning("An original defeated body was replaced or revived."); return; }
                    continue;
                }
                if (confirmed(body)) body.defeated = new Defeat(body.original.getUUID(), body.paid.history,
                        body.death.identity, body.death.at, now());
                else if (body.original.isRemoved() || !RangedJobTrial.inside(body.original.position())) { returning("An original opponent left native custody."); return; }
                else if (!body.original.isAlive()) {
                    if (body.death == null || body.paid == null || body.paid.fatal != body.death
                            || tick - body.death.tick > 40) { returning("An original paid opponent death was not confirmed."); return; }
                } else if (body.permit != null) RangedLastJudgeBoss.tick(body.permit);
            }
            if (bodies.values().stream().allMatch(body -> body.defeated != null)) {
                if (!mechanicsComplete()) { returning("The original opponents were defeated without every required useful paid mechanic."); return; }
                roomProof = new RoomVictory(room(), List.copyOf(bodies.keySet()), useful, control, evasion,
                        bodies.values().stream().map(body -> body.defeated).toList(), now());
                try { if (!publish(Change.ROOM)) { close(); return; } }
                finally { roomProof = null; }
                retireRoom();
                if (checkpoint.state() == State.QUALIFIED) returning("Every original authored room is complete. Saving the original safe return.");
                else { step = Step.CUSTODY; started = tick; reason = "Preparing the next authored room without resetting resources or cooldowns."; }
            }
        }
        void returning(String message) { if (!live()) return; step = Step.RETURN; reason = message; retire(); started = server.getTickCount(); }
        void finishReturn() {
            if (checkpoint.state() == State.RESERVED || checkpoint.state() == State.ARMED) {
                if (!publish(Change.FAIL)) { close(); return; }
            }
            if (owner.serverLevel() == level) {
                if (!homeCustody.ready()) { reason = homeCustody.reason(); return; }
                var at = RangedJobTrial.returnPosition(server.overworld(), owner, home);
                if (at == null) { reason = "No loaded safe original home is available; return custody is retained."; return; }
                owner.stopRiding(); owner.teleportTo(server.overworld(), at.x, at.y, at.z, yaw, pitch);
                owner.setDeltaMovement(Vec3.ZERO); owner.fallDistance = 0;
            }
            if (owner.serverLevel() != server.overworld() || !RangedJobTrial.safe(server.overworld(), owner, owner.position())) {
                reason = "Reach safe supported Overworld ground to settle the original return."; return;
            }
            returnProof = RangedAscensionCheckpoint.returned(owner, checkpoint).orElse(null);
            if (returnProof == null) { reason = "The original native player return checkpoint has not settled."; return; }
            if (!publish(Change.RETURN)) { close(); return; }
            tell(owner, checkpoint.returnedVictory() ? title(kind) + " complete. Original victory and safe return are recorded." : reason);
            close();
        }
        void retireRoom() {
            if (outcomes != null) { outcomes.close(); outcomes = null; }
            for (var body : bodies.values()) {
                if (body.permit != null) RangedLastJudgeBoss.close(body.permit);
                if (!body.original.isRemoved()) body.original.discard();
            }
            bodies.clear(); useful.clear(); control = null; evasion = null;
        }
        void retire() {
            if (retired) return;
            retired = true;
            try { retireRoom(); } finally { releaseSpawns(); }
            if (enteredArena && PowerCombat.isCurrentSession(owner, actorSession)) {
                RangedCombatRuntime.current(owner).ifPresent(RangedCombatRuntime::finishTrialSources); PowerCombat.clear(owner);
            }
        }
        void close() {
            if (closed) return; closed = true; ACTIVE.remove(server, this);
            try {
                retire();
                if (checkpoint != null && physical(owner) && owner.serverLevel() == level) {
                    var at = RangedJobTrial.returnPosition(server.overworld(), owner, home);
                    if (at != null) { owner.stopRiding(); owner.teleportTo(server.overworld(), at.x, at.y, at.z, yaw, pitch);
                        owner.setDeltaMovement(Vec3.ZERO); owner.fallDistance = 0; LastJudgmentNativeCheckpoint.player(owner); }
                }
            } finally { try { if (homeCustody != null) homeCustody.close(); } finally { if (arena != null) arena.close(); } }
        }
    }
    static void gravityOutcome(ServerPlayer owner, RangedGravityController.AscensionMotion original) {
        if (!active(owner) || original == null) return; var session = ACTIVE.get(owner.server);
        if (!session.combatCurrent() || !requiresControl(session.kind, session.room()) || session.control != null || !original.current(owner)) return;
        var body = session.bodies.get(original.target().getUUID());
        if (body != null && body.original == original.target() && original.history().appliedAt() >= session.checkpoint.armedAt())
            session.control = original.history();
    }
    static void evasionOutcome(ServerPlayer owner, RangedLastJudgeBoss.ResolvedEvasion original) {
        if (!active(owner) || original == null) return; var session = ACTIVE.get(owner.server);
        if (!session.combatCurrent() || !requiresEvasion(session.kind, session.room()) || session.evasion != null || !original.current(owner)) return;
        var body = session.bodies.get(original.attacker().getUUID());
        if (body != null && body.original == original.attacker() && original.history().movedAt() >= session.checkpoint.armedAt())
            session.evasion = original.history();
    }
    private static void recover(ServerPlayer owner) {
        if (!physical(owner) || !RangedJobTrial.adopted(owner) || !PowerPolicyServer.authorityHealthy(owner.server)
                || ACTIVE.containsKey(owner.server) || RangedJudgmentArena.busy(owner.server)) return;
        var saved = pending(owner).orElse(null); if (saved == null) return;
        var completion = PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID()).orElse(null);
        var beyond = saved.beyondAttempt().map(id -> PowerPolicyServer.authorityLedger(owner.server).judgmentAscensions().get(id)).orElse(null);
        if (completion == null || !saved.matches(completion, beyond)) return;
        var level = owner.server.getLevel(RangedJobTrial.DIMENSION); if (level == null) return;
        var session = new Session(owner, level, saved.kind(), completion, beyond, saved); if (!session.acquire()) return;
        session.step = Step.RETURN; session.reason = "Interrupted original ascension recovered; earned history and return preserved.";
        ACTIVE.put(owner.server, session);
    }
    static String roomInstruction(Kind kind, int room) {
        kind.rosterSize(room);
        if (kind == Kind.DIVINE) return "Divine qualification: defeat the original divine opponent with useful paid Final Verdict, Gaster and a resolved paid evasion.";
        return switch (room) {
            case 0 -> "Army pressure: defeat all eight original challengers, landing useful paid Gaster and Bone attacks.";
            case 1 -> "Sovereign clash: defeat all three original opponents after useful paid gravity displacement and a resolved paid evasion.";
            default -> "Beyond the Sovereign: defeat the original sovereign with useful paid Final Verdict and Gaster attacks.";
        };
    }
    private static boolean trialEntity(Entity body) { return body != null && body.level().dimension().equals(RangedJobTrial.DIMENSION) && body.getPersistentData().contains(TAG); }
    private static void tell(ServerPlayer owner, String message) { if (message != null && !message.isBlank()) owner.sendSystemMessage(Component.literal(message)); }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var session = ACTIVE.get(event.getServer());
        if (session != null) try { session.tick(); } catch (RuntimeException interrupted) {
            LOG.log(System.Logger.Level.ERROR, "Original ascension interrupted; history and return retained", interrupted);
            session.returning("Original ascension interrupted; safe return retained.");
        }
        if (event.getServer().getTickCount() % 100 == 0 && !RangedJudgmentArena.busy(event.getServer()))
            for (var owner : List.copyOf(event.getServer().getPlayerList().getPlayers())) { recover(owner); if (RangedJudgmentArena.busy(event.getServer())) break; }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void died(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        var session = ACTIVE.get(level.getServer()); if (session == null || event.isCanceled()) return;
        if (event.getEntity() == session.owner) { session.close(); return; }
        var body = session.bodies.get(event.getEntity().getUUID());
        if (session.step == Step.COMBAT && body != null && event.getEntity() == body.original && body.death == null)
            body.death = new DeathWitness(body.original, event, UUID.randomUUID(), session.now(), session.server.getTickCount());
    }
    @SubscribeEvent public static void drops(LivingDropsEvent event) { if (trialEntity(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent public static void xp(LivingExperienceDropEvent event) { if (trialEntity(event.getEntity())) event.setDroppedExperience(0); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner && active(owner)) ACTIVE.get(owner.server).close();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { var session = ACTIVE.get(event.getServer()); if (session != null) session.close(); }
}
