package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import java.util.function.LongConsumer;
import java.util.function.BiConsumer;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-directed native disembarking; clients cannot request a destination or create a ticket through this packet. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD)
public final class TransportPassengerNetwork {
    private static volatile LongConsumer receiver=ignored->{};
    private static volatile BiConsumer<Rejected,Connection> rejectionReceiver=(packet,connection)->{};
    private TransportPassengerNetwork(){}
    public static void receiver(LongConsumer next){receiver=next;}
    public static void rejectionReceiver(BiConsumer<Rejected,Connection> next){rejectionReceiver=next;}
    public static void rejected(ServerPlayer player,long vehicle){if(player.connection!=null)PacketDistributor.sendToPlayer(player,new Rejected(vehicle,player.serverLevel().dimension().location()));}
    public static void disembark(ServerPlayer player,long vehicle){if(player.connection!=null)PacketDistributor.sendToPlayer(player,new Exit(vehicle));}
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(Exit.TYPE,Exit.CODEC,(packet,context)->receiver.accept(packet.vehicle))
                .playToClient(Rejected.TYPE,Rejected.CODEC,(packet,context)->rejectionReceiver.accept(packet,context.connection()));
    }
    public record Exit(long vehicle)implements CustomPacketPayload{
        public static final Type<Exit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"transport_exit"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Exit> CODEC=new StreamCodec<>(){
            public Exit decode(RegistryFriendlyByteBuf buffer){return new Exit(buffer.readLong());}
            public void encode(RegistryFriendlyByteBuf buffer,Exit value){buffer.writeLong(value.vehicle);}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    /** Separate from normal destination alighting: reject only this source,
     * briefly suppress automatic remounting, then accept normal future entry. */
    public record Rejected(long vehicle,ResourceLocation dimension)implements CustomPacketPayload{
        public static final Type<Rejected> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"transport_rejected"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Rejected> CODEC=new StreamCodec<>(){
            public Rejected decode(RegistryFriendlyByteBuf buffer){return new Rejected(buffer.readLong(),buffer.readResourceLocation());}
            public void encode(RegistryFriendlyByteBuf buffer,Rejected value){buffer.writeLong(value.vehicle);buffer.writeResourceLocation(value.dimension);}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

}
