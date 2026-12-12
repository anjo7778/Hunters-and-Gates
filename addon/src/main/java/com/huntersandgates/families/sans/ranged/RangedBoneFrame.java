package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.phys.Vec3;

/** Strict bounded presentation only; decoded frames confer no combat rights. */
public record RangedBoneFrame(long revision,Vec3 anchor,List<Node> nodes) {
    public record Node(int id,RangedBoneProgram.Kind kind,RangedBoneProgram.Color color,Vec3 base,Vec3 tip,boolean charging){
        public Node {if(id<0||id>=384||kind==null||color==null||!point(base)||!point(tip)||base.distanceToSqr(tip)>64)throw new IllegalArgumentException("Invalid bone visual");}
    }
    public RangedBoneFrame {
        if(revision<0||!point(anchor)||nodes==null||nodes.size()>384)throw new IllegalArgumentException("Invalid bone frame");
        nodes=List.copyOf(nodes);var ids=new HashSet<Integer>();
        for(var node:nodes)if(node==null||!ids.add(node.id())||!within(anchor,node.base())||!within(anchor,node.tip()))throw new IllegalArgumentException("Unbounded/duplicate bone visual");
    }
    private static boolean point(Vec3 p){return p!=null&&Double.isFinite(p.lengthSqr())&&Math.abs(p.x)<=30_000_000&&Math.abs(p.y)<=30_000_000&&Math.abs(p.z)<=30_000_000;}
    private static boolean within(Vec3 a,Vec3 b){return a.distanceToSqr(b)<=128.001*128.001;}
    private static final int STRIDE=10,Q=4096;
    private static int pack(double value){if(!Double.isFinite(value)||Math.abs(value)>128.001)throw new IllegalArgumentException("Bone visual offset");return (int)Math.round(value*Q);}
    public CompoundTag encode(){
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putLong("revision",revision);tag.putDouble("x",anchor.x);tag.putDouble("y",anchor.y);tag.putDouble("z",anchor.z);
        var raw=new int[nodes.size()*STRIDE];int n=0;
        for(var node:nodes){var a=node.base().subtract(anchor);var b=node.tip().subtract(anchor);
            raw[n++]=node.id();raw[n++]=node.kind().ordinal();raw[n++]=node.color().ordinal();raw[n++]=node.charging()?1:0;
            raw[n++]=pack(a.x);raw[n++]=pack(a.y);raw[n++]=pack(a.z);raw[n++]=pack(b.x);raw[n++]=pack(b.y);raw[n++]=pack(b.z);
        }
        tag.putIntArray("nodes",raw);return tag;
    }
    private static Vec3 unpack(int[] raw,int n,Vec3 anchor){
        for(int i=0;i<3;i++)if(Math.abs((long)raw[n+i])>128L*Q+5)throw new IllegalArgumentException("Unbounded packed bone visual");
        return anchor.add(raw[n]/(double)Q,raw[n+1]/(double)Q,raw[n+2]/(double)Q);
    }
    public static Optional<RangedBoneFrame> decode(CompoundTag tag){
        try{
            if(tag==null||!tag.getAllKeys().equals(Set.of("schema","revision","x","y","z","nodes"))||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1
                    ||!tag.contains("revision",Tag.TAG_LONG)||!tag.contains("x",Tag.TAG_DOUBLE)||!tag.contains("y",Tag.TAG_DOUBLE)||!tag.contains("z",Tag.TAG_DOUBLE)||!tag.contains("nodes",Tag.TAG_INT_ARRAY))return Optional.empty();
            var raw=tag.getIntArray("nodes");if(raw.length%STRIDE!=0||raw.length>384*STRIDE)return Optional.empty();
            var anchor=new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"));var nodes=new ArrayList<Node>();
            for(int n=0;n<raw.length;n+=STRIDE){
                if(raw[n+1]<0||raw[n+1]>=RangedBoneProgram.Kind.values().length||raw[n+2]<0||raw[n+2]>=RangedBoneProgram.Color.values().length||raw[n+3]<0||raw[n+3]>1)return Optional.empty();
                nodes.add(new Node(raw[n],RangedBoneProgram.Kind.values()[raw[n+1]],RangedBoneProgram.Color.values()[raw[n+2]],unpack(raw,n+4,anchor),unpack(raw,n+7,anchor),raw[n+3]==1));
            }
            return Optional.of(new RangedBoneFrame(tag.getLong("revision"),anchor,nodes));
        }catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}
