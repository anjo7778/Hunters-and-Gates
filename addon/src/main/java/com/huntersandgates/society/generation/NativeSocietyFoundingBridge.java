package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.mojang.logging.LogUtils;
import java.util.List;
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
        // Never commit a partially original world. The manifest and native guild hook
        // are available for integration tests, but canonical roster/history paths
        // still need implementation before the original creation option is enabled.
        if (draft.mode() == SocietyGenerationPlan.Mode.ORIGINAL) {
            var budget = NativeFoundingPopulationBudget.inspect(draft.resolve(level.getSeed()).plan(),
                    List.copyOf(NpcGuildRegistry.definitionsFor(level.getSeed())));
            LogUtils.getLogger().warn("Original society activation is not yet accepted: native quota preflight {}", budget);
            return false;
        }
        var nativeData = HunterSocietySavedData.get(level);
        var carrier = (SocietyGenerationCarrier) (Object) nativeData;
        if (!carrier.hg$initializeGeneration(draft.resolve(level.getSeed()))) return false;
        nativeData.setDirty();
        return true;
    }
}
