package com.huntersandgates.currency;

import com.huntersandgates.HuntersGates;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Applies only confirmed, genuinely new local world choices before public payment events. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class WorldCurrencyServer {
    private WorldCurrencyServer() {}
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void levelLoaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)) return;
        var server = level.getServer();
        var owner = server.getSingleplayerProfile();
        boolean fresh = !((ServerLevelData) level.getLevelData()).isInitialized();
        if (!server.isDedicatedServer() && owner != null && owner.getId() != null) {
            var selected = NewWorldCurrencyHandoff.consume(server.getWorldPath(LevelResource.ROOT), owner.getId(), fresh);
            if (selected.isPresent()) {
                var authority = selected.get().authority(ModList.get().isLoaded("lightmanscurrency"));
                if (!WorldCredits.initializeFreshWorld(server, authority))
                    LogUtils.getLogger().warn("Hunters & Gates retained the existing currency authority; the new-world choice conflicts with saved data or explicit server configuration.");
            }
        }
        // Also mark existing/dedicated worlds immediately. Default preserve keeps the original native wallet.
        WorldCredits.data(server);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WorldCurrencyNetwork.sync(player);
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WorldCurrencyNetwork.sync(player);
    }
    @SubscribeEvent public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WorldCurrencyNetwork.sync(player);
    }
}
