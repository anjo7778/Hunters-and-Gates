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
        // Match the original renderStatic overload, whose mirror argument is
        // false; the native renderer already chose the part's display context.
        return render(actor,held,part,context,false,pose,buffers,handle);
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
            // NeoForge's separate-transform models (including the original WoM
            // weapons) select their real perspective through this hook; their
            // getTransforms() value is deliberately NO_TRANSFORMS.
            model.applyTransform(context,pose,left);
            applyHeldModelSpace(pose,visualStack);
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
    /** Author the bone skin in the original item's model coordinates. The
     * pinned JinGuBang Geo model has visible Y bounds -16.66320125..8.06320125;
     * its 0.16 display scale is intended for that model, not a block-sized
     * procedural shaft. Keep every original joint, charge and display transform
     * intact, including poses that deliberately hide the native item.
     * Calibration sources are the reviewed jingubang.geo.json and WoM's
     * agony.obj, staff.obj, moonless_blade.obj and moonless_handle.obj. Only the
     * skin's model coordinates change; no parent pose is measured or normalized. */
    private static void applyHeldModelSpace(PoseStack pose,ItemStack visualStack){
        var item=BuiltInRegistries.ITEM.getKey(visualStack.getItem());
        if(OsteoforgeWukongCandidate.ITEM.equals(item)){
            // Map the authored -.8..+.83 shaft onto the visible native bounds.
            // The Y offset includes GeoItemRenderer's net +.01 model translation;
            // the original hand grip lies at y=.09179847 on the unmarked shaft.
            pose.translate(-.010971875,-4.51754358129,-.00006125);
            pose.scale(3.78461907f,15.16957208589f,3.78461907f);
            return;
        }
        switch(item.toString()){
            case "wom:agony" -> {
                // WoM OBJ vertices retain ItemRenderer's original centering.
                // The native Agony tip points down model -Z, not procedural +Y.
                pose.translate(-.5,-.5,-.5);
                pose.translate(-.0006205,.0007945,.07113672549);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
                pose.scale(1,2.67670784314f,1);
            }
            case "wom:netherite_staff" -> {
                pose.translate(-.5,-.5,-.5);
                pose.translate(.00048,.0000005,.04378234969);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
                pose.scale(1,2.97592331288f,1);
            }
            case "wom:moonless" -> {
                // Keep the native blade/tool joint; only map the authored curved
                // skin into the original thin-X, curved-YZ OBJ coordinates.
                pose.translate(-.5,-.5,-.5);
                pose.translate(.0002265,.37121221188,.09296739409);
                pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90));
                pose.scale(.45704107826f,1.50185526484f,.21967844311f);
            }
            case "wom:moonless_handle" -> {
                // This part keeps WoM's independent hand joint and grip offset.
                pose.translate(-.5,-.5,-.5);
                pose.translate(0,-.000499,-.07554392135);
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
                pose.scale(2.14334615385f,1.93748539326f,1.59214666667f);
            }
            default -> { /* No guessed calibration for another native model. */ }
        }
    }
    private static boolean heldContext(ItemDisplayContext context){
        return context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                ||context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }
}
