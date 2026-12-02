package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.guild.GuildSavedData;

/** Called only after a fresh, matching local creation handoff; no roster mutations. */
public final class NativeSocietyFoundingBridge {
    private NativeSocietyFoundingBridge() {}

    static boolean initialize(ServerLevel level, SocietyGenerationDraft draft) {
        var server = level.getServer();
        if (!server.isSameThread() || server.isDedicatedServer() || server.getSingleplayerProfile() == null
                || server.getSingleplayerProfile().getId() == null
                || !GuildSavedData.get(level).allGuilds().isEmpty()) return false;
        var nativeData = HunterSocietySavedData.get(level);
        if (draft.mode() == SocietyGenerationPlan.Mode.ORIGINAL) {
            if (!OriginalSocietyExperimental.enabled()) return false;
            // Explicit disposable-world testing only. Reject infeasible or
            // inconsistent full manifests rather than quietly spawning canon.
            var prepared = NativeOriginalFoundingCoordinator.prepare(draft.resolve(level.getSeed()), level.getSeed());
            if (!prepared.install(nativeData))
                throw new IllegalStateException("Original founding data cannot be installed on a non-fresh native owner");
            LogUtils.getLogger().warn("Experimental original society initialized with {} reserved Hunters; native gameplay acceptance pending.",
                    prepared.settings().plan().population().target());
            return true;
        }
        var carrier = (SocietyGenerationCarrier) (Object) nativeData;
        if (!carrier.hg$initializeGeneration(draft.resolve(level.getSeed()))) return false;
        nativeData.setDirty();
        return true;
    }
}
