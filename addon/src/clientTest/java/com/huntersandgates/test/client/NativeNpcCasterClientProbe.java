package com.huntersandgates.test.client;

import com.huntersandgates.client.epic.NativeHumanLocomotionRenderer;
import com.huntersandgates.families.sans.SansCastGesture;
import com.huntersandgates.families.sans.SansCastMotions;
import com.huntersandgates.families.sans.client.SansCastClient;
import com.huntersandgates.families.sans.clienttest.SansCastClientProbe;
import com.huntersandgates.integration.epic.NativeHumanLocomotionPatch;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.client.event.types.render.PrepareModelEvent;
import yesman.epicfight.model.armature.HumanoidArmature;

/** Exact original NPC render observations only. No renderer, cue, AI or body writes. */
final class NativeNpcCasterClientProbe {
    private final Minecraft mc=Minecraft.getInstance();
    private UUID id,player;
    private ClientLevel world;
    private HunterEntity body;
    private PrepareModelEvent prepared;
    private long completedFrame=-1,previousGeneration,polls,lastPollFrame=-1;
    private String lastPhase="";
    private boolean stopped,precastReady;
    private SansCastClient.Draw accepted;
    private SansCastClient.Motion acceptedMotion;
    private Map<String,Object> completed=Map.of(),firstActive=Map.of(),firstDraw=Map.of();
    private final List<Map<String,Object>> first=new ArrayList<>();
    private final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();

    void install(){
        if(!ModList.get().isLoaded("epicfight"))return;
        EpicFightClientEventHooks.Render.PREPARE_MODEL_TO_RENDER.registerEvent(event->{
            if(!stopped&&sameScope()&&event.getEntityPatch().getOriginal().getUUID().equals(id)
                    &&event.getEntityPatch().getOriginal().level()==world)prepared=event;
        },"huntersgates:npc_caster_client_probe");
    }
    void arm(UUID actor){
        if(id!=null||actor==null||mc.level==null||mc.player==null)throw new IllegalStateException("One original NPC caster scope is required");
        id=actor;world=mc.level;player=mc.player.getUUID();
        previousGeneration=SansCastClient.lastDraw(id).map(SansCastClient.Draw::generation).orElse(0L);
    }
    boolean armed(){return id!=null;}
    private boolean sameScope(){return id!=null&&world==mc.level&&mc.player!=null&&mc.player.getUUID().equals(player);}
    void beginFrame(){prepared=null;completedFrame=-1;}
    void rendered(RenderLevelStageEvent event){
        if(stopped||!sameScope()||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        HunterEntity actor=actor();
        if(actor==null||prepared==null||prepared.isCanceled()||prepared.getEntityPatch().getOriginal()!=actor
                ||!(prepared.getEntityPatch() instanceof NativeHumanLocomotionPatch<?> patch)
                ||!prepared.getRenderer().getClass().equals(NativeHumanLocomotionRenderer.class)
                ||!(patch.getArmature() instanceof HumanoidArmature)||prepared.getMesh().getMaxJointCount()<=4
                ||patch.getArmature().getJointNumber()<=4||!event.getFrustum().isVisible(actor.getBoundingBox()))return;
        if(body!=null&&body!=actor)return;
        body=actor;completedFrame=SansCastClient.frame();
        completed=Map.of("actor",id.toString(),"entity_id",actor.getId(),"frame",completedFrame,
                "renderer",prepared.getRenderer().getClass().getName(),"patch",patch.getClass().getName(),
                "mesh",prepared.getMesh().getClass().getName(),"mesh_joints",prepared.getMesh().getMaxJointCount(),
                "armature_joints",patch.getArmature().getJointNumber(),"frustum_visible",true,"event_cancelled",false);
    }
    private HunterEntity actor(){
        if(!sameScope())return null;
        if(body!=null)return world.getEntity(body.getId())==body&&body.getUUID().equals(id)
                &&body.level()==world&&body.isAlive()&&!body.isRemoved()?body:null;
        for(var value:mc.level.entitiesForRendering())if(value.getUUID().equals(id))
            return value.getClass()==HunterEntity.class&&value.isAlive()&&!value.isRemoved()?(HunterEntity)value:null;
        return null;
    }
    boolean clientReady(){
        HunterEntity actor=actor();
        boolean ready=actor!=null&&body==actor&&completedFrame==SansCastClient.frame()
                &&mc.screen==null&&mc.getOverlay()==null&&!SansCastMotions.busy(actor);
        observe("before_cast",actor,null,ready);
        if(ready)precastReady=true;
        return ready;
    }
    boolean gestureReady(){
        HunterEntity actor=actor();var draw=id==null?null:SansCastClient.lastDraw(id).orElse(null);
        var motion=id==null?null:SansCastClient.motion(id).orElse(null);
        boolean ready=precastReady&&actor!=null&&body==actor&&completedFrame==SansCastClient.frame()
                &&draw!=null&&draw.generation()>previousGeneration&&draw.source().equals("gaster_blaster")
                &&draw.gesture()==SansCastGesture.FLICK&&draw.renderer().equals("epicfight_native")
                &&draw.frame()==SansCastClient.frame()&&Math.abs(draw.armX())>.1&&draw.otherPartsUntouched()
                &&matrix(draw.hand())&&matrix(draw.root())&&matrix(draw.thigh())
                &&motion!=null&&motion.generation()==draw.generation()&&motion.frames()>=2&&motion.maximumHandChange()>.02f;
        observe("armed_gesture",actor,draw,ready);
        if(ready){accepted=draw;acceptedMotion=motion;}
        return ready;
    }
    private static boolean matrix(float[] values){if(values==null||values.length!=16)return false;for(float v:values)if(!Float.isFinite(v))return false;return true;}
    private void observe(String phase,HunterEntity actor,SansCastClient.Draw draw,boolean ready){
        long frame=SansCastClient.frame();if(stopped||id==null||frame==lastPollFrame&&phase.equals(lastPhase))return;
        lastPollFrame=frame;lastPhase=phase;polls++;
        var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("frame",frame);row.put("same_world_and_player",sameScope());
        row.put("entity_present",actor!=null);row.put("completed_body_frame",completedFrame);row.put("ready",ready);
        if(actor!=null){row.put("entity_id",actor.getId());row.put("tick_count",actor.tickCount);row.put("hurt_time",actor.hurtTime);
            row.put("swinging",actor.swinging);row.put("using_item",actor.isUsingItem());row.put("busy",SansCastMotions.busy(actor));
            row.put("cue_active",SansCastClient.active(actor));}
        if(draw!=null){row.put("draw_source",draw.source());row.put("draw_generation",draw.generation());row.put("draw_renderer",draw.renderer());
            row.put("draw_frame",draw.frame());row.put("draw_elapsed",Float.toString(draw.elapsed()));row.put("draw_arm_x",Float.toString(draw.armX()));
            row.put("other_parts_untouched",draw.otherPartsUntouched());row.put("finite_native_matrices",matrix(draw.hand())&&matrix(draw.root())&&matrix(draw.thigh()));}
        Map<String,Object> safe=Map.copyOf(row);
        if(first.size()<8)first.add(safe);if(tail.size()==8)tail.removeFirst();tail.addLast(safe);
        if(firstActive.isEmpty()&&actor!=null&&SansCastClient.active(actor))firstActive=safe;
        if(firstDraw.isEmpty()&&draw!=null&&draw.generation()>previousGeneration)firstDraw=safe;
    }
    Map<String,Object> details(){
        if(accepted==null||acceptedMotion==null)throw new IllegalStateException("Actual original NPC caster draw is required");
        var result=new LinkedHashMap<>(SansCastClientProbe.details(accepted,"managed_native_hunter"));
        result.put("native_body",completed);
        result.put("motion",Map.of("generation",acceptedMotion.generation(),"frames",acceptedMotion.frames(),
                "maximum_hand_change",acceptedMotion.maximumHandChange(),"maximum_root_change",acceptedMotion.maximumRootChange(),
                "maximum_thigh_change",acceptedMotion.maximumThighChange(),"native_locomotion_preserved",true));
        stopped=true;prepared=null;body=null;world=null;return Map.copyOf(result);
    }
    Map<String,Object> evidence(){
        return Map.of("scope","Passive exact NPC render/cue observations; no native state or deadline changes",
                "actor",id.toString(),"expected_renderer","epicfight_native","precast_ready",precastReady,
                "polls",polls,"first",List.copyOf(first),"last",List.copyOf(tail),
                "first_active_cue",firstActive,"first_draw",firstDraw,"server",NativeSocietyClientProbe.castPresentationEvidence());
    }
}
