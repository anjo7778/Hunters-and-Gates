"""Verify isolated HunterLife native regression and exact top-level runtime proof."""
import argparse
import hashlib
import json
from pathlib import Path
import re

from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
from verify_slr_addon_trial import bounded, check_runtime_log, compare_native, native_cases, reviewed_candidates
import prepare_hunterlife_mca_policy as mca_config

ROOT = Path(__file__).resolve().parents[1]
MCA_POLICY_MARKER = "HG_HUNTERLIFE_MCA_POLICY"
MCA_POLICY_LINE = re.compile(
    r"HG_HUNTERLIFE_MCA_POLICY source=([a-f0-9]{40}) stage=(\S+) policy=(\S+) "
    r"mca_version=(\S+) mca_sha256=([a-f0-9]{64}) config_version=(\d+) "
    r"launchIntoDestiny=(true|false) overwriteOriginalVillagers=(true|false)"
    r"(?: owned_population_exemption=(true|false))?"
)

HUNTERLIFE_GAMEPLAY_CASES = (
    "reviewedhunterlifegaterejectschangedbytesandabsentprovider",
    "boundphonekeepsnativedeviceandfreshrelationshiplocks",
    "nativegiftandcompanionactionsrespectactualfundedsecuritycontract",
    "nativedematerializationandentitysavekeeponecompletecompanionstate",
    "ordinarysingleplayerdefaultkeepsactualterminalplayerdeath",
    "actuallethalplayerdamageisrescuedbynativecompanionticks",
    "actualdownedplayerrestraintkeepsnativecustodyacrosscompanionrevival",
    "actualnpcdowningheldrescueanddeathcannotreconstructstalememory",
)
POPULATION_GAMEPLAY_CASES = (
    "populationexemptionrequiresexactarchiveandinstalledinjection",
    "canonicalcityandfoodownerssurvivewhileordinaryvillagerconverts",
)


def require_gameplay_cases(xml, names):
    cases = native_cases(xml)
    for name in names:
        if cases.get(("huntersgates:empty", name)) != {"passed": 1, "skipped": 0}:
            raise ValueError("Missing required passing native lifecycle case: " + name)
    return list(names)


DIAGNOSTIC_PROFILES = {
    "hunterlife-providers": [
        "mca-crime",
        "restaurants-and-taverns",
        "playerrevive",
        "creativecore",
        "minecraft-comes-alive-reborn",
        "brewin-and-chewin",
        "refurbished-furniture",
        "framework",
        "staged-food"
    ],
    "hunterlife-revive": [
        "playerrevive",
        "creativecore"
    ],
    "hunterlife-mca": [
        "minecraft-comes-alive-reborn"
    ],
    "hunterlife-crime": [
        "mca-crime",
        "playerrevive",
        "creativecore",
        "minecraft-comes-alive-reborn"
    ]
}


def select(lock, profile, audit=None):
    if profile == "hunterlife":
        return [lock["hunter"], *lock["dependencies"]]
    if profile == "both":
        candidates = reviewed_candidates(audit, "both")
        hunter = candidates[1]
        if any(hunter.get(key) != lock["hunter"].get(key) for key in
               ("projectID", "fileID", "filename", "sha256", "size", "modIds")):
            raise ValueError("Combined HunterLife candidate differs from the reviewed dependency graph")
        selected = [candidates[0], lock["hunter"], *lock["dependencies"]]
        ids = [mod_id for item in selected for mod_id in item["modIds"]]
        if len(ids) != len(set(ids)):
            raise ValueError("Combined candidate graph has duplicate native mod identities")
        return selected
    if profile not in DIAGNOSTIC_PROFILES:
        raise ValueError("Unknown HunterLife native profile")
    roles = DIAGNOSTIC_PROFILES[profile]
    selected = [item for item in lock["dependencies"] if item["role"] in roles]
    if (len(selected) != len(roles) or {item["role"] for item in selected} != set(roles)
            or any("hunterbond" in item["modIds"] for item in selected)):
        raise ValueError("Incomplete or invalid provider diagnostic profile")
    return selected


def check_mca_policy(trial, source, selected, log, policy=mca_config.POLICY,
                     stages=("native-server",)):
    """Bind preparation bytes and one real native startup observation; no reopen claim."""
    values = mca_config.policy_values(policy)
    if stages != ("native-server",) and not (
            policy == mca_config.OWNED_POPULATION_POLICY and
            stages == ("client-title", "client-reconnected", "client-completed")):
        raise ValueError("Unreviewed native MCA policy lifecycle")
    mca = [item for item in selected if "mca" in item.get("modIds", {})]
    if len(mca) != 1 or any(mca[0].get(key) != value for key, value in mca_config.MCA_IDENTITY.items()):
        raise ValueError("MCA policy is not bound to the exact reviewed provider")
    _, receipt = mca_config._decode(bounded(trial / mca_config.RECEIPT_NAME))
    if (type(receipt.get("schema")) is not int or receipt["schema"] != 1
            or receipt.get("scope") != "isolated-hunterlife-mca-config-preparation"
            or receipt.get("policy") != policy or receipt.get("source_commit") != source
            or receipt.get("mca") != mca_config.MCA_IDENTITY
            or receipt.get("config_path") != mca_config.CONFIG_PATH.as_posix()
            or receipt.get("prepared_config_path") != mca_config.SNAPSHOT_NAME
            or receipt.get("nativeConfigObserved") is not False
            or receipt.get("nativeGameplayPassed") is not False
            or receipt.get("approvedForActivation") is not False):
        raise ValueError("Invalid exact-source MCA preparation receipt")
    snapshot = bounded(trial / mca_config.SNAPSHOT_NAME)
    if hashlib.sha256(snapshot).hexdigest() != receipt.get("config_sha256"):
        raise ValueError("Prepared MCA config snapshot differs from its receipt")
    source_config = receipt.get("source_config")
    if not isinstance(source_config, dict) or set(source_config) != {"kind", "sha256"}:
        raise ValueError("Unknown MCA source configuration provenance")
    if source_config == {"kind": "native-defaults", "sha256": None}:
        if receipt.get("source_config_path") is not None or (trial / mca_config.SOURCE_SNAPSHOT_NAME).exists():
            raise ValueError("Native-default MCA preparation includes unexpected source bytes")
        expected, before = mca_config.default_config(policy)
    elif (source_config.get("kind") == "copied-native-v2"
          and receipt.get("source_config_path") == mca_config.SOURCE_SNAPSHOT_NAME):
        original = bounded(trial / mca_config.SOURCE_SNAPSHOT_NAME)
        if hashlib.sha256(original).hexdigest() != source_config.get("sha256"):
            raise ValueError("Original copied MCA config differs from its receipt")
        expected, before = mca_config.transform_config(original, policy)
    else:
        raise ValueError("Unknown MCA preparation source or snapshot path")
    if snapshot != expected or receipt.get("settings") != {
            key: {"before": before[key], "after": values[key]} for key in mca_config.POLICY_KEYS}:
        raise ValueError("MCA preparation changed unreviewed settings or its policy values")
    # Booleans and integers compare equal in Python; require exact types as well.
    for settings in receipt["settings"].values():
        if (not isinstance(settings, dict) or type(settings.get("before")) is not bool
                or type(settings.get("after")) is not bool):
            raise ValueError("MCA policy settings must be actual booleans")
    _, prepared = mca_config._decode(snapshot)
    _, resolved = mca_config._decode(bounded(trial / mca_config.CONFIG_PATH))
    if (type(resolved.get("version")) is not int or resolved["version"] != 2
            or any(resolved.get(key) is not values[key] for key in mca_config.POLICY_KEYS)
            or any(key not in resolved or resolved[key] != value for key, value in prepared.items())):
        raise ValueError("Actual resolved MCA config lost the policy or a preserved source setting")
    lines = [line[line.index(MCA_POLICY_MARKER):].strip()
             for line in log.splitlines() if MCA_POLICY_MARKER in line]
    if len(lines) != len(stages):
        raise ValueError("Exactly one native MCA proof per expected lifecycle stage is required")
    for line, stage in zip(lines, stages):
        match = MCA_POLICY_LINE.fullmatch(line)
        expected_fields = (source, stage, policy,
                           mca_config.MCA_IDENTITY["modIds"]["mca"], mca_config.MCA_IDENTITY["sha256"],
                           "2", *(str(values[key]).lower() for key in mca_config.POLICY_KEYS),
                           "true" if policy == mca_config.OWNED_POPULATION_POLICY else None)
        if match is None or match.groups() != expected_fields:
            raise ValueError("Native MCA startup proof differs from the exact source, archive, stage or policy")
    return {"policy": policy, "observed_stage": stages[0],
            "native_config_observed": True, "saved_world_reopen_observed": False}


def verify(source, profile="hunterlife", mca_policy="off"):
    if not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    lock = json.loads((ROOT / "addon/hunterlife-dependency-trial.audit.json").read_text(encoding="utf-8"))
    audit = json.loads(bounded(ROOT / "addon/slr-addon-trial.audit.json")) if profile == "both" else None
    selected = select(lock, profile, audit)
    if mca_policy not in {"off", *mca_config.POLICIES}:
        raise ValueError("Unknown MCA native policy")
    if mca_policy != "off" and not any("mca" in item.get("modIds", {}) for item in selected):
        raise ValueError("Selected native profile does not contain MCA")
    digest = hashlib.sha256(":".join(item["sha256"] for item in selected).encode()).hexdigest()[:24]
    baseline = ROOT / "addon/build/gametest-world"
    trial = ROOT / "addon/build" / ("slr-addon-gametest-" + profile + "-" + digest
                                   + mca_config.directory_suffix(mca_policy))
    for directory in (baseline, trial):
        verify_gameplay(catalog_at(ROOT), json.loads(bounded(directory / "family-evidence.json")),
                        source, catalog_hash_at(ROOT))
    trial_xml = bounded(trial / "gametest-results.xml")
    passed = compare_native(bounded(baseline / "gametest-results.xml"), trial_xml)
    log = bounded(trial / "logs/latest.log").decode("utf-8")
    check_runtime_log(log, selected, ("native-server",))
    policy_proof = check_mca_policy(trial, source, selected, log, mca_policy) if mca_policy != "off" else None
    result = {"schema": 1, "scope": "isolated-hunterlife-native-regression-only",
            "source_commit": source, "profile": profile, "native_passed": passed,
            "verified_top_level": [item["modIds"] for item in selected],
            "hunterlife_relationship_gameplay_passed": False, "rendered_passed": False,
            "approvedForActivation": False}
    if policy_proof is not None:
        result["mca_policy_observation"] = policy_proof
    if mca_policy == mca_config.OWNED_POPULATION_POLICY:
        result["native_population_cases"] = require_gameplay_cases(trial_xml, POPULATION_GAMEPLAY_CASES)
        result["native_population_gameplay_passed"] = True
        if profile in {"hunterlife", "both"}:
            result["hunterlife_native_gameplay_cases"] = require_gameplay_cases(trial_xml, HUNTERLIFE_GAMEPLAY_CASES)
            result["hunterlife_relationship_gameplay_passed"] = True
            result["hunterlife_gameplay_scope"] = "native-actions-and-lifecycle-with-disclosed-relationship-revive-and-restraint-config-fixtures"
            result["earned_relationship_unlock_playthrough"] = False
            result["saved_server_process_reopen_observed"] = False
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--profile", choices=["hunterlife", "both", *DIAGNOSTIC_PROFILES], default="hunterlife")
    parser.add_argument("--mca-policy", choices=["off", *mca_config.POLICIES], default="off")
    args = parser.parse_args()
    print(json.dumps(verify(args.source, args.profile, args.mca_policy), indent=2))
