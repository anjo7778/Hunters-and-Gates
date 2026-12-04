package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.monster.GateEmergencyAdvisory;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.FamilyState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;

/** Prototype abstract civilian-family illness; physical city medicine is not yet integrated. */
public final class EternalSlumberService {
    private EternalSlumberService() {}

    /** An explicitly regional proxy: the family record has a country, not a living body or exposure position. */
    public static UUID regionalExposure(MinecraftServer server, FamilyState families, FamilyState.Dependent adult) {
        if (server == null || !server.isSameThread() || adult == null || !families.slumberEnabled()) return null;
        var countries = CountryServer.data(server);
        var monsters = MonsterSocietyServer.existingData(server);
        if (!countries.healthy() || monsters == null) return null;
        long worldDay = server.overworld().getGameTime() / 24_000L;
        var ledger = monsters.state().disasters();
        return GateEmergencyAdvisory.activeReports(monsters.state()).stream()
                .filter(report -> ledger.incident(report.id()).filter(incident ->
                        SlumberPolicy.recentWitness(families.slumberEnabledWorldDay(),incident.detectedDay(),worldDay)).isPresent())
                .filter(report -> report.observedAreas().stream().anyMatch(anchor ->
                        countries.state().countryAt(anchor.x(),anchor.z()) == adult.country()))
                .map(GateEmergencyAdvisory.Report::id).sorted().findFirst().orElse(null);
    }

    /**
     * Explicit world-owner prototype action. Abstract patient is not spawned or
     * moved; an actual local available medic and held specialized item are required.
     * Ordinary first aid cannot cure the condition.
     */
    public static ProfessionDutyService.Result treat(ServerPlayer viewer, UUID patientId) {
        var server = viewer.getServer();
        if (server == null || !server.isSameThread() || !CountryServer.canEdit(viewer)
                || !viewer.isAlive() || viewer.isRemoved() || viewer.isSpectator()
                || !viewer.level().dimension().equals(Level.OVERWORLD)
                || viewer.getPersistentData().hasUUID("hs_active_gate")
                || TournamentService.protectedEntity(viewer))
            return no("Specialized family care requires the active world owner outside a raid or tournament.");
        var data = SocietyServices.nativeData(server);
        var services = ProfessionDutyService.existingServices(data);
        if (services == null) return no("Medical family records are unavailable.");
        var family = services.life().families();
        var patient = family.dependent(patientId);
        long cycle = Math.max(0,data.getSimulationCycle());
        if (patient == null || !patient.slumberActive() || patient.hunterRegistered()
                || data.getHunterProfile(patientId)!=null || cycle < patient.slumberOnsetCycle())
            return no("No current eligible family case requires specialized treatment.");
        var held = viewer.getMainHandItem();
        if (!held.is(ImmersionItems.SLUMBER_ELIXIR.get()) || held.isEmpty())
            return no("Hold one Slumber Elixir in your main hand.");
        var country = CountryServer.data(server);
        if (!country.healthy() || country.state().countryAt(viewer.getX(),viewer.getZ()) != patient.country())
            return no("Arrange care in the patient's recorded country.");

        var provider = viewer.level().getEntitiesOfClass(HunterEntity.class,viewer.getBoundingBox().inflate(8),
                body -> body.isAlive() && !body.isRemoved() && viewer.distanceToSqr(body) <= 64
                        && viewer.hasLineOfSight(body))
                .stream().filter(body -> HunterPresenceManager.isSocietyCombatant(body))
                .map(body -> HunterPresenceManager.profileFor(data,body))
                .filter(java.util.Objects::nonNull)
                .filter(profile -> ProfessionDutyService.publicDuty(services,profile.hunterId)
                        == ProfessionDutyService.Duty.MEDICAL_CARE
                        && services.life().canRecordProfessionalWork(profile.hunterId,cycle))
                .filter(profile -> {
                    var body = ProfessionDutyService.availableBody(server,data,profile,patient.country());
                    return body != null && viewer.distanceToSqr(body) <= 64 && viewer.hasLineOfSight(body);
                })
                .min(Comparator.comparing(profile -> profile.hunterId)).orElse(null);
        if (provider == null) return no("Meet an available local medical worker with an unused care appointment.");
        // All validation is complete on the owning server thread. No external
        // event callback occurs between the condition transition and item debit.
        if (!family.cureSlumber(patientId,cycle)) return no("The condition has already changed.");
        held.shrink(1);
        viewer.getInventory().setChanged();
        services.life().recordProfessionalWork(provider.hunterId,cycle);
        services.life().familyMemory(patient.firstParent(),cycle,"MEDICAL",patientId,"A family member recovered after specialized Eternal Slumber treatment.");
        services.life().familyMemory(patient.secondParent(),cycle,"MEDICAL",patientId,"A family member recovered after specialized Eternal Slumber treatment.");
        data.setDirty();
        return new ProfessionDutyService.Result(true,"Specialized treatment recorded. One Slumber Elixir was consumed.");
    }

    private static ProfessionDutyService.Result no(String message) {
        return new ProfessionDutyService.Result(false,message);
    }
}
