package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Current paid-source steering data only. No cast, target, position,
 * velocity, resource, progression, physics flag or effect supplied by client. */
public final class RangedFlightInputPacket {
    private static Consumer<State> client=state->{};private static boolean installed;
    private RangedFlightInputPacket(){}
    public record Input(RangedFlightInput.Command command) implements CustomPacketPayload {
        public Input {Objects.requireNonNull(command);}
        public static final Type<Input> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_levitation_motion"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Input> CODEC=new StreamCodec<>(){
            public Input decode(RegistryFriendlyByteBuf b){return new Input(new RangedFlightInput.Command(b.readUUID(),b.readUUID(),b.readVarLong(),b.readFloat(),b.readFloat(),b.readBoolean(),b.readBoolean()));}
            public void encode(RegistryFriendlyByteBuf b,Input value){var c=value.command();b.writeUUID(c.session());b.writeUUID(c.source());b.writeVarLong(c.sequence());b.writeFloat(c.strafe());b.writeFloat(c.forward());b.writeBoolean(c.jumping());b.writeBoolean(c.descending());}
        };
        @Override public Type<Input> type(){return TYPE;}
    }
    public record State(UUID session,UUID owner,UUID source,ResourceLocation world,boolean active) implements CustomPacketPayload {
        public State {
            new RangedFlightInput.Command(session,source,1,0,0,false,false);Objects.requireNonNull(owner);Objects.requireNonNull(world);
            if(owner.equals(new UUID(0,0))||world.toString().length()>256)throw new IllegalArgumentException("Original bounded source owner/world required");
        }
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_levitation_motion_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=new StreamCodec<>(){
            public State decode(RegistryFriendlyByteBuf b){return new State(b.readUUID(),b.readUUID(),b.readUUID(),ResourceLocation.parse(b.readUtf(256)),b.readBoolean());}
            public void encode(RegistryFriendlyByteBuf b,State p){b.writeUUID(p.session());b.writeUUID(p.owner());b.writeUUID(p.source());b.writeUtf(p.world().toString(),256);b.writeBoolean(p.active());}
        };
        @Override public Type<State> type(){return TYPE;}
    }
    public static void installClient(Consumer<State> receiver){if(installed)throw new IllegalStateException("One original Sans source-state receiver required");client=Objects.requireNonNull(receiver);installed=true;}
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("sans-levitation-motion-1").optional().playToServer(Input.TYPE,Input.CODEC,(packet,context)->context.enqueueWork(()->{
            if(context.player() instanceof ServerPlayer player&&player.server.isSameThread())RangedCombatRuntime.receiveFlightInput(player,packet.command());
        }));
        event.registrar("sans-levitation-motion-1").optional().playToClient(State.TYPE,State.CODEC,(packet,context)->context.enqueueWork(()->client.accept(packet)));
    }
}
