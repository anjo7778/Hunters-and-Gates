(function verifyModern42ActualSavedContent(inputs,H){
"use strict";
const expected=[
  {
    "role": "inspection.json",
    "size_bytes": 30790,
    "sha256": "e5f40661ef0a1178ae52ec8079fb5adf5551af2ab1b709a64601d7da22dc4ba3",
    "git_blob": "8c4ed1c23e49858064dd45ffb4b3b75068236942"
  },
  {
    "role": "full-native.xml",
    "size_bytes": 133151,
    "sha256": "f7cad9dce03f6d0da5a38dc39b86fa5fc1bc03e15c0ac8e41d0dd285eb77010f",
    "git_blob": "49695bfd1f20d1fee47e46fb1db4a3a5e2e09b99"
  },
  {
    "role": "source.json",
    "size_bytes": 160,
    "sha256": "647958382cb235158d94825be59104c113707cd4d439b56f1cad93110982e05a",
    "git_blob": "9dd14f645335d189434eff5d82c6016886aed41e"
  },
  {
    "role": "full-arsenal-player-lifecycle-observation.json",
    "size_bytes": 4707,
    "sha256": "59c88b57195deb89db03128d3b6a32264e54def7d29241268b5f09abf565278f",
    "git_blob": "c0bb31ebdcee2c2946eca269be0eeca2c6345c36"
  },
  {
    "role": "full-roadside-recovery-entity-promotion.json",
    "size_bytes": 2575,
    "sha256": "491df159a67e1047c9bdcddd65a62895095227d6e792e96c93444a32e18b28d6",
    "git_blob": "56dd426aa09b97ef62857d221575affbd410d492"
  },
  {
    "role": "full-residence-entity-promotion.json",
    "size_bytes": 2459,
    "sha256": "57d1aa6452ad5e92d0d450943a56be45726be2d999cc5381d557a5bac2595ac7",
    "git_blob": "2dca5010a71a6a9f1b5a6cdffc1a78ffea8b5a26"
  },
  {
    "role": "full-terrain-cost.json",
    "size_bytes": 301,
    "sha256": "86ff03dae77da8063f1c62d69cf6270b1c2b99f97f5b6e2a5115da2d2ddc1fe6",
    "git_blob": "b18b9b737a15aa030c3b76927d7773193ad8db18"
  },
  {
    "role": "full-coarse-survey-cost.json",
    "size_bytes": 1069,
    "sha256": "f2b86f524d71f5ba5eaad006fb3b905ad1b113256bd3f0065941b6d20c450f50",
    "git_blob": "3c7c7de2c1e75d070dba53ea30843de2175be068"
  },
  {
    "role": "full-weapon-funds-observations.log",
    "size_bytes": 65217,
    "sha256": "de4d535c7c1f97f7c699470609c908656788a4ef42b1be25bc28eca253adb824",
    "git_blob": "8b896c769207c992a41526e3934a532289967839"
  },
  {
    "role": "weapon-funds-retention.json",
    "size_bytes": 1305,
    "sha256": "444f6c0e24eb9bebe8c497ecf338d62dd077ac363d39c94b7ecd3b1681218e4b",
    "git_blob": "02615509cea1383faeb39e9076473cf99a3118a3"
  },
  {
    "role": "source:promotion_helper",
    "size_bytes": 38003,
    "sha256": "584278b35a96b516dc13e4db969d98dbb6506463211f12403ca140d11cfbd655",
    "git_blob": "2fcd47e14ade14cdf367dd7df40b3d6515a3b292"
  },
  {
    "role": "source:roadside_fixture",
    "size_bytes": 24153,
    "sha256": "54313aca035bbb4207a9e4cacfb2b75ac838af3860e9b11ecb4b66f98d9e01d6",
    "git_blob": "b50f040b57b192378a0ccea568cc4aa75fe09a7d"
  },
  {
    "role": "source:residence_fixture",
    "size_bytes": 123642,
    "sha256": "c76482bf97ac1551f8b2350e639c71229e5f4999fd375c2804ecc630108f0d8a",
    "git_blob": "5d354e84ad0e0703b2e5c5b77c967971bdbb27ee"
  },
  {
    "role": "source:executed_wrapper",
    "size_bytes": 6783,
    "sha256": "cc10bdfe5b93bdbc9590eef0a87981f462879f2e264327710bf8793dab9546ff",
    "git_blob": "edcfa7d2e0828ec3225ba6139e415a102f10d0b5"
  },
  {
    "role": "analysisLiteral",
    "size_bytes": 55419,
    "sha256": "c3ab2edc8b33a69860f7df1e7758126360f9c42eeebacd7d5974131a3d49c8bf",
    "git_blob": "45a9ebb4586bb2759ae430638a69e41105b447c4"
  },
  {
    "role": "recovery",
    "size_bytes": 20421,
    "sha256": "96a41dd0e48fb6b92284fcd0d968184cdffe0c11877474cb4e597ced98f22909",
    "git_blob": "3fb2fb2ffaa4a9073bcb8ffaf8c6d4ebf78751fc"
  },
  {
    "role": "transport",
    "size_bytes": 109679,
    "sha256": "39f43574e4b26f8029e8547ddd1da78d1d82432e38317c7acf58608f18665cc9",
    "git_blob": "468b283b8ee457649dd20831b44b87a9e38dd965"
  },
  {
    "role": "binary_readback_limitation",
    "size_bytes": 1306,
    "sha256": "b0789434fb2ce6a7d95fb6097c04ecc3c5747feea2dd6aa5e193234e9fa6681c",
    "git_blob": "4a62fb406e97f7a49adfb230e24f659cfa622672"
  }
];
const checks=[];const ok=(name,condition)=>{if(!condition)throw Error(name);checks.push(name);};
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const obj=role=>JSON.parse(inputs[role]);
for(const row of expected){const value=inputs[row.role];ok("input present "+row.role,typeof value==="string");const got=H.identity(value);ok("full bytes/SHA256/Git "+row.role,got.size_bytes===row.size_bytes&&got.sha256===row.sha256&&got.git_blob===row.git_blob);}
function parseActualJUnit(xml){
 const tokens=[...xml.matchAll(/<[^>]*>/g)],stack=[],cases=[],suites=[];let end=0,declarations=0;
 function unescape(s){return s.replace(/&(#x[0-9a-fA-F]+|#[0-9]+|amp|lt|gt|quot|apos);/g,(all,x)=>x[0]==="#"?String.fromCodePoint(x[1]==="x"?parseInt(x.slice(2),16):Number(x.slice(1))):({amp:"&",lt:"<",gt:">",quot:'"',apos:"'"})[x]);}
 function attrs(s){const a={},m=[...s.matchAll(/([A-Za-z_][A-Za-z0-9_.:-]*)="([^"]*)"/g)];let p=0;for(const x of m){if(s.slice(p,x.index).trim()!=="")throw Error("attribute gap");if(Object.hasOwn(a,x[1])||/[<>]/.test(x[2])||/&(?!#x[0-9a-fA-F]+;|#[0-9]+;|amp;|lt;|gt;|quot;|apos;)/.test(x[2]))throw Error("attribute syntax");a[x[1]]=unescape(x[2]);p=x.index+x[0].length;}if(s.slice(p).trim())throw Error("attribute remainder");return a;}
 for(const x of tokens){if(xml.slice(end,x.index).trim())throw Error("non-whitespace XML text");const token=x[0];end=x.index+token.length;
 if(token.startsWith("<?xml ")){if(declarations++||stack.length||cases.length||x.index!==0||token!== '<?xml version="1.0" encoding="UTF-8" standalone="no"?>')throw Error("declaration");continue;}
 if(token==="</testsuite>"){if(stack.pop()!=="testsuite")throw Error("suite close");continue;}
 const suite=/^<testsuite(\s[^>]*)?>$/.exec(token);if(suite){const a=attrs(suite[1]||"");stack.push("testsuite");suites.push({attributes:a,start:x.index,end_exclusive:end});continue;}
 const c=/^<testcase(\s[^>]*)\/>$/.exec(token);if(c){if(stack.length!==2)throw Error("case scope");const a=attrs(c[1]);if(!a.name||!a.classname||Object.keys(a).sort().join(",")!=="classname,name,time"||!Number.isFinite(Number(a.time))||Number(a.time)<0)throw Error("case attributes");cases.push({attributes:a,start:x.index,end_exclusive:end,literal:token});continue;}
 throw Error("unexpected XML token "+token.slice(0,80));
 }
 if(xml.slice(end).trim()||stack.length||declarations!==1||suites.length!==2)throw Error("XML completion");
 return{schema:1,scope:"Complete validation of this actual native XML's observed two-suite/self-closing-testcase grammar; no DTD/entity expansion or permissive fallback.",cases,suites,tokens:tokens.length,failure_elements:0,error_elements:0,skipped_elements:0,complete:true};
}
const parsed=parseActualJUnit(inputs["full-native.xml"]);
ok("complete observed XML grammar",parsed.complete&&parsed.tokens===1116&&parsed.suites.length===2);
ok("all 1111 testcase entries",parsed.cases.length===1111);
ok("zero failure/error/skipped elements",parsed.failure_elements===0&&parsed.error_elements===0&&parsed.skipped_elements===0);
const names=parsed.cases.map(x=>x.attributes.classname+"\u0000"+x.attributes.name);
ok("1102 distinct class-name pairs",new Set(names).size===1102);
const expectedCases=[["earnedweaponrolesleadtopaidreturningautonomywithoutrankorsystemgrants","huntersgates:formation_arena","23.583"],["nativeroadsiderecoverypreservesonecargobearingvehicleacrosspaymentclosurereloadandcollection","huntersgates:empty","0.62"],["hiddennativesectionskeepcivilianidentitywithoutallocationorchunkcopy","huntersgates:empty","0.643"]];
for(const [name,classname,time]of expectedCases){const cases=parsed.cases.filter(x=>x.attributes.name===name);ok("exact single report case "+name,cases.length===1&&cases[0].attributes.classname===classname&&cases[0].attributes.time===time);}
ok("original report timestamp",parsed.suites[1].attributes.timestamp==="2026-12-05T12:34:41.085127896Z");
ok("original report time",parsed.suites[1].attributes.time==="835.45");
const source=obj("source.json");ok("actual source commit",source.source_commit==="42f07e78c0ed0fde926e70c55bb56d03585631a9"||source.sourceCommit==="42f07e78c0ed0fde926e70c55bb56d03585631a9");
ok("diagnostic qualification scope",JSON.stringify(source).includes("not canonical qualification"));
const literal=obj("analysisLiteral");
ok("literal source role",literal.source_commit==="42f07e78c0ed0fde926e70c55bb56d03585631a9");
ok("whole seven small originals",literal.whole_small_originals.length===7);
for(const row of literal.whole_small_originals){ok("whole raw literal "+row.name,row.raw===inputs[row.name]);ok("whole literal hash "+row.name,same(H.identity(row.raw),row.identity));}
ok("11 source spans",literal.source_spans.length===11);
for(const row of literal.source_spans){const raw=inputs["source:"+row.role];const lines=raw.match(/[^\n]*\n|[^\n]+$/g)||[];ok("exact source span "+row.role+":"+row.first_line+"-"+row.last_line,lines.slice(row.first_line-1,row.last_line).join("")===row.text);ok("source span identity "+row.role+":"+row.first_line,same(H.identity(row.text),row.literal_identity));ok("whole source identity "+row.role+":"+row.first_line,same(H.identity(raw),row.source));}
for(const row of literal.xml.selected_cases){ok("XML literal bytes "+row.attributes.name,inputs["full-native.xml"].slice(row.start,row.end_exclusive)===row.literal);ok("XML literal hash "+row.attributes.name,same(H.identity(row.literal),row.literal_identity));}
const inspection=obj("inspection.json"),promotion=[];
for(const [fixture,name,starts,keyCount,origin,elapsed,unbound]of [
["roadside-recovery","full-roadside-recovery-entity-promotion.json",89,19,[-4915858,-60,-7307612],236034670n,0],
["residence","full-residence-entity-promotion.json",49,16,[-4915871,-60,-7307574],635701772n,4]]){
const p=obj(name);ok(fixture+" source and kind",p.kind==="original_native_entity_promotion_v1"&&p.source_commit===source.source_commit);
ok(fixture+" exact fixture origin",p.fixture===fixture&&same(p.fixture_origin,origin));
ok(fixture+" original readiness true close",p.close_reason==="original_readiness_true"&&p.predicate_observed===true);
ok(fixture+" predicate starts",p.predicate_starts===starts);
ok(fixture+" exact arm-close nanos",BigInt(p.closed_nano)-BigInt(p.armed_nano)===elapsed);
ok(fixture+" last false fields null",p.first_false_key===null&&p.first_false_entities_loaded===null&&p.first_false_position_entity_ticking===null&&p.first_false_ticking_operand_invoked===false);
ok(fixture+" holder snapshot unavailable",p.terminal_coverage==="current_visible_holder_bridge_unobserved"&&same(p.current_chain_snapshot,{}));
for(const field of ["visible_holder_bridges","updating_holder_bridges","snapshot_attempts","snapshot_refusals","omitted_authored_keys","ambiguous_scope_refusals","owned_frame_refusals","nested_unowned_masks","unassigned_candidate_replacements","capture_errors","shared_hook_errors_since_arm","unassigned_candidates_at_close","owned_frames_at_close"])ok(fixture+" zero "+field,p[field]===0);
ok(fixture+" shared unbound counter",p.shared_unbound_assignments_since_arm===unbound&&p.shared_counters_are_not_per_fixture_causality===true);
ok(fixture+" authored key count",p.authored_key_coverage.length===keyCount);
const keys=[];for(const row of p.authored_key_coverage){const m=/^(-?\d+),(-?\d+)\|1,1,0,1,0,0\|true$/.exec(row);ok(fixture+" exact key counter row "+keys.length,!!m);keys.push(m[1]+","+m[2]);}ok(fixture+" unique authored keys",new Set(keys).size===keyCount);
ok(fixture+" explicit future state limit",p.future_state_scope.includes("normal future completion does not prove a successful ChunkResult"));
ok(fixture+" unchanged source observation bounds",p.limits.output_bytes===32768&&p.limits.authored_keys===64&&p.limits.sequence_inputs===25&&p.limits.unique_terminal_future_states===30);
const selection=inspection.selected_original_exports.find(x=>x.name===name);const actual="full-"+fixture+"-"+origin.join("_")+"-entity-promotion.json";
ok(fixture+" unique original dynamic manifest path",!!selection&&selection.selection_resolution.unique_required===true&&selection.selection_resolution.resolved_original_name===actual&&same(selection.selection_resolution.matched_original_names,[actual]));
promotion.push({fixture,origin,close_reason:p.close_reason,predicate_starts:starts,authored_keys:keyCount,arm_to_close_ns:elapsed.toString(),visible_holder_bridges:0,current_chain_snapshot_available:false,shared_unbound_assignments:unbound});
}
const ph=inputs["source:promotion_helper"];
ok("each predicate resets prior false operands",ph.includes("scope.predicateCalls++; scope.predicateObserved = true; scope.firstFalse = null;")&&ph.includes("scope.failedLoaded = null; scope.failedTicking = null; scope.tickingInvoked = false;"));
ok("only false results fill false-operand state",(ph.match(/if \(live\(scope\) && !value && scope.firstFalse == null\)/g)||[]).length===2);
ok("bridge gates first-false key",ph.includes("if (found.firstFalse == null || found.firstFalse.longValue() != key) return;"));
ok("normal completion qualification encoded",ph.includes("normal future completion does not prove a successful ChunkResult"));
const road=inputs["source:roadside_fixture"],res=inputs["source:residence_fixture"],wf=inputs["source:executed_wrapper"];
ok("roadside truth close before publish",road.indexOf('NativeEntityPromotionObservation.finish(promotion, "original_readiness_true")')<road.indexOf("fixture.publish(helper);"));
ok("roadside existing failure bound",road.includes("++readyTicks[0] >= 180"));
ok("residence existing failure bound",res.includes("++ticks[0]<240"));
ok("residence truth close",res.includes('NativeEntityPromotionObservation.finish(promotion,"original_readiness_true")'));
ok("full original diagnostic command",wf.includes("-ParsenalPlayerLifecycleObservation=true -PnativeEntityPromotionObservation=true :test :runGameTestServer"));
ok("diagnostic full source qualification",wf.includes("Diagnostic original full-profile observations only; not canonical qualification"));
const a=obj("full-arsenal-player-lifecycle-observation.json");
ok("Arsenal actual source/kind/close",a.source_commit===source.source_commit&&a.kind==="arsenal_player_lifecycle_observation_v1"&&a.close_reason==="original_trial_close");
ok("Arsenal original actor",a.original_body.uuid==="e6a9c913-f3b3-4dfd-8362-92e5854959ab"&&a.original_body.entity_id===178&&a.original_body.class==="net.minecraft.server.level.ServerPlayer");
for(const key of ["initial","latest_captured_cast_entry","terminal_before_cleanup"]){const p=a[key];ok("Arsenal observed healthy "+key,p.health===20&&p.alive===true&&p.removed===false&&p.same_level_reference===true&&p.removal_reason===null);}
ok("Arsenal exact ticks/outcomes",a.initial.game_test_tick===0&&a.latest_captured_cast_entry.game_test_tick===22540&&a.terminal_before_cleanup.game_test_tick===22665&&a.terminal_before_cleanup.completed_outcomes===33);
ok("Arsenal no retained unwell observation",a.first_callback_observed_unwell===null);
ok("Arsenal captured bounds",a.counts.boundaries===68191&&a.counts.cast_entries===42&&a.counts.boundary_omitted===0&&a.counts.cast_entries_omitted===0);
for(const field of ["fixture_tick_entry_boundaries","fixture_tick_return_boundaries","fixture_doTick_entry_boundaries","fixture_doTick_return_boundaries"])ok("Arsenal exact "+field,a.counts[field]===22665);
for(const field of ["death_entries","death_capture_attempts","death_capture_omitted","death_normal_captured","death_abrupt_captured","nested_death_masked","removal_entries","removal_capture_attempts","removal_capture_omitted","removal_normal_captured","removal_abrupt_captured","nested_removal_masked","death_completion_unobserved","removal_completion_unobserved","wrong_thread","wrong_world","observer_errors","process_arm_errors","process_overlapping_arms"])ok("Arsenal zero "+field,a.counts[field]===0);
ok("Arsenal empty scoped lifecycle rows",a.death_records.length===0&&a.removal_records.length===0&&a.counts.counter_overflow===false);
ok("Arsenal explicit observation limitations",a.not_observed_scope.includes("not proof of absence")&&a.state_scope.includes("not an atomic snapshot"));
const funds=obj("weapon-funds-retention.json"),full=funds.profiles.full;
ok("funds full file scan",full.source_bytes===27432651&&full.scanned_bytes===full.source_bytes&&full.source_present===true);
ok("funds exact bounded excerpts",full.matched_lines===21&&full.retained_lines===21&&full.retained_bytes===65217&&full.capacity_matches_dropped===0&&full.oversized_matches_dropped===0&&full.partial_line_dropped===false&&full.scan_limit_reached===false);
ok("funds absent profile not executed",funds.profiles["without-society"].source_present===false);
const rec=obj("recovery"),tr=obj("transport"),lim=obj("binary_readback_limitation");
ok("ten whole frames no omissions",rec.frames===10&&rec.omissions===0&&rec.payload_bytes===64907);
ok("all originals before analysis",rec.all_originals_saved_and_full_readback_before_content_analysis===true&&rec.content_analysis_yet===false);
ok("no original endpoint request",rec.original_endpoint_requests_by_this_agent===0&&rec.original_zip_independently_downloaded_by_this_agent===false);
ok("lossless ten payload transport",tr.frames.length===10&&tr.payload_bytes===64907&&tr.all_transported_original_gzip_bytes_verified===true);
ok("binary text readback limitation explicitly preserved",lim.retry_attempted===false&&lim.original_requests===0);
return{schema:1,kind:"modern42_actual_saved_content_static_proof",status:"PASS",checks:checks.length,check_names:checks,inputs:expected,xml:{testcase_entries:1111,distinct_class_name_pairs:1102,failures:0,errors:0,skips:0,report_time:"835.45",report_timestamp:"2026-12-05T12:34:41.085127896Z"},promotion,arsenal:{terminal_tick:22665,completed_outcomes:33,observed_health:20,captured_death_entries:0,captured_removal_entries:0},scope:"Saved-original content/source verification only. No native execution, replay of gameplay, original retrieval, ref mutation, or claim of canonical repair. No re-inflation in this checker."};
})
