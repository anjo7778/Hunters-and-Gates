package com.huntersandgates.test;

import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyChronicleGameTests {
    private static final UUID HUNTER = new UUID(317, 1);
    private static final UUID REPORT = new UUID(317, 2);
    private static final long SEED = 42L;
    private static final UUID REGION = CivicChronicleSource.countryRegion(SEED, 0);

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeChronicleSavePreservesRosterAndReplay(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var hunter = new SocietyHunterProfile(HUNTER, null, "Preserved identity", "C", "Tank");
        hunter.marketGold = 2468;
        data.putHunterProfile(hunter);
        var services = new SocietyServicesState();
        ((SocietyServicesCarrier) (Object) data).hg$setServices(services);
        services.civic().observe(HUNTER, false, "Preserved identity", 0, "C",
                CivicState.LicenseStatus.ACTIVE, 10);
        helper.assertTrue(services.civic().achievement(REPORT, HUNTER, 0,
                CivicState.Topic.RAID_SUCCESS, 11, true), "Native civic ledger has a real achievement record");
        var report = services.civic().news().stream().filter(item -> item.id().equals(REPORT))
                .findFirst().orElseThrow();
        var event = CivicChronicleSource.project(report, SEED).orElseThrow();
        var history = WorldChronicle.newWorld(SEED, 10, WorldChronicle.Era.DEVELOPING, List.of(REGION));
        helper.assertTrue(history.observe(event) == WorldChronicle.Result.ADDED, "Actual civic report accepted");
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(saved, helper.getLevel().registryAccess());
        var restored = carrier(loaded).hg$getChronicleSnapshot().chronicle();
        helper.assertTrue(restored != null && history.snapshot().equals(restored.snapshot()),
                "Native chronology round-trip preserves founding metadata and public event");
        helper.assertTrue(restored.observe(event) == WorldChronicle.Result.DUPLICATE,
                "Replayed report cannot create a second historical event");
        helper.assertTrue(loaded.getHunterProfile(HUNTER) != null &&
                loaded.getHunterProfile(HUNTER).marketGold == 2468,
                "Native identity and wallet remain unchanged");
        var loadedServices = ((SocietyServicesCarrier) (Object) loaded).hg$getServices();
        helper.assertTrue(loadedServices != null && loadedServices.civic().registration(HUNTER).raids() == 1,
                "History does not grant or duplicate native civic achievements");
        helper.assertTrue(saved.get(ChronicleStorage.TAG_KEY).equals(
                loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(ChronicleStorage.TAG_KEY)),
                "Save bytes are stable after replay");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeChroniclePendingInboxSurvivesSave(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var history = WorldChronicle.newWorld(SEED, 10, WorldChronicle.Era.FIRST_AWAKENING, List.of(REGION));
        var report = new CivicState.News(REPORT, CivicState.Topic.RESCUE, HUNTER,
                0, 11, "Anonymous Hunter", "Recorded rescue", true, true);
        var event = CivicChronicleSource.project(report, SEED).orElseThrow();
        helper.assertTrue(history.enqueue(event) == WorldChronicle.Offer.QUEUED, "Source accepted into history inbox");
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(saved, helper.getLevel().registryAccess());
        var restored = carrier(loaded).hg$getChronicleSnapshot().chronicle();
        helper.assertTrue(restored != null && restored.pendingCount() == 1 &&
                restored.enqueue(event) == WorldChronicle.Offer.ALREADY_QUEUED, "Pending event survived native save and replay");
        var result = restored.drain(1);
        helper.assertTrue(result.recorded() == 1 && restored.pendingCount() == 0 &&
                restored.publicPage(0, 1).equals(List.of(event)), "Exactly one record is archived");
        var savedAgain = loaded.save(new CompoundTag(), helper.getLevel().registryAccess());
        var finalHistory = carrier(load(savedAgain, helper.getLevel().registryAccess())).hg$getChronicleSnapshot().chronicle();
        helper.assertTrue(finalHistory.enqueue(event) == WorldChronicle.Offer.ALREADY_RECORDED &&
                finalHistory.pendingCount() == 0, "Archived event stays acknowledged across reload");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeChronicleMissingMetadataStaysAbsent(GameTestHelper helper) throws Exception {
        var saved = new HunterSocietySavedData().save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(carrier(loaded).hg$getChronicleSnapshot().status() == ChronicleStorage.Status.ABSENT &&
                !loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).contains(ChronicleStorage.TAG_KEY),
                "Existing worlds are not implicitly given new history");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeChroniclePreservesFutureOrInvalidData(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        ((SocietyServicesCarrier) (Object) data).hg$setServices(new SocietyServicesState());
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        saved.put(ChronicleStorage.TAG_KEY, StringTag.valueOf("future history schema"));
        checkQuarantine(helper, saved);
        var bytes = ChronicleCodec.encode(WorldChronicle.existingWorld(SEED, 10,
                WorldChronicle.Era.ESTABLISHED, List.of(REGION)));
        bytes[7] = (byte) (ChronicleCodec.SCHEMA + 1);
        saved.putByteArray(ChronicleStorage.TAG_KEY, bytes);
        checkQuarantine(helper, saved);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeChronicleReportProvenanceDoesNotLeakOrInventFacts(GameTestHelper helper) {
        var report = new CivicState.News(REPORT, CivicState.Topic.RAID_SUCCESS, HUNTER,
                0, 11, "Anonymous Hunter", "Private details must not be archived", true, true);
        var event = CivicChronicleSource.project(report, SEED).orElseThrow();
        helper.assertTrue(event.kind() == WorldChronicle.Kind.OPERATION_SUCCESS_REPORTED &&
                event.subjects().isEmpty() && event.origin() == WorldChronicle.Origin.COMMITTED,
                "Archive records verified publication rather than a fabricated raid clear or private identity");
        var rumor = new CivicState.News(new UUID(317, 3), CivicState.Topic.DISCOVERY, HUNTER,
                0, 12, "Anonymous Hunter", "Unverified claim", true, false);
        var history = WorldChronicle.newWorld(SEED, 10, WorldChronicle.Era.FIRST_AWAKENING, List.of(REGION));
        helper.assertTrue(history.observe(event) == WorldChronicle.Result.ADDED &&
                history.observe(CivicChronicleSource.project(rumor, SEED).orElseThrow()) == WorldChronicle.Result.ADDED &&
                history.milestone(REGION, WorldChronicle.Kind.RAID_CLEARED).isEmpty() &&
                history.milestone(REGION, WorldChronicle.Kind.DISCOVERY_REPORTED).isEmpty(),
                "Rumors and civic operation reports cannot create actual gameplay milestones");
        helper.assertTrue(CivicChronicleSource.project(new CivicState.News(new UUID(317, 4),
                CivicState.Topic.WARRANT, HUNTER, 0, 13, "Anonymous Hunter",
                "Restricted legal detail", true, true), SEED).isEmpty(),
                "Legal topics are withheld pending specific disclosure review");
        helper.succeed();
    }

    private static void checkQuarantine(GameTestHelper helper, CompoundTag saved) throws Exception {
        var loaded = load(saved, helper.getLevel().registryAccess());
        var history = carrier(loaded).hg$getChronicleSnapshot();
        var services = (SocietyServicesCarrier) (Object) loaded;
        helper.assertTrue(history.status() == ChronicleStorage.Status.QUARANTINED &&
                history.chronicle() == null && services.hg$getServices() != null &&
                services.hg$getQuarantinedServices() == null,
                "History corruption cannot disable existing Society records");
        helper.assertTrue(saved.get(ChronicleStorage.TAG_KEY).equals(
                loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(ChronicleStorage.TAG_KEY)),
                "Unrecognized history tag preserved without modification");
    }

    private static ChronicleCarrier carrier(HunterSocietySavedData data) {
        return (ChronicleCarrier) (Object) data;
    }

    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }
}
