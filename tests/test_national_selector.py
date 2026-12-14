"""Offline tests only. No output command is executed."""
import ast
import contextlib
import io
import itertools
import json
import os
from pathlib import Path
import unittest
from unittest.mock import patch

from tools import national_selector as s


OK = dict(testing_main=s.TESTING, slot="idle", free_b_bytes=30 * s.GIB, fresh_job_path=True)


def item(project=s.BASE, profile="construction", runner="auto"):
    return dict(project=project, profile=profile, runner=runner)


def batch(*items, win=OK):
    return dict(version=1, windows=win, queue=list(items))


def jobs(plan):
    return plan["serial_waves"][0]["independent_jobs"]


class Selector(unittest.TestCase):
    def denied(self, request):
        with self.assertRaises(s.Denied):
            s.schedule(request, manual=True)

    def cli(self, raw):
        out = io.StringIO()
        stdin = type("In", (), {"buffer": io.BytesIO(raw)})()
        with patch.object(s.sys, "argv", ["national_selector.py"]), patch.object(s.sys, "stdin", stdin), contextlib.redirect_stdout(out):
            code = s.main()
        return code, json.loads(out.getvalue())

    def test_auto_starts_no_work(self):
        request = batch(item())
        plan = s.schedule(request)
        self.assertEqual(plan, s.schedule(s.parse(json.dumps(request).encode())))
        self.assertEqual(self.cli(json.dumps(request).encode()), (0, plan))
        pair = jobs(plan)
        self.assertEqual(set(pair), {"linux", "windows"})
        self.assertEqual({v["project"] for v in pair.values()}, {s.BASE})
        self.assertTrue(plan["dry_run"])
        self.assertFalse(plan["dispatched"] or plan["reserved"])
        self.assertNotIn("gh workflow", json.dumps(plan))

    def test_all_runner_pin_combinations(self):
        for sha, purpose, target in itertools.product((s.BASE, s.HANDOFF), ("startup", "construction"), ("auto", "windows", "linux")):
            with self.subTest(source=sha, purpose=purpose, target=target):
                can_win = sha == s.BASE and purpose == "construction"
                win = target != "linux" and can_win
                request = batch(item(sha, purpose, target), win=OK if win else None)
                if not can_win and target == "windows":
                    self.denied(request)
                else:
                    allocation = jobs(s.schedule(request))
                    self.assertEqual("windows" in allocation, win)
                    self.assertEqual("linux" in allocation, target != "windows")

    def test_only_operator_can_request_supported_private_command(self):
        with patch.dict(os.environ, {}, clear=True):
            private = jobs(s.schedule(batch(item()), True))["windows"]
        commands = private["manual_powershell"]
        self.assertIn(s.TESTING, commands[1])
        self.assertEqual(commands[2], "gh workflow run windows-native-city.yml --repo anjo7778/Hunters-and-Gates-Testing --ref main")
        self.assertEqual(private["input_names"], [])
        self.assertEqual(private["concurrency"], 1)
        self.assertEqual(private["project"], s.BASE)
        self.assertFalse(private["cancel_in_progress"])
        for name in ("CI", "GITHUB_ACTIONS"):
            with patch.dict(os.environ, {name: "true"}):
                self.denied(batch(item()))

    def test_no_public_to_private_trigger(self):
        for source, profile in itertools.product((s.BASE, s.HANDOFF), ("startup", "construction")):
            linux = jobs(s.schedule(batch(item(source, profile, "linux"), win=None), True))["linux"]
            self.assertNotIn(s.PRIVATE, json.dumps(linux))
            self.assertNotIn("gh workflow", json.dumps(linux))
            self.assertFalse(linux["workflow_dispatch_supported"])
            self.assertEqual(len(linux["hosted_scope"]), 6)
            cmds = linux["manual_bash_component_only"]
            self.assertEqual(cmds[1], "export GITHUB_SHA=" + source)
            self.assertIn("git rev-parse HEAD", cmds[2])
            self.assertIn("git status", cmds[3])
            if profile == "startup":
                self.assertIn("--run startup-benchmark", cmds[-1])
            else:
                self.assertIn("-PwithoutSociety=true", cmds[-3])
                self.assertIn(":runCityProviderNative", cmds[-2])
                self.assertIn("verify_city_construction_native.py", cmds[-1])

    def test_reject_untrusted_source(self):
        for pin in (s.TESTING, "main", s.BASE.upper(), s.BASE[:12], "0"*40, s.BASE+"\n", s.BASE+";echo", 1, None, [s.BASE]):
            self.denied(batch(item(pin)))
        for key in ("workflow", "ref", "repository", "command", "reviewed", "upstream", "inputs", "runner_name", "credentials", "force", "slot"):
            self.denied(batch(dict(item(), **{key:"main"})))

    def test_unsupported_profiles(self):
        for profile in ("rendered", "country5", "full", "windows-startup", "construction-traffic", "reopen", "release", "startup\n", {}, None):
            self.denied(batch(item(profile=profile)))
        for host in ("self-hosted", "public", "Windows", None, 1):
            self.denied(batch(item(runner=host)))

    def test_preflight_fail_closed(self):
        for field,values in {"slot":["remote-running","local","busy","queued","unknown",True,None],
                             "testing_main":[s.BASE, s.TESTING[:8], "main", None],
                             "free_b_bytes":[30*s.GIB-1, 1.9, 31.0*s.GIB, 2**63, True, "90000000000"],
                             "fresh_job_path":[1,"true",False,None]}.items():
            for value in values:
                self.denied(batch(item(), win=dict(OK, **{field:value})))
            self.denied(batch(item(), win={k:v for k,v in OK.items() if k!=field}))
        self.denied(batch(item(), win=None))
        self.denied(batch(item(), win=dict(OK, local_active=True)))

    def test_linux_remains_independent(self):
        q = batch(item(s.HANDOFF, "startup"), win=None)
        self.assertEqual(set(jobs(s.schedule(q))), {"linux"})
        self.denied(batch(item(s.HANDOFF, "startup"), win=OK))

    def test_queue_and_overlaps(self):
        q = batch(item(),item(s.BASE,"startup"),item(s.HANDOFF),item(s.HANDOFF,"startup"))
        plan = s.schedule(q)
        self.assertEqual([v["after_previous_exit_and_archive"] for v in plan["serial_waves"]], [False,True,True,True])
        self.assertEqual(sum("windows" in v["independent_jobs"] for v in plan["serial_waves"]),1)
        for runner in ("auto","windows","linux"):
            self.denied(batch(item(),item(runner=runner)))
        self.denied(batch(item(s.HANDOFF),item(s.HANDOFF),win=None))
        self.denied(batch(*([item()]*5)))
        self.denied(batch())
        self.denied(dict(q, version=True))
        self.denied(dict(q, version=1.0))
        self.denied(dict(q, extra="payload"))

    def test_parser_rejects_without_echoing(self):
        for value in (b'{"a":1,"a":2}', b'{"a":{"b":0,"b":1}}', b'{"a":NaN}', b'{"a":Infinity}', b'\xff', b'', b'NOT_PUBLIC', b'['*4094+b']'*4094, b' '*8193):
            code, data = self.cli(value)
            self.assertEqual(code,2)
            self.assertNotIn("serial_waves", data)
            self.assertNotIn("NOT_PUBLIC", str(data))

    def test_no_execution_or_network_imports(self):
        tree = ast.parse(Path(s.__file__).read_text(encoding="utf-8-sig"))
        for n in ast.walk(tree):
            if isinstance(n, ast.Import):
                self.assertTrue(all(k.name in ("argparse","hashlib","json","os","sys") for k in n.names))
            self.assertNotIsInstance(n, ast.ImportFrom)
            if isinstance(n, ast.Name):
                self.assertNotIn(n.id, {"open","__import__","exec","eval","compile"})
            if isinstance(n, ast.Attribute):
                self.assertNotIn(n.attr, {"popen","system","startfile","fork","spawn","execv"})


if __name__ == "__main__":
    unittest.main()
