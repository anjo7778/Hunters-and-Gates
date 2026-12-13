"""Controlled native Judgment registration and paid mastery and paid Eye across three dedicated processes."""

import argparse
import gzip
import hashlib
import json
import math
import os
from pathlib import Path
import shutil
import struct
import subprocess as sp
import uuid

from verify_native_parking_commission import read, read_nbt, tag

ROOT = Path(__file__).resolve().parents[1]
ADDON = ROOT / "addon"


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def ident(data, key):
    return str(uuid.UUID(bytes=struct.pack(">iiii", *tag(data, key, 11))))


def require(condition, message):
    if not condition:
        raise ValueError(message)


def paid(hit):
    fields = [hit[key] for key in ("paid", "mana_before", "mana_after", "loss")]
    return (
        all(type(value) in (int, float) and math.isfinite(value) for value in fields)
        and hit["paid"] == hit["mana_before"] - hit["mana_after"] > 0
        and hit["mana_after"] >= 0
        and hit["loss"] > 0
    )


def verify(dest, expected, run):
    first, reopen, eye = [read(dest / (phase + ".json")) for phase in ("first", "reopen", "eye")]
    require(
        digest(dest / "reopen-player.dat") != digest(dest / "first-player.dat"),
        "second player checkpoint is unchanged",
    )
    for phase, report in (("first", first), ("reopen", reopen), ("eye", eye)):
        require(
            report["stage"] == phase
            and report["run"] == run
            and report["source"] == expected
            and report["status"] == "passed",
            "wrong process",
        )
        require(type(report["pid"]) is int and report["pid"] > 0, "invalid process")
        require(
            report["unearned_authority_credit"] is False and report["rank"] == 1 and report["level"] == 0,
            "unexpected starter state",
        )
        if phase in ("first", "reopen"):
            require(report["concealed"] is True, "missing private output setting")
    require(len({first["pid"], reopen["pid"], eye["pid"]}) == 3, "three separate JVMs required")
    require(
        eye["owner"] == first["owner"] and eye["receipt"] == first["receipt"]
        and all(type(eye[key]) is bool for key in ("eye_join_ready", "eye_join_controls", "eye_join_learned"))
        and all(type(eye[key]) is int and 8 <= eye[key] <= eye["cast_age"]
                for key in ("eye_session_age", "eye_controls_age", "eye_learned_age"))
        and eye["cast_age"] >= 45
        and eye["repeat_blocked"] is True and eye["samples"] == 2 and eye["visible"] == 1
        and eye["age"] - eye["cast_age"] == 20 and eye["cooldown"] > 0
        and eye["mana_before"] - eye["mana_after"] == eye["paid"] > 0 and eye["mana_after"] >= 0,
        "missing paid Eye, repeat denial or useful observation",
    )
    require(reopen["restored_auto"] is True, "output controls unavailable after restart")
    require(first["pid"] != reopen["pid"], "missing restart")
    require(first["last_phase"] == "DECISION" and first["copied_control_rejected"] is True, "evaluation")
    require(paid(first), "unpaid")
    owner = first["owner"]
    # Same deterministic player identity as the dedicated Gradle launch.
    name_digest = hashlib.md5(("HG-Association-" + run).encode(), usedforsecurity=False).digest()
    require(owner == str(uuid.UUID(bytes=name_digest, version=3)), "unexpected player")
    rec = first["receipt"]
    w = tag(read_nbt(dest / "huntersgates_world_powers.dat"), "data", 10)
    require(
        ident(w, "judgment_candidate") == owner and tag(w, "shared_progression_version", 3) == 1, "policy"
    )
    holdings = [x.value for x in tag(w, "holdings", 9) if tag(x.value, "holder", 8) == "PLAYER:" + owner]
    require(
        len(holdings) == 1
        and [x.value for x in tag(holdings[0], "families", 9)] == ["sans"]
        and ident(holdings[0], "judgment_initial") == rec,
        "claim",
    )
    hist = tag(holdings[0], "judgment_history", 10)
    marks = tag(hist, "karma", 10)
    victims = [first["victim"]]
    require(reopen.get("earned_mastery") == "INTERMEDIATE" and reopen["gaster_points"] == 2, "mastery")
    require(reopen["eye_learning_allowed"] is True, "missing earned Eye learning")
    require(set(hist) == {"karma", "mastery_1"}, "unexpected early Gate or victory history")
    require(len(reopen["reopened_contacts"]) == 3, "3 new contacts")
    ages = [item["age"] for item in reopen["reopened_contacts"]]
    require(
        all(type(age) is int for age in ages) and 0 < ages[0] < ages[1] < ages[2] == reopen["age"],
        "contact order",
    )
    for contact in reopen["reopened_contacts"]:
        require(
            paid(contact),
            "new payment",
        )
        victims.append(contact["target"])
    require(
        eye["eye_victim"] != eye["eye_source"] and all(
            str(uuid.UUID(eye[key])) == eye[key] and eye[key] not in victims + [owner, rec]
            for key in ("eye_source", "eye_victim")
        ), "reused Eye subject or source"
    )
    # Verify the original Intermediate evidence independently of the last save.
    prior = tag(read_nbt(dest / "reopen-policy.dat"), "data", 10)
    original = [x.value for x in tag(prior, "holdings", 9) if tag(x.value, "holder", 8) == "PLAYER:" + owner]
    require(len(original) == 1 and ident(original[0], "judgment_initial") == rec, "reopened receipt")
    previous = tag(original[0], "judgment_history", 10)
    require(set(previous) == {"karma", "mastery_1"} and all(
        set(tag(previous, k, 10)) == set(tag(hist, k, 10))
        and all(ident(tag(previous, k, 10), v) == rec for v in tag(hist, k, 10))
        for k in ("karma", "mastery_1")
    ), "observation changed progress")
    event = tag(hist, "mastery_1", 10)
    require(len(event) == 1 and ident(event, reopen["earned_milestone"]) == rec, "witness")
    require(
        set(victims) == set(marks)
        and len(marks) == len(victims)
        and all(ident(marks, x) == rec for x in victims),
        "karma witnesses",
    )
    for phase, obj in [("first", first), ("reopen", reopen), ("eye", eye)]:
        require(obj["release_sha256"] == digest(dest / "huntersgates-release.toml"), "changed config")
        require(
            obj["learned"]
            == ["gaster_blaster", "bone_barrage", "shortcut", "sans_emergency_shortcut", "sans_soul_grip"],
            "starter kit",
        )
        if phase in ("first", "reopen"):
            require(
                all(obj[k] == first[k] for k in ["owner", "receipt", "victim", "outcome", "objective"]),
                "lost evidence",
            )
        p = read_nbt(dest / (phase + "-player.dat"), limit=8 * 1024 * 1024)
        require(ident(p, "UUID") == owner and tag(p, "playerGameType", 3) == 0, "original survival body")
        require(
            "huntersgates:monarch_stage_xp_v1"
            not in tag(tag(p, "NeoForgeData", 10), "PlayerPersisted", 10),
            "early payment",
        )
        z = tag(p, "neoforge:attachments", 10)
        s = tag(z, "sololeveling:player_variables", 10)
        require(
            tag(s, "Player", 1) == 0
            and tag(s, "Level", 6) == tag(s, "Xp", 6) == 0
            and tag(s, "HunterRank", 6) == 1
            and tag(s, "JOB", 6) == obj["job"] > 0,
            "native",
        )
        a = tag(z, "huntersgates:judgment_initial", 10)
        require(ident(a, "owner") == owner and ident(a, "receipt") == rec, "copy")
        expected_mode = "CONCEALED" if phase == "first" else "AUTOMATIC"
        require(tag(a, "mode", 8) == expected_mode, "incorrect persisted output preference")
        require(
            obj["explicit_disclosure"] is True and tag(a, "disclosed", 1) == 1
            and tag(a, "disclosed_as", 8) == "Judgment" and tag(a, "disclosed_stage", 8) == "SOUL_WARDEN",
            "missing original consent or wrong disclosed title",
        )
        data = tag(z, "huntersgates:class_advancements", 10)
        buf = tag(data, "payload", 7)
        require(hashlib.sha256(buf).hexdigest() == tag(data, "sha256", 8), "class digest")
        chk = dest / (phase + "-derived-portfolio.nbt.gz")
        with chk.open("xb") as output:
            output.write(gzip.compress(buf, mtime=0))
        family = read_nbt(chk)
        for name in ["jobs", "huntersgates:soul_warden", "families", "sans"]:
            family = tag(family, name, 10)
        if phase in ("reopen", "eye"):
            require(
                tag(family, "earned", 8) == "INTERMEDIATE"
                and "judgment_contact" in [x.value for x in tag(family, "completed", 9)],
                "earned outcome",
            )
        else:
            c = tag(tag(family, "evidence", 10), "judgment_contact", 10)
            require(
                tag(family, "earned", 8) == "BEGINNER"
                and tag(c, "outcomes", 3) == 1
                and [x.value for x in tag(c, "events", 9)] == [first["outcome"]]
                and [x.value for x in tag(c, "targets", 9)] == [victims[0]],
                "saved outcome",
            )
    result = dict(
        source=expected,
        run=run,
        processes=[first["pid"], reopen["pid"], eye["pid"]],
        paid_eye=eye["paid"],
        controlled_dedicated=True,
        natural_campaign_verified=False,
        authority_credit_verified=False,
        paid_targets=len(victims),
        mastery="INTERMEDIATE",
        sha256={p.name: digest(p) for p in sorted(dest.iterdir())},
    )
    with (dest / "evidence.json").open("x", encoding="utf8") as output:
        json.dump(result, output, indent=2)
    print(dest, digest(dest / "evidence.json"))


def check_tree(expected):
    def git(*args):
        return sp.check_output(["git", *args], cwd=ROOT, text=True).strip()

    require(
        git("rev-parse", "HEAD") == expected and not git("status", "--porcelain"),
        "Require clean matching source",
    )


def capture(path, dest):
    require(
        path.is_file() and not path.is_symlink() and not dest.exists(), "Fresh native evidence required"
    )
    shutil.copyfile(path, dest)
    require(digest(path) == digest(dest), "Evidence copy changed")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--retain-client-input", action="store_true",
                        help="Keep an independent verified copy after first exit for the CI-only Beginner client.")
    args = parser.parse_args()
    expected = args.source
    check_tree(expected)
    run = str(uuid.uuid4())
    dest = ADDON / "build" / "alpha2-association-evidence" / run
    world = ADDON / "build" / "alpha2-association" / run
    require(not world.exists(), "Dedicated world already exists")
    dest.mkdir(parents=True)
    gradle = str(ADDON / ("gradlew.bat" if os.name == "nt" else "gradlew"))
    for phase in ("first", "reopen", "eye"):
        with (dest / (phase + ".log")).open("xb") as output:
            result = sp.run(
                [
                    gradle,
                    "--no-daemon",
                    "--max-workers=2",
                    "-Palpha1Runtime=true",
                    "-PassociationRun=" + run,
                    "-PassociationPhase=" + phase,
                    "runJudgmentRegistration",
                ],
                cwd=ADDON,
                env=dict(os.environ, GITHUB_SHA=expected),
                stdout=output,
                stderr=sp.STDOUT,
            )
        require(result.returncode == 0, "Native process failed during " + phase)
        record = phase + ".json"
        capture(world / record, dest / record)
        data = read(dest / record)
        require(
            data["status"] == "passed" and data["run"] == run and data["source"] == expected,
            "Original native assertions failed during " + phase,
        )
        owner = str(uuid.UUID(data["owner"]))
        capture(world / "native-world/playerdata" / (owner + ".dat"), dest / (phase + "-player.dat"))
        capture(world / "logs/latest.log", dest / (phase + "-latest.log"))
        capture(world / "native-world/data/huntersgates_world_powers.dat", dest / (phase + "-policy.dat"))
        check_tree(expected)
        if phase == "first" and args.retain_client_input:
            # A later restart earns Intermediate. Never roll that world back to
            # prove Beginner input or edit its owner, history, controls or gear.
            import world_backup
            saved = world / "closed-beginner"
            require(shutil.disk_usage(world).free >= 4 * 1024**3, "Insufficient client copy reserve")
            manifest = world_backup.create(world / "native-world", saved)
            require(world_backup.verify(saved) == manifest, "First process backup mismatch")
            require(manifest["files"]["playerdata/" + owner + ".dat"] == world_backup.digest(dest / "first-player.dat")
                    and manifest["files"]["data/huntersgates_world_powers.dat"] == world_backup.digest(dest / "first-policy.dat"),
                    "Client input does not match this run's original player and policy")
            capture(saved / "manifest.json", dest / "closed-beginner.json")
    capture(world / "config/huntersgates-release.toml", dest / "huntersgates-release.toml")
    capture(
        world / "native-world/data/huntersgates_world_powers.dat", dest / "huntersgates_world_powers.dat"
    )
    capture(world / "alpha1-runtime-inputs.json", dest / "alpha1-runtime-inputs.json")
    verify(dest, expected, run)


if __name__ == "__main__":
    main()
