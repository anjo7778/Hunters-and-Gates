package com.huntersandgates.appearance;

import com.huntersandgates.appearance.EffectMesh.Point;
import java.util.List;
import java.util.Objects;

/** Small authored UV surface, with validated immutable local geometry. */
public record EquipmentUvMesh(List<Face> faces) {
    public static final int MAX_FACES=256;
    public EquipmentUvMesh {
        Objects.requireNonNull(faces);
        if(faces.isEmpty()||faces.size()>MAX_FACES)throw new IllegalArgumentException("Invalid equipment surface size");
        faces=List.copyOf(faces);
    }
    public record Vertex(Point position,float u,float v){
        public Vertex{
            if(position==null||!position.valid()||!Float.isFinite(u)||!Float.isFinite(v)
                    ||u<0||u>1||v<0||v>1)throw new IllegalArgumentException("Invalid surface vertex");
        }
    }
    public record Face(Vertex a,Vertex b,Vertex c,Vertex d){
        public Face{
            Objects.requireNonNull(a);Objects.requireNonNull(b);
            Objects.requireNonNull(c);Objects.requireNonNull(d);
            if(b.position().sub(a.position()).cross(c.position().sub(a.position())).unit().lengthSquared()<.5)
                throw new IllegalArgumentException("Degenerate equipment surface");
        }
        public Point normal(){return b.position().sub(a.position()).cross(c.position().sub(a.position())).unit();}
        public List<Vertex> vertices(){return List.of(a,b,c,d);}
    }
    private static Vertex vertex(double x,double y,double z,float u,float v){
        return new Vertex(new Point(x,y,z),u,v);
    }
    /**
     * Original three-face armor-panel sample, not a wearable vanilla model.
     * Its UVs map continuously across the dedicated 64x64 material/rune masks.
     * Front faces toward local negative Z. The outer edges are beveled back.
     */
    public static EquipmentUvMesh plateSample(){
        Vertex[] top={vertex(-.48,.48,.12,0,0),vertex(-.30,.56,0,.20f,0),
                vertex(.30,.56,0,.80f,0),vertex(.48,.48,.12,1,0)};
        Vertex[] bottom={vertex(-.34,-.45,.12,0,1),vertex(-.23,-.53,0,.20f,1),
                vertex(.23,-.53,0,.80f,1),vertex(.34,-.45,.12,1,1)};
        return new EquipmentUvMesh(List.of(
                new Face(top[0],top[1],bottom[1],bottom[0]),
                new Face(top[1],top[2],bottom[2],bottom[1]),
                new Face(top[2],top[3],bottom[3],bottom[2])));
    }
}
