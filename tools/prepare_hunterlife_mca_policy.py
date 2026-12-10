"""Prepare an explicit MCA ownership policy in a NEW disposable runtime directory.

This creates configuration only. It does not launch Minecraft, qualify gameplay,
change a managed override, or modify any existing runtime or native player state.
"""
from __future__ import annotations

import argparse
from decimal import Decimal
import hashlib
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
POLICY = "preserve-hg-owners"
OWNED_POPULATION_POLICY = "preserve-owned-population"
POLICIES = {
    POLICY: {"launchIntoDestiny": False, "overwriteOriginalVillagers": False},
    OWNED_POPULATION_POLICY: {"launchIntoDestiny": False, "overwriteOriginalVillagers": True},
}
CONFIG_PATH = Path("config/mca.json")
RECEIPT_NAME = "hunterlife-mca-policy.json"
SNAPSHOT_NAME = "hunterlife-mca-policy.config.json"
SOURCE_SNAPSHOT_NAME = "hunterlife-mca-policy.source.json"
MAX_CONFIG_BYTES = 1_048_576
CONFIG_VERSION = 2
POLICY_KEYS = ("launchIntoDestiny", "overwriteOriginalVillagers")
MCA_IDENTITY = {
    "role": "minecraft-comes-alive-reborn",
    "projectID": 535291,
    "fileID": 8658484,
    "filename": "mca-neoforge-7.7.36-beta.3+1.21.1.jar",
    "size": 12_141_510,
    "sha256": "de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3",
    "modIds": {"mca": "7.7.36-beta.3+1.21.1"},
}


def _unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate JSON key: " + key)
        result[key] = value
    return result


def _invalid_constant(value):
    raise ValueError("Non-JSON numeric constant: " + value)


DECODER = json.JSONDecoder(
    object_pairs_hook=_unique_object,
    parse_float=Decimal,
    parse_constant=_invalid_constant,
)


def _decode(raw):
    if len(raw) > MAX_CONFIG_BYTES:
        raise ValueError("MCA configuration exceeds the inspection bound")
    try:
        text = raw.decode("utf-8")
        value = DECODER.decode(text)
    except (UnicodeError, json.JSONDecodeError, RecursionError) as error:
        raise ValueError("MCA configuration must be unambiguous UTF-8 JSON") from error
    if not isinstance(value, dict):
        raise ValueError("MCA configuration must be a JSON object")
    return text, value


def _skip_space(text, offset):
    while offset < len(text) and text[offset] in " \t\r\n":
        offset += 1
    return offset


def _root_value_spans(text):
    """Locate validated root values, without rewriting any unrelated input bytes."""
    offset = _skip_space(text, 0) + 1  # The already-validated root opening brace.
    spans = {}
    while True:
        offset = _skip_space(text, offset)
        if text[offset] == "}":
            return spans
        key, offset = DECODER.raw_decode(text, offset)
        offset = _skip_space(text, offset) + 1  # The validated colon.
        start = _skip_space(text, offset)
        _, offset = DECODER.raw_decode(text, start)
        spans[key] = (start, offset)
        offset = _skip_space(text, offset)
        if text[offset] == "}":
            return spans
        offset += 1  # The validated comma.


def policy_values(policy):
    if policy not in POLICIES:
        raise ValueError("Unknown or implicit MCA policy")
    return dict(POLICIES[policy])


def directory_suffix(policy):
    if policy == "off":
        return ""
    policy_values(policy)
    # Retain the historical global-policy directory and evidence unchanged.
    return "-mca-policy" if policy == POLICY else "-mca-owned-population"


def transform_config(raw, policy=POLICY):
    """Set the selected root booleans; preserve all other bytes verbatim."""
    values = policy_values(policy)
    text, original = _decode(raw)
    if type(original.get("version")) is not int or original["version"] != CONFIG_VERSION:
        raise ValueError("Exact MCA native config version 2 is required; native reset would undo the policy")
    if any(type(original.get(key)) is not bool for key in POLICY_KEYS):
        raise ValueError("Both MCA policy keys must be present as root JSON booleans")
    spans = _root_value_spans(text)
    for start, end, value in sorted(
            ((spans[key][0], spans[key][1], values[key]) for key in POLICY_KEYS), reverse=True):
        text = text[:start] + ("true" if value else "false") + text[end:]
    output = text.encode("utf-8")
    _, updated = _decode(output)
    expected = dict(original)
    expected.update(values)
    if updated != expected:
        raise ValueError("MCA policy transformation changed an unrelated setting")
    return output, {key: original[key] for key in POLICY_KEYS}


def default_config(policy=POLICY):
    """Seed only the version and policy; MCA supplies its other native defaults."""
    raw = (json.dumps({"version": CONFIG_VERSION, **{key: True for key in POLICY_KEYS}}, indent=2)
           + "\n").encode("utf-8")
    return transform_config(raw, policy)


def _read_bounded(path, maximum):
    path = Path(path)
    if path.is_symlink() or not path.is_file():
        raise ValueError("Expected an ordinary existing input file: " + str(path))
    with path.open("rb") as stream:
        raw = stream.read(maximum + 1)
    if len(raw) > maximum:
        raise ValueError("Input exceeds its reviewed size bound: " + str(path))
    return raw


def verify_mca_archive(path):
    """Bind the policy's native schema to the existing exact, reviewed MCA pin."""
    _, lock = _decode(_read_bounded(ROOT / "addon/hunterlife-dependency-trial.audit.json", MAX_CONFIG_BYTES))
    matches = [item for item in lock.get("dependencies", [])
               if item.get("role") == MCA_IDENTITY["role"]]
    if len(matches) != 1 or any(matches[0].get(key) != value for key, value in MCA_IDENTITY.items()):
        raise ValueError("MCA dependency pin changed; re-inspect native configuration before preparing this policy")
    raw = _read_bounded(path, MCA_IDENTITY["size"])
    if (len(raw) != MCA_IDENTITY["size"]
            or hashlib.sha256(raw).hexdigest() != MCA_IDENTITY["sha256"]):
        raise ValueError("MCA policy requires the exact reviewed archive bytes")
    return dict(MCA_IDENTITY)


def prepare(directory, *, policy, source_commit, mca_jar, source_config=None):
    values = policy_values(policy)
    if not re.fullmatch(r"[0-9a-f]{40}", source_commit):
        raise ValueError("An exact lower-case source commit is required")
    directory = Path(directory).absolute()
    if any(path.is_symlink() for path in (directory, *directory.parents)):
        raise ValueError("Disposable MCA runtime path must not contain symlinks")
    if directory.exists() or not directory.parent.is_dir():
        raise ValueError("MCA policy requires a NEW runtime directory beneath an existing parent")
    mca = verify_mca_archive(mca_jar)
    if source_config is None:
        original = None
        output, original_values = default_config(policy)
        source = {"kind": "native-defaults", "sha256": None}
    else:
        source_config = Path(source_config)
        if source_config.name != "mca.json":
            raise ValueError("Source configuration must be the native mca.json file")
        original = _read_bounded(source_config, MAX_CONFIG_BYTES)
        output, original_values = transform_config(original, policy)
        source = {"kind": "copied-native-v2", "sha256": hashlib.sha256(original).hexdigest()}
    receipt = {
        "schema": 1,
        "scope": "isolated-hunterlife-mca-config-preparation",
        "policy": policy,
        "source_commit": source_commit,
        "mca": mca,
        "source_config": source,
        "config_path": CONFIG_PATH.as_posix(),
        "prepared_config_path": SNAPSHOT_NAME,
        "source_config_path": SOURCE_SNAPSHOT_NAME if original is not None else None,
        "config_sha256": hashlib.sha256(output).hexdigest(),
        "settings": {key: {"before": original_values[key], "after": values[key]} for key in POLICY_KEYS},
        "nativeConfigObserved": False,
        "nativeGameplayPassed": False,
        "approvedForActivation": False,
    }
    # Reserve a new directory only after every input has passed. Never modify an
    # existing candidate, original failing runtime, managed override, or world.
    directory.mkdir(mode=0o700, parents=False, exist_ok=False)
    (directory / "config").mkdir(mode=0o700)
    with (directory / CONFIG_PATH).open("xb") as stream:
        stream.write(output)
    # Native MCA reserializes config/mca.json during load. Retain exactly what
    # was prepared so its recorded hash can still be independently verified.
    with (directory / SNAPSHOT_NAME).open("xb") as stream:
        stream.write(output)
    if original is not None:
        with (directory / SOURCE_SNAPSHOT_NAME).open("xb") as stream:
            stream.write(original)
    with (directory / RECEIPT_NAME).open("x", encoding="utf-8") as stream:
        json.dump(receipt, stream, indent=2, sort_keys=True)
        stream.write("\n")
    return receipt


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--policy", choices=list(POLICIES), required=True)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--source-commit", required=True)
    parser.add_argument("--mca-jar", type=Path, required=True)
    parser.add_argument("--source-config", type=Path)
    args = parser.parse_args()
    print(json.dumps(prepare(args.directory, policy=args.policy, source_commit=args.source_commit,
                             mca_jar=args.mca_jar, source_config=args.source_config), indent=2, sort_keys=True))
