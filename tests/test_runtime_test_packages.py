"""Runtime test mods must never declare a named package also owned by the production mod."""
import pathlib
import re
import unittest


class RuntimeTestPackageTests(unittest.TestCase):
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
