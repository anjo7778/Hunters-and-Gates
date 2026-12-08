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
    private static final String VOID_TEST = "huntersgates:monarch_npc_void_native_pursuit_handoff";
    private static final Path VOID_EVIDENCE = Path.of("monarch-npc-void-pursuit-evidence.json");
    private static final Path EVIDENCE = Path.of("monarch-npc-trial-prefix-evidence.json");
    @GameTestGenerator public static Collection<TestFunction> nativeNpcTrialPrefix() {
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
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(240),
                        "Native trial prefix stays finite: " + (current[0] == null ? "capital" : current[0].status()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = voidPursuit ? new VoidPursuitFixture(helper) : new Fixture(helper);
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
        int plagueIncomingSamples, plagueDamageSamples, plaguePositionSamples;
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
        @Override boolean desiredFinder(SocietyHunterProfile profile) { return profile == chosen; }
        String trialIdentity() { return "plague"; }
        String trialFamily() { return "poison"; }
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
            // Passive, bounded observations of this original body's actual
            // domain pulse; never change damage, susceptibility or trial facts.
            plagueIncomingObserver = event -> {
                if (plagueIncomingSamples >= 32 || event.getSource().getEntity() != raidBody
                        || !originalPlaguePulse(event.getEntity())) return;
                var sample = plaguePulseSample("incoming", event.getEntity());
                sample.put("sample", ++plagueIncomingSamples);
                sample.put("original_damage", event.getOriginalAmount());
                sample.put("incoming_damage", event.getAmount());
                sample.put("canceled", event.isCanceled());
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_PLAGUE_PULSE {}",
                        new GsonBuilder().create().toJson(sample));
            };
            plagueDamageObserver = event -> {
                if (plagueDamageSamples >= 32 || event.getSource().getEntity() != raidBody
                        || !originalPlaguePulse(event.getEntity())) return;
                // This native event precedes PowerTargets.hit's status grant
                // and mastery callback; poison here is its pre-grant state.
                var sample = plaguePulseSample("damage_post_before_status", event.getEntity());
                sample.put("sample", ++plagueDamageSamples);
                sample.put("original_damage", event.getOriginalDamage());
                sample.put("health_damage", event.getNewDamage());
                sample.put("absorbed_damage", event.getReduction(DamageContainer.Reduction.ABSORPTION));
                sample.put("armor_reduction", event.getReduction(DamageContainer.Reduction.ARMOR));
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_PLAGUE_PULSE {}",
                        new GsonBuilder().create().toJson(sample));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, plagueIncomingObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, plagueDamageObserver);
        }
        boolean originalPlaguePulse(LivingEntity target) {
            return !cleanupDone && raidBody != null && target.level() == dungeon
                    && dungeon.getEntity(raidBody.getUUID()) == raidBody
                    && StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                            frame.getClassName().equals(MonarchFields.class.getName()) && frame.getMethodName().equals("plague")));
        }
        Map<String,Object> plaguePulseSample(String phase, LivingEntity target) {
            var tag = target.getPersistentData();
            var source = instance.encounter(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)).orElse(null);
            var sample = new LinkedHashMap<String,Object>();
            sample.put("phase", phase); sample.put("world_tick", home.getGameTime());
            sample.put("native_tick", dungeon.getGameTime()); sample.put("body", raidBody.getUUID().toString());
            sample.put("actor_int", SocietyPowerAccess.intelligence(raidBody));
            sample.put("nominal_domain_damage", PowerEngine.damage(raidBody, 1.5));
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
            return sample;
        }
        void closePlaguePulseObservers() {
            try {
                if (plagueIncomingObserver != null) NeoForge.EVENT_BUS.unregister(plagueIncomingObserver);
            } finally {
                if (plagueDamageObserver != null) NeoForge.EVENT_BUS.unregister(plagueDamageObserver);
            }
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
                    && instance.rooms().stream().anyMatch(r -> r.bounds().contains(body.blockPosition()))
                    && SocietyPowerAccess.validTarget(raidBody, body);
        }
        Attempt attempt() {
            var candidates = PowerPolicyServer.authorityLedger(server).attempts().values().stream()
                    .filter(a -> a.holder().equals(holder()) && a.stage() == trialStage() && a.monarch().equals(trialIdentity())).toList();
            helper.assertTrue(candidates.size() <= 1, "No replacement trial fills the original native journal");
            return candidates.isEmpty() ? null : candidates.getFirst();
        }
        Fact objective(Attempt attempt, int index) {
            String key = MonarchAuthorityProof.objective("plague", Stage.PARTIAL, MonarchAuthorityProof.goals("plague", Stage.PARTIAL).get(index));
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
            helper.assertTrue(colony.objective().equals("authority_plague_partial/colony_takes_hold_infection_v2")
                            &&MonarchAuthorityProof.headerFact(attempt).objective().equals("authority_plague_partial/expedition_infection_v2")
                            &&target instanceof LivingEntity&&actualHostile((LivingEntity)target)
                            &&payment!=null&&payment.target().equals(raidBody.getUUID())
                            &&payment.objective().equals(MonarchAuthorityProof.paymentObjective(holder(),MonarchTechniques.PLAGUE_DOMAIN))
                            &&colony.nativeCast().equals(payment.nativeCast())
                            &&payment.tick()>attempt.startedAt()&&payment.tick()<=colony.tick()
                            &&receipt!=null&&receipt.abilityId().equals(MonarchTechniques.PLAGUE_DOMAIN)
                            &&receipt.actorId().equals(raidBody.getUUID())&&receipt.holder().equals(holder())
                            &&receipt.paidAmount()>0&&!receipt.borrowed()
                            &&progress.stage()==Stage.ATTUNED&&!MonarchAuthorityTrials.partialQualified(raidBody),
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
            observation.put("partial_earned",false);observation.put("complete_earned",false);
            com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_COLONY_PROVEN {}",
                    new GsonBuilder().create().toJson(observation));
        }
        boolean inRoom(BlockPos point) {
            return instance.rooms().stream().anyMatch(room -> room.bounds().contains(point));
        }
        boolean inRoomColumn(BlockPos point) {
            return instance.rooms().stream().anyMatch(room -> point.getX() >= room.bounds().min().getX()
                    && point.getX() <= room.bounds().max().getX() && point.getZ() >= room.bounds().min().getZ()
                    && point.getZ() <= room.bounds().max().getZ());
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
                if (actualHostile(plaguePositionTarget)) return plaguePositionTarget;
                clearPlaguePosition("target_invalid");
            }
            return originalHostiles.stream().filter(this::actualHostile)
                    .min(Comparator.comparingDouble(raidBody::distanceToSqr)).orElse(null);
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
                sample.put("nominal_domain_damage",PowerEngine.damage(raidBody,1.5));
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
                if (NativeSocietyPowerBridge.tickCombat(raidBody)) controlledPlannerSuccesses++;
            }
        }
        void verifyPrefix(Attempt a) throws Exception {
            var ledger = PowerPolicyServer.authorityLedger(server); var progress = ledger.progress(holder(), "plague").orElseThrow();
            var first = objective(a, 0); var second = objective(a, 1);
            helper.assertTrue(first != null && second != null && first.target().equals(second.target())
                            && first.nativeCast() != null && second.nativeCast() != null && !first.nativeCast().equals(second.nativeCast())
                            && progress.stage() == Stage.ATTUNED && progress.fragment().equals(originalFragment)
                            && !MonarchAuthorityTrials.partialQualified(raidBody) && !MonarchAuthorityTrials.completeQualified(raidBody),
                    "Real ordered outcomes are retained but the boss terminal is unearned");
            helper.assertTrue(!plannerReceiptOverflow,
                    "The bounded planner receipt observation did not overflow");
            var receipts = new ArrayList<Map<String,Object>>();
            for (int i=0; i<2; i++) {
                var outcome=objective(a,i); var goal=MonarchAuthorityProof.goals("plague", Stage.PARTIAL).get(i);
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
            evidence.put("schema",2); evidence.put("test",TEST); evidence.put("scope","native_npc_planner_partial_prefix_only");
            evidence.put("status","pass"); evidence.put("fresh_world_run",runId.toString());
            evidence.put("identity","plague"); evidence.put("holder",holder().key());
            evidence.put("original_body",raidBody.getUUID().toString()); evidence.put("instance",instance.id().toString());
            evidence.put("attempt",a.id().toString()); evidence.put("original_consumed_fragment",originalFragment.toString());
            evidence.put("supplied_earlier_mastery_and_discovery",true); evidence.put("native_party_admission",true);
            evidence.put("controlled_target_and_navigation",true);
            evidence.put("controlled_planner_calls",controlledPlannerCalls);
            evidence.put("direct_ability_calls",0);
            evidence.put("attempt_started_at",a.startedAt());
            evidence.put("partial_earned",false); evidence.put("complete_earned",false); evidence.put("terminal_observed",false);
            evidence.put("ordered_paid_outcomes",receipts);
            Files.writeString(EVIDENCE,new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
        }
        @Override boolean tick() throws Exception {
            hunter.acknowledgeNativeKeepAlives();
            hunter.acknowledgeNativeTeleports();
            // A normal client's accepted position response, after its teleport
            // ACK, updates ChunkMap's player-distance owner. Loaded bodies alone
            // do not prove that their native movement/AI is actually ticking.
            hunter.player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                    hunter.player.getX(), hunter.player.getY(), hunter.player.getZ(),
                    hunter.player.getYRot(), hunter.player.getXRot(), hunter.player.onGround()));
            helper.assertTrue(hunter.player.getLastSectionPos().equals(net.minecraft.core.SectionPos.of(hunter.player)),
                    "The original accepted position packet updates native player chunk tracking after travel");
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
                releaseOldNavigationTickets(hunter.player.chunkPosition().toLong());
                for (long key : combatChunks) {
                    var chunk = new ChunkPos(key); force(chunk.x, chunk.z);
                }
                if (stage == 3 && trialIdentity().equals("plague"))
                    positionPlagueWhileBossSpawns(home.getGameTime());
            }
            super.tick(); return prefixVerified;
        }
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
