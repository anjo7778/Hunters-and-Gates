package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One bounded server input owner per real connection/body/profile epoch.
 * Receivers look up existing sessions only; packet floods cannot start actor
 * migration or allocate another session. Native admission owns every cast. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchInputHost {
    private static final IdentityHashMap<ServerPlayer,Host> ACTIVE=new IdentityHashMap<>();
    private static boolean installed;
    private MonarchInputHost(){}
    /** The existing public nonce sent to this connection, never the internal
     * cast lease. Merely looking up a display must not allocate a host. */
    public static Optional<UUID> rangedDisplaySession(ServerPlayer player){
        if(player==null||!player.server.isSameThread())return Optional.empty();
        var host=ACTIVE.get(player);
        return host!=null&&host.profile.ranged()&&host.current()?Optional.of(host.nonce):Optional.empty();
    }
    public static void bootstrap(IEventBus bus){
        if(installed)throw new IllegalStateException("One native input host required");installed=true;
        MonarchControlPacket.installNativeReceiver((p,input)->{
            var host=ACTIVE.get(p);if(host!=null&&host.connection==p.connection)host.input.receive(input.command(),p.server.getTickCount());
        },(p,choice)->{
            var host=ACTIVE.get(p);if(host!=null&&host.connection==p.connection)host.input.receiveChoice(choice.command(),p.server.getTickCount(),host::choice);
        });
        bus.addListener(MonarchControlPacket::register);bus.addListener(MonarchControlStatePacket::register);bus.addListener(MonarchSettingsOpenPacket::register);
    }
    public static boolean openSettings(ServerPlayer p){
        if(p==null||!p.server.isSameThread())return false;
        var host=ACTIVE.get(p);
        if(host==null||!host.current()||!p.connection.hasChannel(MonarchSettingsOpenPacket.TYPE.id())||!p.connection.hasChannel(MonarchControlStatePacket.State.TYPE.id()))return false;
        long now=p.server.getTickCount();if(now<host.nextOpen)return false;host.nextOpen=now+4;
        host.publish(true);PacketDistributor.sendToPlayer(p,new MonarchSettingsOpenPacket(host.nonce));return true;
    }
    private static Optional<MonarchControlProfile> profile(ServerPlayer p){
        if(p==null||p.connection==null||p.connection.player!=p||!p.server.isSameThread()||!p.isAlive()||p.isRemoved()
                ||p.isCreative()||p.isSpectator()||p.server.getPlayerList().getPlayer(p.getUUID())!=p||!PowerPolicyServer.healthy(p.server))return Optional.empty();
        var earned=HunterAdvancements.definition(p).flatMap(d->MonarchControlProfile.byId(d.id()).filter(v->v.vessel().equals(d.nativeVesselId()))).orElse(null);
        if(earned!=null&&!earned.ranged())return Optional.of(earned);
        // Retain the original ranged adoption/trial admission exactly. An
        // authenticated different job cannot borrow a historical Sans family.
        return PowerPolicyServer.sansRangedVersion(p.server)==1
                &&(PowerProgression.owns(p,"sans")&&PowerProfiles.family(p).orElse(null)==PowerFamily.SANS||!RangedJobTrial.trialSkills(p).isEmpty())
                ?Optional.of(MonarchControlProfile.JUDGMENT):Optional.empty();
    }
    private static final class Host {
        final ServerPlayer owner;final ServerGamePacketListenerImpl connection;final UUID nonce=UUID.randomUUID(),session;
        final MonarchInputSession input;final MonarchControlProfile profile;
        RangedPlayerSessions.Ready ready;
        MonarchControlStatePacket.State last;boolean closed;long nextState,nextOpen;
        Host(ServerPlayer p,MonarchControlProfile profile){owner=p;connection=p.connection;session=PowerCombat.castSession(p);this.profile=profile;
            input=new MonarchInputSession(nonce,this::current,this::intent);}
        boolean epochCurrent(){return !closed&&MonarchInputHost.profile(owner).orElse(null)==profile&&owner.connection==connection&&PowerCombat.isCurrentSession(owner,session);}
        boolean current(){return epochCurrent()
                &&(profile.ranged()?ready!=null&&ready.current(owner):MonarchControlPreferencesStore.read(owner,profile).preferences().isPresent())
                &&owner.containerMenu==owner.inventoryMenu;}
        void intent(MonarchInputArbiter.Intent intent){
            switch(intent.kind()){
                case HOLD_END,CANCEL,HOLD_HEARTBEAT,OPEN_WHEEL,SAVE_WHEEL,BEGIN_PRECISION->{} // Input/UI lifecycle only.
                default->{if(current())try{if(profile.ranged())RangedPlayerControls.intent(owner,intent);else MonarchPlayerControls.intent(owner,profile,intent);}
                    catch(RuntimeException failure){input.cancel();System.getLogger(MonarchInputHost.class.getName()).log(System.Logger.Level.ERROR,"Native Monarch input failed; input lease canceled without resource retry/refund",failure);
                        RangedPlayerControls.feedback(owner,"Controls are unavailable. Release the key and try again.");}}
            }
        }
        boolean choice(MonarchWheelChoiceCommand command){
            if(!current())return false;
            if(!profile.ranged()){
                var before=MonarchControlPreferencesStore.read(owner,profile).preferences().orElse(null);
                if(before==null||before.revision()!=command.expectedRevision())return false;
                try{
                    var field=MonarchControlProfile.Field.fromWire(command.field());
                    if(field.action!=command.action())return false;
                    var result=MonarchControlPreferencesStore.update(owner,profile,command.expectedRevision(),before.apply(field,command.value()));
                    publish(true);return result.status()==MonarchControlPreferencesStore.Status.SAVED;
                }catch(IllegalArgumentException invalid){return false;}
            }
            var before=RangedPreferencesStore.read(owner).preferences().orElse(null);
            if(before==null||before.revision()!=command.expectedRevision())return false;
            try{
                RangedPreferences edited;
                if(command.field()<RangedWheelFields.values().length){
                    if(command.field()<0)return false;var field=RangedWheelFields.values()[command.field()];
                    if(field.action!=command.action()||!RangedPlayerControls.editable(field))return false;
                    edited=field.apply(before,command.value());
                }else{
                    var field=RangedManualFields.fromWire(command.field());
                    if(field.action!=command.action()||!RangedPlayerControls.editable(RangedWheelFields.forAction(field.action)))return false;
                    edited=field.apply(before,command.value());
                }
                var result=RangedPreferencesStore.update(owner,command.expectedRevision(),edited);
                publish(true);return result.status()==RangedPreferencesStore.Status.SAVED;
            }catch(IllegalArgumentException invalid){return false;}
        }
        void tick(){
            if(!epochCurrent()){close();return;}
            ready=profile.ranged()?RangedPlayerSessions.ready(owner).orElse(null):null;
            if(!epochCurrent()){close();return;}
            input.tick(owner.server.getTickCount());if(!epochCurrent()){close();return;}publish(false);
        }
        void publish(boolean force){
            long now=owner.server.getTickCount();if(!force&&now<nextState)return;nextState=now+10;
            boolean readyNow=epochCurrent()&&(!profile.ranged()||ready!=null&&ready.current(owner)),menu=owner.containerMenu==owner.inventoryMenu;
            String settings=null;
            if(readyNow)settings=profile.ranged()?RangedPreferencesStore.read(owner).preferences().map(p->p.encode().toString()).orElse(null)
                    :MonarchControlPreferencesStore.read(owner,profile).preferences().map(p->p.encode().toString()).orElse(null);
            var status=closed?MonarchControlStatePacket.Status.UNAVAILABLE:!readyNow?MonarchControlStatePacket.Status.PENDING:settings==null||!menu?MonarchControlStatePacket.Status.UNAVAILABLE:MonarchControlStatePacket.Status.READY;
            String reason=closed?"Controls are unavailable.":!readyNow?"Loading your controls.":settings==null?"Saved controls could not be loaded.":!menu?"Close the container to use these controls.":"";
            if(reason.length()>256)reason=reason.substring(0,256);
            int mask=profile.ranged()?0:63;for(var field:RangedWheelFields.values())if(profile.ranged()&&RangedPlayerControls.editable(field))mask|=1<<field.ordinal();
            var state=new MonarchControlStatePacket.State(nonce,owner.getUUID(),profile.family(),status,mask,settings==null?"":settings,reason);
            if(!state.equals(last)&&connection.hasChannel(MonarchControlStatePacket.State.TYPE.id())){PacketDistributor.sendToPlayer(owner,state);last=state;}
        }
        void close(){if(closed)return;closed=true;input.retire();if(owner.connection==connection)publish(true);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()){
            var host=entry.getValue();host.tick();if(host.closed)ACTIVE.remove(entry.getKey(),host);
        }
        for(var p:event.getServer().getPlayerList().getPlayers())if(ACTIVE.size()<64&&!ACTIVE.containsKey(p)){
            var profile=profile(p).orElse(null);if(profile==null)continue;
            var host=new Host(p,profile);ACTIVE.put(p,host);host.tick();
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()){entry.getValue().close();ACTIVE.remove(entry.getKey(),entry.getValue());}
    }
}
