package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.LastJudgmentInheritance;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.release.Alpha1Profile;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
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

/** Original solo Last Judgment owner. Paid native player outcomes and an actual
 * uncanceled original boss death are required before a durable return can
 * publish initial Authority. Phase names, copied tags and diagnostic readouts
 * never enter the writer. No player resources or skills are reset or granted. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class RangedLastJudgmentTrial {
    private static final String TAG = "huntersgates_last_judgment";
    private static final int CUSTODY_TICKS = 1200, ENCOUNTER_TICKS = 12_000;
    // This one authored spawn is across the chunk boundary from the
    // arrival pad. Loaded terrain alone cannot guarantee entity tracking.
    private static final BlockPos SPAWN = new BlockPos(0, RangedJobTrial.FEET, 8);
    private static final ChunkPos SPAWN_CHUNK = new ChunkPos(SPAWN);
    private static final TicketType<UUID> JUDGE = TicketType.create("huntersgates_last_judge",
            UUID::compareTo, CUSTODY_TICKS + ENCOUNTER_TICKS + 1);
    private static final IdentityHashMap<MinecraftServer, Session> ACTIVE = new IdentityHashMap<>();
    private static final System.Logger LOG = System.getLogger(RangedLastJudgmentTrial.class.getName());
    private RangedLastJudgmentTrial() {}

    private enum Step { RESERVE, BUILD, CUSTODY, JOIN, COMBAT, RETURN }
    public enum Change { RESERVE, ARM, DEFEAT, FAIL, RETURN }

    /** Opaque body capability. Cleanup may use a previously issued instance;
     * initialization and every action must separately require current/mayAct. */
    public static final class BossPermit implements RangedJudgmentOpponentPermit {
        private final Session original;
        private final Mob body;
        private String refusal = "none";
        private BossPermit(Session original, Mob body) { this.original = original; this.body = body; }
        public Mob boss() { return body; }
        public ServerPlayer challenger() { return original.owner; }
        public UUID attempt() { return original.attempt; }
        public int baseline() { return LastJudgmentInheritance.BASELINE_VERSION; }
        public boolean current() {
            // Retain the original short-circuit order. This diagnostic cannot
            // grant ownership, retry initialization, or revive a retired body.
            refusal = !original.live() ? "original arena lease"
                    : original.boss != body ? "original body identity"
                    : original.permit != this ? "original permit identity"
                    : !physical(original.owner) ? "original physical player"
                    : original.owner.serverLevel() != original.level ? "original player world"
                    : body.level() != original.level ? "original body world"
                    : !body.getUUID().equals(original.bossId) ? "original body UUID"
                    : !body.isAlive() ? "living original body"
                    : body.isRemoved() ? "removed original body"
                    : body.noPhysics ? "ordinary body physics"
                    : body.isInvulnerable() ? "ordinary body vulnerability"
                    : body.isNoAi() ? "ordinary body AI"
                    : !RangedJobTrial.completedNativeJob(original.owner) ? "original completed Job"
                    : original.step != Step.CUSTODY && original.step != Step.JOIN && original.step != Step.COMBAT ? "original encounter phase"
                    : original.bossAdded && original.level.getEntity(body.getUUID()) != body ? "original tracked native body"
                    : "none";
            return refusal.equals("none");
        }
        public boolean mayAct() {
            if (!current()) return false;
            refusal = original.step != Step.COMBAT ? "original combat phase"
                    : !original.bossAdded ? "original native join"
                    : !original.combatCurrent() ? "original actor combat custody"
                    : !RangedJobTrial.inside(body.position()) ? "original arena boundary" : "none";
            return refusal.equals("none");
        }
    }

    public static Optional<BossPermit> bossPermit(LivingEntity body) {
        if (body == null || !(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return Optional.empty();
        var session = ACTIVE.get(level.getServer());
        return session != null && session.boss == body && session.permit != null && session.permit.current()
                ? Optional.of(session.permit) : Optional.empty();
    }

    private record PaidWitness(FamilyExecution.PaidDamage original, long at, DeathWitness fatalDeath) {}
    private record DeathWitness(Mob original, LivingDeathEvent event, UUID identity, long at, int tick) {}

    /** Only Session.publish creates this object. Public methods are readouts of
     * that same live capability; there is no constructor or DTO admission API. */
    public static final class NativeChange {
        private final Session original;
        private final Change operation;
        private final AuthorityLedger ledger;
        private final long now;
        private final int nativeTick;
        private NativeChange(Session original, Change operation, AuthorityLedger ledger) {
            this.original = original; this.operation = operation; this.ledger = ledger;
            now = original.server.overworld().getGameTime(); nativeTick = original.server.getTickCount();
        }
        public MinecraftServer server() { return original.server; }
        public Change operation() { return operation; }
        public UUID owner() { return original.owner.getUUID(); }
        public UUID attempt() { return original.attempt; }
        public UUID boss() { return original.bossId; }
        public UUID session() { return original.actorSession; }
        public long now() { return now; }
        public double homeX() { return original.home.x; } public double homeY() { return original.home.y; }
        public double homeZ() { return original.home.z; } public float homeYaw() { return original.yaw; }
        public float homePitch() { return original.pitch; }
        public FamilyExecution.PaidDamage paidDamage() { return original.paid == null ? null : original.paid.original(); }
        public long paidAt() { return original.paid == null ? -1 : original.paid.at(); }
        public UUID deathEvent() { return original.death == null ? null : original.death.identity(); }
        public long diedAt() { return original.death == null ? -1 : original.death.at(); }
        public UUID returnReceipt() { return original.returnProof == null ? null : original.returnProof.receipt; }
        public boolean authenticates(MinecraftServer server, AuthorityLedger expected) {
            if (server != original.server || !server.isSameThread() || expected != ledger
                    || original.pendingChange != this || nativeTick != server.getTickCount()
                    || now != server.overworld().getGameTime() || !original.live() || !physical(original.owner)
                    || !PowerPolicyServer.authorityHealthy(server) || !RangedJobTrial.adopted(original.owner)
                    || PowerPolicyServer.authorityLedger(server) != expected
                    || expected.lastJudgments().get(original.attempt) != original.checkpoint) return false;
            return switch (operation) {
                case RESERVE -> original.step == Step.RESERVE && original.checkpoint == null
                        && RangedJobTrial.completedNativeJob(original.owner) && original.owner.serverLevel() == server.overworld()
                        && original.owner.position().equals(original.home) && RangedJobTrial.safe(server.overworld(), original.owner, original.home)
                        && expected.lastJudgmentInheritance(PowerHolder.player(owner())).isEmpty()
                        && !expected.lastJudgmentReturnPending(PowerHolder.player(owner()));
                case ARM -> original.step == Step.CUSTODY && original.checkpoint != null
                        && original.checkpoint.state() == LastJudgmentInheritance.State.RESERVED && original.permit != null
                        && original.permit.current() && original.solo() && original.ready()
                        && PowerCombat.isCurrentSession(original.owner, original.actorSession);
                case DEFEAT -> original.step == Step.COMBAT && original.checkpoint != null
                        && original.checkpoint.state() == LastJudgmentInheritance.State.ARMED && original.confirmedDeath();
                case FAIL -> original.step == Step.RETURN && original.checkpoint != null
                        && (original.checkpoint.state() == LastJudgmentInheritance.State.RESERVED
                            || original.checkpoint.state() == LastJudgmentInheritance.State.ARMED);
                case RETURN -> original.step == Step.RETURN && original.checkpoint != null
                        && (original.checkpoint.state() == LastJudgmentInheritance.State.DEFEATED
                            || original.checkpoint.state() == LastJudgmentInheritance.State.FAILED_RETURN_PENDING)
                        && original.returnProof != null && original.returnProof.original == original.checkpoint
                        && original.returnProof.owner == original.owner && original.returnProof.current();
            };
        }
    }

    private static boolean physical(ServerPlayer p) {
        return p != null && p.server != null && p.server.isSameThread() && p.isAlive() && !p.isRemoved()
                && !p.isCreative() && !p.isSpectator() && !p.isInvulnerable() && !p.noPhysics && !HunterMana.isFree(p)
                && p.server.getPlayerList().getPlayer(p.getUUID()) == p && p.serverLevel().getEntity(p.getUUID()) == p;
    }
    public static boolean active(ServerPlayer p) {
        if (p == null || p.server == null || !p.server.isSameThread()) return false;
        var original = ACTIVE.get(p.server); return original != null && original.owner == p;
    }
    public record Observation(String step, UUID attempt, UUID boss, String checkpoint, boolean paidDamage,
                              boolean deathObserved, boolean originalBodyPresent, String reason) {}
    public record HomeObservation(UUID attempt, int heldChunks, List<Long> originalChunks, String status) {}
    /** Read-only native custody diagnostics; never a request to load a place. */
    public static Optional<HomeObservation> observeHome(ServerPlayer p) {
        if (!active(p)) return Optional.empty(); var s=ACTIVE.get(p.server);
        return s.homeCustody==null?Optional.empty():Optional.of(new HomeObservation(s.attempt,s.homeCustody.heldChunks(),
                s.homeCustody.chunks().stream().map(net.minecraft.world.level.ChunkPos::toLong).toList(),s.homeCustody.reason()));
    }
    /** Diagnostics only. No writer or callback accepts this readout as evidence. */
    public static Optional<Observation> observe(ServerPlayer p) {
        if (!active(p)) return Optional.empty(); var s = ACTIVE.get(p.server);
        return Optional.of(new Observation(s.step.name(), s.attempt, s.bossId, s.checkpoint == null ? "" : s.checkpoint.state().name(),
                s.paid != null, s.death != null, s.boss != null && s.level.getEntity(s.bossId) == s.boss, s.reason));
    }
    public static boolean ownsReturn(ServerPlayer p) {
        return p != null && p.server != null && p.server.isSameThread() && (active(p)
                || RangedJobTrial.adopted(p) && PowerPolicyServer.authorityHealthy(p.server)
                && PowerPolicyServer.lastJudgmentReturnPending(p.server, p.getUUID()));
    }

    public static String enter(ServerPlayer p) {
        if (!Alpha1Profile.permitsNewAdvancement("judgment")) return "The Last Judgment is unavailable in this release profile.";
        if (!physical(p) || !RangedJobTrial.completedNativeJob(p)) return "Earn and claim the native Soul Warden Job before entering the Last Judgment.";
        if (!RangedLastJudgeBoss.supportsBaseline(LastJudgmentInheritance.BASELINE_VERSION)) return "The authored Last Judge encounter is unavailable.";
        if (!PowerPolicyServer.authorityHealthy(p.server)) return "Original Authority history is unavailable and has been preserved.";
        if (PowerPolicyServer.lastJudgmentReturnPending(p.server, p.getUUID())) { recover(p); return "Settle the original Last Judgment return before entering again."; }
        if (PowerPolicyServer.lastJudgmentInheritance(p.server, p.getUUID()).isPresent()) return "Your original Last Judgment inheritance is already recorded.";
        if (p.serverLevel() != p.server.overworld() || p.isPassenger() || p.isVehicle() || !RangedJobTrial.safe(p.serverLevel(), p, p.position()))
            return "Enter from safe supported Overworld ground.";
        var level = p.server.getLevel(RangedJobTrial.DIMENSION);
        if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return "The native hostile Judgment arena is unavailable.";
        if (ACTIVE.containsKey(p.server) || RangedJudgmentArena.busy(p.server) || !level.players().isEmpty()) return "A solo Judgment encounter or return already owns the arena.";
        var session = new Session(p, level, null);
        if (!session.acquire()) return "The original arena and already-loaded home return custody could not be reserved.";
        ACTIVE.put(p.server, session);
        if (!LastJudgmentNativeCheckpoint.player(p) || !session.publish(Change.RESERVE)) {
            session.close(); return "Original admission checkpoints did not settle; no encounter or inheritance was granted.";
        }
        session.step = Step.BUILD;
        return "Last Judgment admission reserved. Preparing the original arena; ordinary costs and death apply.";
    }
    public static String leave(ServerPlayer p, boolean abandon) {
        if (active(p)) { ACTIVE.get(p.server).returning(abandon ? "Last Judgment abandoned; no new inheritance granted." : "Returning from the Last Judgment."); return "Original Last Judgment return requested."; }
        recover(p); return "Original Last Judgment return checked.";
    }
    public static String status(ServerPlayer p) {
        if (p == null || p.server == null || !p.server.isSameThread() || !PowerPolicyServer.authorityHealthy(p.server))
            return "Original Last Judgment history is unavailable and preserved.";
        var live = ACTIVE.get(p.server);
        if (live != null && live.owner == p) return "Last Judgment: " + live.step + ". " + live.reason;
        if (PowerPolicyServer.lastJudgmentInheritance(p.server, p.getUUID()).isPresent())
            return RangedLastJudgmentQualification.returnedStage(p).isPresent()
                    ? "Last Judgment: original victory and return recorded; initial Authority inherited."
                    : "Last Judgment history is recorded; current native ownership or return-receipt custody has not settled.";
        return PowerPolicyServer.lastJudgmentReturnPending(p.server, p.getUUID())
                ? "Last Judgment: original return pending." : "Last Judgment: not completed. Earned native Job required.";
    }

    /** Source support and exact original saved-owner identity after restart.
     * This never accepts a decoded copy, player NBT or a phase readout. */
    static boolean supportsCertificate(MinecraftServer server, LastJudgmentInheritance original) {
        return server != null && server.isSameThread() && original != null && original.returnedVictory()
                && RangedLastJudgeBoss.supportsBaseline(LastJudgmentInheritance.BASELINE_VERSION)
                && PowerPolicyServer.authorityHealthy(server)
                && PowerPolicyServer.authorityLedger(server).lastJudgments().get(original.attempt()) == original
                && !PowerPolicyServer.lastJudgmentReturnPending(server, original.owner());
    }

    private static final class Session {
        final ServerPlayer owner;
        final MinecraftServer server;
        final ServerLevel level;
        final UUID attempt, bossId;
        final Vec3 home;
        final float yaw, pitch;
        UUID actorSession;
        LastJudgmentInheritance checkpoint;
        RangedJudgmentArena.Lease arena;
        RangedJudgmentHomeCustody.Lease homeCustody;
        Step step = Step.RESERVE;
        Mob boss;
        BossPermit permit;
        boolean bossAdded, enteredArena, closed, retired, spawnHeld;
        int started, buildCursor;
        String reason = "";
        PaidWitness paid;
        DeathWitness death;
        FamilyDamageObservations.Subscription outcomes;
        NativeChange pendingChange;
        LastJudgmentNativeCheckpoint.ReturnProof returnProof;
        Session(ServerPlayer p, ServerLevel level, LastJudgmentInheritance checkpoint) {
            owner = p; server = p.server; this.level = level; this.checkpoint = checkpoint;
            attempt = checkpoint == null ? UUID.randomUUID() : checkpoint.attempt();
            bossId = checkpoint == null ? UUID.randomUUID() : checkpoint.boss();
            home = checkpoint == null ? p.position() : new Vec3(checkpoint.homeX(), checkpoint.homeY(), checkpoint.homeZ());
            yaw = checkpoint == null ? p.getYRot() : checkpoint.homeYaw(); pitch = checkpoint == null ? p.getXRot() : checkpoint.homePitch();
            actorSession = checkpoint == null ? PowerCombat.castSession(p) : checkpoint.session(); started = server.getTickCount();
            enteredArena = checkpoint != null && p.serverLevel() == level;
        }
        boolean acquire() {
            arena = RangedJudgmentArena.acquire(owner, attempt, RangedJudgmentArena.Kind.LAST_JUDGMENT,
                    body -> live() && boss == body && body.getUUID().equals(bossId)).orElse(null);
            if (arena==null) return false;
            try {
                homeCustody=(checkpoint==null?RangedJudgmentHomeCustody.admit(owner,attempt,home)
                        :RangedJudgmentHomeCustody.recover(owner,checkpoint)).orElse(null);
            } catch(RuntimeException failure) {
                LOG.log(System.Logger.Level.WARNING,"Original home custody could not be retained; no admission was created",failure);
            }
            if(homeCustody!=null)return true;
            arena.close();arena=null;return false;
        }
        boolean live() { return !closed && server.isSameThread() && ACTIVE.get(server) == this && arena != null && arena.current(); }
        boolean solo() { return owner.serverLevel() == level && level.players().size() == 1 && level.players().getFirst() == owner; }
        boolean ready() { return RangedPlayerSessions.ready(owner).filter(r -> r.current(owner)).isPresent(); }
        boolean combatCurrent() {
            return live() && step == Step.COMBAT && physical(owner) && solo() && RangedJobTrial.inside(owner.position())
                    && RangedJobTrial.completedNativeJob(owner) && ready() && PowerCombat.isCurrentSession(owner, actorSession)
                    && PowerPolicyServer.authorityHealthy(server) && checkpoint != null
                    && PowerPolicyServer.authorityLedger(server).lastJudgments().get(attempt) == checkpoint;
        }
        boolean publish(Change operation) {
            if (!live() || !PowerPolicyServer.authorityHealthy(server)) return false;
            var expected = PowerPolicyServer.authorityLedger(server);
            var change = new NativeChange(this, operation, expected); pendingChange = change;
            try {
                if (!PowerPolicyServer.publishLastJudgment(change)) return false;
                checkpoint = PowerPolicyServer.authorityLedger(server).lastJudgments().get(attempt);
                return checkpoint != null;
            } finally { pendingChange = null; }
        }
        void paid(FamilyExecution.PaidDamage original) {
            if (!combatCurrent() || original == null || !original.current() || original.actor() != owner
                    || original.originalTarget() != boss || boss == null || level.getEntity(bossId) != boss
                    || original.entryManaPaid() <= 0 || !Double.isFinite(original.actualHealthAndAbsorptionLost())
                    || original.actualHealthAndAbsorptionLost() <= 0 || original.nativeInvocation() == null) return;
            // The opaque fact arrives after its one actual native hurt call.
            // Only the death event already observed inside that same fatal
            // sequence may qualify. An earlier paid chip followed by a later
            // unrelated player-attributed kill cannot inherit this fact.
            var fatal = !boss.isAlive() && death != null && death.original == boss
                    && death.tick == original.nativeServerTick() && !death.event.isCanceled()
                    && death.event.getSource().getEntity() == owner ? death : null;
            paid = new PaidWitness(original, server.overworld().getGameTime(), fatal);
        }
        boolean confirmedDeath() {
            return combatCurrent() && paid != null && death != null && paid.fatalDeath == death
                    && death.original == boss && death.event.getEntity() == boss
                    && !death.event.isCanceled() && death.event.getSource().getEntity() == owner
                    && death.at >= paid.at && server.overworld().getGameTime() > death.at
                    && death.tick - started <= ENCOUNTER_TICKS && boss != null && !boss.isAlive() && boss.deathTime > 0
                    && level.getEntity(bossId) == boss && paid.original.actor() == owner && paid.original.originalTarget() == boss;
        }
        void tick() {
            if (!live()) return;
            if (!physical(owner)) { close(); return; }
            if (!PowerPolicyServer.authorityHealthy(server)) { close(); return; }
            if (checkpoint == null || PowerPolicyServer.authorityLedger(server).lastJudgments().get(attempt) != checkpoint) { close(); return; }
            if (step != Step.RETURN && !RangedJobTrial.completedNativeJob(owner)) { returning("Native Job ownership changed; original return retained."); return; }
            int now = server.getTickCount();
            if (step != Step.COMBAT && step != Step.RETURN && now - started > CUSTODY_TICKS) { returning("Native encounter custody did not settle at " + step + ". " + reason); return; }
            switch (step) {
                case RESERVE -> returning("Admission was interrupted before original custody settled.");
                case BUILD -> {
                    if(!homeCustody.ready()) { reason=homeCustody.reason();return; }
                    if (!level.players().isEmpty()) { returning("Solo arena custody changed during preparation."); return; }
                    buildCursor = RangedJobTrial.build(level, buildCursor);
                    if (buildCursor < (2 * RangedJobTrial.RADIUS + 1) * (2 * RangedJobTrial.RADIUS + 1) * 18) return;
                    if (owner.serverLevel() != server.overworld() || !owner.position().equals(home)
                            || !RangedJobTrial.safe(server.overworld(), owner, home)) { returning("Original admission position changed."); return; }
                    if (!ready()) return;
                    PowerCombat.clear(owner); owner.stopRiding(); owner.teleportTo(level, .5, RangedJobTrial.FEET, -10.5, 0, 0);
                    if (owner.serverLevel() != level) { returning("Original encounter travel did not complete."); return; }
                    enteredArena = true;
                    owner.setDeltaMovement(Vec3.ZERO); owner.fallDistance = 0; step = Step.CUSTODY; started = now;
                }
                case CUSTODY -> {
                    if (!solo() || !RangedJobTrial.inside(owner.position())) { returning("Solo arena custody changed."); return; }
                    if (!ready()) return;
                    if (!spawnHeld) {
                        level.getChunkSource().addRegionTicket(JUDGE, SPAWN_CHUNK, 2, attempt);
                        spawnHeld = true;
                    }
                    if (!level.areEntitiesLoaded(SPAWN_CHUNK.toLong()) || !level.isPositionEntityTicking(SPAWN)) {
                        reason = "Waiting for native Judge spawn chunk entity ticking."; return;
                    }
                    if (boss == null) {
                        boss = RangedLastJudgeBoss.create(level);
                        if (boss == null) { returning("Original Last Judge body is unavailable."); return; }
                        boss.setUUID(bossId); boss.moveTo(SPAWN.getX() + .5, SPAWN.getY(), SPAWN.getZ() + .5, 180, 0); boss.setYBodyRot(180); boss.setYHeadRot(180);
                        boss.setPersistenceRequired(); boss.setCanPickUpLoot(false); boss.setTarget(owner);
                        boss.getPersistentData().putUUID(TAG, attempt); boss.getPersistentData().putBoolean("huntersgates_mastery_farm", true);
                        permit = new BossPermit(this, boss); actorSession = PowerCombat.castSession(owner);
                    }
                    if (checkpoint.state() == LastJudgmentInheritance.State.RESERVED && !publish(Change.ARM)) { close(); return; }
                    // Preserve the original short-circuit order, including
                    // the one resource initialization and one native join.
                    // A refused gate identifies the real missing condition;
                    // none of these readouts can grant or retry admission.
                    String denied = checkpoint.state() != LastJudgmentInheritance.State.ARMED ? "original armed checkpoint"
                            : !PowerCombat.isCurrentSession(owner, actorSession) ? "original actor session"
                            : !RangedLastJudgeBoss.initialize(permit) ? "original body resource initialization"
                            : !level.noCollision(boss, boss.getBoundingBox()) ? "original spawn collision"
                            : level.containsAnyLiquid(boss.getBoundingBox()) ? "original spawn liquid"
                            : !level.addFreshEntity(boss) ? "original native entity join" : null;
                    if (denied != null) { returning("Original Last Judge native initialization refused: " + denied + "."); return; }
                    // A successful native insertion can precede the chunk's
                    // tracked-entity lookup. Keep the one initialized body and
                    // its original custody deadline while that real join
                    // settles; never repeat initialization or addFreshEntity.
                    bossAdded = true; step = Step.JOIN; finishJoin(now);
                }
                case JOIN -> finishJoin(now);
                case COMBAT -> {
                    if (!combatCurrent()) { returning("Original solo actor or combat custody changed."); return; }
                    if (death != null && death.event.isCanceled()) death = null;
                    if (confirmedDeath()) {
                        if (!publish(Change.DEFEAT)) { close(); return; }
                        returning("The original Last Judge was defeated. Saving the safe return before inheritance."); return;
                    }
                    if (boss == null || boss.isRemoved() || !RangedJobTrial.inside(boss.position())) { returning("The original Judge left arena custody."); return; }
                    if (!boss.isAlive()) {
                        if (death == null || death.event.getSource().getEntity() != owner || paid == null || paid.fatalDeath != death)
                            returning("The Judge's original paid defeat was not confirmed.");
                        else if (now - death.tick > 40) returning("The original native death did not reach confirmed corpse custody.");
                        return;
                    }
                    if (now - started > ENCOUNTER_TICKS) { returning("The authored encounter deadline expired."); return; }
                    RangedLastJudgeBoss.tick(permit);
                }
                case RETURN -> finishReturn();
            }
        }
        void finishJoin(int now) {
            if (!solo() || !RangedJobTrial.inside(owner.position()) || !PowerCombat.isCurrentSession(owner, actorSession)) {
                returning("Original actor custody changed while its Judge joined."); return;
            }
            if (!bossAdded || boss == null || boss.isRemoved() || !boss.isAlive()
                    || boss.level() != level || !RangedJobTrial.inside(boss.position())) {
                returning("The original Judge did not retain its native join custody."); return;
            }
            var tracked = level.getEntity(bossId);
            if (tracked != null && tracked != boss) { returning("The original Judge body was replaced during native join."); return; }
            if (tracked == null) { reason = "Waiting for the original Judge's native entity tracking."; return; }
            if (!ready()) { reason = "Waiting for original actor custody after the Judge's native join."; return; }
            if (!permit.current()) { returning("Original Judge custody changed after native tracking: " + permit.refusal + "."); return; }
            step = Step.COMBAT; started = now; reason = "";
            outcomes = FamilyDamageObservations.open(owner, this::combatCurrent, target -> target == boss, this::paid).orElse(null);
            if (outcomes == null) { returning("Original paid encounter observation is unavailable."); return; }
            if (!permit.mayAct()) {
                LOG.log(System.Logger.Level.WARNING,"Original Judge action custody refused for " + owner.getUUID()
                        + " at native tick " + now + ": " + permit.refusal);
                returning("Original Judge action custody changed after its native join."); return;
            }
            tell(owner, "The Last Judgment begins. Defeat the original Judge through ordinary paid combat; no resources are reset.");
        }
        void returning(String message) {
            if (!live()) return;
            step = Step.RETURN; reason = message; retire(); started = server.getTickCount();
        }
        void finishReturn() {
            if (checkpoint.state() == LastJudgmentInheritance.State.RESERVED || checkpoint.state() == LastJudgmentInheritance.State.ARMED) {
                if (!publish(Change.FAIL)) { close(); return; }
            }
            if (owner.serverLevel() == level) {
                if(!homeCustody.ready()) { reason=homeCustody.reason();return; }
                Vec3 at = RangedJobTrial.returnPosition(server.overworld(), owner, home);
                if (at == null) { reason = "No loaded safe native return location; original custody retained."; return; }
                owner.stopRiding(); owner.teleportTo(server.overworld(), at.x, at.y, at.z, yaw, pitch);
                owner.setDeltaMovement(Vec3.ZERO); owner.fallDistance = 0;
            }
            // A legitimate native exit keeps its actual destination. No rewind
            // of a surviving body or resource/inventory snapshot is performed.
            if (owner.serverLevel() != server.overworld() || !RangedJobTrial.safe(server.overworld(), owner, owner.position())) {
                reason = "Return to safe supported Overworld ground to settle original custody."; return;
            }
            returnProof = LastJudgmentNativeCheckpoint.returned(owner, checkpoint).orElse(null);
            if (returnProof == null) { reason = "Original native player return checkpoint has not settled."; return; }
            if (!publish(Change.RETURN)) { close(); return; }
            tell(owner, checkpoint.returnedVictory() ? "Last Judgment complete. Initial Judgment Authority, Domain and Gate of Judgment are inherited." : reason);
            close();
        }
        void retire() {
            if (retired) return; retired = true;
            if (spawnHeld) {
                level.getChunkSource().removeRegionTicket(JUDGE, SPAWN_CHUNK, 2, attempt);
                spawnHeld = false;
            }
            if (outcomes != null) { outcomes.close(); outcomes = null; }
            if (permit != null) RangedLastJudgeBoss.close(permit);
            if (boss != null && !boss.isRemoved()) boss.discard();
            if (enteredArena && PowerCombat.isCurrentSession(owner, actorSession)) {
                RangedCombatRuntime.current(owner).ifPresent(RangedCombatRuntime::finishTrialSources); PowerCombat.clear(owner);
            }
        }
        void close() {
            if (closed) return;
            closed = true; ACTIVE.remove(server, this);
            try {
                retire();
                // A failed Authority checkpoint still permits the original
                // physical escape. The unresolved journal remains pending; no
                // return certificate or inheritance is inferred from travel.
                if (checkpoint != null && physical(owner) && owner.serverLevel() == level) {
                    Vec3 at = RangedJobTrial.returnPosition(server.overworld(), owner, home);
                    if (at != null) {
                        owner.stopRiding(); owner.teleportTo(server.overworld(), at.x, at.y, at.z, yaw, pitch);
                        owner.setDeltaMovement(Vec3.ZERO); owner.fallDistance = 0; LastJudgmentNativeCheckpoint.player(owner);
                    }
                }
            } finally {
                try { if(homeCustody!=null)homeCustody.close(); }
                finally { if (arena != null) arena.close(); }
            }
        }
    }

    private static void recover(ServerPlayer p) {
        if (!physical(p) || !RangedJobTrial.adopted(p) || !PowerPolicyServer.authorityHealthy(p.server)
                || ACTIVE.containsKey(p.server) || RangedJudgmentArena.busy(p.server)) return;
        var saved = PowerPolicyServer.authorityLedger(p.server).lastJudgments().values().stream()
                .filter(h -> h.owner().equals(p.getUUID()) && h.returnPending()).findFirst().orElse(null);
        if (saved == null) return;
        var level = p.server.getLevel(RangedJobTrial.DIMENSION); if (level == null) return;
        var session = new Session(p, level, saved); if (!session.acquire()) return;
        session.step = Step.RETURN; session.reason = "Interrupted Last Judgment recovered; original return and earned history preserved.";
        ACTIVE.put(p.server, session);
    }
    private static boolean trialEntity(Entity body) {
        return body != null && body.level().dimension().equals(RangedJobTrial.DIMENSION) && body.getPersistentData().contains(TAG);
    }
    private static void tell(ServerPlayer p, String message) { if (message != null && !message.isBlank()) p.sendSystemMessage(Component.literal(message)); }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var session = ACTIVE.get(event.getServer());
        if (session != null) try { session.tick(); } catch (RuntimeException failure) {
            LOG.log(System.Logger.Level.ERROR, "Last Judgment interrupted; original history and return retained", failure);
            session.returning("Last Judgment interrupted; original return retained.");
        }
        if (event.getServer().getTickCount() % 100 == 0 && !RangedJudgmentArena.busy(event.getServer()))
            for (var p : List.copyOf(event.getServer().getPlayerList().getPlayers())) { recover(p); if (RangedJudgmentArena.busy(event.getServer())) break; }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void died(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        var session = ACTIVE.get(level.getServer()); if (session == null || event.isCanceled()) return;
        if (event.getEntity() == session.owner) { session.close(); return; }
        if (session.step == Step.COMBAT && event.getEntity() == session.boss && session.death == null)
            session.death = new DeathWitness(session.boss, event, UUID.randomUUID(), session.server.overworld().getGameTime(), session.server.getTickCount());
    }
    @SubscribeEvent public static void drops(LivingDropsEvent event) { if (trialEntity(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent public static void xp(LivingExperienceDropEvent event) { if (trialEntity(event.getEntity())) event.setDroppedExperience(0); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && active(p)) ACTIVE.get(p.server).close();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { var s = ACTIVE.get(event.getServer()); if (s != null) s.close(); }
}
