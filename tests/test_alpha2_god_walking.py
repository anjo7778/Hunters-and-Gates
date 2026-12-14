"""Compile the actual God walking planner against bounded synthetic geometry.

These controls exercise search and floor/step policy from the tracked Java file.
They do not qualify Minecraft packet handling, generated worlds, God admission,
combat, or any original native journey.
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchGodContinuation.java"
COLUMNS = SOURCE.with_name("NpcGroundColumns.java")
PROBE_CLASS = "com.huntersandgates.test.GodWalkingProbe"
JAVA_PROBE = r"""
package com.huntersandgates.test;

import java.util.*;
import java.util.function.*;
import static com.huntersandgates.test.NativeSharedMonarchGodContinuation.Walking.*;

public final class GodWalkingProbe {
    static final Box BODY=new Box(-.3,0,-.3,.3,1.8,.3);
    static final Predicate<Point> ALL=at->true;
    static void need(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    static final class World implements Terrain {
        final List<Box> blocks=new ArrayList<>(),entities=new ArrayList<>(),liquids=new ArrayList<>();
        Box loaded=new Box(-1000,-100,-1000,1000,100,1000);
        World floor(){blocks.add(new Box(-200,0,-200,200,1,200));return this;}
        boolean available(Box q){return q.minX()>=loaded.minX()&&q.maxX()<=loaded.maxX()
                &&q.minY()>=loaded.minY()&&q.maxY()<=loaded.maxY()&&q.minZ()>=loaded.minZ()&&q.maxZ()<=loaded.maxZ();}
        public List<Box> floors(Box q){return available(q)?blocks.stream().filter(q::intersects).toList():List.of();}
        public boolean clear(Box q){return available(q)&&blocks.stream().noneMatch(q::intersects)
                &&entities.stream().noneMatch(q::intersects)&&liquids.stream().noneMatch(q::intersects);}
    }
    static Plan plan(Point start,World world,Predicate<Point> allowed,Predicate<Point> goal,ToDoubleFunction<Point> distance){
        return search(start,4096,48,at->neighbors(at,BODY,.6,world,allowed),goal,distance);
    }
    static void checkedPath(Point start,List<Point> points,World world,Predicate<Point> allowed){
        for(var next:points){
            var actual=traverse(start,next.x(),next.z(),BODY,.6,world,allowed);
            need(next.equals(actual),"Every returned edge must still have an actual supported clear traversal");start=next;
        }
    }
    static void raisedMarker(){
        var world=new World().floor();Point start=new Point(8.5,1,13.5);
        var marker=new Point(15.5,3,8.5);var target=new Box(15.2,3,8.2,15.8,5,8.8);
        var room=new Box(0,0,0,31,14,31);
        // The old squared-distance <4 goal cannot be true on this y=1 floor.
        need(Math.pow(marker.y()-start.y(),2)==4,"Elevated-marker regression must retain its exact two-block difference");
        var result=plan(start,world,room::contains,at->inReach(at,1.62,target,3),at->at.horizontalDistance(marker));
        need(result.complete()&&!result.points().isEmpty(),"Raised original marker must admit an ordinary reachable floor stance");
        need(result.points().stream().allMatch(at->at.y()==1),"Boss height cannot supply vertical travel");
        checkedPath(start,result.points(),world,room::contains);
        var boundary=new Point(12.2,1.38,8.5);
        need(!inReach(boundary,1.62,target,3),"Native strict less-than interaction boundary must remain strict");
        need(!inReach(start,1.62,target,Double.POSITIVE_INFINITY),"Invalid reach cannot authorize travel");
    }
    static void pursuit(){
        var here=new Point(.5,1,.5);var there=new Point(14.5,1,.5);
        var a=new Region(new Box(0,0,0,7,5,3),false);
        var b=new Region(new Box(7,0,0,15,5,3),false);
        var c=new Region(new Box(6,0,0,8,5,2),true);
        var graph=List.of(a,b,c);
        need(pursuitRegion(List.of(a,b),here,there)==-1,"No invented doorway");
        need(pursuitRegion(graph,here,there)==1,"Active body in connected room");
        need(pursuitRegion(graph,here,new Point(6.5,1,.5))==0,"Prefer current room in overlap");
        need(pursuitRegion(graph,here,new Point(14,9,.5))==-1,"Unrecorded floor");
        need(pursuitRegion(graph,here,new Point(Double.NaN,1,.5))==-1,"Invalid body");
    }
    static void distantRooms(){
        var world=new World().floor();
        var entrance=new Region(new Box(0,0,0,17,8,17),false);
        var lair=new Region(new Box(-2,0,-110,29,14,-79),false);
        var corridor=new Region(new Box(7,1,-80,10,5,1),true);
        var regions=List.of(entrance,lair,corridor);Point start=new Point(8.5,1,13.5);
        need(regions(regions,start,Set.of(1)).equals(List.of(0,2,1)),"Read-only room graph must use the recorded carved corridor");
        Predicate<Point> firstArea=at->entrance.bounds().contains(at)||corridor.bounds().contains(at);
        var first=plan(start,world,firstArea,corridor.bounds()::contains,corridor.bounds()::horizontalDistance);
        need(first.complete(),"The first nearby corridor waypoint must be reachable although the lair is over 48 blocks away");
        var mid=first.points().getLast();
        need(regions(regions,mid,Set.of(1)).equals(List.of(2,1)),"Entering a real corridor must advance the observed route");
        Predicate<Point> secondArea=at->corridor.bounds().contains(at)||lair.bounds().contains(at);
        var prefix=plan(mid,world,secondArea,lair.bounds()::contains,lair.bounds()::horizontalDistance);
        need(!prefix.complete()&&!prefix.points().isEmpty()&&prefix.visited()<=4096,"Distant finite search must return an advancing prefix");
        var advanced=prefix.points().getLast();
        need(lair.bounds().horizontalDistance(advanced)<lair.bounds().horizontalDistance(mid),"Prefix must make measured progress");
        need(prefix.points().stream().allMatch(at->Math.abs(at.x()-mid.x())<=48&&Math.abs(at.z()-mid.z())<=48),
                "The original 48-block local bound must hold");
        var finish=plan(advanced,world,secondArea,lair.bounds()::contains,lair.bounds()::horizontalDistance);
        need(finish.complete(),"Replanning from supported progress must reach the next native room");
        checkedPath(start,first.points(),world,firstArea);checkedPath(mid,prefix.points(),world,secondArea);
        checkedPath(advanced,finish.points(),world,secondArea);
    }
    static void unrecordedConnections(){
        Region a=new Region(new Box(0,0,0,10,5,10),false),b=new Region(new Box(10,0,0,20,5,10),false);
        Point start=new Point(2.5,1,2.5);
        need(regions(List.of(a,b),start,Set.of(1)).isEmpty(),"Adjacent room shells cannot invent a door");
        var real=new Region(new Box(9,1,4,11,4,7),true);
        need(regions(List.of(a,b,real),start,Set.of(1)).equals(List.of(0,2,1)),"Observed doorway must connect both original rooms");
        var corner=new Region(new Box(10,1,10,12,4,12),true);
        need(regions(List.of(a,b,corner),start,Set.of(1)).isEmpty(),"Corner contact alone cannot invent a doorway");
    }
    static void awayFromGoal(){
        var world=new World().floor();world.blocks.add(new Box(4,1,0,5,5,6));
        var area=new Box(0,0,0,10,8,10);Point start=new Point(3.5,1,3.5),end=new Point(7.5,1,3.5);
        var result=plan(start,world,area::contains,end::equals,at->at.horizontalDistance(end));
        need(result.complete(),"A complete local search must permit the initial detour away from the goal");
        need(result.points().stream().anyMatch(at->at.z()>=6.5),"The route must actually go around the wall");
        checkedPath(start,result.points(),world,area::contains);
    }
    static void unloaded(){
        var world=new World().floor();world.loaded=new Box(-10,-10,-10,4,10,10);
        Point start=new Point(2.5,1,.5),end=new Point(6.5,1,.5);
        var result=plan(start,world,ALL,end::equals,at->at.horizontalDistance(end));
        need(!result.complete(),"Unloaded terrain cannot qualify a complete route");
        for(var at:result.points())need(world.available(BODY.move(at))&&supported(at,BODY,world),"Prefix cannot enter unavailable geometry");
        need(traverse(new Point(3.5,1,.5),4.5,.5,BODY,.6,world,ALL)==null,"No synthetic support beyond the loaded boundary");
        var noFloor=new World();
        need(!supported(start,BODY,noFloor),"Clear air cannot supply floor support");
    }
    static void ordinaryStairs(){
        var world=new World().floor();
        world.blocks.add(new Box(1,1,-1,2,1.5,1));
        world.blocks.add(new Box(1.5,1.5,-1,2,2,1));
        world.blocks.add(new Box(2,1,-1,4,2,1));
        Point start=new Point(.5,1,0),end=new Point(1.5,2,0);
        need(end.equals(traverse(start,end.x(),end.z(),BODY,.6,world,ALL)),
                "Two genuine half-block stair rises must traverse the full one-block endpoint difference");
        var at=start;int inputs=0;
        while(at.horizontalDistance(end)>1.0e-6){
            var next=advance(at,end,.24,BODY,.6,world,ALL);
            need(next!=null&&next.horizontalDistance(at)<=.240001&&Math.abs(next.y()-at.y())<=.600001,
                    "Every actual input must retain ordinary horizontal and vertical bounds");
            need(supported(next,BODY,world),"Every stair input must land on actual shape support");
            at=next;need(++inputs<12,"Stair traversal must advance, not loop");
        }
        need(at.equals(end),"Step inputs must reach the real stair top without a supplied endpoint height");
        need(start.equals(traverse(end,start.x(),start.z(),BODY,.6,world,ALL)),"The same loaded stairs permit supported descent");
    }
    static void tooHigh(){
        var world=new World().floor();world.blocks.add(new Box(1,1,-1,4,2,1));
        Point start=new Point(.5,1,0),end=new Point(1.5,2,0);
        need(supported(start,BODY,world)&&supported(end,BODY,world),"Both full-block-rise endpoints must be independently valid");
        need(traverse(start,end.x(),end.z(),BODY,.6,world,ALL)==null,"A full-block wall is not an ordinary half-step staircase");
        need(traverse(start,end.x(),end.z(),BODY,1,world,ALL)==null,"Caller cannot introduce a larger step grant");
        need(advance(start,end,.25,BODY,.6,world,ALL)==null,"Caller cannot increase native horizontal input speed");
    }
    static void burst(){
        var origin=new Point(0,1,0);var enemy=new Point(16.4,1,0);var floor=new World().floor();
        var cue=Burst.observe(10,origin,enemy);
        need(cue!=null&&flank(origin,enemy,BODY,.6,floor,ALL)==null,"old tangent cannot address distant visible pulses");
        need(Burst.observe(10,origin,new Point(8,1,0))==null&&Burst.observe(10,origin,new Point(25,1,0))==null,"bounded band");
        var guard=new Point(0,1,-3);
        var next=cue.escape(11,origin,List.of(guard),BODY,.6,floor,ALL);
        need(next!=null&&next.z()>0&&next.horizontalDistance(guard)>3,"avoid nearby melee body");
        need(cue.escape(11,origin,List.of(guard),BODY,.6,floor,q->q.z()<=0)==null,"do not strafe into nearer hostile");
        need(cue.escape(11,origin,List.of(),BODY,.6,new World(),ALL)==null,"no support");
        need(cue.escape(11,origin,List.of(),BODY,.6,floor,q->false)==null,"region denied");
        need(cue.escape(10,origin,List.of(),BODY,.6,floor,ALL)==null&&cue.escape(41,origin,List.of(),BODY,.6,floor,ALL)==null,"no instant or stale action");
        var at=origin;
        for(int t=11;t<=40;t++){
            var moved=cue.escape(t,at,List.of(),BODY,.6,floor,ALL);
            if(moved==null)break;
            need(moved.horizontalDistance(at)<=.240001&&moved.horizontalDistance(origin)>at.horizontalDistance(origin),"bounded outward movement");
            at=moved;
        }
        need(at.horizontalDistance(origin)>=5.5&&at.horizontalDistance(origin)<=6.241,"escape a pulse footprint");
        floor.liquids.add(new Box(-2,1,-2,2,2,-.31));
        floor.entities.add(new Box(-2,1,.31,2,2,2));
        need(cue.escape(12,origin,List.of(),BODY,.6,floor,ALL)==null,"recheck liquids and bodies");
    }
    static void group(){
        Point start=new Point(0,1,0),aim=new Point(16,1,0),a=new Point(5.575,1,0),b=new Point(0,1,6.275);
        var threats=List.of(a,b);var floor=new World().floor();
        var next=spaceGroup(start,aim,threats,BODY,.6,floor,ALL);
        need(next!=null&&next.horizontalDistance(start)<=.240001&&next.horizontalDistance(a)>5.75
                &&next.horizontalDistance(b)>=6.275,"retreat out of overlap without closing on second guard");
        var other=spaceGroup(start,aim,List.of(b,a),BODY,.6,floor,ALL);
        need(next.equals(other),"list order does not decide which guard is ignored");
        need(spaceGroup(start,aim,threats,BODY,.6,floor,q->q.x()>=0)==null,"no retreat across region boundary");
        need(spaceGroup(start,aim,threats,BODY,.6,new World(),ALL)==null,"no unsupported retreat");
        need(spaceGroup(start,aim,List.of(a),BODY,.6,floor,ALL)==null,"retain single guard approach");
        need(spaceGroup(start,aim,Collections.nCopies(17,a),BODY,.6,floor,ALL)==null,"bounded group");
        need(spaceGroup(start,aim,List.of(a,new Point(Double.NaN,1,1)),BODY,.6,floor,ALL)==null,"nonfinite");
        var clear=List.of(new Point(0,1,-7.6),new Point(0,1,7.6));
        var onward=spaceGroup(start,aim,clear,BODY,.6,floor,ALL);
        need(onward!=null&&onward.horizontalDistance(aim)<15.77,"resume travel when clear");
        floor.entities.add(new Box(-1,1,-1,-.301,3,1));
        floor.liquids.add(new Box(-1,1,-1,1,3,-.301));
        need(spaceGroup(start,aim,threats,BODY,.6,floor,ALL)==null,"revalidate blocked swept retreat");
    }
    static void shoulder(){
        var at=new Point(0,1,0);
        var eye=new Point(9,2.35,0);
        var world=new World().floor();
        var aim=new SightHold();var id=new UUID(3,4);
        need(!aim.settled(id,1,eye)&&!aim.settled(id,2,eye)&&aim.settled(id,3,eye),"three separate live sightings");
        need(!aim.settled(id,4,new Point(9.35,2.35,0))&&!aim.settled(id,5,eye),"knockback");
        need(!aim.settled(id,6,new Point(9,2.8,0))&&!aim.settled(id,7,eye),"vertical displacement");
        need(!aim.settled(id,8,eye)&&!aim.settled(id,10,eye),"visibility lost");
        need(!aim.settled(id,11,eye)&&!aim.settled(new UUID(3,5),12,eye),"do not transfer aim");
        need(!aim.settled(id,14,new Point(Double.NaN,0,0))&&!aim.settled(id,15,eye),"invalid sample");
        need(standardLane(at,eye,world),"open supported approach");
        world.blocks.add(new Box(-1,2,-2,1,4,-1));
        need(!standardLane(at,eye,world),"player ray clear but summoning shoulder obstructed");
        need(standardLane(new Point(0,1,3),eye,world),"different supported lane clears obstacle");
        world.blocks.add(new Box(4,1,-4,5,4,4));
        need(!standardLane(new Point(0,1,3),eye,world),"partial wall along projected path");
        need(!standardLane(at,new Point(11,2,0),world)&&!standardLane(at,new Point(0,2,0),world)
                &&!standardLane(at,new Point(Double.NaN,2,0),world),"bounded position and heading");
        var limited=new World().floor();
        limited.loaded=new Box(-1,0,-1,15,5,3);
        need(!standardLane(at,eye,limited),"unavailable shoulder");
    }
    static void footing(){
        var memory=new Footing();var floor=new World().floor();var start=new Point(0,1,0);
        memory.seen(340,"special_devour");
        need(!memory.hurt(341,start),"unrelated cue cannot trigger");
        memory.seen(342,"special_collapse");
        need(!memory.hurt(383,start),"expired warning");
        memory.seen(400,"special_collapse");
        need(!memory.active(425)&&memory.hurt(426,start)&&!memory.active(426),"no movement before or during contact");
        need(memory.escape(427,start,List.of(),BODY,.6,new World(),ALL)==null,"support required");
        need(memory.escape(427,start,List.of(),BODY,.6,floor,q->false)==null,"regions required");
        var guard=new Point(3,1,0);
        var at=start;
        for(int tick=427;tick<=452;tick++){
            if(tick==436||tick==446)need(!memory.hurt(tick,at),"pulses cannot reset anchor");
            if(at.horizontalDistance(start)>=6)break;
            var next=memory.escape(tick,at,List.of(guard),BODY,.6,floor,ALL);
            need(next!=null&&next.horizontalDistance(at)<=.240001&&next.horizontalDistance(start)>at.horizontalDistance(start)
                    &&next.horizontalDistance(guard)>=3,"walk away from own exposure and nearer guard");
            at=next;
        }
        need(at.horizontalDistance(start)>=6&&memory.escape(453,at,List.of(),BODY,.6,floor,ALL)==null,"stop after walking clear");
        need(memory.returning(506,at,new Point(-5.95,1,0))&&!memory.returning(507,at,new Point(-5.95,1,0)),
                "ordinary combat steering cannot immediately return onto a lingering attack");
        need(!memory.hurt(508,at),"no stale pulse after expiry");
    }
    static void staleSignals(){
        var w=new WarningWindow();
        UUID split=new UUID(0,1),other=new UUID(0,2);
        need(w.observe(split,1,1269)==0,"new warning");
        need(w.observe(other,1,1301)==0,"another source with the same sequence");
        int reactions=0;
        for(int age=1301;age<=1350;age++){
            int delta=w.observe(other,1,age);
            need(delta==age-1301,"repeated display cannot refresh the clock");
            if(WarningWindow.reacting(delta))reactions++;
        }
        need(reactions==12&&!WarningWindow.reacting(w.observe(split,1,1351)),"no endless orbit or rearm on reacquiring sight");
        need(w.observe(other,2,1400)==0&&w.observe(other,1,1401)<0,"true new swing and stale signal");
        need(w.observe(other,2,1406)==6&&w.observe(other,2,1399)<0,"real impact within the window and no clock reversal");
        need(!WarningWindow.reacting(w.observe(other,2,1412))&&!WarningWindow.reacting(-1),"bounded response");
        for(int i=3;i<=256;i++)need(w.observe(new UUID(0,i),4,1413)==0,"bounded new attacker");
        need(w.observe(new UUID(0,257),1,1414)<0&&w.observe(split,2,1415)==0,"retain existing actors at capacity");
    }
    static void special(){
        String name="special_signature_first_draft_surge";
        Point at=new Point(0,1,0),far=new Point(12,1,0);
        var floor=new World().floor();
        need(fieldSpecial(name)&&fieldSpecial("special_void_rend")&&fieldSpecial("special_chaos_maul"),"visible specials");
        for(String ignored:new String[]{null,"walk","special_","special_devour_extra","attack","phase_transition"})
            need(evadeSpecial(ignored,at,far,List.of(),BODY,.6,floor,ALL)==null,"deny unobserved or unrelated action");
        Point step=evadeSpecial(name,at,far,List.of(),BODY,.6,floor,ALL);
        for(String warning:List.of("special_seraphic_guard","special_fallen_light",
                "special_broken_wings","special_radiant_slam")){
            need(citadelClose(warning)&&citadelCue(warning,0,5.2*5.2)&&citadelCue(warning,11,64)
                    &&!citadelCue(warning,12,16)&&!citadelCue(warning,0,65)
                    &&!citadelCue(warning+"_fake",0,16)&&!attackCue(warning),"local visible close cue");
        }
        String beam="special_sanctified_beam";
        need(citadelCue(beam,0,11.322916*11.322916)&&citadelCue(beam,11,324)
                &&citadelCue("attack2",0,9),"public Citadel warnings");
        need(!citadelCue(beam,12,121)&&!citadelCue(beam,-1,121)&&!citadelCue(beam,0,64)
                &&!citadelCue(beam,0,325)&&!citadelCue("attack2",0,81)&&!citadelCue(null,0,4)
                &&!citadelCue(beam,0,Double.NaN)&&!citadelCue(beam+"_extra",0,81),"no stale or unrelated warning");
        need(!fieldSpecial(beam)&&evadeSpecial(beam,at,far,List.of(),BODY,.6,floor,ALL).equals(step)
                &&evadeSpecial(beam,at,far,List.of(),BODY,.6,new World(),ALL)==null,"Citadel only, ordinary support");
        need(step!=null&&Math.abs(step.z())>.23&&step.horizontalDistance(at)<=.240001,"one ordinary lateral step");
        Point blocked=new Point(0,1,Math.copySign(3,step.z()));
        var other=evadeSpecial(name,at,far,List.of(blocked),BODY,.6,floor,ALL);
        need(other!=null&&other.z()*step.z()<0,"prefer side away from another close guard");
        need(evadeSpecial(name,at,far,List.of(blocked,new Point(0,1,-blocked.z())),BODY,.6,floor,ALL)==null,"no squeeze");
        need(evadeSpecial(name,at,far,List.of(),BODY,.6,new World(),ALL)==null,"no support");
        need(evadeSpecial(name,at,far,List.of(),BODY,.6,floor,p->p.z()==0)==null,"no invented corridor");
        for(double distance:new double[]{0,7.99,8,18.01,Double.NaN})
            need(evadeSpecial(name,at,new Point(distance,1,0),List.of(),BODY,.6,floor,ALL)==null,"range");
    }
    static void withdrawal(){
        need(attackCue("attack")&&attackCue("attack_2")&&attackCue("attack3")
                &&!attackCue("idle")&&!attackCue(null)&&!attackCue("pre_attack"),"public attack cues only");
        Point a=new Point(0,1,0),guard=new Point(5.108886,1,0);
        var floor=new World().floor();
        var moved=withdraw(a,guard,List.of(guard),BODY,.6,floor,ALL);
        need(moved!=null&&moved.horizontalDistance(guard)>5.34&&moved.horizontalDistance(a)<=.240001,
                "gain real clearance from observed fatal range, ordinary step only");
        need(withdraw(a,guard,List.of(),BODY,.6,floor,ALL)==null,"no invisible guard");
        need(withdraw(a,guard,List.of(guard),BODY,.6,new World(),ALL)==null,"no guessed floor");
        need(withdraw(a,guard,List.of(guard),BODY,.6,floor,p->p.x()>=0&&p.z()==0)==null,"respect route limits");
        Point left=new Point(-2,1,0),upper=new Point(0,1,2),lower=new Point(0,1,-2);
        need(withdraw(a,guard,List.of(guard,left,upper,lower),BODY,.6,floor,ALL)==null,"no retreat through other guards");
        Point close=new Point(3.273,1,0),back=new Point(-4.5,1,0);
        var pinch=List.of(close,back);
        java.util.function.Predicate<Point> narrow=q->Math.abs(q.z())<.01;
        need(withdraw(a,close,pinch,BODY,.6,floor,narrow)==null,"strict retreat pinned");
        var escape=breakPin(a,close,pinch,BODY,.6,floor,narrow);
        var corner=new World().floor();
        corner.blocks.add(new Box(-2,1,-4,-.301,4,1));
        corner.blocks.add(new Box(-1,1,.301,4,4,2));
        var pinned=new Point(1.938,2,-1.438);
        need(flank(a,pinned,BODY,.6,corner,ALL)==null,"both ordinary flanks hit the wall");
        var side=cornerStep(a,pinned,BODY,.6,corner,ALL);
        need(side!=null&&side.z()<-.23&&side.horizontalDistance(a)<=.240001,"one supported step along wall");
        // The perpendicular is between the first two integer checks.
        // Both endpoint samples clear 1.7, but the actual pass does not.
        need(cornerStep(a,new Point(1.69,1,-1.32),BODY,.6,corner,ALL)==null,"continuous gap");
        need(cornerStep(a,pinned,BODY,.6,corner,q->q.z()>-2)==null,"incomplete corridor");
        need(cornerStep(a,new Point(.7,1,0),BODY,.6,corner,ALL)==null,"enemy overlap");
        need(cornerStep(a,new Point(Double.NaN,1,0),BODY,.6,corner,ALL)==null,"invalid target");
        corner.liquids.add(new Box(-1,1,-3,1,3,-2));
        need(cornerStep(a,pinned,BODY,.6,corner,ALL)==null,"water ahead");
        need(escape!=null&&escape.horizontalDistance(a)<=.240001&&escape.horizontalDistance(close)>3.5
                &&escape.horizontalDistance(back)>=4,"supported withdrawal into a safe gap");
        need(breakPin(a,close,List.of(close,new Point(-4.12,1,0)),BODY,.6,floor,narrow)==null,"protect secondary margin");
        need(breakPin(a,close,List.of(close,left),BODY,.6,floor,ALL)==null,"closer threat wins");
        need(breakPin(a,close,List.of(left,upper),BODY,.6,floor,ALL)==null,"unseen warning");
        need(breakPin(a,close,pinch,BODY,.6,new World(),ALL)==null,"no blind movement");
        need(breakPin(a,close,pinch,BODY,.6,floor,q->false)==null,"no route");
        need(breakPin(a,close,Collections.nCopies(17,close),BODY,.6,floor,ALL)==null,"bounded threats");
        var far=new Point(7.5,1,0);
        need(withdraw(a,far,List.of(far),BODY,.6,floor,ALL)==null,"resume travel at margin");
        floor.entities.add(new Box(-1,1,-1,-.301,3,1));
        var next=withdraw(a,guard,List.of(guard),BODY,.6,floor,ALL);
        need(next==null||next.x()>=-.001,"blocked retreat cannot enter a body");
    }
    static void passage(){
        Point start=new Point(0,1,0),enemy=new Point(5,1,0),aim=new Point(16,1,0);
        var world=new World().floor();
        var old=start;
        for(int i=0;i<85;i++)old=flank(old,enemy,BODY,.6,world,ALL);
        need(old.horizontalDistance(aim)>5,"tangent stays near its original guard");
        var at=start;
        for(int i=0;i<85&&at.horizontalDistance(aim)>.25;i++){
            Point moved=passGuard(at,aim,List.of(enemy),BODY,.6,world,ALL);
            need(moved!=null&&moved.horizontalDistance(at)<=.240001&&moved.horizontalDistance(enemy)>=4.999999,
                    "avoid the moving line of contact without a longer step at "+i+" "+at);
            at=moved;
        }
        need(at.horizontalDistance(aim)<1,"pass the guard and approach the goal "+at);
        var other=new Point(0,1,3);
        var path=passGuard(start,aim,List.of(enemy,other),BODY,.6,world,ALL);
        need(path!=null&&path.z()<0,"choose the open side with two guards");
        need(passGuard(start,aim,List.of(enemy,other),BODY,.6,world,q->q.z()>=0)==null,"respect the current room");
        need(passGuard(start,aim,Collections.nCopies(17,enemy),BODY,.6,world,ALL)==null,"bounded crowd");
        need(passGuard(start,aim,List.of(enemy),BODY,.6,new World(),ALL)==null,"unsupported");
        world.blocks.add(new Box(-1,1,-2,1,4,-.31));
        world.entities.add(new Box(-1,1,.31,1,3,2));
        need(passGuard(start,aim,List.of(enemy),BODY,.6,world,ALL)==null,"no clipping a wall or body");
    }
    static void visibleFlank(){
        var a=new Point(0,1,0);var threat=new Point(3,1,0);var floor=new World().floor();
        var first=flank(a,threat,BODY,.6,floor,ALL);
        need(first!=null&&a.horizontalDistance(first)<=.240001&&first.z()<0&&first.horizontalDistance(threat)>3,"supported tangent");
        var other=flank(a,threat,BODY,.6,floor,v->v.z()>=0);
        need(other!=null&&other.z()>0&&other.horizontalDistance(threat)>3,"blocked side");
        need(flank(a,threat,BODY,.6,floor,v->false)==null&&flank(a,threat,BODY,.6,new World(),ALL)==null,"no region or support");
        need(flank(a,a,BODY,.6,floor,ALL)==null&&flank(a,new Point(9,1,0),BODY,.6,floor,ALL)==null,"bounded");
        floor.liquids.add(new Box(-2,1,-2,2,2,-.31));
        floor.entities.add(new Box(-2,1,.31,2,2,2));
        need(flank(a,threat,BODY,.6,floor,ALL)==null,"both swept lanes blocked");
    }
    static void sweptObstructions(){
        var diagonal=new World().floor();diagonal.blocks.add(new Box(1,1,0,2,5,1));
        Point start=new Point(.5,1,.5),end=new Point(1.5,1,1.5),turn=new Point(.5,1,1.5);
        need(supported(start,BODY,diagonal)&&supported(end,BODY,diagonal),"Clear diagonal endpoints must be exercised");
        need(traverse(start,end.x(),end.z(),BODY,.6,diagonal,ALL)==null,"The body sweep cannot clip a solid corner");
        need(turn.equals(traverse(start,turn.x(),turn.z(),BODY,.6,diagonal,ALL))
                &&end.equals(traverse(turn,end.x(),end.z(),BODY,.6,diagonal,ALL)),"The legal two-part route must remain available");
        var ceiling=new World().floor();ceiling.blocks.add(new Box(1,1,-1,2,1.5,1));
        ceiling.blocks.add(new Box(.4,3,-1,1.1,4,1));
        Point below=new Point(.5,1,0),above=new Point(1.5,1.5,0);
        need(supported(below,BODY,ceiling)&&supported(above,BODY,ceiling),"Low-ceiling endpoints must both remain clear");
        need(traverse(below,above.x(),above.z(),BODY,.6,ceiling,ALL)==null,"Rise sweep must reject overhead collision");
    }
    static void changedTerrain(){
        // Reproduce the observed 1.32-block first edge with a synthetic
        // support seam at the first .12 sample. This is not an assertion
        // about the block palette of the recorded Goblin Ruins.
        var seam=new World();
        seam.loaded=new Box(6147,95,4067,6153,101,4075);
        seam.blocks.add(new Box(6148,96,4072,6152,97,4074));
        seam.blocks.add(new Box(6148,96,4068,6152,97,4071.4));
        seam.blocks.add(new Box(6150,96,4071.4,6152,97,4072));
        Point from=new Point(6149.5,97,4071.8200000000015),toward=new Point(6149.5,97,4070.5);
        need(neighbors(from,BODY,.6,seam,ALL).contains(toward)
                &&advance(from,toward,.24,BODY,.6,seam,ALL)==null,"Graph edge can have a blocked packet");
        var options=departures(from,from,BODY,.6,seam,ALL);
        need(!options.isEmpty()&&!options.contains(toward),"Plan around a blocked first packet");
        for(var option:options)need(advance(from,option,.24,BODY,.6,seam,ALL)!=null,"Current supported departure");
        var detour=search(from,4096,48,at->departures(from,at,BODY,.6,seam,ALL),toward::equals,at->at.horizontalDistance(toward));
        need(detour.complete()&&options.contains(detour.points().getFirst()),"Reachable detour must remain available");
        var world=new World().floor();Point start=new Point(.5,1,.5),end=new Point(2.5,1,.5);
        var result=plan(start,world,ALL,end::equals,at->at.horizontalDistance(end));need(result.complete(),"Original clear path required");
        var next=result.points().getFirst();world.entities.add(new Box(.8,1,0,2,4,1));
        need(advance(start,next,.24,BODY,.6,world,ALL)==null,"An old path cannot authorize a newly obstructed body sweep");
        world.entities.clear();world.liquids.add(new Box(.8,1,0,2,3,1));
        need(advance(start,next,.24,BODY,.6,world,ALL)==null,"Native walking cannot silently become liquid travel");
    }
    static void firingPosition(){
        var start=new Point(2.5,1,2.5);var end=new Point(10.5,1,2.5);
        var world=new World().floor();
        world.blocks.add(new Box(3,1,0,4,5,5));
        var room=new Box(0,1,0,13,7,9);
        Predicate<Point> sight=at->at.x()>4.4&&at.z()>5.4;
        var path=sightPath(start,end,BODY,.6,world,room::contains,sight);
        need(path.complete()&&path.visited()<=256&&sight.test(path.points().getLast()),"Find a clear stance around a blocking wall");
        checkedPath(start,path.points(),world,room::contains);
        need(!sightPath(start,end,BODY,.6,world,room::contains,at->false).complete(),"Blocked sight cannot qualify a shot");
        world.loaded=new Box(0,0,0,3,6,4);
        need(!sightPath(start,end,BODY,.6,world,room::contains,sight).complete(),"No detour through unloaded terrain");
    }
    static void bounds(){
        Point start=new Point(.5,1,.5),end=new Point(500.5,1,.5);var world=new World().floor();
        var result=search(start,32,48,at->neighbors(at,BODY,.6,world,ALL),end::equals,at->at.horizontalDistance(end));
        need(!result.complete()&&result.visited()<=32&&!result.points().isEmpty(),"Finite exhaustion must retain only a bounded advancing prefix");
        checkedPath(start,result.points(),world,ALL);
        need(search(start,4097,48,at->List.of(),at->true,at->0).visited()==0,"Search cannot widen the original cell bound");
        need(search(start,4096,49,at->List.of(),at->true,at->0).visited()==0,"Search cannot widen the original radius");
        need(search(new Point(Double.NaN,1,0),4096,48,at->List.of(),at->true,at->0).visited()==0,"Nonfinite positions fail closed");
        need(traverse(start,Double.POSITIVE_INFINITY,0,BODY,.6,world,ALL)==null,"Nonfinite edges fail closed");
        try{result.points().add(start);throw new AssertionError("A verified path must be immutable");}catch(UnsupportedOperationException expected){}
    }
    public static void main(String[] args){
        need(args.length==1,"One explicit control required");
        switch(args[0]){
            case "withdrawal"->withdrawal();case "pursuit"->pursuit();case "shoulder"->shoulder();case "footing"->footing();case "signals"->staleSignals();case "special"->special();case "group"->group();case "passage"->passage();case "burst"->burst();case "flank"->visibleFlank();case "sight"->firingPosition();case "raised_marker"->raisedMarker();case "distant_rooms"->distantRooms();
            case "unrecorded_connections"->unrecordedConnections();case "away_from_goal"->awayFromGoal();
            case "unloaded"->unloaded();case "ordinary_stairs"->ordinaryStairs();case "too_high"->tooHigh();
            case "swept_obstructions"->sweptObstructions();case "changed_terrain"->changedTerrain();case "bounds"->bounds();
            default->throw new AssertionError("Unknown control");
        }
        System.out.println("PASS "+args[0]);
    }
}
"""


class GodWalkingJdkControls(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.javac, cls.java = shutil.which("javac"), shutil.which("java")
        if not cls.javac or not cls.java:
            raise AssertionError("JDK 21 is required; actual-planner controls cannot be skipped.")
        raw = SOURCE.read_text(encoding="utf-8")
        begin, end = "// BEGIN PURE WALKING PLANNER", "// END PURE WALKING PLANNER"
        if raw.count(begin) != 1 or raw.count(end) != 1:
            raise AssertionError("Exactly one tracked Java walking planner is required.")
        planner = raw[raw.index("\n", raw.index(begin)) + 1:raw.index(end)]
        wrapper = ("package com.huntersandgates.test;\nimport java.util.*;\nimport java.util.function.*;\n"
                   "final class NativeSharedMonarchGodContinuation {\n" + planner + "\n}\n")
        cls.temporary = tempfile.TemporaryDirectory(prefix="hg-god-walking-")
        cls.addClassCleanup(cls.temporary.cleanup)
        temporary = Path(cls.temporary.name)
        cls.classes = temporary / "classes"
        cls.classes.mkdir()
        subject, probe = temporary / SOURCE.name, temporary / "GodWalkingProbe.java"
        subject.write_text(wrapper, encoding="utf-8")
        probe.write_text(JAVA_PROBE, encoding="utf-8")
        result = subprocess.run(
            [cls.javac, "-J-Xmx128m", "--release", "21", "-encoding", "UTF-8", "-classpath", str(cls.classes),
             "--source-path", str(cls.classes), "-d", str(cls.classes), str(subject), str(COLUMNS), str(probe)],
            cwd=ROOT, capture_output=True, text=True, timeout=45, check=False)
        if result.returncode:
            raise AssertionError("Actual walking planner compilation failed:\n" + (result.stdout + result.stderr)[-12000:])
        print("HG_GOD_WALKING_JDK_COMPILED " + json.dumps({
            "scope": "Actual extracted planner plus original column helper; synthetic geometry only, no native qualification.",
            "source": SOURCE.relative_to(ROOT).as_posix(),
            "source_sha256": hashlib.sha256(raw.encode()).hexdigest(),
            "planner_sha256": hashlib.sha256(planner.encode()).hexdigest(),
            "column_helper_sha256": hashlib.sha256(COLUMNS.read_bytes()).hexdigest(),
            "declared_controls": len(unittest.defaultTestLoader.getTestCaseNames(cls)),
        }, sort_keys=True))

    def control(self, name):
        result = subprocess.run([self.java, "-Xms16m", "-Xmx64m", "-classpath", str(self.classes), PROBE_CLASS, name],
                                cwd=ROOT, capture_output=True, text=True, timeout=20, check=False)
        self.assertEqual(result.returncode, 0, (result.stdout + result.stderr)[-12000:])
        self.assertEqual(result.stdout.strip(), "PASS " + name)

    def test_paid_ranged_stance_requires_observed_sight(self): self.control("sight")
    def test_raised_marker_uses_native_reachable_floor_stance(self): self.control("raised_marker")
    def test_distant_rooms_use_recorded_connections_and_advancing_prefixes(self): self.control("distant_rooms")
    def test_shell_or_corner_contact_does_not_invent_a_connection(self): self.control("unrecorded_connections")
    def test_complete_search_allows_initial_detour_away_from_goal(self): self.control("away_from_goal")
    def test_unloaded_terrain_or_clear_air_does_not_supply_support(self): self.control("unloaded")
    def test_real_half_steps_traverse_without_larger_native_inputs(self): self.control("ordinary_stairs")
    def test_full_block_wall_or_larger_movement_grant_is_rejected(self): self.control("too_high")
    def test_clear_endpoints_do_not_authorize_corner_or_ceiling_collision(self): self.control("swept_obstructions")
    def test_each_input_rechecks_current_entities_and_liquids(self): self.control("changed_terrain")
    def test_visible_distant_burst_respects_crowds_and_floor(self): self.control("burst")
    def test_spacing_in_overlapping_guard_reach(self): self.control("group")
    def test_withdraw_on_visible_swing_only(self): self.control("withdrawal")
    def test_active_encounter_uses_native_regions(self): self.control("pursuit")
    def test_shoulder_and_corridor(self): self.control("shoulder")
    def test_collapse_uses_only_recent_cue_and_first_hurt_location(self): self.control("footing")
    def test_one_public_sequence_cannot_displace_every_defense(self): self.control("signals")
    def test_public_special_reaction_respects_other_guards(self): self.control("special")
    def test_supported_guard_pass(self): self.control("passage")
    def test_supported_flank_retains_input_and_floor_limits(self): self.control("flank")
    def test_finite_original_limits_and_immutable_path(self): self.control("bounds")


if __name__ == "__main__":
    unittest.main()
