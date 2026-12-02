package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.FaceAnimation;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;
import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Local player face only; the existing vanilla/Epic Fight texture identity never changes.
 * Decode once on import, restore original face for every pose, upload only the UV face.
 */
final class PaintedAvatarFace {
    private final int n;
    private final int[] original;
    private final int[][] blink, mouth;
    private final long started=System.nanoTime();
    private long speechStart, speechDuration;
    private int lastBlink=-1,lastMouth=-1;

    PaintedAvatarFace(NativeImage skin,FaceAnimation data)throws IOException{
        n=data.faceSize(); data.requireSkinSize(skin.getWidth());
        original=new int[n*n];
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
        for(int y=0;y<n;y++)for(int x=0;x<n;x++){
            int pixel=skin.getPixelRGBA(n+x,n+y);
            original[y*n+x]=pixel;
            for(int shift=0;shift<32;shift+=8)digest.update((byte)(pixel>>>shift));
        }
        if(!data.sourceHash().isEmpty()&&!data.sourceHash().equals(HexFormat.of().formatHex(digest.digest())))
            throw new IOException("Facial patches belong to a different base face");
        blink=decode(data.blink()); mouth=decode(data.mouth());
    }
    private int[][] decode(List<byte[]> frames)throws IOException{
        int[][] result=new int[frames.size()+1][];
        for(int i=0;i<frames.size();i++){
            try(var image=NativeImage.read(NativeImage.Format.RGBA,new ByteArrayInputStream(frames.get(i)))){
                if(image.getWidth()!=n||image.getHeight()!=n)throw new IOException("Invalid decoded facial patch dimensions");
                int[] pixels=new int[n*n];
                for(int y=0;y<n;y++)for(int x=0;x<n;x++)pixels[y*n+x]=image.getPixelRGBA(x,y);
                result[i+1]=pixels;
            }
        }
        return result;
    }
    void speak(int textLength){
        speechStart=System.nanoTime();
        speechDuration=Math.max(700,Math.min(6000, textLength*65L));
    }
    void render(DynamicTexture texture){
        long now=System.nanoTime();
        int b=FaceAnimation.blinkPose((now-started)/1_000_000,blink.length-1);
        int m=FaceAnimation.mouthPose((now-speechStart)/1_000_000,speechDuration);
        if(b==lastBlink&&m==lastMouth)return;
        NativeImage image=texture.getPixels();
        if(image==null)return;
        int[] eyes=blink[b],lips=mouth[m];
        for(int y=0;y<n;y++)for(int x=0;x<n;x++){
            int i=y*n+x,p=original[i];
            // The Studio blink overlay only alters existing face pixels.
            if(eyes!=null&&(p>>>24)!=0)
                p=(p&0xff000000)|(FaceAnimation.over(p|0xff000000,eyes[i])&0x00ffffff);
            if(lips!=null)p=FaceAnimation.over(p,lips[i]);
            image.setPixelRGBA(n+x,n+y,p);
        }
        int previous=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try{
            texture.bind();
            image.upload(0,n,n,n,n,n,n,false,false);
            lastBlink=b;lastMouth=m;
        }finally{
            GlStateManager._bindTexture(previous!=0&&GL11.glIsTexture(previous)?previous:0);
        }
    }
}
