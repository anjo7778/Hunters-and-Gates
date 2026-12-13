package com.huntersandgates.families.sans;

import com.huntersandgates.platform.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Finite source-owned cosmetic cues. No AI, velocity, equipment or native action state is written. */
public final class SansCastMotions {
    public record Cue(long generation,String source,SansCastGesture gesture,long until,PowerEngine.StepLease lease,boolean nativePlayback){}
    private static final Map<LivingEntity,Cue> ACTIVE=new WeakHashMap<>();
    private static long sequence;
    private static int auditStops;
    private SansCastMotions(){}
    public static void register(IEventBus bus){bus.addListener(SansCastNetwork::register);SansEpicFightAnimations.register(bus);NeoForge.EVENT_BUS.register(SansCastMotions.class);}
    public static boolean busy(LivingEntity actor){return actor==null||!actor.isAlive()||actor.isRemoved()||actor.swinging||actor.hurtTime>0||actor.isUsingItem()||SansEpicFightAnimations.busy(actor);}
    public static void start(LivingEntity actor,PowerCatalog.Ability ability){
        if(actor==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||ability==null||!ability.family().equals("sans")
                ||PowerCatalog.get().abilities().get(ability.id())!=ability||busy(actor))return;
        // The paid callback below owns adopted forms, including old aliases.
        if(actor instanceof net.minecraft.server.level.ServerPlayer player
                &&com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(player))return;
        var gesture=SansCastGesture.forAbility(ability.id());if(gesture==SansCastGesture.NONE||ability.steps().isEmpty())return;
        var lease=PowerEngine.lease(actor,ability.id(),ability.steps().getFirst());startScoped(actor,ability,lease,gesture);
    }
    public static void paidGesture(com.huntersandgates.platform.extensions.FamilyExecution source,
            com.huntersandgates.families.sans.ranged.RangedNativeAdmission.Prepared plan){
        if(source==null||plan==null||source.actor()!=plan.owner()||!source.paidSource()
                ||source.step()!=plan.definition().steps().getFirst()||!source.abilityId().equals(plan.original().id()))return;
        if(plan.flightAction()||plan.movementAction()||plan.eyeAction())return;
        var gesture=plan.boneAction()?SansCastGesture.FAN:plan.manifestAction()?SansCastGesture.CONVERGE:
                plan.verdictAction()||plan.gateAction()?SansCastGesture.PRONOUNCE:plan.gravityAction()?switch(plan.gravity().program().action()){
                    case REPULSION->SansCastGesture.PUSH;
                    case GRIP,WELL->SansCastGesture.PULL;
                    case CRUSH->SansCastGesture.PRONOUNCE;
                }:SansCastGesture.AIM;
        startScoped(plan.owner(),plan.original(),source.lease(),gesture);
    }
    static void startScoped(LivingEntity actor,PowerCatalog.Ability ability,PowerEngine.StepLease lease,SansCastGesture gesture){
        if(actor==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||ability==null||gesture==null||gesture==SansCastGesture.NONE||busy(actor)||lease==null
                ||!lease.abilityId().equals(ability.id())||!lease.valid(actor)||ACTIVE.size()>=256&&!ACTIVE.containsKey(actor))return;
        clear(actor);long generation=++sequence;if(generation<1){sequence=1;generation=1;}
        var hint=new SansCastNetwork.Hint(actor.getId(),actor.getUUID(),gesture.ordinal(),generation,ability.id());
        if(gesture.ranged())SansCastNetwork.sendRanged(actor,hint);else SansCastNetwork.send(actor,hint);
        boolean nativePlayback=!gesture.ranged()&&SansEpicFightAnimations.play(actor,gesture);
        ACTIVE.put(actor,new Cue(generation,ability.id(),gesture,level.getServer().overworld().getGameTime()+gesture.durationTicks(),lease,nativePlayback));
    }
    public static Optional<Cue> cue(LivingEntity actor){return actor!=null&&actor.level() instanceof ServerLevel level&&level.getServer().isSameThread()?Optional.ofNullable(ACTIVE.get(actor)):Optional.empty();}
    public static void clear(LivingEntity actor){
        if(actor==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var cue=ACTIVE.remove(actor);if(cue!=null){
            var stop=new SansCastNetwork.Hint(actor.getId(),actor.getUUID(),0,cue.generation(),cue.source());
            if(cue.gesture().ranged())SansCastNetwork.sendRanged(actor,stop);else SansCastNetwork.send(actor,stop);
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var entry:List.copyOf(ACTIVE.entrySet())){
            var actor=entry.getKey();var cue=entry.getValue();
            if(actor==null)continue;
            if(actor.getServer()==event.getServer()){
                String reason=!cue.lease().valid(actor)?"lease_invalid":busy(actor)?"native_busy":
                        event.getServer().overworld().getGameTime()>=cue.until()?"duration":null;
                if(reason!=null){
                    if((Boolean.getBoolean("huntersgates.clientSmoke")||Boolean.getBoolean("huntersgates.sansRangedClient"))&&auditStops++<64)
                        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_CASTER_SERVER_STOP generation={} source={} actor={} reason={} tick={} until={} swinging={} hurtTicks={} usingItem={}",
                                cue.generation(),cue.source(),actor.getUUID(),reason,event.getServer().overworld().getGameTime(),cue.until(),actor.swinging,actor.hurtTime,actor.isUsingItem());
                    // A normally completed ranged clip already expires on
                    // the client after its own finite duration from receipt.
                    // A second stop based on the server clock truncates that
                    // animation when packets arrive in a batch. Interruptions
                    // and legacy playback still require an explicit stop.
                    if(cue.gesture().ranged()&&"duration".equals(reason))ACTIVE.remove(actor,cue);
                    else clear(actor);
                }
            }
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.clear();}
}
