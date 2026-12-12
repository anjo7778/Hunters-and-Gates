"""Execute the actual bounded observation helper; no Minecraft motion is simulated."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "addon/src/gameTest/java/com/huntersandgates/test/NpcNativeMotionObservation.java"


class NativeMotionGuardTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.javac, cls.java = shutil.which("javac"), shutil.which("java")
        if not cls.javac or not cls.java:
            raise AssertionError("JDK 21 is required to execute the actual native-input observation helper")
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index("    static final class InputGuards {")
        depth, end = 0, None
        for index in range(source.index("{", start), len(source)):
            if source[index] == "{":
                depth += 1
            elif source[index] == "}":
                depth -= 1
                if depth == 0:
                    end = index + 1
                    break
        if end is None:
            raise AssertionError("The actual InputGuards declaration must be complete")
        cls.temporary = tempfile.TemporaryDirectory(prefix="hg-native-input-guards-")
        cls.addClassCleanup(cls.temporary.cleanup)
        cls.classes = Path(cls.temporary.name)
        probe = cls.classes / "InputGuardProbe.java"
        probe.write_text("import java.util.*;\npublic final class InputGuardProbe {\n"
                         + source[start:end] + r'''
        static void need(boolean ok) { if(!ok)throw new AssertionError(); }
        public static void main(String[] args) {
            var guards=new InputGuards();var calls=new ArrayList<String>();
            switch(args[0]) {
                case "short_circuit" -> {
                    boolean admitted=guards.check("displacement",()->{calls.add("distance");return true;})
                        &&guards.check("pre_support",()->{calls.add("pre");return false;})
                        &&guards.check("post_support",()->{calls.add("post");return true;})
                        &&guards.check("body_sweep",()->{calls.add("sweep");return true;});
                    need(!admitted&&calls.equals(List.of("distance","pre")));
                    need(guards.returns.equals(Map.of("displacement.result",true,"pre_support.result",false)));
                    need(guards.firstFalse.equals("pre_support.result")&&guards.errors==0);
                }
                case "native_subcondition" -> {
                    boolean admitted=guards.check("body_sweep",()->
                        guards.observe("body_room_min",true)&&guards.observe("body_room_max",true)
                        &&guards.observe("body_entities_loaded",true)&&guards.observe("native_no_collision",false));
                    need(!admitted&&guards.firstFalse.equals("body_sweep.native_no_collision"));
                    need(guards.returns.get("body_sweep.body_room_min")&&!guards.returns.get("body_sweep.result"));
                    need(guards.returns.size()==5&&guards.errors==0);
                }
                case "repeated_probe_and_exception" -> {
                    need(!guards.check("pre_support",()->guards.observe("support_room_min",false)));
                    need(guards.check("pre_support",()->guards.observe("support_room_min",true)));
                    need(!guards.returns.get("pre_support.support_room_min"));
                    need(guards.firstFalse.equals("pre_support.support_room_min"));
                    var failure=new IllegalStateException("original");
                    try { guards.check("post_support",()->{throw failure;});throw new AssertionError(); }
                    catch(IllegalStateException actual){need(actual==failure);}
                    need(guards.phase.isEmpty()&&!guards.returns.containsKey("post_support.result"));
                }
                case "bounded_without_affecting_return" -> {
                    for(int i=0;i<40;i++)need(guards.check("guard"+i,()->true));
                    need(guards.returns.size()==32&&guards.errors==8&&guards.firstFalse.isEmpty());
                    need(!guards.check("after_limit",()->false));
                    need(guards.returns.size()==32&&guards.errors==9);
                }
                default -> throw new AssertionError("Unknown case");
            }
            System.out.println("PASS "+args[0]);
        }
    }
''', encoding="utf-8")
        result = subprocess.run([cls.javac, "-J-Xmx128m", "--release", "21", "-d", str(cls.classes), str(probe)],
                                cwd=ROOT, text=True, capture_output=True, timeout=45, check=False)
        if result.returncode:
            raise AssertionError("Actual InputGuards compilation failed:\n" + result.stderr[-8192:])

    def test_actual_observer_keeps_original_short_circuit_order(self):
        self.run_probe("short_circuit")

    def test_native_collision_subcondition_is_preserved_before_outer_refusal(self):
        self.run_probe("native_subcondition")

    def test_repeated_queries_preserve_first_failure_and_original_exception(self):
        self.run_probe("repeated_probe_and_exception")

    def test_diagnostic_cap_does_not_change_original_boolean_return(self):
        self.run_probe("bounded_without_affecting_return")

    def run_probe(self, case):
        result = subprocess.run([self.java, "-Xms16m", "-Xmx64m", "-cp", str(self.classes), "InputGuardProbe", case],
                                cwd=ROOT, text=True, capture_output=True, timeout=15, check=False)
        self.assertEqual(result.returncode, 0, (result.stdout + result.stderr)[-8192:])
        self.assertEqual(result.stdout.strip(), "PASS " + case)


if __name__ == "__main__":
    unittest.main()
