package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.EvolutionProgress;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.life.AcademyQualifications;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.lang.reflect.Field;
import java.math.BigInteger;
import java.util.List;
import java.util.Random;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Real original profiles, native tuition/award/counters, inline continuation and shared SavedData codec.
 * Fixture prerequisites are explicit: bootstrap, local residence, funded wallets, enrolled careers,
 * saved canonical starting levels and prior native field counters. Between samples the fixture moves
 * the native cycle and clears fatigue; it does not claim an organic multi-year training journey.
 * Every measured lesson, certificate, payment and XP award uses the production academy service.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMentorshipGameTests {
    private static final String BATCH = "huntersgates_continued_mentorship";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void continuedLessonsKeepNativePaymentProgressAndTheEarnedAdvancedCertificate(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            BigInteger level = BigInteger.ONE.shiftLeft(70);
            var teacher = f.hunter("Continued instructor", level.add(BigInteger.valueOf(5)), BigInteger.ZERO, 1_000, false);
            var pupil = f.hunter("Continued pupil", level, BigInteger.ZERO, 10_000, true);
            helper.assertTrue(LifeService.changeCareer(f.base.server, teacher.hunterId, LifeState.Career.INSTRUCTOR)
                            && LifeService.requestMentor(f.base.server, pupil.hunterId, teacher.hunterId),
                    "The actual registered instructor qualifies by an exact five-level gap beyond long precision");
            helper.assertTrue(pupil.level == 100 && teacher.level == 100 && pupil.xp == 0 && teacher.xp == 0,
                    "The equal native carriers are not treated as canonical levels or a second spendable XP balance");
            long combinedGold = pupil.marketGold + teacher.marketGold;
            var initial = carrier(pupil).hg$getGrowth();
            var teacherGrowth = carrier(teacher).hg$getGrowth();
            String rank = pupil.rank;
            AcademyQualifications.Credential advanced = null;
            for (int lesson = 1; lesson <= 41; lesson++) {
                long cycle = f.nextCycle(pupil, teacher);
                var before = carrier(pupil).hg$getGrowth().evolution();
                long rawXp = HunterProgressionRules.trainingXp(1, new Random(pupil.hunterId.getMostSignificantBits()
                        ^ teacher.hunterId.getLeastSignificantBits() ^ cycle));
                helper.assertTrue(LifeService.trainAtAcademy(f.base.server, pupil.hunterId),
                        "The production native academy commits paid lesson " + lesson);
                var after = carrier(pupil).hg$getGrowth();
                helper.assertTrue(after.evolution().progress().equals(before.progress().award(rawXp, before.efficiencyPermille()))
                                && pupil.trainingSessions == lesson && after.trainingSessions() == lesson
                                && f.base.life.person(pupil.hunterId).lessons() == lesson,
                        "Exactly one native training outcome funds exactly one canonical award and existing lesson checkpoint");
                helper.assertTrue(pupil.marketGold == 10_000 - lesson * 105L
                                && teacher.marketGold == 1_000 + lesson * 105L
                                && pupil.marketGold + teacher.marketGold == combinedGold
                                && pupil.combatFatigue == 8 && teacher.combatFatigue == 2,
                        "The original finite tuition transfers between original wallets and charges both fatigue costs once");
                if (lesson == 40) {
                    advanced = f.base.life.person(pupil.hunterId).credential();
                    helper.assertTrue(advanced != null && advanced.tier() == AcademyQualifications.Tier.ADVANCED,
                            "Forty actual paid lessons with the disclosed native field prerequisite earn the original certificate");
                }
                if (lesson == 41) helper.assertTrue(advanced.equals(f.base.life.person(pupil.hunterId).credential()),
                        "The next paid session preserves the exact earned Advanced evidence without inventing another certificate");
                assertDeniedWithoutChanges(helper, f, pupil, teacher,
                        () -> LifeService.trainAtAcademy(f.base.server, pupil.hunterId),
                        "Replaying the same native cycle cannot charge or award again");
            }
            var finalGrowth = carrier(pupil).hg$getGrowth();
            helper.assertTrue(finalGrowth.growth().equals(initial.growth()) && pupil.rank.equals(rank)
                            && pupil.raids == 12 && pupil.wins == 6 && teacherGrowth.equals(carrier(teacher).hg$getGrowth()),
                    "Further academy practice adds no field outcomes, new rank history or teacher XP");
            var restored = f.restore(helper);
            var savedPupil = restored.getHunterProfile(pupil.hunterId);
            var savedTeacher = restored.getHunterProfile(teacher.hunterId);
            var savedLife = ((SocietyServicesCarrier) (Object) restored).hg$getServices().life();
            helper.assertTrue(savedPupil != null && savedTeacher != null
                            && savedPupil.hunterId.equals(pupil.hunterId) && savedTeacher.hunterId.equals(teacher.hunterId)
                            && savedPupil.marketGold == pupil.marketGold && savedTeacher.marketGold == teacher.marketGold
                            && finalGrowth.equals(carrier(savedPupil).hg$getGrowth()) && savedPupil.trainingSessions == 41
                            && savedLife.person(pupil.hunterId).lessons() == 41
                            && advanced.equals(savedLife.person(pupil.hunterId).credential())
                            && !savedLife.canCompleteLesson(pupil.hunterId, teacher.hunterId, f.base.data.getSimulationCycle(), true),
                    "One original Society save/load restores both payments, exact continuation, original UUIDs, certificate and replay checkpoint");
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_CONTINUED_MENTORSHIP pupil={} teacher={} level={} paidLessons={} nativeTraining={} pupilGold={} teacherGold={} canonicalXp={} fractionalXp={} certificate={}",
                    pupil.hunterId, teacher.hunterId, finalGrowth.evolution().progress().level(),
                    savedLife.person(pupil.hunterId).lessons(), savedPupil.trainingSessions,
                    savedPupil.marketGold, savedTeacher.marketGold, finalGrowth.evolution().progress().xp(),
                    finalGrowth.evolution().progress().fractionalXp(), advanced.tier());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void continuedMentorshipStillRequiresPolicyResourcesAndExactCanonicalSuperiority(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            BigInteger level = BigInteger.TEN.pow(30);
            var teacher = f.hunter("Qualified continued instructor", level.add(BigInteger.valueOf(5)), BigInteger.ZERO, 10, false);
            var weaker = f.hunter("Insufficient continued instructor", level.add(BigInteger.valueOf(4)), BigInteger.ZERO, 10, false);
            var pupil = f.hunter("Controlled continued student", level, BigInteger.ZERO, 500, false);
            LifeService.changeCareer(f.base.server, teacher.hunterId, LifeState.Career.INSTRUCTOR);
            LifeService.changeCareer(f.base.server, weaker.hunterId, LifeState.Career.INSTRUCTOR);
            assertDeniedWithoutChanges(helper, f, pupil, weaker,
                    () -> LifeService.requestMentor(f.base.server, pupil.hunterId, weaker.hunterId),
                    "An exact four-level gap is insufficient even when every primitive carrier equals 100");
            f.enabled(false);
            assertDeniedWithoutChanges(helper, f, pupil, teacher,
                    () -> LifeService.requestMentor(f.base.server, pupil.hunterId, teacher.hunterId),
                    "Disabled continuation retains the standard capped mentor eligibility");
            f.enabled(true);
            helper.assertTrue(LifeService.requestMentor(f.base.server, pupil.hunterId, teacher.hunterId),
                    "The exact sufficient gap is admitted after the actual world opts in");
            f.enabled(false);
            assertDeniedWithoutChanges(helper, f, pupil, teacher,
                    () -> LifeService.trainAtAcademy(f.base.server, pupil.hunterId),
                    "A previously accepted continued mentor cannot charge after the governing policy is disabled");
            f.enabled(true);
            pupil.marketGold = 104;
            assertLessonDenied(helper, f, pupil, teacher, "Insufficient native tuition cannot create credit or XP");
            pupil.marketGold = 500;
            teacher.marketGold = Long.MAX_VALUE;
            assertLessonDenied(helper, f, pupil, teacher, "Native instructor balance overflow cannot destroy or mint tuition");
            teacher.marketGold = 10;
            pupil.combatFatigue = 76;
            assertLessonDenied(helper, f, pupil, teacher, "Native pupil fatigue remains authoritative");
            pupil.combatFatigue = 0;
            teacher.combatFatigue = 86;
            assertLessonDenied(helper, f, pupil, teacher, "Native instructor fatigue remains authoritative");
            teacher.combatFatigue = 0;
            teacher.operationalState = HunterOperationalState.RAIDING;
            assertLessonDenied(helper, f, pupil, teacher, "An existing native duty cannot be interrupted for continued tuition");
            teacher.operationalState = HunterOperationalState.IDLE;
            pupil.injuryDaysRemaining = 1;
            assertLessonDenied(helper, f, pupil, teacher, "An injured pupil cannot buy continued practice");
            pupil.injuryDaysRemaining = 0;
            var countries = CountryServer.data(f.base.server).state();
            countries.migrate(pupil.hunterId, 1, 0, f.base.data.getSimulationCycle());
            assertLessonDenied(helper, f, pupil, teacher, "Actual foreign residence overrides a stale local biography");
            countries.migrate(pupil.hunterId, 0, 0, f.base.data.getSimulationCycle());
            helper.assertTrue(LifeService.trainAtAcademy(f.base.server, pupil.hunterId)
                            && pupil.marketGold == 395 && teacher.marketGold == 115 && pupil.trainingSessions == 1,
                    "Restoring only the original prerequisites permits exactly one original paid transaction");
            var progress = carrier(pupil).hg$getGrowth();
            f.enabled(false); f.enabled(true);
            assertLessonDenied(helper, f, pupil, teacher, "Policy toggles cannot replay an already committed lesson");
            helper.assertTrue(progress.equals(carrier(pupil).hg$getGrowth()), "Policy toggles preserve the earned canonical state");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void automaticContinuedStudyFindsANewMentorAfterGenuinePaidProgress(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var level = BigInteger.valueOf(100);
            var first = f.hunter("Initial continued instructor", BigInteger.valueOf(105), BigInteger.ZERO, 10, false);
            var next = f.hunter("More experienced instructor", BigInteger.valueOf(110), BigInteger.ZERO, 10, false);
            var pupil = f.hunter("Continuing automatic pupil", level,
                    EvolutionProgress.nextLevelCost(level).subtract(BigInteger.ONE), 500, false);
            LifeService.changeCareer(f.base.server, first.hunterId, LifeState.Career.INSTRUCTOR);
            LifeService.changeCareer(f.base.server, next.hunterId, LifeState.Career.INSTRUCTOR);
            helper.assertTrue(LifeService.requestMentor(f.base.server, pupil.hunterId, first.hunterId),
                    "The first mentor meets the actual five-level starting gap");
            f.advancePupil(helper, pupil, first, next);
            helper.assertTrue(carrier(pupil).hg$getGrowth().evolution().progress().level().equals(BigInteger.valueOf(101))
                            && f.base.life.person(pupil.hunterId).mentor().equals(first.hunterId)
                            && pupil.trainingSessions == 1 && first.marketGold == 115 && next.marketGold == 10,
                    "The actual bounded life sweep performs a paid lesson and its real native award crosses level 100");
            f.advancePupil(helper, pupil, first, next);
            helper.assertTrue(f.base.life.person(pupil.hunterId).mentor().equals(next.hunterId)
                            && pupil.trainingSessions == 2 && pupil.marketGold == 290
                            && first.marketGold == 115 && next.marketGold == 115,
                    "The following native cycle releases the outgrown mentor and pays a stronger compatible instructor once");
            assertLessonDenied(helper, f, pupil, next, "A manual request cannot top up the automatic lesson on the same native cycle");
        }
        helper.succeed();
    }

    private static void assertLessonDenied(GameTestHelper helper, Fixture f, SocietyHunterProfile pupil,
                                          SocietyHunterProfile teacher, String reason) {
        assertDeniedWithoutChanges(helper, f, pupil, teacher,
                () -> LifeService.trainAtAcademy(f.base.server, pupil.hunterId), reason);
    }

    private static void assertDeniedWithoutChanges(GameTestHelper helper, Fixture f, SocietyHunterProfile pupil,
                                                    SocietyHunterProfile teacher, java.util.function.BooleanSupplier action,
                                                    String reason) {
        CompoundTag pupilBefore = pupil.save(), teacherBefore = teacher.save();
        String lifeBefore = f.base.life.toJson();
        helper.assertTrue(!action.getAsBoolean() && pupilBefore.equals(pupil.save()) && teacherBefore.equals(teacher.save())
                        && lifeBefore.equals(f.base.life.toJson()), reason);
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyLifeGameTests.Fixture base;
        final boolean previousEnabled;
        final Field cycleField;

        Fixture(GameTestHelper helper) throws Exception {
            base = new NativeSocietyLifeGameTests.Fixture(helper);
            base.life.settings(false, false);
            previousEnabled = EvolutionPolicyServer.npcGrowthEnabled(base.server);
            cycleField = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
            cycleField.setAccessible(true);
            enabled(true);
        }

        SocietyHunterProfile hunter(String name, BigInteger canonicalLevel, BigInteger canonicalXp,
                                     long gold, boolean fieldPrerequisite) {
            var profile = base.hunter(name, 100, gold);
            profile.discipline = 75;
            if (fieldPrerequisite) {
                // Disclosed saved-history prerequisite, consumed as a baseline before continuation.
                // The measured academy sessions below do not add raids, wins or historical XP.
                profile.raids = 12; profile.wins = 6;
                base.life.observe(profile.hunterId, base.cycle, 0, 12, true, false, 0, LifeState.Routine.AVAILABLE);
            }
            NativeSocietyGrowthBridge.enroll(profile);
            var baseline = carrier(profile).hg$getGrowth();
            if (baseline == null) throw new AssertionError("The original registered native profile must be enrollable");
            var migrated = baseline.enableEvolution(profile.level, profile.xp, profile.power,
                    profile.trainingSessions, profile.raids, profile.wins);
            CompoundTag saved = profile.save();
            saved.put(NativeGrowthCodec.TAG_KEY, NativeGrowthCodec.write(migrated));
            var evolution = saved.getCompound(NativeGrowthCodec.TAG_KEY).getCompound("evolution");
            // Controlled already-earned save prerequisite. Only the subsequent production lesson is evidence of new progression.
            evolution.putString("level", canonicalLevel.toString());
            evolution.putString("xp", canonicalXp.toString());
            NativeSocietyGrowthBridge.readProfile(profile, saved);
            if (carrier(profile).hg$getGrowth() == null || carrier(profile).hg$getGrowth().evolution() == null
                    || !carrier(profile).hg$getGrowth().evolution().progress().level().equals(canonicalLevel)
                    || base.data.getHunterProfile(profile.hunterId) != profile)
                throw new AssertionError("The canonical fixture must decode into the same actual native owner");
            return profile;
        }

        long nextCycle(SocietyHunterProfile... participants) {
            // Controlled readiness, not claimed recovery gameplay or closed-world catch-up.
            for (var profile : participants) profile.combatFatigue = 0;
            return base.data.nextSimulationCycle();
        }

        void advancePupil(GameTestHelper helper, SocietyHunterProfile pupil, SocietyHunterProfile... teachers) {
            pupil.combatFatigue = 0;
            long cycle = nextCycle(teachers);
            helper.assertTrue(base.life.beginCycle(cycle, List.of(pupil.hunterId)), "The bounded fixture queues the real pupil once");
            LifeService.advance(base.server, base.data, base.life, cycle, 1);
            helper.assertTrue(base.life.backlog() == 0, "The real bounded life service completes that one native identity");
        }

        void enabled(boolean value) { setEnabled(base.server, value); }

        HunterSocietySavedData restore(GameTestHelper helper) throws Exception {
            CompoundTag save = base.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            load.setAccessible(true);
            return (HunterSocietySavedData) load.invoke(null, save, helper.getLevel().registryAccess());
        }

        @Override public void close() throws Exception {
            cycleField.setLong(base.data, base.cycle);
            base.close();
            enabled(previousEnabled);
        }
    }

    private static void setEnabled(MinecraftServer server, boolean enabled) {
        if (EvolutionPolicyServer.npcGrowthEnabled(server) == enabled) return;
        var before = EvolutionPolicyServer.snapshot(server);
        EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), before.policy().revision(),
                EvolutionPolicy.Feature.NPC_GROWTH, enabled);
    }

    private NativeSocietyMentorshipGameTests() {}
}
