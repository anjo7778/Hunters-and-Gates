import io
from pathlib import Path
import sys
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import audit_hunterlife_dependencies as audit


class DependencyAuditTests(unittest.TestCase):
    def test_exact_path(self):
        path = audit.artifact_path(8309583, "BrewinAndChewin-neoforge-4.5.0+1.21.1.jar")
        good = "https://mediafilez.forgecdn.net" + path.replace("+", "%2B")
        audit.check_url(good, path)
        for bad in (good + "?x=1", good.replace("https:", "http:"),
                    good.replace("mediafilez.forgecdn.net", "example.org"), good.replace("/583/", "/584/")):
            with self.assertRaises(ValueError):
                audit.check_url(bad, path)

    def test_inventory_distinguishes_staged_and_unresolved(self):
        items = [{"role": "candidate", "modIds": {"hunterbond": "4.17.0-beta1"},
                  "dependencies": {"hunterbond": [
                      {"modId": "farmersdelight", "type": "required", "versionRange": "[1,)"},
                      {"modId": "mca", "mandatory": True, "versionRange": "[7.7,8)"},
                      {"modId": "minecraft", "type": "required", "versionRange": "[1.21.1]"},
                      {"modId": "optional", "type": "optional"}]}}]
        edges = {e["target"]: e for e in audit.required_edges(items, {"minecraft": "1.21.1"},
                                                              {"farmersdelight": "1.3.4"})}
        self.assertEqual(edges["mca"]["status"], "missing-provider")
        self.assertEqual(edges["farmersdelight"]["providers"][0]["source"], "staged-not-active")
        self.assertEqual(edges["minecraft"]["status"], "range-review-required")
        self.assertNotIn("optional", edges)

    def test_metadata_is_not_execution(self):
        out = io.BytesIO()
        with zipfile.ZipFile(out, "w") as jar:
            jar.writestr("META-INF/neoforge.mods.toml",
                         'modLoader="javafml"\nlicense="MIT"\n[[mods]]\nmodId="example"\nversion="1"\n')
        result = audit.inspect(out.getvalue())
        self.assertEqual(result["modIds"], {"example": "1"})
        self.assertEqual(len(result["sha256"]), 64)

    def test_bundled_provider_is_distinct_from_external_dependency(self):
        import json
        inner = io.BytesIO()
        with zipfile.ZipFile(inner, "w") as jar:
            jar.writestr("META-INF/neoforge.mods.toml",
                         'modLoader="javafml"\n[[mods]]\nmodId="greenhouseconfig"\nversion="2.2.3"\n')
        out = io.BytesIO()
        path = "META-INF/jarjar/greenhouse.jar"
        with zipfile.ZipFile(out, "w") as jar:
            jar.writestr("META-INF/neoforge.mods.toml",
                         'modLoader="javafml"\n[[mods]]\nmodId="brewinandchewin"\nversion="4.5.0"\n'
                         '[[dependencies.brewinandchewin]]\nmodId="greenhouseconfig"\ntype="required"\n')
            jar.writestr("META-INF/jarjar/metadata.json", json.dumps({"jars": [{"path": path}]}))
            jar.writestr(path, inner.getvalue())
        item = {"role": "brewin", **audit.inspect(out.getvalue())}
        edges = audit.required_edges([item], {}, {})
        self.assertEqual(edges[0]["providers"][0]["source"], "brewin:nested")
        self.assertEqual(edges[0]["status"], "range-review-required")

    def test_second_level_nested_provider_is_not_missing(self):
        import json
        def wrap(mod, version, children=()):
            out = io.BytesIO()
            with zipfile.ZipFile(out, "w") as jar:
                jar.writestr("META-INF/neoforge.mods.toml",
                             f'modLoader="javafml"\n[[mods]]\nmodId="{mod}"\nversion="{version}"\n')
                jars = []
                for name, data in children:
                    path = "META-INF/jarjar/" + name + ".jar"
                    jar.writestr(path, data)
                    jars.append({"path": path})
                if jars:
                    jar.writestr("META-INF/jarjar/metadata.json", json.dumps({"jars": jars}))
            return out.getvalue()
        grandchild = wrap("greenhouseconfig_night_config", "1.1.0")
        child = wrap("greenhouseconfig_toml", "1.1.0", [("night", grandchild)])
        result = audit.inspect(wrap("brewinandchewin", "4.5.0", [("toml", child)]))
        nested = {name: entry for entry in result["nestedProviders"] for name in entry["modIds"]}
        self.assertEqual(nested["greenhouseconfig_night_config"]["ancestry"], ["META-INF/jarjar/toml.jar"])
        self.assertEqual(nested["greenhouseconfig_night_config"]["modIds"]["greenhouseconfig_night_config"], "1.1.0")

    def test_ambiguous_providers(self):
        items = [{"role": "candidate", "modIds": {"mca": "7.7"},
                  "dependencies": {"mca": [{"modId": "mca", "type": "required"}]}}]
        self.assertEqual(audit.required_edges(items, {"mca": "7.7"}, {})[0]["status"], "ambiguous-provider")


if __name__ == "__main__":
    unittest.main()
