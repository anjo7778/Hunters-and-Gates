package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Read-only native clock samples. This packet cannot advance the simulator or request any passenger movement. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD)
public final class TransportNativeClockNetwork {
    private static final Map<MinecraftServer,UUID> SESSIONS=new WeakHashMap<>();
    private static volatile BiConsumer<Clock,Connection> receiver=(packet,connection)->{};
    private TransportNativeClockNetwork(){}
    public static void receiver(BiConsumer<Clock,Connection> next){receiver=next;}
    public static void publish(ServerLevel level,long completedNativeMillis){
        if(level.players().isEmpty())return;
        var session=SESSIONS.computeIfAbsent(level.getServer(),ignored->UUID.randomUUID());
        var packet=new Clock(session,level.dimension().location(),completedNativeMillis);
        for(var player:level.players())if(player.connection!=null)PacketDistributor.sendToPlayer(player,packet);
    }
    public static void stopped(MinecraftServer server){SESSIONS.remove(server);}
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(Clock.TYPE,Clock.CODEC,(packet,context)->receiver.accept(packet,context.connection()));
    }
    public record Clock(UUID session,ResourceLocation dimension,long nativeMillis)implements CustomPacketPayload{
        public static final Type<Clock> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"native_transport_clock"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Clock> CODEC=new StreamCodec<>(){
            public Clock decode(RegistryFriendlyByteBuf buffer){return new Clock(buffer.readUUID(),buffer.readResourceLocation(),buffer.readLong());}
            public void encode(RegistryFriendlyByteBuf buffer,Clock value){buffer.writeUUID(value.session);buffer.writeResourceLocation(value.dimension);buffer.writeLong(value.nativeMillis);}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
}
