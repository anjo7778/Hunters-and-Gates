package com.huntersandgates.society;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.network.SocietyView.EvolutionInspection;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerPlayer;

/** Private growth is visible only through the existing world-owner inspection permission. */
public final class NativeEvolutionPresentation {
    public static EvolutionInspection ownerView(ServerPlayer viewer, SocietyHunterProfile profile) {
        if (viewer == null || profile == null || viewer.getServer() == null
                || !viewer.getServer().isSameThread() || !CountryServer.canEdit(viewer)
                || HunterSocietySavedData.get(viewer.getServer().overworld()).getHunterProfile(profile.hunterId) != profile) return null;
        var carrier = (NativeGrowthCarrier) (Object) profile;
        var state = carrier.hg$getGrowth();
        if (state == null || state.evolution() == null || carrier.hg$getQuarantinedGrowth() != null
                || !state.hunterId().equals(profile.hunterId)) return null;
        boolean active = NativeSocietyGrowthBridge.evolutionGrowthActive(viewer.getServer(), profile);
        return EvolutionPresentation.inspect(state.evolution(), profile.power, active,
                EvolutionPolicyServer.npcTalentsEnabled(viewer.getServer()));
    }

    private NativeEvolutionPresentation() {}
}
