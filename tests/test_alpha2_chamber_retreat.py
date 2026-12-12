"""Exercise the real test-player planner against recorded chamber positions."""
import pathlib
import subprocess
import tempfile
import unittest


class ChamberRetreatTest(unittest.TestCase):
    def test_replay_and_native_step_bounds(self):
        root = pathlib.Path(__file__).resolve().parents[1]
        planner = root / "addon/src/gameTest/java/com/huntersandgates/test/ChamberRetreat.java"
        replay = root / "tests/fixtures/ChamberRetreatCheck.java"
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac", "--release", "21", "-d", out, str(planner), str(replay)], check=True)
            subprocess.run(["java", "-cp", out, "com.huntersandgates.test.ChamberRetreatCheck"], check=True)
