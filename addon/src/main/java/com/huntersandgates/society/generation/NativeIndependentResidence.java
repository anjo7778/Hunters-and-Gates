package com.huntersandgates.society.generation;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.HashSet;
import java.util.UUID;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import static com.huntersandgates.society.generation.IndependentResidence.Resident.*;

/** Ordinary vacancy registration only. Saved profiles loaded by reconciliation never enter here. */
final class NativeIndependentResidence {
    private NativeIndependentResidence() {}

    static boolean canRegister(HunterSocietySavedData owner, SocietyHunterProfile profile) {
        if (profile == null || profile.hunterId == null || owner.getHunterProfile(profile.hunterId) != null
                || owner.getPlayerProfile(profile.hunterId) != null) return false;
        var carrier = (SocietyServicesCarrier)(Object)owner;
        if (carrier.hg$getQuarantinedServices() != null) return false;
        var services = carrier.hg$getServices();
        if (services != null) {
            var life = services.life();
            if (!IndependentResidence.unclaimed(profile.hunterId, life, services.civic())) return false;
            // Only a proposed awakening needs another eligibility check. Ordinary
            // newcomers must never claim an ineligible dependent's identity.
            var dependent = life.families().dependent(profile.hunterId);
            if (dependent != null) {
                if (!owner.isWorldAgeInitialized() || profile.country == null) return false;
                var existing = new HashSet<UUID>();
                owner.allHunterProfiles().forEach(hunter -> existing.add(hunter.hunterId));
                if (life.families().eligibleAdult(owner.getSimulationCycle(), existing, profile.country) != dependent)
                    return false;
            }
        }

        // Consult only an already published ledger on this owner's server thread.
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread() && server.overworld() != null
                && owner == HunterSocietySavedData.get(server.overworld())
                && CountryServer.publishedCountries(server).isPresent())
            return CountryServer.data(server).state().citizen(profile.hunterId) == null;
        return true;
    }

    static void registered(HunterSocietySavedData owner, SocietyHunterProfile profile) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || server.overworld() == null
                || owner != HunterSocietySavedData.get(server.overworld()) || !owner.isWorldAgeInitialized()
                || owner.getSimulationCycle() <= 0 || owner.getHunterProfile(profile.hunterId) != profile
                || owner.getPlayerProfile(profile.hunterId) != null || profile.canonical
                || !profile.isIndependent() || profile.slrGuildId != null || profile.presenceAnchored
                || profile.presenceEntityId != null || profile.presenceGroupId != null
                || profile.operatorAffiliationOverride || profile.careerAffiliationOverride
                || (profile.staffRole != null && !profile.staffRole.isBlank())
                || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                || profile.injuryDaysRemaining > 0 || profile.hasIndependentWorldActivity()) return;

        var carrier = (SocietyServicesCarrier)(Object)owner;
        var services = carrier.hg$getServices();
        if (services == null || carrier.hg$getQuarantinedServices() != null
                || !IndependentResidence.unclaimed(profile.hunterId, services.life(), services.civic())
                || services.life().families().dependent(profile.hunterId) != null
                || CountryServer.publishedCountries(server).isEmpty()) return;

        var saved = CountryServer.data(server);
        var state = saved.state();
        long before = state.changes(), cycle = owner.getSimulationCycle();
        IndependentResidence.register(state, profile.hunterId, cycle,
                () -> NativeSocietyCountryBridge.reconcile(server, state, profile, cycle), id -> {
                    if (IndependentResidence.recordedLoss(id, cycle, services.life(), services.civic())) return DEAD;
                    var other = owner.getHunterProfile(id);
                    if (other == null || !id.equals(other.hunterId)) return UNKNOWN;
                    if (other.status == HunterLifeStatus.DEAD) return DEAD;
                    return other.status == HunterLifeStatus.RETIRED || other.retirementRequested ? RETIRED : LIVING;
                });
        if (state.changes() != before) saved.setDirty();
    }
}
