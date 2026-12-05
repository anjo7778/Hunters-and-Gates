package com.huntersandgates.society.life;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.life.LifeState.Activity;
import com.huntersandgates.society.life.LifeState.Career;
import com.huntersandgates.society.life.LifeState.Person;
import com.huntersandgates.society.life.LifeState.Routine;
import com.huntersandgates.society.life.LifeState.Specialty;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.entity.HunterEntity;

/** Native-cycle life adapter. All tuition, XP, fatigue and training counters stay in native profiles. */
public final class LifeService {
    public record AcademyView(int country, String name, List<String> instructors, int students, int completedLessons,
                              long graduates, long advancedGraduates) {}
    public record OutcomeCounters(long training, long raids, long wins) {}
    private record Study(BigInteger level, boolean continued) {}
    private LifeService() {}

    /** At most budget identities and one millisecond; unfinished work is saved by the native owner. */
    public static void advance(MinecraftServer server, HunterSocietySavedData data, LifeState state, long cycle, int budget) {
        requireThread(server);
        if (state.needsCycle(cycle)) {
            var ids = new LinkedHashSet<UUID>();
            data.allHunterProfiles().forEach(p -> { if (p != null && p.hunterId != null) ids.add(p.hunterId); });
            state.people().forEach(p -> ids.add(p.id()));
            state.beginCycle(cycle, ids);
        }
        long deadline = System.nanoTime() + 1_000_000L;
        for (int count = 0; count < Math.clamp(budget, 0, 32) && (count == 0 || System.nanoTime() < deadline); count++) {
            UUID id = state.nextWork(); if (id == null) break;
            SocietyHunterProfile profile = data.getHunterProfile(id);
            long workCycle = Math.max(state.workCycle(), Math.max(0, data.getSimulationCycle()));
            if (profile == null) {
                Person old = state.person(id);
                if (old != null) state.observe(id, workCycle, old.observedTraining(), old.observedRaids(), false,
                        old.dead(), old.country(), old.dead() ? Routine.DECEASED : Routine.RETIRED);
                NativePhysiologyBridge.observe(server, data, state, id, workCycle);
            } else {
                Person person = enroll(state, profile, workCycle);
                if (person != null) process(server, data, state, profile, person, workCycle);
            }
            state.finishWork(id);
        }
        LifeFamilyService.advance(server, data, state, Math.max(0, data.getSimulationCycle()), Math.min(4, budget));
    }

    public static Person enroll(LifeState state, SocietyHunterProfile profile, long cycle) {
        if (profile == null || profile.hunterId == null) return null;
        Person existing = state.person(profile.hunterId); if (existing != null) return existing;
        int seed = Math.floorMod(profile.hunterId.hashCode(), 10_000);
        FamilyState.Dependent child = state.families().dependent(profile.hunterId);
        // This original enrollment field retains its legacy 0–100 encoding;
        // an already-known dependent keeps its complete independent chronology.
        int age = profile.canonical ? 0 : child == null ? 21 + seed % 30 : (int) Math.min(100, child.age(cycle));
        boolean nativeStaff = profile.staffRole != null && !profile.staffRole.isBlank();
        Career career = nativeStaff ? Career.NATIVE_STAFF : Career.HUNTER;
        // Existing characters and canon are adopted as-is; only newly awakened generic identities make a new decision.
        boolean newAwakening = state.establishedCycle() >= 0 && profile.createdCycle > state.establishedCycle()
                && profile.raids == 0 && profile.trainingSessions == 0;
        if (state.autonomousCareers() && newAwakening && !profile.canonical && !profile.operatorAffiliationOverride
                && !profile.careerAffiliationOverride && !nativeStaff && rawIdle(profile)
                && profile.slrGuildId == null && seed % 5 == 0 && age >= 18) {
            Career fallback = preferredCareer(profile, seed);
            career = com.huntersandgates.immersion.ImmersionCareers.initialChoice(fallback, seed,
                    profile.morality, profile.discipline, profile.reliability, profile.bravery,
                    specialty(profile.hunterClass));
        }
        String ambition = profile.morality >= 70 ? "Protect others" : profile.greed >= 70 ? "Build a prosperous career"
                : profile.ambition >= 70 ? "Earn distinction" : profile.discipline >= 70 ? "Master a specialty" : "Build a stable life";
        return state.enroll(profile.hunterId, career, specialty(profile.hunterClass), ambition, profile.canonical,
                age, !profile.canonical && seed % 4 != 0,
                Math.max(0, cycle), Math.max(0, profile.trainingSessions), Math.max(0, profile.raids));
    }

    private static Career preferredCareer(SocietyHunterProfile p, int seed) {
        if (p.discipline >= 65 && p.reliability >= 65 && p.level >= 15) return Career.INSTRUCTOR;
        if (p.morality >= 75 && p.reliability >= 65) return Career.ASSOCIATION;
        if (p.bravery < 40 && p.ambition < 40) return Career.CIVILIAN;
        return switch ((seed / 5) % 5) { case 0 -> Career.BLACKSMITH; case 1 -> Career.ENCHANTER;
            case 2 -> Career.ALCHEMIST; case 3 -> Career.ENGINEER; default -> Career.RESEARCHER; };
    }

    private static void process(MinecraftServer server, HunterSocietySavedData data, LifeState state,
                                SocietyHunterProfile profile, Person person, long cycle) {
        boolean dead = profile.status == HunterLifeStatus.DEAD;
        boolean active = !dead && profile.status != HunterLifeStatus.RETIRED && !profile.retirementRequested;
        int country = residence(server, profile.hunterId);
        if (person.lastCycle() < cycle && active && rawIdle(profile)) {
            state.working(profile.hunterId, cycle);
            placeAdvancedGraduate(server,data,state,profile,person,country,cycle);
            // A proven experienced Hunter can choose instruction after actual native training and raids.
            if (state.autonomousCareers() && !person.canonical() && person.career() == Career.HUNTER
                    && profile.trainingSessions >= 80 && profile.wins >= 10 && profile.discipline >= 70
                    && profile.reliability >= 65 && profile.bravery < 60 && !profile.careerAffiliationOverride
                    && !profile.operatorAffiliationOverride && !profile.hasIndependentWorldActivity()
                    && !profile.hasActivePublicContractReservation(server.overworld().getGameTime())
                    && Math.floorMod(profile.hunterId.hashCode(), 7) == 0) {
                if (state.changeCareer(profile.hunterId, Career.INSTRUCTOR, cycle))
                    profile.addCareerEvent("Chose an instructor career after sustained field and training experience.");
            }
            if (state.autonomousCareers() && !person.canonical() && person.career() == Career.HUNTER
                    && cycle - person.enrolledCycle() >= 7 && profile.bravery <= 30
                    && (profile.careerSatisfaction < 60 || profile.totalInjuries >= 2)
                    && !profile.careerAffiliationOverride && !profile.operatorAffiliationOverride
                    && !profile.hasIndependentWorldActivity()
                    && !profile.hasActivePublicContractReservation(server.overworld().getGameTime())) {
                Career choice = preferredCareer(profile, Math.floorMod(profile.hunterId.hashCode(), 10_000));
                if (state.changeCareer(profile.hunterId, choice, cycle))
                    profile.addCareerEvent("Chose a safer professional career after reflecting on native service and injuries.");
            }
        }
        boolean alreadyTrained = profile.trainingSessions > person.observedTraining();
        // Observe residency before choosing mentors. No birthplace/nationality or physical position is changed.
        state.observe(profile.hunterId, cycle, Math.max(0, profile.trainingSessions), Math.max(0, profile.raids),
                active, dead, country, routine(profile, person));
        NativePhysiologyBridge.observe(server, data, state, profile.hunterId, cycle);
        if (!active) {
            // Retirement remains inactive for every ordinary career and raid producer.
            // Explicitly adopted retired instruction only publishes this existing instructor.
            if (instructorCurrent(server, data, state, profile)) state.registerInstructor(profile.hunterId);
            return;
        }
        if (rawIdle(profile))
            com.huntersandgates.immersion.ProfessionDutyService.observeDaily(server, data, profile.hunterId, cycle);
        state.registerInstructor(profile.hunterId);
        if (country >= 0 && person.career() == Career.INSTRUCTOR &&
                state.academies().stream().anyMatch(a -> a.country() == country && a.instructors().contains(profile.hunterId)))
            com.huntersandgates.history.NativeChronicleRuntime.observeInstitution(server, data, country, cycle,
                    com.huntersandgates.history.WorldChronicle.Kind.ACADEMY_STAFFED_OBSERVED);
        Study study = study(server, profile);
        if (person.mentor() != null && !AcademyQualifications.acceptsLessons(person.credential(), study.continued()))
            state.releaseMentor(profile.hunterId,cycle);
        if (person.mentor() != null) {
            SocietyHunterProfile teacher = data.getHunterProfile(person.mentor());
            Person biography = state.person(person.mentor());
            int teacherCountry = teacher == null ? -1 : residence(server, teacher.hunterId);
            if (teacher == null || biography == null || !instructorCurrent(server, data, state, teacher)
                    || study.continued() && !mentorLevelGap(server, study, teacher)
                    || country >= 0 && teacherCountry >= 0 && teacherCountry != country) state.releaseMentor(profile.hunterId, cycle);
        }
        if (person.mentor() == null && AcademyQualifications.acceptsLessons(person.credential(), study.continued())
                && profile.discipline >= 55 && (study.continued() || profile.level < 70) && rawIdle(profile)
                && profile.combatFatigue <= 75 && person.career() == Career.HUNTER) {
            for (UUID candidate : state.candidateMentors(country, person.specialty())) {
                SocietyHunterProfile teacher = data.getHunterProfile(candidate);
                if (teacher != null && mentorLevelGap(server, study, teacher) && instructorIdle(server, data, state, teacher)
                        && country >= 0 && residence(server, candidate) == country
                        && state.assignMentor(profile.hunterId, candidate, cycle, study.continued())) break;
            }
        }
        if (!alreadyTrained && person.mentor() != null) lesson(server, data, state, profile, cycle);
        supportPartner(data, state, profile, cycle);
        LifeFamilyService.considerHousehold(server, data, state, profile, cycle);
        if (rawIdle(profile) && state.relationshipsEnabled()) socialVisit(server, data, state, profile, cycle);
        if (person.predecessor() == null && !person.canonical()) {
            for (UUID previous : state.candidatePredecessors(country, person.specialty())) {
                if (state.succession(previous, profile.hunterId, cycle)) {
                    com.huntersandgates.history.NativeChronicleRuntime.professionalSuccession(
                            server, data, previous, profile.hunterId, country, cycle);
                    break;
                }
            }
        }
    }

    /** Career placement uses an earned credential and actual vacancies, never force-moves a guild member. */
    private static void placeAdvancedGraduate(MinecraftServer server,HunterSocietySavedData data,LifeState state,
                                              SocietyHunterProfile profile,Person person,int country,long cycle) {
        var credential=person.credential();
        if (!state.autonomousCareers() || credential==null || credential.tier()!=AcademyQualifications.Tier.ADVANCED
                || cycle<=credential.cycle() || country<0 || person.canonical() || person.career()!=Career.HUNTER
                || profile.slrGuildId!=null || profile.operatorAffiliationOverride || profile.careerAffiliationOverride
                || profile.hasIndependentWorldActivity() || profile.hasActivePublicContractReservation(server.overworld().getGameTime())
                || profile.staffRole!=null&&!profile.staffRole.isBlank() || profile.reliability<70 || profile.bravery>=60) return;
        Career choice=null;
        if (profile.discipline>=75 && profile.level>=15) {
            long instructors=state.candidateMentors(country,person.specialty()).stream()
                    .map(data::getHunterProfile).filter(java.util.Objects::nonNull)
                    .filter(teacher->instructorCurrent(server,data,state,teacher)&&residence(server,teacher.hunterId)==country).count();
            if(instructors<2)choice=Career.INSTRUCTOR;
        }
        if(choice==null && profile.morality>=80 && profile.careerSatisfaction<65)choice=Career.ASSOCIATION;
        if(choice==null && profile.discipline>=75 && profile.bravery<40 && profile.careerSatisfaction<60)
            choice=preferredCareer(profile,Math.floorMod(profile.hunterId.hashCode(),10_000));
        if(choice!=null && state.changeCareer(profile.hunterId,choice,cycle))
            profile.addCareerEvent("Accepted a compatible professional placement after advanced academy graduation.");
    }

    private static void supportPartner(HunterSocietySavedData data, LifeState state, SocietyHunterProfile donor, long cycle) {
        Person biography = state.person(donor.hunterId);
        SocietyHunterProfile recipient = biography.partner() == null ? null : data.getHunterProfile(biography.partner());
        if (recipient == null || recipient.injuryDaysRemaining <= 0 || donor.marketGold <= 100
                || recipient.marketGold >= donor.marketGold || donor.loyalty < 40
                || !state.canSupportPartner(donor.hunterId, recipient.hunterId, cycle)) return;
        long amount = Math.min(25, donor.marketGold / 20);
        if (recipient.marketGold < 0 || recipient.marketGold > Long.MAX_VALUE - amount) return;
        donor.marketGold -= amount; recipient.marketGold += amount;
        state.partnerSupport(donor.hunterId, recipient.hunterId, cycle, amount);
        data.setDirty();
    }

    /** Fee and earned progression share the native saved-data transaction. No credit, free training or refund loops. */
    private static boolean lesson(MinecraftServer server, HunterSocietySavedData data, LifeState state,
                                  SocietyHunterProfile pupil, long cycle) {
        Person biography = state.person(pupil.hunterId);
        SocietyHunterProfile teacher = biography == null || biography.mentor() == null ? null : data.getHunterProfile(biography.mentor());
        int country = residence(server, pupil.hunterId);
        Study study = study(server, pupil);
        if (teacher == null || !rawIdle(pupil) || !instructorIdle(server, data, state, teacher) || pupil.combatFatigue > 75
                || teacher.combatFatigue > 85 || !mentorLevelGap(server, study, teacher)
                || country < 0 || residence(server, teacher.hunterId) != country
                || pupil.trainingSessions == Long.MAX_VALUE
                || !state.canCompleteLesson(pupil.hunterId, teacher.hunterId, cycle, study.continued())) return false;
        long fee = 5L + Math.clamp(teacher.level, 1, 100);
        if (pupil.marketGold < fee || teacher.marketGold < 0 || teacher.marketGold > Long.MAX_VALUE - fee) return false;
        try (var lesson = NativeLessonEvidence.begin(server, data, state, pupil, teacher, cycle, fee)) {
            pupil.marketGold -= fee; teacher.marketGold += fee;
            pupil.operationalState = HunterOperationalState.TRAINING;
            pupil.trainingSessions++;
            pupil.lastOutcome = "academy_training";
            long xp = HunterProgressionRules.trainingXp(1, new Random(pupil.hunterId.getMostSignificantBits()
                    ^ teacher.hunterId.getLeastSignificantBits() ^ cycle));
            lesson.award(xp);
            pupil.combatFatigue = Math.min(100, pupil.combatFatigue + 8);
            teacher.combatFatigue = Math.min(100, teacher.combatFatigue + 2);
            pupil.releaseToIdleIfNotInjured();
            if (state.completeLesson(pupil.hunterId, teacher.hunterId, cycle, pupil.trainingSessions, study.continued())) {
                lesson.completed();
                var earned = state.assessPaidLesson(pupil.hunterId, teacher.hunterId, cycle,
                        pupil.trainingSessions, pupil.raids, pupil.wins);
                if (earned != null && !AcademyQualifications.acceptsLessons(earned, study.continued()))
                    state.releaseMentor(pupil.hunterId, cycle);
            }
            data.setDirty(); return true;
        }
    }

    private static void socialVisit(MinecraftServer server, HunterSocietySavedData data, LifeState state,
                                    SocietyHunterProfile profile, long cycle) {
        HunterEntity entity = loadedIdentity(server, data, profile);
        if (entity == null || entity.getTarget() != null) return;
        var nearby = entity.level().getEntitiesOfClass(HunterEntity.class, entity.getBoundingBox().inflate(4),
                other -> other != entity && other.getTarget() == null && entity.hasLineOfSight(other)
                        && HunterPresenceManager.isSocietyCombatant(other));
        int inspected = 0;
        for (HunterEntity other : nearby) {
            if (inspected++ >= 4) break;
            SocietyHunterProfile peer = HunterPresenceManager.profileFor(data, other);
            if (peer != null && rawIdle(peer) && state.person(peer.hunterId) != null
                    && state.relationshipEvent(profile.hunterId, peer.hunterId, Activity.CONVERSATION,
                            cycle, "conversation", cycle)) break;
        }
    }

    /** Called by mixins around the native committed raid/training operation, not by client packets. */
    public static void recordSharedActivity(HunterSocietySavedData data, List<UUID> participants,
                                            Activity activity, Map<UUID, OutcomeCounters> before) {
        if (data == null || participants == null || before == null || before.isEmpty()) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return;
        if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized()) return;
        var services = SocietyServices.state(server); if (services == null) return;
        LifeState state = services.life(); long changes = state.changes(); long cycle = Math.max(0, data.getSimulationCycle());
        List<SocietyHunterProfile> actual = new ArrayList<>();
        for (UUID id : participants.stream().distinct().limit(64).toList()) {
            SocietyHunterProfile p = data.getHunterProfile(id); OutcomeCounters previous = before.get(id);
            if (p == null || previous == null) continue;
            boolean changed = activity == Activity.TRAINING ? p.trainingSessions > previous.training() : p.raids > previous.raids();
            if (changed && enroll(state, p, cycle) != null) {
                actual.add(p);
                if (activity == Activity.TRAINING) state.recordNativeTraining(id, cycle, p.trainingSessions);
            }
        }
        for (int i = 0; i < actual.size(); i++) for (int j = i + 1; j < Math.min(actual.size(), i + 5); j++) {
            var a = actual.get(i); var b = actual.get(j);
            long sequence = Math.min(activity == Activity.TRAINING ? a.trainingSessions : a.raids,
                    activity == Activity.TRAINING ? b.trainingSessions : b.raids);
            state.relationshipEvent(a.hunterId, b.hunterId, activity, cycle,
                    activity == Activity.TRAINING ? "native_training" : "native_raid", sequence);
        }
        if (state.changes() != changes) data.setDirty();
        if (activity == Activity.RAID_SUCCESS)
            com.huntersandgates.history.NativeGuildPolitics.sharedSuccess(server,data,actual,before,cycle);
    }
    public static Map<UUID, OutcomeCounters> counters(HunterSocietySavedData data, Iterable<UUID> participants) {
        Map<UUID, OutcomeCounters> result = new java.util.LinkedHashMap<>();
        if (data == null || participants == null) return result;
        for (UUID id : participants) {
            if (result.size() >= 64) break;
            SocietyHunterProfile p = data.getHunterProfile(id);
            if (p != null) result.put(id, new OutcomeCounters(p.trainingSessions, p.raids, p.wins));
        }
        return result;
    }

    /** Preserve all native behavior when this optional extension is unbound or has unreadable data. */
    public static boolean permitsCombat(SocietyHunterProfile profile) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return true;
        var services = SocietyServices.state(server); if (services == null) return true;
        Person person = services.life().person(profile.hunterId);
        return person == null || person.career().combat() || person.career() == Career.NATIVE_STAFF;
    }
    /** Native team strength/role rules still run; serious witnessed rivalries can decline a proposed party. */
    public static boolean partyCompatible(List<SocietyHunterProfile> team) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || team == null) return true;
        var services = SocietyServices.state(server); if (services == null) return true;
        for (int i = 0; i < Math.min(team.size(), 32); i++) {
            if (!permitsCombat(team.get(i))) return false;
            for (int j = i + 1; j < Math.min(team.size(), 32); j++) {
                var bond = services.life().relationship(team.get(i).hunterId, team.get(j).hunterId);
                if (bond != null && bond.rivalry() >= 70 && bond.trust() < 0) return false;
            }
        }
        return true;
    }

    /** Management permissions are checked by the caller. Existing missions are never cancelled mid-flight. */
    public static boolean changeCareer(MinecraftServer server, UUID id, Career career) {
        requireThread(server); var services = SocietyServices.state(server); if (services == null) return false;
        var data = HunterSocietySavedData.get(server.overworld()); var p = data.getHunterProfile(id);
        if (p == null || !rawIdle(p) || p.canonical || p.careerAffiliationOverride || p.operatorAffiliationOverride
                || p.hasActivePublicContractReservation(server.overworld().getGameTime()) || p.hasIndependentWorldActivity()
                || (p.staffRole != null && !p.staffRole.isBlank())) return false;
        enroll(services.life(), p, Math.max(0, data.getSimulationCycle()));
        boolean changed = services.life().changeCareer(id, career, Math.max(0, data.getSimulationCycle()));
        if (changed) { p.addCareerEvent("Chose a " + career.name().toLowerCase(Locale.ROOT) + " career."); data.setDirty(); }
        return changed;
    }
    public static boolean requestMentor(MinecraftServer server, UUID pupilId, UUID teacherId) {
        requireThread(server); var services = SocietyServices.state(server); if (services == null) return false;
        var data = HunterSocietySavedData.get(server.overworld()); var pupil = data.getHunterProfile(pupilId); var teacher = data.getHunterProfile(teacherId);
        int country = residence(server, pupilId);
        if (pupil == null || teacher == null || !rawIdle(pupil) || !instructorIdle(server, data, services.life(), teacher)
                || country < 0 || residence(server, teacherId) != country) return false;
        Study study = study(server, pupil);
        if (!mentorLevelGap(server, study, teacher)) return false;
        boolean accepted = services.life().assignMentor(pupilId, teacherId, Math.max(0, data.getSimulationCycle()), study.continued());
        if (accepted) data.setDirty(); return accepted;
    }

    /** Read the existing canonical owner only while it can accept future native progression. */
    private static Study study(MinecraftServer server, SocietyHunterProfile pupil) {
        if (NativeSocietyGrowthBridge.evolutionGrowthActive(server, pupil)) {
            var progress = NativeSocietyGrowthBridge.evolutionProgress(server, pupil.hunterId);
            if (progress.isPresent()) return new Study(progress.get().level(), true);
        }
        return new Study(BigInteger.valueOf(pupil.level), false);
    }

    private static boolean mentorLevelGap(MinecraftServer server, Study pupil, SocietyHunterProfile teacher) {
        BigInteger teacherLevel = BigInteger.valueOf(teacher.level);
        if (pupil.continued()) teacherLevel = NativeSocietyGrowthBridge.evolutionProgress(server, teacher.hunterId)
                .map(com.huntersandgates.society.EvolutionProgress::level).orElse(teacherLevel);
        return AcademyQualifications.mentorLevelGap(pupil.level(), teacherLevel);
    }
    /** One paid lesson; callers must authorize management of this native student. */
    public static boolean trainAtAcademy(MinecraftServer server, UUID pupilId) {
        requireThread(server); var services = SocietyServices.state(server); if (services == null) return false;
        var data = HunterSocietySavedData.get(server.overworld()); var pupil = data.getHunterProfile(pupilId);
        Person biography = services.life().person(pupilId);
        if (pupil == null || biography == null || pupil.trainingSessions != biography.observedTraining()) return false;
        return lesson(server, data, services.life(), pupil, Math.max(0, data.getSimulationCycle()));
    }
    public static List<AcademyView> academyViews(MinecraftServer server) {
        var services = SocietyServices.state(server); if (services == null) return List.of();
        var data = HunterSocietySavedData.get(server.overworld()); LifeState state = services.life();
        return state.academies().stream().map(a -> new AcademyView(a.country(), a.name(), a.instructors().stream()
                .filter(id -> publishedInstructor(server,state,a.country(),id))
                .map(data::getHunterProfile).filter(java.util.Objects::nonNull).map(p -> boundedName(p.name)).limit(32).toList(),
                (int) state.people().stream().filter(p -> p.active() && p.country() == a.country() && p.mentor() != null).count(), a.completedLessons(),
                state.people().stream().filter(p -> disclosedCredential(services, p, a.country())).count(),
                state.people().stream().filter(p -> disclosedCredential(services, p, a.country())
                        && p.credential().tier() == AcademyQualifications.Tier.ADVANCED).count())).toList();
    }

    private static boolean disclosedCredential(com.huntersandgates.society.SocietyServicesState services, Person p, int country) {
        var registration = services.civic().registration(p.id());
        return p.credential() != null && p.credential().country() == country
                && registration != null && !registration.concealed();
    }
    /** Only existing instructors are listed; registration concealment and current native residence are checked. */
    private static boolean publishedInstructor(MinecraftServer server,LifeState state,int country,UUID id){
        var person=state.person(id);var services=SocietyServices.state(server);
        if(person==null||services==null||person.country()!=country||person.career()!=Career.INSTRUCTOR
                ||residence(server,id)!=country)return false;
        var registration=services.civic().registration(id);
        var data=HunterSocietySavedData.get(server.overworld());var profile=data.getHunterProfile(id);
        return instructorCurrent(server,data,state,profile)&&(registration==null||!registration.concealed());
    }
    public static boolean hasAvailablePlayerInstructor(MinecraftServer server,int country){
        requireThread(server);
        var services=SocietyServices.state(server);if(services==null)return false;
        var state=services.life();
        var academy=state.academies().stream().filter(a->a.country()==country).findFirst().orElse(null);
        if(academy==null)return false;
        var data=HunterSocietySavedData.get(server.overworld());
        return academy.instructors().stream().anyMatch(id->{
            var teacher=data.getHunterProfile(id);
            var registration=services.civic().registration(id);
            // Native isAvailable() is combat eligibility: the career hook deliberately excludes instructors.
            // Teaching uses the same raw idle/fatigue checks as native academy lessons, without admitting raids.
            return teacher!=null&&publishedInstructor(server,state,country,id)&&instructorIdle(server,data,state,teacher)
                    &&teacher.combatFatigue<=85&&!teacher.hasIndependentWorldActivity()
                    &&!teacher.hasActivePublicContractReservation(server.overworld().getGameTime())
                    &&registration!=null&&(registration.status()==com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE
                    ||teacher.status==HunterLifeStatus.RETIRED
                    &&registration.status()==com.huntersandgates.society.civic.CivicState.LicenseStatus.RETIRED);
        });
    }
    public static SocietyView.AcademyPanel academyPanel(ServerPlayer viewer,int country,String region){
        var server=viewer.getServer();requireThread(server);
        var services=SocietyServices.state(server);if(services==null)return null;
        var data=HunterSocietySavedData.get(server.overworld());var state=services.life();
        var academy=state.academies().stream().filter(a->a.country()==country).findFirst().orElse(null);
        if(academy==null)return null;
        boolean owner=CountryServer.canEdit(viewer);
        var instructors=academy.instructors().stream().filter(id->publishedInstructor(server,state,country,id))
                .limit(32).map(id->{
                    var profile=data.getHunterProfile(id);
                    String name=boundedName(profile.name).replaceAll("[\\p{Cntrl}§]"," ").strip();
                    return new SocietyView.AcademyInstructor(name.isBlank()?"Unnamed Hunter":name,
                            state.person(id).specialty().name(),owner?id.toString():"");
                }).toList();
        int students=(int)state.people().stream().filter(p->p.active()&&p.country()==country&&p.mentor()!=null).count();
        return new SocietyView.AcademyPanel(country,region,students,academy.completedLessons(),owner,instructors);
    }

    /** Select an actual NPC mentor through the established service, without granting training or charging tuition. */
    public static boolean assignAcademyMentor(ServerPlayer viewer,int country,UUID instructor,String pupilName){
        if(viewer==null||!CountryServer.canEdit(viewer)||!viewer.isAlive()||viewer.isRemoved()||pupilName==null||pupilName.isBlank())return false;
        var server=viewer.getServer();requireThread(server);
        var services=SocietyServices.state(server);if(services==null)return false;
        var state=services.life();var academy=state.academies().stream().filter(a->a.country()==country).findFirst().orElse(null);
        if(academy==null||!academy.instructors().contains(instructor)||!publishedInstructor(server,state,country,instructor))return false;
        var data=HunterSocietySavedData.get(server.overworld());
        var candidates=data.allHunterProfiles().stream().filter(p->p!=null&&p.name!=null&&p.name.equalsIgnoreCase(pupilName.strip())).toList();
        if(candidates.size()!=1)return false;
        var pupil=candidates.getFirst();var registration=services.civic().registration(pupil.hunterId);
        if(pupil.canonical||registration!=null&&registration.concealed()||residence(server,pupil.hunterId)!=country)return false;
        return requestMentor(server,pupil.hunterId,instructor);
    }

    public static String interact(ServerPlayer player, UUID hunterId) {
        MinecraftServer server = player.getServer(); requireThread(server);
        var services = SocietyServices.state(server); if (services == null) return "Society records are unavailable.";
        var data = HunterSocietySavedData.get(server.overworld()); var p = data.getHunterProfile(hunterId);
        if (p == null || !alive(p)) return "This Hunter is unavailable.";
        HunterEntity entity = loadedIdentity(server, data, p);
        if (entity == null || entity.level() != player.level() || player.distanceToSqr(entity) > 64
                || !player.hasLineOfSight(entity) || entity.getTarget() != null) return "Meet this Hunter nearby, outside combat, to talk.";
        enroll(services.life(), p, Math.max(0, data.getSimulationCycle()));
        if (!services.life().playerConversation(hunterId, player.getUUID(), Math.max(0, data.getSimulationCycle())))
            return "You have already spent time together today.";
        p.adjustPlayerOpinion(player.getUUID(), 1); data.setDirty();
        com.huntersandgates.phone.PhoneChatService.recordConversation(player,hunterId,Math.max(0,data.getSimulationCycle()));
        return boundedName(p.name) + " remembers your conversation.";
    }

    /** Local meeting admission uses only the real loaded native body. No pathfinding, reservation of duties or tracking. */
    public static boolean nearbyMeetingContact(ServerPlayer player,UUID hunterId) {
        MinecraftServer server=player.getServer();requireThread(server);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator())return false;
        var data=HunterSocietySavedData.get(server.overworld());var p=data.getHunterProfile(hunterId);
        if(p==null||!rawIdle(p))return false;
        HunterEntity entity=loadedIdentity(server,data,p);
        return entity!=null&&entity.isAlive()&&!entity.isRemoved()&&entity.level()==player.level()
                &&player.distanceToSqr(entity)<=24*24&&player.hasLineOfSight(entity)
                &&!entity.isInvisibleTo(player)&&entity.getTarget()==null;
    }
    private static HunterEntity loadedIdentity(MinecraftServer server, HunterSocietySavedData data, SocietyHunterProfile p) {
        if (p.presenceEntityId == null) return null;
        for (var level : server.getAllLevels()) {
            Entity entity = level.getEntity(p.presenceEntityId);
            if (entity instanceof HunterEntity hunter && HunterPresenceManager.isSocietyCombatant(hunter)
                    && HunterPresenceManager.profileFor(data, hunter) == p) return hunter;
        }
        return null;
    }
    private static int residence(MinecraftServer server, UUID id) {
        var saved = CountryServer.data(server); if (!saved.healthy()) return -1;
        var citizen = saved.state().citizen(id); return citizen == null ? -1 : citizen.residence();
    }
    private static boolean alive(SocietyHunterProfile p) {
        return p.status != HunterLifeStatus.DEAD && p.status != HunterLifeStatus.RETIRED && !p.retirementRequested;
    }
    /** Exact original owner and biography; inactive records alone never authenticate a retired teacher. */
    private static boolean instructorCurrent(MinecraftServer server, HunterSocietySavedData data, LifeState state,
                                             SocietyHunterProfile teacher) {
        if (server == null || !server.isSameThread() || server.overworld() == null || teacher == null
                || teacher.hunterId == null || data != HunterSocietySavedData.get(server.overworld())
                || data.getHunterProfile(teacher.hunterId) != teacher) return false;
        var carrier = (com.huntersandgates.society.SocietyServicesCarrier) (Object) data;
        if (carrier.hg$getQuarantinedServices() != null || carrier.hg$getServices() == null
                || carrier.hg$getServices().life() != state) return false;
        Person biography = state.person(teacher.hunterId);
        if (biography == null || biography.dead() || biography.career() != Career.INSTRUCTOR) return false;
        if (teacher.status != HunterLifeStatus.RETIRED) return biography.active() && alive(teacher);
        return state.retiredTeachingEnabled() && !biography.active() && teacher.injuryDaysRemaining <= 0
                && teacher.operationalState == HunterOperationalState.IDLE
                && !teacher.hasIndependentWorldActivity()
                && !teacher.hasActivePublicContractReservation(server.overworld().getGameTime());
    }
    /** Package-owned paid-source guard shared by admission and the transient lesson capability. */
    static boolean instructorIdle(MinecraftServer server, HunterSocietySavedData data, LifeState state,
                                  SocietyHunterProfile teacher) {
        return instructorCurrent(server, data, state, teacher)
                && (teacher.status == HunterLifeStatus.RETIRED || rawIdle(teacher));
    }
    private static boolean rawIdle(SocietyHunterProfile p) {
        return alive(p) && p.status == HunterLifeStatus.ACTIVE && p.injuryDaysRemaining <= 0
                && (p.operationalState == null || p.operationalState == HunterOperationalState.IDLE);
    }
    private static Routine routine(SocietyHunterProfile p, Person person) {
        if (p.status == HunterLifeStatus.DEAD) return Routine.DECEASED;
        if (p.status == HunterLifeStatus.RETIRED || p.retirementRequested) return Routine.RETIRED;
        if (p.status == HunterLifeStatus.INJURED || p.injuryDaysRemaining > 0) return Routine.RECOVERING;
        if (!rawIdle(p)) return Routine.NATIVE_ACTIVITY;
        return person.career() == Career.INSTRUCTOR ? Routine.INSTRUCTING : person.career().combat() ? Routine.AVAILABLE : Routine.WORKING;
    }
    private static Specialty specialty(String value) {
        if (value == null) return Specialty.GENERAL;
        return switch (value.toUpperCase(Locale.ROOT)) { case "FIGHTER", "WARRIOR" -> Specialty.FRONTLINE;
            case "TANK" -> Specialty.PROTECTION; case "RANGER", "ARCHER" -> Specialty.MARKSMAN;
            case "MAGE" -> Specialty.ARCANE; case "HEALER" -> Specialty.MEDIC; case "ASSASSIN" -> Specialty.SCOUT;
            default -> Specialty.GENERAL; };
    }
    private static String boundedName(String name) { return name == null ? "Hunter" : name.substring(0, Math.min(80, name.length())); }
    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Life operations require the server thread");
    }
}
