"""Read an original two-raid CI archive without launching or modifying either world."""
import argparse
import gzip
import hashlib
import io
import json
from pathlib import Path
import re
import struct
import uuid
import zipfile

from run_alpha2_native_components import require, validate_report
from verify_native_parking_commission import decode_nbt, tag


CASES = ["huntersgates:alpha21_red_career", "huntersgates:alpha21_ordinary_career"]
ROOT = "build/alpha2-monarch-admission-world/"
LIMIT = 16 * 1024 * 1024
CALL = "HG_NATIVE_GATE_CAREER "
LEDGER = "HG_INDEPENDENT_GATE "


def rows(console, prefix, pattern):
    matches = [re.fullmatch(pattern, line.partition(prefix)[2])
               for line in console.splitlines() if prefix in line]
    require(console.count(prefix) == len(matches) == 2 and all(matches),
            "Expected exactly two complete " + prefix.strip() + " observations")
    return [match.groups() for match in matches]


def stored(row, key):
    words = tag(row, key, 11)
    require(len(words) == 4, "Malformed stored UUID")
    return str(uuid.UUID(bytes=struct.pack(">4i", *words)))


def verify(console, saved):
    observed = {}
    for gate, actual, expected_red, red in rows(
            console, CALL, r"gate=(\S+) observed=(\S+) rank=2 expectedRed=(true|false) red=(true|false) exact=true calls=1"):
        require(gate == actual and expected_red == red and gate not in observed,
                "Mismatch in original D-rank raid callback")
        observed[gate] = red
    require(set(observed.values()) == {"true", "false"}, "Missing ordinary or surprise Red return")
    bank = tag(saved, "independent_monarch_evidence_v1", 10)
    require(len(bank) == 2, "Unexpected encounter record count")
    identities = {str(uuid.UUID(int=0))}
    for owner, gate, red, count, registration in rows(
            console, LEDGER, r"owner=(\S+) gate=(\S+) red=(true|false) retained=([01]) registration=(\S+)"):
        for identity in (owner, gate, registration):
            require(str(uuid.UUID(identity)) == identity and identity not in identities,
                    "Repeated or invalid encounter identity")
            identities.add(identity)
        require(observed.get(gate) == red and int(count) == (red == "true"), "Wrong eligibility or retained count")
        record = tag(bank, owner + "/iron_body", 10)
        require(set(record) == {"owner", "registration", "monarch", "gates", "elites", "apex"}
                and stored(record, "owner") == owner and stored(record, "registration") == registration
                and tag(record, "monarch", 8) == "iron_body"
                and not tag(record, "elites", 10) and not tag(record, "apex", 10),
                "Wrong owner, registration or unexpected battle credit")
        gates = tag(record, "gates", 10)
        require((not gates) if red == "false" else (set(gates) == {"0"} and stored(gates, "0") == gate),
                "Stopped Gate evidence does not match the native return")


def inspect(archive, digest, exit_code):
    with archive.open("rb") as source:
        require(hashlib.file_digest(source, "sha256").hexdigest() == digest, "Wrong original artifact digest")
        source.seek(0)
        with zipfile.ZipFile(source) as z:
            def original(name):
                require(z.namelist().count(name) == 1 and 0 < z.getinfo(name).file_size <= LIMIT,
                        "Missing, duplicate or oversized evidence file")
                return z.read(name)
            console = original("gate-run.log").decode("utf-8")
            require(console.count("BUILD SUCCESSFUL in ") == 1 and "BUILD FAILED" not in console,
                    "Missing successful native build")
            validate_report(original(ROOT + "gametest-results.xml"), CASES, exit_code)
            with gzip.GzipFile(fileobj=io.BytesIO(original(
                    ROOT + "world/data/huntersgates_world_powers.dat"))) as stream:
                saved = tag(decode_nbt(stream.read(LIMIT + 1), LIMIT), "data", 10)
            verify(console, saved)
    return {"artifact_sha256": digest, "controlled_d_rank_cases": 2, "red_retained": 1,
            "ordinary_retained": 0, "reopen_verified": False, "campaign_qualified": False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--exit-code", type=int, required=True, help="Original native Gradle step exit code")
    args = parser.parse_args()
    print(json.dumps(inspect(args.archive, args.sha256, args.exit_code), sort_keys=True))
