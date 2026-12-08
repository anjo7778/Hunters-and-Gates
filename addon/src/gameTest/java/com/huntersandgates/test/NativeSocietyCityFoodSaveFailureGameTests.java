package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.NativeCitySupplySettlement;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

/**
 * Explicit Linux/POSIX component qualification of the real native SavedData
 * writer. Removing write permission from an isolated original-owner directory
 * preserves readable, writable existing primaries while denying the writer's
 * sibling temporary-file creation. No owner, save method or writer is replaced.
 * Arrival and route mapping are declared; this is not physical travel, process
 * restart, an interrupted write, disk exhaustion or hardware power-loss proof.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityFoodSaveFailureGameTests {
    public static final String PROPERTY = "huntersgates.cityFoodSaveFailures";
    private static final String BATCH = "city_food_save_failures";
    private static final String SCOPE = "Original native Food and Society owners in isolated storage; declared mapping and arrival; actual POSIX temporary-file creation denial, two failed writes and normal retry; no physical travel, process restart, interrupted-write or power-loss qualification";
    private static final String BREAD = "minecraft:bread";
    private static final String SUPPLIER = "warehouse";
    private static final String STORE = "f/0/0/shop/0";
    private static final String SOCIETY_NAME = "isolated_city_food_society";
    private static final CityLifeState.FoodSupplyAuthority FINITE = CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY;

    @GameTestGenerator
    public static Collection<TestFunction> nativeSaveFailures() {
        if (!Boolean.getBoolean(PROPERTY)) return List.of();
        return Arrays.stream(Phase.values()).map(phase -> new TestFunction(BATCH, phase.test(), "huntersgates:empty",
                240, 0, true, helper -> run(helper, phase))).toList();
    }

    private enum Phase {
        RESERVATION, READY, RECEIVER, ACK;
        String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        String test() { return "huntersgates:city_food_save_failure_" + id(); }
        String target() { return this == RECEIVER ? "society" : "food"; }
    }

    private static void run(GameTestHelper helper, Phase phase) {
        Fixture fixture = null;
        Throwable failure = null;
        try {
            fixture = new Fixture(helper.getLevel(), phase);
            fixture.execute();
        } catch (Throwable error) {
            failure = error;
        } finally {
            if (fixture != null) {
                try { fixture.close(); } catch (Throwable cleanup) {
                    if (failure == null) failure = cleanup; else failure.addSuppressed(cleanup);
                }
                try {
                    fixture.report.put("status", failure == null ? "passed" : "failed");
                    fixture.report.put("finished", Instant.now().toString());
                    if (failure != null) fixture.report.put("failure", failure.toString());
                    fixture.writeReport();
                } catch (Throwable evidence) {
                    if (failure == null) failure = evidence; else failure.addSuppressed(evidence);
                }
            }
        }
        if (failure != null) throw new IllegalStateException("Native city food " + phase.id() + " save failure qualification failed", failure);
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final ServerLevel level;
        final Phase phase;
        final UUID run = UUID.randomUUID(), driver = UUID.randomUUID();
        final Path evidence, directory, foodPath, societyPath;
        final Set<PosixFilePermission> originalPermissions;
        final FoodSavedData foodOwner = new FoodSavedData();
        final HunterSocietySavedData societyOwner = new HunterSocietySavedData();
        final FoodEconomy food = foodOwner.economy();
        final CityLifeState city;
        final DimensionDataStorage storage;
        final FoodEconomy.Position counter = new FoodEconomy.Position("minecraft:overworld", 0, 64, 0);
        final FoodEconomy.Position door = new FoodEconomy.Position("minecraft:overworld", 10, 64, 0);
        final Map<String, Object> report = new LinkedHashMap<>();
        final Map<String, Object> snapshots = new LinkedHashMap<>();
        final List<Map<String, Object>> actions = new ArrayList<>();
        final Map<String, Object> permissions = new LinkedHashMap<>();
        final NativeFailureObserver observer;
        FoodEconomy.CitySupplyManifest manifest;
        long initialMoney;
        long initialBread;
        boolean observerAttached;

        Fixture(ServerLevel level, Phase phase) throws Exception {
            this.level = level; this.phase = phase;
            check(level.getServer().isSameThread(), "Only the original server thread may exercise native owners");
            check(System.getProperty("os.name", "").startsWith("Linux"), "This opt-in qualification requires an actual Linux POSIX provider");
            var root = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize().resolve("city-food-save-failures");
            Files.createDirectories(root); evidence = root.resolve(phase.id());
            check(!Files.exists(evidence), "Evidence directory must be new; prior native results cannot be overwritten");
            Files.createDirectory(evidence); directory = Files.createDirectory(evidence.resolve("native-data"));
            check(Files.getFileStore(directory).supportsFileAttributeView("posix"), "A real POSIX permission provider is required");
            originalPermissions = Set.copyOf(Files.getPosixFilePermissions(directory, LinkOption.NOFOLLOW_LINKS));
            check(originalPermissions.contains(PosixFilePermission.OWNER_WRITE), "The original owned native directory must begin writable");
            foodPath = directory.resolve(FoodSavedData.NAME + ".dat");
            societyPath = directory.resolve(SOCIETY_NAME + ".dat");
            var services = new SocietyServicesState();
            ((SocietyServicesCarrier) (Object) societyOwner).hg$setServices(services); city = services.cityLife();
            storage = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), level.registryAccess());
            storage.set(FoodSavedData.NAME, foodOwner); storage.set(SOCIETY_NAME, societyOwner);
            observer = new NativeFailureObserver(directory, phase.target().equals("food") ? foodPath : societyPath, run);
            report.put("schema", 1); report.put("status", "running"); report.put("scope", SCOPE);
            report.put("phase", phase.id()); report.put("game_test", phase.test()); report.put("run", run.toString());
            report.put("driver", driver.toString()); report.put("process_id", ProcessHandle.current().pid());
            report.put("source_sha", System.getProperty("huntersgates.roadHandlingSource", "local"));
            report.put("os", System.getProperty("os.name")); report.put("java", System.getProperty("java.runtime.version"));
            report.put("file_store", Map.of("name", Files.getFileStore(directory).name(), "type", Files.getFileStore(directory).type()));
            report.put("filesystem_provider", directory.getFileSystem().provider().getClass().getName());
            report.put("native_directory", directory.toString()); report.put("started", Instant.now().toString());
            report.put("owner_files", Map.of("food", foodPath.getFileName().toString(), "society", societyPath.getFileName().toString()));
            report.put("target_owner", phase.target()); report.put("snapshots", snapshots); report.put("actions", actions);
            permissions.put("original", permissionNames(originalPermissions)); report.put("permissions", permissions);
        }

        void execute() throws Exception {
            prepare();
            snapshot("baseline");
            if (phase != Phase.RESERVATION) admitSuccessfully();
            if (phase == Phase.READY || phase == Phase.RECEIVER || phase == Phase.ACK) declareArrival();
            if (phase == Phase.RECEIVER || phase == Phase.ACK)
                advanceSuccessfully("prepare_ready", CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_READY_SAVE);
            if (phase == Phase.ACK) advanceSuccessfully("prepare_receiver", CitySupplyRecovery.Decision.APPLY_RECEIVER);
            snapshot("before");
            var before = primaryHashes();
            var opposite = phase.target().equals("food") ? "society" : "food";
            String afterFailedFood = null, afterFailedCity = null;
            attachObserver();
            try {
                denyDirectoryWrites();
                checkPreconditionsAndDenial();
                observer.action = "failed";
                if (phase == Phase.RESERVATION) {
                    var admission = NativeCitySupplySettlement.admit(level, storage, foodOwner, societyOwner,
                            STORE, SUPPLIER, door, true, driver::equals);
                    check(manifest.equals(admission.manifest()) && !admission.checkpointVerified(),
                            "Native admission must reserve this exact cargo but reject the failed primary save");
                    actions.add(action("failed", "admit", "RESERVE", false, true, false));
                } else {
                    var result = advance();
                    var decision = switch (phase) {
                        case READY -> CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_READY_SAVE;
                        case RECEIVER -> CitySupplyRecovery.Decision.APPLY_RECEIVER;
                        case ACK -> CitySupplyRecovery.Decision.ACKNOWLEDGE_SOURCE;
                        default -> throw new AssertionError();
                    };
                    check(result.decision() == decision && !result.checkpointVerified()
                                    && result.cityChanged() == (phase == Phase.RECEIVER)
                                    && result.foodChanged() == (phase == Phase.ACK),
                            "The original native transition must reach and reject its actual target save");
                    recordStep("failed", result);
                }
                IOUtilities.waitUntilIOWorkerComplete();
                assertFailedState(before, 1);
                snapshot("failed");
                afterFailedFood = food.toJson().toString(); afterFailedCity = CityLifeCodec.encode(city);
                observer.action = "repeated";
                var repeated = advance();
                var expected = switch (phase) {
                    case RESERVATION -> CitySupplyRecovery.Decision.WAIT_FOR_ARRIVAL;
                    case READY -> CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_READY_SAVE;
                    case RECEIVER -> CitySupplyRecovery.Decision.WAIT_FOR_RECEIVER_SAVE;
                    case ACK -> CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_ACK_SAVE;
                };
                check(repeated.decision() == expected && !repeated.checkpointVerified()
                                && !repeated.foodChanged() && !repeated.cityChanged(),
                        "A repeated failed native save must not repeat a reservation, intake or supplier credit");
                recordStep("repeated", repeated); IOUtilities.waitUntilIOWorkerComplete();
                assertFailedState(before, 2);
                check(afterFailedFood.equals(food.toJson().toString()) && afterFailedCity.equals(CityLifeCodec.encode(city)),
                        "Both complete live domain encodings remain identical during the failed retry");
                snapshot("repeated");
            } finally {
                // Native saves run asynchronously. Finish them while denial is
                // still active; restoring permission early could make them pass.
                try { IOUtilities.waitUntilIOWorkerComplete(); } finally {
                    try { restorePermissions(); } finally { detachObserver(); }
                }
            }
            check(observer.failures.size() == 2, "Exactly two actual native temporary-file failures must be observed");
            for (int i = 0; i < observer.failures.size(); i++) {
                String filename = "native-failure-" + (i + 1) + ".log";
                var path = evidence.resolve(filename);
                Files.writeString(path, observer.traces.get(i), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                observer.failures.get(i).put("log_file", filename); observer.failures.get(i).put("log_sha256", sha(path));
            }
            report.put("native_failures", List.copyOf(observer.failures));
            report.put("failed_save_attempts", observer.failures.size());
            // Repair does not inspect or invent a fresh driver. The current
            // READY path still requires an operational route; accepted receiver
            // and ACK retries, and reserved pickup, also work while closed.
            boolean operational = phase == Phase.READY;
            NativeCitySupplySettlement.visitMapped(level, storage, foodOwner, societyOwner,
                    STORE, SUPPLIER, door, operational, ignored -> { throw new AssertionError("Repair cannot request a fresh driver"); });
            IOUtilities.waitUntilIOWorkerComplete();
            check(afterFailedFood.equals(food.toJson().toString()) && afterFailedCity.equals(CityLifeCodec.encode(city)),
                    "The normal repair visit only persists the exact existing transition");
            check(!targetOwner().isDirty() && primaryHashes().get(opposite).equals(before.get(opposite)),
                    "Repair saves and verifies only its original target owner");
            check(FoodSavedData.readPrimary(directory, level.registryAccess()).orElseThrow().economy().toJson().equals(food.toJson())
                            && CityLifeCodec.encode(SocietyServicesStorage.readPrimaryCity(societyPath).orElseThrow()).equals(CityLifeCodec.encode(city)),
                    "The repaired original native primaries must now equal both actual live domains");
            var repair = new LinkedHashMap<String, Object>(); repair.put("name", "repair"); repair.put("call", "visitMapped");
            repair.put("operational", operational); repair.put("checkpoint_verified_by_readback", true);
            repair.put("fresh_driver_predicate_called", false); repair.put("live_domains_unchanged", true); actions.add(repair);
            snapshot("retried");
            if (phase == Phase.RESERVATION) declareArrival();
            if (phase == Phase.RESERVATION) advanceSuccessfully("complete_ready", CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_READY_SAVE);
            if (phase == Phase.RESERVATION || phase == Phase.READY)
                advanceSuccessfully("complete_receiver", CitySupplyRecovery.Decision.APPLY_RECEIVER);
            if (phase != Phase.ACK) advanceSuccessfully("complete_ack", CitySupplyRecovery.Decision.ACKNOWLEDGE_SOURCE);
            check(food.citySupplyEvidence(manifest) == CitySupplyRecovery.Source.RETIRED
                            && food.pendingCitySupply(STORE) == null && food.shipments().isEmpty()
                            && food.completedDeliveries() == 1 && sourceStock(food) == 8 && receiverStock(city) == 24
                            && food.business(SUPPLIER).balance() == 1030 && food.balance(driver) == 102
                            && food.totalMoney() == 1132 && city.totalGold() == 999968 && city.externalOutflow() == 32,
                    "One original eight-loaf delivery pays 32 Credits once and conserves the original accounts and goods");
            snapshot("completed");
            var completed = primaryHashes(); var completedFood = food.toJson().toString(); var completedCity = CityLifeCodec.encode(city);
            var finalStep = advance();
            check(finalStep.decision() == CitySupplyRecovery.Decision.COMPLETE && finalStep.checkpointVerified()
                            && !finalStep.foodChanged() && !finalStep.cityChanged(), "A completed original receipt is idempotent");
            recordStep("completed_replay", finalStep);
            NativeCitySupplySettlement.visitMapped(level, storage, foodOwner, societyOwner, STORE, SUPPLIER, door, false,
                    ignored -> { throw new AssertionError("A closed complete route cannot request a new driver"); });
            check(completed.equals(primaryHashes()) && completedFood.equals(food.toJson().toString())
                            && completedCity.equals(CityLifeCodec.encode(city)),
                    "A repeated complete observation and closed-route visit rewrite neither owner and create no next admission");
            report.put("completed_replay", Map.of("unchanged", true, "owner_sha256", completed,
                    "live_food_sha256", sha(completedFood), "live_city_sha256", sha(completedCity)));
            var cached = ((WorkshopDataStorageAccessor) (Object) storage).huntersgates$cachedData();
            check(cached.get(FoodSavedData.NAME) == foodOwner && cached.get(SOCIETY_NAME) == societyOwner,
                    "All phases retain both exact original native owner objects in the original isolated cache");
            report.put("original_owners_retained", true);
            report.put("world_tick", level.getGameTime());
            writeReport();
        }

        void prepare() throws Exception {
            foodOwner.settings(new FoodSettings(true, FoodSettings.Hunger.NORMAL));
            food.addBusiness(SUPPLIER, FoodEconomy.BusinessKind.WAREHOUSE, "Original isolated warehouse", counter, 1000, 128, 0);
            food.addCitizen(driver, "Declared isolated driver", FoodEconomy.CitizenKind.CIVILIAN, counter, 100);
            food.assignWorker(driver, SUPPLIER, FoodEconomy.WorkerRole.DRIVER, 0, 0);
            check(food.importStock(SUPPLIER, BREAD, 16), "Fixture begins with finite original bread");
            long sourceBeforeWage = food.business(SUPPLIER).balance(), driverBeforeWage = food.balance(driver), foodBeforeWage = food.totalMoney();
            // These assignment arguments are the ordinary shift schedule.
            // The first original domain tick pays its normal two-Credit wage.
            food.tick(0, 128, FoodEconomy.UNLOADED);
            long sourceAfterWage = food.business(SUPPLIER).balance(), driverAfterWage = food.balance(driver);
            long paidUntil = food.toJson().getAsJsonObject("businesses").getAsJsonObject(SUPPLIER)
                    .getAsJsonArray("workers").get(0).getAsJsonObject().get("paidUntil").getAsLong();
            report.put("startup_wage", Map.of("source_before", sourceBeforeWage, "driver_before", driverBeforeWage,
                    "source_after", sourceAfterWage, "driver_after", driverAfterWage, "amount", sourceBeforeWage - sourceAfterWage,
                    "food_money_before", foodBeforeWage, "food_money_after", food.totalMoney(), "paid_until", paidUntil));
            check(sourceBeforeWage - sourceAfterWage == 2 && driverAfterWage - driverBeforeWage == 2
                            && foodBeforeWage == food.totalMoney() && paidUntil == 1200,
                    "The actual ordinary startup wage is an internal two-Credit transfer: " + report.get("startup_wage"));
            city.bind("a".repeat(64)); city.registerFacility(STORE, "SHOP", 0, 0, "Original isolated shop");
            check(city.bindFiniteFoodSupplier(STORE, SUPPLIER), "The actual native city owner retains explicit finite enrollment");
            foodOwner.setDirty(); societyOwner.setDirty(); storage.save(); IOUtilities.waitUntilIOWorkerComplete();
            var offer = food.quoteCitySupply(SUPPLIER, STORE, door, BREAD, 8, 32, driver::equals);
            check(offer != null, "The existing original driver and finite stock must quote one exact delivery"); manifest = offer.manifest();
            initialMoney = food.totalMoney() + city.totalGold(); initialBread = food.totalCommodity(BREAD) + receiverStock(city);
            check(initialMoney == 1001100 && initialBread == 32 && food.business(SUPPLIER).balance() == 998
                            && food.balance(driver) == 102 && city.business(STORE).cash() == 5000
                            && !foodOwner.isDirty() && !societyOwner.isDirty(),
                    "Original fixture baselines must be independently saved: source=" + food.business(SUPPLIER).balance()
                            + ", driver=" + food.balance(driver) + ", food=" + food.totalMoney() + ", city=" + city.totalGold()
                            + ", accountedMoney=" + initialMoney + ", accountedBread=" + initialBread
                            + ", sourceBread=" + sourceStock(food) + ", shopBread=" + receiverStock(city)
                            + ", shopCash=" + city.business(STORE).cash() + ", foodDirty=" + foodOwner.isDirty()
                            + ", societyDirty=" + societyOwner.isDirty());
            report.put("manifest", manifestJson(manifest)); report.put("initial_accounted_money", initialMoney);
            report.put("initial_accounted_bread", initialBread); report.put("driver_materialization_claimed", false);
            report.put("arrival_and_mapping_declared", true);
        }

        void admitSuccessfully() {
            var value = NativeCitySupplySettlement.admit(level, storage, foodOwner, societyOwner, STORE, SUPPLIER, door, true, driver::equals);
            check(manifest.equals(value.manifest()) && value.checkpointVerified(), "Preparation admits and saves the actual original reservation");
            actions.add(action("prepare_reservation", "admit", "RESERVE", true, true, false));
        }

        void declareArrival() {
            check(food.citySupplyEvidence(manifest) == CitySupplyRecovery.Source.RESERVED, "Declared arrival begins with actual reserved cargo");
            var gate = new FoodEconomy.WorkGate() {
                public boolean workAllowed(FoodEconomy.BusinessView business) { return true; }
                public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment) { return true; }
                public boolean deliveryArrived(FoodEconomy.ShipmentView shipment) { return false; }
                public boolean customerPresent(UUID who, String business) { return false; }
                public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest value, FoodEconomy.ShipmentView shipment) { return manifest.equals(value); }
                public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest value, FoodEconomy.ShipmentView shipment) { return manifest.equals(value); }
            };
            food.tick(food.now() + 1, 128, gate); food.tick(food.shipments().getFirst().dueAt(), 128, gate); foodOwner.setDirty();
            check(food.citySupplyEvidence(manifest) == CitySupplyRecovery.Source.READY, "The declared component arrival reaches the original READY state");
        }

        NativeCitySupplySettlement.Step advance() {
            return NativeCitySupplySettlement.advance(level, storage, foodOwner, societyOwner, manifest, FINITE, true);
        }

        void advanceSuccessfully(String name, CitySupplyRecovery.Decision expected) {
            var result = advance();
            check(result.decision() == expected && result.checkpointVerified(), "Normal native save must verify " + name);
            recordStep(name, result);
        }

        void denyDirectoryWrites() throws Exception {
            var denied = EnumSet.copyOf(originalPermissions);
            denied.removeAll(Set.of(PosixFilePermission.OWNER_WRITE, PosixFilePermission.GROUP_WRITE, PosixFilePermission.OTHERS_WRITE));
            Files.setPosixFilePermissions(directory, denied);
            check(Files.getPosixFilePermissions(directory, LinkOption.NOFOLLOW_LINKS).equals(denied), "Actual directory permission denial must take effect");
            permissions.put("blocked", permissionNames(denied));
        }

        void checkPreconditionsAndDenial() throws Exception {
            for (var path : List.of(foodPath, societyPath)) {
                check(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(path), "Existing primaries remain original regular files");
                try (var channel = FileChannel.open(path, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) { channel.force(true); }
            }
            check(!Files.isSameFile(foodPath, societyPath)
                            && FoodSavedData.readPrimary(directory, level.registryAccess()).isPresent()
                            && SocietyServicesStorage.readPrimaryCity(societyPath).isPresent(),
                    "Both unchanged original primary read/force preconditions pass while directory creation is denied");
            String deniedClass = null;
            try {
                Path unexpected = Files.createTempFile(directory, "permission-probe-", ".tmp");
                Files.delete(unexpected);
            } catch (AccessDeniedException expected) { deniedClass = expected.getClass().getName(); }
            check(deniedClass != null, "The real provider must deny creation; privileged or permissive providers cannot qualify");
            report.put("preconditions", Map.of("regular_original_primaries", true, "distinct_primary_files", true,
                    "both_primary_force_succeeded", true, "both_primary_reads_succeeded", true,
                    "temporary_creation_exception", deniedClass, "owner_sha256", primaryHashes()));
        }

        void assertFailedState(Map<String, String> before, int failures) throws Exception {
            check(before.equals(primaryHashes()), "Neither original primary may change after a failed native save");
            check(targetOwner().isDirty() && !(phase.target().equals("food") ? societyOwner : foodOwner).isDirty(),
                    "Failed native target is dirty for retry while the opposite original owner remains clean");
            check(observer.failures.size() == failures, "Every failed native save requires its actual original writer exception");
            for (var observed : observer.failures) check(Boolean.TRUE.equals(observed.get("original_native_writer")),
                    "Only actual SavedData/IOUtilities temporary-file creation exceptions qualify");
            var liveSource = food.citySupplyEvidence(manifest);
            var savedSource = FoodSavedData.primaryCitySupplyEvidence(directory, level.registryAccess(), manifest);
            var liveReceiver = CitySupplyCoordinator.receiverEvidence(city, CitySupplyCoordinator.receipt(manifest));
            var savedReceiver = CitySupplyCoordinator.receiverEvidence(SocietyServicesStorage.readPrimaryCity(societyPath).orElseThrow(), CitySupplyCoordinator.receipt(manifest));
            check(liveSource == switch (phase) {
                case RESERVATION -> CitySupplyRecovery.Source.RESERVED;
                case READY, RECEIVER -> CitySupplyRecovery.Source.READY;
                case ACK -> CitySupplyRecovery.Source.RETIRED;
            }, "Expected actual live target transition must precede its failed save");
            check(savedSource == switch (phase) {
                case RESERVATION -> CitySupplyRecovery.Source.NOT_RESERVED;
                case READY -> CitySupplyRecovery.Source.RESERVED;
                case RECEIVER, ACK -> CitySupplyRecovery.Source.READY;
            }, "Original source primary must retain its exact pretransition state");
            check(liveReceiver == (phase == Phase.RECEIVER || phase == Phase.ACK ? CitySupplyRecovery.Receiver.APPLIED : CitySupplyRecovery.Receiver.NOT_APPLIED)
                            && savedReceiver == (phase == Phase.ACK ? CitySupplyRecovery.Receiver.APPLIED : CitySupplyRecovery.Receiver.NOT_APPLIED),
                    "Receiver memory and original primary retain exactly the tested failed-save boundary");
        }

        SavedData targetOwner() { return phase.target().equals("food") ? foodOwner : societyOwner; }

        void snapshot(String name) throws Exception {
            IOUtilities.waitUntilIOWorkerComplete();
            var folder = Files.createDirectory(evidence.resolve(name));
            Files.copy(foodPath, folder.resolve("food.dat")); Files.copy(societyPath, folder.resolve("society.dat"));
            Files.writeString(folder.resolve("live-food.json"), food.toJson().toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            Files.writeString(folder.resolve("live-city.json"), CityLifeCodec.encode(city), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            var hashes = new LinkedHashMap<String, String>();
            for (String filename : List.of("food.dat", "society.dat", "live-food.json", "live-city.json")) hashes.put(filename, sha(folder.resolve(filename)));
            var row = new LinkedHashMap<String, Object>(); row.put("sha256", hashes);
            row.put("live", state(food, city)); row.put("primary", state(FoodSavedData.readPrimary(directory, level.registryAccess()).orElseThrow().economy(),
                    SocietyServicesStorage.readPrimaryCity(societyPath).orElseThrow()));
            row.put("dirty", Map.of("food", foodOwner.isDirty(), "society", societyOwner.isDirty()));
            snapshots.put(name, row); writeReport();
        }

        Map<String, Object> state(FoodEconomy observedFood, CityLifeState observedCity) {
            var source = observedFood.citySupplyEvidence(manifest);
            var received = CitySupplyCoordinator.receiverEvidence(observedCity, CitySupplyCoordinator.receipt(manifest));
            long pendingPayment = received == CitySupplyRecovery.Receiver.APPLIED && source != CitySupplyRecovery.Source.RETIRED ? manifest.payment() : 0;
            long pendingGoods = pendingPayment == 0 ? 0 : manifest.quantity();
            long accountedMoney = observedFood.totalMoney() + observedCity.totalGold() + pendingPayment;
            long accountedBread = observedFood.totalCommodity(BREAD) + receiverStock(observedCity) - pendingGoods;
            check(accountedMoney == initialMoney && accountedBread == initialBread, "Every observed original state conserves the same accounts and effective cargo ownership");
            var row = new LinkedHashMap<String, Object>(); row.put("source_state", source.name()); row.put("receiver_state", received.name());
            row.put("source_stock", sourceStock(observedFood)); row.put("receiver_stock", receiverStock(observedCity));
            row.put("source_balance", observedFood.business(SUPPLIER).balance()); row.put("driver_balance", observedFood.balance(driver));
            row.put("shop_cash", observedCity.business(STORE).cash()); row.put("food_total_money", observedFood.totalMoney());
            row.put("city_total_money", observedCity.totalGold()); row.put("external_outflow", observedCity.externalOutflow());
            row.put("completed_deliveries", observedFood.completedDeliveries()); row.put("shipment_count", observedFood.shipments().size());
            row.put("pending_manifest", observedFood.pendingCitySupply(STORE) == null ? null : manifestJson(observedFood.pendingCitySupply(STORE)));
            row.put("latest_ack", observedFood.latestCitySupplyAcknowledgement(STORE) == null ? null : manifestJson(observedFood.latestCitySupplyAcknowledgement(STORE)));
            row.put("receiver_receipt", observedCity.business(STORE).lastFoodIntake());
            row.put("pending_receiver_payment", pendingPayment); row.put("accounted_money", accountedMoney); row.put("accounted_bread", accountedBread);
            return row;
        }

        Map<String, String> primaryHashes() throws Exception { return Map.of("food", sha(foodPath), "society", sha(societyPath)); }
        void recordStep(String name, NativeCitySupplySettlement.Step result) {
            actions.add(action(name, "advance", result.decision().name(), result.checkpointVerified(), result.foodChanged(), result.cityChanged()));
        }
        void attachObserver() { observer.start(); ((Logger) LogManager.getRootLogger()).addAppender(observer); observerAttached = true; }
        void detachObserver() {
            if (observerAttached) { ((Logger) LogManager.getRootLogger()).removeAppender(observer); observer.stop(); observerAttached = false; }
        }
        void restorePermissions() throws Exception {
            Files.setPosixFilePermissions(directory, originalPermissions);
            var restored = Files.getPosixFilePermissions(directory, LinkOption.NOFOLLOW_LINKS);
            check(restored.equals(originalPermissions), "Cleanup must restore the exact original native directory permissions");
            permissions.put("restored", permissionNames(restored)); report.put("permissions_restored", true);
        }
        void writeReport() throws Exception {
            Files.writeString(evidence.resolve("result.json"), new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n", StandardCharsets.UTF_8);
        }
        @Override public void close() throws Exception {
            try { IOUtilities.waitUntilIOWorkerComplete(); } finally {
                try { restorePermissions(); } finally { detachObserver(); }
            }
        }
    }

    /** Passive capture of the native writer's actual caught IOException. */
    private static final class NativeFailureObserver extends AbstractAppender {
        final Path directory, target;
        final List<Map<String, Object>> failures = new CopyOnWriteArrayList<>();
        final List<String> traces = new CopyOnWriteArrayList<>();
        volatile String action = "unarmed";
        NativeFailureObserver(Path directory, Path target, UUID run) {
            super("city-food-save-failure-" + run, null, null, true);
            this.directory = directory; this.target = target;
        }
        @Override public void append(LogEvent event) {
            if (!(event.getThrown() instanceof AccessDeniedException exception) || exception.getFile() == null) return;
            var path = Path.of(exception.getFile()).toAbsolutePath().normalize();
            if (!directory.equals(path.getParent())) return;
            var stack = Arrays.stream(exception.getStackTrace()).map(StackTraceElement::toString).toList();
            boolean foodWriter = path.getFileName().toString().startsWith(target.getFileName().toString())
                    && path.getFileName().toString().endsWith(".neoforge-tmp")
                    && stack.stream().anyMatch(row -> row.contains("net.neoforged.neoforge.common.IOUtilities.atomicWrite"))
                    && stack.stream().anyMatch(row -> row.contains("net.minecraft.world.level.saveddata.SavedData.lambda$save$"));
            boolean societyWriter = target.getFileName().toString().equals(SOCIETY_NAME + ".dat")
                    && path.getFileName().toString().startsWith(".hg-society-") && path.getFileName().toString().endsWith(".tmp")
                    && stack.stream().anyMatch(row -> row.contains("com.huntersandgates.society.AtomicSocietySave.write"))
                    && stack.stream().anyMatch(row -> row.contains("net.minecraft.world.level.saveddata.SavedData.") && row.contains("huntersgates$atomicSocietyFile"));
            boolean nativeWriter = (foodWriter || societyWriter)
                    && stack.stream().anyMatch(row -> row.contains("java.nio.file.Files.createTempFile"));
            var row = new LinkedHashMap<String, Object>(); row.put("action", action); row.put("exception_class", exception.getClass().getName());
            row.put("file", path.toString()); row.put("target_primary", target.toString()); row.put("original_native_writer", nativeWriter);
            row.put("writer", societyWriter ? "AtomicSocietySave.write" : foodWriter ? "IOUtilities.atomicWrite" : "unrecognized");
            row.put("logger", event.getLoggerName()); row.put("thread", event.getThreadName()); row.put("message", event.getMessage().getFormattedMessage());
            row.put("stack", stack);
            var trace = new java.io.StringWriter(); exception.printStackTrace(new java.io.PrintWriter(trace));
            traces.add(trace.toString()); failures.add(row);
        }
    }

    private static Map<String, Object> action(String name, String call, String decision, boolean verified, boolean foodChanged, boolean cityChanged) {
        return Map.of("name", name, "call", call, "decision", decision, "checkpoint_verified", verified,
                "food_changed", foodChanged, "city_changed", cityChanged);
    }
    private static Map<String, Object> manifestJson(FoodEconomy.CitySupplyManifest value) {
        var row = new LinkedHashMap<String, Object>(); row.put("shipment_id", value.shipmentId()); row.put("sequence", value.sequence());
        row.put("source", value.source()); row.put("destination", value.destination()); row.put("commodity", value.commodity());
        row.put("quantity", value.quantity()); row.put("payment", value.payment());
        row.put("position", Map.of("dimension", value.position().dimension(), "x", value.position().x(), "y", value.position().y(), "z", value.position().z()));
        return row;
    }
    private static int sourceStock(FoodEconomy food) { return food.business(SUPPLIER).stock().getOrDefault(BREAD, 0); }
    private static int receiverStock(CityLifeState city) { return city.business(STORE).stock().getOrDefault(CityLifeState.Good.BREAD, 0); }
    private static List<String> permissionNames(Set<PosixFilePermission> value) { return value.stream().map(Enum::name).sorted().toList(); }
    private static String sha(Path path) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); }
    private static String sha(String text) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
