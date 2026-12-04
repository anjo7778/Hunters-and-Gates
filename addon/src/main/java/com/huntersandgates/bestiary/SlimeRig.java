package com.huntersandgates.bestiary;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.zip.InflaterInputStream;

/** Bounded, data-only CPU skinning pilot for the licensed GreenBlob source.
 * Original mesh topology, UVs, normalized weights, and sampled joint matrices
 * are preserved (with fixed-point quantization). Nothing in this client-side
 * visual data authorizes a server attack or reward.
 */
public final class SlimeRig {
    public static final int VERTICES = 803, INDICES = 4560, JOINTS = 4;
    public static final String RESOURCE = "meshes/bestiary/green_slime/part_";
    private static final int PACKED_BYTES = 18008, RAW_BYTES = 33293;
    private static final String PACKED_SHA = "5362277cc252ae3c84315b1999878b0b618dee84ef2f26d3b94b0587e62c5d96";

    public enum Clip {
        IDLE(41, true), WALK(10, true), BITE(9, false), HIT(7, false), DEATH(9, false);
        final int frames;
        final boolean loop;
        Clip(int frames, boolean loop) { this.frames=frames; this.loop=loop; }
        public int lengthTicks() { return frames-1; }
    }
    @FunctionalInterface public interface PartReader { InputStream open(int index) throws IOException; }
    public record Pose(float[] positions, float[] normals) {}

    private final float[] positions=new float[VERTICES*3], normals=new float[VERTICES*3];
    private final float[] uv=new float[VERTICES*2], weights=new float[VERTICES*JOINTS];
    private final int[] joints=new int[VERTICES*JOINTS], indices=new int[INDICES];
    private final float[][] matrices=new float[Clip.values().length][];

    private SlimeRig() {}
    public int index(int offset) { return indices[offset]; }
    public float u(int vertex) { return uv[vertex*2]; }
    public float v(int vertex) { return uv[vertex*2+1]; }

    public static SlimeRig load(PartReader reader) throws IOException {
        var packed=new ByteArrayOutputStream(PACKED_BYTES);
        for(int i=0;i<4;i++) {
            try(var stream=reader.open(i)) {
                if(stream==null) throw new IOException("Missing slime rig part "+i);
                byte[] raw=stream.readNBytes(6017);
                if(raw.length!=6016) throw new IOException("Unexpected slime part length");
                var data=JsonParser.parseString(new String(raw,StandardCharsets.UTF_8)).getAsJsonObject();
                if(data.size()!=1 || !data.has("data")) throw new IOException("Invalid slime part schema");
                byte[] bytes=Base64.getDecoder().decode(data.get("data").getAsString());
                if(bytes.length!=4502) throw new IOException("Unexpected slime binary part length");
                packed.write(bytes);
            } catch(IllegalArgumentException | IllegalStateException e) {
                throw new IOException("Malformed slime part",e);
            }
        }
        return decode(packed.toByteArray());
    }

    public static SlimeRig decode(byte[] packed) throws IOException {
        if(packed.length!=PACKED_BYTES || !sha(packed).equals(PACKED_SHA))
            throw new IOException("Unverified slime rig");
        byte[] raw;
        try(var input=new InflaterInputStream(new ByteArrayInputStream(packed))) {
            raw=input.readNBytes(RAW_BYTES+1);
        }
        if(raw.length!=RAW_BYTES) throw new IOException("Unexpected slime payload length");
        ByteBuffer b=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        if(Short.toUnsignedInt(b.getShort())!=VERTICES || Short.toUnsignedInt(b.getShort())!=INDICES)
            throw new IOException("Unexpected slime mesh counts");
        SlimeRig rig=new SlimeRig();
        for(int i=0;i<VERTICES;i++) {
            for(int j=0;j<3;j++) rig.positions[i*3+j]=b.getShort()/4096f;
            for(int j=0;j<3;j++) rig.normals[i*3+j]=b.get()/127f;
            for(int j=0;j<2;j++) rig.uv[i*2+j]=Short.toUnsignedInt(b.getShort())/65535f;
            for(int j=0;j<JOINTS;j++) {
                int index=Byte.toUnsignedInt(b.get());
                if(index>=JOINTS) throw new IOException("Invalid slime bone");
                rig.joints[i*JOINTS+j]=index;
            }
            int total=0;
            for(int j=0;j<JOINTS;j++) {
                int weight=Byte.toUnsignedInt(b.get()); total+=weight;
                rig.weights[i*JOINTS+j]=weight/255f;
            }
            if(total!=255) throw new IOException("Invalid slime skin weights");
        }
        for(int i=0;i<INDICES;i++) {
            int index=Short.toUnsignedInt(b.getShort());
            if(index>=VERTICES) throw new IOException("Invalid slime triangle index");
            rig.indices[i]=index;
        }
        for(Clip clip:Clip.values()) {
            int count=Short.toUnsignedInt(b.getShort());
            if(count!=clip.frames) throw new IOException("Unexpected slime clip length");
            float[] values=new float[count*JOINTS*12];
            for(int i=0;i<values.length;i++) values[i]=b.getShort()/4096f;
            rig.matrices[clip.ordinal()]=values;
        }
        if(b.hasRemaining()) throw new IOException("Trailing slime data");
        return rig;
    }

    private static String sha(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch(NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    /** Sample a clip in tick units. Non-looping clips hold their last pose. */
    public Pose sample(Clip clip, float ticks) {
        if(!Float.isFinite(ticks)) throw new IllegalArgumentException("Non-finite pose time");
        float end=clip.lengthTicks();
        float t=Math.max(0,ticks);
        t=clip.loop ? t%end : Math.min(end,t);
        int lo=(int)t, hi=Math.min(lo+1,clip.frames-1);
        float blend=t-lo;
        float[] source=matrices[clip.ordinal()], palette=new float[JOINTS*12];
        for(int i=0;i<palette.length;i++) {
            float a=source[lo*palette.length+i], z=source[hi*palette.length+i];
            palette[i]=a+(z-a)*blend;
        }
        // Inverse-transpose normal matrices for the nonuniformly scaled bones.
        float[] normalPalette=new float[JOINTS*9];
        for(int j=0;j<JOINTS;j++) {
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
        for(int i=0;i<VERTICES;i++) {
            int p=i*3, w=i*JOINTS;
            float x=positions[p], y=positions[p+1], z=positions[p+2];
            float nx=normals[p],ny=normals[p+1],nz=normals[p+2];
            for(int j=0;j<JOINTS;j++) {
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
