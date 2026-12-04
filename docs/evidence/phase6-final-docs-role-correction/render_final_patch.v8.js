function createPhase6DocumentationRenderer(dependencies) {
  "use strict";
  const {identity, utf8} = dependencies;
  // Pure V8: no filesystem, network, repository mutation or acceptance execution.
  // The Python predecessor is a separate language; this function does not evaluate it.
  const CONTRACT_BLOB = "2a52ab23de20d19d5cc95c095ac969268115b186";
  const PLAN_BLOB = "62e5390e4e9d0b05129db3bde3d522495b01e622";
  const TEMPLATE_BLOBS = {
    "README.md": "172f85a862f83469754c7a82e5f98a3b3b9c60d9",
    "WORK_CONTINUATION.md": "0bcada9ed3c327f8470655a8509c1e820ca699f1",
    "docs/PHASE6_NATIVE_COMPLETION_STATUS.md": "7017451537b72601d5bdad786a48a3ad99a942ad",
    "docs/RELEASING.md": "b2e719f8fccb81b74fc2f00d12d8c2d7c760536b",
    "docs/ROADMAP.md": "cf3e5cdad424c1ea5151ae1a56239bbe32ab81da"
  };
  const HEX40 = /^[0-9a-f]{40}$/;
  const HEX64 = /^[0-9a-f]{64}$/;
  const TOKEN = /\{\{([a-zA-Z0-9_.]+)\}\}/g;
  const LIMIT = "Mechanical presence, identity and consistency validation only. Root must review actual original receipts; no publication or canonical write occurs.";
  function need(condition, message) { if (!condition) throw new Error("NOT FINALIZABLE: " + message); }
  need(typeof identity === "function" && typeof utf8 === "function", "verified digest/UTF8 callbacks required");
  function object(x, label) { need(x !== null && typeof x === "object" && !Array.isArray(x), label + " object required"); return x; }
  function nonempty(x, label) { need(typeof x === "string" && x.trim().length > 0 && !x.includes("{{"), label + " needs an actual nonempty value"); return x; }
  function sha(x, label, pattern = HEX40) { need(typeof x === "string" && x.length === (pattern === HEX64 ? 64 : 40) && pattern.test(x), label + " needs an actual full hash"); }
  function integer(x, label) { need(Number.isSafeInteger(x) && x > 0, label + " needs a positive original integer"); }
  function proof(x, label) {
    object(x, label);
    nonempty(x.repo_path_or_url, label + ".repo_path_or_url");
    nonempty(x.scope, label + ".scope");
    sha(x.sha256, label + ".sha256", HEX64);
    if (x.git_blob != null) sha(x.git_blob, label + ".git_blob");
  }
  function pinnedJSON(text, expected, label) {
    need(typeof text === "string" && identity(text).git_blob === expected, label + " immutable bytes differ");
    return JSON.parse(text);
  }
  function key(row) { return row.workflow + "\0" + row.job_name; }
  function validateLeaves(rows, specs, context, label) {
    need(Array.isArray(rows) && rows.length === specs.length, label + " exact leaf count");
    const expected = new Map(specs.map(x => [key(x), x]));
    const observed = new Set(rows.map(key));
    need(expected.size === specs.length && observed.size === rows.length &&
      [...observed].every(x => expected.has(x)), label + " exact unique labels");
    const ids = new Set();
    for (const row of rows) {
      const spec = expected.get(key(row)), role = spec.source_role;
      need(["merge", "head", "head_and_base", "no_checkout", "release"].includes(role), "unknown fixed source role");
      need(row.source_role === role, label + " source role differs from fixed workflow/job contract");
      for (const k of ["run_id", "job_id", "attempt"]) integer(row[k], label + "." + k);
      need(!ids.has(row.job_id), label + " duplicate job ID"); ids.add(row.job_id);
      need(row.conclusion === "success", label + " requires every leaf success");
      proof(row.original_evidence, label + ".original_evidence");
      if (label === "source") {
        need(row.event_name === "pull_request", "source actual PR event");
        need(row.event_head_sha === context.head_sha, "source actual event head differs");
        proof(row.event_evidence, "source.event_evidence");
      }
      if (role === "no_checkout") {
        for (const k of ["checkout_sha", "checkout_tree", "checkout_evidence", "workflow_execution_sha"])
          need(row[k] == null, "Curios must not invent " + k);
        need(row.reviewed_workflow_blob === spec.reviewed_workflow_blob, "Curios reviewed workflow bytes differ");
        need(row.reviewed_workflow_source_sha === context.head_sha, "Curios reviewed workflow source is not the qualified head");
        proof(row.reviewed_workflow_evidence, "Curios.reviewed_workflow_evidence");
        continue;
      }
      const expectedSha = role === "release" ? context.source_sha : role === "merge" ? context.executed_merge_sha : context.head_sha;
      const expectedTree = role === "release" ? context.source_tree : context.tree;
      need(row.checkout_sha === expectedSha, label + " checkout source differs");
      need(row.checkout_tree === expectedTree, label + " checkout tree differs");
      proof(row.checkout_evidence, label + ".checkout_evidence");
      if (role === "head_and_base") {
        need(row.base_checkout_sha === context.base_sha, "delivery actual base checkout differs");
        need(row.base_checkout_tree === context.base_tree, "delivery actual base tree differs");
        proof(row.base_checkout_evidence, "delivery.base_checkout_evidence");
      }
    }
  }
  function validateReceipt(receipt, contractText) {
    object(receipt, "receipt");
    const contract = pinnedJSON(contractText, CONTRACT_BLOB, "receipt contract");
    need(receipt.schema === 1, "receipt schema");
    need(receipt.document_state === "READY_FOR_FINALIZATION", "document_state must be READY_FOR_FINALIZATION after actual receipts");
    nonempty(receipt.completed_date_toronto, "completed_date_toronto");
    const source = object(receipt.source, "source"), release = object(receipt.release, "release"),
      activation = object(receipt.activation, "activation"), scope = object(receipt.scope, "scope");
    need(source.state === "accepted", "source is not accepted");
    for (const k of ["head_sha", "tree", "base_sha", "base_tree", "executed_merge_sha", "executed_merge_tree", "merged_main_sha", "merged_main_tree"])
      sha(source[k], "source." + k);
    need(source.tree === source.merged_main_tree && source.tree === source.executed_merge_tree,
      "source qualified/executed/merged tree differs");
    need(Array.isArray(source.executed_merge_parents) && source.executed_merge_parents.length === 2 &&
      source.executed_merge_parents[0] === source.base_sha && source.executed_merge_parents[1] === source.head_sha,
      "source executed merge ordered parents differ");
    proof(source.identity_evidence, "source.identity_evidence");
    nonempty(source.pull_request_url, "source.pull_request_url");
    nonempty(source.accepted_at_utc, "source.accepted_at_utc");
    need(source.required_leaf_count === 21, "source expected count");
    validateLeaves(source.leaves, contract.required_source_leaves, source, "source");

    need(release.state === "published", "release is not published");
    need(release.version === "0.6.0-alpha.2", "target version requires separate review");
    for (const k of ["source_sha", "source_tree", "main_sha_at_publication", "main_tree_at_publication", "direct_tag_target", "target_commitish"])
      sha(release[k], "release." + k);
    need(release.source_tree === source.tree && source.tree === release.main_tree_at_publication,
      "qualified/release/publication main tree mismatch");
    need(release.direct_tag_target === release.source_sha && release.source_sha === release.target_commitish,
      "actual direct tag/release target mismatch");
    need(release.tag === "huntersgates-v" + release.version, "actual release tag");
    need(release.branch === "release/huntersgates-v" + release.version, "actual release branch");
    for (const k of ["url", "published_at_utc"]) nonempty(release[k], "release." + k);
    for (const k of ["release_id", "run_id", "attempt"]) integer(release[k], "release." + k);
    need(release.required_prerequisite_count === 12, "release expected count");
    need(release.event_name === "push" && release.event_head_sha === release.source_sha, "release actual push/source binding");
    proof(release.event_evidence, "release.event_evidence");
    validateLeaves(release.prerequisites, contract.required_release_prerequisites, release, "release");
    for (const row of release.prerequisites) {
      need(row.run_id === release.run_id && row.attempt === release.attempt, "release prerequisites not bound to the same actual run/attempt");
      need(row.checkout_sha === release.source_sha, "release prerequisite checkout source mismatch");
    }
    const publisher = object(release.publisher, "publisher");
    need(publisher.job_name === "publish-prerelease" && publisher.conclusion === "success", "publisher did not pass");
    integer(publisher.job_id, "publisher.job_id");
    proof(publisher.original_evidence, "publisher.original_evidence");
    for (const label of ["addon", "checksums"]) {
      const asset = object(release[label], "release." + label);
      for (const k of ["filename", "download_url"]) nonempty(asset[k], "release." + label + "." + k);
      integer(asset.size_bytes, "release." + label + ".size_bytes");
      integer(asset.api_asset_id, "release." + label + ".api_asset_id");
      sha(asset.sha256, "release." + label + ".sha256", HEX64);
      need(asset.api_digest === "sha256:" + asset.sha256, "public asset API digest mismatch");
      proof(asset.independent_download_evidence, "release." + label + ".independent_download_evidence");
    }
    need(release.addon.filename === "huntersgates-" + release.version + ".jar", "addon filename");
    need(release.checksums.filename === "SHA256SUMS", "checksums filename");
    for (const k of ["public_assets_are_exactly_jar_and_checksums", "checksum_exact_line_verified", "public_bytes_equal_build_receipt"])
      need(release[k] === true, "release." + k + " is not verified");
    proof(release.build_receipt, "release.build_receipt");

    need(activation.state === "accepted", "activation is not accepted");
    for (const k of ["definition_head_sha", "definition_tree", "executed_merge_sha", "merged_main_sha", "merged_main_tree", "manifest_blob", "lock_blob"])
      sha(activation[k], "activation." + k);
    need(activation.definition_tree === activation.merged_main_tree, "activation merge tree mismatch");
    need(activation.pack_version === release.version, "active pack version mismatch");
    need(activation.lock_schema === 3, "active definition must be schema3");
    const counts = object(activation.archive_counts, "activation.archive_counts");
    need(Object.keys(counts).length === 4 && counts.curseforge === 13 && counts.external === 2 &&
      counts.first_party === 1 && counts.total === 16, "active top-level archive composition mismatch");
    for (const k of ["pull_request_url", "merged_at_utc"]) nonempty(activation[k], "activation." + k);
    for (const k of ["original_ten_curseforge_pins_preserved", "six_overrides_preserved", "first_party_pin_matches_independent_public_download", "production_source_preserved_from_qualified_release"])
      need(activation[k] === true, "activation." + k + " is not verified");
    proof(activation.finalizer_receipt, "activation.finalizer_receipt");
    const server = object(activation.server, "server");
    need(server.workflow === ".github/workflows/compatibility.yml" && server.job_name === "compatibility" &&
      server.conclusion === "success", "actual released-pack server gate");
    for (const k of ["run_id", "job_id", "attempt"]) integer(server[k], "server." + k);
    sha(server.definition_sha, "server.definition_sha");
    need(server.definition_tree === activation.definition_tree, "server definition tree");
    need(server.released_addon_sha256 === release.addon.sha256, "server actual released addon");
    need(server.installed_archive_count === 16, "server actual installed archive count");
    for (const k of ["boot_passed", "tick_passed", "save_passed", "shutdown_passed"])
      need(server[k] === true, "server." + k + " has not passed");
    proof(server.original_result_evidence, "server.original_result_evidence");
    proof(server.installed_archive_manifest, "server.installed_archive_manifest");
    const windows = object(activation.windows, "windows");
    need(windows.workflow === ".github/workflows/delivery-smoke.yml" && windows.job_name === "upgrade" &&
      windows.conclusion === "success", "actual Windows delivery gate");
    for (const k of ["run_id", "job_id", "attempt"]) integer(windows[k], "windows." + k);
    sha(windows.previous_definition_sha, "windows.previous_definition_sha");
    need(windows.candidate_definition_sha === activation.definition_head_sha, "Windows candidate definition");
    need(windows.previous_definition_sha !== windows.candidate_definition_sha, "Windows distinct old/new definition");
    need(windows.released_addon_sha256 === release.addon.sha256, "Windows actual released addon");
    proof(windows.original_job_log, "windows.original_job_log");
    proof(windows.terminal_api_evidence, "windows.terminal_api_evidence");
    const rows = windows.checkpoints, labels = contract.required_windows_original_log_checkpoints;
    need(Array.isArray(rows) && rows.length === labels.length && rows.every((x, i) => x.exact_pass_label === labels[i]),
      "Windows five exact original checkpoints");
    for (const row of rows) {
      need(row.passed === true, "Windows checkpoint missing/failed");
      integer(row.original_log_line, "Windows original checkpoint line");
    }

    for (const k of ["delivered_features", "verified_scope_summary", "unexercised_conditional_branches"])
      nonempty(scope[k], "scope." + k);
    need(scope.artifact_runestone_target_entries === 225, "target-set scope changed");
    need(scope.all_225_manually_playtested === false && scope.human_playtest_claimed === false &&
      scope.automated_native_key_input === true, "manual/automated scope changed");
    const ranked = object(scope.ranked_fixture, "ranked fixture");
    need(ranked.controlled_combat_damage === true && ranked.actual_portal_entry === false,
      "ranked-fixture scope changed; review the template instead of relabeling it");
    proof(ranked.original_evidence, "ranked fixture original evidence");
    const evidence = object(receipt.evidence, "evidence");
    const target = nonempty(evidence.final_receipt_repo_path, "evidence.final_receipt_repo_path");
    need(target.startsWith("docs/") && !target.split("/").includes("..") && !target.startsWith("/"),
      "final receipt must have a real repository-relative docs path");
    for (const k of ["source_ledger", "release_receipt", "activation_receipt"]) proof(evidence[k], "evidence." + k);
    return {mechanical_receipt_validation: "passed", limits: LIMIT};
  }
  function relativeDocsLink(path) {
    if (path.includes("://")) return path;
    const parts = path.split("/").filter(x => x && x !== ".");
    const normalized = [];
    for (const x of parts) {
      if (x === ".." && normalized.length && normalized[normalized.length - 1] !== "..") normalized.pop();
      else normalized.push(x);
    }
    if (normalized[0] === "docs") return normalized.slice(1).join("/") || ".";
    return "../" + normalized.join("/");
  }
  function field(receipt, name) {
    if (name === "evidence.final_receipt_docs_path") return relativeDocsLink(receipt.evidence.final_receipt_repo_path);
    if (name === "source.gate_rows") {
      const out = ["| Source leaf | Exact run / job | Original evidence |", "| --- | --- | --- |"];
      for (const row of receipt.source.leaves) {
        const label = row.workflow.split("/").pop() + " / " + row.job_name;
        const job = "https://github.com/anjo7778/Hunters-and-Gates/actions/runs/" + row.run_id + "/job/" + row.job_id;
        const evidence = relativeDocsLink(row.original_evidence.repo_path_or_url);
        out.push("| " + label + " | [PASS " + row.run_id + " / " + row.job_id + "](" + job + ") | [retained record](" + evidence + ") |");
      }
      return out.join("\n");
    }
    let value = receipt;
    for (const part of name.split(".")) value = value[part];
    need(typeof value === "string" || Number.isSafeInteger(value), "non-scalar template value: " + name);
    return String(value);
  }
  function lines(text) { return text.match(/[^\n]*\n|[^\n]+$/g) || []; }
  function byteOffsetToChar(text, desired) {
    let bytes = 0, chars = 0;
    for (const ch of text) {
      if (bytes === desired) return chars;
      const cp = ch.codePointAt(0);
      need(!(cp >= 0xD800 && cp <= 0xDFFF), "unpaired surrogate in immutable input");
      bytes += cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4;
      chars += ch.length;
      need(bytes <= desired || bytes - (cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4) >= desired,
        "span splits a UTF8 code point");
    }
    need(bytes === desired, "byte offset outside baseline"); return chars;
  }
  function preparePlan(planText, baselines) {
    const plan = pinnedJSON(planText, PLAN_BLOB, "replacement plan");
    need(Object.keys(plan.target_files).length === 5 && plan.operations.length === 15 &&
      plan.protected_regions.length === 9 && plan.placeholders.length === 19, "fixed draft scope differs");
    const observedTokens = new Set();
    const prepared = {};
    for (const [path, expected] of Object.entries(plan.target_files)) {
      const before = baselines[path];
      need(typeof before === "string" && identity(before).git_blob === expected, "baseline changed: " + path);
      const ops = plan.operations.filter(x => x.path === path).sort((a, b) => a.start_byte - b.start_byte);
      let last = 0, template = "", cursor = 0;
      const converted = [];
      for (const op of ops) {
        need(op.baseline_git_blob === expected && op.start_byte >= last && op.end_byte_exclusive >= op.start_byte,
          "overlapping or rebound span: " + op.id);
        const start = byteOffsetToChar(before, op.start_byte), end = byteOffsetToChar(before, op.end_byte_exclusive);
        need(before.slice(start, end) === op.old_text && identity(op.old_text).sha256 === op.old_text_sha256,
          "original span changed: " + op.id);
        for (const match of op.replacement_template.matchAll(TOKEN)) observedTokens.add(match[1]);
        template += before.slice(cursor, start) + op.replacement_template;
        converted.push({...op, start_char: start, end_char: end});
        cursor = end; last = op.end_byte_exclusive;
      }
      template += before.slice(cursor);
      need(identity(template).git_blob === TEMPLATE_BLOBS[path], "planned template bytes differ: " + path);
      prepared[path] = {before, template, operations: converted};
    }
    need(observedTokens.size === 19 && plan.placeholders.every(x => observedTokens.has(x)), "19 exact placeholder names differ");
    const regions = [];
    for (const region of plan.protected_regions) {
      const data = prepared[region.path], baselineLines = lines(data.before);
      const start = baselineLines.slice(0, region.baseline_lines[0] - 1).join("").length;
      const original = baselineLines.slice(region.baseline_lines[0] - 1, region.baseline_lines[1]).join("");
      const end = start + original.length, got = identity(original);
      need(got.size_bytes === region.bytes && got.sha256 === region.sha256, "protected baseline region differs: " + region.reason);
      need(data.operations.every(op => op.end_char <= start || op.start_char >= end),
        "planned edit overlaps protected region: " + region.reason);
      regions.push({...region, start_char: start, end_char: end, original});
    }
    return {plan, prepared, regions};
  }
  function fullFilePatch(path, before, after) {
    const a = lines(before), b = lines(after);
    function marked(items, marker) {
      return items.map(line => marker + line + (line.endsWith("\n") ? "" : "\n\\ No newline at end of file\n")).join("");
    }
    return "--- a/" + path + "\n+++ b/" + path + "\n@@ -1," + a.length + " +1," + b.length + " @@\n" +
      marked(a, "-") + marked(b, "+");
  }
  function renderDraft({receipt, contractText, planText, baselines}) {
    const validation = validateReceipt(receipt, contractText);
    const {plan, prepared, regions} = preparePlan(planText, baselines);
    const files = {}, span_edits = [], protected_regions = [];
    let patch = "";
    for (const [path, data] of Object.entries(prepared)) {
      let cursor = 0, after = "";
      const renderedOps = [];
      for (const op of data.operations) {
        const replacement = op.replacement_template.replace(TOKEN, (_, name) => field(receipt, name));
        need(!replacement.includes("{{"), "unresolved placeholder: " + op.id);
        after += data.before.slice(cursor, op.start_char) + replacement; cursor = op.end_char;
        renderedOps.push({...op, replacement});
        span_edits.push({id: op.id, path, start_byte: op.start_byte, end_byte_exclusive: op.end_byte_exclusive,
          old_text: op.old_text, old_text_sha256: op.old_text_sha256, replacement, replacement_identity: identity(replacement)});
      }
      after += data.before.slice(cursor);
      need(after === data.template.replace(TOKEN, (_, name) => field(receipt, name)), "span/template rendering differs: " + path);
      need(!after.includes("{{"), "unresolved placeholder: " + path);
      for (const region of regions.filter(x => x.path === path)) {
        let delta = 0;
        for (const op of renderedOps) if (op.end_char <= region.start_char)
          delta += op.replacement.length - (op.end_char - op.start_char);
        need(after.slice(region.start_char + delta, region.end_char + delta) === region.original,
          "protected output changed: " + region.reason);
        protected_regions.push({path, reason: region.reason, bytes: region.bytes, sha256: region.sha256, preserved: true});
      }
      files[path] = {content: after, ...identity(after)};
      patch += fullFilePatch(path, data.before, after);
    }
    return {state: "UNPUBLISHED_RENDERED_DRAFT", validation, baseline_commit: plan.baseline_commit,
      baseline_tree: plan.baseline_tree, files, span_edits, protected_regions,
      patch, patch_identity: identity(patch),
      patch_format: "Valid full-file unified hunks; the compact exact 15-span edits are also returned separately.",
      limits: LIMIT};
  }
  function inspectTemplateInputs({planText, baselines}) {
    const {plan, prepared, regions} = preparePlan(planText, baselines);
    return {state: "UNPUBLISHED_TEMPLATE_INPUTS_ONLY", files: Object.entries(prepared).map(([path, x]) =>
      ({path, baseline: identity(x.before), template: identity(x.template)})),
      span_count: plan.operations.length, placeholder_names: plan.placeholders,
      protected_regions: regions.map(x => ({path: x.path, bytes: x.bytes, sha256: x.sha256, reason: x.reason})),
      limits: "No actual receipt was filled, no final document rendered, and no canonical write occurred."};
  }
  return Object.freeze({validateReceipt, inspectTemplateInputs, renderDraft});
}
