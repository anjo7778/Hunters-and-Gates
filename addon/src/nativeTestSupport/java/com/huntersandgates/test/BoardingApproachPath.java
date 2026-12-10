package com.huntersandgates.test;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded test-input guidance through loaded, supported terrain. This produces
 * waypoints only; native player physics and the original native door admission
 * still decide every movement and boarding outcome. Never requests a chunk.
 */
public final class BoardingApproachPath {
    private static final int RADIUS=64, MAX_EXPANSIONS=4096;
    private static final double EPS=1e-5;
    private record Key(int x,int z,long height) {}
    private record Node(Key key,Vec3 feet) {}
    private record Entry(Node node,double cost,double score) {}
    private BoardingApproachPath() {}
    public static Optional<List<Vec3>> find(BlockGetter world,Predicate<BlockPos> loaded,Vec3 from,Vec3 door,
            double width,double height,Predicate<BlockState> platform) {
        return find(world,loaded,from,door,width,height,platform,false);
    }
    /** Flat controlled routes must search around decorations rather than choose
     * a shorter raised path that their caller cannot execute. */
    public static Optional<List<Vec3>> findFlat(BlockGetter world,Predicate<BlockPos> loaded,Vec3 from,Vec3 door,
            double width,double height,Predicate<BlockState> platform) {
        return find(world,loaded,from,door,width,height,platform,true);
    }
    private static Optional<List<Vec3>> find(BlockGetter world,Predicate<BlockPos> loaded,Vec3 from,Vec3 door,
            double width,double height,Predicate<BlockState> platform,boolean flat) {
        return find(world,loaded,from,door,width,height,platform,flat,p->true,(a,b)->true,false);
    }
    /** Search only caller-admissible standing nodes and actual executable edges,
     * including a safe initial alignment when the current cell center is blocked. */
    public static Optional<List<Vec3>> findConstrained(BlockGetter world,Predicate<BlockPos> loaded,Vec3 from,Vec3 door,
            double width,double height,Predicate<BlockState> platform,boolean flat,Predicate<Vec3> standing,
            java.util.function.BiPredicate<Vec3,Vec3> edge){
        return find(world,loaded,from,door,width,height,platform,flat,standing,edge,true);
    }
    public static Optional<List<Vec3>> findConstrained(BlockGetter world,Predicate<BlockPos> loaded,Vec3 from,Vec3 door,
            double width,double height,Predicate<BlockState> platform,boolean flat,Predicate<Vec3> standing,
            java.util.function.BiPredicate<Vec3,Vec3> edge,double maximumRise){
        return find(world,loaded,from,door,width,height,platform,flat,standing,edge,true,maximumRise);
    }
    private static Optional<List<Vec3>> find(BlockGetter world,Predicate<BlockPos> loaded,Vec3 from,Vec3 door,
            double width,double height,Predicate<BlockState> platform,boolean flat,Predicate<Vec3> standing,
            java.util.function.BiPredicate<Vec3,Vec3> edge,boolean align){
        return find(world,loaded,from,door,width,height,platform,flat,standing,edge,align,1.01);
    }
    private static Optional<List<Vec3>> find(BlockGetter world,Predicate<BlockPos> loaded,Vec3 from,Vec3 door,
            double width,double height,Predicate<BlockState> platform,boolean flat,Predicate<Vec3> standing,
            java.util.function.BiPredicate<Vec3,Vec3> edge,boolean align,double maximumRise){
        if (!finite(from)||!finite(door)||!Double.isFinite(width)||!Double.isFinite(height)
                ||width<=0||width>2||height<=0||height>4||!Double.isFinite(maximumRise)||maximumRise<1||maximumRise>2.5
                ||from.distanceToSqr(door)>RADIUS*RADIUS) return Optional.empty();
        int sx=(int)Math.floor(from.x),sz=(int)Math.floor(from.z),low=(int)Math.floor(Math.min(from.y,door.y))-6;
        int high=(int)Math.ceil(Math.max(from.y,door.y))+2;
        if(high-low>16) return Optional.empty();
        Map<Long,List<Node>> surfaces=new HashMap<>();
        java.util.function.BiFunction<Integer,Integer,List<Node>> column=(x,z)->surfaces.computeIfAbsent(BlockPos.asLong(x,0,z),ignored->{
            if(Math.abs(x-sx)>RADIUS||Math.abs(z-sz)>RADIUS||!loaded.test(new BlockPos(x,low,z)))return List.of();
            var result=new ArrayList<Node>();
            for(int y=low;y<=high;y++){
                var floor=new BlockPos(x,y,z);var state=world.getBlockState(floor);
                if(!state.getFluidState().isEmpty()||state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CACTUS)||state.is(Blocks.POWDER_SNOW))continue;
                var shape=state.getCollisionShape(world,floor);if(shape.isEmpty())continue;
                double at=y+shape.max(Direction.Axis.Y);var feet=new Vec3(x+.5,at,z+.5);
                if(flat&&Math.abs(at-from.y)>1e-6)continue;
                if(clear(world,loaded,feet,width,height)&&standing.test(feet)) result.add(new Node(new Key(x,z,Math.round(at*4096)),feet));
            }
            return List.copyOf(result);
        });
        var starts=new ArrayList<Node>();
        int alignment=align?1:0;
        for(int x=sx-alignment;x<=sx+alignment;x++)for(int z=sz-alignment;z<=sz+alignment;z++)
            column.apply(x,z).stream().filter(n->Math.abs(n.feet.y-from.y)<.65&&edge.test(from,n.feet)).forEach(starts::add);
        if(starts.isEmpty())return Optional.empty();
        if(!align){var nearest=starts.stream().min(Comparator.comparingDouble(n->n.feet.distanceToSqr(from))).orElseThrow();starts.clear();starts.add(nearest);}
        Set<Key> goals=new HashSet<>();
        int dx=(int)Math.floor(door.x),dz=(int)Math.floor(door.z);
        for(int x=dx-2;x<=dx+2;x++)for(int z=dz-2;z<=dz+2;z++)for(var n:column.apply(x,z)){
            var below=BlockPos.containing(n.feet.add(0,-EPS,0));
            if(Math.abs(n.feet.y-door.y)<.65&&horizontal(n.feet,door)<=1.8*1.8&&platform.test(world.getBlockState(below)))goals.add(n.key);
        }
        if(goals.isEmpty())return Optional.empty();
        var queue=new PriorityQueue<Entry>(Comparator.comparingDouble(Entry::score).thenComparingDouble(Entry::cost)
                .thenComparingInt(e->e.node.key.x).thenComparingInt(e->e.node.key.z));
        Map<Key,Double> costs=new HashMap<>();Map<Key,Node> previous=new HashMap<>();
        for(var start:starts){double cost=align?start.feet.distanceTo(from):0;costs.put(start.key,cost);queue.add(new Entry(start,cost,cost+heuristic(start.feet,door)));}
        int expanded=0;
        while(!queue.isEmpty()&&expanded++<MAX_EXPANSIONS){
            var e=queue.remove();if(e.cost>costs.getOrDefault(e.node.key,Double.POSITIVE_INFINITY)+EPS)continue;
            if(goals.contains(e.node.key)){
                var path=new ArrayList<Vec3>();Node at=e.node;
                while(at!=null){path.add(at.feet);at=previous.get(at.key);if(path.size()>256)return Optional.empty();}
                Collections.reverse(path);return Optional.of(List.copyOf(path));
            }
            for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST))
                for(var next:column.apply(e.node.key.x+facing.getStepX(),e.node.key.z+facing.getStepZ())){
                    double rise=next.feet.y-e.node.feet.y;
                    // A real ordinary step/jump or stair descent only. A gap
                    // several blocks below the starting jetbridge is no edge.
                    if(rise>maximumRise||rise< -maximumRise)continue;
                    boolean passage=true;
                    for(int sample=1;sample<4;sample++){
                        var midpoint=e.node.feet.lerp(next.feet,sample/4.0);
                        midpoint=new Vec3(midpoint.x,Math.max(e.node.feet.y,next.feet.y),midpoint.z);
                        if(!clear(world,loaded,midpoint,width,height)){passage=false;break;}
                    }
                    if(!passage||!edge.test(e.node.feet,next.feet))continue;
                    double cost=e.cost+1+Math.abs(rise)*.25;
                    if(cost+EPS>=costs.getOrDefault(next.key,Double.POSITIVE_INFINITY))continue;
                    costs.put(next.key,cost);previous.put(next.key,e.node);
                    queue.add(new Entry(next,cost,cost+heuristic(next.feet,door)));
                }
        }
        return Optional.empty();
    }
    public static boolean supported(BlockGetter world,Predicate<BlockPos> loaded,Vec3 feet,double width,double height){
        if(!finite(feet)||!clear(world,loaded,feet,width,height))return false;
        var at=BlockPos.containing(feet.add(0,-EPS,0));if(!loaded.test(at))return false;
        var state=world.getBlockState(at);var shape=state.getCollisionShape(world,at);
        return state.getFluidState().isEmpty()&&!shape.isEmpty()&&Math.abs(at.getY()+shape.max(Direction.Axis.Y)-feet.y)<.02;
    }
    private static boolean clear(BlockGetter world,Predicate<BlockPos> loaded,Vec3 feet,double width,double height){
        var body=new AABB(feet.x-width/2+EPS,feet.y+EPS,feet.z-width/2+EPS,
                feet.x+width/2-EPS,feet.y+height-EPS,feet.z+width/2-EPS);
        for(var pos:BlockPos.betweenClosed((int)Math.floor(body.minX),(int)Math.floor(body.minY),(int)Math.floor(body.minZ),
                (int)Math.floor(body.maxX),(int)Math.floor(body.maxY),(int)Math.floor(body.maxZ))){
            if(!loaded.test(pos))return false;
            var state=world.getBlockState(pos);if(!state.getFluidState().isEmpty())return false;
            for(var box:state.getCollisionShape(world,pos).toAabbs())if(body.intersects(box.move(pos)))return false;
        }
        return true;
    }
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static double horizontal(Vec3 a,Vec3 b){double x=a.x-b.x,z=a.z-b.z;return x*x+z*z;}
    private static double heuristic(Vec3 from,Vec3 to){return Math.abs(from.x-to.x)+Math.abs(from.z-to.z);}
}
