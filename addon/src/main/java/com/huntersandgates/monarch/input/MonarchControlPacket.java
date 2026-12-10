package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Bounded input intentions. No client-supplied ability ID, mana, stage,
 * target entity or damage. The installed native admission handler must match
 * the server-issued live session, sequence, ownership and current profile. */
public final class MonarchControlPacket {
    private static BiConsumer<ServerPlayer,Input> receiver=(player,input)->{};
    private static BiConsumer<ServerPlayer,Choice> choiceReceiver=(player,input)->{};
    private static boolean installed;
    private MonarchControlPacket(){}
    public record Input(UUID session,long sequence,int position,int kind,long gesture) implements CustomPacketPayload {
        public Input {
            new MonarchInputCommand(session,sequence,position,kind,gesture);
        }
        public static final Type<Input> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"monarch_input"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Input> CODEC=new StreamCodec<>() {
            @Override public Input decode(RegistryFriendlyByteBuf b){
                return new Input(b.readUUID(),b.readVarLong(),b.readUnsignedByte(),b.readUnsignedByte(),b.readVarLong());
            }
            @Override public void encode(RegistryFriendlyByteBuf b,Input input){
                b.writeUUID(input.session());b.writeVarLong(input.sequence());b.writeByte(input.position());
                b.writeByte(input.kind());b.writeVarLong(input.gesture());
            }
        };
        public MonarchInputArbiter.Action action(){return MonarchInputArbiter.Action.values()[position-1];}
        public MonarchInputArbiter.Kind intent(){return MonarchInputArbiter.Kind.values()[kind];}
        public MonarchInputCommand command(){return new MonarchInputCommand(session,sequence,position,kind,gesture);}
        @Override public Type<Input> type(){return TYPE;}
    }
    public record Choice(UUID session,long sequence,int position,long gesture,long expectedRevision,
            int field,long value) implements CustomPacketPayload {
        public Choice { new MonarchWheelChoiceCommand(session,sequence,position,gesture,expectedRevision,field,value); }
        public static final Type<Choice> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"monarch_wheel_choice"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Choice> CODEC=new StreamCodec<>() {
            @Override public Choice decode(RegistryFriendlyByteBuf b){
                return new Choice(b.readUUID(),b.readVarLong(),b.readUnsignedByte(),b.readVarLong(),
                        b.readVarLong(),b.readUnsignedByte(),b.readVarLong());
            }
            @Override public void encode(RegistryFriendlyByteBuf b,Choice input){
                b.writeUUID(input.session());b.writeVarLong(input.sequence());b.writeByte(input.position());
                b.writeVarLong(input.gesture());b.writeVarLong(input.expectedRevision());
                b.writeByte(input.field());b.writeVarLong(input.value());
            }
        };
        public MonarchWheelChoiceCommand command(){
            return new MonarchWheelChoiceCommand(session,sequence,position,gesture,expectedRevision,field,value);
        }
        @Override public Type<Choice> type(){return TYPE;}
    }
    public static void installNativeReceiver(BiConsumer<ServerPlayer,Input> value,BiConsumer<ServerPlayer,Choice> choiceValue){
        if(installed)throw new IllegalStateException("One native Monarch input admission owner required");
        Objects.requireNonNull(value);Objects.requireNonNull(choiceValue);
        receiver=value;choiceReceiver=choiceValue;installed=true;
    }
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("monarch-control-1").optional().playToServer(Input.TYPE,Input.CODEC,(input,context)->
                context.enqueueWork(()->{
                    if(context.player() instanceof ServerPlayer player&&player.server.isSameThread())receiver.accept(player,input);
                }));
        event.registrar("monarch-control-1").optional().playToServer(Choice.TYPE,Choice.CODEC,(input,context)->
                context.enqueueWork(()->{
                    if(context.player() instanceof ServerPlayer player&&player.server.isSameThread())choiceReceiver.accept(player,input);
                }));
    }
}
