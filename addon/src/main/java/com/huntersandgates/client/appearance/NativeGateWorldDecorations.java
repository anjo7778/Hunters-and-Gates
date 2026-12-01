package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.NativeGateWorldPolicy;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import software.bernie.geckolib.event.GeoRenderEvent;

/** Decorate only actual native-rendered, locally visible Red Gates in the reviewed runtime. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class NativeGateWorldDecorations {
    private record Candidate(Entity entity,float partial,int light,double distance){}
    public record Receipt(int observed,int quads){}
    private static final Map<UUID,Candidate> observed=new HashMap<>();
    private static Map<UUID,Receipt> last=Map.of();
    private static boolean collecting;
    private NativeGateWorldDecorations(){}

    private static final class Pinned{
        static final boolean SUPPORTED=matches("sololeveling",42573194,
                "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb")
                &&matches("geckolib",638963,
                "a2d5340c5977a5fbfc74df12f6b43f9ed8f13960310b38863b87836775e3a6ca");
        private static boolean matches(String id,int size,String digest){
            try{
                if(!ModList.get().isLoaded(id))return false;
                var mod=ModList.get().getModFileById(id);
                if(mod==null)return false;
                Path path=mod.getFile().getFilePath();
                if(!Files.isRegularFile(path)||Files.size(path)!=size)return false;
                byte[] data;
                try(var in=Files.newInputStream(path)){data=in.readNBytes(size+1);}
                return data.length==size&&digest.equals(HexFormat.of().formatHex(
                        MessageDigest.getInstance("SHA-256").digest(data)));
            }catch(Exception unavailable){return false;}
        }
    }
    public static boolean isSupported(){return Pinned.SUPPORTED;}
    /** No persistent entity references or world histories are exposed. */
    public static Receipt lastReceipt(UUID id){
        return last.getOrDefault(id,new Receipt(0,0));
    }

    @SubscribeEvent public static void frameStart(RenderFrameEvent.Pre event){
        collecting=false;observed.clear();last=Map.of();
    }

    @SubscribeEvent public static void nativeRendered(GeoRenderEvent.Entity.Post event){
        if(!collecting||!isSupported())return;
        var mc=Minecraft.getInstance();
        Entity gate=event.getEntity();
        if(mc.level==null||mc.player==null||gate==null||gate.level()!=mc.level)return;
        double distance=mc.player.distanceToSqr(gate);
        boolean visible=!gate.isRemoved()&&gate.isAlive()&&!gate.isInvisible()&&!gate.isInvisibleTo(mc.player);
        if(!NativeGateWorldPolicy.eligible(gate.getClass().getName(),event.getRenderer().getClass().getName(),
                visible,distance))return;
        // The actual GeckoLib callback establishes renderer invocation. Retain
        // only a bounded nearest set for this world pass, never scan for gates.
        if(observed.size()>=NativeGateWorldPolicy.MAX_GATES&&!observed.containsKey(gate.getUUID())){
            var farthest=observed.entrySet().stream().max(Comparator.comparingDouble(e->e.getValue().distance())).orElseThrow();
            if(farthest.getValue().distance()<=distance)return;
            observed.remove(farthest.getKey());
        }
        observed.put(gate.getUUID(),new Candidate(gate,event.getPartialTick(),event.getPackedLight(),distance));
    }

    @SubscribeEvent public static void worldStage(RenderLevelStageEvent event){
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_SKY){
            observed.clear();last=Map.of();collecting=true;return;
        }
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        collecting=false;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||observed.isEmpty()){observed.clear();return;}
        var quality=ClientVisualSettings.quality();
        var receipts=new LinkedHashMap<UUID,Receipt>();
        try{
            var camera=event.getCamera();
            var look=camera.getLookVector();
            var normal=camera.getUpVector();
            Vec3 forward=new Vec3(look.x(),look.y(),look.z()).normalize();
            Vec3 up=new Vec3(normal.x(),normal.y(),normal.z()).normalize();
            Vec3 right=forward.cross(up).normalize();
            if(right.lengthSqr()<.9||up.lengthSqr()<.9)return;
            // Own a bounded immediate buffer only for the added world geometry.
            // The native renderer's buffers and pose are not changed or flushed.
            try(var storage=new ByteBufferBuilder(8192)){
                var buffers=MultiBufferSource.immediate(storage);
                for(var entry:observed.entrySet().stream().sorted(
                        Map.Entry.comparingByValue(Comparator.comparingDouble(Candidate::distance))).toList()){
                    var candidate=entry.getValue();var gate=candidate.entity();
                    if(gate.isRemoved()||gate.level()!=mc.level||gate.isInvisibleTo(mc.player)
                            ||!mc.player.hasLineOfSight(gate))continue;
                    int quads=0;
                    if(quality!=VisualQuality.LOW){
                        // Native bounding geometry, not a guessed rank, hidden
                        // custom name, block scan or provider's private timer.
                        double halfWidth=Math.clamp(gate.getBbWidth()*.66,.45,2.5);
                        double halfHeight=Math.clamp(gate.getBbHeight()*.57,.65,3.5);
                        Vec3 center=gate.getPosition(candidate.partial()).add(0,gate.getBbHeight()*.5,0)
                                .subtract(camera.getPosition()).subtract(forward.scale(.08));
                        quads=GateVisualRenderer.nativeRedHalo(event.getPoseStack(),buffers,center,right,up,
                                halfWidth,halfHeight,gate.tickCount+candidate.partial(),quality,candidate.light());
                    }
                    receipts.put(entry.getKey(),new Receipt(1,quads));
                }
                buffers.endBatch();
            }
            last=Map.copyOf(receipts);
        }finally{observed.clear();}
    }
}
