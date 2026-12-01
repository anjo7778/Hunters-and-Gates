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
    Map<String,Object> environment(){return environment;}
    Map<String,Map<String,Object>> samples(){return Map.copyOf(samples);}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
