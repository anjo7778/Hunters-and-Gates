package com.huntersandgates.progression;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** The existing world power SavedData owns the adopted version. Cache it only at
 * server start: changing numerical policy cannot reprice an already live cast.
 * The server's native capabilities still own XP, points, MP, attributes and fatigue. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SharedProgressionWorldPolicy {
    public static final int VERSION=1;
    public static final String SAVED_VERSION="shared_progression_version";
    private static final Map<MinecraftServer,Integer> ACTIVE=new WeakHashMap<>();
    private static volatile int clientVersion;
    private SharedProgressionWorldPolicy() {}

    public static boolean active() {
        var server=ServerLifecycleHooks.getCurrentServer();
        return server!=null && server.isSameThread()
                ? ACTIVE.getOrDefault(server,0)==VERSION : clientVersion==VERSION;
    }

    public static int checkedVersion(int version) {
        if(version<0 || version>VERSION) throw new IllegalArgumentException("Unsupported shared progression version: "+version);
        return version;
    }

    public static void clearClient() { clientVersion=0; }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void started(ServerStartedEvent event) {
        var server=event.getServer();
        ACTIVE.put(server,PowerPolicyServer.healthy(server)?PowerPolicyServer.sharedProgressionVersion(server):0);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ACTIVE.remove(event.getServer()); }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if(event.getEntity() instanceof ServerPlayer player)
            PacketDistributor.sendToPlayer(player,new Sync(NativeStatProjectionConfig.enabled()?VERSION:0));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Sync.TYPE,Sync.CODEC,(payload,context)->clientVersion=payload.version());
    }

    public record Sync(int version) implements CustomPacketPayload {
        public Sync { checkedVersion(version); }
        public static final Type<Sync> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"shared_progression_policy"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Sync> CODEC=new StreamCodec<>() {
            @Override public Sync decode(RegistryFriendlyByteBuf buffer) { return new Sync(buffer.readVarInt()); }
            @Override public void encode(RegistryFriendlyByteBuf buffer,Sync payload) { buffer.writeVarInt(payload.version()); }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
