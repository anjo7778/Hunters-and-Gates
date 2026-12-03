package com.huntersandgates.appearance;

import com.google.gson.*;
import java.util.*;

/** Bounded converted artist geometry. Animation sampling reuses caller-owned arrays. */
public final class CreatureMesh {
    public record Clip(double duration,float[][] frames){}
    public final float[] vertices,weights;
    public final int[] joints,triangles,colors;
    public final int jointCount;
    private final Map<String,Clip> clips;
    private CreatureMesh(float[] vertices,float[] weights,int[] joints,int[] triangles,int[] colors,int jointCount,Map<String,Clip> clips){
        this.vertices=vertices;this.weights=weights;this.joints=joints;this.triangles=triangles;this.colors=colors;this.jointCount=jointCount;this.clips=Map.copyOf(clips);
    }
    public int vertexCount(){return vertices.length/3;}
    public int triangleCount(){return colors.length;}
    public Set<String> animations(){return clips.keySet();}
    public static CreatureMesh read(JsonObject root){
        if(root.get("schema").getAsInt()!=1||root.has("texture"))throw new IllegalArgumentException("Unsupported reviewed creature format");
        int count=root.getAsJsonArray("vertices").size(),bones=root.get("joint_count").getAsInt();
        if(count<1||count>12000||bones<1||bones>64)throw new IllegalArgumentException("Creature geometry exceeds its budget");
        float[] vertices=floats(root.getAsJsonArray("vertices"),count,3,64),weights=floats(root.getAsJsonArray("weights"),count,4,1);
        var jointRows=root.getAsJsonArray("joints");if(jointRows.size()!=count)throw new IllegalArgumentException("Missing skin weights");int[] joints=new int[count*4];
        for(int i=0;i<count;i++){
            var row=jointRows.get(i).getAsJsonArray();if(row.size()!=4)throw new IllegalArgumentException("Four skin influences required");float total=0;
            for(int j=0;j<4;j++){int n=row.get(j).getAsInt();if(n<0||n>=bones||weights[i*4+j]<0)throw new IllegalArgumentException("Invalid skin influence");joints[i*4+j]=n;total+=weights[i*4+j];}
            if(Math.abs(total-1)>.005)throw new IllegalArgumentException("Skin weights must be normalized");
        }
        var faces=root.getAsJsonArray("triangles");if(faces.isEmpty()||faces.size()>10000)throw new IllegalArgumentException("Triangle budget exceeded");
        int[] triangles=new int[faces.size()*3],colors=new int[faces.size()];
        for(int i=0;i<faces.size();i++){
            var row=faces.get(i).getAsJsonArray();if(row.size()!=4)throw new IllegalArgumentException("Invalid material face");
            for(int j=0;j<3;j++){int n=row.get(j).getAsInt();if(n<0||n>=count)throw new IllegalArgumentException("Triangle index out of bounds");triangles[i*3+j]=n;}
            colors[i]=row.get(3).getAsInt();if(colors[i]<0||colors[i]>0xffffff)throw new IllegalArgumentException("Invalid material color");
        }
        var animations=root.getAsJsonObject("animations");if(!animations.keySet().equals(Set.of("idle","walk","attack")))throw new IllegalArgumentException("Only reviewed useful animation clips are supported");
        var clips=new HashMap<String,Clip>();
        for(var entry:animations.entrySet()){
            var object=entry.getValue().getAsJsonObject();double duration=object.get("duration").getAsDouble();var frames=object.getAsJsonArray("frames");
            if(!Double.isFinite(duration)||duration<=0||duration>30||frames.size()<2||frames.size()>601)throw new IllegalArgumentException("Animation sample budget exceeded");
            var data=new float[frames.size()][];
            for(int i=0;i<data.length;i++)data[i]=row(frames.get(i).getAsJsonArray(),bones*12,1000);
            clips.put(entry.getKey(),new Clip(duration,data));
        }
        return new CreatureMesh(vertices,weights,joints,triangles,colors,bones,clips);
    }
    /** Matrix frames already contain the original glTF joint hierarchy and inverse bind transforms. */
    public void pose(String animation,double seconds,float[] output,float[] matrices){
        var clip=clips.get(animation);if(clip==null||!Double.isFinite(seconds)||seconds<0||output.length<vertices.length||matrices.length<jointCount*12)throw new IllegalArgumentException("Invalid creature pose request");
        double phase=animation.equals("attack")?Math.min(seconds,clip.duration()):seconds%clip.duration();double sample=phase/clip.duration()*(clip.frames().length-1);
        int first=Math.min(clip.frames().length-1,(int)sample),second=Math.min(clip.frames().length-1,first+1);float alpha=(float)(sample-first);
        for(int i=0;i<jointCount*12;i++)matrices[i]=clip.frames()[first][i]+(clip.frames()[second][i]-clip.frames()[first][i])*alpha;
        for(int vertex=0;vertex<vertexCount();vertex++){
            int v=vertex*3,w=vertex*4;float x=vertices[v],y=vertices[v+1],z=vertices[v+2],px=0,py=0,pz=0;
            for(int influence=0;influence<4;influence++){
                float weight=weights[w+influence];if(weight<=0)continue;int m=joints[w+influence]*12;
                px+=(matrices[m]*x+matrices[m+1]*y+matrices[m+2]*z+matrices[m+3])*weight;
                py+=(matrices[m+4]*x+matrices[m+5]*y+matrices[m+6]*z+matrices[m+7])*weight;
                pz+=(matrices[m+8]*x+matrices[m+9]*y+matrices[m+10]*z+matrices[m+11])*weight;
            }
            output[v]=px;output[v+1]=py;output[v+2]=pz;
        }
    }
    private static float[] floats(JsonArray values,int rows,int width,float maximum){
        if(values.size()!=rows)throw new IllegalArgumentException("Missing creature attributes");var result=new float[rows*width];
        for(int i=0;i<rows;i++)System.arraycopy(row(values.get(i).getAsJsonArray(),width,maximum),0,result,i*width,width);return result;
    }
    private static float[] row(JsonArray values,int length,float maximum){
        if(values.size()!=length)throw new IllegalArgumentException("Invalid creature attribute width");var result=new float[length];
        for(int i=0;i<length;i++){float f=values.get(i).getAsFloat();if(!Float.isFinite(f)||Math.abs(f)>maximum)throw new IllegalArgumentException("Non-finite or excessive creature attribute");result[i]=f;}return result;
    }
}
