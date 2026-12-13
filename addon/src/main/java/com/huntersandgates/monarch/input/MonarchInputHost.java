package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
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
    public static void bootstrap(IEventBus bus){
        if(installed)throw new IllegalStateException("One native input host required");installed=true;
        MonarchControlPacket.installNativeReceiver((p,input)->{
            var host=ACTIVE.get(p);if(host!=null&&host.connection==p.connection)host.input.receive(input.command(),p.server.getTickCount());
        },(p,choice)->{
            var host=ACTIVE.get(p);if(host!=null&&host.connection==p.connection)host.input.receiveChoice(choice.command(),p.server.getTickCount(),host::choice);
        });
        bus.addListener(MonarchControlPacket::register);bus.addListener(MonarchControlStatePacket::register);bus.addListener(MonarchSettingsOpenPacket::register);bus.addListener(RangedHudPacket::register);bus.addListener(RangedFlightInputPacket::register);
        bus.addListener(ManifestScenePacket::register);
    }
    /** Existing original controls epoch only; input cannot create a host,
     * runtime, migration, native readiness or an entitlement. */
    public static Optional<UUID> currentMotionSession(ServerPlayer player){
        if(player==null||!player.server.isSameThread())return Optional.empty();
        var host=ACTIVE.get(player);
        return host!=null&&host.connection==player.connection&&host.current()?Optional.of(host.nonce):Optional.empty();
    }
    public static boolean openSettings(ServerPlayer p){
        if(p==null||!p.server.isSameThread())return false;
        var host=ACTIVE.get(p);
        if(host==null||!host.current()||!p.connection.hasChannel(MonarchSettingsOpenPacket.TYPE.id())||!p.connection.hasChannel(MonarchControlStatePacket.State.TYPE.id()))return false;
        long now=p.server.getTickCount();if(now<host.nextOpen)return false;host.nextOpen=now+4;
        host.publish(true);PacketDistributor.sendToPlayer(p,new MonarchSettingsOpenPacket(host.nonce));return true;
    }
    private static boolean supported(ServerPlayer p){return p!=null&&p.connection!=null&&p.connection.player==p&&p.server.isSameThread()&&p.isAlive()&&!p.isRemoved()
            &&!p.isCreative()&&!p.isSpectator()&&p.server.getPlayerList().getPlayer(p.getUUID())==p
            &&PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sansRangedVersion(p.server)==1&&PowerProgression.owns(p,"sans")
            &&PowerProfiles.family(p).orElse(null)==PowerFamily.SANS;}
    private static final class Host {
        final ServerPlayer owner;final ServerGamePacketListenerImpl connection;final UUID nonce=UUID.randomUUID(),session;
        final MonarchInputSession input;
        RangedPlayerSessions.Ready ready;
        MonarchControlStatePacket.State last;boolean closed;long nextState,nextOpen;
        RangedCombatRuntime.ManifestScene lastScene;
        long nextScene;
        void publishScene(){
            if(!connection.hasChannel(ManifestScenePacket.TYPE.id())||owner.connection!=connection)return;
            var scene=!closed&&ready!=null&&ready.current(owner)?RangedCombatRuntime.manifestScene(owner).orElse(null):null;
            int tick=owner.server.getTickCount();
            if(java.util.Objects.equals(lastScene,scene)&&(scene==null||tick<nextScene))return;
            var source=scene==null?lastScene.source():scene.source();
            PacketDistributor.sendToPlayer(owner,new ManifestScenePacket(nonce,owner.getUUID(),owner.level().dimension().location(),
                    source,tick,scene==null?0:scene.intensity()));
            lastScene=scene;nextScene=(long)tick+10;
        }
        Host(ServerPlayer p){owner=p;connection=p.connection;session=PowerCombat.castSession(p);
            input=new MonarchInputSession(nonce,this::current,this::intent);}
        boolean epochCurrent(){return !closed&&supported(owner)&&owner.connection==connection&&PowerCombat.isCurrentSession(owner,session);}
        boolean current(){return epochCurrent()
                &&ready!=null&&ready.current(owner)&&owner.containerMenu==owner.inventoryMenu;}
        void intent(MonarchInputArbiter.Intent intent){
            switch(intent.kind()){
                case HOLD_END,CANCEL,HOLD_HEARTBEAT,OPEN_WHEEL,SAVE_WHEEL,BEGIN_PRECISION->{} // Input/UI lifecycle only.
                default->{if(current())try{RangedPlayerControls.intent(owner,intent);}
                    catch(RuntimeException failure){input.cancel();System.getLogger(MonarchInputHost.class.getName()).log(System.Logger.Level.ERROR,"Native Monarch input failed; input lease canceled without resource retry/refund",failure);
                        RangedPlayerControls.feedback(owner,"Original native state is unavailable; the input was stopped.");}}
            }
        }
        boolean choice(MonarchWheelChoiceCommand command){
            if(!current())return false;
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
            ready=RangedPlayerSessions.ready(owner).orElse(null);
            if(!epochCurrent()){close();return;}
            input.tick(owner.server.getTickCount());if(!epochCurrent()){close();return;}publish(false);publishScene();
        }
        void publish(boolean force){
            long now=owner.server.getTickCount();if(!force&&now<nextState)return;nextState=now+10;
            boolean readyNow=ready!=null&&epochCurrent()&&ready.current(owner),menu=owner.containerMenu==owner.inventoryMenu;
            var settings=readyNow?RangedPreferencesStore.read(owner).preferences().orElse(null):null;
            var status=closed?MonarchControlStatePacket.Status.UNAVAILABLE:!readyNow?MonarchControlStatePacket.Status.PENDING:settings==null||!menu?MonarchControlStatePacket.Status.UNAVAILABLE:MonarchControlStatePacket.Status.READY;
            String reason=closed?"Native controls session ended.":!readyNow?"Current native controls are revalidating saved actor custody.":settings==null?"Saved Sans settings require custody review.":!menu?"Close the native container to use these controls.":"";
            if(reason.length()>256)reason=reason.substring(0,256);
            int mask=0;for(var field:RangedWheelFields.values())if(RangedPlayerControls.editable(field))mask|=1<<field.ordinal();
            var state=new MonarchControlStatePacket.State(nonce,owner.getUUID(),"sans",status,mask,settings==null?"":settings.encode().toString(),reason);
            if(!state.equals(last)&&connection.hasChannel(MonarchControlStatePacket.State.TYPE.id())){PacketDistributor.sendToPlayer(owner,state);last=state;}
            if(status==MonarchControlStatePacket.Status.READY&&connection.hasChannel(RangedHudPacket.TYPE.id()))
                RangedCombatRuntime.current(owner).flatMap(RangedCombatRuntime::hud).ifPresent(snapshot->{
                    double maximum=net.solocraft.api.HunterMana.maximum(owner);
                    if(Double.isFinite(maximum)&&maximum>0)
                        PacketDistributor.sendToPlayer(owner,new RangedHudPacket(nonce,owner.getUUID(),snapshot,maximum));
                });
        }
        void close(){if(closed)return;closed=true;input.retire();if(owner.connection==connection){publish(true);publishScene();}}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()){
            var host=entry.getValue();host.tick();if(host.closed)ACTIVE.remove(entry.getKey(),host);
        }
        for(var p:event.getServer().getPlayerList().getPlayers())if(ACTIVE.size()<64&&!ACTIVE.containsKey(p)&&supported(p)){
            var host=new Host(p);ACTIVE.put(p,host);host.tick();
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()){entry.getValue().close();ACTIVE.remove(entry.getKey(),entry.getValue());}
    }
}
