package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.destruction.DestructionNetwork;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.NewWorldDestructionHandoff;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Exact-world creation drafts and connection-scoped, monotonically identified settings requests. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class DestructionClient {
    public static final String ENTRY_LABEL = "Destruction";
    private static final Map<CreateWorldScreen, DestructionPolicy> CREATION = new WeakHashMap<>();
    private static final AtomicLong REQUESTS = new AtomicLong();
    private DestructionClient() {}

    public static void openWorld(Screen parent) {
        DestructionNetwork.setClientReceiver(reply -> {
            if (Minecraft.getInstance().screen instanceof DestructionScreen screen) screen.receive(reply);
        });
        Minecraft.getInstance().setScreen(DestructionScreen.forWorld(parent));
    }
    public static void openCreation(Screen parent, CreateWorldScreen world) {
        DestructionPolicy policy = CREATION.computeIfAbsent(world, ignored -> DestructionPolicy.defaults());
        Minecraft.getInstance().setScreen(DestructionScreen.forCreation(parent, policy, value -> CREATION.put(world, value)));
    }
    public static void stageCreation(CreateWorldScreen world, LevelStorageSource.LevelStorageAccess access) {
        DestructionPolicy policy = CREATION.remove(world);
        if (policy != null) NewWorldDestructionHandoff.stage(access.getLevelPath(LevelResource.ROOT),
                Minecraft.getInstance().getGameProfile().getId(), policy);
    }
    public static void cancelCreation(CreateWorldScreen world) {
        CREATION.remove(world); NewWorldDestructionHandoff.cancel();
    }
    static void read(DestructionScreen screen) {
        long request = REQUESTS.incrementAndGet();
        screen.waiting(request, "Loading destruction settings...", false);
        PacketDistributor.sendToServer(new DestructionNetwork.Read(request));
    }
    static void apply(DestructionScreen screen, long revision, DestructionPolicy policy) {
        long request = REQUESTS.incrementAndGet();
        screen.waiting(request, "Applying destruction settings...", true);
        PacketDistributor.sendToServer(new DestructionNetwork.Apply(request, revision, policy));
    }
    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        DestructionNetwork.setClientReceiver(null);
        // World creation disconnects the old client before starting the confirmed integrated server.
    }
}
