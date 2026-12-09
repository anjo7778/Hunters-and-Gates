package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.ArrayList;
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
    private static final class Session {
        final ServerLevel level;
        final Gate gate;
        final long opened;
        int viewedSlot=-1;
        UUID viewedSource;
        Session(ServerLevel level,Gate gate,long opened){this.level=level;this.gate=gate;this.opened=opened;}
    }
    private static final WeakHashMap<ServerPlayer,Session> MENUS=new WeakHashMap<>();
    private static Consumer<State> receiver=state->{};
    private ColossusMenuNetwork(){}
    public record Request(UUID token,int sequence,String action,String baseline,String draft,int viewedSlot,UUID viewedSource) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"colossus_menu_request_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=new StreamCodec<>(){
            public Request decode(RegistryFriendlyByteBuf b){
                return new Request(b.readUUID(),b.readVarInt(),b.readUtf(ACTION_LIMIT),b.readUtf(SETTINGS_LIMIT),b.readUtf(SETTINGS_LIMIT),b.readVarInt(),b.readBoolean()?b.readUUID():null);
            }
            public void encode(RegistryFriendlyByteBuf b,Request r){
                b.writeUUID(r.token());b.writeVarInt(r.sequence());b.writeUtf(r.action(),ACTION_LIMIT);
                b.writeUtf(r.baseline(),SETTINGS_LIMIT);b.writeUtf(r.draft(),SETTINGS_LIMIT);
                b.writeVarInt(r.viewedSlot());b.writeBoolean(r.viewedSource()!=null);if(r.viewedSource()!=null)b.writeUUID(r.viewedSource());
            }
        };
        public Type<Request> type(){return TYPE;}
    }
    public record State(UUID token,int sequence,boolean open,boolean success,String encoded,
                        RosterView roster,int manaBps,String message,UUID viewedSource) implements CustomPacketPayload {
        public State {
            boolean active=roster.selected()>=0&&roster.slots().get(roster.selected()).active();
            if(active!=(viewedSource!=null))throw new IllegalArgumentException("Inconsistent selected Colossus source");
        }
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"colossus_menu_state_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=new StreamCodec<>(){
            public State decode(RegistryFriendlyByteBuf b){
                UUID token=b.readUUID();int sequence=b.readVarInt();boolean open=b.readBoolean(),success=b.readBoolean();
                String encoded=b.readUtf(SETTINGS_LIMIT);int capacity=b.readVarInt(),selected=b.readVarInt();
                var slots=new ArrayList<SlotView>(3);
                for(int i=0;i<3;i++)slots.add(new SlotView(i,b.readInt(),b.readUtf(PHASE_LIMIT),b.readBoolean(),b.readBoolean()));
                return new State(token,sequence,open,success,encoded,new RosterView(capacity,selected,slots),b.readInt(),b.readUtf(MESSAGE_LIMIT),b.readBoolean()?b.readUUID():null);
            }
            public void encode(RegistryFriendlyByteBuf b,State s){
                b.writeUUID(s.token());b.writeVarInt(s.sequence());b.writeBoolean(s.open());b.writeBoolean(s.success());
                b.writeUtf(s.encoded(),SETTINGS_LIMIT);b.writeVarInt(s.roster().capacity());b.writeVarInt(s.roster().selected());
                for(var slot:s.roster().slots()){
                    b.writeInt(slot.healthBps());b.writeUtf(slot.phase(),PHASE_LIMIT);b.writeBoolean(slot.active());b.writeBoolean(slot.orders());
                }
                b.writeInt(s.manaBps());b.writeUtf(s.message(),MESSAGE_LIMIT);
                b.writeBoolean(s.viewedSource()!=null);if(s.viewedSource()!=null)b.writeUUID(s.viewedSource());
            }
        };
        public Type<State> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent event){
        var r=event.registrar("colossus-menu-3").optional();
        r.playToServer(Request.TYPE,Request.CODEC,ColossusMenuNetwork::handle);
        r.playToClient(State.TYPE,State.CODEC,(payload,context)->receiver.accept(payload));
    }
    public static void installClientReceiver(Consumer<State> value){receiver=java.util.Objects.requireNonNull(value);}
    private static boolean eligible(ServerPlayer player){
        return !SansSummonRetirement.retired(ColossusSkillRules.ID)&&player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
                &&player.connection!=null&&player.connection.hasChannel(State.TYPE.id())
                &&PowerCombat.eligible(player,PowerFamily.SANS);
    }
    public static boolean open(ServerPlayer player){
        if(!eligible(player)||!player.connection.hasChannel(Request.TYPE.id())
                ||ColossusRecoveryStore.settings(player).isEmpty()||ColossusRecoveryStore.roster(player).isEmpty())return false;
        long now=player.serverLevel().getGameTime();
        var previous=MENUS.get(player);
        if(previous!=null&&previous.level==player.serverLevel()&&now>=previous.opened&&now-previous.opened<REQUEST_INTERVAL)return false;
        var menu=new Session(player.serverLevel(),new Gate(UUID.randomUUID(),now),now);MENUS.put(player,menu);
        send(player,menu,0,true,true,"Select a Colossus. Recovery settings apply to all.");
        return true;
    }
    private static int basis(double value,double maximum){
        if(!Double.isFinite(value)||!Double.isFinite(maximum)||maximum<=0||value<0)return -1;
        return (int)Math.round(Math.min(1,value/maximum)*10000);
    }
    /** Server-thread observation; never grants capacity, selects a slot or creates a source. */
    public static RosterView snapshot(ServerPlayer p){
        int capacity=ColossusSessions.earnedLimit(p);
        if(capacity==0)return RosterView.unavailable();
        var slots=new ArrayList<SlotView>(3);
        for(int i=0;i<3;i++){
            if(i>=capacity){slots.add(new SlotView(i,-1,"Locked",false,false));continue;}
            var active=ColossusSessions.at(p,i).orElse(null);
            var health=ColossusRecoveryStore.read(p,i);
            String phase=active!=null?active.menuPhase():health.isEmpty()?"Unknown saved health":
                    health.get().defeated()?"Destroyed / paid recast":"Dormant";
            slots.add(new SlotView(i,health.map(h->basis(h.health(),1)).orElse(-1),phase,
                    active!=null,active!=null&&active.menuOrdersAvailable()));
        }
        return new RosterView(capacity,ColossusSessions.selectedSlot(p),slots);
    }
    private static void send(ServerPlayer p,Session menu,int sequence,boolean open,boolean success,String message){
        var view=snapshot(p);var active=ColossusSessions.current(p).orElse(null);
        menu.viewedSlot=view.selected();menu.viewedSource=active==null?null:active.getUUID();
        PacketDistributor.sendToPlayer(p,new State(menu.gate.token(),sequence,open,success,
                ColossusRecoveryStore.settings(p).map(ColossusRenewal.Settings::encode).orElse(""),view,
                basis(HunterMana.current(p),HunterMana.maximum(p)),message,menu.viewedSource));
    }
    private static void handle(Request request,IPayloadContext context){
        if(!(context.player() instanceof ServerPlayer p)||!eligible(p)){return;}
        Session menu=MENUS.get(p);
        if(menu==null||!menu.gate.token().equals(request.token()))return;
        long now=p.serverLevel().getGameTime();
        if(menu.level!=p.serverLevel()||!menu.gate.live(now)){
            MENUS.remove(p);
            PacketDistributor.sendToPlayer(p,new State(request.token(),request.sequence(),false,false,"",RosterView.unavailable(),-1,"Menu expired. Reopen with /huntercolossus menu.",null));
            return;
        }
        Admission admitted=menu.gate.admit(request.token(),request.sequence(),now);
        if(admitted!=Admission.ACCEPT){
            send(p,menu,request.sequence(),false,false,"Request refused: "+admitted.name());return;
        }
        var action=Action.parse(request.action()).orElse(null);
        if(!validFields(action,request.baseline(),request.draft())){
            send(p,menu,request.sequence(),false,false,"Invalid menu request.");return;
        }
        if(ColossusRecoveryStore.settings(p).isEmpty()||ColossusRecoveryStore.roster(p).isEmpty()){
            send(p,menu,request.sequence(),false,false,"Unknown save version. Original data preserved.");return;
        }
        if(!validRequestSource(action,request.viewedSlot(),request.viewedSource(),menu.viewedSlot,menu.viewedSource)){
            send(p,menu,request.sequence(),false,false,"Displayed Colossus source changed. Review the refreshed roster.");return;
        }
        boolean success=false;String message="Order refused: no ready summon, valid target, safe movement or available attack.";
        if(action==Action.REFRESH){success=true;message="Refreshed.";}
        else if(action.selection()>=0){
            success=ColossusSessions.select(p,action.selection());
            message=success?"Selected Colossus "+(action.selection()+1)+".":"That Colossus slot has not been unlocked.";
        }
        else if(action==Action.SAVE){
            var current=ColossusRecoveryStore.settings(p).orElseThrow();
            var draft=ColossusRenewal.Settings.decode(request.draft());
            if(!current.encode().equals(request.baseline()))message="Settings changed elsewhere. Review the refreshed values.";
            else if(draft.isEmpty())message="Invalid recovery settings.";
            else{success=ColossusRecoveryStore.configure(p,old->draft.get());message=success?"Recovery preferences saved.":"Settings not saved.";}
        }else{
            var active=ColossusSessions.current(p).orElse(null);
            if(!sameSelection(menu.viewedSlot,menu.viewedSource,ColossusSessions.selectedSlot(p),active==null?null:active.getUUID()))
                message="Selected Colossus changed. Review the refreshed roster.";
            else if(active!=null){
                success=switch(action){
                    case FOLLOW,GUARD,ATTACK,HOLD,RIDE,LAND -> {
                        var next=ColossusCombatController.Command.valueOf(action.name());
                        var target=action==Action.ATTACK?PowerTargets.aimed(p,36):null;
                        yield active.command(p,next,target,p.position());
                    }
                    case DISMISS -> active.dismiss(p);
                    case CLAW,BITE,TAIL_SWEEP,GROUND_SLAM,GASTER_BEAM ->
                        active.strike(p,ColossusCombatController.Attack.valueOf(action.name()),PowerTargets.aimed(p,36));
                    default -> false;
                };
                if(success)message="Order accepted: "+action.name().toLowerCase(java.util.Locale.ROOT).replace('_',' ');
            }
        }
        // The ordinary native anchor still owns every action, paid attack and cleanup.
        if(eligible(p))send(p,menu,request.sequence(),false,success,message);
    }
}
