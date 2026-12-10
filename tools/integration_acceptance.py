"""Verify the exact integration PR checkout and its required Actions test leaves.

Run only on the reviewed non-publishing powers or compatibility workflow. This gate checks
GitHub's same-attempt job/step metadata and the actual checkout identity; the
existing native/rendered evidence verifiers remain mandatory. It does not
authenticate an arbitrary exported JSON report or approve a release.
"""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys

from integration_preflight import checked, tree_errors

SHA = re.compile(r"[a-f0-9]{40}")
REQUIRED_GROUPS = {"shared-progression", "build-and-test", "native-staff", "client-smoke", "npc-locomotion-smoke", "city-smoke", "modern-smoke",
                   "native-city-smoke", "workshop-preflight", "workshop-restart", "legacy-save-migration", "food-economy", "currency-economy"}
REQUIRED = {
    **{
        f"shared-progression / native-progression-journey ({runner}, {provider})": (
            "Verify exact source and migration evidence controls",
            "Fetch hash-verified original native runtime",
            "Compile and prepare the normal dedicated native launcher",
            "Qualify native checkpoints through offline adoption and two process reopens",
            "Independently require all eight checkpoints and three native process receipts",
            "Preserve complete native evidence including empty backup directories",
        ) for runner, provider in (("ubuntu-latest", "Linux"), ("windows-latest", "Windows"))
    },
    "build-and-test": (
        "Require deterministic family source and generated catalogues",
        "Validate pack definition",
        "Build addon and run unit tests",
        "Test native System integration in a disposable game world",
        "Earn the authentic God discovery in a separate always-fresh native world",
        "Require exactly one genuine God acquisition and original saved receipts",
        "Acquire the NPC-first Aegis through its separate always-fresh native world",
        "Require exactly one genuine NPC acquisition and original custody receipts",
        "Verify player powers with optional Hunter Society absent",
        "Package verified first-party addon and checksums",
        "Upload addon",
    ),
    "native-staff / native-staff-candidate": (
        "Verify actual native registries, animations, stance custody and input guard",
        "Require all original native staff tests and inspected archives",
        "Exercise actual staff controls, native combat and held renderer",
        "Require exact-source original native staff framebuffer evidence",
    ),
    "client-smoke / rendered-client": (
        "Exercise rendered client and real native skill connection",
        "Require current successful client evidence",
        "Require current weighted body geometry and appearance evidence",
        "Require current Phase 3.17 history gameplay and archive evidence",
    ),
    "npc-locomotion-smoke / rendered-npc-locomotion": (
        "Prepare verified native runtime",
        "Render actual NPC idle, walking, running and equipment",
        "Verify current NPC motion evidence and captures",
    ),
    "city-smoke / rendered-cities": (
        "Verify optional city runtime and existing-world isolation",
        "Generate physical country cities and verify real save/rejoin",
        "Require current successful client evidence",
    ),
    **{
        f"city-smoke / independent-city-orders ({seed})": (
            "Compare actual generation in two independent worlds",
            "Require actual terrain and generation-order evidence",
        ) for seed in (3, 23)
    },
    "city-smoke / city-disabled-order-control": (
        "Generate forward control in an ordinary fresh city-disabled world",
        "Generate reverse control in a separate ordinary fresh world",
        "Validate control evidence and report actual block differences",
    ),
    "modern-smoke / native-modern": (
        "Test physical roads, native engines, aircraft, ownership and civilian integration",
        "Reject stale transport test holders when switching to the city-only runtime",
        "Verify optional Society absence with city and transport engines installed",
        "Restore the full test profile without inheriting absence-run outputs",
        "Require complete fresh native reports for both transport profiles",
        "Preserve exact-source native acceptance records",
    ),
    "modern-smoke / rendered-journeys": (
        "Exercise actual modern creation, paid journeys and same-world save/reopen",
        "Independently verify original frames, every paid leg and native reload evidence",
    ),
    "modern-smoke / rendered-coastal-ferry": (
        "Exercise generated coastal docks, paid return ferry, 24-second server pause and native reopen",
        "Require actual paid ferry motion, native pause continuity, original frames and same-world reload",
    ),
    **{
        f"modern-smoke / independent-modern-orders ({seed})": (
            "Generate the forward manifest in a fresh normal-noise modern world",
            "Generate the opposite order in a separate fresh process and world",
            "Compare all actual block IDs and independent physical plan identities",
        ) for seed in (24, 29)
    },
    **{
        f"native-city-smoke / native-regressions ({society})": (
            "Verify original generator and pack bytes",
            "Run JVM and real native regressions with replacement generators loaded",
            "Independently verify the native physical provider component",
            "Independently require real native Roads movement and obstruction proof",
        ) for society in ("present", "absent")
    },
    **{
        f"native-city-smoke / rendered-preview ({seed})": (
            "Fetch verified experimental generator dependencies",
            "Generate actual finite cities and capture native interiors",
            "Independently reject missing, failed or stale preview evidence",
        ) for seed in (9, 24)
    },
    "native-city-smoke / combined-terrain-native": (
        "Verify original runtime dependencies",
        "Rebuild the exact isolated terrain source",
        "Generate actual combined geographic terrain and city blocks",
        "Independently verify native geographic spawn, physical roads and rural terrain",
    ),
    "native-city-smoke / combined-terrain-rendered": (
        "Rebuild the exact isolated terrain source",
        "Capture actual combined cities, geographic terrain and native rejoin",
        "Verify all four actual frames and saved-world geography",
    ),
    "native-city-smoke / native-street-navigation": (
        "Fetch exact native city and transport runtime",
        "Exercise discovered streets, original vehicle motion and live obstruction",
        "Reopen the same stopped native world and restore exact route references",
        "Independently verify exact-source native street navigation and restart",
        "Exercise native parking interruption recovery, paid travel and original parcel custody",
        "Independently verify native commissioning, paid custody and time continuity",
    ),
    "workshop-preflight / exact-workshop-preflight": (
        "Verify exact checkout and diagnostic test gate",
        "Prepare verified native dependencies",
        "Compile exact combined source, unit and native fixture classes",
        "Execute ordinary unit tests",
        "Acquire the original God boss discovery through its actual fresh native instance",
        "Independently require the single authentic acquisition and disk receipts",
        "Acquire the NPC-first Aegis in its own fresh native world",
        "Independently require the single NPC acquisition and original custody receipts",
        "Run required workshop and known failing native regressions in a disposable world",
        "Independently require every diagnostic test exactly once",
        "Audit pinned callback and machine control flow",
    ),
    "workshop-preflight / windows-workshop-qualification": (
        "Require Windows and the exact candidate source",
        "Prepare hash-verified pinned native dependencies",
        "Compile exact combined production and fixture classes",
        "Exercise real Windows file locks, failed saves and separate-JVM restart",
        "Acquire the NPC-first Aegis in its own fresh Windows native world",
        "Independently require the single Windows NPC acquisition and original custody receipts",
        "Execute every required native workshop case including ordinary scheduler ticks",
        "Require complete exact-source Windows and native evidence without skips",
    ),
    **{
        f"workshop-restart / native-process-restart ({runner}, {provider})": (
            "Verify exact source and negative evidence controls",
            "Fetch hash-verified original native runtime",
            "Compile and prepare the normal dedicated native launcher",
            "Interrupt and reopen all six actual native custody boundaries",
            "Independently require every original process and provider receipt",
        ) for runner, provider in (("ubuntu-latest", "Linux"), ("windows-latest", "Windows"))
    },
    **{
        f"legacy-save-migration / native-legacy-save ({runner}, {provider})": (
            "Verify exact source and migration evidence controls",
            "Fetch hash-verified original native runtime",
            "Compile and prepare the normal dedicated native launcher",
            "Migrate genuine legacy ecology files with native lock and verified backup",
            "Independently require original bytes and separate-process migration receipts",
        ) for runner, provider in (("ubuntu-latest", "Linux"), ("windows-latest", "Windows"))
    },
    **{
        f"food-economy / native-food ({profile})": (
            "Build and test the isolated source",
            "Exercise native crops, machines, deliveries, commerce and persistence",
            "Require every current food GameTest",
        ) for profile in ("all-food-mods", "food-without-society", "no-food-mods")
    },
    "food-economy / rendered-food": (
        "Create, visit, buy, save and rejoin a real food district",
        "Require current paid purchase and rendered save/rejoin evidence",
    ),
    **{
        f"currency-economy / native-credits ({profile})": (
            "Compile and test Credits accounting",
            "Exercise the real bank, public commerce and private Gold separation",
            "Require every Credits test and exact native bank evidence",
            "Require food transactions with the currency profile",
        ) for profile in ("lightman-with-society", "lightman-without-society", "lightman-phase4-services")
    },
    "currency-economy / rendered-credits": (
        "Select Credits in the new-world screen, buy food, save, and rejoin",
        "Require bank debit, unchanged System Gold and rendered persistence",
    ),
    "currency-economy / legacy-wallet-with-bank": (
        "Run unchanged Phase 4 native payments with the bank and all nine food mods installed",
        "Require the original wallet, fractions and independent bank with the exact food stack",
    ),
}
NON_TEST_JOBS = {"integration-acceptance", "progression-acceptance", "publish-prerelease"}
COMPATIBILITY_REQUIRED = {
    "compatibility": (
        "Require current family sources",
        "Validate definition and transaction regression tests",
        "Boot, tick, save, stop and reopen the same disposable NeoForge world",
    ),
}
SLR_REQUIRED_GROUPS = {"native", "monarch_aura", "routing", "rendered"}
# Original SLR matrix steps, including each applicable provider preparation,
# native execution, independent verifier and original evidence retention.
SLR_REQUIRED = {
    "native (auras)": (
        "Offline compatibility controls",
        "Prepare exact baseline dependencies",
        "Prepare exact optional Auras archive",
        "Complete JVM suite including optional Aura controls",
        "Build and inspect exact compatibility candidate archive",
        "Same-source baseline native suite",
        "Require original Wukong native baseline and inspected archives",
        "Preserve original Wukong baseline before the next invocation",
        "Original native suite with candidate graph",
        "Require original Wukong companion suite and inspected archives",
        "Preserve original Wukong companion evidence from the candidate invocation",
        "Require original coverage, exact loaded archives and applicable native policy",
        "Retain original native evidence and failure logs",
    ),
    "native (hunterlife)": (
        "Offline compatibility controls",
        "Prepare exact baseline dependencies",
        "Prepare exact HunterLife provider closure",
        "Same-source baseline native suite",
        "Require original Wukong native baseline and inspected archives",
        "Preserve original Wukong baseline before the next invocation",
        "Original native suite with candidate graph",
        "Require original Wukong companion suite and inspected archives",
        "Preserve original Wukong companion evidence from the candidate invocation",
        "Require original coverage, exact loaded archives and applicable native policy",
        "Retain original native evidence and failure logs",
    ),
    "native (both)": (
        "Offline compatibility controls",
        "Prepare exact baseline dependencies",
        "Prepare exact optional Auras archive",
        "Prepare exact HunterLife provider closure",
        "Same-source baseline native suite",
        "Require original Wukong native baseline and inspected archives",
        "Preserve original Wukong baseline before the next invocation",
        "Original native suite with candidate graph",
        "Require original Wukong companion suite and inspected archives",
        "Preserve original Wukong companion evidence from the candidate invocation",
        "Require original coverage, exact loaded archives and applicable native policy",
        "Retain original native evidence and failure logs",
    ),
    "monarch_aura (auras)": (
        "Prepare exact Auras pack and isolated display",
        "Actual native Monarch claim and Aura render save rejoin",
        "Require original focused native aura evidence",
        "Retain original Monarch aura evidence and failure logs",
    ),
    "monarch_aura (both)": (
        "Prepare exact Auras pack and isolated display",
        "Prepare exact combined providers",
        "Actual native Monarch claim and Aura render save rejoin",
        "Require original focused native aura evidence",
        "Retain original Monarch aura evidence and failure logs",
    ),
    "routing (pinned)": (
        "Prepare original pinned pack and isolated display",
        "Actual System key, native Architect state, renderer and saved-world route",
        "Require focused evidence without claiming full acceptance",
        "Retain source-bound captures, config and original logs",
    ),
    "routing (prefer-sls)": (
        "Prepare original pinned pack and isolated display",
        "Actual System key, native Architect state, renderer and saved-world route",
        "Require focused evidence without claiming full acceptance",
        "Retain source-bound captures, config and original logs",
    ),
    "rendered (baseline)": (
        "Prepare pinned full pack and isolated display",
        "Original complete rendered suite",
        "Original full rendered acceptance verifier",
        "Original Wukong staff rendered acceptance verifier",
        "Retain complete original rendered receipts",
    ),
    "rendered (auras)": (
        "Prepare pinned full pack and isolated display",
        "Prepare exact optional aura archive",
        "Original complete rendered suite",
        "Original full rendered acceptance verifier",
        "Original Wukong staff rendered acceptance verifier",
        "Retain complete original rendered receipts",
    ),
    "rendered (hunterlife)": (
        "Prepare pinned full pack and isolated display",
        "Prepare exact HunterLife provider closure",
        "Original complete rendered suite",
        "Original full rendered acceptance verifier",
        "Original Wukong staff rendered acceptance verifier",
        "Retain complete original rendered receipts",
    ),
    "rendered (both)": (
        "Prepare pinned full pack and isolated display",
        "Prepare exact optional aura archive",
        "Prepare exact HunterLife provider closure",
        "Original complete rendered suite",
        "Original full rendered acceptance verifier",
        "Original Wukong staff rendered acceptance verifier",
        "Retain complete original rendered receipts",
    ),
}
SCOPES = {
    "progression-slr": ("SLR gameplay compatibility", "shared-progression-slr-full-workflow-only",
                        SLR_REQUIRED_GROUPS, SLR_REQUIRED,
                        {"integration-slr-acceptance", "progression-slr-acceptance"}),
    "progression": ("Hunter powers addon", "shared-progression-full-workflow-only",
                    REQUIRED_GROUPS, REQUIRED, NON_TEST_JOBS | {"progression-acceptance"}),
    "powers": ("Hunter powers addon", "integration-powers-workflow-only",
               REQUIRED_GROUPS, REQUIRED, NON_TEST_JOBS),
    "slr": ("SLR gameplay compatibility", "integration-slr-workflow-only",
            SLR_REQUIRED_GROUPS, SLR_REQUIRED, {"integration-slr-acceptance", "progression-slr-acceptance"}),
    "compatibility": ("Minecraft 1.21.1 NeoForge compatibility",
                      "integration-compatibility-workflow-only",
                      {"compatibility"}, COMPATIBILITY_REQUIRED,
                      {"integration-compatibility-acceptance"}),
}


def validate_jobs(pages, needs, head, run_id, attempt, *, scope="powers"):
    """Strictly require every original leaf and critical step in one attempt."""
    _, _, required_groups, required, non_test_jobs = SCOPES[scope]
    errors = []
    if set(needs) != required_groups:
        errors.append("Required workflow dependency groups changed")
    for group in sorted(required_groups):
        if needs.get(group, {}).get("result") != "success":
            errors.append(f"dependency group did not pass: {group}")
    if not isinstance(pages, list) or not pages:
        raise ValueError("Missing job response pages")
    total = pages[0]["total_count"]
    jobs = []
    for page in pages:
        if page["total_count"] != total or not isinstance(page["jobs"], list):
            raise ValueError("Inconsistent job page inventory")
        jobs.extend(page["jobs"])
    if len(jobs) != total or len({j["id"] for j in jobs}) != len(jobs):
        errors.append("Incomplete or duplicate job inventory")
    by_name = {}
    for job in jobs:
        name = job["name"]
        if name in by_name:
            errors.append(f"duplicate job name: {name}")
        by_name[name] = job
        if name not in required and name not in non_test_jobs:
            errors.append(f"unreviewed workflow leaf: {name}")
        if job.get("run_id") != run_id or job.get("run_attempt") != attempt:
            errors.append(f"wrong run or attempt: {name}")
        # Actions lists the PR head SHA rather than the synthetic merge SHA.
        if job.get("head_sha") != head:
            errors.append(f"wrong PR head: {name}")
    for name, steps in required.items():
        job = by_name.get(name)
        if job is None:
            errors.append(f"missing required job: {name}")
            continue
        if job.get("status") != "completed" or job.get("conclusion") != "success":
            errors.append(f"required job did not pass: {name}")
        for step_name in steps:
            found = [s for s in job.get("steps", []) if s.get("name") == step_name]
            if len(found) != 1 or found[0].get("status") != "completed" or found[0].get("conclusion") != "success":
                errors.append(f"required step did not pass: {name} / {step_name}")
    return errors


def checkout_identity(repo, event, sha):
    pull = event["pull_request"]
    base, head = pull["base"]["sha"], pull["head"]["sha"]
    if not all(isinstance(s, str) and SHA.fullmatch(s) for s in (sha, base, head)):
        raise ValueError("Expected exact commit SHAs")
    if checked(repo, "rev-parse", "HEAD") != sha:
        raise ValueError("Current checkout is not the workflow checkout")
    if checked(repo, "rev-list", "--parents", "-n", "1", sha).split() != [sha, base, head]:
        raise ValueError("Checkout does not match ordered event base/head parents")
    if checked(repo, "status", "--porcelain", "--untracked-files=no"):
        raise ValueError("Tracked checkout changed before evidence collection")
    return {"checkout": sha, "tree": checked(repo, "rev-parse", sha + "^{tree}"),
            "base": base, "head": head, "pull_request": pull["number"]}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--scope", choices=sorted(SCOPES), default="powers")
    parser.add_argument("--jobs", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    workflow, scope, _, required, _ = SCOPES[args.scope]
    report = {"schema": 1, "scope": scope,
              "status": "blocked", "errors": []}
    try:
        if os.environ["GITHUB_EVENT_NAME"] != "pull_request":
            raise ValueError("Integration gate requires a pull_request checkout")
        if os.environ["GITHUB_WORKFLOW"] != workflow:
            raise ValueError("Workflow does not match acceptance scope")
        event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text(encoding="utf-8"))
        repo = Path(__file__).resolve().parents[1]
        report.update(checkout_identity(repo, event, os.environ["GITHUB_SHA"]))
        report["run_id"] = int(os.environ["GITHUB_RUN_ID"])
        report["attempt"] = int(os.environ["GITHUB_RUN_ATTEMPT"])
        report["errors"] = tree_errors(repo, report["checkout"]) + validate_jobs(
            json.loads(args.jobs.read_text(encoding="utf-8")),
            json.loads(os.environ["INTEGRATION_NEEDS"]),
            report["head"], report["run_id"], report["attempt"], scope=args.scope)
        report["required_jobs"] = sorted(required)
        if not report["errors"]:
            report["status"] = "passed"
    except (OSError, ValueError, TypeError, KeyError, AttributeError, subprocess.SubprocessError) as exc:
        report["errors"].append(str(exc))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    return 0 if report["status"] == "passed" else 1


if __name__ == "__main__":
    sys.exit(main())
