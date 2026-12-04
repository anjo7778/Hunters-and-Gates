package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import com.huntersandgates.client.appearance.WorldPowerEffects;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEntities;
import com.huntersandgates.families.sans.SansRemoteCues;
import com.huntersandgates.families.sans.SansJudgmentBones;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Unticked presentation proxies. The server owns geometry, clipping, charge,
 * admission and lifetime; no local target selection or effects are performed. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SansRemoteCuesClient {
    private static final boolean AUDIT=Boolean.getBoolean("huntersgates.clientSmoke");
    private static final class Active {
        SansRemoteCues.Snapshot packet;SansAppearance appearance;long received;
        final List<PowerConstructEntity> proxies=new ArrayList<>();
        Active(SansRemoteCues.Snapshot packet,long received){update(packet,received);}
        void update(SansRemoteCues.Snapshot value,long tick){packet=value;received=tick;appearance=SansAppearance.decode(value.appearance()).orElse(SansAppearance.CLASSIC);}
    }
    public record NodeDraw(int slot,long born,int age,int charge,float length,int firstRayQuads,int warningSegments,boolean headDrawn) {}
    public record Draw(long tick,int heads,int warningSegments,int beamQuads,boolean nativeSourcePresent,boolean nativeDistanceCulled,int chargingNodes,int firingNodes,float longestBeam,
                       long frame,long packetTick,List<NodeDraw> nodes) {
        public Draw {nodes=List.copyOf(nodes);}
    }
    // Scoped to one synchronous native proxy render call. Reset before that
    // call and clear in finally, including early renderer returns.
    private static PowerConstructEntity auditProxy;
    private static boolean auditHead;
    private static int auditFirstRayQuads;
    public static void observeSubmittedHead(PowerConstructEntity entity){if(AUDIT&&entity==auditProxy)auditHead=true;}
    public static void observeSubmittedFirstRay(PowerConstructEntity entity,int quads){if(AUDIT&&entity==auditProxy)auditFirstRayQuads+=Math.max(0,quads);}
    private static final Map<UUID,Active> ACTIVE=new LinkedHashMap<>();
    private static final Map<UUID,Draw> DRAWN=new LinkedHashMap<>();
    private static ClientLevel world;
    private SansRemoteCuesClient() {}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){event.enqueueWork(()->{
        SansRemoteCues.installClient(SansRemoteCuesClient::receive);
        NeoForge.EVENT_BUS.addListener(SansRemoteCuesClient::tick);NeoForge.EVENT_BUS.addListener(SansRemoteCuesClient::render);
    });}
    private static void checkWorld(){
        var current=Minecraft.getInstance().level;if(world!=current){ACTIVE.clear();DRAWN.clear();world=current;}
    }
    private static void expire(){
        checkWorld();if(world==null)return;long now=world.getGameTime();
        ACTIVE.values().removeIf(value->now-value.received>=SansRemoteCues.EXPIRES);
    }
    private static void receive(SansRemoteCues.Snapshot packet){
        expire();if(world==null||!packet.world().equals(world.dimension().location()))return;
        var old=ACTIVE.get(packet.source());if(old!=null&&packet.tick()<old.packet.tick())return;
        if(packet.nodes().isEmpty()){ACTIVE.remove(packet.source());return;}
        if(old!=null&&packet.tick()==old.packet.tick())return;
        int used=ACTIVE.values().stream().mapToInt(value->value.packet.nodes().size()).sum()-(old==null?0:old.packet.nodes().size());
        if(used+packet.nodes().size()>SansRemoteCues.MAX_VIEWER_NODES||old==null&&ACTIVE.size()>=SansRemoteCues.MAX_SOURCES)return;
        if(old==null)ACTIVE.put(packet.source(),new Active(packet,world.getGameTime()));else old.update(packet,world.getGameTime());
    }
    private static void tick(ClientTickEvent.Post event){expire();}
    private static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        expire();if(world==null||ACTIVE.isEmpty())return;
        var mc=Minecraft.getInstance();var camera=event.getCamera().getPosition();var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var entry:ACTIVE.entrySet()){
            var active=entry.getValue();var packet=active.packet;var source=world.getEntity(packet.entityId());
            boolean present=source!=null&&!source.isRemoved()&&source.getUUID().equals(packet.source());
            boolean distanceVisible=present&&SansRemoteCues.ordinaryDistanceVisible(source,camera);
            // Presence is insufficient: a tracked Gaster source at 110 blocks
            // still fails its native 96-block render limit. Match actual native
            // culling before suppressing the presentation-only fallback.
            boolean ordinary=distanceVisible&&mc.getEntityRenderDispatcher().shouldRender(source,event.getFrustum(),camera.x,camera.y,camera.z);
            int heads=0,warnings=0,beams=0,charging=0,firing=0;float longest=0;
            var nodeDraws=AUDIT?new ArrayList<NodeDraw>():null;
            while(active.proxies.size()<packet.nodes().size())active.proxies.add(new PowerConstructEntity(PowerEntities.CONSTRUCT.get(),world));
            for(int i=0;i<packet.nodes().size();i++){
                var node=packet.nodes().get(i);var offset=node.origin().subtract(camera);
                int warningBefore=warnings,firstRayQuads=0;boolean headDrawn=false;
                long elapsed=Math.max(0,world.getGameTime()-active.received);
                int visualAge=(int)Math.min(120000,node.age()+elapsed);
                if(node.age()<node.charge())visualAge=Math.min(node.charge()-1,visualAge);
                pose.pushPose();pose.translate(offset.x,offset.y,offset.z);
                if(!ordinary){
                    var proxy=active.proxies.get(i);
                    if(node.kind()==PowerConstructEntity.BONE)proxy.presentBoneFieldNode("sans",packet.ability(),node.origin(),visualAge,node.charge(),active.appearance);
                    else proxy.presentFormationNode("sans",packet.ability(),node.origin(),node.direction(),node.length(),visualAge,node.charge(),active.appearance,Optional.of(packet.owner()));
                    proxy.presentBlasterProfile(node.profile(),node.width());
                    pose.pushPose();
                    if(node.kind()==PowerConstructEntity.BONE&&packet.ability().equals("sans_final_judgment")){
                        pose.mulPose(SansJudgmentBones.rotation(node.direction()));
                        float scale=SansJudgmentBones.MODEL_SCALE;pose.scale(scale,scale,scale);
                    }
                    if(node.kind()==PowerConstructEntity.BONE&&node.age()<node.charge())pose.scale(.6f,.25f,.6f);
                    if(AUDIT){auditProxy=proxy;auditHead=false;auditFirstRayQuads=0;}
                    try{mc.getEntityRenderDispatcher().getRenderer(proxy).render(proxy,proxy.getYRot(),partial,pose,buffers,LightTexture.FULL_BRIGHT);}
                    finally{if(AUDIT){headDrawn=auditHead;firstRayQuads=auditFirstRayQuads;auditProxy=null;auditHead=false;auditFirstRayQuads=0;}}
                    pose.popPose();
                    heads++;
                    if(node.age()>0&&node.age()<node.charge())charging++;
                    if(node.length()>0){firing++;longest=Math.max(longest,node.length());}
                    if(node.age()>=node.charge())for(var ray:node.continuations())beams+=WorldPowerEffects.sansBeam(pose,buffers,ray.start().subtract(node.origin()),ray.end().subtract(node.origin()),
                            camera.subtract(node.origin()),.27*node.width(),active.appearance,ClientVisualSettings.quality(),LightTexture.FULL_BRIGHT).total();
                }
                // Ordinary entities already draw heads/charge/firing beams.
                // This thin dashed forecast is one shared warning path, drawn
                // once even for a present native source. It never predicts a hit.
                if(node.kind()==PowerConstructEntity.BLASTER&&node.age()<node.charge()&&node.previewLength()>0){
                    Vec3 observer=camera.subtract(node.origin());
                    warnings+=warning(pose,buffers,Vec3.ZERO,node.direction().scale(node.previewLength()),observer,node.width(),active.appearance);
                    for(var ray:node.continuations())warnings+=warning(pose,buffers,ray.start().subtract(node.origin()),ray.end().subtract(node.origin()),observer,node.width(),active.appearance);
                }
                pose.popPose();
                if(AUDIT)nodeDraws.add(new NodeDraw(node.slot(),packet.tick()-node.age(),node.age(),node.charge(),node.length(),firstRayQuads,warnings-warningBefore,headDrawn));
            }
            if(heads>0)FamilyRenderAudit.drawn(packet.ability(),"sans","remote_cue_heads");
            if(warnings>0)FamilyRenderAudit.drawn(packet.ability(),"sans","remote_cue_warning");
            if(AUDIT){if(DRAWN.size()>=128&&!DRAWN.containsKey(packet.source()))DRAWN.remove(DRAWN.keySet().iterator().next());
                DRAWN.put(packet.source(),new Draw(world.getGameTime(),heads,warnings,beams,present,present&&!distanceVisible,charging,firing,longest,
                        FamilyRenderAudit.frame(),packet.tick(),nodeDraws));}
        }
    }
    private static int warning(com.mojang.blaze3d.vertex.PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,
                               Vec3 origin,Vec3 end,Vec3 observer,double width,SansAppearance appearance){
        Vec3 direction=end.subtract(origin).normalize();double length=origin.distanceTo(end),along=observer.subtract(origin).dot(direction);
        double start=Math.max(0,Math.floor((along-SansRemoteCues.AUDIENCE_RANGE)/8)*8),until=Math.min(length,along+SansRemoteCues.AUDIENCE_RANGE);int segments=0;
        for(double at=start;at<until;at+=8){double to=Math.min(until,at+2);if(to<=at)continue;
            if(WorldPowerEffects.sansBeam(pose,buffers,origin.add(direction.scale(at)),origin.add(direction.scale(to)),observer,
                    .035*width,appearance,ClientVisualSettings.quality(),LightTexture.FULL_BRIGHT).total()>0)segments++;
        }
        return segments;
    }
    public static Optional<Draw> lastDraw(UUID source){return Optional.ofNullable(DRAWN.get(source));}
    public static boolean active(UUID source){expire();return ACTIVE.containsKey(source);}
}
