package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.OsteoforgeManifestation;
import com.huntersandgates.families.sans.OsteoforgeWukongCandidate;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Passive, disposable-test observation of the production authenticated bone draw. */
public final class OsteoforgeHeldRenderObservation {
    private record Pending(OsteoforgeManifestation.Request request,ItemStack item,ItemDisplayContext context){}
    private static Pending pending;
    private static Matrix4f before;
    private static CompoundTag nativeValue;
    private static Map<String,Object> transform=Map.of(),last=Map.of();
    private static long frame=-1;
    private OsteoforgeHeldRenderObservation(){}

    public static void begin(LivingEntity actor,ItemStack item,ItemDisplayContext context,boolean handle){
        pending=null;before=null;nativeValue=null;transform=Map.of();
        var player=Minecraft.getInstance().player;
        if(handle||actor!=player||player==null||item!=player.getMainHandItem())return;
        if(context!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND&&context!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND)return;
        OsteoforgeManifestation.request(item).filter(r->r.owner().equals(player.getUUID()))
                .ifPresent(request->pending=new Pending(request,item,context));
    }
    public static void beforeTransform(PoseStack pose,CompoundTag value){
        if(pending==null)return;
        before=new Matrix4f(pose.last().pose());nativeValue=value.copy();
    }
    public static void afterTransform(PoseStack pose,CompoundTag value){
        if(pending==null||before==null||nativeValue==null)return;
        var scale=List.of(value.getBoolean("WK_shouldScaleItem")?value.getFloat("WK_XScale"):1f,
                value.getBoolean("WK_shouldScaleItem")?value.getFloat("WK_YScale"):1f,
                value.getBoolean("WK_shouldScaleItem")?value.getFloat("WK_ZScale"):1f);
        var offset=List.of(value.getBoolean("WK_shouldTranslateItem")?value.getFloat("WK_XTranslation"):0f,
                value.getBoolean("WK_shouldTranslateItem")?value.getFloat("WK_YTranslation"):0f,
                value.getBoolean("WK_shouldTranslateItem")?value.getFloat("WK_ZTranslation"):0f);
        var expected=new Matrix4f(before).scale(scale.get(0),scale.get(1),scale.get(2))
                .translate(offset.get(0),offset.get(1),offset.get(2));
        var after=new Matrix4f(pose.last().pose());
        boolean original=nativeValue.equals(value);
        if(OsteoforgeWukongCandidate.ITEM.equals(BuiltInRegistries.ITEM.getKey(pending.item().getItem()))){
            try{
                original&=value.equals(Class.forName("com.p1nero.wukong.item.StaffItemState")
                        .getMethod("readVisual",ItemStack.class).invoke(null,pending.item()));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){original=false;}
        }else original&=value.isEmpty();
        transform=Map.of("scale_enabled",value.getBoolean("WK_shouldScaleItem"),
                "translation_enabled",value.getBoolean("WK_shouldTranslateItem"),"scale",scale,"translation",offset,
                "before",matrix(before),"after",matrix(after),"expected",matrix(expected),
                "original_visual_matches",original,"order","native scale then translation before display transform");
    }
    public static void end(boolean rendered){
        if(pending==null)return;
        var request=pending.request();
        String component=FamilyRenderAudit.inFrame("sans_osteoforge","osteoforge_morph")?"osteoforge_morph"
                :"osteoforge_held_"+request.form().name().toLowerCase(Locale.ROOT);
        if(rendered&&!transform.isEmpty()&&FamilyRenderAudit.inFrame("sans_osteoforge",component)){
            var player=Minecraft.getInstance().player;var patch=EpicFightCapabilities.getLocalPlayerPatch(player);
            String animation=String.valueOf(patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName());
            frame=FamilyRenderAudit.frame();
            last=Map.of("owner",request.owner().toString(),"source",request.source().toString(),
                    "generation",request.generation(),"context",pending.context().name(),"frame",frame,
                    "renderer","authenticated_bone_mesh","component",component,"native_animation",animation,
                    "transform",transform);
        }
        pending=null;before=null;nativeValue=null;transform=Map.of();
    }
    public static Optional<Map<String,Object>> current(OsteoforgeManifestation.Request request){
        return frame==FamilyRenderAudit.frame()&&request.owner().toString().equals(last.get("owner"))
                &&request.source().toString().equals(last.get("source"))
                &&Objects.equals(request.generation(),last.get("generation"))?Optional.of(last):Optional.empty();
    }
    private static List<Float> matrix(Matrix4f value){
        var list=new ArrayList<Float>(16);for(float n:value.get(new float[16]))list.add(n);return List.copyOf(list);
    }
}
