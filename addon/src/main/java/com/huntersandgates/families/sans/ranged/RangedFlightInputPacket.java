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
    private static Consumer<State> client=state->{};private static Consumer<Support> supportClient=packet->{};private static boolean installed,supportInstalled;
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
    /** Verify one native motion packet's quantized upward correction. This
     * value only matches actual client drag. It never sets upward motion. */
    public record Support(UUID session,UUID owner,UUID source,ResourceLocation world,int nativeTick,int paidTicks,double gravity,int wireRise) implements CustomPacketPayload {
        public Support(UUID session,UUID owner,UUID source,ResourceLocation world,int nativeTick,int paidTicks,double gravity){
            this(session,owner,source,world,nativeTick,paidTicks,gravity,0);
        }
        public Support {
            new State(session,owner,source,world,true);
            if(nativeTick<0||paidTicks<1||paidTicks>2||!Double.isFinite(gravity)||gravity<=0||gravity>1||wireRise!=0&&(wireRise<24||wireRise>320||wireRise/8000.0>=gravity))
                throw new IllegalArgumentException("Actual short paid neutral support required");
        }
        public static final Type<Support> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_levitation_neutral_support_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Support> CODEC=new StreamCodec<>(){
            public Support decode(RegistryFriendlyByteBuf b){return new Support(b.readUUID(),b.readUUID(),b.readUUID(),ResourceLocation.parse(b.readUtf(256)),b.readVarInt(),b.readVarInt(),b.readDouble(),b.readVarInt());}
            public void encode(RegistryFriendlyByteBuf b,Support p){b.writeUUID(p.session());b.writeUUID(p.owner());b.writeUUID(p.source());b.writeUtf(p.world().toString(),256);b.writeVarInt(p.nativeTick());b.writeVarInt(p.paidTicks());b.writeDouble(p.gravity());b.writeVarInt(p.wireRise());}
        };
        @Override public Type<Support> type(){return TYPE;}
    }
    public static void installClient(Consumer<State> receiver){if(installed)throw new IllegalStateException("One original Sans source-state receiver required");client=Objects.requireNonNull(receiver);installed=true;}
    public static void installSupportClient(Consumer<Support> receiver){if(supportInstalled)throw new IllegalStateException("One original Sans support receiver required");supportClient=Objects.requireNonNull(receiver);supportInstalled=true;}
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("sans-levitation-motion-1").optional().playToServer(Input.TYPE,Input.CODEC,(packet,context)->context.enqueueWork(()->{
            if(context.player() instanceof ServerPlayer player&&player.server.isSameThread())RangedCombatRuntime.receiveFlightInput(player,packet.command());
        }));
        event.registrar("sans-levitation-motion-1").optional().playToClient(State.TYPE,State.CODEC,(packet,context)->context.enqueueWork(()->client.accept(packet)));
        event.registrar("sans-levitation-support-2").optional().playToClient(Support.TYPE,Support.CODEC,(packet,context)->context.enqueueWork(()->supportClient.accept(packet)));
    }
}
