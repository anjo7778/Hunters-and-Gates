"""Reopen the immutable Beginner snapshot in a writable, isolated CI directory."""
import os
import shutil
import uuid
from pathlib import Path

import run_sans_native_journey as native
import world_backup
from run_sans_native_journey import digest, read_json, require


def verified_input(build, source):
    (record,) = (build / "alpha2-association-evidence").glob("*/evidence.json")
    proof = read_json(record)
    run = str(uuid.UUID(proof["run"]))
    require(proof["source"] == source and run == record.parent.name and proof["paid_targets"] == 4
            and proof["mastery"] == "INTERMEDIATE" and len(proof["processes"]) == 3
            and proof["paid_eye"] > 0, "Three verified native processes required")
    dest = record.parent
    names = proof["sha256"]
    require(set(names) == {p.name for p in dest.iterdir() if p != record}
            and all(digest(dest / name) == expected for name, expected in names.items()),
            "Native evidence changed after qualification")
    first = read_json(dest / "first.json")
    owner = str(uuid.UUID(first["owner"]))
    require(first["source"] == source and first["run"] == run and first["status"] == "passed"
            and first["pid"] == proof["processes"][0], "First process identity mismatch")
    for field in ("receipt", "victim", "outcome"):
        require(str(uuid.UUID(first[field])) == first[field], "Invalid first " + field)
    original = build / "alpha2-association" / run / "closed-beginner"
    manifest = world_backup.verify(original)
    require(digest(original / "manifest.json") == names["closed-beginner.json"]
            and manifest["files"]["playerdata/" + owner + ".dat"] == world_backup.digest(dest / "first-player.dat")
            and manifest["files"]["data/huntersgates_world_powers.dat"] == world_backup.digest(dest / "first-policy.dat"),
            "Require exact first-process Beginner world and character")
    marker = dict(schema=1, source=source, owner=owner, username="HG_Sans_Disk", world_folder="world",
                  visual_variant="association", native_development="beginner", native_run=run,
                  original_native_host_sha256=digest(record), original_world_inventory_sha256=digest(original / "manifest.json"),
                  copied_files=len(manifest["files"]), association_receipt=first["receipt"],
                  victim=first["victim"], outcome=first["outcome"],
                  scope="Controlled X11 inputs on a first-exit copy. Subsequent mastery contacts use the native server cast API.")
    return original, manifest, marker


def prepare(source, client, variant):
    native.exact_source(source)
    build = Path(__file__).resolve().parents[1] / "addon/build"
    require(os.name == "posix" and os.environ.get("CI") == "true" and variant == "association"
            and client == build / "sans-ranged-client-association-ci"
            and build.resolve() == build and not client.is_symlink() and not client.exists(), "Fresh isolated CI client required")
    original, manifest, marker = verified_input(build, source)
    client.mkdir()
    saves = client / "saves"
    shutil.copytree(original, saves, symlinks=True)
    require(world_backup.verify(saves) == manifest and world_backup.verify(original) == manifest,
            "Original and copied inputs must match")
    (client / "config").mkdir()
    (client / "config/fml.toml").write_text("earlyWindowControl = false\n", encoding="utf8")
    (client / "options.txt").write_text(
        "version:3955\nonboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:4\nsimulationDistance:5\n"
        "maxFps:30\nenableVsync:false\nguiScale:2\ntutorialStep:none\nlang:en_us\n", encoding="utf8")
    native.write(client / "sans-ranged-client.marker.json", marker)
    return marker
