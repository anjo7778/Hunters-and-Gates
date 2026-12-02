package com.huntersandgates.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.PowerProgression;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-authored cosmetic state. No serverbound requests or progression changes. */
public final class SansEyeStateNetwork {
    private static Consumer<State> receiver=state->{};
    private static final WeakHashMap<ServerPlayer,Boolean> PREVIOUS=new WeakHashMap<>();
    private SansEyeStateNetwork(){}
    public record State(int entityId,UUID owner,boolean pulses,boolean steady,int argb,SansEyeSettings.Side side)
            implements CustomPacketPayload {
        public State {
            if(owner==null||side==null||steady&&!pulses||pulses&&(argb>>>24)==0)
                throw new IllegalArgumentException("Invalid Sans eye state");
        }
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_eye_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=new StreamCodec<>(){
            public State decode(RegistryFriendlyByteBuf b){
                int id=b.readVarInt();UUID owner=b.readUUID();boolean pulses=b.readBoolean(),steady=b.readBoolean();
                int argb=b.readInt(),side=b.readUnsignedByte();
                if(side>=SansEyeSettings.Side.values().length)throw new IllegalArgumentException("Invalid eye side");
                return new State(id,owner,pulses,steady,argb,SansEyeSettings.Side.values()[side]);
            }
            public void encode(RegistryFriendlyByteBuf b,State s){
                b.writeVarInt(s.entityId());b.writeUUID(s.owner());b.writeBoolean(s.pulses());b.writeBoolean(s.steady());
                b.writeInt(s.argb());b.writeByte(s.side().ordinal());
            }
        };
        public Type<State> type(){return TYPE;}
    }
    public static void bootstrap(IEventBus bus){
        bus.addListener(SansEyeStateNetwork::register);
        NeoForge.EVENT_BUS.register(SansEyeStateNetwork.class);
    }
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("sans-eye-1").optional().playToClient(State.TYPE,State.CODEC,
                (payload,context)->context.enqueueWork(()->receiver.accept(payload)));
    }
    public static void installClientReceiver(Consumer<State> value){receiver=value;}
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer player)||player.tickCount%20!=0
                ||!(player.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        boolean eligible=AppearanceProfiles.canCustomize(player)&&!player.isInvisible()&&!player.isSleeping();
        if(!eligible){
            if(PREVIOUS.remove(player)!=null)send(level,player,new State(player.getId(),player.getUUID(),false,false,0,SansEyeSettings.Side.LEFT));
            return;
        }
        PREVIOUS.put(player,true);
        var eye=AppearanceProfiles.eyeSettings(player);
        boolean combat=NativeHunterAccess.isCombatMode(player);
        boolean transcendent=PowerProgression.earned(player,"sans")==PowerMastery.TRANSCENDENT;
        send(level,player,new State(player.getId(),player.getUUID(),eye.mode().allowsPulse(combat),
                eye.mode().steady(combat,transcendent),AppearanceProfiles.saved(player).glowArgb(SansAppearance.Channel.EYE),eye.side()));
    }
    private static void send(ServerLevel level,ServerPlayer actor,State state){
        // Same optional-channel/range boundary used by the existing Sans cast hints.
        // The receiving client additionally requires the actual tracked player UUID and id.
        for(var viewer:level.players())if(viewer.connection!=null&&viewer.connection.hasChannel(State.TYPE.id())
                &&viewer.distanceToSqr(actor)<=128*128)PacketDistributor.sendToPlayer(viewer,state);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){PREVIOUS.clear();}
}
