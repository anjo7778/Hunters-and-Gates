package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.monster.GateEmergencyAdvisory;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.NativeGateSurveyReceipt;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.solocraft.entity.HunterEntity;

/** Native Society only. No second staff roster, economy, job scheduler or Gate lifecycle. */
public final class ProfessionDutyService {
    public enum Duty { NONE, GATE_INSPECTION, PUBLIC_NEWS, SECURITY_ADVISORY, GATE_RESOURCES, PORTER, MEDICAL_CARE, RANK_REVIEW }
    public record Result(boolean ok, String message) {}
    private ProfessionDutyService() {}

    public static Duty publicDuty(SocietyServicesState services, UUID id) {
        if (services == null || id == null) return Duty.NONE;
        var p = services.life().person(id);
        var r = services.civic().registration(id);
        if (p == null || !p.active() || p.dead() || r == null || r.player() || r.concealed()
                || r.status() != CivicState.LicenseStatus.ACTIVE) return Duty.NONE;
        if (p.career() == LifeState.Career.ASSOCIATION
                && services.civic().publicStaffDepartment(id) == CivicState.Department.GATES)
            return Duty.GATE_INSPECTION;
        if (p.career() == LifeState.Career.ASSOCIATION
                && services.civic().publicStaffDepartment(id) == CivicState.Department.EVALUATION)
            return Duty.RANK_REVIEW;
        if (p.career() == LifeState.Career.POLICE_OFFICER || p.career() == LifeState.Career.SOLDIER
                || p.career() == LifeState.Career.ASSOCIATION
                    && services.civic().publicStaffDepartment(id) == CivicState.Department.EMERGENCY_RESPONSE)
            return Duty.SECURITY_ADVISORY;
        if (p.career() == LifeState.Career.MEDICAL_WORKER
                || p.career() == LifeState.Career.ALCHEMIST && p.specialty() == LifeState.Specialty.MEDIC
                    && services.civic().publicStaffDepartment(id) == CivicState.Department.MEDICAL)
            return Duty.MEDICAL_CARE;
        if (p.career() == LifeState.Career.PORTER) return Duty.PORTER;
        if (p.career() == LifeState.Career.GATE_MINER || p.career() == LifeState.Career.MATERIAL_COLLECTOR)
            return Duty.GATE_RESOURCES;
        return p.career() == LifeState.Career.REPORTER ? Duty.PUBLIC_NEWS : Duty.NONE;
    }

    static HunterEntity availableBody(MinecraftServer server, HunterSocietySavedData data,
                                                SocietyHunterProfile p, int country) {
        if (p == null || p.hunterId == null || p.presenceEntityId == null
                || p.status != HunterLifeStatus.ACTIVE || p.retirementRequested
                || p.injuryDaysRemaining > 0 || !p.isOperationallyIdle()
                || p.hasIndependentWorldActivity()
                || p.hasActivePublicContractReservation(server.overworld().getGameTime())) return null;
        if (!(server.overworld().getEntity(p.presenceEntityId) instanceof HunterEntity body)
                || !body.isAlive() || body.isRemoved() || body.getTarget() != null
                || body.getPersistentData().getBoolean("hs_gate_staging_helper")
                || body.getPersistentData().getBoolean("hs_gate_break_responder")
                || !HunterPresenceManager.isSocietyCombatant(body)
                || HunterPresenceManager.profileFor(data, body) != p
                || TournamentService.protectedEntity(body)) return null;
        var saved = CountryServer.data(server);
        if (!saved.healthy()) return null;
        var citizen = saved.state().citizen(p.hunterId);
        if (citizen == null || citizen.residence() != country
                || saved.state().countryAt(body.getX(), body.getZ()) != country) return null;
        return body;
    }

    static SocietyServicesState existingServices(HunterSocietySavedData data) {
        if (!((Object) data instanceof SocietyServicesCarrier carrier)
                || carrier.hg$getQuarantinedServices() != null) return null;
        return carrier.hg$getServices();
    }

    /** One bounded check when the existing biography work cursor processes this actual worker. */
    public static void observeDaily(MinecraftServer server, HunterSocietySavedData data,
                                    UUID id, long cycle) {
        var services = existingServices(data);
        var duty = publicDuty(services,id);
        if (duty != Duty.GATE_INSPECTION && duty != Duty.MEDICAL_CARE
                && duty != Duty.PORTER && duty != Duty.GATE_RESOURCES) return;
        int country = services.civic().registration(id).country();
        var profile = data.getHunterProfile(id);
        var body = availableBody(server, data, profile, country);
        if (body == null) return;
        if(duty==Duty.PORTER||duty==Duty.GATE_RESOURCES){
            NativeMiningWork.observeWorker(server,data,services,profile,body,country,cycle);
            return;
        }
        if (duty == Duty.MEDICAL_CARE) {
            MedicalDutyService.observeDaily(data,services,id,body,country,cycle);
            return;
        }
        var reading = GateScannerService.forInspector(body, CountryServer.data(server).state(), country);
        if (reading == null) return;
        // Preserve the original nearest reading and the existing once-per-day work owner.
        // Optional learning can observe only that exact successful work transaction.
        var survey = SurveyWork.begin(server, data, services, profile, body, country, cycle, reading);
        if (services.life().recordProfessionalWork(id, cycle)) {
            data.setDirty(); if (survey != null) survey.completed();
        }
    }

    public static Result interact(ServerPlayer viewer, UUID id) {
        return interact(viewer,id,false);
    }

    /** Distinct explicit user action, never inferred from a read-only status request. */
    public static Result collectCrystals(ServerPlayer viewer, UUID id) {
        return interact(viewer,id,true);
    }

    private static Result interact(ServerPlayer viewer, UUID id, boolean collect) {
        var server = viewer.getServer();
        if (server == null || !server.isSameThread() || !viewer.isAlive() || viewer.isRemoved()
                || viewer.isSpectator() || !viewer.level().dimension().equals(Level.OVERWORLD)
                || TournamentService.protectedEntity(viewer)) return no("Meet a professional outside combat in the Overworld.");
        var data = SocietyServices.nativeData(server);
        var services = existingServices(data);
        var duty = publicDuty(services, id);
        if (duty == Duty.NONE || collect && duty != Duty.PORTER)
            return no("No eligible public professional service is available from this person.");
        var registration = services.civic().registration(id);
        var body = availableBody(server, data, data.getHunterProfile(id), registration.country());
        if (body == null || body.level() != viewer.level() || viewer.distanceToSqr(body) > 64
                || !viewer.hasLineOfSight(body)) return no("Meet the available professional nearby and outside combat.");
        if (duty == Duty.GATE_RESOURCES || duty == Duty.PORTER)
            return GateWorkforceService.interact(viewer,data,services,data.getHunterProfile(id),
                    body,registration.country(),collect);
        long cycle = Math.max(0, data.getSimulationCycle());
        if (duty == Duty.RANK_REVIEW) {
            if (!com.huntersandgates.integration.NativeHunterAccess.isAwakened(viewer))
                return no("Complete native awakening and rank evaluation before requesting a review.");
            return new Result(true,HumanAssessmentReading.standard(
                    com.huntersandgates.integration.NativeHunterAccess.rank(viewer))
                    + " This is a review, not a new evaluation or license registration.");
        }
        if (duty == Duty.MEDICAL_CARE)
            return MedicalDutyService.treat(data,services,id,body,viewer,registration.country(),cycle);
        String message;
        SurveyWork survey = null;
        if (duty == Duty.GATE_INSPECTION) {
            var reading = GateScannerService.forInspector(body, CountryServer.data(server).state(), registration.country());
            if (reading == null) return no("The inspector has no visible, measurable Gate nearby.");
            message = reading.reading() + " This is a provisional assessment, not entry permission.";
            survey = SurveyWork.begin(server, data, services, data.getHunterProfile(id), body,
                    registration.country(), cycle, reading);
        } else if (duty == Duty.SECURITY_ADVISORY) {
            var saved = MonsterSocietyServer.existingData(server);
            if (saved == null) return no("The emergency advisory records are unavailable.");
            var report = GateEmergencyAdvisory.nearest(GateEmergencyAdvisory.activeReports(saved.state()),
                    body.getX(),body.getZ(),GateEmergencyAdvisory.RADIUS);
            if (report.isEmpty()) return new Result(true,
                    "No active emergency advisory is recorded nearby. That does not establish that the area is safe.");
            message = report.get().message() + " Conventional weapons do not defeat magical beasts.";
            if(NativeLocalPatrol.assembled(body))
                message += " This responder has reached a temporary assembly point away from reported danger. It is not a verified shelter.";
        } else {
            message = verifiedLocalHeadline(services.civic(), registration.country(), cycle);
            if (message == null) return no("The reporter has no verified local news yet.");
        }
        if (services.life().recordProfessionalWork(id, cycle)) {
            data.setDirty(); if (survey != null) survey.completed();
        }
        return new Result(true, message);
    }

    /** Ephemeral observations surrounding only the original inspector work commit. */
    private static final class SurveyWork {
        final MinecraftServer server;
        final HunterSocietySavedData data;
        final SocietyServicesState services;
        final LifeState life;
        final LifeState.Person person;
        final SocietyHunterProfile profile;
        final NativeGrowthState growth;
        final HunterEntity body;
        final Entity gate;
        final Object countryOwner, registration;
        final CountryState countries;
        final EvolutionPolicyServer.ScoutingView policy;
        final int country, threat, workDaysBefore;
        final long cycle, previousWorkCycle, tick;
        boolean completed, invalidated;
        NativeGateSurveyReceipt receipt;

        private SurveyWork(MinecraftServer server, HunterSocietySavedData data, SocietyServicesState services,
                           SocietyHunterProfile profile, HunterEntity body, int country, long cycle,
                           GateScannerService.Measurement reading, EvolutionPolicyServer.ScoutingView policy,
                           NativeGrowthState growth) {
            this.server = server; this.data = data; this.services = services; this.life = services.life();
            this.profile = profile; this.person = life.person(profile.hunterId); this.body = body;
            this.gate = reading.gate(); this.threat = reading.threat(); this.country = country;
            this.registration = services.civic().registration(profile.hunterId);
            var saved = CountryServer.data(server); this.countryOwner = saved; this.countries = saved.state();
            this.cycle = cycle; this.tick = server.overworld().getGameTime(); this.policy = policy; this.growth = growth;
            this.previousWorkCycle = person.lastWorkCycle(); this.workDaysBefore = person.workDays();
        }

        static SurveyWork begin(MinecraftServer server, HunterSocietySavedData data, SocietyServicesState services,
                                SocietyHunterProfile profile, HunterEntity body, int country, long cycle,
                                GateScannerService.Measurement reading) {
            // A failure of the optional source never changes the original professional action.
            try {
                var policy = EvolutionPolicyServer.scouting(server);
                if (!policy.healthy() || !policy.adopted() || profile == null || reading == null) return null;
                var holder = (NativeGrowthCarrier) (Object) profile; var growth = holder.hg$getGrowth();
                if (holder.hg$getQuarantinedGrowth() != null || growth == null || growth.evolution() == null
                        || !profile.hunterId.equals(growth.hunterId()) || services.life().person(profile.hunterId) == null) return null;
                var work = new SurveyWork(server, data, services, profile, body, country, cycle, reading, policy, growth);
                return work.current(false) ? work : null;
            } catch (RuntimeException invalid) { return null; }
        }

        /** A failed observation cannot be revived by restoring a replaced object. */
        boolean current(boolean committed) {
            if (invalidated) return false;
            boolean valid = server.isSameThread() && server.overworld() != null
                    && data == SocietyServices.nativeData(server) && existingServices(data) == services
                    && services.life() == life && life.person(profile.hunterId) == person
                    && data.getHunterProfile(profile.hunterId) == profile && !profile.canonical
                    && ((NativeGrowthCarrier) (Object) profile).hg$getGrowth() == growth
                    && ((NativeGrowthCarrier) (Object) profile).hg$getQuarantinedGrowth() == null
                    && data.getSimulationCycle() == cycle && server.overworld().getGameTime() == tick
                    && services.civic().registration(profile.hunterId) == registration
                    && publicDuty(services, profile.hunterId) == Duty.GATE_INSPECTION
                    && services.civic().registration(profile.hunterId).country() == country
                    && availableBody(server, data, profile, country) == body
                    && body.getLastDamageSource() == null && !body.isOnFire() && !body.isPassenger()
                    && !com.huntersandgates.society.commerce.CommerceService.securityReserved(profile.hunterId)
                    && gate != null && server.overworld().getEntity(gate.getUUID()) == gate
                    && server.overworld().isPositionEntityTicking(body.blockPosition())
                    && server.overworld().isPositionEntityTicking(gate.blockPosition())
                    && (committed ? person.lastWorkCycle() == cycle
                        && person.workDays() == Math.min((long) Integer.MAX_VALUE, (long) workDaysBefore + 1)
                        : person.lastWorkCycle() == previousWorkCycle && person.workDays() == workDaysBefore
                        && life.canRecordProfessionalWork(profile.hunterId, cycle));
            var journey = services.cityLife().hunterJourney(profile.hunterId);
            valid = valid && (journey == null || journey.terminal());
            if (valid) {
                var saved = CountryServer.data(server);
                var measured = saved == countryOwner && saved.healthy() && saved.state() == countries
                        ? GateScannerService.forInspector(body, countries, country,
                            candidate -> candidate.gate() == gate && candidate.threat() == threat) : null;
                valid = measured != null;
            }
            if (!valid) invalidated = true;
            return valid;
        }

        void completed() {
            if (completed) return;
            completed = true;
            try {
                if (!current(true)) return;
                receipt = new NativeGateSurveyReceipt(profile.hunterId, body.getUUID(), gate.getUUID(), cycle,
                        previousWorkCycle, workDaysBefore, person.workDays(), tick, policy.revision(), country, threat);
                NativeSocietyGrowthBridge.gateSurveyCompleted(new SurveyCompletion(this));
            } catch (RuntimeException invalid) { invalidated = true; }
        }
    }

    /** Only the actual inspector commit can construct this single-use capability. */
    public static final class SurveyCompletion {
        private final SurveyWork work;
        private boolean consumed, mayLearn;
        private SurveyCompletion(SurveyWork work) { this.work = work; }
        public MinecraftServer server() { return work.server; }
        public HunterSocietySavedData owner() { return work.data; }
        public SocietyHunterProfile hunter() { return work.profile; }
        public NativeGrowthState baseline() { return work.growth; }
        public boolean mayLearn() { return consumed && mayLearn; }
        public NativeGateSurveyReceipt consume() {
            if (consumed) return null;
            consumed = true;
            if (!work.completed || work.receipt == null || !work.current(true)) return null;
            var current = EvolutionPolicyServer.scouting(work.server);
            mayLearn = work.policy.enabled() && current.healthy() && current.adopted() && current.enabled()
                    && current.revision() == work.policy.revision();
            return work.receipt;
        }
    }

    /** Bounded existing public history only. Recheck concealment; never quote private fields or raw detail. */
    public static String verifiedLocalHeadline(CivicState state, int country, long cycle) {
        if (state == null || country < 0 || cycle < 0) return null;
        CivicState.News selected = null;
        for (var item : state.news())
            if (item.verified() && item.country() == country && item.cycle() <= cycle
                    && (selected == null || item.cycle() >= selected.cycle())) selected = item;
        if (selected == null) return null;
        var current = state.registration(selected.subject());
        String name = selected.anonymous() || current != null && current.concealed()
                ? "Anonymous Hunter" : selected.name();
        return "Local news (day " + selected.cycle() + "): "
                + selected.topic().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                + " — " + name + ".";
    }

    private static Result no(String message) { return new Result(false, message); }
}
