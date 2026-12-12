from pathlib import Path
import os
import sys
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from run_alpha2_native_components import gradle_launcher


class NativeLauncherTests(unittest.TestCase):
    def test_windows_wrapper_uses_exact_java_and_literal_filter(self):
        for launcher in ("gradlew.bat", str(ROOT / "addon/gradlew.bat")):
            with patch.dict(os.environ, JAVA_HOME="C:/Program Files/Java/jdk-21"):
                prefix = gradle_launcher(launcher, platform="nt")
            self.assertEqual(Path(prefix[0]), Path("C:/Program Files/Java/jdk-21/bin/java.exe"))
            self.assertEqual(prefix[-2], "-jar")
            self.assertEqual(Path(prefix[-1]), ROOT / "addon/gradle/wrapper/gradle-wrapper.jar")
            self.assertTrue(Path(prefix[-1]).is_file())

    def test_custom_and_non_windows_commands_unchanged(self):
        for launcher, platform in [("./gradlew", "posix"), ("gradlew.bat", "posix"),
                                   ("other/gradlew.bat", "nt"), ("gradle", "nt")]:
            self.assertEqual(gradle_launcher(launcher, platform=platform), [launcher])
