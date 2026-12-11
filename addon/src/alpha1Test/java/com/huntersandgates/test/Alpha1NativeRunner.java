package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestBatchListener;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;

/** Original GameTests in a marked normal Alpha 1 world. This is component evidence only. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class Alpha1NativeRunner {
    private static final String ENABLE = "huntersgates.alpha1Native";
    private static final String SUMMARY = "alpha1-native-summary.json";
    private static final BlockPos ARENA_ORIGIN = new BlockPos(16384, 200, 16384);
    private static final TicketType<ChunkPos> PREPARATION_TICKET = TicketType.create(
            "huntersgates_alpha1_native_preparation", Comparator.comparingLong(ChunkPos::toLong));
    private static final int PREPARATION_COLUMNS_LIMIT = 16;
    private static final int CITY_LIFE_SUPPORT_COLUMNS_LIMIT = 49;
    private static final int PREPARATION_REQUESTS_PER_TICK = 2;
    private static final int PREPARATION_PENDING_LIMIT = 4;
    private static final long PREPARATION_LIMIT_NANOS = TimeUnit.MINUTES.toNanos(6);
    private static final List<Case> CASES = inventory();
    private static final Set<String> RANGER_OBSERVERS = Set.of(
            "rangerclassslipstreamfollowsfreshnativemovementandpaysonce",
            "rangerslipstreamrejectsstaleorforeignnativeintentwithoutpayment");
    private static final Set<String> CITY_LIFE_SUPPORT_CASES = Set.of(
            "playergroceriesusenativeinventorystockandoncedailypaidmedicalcare",
            "staffedequipmentcounterusesonereallocalconsignmentandnativesettlement");
    private static Run active;

    private Alpha1NativeRunner() {}

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean(ENABLE)) return;
        require(active == null, "A native Alpha 1 component run already owns this process");
        active = new Run(event.getServer());
        try { active.start(); }
        catch (Throwable failure) { active.abortSetup(failure); }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (active == null || active.server != event.getServer() || active.finished) return;
        // NeoForge's original MinecraftServer tick advances GameTestTicker. Do not tick it twice.
        try { active.observe(); }
        catch (Throwable failure) { active.abortSetup(failure); }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (active != null && active.server == event.getServer() && !active.finished) {
            active.finished = true;
            active.releasePreparationTickets();
            active.write("incomplete", "Server stopped before every original test and batch finished");
        }
    }

    /** Optional test-only fixture hook. It permits cleanup tracking, never PvP or job-policy changes. */
    public static boolean ownsRangerObservation(GameTestHelper helper) {
        return Boolean.getBoolean(ENABLE) && active != null && !active.finished
                && active.server.isSameThread() && helper.getLevel() == active.level
                && active.infos.containsKey(helper.testInfo) && helper.testInfo.hasStarted() && !helper.testInfo.isDone()
                && RANGER_OBSERVERS.contains(helper.testInfo.getTestName());
    }

    private record Case(String holder, String method) {
        private Case {
            if (!holder.contains(".")) holder = "com.huntersandgates.test." + holder;
        }
    }

    /** This is an explicit reviewed inventory; source additions never silently broaden acceptance. */
    private static List<Case> inventory() {
        var cases = new ArrayList<Case>();
        add(cases, "Alpha1WaystonesGameTests",
                "activatedPhysicalStonesMoveActualSurvivalPlayerWithoutChargingOrGranting",
                "nativeColdDestinationWaitsForOriginalBlockEntityInitializationBeforeConsumption",
                "nativeColdDestinationRemovalStillRefusesBeforeRequirementsConsume",
                "undiscoveredDestinationIsRejectedBeforeCostsAndNeverActivated",
                "nativeGatePendingInstanceAndJobChangeStatesDenyWithoutMutation",
                "portableUnboundCarriedEntitiesAndNativeCombatCannotEscape",
                "forcedProviderTeleportStillChecksNativeTrialAndActualBoundary",
                "blockedNativeArrivalRefusesBeforeRequirementsAreConsumed",
                "enteringTrialDuringAsyncPreparationCancelsBeforeRequirementsConsume",
                "leavingSourceDuringAsyncPreparationCancelsWithoutCharges");
        add(cases, "Alpha1WaystoneHubGameTests",
                "originalNativeBlockEntityReloadRetainsOneUsableHubIdentity",
                "nativeHubIdentityReconcilesWithoutDuplicatesAndSurvivesNativeSerialization",
                "occupiedUnsupportedAndMissingRecordedHubSitesAreNeverReplaced");
        add(cases, "Alpha1ClassesGameTests",
                "ordinaryNativeClassCannotSubstituteForSystemAndTheFirstJobTrial",
                "everyDeferredVesselRejectsSelectionAndBothLowerNativeAssignmentApis",
                "historicalDeferredNativeIdentitiesSurviveActualSaveLoadAndNativeReconciliation",
                "preparedLevelFortyShadowSelectionUsesTheNativeClaimAndKeepsNativeProgression",
                "deferredJudgmentControlsRejectNewEntryWithoutErasingSavedTrialOrRecovery");
        add(cases, "Alpha1SocietyAdvancementGameTests",
                "everyNewNpcMonarchStaysDeferredEvenWhenExistingWorldRulesAllowTheJob",
                "historicalNpcSovereigntyRepairsOnlyItsOwnClaimAndRetainsCanonicalIdentity");
        add(cases, "Alpha1AwakeningGameTests",
                "nativeEvaluatorCommitsOneInitialClassWithoutGrantingSystemOrProgression",
                "nativeEvaluatorRejectsForgedOutOfRangeAndMissingStationActionsAtCommit");
        add(cases, "Alpha1SettlementGameTests",
                "twoLimitedSettlementsRetainRealServiceRoomsAndStableIdentity",
                "completionAndOriginalWaystoneBindingSurviveNativeCodecAndRejectForeignPayloads",
                "activationBindsExistingCityAndRoadOwnersWithoutInventingRailProof",
                "selectedServicesUseOneFiniteTreasuryAndPaidRestockAcrossReopen");
        add(cases, "InfrastructureConstructionGameTests",
                "awakeningHubForecourtKeepsNativeFoundationAndSeparateDoorwayForEveryFacing");
        add(cases, "HunterClassesGameTests",
                "nativeNpcStepLookupUsesTheWholeClassAndRejectsRetiredOrCopiedSteps",
                "nativeClassKitsDoNotAssignAnIndependentPowerFamily",
                "retiredSkillsAreArchivedBeforeNativeSlotsAreCleared",
                "classChangesRevokeOldSkillsWithoutDrawingPowers",
                "healerSkillPaysNativeManaOnceAndKeepsItsCooldown",
                "retiredSkillArchiveSurvivesActualSaveAndDeathClone",
                "unreadableMigrationArchiveNeverErasesOriginalNativeSkills",
                "managedNpcKitsFollowNativeClassRatherThanArchivedFamily",
                "runeTechniquesRespectClassAndPreserveEarnedSkillsAndItems");
        add(cases, "PowerCommandGameTests",
                "firstUseExplainsAwakeningWithoutGrantingProgress",
                "operatorPermissionCannotImpersonateTheWorldOwner",
                "classReconciliationUsesNativeSlotsAndPreservesNativeProgress",
                "statusExplainsNativeSlotsModesAndCooldowns",
                "statusPreservesUnknownSavedFamilyAndUnslottedSkills",
                "diagnosticClassCastUsesNativeManaCooldownAndClass");
        add(cases, "NativeCastCommitGameTests",
                "aReceiptFollowsRealPaymentAndCooldownWithoutARecentCastCache",
                "trueNoEffectReturnIsNotAPaidUseAndCannotLeavePendingState",
                "zeroManaAndUnlearnedRefusalsCannotPublish",
                "failedSpendAfterReentrantResourceChangeRunsNoDeferredWork",
                "nestedNativeCastsUseExactContextsAndFinallyClearBothScopes",
                "executorExceptionAndReentrantSessionRevocationPublishNothing",
                "subscriptionsAreFiniteAndAnExpiredObserverCannotWitness",
                "qualifiedObservationRequiresBothNativeEntryAndCommitBoundary",
                "qualifiedObserversRunBeforeDeferredWorkMovesTheSource",
                "losingNativeSpectatorEligibilityWithoutChangingSessionCannotMint");
        add(cases, "SkillRunestoneGameTests",
                "everyOrdinaryRunestoneHasNativeRecipeRegistryAndPaidLearning",
                "learnedTechniqueUsesNativeManaAndSharedCooldownAcrossGrades",
                "exceptionalSkillsRequirePaidPrerequisiteChainAndHaveNoRecipe");
        add(cases, "NativeSocietySquadGameTests",
                "rangerClassSlipstreamFollowsFreshNativeMovementAndPaysOnce",
                "rangerSlipstreamRejectsStaleOrForeignNativeIntentWithoutPayment");
        add(cases, "NativeSocietyCityLifeGameTests",
                "playerGroceriesUseNativeInventoryStockAndOnceDailyPaidMedicalCare",
                "staffedEquipmentCounterUsesOneRealLocalConsignmentAndNativeSettlement");
        // These unchanged ordinary-class fixtures run under the actual reduced
        // profile as well as their historical legacy inventory. None qualifies
        // a deferred job or weakens the native owner's costs and cast checks.
        add(cases, "com.huntersandgates.families.fire.gametest.FireFieldGameTests",
                "nativeMageResourcesGateItsOwnSpellWhileRetiredWarmthAndPrimordialStayDenied",
                "actualMageAreaDamageNeedsNoRetiredKindleOrChainedColumnGrant",
                "nativeTankProtectionIsFiniteAndRetiredFirebreakCannotLeaveAnInvisibleWard");
        add(cases, "NativeDefenseGameTests",
                "nativeTankSwordGuardResolvesBlockedDamageSpendsStaminaWithoutRetiredEnergy",
                "nativeTankParryUsesNativeWindowAndStaminaWithoutRetiredEnergy");
        add(cases, "OwnedStatusReentrancyGameTests",
                "applicableForeignCarrierCannotKeepOwnedHiddenContributionAfterCancel");
        add(cases, "com.huntersandgates.families.ten_shadows.gametest.CreatureSummonGameTests",
                "nativeHealerRestoresTheWoundedPartyWithoutRevivingRetiredDeer");
        add(cases, "NativeHunterGameTests",
                "nativeSlotsRoundTripOnlyLearnedSkillsAndClearOnForget",
                "automaticEquipPreservesOccupiedSlotsAndAvoidsDuplicates",
                "nativeHotbarControlsCastBeforeSystemUnlock");
        add(cases, "Alpha1OrdinaryClassGameTests",
                "nativePlayerRangerSlipstreamPaysOnceMovesAndRejectsUnaffordableOrCoolingCasts");
        add(cases, "Alpha1TransportPolicyGameTests",
                "nativeWalkingKeepsObservedAndDistantCivilianCustody",
                "retiredTransportAndPhoneActionsPreserveNativeRecords",
                "retiredTerminalVerbsRefuseWhileFiniteLocalTradeStillWorks",
                "brokenNativeServiceBlocksRevokeAlphaReadinessWithoutErasingReceipts");
        add(cases, "NativeGateNavigationGameTests",
                "registrationTracksOnlyTheSelectedNativeGateWithoutChangingRights",
                "hiddenNativeEntranceKeepsLastKnownPositionAndRemovalNeverClaimsClear",
                "preferencesCancellationAndLogoutCannotCreateRegistrationOrRights",
                "nativeEntryAndRecordedClearBoundariesAdvanceOnlyTheSelectedAssignment");
        return List.copyOf(cases);
    }

    private static void add(List<Case> target, String holder, String... methods) {
        for (String method : methods) target.add(new Case(holder, method));
    }

    private static final class Run {
        final MinecraftServer server;
        final ServerLevel level;
        final Path directory;
        final Instant started = Instant.now();
        final Map<GameTestInfo, Boolean> infos = new IdentityHashMap<>();
        final Set<GameTestBatch> finishedBatches = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        final List<Map<String, Object>> selected = new ArrayList<>();
        final List<ChunkPos> preparationColumns = new ArrayList<>();
        final List<ChunkPos> cityLifeSupportColumns = new ArrayList<>();
        final Set<ChunkPos> preparationTickets = new LinkedHashSet<>();
        final Map<ChunkPos, CompletableFuture<ChunkResult<ChunkAccess>>> preparationPending = new LinkedHashMap<>();
        final Set<ChunkPos> preparationReady = new LinkedHashSet<>();
        GameTestRunner runner;
        String run, source;
        int batches;
        int preparationRequested, preparationTicks, preparationArenaColumns, preparationStage;
        long preparationStartedNanos, preparationElapsedMillis;
        final long[] preparationStageMillis = new long[2];
        boolean finished, reportOwned, runnerStarted;
        String violation;

        Run(MinecraftServer server) {
            this.server = server;
            level = server.overworld();
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        }

        void start() throws Exception {
            require(server.isSameThread() && server.isDedicatedServer() && !(server instanceof GameTestServer),
                    "Original normal dedicated server is required; the flat GameTestServer cannot qualify Alpha 1 terrain");
            require(Alpha1Profile.enabled() && ModList.get().isLoaded(HuntersGatesTestMod.MOD_ID),
                    "Original production Alpha 1 profile and the separate test mod are required");
            require(GameTestHooks.isGametestEnabled() && !GameTestHooks.isGametestServer(),
                    "Enable original NeoForge GameTests on the normal server, not the flat GameTest launch target");
            require(System.getProperty("huntersgates.gameTestFilter", "").isBlank(),
                    "An external diagnostic filter cannot narrow the checked Alpha 1 inventory");
            require(level.getSeed() == com.huntersandgates.city.infrastructure.AwakeningSettlementPolicy.NEW_WORLD_SEED
                            && level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator,
                    "The real Overworld must retain native normal generation and the reviewed Alpha 1 seed");
            require(level.getForcedChunks().isEmpty(), "Native GameTest batch cleanup requires an initially unforced disposable world");
            Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            require(world.startsWith(directory) && world.getFileName().toString().equals("native-world"),
                    "Only the host's isolated native-world under this run directory is admitted");
            run = System.getProperty("huntersgates.alpha1NativeRun", "");
            require(UUID.fromString(run).toString().equals(run), "An exact native component run UUID is required");
            require(Files.readString(directory.resolve("alpha1-native.marker"), StandardCharsets.UTF_8).strip().equals(run),
                    "Host run marker must match this original native process");
            source = System.getProperty("huntersgates.alpha1NativeSource", "");
            require(source.matches("[0-9a-f]{40}"), "Exact integrated source commit is required");
            require(!Files.exists(directory.resolve("gametest-results.xml")) && !Files.exists(directory.resolve(SUMMARY)),
                    "Archive prior evidence before this run; stale output cannot qualify a new candidate");
            try (var input = Alpha1NativeRunner.class.getResourceAsStream("/alpha1-native-inventory.json")) {
                require(input != null, "The versioned native component inventory must be packaged with its original tests");
                var inventory = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                require(inventory.get("schema").getAsInt() == 1 && inventory.get("component_only").getAsBoolean()
                                && inventory.get("profile").getAsString().equals("alpha1-awakening-v1")
                                && inventory.get("expected_count").getAsInt() == CASES.size(),
                        "Versioned component inventory metadata must match the exact runner");
                var declared = inventory.getAsJsonArray("cases");
                require(declared.size() == CASES.size(), "Versioned component inventory must retain every checked case");
                for (int i = 0; i < CASES.size(); i++) {
                    var row = declared.get(i).getAsJsonObject(); var item = CASES.get(i);
                    require(row.get("holder").getAsString().equals(item.holder())
                                    && row.get("method").getAsString().equals(item.method())
                                    && row.get("name").getAsString().equals(item.method().toLowerCase(Locale.ROOT)),
                            "Versioned component inventory differs from the exact original method at row " + i);
                }
            }

            // Normal Main does not take the flat GameTestServer registration branch. This is
            // NeoForge's idempotent public registration, including original holder discovery.
            GameTestHooks.registerGametests();
            var registered = List.copyOf(GameTestRegistry.getAllTestFunctions());
            var functions = new ArrayList<TestFunction>();
            var names = new java.util.HashSet<String>();
            for (Case item : CASES) {
                Class<?> holder = Class.forName(item.holder());
                var method = holder.getDeclaredMethod(item.method(), GameTestHelper.class);
                var annotation = method.getAnnotation(GameTest.class);
                require(annotation != null && Modifier.isStatic(method.getModifiers()) && Modifier.isPublic(method.getModifiers()),
                        "Reviewed original native test method is absent: " + item);
                String name = (GameTestHooks.prefixGameTestTemplate(method) ? holder.getSimpleName() + "." : "")
                        .concat(item.method()).toLowerCase(Locale.ROOT);
                var matches = registered.stream().filter(test -> test.testName().equals(name)).toList();
                require(names.add(name) && matches.size() == 1, "Reviewed native test must resolve exactly once: " + name);
                var test = matches.getFirst();
                require(test.required() && !test.manualOnly() && !test.isFlaky() && test.maxAttempts() == 1
                                && test.requiredSuccesses() == 1 && test.maxTicks() == annotation.timeoutTicks()
                                && test.setupTicks() == annotation.setupTicks() && test.batchName().equals(annotation.batch())
                                && test.structureName().startsWith("huntersgates:"),
                        "Reviewed native test metadata changed or permits retries/skips: " + name);
                functions.add(test);
                selected.add(Map.of("holder", holder.getName(), "method", item.method(), "name", name,
                        "template", test.structureName(), "batch", test.batchName(), "timeout_ticks", test.maxTicks()));
            }
            require(functions.size() == 78, "The reviewed Alpha 1 component inventory is exactly 78 native cases");

            // Singleton native batches serialize temporary fixture owners. Every original
            // before/after batch hook still executes through the original batch factory.
            var nativeBatches = new ArrayList<GameTestBatch>();
            for (TestFunction function : functions)
                nativeBatches.addAll(GameTestBatchFactory.fromTestFunction(List.of(function), level));
            batches = nativeBatches.size();
            require(batches == functions.size()
                            && nativeBatches.stream().allMatch(batch -> batch.gameTestInfos().size() == 1),
                    "Every original native batch must retain exactly one reviewed case and reuse the same arena");
            runner = GameTestRunner.Builder.fromBatches(nativeBatches, level)
                    .haltOnError(false)
                    .newStructureSpawner(new StructureGridSpawner(ARENA_ORIGIN, 1, true))
                    .build();
            require(runner.getTestInfos().size() == functions.size(), "Original native runner must retain the full checked inventory");
            for (GameTestInfo info : runner.getTestInfos()) {
                infos.put(info, Boolean.TRUE);
                info.addListener(new GameTestListener() {
                    public void testStructureLoaded(GameTestInfo value) {}
                    public void testPassed(GameTestInfo value, GameTestRunner owner) {}
                    public void testFailed(GameTestInfo value, GameTestRunner owner) {}
                    public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner owner) {
                        violation = "Original component inventory cannot rerun or replace a failed case: " + old.getTestName();
                    }
                });
            }
            runner.addListener(new GameTestBatchListener() {
                public void testBatchStarting(GameTestBatch batch) {}
                public void testBatchFinished(GameTestBatch batch) {
                    if (!finishedBatches.add(batch)) violation = "Original native batch finished more than once";
                    // Preserve completed original outcomes after their afterBatch hook,
                    // including when a later case or watchdog stops the process.
                    // Only observe() may publish passed after every batch and XML.
                    write("running", violation);
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_ALPHA1_NATIVE_BATCH_FINISHED: {} of {} batches; {} original cases passed; {}",
                            finishedBatches.size(), batches, infos.keySet().stream().filter(GameTestInfo::hasSucceeded).count(), batch.name());
                }
            });
            planPreparation();
            preparationStartedNanos = System.nanoTime();
            write("preparing", null);
            com.mojang.logging.LogUtils.getLogger().info("HG_ALPHA1_NATIVE_SELECTED: {} original component cases; run {}; source {}",
                    functions.size(), run, source);
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_ALPHA1_NATIVE_PREPARING: {} original terrain columns ({} arena, {} city-life support); one {} ms total deadline; at most {} requests per real tick, {} pending; native watchdog and case limits unchanged",
                    preparationColumns.size(), preparationArenaColumns, cityLifeSupportColumns.size(),
                    TimeUnit.NANOSECONDS.toMillis(PREPARATION_LIMIT_NANOS),
                    PREPARATION_REQUESTS_PER_TICK, PREPARATION_PENDING_LIMIT);
            // ServerStartedEvent must return before any cold terrain is requested. The
            // original spawner synchronously force-loads its columns, so invoking it
            // here can exhaust the watchdog before the first normal server tick.
        }

        void planPreparation() {
            var required = new LinkedHashSet<ChunkPos>();
            var supportedCases = new LinkedHashSet<String>();
            for (GameTestInfo info : runner.getTestInfos()) {
                var template = level.getStructureManager().get(ResourceLocation.parse(info.getStructureName()))
                        .orElseThrow(() -> new IllegalStateException("Missing original test structure: " + info.getStructureName()));
                var size = template.getSize();
                require(size.getX() > 0 && size.getX() <= 32 && size.getY() > 0 && size.getY() <= 20
                                && size.getZ() > 0 && size.getZ() <= 32,
                        "Original native structure must fit the reviewed 32 by 20 by 32 preparation envelope");
                var bounds = StructureUtils.getStructureBoundingBox(ARENA_ORIGIN, size, info.getRotation());
                // Exact original StructureUtils.clearSpaceForStructure margins. They
                // also include the native structure block, command button, enclosure,
                // report beacon and failure lectern. Singleton clearOnBatch resets to
                // this same origin; no test structure is placed or modified here.
                var cleared = new BoundingBox(bounds.minX() - 2, bounds.minY() - 3, bounds.minZ() - 3,
                        bounds.maxX() + 3, bounds.maxY() + 20, bounds.maxZ() + 3);
                require(cleared.minY() >= level.getMinBuildHeight() && cleared.maxY() < level.getMaxBuildHeight(),
                        "Original fixture bounds must fit the normal Overworld");
                cleared.intersectingChunks().forEach(required::add);
                require(required.size() <= PREPARATION_COLUMNS_LIMIT,
                        "Original fixture footprint exceeds the reviewed 16-column preparation budget");
                if (CITY_LIFE_SUPPORT_CASES.contains(info.getTestName())) {
                    require(info.getRotation() == Rotation.NONE && info.getStructureName().equals("huntersgates:empty"),
                            "City-life support preparation requires its original unrotated empty fixture");
                    supportedCases.add(info.getTestName());
                }
            }
            require(required.size() == PREPARATION_COLUMNS_LIMIT,
                    "Original fixtures must retain their reviewed 16-column preparation footprint");
            preparationArenaColumns = required.size();
            require(supportedCases.equals(CITY_LIFE_SUPPORT_CASES),
                    "Both original city-life cases must retain the reviewed shared support geometry");
            // Native StructureUtils places the unrotated structure block below
            // ARENA_ORIGIN. GameTestHelper.absolutePos(ZERO) is that same block.
            // Read geometry from the original fixture owner; do not relocate it,
            // suppress its block updates or change its gameplay assertions.
            var support = NativeSocietyCityLifeGameTests.fixtureSupportColumns(ARENA_ORIGIN.below());
            require(support.size() == CITY_LIFE_SUPPORT_COLUMNS_LIMIT,
                    "Original city-life geometry changed from the reviewed 40 footprint plus 9 neighbor columns");
            cityLifeSupportColumns.addAll(support.stream()
                    .sorted(Comparator.comparingInt((ChunkPos pos) -> pos.x).thenComparingInt(pos -> pos.z)).toList());
            preparationColumns.addAll(required.stream()
                    .sorted(Comparator.comparingInt((ChunkPos pos) -> pos.x).thenComparingInt(pos -> pos.z)).toList());
            required.addAll(cityLifeSupportColumns);
            require(required.size() == preparationArenaColumns + cityLifeSupportColumns.size()
                            && required.size() == PREPARATION_COLUMNS_LIMIT + CITY_LIFE_SUPPORT_COLUMNS_LIMIT,
                    "Original arena and remote service fixtures must retain exactly 65 distinct preparation columns");
            preparationColumns.addAll(cityLifeSupportColumns);
        }

        void prepareOnTick() {
            preparationTicks++;
            requirePreparationDeadline();
            var source = level.getChunkSource();
            for (var entry : List.copyOf(preparationPending.entrySet())) {
                if (!entry.getValue().isDone()) continue;
                // getNow observes only an already-terminal native future. Never join,
                // pump the server executor, synthesize a chunk or complete a future.
                var result = entry.getValue().getNow(null);
                require(result != null && result.isSuccess() && result.orElse(null) != null
                                && result.orElse(null).getPos().equals(entry.getKey()),
                        "Native FULL preparation failed at " + entry.getKey() + ": "
                                + (result == null ? "missing original result" : result.getError()));
                if (source.getChunkNow(entry.getKey().x, entry.getKey().z) == null) continue;
                preparationReady.add(entry.getKey());
                preparationPending.remove(entry.getKey());
            }
            int admitted = 0;
            int stageEnd = preparationStage == 0 ? preparationArenaColumns : preparationColumns.size();
            while (preparationRequested < stageEnd
                    && preparationPending.size() < PREPARATION_PENDING_LIMIT
                    && admitted++ < PREPARATION_REQUESTS_PER_TICK) {
                var position = preparationColumns.get(preparationRequested++);
                // Radius zero retains native FULL only: this is neither a saved
                // forced chunk nor an entity-ticking ticket. Native batch cleanup
                // remains free to remove its own forced tickets between cases.
                source.addRegionTicket(PREPARATION_TICKET, position, 0, position);
                preparationTickets.add(position);
                // The public getChunkFuture also managed-blocks on the main thread.
                // Reuse the existing production invoker of its original scheduling
                // half, then let genuine subsequent ticks observe its completion.
                var future = ((CityGenerationCoordinator.ChunkSourceAccess) source)
                        .huntersgates$requestChunk(position.x, position.z, ChunkStatus.FULL, true);
                preparationPending.put(position, future);
            }
            if (preparationTicks == 1 || preparationTicks % 100 == 0) {
                write("preparing", null);
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_ALPHA1_NATIVE_PREPARATION_PROGRESS: {} of {} FULL columns; {} pending; {} real ticks; {} ms",
                        preparationReady.size(), preparationColumns.size(), preparationPending.size(),
                        preparationTicks, preparationElapsedMillis);
            }
            if (preparationStage == 0 && preparationReady.size() == preparationArenaColumns && preparationPending.isEmpty()) {
                requirePreparationDeadline();
                preparationStage = 1;
                write("preparing", null);
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_ALPHA1_NATIVE_PREPARATION_STAGE: arena FULL after {} ms; starting original 49-column city-life support geometry",
                        preparationStageMillis[0]);
                return;
            }
            if (preparationReady.size() != preparationColumns.size()) return;
            require(preparationPending.isEmpty() && preparationRequested == preparationColumns.size()
                            && preparationColumns.stream().allMatch(pos -> source.getChunkNow(pos.x, pos.z) != null)
                            && infos.keySet().stream().noneMatch(GameTestInfo::hasStarted),
                    "Every original arena and service support column must be genuinely FULL before the first case begins");
            // Both original regions and all scheduling share the same monotonic start.
            // The diagnostic region boundary never resets the admission deadline.
            requirePreparationDeadline();
            runnerStarted = true;
            write("running", null);
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_ALPHA1_NATIVE_PREPARED: {} original terrain columns in {} real ticks, {} ms; starting all {} original cases",
                    preparationReady.size(), preparationTicks, preparationElapsedMillis, infos.size());
            runner.start();
        }

        void requirePreparationDeadline() {
            long elapsed = System.nanoTime() - preparationStartedNanos;
            preparationElapsedMillis = TimeUnit.NANOSECONDS.toMillis(elapsed);
            // Capture the arena boundary once; the remainder includes every interval
            // between regions. Both diagnostic durations sum to the same total clock.
            if (preparationStage == 0) preparationStageMillis[0] = preparationElapsedMillis;
            else preparationStageMillis[1] = preparationElapsedMillis - preparationStageMillis[0];
            require(elapsed < PREPARATION_LIMIT_NANOS,
                    "Original fixture terrain preparation exceeded its six-minute total deadline before any case began; region="
                            + (preparationStage == 0 ? "arena" : "city-life") + "; ready="
                            + preparationReady.size() + "/" + preparationColumns.size() + ", pending=" + preparationPending.keySet());
        }

        void releasePreparationTickets() {
            for (var position : List.copyOf(preparationTickets)) {
                level.getChunkSource().removeRegionTicket(PREPARATION_TICKET, position, 0, position);
                preparationTickets.remove(position);
            }
        }

        void observe() {
            if (runner == null) return;
            require(server.isSameThread(), "Native evidence must be observed on its server thread");
            if (!runnerStarted) {
                prepareOnTick();
                return;
            }
            if (runner.getTestInfos().size() != infos.size()) violation = "Native runner added an unreviewed or repeated case";
            boolean allTerminal = infos.keySet().stream().allMatch(GameTestInfo::isDone);
            if (!allTerminal || finishedBatches.size() != batches) return;
            boolean passed = violation == null && infos.keySet().stream().allMatch(GameTestInfo::hasSucceeded);
            // Original ReportGameListener has now reported each native outcome, and each
            // original afterBatch hook finished. Never synthesize or duplicate XML cases.
            GlobalTestReporter.finish();
            finished = true;
            releasePreparationTickets();
            write(passed ? "passed" : "failed", violation);
            com.mojang.logging.LogUtils.getLogger().info("HG_ALPHA1_NATIVE_FINISHED: {}; {} of {} original cases passed",
                    passed ? "passed" : "failed", infos.keySet().stream().filter(GameTestInfo::hasSucceeded).count(), infos.size());
            server.halt(false);
        }

        void abortSetup(Throwable failure) {
            finished = true;
            try { releasePreparationTickets(); }
            catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
            com.mojang.logging.LogUtils.getLogger().error("HG_ALPHA1_NATIVE_SETUP_FAILED", failure);
            try {
                // A refused stale directory must not erase its previous original evidence.
                if (reportOwned || !Files.exists(directory.resolve(SUMMARY))) write("blocked", failure.toString());
            }
            finally { server.halt(false); }
        }

        void write(String status, String failure) {
            try {
                var report = new LinkedHashMap<String, Object>();
                report.put("schema", 1); report.put("status", status); report.put("run", run); report.put("source", source);
                report.put("started_utc", started.toString()); report.put("updated_utc", Instant.now().toString());
                report.put("pid", ProcessHandle.current().pid());
                report.put("scope", "original native component fixtures in normal Alpha 1; not natural survival, whole-process reopen or rendered acceptance");
                report.put("component_only", true);
                report.put("profile", "alpha1-awakening-v1"); report.put("seed", level.getSeed());
                report.put("generator", level.getChunkSource().getGenerator().getClass().getName());
                report.put("expected_count", CASES.size()); report.put("selected", List.copyOf(selected));
                report.put("batches", batches); report.put("finished_batches", finishedBatches.size());
                report.put("preparation", Map.ofEntries(
                        Map.entry("columns", preparationColumns.size()), Map.entry("requested", preparationRequested),
                        Map.entry("ready", preparationReady.size()), Map.entry("pending", preparationPending.size()),
                        Map.entry("real_ticks", preparationTicks), Map.entry("elapsed_ms", preparationElapsedMillis),
                        Map.entry("retained_tickets", preparationTickets.size()), Map.entry("runner_started", runnerStarted),
                        Map.entry("arena_columns", preparationArenaColumns), Map.entry("citylife_support_columns", cityLifeSupportColumns.size()),
                        Map.entry("deadline_ms", TimeUnit.NANOSECONDS.toMillis(PREPARATION_LIMIT_NANOS)),
                        Map.entry("deadline_scope", "entire_preparation_before_first_case"),
                        Map.entry("stage", runnerStarted ? "complete" : preparationStage == 0 ? "arena" : "city_life"),
                        Map.entry("groups", List.of(
                                Map.of("name", "arena", "columns", preparationArenaColumns,
                                        "elapsed_ms", preparationStageMillis[0]),
                                Map.of("name", "original_city_life", "columns", CITY_LIFE_SUPPORT_COLUMNS_LIMIT,
                                        "elapsed_ms", preparationStageMillis[1]))),
                        Map.entry("requests_per_tick_limit", PREPARATION_REQUESTS_PER_TICK),
                        Map.entry("pending_limit", PREPARATION_PENDING_LIMIT)));
                report.put("citylife_support", Map.of("owner", NativeSocietyCityLifeGameTests.class.getName(),
                        "fixture_origin", List.of(ARENA_ORIGIN.getX(), ARENA_ORIGIN.getY() - 1, ARENA_ORIGIN.getZ()),
                        "columns", cityLifeSupportColumns.stream().map(pos -> List.of(pos.x, pos.z)).toList()));
                var outcomes = new ArrayList<Map<String, Object>>();
                infos.keySet().stream().sorted(java.util.Comparator.comparing(GameTestInfo::getTestName)).forEach(info -> {
                    var result = new LinkedHashMap<String, Object>();
                    result.put("name", info.getTestName()); result.put("required", info.isRequired());
                    result.put("started", info.hasStarted()); result.put("done", info.isDone());
                    result.put("passed", info.hasSucceeded()); result.put("failed", info.hasFailed());
                    result.put("runtime_ms", info.getRunTime());
                    if (info.getError() != null) result.put("error", info.getError().toString());
                    outcomes.add(result);
                });
                report.put("outcomes", outcomes); if (failure != null) report.put("failure", failure);
                Path temporary = directory.resolve(SUMMARY + ".tmp");
                Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n", StandardCharsets.UTF_8);
                Files.move(temporary, directory.resolve(SUMMARY), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                reportOwned = true;
            } catch (Exception failed) { throw new IllegalStateException("Cannot preserve original Alpha 1 native evidence", failed); }
        }
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException(reason);
    }
}
