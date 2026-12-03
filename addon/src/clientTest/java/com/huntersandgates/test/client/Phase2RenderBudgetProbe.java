package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.huntersandgates.appearance.BodyShape;
import com.huntersandgates.client.appearance.EpicBodyContour;
import com.huntersandgates.client.appearance.LocalAvatarSkins;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Actual native mesh draws for an over-budget original synthetic UV texture.
 * No mesh, mask, pose, preparation outcome or render counter is injected.
 */
final class Phase2RenderBudgetProbe {
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static final EnumMap<EquipmentSlot,ItemStack> armor=new EnumMap<>(EquipmentSlot.class);
    private static final List<EquipmentSlot> ARMOR=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
    private static EpicBodyContour.Audit before,frameBefore,firstFallback;
    private static CameraType originalCamera;
    private static BodyShape originalShape;
    private static String stage;
    private static int observedFrames;
    private Phase2RenderBudgetProbe(){}

    static void equipUnarmored(ServerPlayer player){
        if(!armor.isEmpty())throw new IllegalStateException("Render-budget equipment already saved");
        for(var slot:ARMOR){armor.put(slot,player.getItemBySlot(slot).copy());player.setItemSlot(slot,ItemStack.EMPTY);}
    }
    static boolean unarmored(Minecraft mc){
        return mc.player!=null&&ARMOR.stream().allMatch(s->mc.player.getItemBySlot(s).isEmpty());
    }
    static void restoreEquipment(ServerPlayer player){armor.forEach(player::setItemSlot);armor.clear();}

    static void installDetailed(Minecraft mc,Path output){
        if(!unarmored(mc))throw new IllegalStateException("Wait for actual unarmored client before the render-budget fixture");
        originalShape=LocalAvatarSkins.shape();originalCamera=mc.options.getCameraType();
        before=EpicBodyContour.audit();
        try{
            Path directory=output.getParent().resolve("phase2-render-budget-fixtures");Files.createDirectories(directory);
            Path file=directory.resolve("synthetic-detailed-1024.png");
            try(var image=new NativeImage(1024,1024,true)){
                for(int y=0;y<1024;y++)for(int x=0;x<1024;x++)
                    image.setPixelRGBA(x,y,((x/4+y/4)&1)==0?0xffbc7040:0x00000000);
                // Required base face/torso are opaque; only synthetic overlay
                // detail triggers the budget, not malformed image data.
                image.fillRect(8*16,8*16,8*16,8*16,0xff70b0e0);
                image.fillRect(20*16,20*16,8*16,12*16,0xff70b0e0);
                image.writeToFile(file);
            }
            LocalAvatarSkins.importSkin(mc,file,PlayerSkin.Model.SLIM);
            LocalAvatarSkins.changeShape(mc,originalShape.enabled(true).layers(true));
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            Phase2AppearanceProbe.nativeMode(mc);
            stage="fallback";observedFrames=0;
            report.put("fixture","original 1024 PNG with four-texel alternating alpha cells; native ALEX mesh");
        }catch(Exception ex){throw new IllegalStateException("Native render-budget fixture import",ex);}
    }
    static boolean cachedFallback(){return report.containsKey("cached");}
    static void hideFlatLayers(Minecraft mc){
        if(!cachedFallback())throw new IllegalStateException("Render-budget fallback has not been observed");
        before=EpicBodyContour.audit();
        try{LocalAvatarSkins.changeShape(mc,LocalAvatarSkins.shape().enabled(false).layers(false));}
        catch(Exception ex){throw new IllegalStateException("Independent layer visibility",ex);}
        Phase2AppearanceProbe.explorationMode(mc);
        stage="hidden_layers";observedFrames=0;
    }
    static boolean layersHidden(){return report.containsKey("hidden_layers");}
    static void restoreProject(Minecraft mc,Path output){
        if(!layersHidden())throw new IllegalStateException("Independent layer rendering has not been observed");
        before=EpicBodyContour.audit();
        Phase2AppearanceProbe.installProject(mc,output);
        if(!LocalAvatarSkins.shape().equals(originalShape))throw new IllegalStateException("Original body settings changed during render-budget fixture");
        mc.options.setCameraType(originalCamera);
        stage="recovered";observedFrames=0;
    }
    static boolean recovered(){return report.containsKey("recovered");}
    static void frameStart(){if(stage!=null)frameBefore=EpicBodyContour.audit();}
    static void frame(Minecraft mc,Path output){
        if(stage==null||frameBefore==null||mc.player==null||mc.screen!=null)return;
        var now=EpicBodyContour.audit();
        long draws=now.draws()-frameBefore.draws(),torso=now.torsoDraws()-frameBefore.torsoDraws();
        if(draws<=0)return;
        if(now.failedPreparations()!=before.failedPreparations())throw new IllegalStateException("Native appearance preparation failed");
        switch(stage){
            case "fallback" -> {
                if(torso<=0||now.wallFallbacks()<=before.wallFallbacks())return;
                require(now.preparations()==before.preparations()+1&&now.wallFallbacks()==before.wallFallbacks()+1,
                        "Detailed native skin prepared more than once");
                require(now.lastEdgeTriangles()==0&&now.lastOuterVertices()>0&&now.lastVertices()>0,
                        "Budget fallback did not retain the shaped body and textured outer surfaces");
                firstFallback=now;
                capture(mc,output,"fallback",now,draws,torso,1);
                stage="cached";observedFrames=0;
            }
            case "cached" -> {
                require(now.preparations()==firstFallback.preparations()&&now.wallFallbacks()==firstFallback.wallFallbacks(),
                        "Over-budget connected walls were retried on a later rendered frame");
                require(now.lastEdgeTriangles()==0,"Connected walls appeared in a budget fallback");
                if(torso<=0)return;
                if(++observedFrames>=30){capture(mc,output,"cached",now,draws,torso,observedFrames);stage=null;}
            }
            case "hidden_layers" -> {
                var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
                if(patch==null||!patch.isVanillaMode()||!patch.overrideRender())return;
                require(!LocalAvatarSkins.shape().enabled()&&!LocalAvatarSkins.shape().layers(),"Layer fixture settings changed");
                require(now.torsoDraws()==before.torsoDraws()&&now.lastOuterVertices()==0&&now.lastEdgeTriangles()==0,
                        "Contour-off layer hiding submitted shaped or outer-layer geometry");
                if(now.layersHiddenDraws()<=before.layersHiddenDraws())return;
                if(++observedFrames>=5){capture(mc,output,"hidden_layers",now,draws,torso,observedFrames);stage=null;}
            }
            case "recovered" -> {
                require(now.wallFallbacks()==before.wallFallbacks(),"Ordinary skin retained the earlier budget fallback");
                if(torso<=0||now.jacketEdgeDraws()<=before.jacketEdgeDraws()||now.lastEdgeTriangles()<=0)return;
                if(++observedFrames>=5){capture(mc,output,"recovered",now,draws,torso,observedFrames);stage=null;}
            }
            default -> throw new IllegalStateException("Unknown native render-budget stage");
        }
    }
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private static void capture(Minecraft mc,Path output,String name,EpicBodyContour.Audit after,long draws,long torso,int frames){
        try{
            Path file=output.resolve("phase2_render_budget_"+name+".png");
            try(var screenshot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){screenshot.writeToFile(file);}
            var row=new LinkedHashMap<String,Object>();
            row.put("before",new Gson().toJsonTree(before));row.put("after",new Gson().toJsonTree(after));
            row.put("native_draws_this_frame",draws);row.put("native_torso_draws_this_frame",torso);
            row.put("observed_frames",frames);row.put("camera",mc.options.getCameraType().name());
            row.put("resolution",LocalAvatarSkins.size());row.put("model",LocalAvatarSkins.model()==PlayerSkin.Model.SLIM?"slim":"classic");
            row.put("shape",new Gson().toJsonTree(LocalAvatarSkins.shape()));
            var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
            row.put("native_override",patch!=null&&patch.overrideRender());row.put("exploration_mode",patch!=null&&patch.isVanillaMode());
            row.put("file",file.getFileName().toString());
            row.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            report.put(name,row);
        }catch(Exception ex){throw new IllegalStateException("Render-budget framebuffer capture",ex);}
    }
    static Map<String,Object> evidence(){return Map.copyOf(report);}
}
