"""Pure selector and local bookkeeping tests. No runner, network or generated command use."""
import concurrent.futures
import json
from pathlib import Path
import sqlite3
import tempfile
import threading
import unittest
from unittest import mock

from tools import national_queue as q
from tools import national_selector as s


IDLE = dict(testing_main=s.TESTING, slot="idle", fresh_job_path=True, free_b_bytes=30 * s.GIB)


def item(source=s.PILOT, profile="startup", runner="linux", **extra):
    return dict(project=source, profile=profile, runner=runner, **extra)


def plan(*entries, windows=None):
    return dict(version=1, queue=list(entries), windows=windows)


def finish(job):
    return dict(id=job, stopped=True, outcome="failed", evidence_sha256="a" * 64)


class PilotTests(unittest.TestCase):
    def test_pilot_commands_and_counts(self):
        self.assertEqual(s.PILOT, "3c17461109f2cae5f35ec67484b7a94af60ecc83")
        for country, count, sites in [("control", 8, 32), ("national", 1, 5)]:
            for profile in ("startup", "construction"):
                result = s.schedule(plan(item(profile=profile, runner="auto", country_plan=country)), True)
                jobs = result["serial_waves"][0]["independent_jobs"]
                self.assertEqual(set(jobs), {"linux"})
                job = jobs["linux"]
                self.assertEqual(job["tree"], "c27793dc387d250543d3f6559c67a62db5270c7e")
                self.assertEqual((job["countries"], job["planned_sites"]), (count, sites))
                self.assertEqual(job["projection"], "mercator")
                self.assertEqual(job["world_scale"], 30)
                self.assertEqual(job["hosted_scope"], [])
                self.assertIsNone(job["previous_run"])
                commands = job["manual_bash_component_only"]
                self.assertIn(job["tree"], commands[3])
                if profile == "startup":
                    self.assertEqual(commands[-1], s.linux_manual(s.BASE, "startup")[-1] + " --plan " + country)
                else:
                    self.assertIn("-PcityGeographicPlan=" + country, commands[-2])
                    self.assertIn("-PcityGeographicProjection=mercator", commands[-2])
                    self.assertIn("verify_city_construction_native.py", commands[-1])
                self.assertNotIn(s.PRIVATE, json.dumps(result))

    def test_command_helpers_enforce_policy(self):
        for sha, profile, country in [(s.PILOT, "startup", "national --run other"),
                                     (s.HANDOFF, "construction", "national"),
                                     ("main", "startup", "control"),
                                     (s.PILOT, "shipping", "control")]:
            with self.assertRaises(s.Denied):
                s.linux_manual(sha, profile, country)
        with mock.patch.dict("os.environ", {"GITHUB_ACTIONS": "true"}):
            with self.assertRaises(s.Denied):
                s.windows(True)

    def test_no_override_or_implicit_windows_fallback(self):
        for p in ("startup", "construction"):
            for name in ("control", "national"):
                with self.assertRaises(s.Denied):
                    s.schedule(plan(item(profile=p, country_plan=name, runner="windows"), windows=IDLE))
        for bad in [item(s.BASE, country_plan="national"), item(s.HANDOFF, country_plan="national"),
                    item(s.PILOT_TREE), item(s.PILOT[:11]), item(country_plan="all"),
                    item(country_plan="control --run injected"), item(tree=s.PILOT_TREE)]:
            with self.assertRaises(s.Denied):
                s.schedule(plan(bad))
        with self.assertRaises(s.Denied):
            s.schedule(plan(item(), item(country_plan="national")))


class QueueTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.file = Path(self.temp.name) / "offline.sqlite"
        self.start = q.operate(self.file, "init")

    def status(self):
        return q.operate(self.file, "status")

    def change(self, action, data, revision=None):
        return q.operate(self.file, action, dict(revision=revision or self.status()["revision"], data=data))

    def claim(self, key, state="idle"):
        return self.change("claim", dict(id=key, preflight=state))

    def test_atomic_batch_alias_and_terminal_duplicate(self):
        job = self.change("enqueue", plan(item()))["entries"][0]["id"]
        alias = item(runner="auto", country_plan="national")
        snapshot = self.status()
        with self.assertRaises(s.Denied):
            self.change("enqueue", plan(item(country_plan="control"), alias))
        self.assertEqual(snapshot, self.status())
        self.claim(job)
        self.change("finish", finish(job))
        with self.assertRaises(s.Denied):
            self.change("enqueue", plan(alias))
        self.assertEqual(len(self.status()["entries"]), 1)

    def test_competing_transactions(self):
        start = self.change("enqueue", plan(item()))
        key = start["entries"][0]["id"]
        sync = threading.Barrier(2)

        def contest(_):
            sync.wait(timeout=5)
            try:
                self.change("claim", dict(id=key, preflight="idle"), start["revision"])
            except s.Denied:
                return False
            return True

        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            self.assertCountEqual(list(pool.map(contest, range(2))), [False, True])
        self.assertEqual(self.status()["event_count"], 2)

    def test_runner_and_wave_isolation(self):
        request = plan(item(s.BASE, "construction", "auto"), item(), windows=IDLE)
        linux, windows, pilot = [r["id"] for r in self.change("enqueue", request)["entries"]]
        for state in ("busy", "unknown"):
            with self.assertRaises(s.Denied):
                self.claim(linux, state)
            with self.assertRaises(s.Denied):
                self.claim(windows, dict(IDLE, slot=state))
        for invalid in [None, "idle", dict(IDLE, fresh_job_path=False),
                        dict(IDLE, testing_main=s.PILOT), dict(IDLE, free_b_bytes=30*s.GIB-1)]:
            with self.assertRaises(s.Denied):
                self.claim(windows, invalid)
        self.claim(windows, IDLE)
        self.claim(linux)
        self.change("finish", finish(linux))
        self.change("lost", dict(id=windows))
        with self.assertRaises(s.Denied):
            self.claim(pilot)
        with self.assertRaises(s.Denied):
            self.change("enqueue", plan(item(s.BASE, "construction", "windows"), windows=IDLE))
        self.change("finish", dict(finish(windows), outcome="abandoned"))
        self.claim(pilot)

    def test_loss_restart_fifo_and_recovery(self):
        first = self.change("enqueue", plan(item()))["entries"][0]["id"]
        second = self.change("enqueue", plan(item(country_plan="control")))["entries"][1]["id"]
        with self.assertRaises(s.Denied):
            self.claim(second)
        claimed = self.claim(first)
        self.assertEqual(claimed, self.status())
        self.assertEqual(self.change("lost", dict(id=first)), self.status())
        for which in (first, second):
            with self.assertRaises(s.Denied):
                self.claim(which)
        for invalid in [dict(stopped=False), dict(stopped=1), dict(evidence_sha256="0"*64),
                        dict(evidence_sha256="missing"), dict(outcome="running")]:
            with self.assertRaises(s.Denied):
                self.change("finish", dict(finish(first), **invalid))
        with self.assertRaises(s.Denied):
            self.change("finish", finish(first), claimed["revision"])
        self.change("finish", finish(first))
        self.claim(second)
        with self.assertRaises(s.Denied):
            self.change("finish", finish(first))
        self.assertEqual(self.status()["entries"][1]["state"], "claimed")

    def test_uncommitted_interruption(self):
        class Interrupt(sqlite3.Connection):
            def commit(self):
                raise InterruptedError

        original = sqlite3.connect
        with mock.patch.object(q.sqlite3, "connect", side_effect=lambda *a, **k: original(*a, **k, factory=Interrupt)):
            with self.assertRaises(InterruptedError):
                self.change("enqueue", plan(item()), self.start["revision"])
        self.assertEqual(self.status(), self.start)

    def test_missing_corrupt_or_replaced_queue(self):
        absent = self.file.with_name("never_created")
        with self.assertRaises(s.Denied):
            q.operate(absent, "status")
        self.assertFalse(absent.exists())
        with self.assertRaises(FileExistsError):
            q.operate(self.file, "init")
        q.operate(absent, "init")
        with self.assertRaises(s.Denied):
            q.operate(absent, "enqueue", dict(revision=self.start["revision"], data=plan(item())))
        db = sqlite3.connect(self.file)
        try:
            db.execute("UPDATE national_queue SET revision='bad'")
            db.commit()
        finally:
            db.close()
        with self.assertRaises(s.Denied):
            self.status()

    def test_bounded_inventory(self):
        entries = [item(a, b) for a in (s.BASE, s.HANDOFF) for b in ("construction", "startup")]
        entries += [item(profile=a, country_plan=b) for a in ("construction", "startup") for b in ("national", "control")]
        for entry in entries:
            self.change("enqueue", plan(entry))
        self.change("enqueue", plan(item(s.BASE, "construction", "windows"), windows=IDLE))
        for record in self.status()["entries"]:
            key = record["id"]
            self.claim(key, IDLE if record["host"] == "windows" else "idle")
            self.change("lost", dict(id=key))
            self.change("finish", finish(key))
        self.assertEqual(self.status()["event_count"], 36)
        self.assertEqual(len(self.status()["entries"]), 9)
        with self.assertRaises(s.Denied):
            self.change("enqueue", plan(item()))


if __name__ == "__main__":
    unittest.main()
