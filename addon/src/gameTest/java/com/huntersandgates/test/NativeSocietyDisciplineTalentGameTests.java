package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.immersion.FirstAidPolicy;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.society.NativeDisciplineTalents;
import com.huntersandgates.society.NativeEvolutionPresentation;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.IOUtilities;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Controlled prerequisites: actual registered original profiles, native bootstrap,
 * funded local compatible instructors and adopted continuation; prescribed new
 * Society cycles/fatigue readiness between independent lesson samples. No fixture
 * writes a talent receipt or earned improvement. Every measured lesson uses the
 * production academy; medical evidence uses real hostile damage, quiet ticks and
 * native healing. Native SavedData files are reopened, not claimed as JVM restarts.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDisciplineTalentGameTests {
    private static final String ACADEMY = "native_discipline_academy";
    private static final String MEDICAL = "native_discipline_medical";
    private static final NativeDisciplineTalents.Discipline PHYSICAL = NativeDisciplineTalents.Discipline.PHYSICAL;
    private static final NativeDisciplineTalents.Discipline HEALING = NativeDisciplineTalents.Discipline.HEALING;
    private static final Set<MedicalFixture> ACTIVE = new LinkedHashSet<>();
    private static final int QUIET = FirstAidPolicy.COMBAT_QUIET_TICKS + 5;

    @BeforeBatch(batch = MEDICAL) public static void prepareMedical(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = MEDICAL) public static void closeMedical(ServerLevel level) {
        for (var fixture : List.copyOf(ACTIVE)) fixture.closeUnchecked();
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @GameTest(template = "empty", batch = ACADEMY, timeoutTicks = 100)
    public static void originalPaidLessonsImproveOnlySubsequentLearningAndSurviveNativeDiskReplacement(GameTestHelper helper) throws Exception {
        try (var f = new AcademyFixture(helper)) {
            UUID teacher = f.hunter("Actual compatible instructor", 40, 100, "Fighter", LifeState.Specialty.FRONTLINE);
            UUID pupil = f.hunter("Actual discipline pupil", 35, 500, "Fighter", LifeState.Specialty.FRONTLINE);
            f.mentor(pupil, teacher);
            var enrolled = growth(f.profile(pupil));
            helper.assertTrue(enrolled.evolution().talents() == null, "The existing enrolled XP and scalar have no invented historical talent source");
            f.nextCycle(pupil, teacher); f.assertPaid(pupil, teacher, true, 1);
            var first = growth(f.profile(pupil));
            helper.assertTrue(first.evolution().efficiencyPermille() == enrolled.evolution().efficiencyPermille()
                            && first.growth().equals(enrolled.growth()) && first.curve().equals(enrolled.curve()),
                    "The new discipline preserves the exact frozen legacy aptitude scalar and original rank/curve evidence");
            f.assertDenied(pupil, teacher, () -> LifeService.trainAtAcademy(f.base.server, pupil), "Same-cycle lesson replay");
            f.nextCycle(pupil, teacher); f.assertPaid(pupil, teacher, true, 2);
            f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, false);
            f.nextCycle(pupil, teacher); f.assertPaid(pupil, teacher, false, 2);
            var disabled = growth(f.profile(pupil));
            helper.assertTrue(disabled.evolution().talents().lastLesson().trainingSessions() == 3,
                    "The actual disabled paid source is consumed without banking an improvement");
            f.reopen();
            f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, true);
            f.assertDenied(pupil, teacher, () -> LifeService.trainAtAcademy(f.base.server, pupil), "Disk reload and option re-enable cannot replay disabled work");
            f.replaceNativeRecord(pupil);
            helper.assertTrue(disabled.equals(growth(f.profile(pupil))), "An actual original profile replacement preserves stable UUID, learned talents and exact canonical XP");
            f.nextCycle(pupil, teacher); f.assertPaid(pupil, teacher, true, 3);
            helper.assertTrue(f.profile(pupil).marketGold == 320 && f.profile(teacher).marketGold == 280
                            && f.profile(pupil).trainingSessions == 4 && f.life().person(pupil).lessons() == 4
                            && f.profile(pupil).raids == 0 && f.profile(pupil).wins == 0,
                    "Four actual payments conserve 600 native gold and create only four original training outcomes");
            f.log("paid-disk-replacement", pupil, teacher);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = ACADEMY, timeoutTicks = 100)
    public static void ownerInspectionReadsOnlyAdoptedTalentRatesAndPreservesPublicRegistration(GameTestHelper helper) throws Exception {
        try (var f = new AcademyFixture(helper); var owner = TestHunters.unawakened(helper); var visitor = TestHunters.unawakened(helper)) {
            var previousOwner = f.base.server.getSingleplayerProfile();
            try {
                f.base.server.setSingleplayerProfile(owner.player.getGameProfile());
                UUID pupil = f.hunter("Inspection pupil " + UUID.randomUUID().toString().substring(0, 8), 35, 500, "Fighter", LifeState.Specialty.FRONTLINE);
                UUID teacher = f.hunter("Inspection instructor", 40, 100, "Fighter", LifeState.Specialty.FRONTLINE);
                f.mentor(pupil, teacher);
                CompoundTag beforeLesson = f.profile(pupil).save();
                var initial = NativeEvolutionPresentation.ownerView(owner.player, f.profile(pupil));
                helper.assertTrue(initial != null && initial.disciplines() == null
                                && initial.equals(NativeEvolutionPresentation.ownerView(owner.player, f.profile(pupil)))
                                && beforeLesson.equals(f.profile(pupil).save()) && growth(f.profile(pupil)).evolution().talents() == null,
                        "Repeated owner inspection leaves an unadopted talent owner absent and the complete original profile unchanged");

                f.nextCycle(pupil, teacher); f.assertPaid(pupil, teacher, true, 1);
                CompoundTag pupilAfter = f.profile(pupil).save(), teacherAfter = f.profile(teacher).save();
                var evolution = growth(f.profile(pupil)).evolution(); var talents = evolution.talents();
                var active = NativeEvolutionPresentation.ownerView(owner.player, f.profile(pupil));
                helper.assertTrue(active != null && active.growthActive() && active.disciplines() != null
                                && active.disciplines().equals(new SocietyView.DisciplineInspection(
                                talents.efficiency(evolution.efficiencyPermille(), PHYSICAL),
                                talents.efficiency(evolution.efficiencyPermille(), NativeDisciplineTalents.Discipline.WEAPON_TECHNIQUE),
                                talents.efficiency(evolution.efficiencyPermille(), NativeDisciplineTalents.Discipline.ARCANE),
                                talents.efficiency(evolution.efficiencyPermille(), HEALING), true)),
                        "Only the actual paid lesson's stored native owner supplies four effective rates including its unchanged frozen base");
                helper.assertTrue(NativeEvolutionPresentation.ownerView(visitor.player, f.profile(pupil)) == null
                                && NativeEvolutionPresentation.ownerView(owner.player, SocietyHunterProfile.load(pupilAfter.copy())) == null,
                        "An unauthorized real player and a detached same-UUID native profile cannot receive private inspection");

                var ownerRow = f.inspectionRow(owner, pupil); var visitorRow = f.inspectionRow(visitor, pupil);
                var ownerCard = (SocietyView.Dossier) ownerRow.card(); var publicCard = (SocietyView.Dossier) visitorRow.card();
                helper.assertTrue(active.equals(ownerCard.evolution()) && publicCard.evolution() == null
                                && ownerCard.withEvolution(null).equals(publicCard)
                                && ownerRow.lines().size() <= 5 && visitorRow.lines().size() <= 5,
                        "The actual phone portal adds only the typed owner card, preserving public rank/registration and bounded ordinary row text");
                helper.assertTrue(pupilAfter.equals(f.profile(pupil).save()) && teacherAfter.equals(f.profile(teacher).save()),
                        "Private and public reads cannot award XP, change paid funds/fatigue, consume another receipt or reroll either native profile");

                var stored = new SocietyView.DisciplineInspection(active.disciplines().physicalPermille(),
                        active.disciplines().weaponTechniquePermille(), active.disciplines().arcanePermille(), active.disciplines().healingPermille(), false);
                f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, false);
                var talentPaused = NativeEvolutionPresentation.ownerView(owner.player, f.profile(pupil));
                helper.assertTrue(talentPaused.growthActive() && stored.equals(talentPaused.disciplines()),
                        "The independent disabled talent policy reports the same stored rates as paused while original general growth can remain active");
                f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, true); f.policy.set(EvolutionPolicy.Feature.NPC_GROWTH, false);
                var growthPaused = NativeEvolutionPresentation.ownerView(owner.player, f.profile(pupil));
                helper.assertTrue(!growthPaused.growthActive() && stored.equals(growthPaused.disciplines()),
                        "Paused original growth also pauses the stored discipline benefit");
                f.policy.set(EvolutionPolicy.Feature.NPC_GROWTH, true);
                f.base.server.setSingleplayerProfile(visitor.player.getGameProfile());
                helper.assertTrue(NativeEvolutionPresentation.ownerView(owner.player, f.profile(pupil)) == null,
                        "Revoking the actual original world-owner permission immediately removes the private projection");
                f.base.server.setSingleplayerProfile(owner.player.getGameProfile());
                helper.assertTrue(pupilAfter.equals(f.profile(pupil).save()) && teacherAfter.equals(f.profile(teacher).save()),
                        "Policy and permission inspection do not change the original actors or their single paid lesson");
                f.reopen();
                helper.assertTrue(active.equals(NativeEvolutionPresentation.ownerView(owner.player, f.profile(pupil)))
                                && pupil.equals(f.profile(pupil).hunterId),
                        "The original native file and factory reopen the exact same identity and owner inspection without an initialization side effect");

                var absent = pupilAfter.copy(); absent.remove(NativeGrowthCodec.TAG_KEY);
                var unknown = pupilAfter.copy(); unknown.getCompound(NativeGrowthCodec.TAG_KEY).getCompound("evolution").getCompound("talents").putInt("schema", 99);
                var foreign = pupilAfter.copy(); foreign.put(NativeGrowthCodec.TAG_KEY, teacherAfter.get(NativeGrowthCodec.TAG_KEY).copy());
                for (var cold : List.of(absent, unknown, foreign)) {
                    // Negative cold-load prerequisites use the original loader;
                    // no positive talent or receipt is written by the fixture.
                    var loaded = SocietyHunterProfile.load(cold);
                    f.base.data.allHunterProfiles().removeIf(profile -> profile.hunterId.equals(pupil));
                    f.base.data.putHunterProfile(loaded); var beforeRead = loaded.save();
                    helper.assertTrue(growth(loaded) == null && NativeEvolutionPresentation.ownerView(owner.player, loaded) == null
                                    && ((SocietyView.Dossier) f.inspectionRow(owner, pupil).card()).evolution() == null
                                    && beforeRead.equals(loaded.save()),
                            "Absent, unknown-version and foreign native growth stays hidden and unchanged through the real owner portal");
                    if (cold.contains(NativeGrowthCodec.TAG_KEY)) helper.assertTrue(
                            cold.get(NativeGrowthCodec.TAG_KEY).equals(carrier(loaded).hg$getQuarantinedGrowth()),
                            "Unreadable private growth retains the exact original raw native tag");
                }
                System.out.println("HG_NATIVE_TALENT_INSPECTION pupil=" + pupil
                        + " actualPaidLessons=1 ownerOnly=true readOnly=true publicRegistrationUnchanged=true"
                        + " typedRates=4 independentPause=true nativeFileReopen=true hiddenColdControls=3");
            } finally { f.base.server.setSingleplayerProfile(previousOwner); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = ACADEMY, timeoutTicks = 100)
    public static void originalFundsFatigueCompatibilityAndUnknownRawGrowthStillControlTalentAdmission(GameTestHelper helper) throws Exception {
        try (var f = new AcademyFixture(helper)) {
            UUID pupil = f.hunter("Admission pupil", 35, 500, "Fighter", LifeState.Specialty.FRONTLINE);
            UUID teacher = f.hunter("Admission instructor", 40, 100, "Fighter", LifeState.Specialty.FRONTLINE);
            UUID incompatible = f.hunter("Different native specialty", 40, 100, "Healer", LifeState.Specialty.MEDIC);
            LifeService.changeCareer(f.base.server, incompatible, LifeState.Career.INSTRUCTOR);
            f.assertDenied(pupil, incompatible, () -> LifeService.requestMentor(f.base.server, pupil, incompatible), "A different original specialty is not a compatible lesson source");
            f.mentor(pupil, teacher); f.nextCycle(pupil, teacher);
            f.profile(pupil).marketGold = 44;
            f.assertDenied(pupil, teacher, () -> LifeService.trainAtAcademy(f.base.server, pupil), "The original pupil wallet must fund 45 gold");
            f.profile(pupil).marketGold = 500; f.profile(teacher).marketGold = Long.MAX_VALUE;
            f.assertDenied(pupil, teacher, () -> LifeService.trainAtAcademy(f.base.server, pupil), "Native teacher wallet overflow remains denied");
            f.profile(teacher).marketGold = 100; f.profile(pupil).combatFatigue = 76;
            f.assertDenied(pupil, teacher, () -> LifeService.trainAtAcademy(f.base.server, pupil), "Native pupil fatigue remains authoritative");
            f.profile(pupil).combatFatigue = 0; f.profile(teacher).combatFatigue = 86;
            f.assertDenied(pupil, teacher, () -> LifeService.trainAtAcademy(f.base.server, pupil), "Native instructor fatigue remains authoritative");
            f.profile(teacher).combatFatigue = 0;
            f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, false);
            f.assertPaid(pupil, teacher, false, 0);
            helper.assertTrue(growth(f.profile(pupil)).evolution().talents() == null, "Never-enabled work cannot adopt or prefill talents");
            f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, true);
            f.assertDenied(pupil, teacher, () -> LifeService.trainAtAcademy(f.base.server, pupil), "First enabling cannot recover the already consumed lesson");
            f.nextCycle(pupil, teacher); f.assertPaid(pupil, teacher, true, 1);
            var raw = f.profile(pupil).save(); raw.getCompound(NativeGrowthCodec.TAG_KEY).getCompound("evolution").getCompound("talents").putInt("schema", 99);
            var original = raw.get(NativeGrowthCodec.TAG_KEY).copy();
            var loaded = SocietyHunterProfile.load(raw);
            helper.assertTrue(carrier(loaded).hg$getGrowth() == null && original.equals(carrier(loaded).hg$getQuarantinedGrowth()),
                    "The original native loader preserves the exact unknown talent record as quarantine");
            // Controlled cold-load prerequisite: this generated fixture identity is removed before its unreadable saved incarnation is registered.
            f.base.data.allHunterProfiles().removeIf(profile -> profile.hunterId.equals(pupil));
            f.base.data.putHunterProfile(loaded); NativeSocietyGrowthBridge.enroll(loaded);
            f.nextCycle(pupil, teacher);
            helper.assertTrue(LifeService.trainAtAcademy(f.base.server, pupil), "The original unadopted-compatible academy remains an actual paid service");
            helper.assertTrue(carrier(f.profile(pupil)).hg$getGrowth() == null
                            && original.equals(f.profile(pupil).save().get(NativeGrowthCodec.TAG_KEY)),
                    "Actual later work neither replaces unknown raw talents nor rolls a fresh profile");
            f.log("native-admission-and-raw-quarantine", pupil, teacher);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = ACADEMY, timeoutTicks = 100)
    public static void changingOnlyAnAbsentPlayersNativeLevelCannotChangeTheSameActualPaidLesson(GameTestHelper helper) throws Exception {
        try (var f = new AcademyFixture(helper); var player = TestHunters.awakened(helper)) {
            UUID teacher = f.hunter("Counterfactual instructor", 40, 100, "Fighter", LifeState.Specialty.FRONTLINE);
            UUID pupil = f.hunter("Counterfactual pupil", 35, 500, "Fighter", LifeState.Specialty.FRONTLINE);
            f.mentor(pupil, teacher); f.nextCycle(pupil, teacher);
            helper.assertTrue(f.base.server.getPlayerList().getPlayer(player.player.getUUID()) == null,
                    "The compared real native Player capability belongs to an absent player, not an NPC stat input");
            var saved = f.base.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            NativeGrowthState expected = null; long pupilGold = -1, teacherGold = -1;
            try {
                for (double nativePlayerLevel : new double[] {1, 100_000}) {
                    // Two independent branches reopen exactly the same original native baseline.
                    // The earlier branch is discarded; it is not a second reward in one live history.
                    var branch = load(saved.copy(), helper.getLevel().registryAccess());
                    f.base.server.overworld().getDataStorage().set("hunter_society", branch);
                    player.state().Level = nativePlayerLevel;
                    helper.assertTrue(LifeService.trainAtAcademy(f.base.server, pupil), "The same production paid lesson is admitted in the controlled player-level branch");
                    var actual = growth(branch.getHunterProfile(pupil));
                    if (expected == null) {
                        expected = actual; pupilGold = branch.getHunterProfile(pupil).marketGold; teacherGold = branch.getHunterProfile(teacher).marketGold;
                    } else helper.assertTrue(expected.equals(actual) && pupilGold == branch.getHunterProfile(pupil).marketGold
                                    && teacherGold == branch.getHunterProfile(teacher).marketGold,
                            "Changing only the absent player's actual native level changes no talent, XP fraction, source receipt or tuition outcome");
                    helper.assertTrue(branch.getHunterProfile(pupil).combatFatigue == 8 && branch.getHunterProfile(teacher).combatFatigue == 2,
                            "Both controlled branches retain the original fatigue costs");
                }
            } finally { f.base.server.overworld().getDataStorage().set("hunter_society", f.base.data); }
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_DISCIPLINE phase=player-level-independent hunter={} levels=1,100000 unchanged={}", pupil, expected);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = MEDICAL, timeoutTicks = 12_000)
    public static void actualUsefulNativeTreatmentsImproveHealingProspectivelyWithoutDuplicateXpOrPresenceRerolls(GameTestHelper helper) {
        openMedical(helper, f -> f.later(80, () -> {
            f.patient.acknowledgeNativeTeleports();
            // One declared initial capacity permits three actual hostile encounters without manufacturing recovery between them.
            f.patient.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
            f.patient.player.setHealth(40);
            f.hit();
            helper.assertTrue(!f.treat().ok(), "The actual native combat quiet period remains required before useful care");
            f.later(QUIET, () -> {
                f.assertTreatment(true, 1);
                var learned = growth(f.profile());
                CivicService.recordAchievement(f.base.server, UUID.randomUUID(), f.medic, 0, CivicState.Topic.RESCUE, true);
                helper.assertTrue(learned.equals(growth(f.profile())), "A generic public achievement label cannot improve private healing talent");
                f.reopenAndReplaceBody();
                helper.assertTrue(learned.equals(growth(f.profile())) && !f.treat().ok(),
                        "Original native file reopen and physical presence replacement retain the exact learned source and refuse replay");
                f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, false); f.base.data.nextSimulationCycle();
                f.hit();
                f.later(QUIET, () -> {
                    f.assertTreatment(false, 1);
                    var consumed = growth(f.profile());
                    f.policy.set(EvolutionPolicy.Feature.NPC_TALENTS, true);
                    helper.assertTrue(!f.treat().ok() && consumed.equals(growth(f.profile())), "Re-enabling cannot bank the disabled actual treatment");
                    f.base.data.nextSimulationCycle(); f.hit();
                    f.later(QUIET, () -> {
                        f.assertTreatment(true, 2);
                        f.log(); f.finish();
                    });
                });
            });
        }));
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) { return (NativeGrowthCarrier) (Object) profile; }
    private static NativeGrowthState growth(SocietyHunterProfile profile) { return carrier(profile).hg$getGrowth(); }
    private static long earned(NativeGrowthState value, NativeDisciplineTalents.Discipline discipline) {
        return value.evolution().talents() == null ? 0 : value.evolution().talents().disciplines().get(discipline).earnedPermille();
    }
    private static void adopt(GameTestHelper helper, SocietyHunterProfile profile) {
        NativeSocietyGrowthBridge.enroll(profile);
        var original = growth(profile); helper.assertTrue(original != null, "The actual registered original Hunter can enroll");
        var continued = original.enableEvolution(profile.level, profile.xp, profile.power, profile.trainingSessions, profile.raids, profile.wins);
        var saved = profile.save(); saved.put(NativeGrowthCodec.TAG_KEY, NativeGrowthCodec.write(continued));
        NativeSocietyGrowthBridge.readProfile(profile, saved);
        helper.assertTrue(growth(profile).evolution().talents() == null, "The disclosed original continuation prerequisite has no prelearned talents");
    }
    private static HunterSocietySavedData load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) throws Exception {
        var loader = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
        loader.setAccessible(true); return (HunterSocietySavedData) loader.invoke(null, tag, registries);
    }
    @SuppressWarnings("unchecked") private static HunterSocietySavedData disk(GameTestHelper helper, HunterSocietySavedData owner) throws Exception {
        Path directory = Files.createTempDirectory("hg-native-discipline-");
        try {
            var registries = helper.getLevel().registryAccess();
            var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            owner.setDirty(); writer.set("hunter_society", owner); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var member = HunterSocietySavedData.class.getDeclaredField("FACTORY"); member.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) member.get(null);
            var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            var reopened = reader.get(factory, "hunter_society");
            helper.assertTrue(Files.isRegularFile(directory.resolve("hunter_society.dat")) && reopened != null
                            && reopened.getSimulationCycle() == owner.getSimulationCycle(),
                    "Fresh native file storage and the original native factory reopen this exact Society cycle");
            return reopened;
        } finally {
            IOUtilities.waitUntilIOWorkerComplete();
            try (var paths = Files.walk(directory)) { for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path); }
        }
    }

    private static final class Policy implements AutoCloseable {
        final MinecraftServer server;
        final Map<EvolutionPolicy.Feature, Boolean> original = new EnumMap<>(EvolutionPolicy.Feature.class);
        Policy(MinecraftServer server) {
            this.server = server;
            for (var feature : List.of(EvolutionPolicy.Feature.NPC_GROWTH, EvolutionPolicy.Feature.NPC_TALENTS, EvolutionPolicy.Feature.NPC_SYSTEMS))
                original.put(feature, EvolutionPolicyServer.enabled(server, feature));
            set(EvolutionPolicy.Feature.NPC_GROWTH, true); set(EvolutionPolicy.Feature.NPC_TALENTS, true);
            set(EvolutionPolicy.Feature.NPC_SYSTEMS, false);
        }
        void set(EvolutionPolicy.Feature feature, boolean value) {
            var policy = EvolutionPolicyServer.snapshot(server).policy();
            if (policy.enabled(feature) != value) EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), policy.revision(), feature, value);
        }
        @Override public void close() { original.forEach(this::set); }
    }

    private static final class AcademyFixture implements AutoCloseable {
        final GameTestHelper helper; final NativeSocietyLifeGameTests.Fixture base; final Policy policy;
        final Set<UUID> ids = new LinkedHashSet<>(); final Field cycle;
        AcademyFixture(GameTestHelper helper) throws Exception {
            this.helper = helper; base = new NativeSocietyLifeGameTests.Fixture(helper); base.life.settings(false, false);
            policy = new Policy(base.server); cycle = HunterSocietySavedData.class.getDeclaredField("simulationCycle"); cycle.setAccessible(true);
        }
        LifeState life() { return SocietyServices.state(base.server).life(); }
        SocietyHunterProfile profile(UUID id) { return base.data.getHunterProfile(id); }
        SocietyView.Row inspectionRow(TestHunters viewer, UUID id) {
            var snapshot = SocietyPortal.handle(viewer.player, new SocietyNetwork.Request(1, 0, SocietyView.Page.HUNTERS,
                    0, "browse", "all", profile(id).name));
            helper.assertTrue(snapshot.healthy(), "The actual original Hunter directory is readable");
            var row = snapshot.rows().stream().filter(value -> value.id().equals(id.toString())).findFirst()
                    .orElseThrow(() -> new AssertionError("The native fixture identity is absent from its actual directory query"));
            helper.assertTrue(row.card() instanceof SocietyView.Dossier, "The native directory uses its original typed dossier");
            return row;
        }
        UUID hunter(String name, int level, long gold, String hunterClass, LifeState.Specialty specialty) {
            var p = new SocietyHunterProfile(UUID.randomUUID(), null, name, "E", hunterClass);
            p.level = level; p.potential = 50; p.discipline = 75; p.awakeningPower = 100; p.powerCeiling = 500;
            p.marketGold = gold; p.combatFatigue = 0; p.markIndependent(); HunterProgressionRules.recalculatePower(p);
            base.data.putHunterProfile(p); ids.add(p.hunterId);
            life().enroll(p.hunterId, LifeState.Career.HUNTER, specialty, "Learn", false, 24, false, base.cycle, 0, 0);
            life().observe(p.hunterId, base.cycle, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
            var countries = CountryServer.data(base.server).state(); var capital = countries.country(0).cities().getFirst();
            countries.enroll(p.hunterId, false, p.country, capital.x(), capital.z(), true, null, base.cycle);
            adopt(helper, p); return p.hunterId;
        }
        void mentor(UUID pupil, UUID teacher) {
            helper.assertTrue(LifeService.changeCareer(base.server, teacher, LifeState.Career.INSTRUCTOR)
                            && LifeService.requestMentor(base.server, pupil, teacher),
                    "The actual original compatible instructor and native level gap admit this pupil");
        }
        void nextCycle(UUID... participants) {
            for (var id : participants) profile(id).combatFatigue = 0;
            base.data.nextSimulationCycle();
        }
        void assertPaid(UUID pupilId, UUID teacherId, boolean talent, long expectedImprovement) {
            var pupil = profile(pupilId); var teacher = profile(teacherId); var before = growth(pupil);
            long sourceCycle = base.data.getSimulationCycle(), oldTraining = pupil.trainingSessions;
            long pupilGold = pupil.marketGold, teacherGold = teacher.marketGold, tuition = 5L + teacher.level;
            int pupilFatigue = pupil.combatFatigue, teacherFatigue = teacher.combatFatigue;
            long raw = HunterProgressionRules.trainingXp(1, new Random(pupilId.getMostSignificantBits() ^ teacherId.getLeastSignificantBits() ^ sourceCycle));
            var priorTalents = before.evolution().talents() == null ? NativeDisciplineTalents.enroll(pupilId) : before.evolution().talents();
            int efficiency = talent ? priorTalents.efficiency(before.evolution().efficiencyPermille(), PHYSICAL) : before.evolution().efficiencyPermille();
            helper.assertTrue(LifeService.trainAtAcademy(base.server, pupilId), "The original paid native lesson completes");
            var after = growth(profile(pupilId));
            helper.assertTrue(after.evolution().progress().equals(before.evolution().progress().award(raw, efficiency))
                            && earned(after, PHYSICAL) == expectedImprovement,
                    "The single actual native award uses the previous discipline efficiency; only the committed lesson improves future learning");
            helper.assertTrue(profile(pupilId).marketGold == pupilGold - tuition && profile(teacherId).marketGold == teacherGold + tuition
                            && profile(pupilId).combatFatigue == pupilFatigue + 8 && profile(teacherId).combatFatigue == teacherFatigue + 2
                            && profile(pupilId).trainingSessions == oldTraining + 1 && after.trainingSessions() == oldTraining + 1,
                    "The original wallet transfer, both fatigue costs and training checkpoint settle exactly once");
            if (after.evolution().talents() != null) helper.assertTrue(after.evolution().talents().lastLesson() != null
                            && after.evolution().talents().lastLesson().cycle() == sourceCycle
                            && after.evolution().talents().lastLesson().teacher().equals(teacherId),
                    "The talent checkpoint binds this exact original instructor and committed source cycle");
        }
        void assertDenied(UUID pupil, UUID teacher, java.util.function.BooleanSupplier action, String reason) {
            var pupilBefore = profile(pupil).save(); var teacherBefore = profile(teacher).save();
            helper.assertTrue(!action.getAsBoolean() && pupilBefore.equals(profile(pupil).save()) && teacherBefore.equals(profile(teacher).save()), reason);
        }
        void reopen() throws Exception {
            var reopened = disk(helper, base.data);
            for (var id : ids) {
                var before = profile(id); var loaded = reopened.getHunterProfile(id);
                helper.assertTrue(loaded != null && loaded != before && loaded.hunterId.equals(id)
                                && growth(before).equals(growth(loaded)) && before.marketGold == loaded.marketGold
                                && before.trainingSessions == loaded.trainingSessions && before.combatFatigue == loaded.combatFatigue,
                        "The original native file retains UUID, XP, talent, paid funds, fatigue and training together");
                base.data.putHunterProfile(loaded);
            }
            base.carrier.hg$setServices(((SocietyServicesCarrier) (Object) reopened).hg$getServices());
        }
        void replaceNativeRecord(UUID id) {
            var before = growth(profile(id)); var save = profile(id).save(); save.remove(NativeGrowthCodec.TAG_KEY);
            var replacement = SocietyHunterProfile.load(save);
            helper.assertTrue(growth(replacement) == null, "The declared original replacement initially has no addon extension");
            base.data.putHunterProfile(replacement);
            helper.assertTrue(profile(id) == replacement && before.equals(growth(replacement)), "The original identity-preservation hook carries the existing talent forward");
        }
        void log(String phase, UUID pupil, UUID teacher) {
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_DISCIPLINE phase={} pupil={} teacher={} pupilGold={} teacherGold={} growth={}",
                    phase, pupil, teacher, profile(pupil).marketGold, profile(teacher).marketGold, growth(profile(pupil)));
        }
        @Override public void close() throws Exception {
            try { base.data.allHunterProfiles().removeIf(profile -> ids.contains(profile.hunterId)); cycle.setLong(base.data, base.cycle); base.close(); }
            finally { policy.close(); }
        }
    }

    @FunctionalInterface private interface MedicalAction { void run(MedicalFixture fixture) throws Exception; }
    private static void openMedical(GameTestHelper helper, MedicalAction action) {
        helper.startSequence().thenWaitUntil(() -> {
            var countries = new com.huntersandgates.country.CountryState(56, new com.huntersandgates.country.CountryConfig(1, 65_536, 0));
            var capital = countries.country(0).cities().getFirst();
            helper.assertTrue(helper.getLevel().isPositionEntityTicking(new net.minecraft.core.BlockPos(capital.x(), 80, capital.z())), "The original native medical region has ticking entity sections");
        }).thenExecute(() -> {
            MedicalFixture fixture = null;
            try {
                var server = helper.getLevel().getServer(); var data = HunterSocietySavedData.get(server.overworld());
                NpcGuildBootstrap.ensureNpcGuildsNow(server);
                for (int n = 0; n < 366 && !data.isWorldAgeInitialized(); n++) HunterSocietySimulation.tick(server);
                helper.assertTrue(data.isWorldAgeInitialized(), "The original native world-age bootstrap precedes measured treatment");
                fixture = new MedicalFixture(helper); ACTIVE.add(fixture); action.run(fixture);
            } catch (Exception | Error failure) { if (fixture != null) fixture.closeUnchecked(); throw new IllegalStateException("Native talent medical setup failed", failure); }
        });
    }

    private static final class MedicalFixture implements AutoCloseable {
        final NativeSocietyGateRightsGameTests.Fixture base; final Policy policy; final TestHunters patient; final UUID medic;
        HunterEntity body; boolean closed;
        MedicalFixture(GameTestHelper helper) throws Exception {
            base = new NativeSocietyGateRightsGameTests.Fixture(helper); policy = new Policy(base.server);
            SocietyServices.state(base.server).life().settings(false, false);
            patient = base.player(false); patient.observeNativePresences(); patient.player.setGameMode(GameType.SURVIVAL);
            patient.player.setNoGravity(true); patient.player.getFoodData().setFoodLevel(10); patient.player.getFoodData().setSaturation(0);
            patient.player.connection.teleport(base.fixtureOrigin.getX() + .5, base.fixtureOrigin.getY(), base.fixtureOrigin.getZ() + .5, 0, 0);
            patient.acknowledgeNativeTeleports();
            var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Real discipline medic", "E", "Healer");
            profile.level = 100; profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 200;
            profile.power = 100; profile.marketGold = 500; profile.markIndependent(); base.data.putHunterProfile(profile); medic = profile.hunterId;
            life().enroll(medic, LifeState.Career.MEDICAL_WORKER, LifeState.Specialty.MEDIC, "Treat actual wounds", false, 25, false, base.cycle(), 0, 0);
            base.countries.enroll(medic, false, "", base.fixtureOrigin.getX(), base.fixtureOrigin.getZ(), true, null, base.cycle());
            SocietyServices.state(base.server).civic().observe(medic, false, profile.name, 0, "E", CivicState.LicenseStatus.ACTIVE, base.cycle());
            adopt(helper, profile); projectBody();
        }
        LifeState life() { return SocietyServices.state(base.server).life(); }
        SocietyHunterProfile profile() { return base.data.getHunterProfile(medic); }
        void projectBody() {
            var level = base.helper.getLevel(); body = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
            base.helper.assertTrue(body != null, "The pinned actual Hunter body factory exists");
            body.setPos(patient.player.getX() + 2, patient.player.getY(), patient.player.getZ()); body.setNoGravity(true); body.setNoAi(true);
            HunterPresenceManager.syncIdentity(profile(), body, level.getGameTime());
            base.helper.assertTrue(level.addFreshEntity(body), "The original native medic body enters the real loaded lookup");
            var p = profile(); p.presenceEntityId = body.getUUID(); p.presenceAnchored = true;
            p.presenceX = body.getX(); p.presenceY = body.getY(); p.presenceZ = body.getZ(); p.presenceLastSeenTick = level.getGameTime();
        }
        ProfessionDutyService.Result treat() { return ProfessionDutyService.interact(patient.player, medic); }
        void hit() {
            var hostile = EntityType.ZOMBIE.create(base.helper.getLevel());
            base.helper.assertTrue(hostile != null, "The controlled encounter uses an original hostile mob");
            hostile.setNoAi(true); hostile.setNoGravity(true); hostile.setTarget(patient.player);
            hostile.setPos(patient.player.getX() + 1, patient.player.getY(), patient.player.getZ());
            hostile.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8);
            base.helper.assertTrue(base.helper.getLevel().addFreshEntity(hostile), "The original hostile has a real server identity");
            try {
                float health = patient.player.getHealth();
                base.helper.assertTrue(hostile.doHurtTarget(patient.player) && health - patient.player.getHealth() >= 4 && patient.player.isAlive(),
                        "Actual native combat commits a surviving hostile wound after original damage protections");
            } finally { hostile.discard(); }
        }
        void assertTreatment(boolean talent, long expectedImprovement) {
            var before = growth(profile()); var p = profile(); float health = patient.player.getHealth();
            long gold = p.marketGold, training = p.trainingSessions, raids = p.raids, wins = p.wins;
            int fatigue = p.combatFatigue, work = life().person(medic).workDays();
            double mana = net.solocraft.api.HunterMana.current(patient.player);
            var prior = before.evolution().talents() == null ? NativeDisciplineTalents.enroll(medic) : before.evolution().talents();
            int efficiency = talent ? prior.efficiency(before.evolution().efficiencyPermille(), HEALING) : before.evolution().efficiencyPermille();
            var result = treat(); var after = growth(profile());
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_DISCIPLINE_TREATMENT ok={} message={} patient={} medic={} distance={} bodyLoaded={} healthBefore={} healthAfter={} expectedImprovement={} growth={}",
                    result.ok(), result.message(), patient.player.position(), body.position(), patient.player.distanceTo(body),
                    base.helper.getLevel().getEntity(body.getUUID()) == body, health, patient.player.getHealth(), expectedImprovement, after);
            base.helper.assertTrue(result.ok() && patient.player.getHealth() == health + 2 && life().person(medic).workDays() == work + 1,
                    "The actual original appointment heals two measured health points and commits one professional work source");
            base.helper.assertTrue(after.evolution().progress().equals(before.evolution().progress().award(7, efficiency))
                            && earned(after, HEALING) == expectedImprovement && earned(after, PHYSICAL) == 0,
                    "Only the existing seven raw support XP are awarded using prior healing talent; the new improvement is prospective and discipline-specific");
            base.helper.assertTrue(profile().marketGold == gold && profile().combatFatigue == fatigue && profile().trainingSessions == training
                            && profile().raids == raids && profile().wins == wins && net.solocraft.api.HunterMana.current(patient.player) == mana
                            && after.sequence() == before.sequence() && after.evolution().medicalSupport().patient().equals(patient.player.getUUID()),
                    "Original free first aid retains its real work limit, no invented tuition/fatigue/mana charge, and no duplicate training/raid activity");
            base.helper.assertTrue(!treat().ok() && after.equals(growth(profile())), "The same actual appointment cannot teach or award twice");
        }
        void reopenAndReplaceBody() throws Exception {
            var before = growth(profile()); var oldBody = body.getUUID();
            var reopened = disk(base.helper, base.data); var restored = reopened.getHunterProfile(medic);
            base.helper.assertTrue(restored != null && before.equals(growth(restored)), "Actual native file reload retains the measured healing efficiency and original XP receipt");
            base.data.putHunterProfile(restored); base.carrier.hg$setServices(((SocietyServicesCarrier) (Object) reopened).hg$getServices());
            body.discard(); projectBody();
            base.helper.assertTrue(!body.getUUID().equals(oldBody) && HunterPresenceManager.profileFor(base.data, body).hunterId.equals(medic)
                            && before.equals(growth(profile())), "A replacement original presence has the same native Hunter identity and never rerolls talents");
        }
        void later(int ticks, Checked action) {
            base.helper.runAfterDelay(ticks, () -> {
                if (closed) return;
                try { action.run(); } catch (Exception | Error failure) { closeUnchecked(); throw new IllegalStateException("Native talent medical assertion failed", failure); }
            });
        }
        void log() { com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_DISCIPLINE phase=real-medical-disabled-reload hunter={} work={} growth={}", medic, life().person(medic).workDays(), growth(profile())); }
        void finish() { closeUnchecked(); base.helper.succeed(); }
        void closeUnchecked() { try { close(); } catch (Exception failure) { throw new IllegalStateException("Native talent cleanup failed", failure); } }
        @Override public void close() throws Exception {
            if (closed) return; closed = true; ACTIVE.remove(this);
            try { if (body != null) body.discard(); base.data.allHunterProfiles().removeIf(profile -> profile.hunterId.equals(medic)); base.close(); }
            finally { policy.close(); }
        }
    }
    @FunctionalInterface private interface Checked { void run() throws Exception; }
    private NativeSocietyDisciplineTalentGameTests() {}
}
