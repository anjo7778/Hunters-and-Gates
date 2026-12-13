package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.*;

/** Preserves the actor's native skin/renderer. Every cue is short, server-authored and source-owned. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SansCastClient {
    private static final boolean AUDIT=Boolean.getBoolean("huntersgates.clientSmoke")||Boolean.getBoolean("huntersgates.sansRangedClient");
    private static long clientTicks;
    private record Active(long generation,String source,SansCastGesture gesture,long began,int bodyTick,long clientTick){
        long age(LivingEntity actor){
            return gesture.presentationAge(actor.level().getGameTime()-began,(long)actor.tickCount-bodyTick,clientTicks-clientTick);
        }
    }
    private record Prepared(long generation,long frame,float x,float y,float z,boolean otherPartsUntouched,float finalX,float finalY,float finalZ){}
    public record Draw(long generation,String source,SansCastGesture gesture,String renderer,long frame,float elapsed,
                       float armX,float armY,float armZ,boolean otherPartsUntouched,float[] hand,float[] root,float[] thigh){}
    private static final Map<LivingEntity,Active> ACTIVE=new WeakHashMap<>();
    private static final Map<LivingEntity,Prepared> PREPARED=new WeakHashMap<>();
    private static final Map<UUID,Draw> DRAWN=new LinkedHashMap<>();
    public record Motion(long generation,int frames,float maximumHandChange,float maximumRootChange,float maximumThighChange){}
    private static final class Samples {final Draw first;long lastFrame;int frames=1;float hand,root,thigh;Samples(Draw draw){first=draw;lastFrame=draw.frame();}}
    private static final Map<UUID,Samples> SAMPLES=new LinkedHashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static long frame;
    private static int auditStops;
    private SansCastClient(){}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){event.enqueueWork(()->{
        SansCastNetwork.installSlipReceiver(SoulEvasionClient::receive);
        NeoForge.EVENT_BUS.addListener(SoulEvasionClient::tick);
        SansCastNetwork.installClientReceiver(SansCastClient::receive);SansEpicFightClient.install();
        NeoForge.EVENT_BUS.addListener(SansCastClient::tick);NeoForge.EVENT_BUS.addListener(SansCastClient::beginFrame);
        NeoForge.EVENT_BUS.addListener(SansCastClient::rendered);
    });}
    private static void receive(SansCastNetwork.Hint hint){
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        if(world!=mc.level)resetWorld(mc.level);
        var entity=mc.level.getEntity(hint.entityId());if(!(entity instanceof LivingEntity actor)||!actor.getUUID().equals(hint.actorId()))return;
        var previous=ACTIVE.get(actor);
        if(hint.gesture()==0){if(previous!=null&&previous.generation()==hint.generation())clear(actor,previous);return;}
        if(previous!=null&&hint.generation()<=previous.generation()||SansCastMotions.busy(actor))return;
        if(previous!=null)clear(actor,previous);
        if(ACTIVE.size()>=256)return;
        var gesture=SansCastGesture.values()[hint.gesture()];
        ACTIVE.put(actor,new Active(hint.generation(),hint.source(),gesture,mc.level.getGameTime(),actor.tickCount,clientTicks));
        if(gesture.ranged()&&SansEpicFightClient.isPatchedRendering(actor))SansEpicFightClient.playRanged(actor,gesture);
    }
    private static void resetWorld(net.minecraft.client.multiplayer.ClientLevel current){
        for(var entry:List.copyOf(ACTIVE.entrySet()))clear(entry.getKey(),entry.getValue());
        ACTIVE.clear();PREPARED.clear();DRAWN.clear();SAMPLES.clear();world=current;
    }
    private static void clear(LivingEntity actor,Active active){
        if(ACTIVE.get(actor)!=active)return;
        if(AUDIT&&auditStops++<64)
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_CASTER_CLIENT_STOP generation={} source={} actor={} tick={} began={} duration={} frame={} swinging={} hurtTicks={} usingItem={} bodyAge={} clientAge={} lastDraw={}",
                    active.generation(),active.source(),actor.getUUID(),actor.level().getGameTime(),active.began(),active.gesture().durationTicks(),frame,
                    actor.swinging,actor.hurtTime,actor.isUsingItem(),(long)actor.tickCount-active.bodyTick(),clientTicks-active.clientTick(),DRAWN.get(actor.getUUID()));
        SansEpicFightClient.stop(actor,active.gesture());ACTIVE.remove(actor);PREPARED.remove(actor);
    }
    private static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();if(world!=mc.level)resetWorld(mc.level);
        if(mc.level==null)return;
        if(!mc.isPaused())clientTicks++;
        for(var entry:List.copyOf(ACTIVE.entrySet())){
            var actor=entry.getKey();if(actor==null)continue;
            var cue=entry.getValue();
            if(actor.level()!=mc.level||SansCastMotions.busy(actor)
                    ||cue.age(actor)>=cue.gesture().durationTicks())clear(actor,cue);
        }
    }
    private static void beginFrame(RenderLevelStageEvent event){if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_SKY){frame++;PREPARED.clear();}}
    private static float elapsed(LivingEntity actor,Active active,float partial){return active.age(actor)+Math.max(0,Math.min(1,partial));}
    private static float[] otherParts(HumanoidModel<?> model){return new float[]{model.leftArm.xRot,model.leftArm.yRot,model.leftArm.zRot,
            model.head.xRot,model.head.yRot,model.head.zRot,model.body.xRot,model.body.yRot,model.body.zRot,
            model.leftLeg.xRot,model.leftLeg.yRot,model.leftLeg.zRot,model.rightLeg.xRot,model.rightLeg.yRot,model.rightLeg.zRot};}
    /** Called after native setupAnim. Only the one unsegmented vanilla arm is offset. */
    public static void pose(LivingEntity actor,HumanoidModel<?> model,float age){
        var active=ACTIVE.get(actor);if(active==null||SansEpicFightClient.isPatchedRendering(actor)||SansCastMotions.busy(actor))return;
        float partial=age-actor.tickCount,t=elapsed(actor,active,partial);
        if(t<=0||t>=active.gesture().durationTicks())return;
        var original=AUDIT?otherParts(model):null;var shoulder=active.gesture().sample("Shoulder_R",t/20f);var arm=active.gesture().sample("Arm_R",t/20f);
        // Vanilla's single-piece arm has no elbow/wrist joints; retain its existing walking pose.
        float x=shoulder.x()+arm.x()*.25f,y=shoulder.y(),z=shoulder.z();
        model.rightArm.xRot+=x;model.rightArm.yRot+=y;model.rightArm.zRot+=z;
        if(AUDIT)PREPARED.put(actor,new Prepared(active.generation(),frame,x,y,z,Arrays.equals(original,otherParts(model)),model.rightArm.xRot,model.rightArm.yRot,model.rightArm.zRot));
    }
    private static void rendered(RenderLivingEvent.Post<?,?> event){
        if(!AUDIT)return;
        var actor=event.getEntity();var active=ACTIVE.get(actor);var prepared=PREPARED.get(actor);
        if(active==null||prepared==null||prepared.generation()!=active.generation()||prepared.frame()!=frame||Math.abs(prepared.x())<.05)return;
        if(!(event.getRenderer().getModel() instanceof HumanoidModel<?> model)
                ||Math.abs(model.rightArm.xRot-prepared.finalX())>.0001||Math.abs(model.rightArm.yRot-prepared.finalY())>.0001||Math.abs(model.rightArm.zRot-prepared.finalZ())>.0001)return;
        record(actor,new Draw(active.generation(),active.source(),active.gesture(),"native_humanoid",frame,elapsed(actor,active,event.getPartialTick()),
                prepared.x(),prepared.y(),prepared.z(),prepared.otherPartsUntouched(),new float[0],new float[0],new float[0]));
    }
    /** Actual Epic Fight PREPARE_MODEL_TO_RENDER matrices, never a proxy model. */
    public static void nativeDraw(LivingEntity actor,SansCastGesture gesture,float[] hand,float[] root,float[] thigh){
        if(!AUDIT)return;
        var active=ACTIVE.get(actor);if(active==null||active.gesture()!=gesture||SansCastMotions.busy(actor))return;
        float t=elapsed(actor,active,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if(t<1||t>=gesture.durationTicks()-1||!matrix(hand)||!matrix(root)||!matrix(thigh))return;
        var arm=gesture.sample("Shoulder_R",t/20f);
        record(actor,new Draw(active.generation(),active.source(),gesture,"epicfight_native",frame,t,arm.x(),arm.y(),arm.z(),true,hand.clone(),root.clone(),thigh.clone()));
    }
    private static boolean matrix(float[] values){if(values==null||values.length!=16)return false;for(float value:values)if(!Float.isFinite(value))return false;return true;}
    private static float difference(float[] a,float[] b){if(a.length!=b.length)return 0;float result=0;for(int i=0;i<a.length;i++)result=Math.max(result,Math.abs(a[i]-b[i]));return result;}
    private static void record(LivingEntity actor,Draw draw){
        UUID id=actor.getUUID();if(DRAWN.size()>=256&&!DRAWN.containsKey(id)){var oldest=DRAWN.keySet().iterator().next();DRAWN.remove(oldest);SAMPLES.remove(oldest);}
        var samples=SAMPLES.get(id);if(samples==null||samples.first.generation()!=draw.generation()){samples=new Samples(draw);SAMPLES.put(id,samples);}
        else if(samples.lastFrame!=draw.frame()){
            samples.frames++;samples.lastFrame=draw.frame();samples.hand=Math.max(samples.hand,draw.hand().length==16?difference(samples.first.hand(),draw.hand()):Math.abs(samples.first.armX()-draw.armX()));
            samples.root=Math.max(samples.root,difference(samples.first.root(),draw.root()));samples.thigh=Math.max(samples.thigh,difference(samples.first.thigh(),draw.thigh()));
        }
        DRAWN.put(id,draw);
    }
    public static Optional<Draw> lastDraw(UUID actor){return Optional.ofNullable(DRAWN.get(actor));}
    public static Optional<Motion> motion(UUID actor){var sample=SAMPLES.get(actor);return sample==null?Optional.empty():Optional.of(new Motion(sample.first.generation(),sample.frames,sample.hand,sample.root,sample.thigh));}
    public static boolean active(LivingEntity actor){return ACTIVE.containsKey(actor);}
    public static long frame(){return frame;}
}
