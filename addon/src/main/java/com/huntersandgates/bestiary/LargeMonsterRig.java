package com.huntersandgates.bestiary;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.zip.InflaterInputStream;

/** Data-only skinning for the two reviewed original rigs. Visuals never own attacks. */
public final class LargeMonsterRig {
    public enum Clip {
        IDLE(true), MOVE(true), ATTACK(false), HIT(false), DEATH(false);
        final boolean loop;
        Clip(boolean loop){this.loop=loop;}
    }
    public record Spec(String id,int vertices,int triangles,int joints,List<Integer> frames,
                       int rawBytes,String rawSha,String atlasSha) {
        public Spec {
            frames=List.copyOf(frames);
            if(!id.matches("[a-z0-9_]+") || vertices<1 || vertices>8192 || triangles<1
                || triangles>12000 || joints<1 || joints>64 || frames.size()!=5
                || frames.stream().anyMatch(n->n<2||n>241)
                || !rawSha.matches("[a-f0-9]{64}") || !atlasSha.matches("[a-f0-9]{64}"))
                throw new IllegalArgumentException("Invalid monster rig specification");
            int expected=4+21*vertices+6*triangles+frames.stream().mapToInt(n->2+n*joints*24).sum();
            if(expected!=rawBytes || rawBytes>1_000_000)throw new IllegalArgumentException("Unexpected rig byte count");
        }
        public int indices(){return triangles*3;}
        public int length(Clip clip){return frames.get(clip.ordinal())-1;}
    }
    public static final Spec ORC=new Spec("orc_warrior",4382,7344,43,List.of(21,21,19,13,17),230012,
        "c26252d626aa5fed69d0a2cff86310aa9e9fcb2943895ee03c10dab29d858f83",
        "b970ed1359ce749fd81a8395d58ff5f3044d843213e17fb94b97892d417c0af9");
    public static final Spec DRAGON=new Spec("young_dragon",2740,4562,13,List.of(25,18,25,11,15),114254,
        "f651b961e1e11c8c65b0b4bd8da7c9245efbd5d5b5e8f8d8e50d0ac2ee321869",
        "ce8ee9c55f5eb7249372c033d1fd2a35381d4eeed2eea971997067694455eb04");
    public record Pose(float[] positions,float[] normals){}
    private final Spec spec;
    private final float[] positions,normals,uv,weights;
    private final int[] joints,indices;
    private final float[][] matrices=new float[5][];
    private LargeMonsterRig(Spec spec){
        this.spec=spec;
        positions=new float[spec.vertices()*3];normals=new float[positions.length];
        uv=new float[spec.vertices()*2];weights=new float[spec.vertices()*4];
        joints=new int[weights.length];indices=new int[spec.indices()];
    }
    public Spec spec(){return spec;}
    public int index(int offset){return indices[offset];}
    public float u(int vertex){return uv[vertex*2];}
    public float v(int vertex){return uv[vertex*2+1];}
    public static LargeMonsterRig load(Spec spec,InputStream packed,InputStream texture)throws IOException{
        Objects.requireNonNull(spec);
        byte[] image=texture.readNBytes(1_000_001);
        if(image.length>1_000_000||!sha(image).equals(spec.atlasSha()))throw new IOException("Unverified monster atlas");
        byte[] compressed=packed.readNBytes(512_001);
        if(compressed.length==0||compressed.length>512_000)throw new IOException("Invalid compressed monster rig size");
        byte[] raw;
        try(var in=new InflaterInputStream(new ByteArrayInputStream(compressed))){
            raw=in.readNBytes(spec.rawBytes()+1);
        }
        return decode(spec,raw);
    }
    public static LargeMonsterRig decode(Spec spec,byte[] raw)throws IOException{
        if(raw.length!=spec.rawBytes()||!sha(raw).equals(spec.rawSha()))throw new IOException("Unverified monster rig");
        var b=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        if(Short.toUnsignedInt(b.getShort())!=spec.vertices()||Short.toUnsignedInt(b.getShort())!=spec.indices())
            throw new IOException("Unexpected monster topology");
        var rig=new LargeMonsterRig(spec);
        for(int i=0;i<spec.vertices();i++){
            for(int j=0;j<3;j++)rig.positions[i*3+j]=b.getShort()/4096f;
            for(int j=0;j<3;j++)rig.normals[i*3+j]=b.get()/127f;
            for(int j=0;j<2;j++)rig.uv[i*2+j]=Short.toUnsignedInt(b.getShort())/65535f;
            for(int j=0;j<4;j++){
                int n=Byte.toUnsignedInt(b.get());
                if(n>=spec.joints())throw new IOException("Invalid monster joint");
                rig.joints[i*4+j]=n;
            }
            int total=0;
            for(int j=0;j<4;j++){int w=Byte.toUnsignedInt(b.get());total+=w;rig.weights[i*4+j]=w/255f;}
            if(total!=255)throw new IOException("Invalid skin weights");
        }
        for(int i=0;i<spec.indices();i++){
            int n=Short.toUnsignedInt(b.getShort());
            if(n>=spec.vertices())throw new IOException("Invalid monster index");
            rig.indices[i]=n;
        }
        for(var clip:Clip.values()){
            int n=Short.toUnsignedInt(b.getShort());
            if(n!=spec.frames().get(clip.ordinal()))throw new IOException("Unexpected animation length");
            float[] m=new float[n*spec.joints()*12];
            for(int i=0;i<m.length;i++)m[i]=b.getShort()/4096f;
            rig.matrices[clip.ordinal()]=m;
        }
        if(b.hasRemaining())throw new IOException("Trailing rig bytes");
        return rig;
    }
    private static String sha(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }

    /** Sample a clip in tick units. Non-looping clips hold their last pose. */
    public Pose sample(Clip clip, float ticks) {
        if(!Float.isFinite(ticks)) throw new IllegalArgumentException("Non-finite pose time");
        int frames=spec.frames().get(clip.ordinal());
        float end=frames-1;
        float t=Math.max(0,ticks);
        t=clip.loop ? t%end : Math.min(end,t);
        int lo=(int)t, hi=Math.min(lo+1,frames-1);
        float blend=t-lo;
        float[] source=matrices[clip.ordinal()], palette=new float[spec.joints()*12];
        for(int i=0;i<palette.length;i++) {
            float a=source[lo*palette.length+i], z=source[hi*palette.length+i];
            palette[i]=a+(z-a)*blend;
        }
        // Inverse-transpose normal matrices for the nonuniformly scaled bones.
        float[] normalPalette=new float[spec.joints()*9];
        for(int j=0;j<spec.joints();j++) {
            int k=j*12, m=j*9;
            float a=palette[k],b=palette[k+1],c=palette[k+2];
            float d=palette[k+4],e=palette[k+5],f=palette[k+6];
            float g=palette[k+8],h=palette[k+9],i=palette[k+10];
            float det=a*(e*i-f*h)-b*(d*i-f*g)+c*(d*h-e*g);
            if(Math.abs(det)<1e-6f) {
                normalPalette[m]=a;normalPalette[m+1]=b;normalPalette[m+2]=c;
                normalPalette[m+3]=d;normalPalette[m+4]=e;normalPalette[m+5]=f;
                normalPalette[m+6]=g;normalPalette[m+7]=h;normalPalette[m+8]=i;
            } else {
                float inv=1/det;
                normalPalette[m]=(e*i-f*h)*inv;normalPalette[m+1]=(f*g-d*i)*inv;normalPalette[m+2]=(d*h-e*g)*inv;
                normalPalette[m+3]=(c*h-b*i)*inv;normalPalette[m+4]=(a*i-c*g)*inv;normalPalette[m+5]=(b*g-a*h)*inv;
                normalPalette[m+6]=(b*f-c*e)*inv;normalPalette[m+7]=(c*d-a*f)*inv;normalPalette[m+8]=(a*e-b*d)*inv;
            }
        }
        float[] xyz=new float[positions.length], norm=new float[normals.length];
        for(int i=0;i<spec.vertices();i++) {
            int p=i*3, w=i*4;
            float x=positions[p], y=positions[p+1], z=positions[p+2];
            float nx=normals[p],ny=normals[p+1],nz=normals[p+2];
            for(int j=0;j<4;j++) {
                float weight=weights[w+j];
                if(weight==0) continue;
                int k=joints[w+j]*12, n=joints[w+j]*9;
                for(int row=0;row<3;row++) {
                    int r=k+row*4, nr=n+row*3;
                    xyz[p+row]+=weight*(palette[r]*x+palette[r+1]*y+palette[r+2]*z+palette[r+3]);
                    norm[p+row]+=weight*(normalPalette[nr]*nx+normalPalette[nr+1]*ny+normalPalette[nr+2]*nz);
                }
            }
            float length=(float)Math.sqrt(norm[p]*norm[p]+norm[p+1]*norm[p+1]+norm[p+2]*norm[p+2]);
            if(length<1e-6f) {norm[p]=0;norm[p+1]=1;norm[p+2]=0;}
            else for(int j=0;j<3;j++) norm[p+j]/=length;
        }
        return new Pose(xyz,norm);
    }

}
