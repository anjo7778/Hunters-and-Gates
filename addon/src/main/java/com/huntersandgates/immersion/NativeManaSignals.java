package com.huntersandgates.immersion;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;

/** Optional Society adapter. The only outgoing datum is a coarse local signal. */
public final class NativeManaSignals {
    private NativeManaSignals() {}

    public static boolean prefersLowProfile(SocietyHunterProfile profile) {
        return profile != null && RankConcealmentPolicy.prefersLowProfile(profile.hunterId,profile.canonical,
                profile.staffRole != null && !profile.staffRole.isBlank(),
                profile.operatorAffiliationOverride || profile.careerAffiliationOverride
                        || profile.slrGuildId != null,
                profile.ambition,profile.discipline);
    }

    static ManaPerceptionPolicy.Signal signal(HunterEntity hunter) {
        if (!(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !HunterPresenceManager.isSocietyCombatant(hunter))
            return ManaPerceptionPolicy.Signal.NONE;
        var data = HunterSocietySavedData.get(level.getServer().overworld());
        var profile = HunterPresenceManager.profileFor(data,hunter);
        if (profile == null || !hunter.getUUID().equals(profile.presenceEntityId)
                || profile.status == HunterLifeStatus.DEAD || profile.status == HunterLifeStatus.RETIRED)
            return ManaPerceptionPolicy.Signal.NONE;
        if (!((Object) profile instanceof NativeGrowthCarrier carrier) || carrier.hg$getQuarantinedGrowth()!=null)
            return ManaPerceptionPolicy.Signal.INDETERMINATE;
        var state = carrier.hg$getGrowth();
        if (state == null || !profile.hunterId.equals(state.hunterId()))
            return ManaPerceptionPolicy.Signal.INDETERMINATE;
        var growth = state.growth();
        boolean suppression = RankConcealmentPolicy.suppresses(growth,prefersLowProfile(profile),
                state.lastEvaluationCycle(),Math.max(0,data.getSimulationCycle()));
        var monarch=com.huntersandgates.society.NativeSocietyMonarchAccess.identity(hunter).orElse(null);
        if(monarch!=null&&!com.huntersandgates.monarch.MonarchDisclosure.displayed(level.getServer(),
                com.huntersandgates.policy.PowerHolder.nativeHunter(profile.hunterId),monarch))suppression=true;
        // A basic sense sees the deliberately subdued band, not the hidden rank.
        // Nothing here serializes potential, exact strength, progress, UUID or ability family.
        return ManaPerceptionPolicy.coarse(suppression ? growth.registeredRank() : growth.currentRank());
    }
}
