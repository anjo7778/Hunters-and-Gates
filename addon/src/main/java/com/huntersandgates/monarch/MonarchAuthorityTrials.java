package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerMasteryEvents;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.progression.MasteryEvidence.Kind;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.JobChangeQuestManager;
import static com.huntersandgates.policy.AuthorityLedger.*;

/** Original-fragment attunement and continuous, native battlefield Authority trials. No rank, kit or resource grants. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonarchAuthorityTrials {
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final String DIMENSION = "sololeveling:dungeon_dimension_s";
    private static final int MAX_SESSIONS = 64;
    private record Admission(PowerHolder holder, MonarchRoster.Definition definition) {}
    private static final class Session {
        final LivingEntity actor;
        final PowerHolder holder;
        final String monarch;
        final Stage stage;
        final UUID attempt, fragment, instance, castSession;
        final ServerLevel level;
        final long startedAt, localStart;
        long lastUseful;
        Session(LivingEntity actor, Admission admission, Stage stage, UUID attempt, UUID fragment, UUID instance, long now) {
            this.actor = actor; holder = admission.holder(); monarch = admission.definition().id(); this.stage = stage;
            this.attempt = attempt; this.fragment = fragment; this.instance = instance;
            level = (ServerLevel) actor.level(); startedAt = now; localStart = level.getGameTime(); lastUseful = now;
            castSession = PowerCombat.castSession(actor);
        }
    }
    // Original bodies only. A replacement presence, reload or reconnect cannot inherit a continuous attempt.
    private static final Map<LivingEntity, Session> SESSIONS = new IdentityHashMap<>();
    private MonarchAuthorityTrials() {}

    private static Admission admission(LivingEntity actor, Stage stage) {
        if (actor == null || stage == null || !(actor.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || !actor.isAlive() || actor.isRemoved()
                || level.getEntity(actor.getUUID()) != actor || !PowerPolicyServer.authorityHealthy(level.getServer())) return null;
        var holder = AuthorityFragmentCustody.holder(actor);
        var definition = MonarchNativeAccess.definition(actor).orElse(null);
        if (definition == null || !MonarchAuthorityProof.supported(holder, definition.id())
                || !MonarchResearch.mayEarn(actor, definition.id())
                || !PowerPolicyServer.authorityLedger(level.getServer()).settings().permits(holder, definition.id(), stage)) return null;
        String family = actor instanceof HunterEntity ? definition.npcFamilyId() : definition.familyId();
        if (!PowerProgression.owns(actor, family) || PowerProgression.earned(actor, family) != PowerMastery.TRANSCENDENT
                || PowerProgression.effective(actor, family) != PowerMastery.TRANSCENDENT
                || actor instanceof ServerPlayer player && !JobChangeQuestManager.isFinished(player)) return null;
        var claim = MonarchNativeAccess.claimKey(definition);
        return claim.isPresent() && MonarchNativeAccess.holdsClaim(level.getServer(), holder.id(), claim.get())
                ? new Admission(holder, definition) : null;
    }

    private static String denied(LivingEntity actor) {
        var identity = MonarchNativeAccess.identity(actor).orElse("");
        if (actor instanceof ServerPlayer && identity.equals("shadow"))
            return "Player Shadow progression remains owned by the native Shadow system; this battlefield adapter cannot replace it.";
        if (actor instanceof ServerPlayer && identity.equals("judgment"))
            return "Judgment uses its original fragment attunement and separate Hall trials: /hunterjudgment attune, then enter partial or authority.";
        return "Authority requires your current native Monarch claim, genuinely earned and effective Transcendent mastery, current world permission and a living original holder. Players also require their earned native System and Job Change.";
    }

    public static String attune(LivingEntity actor) {
        var admission = admission(actor, Stage.ATTUNED);
        if (admission == null) return denied(actor);
        if (!actor.level().dimension().equals(Level.OVERWORLD))
            return "Attune your original fragment while present in the Overworld; the later personal trial starts with begin partial or complete.";
        var server = actor.getServer(); String identity = admission.definition().id(); var holder = admission.holder();
        try {
            var ledger = PowerPolicyServer.authorityLedger(server);
            if (ledger.progress(holder, identity).isPresent())
                return "Your original " + identity + " fragment is already attuned. No additional fragment is consumed.";
            var active = ledger.attempts().values().stream().filter(a -> a.holder().equals(holder) && a.monarch().equals(identity)
                    && a.stage() == Stage.ATTUNED && a.status() == AttemptStatus.ACTIVE).toList();
            if (active.size() > 1) return unavailable();
            UUID attemptId;
            if (active.isEmpty()) {
                var fragment = AuthorityFragmentCustody.ownedFragment(actor, identity).orElse(null);
                if (fragment == null) return "Carry your genuine, unreserved " + identity + " fragment in native inventory or native Hunter storage.";
                attemptId = UUID.randomUUID();
                long revision = PowerPolicyServer.revision(server); ledger = PowerPolicyServer.authorityLedger(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger,
                        ledger.beginAttempt(attemptId, holder, identity, Stage.ATTUNED, fragment.id(), clock(actor)))) return unavailable();
            } else attemptId = active.getFirst().id();
            ledger = PowerPolicyServer.authorityLedger(server); var attempt = ledger.attempts().get(attemptId);
            if (attempt.facts().isEmpty()) {
                var fragment = ledger.fragments().get(attempt.fragment());
                if (fragment == null || fragment.custody().holder().filter(holder::equals).isEmpty()
                        || !AuthorityFragmentCustody.authentic(server, fragment, true) || admission(actor, Stage.ATTUNED) == null) return unavailable();
                var fact = new Fact(UUID.randomUUID(), MonarchAuthorityProof.attunement(identity),
                        MonarchAuthorityProof.attunementEncounter(attemptId), fragment.id(), null, clock(actor));
                long revision = PowerPolicyServer.revision(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.recordFact(attemptId, fact))) return unavailable();
            }
            ledger = PowerPolicyServer.authorityLedger(server); attempt = ledger.attempts().get(attemptId);
            if (MonarchAuthorityProof.qualifyingFacts(attempt).size() != 1) return unavailable();
            var transactions = ledger.transactions().values().stream().filter(t -> t.kind() == TxKind.CONSUME && attemptId.equals(t.attempt())).toList();
            if (transactions.size() > 1) return unavailable();
            UUID transaction;
            if (transactions.isEmpty()) {
                var fragment = ledger.fragments().get(attempt.fragment());
                if (fragment == null || fragment.custody().holder().filter(holder::equals).isEmpty()
                        || !AuthorityFragmentCustody.authentic(server, fragment, true)) return unavailable();
                transaction = UUID.randomUUID(); long revision = PowerPolicyServer.revision(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger,
                        ledger.prepareConsumption(transaction, fragment.id(), fragment.revision(), attemptId, clock(actor)))) return unavailable();
            } else transaction = transactions.getFirst().id();
            if (!AuthorityFragmentCustody.finishPreparedConsumption(actor, transaction) || admission(actor, Stage.ATTUNED) == null) return unavailable();
            long revision = PowerPolicyServer.revision(server); ledger = PowerPolicyServer.authorityLedger(server);
            attempt = ledger.attempts().get(attemptId); var consumed = ledger.transactions().get(transaction);
            var fragment = ledger.fragments().get(attempt.fragment()); var evidence = MonarchAuthorityProof.qualifyingFacts(attempt);
            if (evidence.size() != 1 || consumed == null || consumed.kind() != TxKind.CONSUME || consumed.state() != TxStatus.COMMITTED
                    || consumed.nativeReceipt() == null || !attemptId.equals(consumed.attempt()) || !consumed.fragment().equals(attempt.fragment())
                    || consumed.source().holder().filter(holder::equals).isEmpty() || fragment == null || !fragment.consumed()) return unavailable();
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger,
                    ledger.completeAttempt(attemptId, evidence, transaction, clock(actor)))) return unavailable();
            return "Your original " + identity + " fragment was consumed and its native receipt saved. Attunement is complete; Partial requires its own continuous exceptional expedition.";
        } catch (IllegalArgumentException | IllegalStateException rejected) { return unavailable(); }
    }

    public static String begin(LivingEntity actor, Stage stage) { return MonarchSoloTrials.enter(actor,stage); }
    /** A personal opponent preference, including an outcome from an already paid source.
     * Defensive and summon owners still validate range, hostility, visibility and payment. */
    public static Optional<MonarchAuthorityProof.NpcTargetRule> npcTrialTargetRule(LivingEntity actor) {
        var session=SESSIONS.get(actor);
        if(!(actor instanceof HunterEntity)||session==null||!MonarchSoloTrials.active(actor)||!live(session,false))return Optional.empty();
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        var next=MonarchAuthorityProof.next(attempt).orElse(null);
        if(next==null||next.incoming()||next.targetReference()<0
                ||next.kinds().stream().anyMatch(k->k==Kind.HEAL||k==Kind.REPAIR))return Optional.empty();
        var reference=MonarchAuthorityProof.objectiveFact(attempt,next.targetReference());
        return reference==null?Optional.empty():Optional.of(new MonarchAuthorityProof.NpcTargetRule(reference.target(),next.sameTarget()));
    }
    /** Read the current personal lesson, never infer a melee requirement from an armor buff. */
    public static Optional<String> requiredManifestedHit(LivingEntity actor){
        var session=SESSIONS.get(actor);
        if(session==null||!MonarchSoloTrials.active(actor)||!live(session,false))return Optional.empty();
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        var next=MonarchAuthorityProof.next(attempt).orElse(null);
        return next!=null&&next.kinds().contains(Kind.TRANSFORMATION)?Optional.of(next.ability()):Optional.empty();
    }
    /** The current original paid form needs a real native melee hit, not a second payment. */
    public static boolean paidManifestationAwaitingHit(LivingEntity actor){
        var ability=requiredManifestedHit(actor).orElse(null);if(ability==null)return false;
        var session=SESSIONS.get(actor);
        var lease=PowerRuntime.paidMonarchManifestationLease(actor,ability);
        var receipt=lease==null?null:NativeCastCommits.paidReceipt(actor,lease).orElse(null);
        return receipt!=null&&receipt.holder().equals(session.holder)&&receipt.actorId().equals(actor.getUUID())
                &&receipt.level()==session.level&&receipt.castSession().equals(session.castSession)
                &&receipt.tick()>session.localStart&&receipt.paidAmount()>0&&!receipt.borrowed();
    }
    /** An original paid counter must get a native weapon opportunity before an
     * unrelated custom cast consumes its short impact window. No new impact,
     * payment, target, movement intent or successful attack is supplied here. */
    public static boolean paidNativeWeaponAwaitingHit(LivingEntity actor){
        if(paidManifestationAwaitingHit(actor))return true;
        var session=SESSIONS.get(actor);
        if(!(actor instanceof HunterEntity)||session==null||!MonarchSoloTrials.active(actor)||!live(session,false))return false;
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        var next=MonarchAuthorityProof.next(attempt).orElse(null);
        if(next==null||!MonarchTechniques.IRON_REBUKE.equals(next.ability())||!next.kinds().contains(Kind.CONTROL)
                ||!next.sameCast()||next.castReference()<0)return false;
        var guarded=MonarchAuthorityProof.objectiveFact(attempt,next.castReference());
        if(guarded==null||guarded.target()==null||guarded.nativeCast()==null
                ||!(session.level.getEntity(guarded.target()) instanceof LivingEntity aggressor))return false;
        var lease=PowerRuntime.paidIronCounterLease(actor,aggressor,guarded.nativeCast());
        var receipt=lease==null?null:NativeCastCommits.paidReceipt(actor,lease).orElse(null);
        return receipt!=null&&receipt.eventId().equals(guarded.nativeCast())&&receipt.holder().equals(session.holder)
                &&receipt.actorId().equals(actor.getUUID())&&receipt.level()==session.level
                &&receipt.castSession().equals(session.castSession)&&receipt.tick()>session.localStart
                &&receipt.paidAmount()>0&&!receipt.borrowed();
    }
    /** A candidate choosing a defensive lesson may hold ordinary attacks until
     * real incoming harm or its paid guard is observed. Native movement,
     * defensive reactions, damage and guard probability remain unchanged. */
    public static boolean awaitingPersonalDefense(LivingEntity actor){
        var session=SESSIONS.get(actor);
        if(session==null||!MonarchSoloTrials.active(actor)||!live(session,false))return false;
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        var goal=MonarchAuthorityProof.next(attempt).orElse(null);
        return goal!=null&&(goal.incoming()||goal.kinds().contains(Kind.GUARD)||goal.kinds().contains(Kind.INTERCEPT));
    }
    /** Give an original paid colony or brood its own damage opportunity before
     * unrelated caster weapon hits kill its carrier or renew native immunity.
     * No source, target, infection, bite or successful damage is supplied here. */
    public static boolean awaitingPersonalColony(LivingEntity actor){
        var session=SESSIONS.get(actor);
        if(!(actor instanceof HunterEntity)||session==null||!session.monarch.equals("plague")
                ||actor.getHealth()<=actor.getMaxHealth()*.5f||!MonarchSoloTrials.active(actor)||!live(session,false))return false;
        var goal=MonarchAuthorityProof.next(PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt)).orElse(null);
        if(goal==null)return false;
        return goal.ability().equals(MonarchTechniques.PLAGUE_DOMAIN)
                &&PowerRuntime.hasPaidMonarchOutcomeSource(actor,goal.ability())
                ||goal.ability().equals(MonarchTechniques.PLAGUE_BROOD)
                &&PowerRuntime.hasPaidMonarchSummonOutcomeSource(actor,goal.ability());
    }
    /** A paid Void field needs genuine hostile movement before it can contain
     * that hostile. Hold unrelated offense only while that original paid field
     * is live and its lesson remains outstanding; travel and unpaid waiting
     * retain ordinary native attacks and movement. */
    public static boolean awaitingPersonalBoundary(LivingEntity actor){
        var session=SESSIONS.get(actor);
        if(!(actor instanceof HunterEntity)||session==null||!session.monarch.equals("void")
                ||actor.getHealth()<=actor.getMaxHealth()*.5f||!MonarchSoloTrials.active(actor)||!live(session,false))return false;
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        var goal=MonarchAuthorityProof.next(attempt).orElse(null);
        if(goal==null||!goal.ability().equals(MonarchTechniques.VOID_DOMAIN))return false;
        var prior=goal.castReference()<0?null:MonarchAuthorityProof.objectiveFact(attempt,goal.castReference());
        if(goal.castReference()>=0&&(prior==null||prior.nativeCast()==null||goal.sameCast()))return false;
        return PowerRuntime.hasPaidMonarchOutcomeSource(actor,goal.ability(),prior==null?null:prior.nativeCast());
    }
    /** Select the candidate's exact paid guard before an older optional
     * formation consumes the shared reaction. This grants no new allowance. */
    public static boolean prefersPaidPersonalGuard(LivingEntity actor,com.huntersandgates.platform.PowerEngine.StepLease lease){
        if(!awaitingPersonalDefense(actor)||lease==null||!MonarchTechniques.JUDGMENT_MANIFESTATION.equals(lease.abilityId()))return false;
        var session=SESSIONS.get(actor);var receipt=NativeCastCommits.paidReceipt(actor,lease).orElse(null);
        return receipt!=null&&receipt.holder().equals(session.holder)&&receipt.actorId().equals(actor.getUUID())
                &&receipt.level()==session.level&&receipt.castSession().equals(session.castSession)
                &&receipt.tick()>session.localStart&&receipt.paidAmount()>0&&!receipt.borrowed();
    }
    static String entryBlocker(LivingEntity actor,Stage stage) {
        if(stage!=Stage.PARTIAL&&stage!=Stage.COMPLETE)return "Choose partial or complete.";
        var admitted=admission(actor,stage);if(admitted==null)return denied(actor);
        var ledger=PowerPolicyServer.authorityLedger(actor.getServer());
        if(!retainedProof(actor,admitted.holder(),admitted.definition().id(),stage==Stage.PARTIAL?Stage.ATTUNED:Stage.PARTIAL))
            return "Earn your original fragment attunement and preceding Authority stage first.";
        if(MonarchAuthorityProof.qualified(ledger,admitted.holder(),admitted.definition().id(),stage))return "Your earned Authority stage is already retained.";
        String identity=admitted.definition().id();
        if(identity.equals("frost")&&(!MonarchFrostDevelopment.has(actor,MonarchFrostDevelopment.GUARDIANS)
                ||stage==Stage.COMPLETE&&!MonarchFrostDevelopment.has(actor,MonarchFrostDevelopment.BASTION)))
            return stage==Stage.PARTIAL?"Learn Ice Guardians before this personal trial.":"Learn Winter Bastion before Complete Authority.";
        if(identity.equals("iron_body")&&stage==Stage.COMPLETE&&!MonarchIronDevelopment.has(actor,MonarchIronDevelopment.TEMPERED_COUNTER))
            return "Learn Tempered Counter before Complete Authority.";
        if(stage==Stage.COMPLETE&&java.util.Set.of("destruction","evolution").contains(identity)
                &&MonarchLineages.deployments(actor,identity,1).isEmpty())return "Develop your own lineage before Complete Authority.";
        return "";
    }
    static String beginAdmitted(LivingEntity actor, Stage stage) {
        if(!MonarchSoloTrials.active(actor))return "Enter your own solo trial first.";
        if (stage != Stage.PARTIAL && stage != Stage.COMPLETE) return "Choose partial or complete; attunement consumes its original physical fragment separately.";
        var admission = admission(actor, stage); if (admission == null) return denied(actor);
        var server = actor.getServer(); String identity = admission.definition().id(); var holder = admission.holder();
        try {
            var ledger = PowerPolicyServer.authorityLedger(server);
            var previous = stage == Stage.PARTIAL ? Stage.ATTUNED : Stage.PARTIAL;
            if (!retainedProof(actor, holder, identity, previous)) return "Finish the original fragment attunement and preceding distinct Authority trial first.";
            if (MonarchAuthorityProof.qualified(ledger, holder, identity, stage)) return "Your earned " + stage + " Authority is already retained.";
            UUID instance = instanceId(actor);
            if (instance == null || expedition(actor, instance, false) == null)
                return "Begin while your original body is inside your own active personal trial.";
            var progress = ledger.progress(holder, identity).orElseThrow();
            if (stage == Stage.COMPLETE && MonarchAuthorityProof.headerFact(ledger.attempts().get(progress.partial())).encounter().equals(instance))
                return "Complete Authority requires a fresh exceptional instance after the earned Partial expedition.";
            var session = SESSIONS.get(actor);
            if (session != null && live(session, false) && session.stage == stage && session.instance.equals(instance))
                return "Your original continuous " + stage + " expedition is already active. Use status for its next action.";
            retire(actor);
            // Stale journals survive restart, but their continuous body/session cannot be resumed.
            for (var stale : List.copyOf(PowerPolicyServer.authorityLedger(server).attempts().values())) {
                if (!stale.holder().equals(holder) || !stale.monarch().equals(identity) || stale.stage() == Stage.ATTUNED
                        || stale.status() != AttemptStatus.ACTIVE) continue;
                long revision = PowerPolicyServer.revision(server); ledger = PowerPolicyServer.authorityLedger(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.abandonAttempt(stale.id(), clock(actor)))) return unavailable();
            }
            if (SESSIONS.size() >= MAX_SESSIONS || admission(actor, stage) == null || expedition(actor, instance, false) == null) return unavailable();
            long revision = PowerPolicyServer.revision(server); ledger = PowerPolicyServer.authorityLedger(server);
            UUID attempt = UUID.randomUUID(); long now = clock(actor);
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger,
                    ledger.beginAttempt(attempt, holder, identity, stage, progress.fragment(), now))) return unavailable();
            revision = PowerPolicyServer.revision(server); ledger = PowerPolicyServer.authorityLedger(server);
            var header = new Fact(attempt, MonarchAuthorityProof.soloHeader(identity, stage), instance, actor.getUUID(), null, now);
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.recordFact(attempt, header))) return unavailable();
            SESSIONS.put(actor, new Session(actor, admission, stage, attempt, progress.fragment(), instance, now));
            return "The " + identity + " " + stage + " solo trial has begun. Complete its ordered native actions and defeat its original guardian without leaving, dying, reconnecting or idling.";
        } catch (IllegalArgumentException | IllegalStateException rejected) { return unavailable(); }
    }

    public static String abandon(LivingEntity actor) {
        if(MonarchSoloTrials.leave(actor))return "Returned from your personal trial. Earned stages and the original fragment remain recorded.";
        return abandonJournal(actor);
    }
    static String abandonJournal(LivingEntity actor) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread()) return unavailable();
        var holder = AuthorityFragmentCustody.holder(actor); if (holder == null) return denied(actor);
        boolean had = SESSIONS.containsKey(actor); retire(actor);
        if (!PowerPolicyServer.authorityHealthy(actor.getServer())) return unavailable();
        try {
            for (var old : List.copyOf(PowerPolicyServer.authorityLedger(actor.getServer()).attempts().values())) {
                if (!old.holder().equals(holder) || old.status() != AttemptStatus.ACTIVE || old.stage() == Stage.ATTUNED) continue;
                long revision = PowerPolicyServer.revision(actor.getServer()); var ledger = PowerPolicyServer.authorityLedger(actor.getServer());
                if (!PowerPolicyServer.updateAuthorityLedger(actor.getServer(), revision, ledger, ledger.abandonAttempt(old.id(), clock(actor)))) return unavailable();
                had = true;
            }
            return had ? "The continuous expedition was abandoned. Earned stages and the original consumed fragment remain recorded."
                    : "No continuous battlefield expedition is active. Pending original fragment transactions must be settled with attune; they are never refunded or replaced here.";
        } catch (IllegalArgumentException | IllegalStateException rejected) { return unavailable(); }
    }

    public static boolean partialQualified(LivingEntity actor) { return qualified(actor, Stage.PARTIAL); }
    public static boolean completeQualified(LivingEntity actor) { return qualified(actor, Stage.COMPLETE); }
    private static boolean qualified(LivingEntity actor, Stage stage) {
        var admission = admission(actor, stage);
        return admission != null && retainedProof(actor, admission.holder(), admission.definition().id(), stage);
    }
    private static boolean retainedProof(LivingEntity actor, PowerHolder holder, String identity, Stage stage) {
        var ledger = PowerPolicyServer.authorityLedger(actor.getServer());
        if (!MonarchAuthorityProof.qualified(ledger, holder, identity, stage)) return false;
        if (stage == Stage.ATTUNED) return true;
        var progress = ledger.progress(holder, identity).orElseThrow();
        var ids = stage == Stage.COMPLETE ? List.of(progress.partial(), progress.complete()) : List.of(progress.partial());
        for (var id : ids) {
            var header = MonarchAuthorityProof.headerFact(ledger.attempts().get(id));
            if(header!=null&&MonarchAuthorityProof.solo(ledger.attempts().get(id))){
                var attempt=ledger.attempts().get(id);
                if(!MonarchSoloTrials.retained(actor.getServer(),header.encounter(),holder,identity,attempt.stage()))return false;
                continue;
            }
            var deposits=GateDepositLedger.get(actor.getServer());
            if (!deposits.healthy()||header == null || deposits.receipt(header.encounter()).filter(r -> r.nativeThreat() == 9
                    && r.dimension().equals(DIMENSION) && r.plannedBlocks() == GateDepositPlan.count(9)).isEmpty()) return false;
        }
        return true;
    }
    public static List<String> describe(LivingEntity actor) {
        var admission = admission(actor, Stage.ATTUNED); if (admission == null) return List.of(denied(actor));
        var ledger = PowerPolicyServer.authorityLedger(actor.getServer());
        var progress = ledger.progress(admission.holder(), admission.definition().id()).orElse(null);
        var result = new ArrayList<String>(); result.add(admission.definition().name() + " Authority: " + (progress == null ? "unattuned" : progress.stage()));
        var session = SESSIONS.get(actor);
        if (session == null || !live(session, false)) result.add("No personal trial is active. Enter with /huntermonarch authority begin partial|complete. Each stage has a distinct solo chamber.");
        else {
            var attempt = ledger.attempts().get(session.attempt); var goal = MonarchAuthorityProof.next(attempt);
            result.add(session.stage + " next: " + goal.map(g -> g.name().replace('_', ' ') + " using " + g.ability()).orElse("defeat the original trial guardian"));
            result.add("Trial limit: 15 minutes; no gap of 2 minutes without genuine native combat. Ordered actions have their own shorter combination windows.");
        }
        return List.copyOf(result);
    }
    /** Advisory ordering only; the existing native planner still owns availability, payment, targets and execution. */
    public static Optional<String> preferredAbility(LivingEntity actor) {
        var session = SESSIONS.get(actor);
        if (session == null || !live(session, false)) return Optional.empty();
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        return actor instanceof HunterEntity hunter?npcCastPlan(hunter).preferredAbility()
                :MonarchAuthorityProof.nextPaidCastAbility(attempt);
    }
    /** Hold only the optional recast of a source needed by the next live trial objective. */
    public static Optional<String> retainedCastAbility(LivingEntity actor) {
        var session = SESSIONS.get(actor);
        if (session == null || !live(session, false)) return Optional.empty();
        return MonarchAuthorityProof.retainedCastAbility(
                PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt));
    }
    /** Only a currently admitted original NPC body receives the bounded advisory plan. */
    public static MonarchAuthorityProof.NpcCastPlan npcCastPlan(HunterEntity hunter) {
        var session = SESSIONS.get(hunter);
        if (session == null || !live(session, false)) return MonarchAuthorityProof.NpcCastPlan.empty();
        var attempt=PowerPolicyServer.authorityLedger(hunter.getServer()).attempts().get(session.attempt);
        var plan=MonarchAuthorityProof.npcCastPlan(attempt,clock(hunter));
        // A finite Brood is legitimately vulnerable while approaching. After
        // the ordered proof, prefer the already-authored infection source when
        // a fresh original carrier is actually inside its native field radius.
        // This changes advisory selection, never payment, activity or proof.
        if(session.monarch.equals("plague")&&MonarchAuthorityProof.readyForBoss(attempt)
                &&plan.budgetAbility().filter(MonarchTechniques.PLAGUE_BROOD::equals).isPresent()){
            var domain=PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_DOMAIN);
            var target=targetForPlagueSeed(hunter);
            if(domain!=null&&target!=null&&com.huntersandgates.society.NativeSocietyPowerBridge.canUseAbility(hunter,domain)){
                double radius=domain.steps().stream().filter(step->step.type()==PowerCatalog.Operator.DOMAIN)
                        .mapToDouble(step->step.number("radius",0)).max().orElse(0);
                if(radius>0&&hunter.distanceToSqr(target)<=radius*radius){
                    boolean due=plan.preferredAbility().isPresent();var future=new java.util.HashSet<>(plan.futureAbilities());
                    if(!due)future.add(domain.id());
                    return new MonarchAuthorityProof.NpcCastPlan(due?Optional.of(domain.id()):Optional.empty(),
                            plan.retainedAbilities(),future,Optional.empty(),Optional.empty(),Optional.of(domain.id()));
                }
            }
        }
        return plan;
    }
    /**
     * Resolve only the next preferred offensive cast's target. Ordinary native
     * targeting remains authoritative: never start a fight, load a chunk, move a
     * body, change an encounter, or select through a native visibility veto.
     */
    public static LivingEntity targetForPlagueSeed(HunterEntity hunter) {
        var session = SESSIONS.get(hunter);
        if (session == null || !live(session, false)
                || !com.huntersandgates.society.SocietyPowerAccess.validTarget(hunter, hunter.getTarget())) return null;
        var current = hunter.getTarget();
        if (eligibleTrialTarget(session, hunter, current) && MonarchFields.infectable(current)
                && plagueSeedHasSpreadOpportunity(hunter,current)) return current;
        return PowerTargets.hostiles(hunter, 16, 8,
                candidate -> eligibleTrialTarget(session, hunter, candidate) && MonarchFields.infectable(candidate)
                        && plagueSeedHasSpreadOpportunity(hunter,candidate))
                .stream().findFirst().orElse(null);
    }
    /** Keep an unseeded trial field available for an actual original raid carrier. */
    public static boolean permitsInitialPlagueCarrier(LivingEntity actor,LivingEntity candidate) {
        if (!(actor instanceof HunterEntity hunter)) return true;
        var session=SESSIONS.get(actor);
        if (session==null || !session.monarch.equals("plague") || !live(session,false)) return true;
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        if(nextPaidCastAbilityFor(session).filter(MonarchTechniques.PLAGUE_DOMAIN::equals).isEmpty()
                &&!MonarchAuthorityProof.readyForBoss(attempt))return true;
        return eligibleTrialTarget(session,hunter,candidate)&&plagueSeedHasSpreadOpportunity(actor,candidate);
    }
    /**
     * Complete starts with a real same-field transmission. Avoid spending its
     * only initial seed on an isolated enemy. This loaded three-block query is
     * advisory: enemies may move or counterplay before an actual paid pulse.
     * Other stages and subsequent carriers keep their existing selection.
     */
    public static boolean plagueSeedHasSpreadOpportunity(LivingEntity actor,LivingEntity seed) {
        var session=SESSIONS.get(actor);
        if(!(actor instanceof HunterEntity hunter)||session==null||!session.monarch.equals("plague")
                ||session.stage!=Stage.COMPLETE||!live(session,false))return true;
        var attempt=PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt);
        if(!MonarchAuthorityProof.next(attempt).filter(MonarchAuthorityProof.goals(attempt).getFirst()::equals).isPresent())return true;
        if(seed==null||!MonarchFields.infectable(seed)||seed.level()!=session.level)return false;
        return session.level.getEntitiesOfClass(LivingEntity.class,seed.getBoundingBox().inflate(3),
                candidate->MonarchFields.withinPlagueSpreadReach(seed,candidate)
                        &&MonarchFields.infectable(candidate)&&eligibleTrialTarget(session,hunter,candidate))
                .stream().findAny().isPresent();
    }
    private static Optional<String> nextPaidCastAbilityFor(Session session) {
        return MonarchAuthorityProof.nextPaidCastAbility(
                PowerPolicyServer.authorityLedger(session.actor.getServer()).attempts().get(session.attempt));
    }

    public static LivingEntity targetForPreferredCast(HunterEntity hunter, MonarchAuthorityProof.NpcTargetRule rule) {
        var session = SESSIONS.get(hunter);
        if (rule == null || session == null || !live(session, false)) return null;
        var current = hunter.getTarget();
        // A live, original raid enemy must already be the native combat target.
        if (!eligibleTrialTarget(session, hunter, current)) return null;
        if (rule.matches(current.getUUID())) return current;
        // Re-target only locally, within an already loaded and visible combat area.
        if (rule.sameTarget()) {
            var original = session.level.getEntity(rule.reference());
            if (original instanceof LivingEntity candidate && hunter.distanceToSqr(candidate) <= 16 * 16
                    && eligibleTrialTarget(session, hunter, candidate)) return candidate;
            return null;
        }
        return PowerTargets.hostiles(hunter, 16, 8,
                candidate -> rule.matches(candidate.getUUID()) && eligibleTrialTarget(session, hunter, candidate))
                .stream().findFirst().orElse(null);
    }
    /**
     * Offer a different original raid enemy only for the upcoming fresh Void
     * evasion. This does not modify movement intent, consume a cast, or create
     * combat where the native Hunter has no existing valid enemy.
     */
    public static LivingEntity alternativeVoidPursuitTarget(HunterEntity hunter, double range) {
        var session = SESSIONS.get(hunter);
        if (session == null || !session.monarch.equals("void") || !live(session, false)) return null;
        var plan = MonarchAuthorityProof.npcCastPlan(
                PowerPolicyServer.authorityLedger(hunter.getServer()).attempts().get(session.attempt));
        var rule = plan.targetRule().orElse(null);
        if (plan.preferredAbility().filter(MonarchAuthorityProof.VOID_EVASION::equals).isEmpty()
                || rule != null && rule.sameTarget()) return null;
        var current = hunter.getTarget();
        if (!eligibleTrialTarget(session, hunter, current)) return null;
        boolean personal=MonarchSoloTrials.active(hunter);
        if (VoidTrialTravelRules.keepPursuitTarget(rule == null || rule.matches(current.getUUID()),
                hunter.distanceToSqr(current), range,personal)) return null;
        return PowerTargets.hostiles(hunter, 16, 8,
                candidate -> candidate != current && (rule == null || rule.matches(candidate.getUUID()))
                        && VoidTrialTravelRules.pursuitCandidate(hunter.distanceToSqr(candidate), range,personal)
                        && eligibleTrialTarget(session, hunter, candidate))
                .stream().findFirst().orElse(null);
    }

    private static boolean eligibleTrialTarget(Session session, HunterEntity hunter, LivingEntity target) {
        return target != null && target.isAlive() && !target.isRemoved() && target.level() == session.level
                && session.level.getEntity(target.getUUID()) == target
                && session.level.isPositionEntityTicking(target.blockPosition())
                && com.huntersandgates.society.SocietyPowerAccess.validTarget(hunter, target)
                && PowerCombat.hasLoadedLineOfSight(hunter, target) && nativeHostile(session, target);
    }
    public static boolean observing(LivingEntity actor) {
        return actor != null && actor.getServer() != null && actor.getServer().isSameThread() && SESSIONS.containsKey(actor);
    }

    /** Only PowerMasteryEvents can construct and activate this callback-local native observation. */
    public static void outcome(PowerMasteryEvents.AuthorityOutcome observed) {
        if (observed == null || !observed.valid()) return;
        var actor = observed.actor(); var session = SESSIONS.get(actor);
        if (session == null) return;
        if (!live(session, false)) { retire(actor); return; }
        var evidence = observed.evidence(); var target = observed.target();
        boolean friendly = evidence.kind() == com.huntersandgates.progression.MasteryEvidence.Kind.HEAL
                || evidence.kind() == com.huntersandgates.progression.MasteryEvidence.Kind.REPAIR;
        if (friendly ? !patient(session, target) : !nativeHostile(session, target)) return;
        NativeCastCommits.Receipt receipt = null;
        if (!observed.incoming()) {
            receipt = NativeCastCommits.paidReceipt(actor, observed.lease()).orElse(null);
            if (receipt == null || !receipt.holder().equals(session.holder) || receipt.level() != session.level
                    || !receipt.castSession().equals(session.castSession) || receipt.tick() <= session.localStart
                    || !receipt.abilityId().equals(evidence.abilityId()) || receipt.paidAmount() <= 0 || receipt.borrowed()
                    || receipt.paymentKind() != (session.holder.npc() ? NativeCastCommits.PaymentKind.MANAGED_FATIGUE : NativeCastCommits.PaymentKind.PLAYER_MANA)) return;
        } else if (!session.monarch.equals("judgment") || !(actor instanceof HunterEntity)) return;
        long now = clock(actor); session.lastUseful = now;
        try {
            long revision = PowerPolicyServer.revision(actor.getServer()); var ledger = PowerPolicyServer.authorityLedger(actor.getServer());
            var attempt = ledger.attempts().get(session.attempt); var goal = MonarchAuthorityProof.next(attempt).orElse(null);
            UUID cast = receipt == null ? null : receipt.eventId(); String objective;
            if (goal != null) {
                if (!MonarchAuthorityProof.matches(attempt, goal, target.getUUID(), cast, evidence.abilityId(), evidence.kind(),
                        evidence.magnitude(), now, observed.incoming())) return;
                objective = MonarchAuthorityProof.objective(session.monarch, session.stage, goal);
            } else {
                int count = MonarchAuthorityProof.continuationCount(attempt);
                if (!MonarchAuthorityProof.readyForBoss(attempt) || friendly || receipt == null || count < 0 || count >= 30
                        || now - MonarchAuthorityProof.lastProvenActivity(attempt) < 600
                        || MonarchAuthorityProof.goals(attempt).stream().noneMatch(g -> !g.incoming()
                                && g.ability().equals(evidence.abilityId()) && g.kinds().contains(evidence.kind()))) return;
                objective = MonarchAuthorityProof.continuation(session.monarch, session.stage, count + 1, evidence.abilityId());
            }
            var facts = new ArrayList<Fact>();
            if (receipt != null) {
                long paymentTick = now - (session.level.getGameTime() - receipt.tick());
                var payment = new Fact(MonarchAuthorityProof.paymentEvent(cast), MonarchAuthorityProof.paymentObjective(session.holder, receipt.abilityId()),
                        session.instance, actor.getUUID(), cast, paymentTick);
                var original = attempt.facts().get(payment.event());
                if (original == null) facts.add(payment); else if (!original.equals(payment)) return;
            }
            facts.add(new Fact(evidence.eventId(), objective, session.instance, target.getUUID(), cast, now));
            var next = ledger.recordFacts(session.attempt, facts);
            // The completed prefix is re-read immediately, before any durable or runtime stage advancement.
            var updated = next.attempts().get(session.attempt);
            if (MonarchAuthorityProof.lastProvenActivity(updated) < 0) return;
            if (!PowerPolicyServer.updateAuthorityLedger(actor.getServer(), revision, ledger, next)) retire(actor);
        } catch (IllegalArgumentException | IllegalStateException rejected) { retire(actor); }
    }

    /** Original death/drop proof, independent of the fragment discovery roll and all other boss rewards. */
    public static void exceptionalDefeat(NativeAegisDiscovery.ExceptionalDefeat proof) {
        if (proof == null || !proof.valid()) return;
        var actor = proof.actor(); var session = SESSIONS.get(actor);
        if (session == null || !session.instance.equals(proof.instance()) || !session.holder.id().equals(proof.finder())
                || proof.npc() != session.holder.npc() || !live(session, true)) return;
        try {
            var server = actor.getServer(); long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
            var attempt = ledger.attempts().get(session.attempt);
            if (!MonarchAuthorityProof.readyForBoss(attempt)) return;
            var terminal = new Fact(MonarchAuthorityProof.terminalEvent(session.holder, session.instance),
                    MonarchAuthorityProof.terminal(session.monarch, session.stage), session.instance, proof.bossId(), null, clock(actor));
            var next = ledger.recordFact(session.attempt, terminal);
            if (MonarchAuthorityProof.qualifyingFacts(next.attempts().get(session.attempt)).isEmpty()) return;
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, next)) { retire(actor); return; }
            revision = PowerPolicyServer.revision(server); ledger = PowerPolicyServer.authorityLedger(server);
            attempt = ledger.attempts().get(session.attempt); var progress = ledger.progress(session.holder, session.monarch).orElseThrow();
            var attuned = ledger.attempts().get(progress.attunement());
            if (!proof.valid() || !live(session, true) || admission(actor, session.stage) == null) { retire(actor); return; }
            if (PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.completeAttempt(session.attempt,
                    MonarchAuthorityProof.qualifyingFacts(attempt), attuned.consumedBy(), clock(actor)))) SESSIONS.remove(actor);
            else retire(actor);
        } catch (IllegalArgumentException | IllegalStateException rejected) { retire(actor); }
    }

    static boolean readyForSoloBoss(LivingEntity actor) {
        var session=SESSIONS.get(actor);
        return session!=null&&MonarchSoloTrials.active(actor)&&live(session,false)
                &&MonarchAuthorityProof.readyForBoss(PowerPolicyServer.authorityLedger(actor.getServer()).attempts().get(session.attempt));
    }
    /** Interrupted live sessions never resume. Already committed awards can finish their return journal. */
    static boolean committedSoloAward(net.minecraft.server.MinecraftServer server,MonarchSoloTrialState.Visit visit){
        if(!PowerPolicyServer.authorityHealthy(server))return false;
        var ledger=PowerPolicyServer.authorityLedger(server);var progress=ledger.progress(visit.holder(),visit.monarch()).orElse(null);
        if(progress==null||!MonarchAuthorityProof.qualified(ledger,visit.holder(),visit.monarch(),visit.stage()))return false;
        var attempt=ledger.attempts().get(visit.stage()==Stage.PARTIAL?progress.partial():progress.complete());
        var header=MonarchAuthorityProof.headerFact(attempt);
        return MonarchAuthorityProof.solo(attempt)&&header!=null&&header.encounter().equals(visit.instance())&&visit.body().equals(header.target());
    }
    static boolean abandonInterrupted(net.minecraft.server.MinecraftServer server,PowerHolder holder){
        if(!PowerPolicyServer.authorityHealthy(server))return false;
        for(var attempt:List.copyOf(PowerPolicyServer.authorityLedger(server).attempts().values())){
            if(!attempt.holder().equals(holder)||attempt.stage()==Stage.ATTUNED||attempt.status()!=AttemptStatus.ACTIVE)continue;
            var ledger=PowerPolicyServer.authorityLedger(server);long revision=PowerPolicyServer.revision(server);
            long now=server.overworld().getGameTime();var fragment=ledger.fragments().get(attempt.fragment());
            // A restored world clock can precede the saved attempt. Keep the
            // original reservation pending until native time catches up; never
            // invent a terminal timestamp or discard unsettled custody.
            if(now<attempt.startedAt()||fragment==null||fragment.reservation()!=null)return false;
            if(!PowerPolicyServer.updateAuthorityLedger(server,revision,ledger,ledger.abandonAttempt(attempt.id(),now)))return false;
        }
        return true;
    }
    static boolean soloDefeat(MonarchSoloTrials.Terminal proof) {
        if(proof==null||!proof.valid())return false;
        var actor=proof.actor();var session=SESSIONS.get(actor);
        if(session==null||!session.instance.equals(proof.instance())||!live(session,true))return false;
        try{
            var server=actor.getServer();long revision=PowerPolicyServer.revision(server);var ledger=PowerPolicyServer.authorityLedger(server);
            var attempt=ledger.attempts().get(session.attempt);
            if(!MonarchAuthorityProof.solo(attempt)||!MonarchAuthorityProof.readyForBoss(attempt))return false;
            var terminal=new Fact(MonarchAuthorityProof.terminalEvent(session.holder,session.instance),
                    MonarchAuthorityProof.terminal(session.monarch,session.stage),session.instance,proof.bossId(),null,clock(actor));
            var next=ledger.recordFact(session.attempt,terminal);
            if(MonarchAuthorityProof.qualifyingFacts(next.attempts().get(session.attempt)).isEmpty()
                    ||!proof.valid()||!PowerPolicyServer.updateAuthorityLedger(server,revision,ledger,next))return false;
            revision=PowerPolicyServer.revision(server);ledger=PowerPolicyServer.authorityLedger(server);
            attempt=ledger.attempts().get(session.attempt);var progress=ledger.progress(session.holder,session.monarch).orElseThrow();
            var attuned=ledger.attempts().get(progress.attunement());
            if(!proof.valid()||!live(session,true)||!PowerPolicyServer.updateAuthorityLedger(server,revision,ledger,
                    ledger.completeAttempt(session.attempt,MonarchAuthorityProof.qualifyingFacts(attempt),attuned.consumedBy(),clock(actor))))return false;
            SESSIONS.remove(actor);return true;
        }catch(IllegalArgumentException|IllegalStateException rejected){retire(actor);return false;}
    }
    private static boolean live(Session session, boolean terminal) {
        var actor = session.actor; var current = admission(actor, session.stage);
        if (current == null || !current.holder().equals(session.holder) || !current.definition().id().equals(session.monarch)
                || actor.level() != session.level || !PowerCombat.isCurrentSession(actor, session.castSession)
                || session.level.getGameTime() < session.localStart || clock(actor) < session.startedAt
                || clock(actor) - session.startedAt > MonarchAuthorityProof.MAX_TRIAL_TICKS
                || clock(actor) < session.lastUseful || clock(actor) - session.lastUseful > MonarchAuthorityProof.MAX_IDLE_TICKS
                || expedition(actor, session.instance, terminal) == null) return false;
        var ledger = PowerPolicyServer.authorityLedger(actor.getServer()); var attempt = ledger.attempts().get(session.attempt);
        long proven = MonarchAuthorityProof.lastProvenActivity(attempt);
        if (proven < session.startedAt) return false;
        var next = MonarchAuthorityProof.next(attempt).orElse(null);
        long window = next == null || next.equals(MonarchAuthorityProof.goals(attempt).getFirst())
                ? MonarchAuthorityProof.MAX_IDLE_TICKS : next.maximumGap();
        // An expired authored combination fails immediately; later combat cannot repair its old sequence.
        if (clock(actor) < proven || clock(actor) - proven > window) return false;
        return attempt != null && attempt.status() == AttemptStatus.ACTIVE && attempt.holder().equals(session.holder)
                && attempt.monarch().equals(session.monarch) && attempt.stage() == session.stage && attempt.fragment().equals(session.fragment)
                && retainedProof(actor, session.holder, session.monarch, session.stage == Stage.PARTIAL ? Stage.ATTUNED : Stage.PARTIAL);
    }
    private static UUID instanceId(LivingEntity actor) {
        if (actor == null || actor.getServer() == null) return null;
        var personal=MonarchSoloTrials.instance(actor);if(personal!=null)return personal;
        var source = actor;
        if (actor instanceof HunterEntity && actor.getPersistentData().hasUUID("hs_party_owner"))
            source = actor.getServer().getPlayerList().getPlayer(actor.getPersistentData().getUUID("hs_party_owner"));
        if (source == null) return null;
        String raw = source.getPersistentData().getString("slr_dungeon_instance");
        try { var id = UUID.fromString(raw); return id.toString().equals(raw) ? id : null; }
        catch (IllegalArgumentException invalid) { return null; }
    }
    private static DungeonInstanceSavedData.Instance expedition(LivingEntity actor, UUID id, boolean terminal) {
        if(actor!=null&&actor.level().dimension().equals(MonarchSoloTrials.DIMENSION))return MonarchSoloTrials.admitted(actor,id,terminal);
        if (id == null || !(actor.level() instanceof ServerLevel level) || !level.dimension().location().toString().equals(DIMENSION)
                || !id.equals(instanceId(actor))) return null;
        UUID participant;
        if (actor instanceof ServerPlayer player) participant = player.getUUID();
        else if (actor instanceof HunterEntity hunter) {
            var party = NativeAegisDiscovery.npcParty(hunter, id); if (party == null) return null; participant = party.player();
        } else return null;
        var deposits = GateDepositLedger.get(level.getServer());
        if (!deposits.healthy() || deposits.receipt(id).filter(r -> r.nativeThreat() == 9 && r.dimension().equals(DIMENSION)
                && r.plannedBlocks() == GateDepositPlan.count(9)).isEmpty()) return null;
        var instance = DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        return instance != null && (terminal || !instance.completed()) && instance.dimension().equals(level.dimension())
                && DUNGEON.equals(instance.dungeonId()) && instance.participants().contains(participant)
                && com.huntersandgates.equipment.NativeDungeonFootprint.contains(instance,actor.blockPosition()) ? instance : null;
    }
    private static boolean nativeHostile(Session session, LivingEntity target) {
        if (target == null || target == session.actor || target.level() != session.level || target.isRemoved()) return false;
        var tag = target.getPersistentData();
        if (!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                || !session.instance.toString().equals(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG))) return false;
        var instance = expedition(session.actor, session.instance, false); if (instance == null) return false;
        var encounter = instance.encounter(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)).orElse(null);
        return encounter != null && encounter.activated() && !encounter.completed() && encounter.trackedMobs().contains(target.getUUID())
                && encounter.markers().stream().anyMatch(m -> m.id().equals(tag.getString(DungeonMobLevelAdapter.MARKER_TAG)))
                && com.huntersandgates.equipment.NativeDungeonFootprint.contains(instance,target.blockPosition());
    }
    private static boolean patient(Session session, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved() || target.level() != session.level || !PowerTargets.ally(session.actor, target)) return false;
        if (target != session.actor && expedition(target, session.instance, false) == null) return false;
        return PowerTargets.hostiles(session.actor, 24, 8).stream().anyMatch(t -> nativeHostile(session, t));
    }
    private static long clock(LivingEntity actor) { return actor.getServer().overworld().getGameTime(); }
    private static String unavailable() { return "The original Authority operation could not finish. Its exact saved proofs and custody transaction are preserved; no replacement fragment, free power or trial grant is created."; }
    private static void retire(LivingEntity actor) {
        var session = SESSIONS.remove(actor);
        if (session == null || actor.getServer() == null || !actor.getServer().isSameThread() || !PowerPolicyServer.authorityHealthy(actor.getServer())) return;
        if(session.level.dimension().equals(MonarchSoloTrials.DIMENSION))com.mojang.logging.LogUtils.getLogger().info(
                "Monarch solo proof retired attempt={} admission={} originalSession={} clock={} local={} start={} useful={} expedition={}",session.attempt,admission(actor,session.stage)!=null,
                PowerCombat.isCurrentSession(actor,session.castSession),clock(actor),session.level.getGameTime(),session.startedAt,session.lastUseful,expedition(actor,session.instance,false)!=null);
        if(session.level.dimension().equals(MonarchSoloTrials.DIMENSION)){
            var original=DungeonInstanceSavedData.get(session.level).getInstance(session.instance);
            com.mojang.logging.LogUtils.getLogger().info("Monarch solo original state instance={} registeredBody={} nativePresent={} nativeCompleted={} participants={} holder={} position={}",
                    session.instance,session.level.getEntity(actor.getUUID())==actor,original.isPresent(),original.map(i->i.completed()).orElse(false),
                    original.map(i->i.participants()).orElse(Set.of()),session.holder,actor.position());
        }
        try {
            var server = actor.getServer(); long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
            var attempt = ledger.attempts().get(session.attempt);
            if (attempt != null && attempt.status() == AttemptStatus.ACTIVE)
                PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.abandonAttempt(session.attempt, clock(actor)));
        } catch (IllegalArgumentException | IllegalStateException rejected) { /* Preserve the last durable journal; it cannot resume. */ }
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity actor) || actor instanceof ServerPlayer
                || actor.level().isClientSide) return;
        var session = SESSIONS.get(actor);
        if (session != null) {
            if(actor instanceof HunterEntity hunter&&com.huntersandgates.society.NativeSocietyMonarchAccess.withdrawingFromSolo(hunter)
                    &&MonarchSoloTrials.active(hunter)&&live(session,false)){
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_SOLO_NATIVE_WITHDRAWAL holder={} health={}/{} native_intent=RETREAT",
                        session.holder.key(),hunter.getHealth(),hunter.getMaxHealth());
                abandon(hunter);return;
            }
            if(actor.tickCount%20==0&&!live(session,false))retire(actor);return;
        }
        // Retain the existing slower attunement and recovery cadence outside combat.
        if (actor instanceof HunterEntity hunter && hunter.tickCount % 200 == 0)
            considerNpcAuthority(hunter, true);
    }

    /**
     * Invoked at the original native offensive decision, before choosing an
     * optional paid custom action. A newly admitted session needs a later
     * native tick for a qualifying payment. Defer only that optional action;
     * the caller's ordinary native skill/fallback remains available.
     */
    public static boolean deferNpcCastForAdmission(HunterEntity hunter) {
        if (hunter == null || !(hunter.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || !hunter.isAlive() || hunter.isRemoved()) return false;
        var session = SESSIONS.get(hunter);
        return session != null && session.level == level && session.localStart == level.getGameTime();
    }

    private static void considerNpcAuthority(HunterEntity actor, boolean allowAttune) {
        if (SESSIONS.containsKey(actor) || admission(actor, Stage.ATTUNED) == null) return;
        var owner = AuthorityFragmentCustody.holder(actor); String identity = MonarchNativeAccess.identity(actor).orElse("");
        var ledger = PowerPolicyServer.authorityLedger(actor.getServer()); var progress = ledger.progress(owner, identity).orElse(null);
        if (progress == null) {
            if (allowAttune && actor.level().dimension().equals(Level.OVERWORLD) && (AuthorityFragmentCustody.ownedFragment(actor, identity).isPresent()
                    || ledger.attempts().values().stream().anyMatch(a -> a.holder().equals(owner) && a.monarch().equals(identity)
                        && a.stage() == Stage.ATTUNED && a.status() == AttemptStatus.ACTIVE))) attune(actor);
        } else if (progress.stage() != Stage.COMPLETE && allowAttune && actor.level().dimension().equals(Level.OVERWORLD)
                &&com.huntersandgates.society.NativeSocietyMonarchAccess.readyForSolo(actor)) {
            var data=MonarchSoloTrialSavedData.get(actor.getServer());
            if(!data.healthy()||data.state().active(owner).isPresent())return;
            long now=clock(actor);
            if(data.state().visits().values().stream().anyMatch(v->v.holder().equals(owner)&&now-v.startedAt()<24000))return;
            begin(actor,progress.stage()==Stage.ATTUNED?Stage.PARTIAL:Stage.COMPLETE);
        }
    }
    /** Registered players run their living tick through the native connection's doTick owner.
     * Use its actual player event and the world clock, including when no useful cast occurs. */
    @SubscribeEvent public static void playerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.server.isSameThread() || clock(player) % 20 != 0) return;
        var session = SESSIONS.get(player);
        if (session != null && !live(session, false)) retire(player);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void died(LivingDeathEvent event) { retire(event.getEntity()); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { retire(event.getEntity()); }
    @SubscribeEvent public static void left(EntityLeaveLevelEvent event) { if (event.getEntity() instanceof LivingEntity actor) retire(actor); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        for (var actor : List.copyOf(SESSIONS.keySet())) if (actor.getServer() == event.getServer()) retire(actor);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SESSIONS.entrySet().removeIf(e -> e.getValue().level.getServer() == event.getServer()); }
}
