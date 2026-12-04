"""Recheck the two original d9 restart archives with Python only.

This uses the unchanged canonical evidence verifier; it does not launch Java or
recompile source. The complete original ZIPs, including native world snapshots,
are required outside the compact checked-in evidence bundle.
"""
from __future__ import annotations

import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile


SOURCE = "d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36"
TREE = "6c37101c5bfc0e960ba60a69738298e091f5aa47"
RUN = 47227833503
VERIFIER_SHA = "237b7e6c5affd369d5b4782afc935b785b1d8270a639d0114c8654d4e0dcf6e9"
INPUTS = {
    "linux": {
        "os": "Linux", "job": 144686737593, "artifact": 15786033255,
        "bytes": 6109708,
        "sha256": "01f51c633e825e3b0a3a51021159f235e5fd9f8b888487b71468f8000eee399e",
    },
    "windows": {
        "os": "Windows", "job": 144686737914, "artifact": 15784534909,
        "bytes": 6100135,
        "sha256": "d6e8682078f741e3c89ed1c9ac692e2e29ffc5711e50d6fa469f750c517fb8d0",
    },
}


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def git_blob(data: bytes) -> str:
    return hashlib.sha1(b"blob " + str(len(data)).encode("ascii") + b"\0" + data).hexdigest()


def identity(path: Path) -> dict:
    data = path.read_bytes()
    return {"bytes": len(data), "sha256": sha(data), "git_blob": git_blob(data)}


def read_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def git(repo: Path, *args: str) -> str:
    return subprocess.check_output(["git", *args], cwd=repo, text=True).strip()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repository", type=Path, required=True)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    repo = args.repository.resolve()
    evidence = args.evidence.resolve()
    assert git(repo, "rev-parse", "HEAD") == SOURCE
    assert git(repo, "rev-parse", "HEAD^{tree}") == TREE
    assert not git(repo, "status", "--porcelain", "--untracked-files=no")
    verifier = repo / "tools/verify_workshop_restart.py"
    assert sha(verifier.read_bytes()) == VERIFIER_SHA
    sys.path.insert(0, str(repo / "tools"))
    spec = importlib.util.spec_from_file_location("restart_original_verifier", verifier)
    assert spec and spec.loader
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    reports = []
    for provider, expected in INPUTS.items():
        folder = evidence / provider
        archive = folder / "original.zip"
        original = folder / "originals"
        archive_identity = identity(archive)
        assert archive_identity["bytes"] == expected["bytes"]
        assert archive_identity["sha256"] == expected["sha256"]
        members = read_json(folder / "archive-verification.json")
        assert members["artifact_id"] == expected["artifact"]
        assert members["archive_sha256"] == expected["sha256"]
        assert members["archive_bytes"] == expected["bytes"]
        indexed = {row["path"]: row for row in members["members"]}
        assert len(indexed) == len(members["members"]) == 139
        with zipfile.ZipFile(archive) as zipped:
            infos = [info for info in zipped.infolist() if not info.is_dir()]
            assert len(infos) == len(indexed)
            assert {info.filename for info in infos} == set(indexed)
            assert zipped.testzip() is None
            for info in infos:
                data = zipped.read(info)
                row = indexed[info.filename]
                assert len(data) == row["size"] == info.file_size
                assert sha(data) == row["sha256"]
                assert git_blob(data) == row["git_blob"]
                assert f"{info.CRC:08x}" == row["crc32"]
                assert (original / info.filename).read_bytes() == data
        host = read_json(original / "host-result.json")
        prepared = read_json(original / "prepared-source.json")
        assert host["source"] == SOURCE and host["source_mode"] == "exact_committed"
        assert host["prepared_manifest_sha256"] == sha((original / "prepared-source.json").read_bytes())
        for path, expected_sha in prepared["source_files"].items():
            assert sha((repo / path).read_bytes()) == expected_sha, path
        assert len(prepared["source_files"]) == 2961
        # The unchanged verifier reads the original native files. It does not
        # execute a native launcher or substitute a reconstructed JSON witness.
        result = module.verify_run(original / "host-result.json", SOURCE, expected["os"])
        assert result["status"] == "passed" and result["passed"] == result["expected"] == 6
        for comparison in [original / "qualification.json", original / "verified-provider.json", folder / "local-verifier-result.json"]:
            assert result == read_json(comparison), comparison
        xml = []
        for case in result["cases"]:
            path = original / case["cut"] / "gametest-results.xml"
            root = ET.fromstring(path.read_bytes())
            nodes = list(root.iter("testcase"))
            bad = [node.tag for node in root.iter() if node.tag in {"failure", "error", "skipped"}]
            assert len(nodes) == 1 and not bad
            assert nodes[0].get("name") == "huntersgates:workshop_restart_resume"
            xml.append({"cut": case["cut"], "testcases": 1, "failures_errors_skips": 0, **identity(path)})
        assert identity(archive) == archive_identity
        reports.append({
            "provider": expected["os"], "workflow_run": RUN,
            "job_id": expected["job"], "artifact_id": expected["artifact"],
            "archive": archive_identity,
            "archive_git_blob_is_computed_only_not_uploaded": True,
            "archive_members": len(indexed), "all_crcs_verified": True,
            "all_extracted_members_equal_original_zip": True,
            "all_original_inputs_unchanged_after_verifier": all(
                sha((original / row["path"]).read_bytes()) == row["sha256"]
                for row in members["members"]
            ),
            "strict_result_equals_original_qualification_and_provider_receipts": True,
            "strict_result_equals_independent_cli_receipt": True,
            "source_rows_compared_with_exact_checkout": len(prepared["source_files"]),
            "source_mismatches": 0,
            "prepared_manifest": identity(original / "prepared-source.json"),
            "compiled_rows_retained_from_original_hosted_manifest": len(prepared["compiled_files"]),
            "native_jar_rows_retained_from_original_hosted_manifest": len(prepared["runtime_mods"]),
            "compiled_class_or_runtime_jar_bytes_reverified_locally": False,
            "strict_result": result, "original_recovery_xml": xml,
        })
    assert all(row["all_original_inputs_unchanged_after_verifier"] for row in reports)
    assert not git(repo, "status", "--porcelain", "--untracked-files=no")
    output = {
        "schema": 1, "kind": "independent_original_evidence_review", "status": "passed",
        "repository": "anjo7778/Hunters-and-Gates", "source": SOURCE, "tree": TREE,
        "workflow_run": RUN,
        "source_checkout_contract": "The restart workflow explicitly checks out the PR head SHA d9 and requires git HEAD equality; the retained prepared source manifests independently match that exact checkout.",
        "tracked_source_clean_before_and_after": True,
        "verifier": {"path": "tools/verify_workshop_restart.py", **identity(verifier)},
        "workflow": {"path": ".github/workflows/phase6-workshop-restart.yml", **identity(repo / ".github/workflows/phase6-workshop-restart.yml")},
        "local_execution": "Python evidence checks and read-only Git only; no Java, Gradle, Minecraft, native replay or recompilation.",
        "providers": reports,
        "scope": "Actual abrupt-process native world recovery on the recorded Linux/ext4 and Windows/NTFS providers. This is not hardware power-loss atomicity, all possible providers, or a new native execution.",
        "custody_original_storage": "Complete original ZIPs, including native world/region/NBT bytes, remain outside the source tree; the compact evidence bundle retains original JSON/XML, losslessly compressed prepared manifests, complete member identities and this derived review.",
    }
    args.output.write_text(json.dumps(output, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"status": "passed", "providers": 2, "cuts_per_provider": 6, "source_rows_per_provider": 2961, "output": str(args.output), **identity(args.output)}, indent=2))


if __name__ == "__main__":
    main()
