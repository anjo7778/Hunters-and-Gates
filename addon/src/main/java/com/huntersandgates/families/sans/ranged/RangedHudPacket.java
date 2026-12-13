package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-original-owner observations only. There is no request handler. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD)
public record RangedHudPacket(RangedHudSnapshot snapshot) implements CustomPacketPayload {
    public RangedHudPacket{Objects.requireNonNull(snapshot);}
    public static final Type<RangedHudPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_observation_v2"));
    private static Consumer<RangedHudSnapshot> client=value->{};
    private static boolean installed;
    public static void installClient(Consumer<RangedHudSnapshot> receiver){
        if(installed)throw new IllegalStateException("One owner HUD receiver required");client=Objects.requireNonNull(receiver);installed=true;
    }
    private static UUID optional(RegistryFriendlyByteBuf b){return b.readBoolean()?b.readUUID():null;}
    private static void optional(RegistryFriendlyByteBuf b,UUID id){b.writeBoolean(id!=null);if(id!=null)b.writeUUID(id);}
    public static final StreamCodec<RegistryFriendlyByteBuf,RangedHudPacket> CODEC=new StreamCodec<>(){
        public RangedHudPacket decode(RegistryFriendlyByteBuf b){
            return new RangedHudPacket(new RangedHudSnapshot(b.readUUID(),b.readUUID(),b.readUtf(160),b.readVarLong(),b.readBoolean(),
                    b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),
                    b.readUtf(32),b.readUtf(32),b.readUtf(32),b.readUtf(32),b.readUtf(32),b.readUtf(32),
                    b.readUtf(32),b.readUtf(32),b.readUtf(32),b.readVarInt(),
                    b.readBoolean(),b.readDouble(),b.readBoolean(),b.readDouble(),b.readDouble(),
                    b.readUtf(32),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readDouble(),
                    b.readUtf(32),optional(b),b.readUtf(32),b.readUtf(32),b.readUtf(32),optional(b),b.readDouble()));
        }
        public void encode(RegistryFriendlyByteBuf b,RangedHudPacket packet){
            var s=packet.snapshot();b.writeUUID(s.owner());b.writeUUID(s.session());b.writeUtf(s.world(),160);b.writeVarLong(s.nativeTick());b.writeBoolean(s.available());
            b.writeVarInt(s.blasters());b.writeVarInt(s.blasterLimit());b.writeVarInt(s.bones());b.writeVarInt(s.boneLimit());b.writeVarInt(s.pending());
            for(String value:new String[]{s.formation(),s.firing(),s.type(),s.bonePattern(),s.gravity(),s.spending()})b.writeUtf(value,32);
            b.writeUtf(s.actualFormation(),32);b.writeUtf(s.actualFiring(),32);b.writeUtf(s.actualType(),32);b.writeVarInt(s.actualQuantity());
            b.writeBoolean(s.netObserved());b.writeDouble(s.netMana());b.writeBoolean(s.recoveryObserved());b.writeDouble(s.baseRecovery());b.writeDouble(s.stageRecovery());
            b.writeUtf(s.dodge(),32);b.writeVarInt(s.dodgeTicks());b.writeBoolean(s.automaticDodge());b.writeBoolean(s.focusVisible());b.writeDouble(s.karma());
            b.writeUtf(s.manifestation(),32);optional(b,s.manifestationSource());b.writeUtf(s.domain(),32);b.writeUtf(s.gate(),32);b.writeUtf(s.verdict(),32);optional(b,s.trial());b.writeDouble(s.nativeMaximum());
        }
    };
    @Override public Type<RangedHudPacket> type(){return TYPE;}
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("sans-observation-2").optional().playToClient(TYPE,CODEC,(packet,context)->context.enqueueWork(()->client.accept(packet.snapshot())));
    }
}
