package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.monarch.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.huntersandgates.policy.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.*;
import com.huntersandgates.test.equipment.AuthorityFragmentFixture;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.VesselClaimSavedData;
import static com.huntersandgates.policy.AuthorityLedger.*;

/** Controlled native raid and real NPC planner prefix; not autonomous navigation, full Authority earning or natural fragment discovery. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchNpcTrialPrefixGameTests {
    public static final String PROPERTY = "huntersgates.monarchNpcTrialPrefix";
    public static final String TEST = "huntersgates:monarch_npc_plague_native_trial_prefix";
    private static final String BATCH = "huntersgates_monarch_npc_plague_trial_prefix";
    private static final String VOID_PROPERTY = "huntersgates.monarchNpcVoidPursuit";
    private static final String FULL_PROPERTY = "huntersgates.monarchNpcFullTrial";
    private static final String COMPLETE_PROPERTY = "huntersgates.monarchNpcCompleteTrial";
    private static final String COMPLETE_TEST = "huntersgates:monarch_npc_plague_native_complete_journey";
    private static final String FULL_TEST = "huntersgates:monarch_npc_plague_native_authority";
    private static final String VOID_TEST = "huntersgates:monarch_npc_void_native_pursuit_handoff";
    private static final Path VOID_EVIDENCE = Path.of("monarch-npc-void-pursuit-evidence.json");
    private static final Path EVIDENCE = Path.of("monarch-npc-trial-prefix-evidence.json");
    @GameTestGenerator public static Collection<TestFunction> nativeNpcTrialPrefix() {
        if(Boolean.getBoolean(COMPLETE_PROPERTY))return List.of(new TestFunction(BATCH,COMPLETE_TEST,"huntersgates:empty",
                48_000,0,true,helper->run(helper,false)));
        if (Boolean.getBoolean(FULL_PROPERTY))
            return List.of(new TestFunction(BATCH, FULL_TEST, "huntersgates:empty",
                    24_000, 0, true, helper -> run(helper, false)));
        if (Boolean.getBoolean(VOID_PROPERTY))
            return List.of(new TestFunction(BATCH, VOID_TEST, "huntersgates:empty",
                    16_000, 0, true, helper -> run(helper, true)));
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction(BATCH, TEST, "huntersgates:empty",
                16_000, 0, true, helper -> run(helper, false))) : List.of();
    }
    @BeforeBatch(batch=BATCH) public static void prepareCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch=BATCH) public static void restoreCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper, boolean voidPursuit) {
        Fixture[] current = {null}; boolean[] closed = {false}; long started = System.nanoTime();
        Runnable close = () -> { if (!closed[0]) { closed[0] = true; if (current[0] != null) current[0].close(); } };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(Boolean.getBoolean(COMPLETE_PROPERTY)?960:Boolean.getBoolean(FULL_PROPERTY) ? 480 : 240),
                        "Native trial prefix stays finite: " + (current[0] == null ? "capital" : current[0].status()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = voidPursuit ? new VoidPursuitFixture(helper) : Boolean.getBoolean(COMPLETE_PROPERTY)?new PlagueCompleteFixture(helper):Boolean.getBoolean(FULL_PROPERTY)
                            ? new PlagueAuthorityFixture(helper) : new Fixture(helper);
                    current[0].prepare();
                } else if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new IllegalStateException("Native NPC Authority prefix failed", failure);
            }
        });
    }

    private static class Fixture extends NativeSocietyNpcAegisAcquisitionGameTests.Fixture {
        final PowerPolicy originalPolicy;
        final AuthoritySettings originalAuthority;
        final Set<LivingEntity> originalHostiles = Collections.newSetFromMap(new IdentityHashMap<>());
        SocietyHunterProfile chosen;
        HunterEntity startingBody;
        UUID originalFragment;
        Consumer<EntityJoinLevelEvent> hostileObserver;
        Consumer<LivingIncomingDamageEvent> plagueIncomingObserver;
        Consumer<LivingDamageEvent.Post> plagueDamageObserver;
        Consumer<EntityJoinLevelEvent> plagueBroodObserver;
        Consumer<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> plagueBroodDeathObserver;
        Consumer<net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent> plagueBroodRemovalObserver;
        int plagueIncomingSamples, plagueDamageSamples, plaguePositionSamples;
        static final int PLAGUE_DIAGNOSTIC_LIMIT = 512;
        int plagueDiagnosticSamples, plagueSuppressedSnapshots, plagueBroodPositionSamples;
        int plaguePlannerSamples;
        boolean plaguePlannerTruncated;
        boolean plagueDiagnosticOverflow;
        Method plagueFatigueCost, plagueGlobalDelay;
        Field plagueRuntimeActive, plagueRuntimeLease, plagueRuntimeUntil, plagueRuntimeSummons;
        final Set<String> plagueDiagnosticWarnings = new LinkedHashSet<>();
        final Map<String, PlagueTraceWindow> plagueTraceWindows = new LinkedHashMap<>();
        final Map<UUID, LivingEntity> observedBroodBodies = new LinkedHashMap<>();
        final Map<UUID, PlagueHitBefore> plagueHitBefore = new LinkedHashMap<>();
        final Map<String,Integer> plagueIncomingByPath = new LinkedHashMap<>(), plagueDamageByPath = new LinkedHashMap<>();
        record PlagueTraceWindow(Map<String,Object> state, long firstTick, long lastTick, int observations) {}
        record PlagueSource(PowerEngine.StepLease lease, long until, List<LivingEntity> bodies) {}
        record PlaguePulse(String path, List<PlagueSource> sources) {}
        record PlagueHitBefore(long tick, String path, net.minecraft.world.damagesource.DamageSource source,
                               float health, float absorption) {}
        boolean prefixVerified, cleanupDone, plannerReceiptOverflow;
        NativeCastCommits.Subscription plannerWatch;
        long nextWatchRefresh = Long.MIN_VALUE;
        final Map<UUID, NativeCastCommits.Receipt> plannerReceipts = new LinkedHashMap<>();
        UUID observedColony;
        int controlledPlannerCalls;
        int controlledPlannerSuccesses;
        LivingEntity diagnosticTarget;
        boolean diagnosticApproach, diagnosticAbilityAccess;
        LivingEntity plaguePositionTarget;
        Vec3 plaguePositionEndpoint;
        final Deque<Vec3> plaguePlayerRoute = new ArrayDeque<>(), plagueBodyRoute = new ArrayDeque<>();
        int plaguePositionPlans, plagueBodySteps;
        int plaguePositionCandidates;
        long nextPlagueTargetSearch;
        String plaguePositionWait = "unplanned";
        final Set<Long> combatChunks = new LinkedHashSet<>();
        String nextAction = "prepare original NPC";

        Fixture(GameTestHelper helper) {
            super(helper);
            originalPolicy = PowerPolicyServer.policy(server);
            originalAuthority = PowerPolicyServer.authorityLedger(server).settings();
        }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-monarch-npc-trial-prefix"; }
        @Override Path evidenceFile() { return EVIDENCE; }
        @Override boolean desiredFinder(SocietyHunterProfile profile) {
            if(chosen==null||!profile.hunterId.equals(chosen.hunterId))return false;
            helper.assertTrue(civic.data.getHunterProfile(profile.hunterId)==profile,
                    "The original holder UUID resolves only to its current canonical saved profile");
            if(profile!=chosen){
                var carrier=(NativeGrowthCarrier)(Object)profile;
                helper.assertTrue(carrier.hg$getPowers()!=null&&carrier.hg$getMonarch()!=null
                                &&carrier.hg$getMonarch().monarchId().equals(trialIdentity()),
                        "Canonical profile rebinding preserves the actual saved power and Monarch identity");
                chosen=profile;
            }
            return true;
        }
        String trialIdentity() { return "plague"; }
        String trialFamily() { return "poison"; }
        @Override SocietyHunterProfile prerequisiteProfile(int index){
            if(index==1&&trialIdentity().equals("plague"))return new SocietyHunterProfile(UUID.nameUUIDFromBytes(
                    "huntersgates:plague_authority:original_cover".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    null,"Plague Authority native cover","S","Tanker");
            if(index!=0||!trialIdentity().equals("plague"))return super.prerequisiteProfile(index);
            return new SocietyHunterProfile(UUID.nameUUIDFromBytes("huntersgates:plague_authority:original_caster".getBytes(
                    java.nio.charset.StandardCharsets.UTF_8)),null,"Plague Authority native caster","S","Fighter");
        }
        Stage trialStage() { return Stage.PARTIAL; }
        void prepareEarlierHistory() {}
        @Override void beforeEntry() {
            super.beforeEntry();
            helper.assertTrue(PowerPolicyServer.authorityLedger(server).progress().isEmpty(),
                    "The fresh run supplies no Authority history");
            String family = trialFamily(), identity = trialIdentity();
            var families = new LinkedHashMap<>(originalPolicy.families()); var previous = families.get(family);
            families.put(family, new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, previous.rarity(),
                    previous.playerWeight(), previous.npcWeight(), true, false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
            setPolicy(new PowerPolicy(families, originalPolicy.playerPools(), originalPolicy.npcPools(), originalPolicy.npcMastery(),
                    originalPolicy.playerStart(), new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
            chosen = profiles.getFirst();
            NativeSocietyGrowthBridge.enroll(chosen);
            var owner = (NativeGrowthCarrier) (Object) chosen;
            helper.assertTrue(owner.hg$getGrowth() != null && owner.hg$getPowers() == null
                            && owner.hg$getQuarantinedPowers() == null && owner.hg$getPendingPowers() == null,
                    "Only the fresh disposable profile receives the explicit mastery prerequisite");
            var initial = NativePowerState.fresh(chosen.hunterId, family);
            var portfolio = initial.portfolio(); var mastery = portfolio.families().get(family);
            owner.hg$setPowers(initial.withPortfolio(portfolio.progress(family,
                    mastery.preserveLegacy(PowerMastery.TRANSCENDENT, mastery.legacyAbilities()))));
            PowerPolicyServer.observeExisting(server, PowerHolder.nativeHunter(chosen.hunterId), family);
            civic.data.setDirty();
            HunterPresenceManager.materializeNearPlayer(hunter.player, chosen);
            helper.assertTrue(chosen.presenceEntityId != null && home.getEntity(chosen.presenceEntityId) instanceof HunterEntity,
                    "The controlled profile has a real native Overworld presence");
            startingBody = (HunterEntity) home.getEntity(chosen.presenceEntityId);
            helper.assertTrue(HunterPresenceManager.profileFor(civic.data, startingBody) == chosen
                            && PowerProgression.earned(startingBody, family) == PowerMastery.TRANSCENDENT,
                    "The disclosed mastery setup belongs to the real profile");
            NativeSocietyMonarchFixtures.qualify(helper, startingBody, identity);
            setPolicy(PowerPolicyServer.policy(server).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
            var rules = new LinkedHashMap<>(originalAuthority.npcAccess()); var prior = rules.get(identity);
            boolean complete = trialStage() == Stage.COMPLETE;
            rules.put(identity, new AuthoritySettings.NpcRule(true, prior.trading(), true, complete || prior.complete()));
            setAuthority(new AuthoritySettings(true, originalAuthority.npcTrading(), true, complete,
                    originalAuthority.discoveryChancePerMillion(), rules));
            var fragment = AuthorityFragmentFixture.issue(helper, startingBody, identity); originalFragment = fragment.id();
            String result = MonarchAuthorityTrials.attune(startingBody);
            var ledger = PowerPolicyServer.authorityLedger(server);
            var progress = ledger.progress(holder(), identity).orElseThrow();
            helper.assertTrue(progress.stage() == Stage.ATTUNED && progress.fragment().equals(originalFragment)
                            && ledger.fragment(originalFragment).orElseThrow().consumed()
                            && MonarchAuthorityProof.qualified(ledger, holder(), identity, Stage.ATTUNED)
                            && !MonarchAuthorityTrials.partialQualified(startingBody),
                    "Production attunement earns only attunement: " + result);
            helper.assertTrue(!MonarchAuthorityTrials.deferNpcCastForAdmission(startingBody)
                            && chosen.isAvailableForPublicContract(home.getGameTime()),
                    "An Overworld presence cannot start the trial and remains eligible for the original public matchmaking");
            hostileObserver = event -> {
                if (event.getLevel() != dungeon || !(event.getEntity() instanceof DungeonMobEntity body)) return;
                boolean original = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(DungeonMobLevelAdapter.class.getName()) && frame.getMethodName().equals("spawnExact")));
                if (original) {
                    helper.assertTrue(originalHostiles.size() < 512, "Native hostile observation is bounded");
                    originalHostiles.add(body);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, hostileObserver);
            if (trialIdentity().equals("plague")) observePlaguePulses();
            prepareEarlierHistory();
        }
        void observePlaguePulses() {
            // Fixture-only read access to the real cost and existing leases.
            // Never execute a power, create a lease, or alter runtime state.
            try {
                plagueFatigueCost = NativeSocietyPowerBridge.class.getDeclaredMethod("fatigueCost", SocietyHunterProfile.class, String.class);
                plagueGlobalDelay = NativeSocietyPowerBridge.class.getDeclaredMethod("globalDelay", SocietyHunterProfile.class);
                plagueFatigueCost.setAccessible(true); plagueGlobalDelay.setAccessible(true);
                plagueRuntimeActive = PowerRuntime.class.getDeclaredField("ACTIVE"); plagueRuntimeActive.setAccessible(true);
                var active = Arrays.stream(PowerRuntime.class.getDeclaredClasses()).filter(type -> type.getSimpleName().equals("Active")).findFirst().orElseThrow();
                plagueRuntimeLease = active.getDeclaredField("lease"); plagueRuntimeLease.setAccessible(true);
                plagueRuntimeUntil = active.getDeclaredField("until"); plagueRuntimeUntil.setAccessible(true);
                plagueRuntimeSummons = active.getDeclaredField("summons"); plagueRuntimeSummons.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException failure) {
                plagueDiagnosticWarning("reflection_unavailable", failure.toString());
            }
            // Passive, bounded observations of this original body's real
            // field/summon hits; never change damage, susceptibility or facts.
            plagueIncomingObserver = event -> {
                if (event.getSource().getEntity() != raidBody) return;
                var pulse = originalPlaguePulse(event.getEntity()); if (pulse == null) return;
                int pathSample = plagueIncomingByPath.getOrDefault(pulse.path(), 0);
                if (pathSample >= 32) { plagueDiagnosticWarning("incoming_" + pulse.path() + "_limit", "32 incoming observations retained for this path"); return; }
                plagueIncomingByPath.put(pulse.path(), pathSample + 1);
                var target = event.getEntity();
                plagueHitBefore.put(target.getUUID(), new PlagueHitBefore(dungeon.getGameTime(), pulse.path(),
                        event.getSource(), target.getHealth(), target.getAbsorptionAmount()));
                var sample = plaguePulseSample("incoming", target, pulse);
                sample.put("sample", ++plagueIncomingSamples);
                sample.put("path_sample", pathSample + 1);
                sample.put("original_damage", event.getOriginalAmount());
                sample.put("incoming_damage", event.getAmount());
                sample.put("canceled", event.isCanceled());
                emitPlagueDiagnostic("HG_MONARCH_NPC_PLAGUE_PULSE", sample);
            };
            plagueDamageObserver = event -> {
                if (event.getSource().getEntity() != raidBody) return;
                var pulse = originalPlaguePulse(event.getEntity()); if (pulse == null) return;
                int pathSample = plagueDamageByPath.getOrDefault(pulse.path(), 0);
                if (pathSample >= 32) { plagueDiagnosticWarning("damage_" + pulse.path() + "_limit", "32 damage observations retained for this path"); return; }
                plagueDamageByPath.put(pulse.path(), pathSample + 1);
                // This native event precedes PowerTargets.hit's status grant
                // and mastery callback; poison here is its pre-grant state.
                var target = event.getEntity();
                var sample = plaguePulseSample("damage_post_before_status", target, pulse);
                sample.put("sample", ++plagueDamageSamples);
                sample.put("path_sample", pathSample + 1);
                sample.put("original_damage", event.getOriginalDamage());
                sample.put("health_damage", event.getNewDamage());
                sample.put("absorbed_damage", event.getReduction(DamageContainer.Reduction.ABSORPTION));
                sample.put("armor_reduction", event.getReduction(DamageContainer.Reduction.ARMOR));
                var before = plagueHitBefore.remove(target.getUUID());
                boolean paired = before != null && before.tick() == dungeon.getGameTime()
                        && before.path().equals(pulse.path()) && before.source() == event.getSource();
                sample.put("paired_incoming_snapshot", paired);
                if (paired) sample.put("observed_health_absorption_delta", Math.max(0, before.health() + before.absorption() - target.getHealth() - target.getAbsorptionAmount()));
                emitPlagueDiagnostic("HG_MONARCH_NPC_PLAGUE_PULSE", sample);
            };
            plagueBroodObserver = event -> {
                if (cleanupDone || raidBody == null || event.getLevel() != dungeon
                        || !(event.getEntity() instanceof LivingEntity body)
                        || body.getType() != net.minecraft.world.entity.EntityType.CAVE_SPIDER
                        || !body.getPersistentData().getBoolean("huntersgates_temporary_summon")
                        || !raidBody.getUUID().toString().equals(body.getPersistentData().getString("huntersgates_summoner"))) return;
                var cast = NativeCastCommits.currentInvocationIdentity(raidBody, MonarchTechniques.PLAGUE_BROOD);
                var receipt = cast == null ? null : plannerReceipts.get(cast);
                if (observedBroodBodies.size() >= 16) { plagueDiagnosticWarning("brood_join_limit", "16 original-owner temporary bodies retained"); return; }
                observedBroodBodies.put(body.getUUID(), body);
                var sample = new LinkedHashMap<String,Object>();
                sample.put("world_tick", home.getGameTime()); sample.put("native_tick", dungeon.getGameTime());
                sample.put("body", raidBody.getUUID().toString()); sample.put("summon", body.getUUID().toString());
                sample.put("position", body.position().toString()); sample.put("ability", cast == null ? "unavailable" : MonarchTechniques.PLAGUE_BROOD);
                sample.put("native_cast", cast == null ? "unavailable" : cast.toString());
                sample.put("paid_planner_receipt_observed", receipt != null && receipt.abilityId().equals(MonarchTechniques.PLAGUE_BROOD));
                sample.put("scope", "original_owner_tagged_join_runtime_ownership_checked_later");
                emitPlagueDiagnostic("HG_MONARCH_NPC_BROOD_JOIN", sample);
            };
            plagueBroodDeathObserver = event -> {
                var body = event.getEntity();
                if (cleanupDone || observedBroodBodies.get(body.getUUID()) != body) return;
                var sample = broodDepartureSample(body);
                var source = event.getSource().getEntity();
                sample.put("damage_type", event.getSource().getMsgId());
                sample.put("attacker", source == null ? "none" : source.getUUID().toString());
                sample.put("attacker_type", source == null ? "none" : BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()).toString());
                sample.put("death_event_canceled", event.isCanceled());
                emitPlagueDiagnostic("HG_MONARCH_NPC_BROOD_DEATH", sample);
            };
            plagueBroodRemovalObserver = event -> {
                if (cleanupDone || !(event.getEntity() instanceof LivingEntity body)
                        || observedBroodBodies.get(body.getUUID()) != body) return;
                var sample = broodDepartureSample(body);
                sample.put("removal_reason", body.getRemovalReason() == null ? "none" : body.getRemovalReason().name());
                sample.put("removal_path", StackWalker.getInstance().walk(frames -> frames
                        .filter(frame -> !frame.getClassName().startsWith("net.neoforged.bus.")
                                && !frame.getClassName().startsWith("org.spongepowered."))
                        .limit(24).map(frame -> frame.getClassName()+"#"+frame.getMethodName()).toList()));
                emitPlagueDiagnostic("HG_MONARCH_NPC_BROOD_REMOVAL", sample);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true,
                    net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class, plagueBroodDeathObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                    net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class, plagueBroodRemovalObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, plagueIncomingObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, plagueDamageObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, plagueBroodObserver);
        }
        Map<String,Object> broodDepartureSample(LivingEntity body) {
            var sample = new LinkedHashMap<String,Object>();
            sample.put("world_tick", home.getGameTime()); sample.put("native_tick", dungeon.getGameTime());
            sample.put("summon", body.getUUID().toString()); sample.put("position", body.position().toString());
            sample.put("health", body.getHealth()); sample.put("maximum_health", body.getMaxHealth());
            sample.put("alive", body.isAlive()); sample.put("removed", body.isRemoved());
            var source = plagueRuntimeSources(PowerCatalog.Operator.SUMMON).stream()
                    .filter(value -> value.bodies().contains(body)).findFirst().orElse(null);
            sample.put("native_cast", source == null || source.lease().nativeCastIdentity() == null
                    ? "unavailable" : source.lease().nativeCastIdentity().toString());
            return sample;
        }
        List<PlagueSource> plagueRuntimeSources(PowerCatalog.Operator operator) {
            if (plagueRuntimeActive == null || plagueRuntimeLease == null || plagueRuntimeUntil == null || plagueRuntimeSummons == null) return List.of();
            try {
                var actorStates = ((Map<?,?>) plagueRuntimeActive.get(null)).get(raidBody);
                if (!(actorStates instanceof List<?> states)) return List.of();
                var result = new ArrayList<PlagueSource>();
                for (var state : List.copyOf(states)) {
                    var lease = (PowerEngine.StepLease) plagueRuntimeLease.get(state);
                    long until = plagueRuntimeUntil.getLong(state);
                    if (lease.step().type() != operator || until <= dungeon.getGameTime() || !lease.valid(raidBody)) continue;
                    var bodies = ((List<?>) plagueRuntimeSummons.get(state)).stream().filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast).toList();
                    result.add(new PlagueSource(lease, until, bodies));
                }
                return List.copyOf(result);
            } catch (ReflectiveOperationException | RuntimeException failure) {
                plagueDiagnosticWarning("source_read_failed", failure.toString()); return List.of();
            }
        }
        PlaguePulse originalPlaguePulse(LivingEntity target) {
            if (cleanupDone || raidBody == null || target.level() != dungeon || dungeon.getEntity(raidBody.getUUID()) != raidBody) return null;
            String path = StackWalker.getInstance().walk(frames -> frames.map(frame ->
                    frame.getClassName().equals(MonarchFields.class.getName()) && frame.getMethodName().equals("plague") ? "domain"
                    : frame.getClassName().equals(PowerRuntime.class.getName()) && frame.getMethodName().equals("tickSummons") ? "summon" : "")
                    .filter(value -> !value.isEmpty()).findFirst().orElse(""));
            if (path.equals("domain")) return new PlaguePulse(path, plagueRuntimeSources(PowerCatalog.Operator.DOMAIN).stream()
                    .filter(source -> source.lease().abilityId().equals(MonarchTechniques.PLAGUE_DOMAIN)).toList());
            if (!path.equals("summon")) return null;
            var sources = plagueRuntimeSources(PowerCatalog.Operator.SUMMON);
            return sources.stream().anyMatch(source -> source.lease().abilityId().equals(MonarchTechniques.PLAGUE_BROOD))
                    ? new PlaguePulse(path, sources) : null;
        }
        Map<String,Object> plaguePulseSample(String phase, LivingEntity target, PlaguePulse pulse) {
            var tag = target.getPersistentData();
            var source = instance.encounter(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)).orElse(null);
            var sample = new LinkedHashMap<String,Object>();
            sample.put("phase", phase); sample.put("world_tick", home.getGameTime());
            sample.put("native_tick", dungeon.getGameTime()); sample.put("body", raidBody.getUUID().toString());
            sample.put("actor_int", SocietyPowerAccess.intelligence(raidBody));
            sample.put("nominal_domain_damage", nominalDamage(MonarchTechniques.PLAGUE_DOMAIN, PowerCatalog.Operator.DOMAIN));
            sample.put("nominal_brood_damage", nominalDamage(MonarchTechniques.PLAGUE_BROOD, PowerCatalog.Operator.SUMMON));
            sample.put("pulse_path", pulse.path());
            sample.put("source_attribution", pulse.sources().size() == 1 ? "unique_live_lease_in_filtered_stack" : "unresolved_or_multiple_live_leases");
            sample.put("source_candidates", pulse.sources().stream().map(activeSource -> {
                var receipt = NativeCastCommits.paidReceipt(raidBody, activeSource.lease()).orElse(null);
                var value = new LinkedHashMap<String,Object>();
                value.put("ability", activeSource.lease().abilityId());
                value.put("native_cast", activeSource.lease().nativeCastIdentity() == null ? "unavailable" : activeSource.lease().nativeCastIdentity().toString());
                value.put("paid_receipt_present", receipt != null); value.put("until_native_tick", activeSource.until());
                if (receipt != null) { value.put("payment_tick", receipt.tick()); value.put("paid_fatigue", receipt.paidAmount()); }
                return value;
            }).toList());
            sample.put("active_domains", PowerRuntime.activeTechniques(raidBody, PowerCatalog.Operator.DOMAIN));
            sample.put("target", target.getUUID().toString());
            sample.put("target_type", BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
            sample.put("target_position", target.position().toString());
            sample.put("target_health", target.getHealth()); sample.put("target_absorption", target.getAbsorptionAmount());
            sample.put("actual_hostile", actualHostile(target));
            sample.put("original_join_observed", originalHostiles.contains(target));
            sample.put("same_loaded_body", dungeon.getEntity(target.getUUID()) == target && !target.isRemoved());
            sample.put("runtime_spawn", tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG));
            sample.put("instance", tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG));
            sample.put("instance_matches", instance.id().toString().equals(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG)));
            sample.put("encounter", tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG));
            sample.put("marker", tag.getString(DungeonMobLevelAdapter.MARKER_TAG));
            sample.put("encounter_known", source != null);
            sample.put("encounter_activated", source != null && source.activated());
            sample.put("encounter_completed", source != null && source.completed());
            sample.put("encounter_boss", source != null && source.boss());
            sample.put("tracked", source != null && source.trackedMobs().contains(target.getUUID()));
            sample.put("marker_known", source != null && source.markers().stream()
                    .anyMatch(marker -> marker.id().equals(tag.getString(DungeonMobLevelAdapter.MARKER_TAG))));
            sample.put("in_room", inRoom(target.blockPosition()));
            sample.put("mastery_farm", tag.getBoolean("huntersgates_mastery_farm"));
            sample.put("summoner_tag", tag.contains("huntersgates_summoner"));
            sample.put("burning", target.isOnFire());
            sample.put("poisoned", target.hasEffect(net.minecraft.world.effect.MobEffects.POISON));
            sample.put("nearby_original_spread_candidates",originalHostiles.stream().filter(this::actualHostile)
                    .filter(candidate->candidate!=target&&target.distanceToSqr(candidate)<=49)
                    .sorted(Comparator.comparingDouble(target::distanceToSqr)).limit(8)
                    .map(candidate->Map.of("target",candidate.getUUID().toString(),"distance_squared",target.distanceToSqr(candidate),
                            "infectable",MonarchFields.infectable(candidate),
                            "spread_reach",MonarchFields.withinPlagueSpreadReach(target,candidate),
                            "actor_distance_squared",raidBody.distanceToSqr(candidate))).toList());
            var currentAttempt = attempt(); var colony = currentAttempt == null ? null : objective(currentAttempt, 0);
            sample.put("matches_colony_target", colony != null && colony.target().equals(target.getUUID()));
            if (colony != null) sample.put("colony_deadline", colony.tick() + MonarchAuthorityProof.goals(currentAttempt.monarch(), currentAttempt.stage()).get(1).maximumGap());
            return sample;
        }
        void closePlaguePulseObservers() {
            try {
                if (plagueIncomingObserver != null) NeoForge.EVENT_BUS.unregister(plagueIncomingObserver);
            } finally {
                try { if (plagueDamageObserver != null) NeoForge.EVENT_BUS.unregister(plagueDamageObserver); }
                finally {
                    try { if (plagueBroodObserver != null) NeoForge.EVENT_BUS.unregister(plagueBroodObserver); }
                    finally {
                        try { if (plagueBroodDeathObserver != null) NeoForge.EVENT_BUS.unregister(plagueBroodDeathObserver); }
                        finally { if (plagueBroodRemovalObserver != null) NeoForge.EVENT_BUS.unregister(plagueBroodRemovalObserver); }
                    }
                }
            }
        }
        void emitPlagueDiagnostic(String marker, Map<String,Object> sample) {
            if (!trialIdentity().equals("plague") || plagueDiagnosticOverflow) return;
            // Reserve the final record for explicit truncation, including on failure.
            if (plagueDiagnosticSamples >= PLAGUE_DIAGNOSTIC_LIMIT - 1) {
                plagueDiagnosticOverflow = true; plagueDiagnosticSamples++;
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_PLAGUE_DIAGNOSTIC_OVERFLOW {}",
                        new GsonBuilder().create().toJson(Map.of("limit", PLAGUE_DIAGNOSTIC_LIMIT,
                                "world_tick", home.getGameTime(), "controlled_calls", controlledPlannerCalls,
                                "suppressed_unchanged_snapshots", plagueSuppressedSnapshots)));
                return;
            }
            sample.put("diagnostic_record", ++plagueDiagnosticSamples);
            com.mojang.logging.LogUtils.getLogger().info("{} {}", marker, new GsonBuilder().create().toJson(sample));
        }
        void plagueDiagnosticWarning(String reason, String detail) {
            if (plagueDiagnosticWarnings.size() >= 8 || !plagueDiagnosticWarnings.add(reason)) return;
            var sample = new LinkedHashMap<String,Object>(); sample.put("reason", reason); sample.put("detail", detail);
            sample.put("world_tick", home.getGameTime());
            emitPlagueDiagnostic("HG_MONARCH_NPC_PLAGUE_DIAGNOSTIC_WARNING", sample);
        }
        void plaguePlannerSnapshot(String phase, String result) {
            if (!trialIdentity().equals("plague") || cleanupDone || raidBody == null || stage < 3 || stage > 4) return;
            // Keep room inside the existing global ceiling for payment, death,
            // removal and final-summary events during long failed attempts.
            if (plaguePlannerSamples >= 320) {
                if (!plaguePlannerTruncated) {
                    plaguePlannerTruncated = true;
                    emitPlagueDiagnostic("HG_MONARCH_NPC_PLANNER_STATE_TRUNCATED", new LinkedHashMap<>(Map.of(
                            "world_tick", home.getGameTime(), "snapshot_limit", 320, "scope", "planner_snapshots_only")));
                }
                return;
            }
            try {
                long now = home.getGameTime(), nativeNow = dungeon.getGameTime();
                var tag = raidBody.getPersistentData(); var powers = NativePowerStorage.state(raidBody).orElse(null);
                var owner = HunterPresenceManager.profileFor(civic.data, raidBody);
                var attempt = attempt(); var goal = MonarchAuthorityProof.next(attempt).orElse(null);
                var ability = goal == null ? null : PowerCatalog.get().abilities().get(goal.ability());
                var plan = MonarchAuthorityProof.npcCastPlan(attempt,now);
                int cost = owner == null || ability == null || plagueFatigueCost == null ? -1
                        : (int) plagueFatigueCost.invoke(null, owner, ability.cost());
                int delay = owner == null || plagueGlobalDelay == null ? -1 : (int) plagueGlobalDelay.invoke(null, owner);
                int fatigue = tag.contains(HunterCombatAIManager.TAG_FATIGUE, net.minecraft.nbt.Tag.TAG_INT)
                        ? tag.getInt(HunterCombatAIManager.TAG_FATIGUE) : -1;
                boolean nativeReadyPresent = tag.contains(HunterCombatAIManager.TAG_GLOBAL_READY, net.minecraft.nbt.Tag.TAG_LONG);
                long nativeReady = nativeReadyPresent ? tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY) : Long.MAX_VALUE;
                long customReady = powers == null ? Long.MAX_VALUE : powers.globalReadyAt();
                long yieldUntil = powers == null || delay < 0 || customReady > Long.MAX_VALUE - delay ? Long.MAX_VALUE : customReady + delay;
                var target = raidBody.getTarget();
                var state = new LinkedHashMap<String,Object>();
                state.put("stage", stage); state.put("fatigue", fatigue);
                state.put("profile_fatigue", owner == null ? -1 : owner.combatFatigue);
                state.put("original_profile", owner == chosen); state.put("initialized", tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED));
                state.put("native_ready_present", nativeReadyPresent); state.put("native_ready_at", nativeReady);
                state.put("native_ready", nativeReadyPresent && nativeReady >= 0 && nativeNow >= nativeReady);
                String lastSkill = tag.getString(HunterCombatAIManager.TAG_LAST_SKILL);
                state.put("last_skill", lastSkill); state.put("custom_ready_at", customReady);
                state.put("custom_global_delay", delay); state.put("custom_yield_until", yieldUntil);
                state.put("custom_yield_ready", !lastSkill.startsWith("huntersgates:") || now >= yieldUntil);
                state.put("attempt", attempt == null ? "none" : attempt.id().toString());
                state.put("attempt_status", attempt == null ? "none" : attempt.status().name());
                state.put("goal", goal == null ? "none" : goal.ability());
                state.put("goal_name", goal == null ? "none" : goal.name());
                state.put("goal_cost_band", ability == null ? "none" : ability.cost()); state.put("goal_native_cost", cost);
                state.put("remaining_capacity", fatigue >= 0 && fatigue <= 100 ? 100 - fatigue : -1);
                state.put("goal_affordable", cost > 0 && fatigue >= 0 && fatigue <= 100 - cost);
                state.put("goal_ready", ability != null && powers != null && powers.ready(ability.id(), now));
                state.put("goal_can_use", ability != null && NativeSocietyPowerBridge.canUseAbility(raidBody, ability));
                state.put("preferred", plan.preferredAbility().orElse("none"));
                state.put("budget_ability",plan.budgetAbility().orElse("none"));
                state.put("retained_abilities", plan.retainedAbilities()); state.put("future_abilities", plan.futureAbilities());
                state.put("native_target", target == null ? "none" : target.getUUID().toString());
                state.put("target_actual_hostile", target != null && actualHostile(target));
                state.put("target_rule_matches", target != null && plan.targetRule().map(rule -> rule.matches(target.getUUID())).orElse(true));
                state.put("target_los", target != null && raidBody.hasLineOfSight(target));
                if (goal != null && attempt != null) state.put("goal_deadline", objective(attempt, 0) == null
                        ? attempt.startedAt() + MonarchAuthorityProof.MAX_IDLE_TICKS
                        : MonarchAuthorityProof.lastProvenActivity(attempt) + goal.maximumGap());
                if (!result.isEmpty()) state.put("controlled_result", result);
                var previous = plagueTraceWindows.get(phase);
                if (previous != null && previous.state().equals(state) && !result.equals("success")) {
                    plagueTraceWindows.put(phase, new PlagueTraceWindow(previous.state(), previous.firstTick(), now, previous.observations() + 1));
                    plagueSuppressedSnapshots++; return;
                }
                plagueTraceWindows.put(phase, new PlagueTraceWindow(Map.copyOf(state), now, now, 1));
                var sample = new LinkedHashMap<>(state);
                sample.put("phase", phase); sample.put("world_tick", now); sample.put("native_tick", nativeNow);
                sample.put("body", raidBody.getUUID().toString()); sample.put("controlled_calls", controlledPlannerCalls);
                sample.put("controlled_successes", controlledPlannerSuccesses); sample.put("planner_receipts", plannerReceipts.size());
                sample.put("target_distance_squared", target == null ? -1 : raidBody.distanceToSqr(target));
                if (previous != null) { sample.put("previous_state_first_tick", previous.firstTick());
                    sample.put("previous_state_last_tick", previous.lastTick()); sample.put("previous_state_observations", previous.observations()); }
                plaguePlannerSamples++;
                emitPlagueDiagnostic("HG_MONARCH_NPC_PLANNER_STATE", sample);
            } catch (ReflectiveOperationException | RuntimeException failure) {
                plagueDiagnosticWarning("planner_snapshot_failed", failure.toString());
            }
        }
        void sampleBroodBodies(long now) {
            if (!trialIdentity().equals("plague") || observedBroodBodies.isEmpty() || now % 20 != 0) return;
            if (plagueBroodPositionSamples >= 64) { plagueDiagnosticWarning("brood_position_limit", "64 body observations retained"); return; }
            var owned = PowerRuntime.liveOwnedSummons(raidBody);
            var sources = plagueRuntimeSources(PowerCatalog.Operator.SUMMON);
            var currentAttempt = attempt(); var colony = currentAttempt == null ? null : objective(currentAttempt, 0);
            var target = colony == null ? null : dungeon.getEntity(colony.target());
            for (var body : observedBroodBodies.values()) {
                if (plagueBroodPositionSamples >= 64) break;
                // Departures have their own receipts. Do not spend the bounded
                // position inventory repeatedly observing an old removed body.
                if (!body.isAlive() || body.isRemoved()) continue;
                var source = sources.stream().filter(value -> value.bodies().contains(body)).findFirst().orElse(null);
                var sample = new LinkedHashMap<String,Object>();
                sample.put("sample", ++plagueBroodPositionSamples); sample.put("world_tick", now); sample.put("native_tick", dungeon.getGameTime());
                sample.put("body", raidBody.getUUID().toString()); sample.put("summon", body.getUUID().toString());
                sample.put("position", body.position().toString()); sample.put("alive", body.isAlive()); sample.put("removed", body.isRemoved());
                sample.put("same_loaded_body", dungeon.getEntity(body.getUUID()) == body); sample.put("runtime_owned", owned.contains(body));
                sample.put("ability", source == null ? "unavailable" : source.lease().abilityId());
                sample.put("native_cast", source == null || source.lease().nativeCastIdentity() == null ? "unavailable" : source.lease().nativeCastIdentity().toString());
                sample.put("until_native_tick", source == null ? -1 : source.until());
                sample.put("colony_target", colony == null ? "none" : colony.target().toString());
                sample.put("colony_distance_squared", target == null ? -1 : body.distanceToSqr(target));
                sample.put("colony_los", target != null && !body.isRemoved() && body.hasLineOfSight(target));
                var nativeTarget=raidBody.getTarget();
                sample.put("current_target",nativeTarget==null?"none":nativeTarget.getStringUUID());
                sample.put("current_target_position",nativeTarget==null?"none":nativeTarget.position().toString());
                sample.put("current_target_distance_squared",nativeTarget==null?-1:body.distanceToSqr(nativeTarget));
                sample.put("current_target_los",nativeTarget!=null&&body.hasLineOfSight(nativeTarget));
                emitPlagueDiagnostic("HG_MONARCH_NPC_BROOD_POSITION", sample);
            }
        }
        void closePlagueDiagnostics() {
            if (!trialIdentity().equals("plague")) return;
            var sample = new LinkedHashMap<String,Object>();
            sample.put("world_tick", home.getGameTime()); sample.put("controlled_calls", controlledPlannerCalls);
            sample.put("controlled_successes", controlledPlannerSuccesses); sample.put("suppressed_unchanged_snapshots", plagueSuppressedSnapshots);
            sample.put("warnings", plagueDiagnosticWarnings); sample.put("overflow", plagueDiagnosticOverflow);
            sample.put("final_state_windows", plagueTraceWindows);
            emitPlagueDiagnostic("HG_MONARCH_NPC_PLAGUE_DIAGNOSTIC_SUMMARY", sample);
            plagueHitBefore.clear(); observedBroodBodies.clear();
        }
        PowerHolder holder() { return PowerHolder.nativeHunter(chosen.hunterId); }
        void setPolicy(PowerPolicy next) {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), next);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(next), "Disposable policy reaches its original owner");
        }
        void setAuthority(AuthoritySettings next) {
            var old = PowerPolicyServer.authorityLedger(server);
            if (!old.settings().equals(next)) helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server,
                    PowerPolicyServer.revision(server), old, old.withSettings(next)), "Original Authority settings are retained");
        }
        @Override boolean readyForBoss() {
            if (!super.readyForBoss()) return false;
            helper.assertTrue(raidBody != startingBody && finderProfile == chosen,
                    "Actual donor-spawned native raid body belongs to the same attuned profile");
            helper.assertTrue(NativeAegisDiscovery.npcParty(raidBody, instance.id()) != null,
                    "The original attuned raid body retains its authenticated native party: " + status());
            helper.assertTrue(holder().equals(AuthorityFragmentCustody.holder(raidBody)),
                    "The original attuned raid body retains eligible custody: " + status()
                            + " noAi=" + raidBody.isNoAi() + " eligible=" + SocietyPowerAccess.eligible(raidBody)
                            + " life=" + chosen.status + " operation=" + chosen.operationalState
                            + " injury=" + chosen.injuryDaysRemaining + " retirement=" + chosen.retirementRequested);
            refreshPlannerWatch();
            return true;
        }
        @Override boolean moveToEncounter(Vec3 ignoredBossRoom) throws Exception {
            // This prefix ends before boss combat. Start the original party at
            // its authenticated entrance instead of the parent boss-kill
            // fixture's straight-line transfer across unrelated room bounds.
            // Native generation still activates the original untouched boss;
            // the parent's actual gate-unload/admission controls still run.
            return super.moveToEncounter(hunter.player.position());
        }
        void refreshPlannerWatch() {
            long now = dungeon.getGameTime();
            if (plannerWatch != null && now < nextWatchRefresh) return;
            if (plannerWatch != null) plannerWatch.close();
            plannerWatch = NativeCastCommits.observe(raidBody, 200, receipt -> {
                // This is an observer of the completed native payment, not a way
                // to fabricate a cast or its later Authority outcome.
                boolean planner = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(NativeSocietyPowerBridge.class.getName())
                                && frame.getMethodName().equals("tickCombat")));
                if (!planner || receipt.paymentKind() != NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                        || receipt.paidAmount() <= 0 || receipt.borrowed() || receipt.level() != dungeon
                        || !receipt.holder().equals(holder()) || !receipt.actorId().equals(raidBody.getUUID())) return;
                if (plannerReceipts.size() >= 128) { plannerReceiptOverflow = true; return; }
                plannerReceipts.putIfAbsent(receipt.eventId(), receipt);
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_MONARCH_NPC_PLANNER_PAYMENT ability={} event={} paid_fatigue={} native_tick={} world_tick={} body={}",
                        receipt.abilityId(),receipt.eventId(),receipt.paidAmount(),receipt.tick(),home.getGameTime(),raidBody.getUUID());
            }).orElseThrow(() -> new IllegalStateException("Original native planner payment observer unavailable"));
            nextWatchRefresh = now + 100;
        }
        boolean actualHostile(LivingEntity body) {
            if (body == boss || !originalHostiles.contains(body) || !body.isAlive() || body.isRemoved()
                    || body.level() != dungeon || dungeon.getEntity(body.getUUID()) != body) return false;
            var tag = body.getPersistentData();
            if (!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                    || !instance.id().toString().equals(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG))) return false;
            var source = instance.encounter(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)).orElse(null);
            return source != null && source.activated() && !source.completed() && !source.boss()
                    && source.trackedMobs().contains(body.getUUID())
                    && source.markers().stream().anyMatch(m -> m.id().equals(tag.getString(DungeonMobLevelAdapter.MARKER_TAG)))
                    && com.huntersandgates.equipment.NativeDungeonFootprint.contains(instance,body.blockPosition())
                    && SocietyPowerAccess.validTarget(raidBody, body);
        }
        Attempt attempt() {
            var candidates = PowerPolicyServer.authorityLedger(server).attempts().values().stream()
                    .filter(a -> a.holder().equals(holder()) && a.stage() == trialStage() && a.monarch().equals(trialIdentity())).toList();
            helper.assertTrue(candidates.size() <= 1, "No replacement trial fills the original native journal");
            return candidates.isEmpty() ? null : candidates.getFirst();
        }
        Fact objective(Attempt attempt, int index) {
            String key = MonarchAuthorityProof.objective(attempt.monarch(), attempt.stage(), MonarchAuthorityProof.goals(attempt.monarch(), attempt.stage()).get(index));
            return attempt.facts().values().stream().filter(f -> f.objective().equals(key)).findFirst().orElse(null);
        }
        void verifyFirstColony(Attempt attempt) {
            var colony=objective(attempt,0);
            if(colony==null)return;
            if(observedColony!=null){
                helper.assertTrue(observedColony.equals(colony.event()),
                        "The first original infection observation cannot be replaced");
                return;
            }
            var payment=attempt.facts().get(MonarchAuthorityProof.paymentEvent(colony.nativeCast()));
            var receipt=plannerReceipts.get(colony.nativeCast());
            var target=dungeon.getEntity(colony.target());
            var progress=PowerPolicyServer.authorityLedger(server).progress(holder(),"plague").orElseThrow();
            helper.assertTrue(colony.objective().equals(MonarchAuthorityProof.objective("plague",trialStage(),MonarchAuthorityProof.goals("plague",trialStage()).getFirst()))
                            &&MonarchAuthorityProof.headerFact(attempt).objective().equals(MonarchAuthorityProof.header("plague",trialStage()))
                            &&target instanceof LivingEntity&&actualHostile((LivingEntity)target)
                            &&payment!=null&&payment.target().equals(raidBody.getUUID())
                            &&payment.objective().equals(MonarchAuthorityProof.paymentObjective(holder(),MonarchTechniques.PLAGUE_DOMAIN))
                            &&colony.nativeCast().equals(payment.nativeCast())
                            &&payment.tick()>attempt.startedAt()&&payment.tick()<=colony.tick()
                            &&receipt!=null&&receipt.abilityId().equals(MonarchTechniques.PLAGUE_DOMAIN)
                            &&receipt.actorId().equals(raidBody.getUUID())&&receipt.holder().equals(holder())
                            &&receipt.paidAmount()>0&&!receipt.borrowed()
                            &&progress.stage()==(trialStage()==Stage.PARTIAL?Stage.ATTUNED:Stage.PARTIAL)
                            &&MonarchAuthorityTrials.partialQualified(raidBody)==(trialStage()==Stage.COMPLETE),
                    "The original paid planner establishes a versioned infection while Authority remains unearned");
            observedColony=colony.event();
            var observation=new LinkedHashMap<String,Object>();
            observation.put("scope","first_native_colony_only");
            observation.put("world_tick",home.getGameTime());observation.put("attempt",attempt.id().toString());
            observation.put("body",raidBody.getUUID().toString());observation.put("target",colony.target().toString());
            observation.put("objective",colony.objective());observation.put("event",colony.event().toString());
            observation.put("native_cast",colony.nativeCast().toString());observation.put("paid_fatigue",receipt.paidAmount());
            observation.put("payment_tick",payment.tick());observation.put("outcome_tick",colony.tick());
            observation.put("poison_present_when_observed",((LivingEntity)target).hasEffect(net.minecraft.world.effect.MobEffects.POISON));
            observation.put("partial_earned",trialStage()==Stage.COMPLETE);observation.put("complete_earned",false);
            com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_COLONY_PROVEN {}",
                    new GsonBuilder().create().toJson(observation));
        }
        boolean inRoom(BlockPos point) {
            return com.huntersandgates.equipment.NativeDungeonFootprint.contains(instance,point);
        }
        boolean inRoomColumn(BlockPos point) {
            return com.huntersandgates.equipment.NativeDungeonFootprint.containsColumn(instance,point);
        }
        boolean plagueEndpointReaches(Vec3 point, LivingEntity target) {
            var end = target.getEyePosition();
            return actualHostile(target) && target.distanceToSqr(point)<=36
                    && PowerCombat.blockedEnd(dungeon,raidBody,point.add(0,raidBody.getEyeHeight(),0),end)
                            .distanceToSqr(end)<.00001;
        }
        boolean planPlaguePosition(LivingEntity target) {
            var points = new ArrayList<Vec3>();
            if (raidBody.distanceToSqr(target)<=36 && raidBody.hasLineOfSight(target)) points.add(raidBody.position());
            for (int dy : new int[]{0,-1,1,-2,2}) for (int angle = 0; angle < 8; angle++) {
                double a = angle * Math.PI / 4;
                points.add(new Vec3(target.getX()+3*Math.cos(a), target.blockPosition().getY()+dy, target.getZ()+3*Math.sin(a)));
            }
            for (var point : points) {
                if (!inRoom(BlockPos.containing(point)) || !PowerTargets.standable(raidBody,point)
                        || !PowerTargets.standable(hunter.player,point)) continue;
                var playerPath=MonarchTrialPositioning.route(dungeon,hunter.player,raidBody,point,this::inRoom,this::inRoomColumn);
                var bodyPath=MonarchTrialPositioning.route(dungeon,raidBody,hunter.player,point,this::inRoom,this::inRoomColumn);
                if (playerPath.isEmpty() || bodyPath.isEmpty()) continue;
                // The bounded pathfinder can stop near its requested goal.
                // Validate its actual endpoint before retaining either route.
                var end=bodyPath.get().getLast();
                if (!plagueEndpointReaches(end,target)) continue;
                plaguePositionTarget=target; plaguePositionEndpoint=end;
                plaguePlayerRoute.addAll(playerPath.get()); plagueBodyRoute.addAll(bodyPath.get());
                plaguePositionPlans++; plaguePositionWait="routes_retained";
                return true;
            }
            plaguePositionWait="no_supported_route";
            return false;
        }
        void clearPlaguePosition(String reason) {
            plaguePositionTarget=null; plaguePositionEndpoint=null;
            plaguePlayerRoute.clear(); plagueBodyRoute.clear(); plaguePositionWait=reason;
        }
        boolean moveOriginalNpc(Vec3 point) {
            if (raidBody.position().distanceToSqr(point)<.001) return true;
            if (!MonarchTrialPositioning.safeStep(dungeon,raidBody,raidBody.position(),point,this::inRoom)) return false;
            var chunk=new ChunkPos(BlockPos.containing(point)); combatChunks.add(chunk.toLong());
            if (trialIdentity().equals("plague")) releaseOldNavigationTickets(chunk.toLong());
            force(chunk.x,chunk.z);
            if (!dungeon.isPositionEntityTicking(BlockPos.containing(point))) return false;
            helper.assertTrue(dungeon.getEntity(raidBody.getUUID())==raidBody && raidBody.isAlive(),
                    "Controlled local navigation retains the original living body");
            // The real participant follows its separately validated route.
            // Moving both actors along an unvalidated chord can leave every native
            // room even when a proposed endpoint itself is inside one.
            raidBody.getNavigation().stop(); raidBody.teleportTo(point.x,point.y,point.z);
            raidBody.setDeltaMovement(Vec3.ZERO); return true;
        }
        LivingEntity originalObjectiveTarget(Attempt a) {
            var first = a == null ? null : objective(a, 0);
            if (first != null) {
                var body = dungeon.getEntity(first.target());
                helper.assertTrue(body instanceof LivingEntity && actualHostile((LivingEntity)body),
                        "Brood must reach the same surviving native enemy as the paid colony");
                return (LivingEntity)body;
            }
            if (plaguePositionTarget != null) {
                if (actualHostile(plaguePositionTarget)
                        && MonarchAuthorityTrials.plagueSeedHasSpreadOpportunity(raidBody,plaguePositionTarget)) return plaguePositionTarget;
                clearPlaguePosition("target_invalid");
            }
            // Before any colony exists, a nearer original enemy can be behind
            // unsupported geometry. Try a bounded set of genuine candidates;
            // never substitute the target after the first paid outcome.
            long now = dungeon.getGameTime();
            if (now < nextPlagueTargetSearch) return null;
            nextPlagueTargetSearch = now + 20;
            for (var candidate : originalHostiles.stream().filter(this::actualHostile)
                    .filter(MonarchFields::infectable)
                    .filter(candidate->MonarchAuthorityTrials.plagueSeedHasSpreadOpportunity(raidBody,candidate))
                    .sorted(Comparator.comparingDouble(raidBody::distanceToSqr)).limit(8).toList()) {
                plaguePositionCandidates++;
                if (planPlaguePosition(candidate)) return candidate;
            }
            return null;
        }
        boolean approachOriginalTarget(LivingEntity target) throws Exception {
            diagnosticApproach=false;
            if (plaguePositionTarget != null && plaguePositionTarget != target) clearPlaguePosition("target_changed");
            if (plaguePositionEndpoint != null && !plagueEndpointReaches(plaguePositionEndpoint,target))
                clearPlaguePosition("endpoint_no_longer_reaches_target");
            if (plaguePositionTarget == null && !planPlaguePosition(target)) return false;
            diagnosticApproach=true;
            while (!plaguePlayerRoute.isEmpty() && hunter.player.position().distanceToSqr(plaguePlayerRoute.peekFirst())<.001)
                plaguePlayerRoute.removeFirst();
            while (!plagueBodyRoute.isEmpty() && raidBody.position().distanceToSqr(plagueBodyRoute.peekFirst())<.001)
                plagueBodyRoute.removeFirst();
            // Keep separate routes for the participant and original NPC. A
            // successful point stays consumed even if native AI drifts later.
            if (!plaguePlayerRoute.isEmpty()) {
                var point=plaguePlayerRoute.peekFirst();
                if (!MonarchTrialPositioning.safeStep(dungeon,hunter.player,hunter.player.position(),point,this::inRoom)) {
                    clearPlaguePosition("participant_next_step_unsafe"); return false;
                }
                if (!moveWithinOriginalParty(point,false) || hunter.player.position().distanceToSqr(point)>=.001) {
                    plaguePositionWait="participant_step_wait"; return false;
                }
                plaguePlayerRoute.removeFirst();
            }
            if (!plagueBodyRoute.isEmpty()) {
                var point=plagueBodyRoute.peekFirst();
                if (!MonarchTrialPositioning.safeStep(dungeon,raidBody,raidBody.position(),point,this::inRoom)) {
                    clearPlaguePosition("npc_next_step_unsafe"); return false;
                }
                if (!moveOriginalNpc(point) || raidBody.position().distanceToSqr(point)>=.001) {
                    plaguePositionWait="npc_step_wait"; return false;
                }
                plagueBodyRoute.removeFirst(); plagueBodySteps++;
            }
            if (!plaguePlayerRoute.isEmpty() || !plagueBodyRoute.isEmpty()) {
                plaguePositionWait="advancing_routes"; return false;
            }
            if (raidBody.distanceToSqr(target)>36 || !raidBody.hasLineOfSight(target)) {
                clearPlaguePosition("actual_reach_or_los_changed"); return false;
            }
            plaguePositionWait="combat_reach";
            raidBody.setTarget(target);
            return true;
        }
        void plagueTargetSample(Map<String,Object> sample, LivingEntity target) {
            var infectable = PowerTargets.hostiles(raidBody,7,8).stream().filter(MonarchFields::infectable).toList();
            var nearest = infectable.isEmpty() ? null : infectable.getFirst();
            var nativeTarget = raidBody.getTarget();
            sample.put("body_position",raidBody.position().toString());
            sample.put("player_position",hunter.player.position().toString());
            sample.put("position_plans",plaguePositionPlans); sample.put("body_position_steps",plagueBodySteps);
            sample.put("position_candidates",plaguePositionCandidates);
            sample.put("player_position_steps",navigationSteps); sample.put("position_wait",plaguePositionWait);
            sample.put("player_waypoints",plaguePlayerRoute.size()); sample.put("body_waypoints",plagueBodyRoute.size());
            sample.put("player_next",plaguePlayerRoute.isEmpty() ? "none" : plaguePlayerRoute.peekFirst().toString());
            sample.put("body_next",plagueBodyRoute.isEmpty() ? "none" : plagueBodyRoute.peekFirst().toString());
            sample.put("chosen_target",target == null ? "none" : target.getUUID().toString());
            sample.put("chosen_actual_hostile",target != null && actualHostile(target));
            sample.put("native_target",nativeTarget == null ? "none" : nativeTarget.getUUID().toString());
            sample.put("native_target_actual_hostile",nativeTarget != null && actualHostile(nativeTarget));
            sample.put("nearby_infectable",infectable.size());
            sample.put("nearest_infectable",nearest == null ? "none" : nearest.getUUID().toString());
            sample.put("nearest_infectable_actual_hostile",nearest != null && actualHostile(nearest));
            sample.put("chosen_infectable",target != null && MonarchFields.infectable(target));
            sample.put("chosen_burning",target != null && target.isOnFire());
            sample.put("chosen_poisoned",target != null && target.hasEffect(net.minecraft.world.effect.MobEffects.POISON));
        }
        float nominalDamage(String ability, PowerCatalog.Operator operator) {
            return PowerEngine.damage(raidBody, PowerCatalog.get().abilities().get(ability).steps().stream()
                    .filter(step -> step.type() == operator).findFirst().orElseThrow().number("damage",0));
        }
        void positionPlagueWhileBossSpawns(long now) throws Exception {
            // The chosen body's native AI can pay for its first field while
            // the parent still waits for the untouched boss. Start the same
            // bounded local approach here; planner calls remain in fight().
            diagnosticTarget = originalObjectiveTarget(attempt());
            diagnosticApproach = false;
            if (diagnosticTarget != null) approachOriginalTarget(diagnosticTarget);
            if (now % 20 == 0 && plaguePositionSamples < 20) {
                var sample = new LinkedHashMap<String,Object>();
                sample.put("sample",++plaguePositionSamples);
                sample.put("world_tick",now); sample.put("native_tick",dungeon.getGameTime());
                sample.put("stage",stage); sample.put("approach",diagnosticApproach);
                plagueTargetSample(sample,diagnosticTarget);
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_PLAGUE_POSITION {}",
                        new GsonBuilder().create().toJson(sample));
            }
        }
        @Override void fight(long now) throws Exception {
            helper.assertTrue(now - stageTick < 8_000 && raidBody.isAlive()
                            && NativeAegisDiscovery.npcParty(raidBody, instance.id()) != null,
                    "The original continuous native party remains admitted: " + status());
            refreshPlannerWatch();
            var a = attempt();
            if (a == null) nextAction = "native offensive admission";
            else {
                helper.assertTrue(a.status() == AttemptStatus.ACTIVE && MonarchAuthorityTrials.observing(raidBody)
                                && instance.id().equals(MonarchAuthorityProof.headerFact(a).encounter())
                                && raidBody.getUUID().equals(MonarchAuthorityProof.headerFact(a).target()),
                        "The live trial retains the same admitted original raid body");
                verifyFirstColony(a);
                if (MonarchAuthorityProof.readyForBoss(a)) {
                    verifyPrefix(a); prefixVerified = true; return;
                }
                nextAction = MonarchAuthorityProof.next(a).orElseThrow().name();
            }
            LivingEntity target = originalObjectiveTarget(a);
            if (target == null) return;
            diagnosticTarget=target;
            var goal=a==null ? null : MonarchAuthorityProof.next(a).orElse(null);
            diagnosticAbilityAccess=goal!=null && NativeSocietyPowerBridge.canUseAbility(raidBody,
                    PowerCatalog.get().abilities().get(goal.ability()));
            if (now%100==0) {
                var tag=raidBody.getPersistentData(); var powers=NativePowerStorage.state(raidBody).orElseThrow();
                var sample=new LinkedHashMap<String,Object>();
                sample.put("world_tick",now); sample.put("native_tick",dungeon.getGameTime());
                sample.put("fatigue",tag.getInt(HunterCombatAIManager.TAG_FATIGUE));
                sample.put("actor_int",SocietyPowerAccess.intelligence(raidBody));
                sample.put("nominal_domain_damage",nominalDamage(MonarchTechniques.PLAGUE_DOMAIN, PowerCatalog.Operator.DOMAIN));
                sample.put("active_domains",PowerRuntime.activeTechniques(raidBody,PowerCatalog.Operator.DOMAIN));
                sample.put("initialized",tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED));
                sample.put("native_ready_at",tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY));
                sample.put("last_skill",tag.getString(HunterCombatAIManager.TAG_LAST_SKILL));
                sample.put("custom_ready_at",powers.globalReadyAt());
                sample.put("goal",goal==null ? "none" : goal.ability());
                sample.put("goal_ready",goal!=null && powers.ready(goal.ability(),now));
                sample.put("preferred",MonarchAuthorityTrials.preferredAbility(raidBody).orElse("none"));
                plagueTargetSample(sample,target);
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_PLANNER_READINESS {}",
                        new GsonBuilder().create().toJson(sample));
            }
            if (!approachOriginalTarget(target)) return;
            // Controlled timing and target, but the production planner decides
            // admission, priority, ability, native readiness and resource payment.
            // Never call a selected ability directly or bypass its fatigue.
            if (a == null || now > a.startedAt()) {
                controlledPlannerCalls++;
                plaguePlannerSnapshot("controlled_before", "");
                String result = "threw";
                try {
                    boolean cast = NativeSocietyPowerBridge.tickCombat(raidBody);
                    if (cast) controlledPlannerSuccesses++;
                    result = cast ? "success" : "false";
                } finally { plaguePlannerSnapshot("controlled_after", result); }
            }
        }
        void fightOriginalBoss(long now) throws Exception { super.fight(now); }
        void verifyPrefix(Attempt a) throws Exception {
            var ledger = PowerPolicyServer.authorityLedger(server); var progress = ledger.progress(holder(), "plague").orElseThrow();
            var stage=trialStage();var goals=MonarchAuthorityProof.goals("plague",stage);
            var first = objective(a, 0); var second = objective(a, 1);
            helper.assertTrue(MonarchAuthorityProof.readyForBoss(a)&&first != null && second != null
                            &&first.target().equals(second.target())==(stage==Stage.PARTIAL)
                            && first.nativeCast() != null && second.nativeCast() != null
                            &&first.nativeCast().equals(second.nativeCast())==(stage==Stage.COMPLETE)
                            && progress.stage() == (stage==Stage.PARTIAL?Stage.ATTUNED:Stage.PARTIAL) && progress.fragment().equals(originalFragment)
                            && MonarchAuthorityTrials.partialQualified(raidBody)==(stage==Stage.COMPLETE) && !MonarchAuthorityTrials.completeQualified(raidBody),
                    "Real ordered outcomes are retained but the boss terminal is unearned");
            helper.assertTrue(!plannerReceiptOverflow,
                    "The bounded planner receipt observation did not overflow");
            var receipts = new ArrayList<Map<String,Object>>();
            for (int i=0; i<goals.size(); i++) {
                var outcome=objective(a,i); var goal=goals.get(i);
                var payment=a.facts().get(MonarchAuthorityProof.paymentEvent(outcome.nativeCast()));
                helper.assertTrue(payment != null && payment.target().equals(raidBody.getUUID())
                                && payment.objective().equals(MonarchAuthorityProof.paymentObjective(holder(), goal.ability()))
                                && payment.tick() > a.startedAt() && payment.tick() <= outcome.tick(),
                        "Original post-admission managed-fatigue receipt for " + goal.name());
                var observed = plannerReceipts.get(outcome.nativeCast());
                helper.assertTrue(observed != null && observed.abilityId().equals(goal.ability())
                                && observed.actorId().equals(raidBody.getUUID()) && observed.holder().equals(holder())
                                && observed.paidAmount() > 0 && !observed.borrowed(),
                        "Each ordered outcome must match a completed payment from the actual NPC planner: " + goal.name());
                receipts.add(Map.of("objective",goal.name(),"ability",goal.ability(),"event",outcome.event().toString(),
                        "target",outcome.target().toString(),"native_cast",outcome.nativeCast().toString(),
                        "payment_tick",payment.tick(),"outcome_tick",outcome.tick(),
                        "planner_receipt",observed.eventId().toString(),"paid_fatigue",observed.paidAmount()));
            }
            helper.assertTrue(MonarchAuthorityProof.qualifyingFacts(a).isEmpty(), "No terminal proof, no Authority award");
            var evidence=new LinkedHashMap<String,Object>();
            evidence.put("schema",2); evidence.put("test",stage==Stage.PARTIAL?TEST:COMPLETE_TEST); evidence.put("scope",stage==Stage.PARTIAL?"native_npc_planner_partial_prefix_only":"native_npc_planner_complete_prefix_only");
            evidence.put("status","pass"); evidence.put("fresh_world_run",runId.toString());
            evidence.put("identity","plague"); evidence.put("holder",holder().key());
            evidence.put("original_body",raidBody.getUUID().toString()); evidence.put("instance",instance.id().toString());
            evidence.put("attempt",a.id().toString()); evidence.put("original_consumed_fragment",originalFragment.toString());
            evidence.put("supplied_earlier_mastery_and_discovery",true); evidence.put("native_party_admission",true);
            evidence.put("controlled_target_and_navigation",true);
            evidence.put("controlled_planner_calls",controlledPlannerCalls);
            evidence.put("direct_ability_calls",0);
            evidence.put("attempt_started_at",a.startedAt());
            evidence.put("partial_earned",stage==Stage.COMPLETE); evidence.put("complete_earned",false); evidence.put("terminal_observed",false);
            evidence.put("ordered_paid_outcomes",receipts);
            Files.writeString(EVIDENCE,new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
        }
        void advanceControlledClientPhysics() {}
        @Override boolean tick() throws Exception {
            hunter.acknowledgeNativeKeepAlives();
            hunter.acknowledgeNativeTeleports();
            advanceControlledClientPhysics();
            // A normal client's accepted position response, after its teleport
            // ACK, updates ChunkMap's player-distance owner. Loaded bodies alone
            // do not prove that their native movement/AI is actually ticking.
            hunter.player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                    hunter.player.getX(), hunter.player.getY(), hunter.player.getZ(),
                    hunter.player.getYRot(), hunter.player.getXRot(), hunter.player.onGround()));
            helper.assertTrue(hunter.player.getLastSectionPos().equals(net.minecraft.core.SectionPos.of(hunter.player)),
                    "The original accepted position packet updates native player chunk tracking after travel");
            if (raidBody != null && stage >= 3 && stage <= 4 && trialIdentity().equals("plague")) {
                plaguePlannerSnapshot("tick", "");
                sampleBroodBodies(home.getGameTime());
            }
            if (raidBody != null && stage >= 3) {
                // The original helper can cross a chunk boundary under native
                // movement between controlled player steps. Retain this small
                // live combat footprint as well as the parent's entry/boss
                // footprint; loaded-but-unticked actors are not valid evidence.
                combatChunks.clear();
                combatChunks.add(raidBody.chunkPosition().toLong());
                combatChunks.add(hunter.player.chunkPosition().toLong());
                if (raidBody.getTarget() != null && actualHostile(raidBody.getTarget()))
                    combatChunks.add(raidBody.getTarget().chunkPosition().toLong());
                originalHostiles.stream().filter(this::actualHostile)
                        .filter(body -> raidBody.distanceToSqr(body) <= 24*24)
                        .sorted(Comparator.comparingDouble(raidBody::distanceToSqr)).limit(2)
                        .forEach(body -> combatChunks.add(body.chunkPosition().toLong()));
                retainAdditionalCombatChunks(combatChunks);
                releaseOldNavigationTickets(hunter.player.chunkPosition().toLong());
                for (long key : combatChunks) {
                    var chunk = new ChunkPos(key); force(chunk.x, chunk.z);
                }
                if (stage == 3 && trialIdentity().equals("plague"))
                    positionPlagueWhileBossSpawns(home.getGameTime());
            }
            super.tick(); return prefixVerified;
        }
        void retainAdditionalCombatChunks(Set<Long> chunks) {}
        @Override void releaseOldNavigationTickets(long destination) {
            var retained = new HashSet<Long>(originalEntryChunks);
            retained.addAll(combatChunks); retained.add(destination);
            retained.add(hunter.player.chunkPosition().toLong()); retained.add(raidBody.chunkPosition().toLong());
            if (lair != null) for (int x=lair.bounds().min().getX()>>4; x<=lair.bounds().max().getX()>>4; x++)
                for (int z=lair.bounds().min().getZ()>>4; z<=lair.bounds().max().getZ()>>4; z++)
                    retained.add(ChunkPos.asLong(x,z));
            helper.assertTrue(retained.size() <= 16, "Original entry, boss and live combat stay within sixteen fixture chunks");
            for (long key : List.copyOf(tickets.keySet())) if (!retained.contains(key) && !tickets.get(key)) {
                var old = new ChunkPos(key); dungeon.setChunkForced(old.x,old.z,false);
                tickets.remove(key); navigationTicketsReleased++;
            }
        }
        @Override void acknowledgeTravel() {
            hunter.acknowledgeNativeTeleports();
            helper.assertTrue(!hunter.player.isChangingDimension(),
                    "Actual issued teleport packets release native travel protection exactly once");
        }
        @Override String status() {
            return "stage="+stage+" instance="+(instance == null ? "pending" : instance.id())
                    +" npc_authority_next="+nextAction
                    +" player_position="+hunter.player.blockPosition().toShortString()
                    +" player_in_room="+(instance != null && instance.rooms().stream()
                            .anyMatch(room -> room.bounds().contains(hunter.player.blockPosition())))
                    +" body_position="+(raidBody == null ? "unbound" : raidBody.blockPosition().toShortString())
                    +" body_in_room="+(instance != null && raidBody != null && instance.rooms().stream()
                            .anyMatch(room -> room.bounds().contains(raidBody.blockPosition())))
                    +" navigation_steps="+navigationSteps
                    +" body_tick="+(raidBody == null ? -1 : raidBody.tickCount)
                    +" body_alive="+(raidBody != null && raidBody.isAlive() && !raidBody.isRemoved())
                    +" body_entity_ticking="+(raidBody != null && dungeon.isPositionEntityTicking(raidBody.blockPosition()))
                    +" planner="+controlledPlannerSuccesses+"/"+controlledPlannerCalls+" receipts="+plannerReceipts.size()
                    +" goal_access="+diagnosticAbilityAccess+" approach="+diagnosticApproach
                    +" target_distance="+(raidBody==null || diagnosticTarget==null ? -1 : (int)raidBody.distanceTo(diagnosticTarget));
        }
        @Override public void close() {
            if (cleanupDone) return; cleanupDone=true;
            try {
                closePlagueDiagnostics();
                if (plannerWatch != null) plannerWatch.close();
                if (hostileObserver != null) NeoForge.EVENT_BUS.unregister(hostileObserver);
                if (raidBody != null && MonarchAuthorityTrials.observing(raidBody)) MonarchAuthorityTrials.abandon(raidBody);
                if (chosen != null) VesselClaimSavedData.get(server.overworld()).release(chosen.hunterId);
            } finally {
                try { closePlaguePulseObservers(); }
                finally {
                    try { super.close(); }
                    finally { setAuthority(originalAuthority); setPolicy(originalPolicy); }
                }
            }
        }
    }

    /** Full original NPC Partial trial: the prefix alone never counts as its award. */
    private static class PlagueAuthorityFixture extends Fixture {
        final Deque<Vec3> bossPlayerRoute=new ArrayDeque<>(), bossBodyRoute=new ArrayDeque<>();
        final Set<BlockPos> visitedBossWaypoints=new HashSet<>();
        boolean prefixProven, authorityVerified, completedSaved, layoutWritten;
        long nextBossRouteSearch, lastBossRouteProgress;
        int bossRoutePlans, bossRouteSteps;
        int corridorObservations;
        String bossRouteProbe="unplanned";
        double clientFallSpeed;
        int clientGravitySteps,clientGroundContacts;
        boolean originalNativeFollowing;
        int playerOnlyRouteSteps,nativeBodyMovementObservations;
        int bossPlannerCalls,bossPlannerSuccesses;
        int transitPlannerCalls,transitPlannerSuccesses;
        int failedTransitTargetRestorations;
        int nativeBossMovementUpdates;
        final List<HunterEntity> originalCover=new ArrayList<>();
        final Map<UUID,Long> coverStartingSkills=new LinkedHashMap<>();
        boolean coverConfigured,coverFinalPause;
        Consumer<LivingDamageEvent.Post> coverDamageObserver;
        Consumer<LivingIncomingDamageEvent> entrantSurvivalControl;
        boolean originalEntrantInvulnerable;
        int entrantIncomingDamageCancellations;
        int coverBossHits;
        double coverBossDamage;
        Vec3 lastNativeFollowingPosition;
        List<net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Bounds> originalRoomBounds;
        int[] originalLairDistance;
        int originalLairRoom=-1;
        final List<Set<Integer>> originalRoomGraph=new ArrayList<>();
        Vec3 currentBossGoal;
        PlagueAuthorityFixture(GameTestHelper helper) { super(helper); }
        @Override void beforeEntry(){
            super.beforeEntry();
            // Keep disclosed survival assistance at the exact damage boundary.
            // The invulnerable ability flag prevents untouched native mobs from
            // acquiring this real player, disabling normal pursuit and grouping.
            originalEntrantInvulnerable=hunter.player.getAbilities().invulnerable;
            entrantSurvivalControl=event->{
                if(event.getEntity()==hunter.player){entrantIncomingDamageCancellations++;event.setCanceled(true);}
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,LivingIncomingDamageEvent.class,entrantSurvivalControl);
            hunter.player.getAbilities().invulnerable=false;hunter.player.onUpdateAbilities();
            coverDamageObserver=event->{
                if(event.getEntity()==boss&&event.getSource().getEntity() instanceof HunterEntity body
                        &&originalCover.contains(body)&&event.getNewDamage()>0
                        &&StackWalker.getInstance().walk(frames->frames.anyMatch(this::nativeAttackFrame))){
                    coverBossHits++;coverBossDamage+=event.getNewDamage();
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,coverDamageObserver);
        }
        @Override public void close(){
            try{
                if(coverDamageObserver!=null)NeoForge.EVENT_BUS.unregister(coverDamageObserver);
                if(entrantSurvivalControl!=null){
                    NeoForge.EVENT_BUS.unregister(entrantSurvivalControl);
                    hunter.player.getAbilities().invulnerable=originalEntrantInvulnerable;
                    hunter.player.onUpdateAbilities();
                }
            }finally{super.close();}
        }
        @Override boolean nativeDamageType(net.minecraft.world.damagesource.DamageSource source){
            return super.nativeDamageType(source)||source.is(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    net.minecraft.resources.ResourceLocation.parse("sololeveling:mage")));
        }
        @Override boolean nativeAttackFrame(StackWalker.StackFrame frame){
            return super.nativeAttackFrame(frame)
                    ||frame.getClassName().equals(com.huntersandgates.integration.NativeHunterAccess.class.getName())&&frame.getMethodName().equals("hurt")
                    ||frame.getClassName().equals(HunterCombatAIManager.class.getName())&&frame.getMethodName().equals("execute")
                    ||frame.getClassName().equals(HunterCombatMovementManager.class.getName())&&frame.getMethodName().equals("tryBacklineBasicAttack");
        }
        @Override boolean hasRequiredNativeAttackEvidence(){return nativeHits>0&&damage>0;}
        @Override boolean approachForNpcMelee(boolean expectProtected)throws Exception{
            if(expectProtected)return super.approachForNpcMelee(true); // Original explicit native refusal control.
            String intent=raidBody.getPersistentData().getString("hs_move_intent");
            if(Set.of("RETREAT","DODGE_LEFT","DODGE_RIGHT","BACKSTEP").contains(intent)){
                nativeBossMovementUpdates++;return false;
            }
            if("Mage".equalsIgnoreCase(finderProfile.hunterClass)){
                // After the original refusal control, a caster keeps its own
                // native spacing. A real close-range opportunity may still
                // use native melee without relocating either body.
                nativeBossMovementUpdates++;
                return lair.bounds().contains(raidBody.blockPosition())&&raidBody.distanceToSqr(boss)<9
                        &&raidBody.hasLineOfSight(boss)&&admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody,instance.id()));
            }
            return super.approachForNpcMelee(false);
        }
        @Override String runProperty() { return FULL_PROPERTY; }
        @Override String runDirectory() { return "gametest-monarch-npc-plague-authority"; }
        @Override Path evidenceFile() { return Path.of("monarch-npc-plague-authority-evidence.json"); }
        String evidenceTest(){return FULL_TEST;}
        @Override void advanceControlledClientPhysics(){
            if(dungeon==null||hunter.player.level()!=dungeon||!hunter.player.isAlive()||hunter.player.isRemoved()
                    ||hunter.player.isNoGravity())return;
            // ServerPlayer receives gravity from a real client. This embedded
            // connection has no client physics loop: settle through actual
            // loaded native collision rather than repeatedly report a hovering
            // teleport pose. A validated, multi-tick altar step/fall already
            // owns its short in-flight segments and must finish those itself.
            if(altarGroundTransition!=null||altarFallRecovery!=null){clientFallSpeed=0;return;}
            double gravity=hunter.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY);
            clientFallSpeed=Math.max(-1,(clientFallSpeed-Math.clamp(gravity,0,.16))*.98);
            if(PowerCombat.moveLoadedWithCollision(hunter.player,new Vec3(0,clientFallSpeed,0))){
                clientGravitySteps++;
                if(hunter.player.onGround()){clientGroundContacts++;clientFallSpeed=0;}
            }
        }
        @Override void fight(long now) throws Exception {
            if(!layoutWritten)writeOriginalLayout(now);
            var a=attempt();
            if (!prefixProven) {
                if (a==null || !MonarchAuthorityProof.readyForBoss(a)) {
                    super.fight(now);
                    var current=attempt();
                    if ((current==null || objective(current,0)==null) && plaguePositionTarget==null) {
                        // A real party owner must explore the native dungeon;
                        // waiting at an empty entrance cannot reveal the next
                        // original encounter. Keep this explicit route control
                        // separate from native admission/casting and proof.
                        nextAction="approach original native encounters";
                        raidBody.setTarget(null);approachOriginalLair(now);
                    }else if(plaguePositionTarget!=null){
                        bossPlayerRoute.clear();bossBodyRoute.clear();currentBossGoal=null;
                        originalNativeFollowing=false;lastNativeFollowingPosition=null;
                    }
                    return;
                }
                verifyPrefix(a); prefixProven=true;
                lastBossRouteProgress=now;
                originalNativeFollowing=false;lastNativeFollowingPosition=null;
                clearPlaguePosition("full_trial_original_boss");
            }
            helper.assertTrue(a.status()==AttemptStatus.ACTIVE && MonarchAuthorityTrials.observing(raidBody)
                            && NativeAegisDiscovery.npcParty(raidBody,instance.id())!=null,
                    "The original paid sequence remains live through the same native boss expedition: "+status().substring(0,Math.min(700,status().length())));
            nextAction="original boss and native altar window";
            boolean nativeCasterPosition=ordinaryMeleeRefused&&"Mage".equalsIgnoreCase(finderProfile.hunterClass)
                    &&lair.bounds().contains(hunter.player.blockPosition());
            if ((!lair.bounds().contains(raidBody.blockPosition()) || !lair.bounds().contains(hunter.player.blockPosition()))
                    &&!nativeCasterPosition) {
                // Target selection is an explicit fixture control. The paid
                // sequence is already earned; do not keep pursuing its old
                // carrier in the opposite direction during the boss transfer.
                raidBody.setTarget(null);
                helper.assertTrue(now-lastBossRouteProgress<400,"Original lair navigation must advance: "+status());
                approachOriginalLair(now);
                offerOriginalTransitCombat();
                return;
            }
            updateOriginalCover();
            lastBossRouteProgress=now;
            raidBody.setTarget(boss);
            refreshPlannerWatch();
            if(raidBody.distanceToSqr(boss)>144
                    ||com.huntersandgates.integration.NativeHunterAccess.knownNativeDamageRefusal(raidBody,boss))offerOriginalTransitCombat();
            if(now%100==0){
                var state=NativePowerStorage.state(raidBody).orElseThrow();var tag=raidBody.getPersistentData();
                var brood=PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_BROOD);
                var row=new LinkedHashMap<String,Object>();
                row.put("world_tick",now);row.put("fatigue",tag.getInt(HunterCombatAIManager.TAG_FATIGUE));
                row.put("profile_fatigue",finderProfile.combatFatigue);row.put("native_ready",tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY));
                row.put("native_intent",tag.getString("hs_move_intent"));row.put("last_skill",tag.getString(HunterCombatAIManager.TAG_LAST_SKILL));
                row.put("health",raidBody.getHealth());row.put("maximum_health",raidBody.getMaxHealth());row.put("sprinting",raidBody.isSprinting());
                row.put("movement_fatigue_tick",tag.getLong("hs_move_last_fatigue"));
                row.put("protected",raidBody.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE));
                row.put("boss_protected",fr.saruki.slrdungeons.progress.GodDominion.refuses((DungeonMobEntity)boss,raidBody.damageSources().mobAttack(raidBody)));
                try{row.put("reserve_walk",NativeSocietyPowerBridge.prefersAuthorityWalk(raidBody,HunterCombatMovementManager.Intent.valueOf(tag.getString("hs_move_intent"))));}
                catch(IllegalArgumentException unknown){row.put("reserve_walk",false);}
                row.put("global_ready",state.globalReadyAt());row.put("brood_ready",state.ready(brood.id(),now));
                row.put("eligible",NativeSocietyPowerBridge.eligible(raidBody));row.put("can_use",NativeSocietyPowerBridge.canUseAbility(raidBody,brood));
                row.put("valid_boss",NativeSocietyPowerBridge.validTarget(raidBody,boss));
                row.put("loaded_los",PowerCombat.hasLoadedLineOfSight(raidBody,boss));row.put("native_los",raidBody.hasLineOfSight(boss));
                row.put("distance_squared",raidBody.distanceToSqr(boss));row.put("preferred",MonarchAuthorityTrials.preferredAbility(raidBody).orElse("none"));
                row.put("last_proven",MonarchAuthorityProof.lastProvenActivity(a));
                row.put("budget_ability",MonarchAuthorityTrials.npcCastPlan(raidBody).budgetAbility().orElse("none"));
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_BOSS_PLANNER {}",new GsonBuilder().create().toJson(row));
            }
            if(MonarchAuthorityTrials.preferredAbility(raidBody).isPresent()){
                bossPlannerCalls++;
                if(NativeSocietyPowerBridge.tickCombat(raidBody))bossPlannerSuccesses++;
            }
            fightOriginalBoss(now);
        }
        void offerOriginalTransitCombat(){
            // Route guidance must not silence the original party's entire
            // corridor combat. Only a real due paid action and an original,
            // loaded, visible enemy on the onward native route are offered.
            if(MonarchAuthorityTrials.preferredAbility(raidBody).isEmpty()||originalLairDistance==null)return;
            int room=originalRouteRoom(raidBody.position());if(room<0)return;
            var target=originalHostiles.stream().filter(this::actualHostile)
                    .filter(enemy->raidBody.distanceToSqr(enemy)<=144&&PowerCombat.hasLoadedLineOfSight(raidBody,enemy))
                    .filter(enemy->{int next=originalRouteRoom(enemy.position());return next>=0&&originalLairDistance[next]<=originalLairDistance[room];})
                    .min(Comparator.comparingDouble(raidBody::distanceToSqr)).orElse(null);
            if(target==null)return;
            var original=raidBody.getTarget();
            raidBody.setTarget(target);refreshPlannerWatch();transitPlannerCalls++;
            boolean cast=false;
            try{
                cast=NativeSocietyPowerBridge.tickCombat(raidBody);
                if(cast)transitPlannerSuccesses++;
            }finally{
                // A refused optional offer cannot leave the actor chasing an
                // incidental corridor opponent instead of its original boss.
                // Preserve any distinct retarget made by a native callback.
                if(!cast&&original!=target&&raidBody.getTarget()==target&&NativeSocietyPowerBridge.validTarget(raidBody,original)){
                    raidBody.setTarget(original);failedTransitTargetRestorations++;
                }
            }
        }
        @Override void retainAdditionalCombatChunks(Set<Long> chunks){
            // Keep the exact original companions tracked across their next
            // native movement step, within the existing sixteen-chunk bound.
            // EntityLeaveLevelEvent can mean a tracking transition, without
            // removal; retaining only the Monarch's chunk loses these bodies.
            for(var body:originalCover)if(!body.isRemoved()&&body.isAlive()){
                var bounds=body.getBoundingBox().inflate(2);
                for(int x=net.minecraft.util.Mth.floor(bounds.minX)>>4;x<=net.minecraft.util.Mth.floor(bounds.maxX)>>4;x++)
                    for(int z=net.minecraft.util.Mth.floor(bounds.minZ)>>4;z<=net.minecraft.util.Mth.floor(bounds.maxZ)>>4;z++)
                        chunks.add(ChunkPos.asLong(x,z));
            }
        }
        void updateOriginalCover(){
            if(!coverConfigured){
                coverConfigured=true;
                var candidates=originalHelpers.keySet().stream().filter(body->body!=raidBody&&!authorityControlHelpers.contains(body))
                        .sorted(Comparator.comparingInt(body->"Tanker".equalsIgnoreCase(originalHelpers.get(body).profile().hunterClass)?0:1)).toList();
                for(var body:candidates){
                    if(originalCover.size()==2)break;
                    if(body.isRemoved()||!body.isAlive()||body.level()!=dungeon||dungeon.getEntity(body.getUUID())!=body)continue;
                    body.setNoAi(false);
                    if(NativeAegisDiscovery.npcParty(body,instance.id())==null){body.setNoAi(true);continue;}
                    originalCover.add(body);coverStartingSkills.put(body.getUUID(),originalHelpers.get(body).profile().combatSkillsUsed);
                }
                helper.assertTrue(originalCover.size()==2,"Two exact original admitted companions supply controlled native cover");
                companionsPausedForBoss=false;
            }
            if(boss.getHealth()<=initialBossMaxHealth*.3)coverFinalPause=true;
            for(var body:originalCover){
                helper.assertTrue(!body.isRemoved()&&body.isAlive()&&dungeon.getEntity(body.getUUID())==body,
                        "Cover retains the same living original party bodies: body="+body.getStringUUID()+" reason="+body.getRemovalReason()
                                +" alive="+body.isAlive()+" same_loaded="+(dungeon.getEntity(body.getUUID())==body));
                body.setNoAi(coverFinalPause);
                if(coverFinalPause){
                    // Native Society combat can retain a target after vanilla
                    // NoAI is set. Pause its actual combat intent as well;
                    // already-paid finite effects keep their original lifetime.
                    body.setTarget(null);body.getNavigation().stop();
                }else{
                    var target=PowerTargets.hostiles(body,16,8,enemy->enemy!=boss).stream().findFirst().orElse(null);
                    if(target==null&&body.distanceToSqr(boss)<=16*16&&NativeSocietyPowerBridge.validTarget(body,boss)
                            &&PowerCombat.hasLoadedLineOfSight(body,boss))target=boss;
                    body.setTarget(target);
                }
            }
            if(home.getGameTime()%100==0){
                var observed=new ArrayList<Map<String,Object>>();
                for(var body:originalCover)observed.add(Map.of("body",body.getStringUUID(),"position",coordinates(body.position()),
                        "native_class",originalHelpers.get(body).profile().hunterClass,"no_ai",body.isNoAi(),
                        "entity_ticking",dungeon.isPositionEntityTicking(body.blockPosition()),
                        "target",body.getTarget()==null?"none":body.getTarget().getStringUUID(),
                        "fatigue",body.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE)));
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_ORIGINAL_COVER {}",new GsonBuilder().create().toJson(
                        Map.of("world_tick",home.getGameTime(),"bodies",observed,"boss_hits",coverBossHits,"boss_damage",coverBossDamage,
                                "final_pause",coverFinalPause)));
            }
        }
        Map<String,Object> originalCoverEvidence(){
            var bodies=new LinkedHashMap<String,String>();long actions=0;
            for(var body:originalCover){
                var profile=originalHelpers.get(body).profile();bodies.put(body.getStringUUID(),profile.hunterId.toString());
                actions+=Math.max(0,profile.combatSkillsUsed-coverStartingSkills.getOrDefault(body.getUUID(),profile.combatSkillsUsed));
            }
            return Map.of("original_bodies_and_profiles",bodies,"native_skill_actions",actions,"controlled_targets_and_final_pause",true,
                    "boss_target_when_no_nearby_adds",true,
                    "native_boss_hits",coverBossHits,"native_boss_damage",coverBossDamage,
                    "final_pause_observed",coverFinalPause,"resources_or_cooldowns_reset",false);
        }
        static List<Integer> bounds(net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Bounds value) {
            return List.of(value.min().getX(),value.min().getY(),value.min().getZ(),
                    value.max().getX(),value.max().getY(),value.max().getZ());
        }
        void writeOriginalLayout(long now) throws Exception {
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("scope","native_generated_instance_geometry_only");
            row.put("diagnostic_only",true);row.put("fresh_world_run",runId.toString());
            row.put("instance",instance.id().toString());row.put("world_tick",now);
            row.put("original_body",raidBody.getStringUUID());row.put("player",hunter.player.getStringUUID());
            row.put("player_position",List.of(hunter.player.getX(),hunter.player.getY(),hunter.player.getZ()));
            row.put("body_position",List.of(raidBody.getX(),raidBody.getY(),raidBody.getZ()));
            row.put("actual_native_step_height",Map.of("player",hunter.player.maxUpStep(),"original_body",raidBody.maxUpStep()));
            row.put("actual_native_jump_strength",Map.of("player",hunter.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH),
                    "original_body",raidBody.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH)));
            row.put("boss_position",List.of(boss.getX(),boss.getY(),boss.getZ()));row.put("lair",bounds(lair.bounds()));
            row.put("rooms",instance.rooms().stream().limit(512).map(room->Map.of(
                    "room",room.roomId(),"structure",room.structureId().toString(),"bounds",bounds(room.bounds()))).toList());
            row.put("carved_connections",instance.carvedConnections().stream().limit(2048).map(PlagueAuthorityFixture::bounds).toList());
            row.put("truncated",instance.rooms().size()>512||instance.carvedConnections().size()>2048);
            Files.writeString(Path.of("monarch-npc-plague-native-layout.json"),new GsonBuilder().setPrettyPrinting().create().toJson(row));
            layoutWritten=true;
        }
        void approachOriginalLair(long now) throws Exception {
            if(originalNativeFollowing){
                var actual=raidBody.position();
                if(lastNativeFollowingPosition!=null&&actual.distanceToSqr(lastNativeFollowingPosition)>.01){
                    nativeBodyMovementObservations++;lastBossRouteProgress=now;
                }
                lastNativeFollowingPosition=actual;
            }
            if (bossPlayerRoute.isEmpty() && bossBodyRoute.isEmpty()) {
                if (now<nextBossRouteSearch) return;
                nextBossRouteSearch=now+20;
                bossRouteProbe="no eligible goal";
                if(originalLairDistance==null)prepareOriginalRoomRoute();
                int playerRoom=originalRouteRoom(hunter.player.position()),bodyRoom=originalRouteRoom(raidBody.position());
                helper.assertTrue(playerRoom>=0&&bodyRoom>=0,"Both original party actors remain on the registered room graph: "+status());
                int destination=originalRouteDestination(playerRoom,bodyRoom);
                var distance=originalDistancesTo(destination);
                int current=distance[playerRoom]>=distance[bodyRoom]?playerRoom:bodyRoom;
                int next=current==destination?current:originalRoomGraph.get(current).stream()
                        .filter(index->distance[index]>=0&&distance[index]<distance[current])
                        .min(Comparator.comparingInt(index->distance[index])).orElseThrow();
                bossRouteProbe="rooms:"+playerRoom+"/"+bodyRoom+",next:"+next+",distance:"+distance[current]+",destination:"+destination;
                var nextBounds=originalRoomBounds.get(next);
                Vec3 center=new Vec3((nextBounds.min().getX()+nextBounds.max().getX())*.5,hunter.player.getY(),
                        (nextBounds.min().getZ()+nextBounds.max().getZ())*.5);
                var goals=new ArrayList<Vec3>();
                for(int dx:new int[]{0,-3,3})for(int dz:new int[]{0,-3,3})addStandingBossGoals(goals,center.x+dx,center.z+dz,nextBounds);
                if(current!=next)for(var connection:instance.carvedConnections()){
                    if(!overlaps(connection,originalRoomBounds.get(current))||!overlaps(connection,nextBounds))continue;
                    Vec3 door=new Vec3((connection.min().getX()+connection.max().getX())*.5,hunter.player.getY(),
                            (connection.min().getZ()+connection.max().getZ())*.5);
                    Vec3 inward=center.subtract(door).multiply(1,0,1);
                    if(inward.lengthSqr()>0)door=door.add(inward.normalize().scale(3));
                    addStandingBossGoals(goals,door.x,door.z,nextBounds);
                }
                goals.sort(Comparator.comparingDouble(center::distanceToSqr));
                int inspected=0;
                for (var goal:goals) {
                    if (inspected>=32) break;
                    // Only the next connected native room is considered. Both
                    // actors must advance; visited rooms may be traversed again
                    // when a native branch requires backtracking.
                    if (goal.distanceToSqr(hunter.player.position())>64*64
                            ||goal.distanceToSqr(hunter.player.position())<4&&goal.distanceToSqr(raidBody.position())<4
                            || goal.distanceToSqr(raidBody.position())>64*64
                            || !inRoom(BlockPos.containing(goal))
                            || !PowerTargets.standable(raidBody,goal) || !PowerTargets.standable(hunter.player,goal)) continue;
                    inspected++;
                    var player=MonarchTrialPositioning.route(dungeon,hunter.player,hunter.player,goal,this::inRoom,this::inRoomColumn);
                    var body=MonarchTrialPositioning.route(dungeon,raidBody,hunter.player,goal,this::inRoom,this::inRoomColumn);
                    if(inspected==1){
                        var raw=BoardingApproachPath.findFlat(dungeon,p->dungeon.hasChunkAt(p)&&inRoomColumn(p),
                                hunter.player.position(),goal,Math.max(hunter.player.getBbWidth(),raidBody.getBbWidth()),
                                Math.max(hunter.player.getBbHeight(),raidBody.getBbHeight()),s->true);
                        bossRouteProbe+=",goal:"+goal+",player:"+player.isPresent()+",body:"+body.isPresent()+",flat:"+raw.isPresent();
                        if(raw.isPresent()){
                            Vec3 previous=hunter.player.position();
                            for(var point:raw.get()){
                                boolean p=MonarchTrialPositioning.safeStep(dungeon,hunter.player,previous,point,this::inRoom);
                                boolean b=MonarchTrialPositioning.safeStep(dungeon,raidBody,previous,point,this::inRoom);
                                if(!p||!b){bossRouteProbe+=",refused:"+previous+"->"+point+",actors:"+p+"/"+b;break;}
                                previous=point;
                            }
                        }
                    }
                    if (player.isEmpty()) continue;
                    originalNativeFollowing=body.isEmpty();
                    lastNativeFollowingPosition=originalNativeFollowing?raidBody.position():null;
                    // When this actual native Hunter cannot step over the
                    // generated terrain, do not grant the player's physique
                    // or a fixture teleport to it. Its original native owner-
                    // following/teleport behavior remains the movement owner.
                    bossPlayerRoute.addAll(player.get());body.ifPresent(bossBodyRoute::addAll);
                    currentBossGoal=goal; bossRoutePlans++; break;
                }
            }
            while (!bossPlayerRoute.isEmpty() && hunter.player.position().distanceToSqr(bossPlayerRoute.peekFirst())<.001) bossPlayerRoute.removeFirst();
            while (!bossBodyRoute.isEmpty() && raidBody.position().distanceToSqr(bossBodyRoute.peekFirst())<.001) bossBodyRoute.removeFirst();
            if (!bossPlayerRoute.isEmpty()) {
                var next=bossPlayerRoute.peekFirst();
                if (!MonarchTrialPositioning.safeStep(dungeon,hunter.player,hunter.player.position(),next,this::inRoom)) {
                    bossPlayerRoute.clear(); bossBodyRoute.clear(); currentBossGoal=null;return;
                }
                if (!moveWithinOriginalParty(next,false)) return;
                bossPlayerRoute.removeFirst();
                lastBossRouteProgress=now;
                if(originalNativeFollowing)playerOnlyRouteSteps++;
            }
            if (!bossBodyRoute.isEmpty()) {
                var next=bossBodyRoute.peekFirst();
                if (!moveOriginalNpc(next)) { bossPlayerRoute.clear(); bossBodyRoute.clear();currentBossGoal=null; return; }
                bossBodyRoute.removeFirst(); bossRouteSteps++;
                lastBossRouteProgress=now;
            }
            if(bossPlayerRoute.isEmpty()&&bossBodyRoute.isEmpty()&&currentBossGoal!=null){
                visitedBossWaypoints.add(BlockPos.containing(currentBossGoal));currentBossGoal=null;
            }
        }
        static boolean overlaps(net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Bounds a,
                net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Bounds b){
            return a.min().getX()<=b.max().getX()&&a.max().getX()>=b.min().getX()
                    &&a.min().getY()<=b.max().getY()&&a.max().getY()>=b.min().getY()
                    &&a.min().getZ()<=b.max().getZ()&&a.max().getZ()>=b.min().getZ();
        }
        int originalRouteDestination(int playerRoom,int bodyRoom){return originalLairRoom;}
        int[] originalDistancesTo(int destination){
            var distance=new int[originalRoomBounds.size()];Arrays.fill(distance,-1);
            var queue=new ArrayDeque<Integer>();queue.add(destination);distance[destination]=0;
            while(!queue.isEmpty()){
                int room=queue.removeFirst();
                for(int adjacent:originalRoomGraph.get(room))if(distance[adjacent]<0){
                    distance[adjacent]=distance[room]+1;queue.add(adjacent);
                }
            }
            return distance;
        }
        void prepareOriginalRoomRoute(){
            helper.assertTrue(instance.rooms().size()<=512&&instance.carvedConnections().size()<=2048,"Original native room graph remains bounded");
            originalRoomBounds=instance.rooms().stream().map(room->room.bounds()).toList();
            for(int i=0;i<originalRoomBounds.size();i++){
                originalRoomGraph.add(new HashSet<>());
                if(originalRoomBounds.get(i).equals(lair.bounds()))originalLairRoom=i;
            }
            helper.assertTrue(originalLairRoom>=0,"The original lair is an actual registered native room");
            for(var connection:instance.carvedConnections()){
                var touched=new ArrayList<Integer>();
                for(int i=0;i<originalRoomBounds.size();i++)if(overlaps(connection,originalRoomBounds.get(i)))touched.add(i);
                for(int a:touched)for(int b:touched)if(a!=b)originalRoomGraph.get(a).add(b);
            }
            originalLairDistance=new int[originalRoomBounds.size()];Arrays.fill(originalLairDistance,-1);
            var queue=new ArrayDeque<Integer>();queue.add(originalLairRoom);originalLairDistance[originalLairRoom]=0;
            while(!queue.isEmpty()){
                int room=queue.removeFirst();
                for(int adjacent:originalRoomGraph.get(room))if(originalLairDistance[adjacent]<0){
                    originalLairDistance[adjacent]=originalLairDistance[room]+1;queue.add(adjacent);
                }
            }
        }
        int originalRouteRoom(Vec3 point){
            for(int i=0;i<originalRoomBounds.size();i++)if(originalRoomBounds.get(i).contains(BlockPos.containing(point)))
                return originalLairDistance[i]>=0?i:-1;
            if(instance.carvedConnections().stream().noneMatch(bounds->bounds.contains(BlockPos.containing(point))))return -1;
            int best=-1;double distance=Double.POSITIVE_INFINITY;
            for(int i=0;i<originalRoomBounds.size();i++){
                if(originalLairDistance[i]<0)continue;
                var bounds=originalRoomBounds.get(i);
                double dx=Math.max(bounds.min().getX()-point.x,Math.max(0,point.x-bounds.max().getX()-1));
                double dz=Math.max(bounds.min().getZ()-point.z,Math.max(0,point.z-bounds.max().getZ()-1));
                double candidate=dx*dx+dz*dz;
                if(candidate<distance){best=i;distance=candidate;}
            }
            return best;
        }
        void addStandingBossGoals(List<Vec3> goals,double x,double z,
                net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Bounds bounds){
            if(hunter.player.position().distanceToSqr(new Vec3(x,hunter.player.getY(),z))>64*64)return;
            for(int y=bounds.min().getY()-1;y<=Math.min(bounds.min().getY()+3,bounds.max().getY());y++){
                var at=BlockPos.containing(x,y,z);if(!dungeon.hasChunkAt(at))continue;
                var state=dungeon.getBlockState(at);if(!state.getFluidState().isEmpty())continue;
                var shape=state.getCollisionShape(dungeon,at);if(shape.isEmpty())continue;
                var point=new Vec3(x,y+shape.max(net.minecraft.core.Direction.Axis.Y),z);
                if(inRoom(BlockPos.containing(point))&&PowerTargets.standable(raidBody,point)&&PowerTargets.standable(hunter.player,point))goals.add(point);
            }
        }
        @Override void verifyDeathAndDrops() {
            super.verifyDeathAndDrops();
            var ledger=PowerPolicyServer.authorityLedger(server); var earned=attempt();
            helper.assertTrue(prefixProven && earned.status()==AttemptStatus.COMPLETED
                            && MonarchAuthorityProof.qualified(ledger,holder(),"plague",Stage.PARTIAL)
                            && MonarchAuthorityTrials.partialQualified(raidBody)
                            && !MonarchAuthorityTrials.completeQualified(raidBody) && !MonarchAuthorityTrials.observing(raidBody),
                    "The actual original NPC boss death awards exactly the earned Partial stage");
            var terminal=earned.facts().values().stream()
                    .filter(f->f.objective().equals(MonarchAuthorityProof.terminal("plague",Stage.PARTIAL))).findFirst().orElseThrow();
            helper.assertTrue(terminal.target().equals(boss.getUUID()) && terminal.encounter().equals(instance.id())
                            && terminal.nativeCast()==null && terminal.tick()==earned.endedAt(),
                    "The terminal fact names the actually defeated original native boss and instance");
            authorityVerified=true;
        }
        @Override boolean afterDrops(long now) throws Exception {
            if (completedSaved) return true;
            helper.assertTrue(authorityVerified && PowerPolicyServer.checkpointAuthority(server),
                    "The actual completed NPC Authority chain is durably checkpointed");
            var storage=home.getDataStorage(); storage.save();
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var saved=com.huntersandgates.policy.PowerPolicySavedData.load(storage.readTagFromDisk(
                    com.huntersandgates.policy.PowerPolicySavedData.NAME,null,
                    net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getCompound("data"),server.registryAccess());
            helper.assertTrue(saved.healthy() && MonarchAuthorityProof.qualified(saved.authority(),holder(),"plague",Stage.PARTIAL)
                            && !MonarchAuthorityProof.qualified(saved.authority(),holder(),"plague",Stage.COMPLETE),
                    "Readback from the real compressed world save retains Partial without inventing Complete");
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1); row.put("status","pass"); row.put("test",evidenceTest());
            row.put("scope","native_npc_planner_partial_authority_trial");
            row.put("fresh_world_run",runId.toString()); row.put("source_commit",System.getenv("GITHUB_SHA"));
            row.put("holder",holder().key()); row.put("original_body",raidBody.getStringUUID());
            row.put("original_native_class",finderProfile.hunterClass);
            row.put("instance",instance.id().toString()); row.put("boss",boss.getStringUUID());
            row.put("attempt",attempt().id().toString()); row.put("fragment",originalFragment.toString());
            row.put("partial_earned",true); row.put("complete_earned",false); row.put("terminal_observed",true);
            row.put("native_boss_hits",nativeHits); row.put("native_boss_damage",damage);
            row.put("native_deaths",realDeaths); row.put("native_drops",realDrops);
            row.put("boss_original_health",initialBossHealth); row.put("boss_original_max_health",initialBossMaxHealth);
            row.put("boss_state_unmodified",true); row.put("direct_ability_calls",0);
            row.put("supplied_earlier_mastery_and_fragment",true); row.put("controlled_survival_and_navigation",true);
            row.put("entrant_survival_control","exact_original_player_incoming_damage_cancellation");
            row.put("entrant_incoming_damage_cancellations",entrantIncomingDamageCancellations);
            row.put("entrant_invulnerable_ability",hunter.player.getAbilities().invulnerable);
            row.put("boss_route_plans",bossRoutePlans); row.put("boss_route_steps",bossRouteSteps);
            row.put("authenticated_corridor_observations",corridorObservations);
            row.put("controlled_client_collision_gravity",true);
            row.put("client_gravity_steps",clientGravitySteps);row.put("client_native_ground_contacts",clientGroundContacts);
            row.put("player_only_route_steps",playerOnlyRouteSteps);
            row.put("original_body_movement_during_player_only_routes",nativeBodyMovementObservations);
            row.put("boss_phase_planner_calls",bossPlannerCalls);row.put("boss_phase_planner_successes",bossPlannerSuccesses);
            row.put("transit_planner_calls",transitPlannerCalls);row.put("transit_planner_successes",transitPlannerSuccesses);
            row.put("failed_transit_target_restorations",failedTransitTargetRestorations);
            row.put("boss_damage_scope","original_native_melee_ranged_and_attributed_magic");row.put("native_boss_movement_updates",nativeBossMovementUpdates);
            row.put("original_party_cover",originalCoverEvidence());
            row.put("saved_world_readback",true);
            row.put("ordered_prefix",com.google.gson.JsonParser.parseString(Files.readString(EVIDENCE)));
            Files.writeString(evidenceFile(),new GsonBuilder().setPrettyPrinting().create().toJson(row));
            completedSaved=true;
            return true;
        }
        @Override boolean tick() throws Exception {
            if (instance!=null && raidBody!=null && prefixProven && stage==4
                    && !instance.rooms().stream().anyMatch(room->room.bounds().contains(raidBody.blockPosition()))
                    && com.huntersandgates.equipment.NativeDungeonFootprint.contains(instance,raidBody.blockPosition())) {
                helper.assertTrue(NativeAegisDiscovery.npcParty(raidBody,instance.id())!=null
                                && MonarchAuthorityTrials.observing(raidBody),
                        "The actual original carved corridor retains the same authenticated party and live Authority session");
                corridorObservations++;
            }
            super.tick(); return completedSaved;
        }
        @Override String status() {
            return super.status()+" boss_routes="+bossRoutePlans+" boss_steps="+bossRouteSteps
                    +" precise_party="+(hunter==null?"pending":hunter.player.position())+"/"+(raidBody==null?"pending":raidBody.position())
                    +" route_probe="+bossRouteProbe
                    +" client_gravity="+clientGravitySteps+"/"+clientGroundContacts
                    +" native_step="+hunter.player.maxUpStep()+"/"+(raidBody==null?-1:raidBody.maxUpStep())
                    +" native_follow="+originalNativeFollowing+"/"+playerOnlyRouteSteps+"/"+nativeBodyMovementObservations
                    +" boss_planner="+bossPlannerSuccesses+"/"+bossPlannerCalls
                    +" boss_combat="+nativeHits+"/"+damage+" altars="+altarStrikes+" boss_health="+(boss==null?-1:boss.getHealth())
                    +" boss_waypoints="+bossPlayerRoute.size()+"/"+bossBodyRoute.size()
                    +" corridor_observations="+corridorObservations
                    +" lair="+(lair==null?"pending":lair.bounds().toString());
        }
    }

    /** One live world/profile, one consumed fragment and two actual native public raids. */
    private static final class PlagueCompleteFixture extends PlagueAuthorityFixture {
        int expedition=1,nativeRecoveryDays;
        final Set<Integer> completeVisitedRooms=new HashSet<>();
        int completeExplorationDestination=-1;
        boolean returning,returnRequested,firstReturnObserved,completeSaved;
        long returnStarted;
        long winsBeforeFirstRaid,lossesBeforeFirstRaid,raidsBeforeFirstRaid,publicSuccessesBeforeFirstRaid;
        Map<String,Object> firstReturnObservation=Map.of();
        final Map<UUID,HunterEntity> nativeRestBodies=new LinkedHashMap<>();
        final Map<String,Integer> nativeRestFatigueBefore=new LinkedHashMap<>();
        long nativeRestStarted=-1,nativeRestReady=-1;
        UUID firstInstance,firstAttempt,firstBody,firstCore;
        com.google.gson.JsonObject firstAward;
        PlagueCompleteFixture(GameTestHelper helper){super(helper);}
        @Override String runProperty(){return COMPLETE_PROPERTY;}
        @Override String runDirectory(){return "gametest-monarch-npc-plague-complete";}
        @Override String evidenceTest(){return COMPLETE_TEST;}
        @Override Path evidenceFile(){return Path.of(expedition==1?"monarch-npc-plague-first-partial-evidence.json":"monarch-npc-plague-complete-evidence.json");}
        @Override Stage trialStage(){return expedition==1?Stage.PARTIAL:Stage.COMPLETE;}
        @Override int expectedDepositCount(){return expedition;}
        @Override boolean expectedInstanceInventory(){
            var originals=net.solocraft.dungeon.runtime.DungeonInstanceSavedData.get(server).listInstances();
            if(expedition==1)return originals.size()==1;
            // Native return may retire the completed first runtime instance.
            // Its actual frozen award/save remains required; only the current
            // distinct instance and, optionally, that completed original may exist.
            boolean valid=!instance.id().equals(firstInstance)&&originals.size()>=1&&originals.size()<=2
                    &&originals.stream().anyMatch(value->value.id().equals(instance.id()))
                    &&originals.stream().allMatch(value->value.id().equals(instance.id())
                        ||value.id().equals(firstInstance)&&value.completed());
            com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_SECOND_INSTANCE_INVENTORY {}",new GsonBuilder().create().toJson(
                    Map.of("current",instance.id().toString(),"first",firstInstance.toString(),"valid",valid,
                            "originals",originals.stream().map(value->Map.of("id",value.id().toString(),"completed",value.completed())).toList())));
            return valid;
        }
        @Override boolean firstCoreExpected(){return expedition==1;}
        @Override void beforeEntry(){
            super.beforeEntry();
            winsBeforeFirstRaid=chosen.wins;lossesBeforeFirstRaid=chosen.losses;
            raidsBeforeFirstRaid=chosen.raids;publicSuccessesBeforeFirstRaid=chosen.publicContractSuccesses;
            var current=PowerPolicyServer.authorityLedger(server).settings();var rules=new LinkedHashMap<>(current.npcAccess());
            var previous=rules.get("plague");rules.put("plague",new AuthoritySettings.NpcRule(previous.fragments(),previous.trading(),true,true));
            setAuthority(new AuthoritySettings(current.npcFragmentOwnership(),current.npcTrading(),true,true,current.discoveryChancePerMillion(),rules));
        }
        @Override int originalRouteDestination(int playerRoom,int bodyRoom){
            if(expedition!=2||prefixProven)return super.originalRouteDestination(playerRoom,bodyRoom);
            if(playerRoom==bodyRoom)completeVisitedRooms.add(playerRoom);
            if(completeExplorationDestination<0||completeVisitedRooms.contains(completeExplorationDestination)){
                var distance=originalDistancesTo(playerRoom);
                completeExplorationDestination=java.util.stream.IntStream.range(0,distance.length).boxed()
                        .filter(room->distance[room]>=0&&!completeVisitedRooms.contains(room))
                        .min(Comparator.<Integer>comparingInt(room->distance[room]).thenComparingInt(Integer::intValue))
                        .orElse(originalLairRoom);
            }
            if(home.getGameTime()%100==0){
                var row=new LinkedHashMap<String,Object>();
                row.put("world_tick",home.getGameTime());row.put("visited",completeVisitedRooms);
                row.put("destination",completeExplorationDestination);
                row.put("original_hostiles",originalHostiles.stream().filter(this::actualHostile).limit(64).map(body->{
                    var enemy=new LinkedHashMap<String,Object>();enemy.put("body",body.getStringUUID());
                    enemy.put("position",List.of(body.getX(),body.getY(),body.getZ()));
                    enemy.put("infectable",MonarchFields.infectable(body));
                    enemy.put("ticking",dungeon.isPositionEntityTicking(body.blockPosition()));
                    enemy.put("actor_los",PowerCombat.hasLoadedLineOfSight(raidBody,body));
                    enemy.put("no_ai",body instanceof net.minecraft.world.entity.Mob mob&&mob.isNoAi());
                    enemy.put("nearest_original_distance_squared",originalHostiles.stream().filter(this::actualHostile)
                            .filter(other->other!=body).mapToDouble(body::distanceToSqr).min().orElse(-1));return enemy;
                }).toList());
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_COMPLETE_EXPLORATION {}",new GsonBuilder().create().toJson(row));
            }
            return completeExplorationDestination;
        }
        @Override LivingEntity originalObjectiveTarget(Attempt a){
            if(expedition==2&&a!=null){
                var goal=MonarchAuthorityProof.next(a).orElse(null);
                if(goal!=null&&goal.sameTarget()&&goal.targetReference()>=0){
                    var reference=objective(a,goal.targetReference());
                    if(reference!=null){
                        var value=dungeon.getEntity(reference.target());
                        helper.assertTrue(value instanceof LivingEntity&&actualHostile((LivingEntity)value),
                                "The next Complete action keeps its actual authored original target");
                        return (LivingEntity)value;
                    }
                }
            }
            return super.originalObjectiveTarget(a);
        }
        @Override void advanceControlledClientPhysics(){
            if(returning&&hunter.player.serverLevel()==home){
                double gravity=hunter.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY);
                clientFallSpeed=Math.max(-1,(clientFallSpeed-Math.clamp(gravity,0,.16))*.98);
                if(PowerCombat.moveLoadedWithCollision(hunter.player,new Vec3(0,clientFallSpeed,0))&&hunter.player.onGround())clientFallSpeed=0;
                return;
            }
            super.advanceControlledClientPhysics();
        }
        @Override void verifyDeathAndDrops(){
            if(expedition==1){super.verifyDeathAndDrops();return;}
            helper.assertTrue(nativeHits>0&&damage>0&&realDeaths==1&&realDrops==1&&observedDeath!=null&&observedDrops!=null
                            &&!observedDeath.isCanceled()&&!observedDrops.isCanceled()&&boss.isDeadOrDying()
                            &&originalNativeBosses.contains(boss)&&!instance.id().equals(firstInstance)
                            &&!raidBody.getUUID().equals(firstBody),
                    "A distinct original second boss dies to this same profile's new original raid body");
            var unique=com.huntersandgates.equipment.UniqueAegisLedger.get(server).discovery().orElseThrow();
            helper.assertTrue(unique.identity().equals(firstCore)&&unique.instance().equals(firstInstance)
                            &&originalDrops.stream().noneMatch(drop->drop.getItem().is(com.huntersandgates.equipment.ArtifactContent.AEGIS_CORE.get())),
                    "The second original victory cannot replace or duplicate the first unique core");
            var ledger=PowerPolicyServer.authorityLedger(server);var earned=attempt();
            helper.assertTrue(prefixProven&&earned.status()==AttemptStatus.COMPLETED&&MonarchAuthorityTrials.completeQualified(raidBody)
                            &&MonarchAuthorityProof.qualified(ledger,holder(),"plague",Stage.COMPLETE)
                            &&!MonarchAuthorityTrials.observing(raidBody)
                            &&ledger.progress(holder(),"plague").orElseThrow().partial().equals(firstAttempt),
                    "The real Complete terminal extends the actual first Partial award without replacing its proof");
            var terminal=earned.facts().values().stream().filter(f->f.objective().equals(MonarchAuthorityProof.terminal("plague",Stage.COMPLETE))).findFirst().orElseThrow();
            helper.assertTrue(terminal.target().equals(boss.getUUID())&&terminal.encounter().equals(instance.id()),
                    "The Complete terminal names only its own actual original boss and native instance");
            authorityVerified=true;
        }
        @Override boolean afterDrops(long now)throws Exception{
            if(expedition==1){
                if(!returning){
                    if(!super.afterDrops(now))return false;
                    firstAward=com.google.gson.JsonParser.parseString(Files.readString(evidenceFile())).getAsJsonObject();
                    firstInstance=instance.id();firstAttempt=attempt().id();firstBody=raidBody.getUUID();
                    firstCore=com.huntersandgates.equipment.UniqueAegisLedger.get(server).discovery().orElseThrow().identity();
                    checkpointJourney("npc-plague-after-partial-world-policy.dat");
                    returning=true;returnStarted=now;completedSaved=false;
                }
                helper.assertTrue(now-returnStarted<16_000,"Actual first return, recovery and later public eligibility remain bounded: "+status());
                if(hunter.player.serverLevel()==dungeon){
                    if(returnRequested)return false;
                    var exitPosition=instance.exit().orElse(null);if(exitPosition==null)return false;
                    var exits=dungeon.getEntitiesOfClass(net.solocraft.entity.Portal12Entity.class,new net.minecraft.world.phys.AABB(exitPosition).inflate(8),
                            portal->portal.isAlive()&&instance.id().toString().equals(portal.getPersistentData().getString("slr_dungeon_instance")));
                    if(exits.isEmpty())return false;
                    helper.assertTrue(exits.size()==1&&instance.completed(),"The completed first instance supplies exactly its own native return portal");
                    if(!moveWithinOriginalParty(exits.getFirst().position()))return false;
                    exits.getFirst().mobInteract(hunter.player,net.minecraft.world.InteractionHand.MAIN_HAND);returnRequested=true;return false;
                }
                if(hunter.player.serverLevel()!=home||hunter.player.getPersistentData().hasUUID("hs_active_gate")||hunter.player.isChangingDimension())return false;
                helper.assertTrue(raidBody.isRemoved()&&chosen.wins==winsBeforeFirstRaid+1&&chosen.losses==lossesBeforeFirstRaid
                                &&chosen.raids==raidsBeforeFirstRaid+1&&chosen.publicContractSuccesses==publicSuccessesBeforeFirstRaid+1,
                        "The native first return retires its actual body and adds exactly one real victory after the supplied earlier career: wins="
                                +winsBeforeFirstRaid+"/"+chosen.wins+" losses="+lossesBeforeFirstRaid+"/"+chosen.losses
                                +" raids="+raidsBeforeFirstRaid+"/"+chosen.raids+" public_successes="+publicSuccessesBeforeFirstRaid+"/"+chosen.publicContractSuccesses);
                if(!firstReturnObserved){
                    var observed=new LinkedHashMap<String,Object>();observed.put("holder",holder().key());
                    observed.put("instance",firstInstance.toString());observed.put("retired_body",firstBody.toString());
                    observed.put("wins_before",winsBeforeFirstRaid);observed.put("wins_after",chosen.wins);
                    observed.put("losses_before",lossesBeforeFirstRaid);observed.put("losses_after",chosen.losses);
                    observed.put("raids_before",raidsBeforeFirstRaid);observed.put("raids_after",chosen.raids);
                    observed.put("public_successes_before",publicSuccessesBeforeFirstRaid);observed.put("public_successes_after",chosen.publicContractSuccesses);
                    observed.put("original_body_retired",true);firstReturnObservation=Map.copyOf(observed);
                    Files.writeString(Path.of("npc-plague-first-native-return.json"),new GsonBuilder().setPrettyPrinting().create().toJson(firstReturnObservation));
                }
                firstReturnObserved=true;
                while(profiles.stream().anyMatch(p->p.status==com.nexshey.huntersociety.data.HunterLifeStatus.INJURED||p.injuryDaysRemaining>0)){
                    helper.assertTrue(nativeRecoveryDays<7,"Only the pinned native maximum injury recovery is advanced");
                    civic.data.nextSimulationCycle();
                    com.nexshey.huntersociety.hunter.IndependentHunterPopulation.advanceDay(civic.data,home.getSeed(),civic.data.getSimulationCycle(),now);
                    nativeRecoveryDays++;
                }
                if(!profiles.stream().allMatch(p->p.isAvailableForPublicContract(now)))return false;
                var body=originalRestPresence(chosen);
                if(body==null)return false;
                helper.assertTrue(HunterPresenceManager.profileFor(civic.data,body)==chosen&&MonarchAuthorityTrials.partialQualified(body),
                        "The actual returning canonical presence keeps its original profile and earned Partial qualification");
                homeBody=body;
                if(!restOriginalPartyBeforeSecondEntry(now))return false;
                if(home.getEntity(gate.getUUID())!=null)return false;
                openSecondOriginalGate(body,now);return false;
            }
            if(!authorityVerified||completeSaved)return completeSaved;
            checkpointJourney("npc-plague-after-complete-world-policy.dat");
            var ledger=PowerPolicyServer.authorityLedger(server);var progress=ledger.progress(holder(),"plague").orElseThrow();
            helper.assertTrue(progress.partial().equals(firstAttempt)&&progress.complete().equals(attempt().id())
                            &&ledger.transactions().values().stream().filter(t->t.kind()==TxKind.CONSUME&&t.fragment().equals(originalFragment)).count()==1,
                    "Both actual native stages retain one original fragment consumption");
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("status","pass");row.put("test",COMPLETE_TEST);row.put("scope","native_npc_plague_two_original_expeditions");
            row.put("first_native_return_observation",firstReturnObservation);
            row.put("native_home_rest",nativeHomeRestEvidence());
            row.put("fresh_world_run",runId.toString());row.put("source_commit",System.getenv("GITHUB_SHA"));row.put("holder",holder().key());
            row.put("original_native_class",finderProfile.hunterClass);
            row.put("fragment",originalFragment.toString());row.put("partial_attempt",firstAttempt.toString());row.put("complete_attempt",attempt().id().toString());
            row.put("first_instance",firstInstance.toString());row.put("second_instance",instance.id().toString());row.put("first_native_return",firstReturnObserved);
            row.put("first_body",firstBody.toString());row.put("second_body",raidBody.getStringUUID());row.put("second_boss",boss.getStringUUID());
            row.put("partial_earned",true);row.put("complete_earned",true);row.put("saved_world_readback",true);row.put("direct_ability_calls",0);
            row.put("supplied_earlier_mastery_and_starting_fragment",true);row.put("supplied_partial_or_complete_facts",false);
            row.put("controlled_survival_targeting_and_navigation",true);row.put("native_recovery_days",nativeRecoveryDays);
            row.put("entrant_survival_control","exact_original_player_incoming_damage_cancellation");
            row.put("entrant_incoming_damage_cancellations",entrantIncomingDamageCancellations);
            row.put("entrant_invulnerable_ability",hunter.player.getAbilities().invulnerable);
            row.put("first_partial_award",firstAward);row.put("second_ordered_prefix",com.google.gson.JsonParser.parseString(Files.readString(EVIDENCE)));
            row.put("second_native_deaths",realDeaths);row.put("second_native_drops",realDrops);row.put("second_native_hits",nativeHits);row.put("second_native_damage",damage);
            row.put("second_transit_planner_calls",transitPlannerCalls);row.put("second_transit_planner_successes",transitPlannerSuccesses);
            row.put("boss_damage_scope","original_native_melee_ranged_and_attributed_magic");row.put("second_native_boss_movement_updates",nativeBossMovementUpdates);
            row.put("second_original_party_cover",originalCoverEvidence());
            row.put("second_original_boss_health",initialBossHealth);row.put("second_original_boss_max_health",initialBossMaxHealth);
            row.put("second_failed_transit_target_restorations",failedTransitTargetRestorations);
            Files.writeString(evidenceFile(),new GsonBuilder().setPrettyPrinting().create().toJson(row));completeSaved=true;return true;
        }
        HunterEntity originalRestPresence(SocietyHunterProfile profile){
            var original=nativeRestBodies.get(profile.hunterId);
            if(original!=null){
                helper.assertTrue(!original.isRemoved()&&home.getEntity(original.getUUID())==original
                                &&original.getUUID().equals(profile.presenceEntityId)
                                &&HunterPresenceManager.profileFor(civic.data,original)==profile,
                        "Native recovery retains each exact canonical home body");
                return original;
            }
            nativeRestFatigueBefore.putIfAbsent(profile.hunterId.toString(),profile.combatFatigue);
            var existing=profile.presenceEntityId==null?null:home.getEntity(profile.presenceEntityId);
            if(!(existing instanceof HunterEntity))HunterPresenceManager.materializeNearPlayer(hunter.player,profile);
            if(profile.presenceEntityId==null||!(home.getEntity(profile.presenceEntityId) instanceof HunterEntity canonical))return null;
            helper.assertTrue(HunterPresenceManager.profileFor(civic.data,canonical)==profile,
                    "Only each returning original profile's actual canonical native presence may rest");
            nativeRestBodies.put(profile.hunterId,canonical);return canonical;
        }
        boolean restOriginalPartyBeforeSecondEntry(long now)throws Exception{
            if(nativeRestStarted<0)nativeRestStarted=now;
            for(var profile:profiles)if(originalRestPresence(profile)==null)return false;
            boolean ready=true;
            for(var profile:profiles){
                var canonical=nativeRestBodies.get(profile.hunterId);var tag=canonical.getPersistentData();
                ready&=canonical.isAlive()&&!canonical.isRemoved()&&!canonical.isNoAi()&&canonical.tickCount>0
                        &&canonical.getTarget()==null&&tag.contains(HunterCombatAIManager.TAG_FATIGUE,net.minecraft.nbt.Tag.TAG_INT)
                        &&tag.getInt(HunterCombatAIManager.TAG_FATIGUE)==0&&profile.combatFatigue==0;
            }
            var state=NativePowerStorage.state(homeBody).orElseThrow();
            ready&=now>=state.globalReadyAt();
            for(var ability:List.of(MonarchTechniques.PLAGUE_DOMAIN,MonarchTechniques.PLAGUE_BROOD,MonarchTechniques.PLAGUE_MANIFESTATION))
                ready&=state.ready(ability,now);
            if(!ready){
                if(now%100==0)com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_NATIVE_HOME_REST {}",
                        new GsonBuilder().create().toJson(nativeHomeRestEvidence()));
                return false;
            }
            nativeRestReady=now;
            Files.writeString(Path.of("npc-plague-native-home-rest.json"),new GsonBuilder().setPrettyPrinting().create().toJson(nativeHomeRestEvidence()));
            return true;
        }
        Map<String,Object> nativeHomeRestEvidence(){
            var bodies=new LinkedHashMap<String,String>();var fatigue=new LinkedHashMap<String,Integer>();
            for(var profile:profiles){
                var canonical=nativeRestBodies.get(profile.hunterId);if(canonical==null)continue;
                bodies.put(profile.hunterId.toString(),canonical.getStringUUID());
                fatigue.put(profile.hunterId.toString(),canonical.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE));
            }
            return Map.of("started_at",nativeRestStarted,"ready_at",nativeRestReady,"original_profiles_and_canonical_bodies",bodies,
                    "fatigue_before",nativeRestFatigueBefore,"observed_native_fatigue",fatigue,
                    "resource_fields_written",false,"cooldowns_reset",false);
        }
        void checkpointJourney(String filename)throws Exception{
            helper.assertTrue(PowerPolicyServer.checkpointAuthority(server),"The actual world Authority owner checkpoints the earned journey");
            home.getDataStorage().save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var file=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve(PowerPolicySavedData.NAME+".dat");
            Files.copy(file,Path.of(filename),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            var storage=home.getDataStorage();var saved=PowerPolicySavedData.load(storage.readTagFromDisk(PowerPolicySavedData.NAME,null,
                    net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getCompound("data"),server.registryAccess());
            helper.assertTrue(saved.healthy()&&MonarchAuthorityProof.qualified(saved.authority(),holder(),"plague",trialStage()),
                    "The saved native file independently retains the actually earned current stage");
        }
        void openSecondOriginalGate(HunterEntity returned,long now)throws Exception{
            var originalDefinition=instance.dungeonId();
            helper.assertTrue(firstReturnObserved&&MonarchAuthorityTrials.partialQualified(returned)
                            &&nativeHelpers.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved),
                    "Only an actual first return precedes the same profile's later public expedition");
            if(plannerWatch!=null){plannerWatch.close();plannerWatch=null;}nextWatchRefresh=Long.MIN_VALUE;
            if(spawnProvenance!=null){spawnProvenance.close();Files.copy(Path.of("npc-native-spawn-provenance-observation.json"),
                    Path.of("npc-plague-first-spawn-provenance.json"),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            for(var ticket:tickets.entrySet())if(!ticket.getValue())dungeon.setChunkForced(ChunkPos.getX(ticket.getKey()),ChunkPos.getZ(ticket.getKey()),false);
            tickets.clear();originalEntryChunks.clear();combatChunks.clear();nativeHelpers.clear();originalHelpers.clear();authorityControlHelpers.clear();
            expedition=2;returning=false;returnRequested=false;completedSaved=prefixVerified=prefixProven=authorityVerified=layoutWritten=false;
            raidBody=null;homeBody=returned;startingBody=returned;admittedParty=null;revokedHelper=null;
            instance=null;lair=null;encounter=null;marker=null;boss=null;observedDeath=null;observedDrops=null;
            originalDrops.clear();observedColony=null;clearPlaguePosition("actual_second_original_instance");
            entryAcknowledged=entryTicketsReleased=originalGateUnloaded=ordinaryMeleeRefused=false;
            nativeHits=attacks=realDeaths=realDrops=attackEvents=canceledAttacks=incomingEvents=canceledIncoming=0;
            damage=initialBossHealth=initialBossMaxHealth=0;lastAttack=Long.MIN_VALUE;
            bossPlayerRoute.clear();bossBodyRoute.clear();visitedBossWaypoints.clear();originalRoomBounds=null;originalLairDistance=null;originalLairRoom=-1;originalRoomGraph.clear();
            transitPlannerCalls=transitPlannerSuccesses=0;
            failedTransitTargetRestorations=0;
            nativeBossMovementUpdates=0;
            originalCover.clear();coverStartingSkills.clear();coverConfigured=coverFinalPause=false;
            coverBossHits=0;coverBossDamage=0;
            originalNativeFollowing=false;lastNativeFollowingPosition=null;nextBossRouteSearch=nextPlagueTargetSearch=0;
            plagueDiagnosticSamples=plaguePlannerSamples=plaguePositionSamples=plagueBroodPositionSamples=plagueIncomingSamples=plagueDamageSamples=0;
            plaguePlannerTruncated=plagueDiagnosticOverflow=false;plagueTraceWindows.clear();plagueIncomingByPath.clear();plagueDamageByPath.clear();observedBroodBodies.clear();plagueHitBefore.clear();
            spawnProvenance=NpcNativeSpawnProvenanceObservation.open(dungeon,runId);
            NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(home);
            var at=civic.fixtureOrigin.offset(1,0,0);
            helper.assertTrue(fr.saruki.slrdungeons.compat.solocraft.GateOpener.openAt(home,at,0,originalDefinition,fr.saruki.slrdungeons.api.DungeonRank.GOD),
                    "The unchanged native opener creates the actual second exceptional entrance");
            var gates=home.getEntitiesOfClass(net.solocraft.entity.DatapackGateEntity.class,new net.minecraft.world.phys.AABB(at).inflate(8));
            helper.assertTrue(gates.size()==1,"The second original native entrance is unambiguous");gate=gates.getFirst();civic.gates.add(gate);civic.near(hunter.player,gate);
            stage=0;stageTick=now;
        }
        @Override boolean tick()throws Exception{super.tick();return completeSaved;}
        @Override String status(){return super.status()+" expedition="+expedition+" returning="+returning+" native_recovery_days="+nativeRecoveryDays;}
    }

    /** Controlled real native movement handoff, with explicitly supplied earlier objectives. */
    private static final class VoidPursuitFixture extends Fixture {
        MonarchAuthorityRuntimeFixture.PendingStage earlier;
        LivingEntity oldTarget, selected;
        long offeredAt = -1;
        String oldIntent;
        long oldDeadline;
        UUID syntheticAttempt;
        record PairPose(Vec3 point, LivingEntity first, LivingEntity alternative) {}
        PairPose positioning;
        final Deque<Vec3> playerRoute = new ArrayDeque<>(), bodyRoute = new ArrayDeque<>();
        long nextPositioningPlan;
        int positioningPlans, positioningBodySteps;
        VoidPursuitFixture(GameTestHelper helper) { super(helper); }
        @Override String trialIdentity() { return "void"; }
        @Override String trialFamily() { return "dimensional_manipulation"; }
        @Override Stage trialStage() { return Stage.COMPLETE; }
        @Override String runProperty() { return VOID_PROPERTY; }
        @Override String runDirectory() { return "gametest-monarch-npc-void-pursuit"; }
        @Override Path evidenceFile() { return VOID_EVIDENCE; }
        @Override int expectedDepositCount() { return 2; }
        @Override void prepareEarlierHistory() {
            earlier = MonarchAuthorityRuntimeFixture.beginSyntheticStage(helper, startingBody, Stage.PARTIAL);
        }
        @Override void confirmEntry() { earlier.finish(helper); super.confirmEntry(); }

        Attempt originalActiveAttempt(UUID expected) {
            var current = attempt();
            var header = current == null ? null : MonarchAuthorityProof.headerFact(current);
            helper.assertTrue(current != null && current.id().equals(expected)
                            && current.status() == AttemptStatus.ACTIVE && MonarchAuthorityTrials.observing(raidBody)
                            && !MonarchAuthorityTrials.npcCastPlan(raidBody).equals(MonarchAuthorityProof.NpcCastPlan.empty())
                            && header != null && instance.id().equals(header.encounter())
                            && raidBody.getUUID().equals(header.target()),
                    "The same original admitted Complete attempt remains active throughout the handoff: " + status());
            return current;
        }

        boolean pursuitPairTarget(Vec3 point, LivingEntity body) {
            double distance = body.distanceToSqr(point);
            Vec3 eye = point.add(0,raidBody.getEyeHeight(),0), end = body.getEyePosition();
            // The native Fighter chooses CHASE beyond thirteen blocks. Keep
            // both original targets in that window, including after handoff.
            return actualHostile(body) && distance > 13*13 && distance <= 16*16
                    && PowerCombat.blockedEnd(dungeon,raidBody,eye,end).distanceToSqr(end) < .00001;
        }
        void positionPair(long now) throws Exception {
            nextAction = "supported route to a visible original pursuit pair";
            if (positioning == null) {
                if (now < nextPositioningPlan) return;
                nextPositioningPlan = now+10;
                var bodies = originalHostiles.stream().filter(this::actualHostile)
                        .sorted(Comparator.comparingDouble(raidBody::distanceToSqr)).limit(8).toList();
                var poses = new ArrayList<PairPose>();
                for (var alternative : bodies) for (int angle=0;angle<16;angle++) {
                    double theta=angle*Math.PI/8;
                    Vec3 point = new Vec3(alternative.getX()+14.5*Math.cos(theta),
                            raidBody.position().y,alternative.getZ()+14.5*Math.sin(theta));
                    if (!inRoom(BlockPos.containing(point)) || !PowerTargets.standable(raidBody,point)
                            || !PowerTargets.standable(hunter.player,point) || !pursuitPairTarget(point,alternative)) continue;
                    var first=bodies.stream().filter(body -> body!=alternative && pursuitPairTarget(point,body))
                            .findFirst().orElse(null);
                    if (first != null) poses.add(new PairPose(point,first,alternative));
                }
                for (var pose : poses.stream().sorted(Comparator.comparingDouble(value ->
                        hunter.player.distanceToSqr(value.point())+raidBody.distanceToSqr(value.point()))).limit(16).toList()) {
                    positioningPlans++;
                    var playerPath=MonarchTrialPositioning.route(dungeon,hunter.player,raidBody,pose.point(),this::inRoom,this::inRoomColumn);
                    var npcPath=MonarchTrialPositioning.route(dungeon,raidBody,hunter.player,pose.point(),this::inRoom,this::inRoomColumn);
                    if (playerPath.isEmpty() || npcPath.isEmpty() || playerPath.get().size()>64 || npcPath.get().size()>64) continue;
                    var end=npcPath.get().getLast();
                    if (!pursuitPairTarget(end,pose.first()) || !pursuitPairTarget(end,pose.alternative())) continue;
                    positioning=pose; playerRoute.addAll(playerPath.get()); bodyRoute.addAll(npcPath.get()); break;
                }
                if (positioning == null) return;
            }
            if (!actualHostile(positioning.first()) || !actualHostile(positioning.alternative())) {
                clearPositioning(); return;
            }
            while (!playerRoute.isEmpty() && hunter.player.position().distanceToSqr(playerRoute.peekFirst())<.001)
                playerRoute.removeFirst();
            while (!bodyRoute.isEmpty() && raidBody.position().distanceToSqr(bodyRoute.peekFirst())<.001)
                bodyRoute.removeFirst();
            if (playerRoute.isEmpty() && bodyRoute.isEmpty()) { clearPositioning(); return; }
            if (!playerRoute.isEmpty()) {
                var point=playerRoute.peekFirst();
                if (!MonarchTrialPositioning.safeStep(dungeon,hunter.player,hunter.player.position(),point,this::inRoom)) {
                    clearPositioning(); return;
                }
                if (!moveWithinOriginalParty(point,false)) return;
                playerRoute.removeFirst();
            }
            if (!bodyRoute.isEmpty()) {
                var point=bodyRoute.peekFirst();
                // Native AI may have moved the original body since planning.
                // Replan from its actual position instead of snapping it back.
                if (!MonarchTrialPositioning.safeStep(dungeon,raidBody,raidBody.position(),point,this::inRoom)) {
                    clearPositioning(); return;
                }
                var chunk=new ChunkPos(BlockPos.containing(point)); combatChunks.add(chunk.toLong());
                force(chunk.x,chunk.z);
                if (!dungeon.isPositionEntityTicking(BlockPos.containing(point))) return;
                helper.assertTrue(dungeon.getEntity(raidBody.getUUID())==raidBody && raidBody.isAlive(),
                        "Controlled local navigation retains the original living body");
                raidBody.getNavigation().stop(); raidBody.teleportTo(point.x,point.y,point.z);
                raidBody.setDeltaMovement(Vec3.ZERO); positioningBodySteps++; bodyRoute.removeFirst();
            }
        }
        void clearPositioning() { positioning=null; playerRoute.clear(); bodyRoute.clear(); }

        boolean offerReady(long now) {
            var tag=raidBody.getPersistentData(); var state=NativePowerStorage.state(raidBody).orElseThrow();
            var ability=PowerCatalog.get().abilities().get(MonarchAuthorityProof.VOID_EVASION);
            if (!NativeSocietyPowerBridge.eligible(raidBody) || raidBody.isPassenger()
                    || raidBody.getHealth()<raidBody.getMaxHealth()*.65 || PowerCombat.kineticEnergy(raidBody)>=1
                    || !SocietyPowerAccess.mayAdvance(raidBody) || !NativeSocietyPowerBridge.canUseAbility(raidBody,ability)
                    || !tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)
                    || !state.ready(ability.id(),now) || !tag.contains(HunterCombatAIManager.TAG_GLOBAL_READY,net.minecraft.nbt.Tag.TAG_LONG)
                    || tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY)<0
                    || dungeon.getGameTime()<tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                    || !tag.contains(HunterCombatAIManager.TAG_FATIGUE,net.minecraft.nbt.Tag.TAG_INT)) return false;
            // Read-only fixture preflight for this original S Fighter. The
            // actual production offer repeats every authoritative native guard.
            int level=Math.max(1,Math.min(100,chosen.level));
            int delay=Math.max(20,(int)Math.ceil(30*(1-(level-1)/800.0)));
            int cost=Math.max(2,(int)Math.ceil(16*(1.20-.08*5)*(1-.001*(level-1))));
            int fatigue=tag.getInt(HunterCombatAIManager.TAG_FATIGUE);
            helper.assertTrue(chosen.rank.equals("S") && ability.cost().equals("MEDIUM"),
                    "The read-only readiness preflight still describes the original native S Fighter and authored evasion");
            return fatigue>=0 && fatigue<=100-cost
                    && (!tag.getString(HunterCombatAIManager.TAG_LAST_SKILL).startsWith("huntersgates:")
                    || now>=state.globalReadyAt()+delay);
        }

        @Override void fight(long now) throws Exception {
            helper.assertTrue(now - stageTick < 8_000 && raidBody.isAlive()
                    && NativeAegisDiscovery.npcParty(raidBody, instance.id()) != null,
                    "Original native party and finite movement diagnostic: " + status());
            refreshPlannerWatch();
            var tag = raidBody.getPersistentData();
            if (offeredAt >= 0) {
                nextAction = "native owner renews pursuit";
                originalActiveAttempt(syntheticAttempt);
                helper.assertTrue(now - offeredAt < 160 && actualHostile(selected),
                        "Fresh native pursuit must follow the same live selected enemy");
                HunterCombatMovementManager.tick(raidBody);
                originalActiveAttempt(syntheticAttempt);
                if (raidBody.getTarget() != selected || !SocietyPowerAccess.mayAdvance(raidBody)) return;
                String intent = tag.getString(HunterCombatMovementManager.TAG_INTENT);
                helper.assertTrue(tag.getString(HunterCombatMovementManager.TAG_TARGET_ID).equals(selected.getUUID().toString())
                        && tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL) > dungeon.getGameTime()
                        && (intent.equals(HunterCombatMovementManager.Intent.CHASE.name())
                        || intent.equals(HunterCombatMovementManager.Intent.ENGAGE.name())),
                        "The original movement owner establishes its fresh matching pursuit");
                helper.assertTrue(!MonarchAuthorityTrials.completeQualified(raidBody),
                        "No Complete Authority award was produced");
                var evidence = new LinkedHashMap<String,Object>();
                evidence.put("schema",1); evidence.put("scope","native_void_pursuit_handoff_only");
                evidence.put("status","pass"); evidence.put("test",VOID_TEST);
                evidence.put("fresh_world_run",runId.toString());
                evidence.put("identity","void"); evidence.put("holder",holder().key());
                evidence.put("original_body",raidBody.getUUID().toString());
                evidence.put("instance",instance.id().toString());
                evidence.put("attempt",syntheticAttempt.toString());
                evidence.put("supplied_partial_and_first_two_complete_objectives",true);
                evidence.put("old_target",oldTarget.getUUID().toString());
                evidence.put("selected_target",selected.getUUID().toString());
                evidence.put("old_intent",oldIntent); evidence.put("old_deadline",oldDeadline);
                evidence.put("offered_at",offeredAt); evidence.put("new_intent",intent);
                evidence.put("new_deadline",tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL));
                evidence.put("native_intent_stale_after_offer",true);
                evidence.put("offer_preserved_position_payment_and_journal",true);
                evidence.put("complete_earned",false);
                Files.writeString(VOID_EVIDENCE,new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
                prefixVerified = true; return;
            }
            nextAction = "locate original hostile pair and native pursuit";
            if (attempt() == null) { MonarchAuthorityTrials.deferNpcCastForAdmission(raidBody); return; }
            var a = attempt();
            helper.assertTrue(a.status()==AttemptStatus.ACTIVE && MonarchAuthorityTrials.observing(raidBody)
                    && instance.id().equals(MonarchAuthorityProof.headerFact(a).encounter())
                    && raidBody.getUUID().equals(MonarchAuthorityProof.headerFact(a).target()),
                    "An actual admitted Complete session owns the controlled diagnostic");
            if (now <= a.startedAt()) return;
            if (syntheticAttempt == null) {
                var nearby = PowerTargets.hostiles(raidBody,16,8,body -> pursuitPairTarget(raidBody.position(),body));
                var alternative = nearby.isEmpty() ? null : nearby.getFirst();
                var first = alternative == null ? null : nearby.stream().filter(body -> body != alternative).findFirst().orElse(null);
                if (first == null) {
                    positionPair(now); return;
                }
                clearPositioning();
                helper.assertTrue(a.facts().size()==1,
                        "Do not replace any organically observed current objective in this isolated handoff test");
                nextAction = "await original native offense before supplied prefix";
                if (raidBody.getTarget()!=first) raidBody.setTarget(first);
                HunterCombatMovementManager.tick(raidBody);
                if (raidBody.getTarget()!=first || !offerReady(now)) return;
                // Explicit supplied prefix, not production-native payment evidence.
                var goals = MonarchAuthorityProof.goals("void",Stage.COMPLETE);
                for(int i=0;i<2;i++){
                    UUID cast=UUID.randomUUID();
                    // Each supplied earlier observation retains the ledger's
                    // bounded payment/outcome pair, just like a native callback.
                    var ledger=PowerPolicyServer.authorityLedger(server);
                    var supplied=ledger.recordFacts(a.id(),List.of(
                            new Fact(MonarchAuthorityProof.paymentEvent(cast),
                            MonarchAuthorityProof.paymentObjective(holder(),goals.get(i).ability()),
                            instance.id(),raidBody.getUUID(),cast,now),
                            new Fact(UUID.randomUUID(),MonarchAuthorityProof.objective("void",Stage.COMPLETE,goals.get(i)),
                            instance.id(),first.getUUID(),cast,now)));
                    helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),
                            ledger,supplied),
                            "Each explicit diagnostic observation advances and checkpoints the original journal once");
                }
                oldTarget=first; syntheticAttempt=a.id();
                helper.assertTrue(MonarchAuthorityProof.next(attempt()).orElseThrow().name().equals("second_spatial_evasion"),
                        "The distinct-target objective is now active");
            }
            nextAction = "await original target intent for explicit offer";
            helper.assertTrue(actualHostile(oldTarget), "The controlled original target remains an actual live native enemy");
            if (raidBody.getTarget()!=oldTarget) {
                // Autonomous native movement may offer another enemy between
                // callbacks. Recreate only this diagnostic's controlled starting
                // target; the native owner alone chooses its intent and deadline.
                raidBody.setTarget(oldTarget);
                HunterCombatMovementManager.tick(raidBody);
            }
            if (!SocietyPowerAccess.mayAdvance(raidBody)) return;
            nextAction = "await distinct eligible native alternate";
            var expected=MonarchAuthorityTrials.alternativeVoidPursuitTarget(raidBody,10);
            if (expected==null || expected==oldTarget) return;
            var before=NativePowerStorage.state(raidBody).orElseThrow();
            var beforeFacts=attempt().facts();
            int fatigue=tag.getInt(HunterCombatAIManager.TAG_FATIGUE);
            long global=tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
            oldIntent=tag.getString(HunterCombatMovementManager.TAG_INTENT);
            oldDeadline=tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL);
            var position=raidBody.position();
            nextAction = "await genuine native offer readiness";
            NativeSocietyPowerBridge.offerVoidTrialPursuit(raidBody);
            if (raidBody.getTarget()==oldTarget) return;
            selected=raidBody.getTarget();
            helper.assertTrue(selected==expected && actualHostile(selected) && selected!=oldTarget
                    && VoidTrialTravelRules.pursuitCandidate(raidBody.distanceToSqr(selected),10),
                    "The production offer selects a distinct original eligible hostile");
            helper.assertTrue(!SocietyPowerAccess.mayAdvance(raidBody)
                    && tag.getString(HunterCombatMovementManager.TAG_TARGET_ID).equals(oldTarget.getUUID().toString())
                    && oldIntent.equals(tag.getString(HunterCombatMovementManager.TAG_INTENT))
                    && oldDeadline==tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL),
                    "A target switch cannot borrow the old movement intent");
            helper.assertTrue(raidBody.position().equals(position)
                    && before.equals(NativePowerStorage.state(raidBody).orElseThrow())
                    && fatigue==tag.getInt(HunterCombatAIManager.TAG_FATIGUE)
                    && global==tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                    && beforeFacts.equals(attempt().facts()),
                    "The offer changes only the target, not movement, payment or trial evidence");
            offeredAt=now;
        }
        @Override String status() {
            if (raidBody == null) return super.status();
            var tag = raidBody.getPersistentData();
            return super.status()+" supplied_attempt="+syntheticAttempt
                    +" native_target="+(raidBody.getTarget() == null ? "none" : raidBody.getTarget().getUUID())
                    +" old_target="+(oldTarget == null ? "none" : oldTarget.getUUID())
                    +" native_intent="+tag.getString(HunterCombatMovementManager.TAG_INTENT)
                    +" intent_target="+tag.getString(HunterCombatMovementManager.TAG_TARGET_ID)
                    +" intent_until="+tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL)
                    +" native_time="+dungeon.getGameTime()+" may_advance="+SocietyPowerAccess.mayAdvance(raidBody)
                    +" native_fatigue="+tag.getInt(HunterCombatAIManager.TAG_FATIGUE)
                    +" native_ready_at="+tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                    +" observing="+MonarchAuthorityTrials.observing(raidBody)
                    +" pose_plans="+positioningPlans+" body_setup_steps="+positioningBodySteps;
        }
    }
}
