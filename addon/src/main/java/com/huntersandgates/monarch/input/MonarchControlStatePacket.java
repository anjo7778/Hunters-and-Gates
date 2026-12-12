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

/** Owner-only presentation/session state. A nonce is an input anti-replay
 * identity, never native cast, readiness, payment or progression authority. */
public final class MonarchControlStatePacket {
    public enum Status { READY,PENDING,UNAVAILABLE }
    private static Consumer<State> client=value->{};
    private static boolean installed;
    private MonarchControlStatePacket(){}
    public record State(UUID session,UUID owner,String family,Status status,int editableFields,String settings,String reason) implements CustomPacketPayload {
        public State {
            Objects.requireNonNull(session);Objects.requireNonNull(owner);Objects.requireNonNull(status);
            if(session.equals(new UUID(0,0))||owner.equals(new UUID(0,0))||family==null||!family.matches("[a-z][a-z0-9_]{0,79}")
                    ||editableFields<0||editableFields>63||settings==null||settings.length()>4096||reason==null||reason.length()>256)
                throw new IllegalArgumentException("Invalid bounded Monarch state");
        }
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"monarch_control_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=new StreamCodec<>() {
            public State decode(RegistryFriendlyByteBuf b){return new State(b.readUUID(),b.readUUID(),b.readUtf(80),enumStatus(b.readUnsignedByte()),b.readUnsignedByte(),b.readUtf(4096),b.readUtf(256));}
            public void encode(RegistryFriendlyByteBuf b,State s){b.writeUUID(s.session());b.writeUUID(s.owner());b.writeUtf(s.family(),80);b.writeByte(s.status().ordinal());b.writeByte(s.editableFields());b.writeUtf(s.settings(),4096);b.writeUtf(s.reason(),256);}
        };
        private static Status enumStatus(int id){if(id<0||id>=Status.values().length)throw new IllegalArgumentException("Unknown Monarch state");return Status.values()[id];}
        @Override public Type<State> type(){return TYPE;}
    }
    public static void installClient(Consumer<State> receiver){if(installed)throw new IllegalStateException("One client controls owner required");client=Objects.requireNonNull(receiver);installed=true;}
    public static void register(RegisterPayloadHandlersEvent event){event.registrar("monarch-control-state-1").optional().playToClient(State.TYPE,State.CODEC,(state,context)->context.enqueueWork(()->client.accept(state)));}
}
