package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-authored cosmetic hints only; clients cannot cast or authorize powers with this channel. */
public final class SansCastNetwork {
    private static Consumer<Hint> receiver=hint->{};
    private SansCastNetwork(){}
    public record Hint(int entityId,UUID actorId,int gesture,long generation,String source) implements CustomPacketPayload {
        public Hint{if(actorId==null||gesture<0||gesture>=SansCastGesture.values().length||generation<1||source==null||!source.matches("[a-z][a-z0-9_]{0,79}"))throw new IllegalArgumentException("Invalid finite Sans cast hint");}
        public static final Type<Hint> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_cast"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Hint> CODEC=new StreamCodec<>(){
            private Hint legacy(Hint hint){
                if(SansCastGesture.values()[hint.gesture()].ranged())throw new IllegalArgumentException("Legacy gesture required");
                return hint;
            }
            public Hint decode(RegistryFriendlyByteBuf b){return legacy(FIELDS.decode(b));}
            public void encode(RegistryFriendlyByteBuf b,Hint value){FIELDS.encode(b,legacy(value));}
        };
        private static final StreamCodec<RegistryFriendlyByteBuf,Hint> FIELDS=new StreamCodec<>(){
            public Hint decode(RegistryFriendlyByteBuf b){return new Hint(b.readVarInt(),b.readUUID(),b.readUnsignedByte(),b.readVarLong(),b.readUtf(80));}
            public void encode(RegistryFriendlyByteBuf b,Hint h){b.writeVarInt(h.entityId());b.writeUUID(h.actorId());b.writeByte(h.gesture());b.writeVarLong(h.generation());b.writeUtf(h.source(),80);}
        };
        public Type<Hint> type(){return TYPE;}
    }
    /** New gestures never travel on the original four-value channel. */
    public record RangedHint(Hint hint) implements CustomPacketPayload {
        public RangedHint{
            if(hint==null||hint.gesture()!=0&&!SansCastGesture.values()[hint.gesture()].ranged())throw new IllegalArgumentException("Expected ranged cue");
        }
        public static final Type<RangedHint> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_ranged_pose"));
        public static final StreamCodec<RegistryFriendlyByteBuf,RangedHint> CODEC=new StreamCodec<>(){
            public RangedHint decode(RegistryFriendlyByteBuf b){return new RangedHint(Hint.FIELDS.decode(b));}
            public void encode(RegistryFriendlyByteBuf b,RangedHint value){Hint.FIELDS.encode(b,value.hint());}
        };
        public Type<RangedHint> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("sans-ranged-pose-1").optional().playToClient(RangedHint.TYPE,RangedHint.CODEC,
                (payload,context)->context.enqueueWork(()->receiver.accept(payload.hint())));
        event.registrar("sans-cast-1").optional().playToClient(Hint.TYPE,Hint.CODEC,(payload,context)->context.enqueueWork(()->receiver.accept(payload)));}
    public static void installClientReceiver(Consumer<Hint> value){receiver=value;}
    static void sendRanged(LivingEntity actor,Hint hint){
        if(!(actor instanceof net.minecraft.server.level.ServerPlayer owner)||!owner.server.isSameThread())return;
        var packet=new RangedHint(hint);
        for(var viewer:owner.serverLevel().players()){
            if(viewer.connection==null||!viewer.connection.hasChannel(RangedHint.TYPE.id()))continue;
            if(viewer==owner||com.huntersandgates.families.sans.ranged.RangedPresence.visible(owner,viewer))
                PacketDistributor.sendToPlayer(viewer,packet);
        }
    }
    public static void send(LivingEntity actor,Hint hint){
        if(SansCastGesture.values()[hint.gesture()].ranged())return;
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        // Optional legacy clients receive no unsupported packet; non-tracking recipients discard by entity UUID.
        for(var player:level.players())if(player.connection.hasChannel(Hint.TYPE.id())&&player.distanceToSqr(actor)<=128*128)
            PacketDistributor.sendToPlayer(player,hint);
    }
}
