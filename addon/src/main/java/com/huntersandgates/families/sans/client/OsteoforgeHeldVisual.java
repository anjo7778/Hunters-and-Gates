package com.huntersandgates.families.sans.client;

import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.OsteoforgeManifestation;
import com.huntersandgates.families.sans.OsteoforgeNativeForms;
import com.huntersandgates.families.sans.OsteoforgeSkillRules;
import com.huntersandgates.families.sans.OsteoforgeWukongCandidate;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Render-only substitution of an authenticated held native item. Neither fake
 * client markers nor old generations select the bone mesh. Unknown paths retain
 * their original renderer; no native capability or item stack is modified. */
public final class OsteoforgeHeldVisual {
    private OsteoforgeHeldVisual(){}
    public static boolean render(LivingEntity actor,ItemStack stack,ItemDisplayContext context,boolean left,
                                 PoseStack pose,MultiBufferSource buffers,int light){
        return render(actor,stack,stack,context,left,pose,buffers,false);
    }
    /** WoM Moonless draws its blade and hand grip through ItemRenderer directly.
     * Authenticate the real equipped weapon for both parts, while retaining each
     * part's native tool/hand joint and authored display transform. */
    public static boolean renderMoonless(LivingEntity actor,ItemStack held,ItemStack part,ItemDisplayContext context,
                                        PoseStack pose,MultiBufferSource buffers,boolean handle){
        if(OsteoforgeManifestation.request(held).filter(r->r.form()==OsteoforgeNativeForms.Form.ECLIPSE).isEmpty())return false;
        return render(actor,held,part,context,context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND,pose,buffers,handle);
    }
    private static boolean render(LivingEntity actor,ItemStack stack,ItemStack visualStack,ItemDisplayContext context,boolean left,
                                  PoseStack pose,MultiBufferSource buffers,boolean handle){
        if(actor==null||actor.isRemoved()||!actor.isAlive()||actor.isInvisible()||!actor.level().isClientSide
                ||stack==null||stack.isEmpty()||!ItemStack.matches(actor.getMainHandItem(),stack)
                ||!heldContext(context))return false;
        var request=OsteoforgeManifestation.request(stack).filter(r->r.owner().equals(actor.getUUID()));
        if(request.isEmpty())return false;
        var req=request.get();
        var sources=actor.level().getEntitiesOfClass(OsteoforgeManifestation.class,actor.getBoundingBox().inflate(6),
                e->!e.isRemoved()&&e.presentsHeld(req));
        if(sources.size()!=1)return false;
        var source=sources.getFirst();
        var palette=SansAppearance.decode(source.heldVisualFrame().getString("palette"));
        if(palette.isEmpty())return false;
        // Preserve the original item's display-space rotation, hand mirror, scale
        // and offset. Epic Fight's ordinary patched hand path supplies its real
        // tool-joint correction matrix before invoking ItemInHandRenderer.
        var model=Minecraft.getInstance().getItemRenderer().getModel(visualStack,actor.level(),actor,actor.getId()+context.ordinal());
        if(model==null)return false;
        var nativeTransform=nativeStaffTransform(stack);
        if(nativeTransform.isEmpty())return false;
        pose.pushPose();
        try{
            // The bone draw replaces ItemInHandRenderer before the provider's
            // ItemRenderer injection. Apply that same live animation transform
            // in its original order, before the item's display-space transform.
            // The native provider owns, expires and validates the per-stack data.
            applyNativeStaffTransform(pose,nativeTransform.get());
            model.getTransforms().getTransform(context).apply(left,pose);
            var transition=source.visualFrame();
            double time=actor.level().getGameTime()-transition.getLong("start");
            boolean morph=transition.getString("phase").equals("morph")
                    &&transition.hasUUID("owner_uuid")&&transition.getUUID("owner_uuid").equals(req.owner())
                    &&transition.getLong("generation")==req.generation()
                    &&transition.getInt("from")==req.form().ordinal()
                    &&transition.getInt("to")==req.form().next().ordinal()
                    &&transition.getInt("duration")==OsteoforgeSkillRules.MORPH
                    &&time>=0&&time<OsteoforgeSkillRules.MORPH;
            if(handle){
                OsteoforgeRenderer.drawMoonlessHandle(pose,buffers,palette.get(),morph?time:-1);
                FamilyRenderAudit.drawn(OsteoforgeSkillRules.ID,"sans","osteoforge_eclipse_handle");
            }else if(morph){
                OsteoforgeRenderer.drawHeldMorph(pose,buffers,req.form().ordinal(),req.form().next().ordinal(),palette.get(),time);
                FamilyRenderAudit.drawn(OsteoforgeSkillRules.ID,"sans","osteoforge_morph");
            }else{
                OsteoforgeRenderer.drawHeld(pose,buffers,req.form().ordinal(),palette.get());
                FamilyRenderAudit.drawn(OsteoforgeSkillRules.ID,"sans","osteoforge_held_"+req.form().name().toLowerCase(java.util.Locale.ROOT));
            }
        }finally{pose.popPose();}
        return true;
    }
    private static Optional<CompoundTag> nativeStaffTransform(ItemStack stack){
        if(!OsteoforgeWukongCandidate.ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())))
            return Optional.of(new CompoundTag());
        try{
            var bridge=Class.forName("com.p1nero.wukong.item.StaffItemState").getMethod("readVisual",ItemStack.class);
            if(bridge.getReturnType()!=CompoundTag.class||!java.lang.reflect.Modifier.isStatic(bridge.getModifiers()))
                return Optional.empty();
            var value=(CompoundTag)bridge.invoke(null,stack);
            if(value==null)return Optional.empty();
            for(String flag:new String[]{"WK_shouldScaleItem","WK_shouldTranslateItem"})
                if(value.contains(flag)&&(!value.contains(flag,Tag.TAG_BYTE)
                        ||(value.getByte(flag)!=0&&value.getByte(flag)!=1)))return Optional.empty();
            if(value.getBoolean("WK_shouldScaleItem")&&!finiteFloats(value,"WK_XScale","WK_YScale","WK_ZScale"))return Optional.empty();
            if(value.getBoolean("WK_shouldTranslateItem")&&!finiteFloats(value,"WK_XTranslation","WK_YTranslation","WK_ZTranslation"))return Optional.empty();
            return Optional.of(value);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){
            // Returning false lets the original renderer handle the item.
            return Optional.empty();
        }
    }
    private static boolean finiteFloats(CompoundTag value,String...keys){
        for(String key:keys)if(!value.contains(key,Tag.TAG_FLOAT)||!Float.isFinite(value.getFloat(key)))return false;
        return true;
    }
    private static void applyNativeStaffTransform(PoseStack pose,CompoundTag value){
        if(value.getBoolean("WK_shouldScaleItem"))
            pose.scale(value.getFloat("WK_XScale"),value.getFloat("WK_YScale"),value.getFloat("WK_ZScale"));
        if(value.getBoolean("WK_shouldTranslateItem"))
            pose.translate(value.getFloat("WK_XTranslation"),value.getFloat("WK_YTranslation"),value.getFloat("WK_ZTranslation"));
    }
    private static boolean heldContext(ItemDisplayContext context){
        return context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                ||context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }
}
