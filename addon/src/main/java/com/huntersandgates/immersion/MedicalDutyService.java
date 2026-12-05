package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;

/**
 * Basic conventional first aid. Only current physical health changes through
 * native heal(). No mana, cure, resurrection, gold or injury-day writes.
 * Adopted continued-growth actors may earn bounded support XP from a measured
 * hostile wound after this original professional appointment commits.
 * Reuses the biography's persisted daily work receipt for a finite service.
 */
final class MedicalDutyService {
    private static final double RANGE_SQ = 8 * 8;
    // Server-thread reentry guard across heal event callbacks; no persistent second ledger.
    private static final Set<UUID> IN_FLIGHT = new HashSet<>();
    private MedicalDutyService() {}

    private static boolean resting(LivingEntity entity) {
        if (!entity.isAlive() || entity.isRemoved() || entity.isSpectator()
                || entity.level().isClientSide || entity.isOnFire()
                || entity.getLastDamageSource() != null || TournamentService.protectedEntity(entity))
            return false;
        if (entity instanceof Mob mob && mob.getTarget() != null) return false;
        return FirstAidPolicy.quiet(entity.tickCount, entity.getLastHurtByMobTimestamp(),
                entity.getLastHurtMobTimestamp());
    }

    private static boolean eligiblePatient(HunterSocietySavedData data, HunterEntity medic,
                                           LivingEntity patient, int country) {
        if (patient == medic || !(medic.level() instanceof ServerLevel level)
                || !level.dimension().equals(Level.OVERWORLD)
                || patient.level() != level || medic.distanceToSqr(patient) > RANGE_SQ
                || !medic.hasLineOfSight(patient) || !resting(medic) || !resting(patient)
                || FirstAidPolicy.amount(patient.getHealth(),patient.getMaxHealth()) <= 0) return false;
        var countries = CountryServer.data(level.getServer());
        if (!countries.healthy() || countries.state().countryAt(patient.getX(),patient.getZ()) != country) return false;
        if (patient instanceof ServerPlayer player) {
            return !player.isCreative() && !player.getPersistentData().hasUUID("hs_active_gate");
        }
        if (!(patient instanceof HunterEntity hunter) || !HunterPresenceManager.isSocietyCombatant(hunter)
                || hunter.getPersistentData().getBoolean("hs_gate_staging_helper")
                || hunter.getPersistentData().getBoolean("hs_gate_break_responder")) return false;
        var p = HunterPresenceManager.profileFor(data,hunter);
        return p != null && hunter.getUUID().equals(p.presenceEntityId) && !p.retirementRequested
                && (p.status == HunterLifeStatus.ACTIVE || p.status == HunterLifeStatus.INJURED)
                && p.isOperationallyIdle() && !p.hasIndependentWorldActivity()
                && !p.hasActivePublicContractReservation(level.getGameTime());
    }

    static ProfessionDutyService.Result treat(HunterSocietySavedData data, SocietyServicesState services,
            UUID medicId, HunterEntity medic, LivingEntity patient, int country, long cycle) {
        if (ProfessionDutyService.publicDuty(services,medicId) != ProfessionDutyService.Duty.MEDICAL_CARE
                || !services.life().canRecordProfessionalWork(medicId,cycle))
            return no("The medic has no available first-aid appointment today.");
        if (!eligiblePatient(data,medic,patient,country))
            return no("Basic first aid requires a living, wounded patient nearby and outside combat.");
        if (!IN_FLIGHT.add(medicId)) return no("This medic is already treating a patient.");
        try (var support = MedicalSupportEvidence.begin(data, services, medicId, medic, patient, country, cycle)) {
            float before = patient.getHealth();
            patient.heal(FirstAidPolicy.amount(before,patient.getMaxHealth()));
            if (patient.getHealth() <= before)
                return no("No physical recovery occurred. No professional work was credited.");
            if (services.life().recordProfessionalWork(medicId,cycle)) {
                data.setDirty();
                if (support != null) support.completed();
            }
            return new ProfessionDutyService.Result(true,
                    "Basic first aid completed. Native injury recovery and mana are unchanged.");
        } finally {
            IN_FLIGHT.remove(medicId);
        }
    }

    static void observeDaily(HunterSocietySavedData data, SocietyServicesState services,
            UUID medicId, HunterEntity medic, int country, long cycle) {
        if (!services.life().canRecordProfessionalWork(medicId,cycle) || !resting(medic)) return;
        // Automatic care uses existing loaded Hunter bodies only. Players request
        // their own treatment, and ordinary city civilians need their native owner adapter.
        var candidate = medic.level().getEntitiesOfClass(HunterEntity.class,
                medic.getBoundingBox().inflate(8),
                patient -> eligiblePatient(data,medic,patient,country))
                .stream().min(Comparator.comparingDouble((HunterEntity patient) ->
                        patient.getHealth() / Math.max(1,patient.getMaxHealth()))
                        .thenComparingDouble(patient -> medic.distanceToSqr(patient))
                        .thenComparing(HunterEntity::getUUID)).orElse(null);
        if (candidate != null) treat(data,services,medicId,medic,candidate,country,cycle);
    }

    private static ProfessionDutyService.Result no(String message) {
        return new ProfessionDutyService.Result(false,message);
    }
}
