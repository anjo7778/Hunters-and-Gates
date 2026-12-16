package com.huntersandgates.society.life;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.UUID;

/** Permanent NPC deaths use the existing native status and saved biography.
 * Missing profiles, unloaded views, injuries and legacy generation switches are not death evidence. */
public final class HunterMortality {
    private HunterMortality() {}

    private static LifeState life(HunterSocietySavedData data) {
        var carrier = (SocietyServicesCarrier)(Object)data;
        var services = carrier.hg$getServices();
        return services == null || carrier.hg$getQuarantinedServices() != null ? null : services.life();
    }

    public static boolean recorded(HunterSocietySavedData data, UUID id) {
        var state = life(data);
        var person = state == null ? null : state.person(id);
        return person != null && person.dead();
    }

    /** A second object cannot replace the original estate, even after a time skip.
     * The native owner may still save its own existing record. */
    public static boolean blocksReplacement(HunterSocietySavedData data, SocietyHunterProfile existing,
                                            SocietyHunterProfile incoming) {
        if ((existing == null || existing.status != HunterLifeStatus.DEAD)
                && !recorded(data, incoming.hunterId)) return false;
        if (existing != null) {
            restore(data, existing);
            remember(data, existing);
        }
        return existing != incoming;
    }

    /** Called for a confirmed native status or an authenticated physical death event only. */
    public static void remember(HunterSocietySavedData data, SocietyHunterProfile profile) {
        var state = life(data);
        if (state == null || profile == null || profile.hunterId == null
                || data.getHunterProfile(profile.hunterId) != profile) return;
        long cycle = Math.max(0, data.getSimulationCycle());
        var person = LifeService.enroll(state, profile, cycle);
        if (person != null && state.observe(profile.hunterId, Math.max(cycle, person.lastCycle()),
                Math.max(0, profile.trainingSessions), Math.max(0, profile.raids),
                false, true, person.country(), LifeState.Routine.DECEASED)) data.setDirty();
    }

    public static void restore(HunterSocietySavedData data, SocietyHunterProfile profile) {
        if (profile.status != HunterLifeStatus.DEAD && recorded(data, profile.hunterId)) {
            profile.status = HunterLifeStatus.DEAD;
            data.setDirty();
        }
    }

    /** Reconcile only existing records. Never synthesize a missing profile or a family member. */
    public static void afterLoad(HunterSocietySavedData data) {
        var state = life(data);
        if (state == null) return;
        for (var person : state.people()) {
            if (!person.dead()) continue;
            var profile = data.getHunterProfile(person.id());
            if (profile != null && person.id().equals(profile.hunterId)) restore(data, profile);
        }
    }
}
