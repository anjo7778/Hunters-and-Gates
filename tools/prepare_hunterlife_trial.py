"""Prepare exact HunterLife provider bytes only for a disposable native trial.

No game execution, no managed pack mutation, no claim of loader compatibility.
The actual NeoForge launch must still resolve all Maven constraints and mixins.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path

import audit_hunterlife_dependencies as discovery
import packlib

ROOT = Path(__file__).resolve().parents[1]
LOCK = ROOT / "addon/hunterlife-dependency-trial.audit.json"


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def check(pin, raw):
    if (len(raw) != pin["size"] or hashlib.sha256(raw).hexdigest() != pin["sha256"]
            or ("sha512" in pin and hashlib.sha512(raw).hexdigest() != pin["sha512"])):
        raise ValueError("Changed dependency bytes: " + pin["filename"])
    observed = discovery.inspect(raw)
    if "modIds" in pin and observed["modIds"] != pin["modIds"]:
        raise ValueError("Changed native identity: " + pin["filename"])
    return observed


def prepare(directory):
    lock = read_json(LOCK)
    pack = read_json(ROOT / "pack.lock.json")
    addon = read_json(ROOT / "addon/dependencies.lock.json")
    expected = {name: (project, file_id, filename) for name, project, file_id, filename in discovery.CANDIDATES}
    if (lock["scope"] != "isolated-hunterlife-dependency-trial-only"
            or lock["approvedForActivation"] is not False
            or len(lock["dependencies"]) != 9):
        raise ValueError("Invalid isolated dependency lock")
    if pack["minecraft"] != "1.21.1" or pack["neoforge"] != "21.1.259":
        raise ValueError("Baseline versions changed; re-audit before trial")
    active = {"minecraft": pack["minecraft"], "neoforge": pack["neoforge"]}
    for item in lock["baseline"]:
        pin, = [m for m in pack["mods"] if m["projectID"] == item["projectID"]]
        if any(pin[key] != item[key] for key in ("fileID", "filename", "sha256", "size")):
            raise ValueError("Baseline pin changed")
        raw = discovery.retrieve(pin["fileID"], pin["filename"])
        active.update(check(item, raw)["modIds"])
    directory.mkdir(parents=False, exist_ok=False)
    selected = [lock["hunter"], *lock["dependencies"]]
    artifacts = []
    for pin in selected:
        role = pin["role"]
        if role == "staged-food":
            staged, = [m for m in addon["mods"] if m.get("modId") == "farmersdelight"]
            if any(staged[key] != pin[key] for key in ("filename", "size", "sha256", "modrinthProjectID", "modrinthVersionID")) or staged["url"] != pin["source"]:
                raise ValueError("Staged food pin changed")
            raw = packlib.download(staged["url"])
        else:
            identity = (pin["projectID"], pin["fileID"], pin["filename"])
            if identity != ((1755377, 10027175, "SLR-HunterLife-1.3.0.jar") if role == "hunterlife" else expected[role]):
                raise ValueError("Unexpected official candidate identity")
            raw = discovery.retrieve(pin["fileID"], pin["filename"])
        observed = check(pin, raw)
        artifacts.append({"role": role, "filename": pin["filename"], **observed})
        with (directory / pin["filename"]).open("xb") as stream:
            stream.write(raw)
    edges = discovery.required_edges(artifacts, active, {})
    unresolved = sorted({e["target"] for e in edges if e["status"] == "missing-provider"})
    ambiguous = sorted({e["target"] for e in edges if e["status"] == "ambiguous-provider"})
    receipt = {"schema": 1, "scope": "hunterlife-provider-presence-only",
               "approvedForActivation": False, "nativeGameplayPassed": False,
               "mavenRangesValidatedByLoader": False,
               "topLevel": [{key: pin[key] for key in ("filename", "sha256", "modIds")} for pin in selected],
               "artifacts": artifacts, "baselineProviders": active,
               "requiredEdges": edges, "unresolvedProviders": unresolved, "ambiguousProviders": ambiguous}
    with (directory / "trial-metadata.json").open("x", encoding="utf-8") as stream:
        json.dump(receipt, stream, indent=2, sort_keys=True)
        stream.write("\n")
    print("HG_HUNTERLIFE_PROVIDER_PRESENCE " + json.dumps({"unresolved": unresolved, "ambiguous": ambiguous,
                                                          "topLevel": receipt["topLevel"]}, sort_keys=True))
    if unresolved or ambiguous:
        raise ValueError("Required dependency provider presence is incomplete")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", required=True, type=Path)
    prepare(parser.parse_args().directory)
