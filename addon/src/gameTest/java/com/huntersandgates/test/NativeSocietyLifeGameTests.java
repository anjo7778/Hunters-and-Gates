package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicRaidObservation;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;

/** Actual transformed native profiles, counters, money, raid/training callbacks and one save owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyLifeGameTests {
    private static final String BATCH = "huntersgates_society_life";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void academyUsesCurrentResidenceBeforeChargingOrAcceptingAMentor(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var teacher = f.hunter("Local academy instructor", 40, 10);
            var pupil = f.hunter("Migrating academy pupil", 1, 500);
            LifeService.changeCareer(f.server, teacher.hunterId, LifeState.Career.INSTRUCTOR);
            helper.assertTrue(LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId), "Local mentorship is initially valid");
            var countries = CountryServer.data(f.server).state();
            countries.migrate(pupil.hunterId, 1, 0, f.cycle);
            helper.assertTrue(countries.citizen(pupil.hunterId).residence() == 1 && f.life.person(pupil.hunterId).country() == 0,
                    "Authoritative migration commits before the bounded biography sweep refreshes its cached country");
            CompoundTag pupilBefore = pupil.save(), teacherBefore = teacher.save();
            helper.assertTrue(!LifeService.trainAtAcademy(f.server, pupil.hunterId)
                            && pupilBefore.equals(pupil.save()) && teacherBefore.equals(teacher.save()),
                    "Stale local biographies cannot authorize tuition, XP or fatigue after the actual student has migrated abroad");
            f.life.releaseMentor(pupil.hunterId, f.cycle);
            helper.assertTrue(!LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId),
                    "A fresh mentor request also rejects the real cross-country residence mismatch");
            countries.migrate(pupil.hunterId, 0, 0, f.cycle);
            helper.assertTrue(LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId)
                            && LifeService.trainAtAcademy(f.server, pupil.hunterId),
                    "A lawful return to the common residence allows the ordinary paid native lesson");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void academyDirectoryHonorsAnInstructorsCurrentConcealment(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var teacher = f.hunter("Private academy instructor", 40, 10);
            LifeService.changeCareer(f.server, teacher.hunterId, LifeState.Career.INSTRUCTOR);
            f.life.registerInstructor(teacher.hunterId);
            var civic = SocietyServices.state(f.server).civic();
            civic.observe(teacher.hunterId, false, teacher.name, 0, "E",
                    com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE, f.cycle);
            helper.assertTrue(LifeService.academyViews(f.server).stream().anyMatch(a -> a.instructors().contains(teacher.name)),
                    "An explicitly disclosed instructor appears in the public academy directory");
            civic.conceal(teacher.hunterId, true);
            helper.assertTrue(LifeService.academyViews(f.server).stream().noneMatch(a -> a.instructors().contains(teacher.name)),
                    "The same public projection immediately excludes a concealed instructor without a roster sweep");
            civic.conceal(teacher.hunterId, false);
            helper.assertTrue(LifeService.academyViews(f.server).stream().anyMatch(a -> a.instructors().contains(teacher.name)),
                    "A deliberate disclosure restores the public listing without changing the actual career or academy");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void academyPanelUsesNativeResidenceAndRejectsForeignAssignment(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var viewer=TestHunters.unawakened(helper)){
            var teacher=f.hunter("Public instructor",40,10);var pupil=f.hunter("Compatible student",1,500);
            LifeService.changeCareer(f.server,teacher.hunterId,LifeState.Career.INSTRUCTOR);
            f.life.registerInstructor(teacher.hunterId);
            var civic=SocietyServices.state(f.server).civic();
            civic.observe(teacher.hunterId,false,teacher.name,0,"E",
                    com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,f.cycle);
            var panel=LifeService.academyPanel(viewer.player,0,"Region");
            helper.assertTrue(panel!=null&&!panel.canAssign()&&panel.students()==0&&panel.completedLessons()==0
                    &&panel.instructors().size()==1&&panel.instructors().getFirst().name().equals(teacher.name)
                    &&panel.instructors().getFirst().specialty().equals("FRONTLINE")
                    &&panel.instructors().getFirst().assignmentTarget().isEmpty(),"Public academy uses actual instructor and specialty without owner action IDs");
            var initial=com.huntersandgates.society.SocietyPortal.handle(viewer.player,new com.huntersandgates.society.network.SocietyNetwork.Request(1,0,
                    com.huntersandgates.society.network.SocietyView.Page.ACADEMY,0,"browse","institutions",""));
            var forged=new com.huntersandgates.society.network.SocietyNetwork.Request(2,initial.revision(),
                    com.huntersandgates.society.network.SocietyView.Page.ACADEMY,0,"academy_assign","0/"+teacher.hunterId,pupil.name);
            var denied=com.huntersandgates.society.SocietyPortal.handle(viewer.player,forged);
            helper.assertTrue(denied.status().equals("denied")
                    &&!LifeService.assignAcademyMentor(viewer.player,0,teacher.hunterId,pupil.name)
                    &&f.life.person(pupil.hunterId).mentor()==null&&pupil.marketGold==500,
                    "A forged native assignment cannot enroll a student or spend tuition");
            civic.conceal(teacher.hunterId,true);
            helper.assertTrue(LifeService.academyPanel(viewer.player,0,"Region").instructors().isEmpty(),"Current concealment removes the teacher");
            civic.conceal(teacher.hunterId,false);
            var countries=CountryServer.data(f.server).state();
            countries.migrate(teacher.hunterId,1,0,f.cycle);
            helper.assertTrue(LifeService.academyPanel(viewer.player,0,"Region").instructors().isEmpty()
                    &&LifeService.academyViews(f.server).stream().noneMatch(a->a.instructors().contains(teacher.name)),
                    "Both academy surfaces omit an instructor whose actual residence has changed");
            countries.migrate(teacher.hunterId,0,0,f.cycle);
            helper.assertTrue(LifeService.requestMentor(f.server,pupil.hunterId,teacher.hunterId)
                    &&LifeService.trainAtAcademy(f.server,pupil.hunterId),"Native mentorship and paid training remain authoritative");
            panel=LifeService.academyPanel(viewer.player,0,"Region");
            helper.assertTrue(panel.students()==1&&panel.completedLessons()==1&&pupil.marketGold==500-(5L+Math.clamp(teacher.level,1,100)),
                    "Only actual paid training updates the displayed completed lessons");
        }helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void noncombatCareerGatesRealNativeContractsAndPreservesIdentity(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var hunter = f.hunter("Career hunter", 20, 500);
            hunter.markIndependent();
            helper.assertTrue(hunter.isAvailable() && hunter.isAvailableForPublicContract(f.server.overworld().getGameTime()),
                    "The native independent profile starts eligible for its ordinary contract flow");
            long power = hunter.power, xp = hunter.xp, gold = hunter.marketGold;
            helper.assertTrue(LifeService.changeCareer(f.server, hunter.hunterId, LifeState.Career.RESEARCHER),
                    "An idle ordinary Hunter can choose a real noncombat career");
            helper.assertTrue(!hunter.isAvailable() && !hunter.isAvailableForPublicContract(f.server.overworld().getGameTime()),
                    "The transformed native raid and public-contract checks exclude the noncombat researcher");
            helper.assertTrue(hunter.power == power && hunter.xp == xp && hunter.marketGold == gold && hunter.isIndependent(),
                    "A career decision does not reroll or replace native stats, finances or guild independence");
            helper.assertTrue(LifeService.changeCareer(f.server, hunter.hunterId, LifeState.Career.HUNTER) && hunter.isAvailable(),
                    "Returning to a combat career restores native availability without a new identity");
            for (LifeState.Career profession : LifeState.Career.values()) {
                if (!profession.immersionProfession()) continue;
                helper.assertTrue(LifeService.changeCareer(f.server, hunter.hunterId, profession),
                        "An available adult can enter the recorded profession " + profession);
                helper.assertTrue(!hunter.isAvailable() && !hunter.isAvailableForPublicContract(f.server.overworld().getGameTime()),
                        "Ordinary raid recruitment does not conscript an employee " + profession);
                helper.assertTrue(hunter.power == power && hunter.xp == xp && hunter.marketGold == gold,
                        "Job change preserves the same native Hunter and earned state");
            }
            helper.assertTrue(LifeService.changeCareer(f.server, hunter.hunterId, LifeState.Career.HUNTER),
                    "Return from a profession preserves native career eligibility");
            hunter.operationalState = HunterOperationalState.RAIDING;
            helper.assertTrue(!LifeService.changeCareer(f.server, hunter.hunterId, LifeState.Career.BLACKSMITH),
                    "Changing career cannot abandon or cancel an active native raid");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void academyPaysNativeInstructorAndAwardsOnlyOneEarnedSession(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var teacher = f.hunter("Academy teacher", 40, 10);
            var pupil = f.hunter("Academy pupil", 1, 500);
            helper.assertTrue(LifeService.changeCareer(f.server, teacher.hunterId, LifeState.Career.INSTRUCTOR), "Instructor career accepted");
            helper.assertTrue(LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId), "Compatible mentor accepts student");
            long xp = pupil.xp, training = pupil.trainingSessions, combinedGold = pupil.marketGold + teacher.marketGold;
            helper.assertTrue(LifeService.trainAtAcademy(f.server, pupil.hunterId), "One paid academy lesson performs actual native training");
            helper.assertTrue(pupil.trainingSessions == training + 1 && (pupil.xp > xp || pupil.level > 1)
                            && pupil.combatFatigue == 8 && teacher.combatFatigue == 2,
                    "The actual native counter, XP and fatigue change once after a real lesson");
            helper.assertTrue(pupil.marketGold == 455 && teacher.marketGold == 55
                            && pupil.marketGold + teacher.marketGold == combinedGold,
                    "Native personal gold transfers the actual tuition without minting any currency");
            CompoundTag nativeSave = f.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            var loader = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            loader.setAccessible(true);
            HunterSocietySavedData restored = (HunterSocietySavedData) loader.invoke(null, nativeSave, helper.getLevel().registryAccess());
            var restoredState = ((SocietyServicesCarrier) (Object) restored).hg$getServices().life();
            helper.assertTrue(restored.getHunterProfile(pupil.hunterId).marketGold == 455
                            && restored.getHunterProfile(teacher.hunterId).marketGold == 55
                            && restoredState.person(pupil.hunterId).lessons() == 1
                            && restoredState.person(pupil.hunterId).credential() == null
                            && !restoredState.canCompleteLesson(pupil.hunterId, teacher.hunterId, f.cycle),
                    "The real native save/load contains both sides of payment, native progression and the replay checkpoint");
            CompoundTag pupilAfter = pupil.save(), teacherAfter = teacher.save();
            helper.assertTrue(!LifeService.trainAtAcademy(f.server, pupil.hunterId)
                            && pupilAfter.equals(pupil.save()) && teacherAfter.equals(teacher.save()),
                    "Repeated lesson requests on the same native day cannot charge again or grant progression");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void failedRaidChangesOneSavedRivalryAndTheNextParty(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var first = f.hunter("Scout", 30, 100);
            var second = f.hunter("Partner", 30, 100);
            var third = f.hunter("Reserve", 30, 100);
            var other = f.hunter("Observer", 30, 100);
            var party = List.of(first, second, third);
            var ids = party.stream().map(p -> p.hunterId).toList();
            for (int i = 1; i <= 2; i++) {
                f.life.relationshipEvent(first.hunterId, second.hunterId, LifeState.Activity.BETRAYAL,
                        f.cycle, "witnessed_betrayal", i);
                f.life.relationshipEvent(first.hunterId, second.hunterId, LifeState.Activity.COMPETITION,
                        f.cycle, "competition", i);
            }
            helper.assertTrue(f.life.relationship(first.hunterId, second.hunterId).rivalry() == 68
                            && LifeService.partyCompatible(party), "The original trio is compatible");
            var before = LifeService.counters(f.data, ids);
            LifeService.recordSharedActivity(f.data, ids, LifeState.Activity.RAID_FAILURE, before);
            helper.assertTrue(f.life.relationship(first.hunterId, third.hunterId) == null,
                    "Cancellation cannot invent a shared loss");

            var access = helper.getLevel().registryAccess();
            var loader = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            loader.setAccessible(true);
            var pending = (HunterSocietySavedData)loader.invoke(null, f.data.save(new CompoundTag(), access), access);
            // Exercise the committed offscreen outcome owner only. No entry or dispatch is simulated here.
            HunterLifeSimulation.recordRaidProfiles(ids, f.data, 1, false, new Random(90), false);
            var saved = (HunterSocietySavedData)loader.invoke(null, f.data.save(new CompoundTag(), access), access);
            var services = ((SocietyServicesCarrier)(Object)saved).hg$getServices();
            var bond = services.life().relationship(first.hunterId, second.hunterId);
            helper.assertTrue(bond.rivalry() == 70 && bond.trust() == -69 && bond.interactions() == 5
                            && services.life().relationship(first.hunterId, other.hunterId) == null
                            && ids.stream().allMatch(id -> saved.getHunterProfile(id).losses == 1
                                && saved.getHunterProfile(id).wins == 0 && services.civic().registration(id).raids() == 0
                                && services.civic().news().stream().filter(n -> id.equals(n.subject())
                                    && n.topic() == CivicState.Topic.RAID_FAILURE).count() == 1),
                    "Only the actual participants have one failure report and no clear");

            // Feed a contradictory success to a restored pre-result observer. No prior receipt can
            // mask a bad delta here. Never repeat the native settlement itself.
            var pendingServices = ((SocietyServicesCarrier)(Object)pending).hg$getServices();
            f.carrier.hg$setServices(pendingServices);
            String pendingLife = pendingServices.life().toJson();
            LifeService.recordSharedActivity(f.data, ids, LifeState.Activity.RAID_SUCCESS, before);
            helper.assertTrue(pendingLife.equals(pendingServices.life().toJson()),
                    "A loss reported as a win must not consume the actual relationship checkpoint");
            LifeService.recordSharedActivity(f.data, ids, LifeState.Activity.RAID_FAILURE, before);
            helper.assertTrue(bond.equals(pendingServices.life().relationship(first.hunterId, second.hunterId)),
                    "The genuine failure still applies once after the false success was refused");

            // Rebind only the restored observer state to the matching native fixture.
            f.carrier.hg$setServices(services);
            String life = services.life().toJson(), civic = services.civic().toJson();
            var observations = new java.util.LinkedHashMap<UUID, CivicRaidObservation>();
            before.forEach((id, value) -> observations.put(id, value.raid()));
            LifeService.recordSharedActivity(f.data, ids.reversed(), LifeState.Activity.RAID_FAILURE, before);
            CivicService.nativeRaidRecorded(f.server, f.data, observations, false);
            helper.assertTrue(life.equals(services.life().toJson()) && civic.equals(services.civic().toJson())
                            && !LifeService.partyCompatible(party) && LifeService.partyCompatible(List.of(first, third, other)),
                    "Replay leaves the recorded result unchanged and only the rival pair blocks another proposal");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void sharedRaidMemoryComesFromActualNativeParticipants(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var first = f.hunter("Raid partner one", 30, 100);
            var second = f.hunter("Raid partner two", 30, 100);
            var stranger = f.hunter("Uninvolved observer", 30, 100);
            helper.assertTrue(f.life.relationship(first.hunterId, second.hunterId) == null, "No relationship is invented at enrollment");
            HunterLifeSimulation.recordRaidProfiles(List.of(first.hunterId, second.hunterId), f.data, 1, true, new Random(90), false);
            var relationship = f.life.relationship(first.hunterId, second.hunterId);
            helper.assertTrue(first.raids == 1 && second.raids == 1 && relationship != null && relationship.interactions() == 1
                            && relationship.trust() == 5 && f.life.relationship(first.hunterId, stranger.hunterId) == null,
                    "The production native outcome hook records only the Hunters who actually completed the raid");
            var after = LifeService.counters(f.data, List.of(first.hunterId, second.hunterId));
            long firstXp = first.xp;
            LifeService.recordSharedActivity(f.data, List.of(first.hunterId, second.hunterId), LifeState.Activity.RAID_SUCCESS, after);
            helper.assertTrue(f.life.relationship(first.hunterId, second.hunterId).interactions() == 1 && first.xp == firstXp,
                    "Reobserving unchanged native counters grants neither duplicate memories nor extra native XP");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeTrainingRecordsStudentsAndCannotBeToppedUpByAcademy(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var guild = new GuildData(UUID.randomUUID(), "Disposable academy guild", UUID.randomUUID(), "Test");
            var teacher = f.hunter("Native instructor", 40, 10);
            LifeService.changeCareer(f.server, teacher.hunterId, LifeState.Career.INSTRUCTOR);
            List<SocietyHunterProfile> students = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                var p = f.hunter("Native trainee " + i, 1, 500); students.add(p);
                guild.hunters.add(new GuildHunter(p.hunterId, p.name, p.rank, p.hunterClass));
            }
            guild.hunters.add(new GuildHunter(teacher.hunterId, teacher.name, teacher.rank, teacher.hunterClass));
            int count = HunterLifeSimulation.runTraining(guild, f.data, new Random(42) {
                @Override public double nextDouble() { return 0.999; }
            });
            var actual = students.stream().filter(p -> p.trainingSessions == 1).toList();
            helper.assertTrue(count == 2 && actual.size() == 2 && teacher.trainingSessions == 0,
                    "The real native trainer selects two eligible Hunters and excludes the noncombat instructor");
            helper.assertTrue(f.life.relationship(actual.get(0).hunterId, actual.get(1).hunterId) != null,
                    "The native training RETURN hook creates a shared memory only for actual students");
            var pupil = actual.getFirst();
            helper.assertTrue(LifeService.requestMentor(f.server, pupil.hunterId, teacher.hunterId), "Mentor can be assigned after native training");
            long gold = pupil.marketGold, xp = pupil.xp;
            helper.assertTrue(!LifeService.trainAtAcademy(f.server, pupil.hunterId) && pupil.marketGold == gold && pupil.xp == xp,
                    "The recorded native training day prevents duplicate academy XP or tuition in the same day");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void witnessedRivalryCanDeclineTheRealNativeIndependentParty(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var first = f.hunter("Rival one", 1, 100); var second = f.hunter("Rival two", 1, 100);
            first.power = 1; second.power = 1;
            var select = IndependentHunterWorldRuntime.class.getDeclaredMethod("selectTeam", List.class, Set.class, int.class, Random.class);
            select.setAccessible(true);
            var before = (List<?>) select.invoke(null, List.of(first, second), Set.of(), 1, new Random(1));
            // This two-power fixture isolates compatibility. It cannot demonstrate full Gate strength.
            var control = NativeSocietyPartyChecks.inspect(List.of(first, second), Set.of(), 1,
                    before.stream().map(SocietyHunterProfile.class::cast).toList());
            com.mojang.logging.LogUtils.getLogger().info("HG_PARTY_CHECK phase=rivalry-control {}", control);
            helper.assertTrue(before.size() == 2, "The exact native selector initially proposes both candidates. " + control);
            for (int i = 0; i < 3; i++) f.life.relationshipEvent(first.hunterId, second.hunterId,
                    LifeState.Activity.BETRAYAL, f.cycle, "witnessed_betrayal", i);
            var after = (List<?>) select.invoke(null, List.of(first, second), Set.of(), 1, new Random(1));
            helper.assertTrue(after.isEmpty() && first.power == 1 && second.power == 1 && first.raids == 0,
                    "Serious recorded rivalry declines a proposed party without minting a raid or changing native team strength");
        }
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final MinecraftServer server; final HunterSocietySavedData data; final SocietyServicesCarrier carrier;
        final SocietyServicesState prior; final Tag quarantined; final LifeState life; final long cycle;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final CountrySavedData priorCountries;
        final List<SocietyHunterProfile> profiles = new ArrayList<>();
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper) {
            server = helper.getLevel().getServer(); data = HunterSocietySavedData.get(server.overworld());
            NpcGuildBootstrap.ensureNpcGuildsNow(server);
            for (int attempts = 0; attempts < 366 && !data.isWorldAgeInitialized(); attempts++) HunterSocietySimulation.tick(server);
            helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(), "Native life bootstrap completed");
            carrier = (SocietyServicesCarrier) (Object) data; prior = carrier.hg$getServices(); quarantined = carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState()); carrier.hg$setQuarantinedServices(null);
            life = SocietyServices.state(server).life(); life.settings(false, true); cycle = Math.max(0, data.getSimulationCycle());
            priorCountries = CountryServer.data(server);
            try {
                var field = CountryServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
                countryCache = (Map<MinecraftServer, CountrySavedData>) field.get(null);
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Pinned country fixture seam changed", failure); }
            countryCache.put(server, new CountrySavedData(new CountryState(server.overworld().getSeed(), CountryConfig.defaults())));
        }
        SocietyHunterProfile hunter(String name, int level, long gold) {
            SocietyHunterProfile p = new SocietyHunterProfile(UUID.randomUUID(), null, name, "E", "Fighter");
            p.level = level; p.potential = 50; p.awakeningPower = 100; p.powerCeiling = 500;
            p.marketGold = gold; p.combatFatigue = 0; p.markIndependent();
            HunterProgressionRules.recalculatePower(p); data.putHunterProfile(p); profiles.add(p);
            life.enroll(p.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Learn", false, 24, true,
                    cycle, p.trainingSessions, p.raids);
            life.observe(p.hunterId, cycle, p.trainingSessions, p.raids, true, false, 0, LifeState.Routine.AVAILABLE);
            var countries = CountryServer.data(server).state(); var capital = countries.country(0).cities().getFirst();
            countries.enroll(p.hunterId, false, p.country, capital.x(), capital.z(), true, null, cycle);
            return p;
        }
        @Override public void close() {
            for (var p : profiles) data.allHunterProfiles().remove(p);
            countryCache.put(server, priorCountries);
            carrier.hg$setServices(prior); carrier.hg$setQuarantinedServices(quarantined); data.setDirty();
        }
    }
}
