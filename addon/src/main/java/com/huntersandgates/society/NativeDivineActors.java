package com.huntersandgates.society;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;

/** One read-only eligibility check shared by prospective admission, settlement and the paid benefit. */
final class NativeDivineActors {
    record Current(HunterSocietySavedData data, SocietyHunterProfile profile,
                   NativeDivineEvolutionState.Authority authority) {}

    static Current current(HunterEntity body) {
        if (body == null || !(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !EvolutionPolicyServer.npcDivineEvolutionEnabled(level.getServer())
                || level.getEntity(body.getUUID()) != body || !NativeSocietyPowerBridge.eligible(body)
                || com.huntersandgates.tournament.TournamentService.protectedEntity(body)
                || com.huntersandgates.tournament.TournamentSuppression.limited(body)
                || com.huntersandgates.platform.PowerOperations.suppressed(body)
                || com.huntersandgates.platform.PowerOperations.phasing(body)) return null;
        var data = HunterSocietySavedData.get(level.getServer().overworld());
        var profile = HunterPresenceManager.profileFor(data, body);
        if (profile == null || profile.hunterId == null || data.getHunterProfile(profile.hunterId) != profile
                || data.getPlayerProfile(profile.hunterId) != null
                || level.getServer().getPlayerList().getPlayer(profile.hunterId) != null
                || NativeDivineEvolutionStorage.quarantined(profile)) return null;
        var power = NativePowerStorage.state(body).orElse(null);
        if (power == null || !NativeDivineEvolutionState.FAMILY.equals(power.familyId())) return null;
        var key = NativeNpcAuthorityBridge.key(body, NativeDivineEvolutionState.FAMILY);
        if (key == null || NativeNpcAuthorityBridge.activeStage(body, NativeDivineEvolutionState.FAMILY)
                != AuthorityLedger.Stage.COMPLETE) return null;
        var grant = PowerPolicyServer.authorityGrant(level.getServer(), key).orElse(null);
        if (grant == null || grant.stage() != AuthorityLedger.Stage.COMPLETE) return null;
        var partial = grant.partial(); var complete = grant.complete();
        var authority = new NativeDivineEvolutionState.Authority(partial.fragment(), partial.attunedAt(),
                partial.certifiedAt(), complete.fragment(), complete.attunedAt(), complete.certifiedAt());
        long now = level.getServer().overworld().getGameTime();
        if (now < complete.certifiedAt()) return null;
        var saved = NativeDivineEvolutionStorage.state(profile);
        if (saved != null && (!saved.matchesCurrentOwner(profile.hunterId, level.getServer().overworld().getSeed(),
                power.familyId(), authority, now)
                || !saved.matchesPowerOwnerRevision(PowerPolicyServer.revision(level.getServer())))) return null;
        return new Current(data, profile, authority);
    }

    private NativeDivineActors() {}
}
