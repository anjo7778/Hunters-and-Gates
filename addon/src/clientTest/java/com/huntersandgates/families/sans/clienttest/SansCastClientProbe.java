package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.client.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;
import net.minecraft.client.Minecraft;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Real native input, model draw matrices, framebuffer captures and source-owned expiry. */
public final class SansCastClientProbe implements FamilyClientProbe {
    // Use non-legacy gallery entries so every native gesture is actually exercised.
    private static final Set<String> SKILLS=Set.of("sans_twin_blasters","sans_bone_spikes","sans_blue_soul","sans_soul_slam");
    private static final class Sample {volatile boolean wasVanilla,captured;long previous;SansCastClient.Draw draw;}
    private final Map<String,Sample> samples=new HashMap<>();
    private final ColossusMenuClientProbe menu=new ColossusMenuClientProbe();
    private final SansPlayableClientProbe techniques=new SansPlayableClientProbe();
    private final SansRefinementClientProbe refinements=new SansRefinementClientProbe();
    private final OsteoforgeCycleClientProbe osteoforge=new OsteoforgeCycleClientProbe();
    private final MonarchJudgmentClientProbe monarch=new MonarchJudgmentClientProbe();
    /** Run after all ordinary gallery firing captures, before later performance fixtures. */
    public static void planEyeAcceptance(Host host){SansEyeClientProbe.plan(host);}
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return monarch.supports(ability)||SKILLS.contains(ability.id())||ColossusSkillRules.ID.equals(ability.id())||OsteoforgeSkillRules.ID.equals(ability.id())||techniques.supports(ability)||refinements.supports(ability);}
    @Override public boolean runAfterOriginalGameplay(PowerCatalog.Ability ability){
        // Finish the original caster's assertions before the host releases its
        // unique job claim for Constellation's independent remote caster.
        return ability.id().equals("sans_gaster_constellation")
                ||refinements.supports(ability)&&refinements.runAfterOriginalGameplay(ability);
    }
    @Override public void beforeNativeInput(Host host,PowerCatalog.Ability ability){
        if(techniques.supports(ability))techniques.beforeNativeInput(host,ability);
    }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability){
        if(monarch.supports(ability)){monarch.beforeCast(host,ability);return;}
        if(refinements.supports(ability)){refinements.beforeCast(host,ability);return;}
        if(techniques.supports(ability)){techniques.beforeCast(host,ability);return;}
        if(OsteoforgeSkillRules.ID.equals(ability.id())){osteoforge.beforeCast(host);return;}
        if(ColossusSkillRules.ID.equals(ability.id())){menu.beforeCast(host);return;}
        var sample=new Sample();samples.put(ability.id(),sample);boolean nativeRig=!ability.id().equals("sans_blue_soul");
        host.serverAction("prepare native caster render mode "+ability.id(),player->{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);sample.wasVanilla=patch.isVanillaMode();
            if(nativeRig)patch.toEpicFightMode(true);else patch.toVanillaMode(true);
        });
        host.await("native caster mode synchronized "+ability.id(),()->{
            var player=Minecraft.getInstance().player;if(player==null)return false;
            var patch=EpicFightCapabilities.getEntityPatch(player,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
            return patch!=null&&patch.isVanillaMode()!=nativeRig;
        });
        host.action("retain prior caster receipt "+ability.id(),()->sample.previous=SansCastClient.lastDraw(Minecraft.getInstance().player.getUUID()).map(SansCastClient.Draw::generation).orElse(0L));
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
        if(ColossusSkillRules.ID.equals(ability.id())){
            host.serverAwait("real paid Colossus body exists",p->p.serverLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                    b->b.isAlive()&&b.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString())).size()==1);
            host.await("actual dragon geometry drawn",()->com.huntersandgates.client.FamilyRenderAudit.saw(ability.id()));
            host.action("assert production Colossus renderer",()->host.check(
                    com.huntersandgates.client.FamilyRenderAudit.snapshot().getOrDefault(ability.id(),Set.of()).contains("sans:colossus_body"),
                    "Actual original skeletal dragon was drawn by its production renderer"));
            menu.plan(host);
            return;
        }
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
        host.serverAction("restore prior native caster mode "+ability.id(),player->{var patch=EpicFightCapabilities.getServerPlayerPatch(player);if(sample.wasVanilla)patch.toVanillaMode(true);else patch.toEpicFightMode(true);});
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
