package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.*;
import net.minecraft.core.BlockPos;

/** Bounded native block coordinates beneath original frozen road columns.
 * Geometry alone does not construct, energize, fill or commission a network.
 * Interior plant/meter branches and the actual writer/observation owner are
 * separate admission obligations. No chunks or mutable world are accessed. */
public final class MunicipalConduitGeometry {
    public enum Channel {
        ELECTRICITY(2,"minecraft:copper_block"),WATER(4,"minecraft:iron_block");
        private final int depth;private final String material;
        Channel(int depth,String material){this.depth=depth;this.material=material;}
        public int depth(){return depth;}public String material(){return material;}
    }
    public static final int MAX_CELLS=2*MunicipalDistributionRoutes.MAX_ROUTE_BLOCKS+1;
    public static final int MAX_CHUNK_REFERENCES=2_000_000;
    public record Cell(BlockPos position,Channel channel){public Cell{position=position.immutable();Objects.requireNonNull(channel);}}
    private final MunicipalDistributionRoutes.Plan routes;
    private final RoadConstructionPlan roads;
    private final Map<RoadConstructionPlan.Vertex,Integer> indices;
    private final Set<RoadConstructionPlan.Span> spans;
    private final Map<Long,List<RoadConstructionPlan.Span>> chunks;
    private final Map<Long,List<RoadConstructionPlan.Vertex>> terminals;
    private final Map<Long,List<Cell>> handoffs;
    public MunicipalConduitGeometry(MunicipalDistributionRoutes.Plan routes,RoadConstructionPlan roads){this(routes,roads,null);}
    public MunicipalConduitGeometry(MunicipalDistributionRoutes.Plan routes,RoadConstructionPlan roads,InfrastructurePlan infrastructure){this(routes,roads,infrastructure,-1);}
    MunicipalConduitGeometry(MunicipalDistributionRoutes.Plan routes,RoadConstructionPlan roads,InfrastructurePlan infrastructure,int country){
        this.routes=Objects.requireNonNull(routes);this.roads=Objects.requireNonNull(roads);
        if(!routes.roads().equals(roads.fingerprint()))throw new IllegalArgumentException("Conduit geometry requires its exact original road owner");
        var lookup=new HashMap<RoadConstructionPlan.Vertex,Integer>();
        for(int i=0;i<roads.vertices().size();i++)lookup.put(roads.vertices().get(i),i);
        indices=Map.copyOf(lookup);spans=Set.copyOf(roads.spans());
        var selected=new TreeSet<RoadConstructionPlan.Span>(Comparator.comparingInt(RoadConstructionPlan.Span::from).thenComparingInt(RoadConstructionPlan.Span::to));
        var terminalIndex=new HashMap<Long,List<RoadConstructionPlan.Vertex>>();
        for(var route:routes.routes())if(route.vertices().size()==1){
            var vertex=route.vertices().getFirst();if(!indices.containsKey(vertex))throw new IllegalArgumentException("Unknown conduit terminal");
            terminalIndex.computeIfAbsent(chunkKey(Math.floorDiv(vertex.point().x(),16),Math.floorDiv(vertex.point().z(),16)),ignored->new ArrayList<>()).add(vertex);
        }
        terminalIndex.replaceAll((key,value)->List.copyOf(value));terminals=Map.copyOf(terminalIndex);
        for(var route:routes.routes())for(int i=1;i<route.vertices().size();i++){
            Integer from=indices.get(route.vertices().get(i-1)),to=indices.get(route.vertices().get(i));
            if(from==null||to==null||from.equals(to))throw new IllegalArgumentException("Unknown conduit road vertices");
            var span=new RoadConstructionPlan.Span(Math.min(from,to),Math.max(from,to));
            if(!spans.contains(span))throw new IllegalArgumentException("Unknown original conduit road span");
            selected.add(span);
        }
        var indexed=new TreeMap<Long,List<RoadConstructionPlan.Span>>();int references=0;
        for(var span:selected){
            var a=roads.vertices().get(span.from()).point();var b=roads.vertices().get(span.to()).point();
            for(int x=Math.floorDiv(Math.min(a.x(),b.x()),16);x<=Math.floorDiv(Math.max(a.x(),b.x()),16);x++)
                for(int z=Math.floorDiv(Math.min(a.z(),b.z()),16);z<=Math.floorDiv(Math.max(a.z(),b.z()),16);z++){
                    if(++references>MAX_CHUNK_REFERENCES)throw new IllegalArgumentException("Conduit chunk index exceeded its finite bound");
                    indexed.computeIfAbsent(chunkKey(x,z),ignored->new ArrayList<>()).add(span);
                }
        }
        indexed.replaceAll((key,value)->List.copyOf(value));chunks=Collections.unmodifiableMap(indexed);
        var sockets=new TreeMap<Long,Map<BlockPos,Channel>>();
        if(infrastructure!=null){
            if(!routes.infrastructure().equals(infrastructure.fingerprint())||!infrastructure.roadFingerprint().equals(roads.snapshot().graph()))
                throw new IllegalArgumentException("Physical handoffs require exact original infrastructure");
            var facilities=new TreeSet<String>();for(var route:routes.routes()){facilities.add(route.source());facilities.add(route.destination());}
            for(var facility:infrastructure.facilities())if(facility.municipalDistribution()&&facility.kind()==FacilityKind.GOVERNMENT&&(country<0||facility.countryId()==country))facilities.add(facility.id());
            for(var id:facilities){
                var facility=infrastructure.facility(id).orElseThrow();if(!facility.municipalDistribution())continue;
                for(var cell:MunicipalFacilityConduits.create(infrastructure,roads,id).cells()){
                    var pos=cell.position();if(facility.footprint().contains(pos.getX(),pos.getZ()))continue;
                    if(!roads.reserved(pos.getX(),pos.getY(),pos.getZ()))throw new IllegalArgumentException("Physical handoff escaped original road reservation");
                    var byPosition=sockets.computeIfAbsent(chunkKey(Math.floorDiv(pos.getX(),16),Math.floorDiv(pos.getZ(),16)),ignored->new LinkedHashMap<>());
                    var old=byPosition.putIfAbsent(pos,cell.channel());if(old!=null&&old!=cell.channel())throw new IllegalArgumentException("Physical fixture handoffs collide");
                }
            }
        }
        var frozen=new TreeMap<Long,List<Cell>>();sockets.forEach((key,value)->frozen.put(key,value.entrySet().stream().map(e->new Cell(e.getKey(),e.getValue())).toList()));
        handoffs=Collections.unmodifiableMap(frozen);
        // Fail during immutable planning, before any native generation write.
        for(long key:handoffs.keySet())cellsInChunk((int)(key>>32),(int)key);

    }
    /** The native writer only visits its indexed own-chunk corridor. It never
     * expands every destination's whole route or asks a neighboring chunk. */
    public List<Cell> cellsInChunk(int chunkX,int chunkZ){
        var selected=chunks.getOrDefault(chunkKey(chunkX,chunkZ),List.of());var localTerminals=terminals.getOrDefault(chunkKey(chunkX,chunkZ),List.of());
        var localHandoffs=handoffs.getOrDefault(chunkKey(chunkX,chunkZ),List.of());
        if(selected.isEmpty()&&localTerminals.isEmpty()&&localHandoffs.isEmpty())return List.of();
        int minX=Math.multiplyExact(chunkX,16),minZ=Math.multiplyExact(chunkZ,16);
        var result=new LinkedHashMap<BlockPos,Channel>();
        for(var terminal:localTerminals)for(var channel:Channel.values())chunkCell(result,position(terminal.point(),channel),channel,chunkX,chunkZ);
        for(var span:selected){
            var a=roads.vertices().get(span.from()).point();var b=roads.vertices().get(span.to()).point();boolean horizontal=a.z()==b.z();
            int minimum=horizontal?Math.min(a.x(),b.x()):Math.min(a.z(),b.z());
            int maximum=horizontal?Math.max(a.x(),b.x()):Math.max(a.z(),b.z());
            int start=Math.max(minimum,horizontal?minX:minZ),end=Math.min(maximum,(horizontal?minX:minZ)+15);
            for(int at=start;at<=end;at++)for(var channel:Channel.values()){
                var point=horizontal?new Point(at,a.z()):new Point(a.x(),at);var base=position(point,channel);
                chunkCell(result,base,channel,chunkX,chunkZ);
                for(int side:new int[]{-1,1})if(at+side>=minimum&&at+side<=maximum){
                    var neighbor=position(horizontal?new Point(at+side,a.z()):new Point(a.x(),at+side),channel);
                    if(Math.abs(neighbor.getY()-base.getY())>1)throw new IllegalArgumentException("Conduit road grade has an unreviewed vertical step");
                    if(neighbor.getY()>base.getY())chunkCell(result,base.above(),channel,chunkX,chunkZ);
                }
            }
        }
        for(var cell:localHandoffs)chunkCell(result,cell.position(),cell.channel(),chunkX,chunkZ);
        return result.entrySet().stream().map(e->new Cell(e.getKey(),e.getValue())).toList();
    }
    private void chunkCell(Map<BlockPos,Channel> cells,BlockPos position,Channel channel,int chunkX,int chunkZ){
        if(Math.floorDiv(position.getX(),16)!=chunkX||Math.floorDiv(position.getZ(),16)!=chunkZ
                ||!roads.reserved(position.getX(),position.getY(),position.getZ()))throw new IllegalArgumentException("Conduit escaped its original own-chunk road bounds");
        var old=cells.putIfAbsent(position.immutable(),channel);
        if(old!=null&&old!=channel)throw new IllegalArgumentException("Power and water conduits collide at "+position);
    }
    private static long chunkKey(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    public String roadFingerprint(){return roads.fingerprint();}
    public String infrastructureFingerprint(){return routes.infrastructure();}
    /** An explicitly held or absent consumer never receives invented cells. */
    public Optional<List<BlockPos>> corridor(String destination,Channel channel){
        Objects.requireNonNull(channel);
        var matches=routes.routes().stream().filter(r->r.destination().equals(destination)).toList();
        if(matches.isEmpty())return Optional.empty();
        if(matches.size()!=1||routes.held().containsKey(destination))throw new IllegalArgumentException("Conflicting conduit route ownership");
        var route=matches.getFirst();var result=new ArrayList<BlockPos>();
        var first=route.vertices().getFirst();
        if(!indices.containsKey(first))throw new IllegalArgumentException("Unknown original road vertex");
        add(result,position(first.point(),channel));
        for(int segment=1;segment<route.vertices().size();segment++){
            var from=route.vertices().get(segment-1);var to=route.vertices().get(segment);
            Integer a=indices.get(from),b=indices.get(to);
            if(a==null||b==null||!spans.contains(new RoadConstructionPlan.Span(Math.min(a,b),Math.max(a,b))))
                throw new IllegalArgumentException("Conduit route is not an original canonical road span");
            int dx=Integer.compare(to.point().x(),from.point().x()),dz=Integer.compare(to.point().z(),from.point().z());
            long length=Math.abs((long)from.point().x()-to.point().x())+Math.abs((long)from.point().z()-to.point().z());
            for(int step=1;step<=length;step++){
                var next=position(new Point(from.point().x()+step*dx,from.point().z()+step*dz),channel);
                var previous=result.getLast();
                if(Math.abs(next.getY()-previous.getY())>1)throw new IllegalArgumentException("Conduit road grade has an unreviewed vertical step");
                // Rise at the previous column; descend at the next column.
                // Every segment shares a block face, including native half grades.
                if(next.getY()>previous.getY())add(result,new BlockPos(previous.getX(),next.getY(),previous.getZ()));
                else if(next.getY()<previous.getY())add(result,new BlockPos(next.getX(),previous.getY(),next.getZ()));
                add(result,next);
            }
        }
        return Optional.of(List.copyOf(result));
    }
    public record RoadSection(String key,List<BlockPos> cells){public RoadSection{cells=List.copyOf(cells);}}
    private final Map<String,RoadSection> sectionCache=new java.util.concurrent.ConcurrentHashMap<>();
    /** Original canonical spans are shared by every consumer using them. A
     * different side branch in the same chunk never becomes a dependency. */
    public List<RoadSection> roadSections(String destination,Channel channel){
        var matches=routes.routes().stream().filter(r->r.destination().equals(destination)).toList();
        if(matches.isEmpty())return List.of();
        if(matches.size()!=1||routes.held().containsKey(destination))throw new IllegalArgumentException("Conflicting original road section owner");
        var route=matches.getFirst();var result=new ArrayList<RoadSection>();
        if(route.vertices().size()==1){var vertex=route.vertices().getFirst();Integer index=indices.get(vertex);
            if(index==null)throw new IllegalArgumentException("Unknown original road terminal");
            result.add(sectionCache.computeIfAbsent("terminal/"+index+"/"+channel.ordinal(),key->new RoadSection(key,List.of(position(vertex.point(),channel)))));
        }
        for(int i=1;i<route.vertices().size();i++){
            Integer a=indices.get(route.vertices().get(i-1)),b=indices.get(route.vertices().get(i));
            if(a==null||b==null)throw new IllegalArgumentException("Unknown original section vertex");
            var span=new RoadConstructionPlan.Span(Math.min(a,b),Math.max(a,b));
            if(!spans.contains(span))throw new IllegalArgumentException("Unknown original canonical road span");
            String key="span/"+span.from()+"/"+span.to()+"/"+channel.ordinal();
            result.add(sectionCache.computeIfAbsent(key,ignored->{
                var from=roads.vertices().get(span.from()).point();var to=roads.vertices().get(span.to()).point();
                int dx=Integer.compare(to.x(),from.x()),dz=Integer.compare(to.z(),from.z());
                long length=Math.abs((long)from.x()-to.x())+Math.abs((long)from.z()-to.z());
                var cells=new ArrayList<BlockPos>();add(cells,position(from,channel));
                for(int step=1;step<=length;step++){
                    var next=position(new Point(from.x()+step*dx,from.z()+step*dz),channel);var previous=cells.getLast();
                    if(Math.abs(next.getY()-previous.getY())>1)throw new IllegalArgumentException("Unreviewed original road grade");
                    if(next.getY()>previous.getY())add(cells,new BlockPos(previous.getX(),next.getY(),previous.getZ()));
                    else if(next.getY()<previous.getY())add(cells,new BlockPos(next.getX(),previous.getY(),next.getZ()));
                    add(cells,next);
                }
                return new RoadSection(key,cells);
            }));
        }
        return List.copyOf(result);
    }
    private BlockPos position(Point point,Channel channel){
        var column=roads.surface(point.x(),point.z()).orElseThrow(()->new IllegalArgumentException("Conduit has no original road column"));
        return new BlockPos(point.x(),column.floorY()-channel.depth(),point.z());
    }
    private void add(List<BlockPos> result,BlockPos position){
        if(!roads.reserved(position.getX(),position.getY(),position.getZ()))throw new IllegalArgumentException("Conduit escaped original road bounds");
        if(!result.isEmpty()){
            var previous=result.getLast();if(previous.equals(position))return;
            long distance=Math.abs((long)previous.getX()-position.getX())+Math.abs((long)previous.getY()-position.getY())+Math.abs((long)previous.getZ()-position.getZ());
            if(distance!=1)throw new IllegalArgumentException("Conduit is not face-connected");
        }
        if(result.size()>=MAX_CELLS)throw new IllegalArgumentException("Conduit exceeded its finite route bound");
        result.add(position.immutable());
    }
}
