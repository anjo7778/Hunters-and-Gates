package com.huntersandgates.society.generation;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.life.HunterMortality;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import static com.huntersandgates.society.generation.IndependentResidence.Resident.*;

/** Post-registration only. Saved profiles loaded by ordinary reconciliation never enter here. */
final class NativeIndependentResidence {
    private NativeIndependentResidence() {}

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
                || services.life().person(profile.hunterId) != null
                || services.life().families().dependent(profile.hunterId) != null
                || services.civic().registration(profile.hunterId) != null
                || services.civic().memorial(profile.hunterId) != null
                || CountryServer.publishedCountries(server).isEmpty()) return;

        var saved = CountryServer.data(server);
        var state = saved.state();
        long before = state.changes(), cycle = owner.getSimulationCycle();
        IndependentResidence.register(state, profile.hunterId, cycle,
                () -> NativeSocietyCountryBridge.reconcile(server, state, profile, cycle), id -> {
                    var other = owner.getHunterProfile(id);
                    if (other == null) return UNKNOWN;
                    if (other.status == HunterLifeStatus.DEAD || HunterMortality.recorded(owner, id)) return DEAD;
                    return other.status == HunterLifeStatus.RETIRED || other.retirementRequested ? UNKNOWN : LIVING;
                });
        if (state.changes() != before) saved.setDirty();
    }
}
