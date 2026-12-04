"""Render only into an isolated directory after actual final receipts are supplied."""
from __future__ import annotations
import argparse
import difflib
import hashlib
import json
import posixpath
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent
HEX40 = re.compile(r"[0-9a-f]{40}\Z")
HEX64 = re.compile(r"[0-9a-f]{64}\Z")
TOKEN = re.compile(r"\{\{([a-zA-Z0-9_.]+)\}\}")

def need(condition, message):
    if not condition:
        raise ValueError(message)

def nonempty(value, label):
    need(isinstance(value, str) and bool(value.strip()) and "{{" not in value,
         label + " needs an actual nonempty value")
    return value

def sha(value, label, pattern=HEX40):
    need(isinstance(value, str) and pattern.fullmatch(value) is not None,
         label + " needs an actual full hash")

def integer(value, label):
    need(type(value) is int and value > 0, label + " needs a positive original integer")

def proof(value, label):
    need(isinstance(value, dict), label + " needs an actual evidence-reference object")
    nonempty(value.get("repo_path_or_url"), label + ".repo_path_or_url")
    nonempty(value.get("scope"), label + ".scope")
    sha(value.get("sha256"), label + ".sha256", HEX64)
    if value.get("git_blob") is not None:
        sha(value["git_blob"], label + ".git_blob")

def validate_leaves(rows, specs, context, label):
    need(isinstance(rows, list) and len(rows) == len(specs), label + " exact leaf count")
    expected = {(x["workflow"], x["job_name"]): x for x in specs}
    observed = {(x.get("workflow"), x.get("job_name")) for x in rows}
    need(observed == set(expected) and len(observed) == len(rows), label + " exact unique labels")
    ids = set()
    for row in rows:
        spec = expected[(row["workflow"], row["job_name"])]
        role = spec["source_role"]
        need(row.get("source_role") == role, label + " source role differs from fixed workflow/job contract")
        for key in ("run_id", "job_id", "attempt"):
            integer(row.get(key), label + "." + key)
        need(row["job_id"] not in ids, label + " duplicate job ID")
        ids.add(row["job_id"])
        need(row.get("conclusion") == "success", label + " requires every leaf success")
        proof(row.get("original_evidence"), label + ".original_evidence")
        if label == "source":
            need(row.get("event_name") == "pull_request", "source actual PR event")
            need(row.get("event_head_sha") == context["head_sha"], "source actual event head differs")
            proof(row.get("event_evidence"), "source.event_evidence")
        if role == "no_checkout":
            for key in ("checkout_sha", "checkout_tree", "checkout_evidence", "workflow_execution_sha"):
                need(row.get(key) is None, "Curios must not invent " + key)
            need(row.get("reviewed_workflow_blob") == spec["reviewed_workflow_blob"],
                 "Curios reviewed workflow bytes differ")
            need(row.get("reviewed_workflow_source_sha") == context["head_sha"],
                 "Curios reviewed workflow source is not the qualified head")
            proof(row.get("reviewed_workflow_evidence"), "Curios.reviewed_workflow_evidence")
            continue
        expected_sha = (context["source_sha"] if role == "release" else
                        context["executed_merge_sha"] if role == "merge" else context["head_sha"])
        expected_tree = context["source_tree"] if role == "release" else context["tree"]
        need(row.get("checkout_sha") == expected_sha, label + " checkout source differs")
        need(row.get("checkout_tree") == expected_tree, label + " checkout tree differs")
        proof(row.get("checkout_evidence"), label + ".checkout_evidence")
        if role == "head_and_base":
            need(row.get("base_checkout_sha") == context["base_sha"], "delivery actual base checkout differs")
            need(row.get("base_checkout_tree") == context["base_tree"], "delivery actual base tree differs")
            proof(row.get("base_checkout_evidence"), "delivery.base_checkout_evidence")

def validate(receipt):
    need(receipt.get("schema") == 1, "receipt schema")
    need(receipt.get("document_state") == "READY_FOR_FINALIZATION",
         "document_state must be READY_FOR_FINALIZATION after actual receipts")
    nonempty(receipt.get("completed_date_toronto"), "completed_date_toronto")
    contract = json.loads((ROOT / "receipt-contract.json").read_text())
    source, release, activation, scope = (receipt[k] for k in ("source", "release", "activation", "scope"))
    need(source.get("state") == "accepted", "source is not accepted")
    for key in ("head_sha", "tree", "base_sha", "base_tree", "executed_merge_sha",
                "executed_merge_tree", "merged_main_sha", "merged_main_tree"):
        sha(source.get(key), "source." + key)
    need(source["tree"] == source["merged_main_tree"] == source["executed_merge_tree"],
         "source qualified/executed/merged tree differs")
    need(source.get("executed_merge_parents") == [source["base_sha"], source["head_sha"]],
         "source executed merge ordered parents differ")
    proof(source.get("identity_evidence"), "source.identity_evidence")
    nonempty(source.get("pull_request_url"), "source.pull_request_url")
    nonempty(source.get("accepted_at_utc"), "source.accepted_at_utc")
    need(source.get("required_leaf_count") == 21, "source expected count")
    validate_leaves(source.get("leaves"), contract["required_source_leaves"], source, "source")

    need(release.get("state") == "published", "release is not published")
    need(release.get("version") == "0.6.0-alpha.2", "target version requires separate review")
    for key in ("source_sha", "source_tree", "main_sha_at_publication", "main_tree_at_publication",
                "direct_tag_target", "target_commitish"):
        sha(release.get(key), "release." + key)
    need(release["source_tree"] == source["tree"] == release["main_tree_at_publication"],
         "qualified/release/publication main tree mismatch")
    need(release["direct_tag_target"] == release["source_sha"] == release["target_commitish"],
         "actual direct tag/release target mismatch")
    need(release.get("tag") == "huntersgates-v" + release["version"], "actual release tag")
    need(release.get("branch") == "release/huntersgates-v" + release["version"], "actual release branch")
    for key in ("url", "published_at_utc"):
        nonempty(release.get(key), "release." + key)
    for key in ("release_id", "run_id", "attempt"):
        integer(release.get(key), "release." + key)
    need(release.get("required_prerequisite_count") == 12, "release expected count")
    need(release.get("event_name") == "push" and release.get("event_head_sha") == release["source_sha"],
         "release actual push/source binding")
    proof(release.get("event_evidence"), "release.event_evidence")
    validate_leaves(release.get("prerequisites"), contract["required_release_prerequisites"],
                    release, "release")
    for row in release["prerequisites"]:
        need(row["run_id"] == release["run_id"] and row["attempt"] == release["attempt"],
             "release prerequisites not bound to the same actual run/attempt")
        need(row["checkout_sha"] == release["source_sha"], "release prerequisite checkout source mismatch")
    publisher = release["publisher"]
    need(publisher.get("job_name") == "publish-prerelease" and publisher.get("conclusion") == "success",
         "publisher did not pass")
    integer(publisher.get("job_id"), "publisher.job_id")
    proof(publisher.get("original_evidence"), "publisher.original_evidence")
    for label in ("addon", "checksums"):
        asset = release[label]
        for key in ("filename", "download_url"):
            nonempty(asset.get(key), "release." + label + "." + key)
        integer(asset.get("size_bytes"), "release." + label + ".size_bytes")
        integer(asset.get("api_asset_id"), "release." + label + ".api_asset_id")
        sha(asset.get("sha256"), "release." + label + ".sha256", HEX64)
        need(asset.get("api_digest") == "sha256:" + asset["sha256"], "public asset API digest mismatch")
        proof(asset.get("independent_download_evidence"), "release." + label + ".independent_download_evidence")
    need(release["addon"]["filename"] == "huntersgates-" + release["version"] + ".jar", "addon filename")
    need(release["checksums"]["filename"] == "SHA256SUMS", "checksums filename")
    for key in ("public_assets_are_exactly_jar_and_checksums", "checksum_exact_line_verified",
                "public_bytes_equal_build_receipt"):
        need(release.get(key) is True, "release." + key + " is not verified")
    proof(release.get("build_receipt"), "release.build_receipt")

    need(activation.get("state") == "accepted", "activation is not accepted")
    for key in ("definition_head_sha", "definition_tree", "executed_merge_sha", "merged_main_sha",
                "merged_main_tree", "manifest_blob", "lock_blob"):
        sha(activation.get(key), "activation." + key)
    need(activation["definition_tree"] == activation["merged_main_tree"], "activation merge tree mismatch")
    need(activation.get("pack_version") == release["version"], "active pack version mismatch")
    need(activation.get("lock_schema") == 3, "active definition must be schema3")
    need(activation.get("archive_counts") == {"curseforge":13, "external":2, "first_party":1, "total":16},
         "active top-level archive composition mismatch")
    for key in ("pull_request_url", "merged_at_utc"):
        nonempty(activation.get(key), "activation." + key)
    for key in ("original_ten_curseforge_pins_preserved", "six_overrides_preserved",
                "first_party_pin_matches_independent_public_download", "production_source_preserved_from_qualified_release"):
        need(activation.get(key) is True, "activation." + key + " is not verified")
    proof(activation.get("finalizer_receipt"), "activation.finalizer_receipt")
    server = activation["server"]
    need(server.get("workflow") == ".github/workflows/compatibility.yml"
         and server.get("job_name") == "compatibility" and server.get("conclusion") == "success",
         "actual released-pack server gate")
    for key in ("run_id", "job_id", "attempt"):
        integer(server.get(key), "server." + key)
    sha(server.get("definition_sha"), "server.definition_sha")
    need(server.get("definition_tree") == activation["definition_tree"], "server definition tree")
    need(server.get("released_addon_sha256") == release["addon"]["sha256"], "server actual released addon")
    need(server.get("installed_archive_count") == 16, "server actual installed archive count")
    for key in ("boot_passed", "tick_passed", "save_passed", "shutdown_passed"):
        need(server.get(key) is True, "server." + key + " has not passed")
    proof(server.get("original_result_evidence"), "server.original_result_evidence")
    proof(server.get("installed_archive_manifest"), "server.installed_archive_manifest")
    windows = activation["windows"]
    need(windows.get("workflow") == ".github/workflows/delivery-smoke.yml"
         and windows.get("job_name") == "upgrade" and windows.get("conclusion") == "success",
         "actual Windows delivery gate")
    for key in ("run_id", "job_id", "attempt"):
        integer(windows.get(key), "windows." + key)
    sha(windows.get("previous_definition_sha"), "windows.previous_definition_sha")
    need(windows.get("candidate_definition_sha") == activation["definition_head_sha"], "Windows candidate definition")
    need(windows["previous_definition_sha"] != windows["candidate_definition_sha"], "Windows distinct old/new definition")
    need(windows.get("released_addon_sha256") == release["addon"]["sha256"], "Windows actual released addon")
    proof(windows.get("original_job_log"), "windows.original_job_log")
    proof(windows.get("terminal_api_evidence"), "windows.terminal_api_evidence")
    rows = windows.get("checkpoints")
    labels = contract["required_windows_original_log_checkpoints"]
    need(isinstance(rows,list) and [x.get("exact_pass_label") for x in rows] == labels, "Windows five exact original checkpoints")
    for row in rows:
        need(row.get("passed") is True, "Windows checkpoint missing/failed")
        integer(row.get("original_log_line"), "Windows original checkpoint line")

    for key in ("delivered_features", "verified_scope_summary", "unexercised_conditional_branches"):
        nonempty(scope.get(key), "scope." + key)
    need(scope.get("artifact_runestone_target_entries") == 225, "target-set scope changed")
    need(scope.get("all_225_manually_playtested") is False and scope.get("human_playtest_claimed") is False
         and scope.get("automated_native_key_input") is True, "manual/automated scope changed")
    ranked = scope["ranked_fixture"]
    need(ranked.get("controlled_combat_damage") is True and ranked.get("actual_portal_entry") is False,
         "ranked-fixture scope changed; review the template instead of relabeling it")
    proof(ranked.get("original_evidence"), "ranked fixture original evidence")
    evidence = receipt["evidence"]
    target = nonempty(evidence.get("final_receipt_repo_path"), "evidence.final_receipt_repo_path")
    need(target.startswith("docs/") and ".." not in target.split("/") and not target.startswith("/"),
         "final receipt must have a real repository-relative docs path")
    for key in ("source_ledger", "release_receipt", "activation_receipt"):
        proof(evidence.get(key), "evidence." + key)

def rel_link(s, from_docs=True):
    return s if "://" in s or not from_docs else posixpath.relpath(s, "docs")

def field(receipt, name):
    if name == "evidence.final_receipt_docs_path":
        return rel_link(receipt["evidence"]["final_receipt_repo_path"])
    if name == "source.gate_rows":
        out = ["| Source leaf | Exact run / job | Original evidence |", "| --- | --- | --- |"]
        for row in receipt["source"]["leaves"]:
            label = row["workflow"].rsplit("/",1)[-1] + " / " + row["job_name"]
            job = "https://github.com/anjo7778/Hunters-and-Gates/actions/runs/" + str(row["run_id"]) + "/job/" + str(row["job_id"])
            evidence = rel_link(row["original_evidence"]["repo_path_or_url"])
            out.append("| " + label + " | [PASS " + str(row["run_id"]) + " / " + str(row["job_id"]) +
                       "](" + job + ") | [retained record](" + evidence + ") |")
        return "\n".join(out)
    value = receipt
    for part in name.split("."):
        value = value[part]
    need(isinstance(value,(str,int)) and not isinstance(value,bool), "non-scalar template value: " + name)
    return str(value)

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--receipt", required=True, type=Path)
    ap.add_argument("--output", type=Path)
    ap.add_argument("--validate-only", action="store_true")
    args = ap.parse_args()
    receipt = json.loads(args.receipt.read_text())
    validate(receipt)
    plan = json.loads((ROOT / "replacement-plan.json").read_text())
    before, after = {}, {}
    for path, expected in plan["target_files"].items():
        b = (ROOT / "baseline" / path).read_bytes()
        got = hashlib.sha1(b"blob " + str(len(b)).encode() + b"\0" + b).hexdigest()
        need(got == expected, "baseline changed: " + path)
        before[path] = b.decode()
        template = (ROOT / "templates" / (path + ".template")).read_text()
        after[path] = TOKEN.sub(lambda m:field(receipt,m.group(1)), template)
        need("{{" not in after[path], "unresolved placeholder: " + path)
    if args.validate_only:
        print(json.dumps({"mechanical_receipt_validation":"passed",
              "limits":"This does not independently verify the supplied originals and does not publish documents."}))
        return
    need(args.output is not None, "--output must name an isolated draft directory")
    out = args.output.resolve()
    need(not out.exists(), "refusing to overwrite an existing output directory")
    need("/hunters-and-gates/" not in str(out).lower() + "/", "refusing a repository checkout output")
    out.mkdir(parents=True)
    for path, text in after.items():
        p=out/path; p.parent.mkdir(parents=True,exist_ok=True); p.write_text(text)
    patch = "".join("".join(difflib.unified_diff(before[p].splitlines(True), after[p].splitlines(True),
                      fromfile="a/"+p,tofile="b/"+p,n=3)) for p in before)
    (out/"final-documentation.patch").write_text(patch)
    print(json.dumps({"written_to":str(out),"files":len(after),
          "limits":"Isolated draft only. Root must review actual references and diff before canonical changes."}))

if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, TypeError) as error:
        raise SystemExit("NOT FINALIZABLE: " + str(error))

