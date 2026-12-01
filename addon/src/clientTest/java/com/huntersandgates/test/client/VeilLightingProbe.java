package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.ClientPowerLights;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;

/** Dedicated real-world lighting experiment; never treated as the regular baseline. */
final class VeilLightingProbe {
    static boolean requested(){return Boolean.getBoolean("huntersgates.veilLightingSmoke");}
    private final Map<String,Map<String,Object>> samples=new LinkedHashMap<>();
    private Map<String,Object> environment=Map.of();
    private final Map<String,Map<String,Object>> budgets=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> paths=new LinkedHashMap<>();

    void verifyEnvironment(){
        check(requested()&&ModList.get().isLoaded("veil"),"Veil test did not load Veil");
        for(String mod:new String[]{"iris","sodium","oculus"})
            check(!ModList.get().isLoaded(mod),"Incompatible shader backend in Veil-only experiment");
        try{
            var version=ModList.get().getModContainerById("veil").orElseThrow().getModInfo().getVersion().toString();
            var path=ModList.get().getModFileById("veil").getFile().getFilePath();
            check(version.equals("4.5.2")&&Files.size(path)==3402614,"Wrong actual Veil mod identity");
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
            check(hash.equals("e372d963f6b9162b68a5e4caeabde7e7ffbdf9ddaf03ebdf7ec47997e9718d66"),
                    "Actual loaded Veil bytes differ from reviewed lock");
            environment=Map.of("mode","veil-only","version",version,"sha256",hash,"iris_loaded",false,
                    "sodium_loaded",false,"oculus_loaded",false);
        }catch(Exception error){throw new IllegalStateException("Cannot verify Veil runtime identity",error);}
    }

    boolean roomReady(){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return false;
        var probe=new BlockPos(0,84,5);
        return mc.level.getBlockState(probe.south()).is(Blocks.SMOOTH_STONE)
                &&mc.level.getBrightness(LightLayer.BLOCK,probe)==0
                &&mc.level.getBrightness(LightLayer.SKY,probe)==0
                &&mc.player.position().distanceToSqr(new net.minecraft.world.phys.Vec3(.5,81,.5))<.04;
    }

    void sample(String name,NativeImage image){
        check(requested()&&roomReady(),"Lighting sample is not the fixed dark-room fixture");
        int count=ClientPowerLights.validHandleCount();
        boolean active=name.equals("veil_light_on");
        check(count==(active?1:0),"Unexpected number of actual valid owned light handles: "+count);
        // Fixed regions of the known room, excluding the skull silhouette.
        // Independently lit surfaces plus a distant negative control.
        samples.put(name,Map.of("wall",measure(image,35,41,45,60),
                "floor",measure(image,21,34,75,84),
                "far_wall",measure(image,65,80,45,60),
                "valid_handles",count,"block_light",0,"sky_light",0));
    }

    private static Map<String,Object> measure(NativeImage image,int left,int right,int top,int bottom){
        long r=0,g=0,b=0,n=0;
        for(int y=image.getHeight()*top/100;y<image.getHeight()*bottom/100;y+=2)
            for(int x=image.getWidth()*left/100;x<image.getWidth()*right/100;x+=2){
                int pixel=image.getPixelRGBA(x,y);
                r+=pixel&255;g+=(pixel>>8)&255;b+=(pixel>>16)&255;n++;
            }
        check(n>100,"Lighting surface sample is too small");
        return Map.of("red",r/(double)n,"green",g/(double)n,"blue",b/(double)n,"sample_count",n);
    }

    void verifyComparison(){
        var off=samples.get("veil_light_off");var on=samples.get("veil_light_on");
        var restored=samples.get("veil_light_restored");
        check(off!=null&&on!=null&&restored!=null,"Missing actual wall sample");
        for(String region:new String[]{"wall","floor","far_wall"}){
            double dr=value(on,region,"red")-value(off,region,"red"),
                    dg=value(on,region,"green")-value(off,region,"green"),
                    db=value(on,region,"blue")-value(off,region,"blue");
            if(region.equals("far_wall")){
                check(Math.abs(dr)<=3&&Math.abs(dg)<=3&&Math.abs(db)<=3,
                        "Distant negative control changed: "+samples);
            }else check(dr>=3&&dr>=dg+2&&dr>=db+2,
                    "No independent red "+region+" illumination: "+samples);
            for(String channel:new String[]{"red","green","blue"})
                check(Math.abs(value(restored,region,channel)-value(off,region,channel))<=3,
                        "Surface lighting did not return to baseline: "+samples);
        }
    }

    private static double value(Map<String,Object> data,String region,String key){
        return ((Number)((Map<?,?>)data.get(region)).get(key)).doubleValue();
    }
    static net.minecraft.world.phys.Vec3 budgetPosition(int index){
        if(index<0||index>=26)throw new IllegalArgumentException("Invalid lighting fixture source");
        return new net.minecraft.world.phys.Vec3(-4.5+(index%6)*1.8,82.2,1.25+(index/6)*.95);
    }
    private static int sourceAt(double x,double y,double z){
        for(int i=0;i<26;i++){
            var p=budgetPosition(i);
            if(Math.abs(x-p.x)<.003&&Math.abs(y-p.y)<.003&&Math.abs(z-p.z)<.003)return i;
        }
        return -1;
    }
    private static int expectedColor(int source){return source%2==0?0xFF4555:0x355DFF;}

    boolean budgetSourcesReady(net.minecraft.client.multiplayer.ClientLevel level){
        if(level==null)return false;
        var seen=new java.util.HashSet<Integer>();
        for(var entity:level.entitiesForRendering()){
            if(!(entity instanceof com.huntersandgates.entity.PowerConstructEntity construct)
                    ||construct.kind()!=com.huntersandgates.entity.PowerConstructEntity.BLASTER)continue;
            int id=sourceAt(construct.getX(),construct.getY(),construct.getZ());
            if(id<0||!seen.add(id)||construct.visualAge()>=construct.visualChargeTicks()
                    ||construct.visualAppearance().rgb(com.huntersandgates.appearance.SansAppearance.Channel.CHARGE)!=expectedColor(id))
                return false;
        }
        return seen.size()==26;
    }

    /** Inspect the actual native renderer registry, not only our owned map. */
    void recordBudget(String stage,int expected){
        try{
            String root="foundry.veil.api.client.render.";
            var system=Class.forName(root+"VeilRenderSystem");
            var rendererClass=Class.forName(root+"VeilRenderer");
            var nativeRenderer=Class.forName(root+"light.renderer.LightRenderer");
            var lightTypeRenderer=Class.forName(root+"light.renderer.LightTypeRenderer");
            var handleType=Class.forName(root+"light.renderer.LightRenderHandle");
            var pointType=Class.forName(root+"light.data.PointLightData");
            var colorType=Class.forName("foundry.veil.api.client.color.Colorc");
            Object renderer=rendererClass.getMethod("getLightRenderer").invoke(system.getMethod("renderer").invoke(null));
            var renderers=(Map<?,?>)nativeRenderer.getMethod("getRenderers").invoke(renderer);
            var seen=new java.util.HashSet<Integer>();
            int red=0,blue=0;
            for(Object type:renderers.values()){
                var handles=(java.util.Collection<?>)lightTypeRenderer.getMethod("getLights").invoke(type);
                for(Object handle:handles){
                    if(!Boolean.TRUE.equals(handleType.getMethod("isValid").invoke(handle)))continue;
                    Object data=handleType.getMethod("getLightData").invoke(handle);
                    if(!pointType.isInstance(data))continue;
                    var position=(org.joml.Vector3dc)pointType.getMethod("getPosition").invoke(data);
                    int source=sourceAt(position.x(),position.y(),position.z());
                    if(source<0)continue; // unrelated native point lights are not ours
                    check(seen.add(source),"Duplicate native handle for fixture source "+source);
                    Object color=pointType.getMethod("getColor").invoke(data);
                    int r=Math.round(((Number)colorType.getMethod("red").invoke(color)).floatValue()*255);
                    int g=Math.round(((Number)colorType.getMethod("green").invoke(color)).floatValue()*255);
                    int b=Math.round(((Number)colorType.getMethod("blue").invoke(color)).floatValue()*255);
                    int rgb=r<<16|g<<8|b;
                    check(rgb==expectedColor(source),"Native light color did not match immutable source palette");
                    check(Boolean.TRUE.equals(pointType.getMethod("isOcclusionEnabled").invoke(data)),
                            "Owned point light lost occlusion");
                    if(source%2==0)red++;else blue++;
                }
            }
            int owned=ClientPowerLights.validHandleCount();
            check(owned==expected&&seen.size()==expected,"Owned and native light budgets differ: "+owned+"/"+seen.size());
            check(expected==0||(red>0&&blue>0),"Crowded budget lost one independent palette");
            var receipt=Map.<String,Object>of("owned_handles",owned,"native_handles",seen.size(),
                    "red_sources",red,"blue_sources",blue,"occlusion_enabled",true);
            budgets.put(stage,receipt);
            com.mojang.logging.LogUtils.getLogger().info("Native Veil budget {}: {}",stage,receipt);
        }catch(Exception error){throw new IllegalStateException("Cannot verify actual native lighting registry at "+stage,error);}
    }
    record ExpectedPoint(net.minecraft.world.phys.Vec3 position,int rgb,float radius,float brightness){}
    /** Independent live registry inspection for charge-to-beam, moving bone and teleport paths. */
    void recordPath(String stage,java.util.List<ExpectedPoint> expected){
        try{
            String root="foundry.veil.api.client.render.";
            var system=Class.forName(root+"VeilRenderSystem");
            var rendererClass=Class.forName(root+"VeilRenderer");
            var nativeRenderer=Class.forName(root+"light.renderer.LightRenderer");
            var lightTypeRenderer=Class.forName(root+"light.renderer.LightTypeRenderer");
            var handleType=Class.forName(root+"light.renderer.LightRenderHandle");
            var pointType=Class.forName(root+"light.data.PointLightData");
            var colorType=Class.forName("foundry.veil.api.client.color.Colorc");
            Object renderer=rendererClass.getMethod("getLightRenderer").invoke(system.getMethod("renderer").invoke(null));
            var renderers=(Map<?,?>)nativeRenderer.getMethod("getRenderers").invoke(renderer);
            var seen=new java.util.HashSet<Integer>();
            var observed=new java.util.ArrayList<Map<String,Object>>();
            for(Object type:renderers.values()){
                var handles=(java.util.Collection<?>)lightTypeRenderer.getMethod("getLights").invoke(type);
                for(Object handle:handles){
                    if(!Boolean.TRUE.equals(handleType.getMethod("isValid").invoke(handle)))continue;
                    Object data=handleType.getMethod("getLightData").invoke(handle);
                    if(!pointType.isInstance(data))continue;
                    var position=(org.joml.Vector3dc)pointType.getMethod("getPosition").invoke(data);
                    // Only the enclosed fixture room is ours. A residual
                    // charge handle, extrapolated point or duplicate in that
                    // room must fail rather than be silently skipped.
                    if(position.x()<-6.01||position.x()>6.01||position.y()<80||position.y()>87
                            ||position.z()<-3.01||position.z()>6.01)continue;
                    int match=-1;
                    for(int i=0;i<expected.size();i++){
                        var p=expected.get(i).position();
                        if(Math.abs(position.x()-p.x)<.025&&Math.abs(position.y()-p.y)<.025
                                &&Math.abs(position.z()-p.z)<.025){match=i;break;}
                    }
                    check(match>=0&&seen.add(match),"Unexpected or duplicate native path light at "+position);
                    Object color=pointType.getMethod("getColor").invoke(data);
                    int r=Math.round(((Number)colorType.getMethod("red").invoke(color)).floatValue()*255);
                    int g=Math.round(((Number)colorType.getMethod("green").invoke(color)).floatValue()*255);
                    int b=Math.round(((Number)colorType.getMethod("blue").invoke(color)).floatValue()*255);
                    int rgb=r<<16|g<<8|b;
                    float radius=((Number)pointType.getMethod("getRadius").invoke(data)).floatValue();
                    float brightness=((Number)pointType.getMethod("getBrightness").invoke(data)).floatValue();
                    var wanted=expected.get(match);
                    check(rgb==wanted.rgb()&&Math.abs(radius-wanted.radius())<.001
                            &&Math.abs(brightness-wanted.brightness())<.015,"Native light data differs at "+stage);
                    check(Boolean.TRUE.equals(pointType.getMethod("isOcclusionEnabled").invoke(data)),
                            "Native path light lost occlusion");
                    observed.add(Map.of("slot",match,"position",java.util.List.of(position.x(),position.y(),position.z()),
                            "rgb",rgb,"radius",radius,"brightness",brightness,"occlusion",true));
                }
            }
            int owned=ClientPowerLights.validHandleCount();
            check(owned==expected.size()&&observed.size()==expected.size(),"Native path handle count differs at "+stage);
            observed.sort(java.util.Comparator.comparingInt(row->((Number)row.get("slot")).intValue()));
            var receipt=Map.<String,Object>of("owned_handles",owned,"native_handles",observed.size(),"points",observed);
            paths.put(stage,receipt);
            com.mojang.logging.LogUtils.getLogger().info("Native Veil path {}: {}",stage,receipt);
        }catch(Exception error){throw new IllegalStateException("Cannot inspect native path registry at "+stage,error);}
    }
    Map<String,Map<String,Object>> pathReceipts(){return Map.copyOf(paths);}
    Map<String,Map<String,Object>> budgetReceipts(){return Map.copyOf(budgets);}
    Map<String,Object> environment(){return environment;}
    Map<String,Map<String,Object>> samples(){return Map.copyOf(samples);}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
