package com.huntersandgates.test;

import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.CompetitionChronicleSource;
import com.huntersandgates.history.HistoricalRelations;
import com.huntersandgates.history.HistoricalLegacy;
import com.huntersandgates.history.CivicHistoryFacts;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.society.civic.CivicCompetitionState;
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

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void completedPublicChallengeBecomesHistoricalCompetition(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var services = new SocietyServicesState();
        ((SocietyServicesCarrier) (Object) data).hg$setServices(services);
        var state = services.civic();
        UUID rival = new UUID(317, 90);
        UUID challengeId = new UUID(317, 91);
        state.observe(HUNTER, false, "First Hunter", 0, "C", CivicState.LicenseStatus.ACTIVE, 10);
        state.observe(rival, false, "Second Hunter", 0, "C", CivicState.LicenseStatus.ACTIVE, 10);
        state.competitions().enabled(true);
        var challenge = new CivicCompetitionState.Challenge(challengeId, HUNTER, rival, 0,
                10, 17, 5, 3, 4, 2, CivicCompetitionState.Status.OPEN, 0, 0, null, -1);
        helper.assertTrue(state.competitions().start(challenge), "Existing competition ledger accepted both participants");
        helper.assertTrue(CompetitionChronicleSource.project(state, challengeId, SEED).isEmpty(),
                "Open challenge is not completed history");
        var closed = state.competitions().finish(challengeId, 17, 8, 6, 6, 3, true);
        helper.assertTrue(closed != null && closed.status() == CivicCompetitionState.Status.FINISHED &&
                HUNTER.equals(closed.winner()), "Existing competition owner resolved supplied counters");
        helper.assertTrue(CompetitionChronicleSource.project(state, challengeId, SEED).isEmpty(),
                "No actor-linked historical record without verified publication");
        UUID publication = CivicState.derived(challengeId, "competition_result", 17);
        helper.assertTrue(state.publish(publication, CivicState.Topic.COMPETITION, HUNTER, 0, 17,
                "Completed a voluntary challenge.", true), "Existing civic owner published verified competition");
        var event = CompetitionChronicleSource.project(state, challengeId, SEED).orElseThrow();
        var history = WorldChronicle.newWorld(SEED, 10, WorldChronicle.Era.FIRST_AWAKENING, List.of(REGION));
        helper.assertTrue(history.enqueue(event) == WorldChronicle.Offer.QUEUED &&
                history.drain(1).recorded() == 1, "Verified competition enters history exactly once");
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        var loaded = load(data.save(new CompoundTag(), helper.getLevel().registryAccess()),
                helper.getLevel().registryAccess());
        var restored = carrier(loaded).hg$getChronicleSnapshot().chronicle();
        var restoredState = ((SocietyServicesCarrier) (Object) loaded).hg$getServices().civic();
        var view = HistoricalRelations.between(restored, REGION, HUNTER, rival, who -> true).orElseThrow();
        helper.assertTrue(view.completedCompetitions() == 1 &&
                view.status() == HistoricalRelations.Status.UNKNOWN &&
                restoredState.competitions().wins(HUNTER) == 1 &&
                restored.enqueue(event) == WorldChronicle.Offer.ALREADY_RECORDED,
                "History preserves competition without creating a rivalry or additional winner reward");
        restoredState.conceal(rival, true);
        helper.assertTrue(CompetitionChronicleSource.project(restoredState, challengeId, SEED).isEmpty() &&
                HistoricalRelations.between(restored, REGION, HUNTER, rival,
                        who -> !restoredState.registration(who).concealed()).isEmpty(),
                "Current concealment blocks actor-linked relationship disclosure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void civicPublicationCaptureSurvivesRollingNewsEviction(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var services = new SocietyServicesState();
        ((SocietyServicesCarrier) (Object) data).hg$setServices(services);
        var civic = services.civic();
        civic.observe(HUNTER, false, "Archive Hunter", 0, "C", CivicState.LicenseStatus.ACTIVE, 10);
        var history = WorldChronicle.existingWorld(SEED, 10, WorldChronicle.Era.ESTABLISHED, List.of(REGION));
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        // Exercise the actual CivicState publication callback and native-save
        // capture primitive without installing fixture state in the live server.
        civic.bindHistoryPublisher(report -> CivicChronicleSource.project(report, SEED)
                .ifPresent(event -> NativeChronicleRuntime.capture(data, history, event)));
        for (int n = 0; n <= CivicState.MAX_NEWS; n++) {
            UUID source = new UUID(317, 1000 + n);
            helper.assertTrue(civic.publish(source, CivicState.Topic.COMPETITION, HUNTER, 0, 11 + n,
                    "Verified public report", true), "Native ledger accepted each distinct publication");
        }
        helper.assertTrue(civic.news().size() == CivicState.MAX_NEWS &&
                history.pendingCount() == CivicState.MAX_NEWS + 1 &&
                history.captureGap().count() == 0, "History retains publication before rolling news eviction");
        var loaded = load(data.save(new CompoundTag(), helper.getLevel().registryAccess()),
                helper.getLevel().registryAccess());
        var restored = carrier(loaded).hg$getChronicleSnapshot().chronicle();
        helper.assertTrue(restored.pendingCount() == CivicState.MAX_NEWS + 1 &&
                restored.drain(WorldChronicle.MAX_DRAIN_BUDGET).recorded() == WorldChronicle.MAX_DRAIN_BUDGET,
                "Native save retains undrained source records");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void committedAchievementsCreateDisclosedLegacyWithoutRewards(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var services = new SocietyServicesState();
        ((SocietyServicesCarrier) (Object) data).hg$setServices(services);
        var civic = services.civic();
        civic.observe(HUNTER, false, "Legacy Hunter", 0, "C", CivicState.LicenseStatus.ACTIVE, 10);
        var history = WorldChronicle.existingWorld(SEED, 10, WorldChronicle.Era.ESTABLISHED, List.of(REGION));
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        civic.bindHistoryFactPublisher(fact -> NativeChronicleRuntime.captureCommittedFact(data, history, fact, SEED));
        for (int n = 1; n <= CivicHistoryFacts.LEGEND_DISCOVERIES; n++) {
            UUID source = new UUID(317, 2000 + n);
            helper.assertTrue(civic.achievement(source, HUNTER, 0, CivicState.Topic.DISCOVERY, 10 + n, true),
                    "Civic owner accepted distinct disclosed discovery");
            helper.assertTrue(!civic.achievement(source, HUNTER, 0, CivicState.Topic.DISCOVERY, 10 + n, true),
                    "Replayed native receipt cannot generate additional achievement");
        }
        int expected = (int) CivicHistoryFacts.LEGEND_DISCOVERIES;
        helper.assertTrue(history.pendingCount() == expected + 1, "Recognition is queued exactly at the threshold");
        civic.achievement(new UUID(317, 2100), HUNTER, 0, CivicState.Topic.RAID_FAILURE, 21, true);
        civic.achievement(new UUID(317, 2101), HUNTER, 0, CivicState.Topic.RAID_SUCCESS, 22, false);
        civic.publish(new UUID(317, 2102), CivicState.Topic.DISCOVERY, HUNTER, 0, 23,
                "Generic publication is not an individual transaction", true);
        helper.assertTrue(history.pendingCount() == expected + 1,
                "Failures, private awards and general reports cannot add actor-linked successes");
        civic.conceal(HUNTER, true);
        civic.achievement(new UUID(317, 2103), HUNTER, 0, CivicState.Topic.DISCOVERY, 24, true);
        helper.assertTrue(history.pendingCount() == expected + 1, "Anonymous achievement does not expose actor identity");
        civic.conceal(HUNTER, false);
        civic.observe(HUNTER, false, "Legacy Hunter", 0, "B", CivicState.LicenseStatus.ACTIVE, 25);
        civic.observe(HUNTER, false, "Legacy Hunter", 0, "B", CivicState.LicenseStatus.RETIRED, 26);
        civic.observe(HUNTER, false, "Legacy Hunter", 0, "B", CivicState.LicenseStatus.DECEASED, 27);
        helper.assertTrue(history.pendingCount() == expected + 4, "Actual rank and career transitions captured");
        var loaded = load(data.save(new CompoundTag(), helper.getLevel().registryAccess()),
                helper.getLevel().registryAccess());
        var restored = carrier(loaded).hg$getChronicleSnapshot().chronicle();
        var nativeCivic = ((SocietyServicesCarrier) (Object) loaded).hg$getServices().civic();
        helper.assertTrue(restored.drain(WorldChronicle.MAX_DRAIN_BUDGET).recorded() == expected + 4,
                "All committed facts and causal recognition survive native save");
        var view = HistoricalLegacy.view(restored, HUNTER, id -> !nativeCivic.registration(id).concealed()).orElseThrow();
        helper.assertTrue(view.legendary() && view.achievements() == expected &&
                view.career() == HistoricalLegacy.Career.DECEASED &&
                nativeCivic.registration(HUNTER).discoveries() == expected + 1 &&
                nativeCivic.registration(HUNTER).raids() == 0,
                "Legacy is separate from native counters and survives death");
        nativeCivic.conceal(HUNTER, true);
        helper.assertTrue(HistoricalLegacy.view(restored, HUNTER,
                id -> !nativeCivic.registration(id).concealed()).isEmpty(), "Current concealment hides the legacy view");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void guildPoliticsAndPrivateStorySurviveNativeSave(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var services = new SocietyServicesState();
        ((SocietyServicesCarrier) (Object) data).hg$setServices(services);
        var history = WorldChronicle.existingWorld(SEED, 10, WorldChronicle.Era.ESTABLISHED, List.of(REGION));
        carrier(data).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        UUID first = new UUID(317, 5001), second = new UUID(317, 5002);
        var pair = new com.huntersandgates.history.GuildPolitics.Pair(REGION,first,second);
        for (int n=11;n<=13;n++) helper.assertTrue(
                com.huntersandgates.history.GuildPolitics.observe(history,pair,n,
                        com.huntersandgates.history.GuildPolitics.Signal.COOPERATION,true).changed(),
                "Distinct fixture cooperation observations retained");
        UUID root = new UUID(317,5003), actor = new UUID(317,5004), proof = new UUID(317,5005);
        history.observe(new WorldChronicle.Event(root,14,REGION,WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED,
                WorldChronicle.Origin.COMMITTED,WorldChronicle.Visibility.PUBLIC,List.of(),List.of()));
        var type = com.huntersandgates.history.StoryObjectives.Type.SCOUT;
        helper.assertTrue(com.huntersandgates.history.StoryObjectives.accept(history,actor,root,type,14)
                == WorldChronicle.Result.ADDED, "Private fixture objective accepted");
        helper.assertTrue(com.huntersandgates.history.StoryObjectives.surveyed(history,actor,root,type,proof,15)
                == WorldChronicle.Result.ADDED, "Fixture source verified before native checkpoint");
        var saved = load(data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
        var restored = carrier(saved).hg$getChronicleSnapshot().chronicle();
        helper.assertTrue(com.huntersandgates.history.GuildPolitics.current(restored,pair)
                == com.huntersandgates.history.GuildPolitics.Relation.ALLIED, "Alliance rebuilt from persisted evidence");
        helper.assertTrue(com.huntersandgates.history.StoryObjectives.status(restored,actor,root,type)
                == com.huntersandgates.history.StoryObjectives.Status.COMPLETED &&
                com.huntersandgates.history.StoryObjectives.journal(restored,HUNTER,8).isEmpty() &&
                restored.publicPage(0,32).stream().noneMatch(e -> e.kind().name().startsWith("STORY_")),
                "Native save preserves private objective and excludes it from public history");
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
