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
    private static Consumer<StateV2> extendedReceiver=state->{};
    private static final WeakHashMap<ServerPlayer,Boolean> PREVIOUS=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,WeakHashMap<ServerPlayer,Boolean>> WITNESSES=new WeakHashMap<>();
    private SansEyeStateNetwork(){}
    public record State(int entityId,UUID owner,boolean pulses,boolean steady,int argb,SansEyeSettings.Side side)
            implements CustomPacketPayload {
        public State {
            if(owner==null||side==null||side==SansEyeSettings.Side.BOTH||steady&&!pulses||pulses&&(argb>>>24)==0)
                throw new IllegalArgumentException("Invalid Sans eye state");
        }
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_eye_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=new StreamCodec<>(){
            public State decode(RegistryFriendlyByteBuf b){
                int id=b.readVarInt();UUID owner=b.readUUID();boolean pulses=b.readBoolean(),steady=b.readBoolean();
                int argb=b.readInt(),side=b.readUnsignedByte();
                if(side>=2)throw new IllegalArgumentException("Invalid eye side");
                return new State(id,owner,pulses,steady,argb,SansEyeSettings.Side.values()[side]);
            }
            public void encode(RegistryFriendlyByteBuf b,State s){
                b.writeVarInt(s.entityId());b.writeUUID(s.owner());b.writeBoolean(s.pulses());b.writeBoolean(s.steady());
                b.writeInt(s.argb());b.writeByte(s.side().ordinal());
            }
        };
        public Type<State> type(){return TYPE;}
    }
    /** Separate optional payload: the original v1 bytes and side range stay frozen.
     * Preferences remain cosmetic and are authored only by the original profile owner. */
    public record StateV2(State legacy,String encoded) implements CustomPacketPayload {
        public StateV2 {
            if(legacy==null||SansEyeSettings.decode(encoded).isEmpty())
                throw new IllegalArgumentException("Invalid extended eye state");
        }
        public SansEyeSettings settings(){return SansEyeSettings.decode(encoded).orElseThrow();}
        public static final Type<StateV2> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_eye_state_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,StateV2> CODEC=new StreamCodec<>(){
            public StateV2 decode(RegistryFriendlyByteBuf b){return new StateV2(State.CODEC.decode(b),b.readUtf(96));}
            public void encode(RegistryFriendlyByteBuf b,StateV2 value){State.CODEC.encode(b,value.legacy());b.writeUtf(value.encoded(),96);}
        };
        public Type<StateV2> type(){return TYPE;}
    }
    public static void bootstrap(IEventBus bus){
        bus.addListener(SansEyeStateNetwork::register);
        NeoForge.EVENT_BUS.register(SansEyeStateNetwork.class);
    }
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("sans-eye-1").optional().playToClient(State.TYPE,State.CODEC,
                (payload,context)->context.enqueueWork(()->receiver.accept(payload)));
        event.registrar("sans-eye-2").optional().playToClient(StateV2.TYPE,StateV2.CODEC,
                (payload,context)->context.enqueueWork(()->extendedReceiver.accept(payload)));
    }
    public static void installClientReceiver(Consumer<State> value){receiver=value;}
    public static void installExtendedClientReceiver(Consumer<StateV2> value){extendedReceiver=value;}
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer player)||player.tickCount%20!=0
                ||!(player.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        boolean eligible=AppearanceProfiles.canCustomize(player)&&!player.isInvisible()&&!player.isSleeping();
        if(!eligible){
            if(PREVIOUS.remove(player)!=null)send(level,player,new State(player.getId(),player.getUUID(),false,false,0,SansEyeSettings.Side.LEFT),SansEyeSettings.DEFAULT.withMode(SansEyeSettings.Mode.OFF));
            return;
        }
        PREVIOUS.put(player,true);
        var eye=AppearanceProfiles.eyeSettings(player);
        boolean combat=NativeHunterAccess.isCombatMode(player);
        boolean transcendent=PowerProgression.earned(player,"sans")==PowerMastery.TRANSCENDENT;
        send(level,player,new State(player.getId(),player.getUUID(),eye.mode().allowsPulse(combat),
                eye.mode().steady(combat,transcendent),AppearanceProfiles.saved(player).glowArgb(SansAppearance.Channel.EYE),eye.side()==SansEyeSettings.Side.BOTH?SansEyeSettings.Side.LEFT:eye.side()),eye);
    }
    private static void send(ServerLevel level,ServerPlayer actor,State state,SansEyeSettings eye){
        // Same optional-channel/range boundary used by the existing Sans cast hints.
        // The receiving client additionally requires the actual tracked player UUID and id.
        var extended=new StateV2(state,eye.encode());
        boolean ranged=!com.huntersandgates.policy.PowerPolicyServer.healthy(actor.server)
                ||com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(actor);
        var known=WITNESSES.computeIfAbsent(actor,key->new WeakHashMap<>());
        for(var viewer:level.players())if(viewer.connection!=null&&viewer.distanceToSqr(actor)<=128*128){
            boolean modern=viewer.connection.hasChannel(StateV2.TYPE.id());
            if(!modern&&!viewer.connection.hasChannel(State.TYPE.id()))continue;
            if(ranged&&viewer!=actor){
                if(!PREVIOUS.containsKey(actor)||!state.pulses()&&!state.steady()
                        ||!com.huntersandgates.families.sans.ranged.RangedPresence.visible(actor,viewer)){
                    // A revocation may only go to an actual prior recipient.
                    if(known.remove(viewer)!=null){
                        var off=new State(actor.getId(),actor.getUUID(),false,false,0,SansEyeSettings.Side.LEFT);
                        if(modern)PacketDistributor.sendToPlayer(viewer,new StateV2(off,SansEyeSettings.DEFAULT.withMode(SansEyeSettings.Mode.OFF).encode()));
                        else PacketDistributor.sendToPlayer(viewer,off);
                    }
                    continue;
                }
                known.put(viewer,true);
            }
            if(modern)PacketDistributor.sendToPlayer(viewer,extended);
            else PacketDistributor.sendToPlayer(viewer,state);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){PREVIOUS.clear();WITNESSES.clear();}
}
