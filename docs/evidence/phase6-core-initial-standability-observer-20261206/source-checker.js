function checkInitialStandabilitySources(input, G) {
  const checks = [];
  function ok(name, yes) { if (!yes) throw new Error(name); checks.push(name); }
  const expected = {
    helper: "9bf6133219bdb8044a6c9f190628159d2f5f7402",
    targets: "8ccac72d09e8d8b6af553c6c09cb8ee7cd875f26",
    combat: "73b5a1c5ae48d19b78341c3050224072942b96ed",
    fixture: "fb65378beee2e70a28e8936377d95d7a509f30c8",
    base_targets: "476de68a0b597f9bfac6e6ef6e0145bb6f64f176",
    base_combat: "0c02e9bfac0325fd81cb2ff3720f0597306dc6df",
    base_fixture: "20d185b9eb119f73d64054209d195798aa3f29c9",
    derivation: "b2418cb50963856c8a7c47a46bfa8448e7877f17"
  };
  for (const [key, sha] of Object.entries(expected)) {
    const r = input[key];
    ok(key + ":readback", r.full_readback === true);
    ok(key + ":identity", JSON.stringify(G.identity(r.raw)) === JSON.stringify(r.identity));
    ok(key + ":pin", r.identity.git_blob === sha);
  }
  const d = JSON.parse(input.derivation.raw);
  ok("four_files", d.files.length === 4);
  ok("nine_sequential_spans", d.files.reduce((n, f) => n + f.edits.length, 0) === 9 && d.sequential_utf16_indices === true);
  const rawBySHA = new Map(Object.values(input).filter(x => x && typeof x.raw === "string").map(x => [x.identity.git_blob, x.raw]));
  for (const f of d.files) {
    let raw = f.base ? rawBySHA.get(f.base.git_blob) : "";
    const original = raw;
    ok(f.path + ":base_available", typeof raw === "string");
    for (const [n, e] of f.edits.entries()) {
      ok(f.path + ":forward_span:" + n, raw.slice(e.index, e.index + e.old.length) === e.old);
      raw = raw.slice(0, e.index) + e.new + raw.slice(e.index + e.old.length);
    }
    ok(f.path + ":whole_forward", raw === rawBySHA.get(f.after.git_blob));
    for (const [n, e] of f.edits.slice().reverse().entries()) {
      ok(f.path + ":inverse_span:" + n, raw.slice(e.index, e.index + e.new.length) === e.new);
      raw = raw.slice(0, e.index) + e.old + raw.slice(e.index + e.new.length);
    }
    ok(f.path + ":whole_inverse", raw === original);
  }
  function balanced(s, at, open, close) {
    let depth = 0, quote = "", line = false, block = false;
    for (let i = at; i < s.length; i++) {
      const c = s[i], n = s[i + 1];
      if (line) { if (c === "\n") line = false; continue; }
      if (block) { if (c === "*" && n === "/") { block = false; i++; } continue; }
      if (quote) { if (c === "\\") i++; else if (c === quote) quote = ""; continue; }
      if (c === "/" && n === "/") { line = true; i++; continue; }
      if (c === "/" && n === "*") { block = true; i++; continue; }
      if (c === '"' || c === "'") { quote = c; continue; }
      if (c === open) depth++;
      else if (c === close) { depth--; if (depth === 0) return i; }
    }
    throw new Error("unclosed");
  }
  function body(raw, marker) {
    const start = raw.indexOf(marker);
    ok("unique_method:" + marker, start >= 0 && raw.indexOf(marker, start + marker.length) < 0);
    const a = raw.indexOf("{", start), b = balanced(raw, a, "{", "}");
    return raw.slice(a + 1, b);
  }
  function args(s) {
    const out = []; let start = 0;
    for (let i = 0; i < s.length; i++) {
      if (s[i] === "(") i = balanced(s, i, "(", ")");
      else if (s[i] === "[") i = balanced(s, i, "[", "]");
      else if (s[i] === "{") i = balanced(s, i, "{", "}");
      else if (s[i] === ",") { out.push(s.slice(start, i)); start = i + 1; }
    }
    out.push(s.slice(start)); return out;
  }
  function erase(s) {
    const kept = {level:1, body:1, feet:1, predicate:2, bodyArgument:1,
      terrainPredicate:2, chunk:3, unavailableNeighbour:1, supportWrite:1};
    const re = /(?:com\.huntersandgates\.platform\.)?StandableObservation\.(level|body|feet|predicate|bodyArgument|terrainPredicate|chunk|unavailableNeighbour|supportWrite)\s*\(/;
    while (true) {
      const m = re.exec(s); if (!m) break;
      const a = m.index + m[0].length - 1, b = balanced(s, a, "(", ")");
      const p = args(s.slice(a + 1, b)); const chosen = p[kept[m[1]]];
      ok("identity_argument:" + m[1], typeof chosen === "string");
      s = s.slice(0, m.index) + chosen.trim() + s.slice(b + 1);
    }
    const m = /\bobserveInitialStandableReturn\s*\(/.exec(s);
    if (m) {
      const a = m.index + m[0].length - 1, b = balanced(s, a, "(", ")");
      const p = args(s.slice(a + 1, b));
      s = s.slice(0, m.index) + p[1].trim() + s.slice(b + 1);
    }
    return s;
  }
  function tokens(s) {
    const out = []; let quote = "";
    for (let i = 0; i < s.length; i++) {
      const c = s[i];
      if (quote) { out.push(c); if (c === "\\") out.push(s[++i]); else if (c === quote) quote = ""; }
      else if (c === '"' || c === "'") { quote = c; out.push(c); }
      else if (!/\s/.test(c)) out.push(c);
    }
    return out.join("");
  }
  function withoutFrame(s, entry, ending) {
    const a = s.indexOf(entry); ok("entry_frame", a >= 0);
    s = s.slice(0, a) + s.slice(a + entry.length);
    const b = s.lastIndexOf(ending); ok("ending_frame", b >= 0);
    return s.slice(0, b) + s.slice(b + ending.length);
  }
  const targetMarker = "public static boolean standable(";
  let target = erase(body(input.targets.raw, targetMarker));
  target = withoutFrame(target,
    "\n        var observation = StandableObservation.enter(actor, destination);\n        try {",
    "        } finally {\n            StandableObservation.end(observation);\n        }");
  ok("entire_standable_erasure_tokens", tokens(target) === tokens(body(input.base_targets.raw, targetMarker)));
  const combatMarker = "public static boolean isLoadedAndUnobstructed(";
  let combat = erase(body(input.combat.raw, combatMarker));
  combat = withoutFrame(combat,
    "\n        var observation = com.huntersandgates.platform.StandableObservation.enterBody(level, context, box);\n        try {",
    "        } finally {\n            com.huntersandgates.platform.StandableObservation.endBody(observation);\n        }");
  combat = combat.replace("new LoadedTerrain(level, observation)", "new LoadedTerrain(level)");
  ok("entire_body_helper_erasure_tokens", tokens(combat) === tokens(body(input.base_combat.raw, combatMarker)));
  for (const marker of ["boolean areaAvailable(", "@Override public BlockState getBlockState("]) {
    ok("entire_terrain_erasure:" + marker, tokens(erase(body(input.combat.raw, marker))) === tokens(body(input.base_combat.raw, marker)));
  }
  const fixtureMarker = "public static void nativeTournamentReturnMovesOnlyAfterSectionTraversal(";
  let fixture = erase(body(input.fixture.raw, fixtureMarker));
  fixture = withoutFrame(fixture,
    "            var initialObservation = com.huntersandgates.platform.StandableObservation.begin(f.actor, destination);\n            try {",
    "            } finally {\n                publishInitialStandability(initialObservation, false, false, start, destination);\n            }");
  ok("entire_original_fixture_erasure_tokens", tokens(fixture) === tokens(body(input.base_fixture.raw, fixtureMarker)));
  const lateStart = input.base_fixture.raw.indexOf("    /** Original normal-return operands only;");
  const lateEnd = input.base_fixture.raw.indexOf("    private static final class Fixture", lateStart);
  ok("entire_existing_late_observation_exact", input.fixture.raw.includes(input.base_fixture.raw.slice(lateStart, lateEnd)));
  ok("entire_fixture_lifecycle_exact", input.fixture.raw.endsWith(input.base_fixture.raw.slice(lateEnd)));
  const t = input.targets.raw, c = input.combat.raw, h = input.helper.raw, f = input.fixture.raw;
  const sb = body(t, targetMarker);
  for (const [literal,count] of [["actor.level()",1],["actor.getBoundingBox()",1],["actor.position()",1],
      ["destination.lengthSqr()",1],["feet.below()",3],["level.hasChunkAt(",1],
      ["level.containsAnyLiquid(",1],["level.getBlockState(",1],[".isFaceSturdy(",1]]) {
    ok("original_count:" + literal, sb.split(literal).length - 1 === count);
  }
  ok("helper_no_native_queries_or_mutators", !/\.(getChunkNow|getChunkSource|getBoundingBox|getEntity|getBlockState|hasChunkAt|containsAnyLiquid|isFaceSturdy|setPos|setBlock|teleportTo|startRiding|position|level)\s*\(/.test(h));
  ok("helper_no_locks_or_threads_started", !/\bsynchronized\b|\.start\s*\(|Executors|new Thread\s*\(/.test(h));
  ok("exact_actor_destination_binding", h.includes("scope.actor != actor || scope.destination != destination"));
  ok("declined_nested_capture", h.includes("|| scope.trace.entered) return null;"));
  ok("explicit_original_body_argument_arm", t.includes("StandableObservation.bodyArgument(observation, body)"));
  ok("exact_body_receiver_level_and_object", h.includes("scope.actor != actor || scope.level != level || expected != body"));
  ok("body_arm_consumed_before_binding", h.indexOf("trace.bodyArmed = false;",h.indexOf("public static Trace enterBody")) < h.indexOf("scope.actor != actor || scope.level != level || expected != body"));
  ok("fixed_predicate_count11", /private static final String\[\] NAMES = \{/.test(h) && h.includes("new boolean[NAMES.length]"));
  ok("bounded_count_saturation", h.includes("if (value == Integer.MAX_VALUE) { trace.saturated = true; return value; }"));
  ok("first_missing_only", h.includes("if (!trace.firstMissingChunk)"));
  ok("scope_checks_current_thread_and_token", h.includes("scope.thread == Thread.currentThread() && CURRENT.get() == scope"));
  const finish = body(h,"public static Map<String, Object> finish(");
  ok("publication_consumed_before_map", finish.indexOf("scope.publicationClaimed = true;") < finish.indexOf("new LinkedHashMap"));
  ok("finish_no_throw_finally_release", finish.includes("catch (Throwable unavailable)") && finish.includes("finally {\n            release(scope);"));
  const release = body(h,"private static void release(");
  ok("native_refs_cleared_before_tls_restore", release.indexOf("scope.actor = null;") < release.indexOf("CURRENT.get() == scope"));
  ok("parent_thread_cleared_before_tls_restore", release.indexOf("scope.parent = null;") < release.indexOf("CURRENT.get() == scope") && release.indexOf("scope.thread = null;") < release.indexOf("CURRENT.get() == scope"));
  ok("release_no_throw", release.includes("catch (Throwable unavailable)"));
  ok("closed_parent_never_restored", release.includes("parent == null || parent.closed || parent.thread != Thread.currentThread()"));
  ok("stale_parent_not_retained_at_begin", body(h,"public static Scope begin(").includes("if (parent != null && (parent.closed || parent.thread != Thread.currentThread())) parent = null;"));
  ok("outer_original_return_available", finish.includes('"original_call_returned", originalReturned') && finish.includes('"original_call_result", originalReturned ? originalValue : null'));
  ok("no_claim_scope_ended_is_normal", finish.includes('"body_helper_scope_ended"') && !finish.includes('"body_helper_completed_normally"'));
  ok("no_added_BlockPos_getters", !/\.get[XYZ]\s*\(/.test(h));
  ok("view_fallback_is_decision_counter", finish.includes('"original_view_unavailable_neighbour_decisions"'));
  ok("serializer_preserves_nulls", f.includes("new com.google.gson.GsonBuilder().setPrettyPrinting().serializeNulls().create()"));
  ok("full_output8192", f.includes("if (bytes.length > 8192 || longLine)"));
  ok("full_line512", f.includes("boolean longLine = json.lines().anyMatch(line -> line.length() > 512);"));
  ok("refusal_explicit", f.includes('refusal.put("status", "refused");') && f.includes('refusal.put("reason", "payload_bound");'));
  ok("exact_commit_or_null", f.includes('commit.matches("[0-9a-f]{40}") ? commit : null'));
  ok("fixed_two_profiles", f.includes('case "gametest-world" -> "full";') && f.includes('case "gametest-without-society" -> "without-society";'));
  ok("new_fixed_sidecar", f.includes('profile + "-tournament-initial-standability-observation.json"'));
  ok("sidecar_readback_exact", f.includes("java.util.Arrays.equals(bytes, java.nio.file.Files.readAllBytes(path))"));
  ok("publication_no_throw", body(f,"private static void publishInitialStandability(").includes("catch (Throwable unavailable) {}"));
  ok("identity_return_no_throw", body(f,"private static boolean observeInitialStandableReturn(").includes("return original;"));
  return {schema:1,status:"PASS_SOURCE_ONLY_NO_JAVA_EXECUTION",checks:checks.length,check_names:checks,
    source_pins:expected,limits:["Full source reversal and original token-sequence erasure; no Java compiler/runtime or native query was invoked.",
      "Generic CollisionGetter native internals remain outside this source proof; the original returned Boolean and view fallback decisions are observed only.",
      "No guarantee of capture under observer failure; flags and absent output retain that distinction."]};
}

