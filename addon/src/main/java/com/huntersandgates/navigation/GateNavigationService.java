package com.huntersandgates.navigation;

import com.huntersandgates.HuntersGates;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Small periodic projections of native assignment state; only the HUD preference is persistent. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class GateNavigationService {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<Boolean>> HUD_ENABLED = ATTACHMENTS.register("gate_navigation_hud",
            () -> AttachmentType.builder(() -> true).serialize(Codec.BOOL).copyOnDeath().build());

    private GateNavigationService() {}

    public static GateNavigation.View snapshot(ServerPlayer player) {
        boolean enabled = player.getData(HUD_ENABLED);
        return ModList.get().isLoaded("hunter_society")
                ? com.huntersandgates.society.gate.NativeGateNavigation.snapshot(player, enabled)
                : GateNavigation.View.empty(enabled);
    }

    public static void publish(ServerPlayer player) {
        if (player.getServer() == null || player.connection == null
                || !player.connection.hasChannel(GateNavigationNetwork.Update.TYPE)) return;
        PacketDistributor.sendToPlayer(player, new GateNavigationNetwork.Update(
                player.serverLevel().dimension().location().toString(), snapshot(player)));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) publish(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.society.gate.NativeGateNavigation.loggedOut(player);
    }
}
