"""Pure JDK controls for the actual first-Job planner, not a native replay.

The synthetic floor uses replay5's recorded off-centre pose and bar/gap
coordinates. Its collision callback is independent bounded test geometry;
Minecraft still owns the real caller's support, bodies and movement packets.
"""
from pathlib import Path
import hashlib
import json
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
HELPER = ROOT / 'addon/src/gameTest/java/com/huntersandgates/test/NativeJobWalkPlanner.java'
CROWD_FIXTURE = ROOT / 'tests/fixtures/alpha2_first_job_crowd_19a8cf7.json'
PROBE_CLASS = 'com.huntersandgates.test.NativeJobWalkPlannerProbe'
JAVA_PROBE = r'''
package com.huntersandgates.test;

import java.util.*;
import com.huntersandgates.test.NativeJobWalkPlanner.Cell;
import com.huntersandgates.test.NativeJobWalkPlanner.Plan;
import com.huntersandgates.test.NativeJobWalkPlanner.CrowdRoute;

public final class NativeJobWalkPlannerProbe {
    static final double RECORDED_X=4124.548504059881,RECORDED_Z=4108.0083321820075;
    static final double HALF=.6000000238418579/2;
    static final Cell ORIGIN=new Cell(4124,98,4108),GAP=new Cell(4123,98,4108);
    record Point(double x,double z){}
    record Box(double x0,double z0,double x1,double z1){
        boolean intersects(Box b){return x0<b.x1&&x1>b.x0&&z0<b.z1&&z1>b.z0;}
    }
    static void need(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    static Point center(Cell c){return new Point(c.x()+.5,c.z()+.5);}
    static Box body(Point p){return new Box(p.x-HALF,p.z-HALF,p.x+HALF,p.z+HALF);}
    static Box sweep(Point a,Point b){
        var x=body(a);var y=body(b);
        return new Box(Math.min(x.x0,y.x0),Math.min(x.z0,y.z0),Math.max(x.x1,y.x1),Math.max(x.z1,y.z1));
    }
    static final class Floor implements NativeJobWalkPlanner.Floor {
        final Point actual;
        final Set<Cell> bars=new HashSet<>();
        final List<Box> blocks=new ArrayList<>(),bodies=new ArrayList<>();
        final List<Cell> connectorCalls=new ArrayList<>();
        Floor(Point actual,boolean open){
            this.actual=actual;
            // Synthetic flat room; the recorded gate gap and adjacent east-only
            // bar use their actual positions, not invented historical enemies.
            for(int x=4121;x<=4126;x++)if(x!=4123||!open){
                bars.add(new Cell(x,98,4108));
                blocks.add(new Box(x==4124?x+7d/16:x,4108+7d/16,x+1,4108+9d/16));
            }
        }
        boolean supported(Point p){return p.x>=4121&&p.x<4127&&p.z>=4106&&p.z<4112;}
        boolean clear(Box b){return blocks.stream().noneMatch(b::intersects)&&bodies.stream().noneMatch(b::intersects);}
        boolean stand(Point p){return supported(p)&&clear(body(p));}
        public int weight(Cell c){
            need(Math.abs(c.x()-ORIGIN.x())<=12&&Math.abs(c.z()-ORIGIN.z())<=12,"Native radius cannot expand");
            if(c.y()!=98||!supported(center(c)))return -1;
            if(stand(center(c)))return 1;
            return bars.contains(c)?201:-1;
        }
        public boolean connectedFromActualPose(Cell c){
            connectorCalls.add(c);var end=center(c);
            return stand(actual)&&stand(end)&&clear(sweep(actual,end));
        }
        Plan plan(){return NativeJobWalkPlanner.plan(ORIGIN,4124.5,98,4109.5,this);}
    }
    static void recordedBlockedCenter(){
        var floor=new Floor(new Point(RECORDED_X,RECORDED_Z),true);
        need(floor.stand(floor.actual)&&floor.weight(ORIGIN)==201,"Recorded fractions must exercise a clear pose with a blocked own centre");
        int blocks=floor.blocks.size();var plan=floor.plan();
        need(plan.starts().equals(List.of(new Cell(4124,98,4107))),"Only the actually reachable low-z centre may seed this model");
        need(plan.cells().getFirst().equals(new Cell(4124,98,4107)),"The actor must first back away from the obstructed centre");
        need(plan.cells().contains(GAP)&&plan.cells().getLast().equals(new Cell(4124,98,4109)),"The existing open gate must reach the original target side");
        need(plan.cells().stream().allMatch(c->floor.weight(c)==1),"An already open reachable gate must not require mining an adjacent bar");
        need(!plan.cells().contains(ORIGIN)&&floor.blocks.size()==blocks,"Planning must neither force the blocked centre nor alter the gate");
    }
    static void blockedConnector(){
        var floor=new Floor(new Point(RECORDED_X,RECORDED_Z),true);
        Cell beyond=new Cell(4124,98,4109);
        need(floor.stand(floor.actual)&&floor.weight(beyond)==1,"Both actual endpoints must be independently clear");
        need(!floor.connectedFromActualPose(beyond),"A bar between clear endpoints must reject the complete connector");
        var plan=floor.plan();
        need(!plan.starts().contains(beyond)&&plan.cells().contains(GAP),"A refused connector must route through the open gate instead of cutting through bars");
    }
    static void bodyBlocksOnlyReachableConnector(){
        var floor=new Floor(new Point(RECORDED_X,RECORDED_Z),true);
        floor.bodies.add(new Box(4124.2,4107.1,4124.8,4107.7));
        need(floor.stand(floor.actual),"The current recorded pose remains clear");
        var plan=floor.plan();
        need(plan.starts().isEmpty()&&plan.cells().isEmpty(),"A current body on the only clear connector must not be ignored or replaced by a blocked-centre seed");
    }
    static void originalClearCenter(){
        var actual=new Point(4124.5,4107.5);var start=new Cell(4124,98,4107);
        var floor=new Floor(actual,true);
        var plan=NativeJobWalkPlanner.plan(start,4123.5,98,4109.5,floor);
        need(plan.starts().contains(start)&&plan.cells().contains(GAP),"An already clear original centre and the ordinary four-neighbour route must remain available");
        need(plan.cells().stream().allMatch(c->floor.weight(c)==1),"A clear ordinary route must retain clear body cells");
    }
    static void closedGateRetainsMining(){
        var floor=new Floor(new Point(RECORDED_X,RECORDED_Z),false);var plan=floor.plan();
        need(!plan.cells().isEmpty()&&floor.weight(plan.cells().getFirst())==1,"A closed gate still begins with a verified clear pose connector");
        need(plan.cells().stream().anyMatch(c->floor.weight(c)==201),"A genuinely closed gate must retain the ordinary bar-mining waypoint");
        need(plan.cells().getLast().equals(new Cell(4124,98,4109)),"The original target side must remain the goal");
    }
    static void boundedAndUnreachable(){
        var visited=new ArrayList<Cell>();var connectors=new ArrayList<Cell>();
        var floor=new NativeJobWalkPlanner.Floor(){
            public int weight(Cell c){visited.add(c);return 1;}
            public boolean connectedFromActualPose(Cell c){connectors.add(c);return true;}
        };
        var plan=NativeJobWalkPlanner.plan(ORIGIN,9999,98,9999,floor);
        need(plan.inspected()<=625&&connectors.size()==5&&plan.starts().size()==5,"Actual-pose seeds must consume the existing625-cell search and five-candidate bound");
        need(visited.stream().allMatch(c->Math.abs(c.x()-ORIGIN.x())<=12&&Math.abs(c.z()-ORIGIN.z())<=12),"The unchanged12-block axis limit must bound every terrain query");
        need(plan.cells().stream().allMatch(c->c.y()==98),"Planning cannot invent vertical movement");
        var empty=NativeJobWalkPlanner.plan(ORIGIN,4124.5,98,4109.5,new NativeJobWalkPlanner.Floor(){
            public int weight(Cell c){return 1;}
            public boolean connectedFromActualPose(Cell c){return false;}
        });
        need(empty.cells().isEmpty()&&empty.starts().isEmpty()&&empty.inspected()==5,"No reachable seed must leave the caller's ordinary collision/mining fallback intact");
    }
    static void finiteAndImmutable(){
        var floor=new Floor(new Point(RECORDED_X,RECORDED_Z),true);
        try{NativeJobWalkPlanner.plan(ORIGIN,Double.NaN,98,4109.5,floor);throw new AssertionError("Nonfinite target accepted");}
        catch(IllegalArgumentException expected){}
        var plan=floor.plan();
        try{plan.cells().add(ORIGIN);throw new AssertionError("Mutable route");}catch(UnsupportedOperationException expected){}
        try{plan.starts().clear();throw new AssertionError("Mutable starts");}catch(UnsupportedOperationException expected){}
    }
    static final List<NativeJobWalkPlanner.Point> CROWD_BODIES=List.of(/*CROWD_BODIES*/);
    static final List<NativeJobWalkPlanner.Point> CROWD_HEADINGS=List.of(/*CROWD_HEADINGS*/);
    static final NativeJobWalkPlanner.Point CROWD_ORIGIN=new NativeJobWalkPlanner.Point(4118.080674080107,98,4101.8169696905015);
    static boolean crowdFloor(NativeJobWalkPlanner.Point a,NativeJobWalkPlanner.Point b){
        // Declared full-wall model from the later saved region, not a claim
        // that historical chunks, entity collisions or floor were available.
        return a.y()==98&&b.y()==98&&Math.min(a.x(),b.x())-HALF>=4117
                &&(Math.min(a.z(),b.z())-HALF>=4101||Math.min(a.x(),b.x())-HALF>=4119);
    }
    static NativeJobWalkPlanner.CrowdSearch crowdPlan(NativeJobWalkPlanner.CrowdFloor floor,int spent,boolean greedy){
        return NativeJobWalkPlanner.crowdRoute(CROWD_ORIGIN,CROWD_HEADINGS,.28,CROWD_BODIES,spent,greedy,100,floor);
    }
    static CrowdRoute frozenRoute(){
        double initial=NativeJobWalkPlanner.crowdDistance(CROWD_BODIES,CROWD_ORIGIN);
        need(Math.abs(initial-.48302703492814125)<1e-9,"Retain the original frozen23-body geometry in distance units");
        for(var heading:CROWD_HEADINGS)need(NativeJobWalkPlanner.crowdDistance(CROWD_BODIES,CROWD_ORIGIN.add(heading,.28))<=initial,
                "This model exercises no improving first step after the two original-policy steps");
        var search=crowdPlan(NativeJobWalkPlannerProbe::crowdFloor,16,false);var route=search.route();
        need(route!=null&&route.steps()==8&&route.heading().equals(CROWD_HEADINGS.get(1)),"The bounded existing ray must retain its eight ordinary inputs");
        need(search.inspected()<=128&&route.minimumDistance()==initial-.28&&route.requiredDistance()==initial+.28,
                "One fixed step-sized approach allowance and better endpoint share the original128-segment budget");
        var check=NativeJobWalkPlanner.crowdContinuation(route,0,CROWD_ORIGIN,100,CROWD_BODIES,NativeJobWalkPlannerProbe::crowdFloor);
        need(check.valid()&&check.inspected()==8&&Math.abs(check.minimumDistance()-.27176610246583704)<1e-9
                &&Math.abs(check.endpointDistance()-.8441707127840187)<1e-9,"The complete frozen ray must respect the continuous floor and strict endpoint goal");
        need(NativeJobWalkPlanner.crowdDistance(CROWD_BODIES,route.at(1))<initial,"The new policy must be explicit about its temporary non-improvement");
        return route;
    }
    static void greedyPrecedesPassage(){
        int[] calls={0};var search=crowdPlan((a,b)->{calls[0]++;return true;},17,true);
        need(search.route()==null&&search.inspected()==17&&calls[0]==0,"An available original greedy choice must prevent every fallback geometry query");
    }
    static void blockedPassageInterior(){
        var route=frozenRoute();var obstacle=new Box(4119.04,4101.65,4119.16,4101.79);
        NativeJobWalkPlanner.CrowdFloor floor=(a,b)->crowdFloor(a,b)&&!sweep(new Point(a.x(),a.z()),new Point(b.x(),b.z())).intersects(obstacle);
        need(floor.clear(route.at(0),route.at(0))&&floor.clear(route.at(8),route.at(8)),"The interior-obstacle control keeps both endpoints clear");
        need(crowdPlan(floor,16,false).route()==null,"A better clear endpoint cannot authorize crossing an intervening native obstruction");
    }
    static void livePassageRevalidation(){
        var route=frozenRoute();var at=route.at(1);
        need(NativeJobWalkPlanner.crowdContinuation(route,1,at,101,CROWD_BODIES,NativeJobWalkPlannerProbe::crowdFloor).valid(),"Unchanged complete suffix remains available");
        var changed=new ArrayList<>(CROWD_BODIES);changed.set(0,route.at(3));
        need(!NativeJobWalkPlanner.crowdContinuation(route,1,at,101,changed,NativeJobWalkPlannerProbe::crowdFloor).valid(),"An original body entering the remaining segment must cancel the commitment");
        int[] calls={0};
        need(!NativeJobWalkPlanner.crowdContinuation(route,1,at,101,CROWD_BODIES,(a,b)->++calls[0]<3).valid()&&calls[0]==3,
                "Loss of loaded support or a current collision anywhere on the suffix must refuse the next packet");
    }
    static void passageExpiryDriftAndBudget(){
        var route=frozenRoute();
        need(!NativeJobWalkPlanner.crowdContinuation(route,1,route.at(1),108,CROWD_BODIES,NativeJobWalkPlannerProbe::crowdFloor).valid(),"The original eight-tick expiry cannot renew with progress");
        need(!NativeJobWalkPlanner.crowdContinuation(route,1,route.at(1).add(new NativeJobWalkPlanner.Point(1,0,0),.01),101,CROWD_BODIES,NativeJobWalkPlannerProbe::crowdFloor).valid(),"Native pose drift must cancel rather than teleport or rebase the route");
        int[] calls={0};var exhausted=crowdPlan((a,b)->{calls[0]++;return true;},127,false);
        need(exhausted.route()==null&&exhausted.inspected()==128&&calls[0]<=1,"The fallback consumes only remaining original segment work");
    }
    static void passageFloorAndBounds(){
        var origin=new NativeJobWalkPlanner.Point(0,0,0);var east=new NativeJobWalkPlanner.Point(1,0,0);
        var bodies=List.of(new NativeJobWalkPlanner.Point(.5,0,0));var headings=Collections.nCopies(16,east);
        need(NativeJobWalkPlanner.crowdDistance(bodies,origin.add(east,1.4))>.5+.28,"An improving endpoint exists beyond the near body");
        need(NativeJobWalkPlanner.crowdRoute(origin,headings,.28,bodies,16,false,100,(a,b)->true).route()==null,
                "An endpoint cannot excuse crossing the fixed continuous approach floor");
        try{NativeJobWalkPlanner.crowdRoute(origin,headings,1,bodies,16,false,100,(a,b)->true);throw new AssertionError("Enlarged speed accepted");}
        catch(IllegalArgumentException expected){}
        try{NativeJobWalkPlanner.crowdRoute(origin,headings,.28,Collections.nCopies(65,east),16,false,100,(a,b)->true);throw new AssertionError("Enlarged body scan accepted");}
        catch(IllegalArgumentException expected){}
        try{new CrowdRoute(origin,east,.28,9,100,.5,.5-.28,.5+.28);throw new AssertionError("Forged route enlarged suffix work");}
        catch(IllegalArgumentException expected){}
        try{new CrowdRoute(origin,east,.28,8,100,.5,0,.5+.28);throw new AssertionError("Forged route lowered its fixed floor");}
        catch(IllegalArgumentException expected){}
    }
    static void compareSupportedHeadings(){
        // Synthetic control for the crowd reversal seen at tick 1583.
        var origin=new NativeJobWalkPlanner.Point(0,98,0);
        var north=new NativeJobWalkPlanner.Point(0,98,-2.24);
        var south=new NativeJobWalkPlanner.Point(0,98,2.24);
        var bodies=new ArrayList<NativeJobWalkPlanner.Point>();
        bodies.add(new NativeJobWalkPlanner.Point(3,98,0));
        for(int remaining=0;remaining<=3;remaining++){
            need(NativeJobWalkPlanner.settleAim(25,false,false,remaining,3-remaining,10+remaining),"Last ticks of safe shot");
            need(!NativeJobWalkPlanner.settleAim(25,false,false,remaining,0,11+remaining),"Never wait on a protected body");
        }
        for(double unsafe:new double[]{-1,24.999,144.01,Double.NaN,Double.POSITIVE_INFINITY})
            need(!NativeJobWalkPlanner.settleAim(unsafe,false,false,0,0,0),"Aim only inside the supported interval");
        need(!NativeJobWalkPlanner.settleAim(144,true,false,0,0,0)
                &&!NativeJobWalkPlanner.settleAim(144,false,true,0,0,0)
                &&!NativeJobWalkPlanner.settleAim(144,false,false,0,4,0)
                &&!NativeJobWalkPlanner.settleAim(144,false,false,4,0,0)
                &&NativeJobWalkPlanner.settleAim(144,false,false,0,0,0),"Archer, recent hit and spacing force ordinary decisions");
        double open=NativeJobWalkPlanner.retreatScore(north,bodies,2.24,0,-1);
        for(double tooNear:new double[]{0,3.99,15.999,Double.NaN,Double.POSITIVE_INFINITY})
            need(NativeJobWalkPlanner.firingOpportunity(tooNear,true,true)==0,"No preference without real separation");
        double peek=NativeJobWalkPlanner.firingOpportunity(16,true,false);
        double clear=NativeJobWalkPlanner.firingOpportunity(16,false,true);
        need(NativeJobWalkPlanner.firingOpportunity(16,false,false)==0&&peek>0&&clear>peek
                &&NativeJobWalkPlanner.firingOpportunity(16,true,true)==peek+clear,"Prefer sustained open lanes");
        need(NativeJobWalkPlanner.retreatScore(origin,List.of(origin),1.44,0,0)+peek+clear==Double.NEGATIVE_INFINITY,
                "Even two clear rays cannot admit a dangerous retreat");
        need(NativeJobWalkPlanner.retreatScore(south,bodies,2.24,0,1)>open,"Equal space retains prior heading");
        for(int i=-2;i<=2;i++)bodies.add(new NativeJobWalkPlanner.Point(i,98,5));
        need(NativeJobWalkPlanner.retreatScore(south,bodies,2.24,0,1)<NativeJobWalkPlanner.retreatScore(north,bodies,2.24,0,-1),
                "A legal continuation must compete with clearer space away from a pack");
        bodies.add(origin);
        need(NativeJobWalkPlanner.retreatScore(origin,bodies,2.24,1,1)==Double.NEGATIVE_INFINITY,"Unsafe endpoint cannot win");
        need(NativeJobWalkPlanner.retreatScore(north,Collections.nCopies(65,origin),2.24,1,1)==Double.NEGATIVE_INFINITY,"Body limit");
        need(NativeJobWalkPlanner.retreatScore(north,bodies,2.25,1,1)==Double.NEGATIVE_INFINITY,"Step limit");
    }
    static void footwork(){
        var goal=new NativeJobWalkPlanner.Point(4117.64,98,4107.66);
        var close=new NativeJobWalkPlanner.Point(4119.84,98,4107.66);
        var back=new NativeJobWalkPlanner.Point(4115.44,98,4107.66);
        var far=new NativeJobWalkPlanner.Point(4117.64,98,4113.66);
        var ring=new NativeJobWalkPlanner.Point(4117.64,98,4111.66);
        var high=new NativeJobWalkPlanner.Point(4117.64,102,4111.66);
        need(NativeJobWalkPlanner.frozenCoverage(goal,List.of(ring,far),112,160)==2.5,"One observed target in pulse band");
        need(NativeJobWalkPlanner.frozenCoverage(goal,List.of(ring,close),112,160)==0,"Contact threat overrides pulse");
        need(NativeJobWalkPlanner.frozenCoverage(goal,List.of(high),112,160)==0,"Vertical separation counts");
        need(NativeJobWalkPlanner.frozenCoverage(goal,List.of(ring),111,160)==0,"No distant pulse influence");
        need(NativeJobWalkPlanner.frozenCoverage(goal,List.of(ring),119,120)==0,"Expiry beats next pulse");
        need(NativeJobWalkPlanner.frozenCoverage(goal,Collections.nCopies(64,ring),120,161)==4.25,"Coverage capped at eight");
        need(NativeJobWalkPlanner.frozenCoverage(goal,List.of(ring),Long.MAX_VALUE-1,Long.MAX_VALUE)==0,"No overflow");
        need(!NativeJobWalkPlanner.converging(goal,List.of(close,far)),"Single visible pursuer");
        need(NativeJobWalkPlanner.converging(goal,List.of(close,back)),"Reconsider stale final step");
        need(NativeJobWalkPlanner.enclosure(goal,List.of(close,close))<1e-7,"One-sided pack");
        double squeeze=NativeJobWalkPlanner.enclosure(goal,List.of(close,back));
        need(squeeze>3&&squeeze<4,"Opposed pack");
        need(NativeJobWalkPlanner.enclosure(goal,List.of(close,back,far))==squeeze,"Ignore distant body");
        need(NativeJobWalkPlanner.enclosure(goal,List.of(close,back,back,close))==4,"Bounded penalty");
        // 16642782854: this pair of supported goals was revisited at
        // ticks 1414, 1422, 1430 and 1438, just before the wall trap.
        var a=new NativeJobWalkPlanner.Point(4117.6,98,4103.6);
        var b=new NativeJobWalkPlanner.Point(4118.1,98,4105.8);
        var fresh=new NativeJobWalkPlanner.Point(4120.3,98,4105.8);
        var history=new NativeJobWalkPlanner.Footwork();
        need(history.revisit(a,1414)==0,"No history before actual travel");
        history.record(a,1414);
        need(history.revisit(a,1422)>0&&history.revisit(a,1422)<=2,"Reversal receives bounded cost");
        need(history.revisit(fresh,1422)==0,"Clear lateral alternatives remain available");
        history.record(b,1422);
        need(history.revisit(a,1430)>0&&history.revisit(a,1430)<history.revisit(b,1430),"Recent origins decay");
        history.record(a,1430);history.record(b,1438);
        need(history.revisit(a,1446)==1,"Repeated visits do not stack");
        need(history.revisit(b,1470)==0,"Old positions expire");
        history.record(fresh,1500);
        for(int i=1;i<=4;i++)history.record(a,1500+i);
        need(history.revisit(fresh,1505)==0,"Only four positions survive");
        history.clear();
        need(history.revisit(a,1505)==0,"World change forgets positions");
    }
    static void escapeFan(){
        for(double step:new double[]{.18,.28})for(int i=0;i<16;i++){
            // Original movement reports 16690211180 tick 2118 and
            // 16692609693 tick 1346. Entries start opposite the chosen
            // heading. Rotate the replay through the entire supported fan.
            for(String raw:new String[]{"8421112388888888","8888888876522288"}){
                double[] fan=new double[16];
                for(int j=0;j<16;j++)fan[(j+i+8)&15]=(raw.charAt(j)-'0')*step;
                double corner=NativeJobWalkPlanner.flankCost(fan,i,step,14);
                need(corner>0&&corner<=4,"Crowd approach to recorded dead end");
                int turn=(i+(raw.startsWith("842")?2:14))&15;
                need(fan[turn]>=fan[i]&&NativeJobWalkPlanner.flankCost(fan,turn,step,14)<corner,
                        "Supported turn retains more escape space");
                need(NativeJobWalkPlanner.flankCost(fan,i,step,3)==0,"No crowd penalty on sparse pursuit");
                Arrays.fill(fan,0);fan[i]=8*step;
                need(4*fan[i]>NativeJobWalkPlanner.flankCost(fan,i,step,64),"Isolated legal exit remains available");
                Arrays.fill(fan,8*step);
                need(NativeJobWalkPlanner.flankCost(fan,i,step,64)==0,"Open floor remains neutral");
            }
            double[] measured=new double[16];
            measured[i]=8*step;
            need(NativeJobWalkPlanner.turningRoom(measured,i,step)==0,"Isolated spoke");
            double cost=NativeJobWalkPlanner.narrowLaneCost(measured,i);
            need(cost>0&&4*measured[i]-cost>0,"A lone safe exit stays available");
            need(4*measured[i]-cost<4*step*6,"A broad six-step lane beats an isolated eight-step cul-de-sac at equal pressure");
            measured[(i+1)&15]=4*step;
            need(Math.abs(NativeJobWalkPlanner.narrowLaneCost(measured,i)-12*step)<1e-8,"Discount only the isolated tail");
            measured[(i+1)&15]=8*step;
            need(NativeJobWalkPlanner.narrowLaneCost(measured,i)==0,"One supported turn is sufficient");
            measured[(i+1)&15]=0;measured[(i-1)&15]=8*step;
            need(NativeJobWalkPlanner.narrowLaneCost(measured,i)==0,"A wall on the opposite side is symmetric");
            for(int j=1;j<=3;j++)measured[(i+j)&15]=measured[(i-j)&15]=8*step;
            need(NativeJobWalkPlanner.turningRoom(measured,i,step)==3,"Room to turn past index zero");
            measured[(i-1)&15]=0;
            need(NativeJobWalkPlanner.turningRoom(measured,i,step)==0,"Clear rays beyond a blocked corner do not join the fan");
            measured[(i-1)&15]=4*step;measured[(i+2)&15]=0;
            need(NativeJobWalkPlanner.turningRoom(measured,i,step)==.5,"Shorter neighboring prefix bounds the score");
            measured[i]=0;
            need(NativeJobWalkPlanner.turningRoom(measured,i,step)==0,"No bonus for an unsafe heading");
        }
    }
    static final NativeJobWalkPlanner.Point SINGLE_ORIGIN=new NativeJobWalkPlanner.Point(.12,64,.12);
    static final List<NativeJobWalkPlanner.Point> SINGLE_BODIES=List.of(new NativeJobWalkPlanner.Point(.7,64,0),
            new NativeJobWalkPlanner.Point(0,64,.7),new NativeJobWalkPlanner.Point(-.7,64,0),new NativeJobWalkPlanner.Point(0,64,-.7));
    static List<NativeJobWalkPlanner.Point> headings(){
        var result=new ArrayList<NativeJobWalkPlanner.Point>();
        for(int i=0;i<16;i++)result.add(new NativeJobWalkPlanner.Point(Math.cos(i*Math.PI/8),0,-Math.sin(i*Math.PI/8)));
        return result;
    }
    static List<NativeJobWalkPlanner.GreedyRay> greedyScan(NativeJobWalkPlanner.Point origin,List<NativeJobWalkPlanner.Point> bodies){
        var result=new ArrayList<NativeJobWalkPlanner.GreedyRay>();
        for(var heading:headings()){
            double clearance=Math.pow(NativeJobWalkPlanner.crowdDistance(bodies,origin),2);int inspected=0,accepted=0;
            for(int n=1;n<=8;n++){
                inspected=n;double next=Math.pow(NativeJobWalkPlanner.crowdDistance(bodies,origin.add(heading,.28*n)),2);
                if(next<=clearance+1e-7)break;accepted=n;clearance=next;
            }
            result.add(new NativeJobWalkPlanner.GreedyRay(heading,inspected,accepted,true));
        }
        return result;
    }
    static int spent(List<NativeJobWalkPlanner.GreedyRay> rays){return rays.stream().mapToInt(NativeJobWalkPlanner.GreedyRay::inspected).sum();}
    static NativeJobWalkPlanner.CrowdSearch singlePlan(List<NativeJobWalkPlanner.GreedyRay> rays,int work,NativeJobWalkPlanner.CrowdFloor floor){
        return NativeJobWalkPlanner.crowdRouteAfterSingleStep(SINGLE_ORIGIN,rays,.28,SINGLE_BODIES,work,6,100,floor);
    }
    static void completeSingleStepComparison(){
        var rays=greedyScan(SINGLE_ORIGIN,SINGLE_BODIES);
        need(spent(rays)==17&&rays.get(6).acceptedSteps()==1&&rays.stream().mapToInt(NativeJobWalkPlanner.GreedyRay::acceptedSteps).max().orElseThrow()==1,
                "Declared four-body model must have one improving step and no continuing greedy heading");
        int[] calls={0};var result=singlePlan(rays,spent(rays),(a,b)->{calls[0]++;return true;});var route=result.route();
        double retained=NativeJobWalkPlanner.crowdDistance(SINGLE_BODIES,SINGLE_ORIGIN.add(rays.get(6).heading(),.28));
        need(route!=null&&route.steps()>=2&&result.endpointDistance()>retained+1e-7&&result.inspected()>17&&result.inspected()<=128&&calls[0]>0,
                "A complete one-step scan may select only a genuinely longer fully checked passage inside its remaining work");
        need(route.minimumDistance()==Math.max(0,route.initialDistance()-.28)&&route.requiredDistance()==route.initialDistance()+.28&&route.expiresAt()==108,
                "Single-step comparison cannot enlarge the fixed approach allowance, endpoint or expiry");
        need(NativeJobWalkPlanner.crowdContinuation(route,0,SINGLE_ORIGIN,100,SINGLE_BODIES,(a,b)->true).valid(),"The same suffix verifier must own the new admission");
    }
    static void continuingGreedyPreventsComparison(){
        var bodies=List.of(new NativeJobWalkPlanner.Point(.7,64,0));var rays=greedyScan(SINGLE_ORIGIN,bodies);int[] calls={0};
        need(rays.stream().anyMatch(r->r.acceptedSteps()>=2),"Control must contain a genuinely continuing greedy ray");
        var result=NativeJobWalkPlanner.crowdRouteAfterSingleStep(SINGLE_ORIGIN,rays,.28,bodies,spent(rays),6,100,(a,b)->{calls[0]++;return true;});
        need(result.route()==null&&result.inspected()==spent(rays)&&calls[0]==0,"Another continuing greedy direction prevents every comparison floor query");
    }
    static void singleStepRequiresCompleteHonestScan(){
        var rays=greedyScan(SINGLE_ORIGIN,SINGLE_BODIES);
        for(int mode=0;mode<3;mode++){
            var altered=new ArrayList<>(rays);int work=spent(rays);
            if(mode==0)altered.removeLast();else if(mode==1)work=16;else altered.set(0,altered.get(1));
            try{singlePlan(altered,work,(a,b)->{throw new AssertionError("Invalid scan queried native geometry");});throw new AssertionError("Incomplete, duplicated or reset-budget proof accepted");}
            catch(IllegalArgumentException expected){}
        }
        int[] calls={0};var unavailable=NativeJobWalkPlanner.crowdRouteAfterSingleStep(SINGLE_ORIGIN,rays,.28,SINGLE_BODIES,17,0,100,(a,b)->{calls[0]++;return true;});
        need(unavailable.route()==null&&calls[0]==0,"A refused heading cannot be relabeled as the retained one-step winner");
    }
    static void singleStepEndpointSupportIsNotSweptSupport(){
        var rays=greedyScan(SINGLE_ORIGIN,SINGLE_BODIES);int[] calls={0};
        var blocked=singlePlan(rays,17,(a,b)->{calls[0]++;return false;});
        need(blocked.route()==null&&calls[0]>0&&blocked.inspected()<=128,"All cached endpoints can be clear while actual swept geometry refuses every route");
        var pruned=new ArrayList<NativeJobWalkPlanner.GreedyRay>();
        for(int i=0;i<16;i++)pruned.add(i==6?rays.get(i):new NativeJobWalkPlanner.GreedyRay(rays.get(i).heading(),1,0,false));
        calls[0]=0;var heading=rays.get(6).heading();
        singlePlan(pruned,spent(pruned),(a,b)->{
            calls[0]++;double cross=(b.x()-SINGLE_ORIGIN.x())*heading.z()-(b.z()-SINGLE_ORIGIN.z())*heading.x();
            need(Math.abs(cross)<1e-9,"Cached false endpoints may prune only their own impossible swept ray");return true;
        });
        need(calls[0]>0,"A retained supported endpoint still needs actual swept checks");
    }
    static void singleStepUsesOnlyRemainingOriginalBudget(){
        var origin=new NativeJobWalkPlanner.Point(0,64,0);var bodies=new ArrayList<NativeJobWalkPlanner.Point>();
        bodies.add(new NativeJobWalkPlanner.Point(.1,64,0));var directions=headings();
        for(int i=0;i<16;i++)for(int n=1;n<=4;n++)if(i!=15||n!=4)bodies.add(origin.add(directions.get(i),.56*n));
        var rays=greedyScan(origin,bodies);int work=spent(rays),calls[]={0};
        need(bodies.size()==64&&work==32&&rays.stream().allMatch(r->r.acceptedSteps()==1),"Dense synthetic ring retains every original body and actual two-inspection prefix");
        var result=NativeJobWalkPlanner.crowdRouteAfterSingleStep(origin,rays,.28,bodies,work,0,100,(a,b)->{calls[0]++;return true;});
        need(result.route()==null&&result.inspected()==128&&calls[0]==128-work,
                "An exhausted comparison must keep its original greedy fallback without resetting or enlarging the shared128 inspections");
    }
    static void wallPocket(){
        // Actual accepted step counts in direction order, ba4dc0733,
        // artifact 16677415978, native ticks 2855 and 2895. At least
        // three visible steering bodies within four blocks in each row.
        double[][] cases={{7,4,4,3,3,4,3,1,1,1,1,2,2,2,2,3},
                          {1,1,1,1,1,2,5,5,4,5,4,6,2,1,1,1}};
        int[] chosen={12,0};
        for(int n=0;n<cases.length;n++){
            double[] fan=Arrays.stream(cases[n]).map(x->x*.28).toArray();
            var before=fan.clone();
            double floor=NativeJobWalkPlanner.retreatFloor(fan,.28,true);
            need(fan[chosen[n]]<floor&&Arrays.stream(fan).anyMatch(x->x>=floor),
                    "Exclude the stalled wall input and preserve measured routes");
            need(NativeJobWalkPlanner.retreatFloor(fan,.28,false)==0&&Arrays.equals(before,fan),
                    "No crowd restriction on ordinary movement and no changed measurements");
        }
        for(double step:new double[]{.18,.28}){
            double[] fan=new double[16];fan[0]=8*step;fan[15]=2*step;
            need(NativeJobWalkPlanner.retreatFloor(fan,step,true)==0,"Isolated long ray cannot eliminate short turns");
            fan[15]=4*step;
            need(NativeJobWalkPlanner.retreatFloor(fan,step,true)==3*step,"The supported fan wraps across zero");
            Arrays.fill(fan,step);
            need(NativeJobWalkPlanner.retreatFloor(fan,step,true)==0,"Tight paths keep original choices");
        }
    }
    public static void main(String[] args){
        need(args.length==1,"One explicit control required");
        switch(args[0]){
            case "retained_pressure"->compareSupportedHeadings();
            case "footwork"->footwork();
            case "turning_room"->escapeFan();
            case "wall_pocket"->wallPocket();
            case "recorded_blocked_center"->recordedBlockedCenter();
            case "blocked_connector"->blockedConnector();
            case "body_blocks_connector"->bodyBlocksOnlyReachableConnector();
            case "clear_original_center"->originalClearCenter();
            case "closed_gate_mining"->closedGateRetainsMining();
            case "bounded_unreachable"->boundedAndUnreachable();
            case "finite_immutable"->finiteAndImmutable();
            case "greedy_precedes_passage"->greedyPrecedesPassage();
            case "frozen_passage"->frozenRoute();
            case "blocked_passage_interior"->blockedPassageInterior();
            case "live_passage_revalidation"->livePassageRevalidation();
            case "passage_expiry_drift_budget"->passageExpiryDriftAndBudget();
            case "passage_floor_bounds"->passageFloorAndBounds();
            case "complete_single_step_comparison"->completeSingleStepComparison();
            case "continuing_greedy_prevents_comparison"->continuingGreedyPreventsComparison();
            case "single_step_complete_scan"->singleStepRequiresCompleteHonestScan();
            case "single_step_swept_support"->singleStepEndpointSupportIsNotSweptSupport();
            case "single_step_remaining_budget"->singleStepUsesOnlyRemainingOriginalBudget();
            default->throw new AssertionError("Unknown control");
        }
        System.out.println("PASS "+args[0]);
    }
}
'''

_crowd = json.loads(CROWD_FIXTURE.read_text(encoding='utf-8'))
def _crowd_point(p):
    return 'new NativeJobWalkPlanner.Point(' + ','.join(repr(p[k]) for k in ('x', 'y', 'z')) + ')'
JAVA_PROBE = JAVA_PROBE.replace('/*CROWD_BODIES*/', ','.join(_crowd_point(b['position']) for b in _crowd['bodies']))
JAVA_PROBE = JAVA_PROBE.replace('/*CROWD_HEADINGS*/', ','.join(_crowd_point(p) for p in _crowd['modeled_headings']))


class NativeJobWalkPlannerJdkTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.javac, cls.java = shutil.which('javac'), shutil.which('java')
        if not cls.javac or not cls.java:
            raise AssertionError('JDK21 javac and java are required for actual planner controls.')
        cls.temporary = tempfile.TemporaryDirectory(prefix='hg-job-walk-planner-')
        cls.addClassCleanup(cls.temporary.cleanup)
        temporary = Path(cls.temporary.name)
        cls.classes = temporary / 'classes'
        cls.classes.mkdir()
        probe = temporary / 'NativeJobWalkPlannerProbe.java'
        probe.write_text(JAVA_PROBE, encoding='utf-8')
        result = subprocess.run([cls.javac, '-J-Xmx128m', '--release', '21', '-encoding', 'UTF-8',
                                 '-classpath', str(cls.classes), '--source-path', str(cls.classes),
                                 '-d', str(cls.classes), str(HELPER), str(probe)],
                                cwd=ROOT, capture_output=True, text=True, timeout=45, check=False)
        if result.returncode:
            raise AssertionError('Actual planner compilation failed:\n' + (result.stdout + result.stderr)[-16384:])
        print('HG_NATIVE_JOB_WALK_PLANNER_JDK_COMPILED ' + json.dumps({
            'scope': 'Actual pure-JDK helper controls; no native replay or historical enemy reconstruction.',
            'helper_sha256': hashlib.sha256(HELPER.read_bytes()).hexdigest(),
            'probe_sha256': hashlib.sha256(JAVA_PROBE.encode('utf-8')).hexdigest(),
            'declared_probe_cases': len(unittest.defaultTestLoader.getTestCaseNames(cls)),
            'crowd_fixture_sha256': hashlib.sha256(CROWD_FIXTURE.read_bytes()).hexdigest(),
        }, sort_keys=True))

    def run_probe(self, case):
        result = subprocess.run([self.java, '-Xms16m', '-Xmx64m', '-classpath', str(self.classes), PROBE_CLASS, case],
                                cwd=ROOT, capture_output=True, text=True, timeout=15, check=False)
        self.assertEqual(result.returncode, 0, (result.stdout + result.stderr)[-16384:])
        self.assertEqual(result.stdout.strip(), 'PASS ' + case)

    def test_two_observed_short_wall_inputs_with_clear_adjacent_routes(self):
        self.run_probe('wall_pocket')

    def test_recorded_clear_pose_uses_open_gate_without_forcing_blocked_center(self):
        self.run_probe('recorded_blocked_center')

    def test_clear_endpoint_cannot_authorize_a_connector_through_bars(self):
        self.run_probe('blocked_connector')

    def test_current_body_can_refuse_the_only_reachable_connector(self):
        self.run_probe('body_blocks_connector')

    def test_original_clear_center_keeps_ordinary_route(self):
        self.run_probe('clear_original_center')

    def test_genuinely_closed_gate_keeps_normal_mining_waypoint(self):
        self.run_probe('closed_gate_mining')

    def test_original_search_budget_and_unreachable_fallback(self):
        self.run_probe('bounded_unreachable')

    def test_nonfinite_target_and_immutable_plan(self):
        self.run_probe('finite_immutable')

    def test_available_original_greedy_choice_prevents_fallback(self):
        self.run_probe('greedy_precedes_passage')

    def test_frozen_original_positions_admit_only_a_bounded_model_passage(self):
        self.run_probe('frozen_passage')

    def test_better_endpoints_do_not_excuse_an_obstructed_interior(self):
        self.run_probe('blocked_passage_interior')

    def test_every_next_packet_requires_current_complete_suffix(self):
        self.run_probe('live_passage_revalidation')

    def test_expiry_pose_drift_and_existing_work_budget_are_fail_closed(self):
        self.run_probe('passage_expiry_drift_budget')

    def test_retreat_revisits_decay_without_erasing_legal_routes(self):
        self.run_probe('footwork')

    def test_retreat_turning_room_uses_contiguous_admitted_headings(self):
        self.run_probe('turning_room')

    def test_compare_admitted_prefixes_before_continuing_into_pack(self):
        self.run_probe('retained_pressure')

    def test_fixed_distance_floor_and_original_input_bounds(self):
        self.run_probe('passage_floor_bounds')

    def test_complete_one_step_scan_compares_a_genuinely_longer_passage(self):
        self.run_probe('complete_single_step_comparison')

    def test_any_continuing_greedy_ray_prevents_comparison_queries(self):
        self.run_probe('continuing_greedy_prevents_comparison')

    def test_complete_distinct_scan_and_actual_spent_count_are_required(self):
        self.run_probe('single_step_complete_scan')

    def test_cached_endpoints_cannot_substitute_for_swept_support(self):
        self.run_probe('single_step_swept_support')

    def test_one_step_comparison_exhausts_only_remaining_original_budget(self):
        self.run_probe('single_step_remaining_budget')


if __name__ == '__main__':
    unittest.main()
