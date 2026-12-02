package com.huntersandgates.equipment;

import java.util.*;
import java.util.function.Predicate;
import static com.huntersandgates.equipment.GateDepositPlan.Cell;
import static com.huntersandgates.equipment.UpperOreFaceSurvey.*;

/** Original one-block mineral outcrops in explicit air, never mined-through native architecture. */
public final class UpperOreOutcropPlan {
    public static final int MAX_ROOMS=32, MAX_PER_ROOM=8;
    public record Node(Cell cell,Facing facing){
        public Node{Objects.requireNonNull(cell);Objects.requireNonNull(facing);}
        public Set<Cell> air(){
            var set=new HashSet<Cell>();
            set.add(cell);set.add(offset(cell,0,1,0));
            // Two-deep, three-wide supported lane on the room-interior side.
            for(int f=1;f<=2;f++)for(int s=-1;s<=1;s++){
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
        if(!size.interior(node.cell())||!node.cell().within(size.anchor())||!inward(size,node))return false;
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
        Collections.sort(possible);Collections.shuffle(possible,new Random(seed));
        var selected=new ArrayList<Node>();var ore=new HashSet<Cell>();var reserved=new HashSet<Cell>();
        for(var p:possible){
            if(reserved.contains(p)||ore.stream().anyMatch(q->near(q,p)))continue;
            for(var facing:Facing.values()){
                var node=new Node(p,facing);
                if(!valid(size,blocks,exclusions,node)||node.footprint().stream().anyMatch(ore::contains)||!live.test(node))continue;
                selected.add(node);ore.add(p);reserved.addAll(node.footprint());break;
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
    private UpperOreOutcropPlan(){}
}
