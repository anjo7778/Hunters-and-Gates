"""Recover exact Actions bytes; no native execution or acceptance decision."""
from pathlib import Path, PurePosixPath
import argparse
import hashlib
import json
import stat
import urllib.request
import zipfile


def identity(data):
    return {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest(),
            "computed_git_blob": hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("download", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    spec = json.loads(args.download.read_text())
    artifact = spec["artifact"]
    expected_size = artifact["size_in_bytes"]
    expected_sha = artifact["digest"].removeprefix("sha256:")
    assert type(expected_size) is int and 0 < expected_size <= 64 * 1024 * 1024
    assert len(expected_sha) == 64 and all(c in "0123456789abcdef" for c in expected_sha)
    args.output.mkdir(parents=True, exist_ok=True)
    original = args.output / "original.zip"
    if original.exists():
        data = original.read_bytes()
    else:
        # The connector supplied this direct storage URL; no credentials added.
        with urllib.request.urlopen(spec["url"], timeout=30) as response:
            data = response.read(expected_size + 1)
        assert len(data) == expected_size and hashlib.sha256(data).hexdigest() == expected_sha
        original.write_bytes(data)
    assert len(data) == expected_size and hashlib.sha256(data).hexdigest() == expected_sha
    extracted = args.output / "originals"
    extracted.mkdir(exist_ok=True)
    rows, paths, total = [], set(), 0
    with zipfile.ZipFile(original) as archive:
        members = archive.infolist()
        assert 0 < len(members) <= 4096
        for member in members:
            path = PurePosixPath(member.filename)
            assert not path.is_absolute() and ".." not in path.parts and "\\" not in member.filename
            assert str(path) not in paths and not (member.flag_bits & 1)
            paths.add(str(path))
            mode = (member.external_attr >> 16) & 0xffff
            assert not stat.S_ISLNK(mode)
            assert 0 <= member.file_size <= 64 * 1024 * 1024
            total += member.file_size
            assert total <= 512 * 1024 * 1024
            # Reading each original entry through zipfile also validates its CRC.
            with archive.open(member) as stream:
                raw = stream.read(member.file_size + 1)
            assert len(raw) == member.file_size
            target = extracted / str(path)
            assert target.resolve().is_relative_to(extracted.resolve())
            if member.is_dir():
                assert not raw
                target.mkdir(parents=True, exist_ok=True)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(raw)
            rows.append({"path": member.filename, "crc32": f"{member.CRC:08x}",
                         "compressed_bytes": member.compress_size, "is_directory": member.is_dir(), **identity(raw)})
    report = {"schema": 1, "kind": "derived_original_archive_integrity", "artifact": artifact,
              "original_zip": identity(data), "zip_size_and_sha_match_original_api": True,
              "all_member_crcs_verified": True, "members": rows, "member_count": len(rows),
              "expanded_bytes": total, "runtime_replay": False,
              "scope": "Original artifact bytes and safe extraction only; source/native acceptance is reviewed separately."}
    (args.output / "archive-manifest.json").write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps({"artifact": artifact["id"], "zip": report["original_zip"],
                      "members": len(rows), "expanded_bytes": total, "output": str(args.output)}))


if __name__ == "__main__":
    main()
