package com.huntersandgates.mixin.client;

import com.huntersandgates.client.appearance.NativeArmorGlow;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.layer.WearableItemLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Optional exact native Epic Fight 1.21.1 skinned armor draw. Reuses the
 * already posed mesh, armature and native visible parts. No bone mutation,
 * custom model replacement, animation changes or extra entity render.
 */
@Pseudo
@Mixin(targets="yesman.epicfight.client.renderer.patched.layer.WearableItemLayer",remap=false)
public abstract class EpicFightArmorGlowMixin {
    @Unique private static final Map<SkinnedMesh,ResourceLocation> huntersgates$reviewed=new WeakHashMap<>();
    @Unique private SkinnedMesh huntersgates$previous, huntersgates$approved;
    @Unique private ResourceLocation huntersgates$expectedBase;
    @Unique private boolean huntersgates$local;

    @Unique private static ResourceLocation huntersgates$base(ArmorItem item,EquipmentSlot slot){
        var id=BuiltInRegistries.ITEM.getKey(item);
        if(!"minecraft".equals(id.getNamespace())||item.getEquipmentSlot()!=slot)return null;
        String suffix=switch(slot){
            case HEAD->"helmet";case CHEST->"chestplate";case LEGS->"leggings";case FEET->"boots";default->"";
        };
        if(suffix.isEmpty())return null;
        for(String material:java.util.List.of("iron","diamond","netherite")){
            if(id.getPath().equals(material+"_"+suffix))
                return ResourceLocation.withDefaultNamespace("textures/models/armor/"+material+"_layer_"+(slot==EquipmentSlot.LEGS?2:1)+".png");
        }
        return null;
    }
    @Unique private void huntersgates$clear(){
        huntersgates$previous=null;huntersgates$approved=null;huntersgates$expectedBase=null;huntersgates$local=false;
    }

    @Inject(method="getArmorModel",at=@At("HEAD"),remap=false,require=0)
    private void huntersgates$beforeModel(HumanoidArmorLayer<?,?,?> layer,HumanoidModel<?> vanilla,
            Model actual,LivingEntity wearer,ArmorItem armor,ItemStack stack,EquipmentSlot slot,
            CallbackInfoReturnable<SkinnedMesh> ci){
        huntersgates$clear();
        huntersgates$previous=WearableItemLayer.getCachedModel(armor);
    }
    @Inject(method="getArmorModel",at=@At("RETURN"),remap=false,require=0)
    private void huntersgates$afterModel(HumanoidArmorLayer<?,?,?> layer,HumanoidModel<?> vanilla,
            Model actual,LivingEntity wearer,ArmorItem armor,ItemStack stack,EquipmentSlot slot,
            CallbackInfoReturnable<SkinnedMesh> ci){
        var previous=huntersgates$previous;
        huntersgates$clear();
        var mc=Minecraft.getInstance();
        var mesh=ci.getReturnValue();
        var expected=huntersgates$base(armor,slot);
        if(mesh==null||expected==null||actual!=vanilla||stack.getItem()!=armor
                ||wearer==null||mc.level==null||mc.player==null||wearer.level()!=mc.level
                ||wearer.isRemoved()||!wearer.isAlive()||wearer.isInvisibleTo(mc.player))return;
        var id=BuiltInRegistries.ITEM.getKey(armor);
        var custom=ResourceLocation.withDefaultNamespace("animmodels/armor/"+id.getPath()+".json");
        if(mc.getResourceManager().getResource(custom).isPresent())return;
        // Only a mesh observed being baked by the native vanilla model path
        // is approved. An unknown preexisting cache or custom replacement
        // fails closed; weak keys do not retain meshes across reloads.
        if(mesh!=previous){
            if(huntersgates$reviewed.size()>=64)huntersgates$reviewed.clear();
            huntersgates$reviewed.put(mesh,id);
        }
        if(!id.equals(huntersgates$reviewed.get(mesh))||WearableItemLayer.getCachedModel(armor)!=mesh)return;
        huntersgates$approved=mesh;huntersgates$expectedBase=expected;huntersgates$local=wearer==mc.player;
    }

    @Inject(method="renderArmor",at=@At("TAIL"),remap=false,require=0)
    private void huntersgates$afterDraw(PoseStack pose,MultiBufferSource buffers,int light,SkinnedMesh mesh,
            Armature armature,float r,float g,float b,ResourceLocation texture,OpenMatrix4f[] poses,CallbackInfo ci){
        var expected=huntersgates$expectedBase;
        boolean local=huntersgates$local;
        boolean approved=mesh==huntersgates$approved&&mesh!=null&&texture.equals(expected);
        huntersgates$clear();
        if(!approved||armature==null||poses==null||poses.length==0||poses.length>256
                ||poses.length!=armature.getJointNumber()||!NativeArmorGlow.visiblePose(pose))return;
        int signature=1;
        for(var m:poses){
            if(m==null||!Float.isFinite(m.m00)||!Float.isFinite(m.m01)||!Float.isFinite(m.m02)
                    ||!Float.isFinite(m.m10)||!Float.isFinite(m.m11)||!Float.isFinite(m.m12)
                    ||!Float.isFinite(m.m20)||!Float.isFinite(m.m21)||!Float.isFinite(m.m22)
                    ||!Float.isFinite(m.m30)||!Float.isFinite(m.m31)||!Float.isFinite(m.m32))return;
            if(local){
                signature=31*signature+Math.round(m.m00*4096);
                signature=31*signature+Math.round(m.m01*4096);
                signature=31*signature+Math.round(m.m12*4096);
                signature=31*signature+Math.round(m.m20*4096);
                signature=31*signature+Math.round(m.m31*4096);
            }
        }
        NativeArmorGlow.recordAnimatedBase(local,signature);
        var mask=NativeArmorGlow.claimMask(pose,texture);
        if(mask==null)return;
        // Same native skinning API/render type and pose as the preceding
        // material draw, with only the authored fullbright cutout changed.
        mesh.draw(pose,buffers,RenderType.armorCutoutNoCull(mask),LightTexture.FULL_BRIGHT,
                1f,1f,1f,1f,OverlayTexture.NO_OVERLAY,armature,poses);
        NativeArmorGlow.recordAnimatedGlow(mask,light,local);
    }

    @Inject(method="renderLayer(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I[Lyesman/epicfight/api/utils/math/OpenMatrix4f;FFFF)V",
            at=@At("RETURN"),remap=false,require=0)
    private void huntersgates$clearAfterLayer(LivingEntityPatch<?> patch,LivingEntity wearer,
            HumanoidArmorLayer<?,?,?> layer,PoseStack pose,MultiBufferSource buffers,int light,
            OpenMatrix4f[] poses,float bob,float yaw,float pitch,float partial,CallbackInfo ci){
        huntersgates$clear();
    }
}
