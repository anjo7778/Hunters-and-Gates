package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.NativeDisciplineTalents;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Completed native retirement and empty adopted continuation are disclosed prerequisites.
 * The measured lesson uses the original paid service, without fatigue resets or extra awards.
 * Reopened native files are persistence evidence, not a claimed server-process restart.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRetiredTeachingGameTests {
    private static final String BATCH = "huntersgates_retired_instruction";
    private static final NativeDisciplineTalents.Discipline PHYSICAL = NativeDisciplineTalents.Discipline.PHYSICAL;

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void retiredInstructorPaidLessonKeepsNativeCostsTalentAndRetirementThroughDisk(GameTestHelper helper) throws Exception {
        try (var f = new NativeSocietyLifeGameTests.Fixture(helper); var policy = new Policy(f.server)) {
            f.life.settings(false, false);
            var teacher = f.hunter("Retired paid instructor", 40, 100);
            var pupil = f.hunter("Retired instructor pupil", 35, 500);
            initialize(helper, teacher); initialize(helper, pupil);
            helper.assertTrue(LifeService.changeCareer(f.server, teacher.hunterId, LifeState.Career.INSTRUCTOR),
                    "The original available Hunter first chooses the existing instructor career");
            adopt(helper, pupil); adopt(helper, teacher);
            retire(f, teacher);
            denied(helper, f, pupil, teacher, () -> LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId),
                    "Retired instruction starts off and cannot enroll, charge or award");
            helper.assertTrue(f.life.retiredTeaching(true) && LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId),
                    "Explicit future adoption admits this same compatible retired instructor");
            var before = carrier(pupil).hg$getGrowth(); var teacherBefore = carrier(teacher).hg$getGrowth();
            helper.assertTrue(before.evolution().talents() == null, "The disclosed continuation has no earlier talent work");
            var source = disk(helper, f.data, "before");
            helper.assertTrue(source.getHunterProfile(teacher.hunterId).status == HunterLifeStatus.RETIRED,
                    "The original native file already records completed retirement before tuition");
            long raw = HunterProgressionRules.trainingXp(1, new Random(pupil.hunterId.getMostSignificantBits()
                    ^ teacher.hunterId.getLeastSignificantBits() ^ f.cycle));
            int efficiency = NativeDisciplineTalents.enroll(pupil.hunterId).efficiency(before.evolution().efficiencyPermille(), PHYSICAL);
            helper.assertTrue(LifeService.trainAtAcademy(f.server, pupil.hunterId), "The original academy commits one actual paid retired lesson");
            var after = carrier(pupil).hg$getGrowth(); var talents = after.evolution().talents();
            helper.assertTrue(pupil.marketGold == 455 && teacher.marketGold == 145
                            && pupil.combatFatigue == 8 && teacher.combatFatigue == 2
                            && pupil.trainingSessions == 1 && after.trainingSessions() == 1
                            && after.evolution().progress().equals(before.evolution().progress().award(raw, efficiency)),
                    "One original award, exact finite tuition transfer and both fatigue costs settle once");
            helper.assertTrue(talents != null && talents.disciplines().get(PHYSICAL).earnedPermille() == 1
                            && talents.lastLesson().teacher().equals(teacher.hunterId) && talents.lastLesson().cycle() == f.cycle
                            && teacherBefore.equals(carrier(teacher).hg$getGrowth()),
                    "The original typed paid-source capability improves only the pupil's subsequent learning");
            var biography = f.life.person(teacher.hunterId);
            helper.assertTrue(teacher.status == HunterLifeStatus.RETIRED && !teacher.isAvailable()
                            && !teacher.isAvailableForPublicContract(f.server.overworld().getGameTime())
                            && !biography.active() && !biography.dead() && f.life.publicView(teacher.hunterId).routine() == LifeState.Routine.RETIRED
                            && biography.workDays() == 1 && biography.lastWorkCycle() == f.cycle
                            && !f.life.canRecordProfessionalWork(teacher.hunterId, f.cycle + 1),
                    "The instructor remains retired and excluded from native combat and generic professional work");
            denied(helper, f, pupil, teacher, () -> LifeService.trainAtAcademy(f.server, pupil.hunterId),
                    "Same-cycle replay cannot spend or grant another lesson");
            f.life.retiredTeaching(false);
            denied(helper, f, pupil, teacher, () -> LifeService.trainAtAcademy(f.server, pupil.hunterId),
                    "Pausing instruction immediately denies an existing mentorship");
            f.life.retiredTeaching(true);
            denied(helper, f, pupil, teacher, () -> LifeService.trainAtAcademy(f.server, pupil.hunterId),
                    "Re-enabling cannot replay a completed source");
            var reopened = disk(helper, f.data, "after");
            var loaded = ((SocietyServicesCarrier) (Object) reopened).hg$getServices().life();
            helper.assertTrue(loaded.toJson().equals(f.life.toJson()),
                    "Original disk/factory reopen retains the complete biography, optional policy and paid lesson checkpoints");
            sameProfile(helper, pupil, reopened.getHunterProfile(pupil.hunterId));
            sameProfile(helper, teacher, reopened.getHunterProfile(teacher.hunterId));
            helper.assertTrue(!loaded.canCompleteLesson(pupil.hunterId, teacher.hunterId, f.cycle, true),
                    "The reopened original lesson checkpoint cannot replay the completed paid source");
            com.mojang.logging.LogUtils.getLogger().info("HG_RETIRED_PAID_INSTRUCTION pupil={} teacher={} cycle={} tuition=45 rawXp={} teacherWorkDays={} receipt={} nativeRetired=true",
                    pupil.hunterId, teacher.hunterId, f.cycle, raw, biography.workDays(), talents.lastLesson().event());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void retiredInstructorAdmissionRejectsNativeCommitmentsAndPolicyChangesImmediately(GameTestHelper helper) {
        try (var f = new NativeSocietyLifeGameTests.Fixture(helper)) {
            f.life.settings(false, false);
            var teacher = f.hunter("Retired guarded instructor", 40, 100);
            var pupil = f.hunter("Guarded academy pupil", 35, 500);
            initialize(helper, teacher); initialize(helper, pupil);
            helper.assertTrue(LifeService.changeCareer(f.server, teacher.hunterId, LifeState.Career.INSTRUCTOR), "Original instructor career exists");
            f.life.retiredTeaching(true);
            teacher.retirementRequested = true;
            denied(helper, f, pupil, teacher, () -> LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId),
                    "A pending retirement request is not completed retirement");
            retire(f, teacher);
            helper.assertTrue(LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId), "Exact completed retirement is admitted");
            var state = f.carrier.hg$getServices();
            state.civic().observe(teacher.hunterId, false, teacher.name, 0, teacher.rank, CivicState.LicenseStatus.RETIRED, f.cycle);
            helper.assertTrue(LifeService.hasAvailablePlayerInstructor(f.server, 0), "The current disclosed retired license may support the existing player academy");
            teacher.injuryDaysRemaining = 1;
            unavailable(helper, f, pupil, teacher, "An actual native injury denies retired tuition"); teacher.injuryDaysRemaining = 0;
            teacher.operationalState = HunterOperationalState.RAIDING;
            unavailable(helper, f, pupil, teacher, "An occupied original profile cannot teach"); teacher.operationalState = HunterOperationalState.IDLE;
            teacher.independentActivityGroupId = UUID.randomUUID();
            unavailable(helper, f, pupil, teacher, "An independent native commitment remains exclusive"); teacher.clearIndependentWorldActivity();
            teacher.reservePublicContract(UUID.randomUUID(), UUID.randomUUID(), f.server.overworld().getGameTime() + 100);
            unavailable(helper, f, pupil, teacher, "An original public contract reservation remains exclusive"); teacher.clearPublicContractReservation();
            teacher.combatFatigue = 86;
            unavailable(helper, f, pupil, teacher, "The instructor must pay within the original fatigue ceiling"); teacher.combatFatigue = 0;
            teacher.status = HunterLifeStatus.DEAD;
            unavailable(helper, f, pupil, teacher, "A stale living biography cannot revive an actual native death"); teacher.status = HunterLifeStatus.RETIRED;
            var countries = CountryServer.data(f.server).state();
            countries.migrate(teacher.hunterId, 1, 0, f.cycle);
            unavailable(helper, f, pupil, teacher, "Current original residence overrides the old academy index");
            countries.migrate(teacher.hunterId, 0, 0, f.cycle);
            state.civic().conceal(teacher.hunterId, true);
            helper.assertTrue(!LifeService.hasAvailablePlayerInstructor(f.server, 0), "Concealed retired instructors are not published as available player staff");
            state.civic().conceal(teacher.hunterId, false);
            f.data.allHunterProfiles().remove(teacher);
            try { unavailable(helper, f, pupil, teacher, "A missing native record cannot be replaced by its academy biography"); }
            finally { f.data.putHunterProfile(teacher); }
            var changed = SocietyHunterProfile.load(teacher.save()); changed.status = HunterLifeStatus.ACTIVE;
            f.data.putHunterProfile(changed);
            try { unavailable(helper, f, pupil, teacher, "A different live native state cannot use the old retired biography"); }
            finally { f.data.putHunterProfile(teacher); }
            f.life.retiredTeaching(false);
            unavailable(helper, f, pupil, teacher, "Disable denies stale mentor pointers and historical instructor lists immediately");
            f.life.retiredTeaching(true);
            helper.assertTrue(LifeService.trainAtAcademy(f.server, pupil.hunterId)
                            && pupil.trainingSessions == 1 && pupil.marketGold == 455 && teacher.marketGold == 145,
                    "Restoring only native eligibility permits one original finite lesson");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void retiredInstructionOwnerPhoneUsesCurrentRevisionAndIndependentDefault(GameTestHelper helper) {
        try (var f = new NativeSocietyLifeGameTests.Fixture(helper); var owner = TestHunters.unawakened(helper);
             var visitor = TestHunters.unawakened(helper)) {
            var oldOwner = f.server.getSingleplayerProfile(); f.server.setSingleplayerProfile(owner.player.getGameProfile());
            try {
                var state = f.carrier.hg$getServices(); String before = f.life.toJson();
                var shown = SocietyPortal.handle(owner.player, new SocietyNetwork.Request(1, 0, SocietyView.Page.SETTINGS, 0, "browse", "simulation", "retired instruction"));
                var row = shown.rows().stream().filter(value -> value.id().startsWith("retired-instructors:")).findFirst().orElseThrow();
                helper.assertTrue(!f.life.retiredTeachingEnabled() && before.equals(f.life.toJson())
                                && row.actions().stream().anyMatch(action -> action.verb().equals("retired_teaching_toggle")),
                        "Ordinary owner inspection advertises the independent default without adopting it");
                var denied = SocietyPortal.handle(visitor.player, request(shown.revision(), row.id(), ""));
                helper.assertTrue(denied.status().equals("denied") && before.equals(f.life.toJson()), "A visitor cannot adopt retired teaching");
                var malformed = SocietyPortal.handle(owner.player, request(shown.revision(), row.id(), "unexpected"));
                helper.assertTrue(malformed.status().equals("denied") && before.equals(f.life.toJson()), "A current revision cannot authorize an unrelated value");
                var wrong = SocietyPortal.handle(owner.player, request(shown.revision(), "retired-instructors:-1", ""));
                helper.assertTrue(wrong.status().equals("denied") && before.equals(f.life.toJson()), "The row binds the exact original policy revision");
                long revision = state.policyRevision();
                var applied = SocietyPortal.handle(owner.player, request(shown.revision(), row.id(), ""));
                helper.assertTrue(applied.status().equals("applied") && f.life.retiredTeachingEnabled() && state.policyRevision() == revision + 1,
                        "One actual owner action adopts the future policy on the existing saved owner");
                String adopted = f.life.toJson();
                var replay = SocietyPortal.handle(owner.player, request(shown.revision(), row.id(), ""));
                helper.assertTrue(replay.status().equals("conflict") && adopted.equals(f.life.toJson()), "Replayed network requests cannot toggle the newly adopted policy");
                var paused = SocietyPortal.handle(owner.player, request(applied.revision(), "retired-instructors:" + state.policyRevision(), ""));
                helper.assertTrue(paused.status().equals("applied") && !f.life.retiredTeachingEnabled()
                                && f.life.toJson().contains("\"retiredTeaching\":false"), "Pausing retains explicit adoption in the same original record");
            } finally { f.server.setSingleplayerProfile(oldOwner); }
        }
        helper.succeed();
    }

    private static SocietyNetwork.Request request(long revision, String target, String value) {
        return new SocietyNetwork.Request(2, revision, SocietyView.Page.SETTINGS, 0, "retired_teaching_toggle", target, value);
    }
    private static void retire(NativeSocietyLifeGameTests.Fixture f, SocietyHunterProfile teacher) {
        teacher.status = HunterLifeStatus.RETIRED; teacher.retirementRequested = false;
        teacher.operationalState = HunterOperationalState.IDLE;
        f.life.observe(teacher.hunterId, f.cycle, teacher.trainingSessions, teacher.raids, false, false, 0, LifeState.Routine.RETIRED);
    }
    private static void initialize(GameTestHelper helper, SocietyHunterProfile profile) {
        // The native loader admits ambition 1..100; finish the controlled constructor before measuring persistence.
        profile.ambition = 1;
        HunterReputationManager.ensureNpcDossier(profile);
        var before = profile.save();
        helper.assertTrue(!HunterReputationManager.ensureNpcDossier(profile) && before.equals(profile.save()),
                "Native dossier initialization completes before controlled measured work");
    }
    private static void adopt(GameTestHelper helper, SocietyHunterProfile profile) {
        NativeSocietyGrowthBridge.enroll(profile); var original = carrier(profile).hg$getGrowth();
        helper.assertTrue(original != null, "Original registered native growth owner exists");
        var continued = original.enableEvolution(profile.level, profile.xp, profile.power, profile.trainingSessions, profile.raids, profile.wins);
        var saved = profile.save(); saved.put(NativeGrowthCodec.TAG_KEY, NativeGrowthCodec.write(continued));
        NativeSocietyGrowthBridge.readProfile(profile, saved);
    }
    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) { return (NativeGrowthCarrier) (Object) profile; }
    private static void sameProfile(GameTestHelper helper, SocietyHunterProfile original, SocietyHunterProfile reopened) {
        var expected = original.save(); var actual = reopened.save();
        var fields = new java.util.TreeSet<>(expected.getAllKeys()); fields.addAll(actual.getAllKeys());
        var changed = fields.stream().filter(key -> !java.util.Objects.equals(expected.get(key), actual.get(key))).toList();
        for (String key : changed) com.mojang.logging.LogUtils.getLogger().info(
                "HG_RETIRED_NATIVE_REOPEN_DIFFERENCE hunter={} field={} before={} reopened={}",
                original.hunterId, key, expected.get(key), actual.get(key));
        helper.assertTrue(changed.isEmpty(), "The reopened original " + original.name + " profile retains every native field; changed: " + changed);
    }
    private static void unavailable(GameTestHelper helper, NativeSocietyLifeGameTests.Fixture f,
                                    SocietyHunterProfile pupil, SocietyHunterProfile teacher, String reason) {
        denied(helper, f, pupil, teacher, () -> LifeService.trainAtAcademy(f.server, pupil.hunterId), reason);
        helper.assertTrue(!LifeService.hasAvailablePlayerInstructor(f.server, 0), reason + "; public player academy also denies availability");
    }
    private static void denied(GameTestHelper helper, NativeSocietyLifeGameTests.Fixture f, SocietyHunterProfile pupil,
                               SocietyHunterProfile teacher, BooleanSupplier action, String reason) {
        var pupilBefore = pupil.save(); var teacherBefore = teacher.save(); String lifeBefore = f.life.toJson();
        helper.assertTrue(!action.getAsBoolean() && pupilBefore.equals(pupil.save()) && teacherBefore.equals(teacher.save())
                        && lifeBefore.equals(f.life.toJson()), reason);
    }
    @SuppressWarnings("unchecked") private static HunterSocietySavedData disk(GameTestHelper helper, HunterSocietySavedData owner, String phase) throws Exception {
        Path directory = Path.of("retired-teaching-evidence", phase + "-" + UUID.randomUUID()).toAbsolutePath();
        Files.createDirectories(directory); var registries = helper.getLevel().registryAccess();
        var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
        owner.setDirty(); writer.set("hunter_society", owner); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
        var member = HunterSocietySavedData.class.getDeclaredField("FACTORY"); member.setAccessible(true);
        var factory = (SavedData.Factory<HunterSocietySavedData>) member.get(null);
        var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
        var reopened = reader.get(factory, "hunter_society");
        helper.assertTrue(Files.isRegularFile(directory.resolve("hunter_society.dat")) && reopened != null
                        && reopened.getSimulationCycle() == owner.getSimulationCycle(), "Actual original native files reopen at the same cycle");
        com.mojang.logging.LogUtils.getLogger().info("HG_RETIRED_NATIVE_FILE phase={} path={}", phase, directory);
        return reopened;
    }
    private static final class Policy implements AutoCloseable {
        final MinecraftServer server;
        final Map<EvolutionPolicy.Feature, Boolean> prior = new EnumMap<>(EvolutionPolicy.Feature.class);
        Policy(MinecraftServer server) {
            this.server = server;
            for (var feature : List.of(EvolutionPolicy.Feature.NPC_GROWTH, EvolutionPolicy.Feature.NPC_TALENTS)) {
                prior.put(feature, EvolutionPolicyServer.snapshot(server).policy().enabled(feature)); set(feature, true);
            }
        }
        void set(EvolutionPolicy.Feature feature, boolean enabled) {
            var current = EvolutionPolicyServer.snapshot(server).policy();
            if (current.enabled(feature) != enabled) EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), current.revision(), feature, enabled);
        }
        @Override public void close() { prior.forEach(this::set); }
    }
    private NativeSocietyRetiredTeachingGameTests() {}
}
