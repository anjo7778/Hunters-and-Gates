#!/usr/bin/env python3
"""Read retained originals with unchanged strict verifiers and exact Git source bytes.

This does not rebuild or run native code. Compiled class bytes are absent from
the artifact; the original hosted class verification is reported separately.
"""
import argparse
import hashlib
import importlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET


def digest(data):
    return hashlib.sha256(data).hexdigest()


def git_blob(data):
    return hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()



HEAD = "60b78010071ae6f75c6512a1f1bd585a65ec01c9"
MERGE = "d5e3c1599f2d6d5d3c1c8e340e06a776617d5acc"
TREE = "c9b2092aae05b4c22f5d0caa22320a3fa021fbbb"
_CONTEXT = {}

def source_context(repo, commit):
    if commit in _CONTEXT:
        return _CONTEXT[commit]
    assert commit in (HEAD, MERGE), "unknown receipt source"
    folder = Path(__file__).parent
    api_path = folder / ("head-original-api.json" if commit == HEAD else "merge-original-api.json")
    api_bytes = api_path.read_bytes()
    api = json.loads(api_bytes)
    parents = [p["sha"] for p in api["parents"]]
    expected_parents = (["2be1a446c9cba652d411e6a87cf6c07633cb7bcd"] if commit == HEAD else
                        ["86bfb6838065cc5703cf5fb989d1bc70b76e7c15", HEAD])
    assert api["sha"] == commit and api["tree"]["sha"] == TREE and parents == expected_parents
    env = dict(os.environ, GIT_NO_LAZY_FETCH="1")
    raw = subprocess.check_output(["git", "ls-tree", "-rz", TREE], cwd=repo, env=env)
    hierarchy = {}
    count = 0
    for line in raw.split(b"\0"):
        if not line:
            continue
        prefix, path = line.split(b"\t", 1)
        mode, kind, sha = prefix.decode().split()
        assert kind == "blob"
        node = hierarchy
        parts = path.split(b"/")
        for part in parts[:-1]:
            node = node.setdefault(part, {})
        assert parts[-1] not in node
        node[parts[-1]] = (mode, sha)
        count += 1
    def tree_hash(node):
        rows = []
        for name, value in node.items():
            is_dir = isinstance(value, dict)
            mode, sha = ("40000", tree_hash(value)) if is_dir else value
            rows.append((name + (b"/" if is_dir else b""), mode.encode() + b" " + name + b"\0" + bytes.fromhex(sha)))
        content = b"".join(row[1] for row in sorted(rows))
        return hashlib.sha1(b"tree " + str(len(content)).encode() + b"\0" + content).hexdigest()
    assert count == 5812 and tree_hash(hierarchy) == TREE
    result = {"source_commit": commit, "tree": TREE, "parents": parents,
              "commit_binding_method": "Original GitHub Git commit API; explicit verified tree traversal, no fabricated local commit",
              "original_commit_api_sha256": digest(api_bytes), "tree_leaf_count": count,
              "full_tree_reencoded_git_sha_verified": True}
    _CONTEXT[commit] = result
    return result


def source_binding(repo, commit, sources):
    env = dict(os.environ, GIT_NO_LAZY_FETCH="1")
    context = source_context(repo, commit)
    tree = context["tree"]
    parents = context["parents"]
    raw_tree = subprocess.check_output(["git", "ls-tree", "-rz", tree], cwd=repo, env=env)
    entries = {}
    for line in raw_tree.split(b"\0"):
        if not line:
            continue
        prefix, path = line.split(b"\t", 1)
        mode, kind, sha = prefix.decode().split()
        entries[path.decode()] = (mode, kind, sha)
    assert 0 < len(sources) <= 15000
    hashes = []
    selected = {}
    total = 0
    process = subprocess.Popen(["git", "cat-file", "--batch"], cwd=repo, env=env,
                               stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    try:
        for path, expected in sorted(sources.items()):
            assert path in entries, "source missing in exact commit: " + path
            mode, kind, sha = entries[path]
            assert kind == "blob" and mode in ("100644", "100755")
            process.stdin.write((sha + "\n").encode())
            process.stdin.flush()
            header = process.stdout.readline().decode().strip().split()
            assert len(header) == 3 and header[:2] == [sha, "blob"], (path, header)
            length = int(header[2])
            assert 0 <= length <= 32 * 1024 * 1024
            raw = process.stdout.read(length)
            assert len(raw) == length and process.stdout.read(1) == b"\n"
            assert git_blob(raw) == sha, "Git object bytes differ: " + path
            actual = digest(raw)
            assert actual == expected, "source SHA256 differs: " + path
            total += length
            assert total <= 512 * 1024 * 1024
            hashes.append({"path": path, "git_blob": sha, "sha256": actual, "bytes": length})
            if any(key in path for key in ("NativeSocietyNpcAegisAcquisition", "NativeSocietyGodAcquisition", "TestHunters.java")):
                selected[path] = hashes[-1]
        process.stdin.close()
        assert process.wait(timeout=30) == 0, process.stderr.read().decode()
    finally:
        if process.poll() is None:
            process.terminate()
            process.wait(timeout=10)
    encoded = (json.dumps(hashes, separators=(",", ":"), sort_keys=True) + "\n").encode()
    return {"commit": commit, "tree": tree, "parents": parents, "commit_binding": context,
            "all_declared_source_files_independently_verified": True,
            "source_files": len(hashes), "source_bytes": total,
            "ordered_actual_source_binding_sha256": digest(encoded),
            "selected_sources": selected,
            "compiled_class_bytes_independently_verified": False}


def xml_summary(path):
    raw = path.read_bytes()
    assert len(raw) <= 16 * 1024 * 1024
    assert b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper()
    root = ET.fromstring(raw)
    cases = list(root.iter("testcase"))
    bad = []
    for case in cases:
        nodes = [n for n in case if n.tag in ("failure", "error", "skipped")]
        if nodes:
            bad.append({"case": case.attrib, "nodes": [{"tag": n.tag, "attributes": n.attrib,
                                                         "text": n.text or ""} for n in nodes]})
    return {"sha256": digest(raw), "bytes": len(raw), "records": len(cases),
            "unique_class_name_pairs": len({(c.get("classname"), c.get("name")) for c in cases}),
            "failure_nodes": len(list(root.iter("failure"))), "error_nodes": len(list(root.iter("error"))),
            "skipped_nodes": len(list(root.iter("skipped"))), "bad_cases": bad,
            "nonzero_suite_counters": [{"suite": s.attrib} for s in root.iter("testsuite")
                                       if any(s.get(k, "0") != "0" for k in ("errors", "failures", "skipped", "disabled"))]}


def replay(root, original, kind, repo, commit):
    npc = kind == "npc"
    module = importlib.import_module("verify_npc_aegis_acquisition" if npc else "verify_god_acquisition")
    module_bytes = Path(module.__file__).read_bytes()
    expected_module = subprocess.check_output(["git", "cat-file", "blob", source_context(repo, commit)["tree"] + ":tools/" + Path(module.__file__).name], cwd=repo, env=dict(os.environ, GIT_NO_LAZY_FETCH="1"))
    assert module_bytes == expected_module, "strict verifier differs from tested source"
    directory = root / "reconstructed" / module.WORLD
    directory.mkdir(parents=True, exist_ok=True)
    source_name = "npc-aegis-acquisition-source.json" if npc else "god-acquisition-source.json"
    names = {"native.xml": "gametest-results.xml", "evidence.json": "npc-aegis-acquisition-evidence.json" if npc else "god-acquisition-evidence.json",
             "fresh-world.marker": "fresh-world.marker", "source-manifest.json": source_name}
    if npc:
        names.update({"native-data/npc-aegis-acquired-inventory.nbt": "npc-aegis-acquired-inventory.nbt",
                      "native-data/npc-aegis-funded-escrow.nbt": "npc-aegis-funded-escrow.nbt",
                      "native-data/npc-aegis-restored-escrow.nbt": "npc-aegis-restored-escrow.nbt",
                      "native-data/npc-aegis-restored-ledger.dat": "npc-aegis-restored-ledger.dat",
                      "native-data/huntersgates_unique_aegis.dat": "world/data/huntersgates_unique_aegis.dat"})
    else:
        names["native-data/god-acquired-inventory.nbt"] = "god-acquired-inventory.nbt"
        for ledger in module.LEDGERS:
            names["native-data/" + ledger + ".dat"] = "world/data/" + ledger + ".dat"
    missing = [name for name in names if not (original / name).is_file()]
    result = {"strict_verifier_git_blob": git_blob(module_bytes),
              "strict_verifier_bytes_equal_exact_source": True,
              "original_inputs": str(original), "missing_inputs": missing}
    if missing:
        result["status"] = "unavailable"
        return result
    for source, target in names.items():
        dest = directory / target
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(original / source, dest)
    verdict, _ = module.verify_run(directory, None)
    result.update(status="pass", unchanged_strict_replay=verdict)
    manifest = json.loads((original / "source-manifest.json").read_text())
    result["exact_git_source_binding"] = source_binding(repo, commit, manifest["source_files"])
    if (original / "result.json").is_file():
        hosted = json.loads((original / "result.json").read_text())
        result["original_hosted_result"] = hosted
        assert hosted["source_commit"] == commit
        for key, value in verdict.items():
            if key == "workspace_bytes_verified":
                assert value is False and hosted[key] is True
            else:
                assert value == hosted[key], "replay/hosted receipt differs: " + key
    return result


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--originals", type=Path, required=True)
    parser.add_argument("--git-repo", type=Path, required=True)
    parser.add_argument("--commit", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    sys.path.insert(0, str(Path(__file__).parent / "tools"))
    report = {"schema": 1, "kind": "derived_original_archive_review", "source_commit": args.commit,
              "scope": "Read-only original artifact review. No native execution or rebuilt compiled-byte claim.",
              "xml": {}, "acquisition": {}}
    for path in sorted(args.originals.rglob("*.xml")):
        report["xml"][str(path.relative_to(args.originals))] = xml_summary(path)
    for kind, directory in (("god", "god-acquisition"), ("npc", "npc-aegis-acquisition")):
        original = args.originals / directory
        if original.is_dir():
            report["acquisition"][kind] = replay(args.output.parent, original, kind, args.git_repo, args.commit)
        else:
            report["acquisition"][kind] = {"status": "unavailable", "missing_directory": directory}
    args.output.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps({"output": str(args.output), "xml_files": len(report["xml"]),
                      "xml_records": sum(x["records"] for x in report["xml"].values()),
                      "bad_nodes": sum(x[k] for x in report["xml"].values() for k in ("failure_nodes", "error_nodes", "skipped_nodes")),
                      "acquisition": {k: {"status": v["status"], "source_files": v.get("exact_git_source_binding", {}).get("source_files"),
                                           "workspace_bytes_verified": v.get("unchanged_strict_replay", {}).get("workspace_bytes_verified")}
                                      for k, v in report["acquisition"].items()}}, indent=2))


if __name__ == "__main__":
    main()
