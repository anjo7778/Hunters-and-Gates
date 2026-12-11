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
PROBE_CLASS = 'com.huntersandgates.test.NativeJobWalkPlannerProbe'
JAVA_PROBE = r'''
package com.huntersandgates.test;

import java.util.*;
import com.huntersandgates.test.NativeJobWalkPlanner.Cell;
import com.huntersandgates.test.NativeJobWalkPlanner.Plan;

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
    public static void main(String[] args){
        need(args.length==1,"One explicit control required");
        switch(args[0]){
            case "recorded_blocked_center"->recordedBlockedCenter();
            case "blocked_connector"->blockedConnector();
            case "body_blocks_connector"->bodyBlocksOnlyReachableConnector();
            case "clear_original_center"->originalClearCenter();
            case "closed_gate_mining"->closedGateRetainsMining();
            case "bounded_unreachable"->boundedAndUnreachable();
            case "finite_immutable"->finiteAndImmutable();
            default->throw new AssertionError("Unknown control");
        }
        System.out.println("PASS "+args[0]);
    }
}
'''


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
            'declared_probe_cases': 7,
        }, sort_keys=True))

    def run_probe(self, case):
        result = subprocess.run([self.java, '-Xms16m', '-Xmx64m', '-classpath', str(self.classes), PROBE_CLASS, case],
                                cwd=ROOT, capture_output=True, text=True, timeout=15, check=False)
        self.assertEqual(result.returncode, 0, (result.stdout + result.stderr)[-16384:])
        self.assertEqual(result.stdout.strip(), 'PASS ' + case)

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


if __name__ == '__main__':
    unittest.main()
