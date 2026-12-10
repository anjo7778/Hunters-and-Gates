"""Runtime test mods retain package and optional native dependency isolation."""
import fnmatch
import pathlib
import re
import unittest


class RuntimeTestPackageTests(unittest.TestCase):
    def test_transport_absence_excludes_direct_automobility_test_holders(self):
        root = pathlib.Path(__file__).resolve().parents[1]
        build = (root / "addon" / "build.gradle").read_text(encoding="utf-8")
        start = build.index("if (!transportRuntime) {")
        end = build.index("\n        }", start)
        exclusions = re.findall(r"java\.exclude '([^']+)'", build[start:end])
        self.assertTrue(exclusions, "The transport-absent profile must keep its source boundary")
        native = []
        for path in (root / "addon" / "src" / "gameTest" / "java").rglob("*.java"):
            text = path.read_text(encoding="utf-8")
            if "@GameTestHolder(" not in text or "io.github.foundationgames.automobility." not in text:
                continue
            native.append(path)
            with self.subTest(holder=path.name):
                self.assertTrue(any(fnmatch.fnmatchcase(path.as_posix(), pattern) for pattern in exclusions),
                                f"Transport-absent runtime would discover {path.name} with native Automobility references")
        self.assertTrue(native, "The regression must inspect real native transport holders")

    def test_runtime_test_packages_do_not_overlap_production(self):
        source = pathlib.Path(__file__).resolve().parents[1] / "addon" / "src"
        def packages(source_set):
            found = {}
            for path in (source / source_set / "java").rglob("*.java"):
                match = re.search(r"(?m)^\s*package\s+([\w.]+)\s*;", path.read_text(encoding="utf-8"))
                self.assertIsNotNone(match, f"Java source has no named package: {path}")
                found.setdefault(match.group(1), []).append(str(path.relative_to(source)))
            self.assertTrue(found, f"Missing {source_set} source packages")
            return found
        main = packages("main")
        for source_set in ("clientTest", "gameTest"):
            fixtures = packages(source_set)
            overlap = sorted(set(main) & set(fixtures))
            self.assertFalse(overlap, {pkg: fixtures[pkg] for pkg in overlap})


if __name__ == "__main__":
    unittest.main()
