from __future__ import annotations
import copy
import difflib
import hashlib
import json
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent
BASE = ROOT / "baseline"
COMMIT = "60b78010071ae6f75c6512a1f1bd585a65ec01c9"
TREE = "c9b2092aae05b4c22f5d0caa22320a3fa021fbbb"
REPO = Path("/workspace/scratch/b14867117a1a/hunters-and-gates")
TARGETS = {
    "README.md": "ee0c01a4ef10024b8f86958f3002f6b73d9db2e6",
    "WORK_CONTINUATION.md": "254e0dd030dcdfbef0fa3bf0f48284a02c6bf372",
    "docs/PHASE6_NATIVE_COMPLETION_STATUS.md": "947254e791e5f3b5893e1bcbe10df7565eaa3cf7",
    "docs/ROADMAP.md": "6e7d643ee068408c946b20851e72026d25ee1adb",
    "docs/RELEASING.md": "58bece9764390f16fbf90263f717adcb541d5299",
}

def identity(b):
    return {"bytes": len(b), "sha256": hashlib.sha256(b).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(b)).encode() + b"\0" + b).hexdigest()}

def write_json(name, value):
    p = ROOT / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n")

def prose(s):
    return s.replace("§", chr(96))

original = {}
inventory = []
for name, expected in TARGETS.items():
    b = (BASE / name).read_bytes()
    assert identity(b)["git_blob"] == expected, name
    original[name] = b.decode("utf-8")
    inventory.append({"path": name, "role": "exact documentation baseline", **identity(b)})

support_paths = [
    "docs/PACK_RUNTIME_DELIVERY.md",
    "docs/PHASE6_COMPLETION_ACCEPTANCE.md",
    "docs/PHASE6_ARTIFACTS_AND_RUNESTONES.md",
    "docs/PHASE6_ECONOMY_AND_DISCOVERY.md",
    "manifest.json", "pack.lock.json", "addon/gradle.properties",
    "addon/src/main/resources/data/huntersgates/equipment/catalog.json",
    "tools/publish_power_release.py", "tools/packlib.py", "tools/patch_automobility.py",
    ".github/workflows/powers.yml", ".github/workflows/client.yml",
    ".github/workflows/city-client.yml", ".github/workflows/modern-world.yml",
    ".github/workflows/wukong-staff-port.yml",
    ".github/workflows/compatibility.yml", ".github/workflows/delivery-smoke.yml",
    ".github/workflows/currency-candidate.yml", ".github/workflows/history-rules.yml",
    ".github/workflows/curios-dependency-audit.yml",
    ".github/workflows/phase6-workshop-preflight.yml",
    ".github/workflows/phase6-workshop-restart.yml",
]
for name in support_paths:
    b = subprocess.check_output(["git", "-C", str(REPO), "show", COMMIT + ":" + name])
    expected = subprocess.check_output(["git", "-C", str(REPO), "rev-parse", COMMIT + ":" + name]).decode().strip()
    assert identity(b)["git_blob"] == expected, name
    p = ROOT / "support" / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_bytes(b)
    inventory.append({"path": name, "role": "read-only contract reference; no proposed edit", **identity(b)})
write_json("baseline-inventory.json", {
    "schema": 1, "state": "UNPUBLISHED_DRAFT", "repository": "anjo7778/Hunters-and-Gates",
    "baseline_commit": COMMIT, "baseline_tree": TREE,
    "target_file_count": len(TARGETS), "files": inventory,
    "active_definition_at_baseline": {"pack": "0.6.0-alpha.1", "lock_schema": 2, "curseforge": 10,
        "external": 0, "first_party": 1, "overrides": 6},
    "catalogue_precision": {"artifact_and_runestone_target_entries": 225,
        "target_composition": {"artifacts": 60, "ordinary_skill_runestones": 100,
            "ordinary_equipment_runestones": 50, "exceptional_runestones": 15},
        "equipment_catalogue_rows_at_baseline": 362,
        "target_count_is_not_all_catalogue_rows_or_manual_playtest_count": True},
    "no_current_acceptance_claim": True,
})

ledger_path = Path("/dev/shm/phase6-pr206-60b780-ledger/terminal-ledger.json")
ledger_bytes = ledger_path.read_bytes()
ledger = json.loads(ledger_bytes)
assert identity(ledger_bytes)["git_blob"] == "e41117b5627659e35675708152010db3525d0fc5"
leaf_specs = [{"key": "source-" + str(i + 1).zfill(2),
               "workflow": row["workflow"], "job_name": row["job_name"]}
              for i, row in enumerate(ledger["leaves"])]
assert len(leaf_specs) == 21
release_specs = [dict(x, key="release-" + str(i + 1).zfill(2))
                 for i, x in enumerate(x for x in leaf_specs if x["workflow"] == ".github/workflows/powers.yml")]
assert len(release_specs) == 12

def pending_leaf(spec):
    return dict(spec, run_id=None, job_id=None, attempt=None, conclusion=None,
        checkout_sha=None, checkout_tree=None, original_evidence=None)

windows_checkpoints = [
    "Install exact previous published pack",
    "Update to exact candidate; preserve world, controls, runtime settings and other instance",
    "Rollback restores previous published JARs and ownership",
    "Resync candidate after rollback",
    "Missing addon blocks launch verification and is repaired",
]
receipt = {
    "schema": 1, "kind": "phase6-final-documentation-receipt",
    "document_state": "PENDING_ACTUAL_RECEIPTS",
    "completed_date_toronto": None,
    "evidence": {"final_receipt_repo_path": None, "source_ledger": None,
                 "release_receipt": None, "activation_receipt": None},
    "source": {"state": "pending", "pull_request_url": None, "head_sha": None,
        "tree": None, "executed_merge_sha": None, "merged_main_sha": None,
        "merged_main_tree": None, "accepted_at_utc": None,
        "required_leaf_count": 21, "leaves": [pending_leaf(x) for x in leaf_specs]},
    "release": {"state": "pending", "version": "0.6.0-alpha.2",
        "source_sha": None, "source_tree": None, "main_sha_at_publication": None,
        "main_tree_at_publication": None, "branch": "release/huntersgates-v0.6.0-alpha.2",
        "tag": None, "direct_tag_target": None, "target_commitish": None,
        "release_id": None, "url": None, "published_at_utc": None,
        "run_id": None, "attempt": None, "required_prerequisite_count": 12,
        "prerequisites": [pending_leaf(x) for x in release_specs],
        "publisher": {"job_name": "publish-prerelease", "job_id": None,
                      "conclusion": None, "original_evidence": None},
        "addon": {"filename": None, "size_bytes": None, "sha256": None,
                  "download_url": None, "api_asset_id": None, "api_digest": None,
                  "independent_download_evidence": None},
        "checksums": {"filename": "SHA256SUMS", "size_bytes": None, "sha256": None,
                      "download_url": None, "api_asset_id": None, "api_digest": None,
                      "independent_download_evidence": None},
        "build_receipt": None,
        "public_assets_are_exactly_jar_and_checksums": None,
        "checksum_exact_line_verified": None, "public_bytes_equal_build_receipt": None},
    "activation": {"state": "pending", "pull_request_url": None,
        "definition_head_sha": None, "definition_tree": None,
        "executed_merge_sha": None, "merged_main_sha": None, "merged_main_tree": None,
        "merged_at_utc": None, "pack_version": None, "lock_schema": 3,
        "manifest_blob": None, "lock_blob": None,
        "archive_counts": {"curseforge": 13, "external": 2, "first_party": 1, "total": 16},
        "original_ten_curseforge_pins_preserved": None, "six_overrides_preserved": None,
        "first_party_pin_matches_independent_public_download": None,
        "production_source_preserved_from_qualified_release": None,
        "finalizer_receipt": None,
        "server": {"workflow": ".github/workflows/compatibility.yml", "job_name": "compatibility",
            "run_id": None, "job_id": None, "attempt": None, "conclusion": None,
            "definition_sha": None, "definition_tree": None,
            "released_addon_sha256": None, "installed_archive_count": None,
            "installed_archive_manifest": None,
            "boot_passed": None, "tick_passed": None, "save_passed": None, "shutdown_passed": None,
            "original_result_evidence": None},
        "windows": {"workflow": ".github/workflows/delivery-smoke.yml", "job_name": "upgrade",
            "run_id": None, "job_id": None, "attempt": None, "conclusion": None,
            "previous_definition_sha": None, "candidate_definition_sha": None,
            "released_addon_sha256": None, "original_job_log": None, "terminal_api_evidence": None,
            "checkpoints": [{"exact_pass_label": x, "passed": None, "original_log_line": None}
                            for x in windows_checkpoints],
            "preservation_evidence_scope": "Disposable save/control/runtime-setting/neighbor-profile byte markers; not a human world-load test."}},
    "scope": {"delivered_features": None, "verified_scope_summary": None,
        "unexercised_conditional_branches": None,
        "artifact_runestone_target_entries": 225,
        "all_225_manually_playtested": False, "human_playtest_claimed": False,
        "automated_native_key_input": True,
        "ranked_fixture": {"controlled_combat_damage": True, "actual_portal_entry": False,
                          "original_evidence": None},
        "excluded_scope": ["Phase 3.16", "Phase 3.17", "unrelated later Phase 4 scope",
                           "Phase 7 completion", "remaining family expansion",
                           "human input/visual acceptance and exhaustive balance"]},
}
write_json("final-receipt.template.json", receipt)
write_json("receipt-contract.json", {
    "schema": 1, "kind": "required-finalization-fields-and-relations",
    "status": "unfilled template is intentionally not finalizable",
    "exact_leaf_specs_source": {"git_blob": identity(ledger_bytes)["git_blob"],
        "scope": "Only workflow/job labels are reused. None of the old60b run IDs or outcomes populate final fields."},
    "required_source_leaves": leaf_specs, "required_release_prerequisites": release_specs,
    "required_windows_original_log_checkpoints": windows_checkpoints,
    "required_relations": [
        "All21 source leaves are unique, terminal success, exact qualified tree, and have original-evidence references.",
        "All12 release prerequisites and publisher succeed on the actual release event; publication is separate from source acceptance.",
        "Release source tree equals qualified source tree and current-main tree recorded at publication; source/main commit SHA equality is not required by the canonical publisher.",
        "Direct tag target and published release target bind the actual tested release source; public assets are only JAR and SHA256SUMS, whereas build artifact also includes release.json.",
        "Public JAR and checksums have independently computed size/SHA256, matching API identity; API digest alone is insufficient.",
        "Activation is a separately merged schema3 definition with13CF+2external+1first-party=16 top-level managed archives, original10CF and6overrides preserved.",
        "Activated first-party pin matches the independently downloaded public JAR; activation server and Windows receipts bind that exact new definition and JAR.",
        "Windows delivery currently produces original job-log PASS checkpoints, not an invented artifact or JSON receipt.",
        "Source21 compatibility/delivery on the old active pin cannot stand in for released-alpha2 activation checks.",
        "No placeholder, null required receipt, failed/skipped/cancelled/missing leaf, or unresolved source-tree identity can yield a final patch.",
    ],
    "reference_record_shape": {"repo_path_or_url": "required nonempty actual retained reference",
        "git_blob": "required when retained as a Git blob; otherwise null with independent SHA256",
        "sha256": "required full independently computed SHA256",
        "scope": "required original/derived and actual verification limits"},
    "mechanical_validation_limit": "Presence and consistency checks do not independently audit the supplied originals. Root must supply reviewed actual receipts.",
})

ops = []
def replace(name, path, old, new, reason, *, prefix=False):
    s = original[path]
    if prefix:
        assert s.startswith(old), name
        start = 0
    else:
        assert s.count(old) == 1, (name, s.count(old))
        start = s.index(old)
    end = start + len(old)
    ops.append({"id": name, "path": path, "baseline_git_blob": TARGETS[path],
        "start_byte": len(s[:start].encode()), "end_byte_exclusive": len(s[:end].encode()),
        "baseline_start_line": s[:start].count("\n") + 1,
        "baseline_end_line": s[:max(start,end-1)].count("\n") + 1,
        "old_text_sha256": hashlib.sha256(old.encode()).hexdigest(),
        "old_text": old, "replacement_template": prose(new), "reason": reason})

readme = original["README.md"]
replace("readme-current-phase6", "README.md",
    readme[readme.index("The managed pack currently"):readme.index("The published **0.5.0-alpha.1")],
"""The managed pack selects **{{activation.pack_version}}**, with the published
**{{release.version}}** addon and the reviewed schema-3 city/transport runtime.
The [Phase 6 receipt]({{evidence.final_receipt_repo_path}}) binds its accepted
source, immutable publication and separate managed-pack activation. The
[completion record](docs/PHASE6_NATIVE_COMPLETION_STATUS.md) identifies the
verified features and their limits.

Source acceptance covers 21 required execution leaves. The release separately
passed its 12 prerequisite leaves and publisher. Activation verified the actual
published JAR with the released-pack server smoke and all five Windows delivery
operations; these are separate records.

""", "Replace the obsolete current candidate/PR190 introduction only after all final stages are evidenced.")
old = next(x for x in readme.splitlines(True) if x.startswith("The repository's [manifest]"))
new = old.replace("**0.6.0-alpha.1** addon for managed installation, adding the Sans implementation and bundled original native staff provider while retaining physical tournaments",
                  "**{{release.version}}** addon for managed installation, retaining the Sans implementation, bundled original native staff provider, physical tournaments")
new = new.replace("[exact release and activation receipt](docs/verification/sans-0.6.0-alpha.1.json)",
                  "[historical Sans alpha.1 release and activation receipt](docs/verification/sans-0.6.0-alpha.1.json)")
replace("readme-active-pin", "README.md", old, new,
"Update the active pin with one retained-feature list; explicitly label the unchanged Sans alpha.1 receipt as historical.")
replace("readme-selected-addon", "README.md",
"The selected gameplay addon is **0.6.0-alpha.1**",
"The selected gameplay addon is **{{release.version}}**",
"Update current selection while preserving the family/Sans content paragraph.")
old = readme[readme.index("See [the alpha guide]"):readme.index("This pack definition includes")]
replace("readme-current-gate-summary", "README.md", old,
"""See [the alpha guide](docs/POWERS_ALPHA.md) for abilities, building, controls and
the current testing boundary, [native integration notes](docs/SLR_INTEGRATION.md)
for upstream APIs, and [the roadmap](docs/ROADMAP.md) for accepted future work.
The [powers workflow](.github/workflows/powers.yml) requires the core build,
original staff, rendered client, city and modern runtime gates before publication.
The complete Phase 6 source receipt additionally includes the ancillary checks
and both Linux and Windows workshop preflight/restart lanes.

The managed definition contains **13 CurseForge archives, two reviewed external
runtime archives and one first-party addon: 16 top-level managed archives**.
The addon retains its declared native staff component and corresponding sources.
The activation receipt identifies the actual released JAR and definition used
by the server compatibility and Windows delivery checks.

""", "Replace stale ten-mod/current-development summary; distinguish source, release and activation evidence.")
old = readme[readme.index("This pack definition includes"):readme.index("Close Minecraft and Prism")]
replace("readme-schema3-requirement", "README.md", old,
"""This schema-3 pack requires **Minecraft Test Studio 0.5.2 or newer**.
Its reviewed native city and transport runtimes retain their pinned sources,
runtime groups and transformation provenance. The addon is pinned to its
immutable GitHub prerelease by filename, byte size and SHA-256; Studio also
verifies its mod identity and version.

""", "Use the existing published schema3-compatible Studio; do not imply that pack activation upgrades Studio itself.")
old = readme[readme.index("Close Minecraft and Prism"):readme.index("Studio installs the addon")]
replace("readme-get-latest-build", "README.md", old,
"""Close Minecraft and Prism. Open **Minecraft Test Studio 0.5.2 or newer**, choose
**Hunters & Gates → Get latest build**, and confirm **Pack {{activation.pack_version}}**
and **Powers {{release.version}}** before choosing **Launch test instance**.
The [published addon]({{release.url}}) and
[exact release/activation receipt]({{evidence.final_receipt_repo_path}})
identify the verified bytes. Publication and activation alone do not update
an existing local installation.

""", "Provide current user instructions only after the selected definition and public asset are real.")
replace("readme-core-definition-count", "README.md",
"This repository contains the pack manifest, ten pinned third-party mod references, one first-party addon release pin, and configuration overrides.",
"This repository contains the pack manifest, thirteen pinned CurseForge references, two reviewed external runtime pins, one first-party addon release pin, and configuration overrides.",
"Describe the activated schema3 top-level definition without counting nested staff/source archives as additional managed pins.")
old = next(x for x in readme.splitlines(True) if x.startswith("Select **Hunters & Gates**"))
replace("readme-studio-selection", "README.md", old,
"""Select **Hunters & Gates** in Minecraft Test Studio 0.5.2 or newer and choose **Get latest build** for the complete managed pack. Studio downloads each archive from its locked upstream URL and verifies every size and SHA-256 hash. External mod binaries are downloaded only to runtime caches / the dedicated test profile and are not committed here. The reviewed native staff port is built from pinned upstream source and included, with corresponding sources and notices, inside the published addon. A CurseForge import of §manifest.json§ and §overrides/§ contains only the CurseForge selection; it cannot encode the GitHub addon or the two externally delivered runtimes.
""", "Update only active schema/selection instructions and the importer limitation; preserve staff attribution.")
old = next(x for x in readme.splitlines(True) if x.startswith(chr(96) + "pack.lock.json"))
replace("readme-lock-and-server-scope", "README.md", old,
"""§pack.lock.json§ records the exact downloads, sizes, hashes and real CurseForge project/file IDs, plus the separate §external_runtime§ and §first_party§ pins. The released-pack compatibility receipt records the actual installed server-side archive set and the published addon, including its declared native staff dependency. A side field represents the tested install target, not a claim that a mod is compatible. Do not exclude a failing mod silently; report compatibility failures and deliberately review any pack change.
""", "Avoid equating definition counts, nested archives and side-specific installed server evidence.")

replace("continuation-final-front", "WORK_CONTINUATION.md",
"# Phase 6 continuation — candidate, not released\n\n",
"""# Phase 6 delivery handoff — {{release.version}}

## Accepted source, release and activation

Phase 6's delivered scope is recorded in
[the final receipt]({{evidence.final_receipt_repo_path}}) and
[completion status](docs/PHASE6_NATIVE_COMPLETION_STATUS.md).
The accepted source is §{{source.head_sha}}§, tree §{{source.tree}}§,
merged as §{{source.merged_main_sha}}§ through [the source PR]({{source.pull_request_url}}).
All 21 required source leaves passed on that exact qualified tree.

The separate [release]({{release.url}}) was published from
§{{release.source_sha}}§ after all 12 release prerequisites and the publisher
passed. Its JAR is **{{release.addon.size_bytes}} bytes**, SHA-256
§{{release.addon.sha256}}§. The publication receipt retains the actual direct tag,
public asset verification and source/main tree equality at publication.

[Activation]({{activation.pull_request_url}}) merged as
§{{activation.merged_main_sha}}§ and selects Pack **{{activation.pack_version}}**,
lock schema **3**. Its **13 CF + 2 external + 1 first-party = 16** top-level
archives passed the actual released-pack server smoke and Windows
install/update/rollback/resync/repair sequence. Source CI against the prior
active pin is not substituted for these activation checks.

## Use and maintenance

Close Minecraft and Prism. With **Test Studio 0.5.2 or newer**, select
**Hunters & Gates → Get latest build**; confirm Pack **{{activation.pack_version}}**
and Powers **{{release.version}}**, then launch the test instance.
A direct Prism launch uses the last synchronized installation.

{{scope.delivered_features}}

{{scope.verified_scope_summary}}

The 225 artifact/runestone target entries are a defined source catalogue set,
not 225 manual playtests. Automated key input and controlled native fixtures
establish their recorded cases. The ranked fixtures retain
§controlled_combat_damage=true§ and §actual_portal_entry=false§.
No human-playtest or exhaustive visual/balance claim is added.
Conditional paths not exercised in the final receipts: {{scope.unexercised_conditional_branches}}.

Future Phase 3.16/3.17, unrelated later Phase 4 scope, Phase 7 completion and
remaining family expansion retain their roadmap status. Maintenance begins
from the actual current main/active pin and the final receipt; runtime changes
require a new immutable version and the existing release procedure.

## Historical source and release records

Every section below is retained from the exact pre-finalization document.
Its words such as “current”, “remaining”, “active” and “pending” apply to the
source or prior release named in that section. The Sans alpha.1 instructions
remain that release's historical record; the current instructions are above.

""", "Replace only the document title/prefix; preserve every old Sans, failure, Phase4/5 and continuation paragraph byte-for-byte.")

replace("status-final-front", "docs/PHASE6_NATIVE_COMPLETION_STATUS.md",
"# Phase 6 native completion candidate\n\n",
"""# Phase 6 delivery and native verification — {{release.version}}

## Accepted delivery — {{completed_date_toronto}}

The [final receipt]({{evidence.final_receipt_docs_path}}) binds four distinct
decisions. Passing a component diagnostic or publishing an addon does not
substitute for the other stages.

| Stage | Accepted scope | Exact binding |
| --- | --- | --- |
| Final source | All 21 required execution leaves | Head §{{source.head_sha}}§; tree §{{source.tree}}§; merged §{{source.merged_main_sha}}§ |
| Immutable release | 12 release prerequisites plus the publisher | Source §{{release.source_sha}}§; [published version]({{release.url}}) |
| Managed activation | Schema 3; 13 CF + 2 external + 1 first-party = 16 top-level archives | [Activation PR]({{activation.pull_request_url}}); main §{{activation.merged_main_sha}}§ |
| Released-pack operations | Actual server boot/tick/save/shutdown and all five Windows delivery operations | Original activation receipts linked by the final receipt |

### Delivered features and source-bound results

{{scope.delivered_features}}

{{scope.verified_scope_summary}}

The source graph's 21 leaves are listed below. Original reports, compiled/source
bindings and applicable strict verifier outcomes remain attached to each receipt;
a metadata-only success is not a substitute.

{{source.gate_rows}}

The 12 release prerequisites reran on the actual release source before the
separate publisher. The release JAR is **{{release.addon.size_bytes}} bytes**,
SHA-256 §{{release.addon.sha256}}§. The public release contains the JAR and
§SHA256SUMS§; the build artifact's §release.json§ is retained as build evidence.
Publisher verification requires source/main **tree equality at publication**;
their commit IDs need not be identical.

### Activation and user access

The separate activation preserves the original ten CF pins and six overrides,
adds the reviewed city/transport entries, and selects the independently
downloaded public JAR. The installed-archive count refers to top-level managed
pins; the nested native staff runtime and unloaded corresponding-source archive
are separately attributed components inside the addon.

The server receipt tests the actual released pack in a disposable world.
The Windows delivery job retains its terminal API record and original log with
five exact PASS checkpoints: previous-pack install, candidate update, rollback,
resync and missing-addon denial/repair. Its preserved save/settings evidence uses
disposable byte markers; it is not a human player's world-load test.

Close Minecraft and Prism; use **Test Studio 0.5.2 or newer → Hunters & Gates →
Get latest build**. Confirm Pack **{{activation.pack_version}}** and Powers
**{{release.version}}**, then launch. Publication and activation do not themselves
synchronize a user's existing installation.

### Evidence boundaries

The 225 target entries comprise **60 artifacts, 100 ordinary skill runestones,
50 ordinary equipment runestones and 15 exceptional runestones**. This is a
particular target set, not the entire equipment JSON row count, and does not
establish that every entry was manually played or exhaustively balanced.

Native/rendered automation uses real engine behavior with automated key input
and documented fixture controls. Ranked dungeon fixtures retain
§controlled_combat_damage=true§ and §actual_portal_entry=false§; their completion
does not assert that a human player walked through every ranked portal.
No human input/visual playtest is claimed. Unexercised conditional paths:
{{scope.unexercised_conditional_branches}}.

Phase 3.16/3.17, unrelated later Phase 4 and Phase 7 scope, remaining family
expansion and broader balance remain separate. The final receipt distinguishes
ordinary AIR arrival from finite final-stop coverage and records actual
save/reopen/ownership evidence without promoting an unobserved branch.

## Historical qualification records

The following original paragraphs are preserved verbatim. Their pending,
current-source and active-pack statements describe their named checkpoints.
Earlier failures remain failures; later passing sources do not rewrite them.

""", "Add final stage/source/coverage receipt ahead of the untouched historical qualification body.", prefix=True)

road = original["docs/ROADMAP.md"]
old = road[road.index("The repository manifest/lock"):road.index("Expanded Phase 3.1")]
replace("roadmap-active-definition", "docs/ROADMAP.md", old,
"""The repository manifest/lock select **{{activation.pack_version}}**, with the
published **{{release.version}}** addon and the separately accepted schema-3
runtime. The [Phase 6 receipt]({{evidence.final_receipt_docs_path}}) records its
21-leaf source acceptance, 12 release prerequisites plus publisher, and actual
released-pack activation checks. The earlier
[Sans release receipt](verification/sans-0.6.0-alpha.1.json) retains alpha.1's
publication and activation. Version-specific milestone and development-activation
statements below remain historical to their named sources; activating these
reviewed runtime pins does not complete unrelated future Phase 4 or Phase 7 work.
""", "Update active-pack summary while retaining the Sans receipt and every future-scope paragraph.")
old = road[road.index("## 6. Advanced gates"):road.index("This phase covers world-facing endgame")]
replace("roadmap-phase6-delivery-status", "docs/ROADMAP.md", old,
"""## 6. Advanced gates, equipment, endgame and System services — qualified delivery scope

The delivered **{{release.version}}** scope is enumerated in
[the completion record](PHASE6_NATIVE_COMPLETION_STATUS.md) and
[final receipt]({{evidence.final_receipt_docs_path}}), bound to source tree
§{{source.tree}}§, its immutable release and the separate schema-3 activation.
Its final source passed all 21 required leaves; the release separately passed
12 prerequisites and its publisher, followed by the actual released-pack server
and five Windows delivery operations.

The 225 artifact/runestone target entries are catalogue/implementation coverage,
not 225 manual playtests or a claim of exhaustive balance. Recorded native
fixtures include controlled combat and §actual_portal_entry=false§; automated
keys do not establish human input or visual acceptance. The accepted direction
below is preserved; implementation claims are limited to the final receipt.
Future Phase 3.16/3.17, unrelated Phase 4/7 scope and family expansion retain their
own acceptance boundaries.

""", "Replace the obsolete current qualification paragraph; preserve the Phase6 scope table and all unrelated sections.")

release_doc = original["docs/RELEASING.md"]
replace("releasing-completed-phase6-receipt", "docs/RELEASING.md",
"## Publish a verified addon version\n",
"""## Phase 6 delivery record

The [{{release.version}} release]({{release.url}}) and
[final receipt]({{evidence.final_receipt_docs_path}}) record distinct completed
stages: **21 source leaves**, **12 release prerequisites plus publisher**, and
a separate **schema-3 activation with 16 top-level archives** qualified by the
actual released-pack operational checks. The source graph's compatibility and
delivery results may exercise the prior active pin; only the separately bound
activation runs establish delivery of the new published JAR.

The accepted source tree is §{{source.tree}}§. Publication used actual source
§{{release.source_sha}}§ with equal current-main tree at publication, a direct
tag to that source, and independently verified public JAR/checksum bytes.
The public release assets are the JAR and §SHA256SUMS§; §release.json§ belongs
to the retained build artifact and is not invented as a third public asset.

Activation merged as §{{activation.merged_main_sha}}§. It preserves the original
ten CF pins and six overrides and adds the reviewed pins for **13 CF + 2 external
+ 1 first-party = 16**. Its actual server run booted, ticked, saved and shut down.
The Windows PR-only delivery job performed previous-pack install, candidate
update, rollback, resync and missing-addon denial/repair. This workflow retains
those five PASS checkpoints in its original job log; it has no artifact-upload
or JSON-receipt step. Preserved save/settings checks use disposable byte markers.

The existing **Studio 0.5.2 or newer** requirement and publication provenance
below apply. Close Minecraft and Prism, then choose **Hunters & Gates → Get latest
build**, confirm Pack **{{activation.pack_version}}** / Powers
**{{release.version}}**, and launch. These instructions do not imply that
publication alone synchronizes a local profile.

## Publish a verified addon version
""", "Insert actual final receipt before unchanged release procedure; do not weaken its tree/tag or immutable-asset guards.")
replace("releasing-current-schema", "docs/RELEASING.md",
"The installed pack continues to use the existing schema-2 JAR delivery.",
"The active Phase 6 pack uses schema 3 for the reviewed external runtime records while preserving the existing first-party JAR identity checks.",
"Correct the active schema clause only; preserve every Sans/native staff and Studio0.5.2 provenance paragraph.")

# These regions are intentionally not rewritten, even when their historical tense says current/pending.
protected_specs = [
    ("README.md", 9, 37, "Published society and Sans/family historical paragraphs"),
    ("README.md", 41, 79, "Historical Phase5 release and evidence"),
    ("README.md", 91, 109, "Original staff attribution and separate family scope"),
    ("WORK_CONTINUATION.md", 3, 570, "Entire prior continuation and Sans/Phase4/Phase5 history"),
    ("docs/PHASE6_NATIVE_COMPLETION_STATUS.md", 3, 530, "Entire original qualification and failure history"),
    ("docs/ROADMAP.md", 10, 1625, "Phase3.16/3.17, Phase4 and Phase5 scope"),
    ("docs/ROADMAP.md", 1637, 1848, "Accepted Phase6 scope table and all Phase7/later scope"),
    ("docs/RELEASING.md", 64, 75, "Existing Studio0.5.2 publication and version requirements"),
    ("docs/RELEASING.md", 101, 118, "Sans/native staff corresponding-source and qualification paragraphs"),
]
protected = []
for path, lo, hi, why in protected_specs:
    text = "".join(original[path].splitlines(True)[lo-1:hi])
    protected.append({"path": path, "baseline_lines": [lo, hi], "reason": why,
                      "bytes": len(text.encode()), "sha256": hashlib.sha256(text.encode()).hexdigest(),
                      "text": text})

templates = {}
checks = []
for path, text in original.items():
    relevant = sorted((x for x in ops if x["path"] == path), key=lambda x:x["start_byte"])
    b = text.encode(); cursor = 0; parts = []
    for op in relevant:
        assert cursor <= op["start_byte"], "overlap"
        assert b[op["start_byte"]:op["end_byte_exclusive"]].decode() == op["old_text"]
        parts.append(b[cursor:op["start_byte"]])
        parts.append(op["replacement_template"].encode())
        cursor = op["end_byte_exclusive"]
    parts.append(b[cursor:])
    rendered = b"".join(parts).decode()
    templates[path] = rendered
    p = ROOT / "templates" / (path + ".template")
    p.parent.mkdir(parents=True, exist_ok=True); p.write_text(rendered)
    preview = ROOT / "preview" / path; preview.parent.mkdir(parents=True, exist_ok=True)
    preview.write_text("> **UNPUBLISHED TEMPLATE — actual final receipts are required. No completion is claimed by this draft.**\n\n" + rendered)
    for region in (x for x in protected if x["path"] == path):
        assert rendered.count(region["text"]) == 1, (path, region["reason"])
    checks.append({"path": path, "baseline": identity(b),
                   "template": identity(rendered.encode()), "planned_spans": len(relevant),
                   "all_unselected_bytes_preserved": True})
patch = "".join("".join(difflib.unified_diff(original[p].splitlines(True), templates[p].splitlines(True),
                    fromfile="a/"+p, tofile="b/"+p, n=3)) for p in TARGETS)
(ROOT / "patch-template.diff").write_text(patch)
tokens = sorted(set(re.findall(r"\{\{([a-zA-Z0-9_.]+)\}\}", "\n".join(templates.values()))))
write_json("replacement-plan.json", {
    "schema": 1, "state": "UNPUBLISHED_TEMPLATE_NOT_APPLIED",
    "baseline_commit": COMMIT, "baseline_tree": TREE, "target_files": TARGETS,
    "operations": ops,
    "protected_regions": [{k:v for k,v in x.items() if k!="text"} for x in protected],
    "placeholders": tokens,
    "finalization": "Fill only from root-reviewed actual receipts, validate with render_final_patch.py, then review the isolated final diff before any canonical edit.",
})
write_json("draft-checks.json", {
    "schema": 1, "scope": "Pure text/byte validation only; no native/build/CI acceptance",
    "baseline_checks": checks,
    "protected_regions_exact": len(protected),
    "replacement_count": len(ops),
    "all_original_history_and_future_scope_regions_exact": True,
    "template_placeholders": tokens,
    "patch_template": identity(patch.encode()),
    "unfilled_final_receipt_is_pending": receipt["document_state"],
    "final_outcomes_invented": False,
})
readme = """# Unpublished Phase 6 final documentation template

This folder is a local preparation artifact. Nothing here has been applied to a
repository checkout, index, branch, release or active pack. The templates contain
required placeholders and completion wording that may be finalized only after
root supplies reviewed actual source, publication and activation receipts.

## Exact baseline and planned changes

The baseline is commit 60b78010071ae6f75c6512a1f1bd585a65ec01c9,
tree c9b2092aae05b4c22f5d0caa22320a3fa021fbbb. The five edited-document
identities and read-only workflow/runtime references are in
[baseline-inventory.json](baseline-inventory.json).
[replacement-plan.json](replacement-plan.json) records each exact original span,
byte offsets, line numbers, SHA256 and replacement template. Unselected bytes
remain exact. All Sans/historical paragraphs and Phase3.16/3.17/future Phase4/7
regions are protected by byte hashes.

- README: update only current Phase6/pack selection, schema3 counts and Studio instructions.
- WORK_CONTINUATION: prepend the final receipt/handoff; retain the entire previous body as explicitly historical.
- PHASE6_NATIVE_COMPLETION_STATUS: prepend final stage/coverage evidence; retain every original qualification/failure paragraph.
- ROADMAP: update only the active-pin introduction and current Phase6 qualification paragraph. Accepted future scope remains unchanged.
- RELEASING: add the actual final receipt and correct its current schema clause; preserve existing publication rules, Sans/staff attribution and Studio0.5.2 provenance.

## Required distinctions

1. Source acceptance is all21 execution leaves against the final qualified tree.
   The old60b ledger supplies exact job labels only; no old run ID or outcome is
   copied into final fields.
2. Release acceptance is a new12-prerequisite graph plus its separate publisher.
   Its actual source/tree/direct tag/public assets must be recorded. Canonical
   publisher593ef578 requires source/main tree equality, not identical commits.
3. Activation is a separate schema3 definition:13CF+2external+1first-party=16
   top-level managed archives. The nested staff and unloaded corresponding-source
   JARs are separately attributed components, not extra top-level managed pins.
4. Actual released-pack server and Windows5 operation evidence must bind the new
   public JAR and activation definition. The source graph can still use alpha.1.
   Windows delivery12457641 has no artifact-upload/JSON report; retain its
   original job log/API and exact five PASS checkpoints instead of inventing one.
5. The225 target set means60artifacts+100ordinary skill runestones+50ordinary
   equipment runestones+15exceptional runestones, not every equipment JSON row.
   The baseline equipment catalogue has362rows. Neither count means all entries
   were manually played or exhaustively balanced.
6. Native/rendered automation and automated keys are not human playtests.
   Ranked fixtures retain controlled_combat_damage=true and actual_portal_entry=false.
   Recorded original branches, including AIR finite-stop coverage or its absence,
   must remain explicit in the supplied coverage summary.

## Files for later finalization

- [final-receipt.template.json](final-receipt.template.json): actual final values
  are null/pending; source/release job labels are fixed.
- [receipt-contract.json](receipt-contract.json): required fields/relations and
  exact Windows original-log checkpoint labels.
- [templates](templates/): complete documents with unresolved placeholders.
- [preview](preview/): the same content with a visible unpublished warning.
- [patch-template.diff](patch-template.diff): review-only structured patch; do not apply it.
- [draft-checks.json](draft-checks.json): exact baseline/outside-span/history preservation checks.
- render_final_patch.py: pure-Python local renderer; refuses a pending/incomplete
  receipt and writes only an explicitly chosen isolated output directory.

The finalizer's READY_FOR_ACTIVATION_CI_NOT_ACTIVATED output is preparation,
not activation acceptance. The previously prepared hosted caller d0d47282 has
stricter main/direct-tag/target/parent SHA equality and remains a separate unused
workflow contract; this draft neither changes nor bypasses it.

## Existing user instructions

After actual activation, close Minecraft and Prism; use Test Studio0.5.2 or
newer, Hunters & Gates → Get latest build, verify both the actual Pack and Powers
versions, then Launch test instance. Keep the existing Studio0.5.2 publication
commit/run provenance in RELEASING unchanged. A new pack release does not itself
update the installed Studio application or synchronize a local profile.

The final document links must be checked against the actual documentation tree.
A structurally complete receipt is not a substitute for root's review of the
original evidence. No source completion, release publication or activation is
claimed by this draft.
"""
(ROOT / "README.md").write_text(readme)
print(json.dumps({"root":str(ROOT),"target_files":len(TARGETS),"replacement_spans":len(ops),
                  "protected_regions":len(protected),"placeholders":len(tokens),
                  "patch":identity(patch.encode()),"state":"UNPUBLISHED_TEMPLATE"},indent=2))

