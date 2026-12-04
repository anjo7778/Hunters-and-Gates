package com.huntersandgates.equipment;

import java.util.*;
import java.util.function.Predicate;
import static com.huntersandgates.equipment.GateDepositPlan.Cell;
import static com.huntersandgates.equipment.UpperOreFaceSurvey.*;

/** Original narrow mineral columns in explicit air, never mined-through native architecture. */
public final class UpperOreOutcropPlan {
    public static final int MAX_ROOMS=32, MAX_PER_ROOM=8, MAX_HEIGHT=4;
    private static final int MAX_SURVEY_ORDERS=4;
    public record Node(Cell cell,Facing facing,int height,int laneSide){
        public Node{
            Objects.requireNonNull(cell);Objects.requireNonNull(facing);
            if(height<1||height>MAX_HEIGHT||laneSide< -1||laneSide>1)throw new IllegalArgumentException("Invalid mineral column");
        }
        public Node(Cell cell,Facing facing){this(cell,facing,1,0);}
        public List<Cell> oreCells(){
            var cells=new ArrayList<Cell>();
            for(int h=0;h<height;h++)cells.add(offset(cell,0,h,0));
            return List.copyOf(cells);
        }
        public Set<Cell> air(){
            var set=new HashSet<Cell>(oreCells());
            set.add(offset(cell,0,height,0));
            // Retain two-deep access with two supported adjacent walking lanes.
            // laneSide=0 is the original stricter three-wide fixture contract.
            int low=laneSide>0?0:-1,high=laneSide<0?0:1;
            for(int f=1;f<=2;f++)for(int s=low;s<=high;s++){
                var feet=offset(cell,f*facing.dx-s*facing.dz,0,f*facing.dz+s*facing.dx);
                set.add(feet);set.add(offset(feet,0,1,0));
            }
            return Set.copyOf(set);
        }
        public Set<Cell> floors(){
            var result=new HashSet<Cell>();
            for(var p:air())if(p.y()==cell.y())result.add(offset(p,0,-1,0));
            return Set.copyOf(result);
        }
        public Set<Cell> footprint(){
            var result=new HashSet<>(air());result.addAll(floors());return Set.copyOf(result);
        }
    }
    public record Candidate(String room,Cell position){
        public Candidate{
            if(room==null||room.isBlank()||room.length()>160)throw new IllegalArgumentException("Invalid room");
            Objects.requireNonNull(position);
        }
    }
    /** One column is one bounded candidate; its ordered blocks must be selected bottom-up. */
    public record Cluster(String room,List<Cell> blocks){
        public Cluster{
            if(room==null||room.isBlank()||room.length()>160)throw new IllegalArgumentException("Invalid room");
            blocks=List.copyOf(blocks);
            if(blocks.isEmpty()||blocks.size()>MAX_HEIGHT)throw new IllegalArgumentException("Invalid cluster height");
            var base=blocks.getFirst();
            for(int i=0;i<blocks.size();i++)if(!blocks.get(i).equals(offset(base,0,i,0)))
                throw new IllegalArgumentException("Noncontiguous or unsupported cluster");
        }
    }
    private static Cell offset(Cell p,int x,int y,int z){return new Cell(p.x()+x,p.y()+y,p.z()+z);}
    public static boolean solid(Kind kind){return kind==Kind.SUBSTRATE||kind==Kind.FULL_SUPPORT;}
    public static boolean near(Cell a,Cell b){
        return Math.abs((long)a.x()-b.x())<=2&&Math.abs((long)a.y()-b.y())<=2&&Math.abs((long)a.z()-b.z())<=2;
    }
    private static boolean inward(Size size,Node n){
        var p=n.cell();
        return switch(n.facing()){
            case EAST -> p.x()<=4&&p.x()<size.x()/2;
            case WEST -> p.x()>=size.x()-5&&p.x()>size.x()/2;
            case SOUTH -> p.z()<=4&&p.z()<size.z()/2;
            case NORTH -> p.z()>=size.z()-5&&p.z()>size.z()/2;
        };
    }
    public static boolean valid(Size size,Map<Cell,Kind> blocks,List<Exclusion> exclusions,Node node){
        if(!inward(size,node)||node.oreCells().stream().anyMatch(p->!size.interior(p)||!p.within(size.anchor())))return false;
        var air=node.air();var floors=node.floors();
        if(air.stream().anyMatch(p->!size.contains(p)||blocks.get(p)!=Kind.AIR)
            ||floors.stream().anyMatch(p->!size.contains(p)||!solid(blocks.get(p))))return false;
        return exclusions.stream().noneMatch(e->air.stream().anyMatch(e::near)||floors.stream().anyMatch(e::near));
    }
    /** Bounded deterministic selection. Unknown blocks are unsafe. */
    public static List<Node> survey(Size size,Map<Cell,Kind> blocks,List<Exclusion> exclusions,long seed,Predicate<Node> live){
        Objects.requireNonNull(size);Objects.requireNonNull(blocks);Objects.requireNonNull(exclusions);Objects.requireNonNull(live);
        if(blocks.size()>MAX_VOLUME||exclusions.size()>MAX_PROTECTED
            ||blocks.entrySet().stream().anyMatch(e->e.getKey()==null||!size.contains(e.getKey())||e.getValue()==null)
            ||exclusions.stream().anyMatch(Objects::isNull))throw new IllegalArgumentException("Invalid room metadata");
        var possible=new ArrayList<Cell>();
        for(var e:blocks.entrySet()){
            var p=e.getKey();
            if(e.getValue()==Kind.AIR&&size.interior(p)&&solid(blocks.get(offset(p,0,-1,0))))possible.add(p);
        }
        // Try a few bounded deterministic orderings before declaring the
        // room short of capacity. A live check is a read-only predicate, so
        // reuse its exact result for repeated candidate nodes within this
        // synchronous survey; final world validation still happens before
        // any reservation or write.
        Collections.sort(possible);
        var verified=new HashMap<Node,Boolean>();
        Predicate<Node> cached=n->verified.computeIfAbsent(n,live::test);
        List<Node> best=List.of();int bestCapacity=0;
        for(int attempt=0;attempt<MAX_SURVEY_ORDERS;attempt++){
            var order=new ArrayList<>(possible);
            Collections.shuffle(order,new Random(seed+0x9e3779b97f4a7c15L*attempt));
            var candidate=select(size,blocks,exclusions,order,cached);
            int capacity=candidate.stream().mapToInt(Node::height).sum();
            if(capacity>bestCapacity){best=candidate;bestCapacity=capacity;}
            if(bestCapacity==MAX_PER_ROOM*MAX_HEIGHT)break;
        }
        return best;
    }
    private static List<Node> select(Size size,Map<Cell,Kind> blocks,List<Exclusion> exclusions,List<Cell> possible,Predicate<Node> live){
        var selected=new ArrayList<Node>();var ore=new HashSet<Cell>();var reserved=new HashSet<Cell>();
        for(var p:possible){
            if(reserved.contains(p)||ore.stream().anyMatch(q->near(q,p)))continue;
            // Largest feasible column first, but never reduce the margin
            // around doors, encounter markers or protected support.
            search: for(int height=MAX_HEIGHT;height>=1;height--)
                for(var facing:Facing.values())for(int side:new int[]{-1,1,0}){
                    var node=new Node(p,facing,height,side);
                    if(!valid(size,blocks,exclusions,node)||node.oreCells().stream().anyMatch(reserved::contains)
                        ||node.footprint().stream().anyMatch(ore::contains)||!live.test(node))continue;
                    selected.add(node);ore.addAll(node.oreCells());reserved.addAll(node.footprint());break search;
                }
            if(selected.size()==MAX_PER_ROOM)break;
        }
        return List.copyOf(selected);
    }
    /** Complete finite allocation across separately bounded rooms, or no allocation. */
    public static Optional<List<GateDepositPlan.Placement>> allocate(long seed,UUID instance,int threat,List<Candidate> candidates){
        Objects.requireNonNull(instance);Objects.requireNonNull(candidates);
        if(threat<7||threat>9||candidates.size()>GateDepositPlan.MAX_CANDIDATES)throw new IllegalArgumentException("Upper rank only");
        var groups=new TreeMap<String,List<Cell>>();var unique=new HashSet<Cell>();
        for(var c:candidates){
            if(c==null||!unique.add(c.position()))throw new IllegalArgumentException("Duplicate candidate");
            groups.computeIfAbsent(c.room(),key->new ArrayList<>()).add(c.position());
        }
        if(groups.size()>MAX_ROOMS||groups.values().stream().anyMatch(g->g.size()>MAX_PER_ROOM))
            throw new IllegalArgumentException("Room quota exceeds limit");
        int count=GateDepositPlan.count(threat);
        if(unique.size()<count)return Optional.empty();
        var random=new Random(seed^instance.getMostSignificantBits()^Long.rotateLeft(instance.getLeastSignificantBits(),17)^threat);
        var rooms=new ArrayList<>(groups.keySet());Collections.shuffle(rooms,random);
        for(var group:groups.values()){Collections.sort(group);Collections.shuffle(group,random);}
        var chosen=new ArrayList<Cell>();
        for(int i=0;i<MAX_PER_ROOM&&chosen.size()<count;i++)for(var room:rooms){
            var group=groups.get(room);
            if(i<group.size())chosen.add(group.get(i));
            if(chosen.size()==count)break;
        }
        if(chosen.size()!=count)return Optional.empty();
        Collections.shuffle(chosen,random);
        var plan=new ArrayList<GateDepositPlan.Placement>();int index=0;
        for(var q:GateDepositPlan.quotas(threat))for(int i=0;i<q.count();i++)plan.add(new GateDepositPlan.Placement(chosen.get(index++),q.metal()));
        return Optional.of(List.copyOf(plan));
    }
    /**
     * Choose at most 256 bounded columns. Allocate bottom-up, cycling rooms
     * and columns so that a scarce high ore cannot float above a missing base.
     * The entire physical quota is planned before any mutation.
     */
    public static Optional<List<GateDepositPlan.Placement>> allocateClusters(long seed,UUID instance,int threat,List<Cluster> clusters){
        Objects.requireNonNull(instance);Objects.requireNonNull(clusters);
        if(threat<7||threat>9||clusters.size()>MAX_ROOMS*MAX_PER_ROOM)throw new IllegalArgumentException("Upper cluster budget");
        var groups=new TreeMap<String,List<Cluster>>();var unique=new HashSet<Cell>();
        for(var cluster:clusters){
            if(cluster==null)throw new IllegalArgumentException("Missing cluster");
            for(var cell:cluster.blocks())if(!unique.add(cell))throw new IllegalArgumentException("Overlapping clusters");
            groups.computeIfAbsent(cluster.room(),key->new ArrayList<>()).add(cluster);
        }
        if(groups.size()>MAX_ROOMS||groups.values().stream().anyMatch(g->g.size()>MAX_PER_ROOM))
            throw new IllegalArgumentException("Room cluster limit");
        int count=GateDepositPlan.count(threat);
        if(unique.size()<count)return Optional.empty();
        var random=new Random(seed^instance.getMostSignificantBits()^Long.rotateLeft(instance.getLeastSignificantBits(),17)^threat);
        var rooms=new ArrayList<>(groups.keySet());Collections.shuffle(rooms,random);
        for(var group:groups.values()){
            group.sort(Comparator.comparing(c->c.blocks().getFirst()));Collections.shuffle(group,random);
        }
        var chosen=new ArrayList<Cell>();
        // A layer is never visited until every lower layer has been considered.
        // Within each layer distribute opportunities across distinct rooms.
        for(int h=0;h<MAX_HEIGHT&&chosen.size()<count;h++)
            for(int i=0;i<MAX_PER_ROOM&&chosen.size()<count;i++)
                for(var room:rooms){
                    var group=groups.get(room);
                    if(i<group.size()&&h<group.get(i).blocks().size())chosen.add(group.get(i).blocks().get(h));
                    if(chosen.size()==count)break;
                }
        if(chosen.size()!=count)return Optional.empty();
        // Randomize metal assignment, not the selected physical support order.
        var metals=new ArrayList<GateDepositPlan.Metal>();
        for(var q:GateDepositPlan.quotas(threat))for(int i=0;i<q.count();i++)metals.add(q.metal());
        Collections.shuffle(metals,random);
        var placements=new ArrayList<GateDepositPlan.Placement>();
        for(int i=0;i<chosen.size();i++)placements.add(new GateDepositPlan.Placement(chosen.get(i),metals.get(i)));
        return Optional.of(List.copyOf(placements));
    }
    private UpperOreOutcropPlan(){}

}
