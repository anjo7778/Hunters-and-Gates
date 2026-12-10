"""JDK regression controls for the actual NpcGroundColumns source.

The corridor is synthetic. Only its starting fractions and player width come
from the recorded 6cef Windows failure; this does not reconstruct that world.
No Minecraft classes or Python implementation of the neighbor algorithm are used.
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
HELPER = ROOT / "addon/src/gameTest/java/com/huntersandgates/test/NpcGroundColumns.java"
PROBE_CLASS = "hg.columns.regression.NpcGroundColumnsProbe"
JAVA_PROBE = r"""
package hg.columns.regression;

import com.huntersandgates.test.NpcGroundColumns;
import com.huntersandgates.test.NpcGroundColumns.Column;
import java.util.*;

public final class NpcGroundColumnsProbe {
    // Exact recorded Windows point and width; all blocks below are synthetic.
    static final double RECORDED_X = 4103.2359649806585;
    static final double RECORDED_Z = 3932.7640350193415;
    static final double WIDTH = 0.6000000238418579;
    static final double HALF = WIDTH / 2;
    static final double MIN_MOVE = .001 + 1e-6;
    static final double MAX_MOVE = Math.sqrt(2) + 1e-6;
    record Box(double minX,double minY,double minZ,double maxX,double maxY,double maxZ) {
        boolean intersects(Box b) {
            return minX<b.maxX && maxX>b.minX && minY<b.maxY && maxY>b.minY
                    && minZ<b.maxZ && maxZ>b.minZ;
        }
    }
    static void need(boolean ok,String message) { if(!ok) throw new AssertionError(message); }
    static Box body(Column p) { return new Box(p.x()-HALF,0,p.z()-HALF,p.x()+HALF,1.8,p.z()+HALF); }
    static Box swept(Column a,Column b) {
        Box x=body(a),y=body(b);
        return new Box(Math.min(x.minX,y.minX),0,Math.min(x.minZ,y.minZ),
                Math.max(x.maxX,y.maxX),1.8,Math.max(x.maxZ,y.maxZ));
    }
    static final class Corridor {
        final List<Box> blocks=new ArrayList<>();
        Corridor() {
            // Complete unit-block floor and two three-block-high unit-block walls.
            for(int x=4101;x<4108;x++) for(int z=3930;z<3941;z++)
                blocks.add(new Box(x,-1,z,x+1,0,z+1));
            for(int x:new int[]{4103,4105}) for(int z=3934;z<3940;z++) for(int y=0;y<3;y++)
                blocks.add(new Box(x,y,z,x+1,y+1,z+1));
        }
        boolean clear(Box box) { return blocks.stream().noneMatch(box::intersects); }
        boolean stand(Column p) {
            Box b=body(p);
            // All four foot corners remain above this complete full-block floor.
            return b.minX>=4101 && b.maxX<=4108 && b.minZ>=3930 && b.maxZ<=3941 && clear(b);
        }
        boolean edge(Column a,Column b) {
            double distance=Math.hypot(a.x()-b.x(),a.z()-b.z());
            return distance>=MIN_MOVE && distance<=MAX_MOVE && stand(a) && stand(b) && clear(swept(a,b));
        }
        List<Column> route(Column start,Column goal) {
            var queue=new ArrayDeque<Column>();
            var parents=new HashMap<Column,Column>();
            need(stand(start)&&stand(goal),"Synthetic endpoints must have actual floor support and clear bodies");
            queue.add(start);parents.put(start,null);
            while(!queue.isEmpty()) {
                Column current=queue.removeFirst();
                if(current.equals(goal)) {
                    var result=new ArrayList<Column>();
                    for(Column p=current;p!=null;p=parents.get(p))result.add(p);
                    Collections.reverse(result);return result;
                }
                need(parents.size()<=128,"Synthetic bounded route exceeded its finite floor");
                // This is the compiled subject, not a reimplementation of neighbors.
                for(Column next:NpcGroundColumns.neighbors(current.x(),current.z()))
                    if(!parents.containsKey(next)&&edge(current,next)){parents.put(next,current);queue.addLast(next);}
            }
            return List.of();
        }
    }
    static void recordedCorridor() {
        Corridor world=new Corridor();
        Column start=new Column(RECORDED_X,RECORDED_Z),goal=new Column(4104.5,3938.5);
        // Any unchanged integer translation of the recorded X fraction fails the
        // corridor cross-section. Endpoint/body geometry establishes the old gap.
        int oldColumnsInsideGap=0;
        for(int offset=-3;offset<=5;offset++) {
            Column oldColumn=new Column(RECORDED_X+offset,3936.5);
            if(oldColumn.x()>=4104 && oldColumn.x()<=4105) {
                oldColumnsInsideGap++;
                need(!world.stand(oldColumn),"Recorded fixed-fraction column unexpectedly fits the one-block corridor");
            }
        }
        need(oldColumnsInsideGap==1,"The fixed-fraction corridor rejection must be exercised, not vacuous");
        List<Column> route=world.route(start,goal);
        need(route.size()>1 && route.get(0).equals(start) && route.get(route.size()-1).equals(goal),
                "Actual helper must expose a supported route from the recorded offset into the one-block corridor");
        need(route.stream().anyMatch(p->p.x()==4104.5&&p.z()>=3934.5),
                "Route must actually occupy the narrow corridor");
        for(int i=1;i<route.size();i++)need(world.edge(route.get(i-1),route.get(i)),"Every admitted body and full sweep must be clear");
    }
    static void blockedSweep() {
        Corridor world=new Corridor();
        Column a=new Column(4103.5,3933.5),b=new Column(4104.5,3934.5),turn=new Column(4104.5,3933.5);
        need(NpcGroundColumns.neighbors(a.x(),a.z()).contains(b),"Actual helper must propose this bounded diagonal");
        need(world.stand(a)&&world.stand(b),"Both diagonal endpoints must be clear");
        need(!world.edge(a,b),"Clear endpoints cannot authorize a sweep through a full-block wall");
        need(world.edge(a,turn)&&world.edge(turn,b),"The independent two-segment corner route must remain available");
    }
    static void centeredTopology() {
        List<Column> expected=List.of(new Column(9.5,-4.5),new Column(9.5,-3.5),new Column(9.5,-2.5),
                new Column(10.5,-4.5),new Column(10.5,-2.5),
                new Column(11.5,-4.5),new Column(11.5,-3.5),new Column(11.5,-2.5));
        List<Column> actual=NpcGroundColumns.neighbors(10.5,-3.5);
        need(actual.equals(expected),"Centered topology must contain the deterministic eight adjacent columns");
        need(actual.equals(NpcGroundColumns.neighbors(10.5,-3.5)),"Repeated calls must preserve order");
        need(new HashSet<>(actual).size()==8&&!actual.contains(new Column(10.5,-3.5)),"No duplicates or zero-length centered edge");
    }
    static void negativeFloor() {
        List<Column> actual=NpcGroundColumns.neighbors(-.75,-.75);
        need(actual.contains(new Column(-1.5,-1.5)),"Negative coordinates need the floor-side diagonal, not truncation toward zero");
        need(actual.contains(new Column(-.5,-.5)),"Current negative block center must remain available");
        need(!actual.contains(new Column(.5,.5)),"A distant opposite diagonal must obey the original movement bound");
    }
    static void moverDeadZone() {
        Column center=new Column(.5,.5);
        for(double x:new double[]{.5005,.501,.5010005})
            need(!NpcGroundColumns.neighbors(x,.5).contains(center),"Sub-.001 or epsilon-margin alignment cannot be admitted");
        for(double x:new double[]{.5010015,.502})
            need(NpcGroundColumns.neighbors(x,.5).contains(center),"A safely movable alignment must remain available");
        need(!NpcGroundColumns.neighbors(.5005,.5).isEmpty(),"Rejecting alignment must not remove every adjacent column");
    }
    static void boundsAndCenters() {
        double[][] positions={{RECORDED_X,RECORDED_Z},{-.75,-.75},{.99,.99},{.5000005,.5},{.502,.5},{100.125,-200.875}};
        for(double[] p:positions) {
            List<Column> actual=NpcGroundColumns.neighbors(p[0],p[1]);
            need(!actual.isEmpty()&&actual.size()<=9&&new HashSet<>(actual).size()==actual.size(),"Finite local proposals must be bounded and unique");
            for(Column n:actual) {
                double distance=Math.hypot(n.x()-p[0],n.z()-p[1]);
                need(Double.isFinite(n.x())&&Double.isFinite(n.z()),"Coordinates must remain finite");
                need(n.x()-Math.floor(n.x())==.5&&n.z()-Math.floor(n.z())==.5,"Every candidate must be a real block center");
                need(distance>=MIN_MOVE && distance<=MAX_MOVE,"The unchanged mover dead zone and sqrt(2) edge bound must hold");
            }
        }
        need(!NpcGroundColumns.neighbors(.99,.99).contains(new Column(-.5,-.5)),"No two-block diagonal shortcut");
    }
    static void nonfinite() {
        for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY})
            need(NpcGroundColumns.neighbors(bad,.5).isEmpty()&&NpcGroundColumns.neighbors(.5,bad).isEmpty(),"Nonfinite input must fail closed");
        for(double bad:new double[]{Double.MAX_VALUE,-Double.MAX_VALUE,0x1.0p53,-0x1.0p53})
            need(NpcGroundColumns.neighbors(bad,.5).isEmpty(),"Unrepresentable half-block centers must fail closed");
    }
    static void immutable() {
        List<Column> actual=NpcGroundColumns.neighbors(.5,.5),before=new ArrayList<>(actual);
        try { actual.add(new Column(3.5,3.5));throw new AssertionError("Result allowed add"); } catch(UnsupportedOperationException expected) {}
        try { actual.set(0,new Column(3.5,3.5));throw new AssertionError("Result allowed replacement"); } catch(UnsupportedOperationException expected) {}
        try { actual.remove(0);throw new AssertionError("Result allowed removal"); } catch(UnsupportedOperationException expected) {}
        need(actual.equals(before),"Rejected mutations must preserve the actual result");
    }
    public static void main(String[] args) {
        need(args.length==1,"One explicit probe case is required");
        switch(args[0]) {
            case "recorded_corridor" -> recordedCorridor();
            case "blocked_sweep" -> blockedSweep();
            case "centered_topology" -> centeredTopology();
            case "negative_floor" -> negativeFloor();
            case "mover_dead_zone" -> moverDeadZone();
            case "bounds_and_centers" -> boundsAndCenters();
            case "nonfinite" -> nonfinite();
            case "immutable" -> immutable();
            default -> throw new AssertionError("Unknown probe case");
        }
        System.out.println("PASS "+args[0]);
    }
}
"""


class NpcGroundColumnsJdkTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.javac = shutil.which("javac")
        cls.java = shutil.which("java")
        if not cls.javac or not cls.java:
            raise AssertionError("JDK 21 javac and java are required; these actual-helper controls cannot be skipped.")
        if not HELPER.is_file() or HELPER.is_symlink():
            raise AssertionError("The actual tracked NpcGroundColumns.java source is required.")
        cls.temporary = tempfile.TemporaryDirectory(prefix="hg-npc-ground-columns-")
        cls.addClassCleanup(cls.temporary.cleanup)
        temporary = Path(cls.temporary.name)
        cls.classes = temporary / "classes"
        cls.classes.mkdir()
        probe = temporary / "NpcGroundColumnsProbe.java"
        probe.write_text(JAVA_PROBE, encoding="utf-8")
        result = subprocess.run(
            [cls.javac, "-J-Xmx128m", "--release", "21", "-encoding", "UTF-8",
             "-classpath", str(cls.classes), "--source-path", str(cls.classes),
             "-d", str(cls.classes), str(HELPER), str(probe)],
            cwd=ROOT, capture_output=True, text=True, timeout=45, check=False)
        if result.returncode:
            raise AssertionError("Actual helper compilation failed:\n" + (result.stdout + result.stderr)[-16384:])
        raw = HELPER.read_bytes()
        compiled = {}
        for name in ("NpcGroundColumns.class", "NpcGroundColumns$Column.class"):
            path = cls.classes / "com/huntersandgates/test" / name
            if not path.is_file():
                raise AssertionError("The actual helper class was not produced: " + name)
            compiled[name] = hashlib.sha256(path.read_bytes()).hexdigest()
        print("HG_NPC_GROUND_COLUMNS_JDK_COMPILED " + json.dumps({
            "scope": "Actual pure-JDK helper compilation; individual unittest probes report their own outcomes.",
            "helper": HELPER.relative_to(ROOT).as_posix(),
            "helper_bytes": len(raw), "helper_sha256": hashlib.sha256(raw).hexdigest(),
            "compiled_helper_classes": compiled,
            "probe_sha256": hashlib.sha256(JAVA_PROBE.encode("utf-8")).hexdigest(),
            "test_module_sha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
            "declared_probe_cases": 8,
            "geometry": "Synthetic full-block corridor using recorded6cef offsets and width; no historical-world route claim."
        }, sort_keys=True))

    def run_probe(self, case):
        result = subprocess.run(
            [self.java, "-Xms16m", "-Xmx64m", "-classpath", str(self.classes), PROBE_CLASS, case],
            cwd=ROOT, capture_output=True, text=True, timeout=15, check=False)
        self.assertEqual(result.returncode, 0, (result.stdout + result.stderr)[-16384:])
        self.assertEqual(result.stdout.strip(), "PASS " + case)

    def test_recorded_offset_reaches_a_full_block_one_wide_corridor(self):
        self.run_probe("recorded_corridor")

    def test_clear_endpoints_do_not_authorize_a_blocked_full_sweep(self):
        self.run_probe("blocked_sweep")

    def test_centered_eight_neighbor_topology_order_and_uniqueness(self):
        self.run_probe("centered_topology")

    def test_negative_coordinates_use_floor(self):
        self.run_probe("negative_floor")

    def test_original_mover_dead_zone_and_epsilon_margin(self):
        self.run_probe("mover_dead_zone")

    def test_finite_centers_and_unchanged_movement_bound(self):
        self.run_probe("bounds_and_centers")

    def test_nonfinite_or_unrepresentable_centers_fail_closed(self):
        self.run_probe("nonfinite")

    def test_actual_result_is_immutable(self):
        self.run_probe("immutable")


if __name__ == "__main__":
    unittest.main()
