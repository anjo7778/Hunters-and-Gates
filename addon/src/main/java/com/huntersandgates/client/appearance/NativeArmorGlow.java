package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Native armor model fullbright cutout overlay. The explicit two-pack
 * selection is the cosmetic opt-in; neither rarity nor element is inferred.
 * Render only an existing vanilla UV model and its actual selected base layer.
 */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class NativeArmorGlow {
    public static final String BASE_PACK="file/HG-Equipment-Pilot.zip",GLOW_PACK="file/HG-Equipment-Glow-Pilot.zip";
    private static final int MAX_OVERLAYS=96;
    private static final Map<ResourceLocation,ResourceLocation> MASKS=makeMasks();
    private static final Map<String,Integer> counts=new HashMap<>();
    private static Map<String,Integer> last=Map.of();
    private static int overlays,lit,minimumBlockLight=15;
    private static Receipt receipt=new Receipt(0,0,15,Map.of());
    private static long frame;
    private static int animatedLocalBase,animatedLocalGlow,animatedPoseSignature;
    private static final Map<String,Integer> animatedLocalMasks=new HashMap<>();
    private static boolean activeFrame;
    private NativeArmorGlow(){}
    public record Receipt(long frame,int overlays,int minimumBlockLight,Map<String,Integer> masks){}
    private static Map<ResourceLocation,ResourceLocation> makeMasks(){
        var result=new HashMap<ResourceLocation,ResourceLocation>();
        for(String material:new String[]{"iron","diamond","netherite"})for(int layer=1;layer<=2;layer++){
            String file=material+"_layer_"+layer+".png";
            result.put(ResourceLocation.withDefaultNamespace("textures/models/armor/"+file),
                    ResourceLocation.fromNamespaceAndPath("huntersgates","textures/appearance/equipment/pilot/"+file));
        }
        return Map.copyOf(result);
    }
    public static Receipt lastReceipt(){return receipt;}
    /** Current frame's actual local animated armor submissions, independent of vanilla stands. */
    public record AnimatedReceipt(int baseLayers,int glowLayers,int poseSignature,Map<String,Integer> masks){}
    public static AnimatedReceipt animatedReceipt(){
        return new AnimatedReceipt(animatedLocalBase,animatedLocalGlow,animatedPoseSignature,Map.copyOf(animatedLocalMasks));
    }
    public static boolean visiblePose(PoseStack pose){
        if(!activeFrame||pose==null||!NativePortalRenderPass.world())return false;
        var m=pose.last().pose();
        // Epic Fight bakes armor visibility by issuing an offscreen vanilla
        // draw 10,000 blocks away. Never submit cosmetic layers in that pass.
        return m.isFinite()&&Math.abs(m.m30())<=128&&Math.abs(m.m31())<=128&&Math.abs(m.m32())<=128;
    }
    public static void recordAnimatedBase(boolean local,int signature){
        if(local){animatedLocalBase++;animatedPoseSignature=signature;}
    }
    public static void recordAnimatedGlow(ResourceLocation mask,int light,boolean local){
        record(mask,light);
        if(local){animatedLocalGlow++;animatedLocalMasks.merge(mask.toString(),1,Integer::sum);}
    }
    @SubscribeEvent public static void start(RenderFrameEvent.Pre event){
        activeFrame=true;counts.clear();overlays=lit=0;minimumBlockLight=15;
        animatedLocalBase=animatedLocalGlow=animatedPoseSignature=0;animatedLocalMasks.clear();
    }
    @SubscribeEvent public static void end(RenderFrameEvent.Post event){
        if(!activeFrame)return;
        activeFrame=false;last=Map.copyOf(counts);
        receipt=new Receipt(++frame,lit,minimumBlockLight,last);
    }
    /** Shared bounded resource ownership check, used by both native armor renderers. */
    public static ResourceLocation claimMask(PoseStack pose,ResourceLocation base){
        if(!visiblePose(pose)||overlays>=MAX_OVERLAYS)return null;
        var mask=MASKS.get(base);
        if(mask==null||ClientVisualSettings.quality()==VisualQuality.LOW)return null;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return null;
        var manager=mc.getResourceManager();
        // Fail closed if another pack replaces either the authored base UV
        // sheet or its matching mask. No file IO, texture scan or entity lookup.
        if(!manager.getResource(base).map(r->BASE_PACK.equals(r.sourcePackId())).orElse(false)
                ||!manager.getResource(mask).map(r->GLOW_PACK.equals(r.sourcePackId())).orElse(false))return null;
        overlays++;
        return mask;
    }
    public static void afterNativeLayer(Model model,PoseStack pose,MultiBufferSource buffers,
                                        int baseLight,ResourceLocation base){
        var mask=claimMask(pose,base);
        if(mask==null)return;
        // Match the native armor depth/layering and binary alpha. Fullbright
        // lightmap coordinates affect only the selected engraved mask; the
        // existing ordinary-light material, trim and glint draws stay native.
        model.renderToBuffer(pose,buffers.getBuffer(RenderType.armorCutoutNoCull(mask)),
                LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0xFFFFFFFF);
        record(mask,baseLight);
    }
    private static void record(ResourceLocation mask,int baseLight){
        lit++;
        counts.merge(mask.toString(),1,Integer::sum);
        minimumBlockLight=Math.min(minimumBlockLight,LightTexture.block(baseLight));
    }
}
