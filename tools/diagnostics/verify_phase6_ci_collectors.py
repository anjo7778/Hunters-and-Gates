"""Synthetic CI collector tests; never native or release acceptance."""
from __future__ import annotations
import ast
from copy import deepcopy
import difflib
import hashlib
import json
import os
from pathlib import Path
import platform
import shutil
import subprocess
import sys
import tempfile
import time
import yaml

ROOT = Path(__file__).resolve().parents[2]
BASELINE = "779595a5a79f75ae678156d90376e2dbcc5beed4"
EXPECTED_HASHES = {
    ".github/workflows/powers.yml": "542f8bf41e517703c312fdfb29d5b2503ce6a2348c4f89771e020f5fa2542c17",
    ".github/workflows/phase6-workshop-preflight.yml": "aaf6025abacf8ef5981abb2e56a001b3b804d9a5f9676bbe6d867e4de3e7b183"
}
OUTPUT = ROOT / "test-results/phase6-collector"
COLLECTOR_NAME = "Retain bounded original NPC acquisition receipts and scrubbed failure log"
FILES = {
    "native.xml": "gametest-results.xml",
    "evidence.json": "npc-aegis-acquisition-evidence.json",
    "fresh-world.marker": "fresh-world.marker",
    "source-manifest.json": "npc-aegis-acquisition-source.json",
    "native-data/npc-aegis-acquired-inventory.nbt": "npc-aegis-acquired-inventory.nbt",
    "native-data/npc-aegis-funded-escrow.nbt": "npc-aegis-funded-escrow.nbt",
    "native-data/npc-aegis-restored-escrow.nbt": "npc-aegis-restored-escrow.nbt",
    "native-data/npc-aegis-restored-ledger.dat": "npc-aegis-restored-ledger.dat",
    "native-data/huntersgates_unique_aegis.dat": "world/data/huntersgates_unique_aegis.dat",
}
SCENARIOS = ("all-nine-failure-receipts", "missing", "oversized", "linked",
             "two-mib-single-line", "character-boundary")
SECRETS = (b"syntheticsecret", b"person@example.test", b"192.0.2.9",
           b"00112233-4455-6677-8899-aabbccddeeff")
SECRET_TAIL = b"password=" + b" ".join(SECRETS) + b"\n"


def digest(data):
    return hashlib.sha256(data).hexdigest()


def require(condition, message):
    if not condition:
        raise AssertionError(message)


def original(path):
    return subprocess.check_output(["git", "show", BASELINE + ":" + path], cwd=ROOT)


def audit(path):
    raw = (ROOT / path).read_bytes()
    require(digest(raw) == EXPECTED_HASHES[path], "Unexpected workflow bytes")
    old_raw = original(path)
    old = yaml.load(old_raw, Loader=yaml.BaseLoader)
    new = yaml.load(raw, Loader=yaml.BaseLoader)
    require(set(old) == set(new), "Top-level keys changed")
    for key in set(old) - {"on", "jobs"}:
        require(old[key] == new[key], "Original policy changed: " + key)
    trigger = deepcopy(new["on"])
    added_paths = ["tools/verify_npc_aegis_acquisition.py"]
    if "preflight" in path:
        added_paths.append("tests/test_npc_aegis_evidence.py")
    for extra in added_paths:
        require(trigger["pull_request"]["paths"].count(extra) == 1, "Missing trigger")
        trigger["pull_request"]["paths"].remove(extra)
    require(trigger == old["on"], "Original triggers changed")
    require(set(new["jobs"]) == set(old["jobs"]), "Original jobs changed")
    opcodes = difflib.SequenceMatcher(a=old_raw.decode().splitlines(keepends=True),
                                     b=raw.decode().splitlines(keepends=True), autojunk=False).get_opcodes()
    require(all(tag in {"equal", "insert"} for tag, *_ in opcodes), "Original text was removed/rewritten")
    bodies, preserved = [], []
    for job_name, old_job in old["jobs"].items():
        job = deepcopy(new["jobs"][job_name])
        require("continue-on-error" not in job, "Ignored job failure")
        require({k: v for k, v in job.items() if k != "steps"}
                == {k: v for k, v in old_job.items() if k != "steps"}, "Job policy changed")
        steps = job.get("steps", [])
        native = [s for s in steps if "runNpcAegisAcquisitionGameTest" in s.get("run", "")]
        verifies = [s for s in steps if "tools/verify_npc_aegis_acquisition.py --source " in s.get("run", "")]
        collectors = [s for s in steps if s.get("name") == COLLECTOR_NAME]
        focused = [s for s in steps if s.get("run") ==
                   "python -m unittest discover -s tests -p test_npc_aegis_evidence.py -v"]
        if native or verifies or collectors:
            require(len(native) == len(verifies) == len(collectors) == 1, "Missing/duplicate NPC gate")
            expected_if = ("always() && steps.build.outcome == 'success'" if job_name == "build-and-test"
                           else "always() && steps.compile.outcome == 'success'")
            require(native[0].get("if") == expected_if, "Wrong compile gate")
            require(native[0].get("working-directory") == "addon", "Wrong run directory")
            require("-PfullPackRuntime=true" in native[0]["run"], "Missing full pack")
            require(verifies[0].get("if") == collectors[0].get("if") == "always()", "Failure gate skipped")
            require(not any("continue-on-error" in s for s in native + verifies + collectors), "Ignored NPC failure")
            source = '"${{ github.sha }}"' if job_name == "build-and-test" else (
                '"$env:EXACT_SOURCE"' if "windows" in job_name else '"$EXACT_SOURCE"')
            require("--source " + source in verifies[0]["run"], "Wrong exact source")
            if job_name == "build-and-test":
                require("-PcityRuntime" not in native[0]["run"] and "-PtransportRuntime" not in native[0]["run"],
                        "Powers changed its genuine-player core profile")
            else:
                require("-PcityRuntime=true" in native[0]["run"] and "-PtransportRuntime=true" in native[0]["run"],
                        "Preflight omitted combined runtime")
            require(collectors[0].get("shell") == "python {0}", "Wrong collector shell")
            require(set(collectors[0].get("env", {})) == {"NPC_EVIDENCE_OUTPUT"}, "Unexpected collector environment")
            code = collectors[0]["run"]
            declared = next(n.value for n in ast.parse(code).body if isinstance(n, ast.Assign)
                            and any(isinstance(t, ast.Name) and t.id == "files" for t in n.targets))
            require(ast.literal_eval(declared) == FILES, "Nine-file receipt set changed")
            bodies.append((job_name, code))
            steps = [s for s in steps if s not in native + verifies + collectors + focused]
        require(len(steps) == len(old_job.get("steps", [])), "Unexpected new step")
        for before, after in zip(old_job.get("steps", []), steps):
            adjusted = deepcopy(after)
            if job_name == "build-and-test" and before.get("name") == "Build addon and run unit tests":
                require(adjusted.pop("id", None) == "build", "Missing build identity")
            if before.get("name") == "Verify exact checkout and diagnostic test gate":
                suffix = "python -m unittest discover -s tests -p test_npc_aegis_evidence.py -v\n"
                require(adjusted["run"].endswith(suffix), "Missing Linux negative tests")
                adjusted["run"] = adjusted["run"][:-len(suffix)]
            if before.get("name") == "Require Windows and the exact candidate source":
                suffix = ("python -m unittest discover -s tests -p test_npc_aegis_evidence.py -v\n"
                          "if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }\n")
                require(adjusted["run"].endswith(suffix), "Missing Windows negative tests")
                adjusted["run"] = adjusted["run"][:-len(suffix)]
            require(adjusted == before, "Original step changed: " + before.get("name", before.get("uses", "?")))
            if "runGodAcquisitionGameTest" in before.get("run", "") or "verify_god_acquisition.py --source " in before.get("run", ""):
                preserved.append(before["name"])
    return bodies, {"path": path, "sha256": digest(raw), "baseline_sha256": digest(old_raw),
                    "original_text_preserved": True, "preserved_genuine_player_steps": preserved}


def exercise(job, code, scenario, source):
    with tempfile.TemporaryDirectory(prefix="hg-collector-") as temporary:
        root = Path(temporary)
        run = root / "addon/build/gametest-npc-aegis-acquisition"
        run.mkdir(parents=True)
        originals, unavailable = {}, {}
        for name, relative in FILES.items():
            target = run / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            originals[name] = ("synthetic failure receipt: " + relative + "\n").encode()
            target.write_bytes(originals[name])
        if scenario == "missing":
            (run / "npc-aegis-funded-escrow.nbt").unlink()
            unavailable["native-data/npc-aegis-funded-escrow.nbt"] = "missing_or_linked"
        elif scenario == "oversized":
            (run / "npc-aegis-restored-escrow.nbt").write_bytes(b"x" * (8 * 1024 * 1024 + 1))
            unavailable["native-data/npc-aegis-restored-escrow.nbt"] = "exceeds_8_MiB_diagnostic_bound"
        elif scenario == "linked":
            target = run / "npc-aegis-restored-ledger.dat"
            target.unlink()
            outside = root / "unrelated.dat"
            outside.write_bytes(b"not a receipt")
            target.symlink_to(outside)
            unavailable["native-data/npc-aegis-restored-ledger.dat"] = "missing_or_linked"
        (run / "world/region").mkdir(parents=True)
        (run / "world/region/forbidden.mca").write_bytes(b"synthetic world")
        (run / "forbidden.jar").write_bytes(b"synthetic jar")
        if scenario == "two-mib-single-line":
            log_bytes, omissions = b"x" * (2 * 1024 * 1024), 1
        elif scenario == "character-boundary":
            log_bytes = (("a" * 1024 + "\r\n" + "b" * 1025 + "\n"
                          + "\u00e9" * 1024 + "\n" + "\u00e9" * 1025 + "\n").encode() + SECRET_TAIL)
            omissions = 2
        else:
            log_bytes = b"[native diagnostic] bounded ordinary log line\n" * 60000 + SECRET_TAIL
            omissions = 0
        log = run / "logs/latest.log"
        log.parent.mkdir()
        log.write_bytes(log_bytes)
        output = root / "output"
        env = dict(os.environ, NPC_EVIDENCE_OUTPUT=str(output), GITHUB_SHA=source, PYTHONPATH=str(ROOT / "tools"))
        if job == "build-and-test":
            env.pop("EXACT_SOURCE", None)
        else:
            env.update(EXACT_SOURCE=source, GITHUB_SHA="b" * 40)
        start = time.perf_counter()
        done = subprocess.run([sys.executable, "-c", code], cwd=root, env=env, capture_output=True, text=True,
                              timeout=5 if scenario == "two-mib-single-line" else 20)
        elapsed = time.perf_counter() - start
        require(done.returncode == 0, "Actual collector failed: " + done.stderr[-2000:])
        receipt = json.loads((output / "diagnostics.json").read_text())
        require(receipt["status"] == "diagnostic_only" and receipt["source_commit"] == source,
                "Collector invented acceptance or wrong source")
        require(receipt["unavailable"] == unavailable, "Wrong unavailable receipt")
        require(set(receipt["original_receipts"]) == set(FILES) - set(unavailable), "Wrong retained receipt set")
        for name, meta in receipt["original_receipts"].items():
            require((output / name).read_bytes() == originals[name], "Changed original bytes")
            require(meta == {"bytes": len(originals[name]), "sha256": digest(originals[name])}, "Wrong original hash")
        clean = (output / "latest.scrubbed.log").read_bytes()
        require(len(clean) <= 2 * 1024 * 1024 and not any(s in clean for s in SECRETS), "Log bound/redaction failed")
        require(receipt["log"]["original_bytes"] == len(log_bytes)
                and receipt["log"]["retained_tail_bytes"] == min(len(log_bytes), 2 * 1024 * 1024)
                and receipt["log"]["scrubbed_bytes"] == len(clean)
                and receipt["log"]["omitted_overlong_lines"] == omissions, "Wrong log/omission metadata")
        if scenario == "two-mib-single-line":
            require(clean == b"[omitted diagnostic log line: 2097152 retained characters; limit 1024]\n",
                    "Wrong single-line marker")
        elif scenario == "character-boundary":
            require(b"a" * 1024 + b"\r\n" in clean and ("\u00e9" * 1024 + "\n").encode() in clean,
                    "Exactly 1024 characters or CRLF were discarded")
            require(b"b" * 1025 not in clean and ("\u00e9" * 1025).encode() not in clean
                    and clean.count(b"[omitted diagnostic log line: 1025 retained characters; limit 1024]") == 2,
                    "Character threshold/Unicode count failed")
        actual = {p.relative_to(output).as_posix() for p in output.rglob("*") if p.is_file()}
        require(actual == (set(FILES) - set(unavailable)) | {"diagnostics.json", "latest.scrubbed.log"},
                "World/JAR or invented acceptance output retained")
        return {"job": job, "scenario": scenario, "status": "passed", "elapsed_seconds": round(elapsed, 4),
                "retained_receipts": len(receipt["original_receipts"]),
                "retained_tail_bytes": receipt["log"]["retained_tail_bytes"],
                "scrubbed_bytes": len(clean), "omitted_overlong_lines": omissions}


def main():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    report = {"schema": 1, "scope": "synthetic_ci_collector_diagnostic", "native_acceptance": False,
              "source_commit": os.environ.get("GITHUB_SHA"), "baseline_commit": BASELINE,
              "reconstruction": "new reviewed candidate; not recovered local workflow bytes",
              "platform": platform.platform(), "python": platform.python_version(), "checks": [], "workflows": []}
    try:
        source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
        require(source == report["source_commit"], "Wrong exact checkout")
        scrub_bytes = (ROOT / "tools/compatibility.py").read_bytes()
        require(scrub_bytes == original("tools/compatibility.py"), "Shared production scrub changed")
        report["shared_scrub_sha256"] = digest(scrub_bytes)
        bodies = []
        for path in EXPECTED_HASHES:
            selected, proof = audit(path)
            bodies.extend(selected)
            report["workflows"].append(proof)
            shutil.copyfile(ROOT / path, OUTPUT / Path(path).name)
        require(len(bodies) == 3 and len({code for _, code in bodies}) == 1, "Expected three identical bodies")
        report["collector_body_sha256"] = digest(bodies[0][1].encode())
        for job, body in bodies:
            for scenario in SCENARIOS:
                result = exercise(job, body, scenario, source)
                report["checks"].append(result)
                print(json.dumps(result), flush=True)
        require(len(report["checks"]) == 18, "Not all scenarios executed")
        for path, expected in EXPECTED_HASHES.items():
            require(digest((ROOT / path).read_bytes()) == expected, "Workflow changed during test")
        require((ROOT / "tools/compatibility.py").read_bytes() == scrub_bytes, "Shared scrub changed during test")
        report.update(status="passed", expected=18, passed=18)
    except Exception as failure:
        report.update(status="failed", error=type(failure).__name__ + ": " + str(failure))
        raise
    finally:
        (OUTPUT / "result.json").write_text(json.dumps(report, indent=2) + "\n")
        patch = subprocess.check_output(["git", "diff", BASELINE, "--", *EXPECTED_HASHES], cwd=ROOT)
        (OUTPUT / "canonical-workflows.patch").write_bytes(patch)
        print("HG_COLLECTOR_DIAGNOSTIC=" + json.dumps(report, separators=(",", ":")), flush=True)


if __name__ == "__main__":
    main()
