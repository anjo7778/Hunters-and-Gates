package com.huntersandgates.appearance;

import com.google.gson.JsonObject;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** Studio v2 painted-UV facial patches. Only embedded, bounded PNGs are accepted. */
public record FaceAnimation(int faceSize, List<byte[]> blink, List<byte[]> mouth, String sourceHash, List<byte[]> eyeGlowMasks) {
    public static final int MAX_PATCH_BYTES = 8 * 1024 * 1024;
    public static final int MAX_TOTAL_BYTES = 72 * 1024 * 1024;
    private static final String PNG = "data:image/png;base64,";
    private static final List<String> MOUTHS = List.of("soft", "wide", "round", "narrow");

    public FaceAnimation(int faceSize,List<byte[]> blink,List<byte[]> mouth,String sourceHash){
        this(faceSize,blink,mouth,sourceHash,List.of());
    }
    public FaceAnimation {
        if(faceSize < 8 || faceSize > 1024 || Integer.bitCount(faceSize)!=1)
            throw new IllegalArgumentException("Invalid facial patch size");
        blink=List.copyOf(blink); mouth=List.copyOf(mouth); eyeGlowMasks=List.copyOf(eyeGlowMasks);
        if(!eyeGlowMasks.isEmpty()&&(eyeGlowMasks.size()!=blink.size()+1||sourceHash==null||sourceHash.isEmpty()))
            throw new IllegalArgumentException("Eye glow requires one mask per blink pose and the base face hash");
        if((!blink.isEmpty() && blink.size()!=12) || mouth.size()!=4)
            throw new IllegalArgumentException("Expected twelve blink patches (or none) and four mouth patches");
        if(sourceHash==null || (!sourceHash.isEmpty()&&!sourceHash.matches("[a-f0-9]{64}")))
            throw new IllegalArgumentException("Invalid facial source hash");
        long total=0;
        for(var frames:List.of(blink,mouth,eyeGlowMasks))for(byte[] frame:frames){
            checkPatch(frame,faceSize); total+=frame.length;
        }
        if(total>MAX_TOTAL_BYTES)throw new IllegalArgumentException("Facial patches exceed storage budget");
    }
    public void requireSkinSize(int skinSize){
        if(faceSize!=skinSize/8)throw new IllegalArgumentException("Facial patches do not match skin resolution");
    }
    private static void checkPatch(byte[] bytes,int size){
        if(bytes==null||bytes.length<33||bytes.length>MAX_PATCH_BYTES)
            throw new IllegalArgumentException("Invalid facial PNG size");
        var b=ByteBuffer.wrap(bytes);
        if(b.getLong()!=0x89504e470d0a1a0aL||b.getInt()!=13||b.getInt()!=0x49484452
                ||b.getInt()!=size||b.getInt()!=size)
            throw new IllegalArgumentException("Facial PNG must match the front face");
    }
    private static byte[] decode(String data){
        if(!data.startsWith(PNG)||data.length()-PNG.length()>4L*((MAX_PATCH_BYTES+2L)/3L))
            throw new IllegalArgumentException("Expected embedded facial PNG");
        return Base64.getDecoder().decode(data.substring(PNG.length()));
    }
    static FaceAnimation parse(JsonObject root,int skinSize){
        if(!root.has("faceAnimation")||root.get("faceAnimation").isJsonNull())return null;
        var face=root.getAsJsonObject("faceAnimation");
        if(!"1".equals(face.get("version").getAsString())||!"painted-uv".equals(face.get("mode").getAsString()))
            throw new IllegalArgumentException("Unknown facial animation format");
        int size=face.get("nativeFaceSize").getAsInt();
        if(size!=skinSize/8)throw new IllegalArgumentException("Facial patches do not match skin resolution");
        var frames=face.getAsJsonArray("blinkFrames");
        if(frames.size()!=0&&(frames.size()!=13||!frames.get(0).isJsonNull()))
            throw new IllegalArgumentException("Invalid blink sequence");
        var blink=new ArrayList<byte[]>();
        for(int i=1;i<frames.size();i++)blink.add(decode(frames.get(i).getAsString()));
        var poses=face.getAsJsonObject("mouthFrames");
        var mouth=new ArrayList<byte[]>();
        for(String pose:MOUTHS)mouth.add(decode(poses.get(pose).getAsString()));
        String hash=face.has("sourceFaceSHA256")?face.get("sourceFaceSHA256").getAsString():"";
        var glow=new ArrayList<byte[]>();
        if(face.has("eyeGlowMasks")){
            var masks=face.getAsJsonArray("eyeGlowMasks");
            if(masks.size()!=blink.size()+1)throw new IllegalArgumentException("Incorrect eye glow mask count");
            for(var mask:masks)glow.add(decode(mask.getAsString()));
        }
        return new FaceAnimation(size,blink,mouth,hash,glow);
    }
    void write(DataOutputStream out,boolean withGlow)throws IOException{
        out.writeInt(faceSize);out.writeUTF(sourceHash);out.writeByte(blink.size());
        for(var frames:List.of(blink,mouth))for(byte[] frame:frames){
            out.writeInt(frame.length);out.write(frame);
        }
        if(withGlow)for(byte[] mask:eyeGlowMasks){out.writeInt(mask.length);out.write(mask);}
    }
    static FaceAnimation read(DataInputStream in,int skinSize,boolean withGlow)throws IOException{
        int size=in.readInt();String hash=in.readUTF();int count=in.readUnsignedByte();
        if(size!=skinSize/8||(count!=0&&count!=12))throw new IOException("Invalid saved facial animation");
        var blink=new ArrayList<byte[]>();var mouth=new ArrayList<byte[]>();var glow=new ArrayList<byte[]>();long total=0;
        for(int i=0;i<count+4+(withGlow?count+1:0);i++){
            int length=in.readInt();total+=length;
            if(length<33||length>MAX_PATCH_BYTES||total>MAX_TOTAL_BYTES)throw new IOException("Invalid saved facial PNG length");
            byte[] frame=in.readNBytes(length);
            if(frame.length!=length)throw new IOException("Truncated facial PNG");
            (i<count?blink:i<count+4?mouth:glow).add(frame);
        }
        try{return new FaceAnimation(size,blink,mouth,hash,glow);}
        catch(IllegalArgumentException ex){throw new IOException("Invalid saved facial animation",ex);}
    }

    /** The authored two-channel mask uses red for the actor's right eye and green for left.
     * The packed native pixel is ABGR; output is white with the chosen intensity in alpha.
     */
    public static int glowPixel(int abgr,boolean left){
        if((abgr>>>24)==0)return 0;
        int intensity=(abgr>>>(left?8:0))&255;
        return intensity==0?0:(intensity<<24)|0xffffff;
    }
    /** ABGR straight-alpha source-over, for NativeImage pixels. */
    public static int over(int base,int patch){
        int a=patch>>>24;
        if(a==0)return base;
        if(a==255)return patch;
        int ba=base>>>24, back=ba*(255-a), weight=a*255+back;
        int result=((weight+127)/255)<<24;
        for(int shift=0;shift<24;shift+=8){
            int p=(patch>>>shift)&255,b=(base>>>shift)&255;
            result|=((p*a*255+b*back+weight/2)/weight)<<shift;
        }
        return result;
    }
    /** All authored steps are addressable at render-frame frequency. */
    public static int blinkPose(long elapsedMillis,int frameCount){
        long t=Math.floorMod(elapsedMillis,4700);
        if(t<4200||frameCount==0)return 0;
        double amount=Math.max(0,1-Math.abs(t-4450)/180.0);
        return (int)Math.round(amount*frameCount);
    }
    private static final int[] SPEECH={0,1,2,1,4,3,1,0,4,2,1,3,0,0};
    public static int mouthPose(long elapsedMillis,long durationMillis){
        if(elapsedMillis<0||elapsedMillis>=durationMillis)return 0;
        return SPEECH[(int)((elapsedMillis/111)%SPEECH.length)];
    }
}
