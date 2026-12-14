"""Cross-check one stopped native ordered trial. No world writes or campaign approval."""
import argparse
import gzip
import hashlib
import io
import json
import math
from pathlib import Path
import uuid
import xml.etree.ElementTree as ET
import zipfile

from run_alpha2_native_components import require
from verify_alpha21_gate_returns import stored
from verify_native_parking_commission import decode_nbt, tag

CASE = "actualnativecompletebeyondanddivinerequirepaidoriginalroomsandreturns"
AMOUNTS = {"PARTIAL": 4928, "COMPLETE": 13312, "DIVINE": 29952}
LIMIT = 64 * 1024 * 1024


def bank(row, stats):
    def triple(suffix):
        level, xp, points = [row[k + suffix] for k in ("level", "xp", "points")]
        require(all(type(x) in (int, float) and math.isfinite(x) and x >= 0 for x in (level, xp, points))
                and int(level) == level and 150 <= level < 2**31 - 1 and int(points) == points
                and xp < 16 * level + 8, "Unsettled bank")
        return int(level), xp, int(points)

    old, balance, old_points = triple("_before")
    level, xp, points = triple("")
    require(type(row["elapsed"]) is int and 205 <= row["elapsed"] <= 240
            and row["reward"] == AMOUNTS["DIVINE"] and level >= old
            and points - old_points == 3 * (level - old)
            and abs(xp + 8 * (level**2 - old**2) - balance - row["reward"]) < 1e-7,
            "Native XP or skill points do not conserve one Divine payment")
    require([tag(stats, k, 6) for k in ("Level", "Xp", "SkillPoints", "HunterRank")]
            == [level, xp, points, 3], "Stopped player differs from the settled C licence holder")
    return {"level_before": old, "level": level, "xp": xp, "points": points, "points_before": old_points}


def check(result, payment, player, ledger):
    owner = stored(player, "UUID")
    require(owner == result["owner"] == payment["owner"] and result["earned_first_job_campaign"] is False
            and result["actual_native_development"] == "DIVINE" and result["original_paid_defeats"] == 13
            and result["original_rooms"] == 4 and result["matching_independent_native_checkpoints"] is True
            and result["observed_player_receipts"] > 0 and result["observed_native_mana"] > 0,
            "Wrong owner or unsupported campaign observations")
    stats = tag(tag(player, "neoforge:attachments", 10), "sololeveling:player_variables", 10)
    output = bank(payment, stats)
    persisted = tag(tag(player, "NeoForgeData", 10), "PlayerPersisted", 10)

    def owned(name):
        row = tag(persisted, "huntersgates:" + name, 10)
        require(tag(row, "schema", 3) == 1 and stored(row, "owner") == owner, "Foreign claim")
        return row

    def rows(name, count):
        entries = tag(ledger, name, 9)
        require(all(v.kind == 10 for v in entries), "Non-compound trial record")
        matches = [v.value for v in entries if stored(v.value, "owner") == owner]
        require(len(matches) == count and all(tag(v, "schema", 3) == 1 for v in matches),
                "Missing, duplicate or unexpected owner records")
        return matches

    used = {owner, str(uuid.UUID(int=0))}

    def pair(attempt, receipt):
        require(len(used | {attempt, receipt}) == len(used) + 2, "Repeated attempt or receipt")
        used.update((attempt, receipt))
        return attempt, receipt

    def returned(row, expected, state):
        proof = tag(row, "returned", 10)
        require(stored(row, "attempt") == stored(proof, "attempt") == expected
                and stored(proof, "actor") == owner and tag(row, "state", 8) == state, "Mismatched return")
        return pair(expected, stored(proof, "receipt"))

    first, = rows("last_judgments", 1)
    partial = returned(first, result["last_judgment_attempt"], "RETURNED")
    last = owned("last_judgment_return")
    require((stored(last, "attempt"), stored(last, "receipt")) == partial, "Partial checkpoint differs")
    world, = rows("judgment_completions", 1)
    saved = owned("judgment_completion")
    complete = pair(stored(world, "identity"), stored(tag(world, "completion", 10), "receipt"))
    require(complete == (stored(saved, "portfolio"), stored(saved, "receipt"))
            and complete[0] == result["completion"]
            and partial == (stored(world, "parent_attempt"), stored(world, "parent_return"))
            == (stored(saved, "parent"), stored(saved, "parent_return")), "Lost Complete parent")
    higher = rows("judgment_ascensions", 4)
    attempts = {stored(v, "attempt"): v for v in higher}
    require(len(attempts) == 4 and all((stored(v, "completion_identity"), stored(v, "completion_receipt"))
            == complete for v in higher), "Ascension parent or attempt differs")
    native = owned("judgment_ascension_returns")
    require(set(native) == {"owner", "schema", "beyond", "divine"}, "Unexpected player return")
    earned = {}
    for key in ("abandoned", "unpaid_fatal_failed", "beyond", "divine"):
        identity = result[key + "_attempt"]
        require(identity in attempts, "Missing original attempt")
        row = attempts[identity]
        require(tag(row, "kind", 8) == ("DIVINE" if key == "divine" else "BEYOND_SOVEREIGN"), "Wrong trial")
        if key not in ("beyond", "divine"):
            returned(row, identity, "FAILED_RETURNED")
            continue
        record = tag(native, key, 10)
        earned[key] = returned(row, identity, "RETURNED")
        require(earned[key] == (stored(record, "attempt"), stored(record, "receipt")), "Player/world return mismatch")
        sizes = [8, 3, 1] if key == "beyond" else [1]
        rooms = tag(row, "rooms", 9)
        require(len(rooms) == len(sizes), "Wrong room count")
        for index, (room, count) in enumerate(zip(rooms, sizes)):
            require(room.kind == 10 and tag(room.value, "room", 3) == index, "Wrong room order")
            roster, defeats = (tag(room.value, field, 9) for field in ("roster", "defeated"))
            require(len(roster) == len(defeats) == count and all(v.kind == 10 for v in [*roster, *defeats]),
                    "Incomplete roster")
            live = {stored(v.value, "body") for v in roster}
            require(len(live) == count and not used.intersection(live), "Duplicate enemy")
            used.update(live)
            for victim in defeats:
                death = victim.value
                fatal = tag(death, "fatal", 10)
                target = stored(death, "body")
                damage = tag(fatal, "damage", 6)
                require(target in live and stored(fatal, "target") == target and math.isfinite(damage)
                        and damage > 0 and tag(fatal, "mana", 3) > 0 and tag(fatal, "ability", 8)
                        and 0 <= tag(fatal, "at", 4) == tag(death, "died_at", 4) < tag(death, "confirmed_at", 4),
                        "Missing paid defeat")
                pair(stored(death, "death_event"), stored(fatal, "event"))
                live.remove(target)
    row = attempts[result["divine_attempt"]]
    require(earned["beyond"] == (stored(row, "beyond_attempt"), stored(row, "beyond_return"))
            and payment["attempt"] == earned["divine"][0], "Broken Divine parent or payment")
    stages = tag(persisted, "huntersgates:monarch_stage_xp_v1", 10)
    require(set(stages) == {"judgment/" + k for k in AMOUNTS}, "Unexpected payment or missing stage")
    for name, proof in (("PARTIAL", partial), ("COMPLETE", complete), ("DIVINE", earned["divine"])):
        marker = tag(stages, "judgment/" + name, 10)
        require(set(marker) == {"schema", "owner", "attempt", "receipt", "xp"}
                and stored(marker, "owner") == owner and tag(marker, "schema", 3) == 1
                and tag(marker, "xp", 3) == AMOUNTS[name]
                and (stored(marker, "attempt"), stored(marker, "receipt")) == proof, "Wrong stage marker")
    return dict(output, stage_markers=AMOUNTS, failed_returns=2, beyond_reward=0, original_defeats=13,
                campaign_qualified=False, native_reopen_verified=False)


def verify(archive, digest):
    with archive.open("rb") as source:
        require(hashlib.file_digest(source, "sha256").hexdigest() == digest, "Wrong artifact")
        source.seek(0)
        with zipfile.ZipFile(source) as z:
            def read(name):
                require(z.namelist().count(name) == 1 and 0 < z.getinfo(name).file_size <= LIMIT,
                        "Missing, repeated or oversized evidence")
                return z.read(name)

            def nbt(path):
                with gzip.GzipFile(fileobj=io.BytesIO(read(root + "world/" + path))) as stream:
                    return decode_nbt(stream.read(LIMIT + 1), LIMIT, False)

            xml, = [n for n in z.namelist() if n.endswith("/gametest-results.xml")]
            root = xml.removesuffix("gametest-results.xml")
            log = ("prebuild-spawn-readiness.log" if root == "build/alpha2-last-judgment-world/"
                   else root.removesuffix("runtime/") + "console.original.log")
            cases = [c for c in ET.fromstring(read(xml)).iter("testcase") if c.get("name") == CASE]
            require(len(cases) == 1 and not len(cases[0]), "Original ordered case failed or absent")
            console = read(log).decode("utf-8")

            def event(label):
                prefix = "HG_LAST_JUDGMENT_" + label + " "
                require(console.count(prefix) == 1, "Repeated or absent observation")
                line, = [line for line in console.splitlines() if line.startswith(prefix)]
                return json.loads(line[len(prefix):])

            result = event("ASCENSION_RESULT")
            owner = str(uuid.UUID(result["owner"]))
            ledger = tag(tag(nbt("data/huntersgates_world_powers.dat"), "data", 10), "authority_v1", 10)
            return dict(check(result, event("DIVINE_BANK"), nbt("playerdata/" + owner + ".dat"), ledger),
                        artifact_sha256=digest, scope="ordered native case only")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("--sha256", required=True)
    args = parser.parse_args()
    print(json.dumps(verify(args.archive, args.sha256), sort_keys=True))
