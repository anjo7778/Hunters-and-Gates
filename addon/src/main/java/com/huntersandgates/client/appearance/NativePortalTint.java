package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Sample the actual selected texture's visible color; never infer a gate rank or state. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
final class NativePortalTint {
    private static final int MAX_BYTES=4*1024*1024,MAX_PIXELS=1024*4096,MAX_TEXTURES=32;
    private static final LinkedHashMap<ResourceLocation,OptionalInt> CACHE=new LinkedHashMap<>(16,.75f,true);
    private NativePortalTint(){}
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event){
        event.registerReloadListener((ResourceManagerReloadListener)manager->clear());
    }
    private static synchronized void clear(){CACHE.clear();}
    static synchronized OptionalInt tint(ResourceLocation texture){
        if(texture==null||!texture.getPath().endsWith(".png"))return OptionalInt.empty();
        var existing=CACHE.get(texture);
        if(existing!=null)return existing;
        var value=sample(texture);
        if(CACHE.size()>=MAX_TEXTURES)CACHE.remove(CACHE.keySet().iterator().next());
        CACHE.put(texture,value);
        return value;
    }
    private static OptionalInt sample(ResourceLocation texture){
        try{
            var resource=Minecraft.getInstance().getResourceManager().getResource(texture);
            if(resource.isEmpty())return OptionalInt.empty();
            byte[] data;
            try(var stream=resource.get().open()){data=stream.readNBytes(MAX_BYTES+1);}
            if(data.length<24||data.length>MAX_BYTES)return OptionalInt.empty();
            var header=ByteBuffer.wrap(data);
            if(header.getLong()!=0x89504E470D0A1A0AL||header.getInt()!=13||header.getInt()!=0x49484452)
                return OptionalInt.empty();
            int w=header.getInt(),h=header.getInt();
            if(w<1||h<1||w>4096||h>4096||(long)w*h>MAX_PIXELS)return OptionalInt.empty();
            try(var image=NativeImage.read(new ByteArrayInputStream(data))){
                if(image.getWidth()!=w||image.getHeight()!=h)return OptionalInt.empty();
                double rsum=0,gsum=0,bsum=0,weight=0;
                int dx=Math.max(1,w/80),dy=Math.max(1,h/80);
                for(int y=dy/2;y<h;y+=dy)for(int x=dx/2;x<w;x+=dx){
                    int pixel=image.getPixelRGBA(x,y),a=pixel>>>24;
                    int r=pixel&255,g=pixel>>8&255,b=pixel>>16&255;
                    int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
                    if(a<48||max<40||max-min<20)continue;
                    double strength=(a/255d)*(max-min)*(max-min);
                    rsum+=r*strength;gsum+=g*strength;bsum+=b*strength;weight+=strength;
                }
                if(weight<=0)return OptionalInt.of(0xFFD1D5DF);
                double max=Math.max(rsum,Math.max(gsum,bsum));
                int r=channel(rsum/max),g=channel(gsum/max),b=channel(bsum/max);
                return OptionalInt.of(0xFF000000|r<<16|g<<8|b);
            }
        }catch(Exception|LinkageError unavailable){return OptionalInt.empty();}
    }
    private static int channel(double value){return (int)Math.round(32+223*Math.clamp(value,0,1));}
}
