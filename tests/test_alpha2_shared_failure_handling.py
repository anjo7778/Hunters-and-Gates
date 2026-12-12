"""Run the actual shared GameTest assertion boundary without a native server."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "addon/src/gameTest/java/com/huntersandgates/test/NativeMonarchAuthorityAdmissionGameTests.java"


class SharedFailureBoundaryTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.javac, cls.java = shutil.which("javac"), shutil.which("java")
        if not cls.javac or not cls.java:
            raise AssertionError("JDK 21 is required for the actual shared GameTest failure-boundary controls")
        text = SOURCE.read_text(encoding="utf-8")
        start = text.index("    static void retainAssertions(")
        depth, end = 0, None
        for index in range(text.index("{", start), len(text)):
            if text[index] == "{":
                depth += 1
            elif text[index] == "}":
                depth -= 1
                if depth == 0:
                    end = index + 1
                    break
        if end is None:
            raise AssertionError("Actual assertion boundary is incomplete")
        cls.temporary = tempfile.TemporaryDirectory(prefix="hg-shared-failure-")
        cls.addClassCleanup(cls.temporary.cleanup)
        cls.classes = Path(cls.temporary.name)
        probe = cls.classes / "FailureProbe.java"
        probe.write_text("public final class FailureProbe {\n" + text[start:end] + r'''
            static final class GameTestHelper {
                final TestInfo testInfo=new TestInfo();
                boolean success;
                void succeed(){success=true;}
            }
            static final class TestInfo {
                Throwable error;int failures;
                void fail(Throwable failure){error=failure;failures++;}
            }
            static void need(boolean result){if(!result)throw new AssertionError();}
            public static void main(String[] args){
                var h=new GameTestHelper();
                switch(args[0]){
                    case "success" -> {
                        retainAssertions(h,h::succeed);
                        need(h.success&&h.testInfo.error==null&&h.testInfo.failures==0);
                    }
                    case "assertion_and_next_case" -> {
                        var cause=new IllegalStateException("original setup cause");
                        var failure=new AssertionError("original native qualification",cause);
                        var cleanup=new IllegalArgumentException("original cleanup");failure.addSuppressed(cleanup);
                        retainAssertions(h,()->{throw failure;});
                        need(!h.success&&h.testInfo.error==failure&&h.testInfo.failures==1);
                        need(h.testInfo.error.getCause()==cause&&h.testInfo.error.getSuppressed()[0]==cleanup);
                        var next=new GameTestHelper();retainAssertions(next,next::succeed);
                        need(next.success&&next.testInfo.failures==0);
                    }
                    case "runtime_keeps_native_runner_owner" -> {
                        var failure=new IllegalStateException("native runner already catches this");
                        try{retainAssertions(h,()->{throw failure;});throw new AssertionError();}
                        catch(IllegalStateException actual){need(actual==failure);}
                        need(h.testInfo.failures==0&&!h.success);
                    }
                    case "fatal_vm_error_is_not_an_assertion" -> {
                        var failure=new OutOfMemoryError("synthetic unit-test object; no allocation failure");
                        try{retainAssertions(h,()->{throw failure;});throw new AssertionError();}
                        catch(OutOfMemoryError actual){need(actual==failure);}
                        need(h.testInfo.failures==0&&!h.success);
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
            raise AssertionError("Actual assertion-boundary compilation failed:\n" + result.stderr[-8192:])

    def test_success_does_not_invent_a_failure(self):
        self.run_probe("success")

    def test_assertion_stays_failed_with_original_cause_and_allows_next_case(self):
        self.run_probe("assertion_and_next_case")

    def test_ordinary_runtime_exception_keeps_its_original_runner_owner(self):
        self.run_probe("runtime_keeps_native_runner_owner")

    def test_unrelated_fatal_vm_error_is_not_swallowed(self):
        self.run_probe("fatal_vm_error_is_not_an_assertion")

    def run_probe(self, case):
        result = subprocess.run([self.java, "-Xms16m", "-Xmx64m", "-cp", str(self.classes), "FailureProbe", case],
                                cwd=ROOT, text=True, capture_output=True, timeout=15, check=False)
        self.assertEqual(result.returncode, 0, (result.stdout + result.stderr)[-8192:])
        self.assertEqual(result.stdout.strip(), "PASS " + case)


if __name__ == "__main__":
    unittest.main()
