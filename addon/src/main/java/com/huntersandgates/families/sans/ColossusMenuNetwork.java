package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.solocraft.api.HunterMana;
import static com.huntersandgates.families.sans.ColossusMenuProtocol.*;

/** An owner-only menu, not a new skill issuer or a parallel resource owner. */
public final class ColossusMenuNetwork {
    private record Session(ServerLevel level,Gate gate,long opened){}
    private static final WeakHashMap<ServerPlayer,Session> MENUS=new WeakHashMap<>();
    private static Consumer<State> receiver=state->{};
    private ColossusMenuNetwork(){}
    public record Request(UUID token,int sequence,String action,String baseline,String draft,UUID source) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"colossus_menu_request_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=new StreamCodec<>(){
            public Request decode(RegistryFriendlyByteBuf b){
                return new Request(b.readUUID(),b.readVarInt(),b.readUtf(ACTION_LIMIT),b.readUtf(SETTINGS_LIMIT),b.readUtf(SETTINGS_LIMIT),b.readBoolean()?b.readUUID():null);
            }
            public void encode(RegistryFriendlyByteBuf b,Request r){
                b.writeUUID(r.token());b.writeVarInt(r.sequence());b.writeUtf(r.action(),ACTION_LIMIT);
                b.writeUtf(r.baseline(),SETTINGS_LIMIT);b.writeUtf(r.draft(),SETTINGS_LIMIT);
                b.writeBoolean(r.source()!=null);if(r.source()!=null)b.writeUUID(r.source());
            }
        };
        public Type<Request> type(){return TYPE;}
    }
    public record State(UUID token,int sequence,boolean open,boolean success,String encoded,
                        String phase,int healthBps,int manaBps,boolean orders,boolean dismiss,String message,
                        UUID source,boolean nextSlot) implements CustomPacketPayload {
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"colossus_menu_state_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=new StreamCodec<>(){
            public State decode(RegistryFriendlyByteBuf b){
                return new State(b.readUUID(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readUtf(SETTINGS_LIMIT),
                        b.readUtf(64),b.readInt(),b.readInt(),b.readBoolean(),b.readBoolean(),b.readUtf(MESSAGE_LIMIT),
                        b.readBoolean()?b.readUUID():null,b.readBoolean());
            }
            public void encode(RegistryFriendlyByteBuf b,State s){
                b.writeUUID(s.token());b.writeVarInt(s.sequence());b.writeBoolean(s.open());b.writeBoolean(s.success());
                b.writeUtf(s.encoded(),SETTINGS_LIMIT);b.writeUtf(s.phase(),64);b.writeInt(s.healthBps());b.writeInt(s.manaBps());
                b.writeBoolean(s.orders());b.writeBoolean(s.dismiss());b.writeUtf(s.message(),MESSAGE_LIMIT);
                b.writeBoolean(s.source()!=null);if(s.source()!=null)b.writeUUID(s.source());b.writeBoolean(s.nextSlot());
            }
        };
        public Type<State> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent event){
        var r=event.registrar("colossus-menu-2").optional();
        r.playToServer(Request.TYPE,Request.CODEC,ColossusMenuNetwork::handle);
        r.playToClient(State.TYPE,State.CODEC,(payload,context)->receiver.accept(payload));
    }
    public static void installClientReceiver(Consumer<State> value){receiver=java.util.Objects.requireNonNull(value);}
    private static boolean eligible(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
                &&player.connection!=null&&player.connection.hasChannel(State.TYPE.id())
                &&PowerCombat.eligible(player,PowerFamily.SANS);
    }
    public static boolean open(ServerPlayer player){
        if(!eligible(player)||!player.connection.hasChannel(Request.TYPE.id())
                ||ColossusRecoveryStore.settings(player).isEmpty()||ColossusRecoveryStore.roster(player).isEmpty())return false;
        long now=player.serverLevel().getGameTime();
        var previous=MENUS.get(player);
        if(previous!=null&&previous.level()==player.serverLevel()&&now>=previous.opened()&&now-previous.opened()<REQUEST_INTERVAL)return false;
        var menu=new Session(player.serverLevel(),new Gate(UUID.randomUUID(),now),now);MENUS.put(player,menu);
        send(player,menu.gate().token(),0,true,true,"Owner controls. Changes require Apply.");
        return true;
    }
    private static int basis(double value,double maximum){
        if(!Double.isFinite(value)||!Double.isFinite(maximum)||maximum<=0||value<0)return -1;
        return (int)Math.round(Math.min(1,value/maximum)*10000);
    }
    private static void send(ServerPlayer p,UUID token,int sequence,boolean open,boolean success,String message){
        var options=ColossusRecoveryStore.settings(p);
        var active=ColossusSessions.current(p).orElse(null);
        var health=ColossusRecoveryStore.read(p,active==null?0:active.slot());
        int limit=ColossusSessions.earnedLimit(p);
        boolean unlocked=PowerEvolution.canUse(p,PowerCatalog.get().abilities().get(ColossusSkillRules.ID));
        String phase=active!=null?"Slot "+(active.slot()+1)+"/"+limit+" | "+active.menuPhase():!unlocked?"Locked: level 50 / Advanced":
                health.isEmpty()?"Unknown saved health":health.get().defeated()?"Slot 1 destroyed / paid recast":"Slot 1 dormant";
        boolean orders=active!=null&&active.menuOrdersAvailable();
        PacketDistributor.sendToPlayer(p,new State(token,sequence,open,success,options.map(ColossusRenewal.Settings::encode).orElse(""),
                phase,health.map(h->basis(h.health(),1)).orElse(-1),basis(HunterMana.current(p),HunterMana.maximum(p)),orders,active!=null,message,
                active==null?null:active.getUUID(),ColossusSessions.activeCount(p)>1));
    }
    private static void handle(Request request,IPayloadContext context){
        if(!(context.player() instanceof ServerPlayer p)||!eligible(p)){return;}
        Session menu=MENUS.get(p);
        if(menu==null||!menu.gate().token().equals(request.token()))return;
        long now=p.serverLevel().getGameTime();
        if(menu.level()!=p.serverLevel()||!menu.gate().live(now)){
            MENUS.remove(p);
            PacketDistributor.sendToPlayer(p,new State(request.token(),request.sequence(),false,false,"","Expired",-1,-1,false,false,"Menu expired. Reopen with /huntercolossus menu.",null,false));
            return;
        }
        Admission admitted=menu.gate().admit(request.token(),request.sequence(),now);
        if(admitted!=Admission.ACCEPT){
            send(p,request.token(),request.sequence(),false,false,"Request refused: "+admitted.name());return;
        }
        var action=Action.parse(request.action()).orElse(null);
        if(!validFields(action,request.baseline(),request.draft())){
            send(p,request.token(),request.sequence(),false,false,"Invalid menu request.");return;
        }
        if(ColossusRecoveryStore.settings(p).isEmpty()||ColossusRecoveryStore.roster(p).isEmpty()){
            send(p,request.token(),request.sequence(),false,false,"Unknown save version. Original data preserved.");return;
        }
        var selected=ColossusSessions.current(p).orElse(null);
        if(!validSource(action,request.source(),selected==null?null:selected.getUUID())){
            send(p,request.token(),request.sequence(),false,false,"Selected Colossus changed. Review the refreshed status.");return;
        }
        boolean success=false;String message="Order refused: no ready summon, valid target, safe movement or available attack.";
        if(action==Action.REFRESH){success=true;message="Refreshed.";}
        else if(action==Action.SAVE){
            var current=ColossusRecoveryStore.settings(p).orElseThrow();
            var draft=ColossusRenewal.Settings.decode(request.draft());
            if(!current.encode().equals(request.baseline()))message="Settings changed elsewhere. Review the refreshed values.";
            else if(draft.isEmpty())message="Invalid recovery settings.";
            else{success=ColossusRecoveryStore.configure(p,old->draft.get());message=success?"Recovery preferences saved.":"Settings not saved.";}
        }else{
            var active=selected;
            if(active!=null){
                success=switch(action){
                    case FOLLOW,GUARD,ATTACK,HOLD,RIDE,LAND -> {
                        var next=ColossusCombatController.Command.valueOf(action.name());
                        var target=action==Action.ATTACK?PowerTargets.aimed(p,36):null;
                        yield active.command(p,next,target,p.position());
                    }
                    case DISMISS -> active.dismiss(p);
                    case SELECT_NEXT -> ColossusSessions.selectNext(p,request.source());
                    case CLAW,BITE,TAIL_SWEEP,GROUND_SLAM,GASTER_BEAM ->
                        active.strike(p,ColossusCombatController.Attack.valueOf(action.name()),PowerTargets.aimed(p,36));
                    default -> false;
                };
                if(success)message="Order accepted: "+action.name().toLowerCase(java.util.Locale.ROOT).replace('_',' ');
            }
        }
        // The ordinary native anchor still owns every action, paid attack and cleanup.
        if(eligible(p))send(p,request.token(),request.sequence(),false,success,message);
    }
}
