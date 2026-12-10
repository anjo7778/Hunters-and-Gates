package com.huntersandgates.client;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.FamilyVisuals;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Mantle forms preserve the real player's Epic Fight skeleton and weapon animations. */
public final class FamilyForms {
    private static final Map<Level,Map<String,Entity>> PREVIEWS=new WeakHashMap<>();
    private FamilyForms() {}
    public static void render(PowerEffectEntity effect,PoseStack pose,MultiBufferSource buffers,double age){
        var theme=FamilyVisuals.get(effect.family());String form=effect.mode().isBlank()?theme.form():effect.mode();
        var actor=effect.actor();float yaw=actor==null?0:actor.getYRot();
        pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if(form.equals("monarch_frost")){
            PowerGeometry.ring(pose,buffers,.72,.12,theme.primary(),.65f,age*.015,Math.PI*2);
            for(int i=0;i<6;i++){
                double a=i*Math.PI/3+age*.012;
                FamilyGeometry.crystal(pose,buffers,new Vec3(Math.cos(a)*.62,1.2+Math.sin(age*.04+i)*.08,Math.sin(a)*.62),.25,theme.secondary(),.7f);
            }
            for(int i=0;i<5;i++){
                double a=(i-2)*.28;
                FamilyGeometry.crystal(pose,buffers,new Vec3(Math.sin(a)*.3,2.05+Math.cos(a)*.12,Math.cos(a)*.2),.16,theme.primary(),.85f);
            }
        }else if(form.equals("monarch_iron")){
            for(int i=0;i<3;i++)PowerGeometry.ring(pose,buffers,.55+i*.035,.45+i*.5,theme.secondary(),.75f,-age*.012,Math.PI*2);
            for(int side:new int[]{-1,1}){
                PowerGeometry.beam(pose,buffers,new Vec3(side*.52,.5,0),new Vec3(side*.52,1.5,0),.09,theme.primary(),.8f);
                FamilyGeometry.crystal(pose,buffers,new Vec3(side*.52,1.45,0),.18,theme.secondary(),.85f);
            }
        }else if(form.equals("monarch_destruction")){
            FamilyWingRenderer.render("dragon",age,pose,buffers);
            FamilyGeometry.crystal(pose,buffers,new Vec3(0,1.25,.32),.24,0xff5a18,.9f);
            for(int side:new int[]{-1,1})FamilyGeometry.crystal(pose,buffers,new Vec3(side*.2,2.03,.04),.25,0xb8200b,.9f);
        }else if(form.equals("monarch_evolution")){
            for(int side:new int[]{-1,1}){
                FamilyGeometry.crystal(pose,buffers,new Vec3(side*.42,1.45,0),.27,theme.primary(),.75f);
                for(int i=0;i<3;i++)PowerGeometry.beam(pose,buffers,new Vec3(side*(.48+i*.07),.7,.06),
                        new Vec3(side*(.49+i*.08),.35,.3),.035,theme.secondary(),.85f);
            }
            PowerGeometry.ring(pose,buffers,.7,.12,theme.primary(),.65f,age*.015,Math.PI*2);
        }else if(form.equals("monarch_judgment")){
            for(int i=0;i<4;i++)PowerGeometry.ring(pose,buffers,.44+i*.025,.5+i*.28,0xe1efff,.55f,Math.PI*.1,Math.PI*1.8);
            PowerGeometry.arc(pose,buffers,new Vec3(-.55,1.55,0),new Vec3(.55,1.55,0),.025,(int)(age/5),.7f);
            FamilyGeometry.crystal(pose,buffers,new Vec3(.13,1.8,.29),.08,0x38cfff,.9f);
        }else if(form.equals("monarch_plague")){
            for(int i=0;i<10;i++){
                double angle=i*Math.PI/5+age*.018;
                FamilyGeometry.sprite(pose,buffers,new Vec3(Math.cos(angle)*.6,.25+(i%5)*.35+Math.sin(age*.06+i)*.08,
                        Math.sin(angle)*.6),theme.glyph(),theme.primary(),.6f,.22f,(float)(angle*40));
            }
            for(int side:new int[]{-1,1})FamilyGeometry.crystal(pose,buffers,new Vec3(side*.46,1.45,0),.25,theme.secondary(),.7f);
        }else if(form.equals("monarch_creation")){
            for(int side:new int[]{-1,1}){
                PowerGeometry.beam(pose,buffers,new Vec3(side*.52,.25,0),new Vec3(side*.52,1.65,0),.07,theme.secondary(),.8f);
                FamilyGeometry.crystal(pose,buffers,new Vec3(side*.52,1.5,0),.22,theme.primary(),.8f);
            }
            for(int i=0;i<3;i++)PowerGeometry.ring(pose,buffers,.61,.45+i*.55,theme.primary(),.7f,age*.012+i,Math.PI*1.6);
        }else if(form.equals("monarch_void")){
            pose.pushPose();pose.translate(0,1.1,0);
            for(int i=0;i<3;i++){
                pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees((float)(age+i*60)));
                pose.mulPose(Axis.XP.rotationDegrees(55+i*35));
                // Lightning geometry is culled. Reverse the same arc's winding
                // so these tilted ribbons remain visible from either side.
                PowerGeometry.ring(pose,buffers,.76+i*.08,0,theme.primary(),.55f,age*.02,Math.PI*1.8);
                PowerGeometry.ring(pose,buffers,.76+i*.08,0,theme.primary(),.55f,age*.02,-Math.PI*1.8);
                pose.popPose();
            }
            pose.popPose();
        }else if(form.equals("monarch_shadow")){
            PowerGeometry.ring(pose,buffers,.8,.06,0x40105f,.75f,age*.01,Math.PI*2);
            for(int i=0;i<8;i++){
                double angle=i*Math.PI/4+age*.01;
                PowerGeometry.beam(pose,buffers,new Vec3(Math.cos(angle)*.62,.1,Math.sin(angle)*.62),
                        new Vec3(Math.cos(angle)*.42,1.1+Math.sin(age*.05+i)*.3,Math.sin(angle)*.42),.055,0x672aab,.5f);
            }
            for(int i=0;i<5;i++)FamilyGeometry.crystal(pose,buffers,new Vec3((i-2)*.12,2.05,.15),.13,0x9c4ae0,.85f);
        }else if(form.equals("beast")){
            var models=PREVIEWS.computeIfAbsent(effect.level(),k->new HashMap<>());
            Entity image=models.computeIfAbsent(form,key->key.equals("dragon")?EntityType.ENDER_DRAGON.create(effect.level()):EntityType.WOLF.create(effect.level()));
            if(image!=null){
                image.tickCount=(int)age;image.setYRot(yaw);image.yRotO=yaw;
                if(image instanceof EnderDragon dragon){dragon.oFlapTime=(float)(age-1)*.08f;dragon.flapTime=(float)age*.08f;}
                pose.pushPose();float scale=form.equals("dragon")?.14f:1.8f;pose.translate(0,form.equals("dragon")?1.15:0,0);pose.scale(scale,scale,scale);
                @SuppressWarnings("unchecked") var renderer=(net.minecraft.client.renderer.entity.EntityRenderer<Entity>)Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(image);
                renderer.render(image,yaw,0,pose,buffers,15728880);pose.popPose();
            }
        }else if(Set.of("angel","phoenix","devil","dragon").contains(form)){
            FamilyWingRenderer.render(switch(form){case "phoenix"->"fire";case "devil"->"evil";default->form;},age,pose,buffers);
            if(form.equals("angel"))PowerGeometry.ring(pose,buffers,.35,2.15,theme.secondary(),.8f,0,Math.PI*2);
            if(form.equals("phoenix"))for(int i=0;i<4;i++)FamilyGeometry.sprite(pose,buffers,new Vec3(Math.cos(age*.04+i)*.6,1.1,Math.sin(age*.04+i)*.5),"flame_01",theme.primary(),.45f,.35f,0);
            if(form.equals("devil")||form.equals("dragon"))for(int side:new int[]{-1,1})FamilyGeometry.crystal(pose,buffers,new Vec3(side*.18,1.98,.05),.18,theme.primary(),1);
        }else if(form.equals("saiyan")){
            for(int i=0;i<9;i++){double a=i*Math.PI*2/9;FamilyGeometry.crystal(pose,buffers,new Vec3(Math.cos(a)*.2,1.95+Math.sin(a)*.08,Math.sin(a)*.2),.28,theme.primary(),1);}
            for(int i=0;i<6;i++){double a=i*Math.PI/3+age*.02;FamilyGeometry.sprite(pose,buffers,new Vec3(Math.cos(a)*.55,.7+Math.sin(age*.1+i)*.3,Math.sin(a)*.55),"flame_01",theme.primary(),.7f,.65f,0);}
        }else if(form.equals("weapon_form")){
            pose.pushPose();pose.translate(-.65,.8,0);pose.mulPose(Axis.XP.rotationDegrees(-65));pose.scale(.7f,.7f,1.2f);PowerMeshRenderer.render((int)(age/30),pose,buffers);pose.popPose();
        }else{
            float radius=form.equals("titan")?1.1f:.65f;
            FamilyGeometry.sigil(pose,buffers,theme,radius,age,.7f);
            for(int i=0;i<8;i++){double a=age*.04+i*Math.PI/4;FamilyGeometry.sprite(pose,buffers,new Vec3(Math.cos(a)*radius,.3+i*.2,Math.sin(a)*radius),theme.glyph(),theme.primary(),.6f,.35f,(float)age*2);}
        }
        pose.popPose();
        if(form.startsWith("monarch_"))FamilyRenderAudit.drawn(effect.sourceAbility(),effect.family(),"form_"+form);
    }
    public static void clear(){PREVIEWS.clear();}
}
