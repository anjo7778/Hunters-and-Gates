package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.huntersandgates.release.Alpha1Profile;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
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
    private static final List<Case> CASES = inventory();
    private static final Set<String> RANGER_OBSERVERS = Set.of(
            "rangerclassslipstreamfollowsfreshnativemovementandpaysonce",
            "rangerslipstreamrejectsstaleorforeignnativeintentwithoutpayment");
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
        active.observe();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (active != null && active.server == event.getServer() && !active.finished) {
            active.finished = true;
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

    private record Case(String holder, String method) {}

    /** This is an explicit reviewed inventory; source additions never silently broaden acceptance. */
    private static List<Case> inventory() {
        var cases = new ArrayList<Case>();
        add(cases, "Alpha1WaystonesGameTests",
                "activatedPhysicalStonesMoveActualSurvivalPlayerWithoutChargingOrGranting",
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
        GameTestRunner runner;
        String run, source;
        int batches;
        boolean finished, reportOwned;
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
            require(level.getSeed() == 3 && level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator,
                    "The real Overworld must retain native normal generation and the reviewed seed 3");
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
                    require(row.get("holder").getAsString().equals("com.huntersandgates.test." + item.holder())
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
                Class<?> holder = Class.forName("com.huntersandgates.test." + item.holder());
                var method = holder.getDeclaredMethod(item.method(), GameTestHelper.class);
                var annotation = method.getAnnotation(GameTest.class);
                require(annotation != null && Modifier.isStatic(method.getModifiers()) && Modifier.isPublic(method.getModifiers()),
                        "Reviewed original native test method is absent: " + item);
                String name = (GameTestHooks.prefixGameTestTemplate(method) ? item.holder() + "." : "")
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
            require(functions.size() == 57, "The reviewed Alpha 1 component inventory is exactly 57 original cases");

            // Singleton native batches serialize temporary fixture owners. Every original
            // before/after batch hook still executes through the original batch factory.
            var nativeBatches = new ArrayList<GameTestBatch>();
            for (TestFunction function : functions)
                nativeBatches.addAll(GameTestBatchFactory.fromTestFunction(List.of(function), level));
            batches = nativeBatches.size();
            runner = GameTestRunner.Builder.fromBatches(nativeBatches, level)
                    .haltOnError(false)
                    .newStructureSpawner(new StructureGridSpawner(new BlockPos(16384, 200, 16384), 1, true))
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
                }
            });
            write("running", null);
            com.mojang.logging.LogUtils.getLogger().info("HG_ALPHA1_NATIVE_SELECTED: {} original component cases; run {}; source {}",
                    functions.size(), run, source);
            runner.start();
        }

        void observe() {
            if (runner == null) return;
            require(server.isSameThread(), "Native evidence must be observed on its server thread");
            if (runner.getTestInfos().size() != infos.size()) violation = "Native runner added an unreviewed or repeated case";
            boolean allTerminal = infos.keySet().stream().allMatch(GameTestInfo::isDone);
            if (!allTerminal || finishedBatches.size() != batches) return;
            boolean passed = violation == null && infos.keySet().stream().allMatch(GameTestInfo::hasSucceeded);
            // Original ReportGameListener has now reported each native outcome, and each
            // original afterBatch hook finished. Never synthesize or duplicate XML cases.
            GlobalTestReporter.finish();
            finished = true;
            write(passed ? "passed" : "failed", violation);
            com.mojang.logging.LogUtils.getLogger().info("HG_ALPHA1_NATIVE_FINISHED: {}; {} of {} original cases passed",
                    passed ? "passed" : "failed", infos.keySet().stream().filter(GameTestInfo::hasSucceeded).count(), infos.size());
            server.halt(false);
        }

        void abortSetup(Throwable failure) {
            finished = true;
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
