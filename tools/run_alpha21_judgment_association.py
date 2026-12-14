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
    require(first["gate_floor"]==dict(loaded_valid=True,blocked_rejected=True,unloaded_rejected=True,
                                    chunk_loaded_after=False,sentinel_y=-64),"native Gate floor guard")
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


def verify_party_return(row):
    """Additional phase only. A controlled Gate cannot certify natural progression."""
    start = row["contact_age"]
    require(row.get("opening_automatic") is False and len(row.get("opening_casts", [])) == 1,
            "One original charge with manual evasion")
    cast = row["opening_casts"][0]
    require(cast["id"] == row["commit"] and cast["actor"] == row["owner"]
            and cast["ability"] == "gaster_blaster" and cast["paid"] == row["paid"] > 0,
            "Exact original owner, action, payment and event through contact")
    require(0 < row["entry_tick"] < row["shot_tick"] <= start <= 600
            and start < row["completed_tick"] <= row["exit_tick"] < row["home_tick"] <= row["age"]-40
            and row["age"] <= start+6000 and row["returned_owner"] == row["owner"]
            and row["released"] is True and row["career_raids"] == 1
            and row["raid_clear_qualified"] is False, "Registered E clear and native return")
    unique = {uuid.UUID(row[k]) for k in ("owner","entered_instance","reservation_gate","portal","commit","damage_event")}
    require(len(unique)==6 and len(row["followup"])<=256, "Distinct portal, owner and original events")
    tick = start
    for action in row["followup"]:
        require(tick+24 <= action["age"] < row["completed_tick"]
                and action["root"] in ("bone_barrage","gaster_blaster")
                and uuid.UUID(action["target"]) not in unique, "Original follow-up cadence")
        tick = action["age"]
        if "event" in action:
            event = uuid.UUID(action["event"])
            require(event not in unique and action["cooldown"]>0
                    and action["before"]-action["after"]==action["paid"]>0, "Independent original payment")
            unique.add(event)
        else:
            require("paid" not in action and action["cooldown"]==0
                    and action["before"]==action["after"], "No free or partial follow-up")


def practice_contacts(row, victims, prior_events):
    hits = row["practice"]
    require(type(hits) is list and len(hits) == 8, "eight practice hits")
    used = set(victims) | set(prior_events) | {row["owner"], row["receipt"]}
    prior = 0
    for i, hit in enumerate(hits):
        age = hit["age"]
        require(type(age) is int and 45 <= age <= 5*240 + 2*600 + 300
                and type(hit.get("cooldown")) is int and hit["cooldown"] == 240
                and (age <= 240 if i == 0 else
                     600 < age - prior <= 660 if i in (3, 6) else 240 <= age - prior <= 300), "practice spacing")
        require(all(type(hit[k]) in (float, int) and math.isfinite(hit[k]) for k in ("before_hp", "after_hp", "loss"))
                and hit["before_hp"] > hit["after_hp"] > 0
                and math.isclose(hit["before_hp"] - hit["after_hp"], hit["loss"], abs_tol=1e-5), "live paid target")
        require(paid(hit) and hit["tier"] == ("ADVANCED" if i == 7 else "INTERMEDIATE"), "paid tier")
        for key in ("target", "event"):
            value = hit[key]
            require(value not in used and str(uuid.UUID(value)) == value, "duplicate or invalid evidence")
            used.add(value)
        prior = age
    require(prior == row["age"], "finish tick")
    return [item["target"] for item in hits], hits[-1]["event"]


def elite_strikes(row, excluded):
    target = row["elite_target"]
    seen = set(excluded)
    require(str(uuid.UUID(target)) == target and target not in seen, "original elite identity")
    seen.add(target)
    strikes = row["strikes"]
    require(2 <= len(strikes) <= 12 and row["elite_once"] is True, "one paid elite victory")
    hp, ready = 100., 1
    for shot in strikes:
        event, age, impact = shot["cast"], shot["age"], shot["impact"]
        require(str(uuid.UUID(event)) == event and event not in seen and shot["target"] == target,
                "duplicate cast or substituted target")
        seen.add(event)
        require(paid(shot) and type(age) is int and type(impact) is int and age >= ready
                and age < impact <= age + 80 and shot["cooldown"] == 240,
                "native payment, impact window or cooldown")
        require(shot["before"] == hp and 0 <= shot["after"] < hp
                and math.isclose(hp - shot["after"], shot["loss"], abs_tol=1e-5),
                "discontinuous or unpaid health loss")
        hp, ready = shot["after"], age + 240
    require(hp == 0 and impact == row["age"], "paid lethal contact required")
    return target


def carried_victory(row, previous, prior, earlier, expected, run):
    victim = previous["elite_target"]
    require(prior["source"] == expected and prior["run"] == run and prior["target"] == victim
            and prior["receipt"] == row["receipt"] == previous["receipt"]
            and previous["stage"] == "elite" and previous["status"] == "passed"
            and previous["source"] == expected and previous["run"] == run
            and previous["owner"] == row["owner"] and row["carried_elite"] == victim
            and type(previous["pid"]) is int and previous["pid"] > 0 and previous["pid"] not in earlier
            and previous["pid"] != row["pid"], "distinct fifth process with the previous victory")
    return victim


def verify_elite(dest, expected, run, phase="elite"):
    require(phase in ("elite", "elite-reopen"), "elite phase")
    baseline = read(dest / "evidence.json")
    previous = ("first", "reopen", "eye")
    pids = baseline["processes"]
    require(baseline["source"] == expected and baseline["run"] == run and baseline["mastery"] == "INTERMEDIATE"
            and type(pids) is list and len(pids) == 3 and all(type(pid) is int and pid > 0 for pid in pids)
            and len(set(pids)) == 3 and type(baseline["sha256"]) is dict
            and all(stage + ".json" in baseline["sha256"] for stage in previous)
            and all(name and name not in (".", "..") and Path(name).name == name for name in baseline["sha256"]),
            "prior Intermediate receipt mismatch")
    require(all(digest(dest / k) == v for k, v in baseline["sha256"].items()), "prior evidence changed")
    first, reopen, eye, row = [read(dest / (s + ".json")) for s in ("first", "reopen", "eye", phase)]
    owner, rec = first["owner"], first["receipt"]
    require(pids == [first["pid"], reopen["pid"], eye["pid"]], "unexpected earlier process")
    require(row["source"] == expected and row["run"] == run and row["stage"] == phase
            and row["status"] == "passed" and type(row["pid"]) is int and row["pid"] > 0
            and row["pid"] not in baseline["processes"] and row["unearned_authority_credit"] is False
            and all(row[k] == eye[k] for k in ("receipt", "owner", "job", "level", "rank", "learned", "release_sha256")),
            "fresh process with the original earned character")
    victims = [first["victim"]] + [h["target"] for h in reopen["reopened_contacts"]]
    excluded = victims + [rec, owner, first["outcome"], eye["eye_victim"], eye["eye_source"], reopen["earned_milestone"]]
    carried = []
    if phase == "elite-reopen":
        prior, old = read(dest / "elite-evidence.json"), read(dest / "elite.json")
        require({"elite.json","elite-policy.dat","elite-player.dat"} <= set(prior["sha256"])
                and all(k and Path(k).name == k and digest(dest / k) == v for k,v in prior["sha256"].items()),
                "fourth process artifacts changed")
        carried.append(carried_victory(row, old, prior, pids, expected, run))
        require(elite_strikes(old, excluded) == carried[0], "original strikes")
        excluded = excluded + carried + [shot["cast"] for shot in old["strikes"]]
    target = elite_strikes(row, excluded)
    policy = tag(read_nbt(dest / (phase + "-policy.dat")), "data", 10)
    records = [x.value for x in tag(policy, "holdings", 9) if tag(x.value, "holder", 8) == "PLAYER:" + owner]
    require(ident(policy, "judgment_candidate") == owner and tag(policy, "shared_progression_version", 3) == 1
            and len(records) == 1 and ident(records[0], "judgment_initial") == rec
            and [x.value for x in tag(records[0], "families", 9)] == ["sans"], "elite owner")
    hist = tag(records[0], "judgment_history", 10)
    groups = {"karma": victims + carried + [target], "mastery_1": [reopen["earned_milestone"]], "elite": carried + [target]}
    require(set(hist) == set(groups), "no premature Gate or apex credit")
    for key, ids in groups.items():
        entries = tag(hist, key, 10)
        require(set(entries) == set(ids) and all(ident(entries, k) == rec for k in ids), "elite binding")
    player = read_nbt(dest / (phase + "-player.dat"), limit=8 * 1024 * 1024)
    require(ident(player, "UUID") == owner and tag(player, "playerGameType", 3) == 0 and tag(player, "Health", 5) > 0
            and "huntersgates:monarch_stage_xp_v1" not in tag(tag(player, "NeoForgeData", 10), "PlayerPersisted", 10),
            "living Survival owner without stage credit")
    z = tag(player, "neoforge:attachments", 10)
    a = tag(z, "huntersgates:judgment_initial", 10)
    stats = tag(z, "sololeveling:player_variables", 10)
    require(ident(a, "owner") == owner and ident(a, "receipt") == rec and tag(stats, "Player", 1) == 0
            and tag(stats, "JOB", 6) == eye["job"], "same judgment registration")
    result = dict(source=expected, run=run, receipt=rec, target=target, strikes=len(row["strikes"]),
                  controlled_dedicated=True, natural_campaign_verified=False, authority_credit_verified=False,
                  sha256={p.name: digest(p) for p in sorted(dest.iterdir()) if p.is_file()})
    result["victories"] = carried + [target]
    result["processes"] = pids + ([old["pid"]] if carried else []) + [row["pid"]]
    with (dest / (phase + "-evidence.json")).open("x", encoding="utf8") as output:
        json.dump(result, output, indent=2)


def verify_practice(dest, expected, run):
    baseline = read(dest / "evidence.json")
    require(all(digest(dest / key) == value for key, value in baseline["sha256"].items()), "prior evidence changed")
    first, reopen, eye, row = [read(dest / (phase + ".json")) for phase in ("first", "reopen", "eye", "practice")]
    owner, rec = first["owner"], first["receipt"]
    require(row["source"] == expected and row["run"] == run and row["stage"] == "practice"
            and row["status"] == "passed" and type(row["pid"]) is int and row["pid"] > 0
            and row["pid"] not in baseline["processes"] and row["copied_control_rejected"] is True
            and row["explicit_disclosure"] is True and row["unearned_authority_credit"] is False
            and all(row[k] == eye[k] for k in ("receipt", "owner", "job", "level", "rank", "learned", "release_sha256")),
            "same owner, fourth process, original controls")
    victims = [first["victim"]] + [h["target"] for h in reopen["reopened_contacts"]]
    targets, event = practice_contacts(row, victims, [first["outcome"], reopen["earned_milestone"],
                                                      eye["eye_source"], eye["eye_victim"]])
    policy = tag(read_nbt(dest / "practice-policy.dat"), "data", 10)
    records = [x.value for x in tag(policy, "holdings", 9) if tag(x.value, "holder", 8) == "PLAYER:" + owner]
    require(ident(policy, "judgment_candidate") == owner and tag(policy, "shared_progression_version", 3) == 1
            and len(records) == 1 and ident(records[0], "judgment_initial") == rec
            and [x.value for x in tag(records[0], "families", 9)] == ["sans"], "practice owner")
    hist = tag(records[0], "judgment_history", 10)
    groups = {"karma": victims + targets, "mastery_1": [reopen["earned_milestone"]], "mastery_2": [event]}
    require(set(hist) == set(groups), "unexpected practice history")
    for key, ids in groups.items():
        entries = tag(hist, key, 10)
        require(set(entries) == set(ids) and all(ident(entries, k) == rec for k in ids), "practice binding")
    player = read_nbt(dest / "practice-player.dat", limit=8 * 1024 * 1024)
    require(ident(player, "UUID") == owner and tag(player, "playerGameType", 3) == 0
            and "huntersgates:monarch_stage_xp_v1" not in tag(tag(player, "NeoForgeData", 10), "PlayerPersisted", 10),
            "practice survival without stage reward")
    z = tag(player, "neoforge:attachments", 10)
    stats = tag(z, "sololeveling:player_variables", 10)
    a = tag(z, "huntersgates:judgment_initial", 10)
    require(tag(stats, "Player", 1) == tag(stats, "Level", 6) == tag(stats, "Xp", 6) == 0
            and tag(stats, "JOB", 6) == eye["job"] and tag(stats, "HunterRank", 6) == 1
            and ident(a, "owner") == owner and ident(a, "receipt") == rec and tag(a, "mode", 8) == "AUTOMATIC"
            and tag(a, "disclosed", 1) == 1 and tag(a, "disclosed_as", 8) == "Judgment"
            and tag(a, "disclosed_stage", 8) == "SOUL_WARDEN", "practice native state")
    portfolio = tag(z, "huntersgates:class_advancements", 10)
    payload = tag(portfolio, "payload", 7)
    require(hashlib.sha256(payload).hexdigest() == tag(portfolio, "sha256", 8), "practice class digest")
    path = dest / "practice-derived-portfolio.nbt.gz"
    with path.open("xb") as out:
        out.write(gzip.compress(payload, mtime=0))
    family = read_nbt(path)
    for key in ("jobs", "huntersgates:soul_warden", "families", "sans"):
        family = tag(family, key, 10)
    require(tag(family, "earned", 8) == "ADVANCED"
            and {x.value for x in tag(family, "completed", 9)} == {"judgment_contact", "judgment_practice"},
            "saved practice milestones")
    result = dict(source=expected, run=run, processes=baseline["processes"] + [row["pid"]],
                  controlled_dedicated=True, mastery="ADVANCED", paid_targets=12,
                  natural_campaign_verified=False, authority_credit_verified=False,
                  sha256={p.name: digest(p) for p in sorted(dest.iterdir())})
    with (dest / "practice-evidence.json").open("x", encoding="utf8") as out:
        json.dump(result, out, indent=2)


def rotation_contacts(row, used):
    hits = row["rotation"]
    require(len(hits)==9, "three separate combinations")
    used=set(used)
    last=0
    for i,hit in enumerate(hits):
        j=i%3
        tick=hit["age"]
        require(type(tick) is int and 45<=tick<=2400 and
                (i==0 or (20<tick-last<=80 if j else tick-last>600)),"combo timing")
        require(paid(hit) and hit["root"]==("gaster_blaster" if j==1 else "bone_barrage")
                and hit["tier"]==("EXPERT" if i==8 else "ADVANCED")
                and hit["capacity"]==("MASTER" if i==8 else "ADVANCED")
                and (j or hit["event"]==""),"actual paid alternating techniques")
        for key in (("cast","target","event") if j else ("cast","target")):
            value=hit[key]
            require(value not in used and str(uuid.UUID(value))==value,"distinct cast, target and event")
            used.add(value)
        last=tick
    require(last==row["age"],"exact Expert transition")
    return [h["target"] for h in hits], hits[-1]["event"]


def study_contacts(row,phase,used):
    require(phase in ("pressure","synergy"),"unknown study")
    combined = phase=="synergy"
    hits=row[phase]
    require(len(hits)==(18 if combined else 16),"all six encounters required")
    final="TRANSCENDENT" if combined else "MASTER"
    before="MASTER" if combined else "EXPERT"
    last=0
    for i,hit in enumerate(hits):
        tick=hit["age"]
        end=i==len(hits)-1
        require(type(tick) is int and 45<=tick<=4800 and
                (i==0 or (20<tick-last<=80 if i%3 else tick-last>600)),"six timed encounters")
        require(paid(hit) and hit["root"]==("gaster_blaster" if i%3==1 else "bone_barrage")
                and hit["tier"]==(final if end else before)
                and hit["capacity"]==("MONARCH" if combined or end else "MASTER"), "earned tier and capacity")
        counted=not combined or i%3!=0
        require(counted or hit["event"]=="","the synergy opener cannot grant progress")
        for k in (("target","cast","event") if counted else ("target","cast")):
            v=hit[k]
            require(v not in used and str(uuid.UUID(v))==v,"no recycled targets, casts or events")
            used.add(v)
        last=tick
    require(last==row["age"],"exact final contact")
    return [h["target"] for h in hits],hits[-1]["event"]


def verify_manifestation(row):
    proof=row["manifestation"]
    ids=[row["owner"],row["receipt"],proof["event"],proof["session"],proof["source"]]
    require(len(set(ids))==5 and all(uuid.UUID(v).int and str(uuid.UUID(v))==v for v in ids),
            "Distinct original Manifestation identities")
    require(all(type(proof[k]) is int and proof[k]>0 for k in
                ("request_tick","entry_tick","maintenance_tick","dismiss_tick","retired_tick","paid","cooldown","upkeep"))
            and 0<=proof["entry_tick"]-proof["request_tick"]<12
            and proof["maintenance_tick"]==proof["entry_tick"]+20
            and proof["maintenance_tick"]==proof["dismiss_tick"]
            and proof["retired_tick"]==proof["dismiss_tick"]+5
            and all(type(proof[k]) in (float,int) and math.isfinite(proof[k]) and proof[k]>=0 for k in ("before","after"))
            and proof["before"]-proof["after"]==proof["upkeep"],"Paid Master Manifestation and retirement")


def verify_rotation(dest,expected,run,phase="rotation"):
    previous,earned,count={"rotation":("practice","EXPERT",21),"pressure":("rotation","MASTER",37),
                           "synergy":("pressure","TRANSCENDENT",55)}[phase]
    baseline=read(dest/(previous+"-evidence.json"))
    require(all(digest(dest / k)==v for k,v in baseline["sha256"].items()),"prior practice bytes")
    first, reopen, practice, row = [read(dest/(stage+".json")) for stage in ("first","reopen","practice",phase)]
    owner, rec=first["owner"],first["receipt"]
    require(row["source"]==expected and row["run"]==run and row["stage"]==phase
            and row["status"]=="passed" and type(row["pid"]) is int and row["pid"]>0
            and row["pid"] not in baseline["processes"] and row["copied_control_rejected"] is True
            and row["unearned_authority_credit"] is False
            and all(row[k]==practice[k] for k in ("receipt","owner","job","level","rank","learned","release_sha256")),
            "same original player on new process")
    if phase=="synergy":
        require(row["manifestation_learned"] is True,"Master grants Manifestation")
        verify_manifestation(row)
    victims=[first["victim"]]+[h["target"] for h in reopen["reopened_contacts"]+practice["practice"]]
    old_events=[first["outcome"],reopen["earned_milestone"]]+[h["event"] for h in practice["practice"]]
    prior=read(dest/"rotation.json")
    targets,event=rotation_contacts(prior,victims+old_events+[owner,rec])
    used=set(victims+old_events+[owner,rec]+targets)
    used.update(h[k] for h in prior["rotation"] for k in ("cast","event") if h[k])
    completed={"judgment_contact","judgment_practice","judgment_rotation"}
    policy = tag(read_nbt(dest / (phase+"-policy.dat")), "data", 10)
    records = [x.value for x in tag(policy, "holdings", 9) if tag(x.value, "holder", 8) == "PLAYER:" + owner]
    require(ident(policy, "judgment_candidate") == owner and tag(policy, "shared_progression_version", 3) == 1
            and len(records) == 1 and ident(records[0], "judgment_initial") == rec
            and [x.value for x in tag(records[0], "families", 9)] == ["sans"], "rotation owner")
    hist = tag(records[0], "judgment_history", 10)
    groups = {"karma": victims + targets, "mastery_1": [reopen["earned_milestone"]], "mastery_2": [practice["practice"][-1]["event"]], "mastery_3": [event]}
    lessons = {"rotation":(), "pressure":("pressure",), "synergy":("pressure","synergy")}
    for number,lesson in enumerate(lessons[phase],4):
        added,final_event=study_contacts(read(dest/(lesson+".json")),lesson,used)
        groups["karma"].extend(added)
        groups["mastery_"+str(number)]=[final_event]
        completed.add("judgment_"+lesson)
    require(len(groups["karma"])==count and set(hist) == set(groups), "unexpected rotation history")
    for key, ids in groups.items():
        entries = tag(hist, key, 10)
        require(set(entries) == set(ids) and all(ident(entries, k) == rec for k in ids), "rotation binding")
    player = read_nbt(dest / (phase+"-player.dat"), limit=8 * 1024 * 1024)
    require(ident(player, "UUID") == owner and tag(player, "playerGameType", 3) == 0
            and "huntersgates:monarch_stage_xp_v1" not in tag(tag(player, "NeoForgeData", 10), "PlayerPersisted", 10),
            "rotation survival without stage reward")
    z = tag(player, "neoforge:attachments", 10)
    stats = tag(z, "sololeveling:player_variables", 10)
    a = tag(z, "huntersgates:judgment_initial", 10)
    require(tag(stats, "Player", 1) == tag(stats, "Level", 6) == tag(stats, "Xp", 6) == 0
            and tag(stats, "JOB", 6) == practice["job"] and tag(stats, "HunterRank", 6) == 1
            and ident(a, "owner") == owner and ident(a, "receipt") == rec and tag(a, "mode", 8) == "AUTOMATIC"
            and tag(a, "disclosed", 1) == 1 and tag(a, "disclosed_as", 8) == "Judgment"
            and tag(a, "disclosed_stage", 8) == "SOUL_WARDEN", "rotation native state")
    data = tag(tag(player,"NeoForgeData",10),"PlayerPersisted",10)
    bones = tag(tag(data,"huntersgates_sans_ranged_preferences",10),"bones",10)
    require(tag(bones,"pattern",8)=="barrage" and tag(bones,"color",8)=="white"
            and tag(bones,"size",8)=="standard" and tag(bones,"quantity",3)==3, "saved barrage choice")
    portfolio = tag(z, "huntersgates:class_advancements", 10)
    payload = tag(portfolio, "payload", 7)
    require(hashlib.sha256(payload).hexdigest() == tag(portfolio, "sha256", 8), "rotation class digest")
    path = dest / (phase+"-derived-portfolio.nbt.gz")
    with path.open("xb") as out:
        out.write(gzip.compress(payload, mtime=0))
    family = read_nbt(path)
    for key in ("jobs", "huntersgates:soul_warden", "families", "sans"):
        family = tag(family, key, 10)
    require(tag(family, "earned", 8) == earned
            and {x.value for x in tag(family, "completed", 9)} == completed,
            "saved rotation milestones")
    result = dict(source=expected, run=run, processes=baseline["processes"] + [row["pid"]],
                  controlled_dedicated=True, mastery=earned, paid_targets=count,
                  natural_campaign_verified=False, authority_credit_verified=False,
                  sha256={p.name: digest(p) for p in sorted(dest.iterdir())})
    with (dest / (phase+"-evidence.json")).open("x", encoding="utf8") as out:
        json.dump(result, out, indent=2)


def check_scaling(row, *, titan=False):
    require(row["controlled_stat_fixture"] is True and row["repeat_blocked"] is True
            and row["intelligence"] == 16_000_000 and row["selected_fraction"] == .25
            and row["original_amounts"] == [3280 if titan else 2624] and len(row["applied_amounts"]) == 1
            and type(row["applied_amounts"][0]) in (int, float) and math.isfinite(row["applied_amounts"][0])
            and row["applied_amounts"][0] > 0 and row["before_hp"] > row["after_hp"] >= 0
            and type(row["cooldown"]) is int and row["cooldown"] > 0
            and type(row["paid"]) in (int, float) and math.isfinite(row["paid"])
            and row["mana_before"] - row["mana_after"] == row["paid"] > 0 and row["mana_after"] >= 100
            and row["age"] - row["cast_tick"] == 52, "controlled paid native overlap")


def verify_clean_shutdown(log):
    prefix = "[Server thread/INFO] [minecraft/MinecraftServer]: "
    rows = [line.split(prefix, 1)[1] for line in log.splitlines() if prefix in line]
    expected = ["Stopping server", "Saving players", "Saving worlds",
                "Saving chunks for level 'ServerLevel[native-world]'/minecraft:overworld",
                "ThreadedAnvilChunkStorage: All dimensions are saved"]
    require(rows.count(expected[0]) == 1 and "ServerHangWatchdog" not in log
            and "[Server thread/ERROR]" not in log, "Clean single server shutdown required")
    cursor = 0
    for line in rows:
        if line == expected[cursor]:
            cursor += 1
            if cursor == len(expected):
                return
    raise ValueError("Missing original native shutdown or completed chunk flush")


def verify_paid_cycles(row):
    def cash(v):
        return type(v) in (int, float) and math.isfinite(v) and v > 0
    seen = set()
    def unique(value):
        require(str(uuid.UUID(value)) == value and value not in seen, "unique cycle identity")
        seen.add(value)
    for key in ("controller","root","owner","receipt"):
        unique(row[key])
    require(row["dismissed"] is True and row["original_amounts"] == [2624,2624]
            and len(row["applied_amounts"]) == 2 and all(map(cash,row["applied_amounts"]))
            and type(row["start_tick"]) is int and row["start_tick"] > 0
            and cash(row["paid"]) and cash(row["deploy_mana"]) and row["deploy_mana"]-row["paid"]>=100,
            "paid deployment with two native hits")
    previous = row["start_tick"]
    upkeep = previous
    funding = {row["root"]:previous}
    for debit in row["debits"]:
        unique(debit["event"])
        require(type(debit["tick"]) is int and previous<debit["tick"]<row["start_tick"]+120
                and type(debit["volley"]) is bool and all(cash(debit[k]) for k in ("before","after","paid"))
                and debit["before"]-debit["after"]==debit["paid"] and debit["after"]>=100,
                "exact original debit and retained evasion reserve")
        previous = debit["tick"]
        if debit["volley"]:
            funding[debit["event"]] = previous
        else:
            require(previous-upkeep>=20,"maintenance cadence")
            upkeep = previous
    hits = row["contacts"]
    projection,hud=row["projected"],row["deployment_hud"]
    require(len(hits)==2 and projection["target"]==hits[0]["target"]
            and row["start_tick"]<=projection["tick"]<hits[0]["tick"] and projection["damage"]==2624,
            "original forecast matches the paid initial victim")
    unique(hud["session"])
    require(row["start_tick"]<hud["tick"]<=row["stop_tick"] and hud["owner"]==row["owner"]
            and hud["firing"]=="VOLLEY" and hud["type"]=="STANDARD"
            and hud["quantity"]==hud["occupied"]==hud["limit"]==2
            and cash(hud["maximum"]) and hud["maximum"]>=row["deploy_mana"],"live owner HUD")
    require(upkeep>row["start_tick"] and len(hits)==2 and len(funding)>=2
            and [hit["funding"] for hit in hits]==list(funding)[:2],"distinct entry and first renewed exposure")
    previous = 0
    for hit in hits:
        unique(hit["target"])
        unique(hit["event"])
        require(type(hit["tick"]) is int and hit["tick"]>previous and hit["tick"]-funding[hit["funding"]]>=8
                and hit["tick"]<row["start_tick"]+120 and cash(hit["loss"]),"charged contact with actual loss")
        previous = hit["tick"]


def victory_history(world,owner,receipt):
    require(ident(world,'judgment_candidate')==owner and tag(world,'shared_progression_version',3)==1,
            "Different Judgment policy or character")
    holders=[e.value for e in tag(world,'holdings',9) if tag(e.value,'holder',8)=='PLAYER:'+owner]
    require(len(holders)==1 and ident(holders[0],'judgment_initial')==receipt
            and [x.value for x in tag(holders[0],'families',9)]==['sans'],"Wrong registration")
    return tag(holders[0],'judgment_history',10)


def check_victory(previous,current,hit):
    owner,receipt,victim=(hit[key] for key in ('owner','receipt','target'))
    require(all(str(uuid.UUID(v))==v and uuid.UUID(v).int!=0 for v in (owner,receipt,victim))
            and len({owner,receipt,victim})==3 and hit['before_hp']==100 and hit['after_hp']==0,
            "Original full-health elite must die")
    require('elite' not in previous and 'apex' not in previous and 'gates' not in previous
            and set(current)==set(previous)|{'elite'},"One new elite and no other new outcomes")
    for group in previous:
        before,after=tag(previous,group,10),tag(current,group,10)
        require(set(before)==set(after) and victim not in before
                and all(ident(before,k)==ident(after,k)==receipt for k in before),
                "Earlier Judgment history or receipt changed")
    elite=tag(current,'elite',10)
    require(set(elite)=={victim} and ident(elite,victim)==receipt,"Victory missing, copied, or duplicated")


def check_reopened_victories(previous,current,hit,contacts):
    """The fifth process earns two *additional* kills after loading the first."""
    victim,receipt=hit['target'],hit['receipt']
    targets={c['target'] for c in contacts}
    require(len(contacts)==len(targets)==2 and all(c['loss']==100 for c in contacts)
            and all(uuid.UUID(v).int and str(uuid.UUID(v))==v for v in targets)
            and targets.isdisjoint({victim,hit['owner'],receipt}), "Two fresh 100 HP victims required")
    require(set(previous)==set(current) and 'elite' in previous
            and set(tag(previous,'elite',10))=={victim}
            and ident(tag(previous,'elite',10),victim)==receipt,"Missing original victory")
    for group in previous:
        before,after=tag(previous,group,10),tag(current,group,10)
        require(targets.isdisjoint(before)
                and set(after)==set(before).union(targets if group=='elite' else ())
                and all(ident(before,k)==receipt for k in before)
                and all(ident(after,k)==receipt for k in after),
                "Expected only the two new paid victories and all prior receipt-bound evidence")


def verify_scaled_victory(dest,prior,phase,hit):
    def saved(name):
        world=tag(read_nbt(dest/(name+'-policy.dat')),'data',10)
        return victory_history(world,hit['owner'],hit['receipt'])
    check_victory(saved(prior),saved(phase),hit)


def verify_titan(dest, expected, run):
    baseline = read(dest / "practice-evidence.json")
    require(baseline["source"] == expected and baseline["run"] == run and baseline["mastery"] == "ADVANCED"
            and len(set(baseline["processes"])) == 4
            and all(digest(dest / k) == v for k,v in baseline["sha256"].items()), "prior Advanced world changed")
    original = read(dest / "practice.json")
    row = read(dest / "titan.json")
    require(row["status"] == "passed" and row["stage"] == "titan" and row["source"] == expected
            and row["run"] == run and type(row["pid"]) is int and row["pid"] > 0 and row["pid"] not in baseline["processes"]
            and all(row[k] == original[k] for k in ("receipt","owner","release_sha256")), "fifth Titan process")
    check_scaling(row, titan=True)
    verify_scaled_victory(dest,'practice','titan',row)
    player = read_nbt(dest / "titan-player.dat", limit=8 * 1024 * 1024)
    z = tag(player, "neoforge:attachments", 10)
    require(ident(player, "UUID") == row["owner"] and tag(player, "playerGameType", 3) == 0
            and tag(tag(z, "sololeveling:player_variables", 10), "Intelligence", 6) == 16_000_000
            and ident(tag(z, "huntersgates:judgment_initial", 10), "receipt") == row["receipt"], "Titan owner and stats")
    data = tag(tag(player, "NeoForgeData", 10), "PlayerPersisted", 10)
    g = tag(tag(data, "huntersgates_sans_ranged_preferences", 10), "gaster", 10)
    require(tag(g,"output",6) == .25 and tag(g,"quantity",3) == 1 and tag(g,"type",8) == "titan"
            and tag(g,"firing",8) == "volley", "saved Titan output")
    with (dest / "titan-evidence.json").open("x", encoding="utf8") as out:
        json.dump(dict(source=expected, run=run, processes=baseline["processes"]+[row["pid"]],
                       controlled_stat_fixture=True, natural_campaign_verified=False,
                       sha256={p.name: digest(p) for p in sorted(dest.iterdir())}),out,indent=2)


def verify_scaling(dest, expected, run):
    original = read(dest / "evidence.json")
    require(all(digest(dest / k) == v for k,v in original["sha256"].items()), "original checks changed")
    first = read(dest / "first.json")
    processes = list(original["processes"])
    for phase in ("scaling", "scaled-reopen"):
        row = read(dest / (phase+".json"))
        require(row["status"] == "passed" and row["stage"] == phase and row["source"] == expected
                and row["run"] == run and type(row["pid"]) is int and row["pid"] > 0 and row["pid"] not in processes
                and row["controlled_stat_fixture"] is True and row["intelligence"] == 16_000_000
                and row["selected_fraction"] == .25
                and all(row[k] == first[k] for k in ("receipt", "owner", "release_sha256")), "scaling owner and processes")
        processes.append(row["pid"])
        if phase == "scaling":
            check_scaling(row)
            verify_scaled_victory(dest,'eye',phase,row)
        else:
            verify_paid_cycles(row)
            prior=read(dest/'scaling.json')
            def history(stage):
                world=tag(read_nbt(dest/(stage+'-policy.dat')),'data',10)
                return victory_history(world,row['owner'],row['receipt'])
            check_reopened_victories(history('scaling'),history(phase),prior,row['contacts'])
        player = read_nbt(dest / (phase+"-player.dat"), limit=8 * 1024 * 1024)
        require(ident(player, "UUID") == first["owner"] and tag(player, "playerGameType", 3) == 0, "scaling player")
        z = tag(player, "neoforge:attachments", 10)
        require(tag(tag(z, "sololeveling:player_variables", 10), "Intelligence", 6) == 16_000_000
                and ident(tag(z, "huntersgates:judgment_initial", 10), "receipt") == first["receipt"], "scaling stat")
        data = tag(tag(player, "NeoForgeData", 10), "PlayerPersisted", 10)
        g = tag(tag(data, "huntersgates_sans_ranged_preferences", 10), "gaster", 10)
        require(tag(g,"output",6) == .25 and tag(g,"quantity",3) == 2 and tag(g,"type",8) == "standard"
                and tag(g,"firing",8) == "volley", "saved selected output")
    with (dest / "scaling-evidence.json").open("x", encoding="utf8") as out:
        json.dump(dict(source=expected, run=run, processes=processes, controlled_stat_fixture=True,
                       natural_campaign_verified=False, sha256={p.name: digest(p) for p in sorted(dest.iterdir())}),
                  out, indent=2)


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
    parser.add_argument("--elite", action="store_true", help="Two intact hostiles across fourth and fifth launches without statistical grants.")
    parser.add_argument("--practice", action="store_true", help="After the original three checks, earn Advanced in another process.")
    parser.add_argument("--mastery", action="store_true", help="Seven native processes through Transcendent mastery, without Authority.")
    parser.add_argument("--rotation", action="store_true", help="Earn Expert following the stopped practice world.")
    parser.add_argument("--titan", action="store_true", help="Controlled Titan output only after earning Advanced.")
    parser.add_argument("--scaling", action="store_true",
                        help="Controlled high-stat fixture after the original three dedicated checks, never a campaign.")
    parser.add_argument("--party", action="store_true", help="Observe a fourth-process native public team entry after the logout proof.")
    args = parser.parse_args()
    require(not args.party or not (args.elite or args.mastery or args.scaling or args.rotation or args.practice
            or args.titan or args.retain_client_input), "Run the public team separately")
    require(not args.elite or not (args.mastery or args.scaling or args.rotation or args.practice or args.titan or args.retain_client_input),
            "Run elite credit independently")
    require(not args.mastery or not (args.scaling or args.rotation or args.practice or args.titan or args.retain_client_input),
            "Run earned mastery independently")
    require(not args.titan or not (args.scaling or args.rotation or args.practice or args.retain_client_input),
            "Keep Titan stats out of progression and Standard replay")
    require(not args.scaling or not (args.rotation or args.practice or args.retain_client_input), "Keep controlled stats isolated")
    expected = args.source
    check_tree(expected)
    run = str(uuid.uuid4())
    dest = ADDON / "build" / "alpha2-association-evidence" / run
    world = ADDON / "build" / "alpha2-association" / run
    require(not world.exists(), "Dedicated world already exists")
    dest.mkdir(parents=True)
    gradle = str(ADDON / ("gradlew.bat" if os.name == "nt" else "gradlew"))
    phases = ("first", "reopen", "eye") + (("practice","rotation") if args.rotation else ("practice",) if args.practice else ())
    if args.party:
        phases += ("party",)
    if args.elite:
        phases += ("elite","elite-reopen")
    if args.mastery:
        phases += ("practice","rotation","pressure","synergy")
    if args.titan:
        phases += ("practice", "titan")
    if args.scaling:
        phases += ("scaling", "scaled-reopen")
    for phase in phases:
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
        verify_clean_shutdown((dest / (phase + ".log")).read_text(encoding="utf8", errors="replace"))
        require(not any((world / "crash-reports").glob("crash-*.txt")), "Server crash during " + phase)
        record = phase + ".json"
        capture(world / record, dest / record)
        data = read(dest / record)
        require(
            data["status"] == "passed" and data["run"] == run and data["source"] == expected,
            "Original native assertions failed during " + phase,
        )
        if phase not in ("scaling", "scaled-reopen", "titan"):
            require(data.get("second_job_denied") is True and data.get("second_job_admitted") is False
                    and data.get("second_job_attempt") == "null", "Missing native second Job refusal during " + phase)
        owner = str(uuid.UUID(data["owner"]))
        capture(world / "native-world/playerdata" / (owner + ".dat"), dest / (phase + "-player.dat"))
        if phase == "party" and os.environ.get("HG_ALPHA21_PARTY_RETURN") == "1":
            capture(world / "native-world/data/hunter_society.dat", dest / "party-society.dat")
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
        if phase == "eye":
            capture(world / "config/huntersgates-release.toml", dest / "huntersgates-release.toml")
            capture(
                world / "native-world/data/huntersgates_world_powers.dat", dest / "huntersgates_world_powers.dat"
            )
            capture(world / "alpha1-runtime-inputs.json", dest / "alpha1-runtime-inputs.json")
            verify(dest, expected, run)
        elif phase == "party":
            prior = [read(dest / (stage + ".json")) for stage in ("first","reopen","eye")]
            require(all(row["owner"] == owner and row["receipt"] == data["receipt"]
                    and row["release_sha256"] == data["release_sha256"] and row["license_cycle"] == data["license_cycle"]
                    and row["license_country"] == data["license_country"] and row["license_rank"] == data["license_rank"] == "E"
                    for row in prior) and len({row["pid"] for row in prior+[data]}) == 4,
                    "One licensed owner in four separate native processes")
            selected = set(data["finder_selected"])
            actors = data["deployed"]
            require(prior[1]["released_at_logout"] is True and data["finder_empty_on_login"] is True
                    and len(selected) == len(data["finder_reserved"]) >= 2
                    and selected == set(data["finder_reserved"]) == set(actors)
                    and owner not in selected and len({uuid.UUID(k) for k in actors.values()}) == len(selected)
                    and data["finder_direction"] == "S" and 18 <= data["approach_steps"] <= 32
                    and 0 < data["gate_distance"] <= 4 and data["confirmed"] is True
                    and 0 < data["deployment_ticks"] <= 480 and data["physical_rooms"] > 0
                    and uuid.UUID(data["entered_instance"]) != uuid.UUID(data["reservation_gate"])
                    and data["raid_clear_qualified"] is False, "Physical party arrival after independent travel")
            if os.environ.get("HG_ALPHA21_PARTY_CONTACT") == "1":
                extended = os.environ.get("HG_ALPHA21_PARTY_RETURN") == "1"
                contact_age = data["contact_age"] if extended else data["age"]
                require(0 < data["entry_tick"] < data["shot_tick"] <= contact_age <= 600
                        and 0 <= contact_age - data["shot_tick"] == data["hit_delay"] <= 60
                        and data["loss"] > 0 and data["paid"] > 0
                        and data["target"] in data["originals"] and data["aimed"] in data["originals"]
                        and not set(data["originals"]).intersection([owner,*actors,*actors.values()])
                        and uuid.UUID(data["commit"]) != uuid.UUID(data["damage_event"]),
                        "Independent native encounter contact by the paid original actor")
                if extended:
                    verify_party_return(data)
        elif phase in ("elite","elite-reopen"):
            verify_elite(dest,expected,run,phase)
        elif phase == "practice":
            verify_practice(dest, expected, run)
        elif phase in ("rotation","pressure","synergy"):
            verify_rotation(dest,expected,run,phase)
        elif phase == "titan":
            verify_titan(dest, expected, run)
        elif phase == "scaled-reopen":
            verify_scaling(dest, expected, run)


if __name__ == "__main__":
    main()
