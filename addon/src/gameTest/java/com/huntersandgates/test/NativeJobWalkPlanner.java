package com.huntersandgates.test;

import java.util.*;

/** Read-only local floor planning. The native caller owns every body, loaded
 * support, swept connector, mining input and final ordinary movement packet. */
final class NativeJobWalkPlanner {
    static final int MAX_INSPECTED=625,MAX_AXIS_DISTANCE=12,MAX_START_CANDIDATES=5;
    record Cell(int x,int y,int z) {
        Cell offset(int dx,int dz){return new Cell(x+dx,y,z+dz);}
        double distanceSquared(double tx,double ty,double tz){
            double dx=x+.5-tx,dy=y+.5-ty,dz=z+.5-tz;return dx*dx+dy*dy+dz*dz;
        }
    }
    interface Floor {
        /** One is a currently clear supported body. Larger weights retain the
         * existing ordinary bar-mining cost; negative values are unavailable. */
        int weight(Cell cell);
        /** The actual current pose, its entire connector and its destination
         * must be supported and unobstructed, including current entity bodies. */
        boolean connectedFromActualPose(Cell cell);
    }
    record Plan(List<Cell> cells,List<Cell> starts,int inspected) {
        Plan {cells=List.copyOf(cells);starts=List.copyOf(starts);}
    }
    private record Node(Cell cell,double cost){}
    private NativeJobWalkPlanner(){}

    static Plan plan(Cell origin,double targetX,double targetY,double targetZ,Floor floor){
        if(!Double.isFinite(targetX)||!Double.isFinite(targetY)||!Double.isFinite(targetZ))
            throw new IllegalArgumentException("A native walking target must be finite");
        var costs=new HashMap<Cell,Double>();var parents=new HashMap<Cell,Cell>();
        var pending=new PriorityQueue<Node>(Comparator.comparingDouble(Node::cost));
        var starts=new ArrayList<Cell>();int inspected=0;
        // A collision-free pose can share a block with bars whose centre is
        // blocked. Do not invent a free centre or force the body through it.
        // Only the original cell and its four cardinal neighbours can connect
        // to the actual pose; those checks consume the existing search budget.
        for(var candidate:List.of(origin,origin.offset(0,-1),origin.offset(0,1),origin.offset(1,0),origin.offset(-1,0))){
            inspected++;
            if(floor.weight(candidate)!=1||!floor.connectedFromActualPose(candidate))continue;
            double cost=candidate.equals(origin)?0:1;
            starts.add(candidate);costs.put(candidate,cost);parents.put(candidate,null);pending.add(new Node(candidate,cost));
        }
        Cell best=null;double distance=Double.POSITIVE_INFINITY;
        while(!pending.isEmpty()&&inspected<MAX_INSPECTED){
            inspected++;var node=pending.remove();if(node.cost()!=costs.get(node.cell()))continue;
            double toTarget=node.cell().distanceSquared(targetX,targetY,targetZ);
            if(toTarget<distance){best=node.cell();distance=toTarget;}
            if(distance<1)break;
            for(var next:List.of(node.cell().offset(0,-1),node.cell().offset(0,1),node.cell().offset(1,0),node.cell().offset(-1,0))){
                if(Math.abs((long)next.x()-origin.x())>MAX_AXIS_DISTANCE||Math.abs((long)next.z()-origin.z())>MAX_AXIS_DISTANCE)continue;
                int weight=floor.weight(next);if(weight<0)continue;double cost=node.cost()+weight;
                if(cost>=costs.getOrDefault(next,Double.POSITIVE_INFINITY))continue;
                costs.put(next,cost);parents.put(next,node.cell());pending.add(new Node(next,cost));
            }
        }
        var route=new ArrayDeque<Cell>();
        for(var at=best;at!=null;at=parents.get(at))route.addFirst(at);
        return new Plan(List.copyOf(route),starts,inspected);
    }
}
