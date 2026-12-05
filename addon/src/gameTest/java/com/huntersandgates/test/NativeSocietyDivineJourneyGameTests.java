package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.ExceptionalCrystalLedger;
import com.huntersandgates.equipment.ExceptionalTreasureLedger;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.NativeAuthorityDiscovery;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerMasteryCatalog;
import com.huntersandgates.progression.PowerPortfolio;
import com.huntersandgates.society.NativeDivineEvolutionCodec;
import com.huntersandgates.society.NativeDivineEvolutionRuntime;
import com.huntersandgates.society.NativeDivineEvolutionState;
import com.huntersandgates.society.NativeDivineEvolutionStorage;
import com.huntersandgates.society.NativeDivineHealthEvidence;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.NpcAuthorityEscrow;
import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import fr.saruki.slrdungeons.config.SlrGameRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Fresh-world same-Hunter proof. Only earlier ordinary family mastery, ordinary party endowment,
 * encounter navigation and disclosed survival isolation are controlled prerequisites. Every new
 * fragment, attunement, trial, Authority certificate, Divine certificate and ward has its real owner.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDivineJourneyGameTests {
    public static final String PROPERTY = "huntersgates.npcDivineJourney";
    public static final String TEST = "huntersgates:npc_divine_earned_journey";
    private static final String BATCH = "huntersgates_npc_divine_earned_journey", FAMILY = "divine_energy";
    private static final List<BlockPos> LATER_GATE_SITES = List.of(new BlockPos(24, 0, 0), new BlockPos(-24, 0, 0),
            new BlockPos(0, 0, -24), new BlockPos(24, 0, -24));
    // Five bounded native encounters and at most eight actual Society recovery days per return,
    // plus both authored 12/24-outcome trial pairs. No tick/day/health/resource state is advanced by hand.
    private static final int MAX_TICKS = 1_100_000;

    @GameTestGenerator public static Collection<TestFunction> actualEarnedDivineJourney() {
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction(BATCH, TEST, "huntersgates:empty", MAX_TICKS, 0, true,
                NativeSocietyDivineJourneyGameTests::run)) : List.of();
    }
    @BeforeBatch(batch = BATCH) public static void prepareCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = BATCH) public static void restoreCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper) {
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
                helper.assertTrue(System.nanoTime() - started < TimeUnit.MINUTES.toNanos(180),
                        "Every actual tick of the finite earned route must complete within its declared wall bound: "
                                + (current[0] == null ? "capital" : current[0].status()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper); current[0].prepare();
                } else if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("The actual same-Hunter Divine route failed", failure);
            }
        });
    }

    static final class Fixture extends NativeSocietyDivineReachabilityGameTests.Fixture {
        final boolean previousDivine;
        final List<SocietyHunterProfile> patients = new ArrayList<>();
        final List<HunterEntity> patientBodies = new ArrayList<>();
        final List<Map<String, Object>> encounters = new ArrayList<>(), trials = new ArrayList<>(), recoveries = new ArrayList<>();
        final List<UUID> originalInstances = new ArrayList<>();
        final List<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> originalDeaths = new ArrayList<>();
        final List<LivingDropsEvent> originalDropEvents = new ArrayList<>();
        final List<AuthorityLedger.Fragment> originalFragments = new ArrayList<>();
        final Set<ItemEntity> retainedDrops = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        final UUID group = UUID.randomUUID();
        final UUID foreignGroup = UUID.randomUUID();
        int leg, returnPhase, homePatientsLeg = -1;
        long lastNativeTick, nativeTicks, returnAt, returnCycle, supportWoundAt = -1;
        UUID identity, supportCast;
        AuthorityLedger.Key authorityKey;
        ItemEntity fragmentDrop;
        ItemStack originalFragment;
        AuthorityLedger.Fragment fragment;
        Lot fragmentLot;
        Vec3 arena;
        NativeDivineAuthorityTrials trial;
        NativeDivineWardAcceptance wards;
        Consumer<LivingDropsEvent> fragmentObserver;
        Consumer<LivingIncomingDamageEvent> playerWoundPermit;
        Consumer<LivingDamageEvent.Post> playerWoundObserved;
        Map<UUID, Integer> injuryAtReturn = Map.of();
        float playerWoundBefore, playerWoundAfter;
        boolean waitingForGodWound, sourceControls, reopened, saved, directHpReportDenied, invalidAttemptRetired, initialHealthEndowed;
        HunterSocietySavedData reopenedSociety;
        SocietyHunterProfile foreignProfile;
        HunterEntity foreignBody;
        CompoundTag originalAegis;
        NativeDivineEvolutionState terminal;

        Fixture(GameTestHelper helper) {
            super(helper, "earned_journey"); previousDivine = EvolutionPolicyServer.npcDivineEvolutionEnabled(server);
        }
        @Override boolean ordinaryEntryCombat() { return true; }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-npc-divine-journey"; }
        @Override Path evidenceFile() { return Path.of("npc-divine-journey-evidence.json"); }
        @Override boolean vigil() { return leg >= 3; }
        @Override int expectedInstanceCount() { return leg + 1; }
        @Override int maximumKeepaliveReplies() { return 256; }
        @Override boolean tick() throws Exception {
            long now = home.getGameTime();
            if (lastNativeTick == 0) lastNativeTick = startedTick;
            helper.assertTrue(now == lastNativeTick + 1 && nativeTicks < MAX_TICKS,
                    "The existing no-sleep GameTest server executes every real native tick without a clock jump");
            nativeTicks++; lastNativeTick = now;
            if (!initialHealthEndowed) {
                // This sole initial resource endowment precedes every native admission/outcome.
                // Wait for actual player ticks to establish the original native maximum first.
                if (now - startedTick < 65) return false;
                helper.assertTrue(stage == 0 && !hunter.player.getPersistentData().hasUUID("hs_active_gate") && originalInstances.isEmpty(),
                        "Only the initial controlled entrant receives its initial native full-health resource before the measured route");
                hunter.player.setHealth(hunter.player.getMaxHealth()); initialHealthEndowed = true;
            }
            if (homeBody != null && homeBody.isAlive()) NativeDivineAuthorityTrials.holdDecisions(homeBody);
            patientBodies.forEach(NativeDivineAuthorityTrials::holdDecisions);
            return super.tick();
        }

        @Override void beforeEntry() {
            initializeOrdinaryParty(); // Deliberately bypass the older reachability fixture's controlled Authority prerequisite.
            flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, true);
            flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, true);
            flag(EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true);
            Set<String> earlier = PowerMasteryCatalog.challenges(FAMILY).stream().map(c -> c.id()).collect(Collectors.toSet());
            helper.assertTrue(earlier.stream().noneMatch(id -> id.startsWith("authority_")), "Only earlier ordinary family mastery is an endowed prerequisite");
            for (var profile : profiles) {
                HunterReputationManager.ensureNpcDossier(profile);
                NativeSocietyGrowthBridge.enroll(profile);
                var holder = PowerHolder.nativeHunter(profile.hunterId);
                helper.assertTrue(PowerPolicyServer.tryAcquireAdditional(server, holder, FAMILY).isEmpty(),
                        "Every controlled earlier family obeys the original shared acquisition policy");
                var portfolio = PowerPortfolio.EMPTY.acquire(FAMILY).progress(FAMILY,
                        new FamilyProgress(PowerMastery.TRANSCENDENT, earlier, Map.of(), Set.of()));
                ((NativeGrowthCarrier) (Object) profile).hg$setPowers(new NativePowerState(profile.hunterId, FAMILY, 0, Map.of(),
                        PowerMastery.TRANSCENDENT, portfolio));
                helper.assertTrue(PowerPolicyServer.authorityGrant(server, new AuthorityLedger.Key(holder, FAMILY)).isEmpty()
                                && NativeDivineEvolutionStorage.state(profile) == null && !NativeDivineEvolutionStorage.quarantined(profile),
                        "Initial earlier mastery creates no Authority grant, trial outcome, Divine receipt or quarantine");
            }
            // One ordinary initial food endowment; no later hunger/saturation/HP refill masks a measured wound.
            hunter.player.getFoodData().setFoodLevel(17); hunter.player.getFoodData().setSaturation(0);
            arena = Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(0, 0, 30));
            for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) for (int y = -1; y <= 3; y++) {
                var position = BlockPos.containing(arena).offset(x, y, z);
                floor.putIfAbsent(position, home.getBlockState(position));
                home.setBlock(position, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            for (var site : LATER_GATE_SITES) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = -1; y <= 3; y++) {
                var position = civic.fixtureOrigin.offset(site).offset(x, y, z);
                floor.putIfAbsent(position, home.getBlockState(position));
                home.setBlock(position, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            for (int i = 0; i < 11; i++) {
                var patient = new SocietyHunterProfile(UUID.randomUUID(), null, "Original Divine trial ally " + i, "E", "Healer");
                patient.markIndependent(); HunterReputationManager.ensureNpcDossier(patient);
                HunterProgressionRules.ensureAwakeningPowerModel(patient); HunterProgressionRules.recalculatePower(patient);
                civic.data.putHunterProfile(patient); NativeSocietyGrowthBridge.enroll(patient);
                if (i < 10) patients.add(patient); else foreignProfile = patient;
                civic.countries.enroll(patient.hunterId, false, "", arena.x, arena.z, true, null, openingCycle);
            }
            civic.data.setDirty();
        }

        @Override boolean readyForBoss() {
            var rows = hunter.player.getPersistentData().getList("hs_active_gate_npcs", Tag.TAG_COMPOUND);
            if (rows.size() < 8) return false;
            if (raidBody != null) return true;
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i);
                if (!row.hasUUID("id") || !row.hasUUID("profile") || !(dungeon.getEntity(row.getUUID("id")) instanceof HunterEntity body)) return false;
                var profile = civic.data.getHunterProfile(row.getUUID("profile"));
                helper.assertTrue(profile != null && profiles.contains(profile) && nativeHelpers.contains(body),
                        "Every helper is an actual original public-party spawn of the same ordinary native profiles");
                if (identity == null || identity.equals(profile.hunterId)) {
                    if (identity == null) { identity = profile.hunterId; authorityKey = new AuthorityLedger.Key(PowerHolder.nativeHunter(identity), FAMILY); }
                    raidBody = body; finderProfile = profile;
                }
                force(body.chunkPosition().x, body.chunkPosition().z); originalEntryChunks.add(body.chunkPosition().toLong());
            }
            helper.assertTrue(raidBody != null && identity.equals(finderProfile.hunterId) && originalEntryChunks.size() <= 4,
                    "The native public match retains the same stable Hunter identity across all five distinct real entries");
            // Ordinary admitted companions keep their real AI/runtime through hall transit and residual drain.
            // The inherited stage-three transition applies the existing isolation only after all watches close.
            var active = hunter.player.getPersistentData();
            admittedParty = new NativeAegisDiscovery.NpcParty(identity, hunter.player.getUUID(), gate.getUUID(),
                    active.getUUID("hs_active_gate_party_id"), instance.id(), raidBody.getUUID());
            var expected = leg == 0 ? AuthorityLedger.Stage.NONE : leg == 1 ? AuthorityLedger.Stage.PARTIAL : AuthorityLedger.Stage.COMPLETE;
            helper.assertTrue(NativeNpcAuthorityBridge.activeStage(raidBody, FAMILY) == expected
                            && (leg < 3 ? NativeDivineEvolutionStorage.state(finderProfile) == null
                            : NativeDivineEvolutionStorage.state(finderProfile) != null && NativeDivineEvolutionStorage.state(finderProfile).ascension() == null),
                    "Only the actual earlier earned certificates are present at this later admission");
            originalInstances.add(instance.id());
            // Original hall combat keeps the current native decision/cooldown owners until actual transit completes.
            return true;
        }
        @Override void verifyBeforeBossDamage() {
            helper.assertTrue(initialBossHealth > 20 && (leg == 0 ? !UniqueAegisLedger.get(server).discovered()
                            : originalAegis.equals(UniqueAegisLedger.get(server).save(new CompoundTag(), server.registryAccess())))
                            && ExceptionalCrystalLedger.get(server).available(instance.id())
                            && ExceptionalTreasureLedger.get(server).available(instance.id()),
                    "The new native boss starts untouched, previous one-world rewards remain exact and this instance has no reward receipt");
        }
        @Override void verifyInstanceDeposits(UUID id) {
            var data = GateDepositLedger.get(server);
            helper.assertTrue(data.healthy() && data.size() == Math.min(leg + 1, 3), "Only the three originally allowlisted Absolute instances allocate native deposits");
            if (leg < 3) helper.assertTrue(data.receipt(id).filter(r -> r.nativeThreat() == 9 && r.plannedBlocks() == GateDepositPlan.count(9)).isPresent()
                            && data.confirmedPlacements(id).filter(r -> r.size() == GateDepositPlan.count(9)).isPresent(),
                    "Each genuine Absolute generator owns its own exact native deposit witness");
            else helper.assertTrue(data.receipt(id).isEmpty(), "The Vigil route never broadens the original deposit allowlist");
        }

        @Override void observe() {
            super.observe();
            fragmentObserver = event -> {
                if (event.getEntity() != boss || event.getSource().getEntity() != raidBody) return;
                var fragments = event.getDrops().stream().filter(d -> d.getItem().is(ArtifactContent.AUTHORITY_FRAGMENT.get())).toList();
                if (leg >= 2) { helper.assertTrue(fragments.isEmpty(), "A completed Authority holder receives no duplicate source fragment"); return; }
                helper.assertTrue(fragments.size() == 1 && fragmentDrop == null, "The original attributed God drop emits one genuine Authority fragment");
                fragmentDrop = fragments.getFirst(); originalFragment = fragmentDrop.getItem().copy();
                fragment = NativeAuthorityDiscovery.fragment(server, originalFragment);
                helper.assertTrue(fragment != null && fragment.owner().equals(authorityKey) && fragment.custody() == AuthorityLedger.Custody.GROUND
                                && fragment.originalDrop().equals(fragmentDrop.getUUID()) && fragment.source().instance().equals(instance.id())
                                && fragment.source().encounter().equals(encounter.key()) && fragment.source().marker().equals(marker.id()),
                        "The original item binds this same Hunter and the actual instance, encounter, marker and drop UUID");
                originalFragments.add(fragment);
            };
            playerWoundPermit = event -> {
                if (event.getEntity() != hunter.player || !waitingForGodWound) return;
                if (event.getSource().getEntity() != boss || event.getAmount() <= 0 || event.getAmount() >= hunter.player.getHealth() - 1)
                    event.setCanceled(true); // Disclosed survival isolation; a permitted original attack keeps its exact amount.
                else playerWoundBefore = hunter.player.getHealth();
            };
            playerWoundObserved = event -> {
                if (!waitingForGodWound || event.getEntity() != hunter.player || event.getSource().getEntity() != boss || event.getNewDamage() <= 0) return;
                helper.assertTrue(hunter.player.getHealth() < playerWoundBefore && hunter.player.isAlive(),
                        "The actual current native God, through uncancelled damage, creates the admitted player's useful wound");
                playerWoundAfter = hunter.player.getHealth(); supportWoundAt = home.getGameTime();
                waitingForGodWound = false; hunter.player.getAbilities().invulnerable = true;
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDropsEvent.class, fragmentObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, playerWoundPermit);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, playerWoundObserved);
        }

        @Override void fight(long now) throws Exception {
            // The first two real source encounters occur before the relevant attunements and cannot mint Divine evidence.
            // Only the distinct third/fourth admissions have a complete earned predecessor and need a real separate support cast.
            if ((leg == 2 || leg == 4) && positiveBeams.size() >= 3 && !supportRecorded()) {
                helper.assertTrue(now - stageTick < 10_000 && raidBody.isAlive() && boss.isAlive(), "Native paid support stays within the same finite original encounter");
                isolateDecisions();
                if (supportWoundAt < 0) {
                    if (now < realNativeDecisionReady) return;
                    var approach = npcMeleeApproach(); if (approach == null || !moveWithinOriginalParty(approach.player())) return;
                    helper.assertTrue(lair.bounds().contains(hunter.player.blockPosition()) && PowerTargets.ally(raidBody, hunter.player),
                            "Only the recorded live admitted player may supply this route's support recipient");
                    if (!directHpReportDenied) {
                        helper.assertTrue(actualAttempt() != null && !hasDivineWound(hunter.player),
                                "The real prospective attempt has no reconstructed wound before the direct-report negative control");
                        NativeDivineHealthEvidence.nativeDamage(hunter.player, boss.damageSources().mobAttack(boss),
                                hunter.player.getHealth() + 2, hunter.player.getHealth());
                        helper.assertTrue(!hasDivineWound(hunter.player),
                                "A direct forged before/after report from outside the merged original HP write cannot create a wound, even for the real admitted boss and patient");
                        directHpReportDenied = true;
                    }
                    waitingForGodWound = true; hunter.player.getAbilities().invulnerable = false; return;
                }
                helper.assertTrue(now - supportWoundAt < 300 && hunter.player.getHealth() < playerWoundBefore,
                        "Generic recovery cannot be recycled as this actual boss-wound support evidence");
                if (supportCast == null) supportCast = requestGrace(now);
                return;
            }
            super.fight(now);
        }
        @Override UUID requestPaidBeam(long now) {
            if (leg != 3 || invalidAttemptRetired) return super.requestPaidBeam(now);
            if (now < realNativeDecisionReady || !NativePowerStorage.state(raidBody).orElseThrow().ready("divine_energy_1", now)) return null;
            Object originalAttempt = actualAttempt();
            helper.assertTrue(originalAttempt != null, "The earned Complete/Divine owner really admitted a prospective later native attempt");
            var rows = hunter.player.getPersistentData().getList("hs_active_gate_npcs", Tag.TAG_COMPOUND);
            SocietyHunterProfile companion = null;
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i);
                if (row.hasUUID("profile") && !row.getUUID("profile").equals(identity)) { companion = civic.data.getHunterProfile(row.getUUID("profile")); break; }
            }
            helper.assertTrue(companion != null, "The actual admitted native party has its original companion");
            var replacement = SocietyHunterProfile.load(companion.save()); UUID paidCast;
            try {
                civic.data.putHunterProfile(replacement);
                paidCast = super.requestPaidBeam(now); // Real original payment invokes the captured attempt's qualification predicate.
                helper.assertTrue(paidCast != null && actualAttempt() == null, "The actual paid producer observes and retires the mismatched companion attempt");
            } finally { civic.data.putHunterProfile(companion); }
            helper.assertTrue(actualAttempt() == null && civic.data.getHunterProfile(companion.hunterId) == companion,
                    "Restoring the exact companion in the same call cannot resurrect that prospectively retired attempt");
            invalidAttemptRetired = true; return paidCast;
        }
        private Object actualAttempt() {
            try {
                var get = NativeDivineEvolutionRuntime.class.getDeclaredMethod("forBody", LivingEntity.class); get.setAccessible(true);
                return get.invoke(null, raidBody);
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot observe actual original private attempt identity", failure); }
        }
        private boolean hasDivineWound(LivingEntity patient) {
            try {
                var field = NativeDivineHealthEvidence.class.getDeclaredField("STATES"); field.setAccessible(true);
                @SuppressWarnings("unchecked") var states = (Map<Object, Object>) field.get(null);
                var state = states.get(server); if (state == null) return false;
                var woundsField = state.getClass().getDeclaredField("wounds"); woundsField.setAccessible(true);
                @SuppressWarnings("unchecked") var wounds = (Map<Object, Map<Object, Object>>) woundsField.get(state);
                return wounds.containsKey(patient) && wounds.get(patient).containsKey(actualAttempt());
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot observe actual private hostile-wound evidence", failure); }
        }
        private UUID requestGrace(long now) {
            if (now < realNativeDecisionReady || !NativePowerStorage.state(raidBody).orElseThrow().ready("divine_energy_2", now)) return null;
            long skills = finderProfile.combatSkillsUsed; int fatigue = raidBody.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            UUID[] event = {null};
            try (var watch = NativeCastCommits.observe(raidBody, 200, receipt -> {
                if (!receipt.abilityId().equals("divine_energy_2")) return;
                helper.assertTrue(event[0] == null && receipt.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                                && receipt.paidAmount() > 0 && !receipt.borrowed() && receipt.holder().equals(authorityKey.holder()),
                        "The useful Grace owns a distinct genuine original managed-fatigue payment");
                event[0] = receipt.eventId(); paid.put(receipt.eventId(), receipt);
            }).orElseThrow()) {
                raidBody.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, realNativeDecisionReady);
                helper.assertTrue(PowerEngine.castNpc(raidBody, PowerCatalog.get().abilities().get("divine_energy_2")), "The actual later paid Grace is eligible");
                helper.assertTrue(event[0] != null && finderProfile.combatSkillsUsed == skills + 1
                                && raidBody.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) > fatigue,
                        "The original skill count and finite fatigue pay exactly once for support");
                realNativeDecisionReady = raidBody.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY); return event[0];
            } finally { isolateDecisions(); }
        }
        private boolean supportRecorded() {
            if (supportCast == null) return false;
            try {
                var get = NativeDivineEvolutionRuntime.class.getDeclaredMethod("forBody", LivingEntity.class); get.setAccessible(true);
                var attempt = get.invoke(null, raidBody); if (attempt == null) return false;
                var field = attempt.getClass().getDeclaredField("support"); field.setAccessible(true);
                var support = (NativeDivineEvolutionState.Support) field.get(attempt);
                return support != null && support.cast().identity().equals(supportCast) && support.recipient().equals(hunter.player.getUUID())
                        && support.aggressor().equals(boss.getUUID()) && support.contributed() > 0 && hunter.player.getHealth() > playerWoundAfter;
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot read the actual private native support witness", failure); }
        }

        @Override void verifyDeathAndDrops() {
            helper.assertTrue(closedBeamDenied && positiveBeams.size() >= 3 && nativeHits > 0 && damage > 0 && attacks > 0
                            && realDeaths == 1 && realDrops == 1 && observedDeath != null && observedDrops != null
                            && !observedDeath.isCanceled() && !observedDrops.isCanceled() && boss.isDeadOrDying()
                            && dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                    "Every distinct real encounter requires unchanged God protection, actual paid positive beams, actual attributed melee and original death/drop");
            originalDeaths.add(observedDeath); originalDropEvents.add(observedDrops); retainedDrops.addAll(originalDrops);
            if (leg == 0) originalAegis = UniqueAegisLedger.get(server).save(new CompoundTag(), server.registryAccess()).copy();
            else helper.assertTrue(originalAegis.equals(UniqueAegisLedger.get(server).save(new CompoundTag(), server.registryAccess())),
                    "No later source or Divine path issues another one-world Aegis");
            if (leg < 2) helper.assertTrue(NativeDivineEvolutionStorage.state(finderProfile) == null, "A real earlier source cannot prequalify Divine evolution");
        }

        @Override boolean afterDrops(long now) throws Exception {
            if (returnPhase == 0) {
                if (now - stageTick < 2) return false;
                if (leg >= 2) {
                    var state = NativeDivineEvolutionStorage.state(finderProfile);
                    helper.assertTrue(state != null && state.hunter().equals(identity) && (leg < 4 ? state.ascension() == null : state.ascension() != null),
                            "Only the real committed native producer writes this later terminal certificate");
                    var receipt = leg == 4 ? state.ascension() : state.qualification();
                    if (leg == 3) helper.assertTrue(invalidAttemptRetired && state.equals(terminal) && actualAttempt() == null,
                            "The real later kill and actual paid beams cannot certify the attempt that observed an invalid original companion");
                    else helper.assertTrue(receipt.admission().instance().equals(instance.id()) && receipt.admission().body().equals(raidBody.getUUID())
                                    && receipt.damage().size() == 3 && receipt.damage().stream().allMatch(hit -> positiveBeams.containsKey(hit.cast().identity()))
                                    && receipt.support().cast().identity().equals(supportCast) && receipt.support().tick() >= supportWoundAt,
                            "The terminal receipt contains only the actual current paid offense, real boss wound and useful separate support");
                    terminal = state;
                } else {
                    helper.assertTrue(fragmentDrop != null && fragment != null, "The genuine source produced its one required original item");
                    if (!sourceControls) {
                        var copied = new ItemEntity(dungeon, fragmentDrop.getX(), fragmentDrop.getY(), fragmentDrop.getZ(), originalFragment.copy());
                        copied.setNoPickUpDelay(); dungeon.addFreshEntity(copied);
                        helper.assertTrue(NativeAuthorityDiscovery.ground(raidBody, copied) == null && !NpcAuthorityEscrow.collect(raidBody, copied),
                                "A copied original fragment stack is never its native item custody"); copied.discard(); sourceControls = true;
                    }
                    raidBody.setTarget(null); raidBody.teleportTo(fragmentDrop.getX(), fragmentDrop.getY(), fragmentDrop.getZ());
                    fragmentLot = commerce.lot(fragmentDrop.getUUID());
                    if (fragmentLot == null) return false; // The original entity tick owns collection.
                    helper.assertTrue(fragmentDrop.isRemoved() && fragmentDrop.getItem().isEmpty()
                                    && fragmentLot.owner.equals(Owner.hunter(identity)) && ItemStack.matches(read(fragmentLot), originalFragment)
                                    && PowerPolicyServer.authorityFragment(server, fragment.identity()).orElseThrow().custody() == AuthorityLedger.Custody.STORED,
                            "Actual pickup retains one original in existing native escrow before attunement");
                }
                var row = new LinkedHashMap<String, Object>();
                row.put("leg", leg); row.put("instance", instance.id().toString()); row.put("gate", gate.getStringUUID());
                row.put("body", raidBody.getStringUUID()); row.put("hunter", identity.toString()); row.put("boss", boss.getStringUUID());
                row.put("dungeon", dungeonId().toString()); row.put("encounter", encounter.key()); row.put("marker", marker.id());
                row.put("closed_paid_beam_denied", closedBeamDenied); row.put("native_hits", nativeHits); row.put("native_damage", damage);
                row.put("altar_strikes", altarStrikes); row.put("actual_deaths", realDeaths); row.put("actual_drops", realDrops);
                row.put("native_entry_combat", nativeEntryCombatEvidence());
            row.put("paid_casts", paid.values().stream().map(NativeDivineAuthorityTrials::receipt).toList()); row.put("positive_beam_observations", List.copyOf(damageFacts));
                row.put("support_wound_tick", supportWoundAt); row.put("support_hp_loss", playerWoundBefore - playerWoundAfter);
                encounters.add(Map.copyOf(row)); returnPhase = 1;
            }
            if (returnPhase == 1) {
                helper.assertTrue(now - stageTick < 5_000, "The actual native completed encounter produces a reachable original return portal");
                var portals = dungeon.getEntitiesOfClass(Portal12Entity.class, hunter.player.getBoundingBox().inflate(192),
                        p -> p.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString()));
                if (portals.isEmpty()) return false;
                helper.assertTrue(portals.size() == 1, "The exact original instance owns one return portal");
                if (!moveWithinOriginalParty(portals.getFirst().position())) return false;
                // Restore the exact paid scheduler checkpoint held only for encounter decision isolation.
                raidBody.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, realNativeDecisionReady);
                NativeDivineAuthorityTrials.holdDecisions(raidBody); raidBody.setTarget(null);
                portals.getFirst().mobInteract(hunter.player, InteractionHand.MAIN_HAND); returnPhase = 2; returnAt = now; return false;
            }
            if (returnPhase == 2) {
                if (hunter.player.serverLevel() != home || hunter.player.getPersistentData().hasUUID("hs_active_gate")) return false;
                if (hunter.player.isChangingDimension()) SanctuaryRecoveryControls.acknowledgeTravel(helper, hunter.player);
                helper.assertTrue(raidBody.isRemoved(), "Only native return retires this original raid helper body");
                injuryAtReturn = profiles.stream().collect(Collectors.toUnmodifiableMap(p -> p.hunterId, p -> p.injuryDaysRemaining));
                helper.assertTrue(injuryAtReturn.values().stream().allMatch(days -> days >= 0 && days <= 7), "All genuine successful-return injuries remain within original native bounds");
                returnCycle = civic.data.getSimulationCycle();
                releaseDungeonTickets(); move(arena.add(0, 0, -4)); returnPhase = 3; return false;
            }
            if (returnPhase == 3) {
                helper.assertTrue(now - returnAt <= 8 * 24_000L && civic.data.getSimulationCycle() >= returnCycle,
                        "Only finitely many actual native Society days may recover the unchanged original injuries");
                if (profiles.stream().anyMatch(p -> p.status == HunterLifeStatus.INJURED || p.injuryDaysRemaining > 0
                        || !p.isAvailableForPublicContract(now))) return false;
                helper.assertTrue(profiles.stream().allMatch(p -> p.status == HunterLifeStatus.ACTIVE && !p.retirementRequested),
                        "Native recovery preserves every same-party identity and active status");
                materializeHome();
                if (homeBody == null || homePatientsLeg != leg || patientBodies.size() != patients.size() || foreignBody == null) return false;
                // Native presence creation can take more than one tick. Record the completed
                // return once, only when every current-leg original body is actually present.
                recoveries.add(Map.of("leg", leg, "native_ticks", now - returnAt, "cycle_before", returnCycle,
                        "cycle_after", civic.data.getSimulationCycle(), "original_injury_days", injuryAtReturn.entrySet().stream()
                                .collect(Collectors.toMap(e -> e.getKey().toString(), Map.Entry::getValue))));
                returnPhase = 4; return false;
            }
            if (returnPhase == 4 && leg < 2) {
                var grant = PowerPolicyServer.authorityGrant(server, authorityKey).orElse(null);
                if (grant == null || grant.pending() == null) return false; // Original home tick owns consumption and attunement.
                helper.assertTrue(grant.pending().fragment().equals(fragment.identity()) && fragmentLot.status == LotStatus.CLAIMED && fragmentLot.stack.isEmpty()
                                && PowerPolicyServer.authorityFragment(server, fragment.identity()).orElseThrow().custody() == AuthorityLedger.Custody.CONSUMED
                                && grant.stage() == (leg == 0 ? AuthorityLedger.Stage.NONE : AuthorityLedger.Stage.PARTIAL),
                        "The same native home owner consumes its real original item; the new certificate remains unearned");
                trial = new NativeDivineAuthorityTrials(helper, homeBody, finderProfile, patientBodies, arena,
                        leg == 0 ? AuthorityLedger.Stage.PARTIAL : AuthorityLedger.Stage.COMPLETE);
                returnPhase = 5; return false;
            }
            if (returnPhase == 5) {
                if (!trial.tick()) return false;
                trials.addAll(trial.facts()); trial.close(); trial = null; returnPhase = 6; return false;
            }
            if ((returnPhase == 4 || returnPhase == 6) && leg < 4) {
                if (homeBody.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) != 0
                        || profiles.stream().anyMatch(p -> !p.isAvailableForPublicContract(now))) return false;
                openNextOriginalGate(); return false;
            }
            if (leg == 4 && returnPhase == 4) {
                if (!reopened) { reopenOriginalOwners(); reopened = true; return false; }
                if (wards == null) wards = new NativeDivineWardAcceptance(helper, homeBody, patientBodies, foreignBody, arena);
                if (!wards.tick()) return false;
                saveEvidence(); return true;
            }
            throw new IllegalStateException("Unknown earned Divine return stage " + status());
        }

        private void materializeHome() throws Exception {
            move(arena.add(0, 0, -4));
            if (homeBody == null) {
                HunterPresenceManager.anchorProfileAt(server, finderProfile, BlockPos.containing(arena), group);
                if (finderProfile.presenceEntityId != null && home.getEntity(finderProfile.presenceEntityId) instanceof HunterEntity body) homeBody = body;
                if (homeBody == null) return;
                helper.assertTrue(homeBody != raidBody && HunterPresenceManager.profileFor(civic.data, homeBody) == finderProfile,
                        "The original home-presence owner materializes the same stable Hunter after actual return");
                // The measured native trial patient must be allowed to take its own ordinary hostile wounds.
                homeBody.setInvulnerable(true);
            }
            if (homePatientsLeg == leg) return;
            patientBodies.clear();
            for (int i = 0; i < patients.size(); i++) {
                var profile = patients.get(i);
                HunterPresenceManager.anchorProfileAt(server, profile, BlockPos.containing(arena.add(-10 + 2 * i, 0, 10)), group);
                if (profile.presenceEntityId == null || !(home.getEntity(profile.presenceEntityId) instanceof HunterEntity body)) return;
                patientBodies.add(body);
                helper.assertTrue(HunterPresenceManager.profileFor(civic.data, body) == profile && PowerTargets.ally(homeBody, body),
                        "Every patient is an original authenticated native ally in the same actual presence group");
            }
            HunterPresenceManager.anchorProfileAt(server, foreignProfile, BlockPos.containing(arena.add(2, 0, 11)), foreignGroup);
            if (foreignProfile.presenceEntityId == null || !(home.getEntity(foreignProfile.presenceEntityId) instanceof HunterEntity outside)) return;
            foreignBody = outside;
            helper.assertTrue(HunterPresenceManager.profileFor(civic.data, foreignBody) == foreignProfile && !PowerTargets.ally(homeBody, foreignBody),
                    "An additional original native Hunter remains outside the admitted ally group for the custody control");
            homePatientsLeg = leg;
        }
        private void openNextOriginalGate() throws Exception {
            helper.assertTrue(leg < 4 && originalInstances.size() == leg + 1, "Only the next real encounter can extend the earned route");
            for (var body : patientBodies) body.setTarget(null);
            homeBody.setTarget(null); homeBody = null; leg++;
            gate = null; instance = null; lair = null; encounter = null; marker = null; boss = null; raidBody = null; admittedParty = null;
            originalDrops.clear(); observedDeath = null; observedDrops = null; fragmentDrop = null; fragment = null; originalFragment = null; fragmentLot = null;
            sourceControls = false; supportWoundAt = -1; supportCast = null; playerWoundBefore = playerWoundAfter = 0;
            directHpReportDenied = false;
            paid.clear(); beams.clear(); positiveBeams.clear(); damageFacts.clear(); requestedBeams = 0; closedBeam = null; closedBeamTick = -1; closedBeamDenied = false;
            realDeaths = realDrops = attacks = nativeHits = altarStrikes = incomingEvents = canceledIncoming = 0; damage = 0;
            ordinaryMeleeRefused = false; entryAcknowledged = false; lastAttack = Long.MIN_VALUE; lastNavigationTick = Long.MIN_VALUE;
            var position = civic.fixtureOrigin.offset(LATER_GATE_SITES.get(leg - 1));
            helper.assertTrue(GateOpener.openAt(home, position, 0, dungeonId(), fr.saruki.slrdungeons.api.DungeonRank.GOD),
                    "The reviewed public opener creates a new distinct original gate without touching a previous instance");
            var nearby = home.getEntitiesOfClass(DatapackGateEntity.class, new AABB(position).inflate(2), g -> !civic.gates.contains(g));
            helper.assertTrue(nearby.size() == 1, "Exactly one new original native gate is selected for the next earned phase");
            gate = nearby.getFirst(); civic.gates.add(gate); verifyGateBinding(); civic.near(hunter.player, gate);
            stage = returnPhase = 0; stageTick = home.getGameTime();
        }
        private void releaseDungeonTickets() {
            for (var entry : List.copyOf(tickets.entrySet())) if (!entry.getValue()) dungeon.setChunkForced(ChunkPos.getX(entry.getKey()), ChunkPos.getZ(entry.getKey()), false);
            tickets.clear(); originalEntryChunks.clear();
        }

        private void reopenOriginalOwners() throws Exception {
            helper.assertTrue(terminal != null && terminal.ascension() != null && originalFragments.size() == 2
                            && !originalFragments.get(0).source().instance().equals(originalFragments.get(1).source().instance())
                            && Set.copyOf(originalInstances).size() == 5 && trials.size() == 36 && invalidAttemptRetired,
                    "The whole same-ID route contains two real sources, all36 paid trial pairs, two later qualifying instances and the distinct actual retired-attempt control");
            var storage = home.getDataStorage(); civic.data.setDirty(); storage.save(); IOUtilities.waitUntilIOWorkerComplete();
            var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
            var societyFile = directory.resolve("hunter_society.dat"); var policyFile = directory.resolve(PowerPolicySavedData.NAME + ".dat");
            helper.assertTrue(Files.isRegularFile(societyFile) && Files.isRegularFile(policyFile), "Both exact original owners are saved to their actual world files");
            var society = NbtIo.readCompressed(societyFile, NbtAccounter.create(128L * 1024 * 1024)).getCompound("data");
            var powers = NbtIo.readCompressed(policyFile, NbtAccounter.create(32L * 1024 * 1024)).getCompound("data");
            var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class); load.setAccessible(true);
            reopenedSociety = (HunterSocietySavedData) load.invoke(null, society, server.registryAccess());
            var loadedPolicy = PowerPolicySavedData.load(powers, server.registryAccess());
            var original = finderProfile.save(); var loaded = reopenedSociety.getHunterProfile(identity);
            var changed = new java.util.TreeSet<>(original.getAllKeys());
            if (loaded != null) { var actual = loaded.save(); changed.addAll(actual.getAllKeys()); changed.removeIf(key -> java.util.Objects.equals(original.get(key), actual.get(key))); }
            helper.assertTrue(loaded != null && loaded != finderProfile && original.equals(loaded.save())
                            && terminal.equals(NativeDivineEvolutionStorage.state(loaded)) && loadedPolicy.healthy()
                            && powers.equals(loadedPolicy.save(new CompoundTag(), server.registryAccess())),
                    "The original whole-Society factory and power-policy factory reopen exact earned profile and predecessor receipts; changed profile fields=" + changed);
            storage.set("hunter_society", reopenedSociety); storage.set(PowerPolicySavedData.NAME, loadedPolicy); finderProfile = loaded;
            // The policy owner intentionally caches its loaded SavedData object. Install exactly
            // this native factory result in that cache too; never claim a storage-only replacement
            // is a process restart, or allow lookups to keep reading the earlier in-memory object.
            var active = PowerPolicyServer.class.getDeclaredField("ACTIVE"); active.setAccessible(true);
            @SuppressWarnings("unchecked") var owners = (Map<Object, PowerPolicySavedData>) active.get(null);
            owners.put(server, loadedPolicy);
            helper.assertTrue(HunterSocietySavedData.get(home) == reopenedSociety && HunterPresenceManager.profileFor(reopenedSociety, homeBody) == loaded
                            && PowerPolicyServer.policy(server) == loadedPolicy.policy()
                            && NativeNpcAuthorityBridge.activeStage(homeBody, FAMILY) == AuthorityLedger.Stage.COMPLETE,
                    "Production lookups use the reopened canonical same-Hunter record and exact original Complete Authority");
            var checkpoint = Path.of("divine-earned-checkpoint"); Files.createDirectories(checkpoint);
            Files.copy(societyFile, checkpoint.resolve("hunter_society.dat"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(policyFile, checkpoint.resolve(PowerPolicySavedData.NAME + ".dat"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(server.getWorldPath(LevelResource.ROOT).resolve("level.dat"), checkpoint.resolve("level.dat"), StandardCopyOption.REPLACE_EXISTING);
            // Negative event replay only. These are the actual old native event objects; the original callsite/session is gone.
            for (int i = 0; i < originalDeaths.size(); i++) {
                NativeDivineEvolutionRuntime.death(originalDeaths.get(i)); NativeDivineEvolutionRuntime.drops(originalDropEvents.get(i));
                NativeAegisDiscovery.beforeDeath(originalDeaths.get(i)); NativeAegisDiscovery.drops(originalDropEvents.get(i));
            }
            NativeDivineHealthEvidence.nativeDamage(homeBody, homeBody.damageSources().mobAttack(homeBody), homeBody.getHealth() + 2, homeBody.getHealth());
            helper.assertTrue(original.equals(loaded.save()) && terminal.equals(NativeDivineEvolutionStorage.state(loaded)),
                    "Old event redelivery and a direct forged HP report cannot replay, replace or add a native terminal certificate");
        }
        private void saveEvidence() throws Exception {
            helper.assertTrue(!saved && wards != null && wards.complete(), "Only the completed real post-reopen ward acceptance may publish pass evidence");
            reopenedSociety.setDirty(); home.getDataStorage().save(); IOUtilities.waitUntilIOWorkerComplete();
            var dataDirectory = server.getWorldPath(LevelResource.ROOT).resolve("data");
            Files.copy(dataDirectory.resolve("hunter_society.dat"), Path.of("divine-earned-checkpoint", "final-hunter_society.dat"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(dataDirectory.resolve(PowerPolicySavedData.NAME + ".dat"), Path.of("divine-earned-checkpoint", "final-world-powers.dat"), StandardCopyOption.REPLACE_EXISTING);
            var row = new LinkedHashMap<String, Object>(); row.put("schema", 1); row.put("status", "pass"); row.put("test", TEST);
            row.put("fresh_world_run", runId.toString()); row.put("hunter", identity.toString()); row.put("family", FAMILY);
            row.put("world_seed", home.getSeed()); row.put("final_game_time", home.getGameTime());
            row.put("controlled_earlier_transcendent_mastery", true); row.put("controlled_ordinary_party_endowment", true);
            row.put("controlled_survival_and_navigation", true); row.put("authority_or_divine_state_seeded", false);
            row.put("controlled_initial_entrant_health", initialHealthEndowed); row.put("invalid_native_attempt_cannot_revive", invalidAttemptRetired);
            row.put("direct_forged_hp_report_denied", directHpReportDenied);
            row.put("native_clock_jumps", 0); row.put("manual_recovery_cycles", 0); row.put("native_elapsed_ticks", nativeTicks);
            row.put("encounters", encounters); row.put("paid_trial_pairs", trials); row.put("actual_native_recovery", recoveries);
            row.put("authority_fragment_ids", originalFragments.stream().map(f -> f.identity().toString()).toList());
            row.put("divine_terminal", NativeDivineEvolutionCodec.write(terminal).toString()); row.put("ward", wards.facts());
            row.put("actual_original_files_reopened", true); row.put("old_terminal_replay_denied", true);
            row.put("native_keepalive_replies", List.copyOf(nativeKeepAliveReplies));
            Files.writeString(evidenceFile(), new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n"); saved = true;
            LogUtils.getLogger().info("HG_DIVINE_EARNED_JOURNEY_PASS {}", new GsonBuilder().create().toJson(row));
        }
        @Override String status() {
            return super.status() + " earnedLeg=" + leg + " returnPhase=" + returnPhase + " sameHunter=" + identity
                    + " actualTicks=" + nativeTicks + " societyCycle=" + (civic == null ? -1 : civic.data.getSimulationCycle())
                    + (trial == null ? "" : " trials=" + trial.status());
        }
        @Override public void close() {
            if (closed) return;
            if (trial != null) trial.close(); if (wards != null) wards.close();
            if (fragmentObserver != null) NeoForge.EVENT_BUS.unregister(fragmentObserver);
            if (playerWoundPermit != null) NeoForge.EVENT_BUS.unregister(playerWoundPermit);
            if (playerWoundObserved != null) NeoForge.EVENT_BUS.unregister(playerWoundObserved);
            if (hunter != null) hunter.player.getAbilities().invulnerable = true;
            if (reopenedSociety != null) home.getDataStorage().set("hunter_society", civic.data); // Restore the fixture's original disposable owner for its existing cleanup.
            for (var profile : patients) { HunterPresenceManager.clearProfile(server, profile); civic.data.allHunterProfiles().remove(profile); }
            if (foreignProfile != null) { HunterPresenceManager.clearProfile(server, foreignProfile); civic.data.allHunterProfiles().remove(foreignProfile); }
            for (var drop : retainedDrops) if (!drop.isRemoved()) drop.discard();
            for (var id : originalInstances) if (instance == null || !instance.id().equals(id)) DungeonInstanceSavedData.get(server).remove(id);
            flag(EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, previousDivine); super.close();
        }
    }
    private NativeSocietyDivineJourneyGameTests() {}
}
