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

    // Separate crowded-footwork policies: the original null-greedy fallback
    // and an explicitly bounded comparison after a complete one-step scan.
    static final int CROWD_DIRECTIONS=16,CROWD_STEPS=8,CROWD_BODIES=64,CROWD_SEGMENTS=128;
    record Point(double x,double y,double z) {
        Point {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                    ||Math.abs(x)>30_000_000||Math.abs(y)>30_000_000||Math.abs(z)>30_000_000)
                throw new IllegalArgumentException("Crowd geometry must be finite and inside native coordinate bounds");
        }
        Point add(Point heading,double amount){return new Point(x+heading.x*amount,y+heading.y*amount,z+heading.z*amount);}
        double distanceSquared(Point b){double dx=x-b.x,dy=y-b.y,dz=z-b.z;return dx*dx+dy*dy+dz*dz;}
    }
    /** A long straight prefix can end against a wall even with one clear
     * neighbor. Under pressure, prefer a direction where both adjacent
     * turns remain usable for the next few inputs. Reuse the existing fan,
     * without probing beyond its 128 support checks or admitting a new ray. */
    static double flankCost(double[] measured,int i,double step,int visible) {
        if(measured.length!=16||i<0||i>=16||step!=.18&&step!=.28||visible<0||visible>64)
            throw new IllegalArgumentException("Current retreat fan required");
        if(visible<4||measured[i]<=0)return 0;
        double room=measured[i];
        for(int offset=1;offset<=2;offset++){
            room=Math.min(room,Math.min(measured[(i-offset)&15],measured[(i+offset)&15]));
        }
        // At most one block's score. A sole legal exit always remains legal.
        return Math.min(4,Math.max(0,Math.min(measured[i],6*step)-room)*3);
    }
    /** The test player remembers its own recent decisions, never hidden
     * enemies. Rank endpoints already admitted by the current supported fan.
     * A dead end can still require a U-turn, so this is never a veto. */
    static final class Footwork {
        private record Visit(Point origin,int at){}
        private final Deque<Visit> recent = new ArrayDeque<>(4);
        void clear(){recent.clear();}
        void record(Point origin,int tick){
            if(!recent.isEmpty()&&tick<=recent.getLast().at())clear();
            if(recent.size()==4)recent.removeFirst();
            recent.addLast(new Visit(origin,tick));
        }
        double revisit(Point goal,int tick){
            double cost=0;
            for(var visit:recent){
                long age=(long)tick-visit.at();
                if(age<=0||age>=32)continue;
                double distance=goal.distanceSquared(visit.origin());
                // Max two score units, the same as half a block of travel.
                cost=Math.max(cost,2*(1-age/32.0)*Math.max(0,1-distance/2.25));
            }
            return cost;
        }
    }

    /** A paid Frozen Ground pulse is centered on the current caster. At
     * most one already checked prefix can be walked before the next plan.
     * Keep a small margin inside the five-block sphere without rewarding
     * movement into contact or stacking more than the eight-body limit. */
    static double frozenCoverage(Point goal,List<Point> visible,long now,long paidUntil) {
        if(visible.size()>64 || now<0 || paidUntil<=now || paidUntil-now>120)return 0;
        int untilPulse=(int)((20-now%20)%20);
        if(untilPulse>8 || untilPulse>=paidUntil-now)return 0;
        int covered=0;
        for(var hostile:visible){
            double distance=goal.distanceSquared(hostile);
            if(distance<3.5*3.5)return 0;
            if(distance<=4.9*4.9)covered++;
        }
        return covered==0?0:2.25+.25*Math.min(8,covered);
    }

    // Only keep a safe, already open shot across the last few ticks
    // before the next input. Never hold against a visible archer or
    // an incoming melee group, and always reconsider after a missed shot.
    static boolean settleAim(double distanceSquared,boolean archer,boolean hurt,int remaining,
                             int consecutive,int hurtWindow) {
        return Double.isFinite(distanceSquared)&&distanceSquared>=25&&distanceSquared<=144
                &&!archer&&!hurt&&remaining>=0&&remaining<=3&&consecutive>=0&&consecutive<4
                &&hurtWindow>=0&&hurtWindow<=10+remaining;
    }

    // A terrain ray is only a preference among previously admissible
    // retreats. Keep the unmodified evasive ranking in close quarters.
    static double firingOpportunity(double clearanceSquared,boolean first,boolean endpoint) {
        if(!Double.isFinite(clearanceSquared)||clearanceSquared<16)return 0;
        return (first?2:0)+(endpoint?4:0);
    }

    /** Rank only endpoints of already checked, supported walking prefixes.
     * Only currently visible opponents participate. A compact group threatens
     * multiple directions even if the nearest enemy stays the same distance. */
    static double retreatScore(Point goal,List<Point> bodies,double travel,double lateral,double previous) {
        if (bodies.size()>64 || !Double.isFinite(travel) || travel<=0 || travel>8*.28+1e-7
                || !Double.isFinite(lateral) || !Double.isFinite(previous)) return Double.NEGATIVE_INFINITY;
        double nearest=64, pressure=0;
        for(Point body:bodies){
            double squared=goal.distanceSquared(body);
            if(squared<4)return Double.NEGATIVE_INFINITY;
            nearest=Math.min(nearest,squared);
            pressure+=Math.max(0,1-squared/36);
        }
        return 4*travel+Math.sqrt(nearest)+lateral+previous-.65*pressure;
    }
    /** When several enemies are closing, avoid bouncing against a wall if
     * two adjacent measured directions offer a longer supported walk. The
     * caller already checked each prefix for support and separation from
     * the visible enemies. Never turn a failed prefix into a legal one. */
    static double retreatFloor(double[] measured,double step,boolean pressured){
        if(measured.length!=16||step!=.18&&step!=.28)throw new IllegalArgumentException("Fixed retreat fan");
        if(!pressured)return 0;
        for(int i=0;i<16;i++){
            if(Math.min(measured[i],measured[(i+1)&15])>=4*step-1e-7)return 3*step;
        }
        return 0;
    }
    /** A retained destination is only a hint. At 1598 in bfeddd733
     * a 21-body group closed around a still legal final step. Re-score the
     * current fan before contact when at least two visible enemies can
     * converge on the endpoint. No extra floor or hidden-body queries. */
    static boolean converging(Point goal,List<Point> bodies) {
        if (bodies.size()>64) throw new IllegalArgumentException("Crowd bound");
        int near=0;
        for (Point body:bodies)
            if (goal.distanceSquared(body)<16 && ++near>=2) return true;
        return false;
    }
    /** Prefer a direction that keeps visible pursuers together behind us.
     * Equally close threats on opposite sides leave less space to turn.
     * Limit the penalty to one block of travel. Never certify an input. */
    static double enclosure(Point goal,List<Point> bodies) {
        if (bodies.size()>64) throw new IllegalArgumentException("Crowd bound");
        double x=0,z=0,weight=0;
        for (Point body:bodies) {
            double d=goal.distanceSquared(body);
            if (d>=25) continue;
            double dx=body.x-goal.x,dz=body.z-goal.z,length=Math.hypot(dx,dz);
            if(length<1e-7)continue;
            double w=1-d/25;
            x+=dx*w/length;z+=dz*w/length;weight+=w;
        }
        return Math.min(4,Math.max(0,2*(weight-Math.hypot(x,z))));
    }
    /** The 6abb and fb36 replays exhausted steering options by the wall.
     * Prefer a fan with other legal escape headings to one isolated spoke.
     * These are already measured prefixes, never authority to cut across
     * them or permission to step toward a blocked endpoint. */
    static double turningRoom(double[] measured,int i,double step){
        if(measured.length!=16||i<0||i>=16||step!=.18&&step!=.28)throw new IllegalArgumentException("Fixed retreat fan");
        if(measured[i]<=0)return 0;
        double room=0;
        for(int offset=1;offset<=3;offset++){
            double left=measured[(i-offset)&15],right=measured[(i+offset)&15];
            // Stop at the first break, even if a farther heading is clear.
            if(!(left>0&&right>0))break;
            room+=Math.min(1,Math.min(left,right)/(8*step));
        }
        return room;
    }
    /** Discount the last part of a retreat when neither adjacent heading
     * reaches as far. In a tight lane the longest prefix can be a dead end.
     * Keep one quarter of its travel value so an isolated exit is still
     * usable. A wall on just one side leaves the other turn available.
     * This ranks existing samples only and never admits an extra step. */
    static double narrowLaneCost(double[] measured,int i) {
        if(measured.length!=16||i<0||i>=16)throw new IllegalArgumentException("Fixed retreat fan");
        double turn=Math.max(measured[(i+15)&15],measured[(i+1)&15]);
        return 3*Math.max(0,measured[i]-turn);
    }
    interface CrowdFloor {
        /** The native caller checks the complete current swept body, loaded
         * chunks and supporting floor. Endpoints alone cannot authorize it. */
        boolean clear(Point from,Point to);
    }
    record CrowdRoute(Point origin,Point heading,double step,int steps,long startedAt,
                      double initialDistance,double minimumDistance,double requiredDistance) {
        CrowdRoute {
            if(origin==null||heading==null||step!=.18&&step!=.28||steps<1||steps>CROWD_STEPS
                    ||startedAt<0||startedAt>Long.MAX_VALUE-CROWD_STEPS
                    ||Math.abs(heading.y)>1e-7||Math.abs(heading.distanceSquared(new Point(0,0,0))-1)>1e-6
                    ||!Double.isFinite(initialDistance)||initialDistance<0||initialDistance>=2
                    ||!Double.isFinite(minimumDistance)||minimumDistance!=Math.max(0,initialDistance-step)
                    ||!Double.isFinite(requiredDistance)||requiredDistance!=initialDistance+step)
                throw new IllegalArgumentException("A crowded route retains one finite original step budget and fixed distance thresholds");
        }
        Point at(int completed){
            if(completed<0||completed>steps)throw new IllegalArgumentException("Crowd waypoint outside its finite route");
            return origin.add(heading,step*completed);
        }
        long expiresAt(){return startedAt+CROWD_STEPS;}
    }
    record CrowdSearch(CrowdRoute route,int inspected,double minimumDistance,double endpointDistance){}
    record CrowdCheck(boolean valid,int inspected,double minimumDistance,double endpointDistance){}
    record GreedyRay(Point heading,int inspected,int acceptedSteps,boolean firstStepSupported){
        GreedyRay{
            if(heading==null||acceptedSteps<0||acceptedSteps>CROWD_STEPS
                    ||inspected!=(acceptedSteps==CROWD_STEPS?CROWD_STEPS:acceptedSteps+1)
                    ||!firstStepSupported&&acceptedSteps!=0)
                throw new IllegalArgumentException("A greedy ray retains its actual inspected and accepted prefix");
        }
    }

    static double crowdDistance(List<Point> bodies,Point at){
        return Math.sqrt(bodies.stream().mapToDouble(at::distanceSquared).min().orElse(Double.POSITIVE_INFINITY));
    }
    static double crowdSegmentDistance(List<Point> bodies,Point from,Point to){
        double dx=to.x-from.x,dy=to.y-from.y,dz=to.z-from.z,length=dx*dx+dy*dy+dz*dz,best=Double.POSITIVE_INFINITY;
        for(var body:bodies){
            double t=length==0?0:Math.max(0,Math.min(1,((body.x-from.x)*dx+(body.y-from.y)*dy+(body.z-from.z)*dz)/length));
            best=Math.min(best,body.distanceSquared(new Point(from.x+t*dx,from.y+t*dy,from.z+t*dz)));
        }
        return Math.sqrt(best);
    }
    private static void crowdInputs(double step,List<Point> bodies){
        if(step!=.18&&step!=.28||bodies.isEmpty()||bodies.size()>CROWD_BODIES)
            throw new IllegalArgumentException("Crowded footwork retains native speed and original body bounds");
    }
    static CrowdSearch crowdRoute(Point origin,List<Point> headings,double step,List<Point> bodies,
                                  int greedyInspected,boolean greedyAvailable,long now,CrowdFloor floor){
        crowdInputs(step,bodies);
        if(headings.size()!=CROWD_DIRECTIONS||greedyInspected<0||greedyInspected>CROWD_SEGMENTS||now<0||now>Long.MAX_VALUE-CROWD_STEPS)
            throw new IllegalArgumentException("Crowd lookahead shares the existing direction and segment budget");
        if(greedyAvailable)return new CrowdSearch(null,greedyInspected,Double.NaN,Double.NaN);
        return crowdRouteSearch(origin,headings,step,bodies,greedyInspected,now,floor,null,1,0);
    }
    static CrowdSearch crowdRouteAfterSingleStep(Point origin,List<GreedyRay> greedy,double step,List<Point> bodies,
                                                 int greedyInspected,int selectedDirection,long now,CrowdFloor floor){
        crowdInputs(step,bodies);
        if(greedy.size()!=CROWD_DIRECTIONS||greedyInspected<0||greedyInspected>CROWD_SEGMENTS
                ||selectedDirection<0||selectedDirection>=greedy.size()||now<0||now>Long.MAX_VALUE-CROWD_STEPS
                ||greedy.stream().mapToInt(GreedyRay::inspected).sum()!=greedyInspected
                ||greedy.stream().map(GreedyRay::heading).distinct().count()!=CROWD_DIRECTIONS)
            throw new IllegalArgumentException("A single-step comparison retains the complete actual greedy work budget");
        if(greedy.stream().mapToInt(GreedyRay::acceptedSteps).max().orElse(0)!=1
                ||greedy.get(selectedDirection).acceptedSteps()!=1)
            return new CrowdSearch(null,greedyInspected,Double.NaN,Double.NaN);
        double retainedEndpoint=crowdDistance(bodies,origin.add(greedy.get(selectedDirection).heading(),step));
        return crowdRouteSearch(origin,greedy.stream().map(GreedyRay::heading).toList(),step,bodies,greedyInspected,now,floor,
                greedy.stream().map(GreedyRay::firstStepSupported).toList(),2,retainedEndpoint);
    }
    private static CrowdSearch crowdRouteSearch(Point origin,List<Point> headings,double step,List<Point> bodies,
                                                int greedyInspected,long now,CrowdFloor floor,List<Boolean> firstSupported,
                                                int minimumSteps,double retainedEndpoint){
        double initial=crowdDistance(bodies,origin),minimum=Math.max(0,initial-step),required=initial+step;
        if(initial>=2)return new CrowdSearch(null,greedyInspected,Double.NaN,Double.NaN);
        int inspected=greedyInspected;
        for(int i=0;i<headings.size();i++){
            var heading=headings.get(i);
            if(Math.abs(heading.y)>1e-7||Math.abs(heading.distanceSquared(new Point(0,0,0))-1)>1e-6)
                throw new IllegalArgumentException("Crowd lookahead uses normalized horizontal native headings");
            // A rejected endpoint cannot authorize its swept segment. A clear
            // endpoint still requires the original complete native floor check.
            if(firstSupported!=null&&!firstSupported.get(i))continue;
            var previous=origin;double observedMinimum=initial;
            for(int n=1;n<=CROWD_STEPS;n++){
                if(inspected==CROWD_SEGMENTS)return new CrowdSearch(null,inspected,Double.NaN,Double.NaN);
                inspected++;var next=origin.add(heading,step*n);
                observedMinimum=Math.min(observedMinimum,crowdSegmentDistance(bodies,previous,next));
                if(observedMinimum+1e-7<minimum||!floor.clear(previous,next))break;
                double endpoint=crowdDistance(bodies,next);
                if(endpoint>=required&&(minimumSteps==1||n>=minimumSteps&&endpoint>retainedEndpoint+1e-7))
                    return new CrowdSearch(new CrowdRoute(origin,heading,step,n,now,initial,minimum,required),inspected,observedMinimum,endpoint);
                previous=next;
            }
        }
        return new CrowdSearch(null,inspected,Double.NaN,Double.NaN);
    }
    static CrowdCheck crowdContinuation(CrowdRoute route,int completed,Point actual,long now,List<Point> bodies,CrowdFloor floor){
        crowdInputs(route.step,bodies);
        if(completed<0||completed>=route.steps||now<route.startedAt||now>=route.expiresAt()
                ||actual.distanceSquared(route.at(completed))>1e-12)
            return new CrowdCheck(false,0,Double.NaN,Double.NaN);
        double minimum=crowdDistance(bodies,actual),endpoint=crowdDistance(bodies,route.at(route.steps));int inspected=0;
        if(minimum+1e-7<route.minimumDistance||endpoint<route.requiredDistance)
            return new CrowdCheck(false,0,minimum,endpoint);
        var previous=actual;
        for(int n=completed+1;n<=route.steps;n++){
            inspected++;var next=route.at(n);minimum=Math.min(minimum,crowdSegmentDistance(bodies,previous,next));
            if(minimum+1e-7<route.minimumDistance||!floor.clear(previous,next))return new CrowdCheck(false,inspected,minimum,endpoint);
            previous=next;
        }
        return new CrowdCheck(true,inspected,minimum,endpoint);
    }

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
