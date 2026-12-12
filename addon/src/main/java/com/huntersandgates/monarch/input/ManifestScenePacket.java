package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional owner-only presentation. No path, audio, target or cast permission. */
public record ManifestScenePacket(UUID session,UUID owner,ResourceLocation world,UUID source,int tick,int intensity)
        implements CustomPacketPayload {
    private static final UUID ZERO=new UUID(0,0);
    private static Consumer<ManifestScenePacket> receiver;
    public ManifestScenePacket {
        Objects.requireNonNull(world);
        if(session==null||owner==null||source==null||ZERO.equals(session)||ZERO.equals(owner)||ZERO.equals(source)
                ||tick<0||intensity<0||intensity>3)throw new IllegalArgumentException("Invalid owner scene");
    }
    public static final Type<ManifestScenePacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_manifest_scene"));
    @Override public Type<ManifestScenePacket> type(){return TYPE;}
    public static final StreamCodec<RegistryFriendlyByteBuf,ManifestScenePacket> CODEC=new StreamCodec<>(){
        public ManifestScenePacket decode(RegistryFriendlyByteBuf b){
            return new ManifestScenePacket(b.readUUID(),b.readUUID(),b.readResourceLocation(),b.readUUID(),b.readVarInt(),b.readUnsignedByte());
        }
        public void encode(RegistryFriendlyByteBuf b,ManifestScenePacket p){
            b.writeUUID(p.session());b.writeUUID(p.owner());b.writeResourceLocation(p.world());b.writeUUID(p.source());
            b.writeVarInt(p.tick());b.writeByte(p.intensity());
        }
    };
    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("sans-manifest-scene-1").optional().playToClient(TYPE,CODEC,
                (packet,ctx)->ctx.enqueueWork(()->{if(receiver!=null)receiver.accept(packet);}));
    }
    public static void install(Consumer<ManifestScenePacket> next){
        if(receiver!=null)throw new IllegalStateException("One client scene receiver required");
        receiver=Objects.requireNonNull(next);
    }
}
