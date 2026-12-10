package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.client.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Real native input, model draw matrices, framebuffer captures and source-owned expiry. */
public final class SansCastClientProbe implements FamilyClientProbe {
    // Use non-legacy gallery entries so every native gesture is actually exercised.
    private static final Set<String> SKILLS=Set.of("sans_twin_blasters","sans_bone_spikes","sans_blue_soul","sans_soul_slam");
    private static final int MAX_DIAGNOSTIC_FRAMES=16,MAX_POST_READY_SERVER_READS=16;
    private record Readiness(boolean ready,Map<String,Object> state){}
    private static final class Sample {
        final String source;final boolean nativeRig;
        volatile boolean wasVanilla,captured,finished;volatile MinecraftServer server;volatile ServerPlayer owner;
        volatile UUID ownerId;
        long previous,lastRequestedClientTick=Long.MIN_VALUE,lastFrame=-1;SansCastClient.Draw draw;
        boolean ready,armed;int readinessPolls,postReadyReads,observedFrames;
        volatile CompletableFuture<Readiness> pending;
        Readiness serverReadiness;
        Map<String,Object> firstReadiness=Map.of(),latestReadiness=Map.of(),firstBusyReadiness=Map.of();
        Map<String,Object> latestFrame=Map.of(),firstActiveFrame=Map.of(),firstSourceDraw=Map.of(),firstServerCue=Map.of();
        final List<Map<String,Object>> firstFrames=new ArrayList<>();
        Sample(String source,boolean nativeRig){this.source=source;this.nativeRig=nativeRig;}
    }
    private static volatile Sample current;
    private static boolean observing;
    private final Map<String,Sample> samples=new HashMap<>();
    private final SansPlayableClientProbe techniques=new SansPlayableClientProbe();
    private final SansRefinementClientProbe refinements=new SansRefinementClientProbe();
    private final OsteoforgeCycleClientProbe osteoforge=new OsteoforgeCycleClientProbe();
    private final MonarchJudgmentClientProbe monarch=new MonarchJudgmentClientProbe();
    /** Run after all ordinary gallery firing captures, before later performance fixtures. */
    public static void planEyeAcceptance(Host host){SansEyeClientProbe.plan(host);}
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return monarch.supports(ability)||SKILLS.contains(ability.id())||OsteoforgeSkillRules.ID.equals(ability.id())||techniques.supports(ability)||refinements.supports(ability);}
    @Override public boolean runAfterOriginalGameplay(PowerCatalog.Ability ability){
        return refinements.supports(ability)&&refinements.runAfterOriginalGameplay(ability);
    }
    @Override public void beforeNativeInput(Host host,PowerCatalog.Ability ability){
        if(techniques.supports(ability))techniques.beforeNativeInput(host,ability);
    }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability){
        if(monarch.supports(ability)){monarch.beforeCast(host,ability);return;}
        if(refinements.supports(ability)){refinements.beforeCast(host,ability);return;}
        if(techniques.supports(ability)){techniques.beforeCast(host,ability);return;}
        if(OsteoforgeSkillRules.ID.equals(ability.id())){osteoforge.beforeCast(host);return;}
        boolean nativeRig=!ability.id().equals("sans_blue_soul");var sample=new Sample(ability.id(),nativeRig);samples.put(ability.id(),sample);
        if(!observing){NeoForge.EVENT_BUS.addListener(SansCastClientProbe::observeFrame);observing=true;}
        host.serverAction("prepare native caster render mode "+ability.id(),player->{
            sample.server=player.server;sample.owner=player;sample.ownerId=player.getUUID();current=sample;
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);sample.wasVanilla=patch.isVanillaMode();
            if(nativeRig)patch.toEpicFightMode(true);else patch.toVanillaMode(true);
        });
        // The gallery's native-action check ran before this mode switch. Both
        // original cue boundaries refuse busy actors, so observe their genuine
        // post-switch readiness inside this same bounded wait, before input.
        host.await("native caster mode synchronized "+ability.id(),()->modeReady(sample));
        host.action("retain prior caster receipt "+ability.id(),()->{
            sample.previous=SansCastClient.lastDraw(Minecraft.getInstance().player.getUUID()).map(SansCastClient.Draw::generation).orElse(0L);sample.armed=true;
        });
        host.armCasterFrameCapture("probe_"+ability.id()+"_original_caster",ability.id(),()->{
            var player=Minecraft.getInstance().player;if(player==null)return false;
            var draw=SansCastClient.lastDraw(player.getUUID()).orElse(null);
            return draw!=null&&draw.generation()>sample.previous&&draw.source().equals(ability.id())&&draw.frame()==SansCastClient.frame()
                    &&draw.elapsed()>=draw.gesture().durationTicks()*.4&&Math.abs(draw.armX())>.1&&draw.otherPartsUntouched()
                    &&draw.renderer().equals(nativeRig?"epicfight_native":"native_humanoid")
                    // Readback and PNG encoding can consume the remainder of this
                    // short cue. Prove motion in real rendered frames before that
                    // synchronous work, rather than relying on a later frame.
                    &&motionReady(draw,player.getUUID());
        },()->{
            sample.draw=SansCastClient.lastDraw(Minecraft.getInstance().player.getUUID()).orElseThrow();sample.captured=true;
            var details=new LinkedHashMap<>(details(sample.draw,"player"));
            details.put("motion",motionDetails(SansCastClient.motion(Minecraft.getInstance().player.getUUID()).orElseThrow()));
            return details;
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability){
        if(monarch.supports(ability)){monarch.plan(host,ability);return;}
        if(refinements.supports(ability)){refinements.plan(host,ability);return;}
        if(techniques.supports(ability)){techniques.plan(host,ability);return;}
        if(OsteoforgeSkillRules.ID.equals(ability.id())){osteoforge.plan(host);return;}
        var sample=samples.get(ability.id());
        host.await("actual caster motion framebuffer saved "+ability.id(),()->{
            if(sample.captured)return true;
            var player=Minecraft.getInstance().player;if(player==null)return false;
            var draw=SansCastClient.lastDraw(player.getUUID()).orElse(null);
            if(draw!=null&&draw.generation()>sample.previous&&draw.source().equals(ability.id())&&!SansCastClient.active(player))
                host.check(false,"Original caster cue expired before verified motion capture: "+ability.id()
                        +"; draw_generation="+draw.generation()+"; draw_frame="+draw.frame()+"; current_frame="+SansCastClient.frame()
                        +"; draw_elapsed_ticks="+draw.elapsed()+"; duration_ticks="+draw.gesture().durationTicks()
                        +"; draw_renderer="+draw.renderer()+"; camera="+Minecraft.getInstance().options.getCameraType().name()
                        +"; motion="+SansCastClient.motion(player.getUUID()).orElse(null));
            return false;
        });
        host.action("assert actual caster pose "+ability.id(),()->{
            var draw=sample.draw;host.check(draw!=null&&draw.gesture()==SansCastGesture.forAbility(ability.id())&&draw.source().equals(ability.id()),"Original source-specific caster gesture was actually drawn: "+ability.id());
            host.check(draw.otherPartsUntouched()&&Math.abs(draw.armX())>.1,"Only the authored right-arm gesture moved: "+ability.id());
            if(draw.renderer().equals("epicfight_native"))host.check(draw.hand().length==16&&draw.root().length==16&&draw.thigh().length==16,"Native Epic Fight draw matrices were observed: "+ability.id());
        });
        host.await("finite original caster cue expires "+ability.id(),()->!SansCastClient.active(Minecraft.getInstance().player));
        host.action("assert original motion changes across real drawn frames "+ability.id(),()->{
            var motion=SansCastClient.motion(Minecraft.getInstance().player.getUUID()).orElseThrow();
            host.check(motion.generation()==sample.draw.generation()&&motion.frames()>=2&&motion.maximumHandChange()>.02f,
                    "Original caster motion changed across actual production frames: "+ability.id()+"; "+motion);
            if(sample.draw.renderer().equals("epicfight_native"))host.check(motion.maximumRootChange()<.001f&&motion.maximumThighChange()<.001f,
                    "Original upper-body cue preserves the standing native root/leg pose: "+ability.id()+"; "+motion);
        });
        host.serverAction("restore prior native caster mode "+ability.id(),player->{
            sample.finished=true;
            try{var patch=EpicFightCapabilities.getServerPlayerPatch(player);if(sample.wasVanilla)patch.toVanillaMode(true);else patch.toEpicFightMode(true);}
            finally{sample.server=null;sample.owner=null;sample.pending=null;}
        });
    }
    private static boolean modeReady(Sample sample){
        var player=Minecraft.getInstance().player;var client=readiness(player,sample);
        boolean fresh=pollServer(sample,false);sample.readinessPolls++;
        var row=new LinkedHashMap<String,Object>();row.put("poll",sample.readinessPolls);row.put("client",client.state());
        row.put("server",sample.serverReadiness==null?Map.of():sample.serverReadiness.state());row.put("fresh_server_read",fresh);
        sample.latestReadiness=Map.copyOf(row);if(sample.firstReadiness.isEmpty())sample.firstReadiness=sample.latestReadiness;
        if(sample.firstBusyReadiness.isEmpty()&&(Boolean.TRUE.equals(client.state().get("busy"))
                ||sample.serverReadiness!=null&&Boolean.TRUE.equals(sample.serverReadiness.state().get("busy"))))sample.firstBusyReadiness=sample.latestReadiness;
        sample.ready=fresh&&client.ready()&&sample.serverReadiness!=null&&sample.serverReadiness.ready();return sample.ready;
    }
    /** At most one read is queued on the original integrated server. The ready
     * result must be freshly consumed alongside the current client predicate. */
    private static boolean pollServer(Sample sample,boolean diagnostic){
        var mc=Minecraft.getInstance();var server=sample.server;var originalOwner=sample.owner;var ownerId=sample.ownerId;
        if(sample.finished||mc.player==null||server==null||originalOwner==null||ownerId==null||mc.getSingleplayerServer()!=server)return false;
        boolean fresh=false;
        var pending=sample.pending;
        if(pending!=null&&pending.isDone()){
            sample.serverReadiness=pending.join();if(sample.pending==pending)sample.pending=null;fresh=true;
            var cue=sample.serverReadiness.state().get("cue");
            if(sample.armed&&sample.firstServerCue.isEmpty()&&cue instanceof Map<?,?> data&&sample.source.equals(data.get("source"))
                    &&data.get("generation") instanceof Number generation&&generation.longValue()>sample.previous)sample.firstServerCue=sample.serverReadiness.state();
        }
        if(!sample.finished&&sample.pending==null&&sample.lastRequestedClientTick!=mc.player.tickCount
                &&(!diagnostic||sample.postReadyReads<MAX_POST_READY_SERVER_READS)){
            sample.lastRequestedClientTick=mc.player.tickCount;if(diagnostic)sample.postReadyReads++;
            sample.pending=server.submit(()->{
                var owner=server.getPlayerList().getPlayer(ownerId);
                var observed=readiness(owner,sample);var row=new LinkedHashMap<>(observed.state());
                boolean same=owner==originalOwner;row.put("same_original_owner",same);
                var cue=owner==null?null:SansCastMotions.cue(owner).orElse(null);
                row.put("cue",cue==null?Map.of():Map.of("generation",cue.generation(),"source",cue.source(),"gesture",cue.gesture().name(),
                        "until_tick",cue.until(),"native_playback",cue.nativePlayback()));
                return new Readiness(same&&observed.ready(),Map.copyOf(row));
            });
            if(sample.finished)sample.pending=null;
        }
        return fresh;
    }
    private static Readiness readiness(LivingEntity actor,Sample sample){
        if(actor==null)return new Readiness(false,Map.of("present",false));
        var patch=EpicFightCapabilities.getEntityPatch(actor,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
        boolean busy=SansCastMotions.busy(actor),mode=patch!=null&&patch.isVanillaMode()!=sample.nativeRig;
        var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("owner_uuid",actor.getUUID().toString());row.put("entity_id",actor.getId());
        row.put("world_tick",actor.level().getGameTime());row.put("alive",actor.isAlive());row.put("removed",actor.isRemoved());
        row.put("swinging",actor.swinging);row.put("hurt_ticks",actor.hurtTime);row.put("using_item",actor.isUsingItem());row.put("busy",busy);
        row.put("patch_present",patch!=null);row.put("mode_matches",mode);
        if(patch!=null){var state=patch.getEntityState();row.put("vanilla_mode",patch.isVanillaMode());row.put("stunned",patch.isStunned());
            row.put("attacking",state.attacking());row.put("inaction",state.inaction());row.put("native_hurt",state.hurt());
            row.put("knock_down",state.knockDown());row.put("can_use_skill",state.canUseSkill());row.put("holding",patch.isHoldingAny());}
        return new Readiness(actor.getUUID().equals(sample.ownerId)&&actor.isAlive()&&!actor.isRemoved()&&mode&&!busy,Map.copyOf(row));
    }
    private static void observeFrame(RenderLevelStageEvent event){
        var sample=current;var mc=Minecraft.getInstance();
        if(sample==null||!sample.armed||sample.finished||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES
                ||mc.player==null||!mc.player.getUUID().equals(sample.ownerId)||sample.lastFrame==SansCastClient.frame())return;
        sample.lastFrame=SansCastClient.frame();sample.observedFrames++;pollServer(sample,true);
        var row=new LinkedHashMap<String,Object>();row.put("frame",sample.lastFrame);row.put("client",readiness(mc.player,sample).state());
        row.put("cue_active",SansCastClient.active(mc.player));row.put("patched_rendering",SansEpicFightClient.isPatchedRendering(mc.player));
        row.put("camera",mc.options.getCameraType().name());
        var draw=SansCastClient.lastDraw(sample.ownerId).orElse(null);
        row.put("last_draw",draw==null?Map.of():Map.of("generation",draw.generation(),"source",draw.source(),"gesture",draw.gesture().name(),
                "renderer",draw.renderer(),"frame",draw.frame(),"elapsed_ticks",draw.elapsed(),"arm_x",draw.armX(),"other_parts_untouched",draw.otherPartsUntouched()));
        row.put("motion",SansCastClient.motion(sample.ownerId).map(SansCastClientProbe::motionDetails).orElse(Map.of()));
        sample.latestFrame=Map.copyOf(row);if(sample.firstFrames.size()<MAX_DIAGNOSTIC_FRAMES)sample.firstFrames.add(sample.latestFrame);
        if(sample.firstActiveFrame.isEmpty()&&SansCastClient.active(mc.player))sample.firstActiveFrame=sample.latestFrame;
        if(sample.firstSourceDraw.isEmpty()&&draw!=null&&draw.generation()>sample.previous&&sample.source.equals(draw.source()))sample.firstSourceDraw=sample.latestFrame;
    }
    /** Bounded passive operands, not a substitute for any required motion PNG. */
    public static Map<String,Object> diagnostic(){
        var sample=current;if(sample==null)return Map.of();var out=new LinkedHashMap<String,Object>();
        out.put("source",sample.source);out.put("native_rig",sample.nativeRig);out.put("ready",sample.ready);out.put("captured",sample.captured);out.put("finished",sample.finished);
        out.put("previous_generation",sample.previous);out.put("readiness_polls",sample.readinessPolls);out.put("first_readiness",sample.firstReadiness);
        out.put("latest_readiness",sample.latestReadiness);out.put("first_busy_readiness",sample.firstBusyReadiness);
        out.put("post_ready_server_reads",sample.postReadyReads);out.put("last_server",sample.serverReadiness==null?Map.of():sample.serverReadiness.state());
        out.put("first_server_source_cue",sample.firstServerCue);out.put("observed_frames",sample.observedFrames);out.put("first_frames",List.copyOf(sample.firstFrames));
        out.put("latest_frame",sample.latestFrame);out.put("first_active_frame",sample.firstActiveFrame);out.put("first_source_draw",sample.firstSourceDraw);return Map.copyOf(out);
    }
    private static boolean motionReady(SansCastClient.Draw draw,UUID actor){
        var motion=SansCastClient.motion(actor).orElse(null);
        return motion!=null&&motion.generation()==draw.generation()&&motion.frames()>=2&&motion.maximumHandChange()>.02f
                &&(!draw.renderer().equals("epicfight_native")||motion.maximumRootChange()<.001f&&motion.maximumThighChange()<.001f);
    }
    private static Map<String,Object> motionDetails(SansCastClient.Motion motion){
        return Map.of("generation",motion.generation(),"frames",motion.frames(),"maximum_hand_change",motion.maximumHandChange(),
                "maximum_root_change",motion.maximumRootChange(),"maximum_thigh_change",motion.maximumThighChange());
    }
    public static Map<String,Object> details(SansCastClient.Draw draw,String actor){
        var result=new LinkedHashMap<String,Object>();result.put("actor",actor);result.put("gesture",draw.gesture().name());result.put("renderer",draw.renderer());
        result.put("source",draw.source());result.put("generation",draw.generation());result.put("elapsed_ticks",draw.elapsed());result.put("arm_rotation",List.of(draw.armX(),draw.armY(),draw.armZ()));
        result.put("other_parts_untouched",draw.otherPartsUntouched());result.put("hand_matrix",draw.hand());result.put("root_matrix",draw.root());result.put("right_thigh_matrix",draw.thigh());return result;
    }
}
