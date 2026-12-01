package com.huntersandgates.test.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Map;

/** Test-only color contrast against an identical, effect-free neutral scene. */
final class GalleryColorProbe {
    private int width,height;
    private int[] reference;

    void reference(NativeImage image){
        width=image.getWidth();height=image.getHeight();
        if(width<640||height<360||width>1920||height>1080)
            throw new IllegalStateException("Unexpected gallery framebuffer dimensions");
        reference=new int[width*height];
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)
            reference[y*width+x]=image.getPixelRGBA(x,y);
    }

    Map<String,Integer> measure(NativeImage image){
        if(reference==null||image.getWidth()!=width||image.getHeight()!=height)
            throw new IllegalStateException("Missing matching neutral gallery reference");
        // The two gallery ribbons occupy separate vertical screen regions.
        // Both brightness AND chroma change relative to the neutral reference
        // are required. Bright neutral geometry cannot satisfy this test.
        int red=0,cyan=0;
        for(int y=height/5;y<height*4/5;y+=2)
            for(int x=width/5;x<width*4/5;x+=2){
                int pixel=image.getPixelRGBA(x,y),before=reference[y*width+x];
                int r=pixel&255,g=pixel>>8&255,b=pixel>>16&255;
                int rr=before&255,gg=before>>8&255,bb=before>>16&255;
                if(y<height*49/100){
                    int hue=r-Math.max(g,b),base=rr-Math.max(gg,bb);
                    if(hue>=12&&hue-base>=12&&r-rr>=15)red++;
                }else if(y>height*51/100){
                    int hue=Math.min(g,b)-r,base=Math.min(gg,bb)-rr;
                    if(hue>=12&&hue-base>=12&&g-gg>=15&&b-bb>=15)cyan++;
                }
            }
        return Map.of("upper_red",red,"lower_cyan",cyan);
    }
}
