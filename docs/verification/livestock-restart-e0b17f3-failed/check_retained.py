"""Reproduce the original failed-reader diagnosis from retained bytes only.

No JVM, game process, world mutation, padding, repair or acceptance is involved.
Original Python readers and decompressed file copies exist only in a temporary
directory for this read-only check, never in an original Minecraft world.
"""
from collections import Counter
import gzip
import hashlib
import importlib
import json
import math
from pathlib import Path, PurePosixPath
import sys
import tarfile
import tempfile
import zlib

HERE = Path(__file__).resolve().parent
CUT = "retired_food_before_entity_save"


def sha(raw):
    return hashlib.sha256(raw).hexdigest()


def main():
    host = json.loads((HERE / "host-result.json").read_text())
    captured = json.loads((HERE / "captured-inputs.json").read_text())
    prepared_raw = gzip.decompress((HERE / "prepared-source.json.gz").read_bytes())
    prepared = json.loads(prepared_raw)
    assert sha(prepared_raw) == host["prepared_manifest_sha256"]
    assert host["status"] == "failed" and host["failure"] == "Invalid bounded native region size"
    assert host["case"]["fault_exit"] == 73 and host["case"]["fault_timed_out"] is False
    assert not any(key.startswith("resume_") for key in host["case"])
    for entry in captured["files"]:
        raw = (HERE / entry["retained"]).read_bytes()
        if entry["compression"] == "gzip":
            raw = gzip.decompress(raw)
        assert len(raw) == entry["original_size"] and sha(raw) == entry["original_sha256"]
    case = HERE / CUT
    fault_raw = (case / "livestock-fault-result.json").read_bytes(); fault = json.loads(fault_raw)
    assert sha(fault_raw) == host["case"]["fault_report_sha256"]
    assert fault["passed"] is False and fault["status"] == "cut_ready" and fault["graceful_shutdown"] is False
    assert fault["source_sha"] == host["source"] and fault["pid"] == host["case"]["fault_pid"]
    assert fault["cut_hashes"] == host["case"]["before_resume_hashes"]
    assert all(fault["cut_hashes"][key] == value for key, value in fault["full_checkpoint_hashes"].items()
               if key != fault["food_path"])
    for name in ("livestock-resume-result.json", "livestock-resume-stopped.json", "resume-console.log", "gametest-results.xml"):
        assert not (case / name).exists()
    with tempfile.TemporaryDirectory(prefix="retained-livestock-reader-") as temporary:
        temporary = Path(temporary)
        with tarfile.open(HERE / "original-acceptance-inputs.tar.gz") as archive:
            for entry in archive:
                path = PurePosixPath(entry.name)
                assert entry.isfile() and not path.is_absolute() and ".." not in path.parts
                raw = archive.extractfile(entry).read()
                assert sha(raw) == prepared["source_files"][entry.name]
                target = temporary / entry.name; target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(raw)
        sys.path.insert(0, str(temporary / "tools"))
        original = importlib.import_module("verify_food_livestock_restart")
        copies = temporary / "original-file-bytes"
        for name, expected in fault["cut_hashes"].items():
            retained = case / "interrupted-native-files" / name
            raw = gzip.decompress(Path(str(retained) + ".gz").read_bytes()) if name.endswith(".mca") else retained.read_bytes()
            assert sha(raw) == expected
            target = copies / name; target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(raw)
        try:
            original.verify_old_native_body(copies, fault)
        except ValueError as error:
            reader_failure = str(error)
        else:
            raise AssertionError("The original failed reader unexpectedly accepted the unchanged bytes")
        assert reader_failure == host["failure"]
        before = original.verify_food(case / "livestock-before-food.dat", fault, before=True)
        after = original.verify_food(case / "livestock-cut-food.dat", fault)
        try:
            original.verify_scheduler_only(before, after, retry=False)
        except ValueError as error:
            scheduler_failure = str(error)
        else:
            raise AssertionError("The original secondary economic comparison unexpectedly passed")
        changes = {}
        for kind in ("businesses", "citizens", "shipments", "orders"):
            counts = Counter()
            assert before[kind].keys() == after[kind].keys()
            for identity, value in before[kind].items():
                other = after[kind][identity]
                assert value.keys() == other.keys()
                counts.update(key for key in value if value[key] != other[key])
            changes[kind] = dict(sorted(counts.items()))
        raw = (copies / fault["old_entity_region"]).read_bytes()
        x, z = fault["old_chunk"]; slot = (x % 32) + (z % 32) * 32
        location = int.from_bytes(raw[4 * slot:4 * slot + 4], "big")
        sector, sectors = location >> 8, location & 255
        start = sector * 4096; length = int.from_bytes(raw[start:start + 4], "big")
        end = start + 4 + length
        assert sector >= 2 and sectors > 0 and 1 < length <= sectors * 4096 - 4 and end <= len(raw)
        assert raw[start + 4] == 2
        decoder = zlib.decompressobj()
        payload = decoder.decompress(raw[start + 5:end], 8 * 1024 * 1024 + 1)
        assert len(payload) <= 8 * 1024 * 1024 and decoder.eof and not decoder.unconsumed_tail and not decoder.unused_data
        nbt = temporary / "entity-entry.nbt"; nbt.write_bytes(gzip.compress(payload, mtime=0))
        body = original.read_nbt(nbt)
        assert original.tag(body, "Position", 11) == (x, z)
        cows = [entry.value for entry in original.tag(body, "Entities", 9)
                if original.nbt_uuid(original.tag(entry.value, "UUID", 11)) == fault["retired_uuid"]]
        assert len(cows) == 1 and original.tag(cows[0], "id", 8) == "minecraft:cow"
        position = original.tag(cows[0], "Pos", 9)
        assert len(position) == 3 and all(value.kind == 6 and math.isfinite(value.value) for value in position)
        assert [math.floor(position[0].value) // 16, math.floor(position[2].value) // 16] == fault["old_chunk"]
        tags = original.tag(cows[0], "NeoForgeData", 10)
        assert original.tag(tags, "huntersgates_food_livestock", 1) == 1
        assert original.tag(tags, "huntersgates_food_site", 8) == fault["livestock_site"]
        fixture = original.read_nbt(case / "livestock-fixture.nbt")
        result = {
            "source": host["source"], "status": "failed", "acceptance_qualified": False,
            "native_processes_observed": 1, "resume_observed": False,
            "fault_exit": 73, "fault_wall_seconds": host["case"]["fault_wall_seconds"],
            "captured_original_inputs_verified": len(captured["files"]),
            "cut_files_verified": len(fault["cut_hashes"]),
            "non_food_cut_hashes_unchanged": True, "original_reader_failure_reproduced": reader_failure,
            "old_entity_entry": {"file_bytes": len(raw), "file_final_sector_bytes": len(raw) % 4096,
                                 "offset_sector": sector, "allocated_sectors": sectors, "stored_length": length,
                                 "complete_payload_end": end, "compression": "zlib", "complete_payload_inside_file": True,
                                 "typed_original_cow_and_site_verified": True,
                                 "saved_cow_witness_exact_match": cows[0] == original.tag(fixture, "saved_cow", 10)},
            "original_secondary_scheduler_failure_reproduced": scheduler_failure,
            "before_economy_now": before["now"], "cut_economy_now": after["now"],
            "changed_economic_fields_by_owner_count": changes,
            "scope": "Read-only retained-byte diagnosis of the failed original attempt; no recovery execution or acceptance",
        }
        print(json.dumps(result, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
