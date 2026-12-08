package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.ExceptionalCrystalLedger;
import com.huntersandgates.equipment.ExceptionalTreasureLedger;
import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.monarch.AuthorityFragmentRules;
import com.huntersandgates.monarch.MonarchAuthorityProof;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.AuthorityLedgerCodec;
import com.huntersandgates.policy.AuthoritySettings;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.commerce.AuthorityNativeCheckpoint;
import com.huntersandgates.test.equipment.AuthorityFragmentFixture;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import com.mojang.logging.LogUtils;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.Portal12Entity;
import static com.huntersandgates.policy.AuthorityLedger.Stage;

/**
 * Opt-in, fresh-world proof of two actual continuous native Authority expeditions.
 * Earned Transcendent/System/Job Change, the starting physical Fragment, high entrant
 * stats, invulnerability, a native Divine Blade and player navigation are explicit
 * fixture prerequisites. Every later trial fact/payment, generated instance/deposit,
 * original hostile, boss death and newly discovered Fragment is a production outcome.
 * This proves the progression integration, not encounter difficulty or default rarity.
 */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchVoidExpeditionGameTests {
    public static final String PROPERTY = "huntersgates.monarchAuthorityExpedition";
    public static final String TEST = "huntersgates:monarch_void_native_authority_expeditions";
    private static final String BATCH = "huntersgates_monarch_void_authority_expeditions";
    private static final String FAMILY = "dimensional_manipulation";
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final Path EVIDENCE = Path.of("monarch-authority-expedition-evidence.json");

    @GameTestGenerator public static Collection<TestFunction> actualAuthorityExpeditions() {
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction(BATCH, TEST, "huntersgates:empty", 24_000, 0, true,
                NativeSocietyMonarchVoidExpeditionGameTests::run)) : List.of();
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
        // Register once; native scheduled-task iteration must never be mutated from a delayed callback.
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(480),
                        "Two real expeditions stay within their finite wall-clock bound: " + (current[0] == null ? "capital" : current[0].status()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper); current[0].prepare();
                } else if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new IllegalStateException("Native Void Authority expedition failed", failure);
            }
        });
    }

    static class Fixture extends NativeSocietyGodAcquisitionGameTests.Fixture {
        final PowerPolicy originalPolicy;
        final AuthoritySettings originalAuthoritySettings;
        final Set<LivingEntity> nativeOriginals = Collections.newSetFromMap(new IdentityHashMap<>());
        final List<UUID> instances = new ArrayList<>();
        final List<DungeonInstanceSavedData.Instance> originalInstances = new ArrayList<>();
        final List<ItemEntity> allDrops = new ArrayList<>();
        final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
        final List<Map<String, Object>> casts = new ArrayList<>(), completed = new ArrayList<>(), discoveries = new ArrayList<>();
        final Map<String, Map<String, Object>> checkpoints = new LinkedHashMap<>();
        MonarchQualificationFixture.Scope qualification;
        Consumer<EntityJoinLevelEvent> originalObserver;
        Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> boundaryIncomingObserver;
        Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> boundaryDamageObserver;
        UUID boundaryTarget;
        int boundaryIncoming, boundaryCanceled, boundaryPosts;
        float boundaryLastAmount;
        double boundaryActualDamage;
        long objectiveDeadline = -1;
        UUID startingFragment, attunement, consumption, currentAttempt, firstCore;
        Stage authorityStage = Stage.PARTIAL;
        int expedition = 1, poseSearches, navigationMoves;
        long lastDomainPayment = Long.MIN_VALUE, trialStarted = -1, trialLocalStarted = -1, lastPoseSearch = Long.MIN_VALUE;
        boolean returned, requestedReturn, verifiedRound, finalEvidence, subclassClosed;
        // Passive, bounded native return observations. They never create, remove,
        // retag or select a portal and cannot substitute for the actual return.
        int returnPortalJoins;
        boolean returnSnapshotLogged;
        String waiting = "native admission";
        Vec3 groundedAttackPosition;
        record Evasion(Vec3 start, Vec3 end, float yaw, LivingEntity threat) {}
        Fixture(GameTestHelper helper) {
            super(helper); originalPolicy = PowerPolicyServer.policy(server);
            originalAuthoritySettings = PowerPolicyServer.authorityLedger(server).settings();
        }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-monarch-authority-expedition"; }
        @Override Path evidenceFile() { return EVIDENCE; }
        @Override boolean firstCoreExpected() { return expedition == 1; }
        @Override int expectedDepositCount() { return expedition; }
        @Override boolean expectedInstanceInventory() {
            if (expedition == 1) return super.expectedInstanceInventory();
            var saved = DungeonInstanceSavedData.get(server).listInstances();
            // The native return owner may prune its completed first instance; its deposit remains durable.
            return saved.stream().anyMatch(i -> i == instance) && saved.stream().allMatch(i -> i == instance
                    || instances.getFirst().equals(i.id()) && i.completed()) && saved.size() <= 2;
        }

        @Override void beforeEntry() {
            helper.assertTrue(PowerPolicyServer.authorityHealthy(server)
                            && PowerPolicyServer.authorityLedger(server).fragments().isEmpty()
                            && PowerPolicyServer.authorityLedger(server).attempts().isEmpty(),
                    "The isolated run begins with no Authority history; it never resets a consumed world owner");
            var families = new LinkedHashMap<>(originalPolicy.families()); var old = families.get(FAMILY);
            families.put(FAMILY, new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, old.rarity(), old.playerWeight(),
                    old.npcWeight(), true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
            policy(new PowerPolicy(families, originalPolicy.playerPools(), originalPolicy.npcPools(), originalPolicy.npcMastery(),
                    originalPolicy.playerStart(), new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
            PowerProfiles.assignForTest(hunter.player, PowerFamily.fromId(FAMILY).orElseThrow());
            var portfolio = PowerProgression.get(hunter.player).orElseThrow(); var family = portfolio.families().get(FAMILY);
            helper.assertTrue(PowerProgression.updatePlayer(hunter.player, portfolio.revision(), portfolio.progress(FAMILY,
                            family.preserveLegacy(PowerMastery.TRANSCENDENT, family.legacyAbilities()))),
                    "Earned Transcendent is explicit prerequisite setup, never claimed as this trial's reward");
            qualification = MonarchQualificationFixture.prepare(hunter.player, MonarchTechniques.VOID_DOMAIN);
            policy(PowerPolicyServer.policy(server).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
            PowerProfiles.ensureAwakening(hunter.player);
            hunter.state().Mana = HunterMana.maximum(hunter.player); hunter.state().MP = hunter.state().Mana;
            hunter.state().syncPlayerVariables(hunter.player);
            helper.assertTrue(HunterMana.current(hunter.player) > 0 && !HunterMana.isFree(hunter.player),
                    "A single initial native mana pool funds all later spells, with only ordinary native regeneration");
            var issued = AuthorityFragmentFixture.issue(helper, hunter.player, "void"); startingFragment = issued.id();
            String result = MonarchAuthorityTrials.attune(hunter.player);
            var ledger = PowerPolicyServer.authorityLedger(server); var progress = ledger.progress(holder(), "void").orElseThrow();
            var attempt = ledger.attempts().get(progress.attunement()); attunement = attempt.id(); consumption = attempt.consumedBy();
            helper.assertTrue(progress.stage() == Stage.ATTUNED && progress.fragment().equals(startingFragment)
                            && ledger.fragments().get(startingFragment).consumed() && copies(startingFragment) == 0
                            && ledger.transactions().get(consumption).status() == AuthorityLedger.TxStatus.COMMITTED
                            && MonarchAuthorityProof.qualified(ledger, holder(), "void", Stage.ATTUNED),
                    "Production attunement consumes the one original physical prerequisite and saves its native receipt: " + result);
            checkpointPlayer("attuned-player.dat");
            var settings = ledger.settings();
            updateSettings(new AuthoritySettings(settings.npcFragmentOwnership(), settings.npcTrading(), settings.npcPartial(),
                    settings.npcComplete(), 1_000_000, settings.npcAccess()));
            // The prerequisite item moved the old sword to another native slot; no spell has run yet.
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        }
        void policy(PowerPolicy next) {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), next);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(next), "The explicit disposable policy is applied through its original owner");
        }
        void updateSettings(AuthoritySettings settings) {
            long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
            helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.withSettings(settings)),
                    "The disclosed discovery odds are saved by the original Authority owner");
        }
        PowerHolder holder() { return PowerHolder.player(hunter.player.getUUID()); }
        AuthorityLedger.Attempt attempt() { return PowerPolicyServer.authorityLedger(server).attempts().get(currentAttempt); }
        int copies(UUID fragment) {
            int total = 0;
            for (int slot = 0; slot < hunter.player.getInventory().getContainerSize(); slot++)
                total += AuthorityFragmentCustody.stackCopies(hunter.player.getInventory().getItem(slot), fragment);
            return total;
        }
        @Override void observe() {
            super.observe();
            originalObserver = event -> {
                if (event.getLevel() != dungeon) return;
                if (event.getEntity() instanceof Portal12Entity portal) {
                    observeReturnPortalJoin(portal);
                    return;
                }
                if (!(event.getEntity() instanceof DungeonMobEntity body)) return;
                boolean original = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(DungeonMobLevelAdapter.class.getName()) && frame.getMethodName().equals("spawnExact")));
                if (original) {
                    helper.assertTrue(nativeOriginals.size() < 512, "The passive native-spawn observation remains bounded");
                    nativeOriginals.add(body);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, originalObserver);
            boundaryIncomingObserver = event -> {
                if (hunter == null || boundaryTarget == null || !boundaryTarget.equals(event.getEntity().getUUID())
                        || event.getSource().getEntity() != hunter.player) return;
                boundaryIncoming++; if (event.isCanceled()) boundaryCanceled++;
                boundaryLastAmount = event.getAmount();
            };
            boundaryDamageObserver = event -> {
                if (hunter == null || boundaryTarget == null || !boundaryTarget.equals(event.getEntity().getUUID())
                        || event.getSource().getEntity() != hunter.player) return;
                boundaryPosts++; boundaryActualDamage += event.getNewDamage();
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true,
                    net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, boundaryIncomingObserver);
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class, boundaryDamageObserver);
        }
        @Override boolean readyForBoss() {
            if (!instances.contains(instance.id())) {
                helper.assertTrue(instances.size() == expedition - 1, "Each later stage has exactly one new original native admission");
                instances.add(instance.id()); originalInstances.add(instance);
            }
            return true;
        }
        @Override boolean tick() throws Exception {
            hunter.acknowledgeNativeKeepAlives();
            hunter.acknowledgeNativeTeleports();
            // A real client follows a teleport ACK with an ordinary position
            // response. ACK alone clears travel protection but never updates
            // ChunkMap's player-distance owner. The original connection has
            // already ticked before GameTestTicker, so this reports its current
            // position without bypassing vanilla's movement validation.
            hunter.player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                    hunter.player.getX(), hunter.player.getY(), hunter.player.getZ(),
                    hunter.player.getYRot(), hunter.player.getXRot(), hunter.player.onGround()));
            helper.assertTrue(hunter.player.getLastSectionPos().equals(net.minecraft.core.SectionPos.of(hunter.player)),
                    "The original accepted position packet updates native player chunk tracking after travel");
            if (returned) {
                hunter.acknowledgeNativeKeepAlives();
                helper.assertTrue(home.getGameTime() - stageTick < 600, "The actual native return and original gate cleanup finish: " + status());
                if (hunter.player.serverLevel() != home || hunter.player.getPersistentData().hasUUID("hs_active_gate")) return false;
                helper.assertTrue(MonarchAuthorityTrials.partialQualified(hunter.player)
                                && (expedition == 1 || MonarchAuthorityTrials.completeQualified(hunter.player)),
                        "Actual native world return retains completed proof without preserving a live expedition session");
                if (expedition == 2) {
                    writeJourneyEvidence(); finalEvidence = true; return true;
                }
                if (home.getEntity(gate.getUUID()) != null) return false;
                openSecond(); return false;
            }
            return super.tick();
        }

        @Override void acknowledgeTravel() {
            // This journey also observes paid spatial casts between ordinary
            // fixture moves. Keep a single packet-driven acknowledgement owner:
            // vanilla rejects a second acknowledgement of the current ID after
            // it has cleared the pending destination, even for a valid teleport.
            hunter.acknowledgeNativeTeleports();
            helper.assertTrue(!hunter.player.isChangingDimension(),
                    "Actual issued teleport packets release native dimension-transition immunity exactly once");
        }

        @Override void fight(long now) throws Exception {
            if (!ordinaryMeleeRefused) { fightFromGround(now); return; }
            if (currentAttempt == null) {
                waiting = "safe native evasion geometry before admission";
                if (now == lastPoseSearch) return;
                lastPoseSearch = now;
                var pose = evasion(null); if (pose == null) return;
                navigate(pose.start());
                String started = MonarchAuthorityTrials.begin(hunter.player, authorityStage);
                var candidates = PowerPolicyServer.authorityLedger(server).attempts().values().stream()
                        .filter(a -> a.holder().equals(holder()) && a.monarch().equals("void") && a.stage() == authorityStage
                                && a.status() == AuthorityLedger.AttemptStatus.ACTIVE).toList();
                helper.assertTrue(candidates.size() == 1 && MonarchAuthorityTrials.observing(hunter.player),
                        "The production adapter admits one real original-body expedition: " + started);
                currentAttempt = candidates.getFirst().id(); trialStarted = now; trialLocalStarted = dungeon.getGameTime();
                helper.assertTrue(candidates.getFirst().facts().size() == 1
                                && MonarchAuthorityProof.headerFact(candidates.getFirst()).encounter().equals(instance.id()),
                        "Admission creates only its original-instance header; all objectives remain unearned");
                return; // The first real payment must occur strictly after admission on a later native tick.
            }
            helper.assertTrue(attempt().status() == AuthorityLedger.AttemptStatus.ACTIVE
                            && MonarchAuthorityTrials.observing(hunter.player) && now > trialStarted,
                    "The same live original body retains an unbroken, current-policy trial: " + status());
            var next = MonarchAuthorityProof.next(attempt()).orElse(null);
            if (next != null) {
                waiting = next.name();
                objectiveDeadline = MonarchAuthorityProof.lastProvenActivity(attempt()) +
                        (next.equals(MonarchAuthorityProof.goals("void", authorityStage).getFirst())
                                ? MonarchAuthorityProof.MAX_IDLE_TICKS : next.maximumGap());
                helper.assertTrue(now <= objectiveDeadline,
                        "The original authored objective deadline cannot be repaired by more payments or an idle loop: " + status());
                if (next.ability().equals(MonarchAuthorityProof.VOID_EVASION)) {
                    if (AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", next.ability())) return;
                    UUID excluded = next.targetReference() < 0 ? null : goalFact(next.targetReference()).target();
                    var pose = evasion(excluded); if (pose == null) return;
                    navigate(pose.start()); hunter.player.setYRot(pose.yaw()); hunter.player.setXRot(0);
                    Vec3 before = hunter.player.position(); paid(next.ability());
                    hunter.acknowledgeNativeTeleports();
                    helper.assertTrue(before.distanceTo(hunter.player.position()) >= 4
                                    && nativeTarget(pose.threat()) && goalFact(next.name()) != null,
                            "Actual native Folded Refuge moves at least four blocks and records its paid original hostile relationship");
                } else {
                    var targetId = goalFact(next.targetReference()).target();
                    var entity = dungeon.getEntity(targetId);
                    helper.assertTrue(entity instanceof LivingEntity && nativeTarget((LivingEntity) entity),
                            "The boundary objective follows the same actual original tracked enemy, without a replacement body");
                    if (!targetId.equals(boundaryTarget)) {
                        boundaryTarget = targetId; boundaryIncoming = boundaryCanceled = boundaryPosts = 0;
                        boundaryLastAmount = 0; boundaryActualDamage = 0;
                    }
                    var target = (LivingEntity) entity; Vec3 standing = near(target);
                    if (standing == null) return;
                    navigate(standing);
                    if (!AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", next.ability())) {
                        paid(next.ability());
                        LogUtils.getLogger().info("HG_AUTHORITY_BOUNDARY_PAYMENT {}", boundaryDiagnostic());
                    }
                    // The existing field pulses during ordinary native ticks; no outcome callback is invoked here.
                }
                return;
            }
            helper.assertTrue(MonarchAuthorityProof.readyForBoss(attempt()), "Every authored ordered objective is complete before the terminal battle");
            if (now - lastDomainPayment <= PowerCatalog.get().abilities().get(MonarchTechniques.VOID_DOMAIN).steps().getFirst().integer("duration_ticks", 200)) {
                waiting = "original paid field lifetime"; return;
            }
            // A long native cinematic/combat must still contain actual paid Void work; ordinary waiting earns nothing.
            if (now - MonarchAuthorityProof.lastProvenActivity(attempt()) >= 600
                    && !AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", MonarchAuthorityProof.VOID_EVASION)) {
                var pose = evasion(null);
                if (pose != null) {
                    navigate(pose.start()); hunter.player.setYRot(pose.yaw()); hunter.player.setXRot(0);
                    paid(MonarchAuthorityProof.VOID_EVASION); hunter.acknowledgeNativeTeleports(); return;
                }
            }
            waiting = "original native boss melee"; fightFromGround(now);
        }

        /** The base fixture approaches at the boss's exact Y, which can be airborne.
         * An ordinary registered survival client must stand on a real floor instead.
         * Wait for a reachable grounded attack window; never disable floating checks,
         * modify a mob, supply a hit, or extend the original combat bound. */
        void fightFromGround(long now) throws Exception {
            helper.assertTrue(now - stageTick < 8000 && attacks < 400,
                    "Real native attacks must defeat the untouched finite boss: " + status());
            helper.assertTrue(lair.bounds().contains(boss.blockPosition()) && encounter.trackedMobs().contains(boss.getUUID()),
                    "The original boss remains inside its generated lair and native encounter");
            if (lastAttack != Long.MIN_VALUE && now - lastAttack < 20) return;
            groundedAttackPosition = groundedApproach();
            if (groundedAttackPosition == null) {
                waiting = "native boss reachable grounded melee window";
                return;
            }
            try { super.fight(now); }
            finally { groundedAttackPosition = null; }
        }

        Vec3 groundedApproach() {
            var box = boss.getBoundingBox();
            double reach = hunter.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            // Native block-level footing, not the possibly fractional airborne boss Y.
            for (int dy : new int[]{0, -1, 1, -2, 2, -3, 3}) {
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    Vec3 point = new Vec3(boss.getX() + Math.cos(angle) * 2.2,
                            boss.blockPosition().getY() + dy, boss.getZ() + Math.sin(angle) * 2.2);
                    if (!lair.bounds().contains(BlockPos.containing(point))
                            || !PowerTargets.standable(hunter.player, point) || !sight(point, boss)) continue;
                    Vec3 eye = point.add(0, hunter.player.getEyeHeight(), 0);
                    Vec3 nearest = new Vec3(Math.max(box.minX, Math.min(box.maxX, eye.x)),
                            Math.max(box.minY, Math.min(box.maxY, eye.y)),
                            Math.max(box.minZ, Math.min(box.maxZ, eye.z)));
                    if (eye.distanceToSqr(nearest) < reach * reach) return point;
                }
            }
            return null;
        }

        @Override Vec3 attackPosition() {
            helper.assertTrue(groundedAttackPosition != null
                            && PowerTargets.standable(hunter.player, groundedAttackPosition),
                    "The original native melee entrant has real loaded solid footing before each attack");
            return groundedAttackPosition;
        }
        AuthorityLedger.Fact goalFact(int index) { return goalFact(MonarchAuthorityProof.goals("void", authorityStage).get(index).name()); }
        AuthorityLedger.Fact goalFact(String name) {
            var goal = MonarchAuthorityProof.goals("void", authorityStage).stream().filter(g -> g.name().equals(name)).findFirst().orElseThrow();
            String objective = MonarchAuthorityProof.objective("void", authorityStage, goal);
            return attempt().facts().values().stream().filter(f -> f.objective().equals(objective)).findFirst().orElse(null);
        }
        void paid(String ability) {
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", ability), "Every spell waits for its original native cooldown");
            double before = HunterMana.current(hunter.player); int count = payments.size(); Vec3 position = hunter.player.position();
            try (var subscription = NativeCastCommits.observe(hunter.player, 1, payments::add).orElseThrow()) {
                HunterAbilityRegistry.cast(hunter.player, PowerAbilities.byId(ability).name());
            }
            helper.assertTrue(payments.size() == count + 1 && payments.getLast().abilityId().equals(ability)
                            && payments.getLast().holder().equals(holder()) && payments.getLast().paidAmount() > 0
                            && payments.getLast().paymentKind() == NativeCastCommits.PaymentKind.PLAYER_MANA
                            && !payments.getLast().borrowed() && HunterMana.current(hunter.player) < before
                            && AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", ability),
                    "The real native registry commits exactly one original mana payment and cooldown for " + ability);
            var receipt = payments.getLast();
            helper.assertTrue(receipt.tick() > trialLocalStarted && receipt.level() == dungeon,
                    "This actual native payment belongs to the admitted current expedition and follows its start");
            if (ability.equals(MonarchTechniques.VOID_DOMAIN)) lastDomainPayment = home.getGameTime();
            var row = new LinkedHashMap<String, Object>();
            row.put("expedition", expedition); row.put("ability", ability); row.put("native_cast", receipt.eventId().toString());
            row.put("native_tick", receipt.tick()); row.put("world_tick", home.getGameTime()); row.put("mana_before", before);
            row.put("mana_after", HunterMana.current(hunter.player)); row.put("paid", receipt.paidAmount());
            row.put("actual_movement", position.distanceTo(hunter.player.position())); row.put("holder", receipt.holder().key());
            row.put("dimension", receipt.level().dimension().location().toString()); row.put("borrowed", receipt.borrowed());
            row.put("payment_kind", receipt.paymentKind().name()); casts.add(row);
        }

        boolean nativeTarget(LivingEntity target) {
            if (target == null || !nativeOriginals.contains(target) || target.level() != dungeon || !target.isAlive() || target.isRemoved()
                    || !NativeHunterAccess.isValidTarget(hunter.player, target)) return false;
            var tag = target.getPersistentData();
            if (!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                    || !tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG).equals(instance.id().toString())) return false;
            var owner = instance.encounter(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)).orElse(null);
            return owner != null && owner.activated() && !owner.completed() && owner.trackedMobs().contains(target.getUUID())
                    && owner.markers().stream().anyMatch(m -> m.id().equals(tag.getString(DungeonMobLevelAdapter.MARKER_TAG)))
                    && instance.rooms().stream().anyMatch(r -> r.bounds().contains(target.blockPosition()));
        }
        List<LivingEntity> targets(UUID excluded) {
            return nativeOriginals.stream().filter(this::nativeTarget).filter(t -> excluded == null || !excluded.equals(t.getUUID()))
                    .sorted(java.util.Comparator.<LivingEntity>comparingInt(t -> t == boss ? 1 : 0)
                            .thenComparingDouble(hunter.player::distanceToSqr)).limit(16).toList();
        }
        boolean inside(Vec3 point) { return instance.rooms().stream().anyMatch(room -> room.bounds().contains(BlockPos.containing(point))); }
        boolean sight(Vec3 feet, LivingEntity target) {
            Vec3 eye = feet.add(0, hunter.player.getEyeHeight(), 0), end = target.getEyePosition();
            return PowerCombat.blockedEnd(dungeon, hunter.player, eye, end).distanceToSqr(end) < .00001;
        }
        LivingEntity nearest(Vec3 feet) {
            AABB bounds = hunter.player.getBoundingBox().move(feet.subtract(hunter.player.position())).inflate(24);
            return dungeon.getEntitiesOfClass(LivingEntity.class, bounds, t -> NativeHunterAccess.isValidTarget(hunter.player, t)
                            && t.position().distanceToSqr(feet) <= 24 * 24 && sight(feet, t)).stream()
                    .min(java.util.Comparator.comparingDouble(t -> t.position().distanceToSqr(feet))).orElse(null);
        }
        Evasion evasion(UUID excluded) {
            poseSearches++;
            // A finite read-only search over real floor/collision shapes. It never moves a hostile or edits terrain.
            int probes = 0;
            for (var threat : targets(excluded)) {
                for (int y : new int[]{0, -1, 1, -2, 2}) for (int endDirection = 0; endDirection < 8; endDirection++) {
                    double angle = endDirection * Math.PI / 4;
                    Vec3 finish = new Vec3(threat.getX() + Math.cos(angle) * 3.5,
                            threat.blockPosition().getY() + y, threat.getZ() + Math.sin(angle) * 3.5);
                    if (!inside(finish) || !PowerTargets.standable(hunter.player, finish) || !sight(finish, threat)) continue;
                    for (int facing = 0; facing < 8; facing++) {
                        if (++probes > 512) return null;
                        double radians = facing * Math.PI / 4; Vec3 direction = new Vec3(Math.cos(radians), 0, Math.sin(radians));
                        Vec3 start = finish.subtract(direction.scale(9.6));
                        if (!inside(start) || !PowerTargets.standable(hunter.player, start)) continue;
                        Vec3 eye = start.add(0, hunter.player.getEyeHeight(), 0);
                        Vec3 clipped = PowerCombat.blockedEnd(dungeon, hunter.player, eye, eye.add(direction.scale(10)));
                        double distance = Math.min(10, eye.distanceTo(clipped) - .4);
                        Vec3 actual = start.add(direction.scale(distance));
                        if (distance < 4 || !inside(actual) || !PowerTargets.standable(hunter.player, actual)
                                || actual.distanceToSqr(threat.position()) > 36 || nearest(actual) != threat) continue;
                        return new Evasion(start, actual, (float) Math.toDegrees(Math.atan2(-direction.x, direction.z)), threat);
                    }
                }
            }
            return null;
        }
        Vec3 near(LivingEntity target) {
            if (hunter.player.distanceToSqr(target) <= 36 && inside(hunter.player.position())
                    && PowerTargets.standable(hunter.player, hunter.player.position()) && hunter.player.hasLineOfSight(target)
                    && nearest(hunter.player.position()) == target) return hunter.player.position();
            for (int y : new int[]{0, -1, 1, -2, 2}) for (int angle = 0; angle < 16; angle++) {
                double radians = angle * Math.PI / 8;
                Vec3 feet = new Vec3(target.getX() + Math.cos(radians) * 3.5,
                        target.blockPosition().getY() + y, target.getZ() + Math.sin(radians) * 3.5);
                if (inside(feet) && feet.distanceToSqr(target.position()) <= 36 && PowerTargets.standable(hunter.player, feet)
                        && sight(feet, target) && nearest(feet) == target) return feet;
            }
            return null;
        }
        void navigate(Vec3 position) throws Exception {
            helper.assertTrue(inside(position) && PowerTargets.standable(hunter.player, position),
                    "Explicit player navigation uses only loaded native room footing, never terrain edits or a hostile displacement");
            if (hunter.player.position().distanceToSqr(position) > .01) { move(position); navigationMoves++; }
        }

        @Override void verifyDeathAndDrops() {
            if (expedition == 1) {
                super.verifyDeathAndDrops(); firstCore = UniqueAegisLedger.get(server).discovery().orElseThrow().identity();
            } else {
                helper.assertTrue(nativeHits > 0 && attacks > 0 && damage > 0 && realDeaths == 1 && realDrops == 1
                                && observedDeath != null && observedDrops != null && !observedDeath.isCanceled() && !observedDrops.isCanceled()
                                && boss.isDeadOrDying() && originalNativeBosses.contains(boss)
                                && dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                        "The distinct second untouched native boss dies to actual attributed native melee");
                var unique = UniqueAegisLedger.get(server).discovery().orElseThrow();
                helper.assertTrue(unique.identity().equals(firstCore) && unique.instance().equals(instances.getFirst())
                                && !UniqueAegisLedger.get(server).issued()
                                && originalDrops.stream().noneMatch(d -> d.getItem().is(com.huntersandgates.equipment.ArtifactContent.AEGIS_CORE.get())),
                        "The second victory preserves the original unique core and cannot issue another");
                var crystal = ExceptionalCrystalLedger.get(server).receipt(instance.id()).orElseThrow();
                var treasure = ExceptionalTreasureLedger.get(server).receipt(instance.id()).orElseThrow();
                helper.assertTrue(ExceptionalCrystalLedger.get(server).size() == 2 && ExceptionalTreasureLedger.get(server).size() == 2
                                && crystal.finder().equals(finder()) && treasure.finder().equals(finder())
                                && crystal.seed() == instance.seed() && treasure.seed() == instance.seed()
                                && crystal.encounter().equals(encounter.key()) && treasure.encounter().equals(encounter.key())
                                && crystal.marker().equals(marker.id()) && treasure.marker().equals(marker.id()),
                        "The second native encounter independently records its actual exceptional rolls without changing the first");
            }
            allDrops.addAll(originalDrops);
            var ledger = PowerPolicyServer.authorityLedger(server); var earned = ledger.attempts().get(currentAttempt);
            helper.assertTrue(earned != null && earned.status() == AuthorityLedger.AttemptStatus.COMPLETED
                            && earned.fragment().equals(startingFragment) && earned.consumedBy().equals(consumption)
                            && MonarchAuthorityProof.qualified(ledger, holder(), "void", authorityStage)
                            && !MonarchAuthorityTrials.observing(hunter.player) && MonarchAuthorityTrials.partialQualified(hunter.player)
                            && (authorityStage == Stage.PARTIAL ? !MonarchAuthorityTrials.completeQualified(hunter.player)
                                : MonarchAuthorityTrials.completeQualified(hunter.player)),
                    "The original opaque native boss death/drop receipt completes exactly this authored paid expedition: " + status());
            var terminal = earned.facts().values().stream().filter(f -> f.objective().equals(MonarchAuthorityProof.terminal("void", authorityStage))).findFirst().orElseThrow();
            helper.assertTrue(terminal.target().equals(boss.getUUID()) && terminal.encounter().equals(instance.id())
                            && terminal.nativeCast() == null && earned.endedAt() == terminal.tick(),
                    "Terminal proof names the actually dead original native boss, not a synthetic cast or trial completion marker");
            var facts = new ArrayList<Map<String, Object>>();
            for (var fact : earned.facts().values()) {
                var row = new LinkedHashMap<String, Object>(); row.put("event", fact.event().toString()); row.put("objective", fact.objective());
                row.put("encounter", fact.encounter().toString()); row.put("target", fact.target() == null ? null : fact.target().toString());
                row.put("native_cast", fact.nativeCast() == null ? null : fact.nativeCast().toString()); row.put("tick", fact.tick()); facts.add(row);
            }
            var row = new LinkedHashMap<String, Object>(); row.put("stage", authorityStage.name()); row.put("attempt", currentAttempt.toString());
            row.put("instance", instance.id().toString()); row.put("gate", gate.getStringUUID()); row.put("boss", boss.getStringUUID());
            row.put("seed", instance.seed()); row.put("dungeon", instance.dungeonId().toString());
            row.put("dimension", instance.dimension().location().toString()); row.put("encounter", encounter.key()); row.put("marker", marker.id());
            row.put("boss_original_health", initialBossHealth); row.put("boss_original_max_health", initialBossMaxHealth);
            row.put("boss_ai_and_health_unmodified", true); row.put("native_hits", nativeHits); row.put("native_melee_damage", damage);
            row.put("native_deaths", realDeaths); row.put("native_drops", realDrops); row.put("native_ticks", earned.endedAt() - earned.startedAt());
            row.put("started_at", earned.startedAt()); row.put("ended_at", earned.endedAt()); row.put("native_started_at", trialLocalStarted);
            row.put("native_player_attacks", attacks); row.put("native_solo_power", soloPower); row.put("native_solo_requirement", soloRequirement);
            row.put("facts", facts); completed.add(row);
            verifyDiscoveredOriginal(); verifiedRound = true;
            LogUtils.getLogger().info("HG_AUTHORITY_NATIVE_EXPEDITION stage={} instance={} attempt={} boss={} payments={} facts={}",
                    authorityStage, instance.id(), currentAttempt, boss.getUUID(), payments.size(), earned.facts().size());
        }
        void verifyDiscoveredOriginal() {
            var ledger = PowerPolicyServer.authorityLedger(server); var event = AuthorityFragmentRules.event(instance.id());
            var discovered = ledger.discoveries().get(event);
            helper.assertTrue(discovered != null && discovered.fragment() != null && discovered.transaction() != null
                            && discovered.provenance().source().equals("native_absolute_being_boss_v1")
                            && discovered.provenance().encounter().equals(instance.id())
                            && discovered.provenance().dimension().equals(dungeon.dimension().location().toString()),
                    "The actual native original death/drop pair discovers one new Fragment at explicitly configured 1,000,000 ppm");
            var fragment = ledger.fragments().get(discovered.fragment()); var transaction = ledger.transactions().get(discovered.transaction());
            helper.assertTrue(fragment.available() && fragment.revision() == 1 && !fragment.id().equals(startingFragment)
                            && fragment.monarch().equals(AuthorityFragmentRules.monarch(instance.seed(), instance.id()))
                            && fragment.custody().holder().filter(holder()::equals).isPresent() && copies(fragment.id()) == 1
                            && AuthorityFragmentCustody.authentic(server, fragment, true)
                            && transaction.kind() == AuthorityLedger.TxKind.ISSUE && transaction.status() == AuthorityLedger.TxStatus.COMMITTED
                            && transaction.nativeReceipt() != null,
                    "The authentic new random-identity Fragment reaches the original player's actual inventory with one committed native custody receipt");
            discoveries.add(Map.of("instance", instance.id().toString(), "fragment", fragment.id().toString(), "monarch", fragment.monarch(),
                    "native_transaction", transaction.id().toString(), "native_receipt", transaction.nativeReceipt().toString(),
                    "configured_chance_per_million", 1_000_000, "default_rarity_test", false));
            verifyDiscoveryResearch(event, fragment);
            checkpointPlayer(authorityStage == Stage.PARTIAL ? "partial-player.dat" : "complete-player.dat");
        }

        /** Qualify the real command and civic save boundary using the original
         * boss-issued item above, not the synthetic starting Fragment. */
        private void verifyDiscoveryResearch(UUID event, AuthorityLedger.Fragment fragment) {
            var state = civic.state;
            var player = hunter.player;
            var subject = player.getUUID();
            var original = state.registration(subject);
            helper.assertTrue(original != null && original.player() && !original.concealed()
                            && original.status() == com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,
                    "The controlled entrant retains its original public Association registration");
            var ledger = PowerPolicyServer.authorityLedger(server);
            helper.assertTrue(ledger.knownDiscoveries(holder()).stream().anyMatch(known ->
                            known.event().equals(event) && known.monarch().equals(fragment.monarch())
                                    && known.discoveredAt() == fragment.provenance().tick()),
                    "The actual committed original boss discovery appears in the private research projection");
            long discoveriesBefore = original.discoveries();
            int newsBefore = state.news().size();
            long powerRevision = PowerPolicyServer.revision(server);
            var dispatcher = server.getCommands().getDispatcher();
            var source = player.createCommandSourceStack();
            String command = "huntermonarch authority research disclose ";
            try {
                helper.assertTrue(dispatcher.execute("huntermonarch authority research", source) == 1
                                && state.registration(subject).discoveries() == discoveriesBefore
                                && state.news().size() == newsBefore,
                        "Reading the original private research command does not publish or award a discovery");
                UUID unknown = UUID.randomUUID();
                helper.assertTrue(!ledger.discoveries().containsKey(unknown)
                                && dispatcher.execute(command + unknown, source) == 0,
                        "A supplied unknown discovery UUID cannot create a public report");
                helper.assertTrue(state.conceal(subject, true), "Explicit fixture privacy control is enabled");
                try {
                    helper.assertTrue(dispatcher.execute(command + event, source) == 0
                                    && state.registration(subject).discoveries() == discoveriesBefore
                                    && state.news().size() == newsBefore,
                            "Even a real original discovery is not publishable under the concealed civic policy");
                } finally {
                    state.conceal(subject, false);
                }
                helper.assertTrue(dispatcher.execute(command + event, source) == 1
                                && state.registration(subject).discoveries() == discoveriesBefore + 1
                                && state.news().size() == newsBefore + 1,
                        "Explicit opt-in through the actual player command publishes exactly one civic discovery");
                var news = state.news().getLast();
                helper.assertTrue(news.topic() == com.huntersandgates.society.civic.CivicState.Topic.DISCOVERY
                                && news.subject().equals(subject) && news.verified() && !news.anonymous()
                                && news.detail().equals("Disclosed a verified Authority Fragment discovery.")
                                && !news.id().equals(event) && !news.id().equals(fragment.id()),
                        "The actual public headline carries the verified generic discovery, not private fragment identity or power");
                helper.assertTrue(dispatcher.execute(command + event, source) == 0
                                && state.registration(subject).discoveries() == discoveriesBefore + 1
                                && state.news().size() == newsBefore + 1
                                && PowerPolicyServer.revision(server) == powerRevision
                                && copies(fragment.id()) == 1 && AuthorityFragmentCustody.authentic(server, fragment, true),
                        "Repeated reporting cannot grant extra research, change Authority ownership or debit the physical item");
                // Round-trip the original native Society serialization through
                // its actual loader without replacing the live owner or advancing clocks.
                var saved = civic.data.save(new CompoundTag(), server.registryAccess());
                var load = civic.data.getClass().getDeclaredMethod("load", CompoundTag.class,
                        net.minecraft.core.HolderLookup.Provider.class);
                load.setAccessible(true);
                var restored = (com.huntersandgates.society.SocietyServicesCarrier) load.invoke(null, saved, server.registryAccess());
                helper.assertTrue(restored.hg$getQuarantinedServices() == null && restored.hg$getServices() != null,
                        "The native Society loader accepts the original schema-4 discovery extension");
                var recovered = restored.hg$getServices().civic();
                helper.assertTrue(recovered.registration(subject).discoveries() == discoveriesBefore + 1
                                && recovered.news().getLast().equals(news)
                                && recovered.toJson().equals(state.toJson()),
                        "Public news, discovery count and permanent disclosure receipt survive the actual native save/load codec");
                LogUtils.getLogger().info("HG_AUTHORITY_DISCOVERY_RESEARCH stage={} instance={} event={} publicEvent={} nativeSaveRoundTrip=true optIn=true replayRefused=true",
                        authorityStage, instance.id(), event, news.id());
            } catch (ReflectiveOperationException | com.mojang.brigadier.exceptions.CommandSyntaxException failure) {
                throw new IllegalStateException("Native discovery command or Society save/load verification failed", failure);
            }
        }

        void checkpointPlayer(String name) {
            helper.assertTrue(AuthorityNativeCheckpoint.player(hunter.player),
                    "The native player owner saves the actual inventory and custody receipt before the immutable checkpoint");
            checkpoint(name, server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(hunter.player.getStringUUID() + ".dat"));
        }

        void checkpoint(String name, Path original) {
            try {
                var target = Path.of(name); long bytes = Files.size(original);
                helper.assertTrue(Files.isRegularFile(original) && !Files.isSymbolicLink(original) && !Files.exists(target)
                                && bytes > 0 && bytes <= 8L * 1024 * 1024,
                        "Each bounded evidence checkpoint copies an existing native save exactly once");
                var budget = NbtAccounter.create(64L * 1024 * 1024);
                var before = NbtIo.readCompressed(original, budget);
                Files.copy(original, target);
                helper.assertTrue(Files.mismatch(original, target) == -1
                                && before.equals(NbtIo.readCompressed(target, NbtAccounter.create(64L * 1024 * 1024))),
                        "The immutable checkpoint retains the original compressed native bytes and every decoded tag");
                var digest = java.security.MessageDigest.getInstance("SHA-256");
                try (var stream = Files.newInputStream(target)) {
                    byte[] buffer = new byte[65_536]; int count;
                    while ((count = stream.read(buffer)) != -1) digest.update(buffer, 0, count);
                }
                var relative = Path.of("").toAbsolutePath().normalize().relativize(original.toAbsolutePath().normalize()).toString().replace('\\', '/');
                checkpoints.put(name, Map.of("native_path", relative, "bytes", bytes,
                        "sha256", java.util.HexFormat.of().formatHex(digest.digest()), "nbt_accounted_bytes", budget.getUsage()));
            } catch (Exception failure) {
                throw new IllegalStateException("Actual native checkpoint failed: " + name, failure);
            }
        }
        private void observeReturnPortalJoin(Portal12Entity portal) {
            if (returnPortalJoins >= 32) return;
            returnPortalJoins++;
            try {
                var frames = StackWalker.getInstance().walk(stream -> stream
                        .filter(frame -> frame.getClassName().startsWith("net.solocraft.")
                                || frame.getClassName().startsWith("fr.saruki.slrdungeons.")
                                || frame.getClassName().startsWith("com.huntersandgates."))
                        .limit(12).map(frame -> frame.getClassName() + "#" + frame.getMethodName()).toList());
                LogUtils.getLogger().info("HG_AUTHORITY_RETURN_JOIN expedition={} tick={} portal={} nativeInstance={} position={} instanceTag={} dungeonTag={} callers={}",
                        expedition, dungeon.getGameTime(), portal.getUUID(), instance == null ? "unobserved" : instance.id(),
                        portal.position(), portal.getPersistentData().getString("slr_dungeon_instance"),
                        portal.getPersistentData().getString("dungeon_tag"), frames);
            } catch (RuntimeException failure) {
                LogUtils.getLogger().warn("Authority return join observation unavailable", failure);
            }
        }
        private String returnPortalSnapshot(List<Portal12Entity> portals) {
            return "count=" + portals.size() + ", bodies=" + portals.stream().limit(12).map(portal ->
                    portal.getUUID() + "@" + portal.position() + ":alive=" + portal.isAlive()
                            + ":ticks=" + portal.tickCount
                            + ":instance=" + portal.getPersistentData().getString("slr_dungeon_instance")
                            + ":dungeon=" + portal.getPersistentData().getString("dungeon_tag")).toList();
        }
        private List<Portal12Entity> nearbyReturnPortals(BlockPos exitPosition) {
            return exitPosition == null ? List.of() : dungeon.getEntitiesOfClass(Portal12Entity.class,
                    new AABB(exitPosition).inflate(8), portal -> portal.isAlive());
        }
        private void logReturnSnapshot(String beforeReplay, List<Portal12Entity> nearby, List<Portal12Entity> exits) {
            try {
                var current = DungeonInstanceSavedData.get(server).getInstance(instance.id()).orElse(null);
                LogUtils.getLogger().info("HG_AUTHORITY_RETURN_SNAPSHOT expedition={} tick={} instance={} completed={} registeredSame={} registeredCompleted={} exit={} player={} observedJoins={} beforeReplay={} afterReplay={} scoped={}",
                        expedition, dungeon.getGameTime(), instance.id(), instance.completed(), current == instance,
                        current != null && current.completed(), instance.exit().orElse(null), hunter.player.position(),
                        returnPortalJoins, beforeReplay, returnPortalSnapshot(nearby), returnPortalSnapshot(exits));
            } catch (RuntimeException failure) {
                LogUtils.getLogger().warn("Authority return snapshot unavailable", failure);
            }
        }
        @Override boolean afterDrops(long now) throws Exception {
            helper.assertTrue(verifiedRound, "Actual completed Authority was verified before any native return");
            if (now - stageTick < 12) return false;
            String beforeReplay = returnPortalSnapshot(nearbyReturnPortals(instance.exit().orElse(null)));
            // Only replay the exact observed real events after completion. This can never authorize a fresh instance.
            var ledger = PowerPolicyServer.authorityLedger(server); long revision = ledger.revision(); int inventoryCopies = ledger.fragments().values().stream()
                    .filter(f -> f.provenance().source().equals("native_absolute_being_boss_v1")).mapToInt(f -> copies(f.id())).sum();
            NativeAegisDiscovery.beforeDeath(observedDeath); NativeAegisDiscovery.drops(observedDrops);
            MonarchAuthorityTrials.begin(hunter.player, authorityStage);
            helper.assertTrue(PowerPolicyServer.authorityLedger(server) == ledger && ledger.revision() == revision
                            && ledger.fragments().values().stream().filter(f -> f.provenance().source().equals("native_absolute_being_boss_v1"))
                                .mapToInt(f -> copies(f.id())).sum() == inventoryCopies,
                    "Re-delivery of the observed native death/drop and an already-earned trial request cannot reroll, consume or duplicate anything");
            var exitPosition = instance.exit().orElse(null);
            if (exitPosition == null) return false;
            var nearby = nearbyReturnPortals(exitPosition);
            var exits = nearby.stream().filter(portal -> instance.id().toString()
                    .equals(portal.getPersistentData().getString("slr_dungeon_instance"))).toList();
            if (!returnSnapshotLogged || !exits.isEmpty()) {
                logReturnSnapshot(beforeReplay, nearby, exits);
                returnSnapshotLogged = true;
            }
            if (exits.isEmpty()) return false;
            helper.assertTrue(exits.size() == 1 && instance.completed(), "Native boss completion creates its own one scoped return portal"
                    + ": scoped=" + exits.size() + ", completed=" + instance.completed());
            var exit = exits.getFirst(); move(exit.position());
            exit.mobInteract(hunter.player, InteractionHand.MAIN_HAND);
            requestedReturn = true; returned = true; stageTick = now; waiting = "original native return";
            return false;
        }
        void openSecond() throws Exception {
            helper.assertTrue(expedition == 1 && requestedReturn && completed.size() == 1 && discoveries.size() == 1
                            && GateDepositLedger.get(server).receipt(instances.getFirst()).isPresent(),
                    "Only a completed first native expedition and its actual return can precede the fresh Complete expedition");
            PowerCombat.clear(hunter.player); // No live trial remains, and no resource or cooldown is reset.
            for (var ticket : tickets.entrySet()) if (!ticket.getValue()) dungeon.setChunkForced(
                    net.minecraft.world.level.ChunkPos.getX(ticket.getKey()), net.minecraft.world.level.ChunkPos.getZ(ticket.getKey()), false);
            tickets.clear();
            expedition = 2; authorityStage = Stage.COMPLETE; currentAttempt = null; trialStarted = -1;
            boundaryTarget = null; boundaryIncoming = boundaryCanceled = boundaryPosts = 0;
            boundaryLastAmount = 0; boundaryActualDamage = 0; objectiveDeadline = -1;
            lastDomainPayment = Long.MIN_VALUE; returned = requestedReturn = verifiedRound = false;
            returnSnapshotLogged = false;
            instance = null; lair = null; encounter = null; marker = null; boss = null; observedDeath = null; observedDrops = null;
            originalDrops.clear(); nativeHits = attacks = realDeaths = realDrops = attackEvents = canceledAttacks = incomingEvents = canceledIncoming = 0;
            damage = initialBossHealth = initialBossMaxHealth = 0; lastAttack = Long.MIN_VALUE; entryAcknowledged = false;
            var at = civic.fixtureOrigin.offset(1, 0, 0);
            helper.assertTrue(home.getEntitiesOfClass(DatapackGateEntity.class, new AABB(at).inflate(8)).isEmpty(),
                    "The native owner has consumed the original completed entrance before another gate opens");
            helper.assertTrue(GateOpener.openAt(home, at, 0, DUNGEON, DungeonRank.GOD),
                    "The same public native opener creates a genuinely fresh second exceptional gate");
            var gates = home.getEntitiesOfClass(DatapackGateEntity.class, new AABB(at).inflate(8));
            helper.assertTrue(gates.size() == 1, "The second original native gate is unambiguous");
            gate = gates.getFirst(); civic.gates.add(gate); civic.near(hunter.player, gate);
            stage = 0; stageTick = home.getGameTime(); waiting = "second native admission";
        }
        void writeJourneyEvidence() throws Exception {
            helper.assertTrue(completed.size() == 2 && discoveries.size() == 2 && instances.size() == 2
                            && !instances.getFirst().equals(instances.getLast()) && copies(startingFragment) == 0
                            && MonarchAuthorityTrials.completeQualified(hunter.player),
                    "Two distinct real native expeditions complete one original consumed Fragment's Authority chain");
            helper.assertTrue(PowerPolicyServer.checkpointAuthority(server), "Actual completed proof reaches the original world SavedData file");
            var storage = home.getDataStorage(); storage.save(); IOUtilities.waitUntilIOWorkerComplete();
            int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            var saved = PowerPolicySavedData.load(storage.readTagFromDisk(PowerPolicySavedData.NAME, null, version).getCompound("data"), server.registryAccess());
            var deposits = GateDepositLedger.load(storage.readTagFromDisk(GateDepositLedger.NAME, null, version).getCompound("data"), server.registryAccess());
            var current = PowerPolicyServer.authorityLedger(server);
            helper.assertTrue(saved.healthy() && AuthorityLedgerCodec.write(saved.authority()).equals(AuthorityLedgerCodec.write(current))
                            && MonarchAuthorityProof.qualified(saved.authority(), holder(), "void", Stage.COMPLETE)
                            && deposits.healthy() && instances.stream().allMatch(id -> deposits.receipt(id)
                                .filter(r -> r.nativeThreat() == 9 && r.plannedBlocks() == GateDepositPlan.count(9)
                                        && r.dimension().equals(dungeon.dimension().location().toString())).isPresent()),
                    "Readback from the actual compressed native SavedData files retains the completed semantic chain and both original deposit receipts");
            var nativeData = server.getWorldPath(LevelResource.ROOT).resolve("data");
            checkpoint("world-policy.dat", nativeData.resolve(PowerPolicySavedData.NAME + ".dat"));
            checkpoint("gate-deposits.dat", nativeData.resolve(GateDepositLedger.NAME + ".dat"));
            var result = new LinkedHashMap<String, Object>(); result.put("schema", 1); result.put("run", runId.toString());
            result.put("scope", "native_monarch_authority_expeditions"); result.put("test", TEST); result.put("world_directory", runDirectory());
            result.put("holder", holder().key()); result.put("monarch", "void"); result.put("result", "pass");
            result.put("prerequisites", Map.of("earned_transcendent_system_job_change", "explicit_fixture",
                    "starting_fragment", "explicit_fixture_native_physical_issue", "native_divine_blade", "explicit_fixture",
                    "entrant_stats", "explicit_fixture_3000", "entrant_invulnerability", true, "navigation", "explicit_player_only",
                    "difficulty_acceptance", false, "default_rarity_acceptance", false));
            result.put("starting_fragment", startingFragment.toString()); result.put("original_attunement", attunement.toString());
            result.put("original_consumption", consumption.toString()); result.put("starting_fragment_consumed_once", true);
            result.put("stages", completed); result.put("actual_paid_casts", casts); result.put("actual_native_discoveries", discoveries);
            result.put("native_instances_distinct", true); result.put("native_time_unmodified", true);
            result.put("boss_health_ai_protection_unmodified", true); result.put("trial_facts_synthetic", false);
            result.put("world_owner_disk_readback", true); result.put("native_deposit_disk_readback", true);
            result.put("full_server_restart", false); result.put("navigation_moves", navigationMoves); result.put("bounded_pose_searches", poseSearches);
            result.put("native_checkpoints", checkpoints);
            Files.writeString(EVIDENCE, new GsonBuilder().setPrettyPrinting().create().toJson(result));
        }
        @Override String status() {
            return super.status() + " expedition=" + expedition + " authority=" + authorityStage + " waiting=" + waiting
                    + " attempt=" + currentAttempt + " facts=" + (currentAttempt == null || attempt() == null ? 0 : attempt().facts().size())
                    + " paid=" + payments.size() + " poseSearches=" + poseSearches + " deadline=" + objectiveDeadline
                    + " attemptState=" + (currentAttempt == null || attempt() == null ? "none" : attempt().status())
                    + " boundary=" + boundaryDiagnostic();
        }
        String boundaryDiagnostic() {
            if (hunter == null || dungeon == null || boundaryTarget == null) return "none";
            var body = dungeon.getEntity(boundaryTarget);
            if (!(body instanceof LivingEntity target)) return "missing:" + boundaryTarget;
            return BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()) + ":" + target.getUUID()
                    + ",hp=" + target.getHealth() + "/" + target.getMaxHealth() + ",distance=" + hunter.player.distanceTo(target)
                    + ",sight=" + hunter.player.hasLineOfSight(target)
                    + ",selected=" + PowerTargets.hostiles(hunter.player, 8, 8).contains(target)
                    + ",source=" + PowerRuntime.hasPaidMonarchOutcomeSource(hunter.player, MonarchTechniques.VOID_DOMAIN)
                    + ",incoming=" + boundaryIncoming + ",canceled=" + boundaryCanceled + ",lastAmount=" + boundaryLastAmount
                    + ",posts=" + boundaryPosts + ",actual=" + boundaryActualDamage
                    + ",worldTick=" + home.getGameTime() + ",localTick=" + dungeon.getGameTime() + ",playerTick=" + hunter.player.tickCount
                    + ",targetTick=" + target.tickCount + ",targetInvulnerability=" + target.invulnerableTime
                    + ",playerTicking=" + dungeon.isPositionEntityTicking(hunter.player.blockPosition())
                    + ",targetTicking=" + dungeon.isPositionEntityTicking(target.blockPosition())
                    + ",playerSection=" + net.minecraft.core.SectionPos.of(hunter.player)
                    + ",trackedSection=" + hunter.player.getLastSectionPos()
                    + ",targetForced=" + dungeon.getForcedChunks().contains(target.chunkPosition().toLong());
        }
        @Override public void close() {
            if (subclassClosed) return; subclassClosed = true;
            if (originalObserver != null) NeoForge.EVENT_BUS.unregister(originalObserver);
            if (boundaryIncomingObserver != null) NeoForge.EVENT_BUS.unregister(boundaryIncomingObserver);
            if (boundaryDamageObserver != null) NeoForge.EVENT_BUS.unregister(boundaryDamageObserver);
            PvpBatchFixture.cleanupAll(
                    () -> { if (hunter != null) MonarchAuthorityTrials.abandon(hunter.player); },
                    () -> { if (qualification != null) qualification.close(); },
                    () -> { if (PowerPolicyServer.authorityHealthy(server)) updateSettings(originalAuthoritySettings); },
                    () -> policy(originalPolicy),
                    () -> {
                        for (var old : originalInstances) if (old != instance) {
                            for (var encounter : old.encounters()) for (var id : List.copyOf(encounter.trackedMobs())) {
                                Entity body = dungeon.getEntity(id); if (body != null) body.discard();
                            }
                            DungeonInstanceSavedData.get(server).remove(old.id());
                        }
                        for (var drop : allDrops) if (!drop.isRemoved()) drop.discard();
                    }, super::close);
        }
    }
}
