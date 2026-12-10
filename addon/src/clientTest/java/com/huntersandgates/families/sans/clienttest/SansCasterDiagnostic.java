package com.huntersandgates.families.sans.clienttest;

import com.google.gson.Gson;
import com.huntersandgates.families.sans.SansCastMotions;
import com.huntersandgates.families.sans.client.SansCastClient;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Isolated diagnostic branch only: bounded native state reads, no gameplay writes. */
public final class SansCasterDiagnostic {
    private static final Gson JSON=new Gson();
    private static volatile UUID actor;
    private static volatile String source;
    private static boolean installed;
    private static int serverTicks,clientFrames;
    private static long previousFrame=-1;
    private SansCasterDiagnostic(){}
    public static void begin(ServerPlayer player,String ability){
        if(!installed){NeoForge.EVENT_BUS.addListener(SansCasterDiagnostic::tick);installed=true;}
        actor=player.getUUID();source=ability;serverTicks=0;clientFrames=0;previousFrame=-1;
        log("server_begin",state(player));
    }
    private static Map<String,Object> state(LivingEntity player){
        var row=new LinkedHashMap<String,Object>();
        row.put("source",source);row.put("native_tick",player.level().getGameTime());row.put("entity_tick",player.tickCount);
        row.put("busy",SansCastMotions.busy(player));row.put("swinging",player.swinging);
        row.put("hurt_time",player.hurtTime);row.put("using_item",player.isUsingItem());
        var patch=EpicFightCapabilities.getEntityPatch(player,PlayerPatch.class);
        if(patch!=null){var s=patch.getEntityState();row.put("vanilla_mode",patch.isVanillaMode());
            row.put("attacking",s.attacking());row.put("inaction",s.inaction());row.put("hurt",s.hurt());
            row.put("knock_down",s.knockDown());row.put("can_use_skill",s.canUseSkill());
            row.put("stunned",patch.isStunned());row.put("holding",patch.isHoldingAny());}
        return row;
    }
    private static void tick(ServerTickEvent.Post event){
        if(actor==null||serverTicks>=400)return;
        var player=event.getServer().getPlayerList().getPlayer(actor);if(player==null)return;
        int n=++serverTicks;if(n>80&&n%10!=0)return;
        var row=state(player);row.put("sample",n);
        var cue=SansCastMotions.cue(player).orElse(null);row.put("cue_present",cue!=null);
        if(cue!=null){row.put("cue_generation",cue.generation());row.put("cue_source",cue.source());
            row.put("cue_until",cue.until());row.put("native_playback",cue.nativePlayback());}
        log("server_tick",row);
    }
    public static void frame(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||clientFrames>=600)return;
        var player=Minecraft.getInstance().player;if(player==null||!player.getUUID().equals(actor))return;
        long frame=SansCastClient.frame();if(frame==previousFrame)return;previousFrame=frame;
        int n=++clientFrames;if(n>120&&n%10!=0)return;
        var row=state(player);row.put("sample",n);row.put("frame",frame);row.put("active",SansCastClient.active(player));
        var draw=SansCastClient.lastDraw(actor).orElse(null);row.put("draw_present",draw!=null);
        if(draw!=null){row.put("draw_generation",draw.generation());row.put("draw_source",draw.source());
            row.put("draw_frame",draw.frame());row.put("draw_elapsed",draw.elapsed());row.put("draw_renderer",draw.renderer());}
        var motion=SansCastClient.motion(actor).orElse(null);
        if(motion!=null){row.put("motion_generation",motion.generation());row.put("motion_frames",motion.frames());
            row.put("hand_change",motion.maximumHandChange());row.put("root_change",motion.maximumRootChange());row.put("thigh_change",motion.maximumThighChange());}
        log("client_frame",row);
    }
    private static void log(String phase,Map<String,Object> row){row.put("phase",phase);LogUtils.getLogger().info("HG_PASSIVE_CASTER_DIAGNOSTIC {}",JSON.toJson(row));}
}
