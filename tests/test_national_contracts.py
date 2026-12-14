"""Compare the selector with public workflow lines via their SHA-256 fingerprints."""
import ast
import hashlib
import json
import shlex
import unittest
from itertools import product
from tools import national_selector as selector

CONTRACT = json.loads(r'''{
  "linux": {
    "workflow_blob": "b9a5a03d5b4f1cd25e0e316b2f2d3d6c9b54c123",
    "workflow": "tellus-cityworld-candidate.yml",
    "inspected_main": "65fd35aeec8200cf58aff5d9ad180e502e28e757",
    "workflow_on_inspected_main": false,
    "jobs_on_construction_branch": [
      "native-country-sites",
      "native-input-pairs",
      "native-construction",
      "combined-terrain-native",
      "combined-terrain-rendered",
      "startup-benchmarks"
    ],
    "checked_branches": {
      "f15ede0061a672205d768b631e796af0a00b14b9": "ci/tellus-cityworld-construction-20261214-grade-evidence",
      "009b4c25a236f8ec301cead60844e9854553a944": "ci/tellus-cityworld-construction-20261214-heightmap-handoff"
    },
    "needs": {
      "native-construction": [
        "native-country-sites",
        "native-input-pairs"
      ],
      "startup-benchmarks": [
        "native-input-pairs"
      ]
    },
    "command_sha256": {
      "335": "5d00c37beffa5f31ad425dfb11bb88ed6463b51606f0bffa8edf5a8a40210c6b",
      "336": "fe8bdb965fc6cdbec450d1af025c640cc3506af30666780073c33281ed9841a1",
      "340": "8541e10ab405eb12c9eb4fa055916ec67b344f7ee65549df7a4ab8752f3badd7",
      "350": "6a44d2128b3c7c5a4a312f61ef10e8b0de5056c42bdf495c4907ef78f186031d",
      "355": "9b661698267b0b6108e44e9b4a385bc8c00012398aba90d8feb215a0f103a877",
      "356": "af64c878605aabf14ae66d37b082230ca1c5fae6ff549093958e6b674b056e59",
      "706": "a0e762c271c52bfce6a9e76f4fbed43e575ea4c69f9d7f7c62d4b77d0f5b7b93"
    }
  },
  "windows": {
    "city": {
      "project": "f15ede0061a672205d768b631e796af0a00b14b9",
      "testing_main": "318a27096985967af9583df4c8b701d6fc3617f6",
      "workflow_blob": "6e72918b2f42a1d3475b81c91fa93e37455f3645",
      "workflow": "windows-native-city.yml",
      "input_names": [],
      "group": "hunters-gates-local-testing",
      "timeout_minutes": 75,
      "event": "workflow_dispatch",
      "cancel_in_progress": false,
      "concurrency": 1
    },
    "smoke_is_prerequisites_only": true,
    "smoke_blob": "22be2e450b93c93e8eeada7c295a81b2acdedc51"
  }
}''')


class Contracts(unittest.TestCase):
    def test_commands(self):
        for source, profile in product(selector.REVIEWED, ("startup", "construction")):
            commands = selector.linux_manual(source, profile)
            self.assertIn("96353dc12247ed15cefcc4385f59e9b03e29149c", commands[6])
            target = dict(zip(["335", "336", "340"], commands[9:12]))
            if profile == "startup":
                target["706"] = commands[-1]
            else:
                target.update(zip(["350", "355", "356"], commands[-3:]))
            for line, command in target.items():
                with self.subTest(source=source, command=line):
                    self.assertEqual(hashlib.sha256(command.encode()).hexdigest(), CONTRACT["linux"]["command_sha256"][line])
            for cmd in commands:
                parts = shlex.split(cmd)
                if "-c" in parts:
                    ast.parse(parts[parts.index("-c") + 1])

    def test_branch_fanout(self):
        self.assertEqual(selector.PUBLIC_BLOB, CONTRACT["linux"]["workflow_blob"])
        for source, profile in product(selector.REVIEWED, ("startup", "construction")):
            plan = selector.linux(source, profile, False)
            self.assertEqual(plan["hosted_scope"], CONTRACT["linux"]["jobs_on_construction_branch"])
            self.assertEqual(plan["prerequisites"], CONTRACT["linux"]["needs"][plan["focus"]])
            self.assertFalse(plan["workflow_dispatch_supported"])
            self.assertEqual(plan["historical_branch"], CONTRACT["linux"]["checked_branches"][source])

    def test_private_contract(self):
        win = selector.windows(False)
        for field, value in CONTRACT["windows"]["city"].items():
            self.assertEqual(win[field], value)
        self.assertNotIn("windows-runner-smoke.yml", json.dumps(win))

    def test_bounded_overlapping_requests(self):
        choices = [dict(project=s, profile=p, runner=r) for s, p, r in product(
            selector.REVIEWED, ("construction", "startup"), ("auto", "linux", "windows"))]
        approved = denied = 0
        for first, second, slot in product(choices, choices, ("busy", "idle", "unknown")):
            queue = [first, second]
            requested = [v for v in queue if v["runner"] == "windows" or
                         (v["runner"] == "auto" and v["project"] == selector.BASE and v["profile"] == "construction")]
            state = dict(slot=slot, testing_main=selector.TESTING,
                         fresh_job_path=True, free_b_bytes=30 * selector.GIB) if requested else None
            try:
                result = selector.schedule(dict(version=1, queue=queue, windows=state))
            except selector.Denied:
                denied += 1
                continue
            approved += 1
            win = [v["independent_jobs"]["windows"] for v in result["serial_waves"] if "windows" in v["independent_jobs"]]
            self.assertLessEqual(len(win), 1)
            if win:
                self.assertEqual(slot, "idle")
                self.assertEqual(win[0]["project"], selector.BASE)
            self.assertEqual(len(win), len(requested))
        self.assertEqual(approved + denied, 432)
        self.assertGreater(approved, 0)
        self.assertGreater(denied, 0)


if __name__ == "__main__":
    unittest.main()
