package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import io.netty.handler.codec.DecoderException;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Clientbound only: incarnation UUID, network entity ID and validated public wardrobe. */
public final class WardrobeNetwork {
    private static volatile Consumer<Update> receiver=ignored->{};
    private WardrobeNetwork() {}
    public static void setReceiver(Consumer<Update> next){receiver=next==null?ignored->{}:next;}
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(Update.TYPE,Update.CODEC,(payload,context)->receiver.accept(payload));
    }
    public record Update(int entityId,UUID entity,WardrobeLook look) implements CustomPacketPayload {
        public static final Type<Update> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"wardrobe"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Update> CODEC=new StreamCodec<>() {
            @Override public Update decode(RegistryFriendlyByteBuf b){
                int id=b.readVarInt();
                UUID entity=b.readUUID();
                int role=b.readUnsignedByte(),rgb=b.readInt();
                if(id<0||role>=WardrobeLook.Role.values().length)throw new DecoderException("Invalid wardrobe entity/role");
                try{return new Update(id,entity,new WardrobeLook(WardrobeLook.Role.values()[role],rgb));}
                catch(IllegalArgumentException invalid){throw new DecoderException("Invalid wardrobe color",invalid);}
            }
            @Override public void encode(RegistryFriendlyByteBuf b,Update p){
                b.writeVarInt(p.entityId());b.writeUUID(p.entity());
                b.writeByte(p.look().role().ordinal());b.writeInt(p.look().guildColor());
            }
        };
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
}
