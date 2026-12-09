"""Recount retained original JUnit XML and verify captured build bytes; no JVM."""
import gzip
import hashlib
import json
from pathlib import Path, PurePosixPath
import tarfile
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent


def main():
    summary = json.loads((HERE / "summary.json").read_text())
    captured = json.loads((HERE / "captured-inputs.json").read_text())
    for row in captured["files"]:
        raw = (HERE / row["retained"]).read_bytes()
        if row["compression"] == "gzip":
            raw = gzip.decompress(raw)
        assert len(raw) == row["original_size"] and hashlib.sha256(raw).hexdigest() == row["original_sha256"]
    counts = {"suites": 0, "tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    names = set()
    with tarfile.open(HERE / "junit-reports.tar.gz") as archive:
        for entry in archive:
            path = PurePosixPath(entry.name)
            assert entry.isfile() and not path.is_absolute() and ".." not in path.parts and entry.name.endswith(".xml")
            assert entry.name not in names; names.add(entry.name)
            raw = archive.extractfile(entry).read()
            assert b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper()
            suite = ET.fromstring(raw); cases = list(suite.iter("testcase"))
            assert suite.tag == "testsuite" and int(suite.get("tests")) == len(cases)
            counts["suites"] += 1; counts["tests"] += len(cases)
            for field, element in (("failures", "failure"), ("errors", "error"), ("skipped", "skipped")):
                observed = len(list(suite.iter(element)))
                assert int(suite.get(field, "0")) == observed
                counts[field] += observed
    assert counts == {"suites": 341, "tests": 1712, "failures": 0, "errors": 0, "skipped": 0}
    assert summary["suite_count"] == counts["suites"] and summary["case_count"] == counts["tests"]
    assert summary["exit_code"] == 0 and summary["clean_after"] is True
    for field in ("failures", "errors", "skipped"):
        assert summary[field] == counts[field]
    source = json.loads(gzip.decompress((HERE / "source-manifest.json.gz").read_bytes()))
    addon = json.loads(gzip.decompress((HERE / "addon-archive-manifest.json.gz").read_bytes()))
    assert source["source_revision"] == addon["source"] == summary["source_revision"]
    assert addon["archive_sha256"] == summary["addon_archive"]["sha256"]
    assert addon["archive_size"] == summary["addon_archive"]["size"]
    assert addon["entry_count"] == len(addon["entries"])
    assert addon["class_entries"] == sum(row["path"].endswith(".class") for row in addon["entries"])
    print(json.dumps({"source": summary["source_revision"], "ordinary_build_passed": True,
                      "native_restart_acceptance": False, "junit": counts,
                      "captured_original_inputs_verified": len(captured["files"]),
                      "source_manifest_files": len(source["files"]), "runtime_manifest_artifacts": len(source["runtime_mods"]),
                      "addon_sha256": addon["archive_sha256"], "addon_entries": addon["entry_count"],
                      "addon_class_entries": addon["class_entries"]}, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
