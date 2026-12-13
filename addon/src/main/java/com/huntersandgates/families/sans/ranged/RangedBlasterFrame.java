package com.huntersandgates.families.sans.ranged;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** Bounded visual frame only. A decoder, packet, node ID or appearance grants
 * no server hit, cast, cooldown or resource rights. The actual funded source
 * must own publication; this staged codec does not register a transport. */
public record RangedBlasterFrame(long revision,Vec3 anchor,List<Node> nodes,boolean fullSize) {
    public RangedBlasterFrame(long revision,Vec3 anchor,List<Node> nodes){this(revision,anchor,nodes,false);}
    public enum Phase { CHARGING,FIRING,DISSIPATING,IDLE }
    public record Node(int id,RangedBlasterGeometryPlan.Kind kind,Vec3 origin,Vec3 end,int age,int charge,Phase phase){
        public Node {
            if(id<0||kind==null||!point(origin)||!point(end)||origin.distanceToSqr(end)>128.001*128.001
                    ||age<0||age>2400||charge<2||charge>240||phase==null
                    ||phase==Phase.CHARGING&&age>=charge||(phase==Phase.FIRING||phase==Phase.IDLE)&&age<charge)
                throw new IllegalArgumentException("Invalid bounded presentation node");
        }
        public double beamWidth(){return kind.beamWidth;}
    }
    private static final int STRIDE=11,QUANTIZATION=4096;
    public RangedBlasterFrame {
        if(revision<0||!point(anchor)||nodes==null||nodes.size()>72)throw new IllegalArgumentException("Invalid bounded presentation frame");
        nodes=List.copyOf(nodes);var ids=new HashSet<Integer>();
        // A packed coordinate rounds by at most half a 1/4096-block cell.
        // This tolerance is COSMETIC ONLY; the server trace stays exact.
        for(var node:nodes)if(node==null||!ids.add(node.id())||anchor.distanceToSqr(node.origin())>128.001*128.001
                ||anchor.distanceToSqr(node.end())>128.001*128.001)throw new IllegalArgumentException("Unbounded/duplicate presentation node");
    }
    private static boolean point(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)
            &&Math.abs(p.x)<=30_000_000&&Math.abs(p.y)<=30_000_000&&Math.abs(p.z)<=30_000_000;}
    private static int encode(double offset){
        if(!Double.isFinite(offset)||Math.abs(offset)>128.001)throw new IllegalArgumentException("Unbounded presentation offset");
        return (int)Math.round(offset*QUANTIZATION);
    }
    private static Vec3 position(int[] raw,int index,Vec3 anchor){
        for(int i=0;i<3;i++)if(Math.abs((long)raw[index+i])>128L*QUANTIZATION+5)throw new IllegalArgumentException("Unbounded native packed coordinate");
        return anchor.add(raw[index]/(double)QUANTIZATION,raw[index+1]/(double)QUANTIZATION,raw[index+2]/(double)QUANTIZATION);
    }
    public CompoundTag encode(){
        var tag=new CompoundTag();tag.putInt("schema",fullSize?2:1);tag.putLong("revision",revision);
        if(fullSize)tag.putBoolean("fullSize",true);
        tag.putDouble("x",anchor.x);tag.putDouble("y",anchor.y);tag.putDouble("z",anchor.z);
        var raw=new int[nodes.size()*STRIDE];int n=0;
        for(var node:nodes){
            raw[n++]=node.id();var from=node.origin().subtract(anchor);var to=node.end().subtract(anchor);
            raw[n++]=encode(from.x);raw[n++]=encode(from.y);raw[n++]=encode(from.z);
            raw[n++]=encode(to.x);raw[n++]=encode(to.y);raw[n++]=encode(to.z);
            raw[n++]=node.age();raw[n++]=node.charge();raw[n++]=node.kind()==RangedBlasterGeometryPlan.Kind.STANDARD?0:1;
            raw[n++]=switch(node.phase()){case CHARGING->0;case FIRING->1;case DISSIPATING->2;case IDLE->3;};
        }
        tag.putIntArray("nodes",raw);return tag;
    }
    public static Optional<RangedBlasterFrame> decode(CompoundTag tag){
        if(tag==null)return Optional.empty();
        try{
            if(!tag.contains("schema",Tag.TAG_INT))return Optional.empty();
            boolean fullSize=tag.getInt("schema")==2;
            if(fullSize){
                if(!tag.getAllKeys().equals(Set.of("schema","revision","x","y","z","nodes","fullSize"))
                        ||!tag.contains("fullSize",Tag.TAG_BYTE)||tag.getByte("fullSize")!=1)return Optional.empty();
            }else if(tag.getInt("schema")!=1||!tag.getAllKeys().equals(Set.of("schema","revision","x","y","z","nodes")))return Optional.empty();
            if(!tag.contains("revision",Tag.TAG_LONG)
                    ||!tag.contains("x",Tag.TAG_DOUBLE)||!tag.contains("y",Tag.TAG_DOUBLE)||!tag.contains("z",Tag.TAG_DOUBLE)
                    ||!tag.contains("nodes",Tag.TAG_INT_ARRAY))return Optional.empty();
            int[] raw=tag.getIntArray("nodes");if(raw.length%STRIDE!=0||raw.length>72*STRIDE)return Optional.empty();
            var anchor=new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"));var nodes=new ArrayList<Node>();
            for(int n=0;n<raw.length;n+=STRIDE){
                var kind=switch(raw[n+9]){case 0->RangedBlasterGeometryPlan.Kind.STANDARD;case 1->RangedBlasterGeometryPlan.Kind.TITAN;
                    default->throw new IllegalArgumentException("Unknown blaster visual kind");};
                var phase=switch(raw[n+10]){case 0->Phase.CHARGING;case 1->Phase.FIRING;case 2->Phase.DISSIPATING;case 3->Phase.IDLE;
                    default->throw new IllegalArgumentException("Unknown blaster visual phase");};
                nodes.add(new Node(raw[n],kind,position(raw,n+1,anchor),position(raw,n+4,anchor),raw[n+7],raw[n+8],phase));
            }
            return Optional.of(new RangedBlasterFrame(tag.getLong("revision"),anchor,nodes,fullSize));
        }catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}
