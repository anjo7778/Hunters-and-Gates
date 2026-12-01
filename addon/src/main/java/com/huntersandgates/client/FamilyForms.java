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
        if(form.equals("beast")){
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
    }
    public static void clear(){PREVIEWS.clear();}
}
