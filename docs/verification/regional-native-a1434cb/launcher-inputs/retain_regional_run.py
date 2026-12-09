"""Retain an original regional native attempt; failures remain failures."""
import argparse
import gzip
import hashlib
import json
import subprocess
import sys
from pathlib import Path


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True, type=Path)
    parser.add_argument("--run", required=True)
    parser.add_argument("--prefix", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    repo = args.repo.resolve()
    source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=repo, text=True).strip()
    assert not subprocess.check_output(["git", "status", "--porcelain"], cwd=repo, text=True).strip()
    directory = repo / "addon/build" / ("city-regional-food-native-" + args.run)
    launch = json.loads(Path(str(args.prefix) + "-launch.json").read_text())
    assert launch["source"] == source and "exit_code" in launch
    out = args.output.resolve()
    out.mkdir(parents=True, exist_ok=False)
    payloads = []

    def retain(path, name, compressed=False):
        target = out / name
        target.parent.mkdir(parents=True, exist_ok=True)
        raw = path.read_bytes()
        target.write_bytes(gzip.compress(raw, mtime=0) if compressed else raw)
        payloads.append({"original": str(path), "retained": name,
                         "original_sha256": hashlib.sha256(raw).hexdigest(), "retained_sha256": digest(target)})

    for path in sorted(directory.glob("regional-food-*.json")):
        compressed = path.name == "regional-food-source.json"
        retain(path, path.name + (".gz" if compressed else ""), compressed)
    for suffix, name, compressed in ((".log", "native-runtime.log.gz", True),
                                    ("-memory.jsonl", "native-memory.jsonl.gz", True),
                                    ("-launch.json", "launch.json", False)):
        retain(Path(str(args.prefix) + suffix), name, compressed)
    for path in sorted((directory / "checkpoints").rglob("*.dat")):
        retain(path, "original-owners/" + path.relative_to(directory / "checkpoints").as_posix())
    runtime = args.prefix.resolve().parent.parent
    for name in ("monitor_native_run.py", "run_regional_gradle.py", "declared-artifacts.init.gradle"):
        retain(runtime / name, "launcher-inputs/" + name)
    retain(Path(__file__).resolve(), "launcher-inputs/retain_regional_run.py")
    world = directory / "world"
    files = {p.relative_to(world).as_posix(): {"bytes": p.stat().st_size, "sha256": digest(p)}
             for p in sorted(world.rglob("*")) if p.is_file()}
    (out / "world-file-sha256.json").write_text(json.dumps({"world": str(world), "files": files}, indent=2) + "\n")
    sys.path.insert(0, str(repo / "tools"))
    import verify_native_regional_food as checker
    report = json.loads((directory / "regional-food-fresh.json").read_text())
    try:
        inputs = {"status": "verified", "tree": checker.verify_inputs(directory, source, report["commodity_mode"])}
    except Exception as exc:
        inputs = {"status": "rejected", "reason": str(exc)}
    try:
        qualification = checker.verify(directory, source, complete=False)
    except Exception as exc:
        qualification = {"status": "rejected", "reason": str(exc)}
    observations = report.get("observations", {})
    summary = {"source": source, "run": args.run, "native_status": report.get("status"),
               "failure": report.get("failure"), "launcher_exit_code": launch["exit_code"],
               "elapsed_seconds": launch["elapsed_seconds"], "source_inputs": inputs,
               "independent_check": qualification, "declared_chunks": len(report.get("chunks", [])),
               "charged_query_chunks": len(observations.get("physical_query_chunks", [])),
               "parking_observations": report.get("parking_observations"),
               "physical_parking_endpoints": len(observations.get("original_observed_parking", [])),
               "physical_storefronts": len(observations.get("original_observed_storefronts", [])),
               "measured_scene_rejections": observations.get("measured_scene_rejections"),
               "deliveries": len(report.get("deliveries", [])), "retained_payloads": payloads}
    (out / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
    (out / "SHA256SUMS").write_text("".join(digest(p) + "  " + p.relative_to(out).as_posix() + "\n"
                                            for p in sorted(out.rglob("*")) if p.is_file() and p.name != "SHA256SUMS"))
    print(json.dumps({k: v for k, v in summary.items() if k != "retained_payloads"}))


if __name__ == "__main__":
    main()
