package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.PowerEffectStyle;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.client.SansConstructRenderer;
import com.huntersandgates.client.appearance.AnimatedPowerEffects;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEntities;
import com.huntersandgates.families.sans.ranged.RangedBlasterFrame;
import com.huntersandgates.families.sans.ranged.RangedBlasterGeometryPlan;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Grouped heads are unspawned, unticked presentation instances only.
 * The paid controller owns all actions. The renderer only presents them. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class RangedBlasterPresentation {
    private static final WeakHashMap<RangedBlasterPresentation,Boolean> INSTANCES=new WeakHashMap<>();
    private static final int MAX_GROUPS=64;
    private final SansConstructRenderer heads;
    private final IdentityHashMap<Entity,Group> groups=new IdentityHashMap<>();
    private Level world;
    // Resolve one material per client tick once this player has the real
    // ranged controls. Avoid decoding every texture during the short first
    // charge. The resource manager owns texture lifetime and reloads.
    private static final java.util.List<net.minecraft.resources.ResourceLocation> MATERIALS=java.util.List.of(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"textures/entity/sans/gaster_blaster.png"),
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"textures/entity/sans/gaster_blaster_eyes.png"),
            com.huntersandgates.appearance.SansEffectTexture.CHARGE.location(),
            com.huntersandgates.appearance.SansEffectTexture.BEAM_PROFILE.location());
    private static int nextMaterial;
    private static final class Group {
        long revision=-1,arrived;
        RangedBlasterFrame frame;
        final Map<Integer,PowerConstructEntity> proxies=new HashMap<>();
        final Map<Integer,Long> fading=new HashMap<>();
    }
    public RangedBlasterPresentation(EntityRendererProvider.Context context){heads=new SansConstructRenderer(context);INSTANCES.put(this,true);}
    private void cleanup(){
        Level current=Minecraft.getInstance().level;
        if(current!=world){groups.clear();world=current;}
        if(world!=null)groups.entrySet().removeIf(entry->entry.getKey().isRemoved()||entry.getKey().level()!=world
                ||world.getEntity(entry.getKey().getId())!=entry.getKey());
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        // Do not retain a prior world's entities via proxy -> world -> entity
        // lists while waiting for another Sans cast in the replacement world.
        for(var instance:new java.util.ArrayList<>(INSTANCES.keySet()))instance.cleanup();
        if(nextMaterial<MATERIALS.size()&&!INSTANCES.isEmpty()
                &&com.huntersandgates.monarch.input.client.RangedCombatHud.receivedObservation().isPresent()){
            Minecraft.getInstance().getTextureManager().getTexture(MATERIALS.get(nextMaterial));
            nextMaterial++;
        }
    }
    public void draw(Entity source,String ability,RangedBlasterFrame frame,SansAppearance appearance,Optional<UUID> visualOwner,
                     float partial,PoseStack pose,MultiBufferSource buffers,int light){
        cleanup();if(source==null||ability==null||ability.isBlank()||ability.length()>128||frame==null||appearance==null||visualOwner==null||world==null
                ||!source.level().isClientSide||source.level()!=world||source.isRemoved()
                ||world.getEntity(source.getId())!=source)return;
        var group=groups.get(source);
        if(group==null){if(groups.size()>=MAX_GROUPS)return;group=new Group();groups.put(source,group);}
        long now=world.getGameTime();
        if(frame.revision()<group.revision)return;
        if(frame.revision()>group.revision){
            group.revision=frame.revision();group.arrived=now;group.frame=frame;
            var currentIds=frame.nodes().stream().map(RangedBlasterFrame.Node::id).collect(java.util.stream.Collectors.toSet());
            group.proxies.keySet().removeIf(id->!currentIds.contains(id));
            group.fading.keySet().removeIf(id->!currentIds.contains(id));
        }else if(group.frame!=frame&&!group.frame.equals(frame))return;
        if(now<group.arrived||now-group.arrived>10)return;
        Vec3 camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var quality=ClientVisualSettings.quality();
        for(var node:frame.nodes()){
            float visibility=1;
            if(node.phase()==RangedBlasterFrame.Phase.DISSIPATING){
                long fade=group.fading.computeIfAbsent(node.id(),id->now);
                visibility=(float)Math.max(0,1-(now-fade+partial)/8.0);if(visibility<=0)continue;
            }else group.fading.remove(node.id());
            var proxy=group.proxies.computeIfAbsent(node.id(),id->new PowerConstructEntity(PowerEntities.CONSTRUCT.get(),source.level()));
            Vec3 delta=node.end().subtract(node.origin());double length=delta.length();
            Vec3 direction=length>1e-7?delta.scale(1/length):new Vec3(0,0,1);
            boolean firing=node.phase()==RangedBlasterFrame.Phase.FIRING;
            int localAge=node.phase()==RangedBlasterFrame.Phase.CHARGING?(int)Math.min(node.charge()-1,node.age()+now-group.arrived):node.age();
            proxy.presentFormationNode("sans",ability,node.origin(),direction,
                    firing||node.phase()==RangedBlasterFrame.Phase.DISSIPATING?(float)length:0,
                    localAge,node.charge(),appearance,visualOwner);
            // Native autonomous animation mode switches on the server's actual
            // beam state; client age cannot cause an unpaid/early fire animation.
            proxy.presentAutonomous(true);
            // Rendering and native clearance share the exact kind. The old
            // raw donor-model scales exceeded the validated skull envelope.
            float scale=node.kind().scale(frame.fullSize());
            double mouth=node.kind().mouthRadius(frame.fullSize());
            scale*=visibility;
            var offset=node.origin().subtract(source.position());pose.pushPose();pose.translate(offset.x,offset.y,offset.z);
            pose.pushPose();pose.translate(0,-6.5/16*scale,0);pose.scale(scale,scale,scale);
            heads.render(proxy,proxy.getYRot(),partial,pose,buffers,15728880);pose.popPose();
            Vec3 observer=camera.subtract(node.origin());
            if(firing&&length>1e-7)RangedBeamPresentation.draw(pose,buffers,Vec3.ZERO,delta,observer,node.beamWidth(),mouth,appearance,quality);
            else if(node.phase()==RangedBlasterFrame.Phase.CHARGING){
                Vec3 facing=observer.normalize(),right=facing.cross(new Vec3(0,1,0)).normalize();
                if(right.lengthSqr()<.5)right=new Vec3(1,0,0);Vec3 up=right.cross(facing).normalize();
                double progress=Math.min(1,(localAge+partial)/(double)node.charge());
                AnimatedPowerEffects.charge(pose,buffers,Vec3.ZERO,right,up,mouth*1.6,progress,
                        appearance.intensity(),PowerEffectStyle.sans(appearance),quality);
            }
            pose.popPose();
        }
    }
}
