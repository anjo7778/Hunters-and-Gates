import copy
import re
import sys
from pathlib import Path
import subprocess
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from integration_acceptance import COMPATIBILITY_REQUIRED, REQUIRED, REQUIRED_GROUPS, validate_jobs, checkout_identity

HEAD = "a" * 40
WORKSHOP_LEAVES = {
    "workshop-preflight / exact-workshop-preflight",
    "workshop-preflight / windows-workshop-qualification",
    "workshop-restart / native-process-restart (ubuntu-latest, Linux)",
    "workshop-restart / native-process-restart (windows-latest, Windows)",
}
LEGACY_MIGRATION_LEAVES = {
    "legacy-save-migration / native-legacy-save (ubuntu-latest, Linux)",
    "legacy-save-migration / native-legacy-save (windows-latest, Windows)",
}


def fixture():
    jobs = []
    for index, (name, required) in enumerate(REQUIRED.items(), 1):
        jobs.append({"id": index, "name": name, "run_id": 42, "run_attempt": 1,
                     "head_sha": HEAD, "status": "completed", "conclusion": "success",
                     "steps": [{"name": step, "status": "completed", "conclusion": "success"}
                               for step in required]})
    return [{"total_count": len(jobs), "jobs": jobs}], {
        group: {"result": "success"} for group in REQUIRED_GROUPS}


class AcceptanceTests(unittest.TestCase):
    def check(self, pages, needs):
        return validate_jobs(pages, needs, HEAD, 42, 1)

    def test_complete_and_paginated_inventory(self):
        pages, needs = fixture()
        self.assertEqual(self.check(pages, needs), [])
        jobs = pages[0]["jobs"]
        split = [{"total_count": len(jobs), "jobs": jobs[:5]},
                 {"total_count": len(jobs), "jobs": jobs[5:]}]
        self.assertEqual(self.check(split, needs), [])

    def test_prior_thirty_five_matrix_cannot_omit_either_progression_provider(self):
        pages,needs=fixture()
        pages[0]["jobs"]=[job for job in pages[0]["jobs"] if not job["name"].startswith("shared-progression / ")]
        pages[0]["total_count"]=len(pages[0]["jobs"])
        self.assertEqual(pages[0]["total_count"],35)
        needs.pop("shared-progression")
        self.assertTrue(self.check(pages,needs))
        workflow=(Path(__file__).resolve().parents[1]/".github/workflows/shared-progression.yml").read_text(encoding="utf-8")
        self.assertIn("  workflow_call:",workflow)
        for step in REQUIRED["shared-progression / native-progression-journey (ubuntu-latest, Linux)"]:
            self.assertEqual(workflow.count("      - name: "+step+"\n"),1)

    def test_progression_requires_both_real_providers_and_every_original_native_step(self):
        self.assertIn("shared-progression", REQUIRED_GROUPS)
        names={f"shared-progression / native-progression-journey ({runner}, {provider})"
               for runner,provider in (("ubuntu-latest","Linux"),("windows-latest","Windows"))}
        self.assertTrue(names.issubset(REQUIRED))
        for name in names:
            for omitted in REQUIRED[name]:
                for defect in ("missing","skipped","failure","pending"):
                    with self.subTest(provider=name,step=omitted,defect=defect):
                        pages,needs=fixture();job=next(row for row in pages[0]["jobs"] if row["name"]==name)
                        step=next(row for row in job["steps"] if row["name"]==omitted)
                        if defect=="missing":job["steps"].remove(step)
                        elif defect=="pending":step.update(status="in_progress",conclusion=None)
                        else:step["conclusion"]=defect
                        self.assertTrue(self.check(pages,needs))

    def test_failed_skipped_cancelled_or_unfinished_leaf(self):
        for status, conclusion in (("completed", "failure"), ("completed", "skipped"),
                                   ("completed", "cancelled"), ("in_progress", None)):
            pages, needs = fixture()
            pages[0]["jobs"][0].update(status=status, conclusion=conclusion)
            self.assertTrue(self.check(pages, needs))

    def test_successful_parent_cannot_hide_skipped_critical_step(self):
        pages, needs = fixture()
        pages[0]["jobs"][0]["steps"][-1]["conclusion"] = "skipped"
        self.assertTrue(self.check(pages, needs))

    def test_green_street_only_leaf_cannot_omit_paid_parking_or_independent_receipts(self):
        name = "native-city-smoke / native-street-navigation"
        paid = ("Exercise native parking interruption recovery, paid travel and original parcel custody",
                "Independently verify native commissioning, paid custody and time continuity")
        self.assertEqual(len(REQUIRED), 37)
        self.assertTrue(all(step in REQUIRED[name] for step in paid))
        for omitted in paid:
            for defect in ("missing", "skipped", "failure", "pending"):
                with self.subTest(step=omitted, defect=defect):
                    pages, needs = fixture()
                    job = next(row for row in pages[0]["jobs"] if row["name"] == name)
                    step = next(row for row in job["steps"] if row["name"] == omitted)
                    if defect == "missing": job["steps"].remove(step)
                    elif defect == "pending": step.update(status="in_progress", conclusion=None)
                    else: step["conclusion"] = defect
                    self.assertTrue(self.check(pages, needs))

    def test_modern_native_success_requires_both_fresh_report_verification(self):
        name = "modern-smoke / native-modern"
        required_step = "Require complete fresh native reports for both transport profiles"
        self.assertIn(required_step, REQUIRED[name])
        for defect in ("missing", "failure", "skipped", "cancelled", "pending"):
            with self.subTest(defect=defect):
                pages, needs = fixture()
                job = next(row for row in pages[0]["jobs"] if row["name"] == name)
                step = next(row for row in job["steps"] if row["name"] == required_step)
                if defect == "missing":
                    job["steps"].remove(step)
                elif defect == "pending":
                    step.update(status="in_progress", conclusion=None)
                else:
                    step["conclusion"] = defect
                self.assertIn(f"required step did not pass: {name} / {required_step}", self.check(pages, needs))

    def test_wrong_source_attempt_or_run_cannot_pass(self):
        for field, value in (("head_sha", "b" * 40), ("run_attempt", 2), ("run_id", 99)):
            pages, needs = fixture()
            pages[0]["jobs"][0][field] = value
            self.assertTrue(self.check(pages, needs))

    def test_missing_duplicate_or_new_matrix_leaf_blocks(self):
        pages, needs = fixture()
        pages[0]["jobs"].pop()
        self.assertTrue(self.check(pages, needs))
        pages, needs = fixture()
        pages[0]["jobs"].append(copy.deepcopy(pages[0]["jobs"][0]))
        pages[0]["total_count"] += 1
        self.assertTrue(self.check(pages, needs))
        pages, needs = fixture()
        pages[0]["jobs"][0]["name"] = "unreviewed"
        self.assertTrue(self.check(pages, needs))

    def test_failed_skipped_or_cancelled_dependency_group_blocks(self):
        for result in ("failure", "skipped", "cancelled"):
            for group in REQUIRED_GROUPS:
                with self.subTest(group=group, result=result):
                    pages, needs = fixture()
                    needs[group]["result"] = result
                    self.assertTrue(self.check(pages, needs))

    def test_original_green_matrix_cannot_omit_native_city_integration(self):
        pages, needs = fixture()
        pages[0]["jobs"] = [job for job in pages[0]["jobs"]
                            if not job["name"].startswith("native-city-smoke / ")]
        pages[0]["total_count"] = len(pages[0]["jobs"])
        needs.pop("native-city-smoke")
        self.assertTrue(self.check(pages, needs))
        pages, needs = fixture()
        native = next(job for job in pages[0]["jobs"]
                      if job["name"] == "native-city-smoke / native-regressions (absent)")
        native["steps"][-1]["conclusion"] = "skipped"
        self.assertTrue(self.check(pages, needs))

    def test_prior_nineteen_leaf_receipt_cannot_omit_windows_and_native_restart(self):
        self.assertEqual(len(REQUIRED), 37)
        self.assertEqual(len(REQUIRED_GROUPS), 13)
        self.assertTrue(WORKSHOP_LEAVES.issubset(REQUIRED))
        pages, needs = fixture()
        pages[0]["jobs"] = [job for job in pages[0]["jobs"] if job["name"] not in WORKSHOP_LEAVES
                            and not job["name"].startswith(("food-economy / ", "currency-economy / ", "npc-locomotion-smoke / ", "legacy-save-migration / ", "shared-progression / "))]
        pages[0]["total_count"] = len(pages[0]["jobs"])
        self.assertEqual(pages[0]["total_count"], 19)
        needs.pop("workshop-preflight")
        needs.pop("workshop-restart")
        needs.pop("food-economy")
        needs.pop("currency-economy")
        needs.pop("npc-locomotion-smoke")
        needs.pop("legacy-save-migration")
        needs.pop("shared-progression")
        self.assertTrue(self.check(pages, needs))

    def test_each_original_windows_and_restart_step_must_execute_on_the_same_attempt(self):
        for name in WORKSHOP_LEAVES:
            for omitted in REQUIRED[name]:
                with self.subTest(leaf=name, step=omitted):
                    pages, needs = fixture()
                    job = next(job for job in pages[0]["jobs"] if job["name"] == name)
                    next(step for step in job["steps"] if step["name"] == omitted)["conclusion"] = "skipped"
                    self.assertTrue(self.check(pages, needs))
            for field, value in (("head_sha", "b" * 40), ("run_id", 43), ("run_attempt", 2),
                                 ("conclusion", "cancelled")):
                with self.subTest(leaf=name, field=field):
                    pages, needs = fixture()
                    next(job for job in pages[0]["jobs"] if job["name"] == name)[field] = value
                    self.assertTrue(self.check(pages, needs))

    def test_previous_twenty_three_leaf_run_cannot_omit_food_and_currency(self):
        pages, needs = fixture()
        pages[0]["jobs"] = [job for job in pages[0]["jobs"]
                            if not job["name"].startswith(("food-economy / ", "currency-economy / ", "npc-locomotion-smoke / ", "legacy-save-migration / ", "shared-progression / "))]
        pages[0]["total_count"] = len(pages[0]["jobs"])
        self.assertEqual(pages[0]["total_count"], 23)
        needs.pop("food-economy")
        needs.pop("currency-economy")
        needs.pop("npc-locomotion-smoke")
        needs.pop("legacy-save-migration")
        needs.pop("shared-progression")
        self.assertTrue(self.check(pages, needs))

    def test_each_economy_profile_and_critical_step_is_required_on_current_attempt(self):
        economy = [name for name in REQUIRED if name.startswith(("food-economy / ", "currency-economy / "))]
        self.assertEqual(len(economy), 9)
        for name in economy:
            for field, value in (("head_sha", "b" * 40), ("run_id", 43), ("run_attempt", 2),
                                 ("conclusion", "failure"), ("conclusion", "skipped")):
                with self.subTest(leaf=name, field=field, value=value):
                    pages, needs = fixture()
                    next(job for job in pages[0]["jobs"] if job["name"] == name)[field] = value
                    self.assertTrue(self.check(pages, needs))
            for omitted in REQUIRED[name]:
                with self.subTest(leaf=name, step=omitted):
                    pages, needs = fixture()
                    job = next(job for job in pages[0]["jobs"] if job["name"] == name)
                    next(step for step in job["steps"] if step["name"] == omitted)["conclusion"] = "skipped"
                    self.assertTrue(self.check(pages, needs))
            pages, needs = fixture()
            pages[0]["jobs"] = [job for job in pages[0]["jobs"] if job["name"] != name]
            pages[0]["total_count"] = len(pages[0]["jobs"])
            self.assertTrue(self.check(pages, needs))

    def test_previous_thirty_two_leaf_run_cannot_omit_npc_locomotion(self):
        name = "npc-locomotion-smoke / rendered-npc-locomotion"
        pages, needs = fixture()
        pages[0]["jobs"] = [job for job in pages[0]["jobs"] if job["name"] != name
                            and not job["name"].startswith(("legacy-save-migration / ", "shared-progression / "))]
        pages[0]["total_count"] = len(pages[0]["jobs"])
        self.assertEqual(pages[0]["total_count"], 32)
        needs.pop("npc-locomotion-smoke")
        needs.pop("legacy-save-migration")
        needs.pop("shared-progression")
        self.assertIn(f"missing required job: {name}", self.check(pages, needs))

    def test_npc_locomotion_leaf_and_each_native_step_require_current_success(self):
        name = "npc-locomotion-smoke / rendered-npc-locomotion"
        expected_steps = (
            "Prepare verified native runtime",
            "Render actual NPC idle, walking, running and equipment",
            "Verify current NPC motion evidence and captures",
        )
        self.assertEqual(REQUIRED[name], expected_steps)
        self.assertEqual(len(REQUIRED), 37)
        self.assertEqual(len(REQUIRED_GROUPS), 13)
        for field, value in (("head_sha", "b" * 40), ("run_id", 43), ("run_attempt", 2),
                             ("conclusion", "failure"), ("conclusion", "skipped"),
                             ("conclusion", "cancelled"), ("status", "in_progress")):
            with self.subTest(field=field, value=value):
                pages, needs = fixture()
                next(job for job in pages[0]["jobs"] if job["name"] == name)[field] = value
                self.assertTrue(self.check(pages, needs))
        for required_step in expected_steps:
            for defect in ("missing", "failure", "skipped", "cancelled", "pending"):
                with self.subTest(step=required_step, defect=defect):
                    pages, needs = fixture()
                    job = next(row for row in pages[0]["jobs"] if row["name"] == name)
                    step = next(row for row in job["steps"] if row["name"] == required_step)
                    if defect == "missing":
                        job["steps"].remove(step)
                    elif defect == "pending":
                        step.update(status="in_progress", conclusion=None)
                    else:
                        step["conclusion"] = defect
                    self.assertIn(f"required step did not pass: {name} / {required_step}",
                                  self.check(pages, needs))

    def test_current_npc_workflow_and_publisher_preserve_rendered_gate(self):
        workflows = Path(__file__).resolve().parents[1] / ".github/workflows"
        workflow = (workflows / "npc-locomotion.yml").read_text(encoding="utf-8")
        self.assertIn("  workflow_call:", workflow)
        job = re.search(r"(?ms)^  rendered-npc-locomotion:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", workflow)
        self.assertIsNotNone(job)
        names = re.findall(r"(?m)^      - name: (.+)$", job.group(1))
        for name in REQUIRED["npc-locomotion-smoke / rendered-npc-locomotion"]:
            self.assertEqual(names.count(name), 1)
        powers = (workflows / "powers.yml").read_text(encoding="utf-8")
        caller = re.search(r"(?ms)^  npc-locomotion-smoke:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", powers)
        self.assertIsNotNone(caller)
        self.assertEqual(caller.group(1).strip(), "uses: ./.github/workflows/npc-locomotion.yml")
        publisher = re.search(r"(?ms)^  publish-prerelease:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", powers)
        self.assertIsNotNone(publisher)
        needs = re.findall(r"(?m)^    needs: \[([^\n]+)\]$", publisher.group(1))
        self.assertEqual(len(needs), 1)
        groups = [group.strip() for group in needs[0].split(",")]
        self.assertEqual(len(groups), len(set(groups)))
        self.assertEqual(set(groups), {"shared-progression", "build-and-test", "client-smoke", "npc-locomotion-smoke",
                                       "city-smoke", "modern-smoke", "native-staff",
                                       "legacy-save-migration", "food-economy", "currency-economy"})

    def test_prior_thirty_three_leaf_receipt_cannot_omit_native_legacy_migration(self):
        pages, needs = fixture()
        pages[0]["jobs"] = [job for job in pages[0]["jobs"] if job["name"] not in LEGACY_MIGRATION_LEAVES
                            and not job["name"].startswith("shared-progression / ")]
        pages[0]["total_count"] = len(pages[0]["jobs"])
        self.assertEqual(pages[0]["total_count"], 33)
        needs.pop("legacy-save-migration")
        needs.pop("shared-progression")
        for name in LEGACY_MIGRATION_LEAVES:
            self.assertIn(f"missing required job: {name}", self.check(pages, needs))

    def test_each_legacy_migration_leaf_and_native_step_requires_current_success(self):
        self.assertEqual(len(REQUIRED), 37)
        self.assertEqual(len(REQUIRED_GROUPS), 13)
        self.assertEqual(sum(map(len, REQUIRED.values())), 151)
        expected_steps = (
            "Verify exact source and migration evidence controls",
            "Fetch hash-verified original native runtime",
            "Compile and prepare the normal dedicated native launcher",
            "Migrate genuine legacy ecology files with native lock and verified backup",
            "Independently require original bytes and separate-process migration receipts",
        )
        for name in LEGACY_MIGRATION_LEAVES:
            self.assertEqual(REQUIRED[name], expected_steps)
            for field, value in (("head_sha", "b" * 40), ("run_id", 43), ("run_attempt", 2),
                                 ("conclusion", "failure"), ("conclusion", "skipped"),
                                 ("conclusion", "cancelled"), ("status", "in_progress")):
                with self.subTest(leaf=name, field=field, value=value):
                    pages, needs = fixture()
                    next(job for job in pages[0]["jobs"] if job["name"] == name)[field] = value
                    self.assertTrue(self.check(pages, needs))
            for required_step in expected_steps:
                for defect in ("missing", "failure", "skipped", "cancelled", "pending"):
                    with self.subTest(leaf=name, step=required_step, defect=defect):
                        pages, needs = fixture()
                        job = next(row for row in pages[0]["jobs"] if row["name"] == name)
                        step = next(row for row in job["steps"] if row["name"] == required_step)
                        if defect == "missing":
                            job["steps"].remove(step)
                        elif defect == "pending":
                            step.update(status="in_progress", conclusion=None)
                        else:
                            step["conclusion"] = defect
                        self.assertIn(f"required step did not pass: {name} / {required_step}", self.check(pages, needs))

    def test_legacy_migration_caller_runs_on_pr_main_and_release_and_blocks_publisher(self):
        powers = (Path(__file__).resolve().parents[1] / ".github/workflows/powers.yml").read_text()
        caller = re.search(r"(?ms)^  legacy-save-migration:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", powers)
        self.assertIsNotNone(caller)
        self.assertEqual(caller.group(1).strip(), "uses: ./.github/workflows/legacy-save-migration.yml")
        for job_name in ("integration-acceptance", "publish-prerelease"):
            job = re.search(rf"(?ms)^  {job_name}:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", powers)
            needs = re.search(r"(?m)^    needs: \[([^\n]+)\]$", job.group(1))
            self.assertIn("legacy-save-migration", [group.strip() for group in needs.group(1).split(",")])
        self.assertIn("      - '.github/workflows/legacy-save-migration.yml'", powers)

    def test_compatibility_requires_its_own_successful_native_server_evidence(self):
        def check(pages, needs):
            return validate_jobs(pages, needs, HEAD, 42, 1, scope="compatibility")
        steps = [{"name": step, "status": "completed", "conclusion": "success"}
                 for step in COMPATIBILITY_REQUIRED["compatibility"]]
        job = {"id": 1, "name": "compatibility", "run_id": 42, "run_attempt": 1,
               "head_sha": HEAD, "status": "completed", "conclusion": "success",
               "steps": steps}
        pages = [{"total_count": 1, "jobs": [job]}]
        needs = {"compatibility": {"result": "success"}}
        self.assertEqual(check(pages, needs), [])
        for field, value in (("head_sha", "b" * 40), ("run_attempt", 2), ("run_id", 99),
                             ("conclusion", "failure")):
            bad = copy.deepcopy(pages)
            bad[0]["jobs"][0][field] = value
            self.assertTrue(check(bad, needs))
        for step in steps:
            bad = copy.deepcopy(pages)
            for entry in bad[0]["jobs"][0]["steps"]:
                if entry["name"] == step["name"]:
                    entry["conclusion"] = "skipped"
            self.assertTrue(check(bad, needs))
        for result in ("failure", "skipped", "cancelled"):
            with self.subTest(group="compatibility", result=result):
                self.assertTrue(check(pages, {"compatibility": {"result": result}}))
        self.assertTrue(self.check(pages, needs))
        powers_pages, powers_needs = fixture()
        self.assertTrue(check(powers_pages, powers_needs))

    def test_current_compatibility_workflow_matches_the_critical_step_contract(self):
        workflow = (Path(__file__).resolve().parents[1] / ".github/workflows/compatibility.yml").read_text(encoding="utf-8")
        job = re.search(r"(?ms)^  compatibility:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", workflow)
        self.assertIsNotNone(job, "The independent compatibility execution job must exist")
        names = re.findall(r"(?m)^      - name: (.+)$", job.group(1))
        self.assertTrue(names, "The compatibility execution must declare its original critical steps")
        row = {"id": 1, "name": "compatibility", "run_id": 42, "run_attempt": 1,
               "head_sha": HEAD, "status": "completed", "conclusion": "success",
               "steps": [{"name": name, "status": "completed", "conclusion": "success"}
                         for name in names]}
        self.assertEqual(validate_jobs([{"total_count": 1, "jobs": [row]}],
                                       {"compatibility": {"result": "success"}},
                                       HEAD, 42, 1, scope="compatibility"), [])

    def test_collectors_remain_cancellable_and_require_every_dependency_group(self):
        workflows = Path(__file__).resolve().parents[1] / ".github/workflows"
        expected_condition = ("${{ !cancelled() && github.event_name == 'pull_request' "
                              "&& startsWith(github.head_ref, 'integration/system-stability-') }}")
        for filename, name, groups in (
                ("powers.yml", "integration-acceptance", REQUIRED_GROUPS),
                ("compatibility.yml", "integration-compatibility-acceptance", {"compatibility"})):
            with self.subTest(collector=name):
                workflow = (workflows / filename).read_text(encoding="utf-8")
                job = re.search(rf"(?ms)^  {re.escape(name)}:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)", workflow)
                self.assertIsNotNone(job, "Both independent acceptance collectors must exist")
                # A status function retains failure/skip diagnostics; cancellation must release the job.
                self.assertEqual(re.findall(r"(?m)^    if: (.+)$", job.group(1)), [expected_condition])
                needs = re.findall(r"(?m)^    needs: \[([^\n]+)\]$", job.group(1))
                self.assertEqual(len(needs), 1)
                actual = [group.strip() for group in needs[0].split(",")]
                self.assertEqual(len(actual), len(set(actual)), "Dependency groups must not be duplicated")
                self.assertEqual(set(actual), groups)

    def test_checkout_requires_exact_ordered_event_parents_and_clean_tree(self):
        with tempfile.TemporaryDirectory() as tmp:
            repo = Path(tmp)
            def git(*args):
                return subprocess.check_output(["git", "-C", tmp, *args], text=True).strip()
            git("init", "-q")
            git("config", "user.name", "fixture")
            git("config", "user.email", "fixture@example.invalid")
            git("config", "commit.gpgsign", "false")
            (repo / "file").write_text("base", encoding="utf-8")
            git("add", "file")
            git("commit", "-qm", "base")
            base = git("rev-parse", "HEAD")
            git("checkout", "-qb", "feature")
            (repo / "file").write_text("feature", encoding="utf-8")
            git("commit", "-qam", "head")
            head = git("rev-parse", "HEAD")
            git("checkout", "--detach", base)
            git("merge", "--no-ff", "-m", "fixture", head)
            merge = git("rev-parse", "HEAD")
            event = {"pull_request": {"number": 7, "base": {"sha": base}, "head": {"sha": head}}}
            receipt = checkout_identity(repo, event, merge)
            self.assertEqual(receipt["tree"], git("rev-parse", "HEAD^{tree}"))
            event["pull_request"]["base"]["sha"] = head
            with self.assertRaises(ValueError):
                checkout_identity(repo, event, merge)
            event["pull_request"]["base"]["sha"] = base
            (repo / "file").write_text("dirty", encoding="utf-8")
            with self.assertRaises(ValueError):
                checkout_identity(repo, event, merge)


if __name__ == "__main__":
    unittest.main()
