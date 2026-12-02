package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.monster.GateEmergencyAdvisory;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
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
        // Only the native work checkpoint is credited, at most once per society day.
        // No raid completion, resource creation, reward or unverified public report.
        if (services.life().recordProfessionalWork(id, cycle)) data.setDirty();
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
        if (duty == Duty.GATE_INSPECTION) {
            var reading = GateScannerService.forInspector(body, CountryServer.data(server).state(), registration.country());
            if (reading == null) return no("The inspector has no visible, measurable Gate nearby.");
            message = reading.reading() + " This is a provisional assessment, not entry permission.";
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
        if (services.life().recordProfessionalWork(id, cycle)) data.setDirty();
        return new Result(true, message);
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
