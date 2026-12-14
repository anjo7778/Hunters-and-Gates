"""Local national test bookkeeping. Never dispatches or executes a planned test.

Use one operator-owned local database for the entire comparison. See NATIONAL_QUEUE.md.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import sys

if __package__:
    from . import national_selector as selector
else:
    import national_selector as selector

require = selector.require
exact = selector.exact
# Four historical Linux controls, four Linux pilot plan/profile pairs, one private city.
MAX_JOBS = 9
MAX_EVENTS = MAX_JOBS * 4  # enqueue, claim, optional loss, terminal receipt
MAX_BYTES = 65536
POLICY = "national-control-v1"


def encode(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), allow_nan=False)


def digest(value):
    return hashlib.sha256(encode(value).encode("ascii")).hexdigest()


def add_batch(jobs, request):
    plan = selector.schedule(request)
    prior = []
    for wave in plan["serial_waves"]:
        added = []
        for host, job in wave["independent_jobs"].items():
            # Ignore request ID, case ordering and resource snapshots for duplicate detection.
            key = digest([host, job["project"], job["profile"], job["country_plan"]])
            require(key not in jobs, "already recorded, including lost or archived work")
            require(len(jobs) < MAX_JOBS, "queue full")
            jobs[key] = dict(id=key, host=host, project=job["project"], profile=job["profile"],
                             country_plan=job["country_plan"], batch=plan["request_sha256"],
                             after=list(prior), state="queued")
            added.append(key)
        prior.extend(added)


def apply(jobs, action, data):
    if action == "enqueue":
        add_batch(jobs, data)
        return
    require(type(data) is dict and type(data.get("id")) is str and data["id"] in jobs, "unknown entry")
    job = jobs[data["id"]]
    host, state = job["host"], job["state"]
    if action == "claim":
        exact(data, "id preflight")
        require(state == "queued", "already claimed or terminal")
        if host == "windows":
            selector.windows_control(data["preflight"])
        else:
            require(data["preflight"] == "idle", "Linux slot busy or unknown")
        require(all(jobs[k]["state"] == "archived" for k in job["after"]), "earlier wave unarchived")
        # One active entry per runner, first queued first. Lost reservations never time out.
        entries = [j for j in jobs.values() if j["host"] == host and j["state"] != "archived"]
        require(entries[0] is job, "runner occupied or earlier request pending")
        job["state"] = "claimed"
    elif action == "lost":
        exact(data, "id")
        require(state == "claimed", "cannot lose this entry")
        job["state"] = "lost"
    elif action == "finish":
        exact(data, "id stopped outcome evidence_sha256")
        require(state in ("claimed", "lost") and data["stopped"] is True, "confirm full exit first")
        require(data["outcome"] in ("passed", "failed", "abandoned"), "unknown operator outcome")
        proof = data["evidence_sha256"]
        require(type(proof) is str and re.fullmatch("[0-9a-f]{64}", proof) and proof != "0" * 64,
                "archive digest required")
        job.update(state="archived", outcome=data["outcome"], evidence_sha256=proof)
    else:
        raise selector.Denied("unsupported queue operation")


def load(db):
    row = db.execute("SELECT payload, revision FROM national_queue WHERE id=1").fetchone()
    require(row and type(row[0]) is str and len(row[0]) <= MAX_BYTES, "invalid queue")
    contents = json.loads(row[0], object_pairs_hook=selector.unique)
    exact(contents, "policy instance events")
    require(contents["policy"] == POLICY and type(contents["instance"]) is str and
            re.fullmatch("[0-9a-f]{32}", contents["instance"]), "unexpected policy or instance")
    require(digest(contents) == row[1] and encode(contents) == row[0], "queue receipt mismatch")
    require(type(contents["events"]) is list and len(contents["events"]) <= MAX_EVENTS, "invalid log")
    jobs = {}
    for event in contents["events"]:
        exact(event, "action data")
        apply(jobs, event["action"], event["data"])
    return contents, jobs


def operate(path, action, payload=None):
    """Atomically compare the reviewed queue revision, validate and append one transition."""
    path = Path(path).absolute()
    require(not path.is_symlink(), "use a private local queue file")
    if action == "init":
        require(payload is None, "init takes no input")
        # Exclusive creation. An interrupted empty file is never silently reinitialized.
        os.close(os.open(path, os.O_EXCL | os.O_CREAT | os.O_WRONLY, 0o600))
    require(path.is_file() and path.stat().st_size <= 4 * MAX_BYTES, "absent or oversized queue")
    db = sqlite3.connect(path.as_uri() + "?mode=rw", uri=True, timeout=2, isolation_level=None)
    try:
        db.execute("PRAGMA trusted_schema=OFF")
        db.execute("PRAGMA synchronous=FULL")
        db.execute("BEGIN IMMEDIATE")
        if action == "init":
            db.execute("CREATE TABLE national_queue(id INTEGER PRIMARY KEY CHECK(id=1),"
                       "payload TEXT NOT NULL, revision TEXT NOT NULL)")
            contents = dict(policy=POLICY, instance=os.urandom(16).hex(), events=[])
            db.execute("INSERT INTO national_queue VALUES(1,?,?)", (encode(contents), digest(contents)))
        contents, jobs = load(db)
        if action == "status":
            require(payload is None, "status takes no input")
        elif action != "init":
            exact(payload, "revision data")
            require(payload["revision"] == digest(contents), "stale queue revision, inspect status")
            require(len(contents["events"]) < MAX_EVENTS, "event limit reached")
            apply(jobs, action, payload["data"])
            contents["events"].append(dict(action=action, data=payload["data"]))
            require(len(encode(contents)) <= MAX_BYTES, "journal too large")
            db.execute("UPDATE national_queue SET payload=?, revision=? WHERE id=1",
                       (encode(contents), digest(contents)))
        db.commit()
        return dict(revision=digest(contents), instance=contents["instance"], policy=POLICY,
                    event_count=len(contents["events"]), entries=list(jobs.values()),
                    local_only=True, dispatched=False)
    finally:
        db.close()  # Rolls back pending writes, including interruptions before commit.


def main():
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument("database", type=Path)
    parser.add_argument("action", choices=("init", "status", "enqueue", "claim", "lost", "finish"))
    args = parser.parse_args()
    try:
        body = None if args.action in ("init", "status") else selector.parse(
            sys.stdin.buffer.read(selector.LIMIT + 1))
        result = operate(args.database, args.action, body)
    except selector.Denied as exc:
        result = dict(rejected=str(exc), dispatched=False)
    except (OSError, sqlite3.Error, ValueError, TypeError, RecursionError):
        result = dict(rejected="queue unavailable or invalid, stop and reconcile existing evidence",
                      dispatched=False)
    print(json.dumps(result, indent=2, sort_keys=True))
    return 2 if "rejected" in result else 0


if __name__ == "__main__":
    sys.exit(main())
