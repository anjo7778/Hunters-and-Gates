package com.huntersandgates.society.generation;

import com.huntersandgates.HuntersGates;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Optional native dependency is referenced only after the mod availability check. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SocietyFoundingEvents {
    private SocietyFoundingEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void levelLoaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)) return;
        var server = level.getServer();
        var owner = server.getSingleplayerProfile();
        if (server.isDedicatedServer() || owner == null || owner.getId() == null) {
            NewWorldSocietyHandoff.cancel(); return;
        }
        var draft = NewWorldSocietyHandoff.consume(server.getWorldPath(LevelResource.ROOT), owner.getId(),
                !((ServerLevelData) level.getLevelData()).isInitialized());
        if (draft.isEmpty()) return;
        if (!ModList.get().isLoaded("hunter_society") || !NativeSocietyFoundingBridge.initialize(level, draft.get())) {
            if (draft.get().mode() == SocietyGenerationPlan.Mode.ORIGINAL && OriginalSocietyExperimental.enabled())
                throw new IllegalStateException("Experimental original creation was rejected; native canon fallback is not allowed.");
            LogUtils.getLogger().warn("Hunters & Gates ignored a society founding request without an empty, fresh native society.");
        }
    }
}
