package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.FaceAnimation;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import com.mojang.logging.LogUtils;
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
    private final int[][] blink, mouth, glow;
    private final MaskTexture[] eyeTextures=new MaskTexture[2];
    private final boolean[] eyeFailed=new boolean[2];
    private record MaskTexture(ResourceLocation id,DynamicTexture texture,int pose){}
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
        glow=decode(data.eyeGlowMasks());
        // A fully closed painted eye is always dark, even with an erroneous authored mask.
        // decode() prepends a null rest slot; glow uses explicit rest pose at index one.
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
    boolean hasEyeMasks(){return glow.length>1;}
    ResourceLocation eyeMask(Minecraft mc,ResourceLocation skin,boolean left){
        if(!hasEyeMasks())return null;
        int pose=Math.max(0,lastBlink);
        if(blink.length>1&&pose==blink.length-1)return null;
        int[] pixels=glow[pose+1];
        int side=left?1:0;
        if(eyeFailed[side])return null;
        var old=eyeTextures[side];
        if(old!=null&&old.pose()==pose)return old.id();
        // Avoid submitting an empty translucent quad, including an authored absent eye.
        boolean visible=false;
        for(int pixel:pixels)if(FaceAnimation.glowPixel(pixel,left)!=0){visible=true;break;}
        if(!visible)return null;
        int previous=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        DynamicTexture candidate=null;
        NativeImage pending=null;
        try{
            if(old==null){
                pending=new NativeImage(n,n,true);
                fillEye(pending,pixels,left);
                candidate=new DynamicTexture(pending);
                pending=null;
                var id=ResourceLocation.fromNamespaceAndPath(skin.getNamespace(),skin.getPath()+"/judgment_"+(left?"left":"right"));
                mc.getTextureManager().register(id,candidate);
                eyeTextures[side]=new MaskTexture(id,candidate,pose);
                candidate=null;
            }else{
                var image=old.texture().getPixels();
                if(image==null)throw new IllegalStateException("Missing iris texture pixels");
                fillEye(image,pixels,left);old.texture().upload();
                eyeTextures[side]=new MaskTexture(old.id(),old.texture(),pose);
            }
            return eyeTextures[side].id();
        }catch(RuntimeException ex){
            eyeFailed[side]=true;
            LogUtils.getLogger().warn("Could not upload painted Judgment iris; suppressing unaligned fallback",ex);
            return null;
        }finally{
            if(candidate!=null)candidate.close();
            if(pending!=null)pending.close();
            GlStateManager._bindTexture(previous!=0&&GL11.glIsTexture(previous)?previous:0);
        }
    }
    private void fillEye(NativeImage image,int[] pixels,boolean left){
        for(int y=0;y<n;y++)for(int x=0;x<n;x++)image.setPixelRGBA(x,y,FaceAnimation.glowPixel(pixels[y*n+x],left));
    }
    void close(Minecraft mc){
        for(int i=0;i<eyeTextures.length;i++){
            if(eyeTextures[i]!=null)mc.getTextureManager().release(eyeTextures[i].id());
            eyeTextures[i]=null;
        }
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
