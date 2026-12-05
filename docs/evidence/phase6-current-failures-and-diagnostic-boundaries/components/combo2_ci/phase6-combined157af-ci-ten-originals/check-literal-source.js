function verifyTenSavedLogs(G,I,L){
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);let count=0;const gates=[];
 function ok(v,n){count++;if(!v)throw Error(n);gates.push(n);}
 const HEAD="157af49f3f8073843c6bb5a89d70df3dc34ec2a5",MERGE="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f",BASE="86bfb6838065cc5703cf5fb989d1bc70b76e7c15";
 const expected=[["city-order-3",47501304718,145615714876],["city-order-23",47501304718,145615714864],["modern-order-24",47501304718,145615714977],["modern-order-29",47501304718,145615714874],["city-disabled",47501304718,145615714879],["compatibility",47501304584,145615714070],["currency",47501304603,145615714279],["history",47501304621,145615714694],["delivery",47501304624,145615714398],["curios",47501304560,145615713833]];
 ok(L.source.head===HEAD&&L.source.test_merge===MERGE&&L.source.base===BASE,"exact current head/merge/base");
 ok(L.source.allocation_registry==="ebc8a00abc42b5f9161d833ebfd44dfaf820d5e7","exclusive allocation registry");
 ok(L.rows.length===10&&eq(L.rows.map(r=>[r.lane,r.run_id,r.job_id]),expected),"exact ten lane/run/job tuples");
 const identities={};for(const [sha,body]of Object.entries(I)){const id=G.identity(body);ok(id.git_blob===sha,"complete input blob "+sha);identities[sha]=id;}
 const ledger=JSON.parse(I[L.custody_ledger.git_blob]);
 ok(eq(identities[L.custody_ledger.git_blob],L.custody_ledger),"pre-analysis ledger identity");
 ok(ledger.original_requests_consumed===10&&ledger.original_logs_preserved===10&&ledger.original_requests_failed===0,"all ten consumed once/preserved and zero failures");
 function span(raw,s,n){
  const lines=raw.match(/[^\n]*\n|[^\n]+$/g)||[];
  ok(s.line_start>=1&&s.line_end_inclusive<=lines.length&&s.line_start<=s.line_end_inclusive,n+" valid full-line range");
  const prefix=lines.slice(0,s.line_start-1).join(""),actual=lines.slice(s.line_start-1,s.line_end_inclusive).join("");
  ok(actual===s.raw_utf8,n+" original literal bytes/line endings");
  ok(eq(G.identity(actual),s.identity),n+" literal complete identity");
  ok(G.utf8(prefix).length===s.start_byte&&G.utf8(prefix+actual).length===s.end_byte_exclusive,n+" exact UTF-8 offsets");
 }
 const outcomes=[];
 for(const r of L.rows){
  const raw=I[r.original_log_identity.git_blob],t=JSON.parse(I[r.terminal_identity.git_blob]),c=JSON.parse(I[r.custody_identity.git_blob]),intent=JSON.parse(I[r.intent]),spent=JSON.parse(I[r.consumed_marker]),row=ledger.rows.find(x=>x.lane===r.lane),spentRow=spent.rows.find(x=>x.lane===r.lane);
  ok(eq(identities[r.original_log_identity.git_blob],r.original_log_identity),r.lane+" complete unmodified original hash/bytes");
  ok(eq(identities[r.terminal_identity.git_blob],r.terminal_identity)&&eq(identities[r.custody_identity.git_blob],r.custody_identity),r.lane+" terminal/custody full identity");
  ok(t.job.id===r.job_id&&t.job.run_id===r.run_id&&t.run.id===r.run_id,r.lane+" actual exact run and job");
  ok(t.run.head_sha===HEAD&&t.run.event==="pull_request"&&t.run.run_attempt===1,r.lane+" exact current PR head/event/attempt");
  ok(t.run.pull_requests.some(pr=>pr.number===206&&pr.head.sha===HEAD&&pr.base.sha===BASE),r.lane+" exact PR head/base association");
  ok(t.job.status==="completed"&&t.job.conclusion==="success",r.lane+" actual terminal successful job");
  ok(!t.job.steps.some(s=>["failure","cancelled","timed_out"].includes(s.conclusion)),r.lane+" no failed/cancelled/timed-out named step");
  ok(eq(t.job.steps.map(x=>({number:x.number,name:x.name,status:x.status,conclusion:x.conclusion})),r.actual_steps),r.lane+" complete actual step statuses preserved");
  ok(c.original_endpoint_calls===1&&c.retry_or_alternate_calls===0&&(r.lane==="curios" ? !Object.prototype.hasOwnProperty.call(c,"transport_error")&&c.response_classification.original_log_available===true : c.transport_error===null),r.lane+" one endpoint and no retry/error");
  ok(eq(c.original_log,r.original_log_identity)&&c.full_readback.complete&&c.full_readback.exact_string&&c.full_readback.utf8_hash_verified&&c.full_readback.bom_preserved,r.lane+" full unmodified readback before analysis");
  ok(c.analysis_started===false&&c.intent===r.intent&&c.consumed_before_endpoint===r.consumed_marker&&c.terminal_metadata===r.terminal_identity.git_blob,r.lane+" durable custody order binding");
  ok(intent.job_id===r.job_id&&intent.run_id===r.run_id&&intent.allowed_requests===1&&intent.no_retry_or_alternate&&intent.no_zip_request,r.lane+" exact bounded intent");
  ok(spentRow.original_log_consumed===true&&spentRow.state==="CONSUMED_before_single_original_request"&&spentRow.original_log_identity===null,r.lane+" durable consumed marker precedes saved original");
  ok(row.original_log_consumed&&row.state==="preserved_complete_original_readback"&&eq(row.original_log_identity,r.original_log_identity),r.lane+" final ledger preservation");
  ok(/^\uFEFF?\d{4}-\d\d-\d\dT/.test(raw),r.lane+" timestamped original with untouched optional BOM");
  for(const s of r.segments)span(raw,s,r.lane+"/"+s.name);
  const field=n=>{const s=r.segments.find(x=>x.name===n);if(!s)throw Error(n);return s.raw_utf8;};
  if(r.checkout_role==="merge")ok(field("checkout").includes("log -1 --format=%H")&&field("checkout").split("\n").some(x=>x.replace(/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{7}Z /,"")===MERGE),r.lane+" actual checkout git-log output is merge, not only command text");
  else if(r.checkout_role==="head_and_base"){
   ok(field("head_checkout_role").includes("path: candidate")&&field("base_checkout_role").includes("path: previous"),"delivery distinct checkout paths");
   ok(field("head_checkout_result").split("\n").some(x=>x.replace(/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{7}Z /,"").replace(/\r$/,"")===HEAD)&&field("base_checkout_result").split("\n").some(x=>x.replace(/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{7}Z /,"").replace(/\r$/,"")===BASE),"delivery actual exact head and base outputs");
  }else ok(r.checkout_role==="no_checkout"&&r.expected_checkout_source===null&&!raw.includes("actions/checkout@")&&!I[r.canonical_workflow_blob].includes("actions/checkout"),"Curios no checkout or source-execution claim");
  const s=L.source_inputs.find(s=>s.path===r.canonical_workflow);
  ok(s.identity.git_blob===r.canonical_workflow_blob&&s.job_spans.some(x=>x.name===r.canonical_job),r.lane+" complete canonical job source included");
  let v=null;
  if(r.complete_selected_JSON){
   const j=r.complete_selected_JSON;span(raw,j,r.lane+"/complete JSON");
   const parts=j.raw_utf8.replace(/\n$/,"").split("\n").map(x=>x.replace(/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{7}Z /,""));
   if(r.lane==="curios"){ok(parts[0].startsWith("HG_CURIOS_AUDIT "),"Curios exact actual marker");parts[0]=parts[0].slice("HG_CURIOS_AUDIT ".length);}
   const text=parts.join("\n");ok(text===j.json_text&&eq(JSON.parse(text),j.value),r.lane+" complete separately derived JSON value matches literal");
   v=j.value;
  }
  if(/^city-order-/.test(r.lane)){
   ok(field("rendered_result").includes("HUNTERS_GATES_CITY_AUDIT_PASSED: seed "+r.seed+", 467 checks, 6 screenshots, 196 ordered FULL requests"),r.lane+" exact rendered marker");
   ok(field("strict_verifier").includes("Verified seed "+r.seed+": two fresh normal worlds, reversed regional discovery, 98 matching full-height chunks, 196 explicit FULL requests and six actual screenshots."),r.lane+" actual strict verifier outcome");
   outcomes.push({lane:r.lane,scope:"city terrain/order acceptance as reported by strict hosted verifier",seed:r.seed,checks:467,screenshots:6,matching_full_height_chunks:98,full_requests:196});
  }else if(/^modern-order-/.test(r.lane)){
   ok(field("forward_result").includes("HUNTERS_GATES_MODERN_SMOKE_PASSED: 122 checks, 1 screenshots")&&field("reverse_result").includes("HUNTERS_GATES_MODERN_SMOKE_PASSED: 122 checks, 1 screenshots"),r.lane+" both actual rendered results");
   ok(field("forward_command").includes(":runModernOrderForward")&&field("reverse_command").includes(":runModernOrderReverse"),r.lane+" separate original generation commands");
   ok(v.status==="passed"&&v.seed===r.seed&&v.source_commit===MERGE&&v.differences.length===0,r.lane+" strict comparison status/source/no differences");
   ok(v.compared_chunks===(r.seed===24?226:238)&&v.full_height_blocks_per_world===(r.seed===24?22216704:23396352),r.lane+" exact complete chunk/block counts");
   ok(v.independent_worlds.length===2&&v.independent_worlds[0]!==v.independent_worlds[1]&&Object.keys(v.identities).length===5,r.lane+" independent worlds and five plan identity classes");
   for(const k of ["forward","reverse"])ok(v.native_feature_ordering[k].failed===false&&v.native_feature_ordering[k].held_features===0&&v.native_feature_ordering[k].held_tickets===0&&v.native_feature_ordering[k].admitted_features===v.native_feature_ordering[k].completed_features,r.lane+" retained "+k+" terminal feature counts");
   outcomes.push({lane:r.lane,scope:"two rendered order runs plus complete hosted comparison",seed:r.seed,checks_per_world:122,screenshots_per_world:1,compared_chunks:v.compared_chunks,full_height_blocks_per_world:v.full_height_blocks_per_world,differences:0});
  }else if(r.lane==="city-disabled"){
   ok(v.status==="diagnostic_completed"&&v.city_audit_acceptance===false&&v.source_identity===MERGE,"disabled-city remains diagnostic without city acceptance");
   ok(v.differing_hash_chunks===97&&v.differing_count_chunks===97&&v.different_block_ids===61&&v.feature_pipeline_equal===true&&v.base_height_samples_equal===true,"disabled-city exact observed differences and equalities");
   outcomes.push({lane:r.lane,...v});
  }else if(r.lane==="compatibility"){
   ok(field("unit_outcome").includes("Ran 841 tests in 152.778s")&&/Z OK\n/.test(field("unit_outcome")),"compatibility complete unit summary");
   ok(v.status==="pass"&&v.commit===MERGE&&v.minecraft==="1.21.1"&&v.neoforge==="21.1.259"&&Object.keys(v.stages).length===5&&Object.values(v.stages).every(x=>x==="pass"),"compatibility complete five-stage server result");
   ok(v.client_gameplay==="not_tested"&&v.mods.length===11,"compatibility retains client limit and eleven listed mods");
   outcomes.push({lane:r.lane,unit_tests:841,server_stages:v.stages,client_gameplay:v.client_gameplay,reported_mods:v.mods.length});
  }else if(r.lane==="currency"){
   ok(field("runtime_command").includes("-PgameTestFilter=currencyCandidateReadOnlyNeverChangesNativeWallet"),"currency exact original one-case filter");
   ok(field("diagnostic_scope").includes("HG_DIAGNOSTIC_ONLY: 1 of 1011 native tests selected")&&field("diagnostic_scope").includes("this is not a full acceptance run"),"currency explicit filtered scope");
   ok(field("native_one_case_result").includes("All 1 required tests passed")&&field("build_result").includes("BUILD SUCCESSFUL"),"currency one native case and build complete");
   outcomes.push({lane:r.lane,selected_tests:1,registry_count_in_this_profile:1011,full_native_acceptance:false});
  }else if(r.lane==="history"){
   const s=field("whole_original_smoke_commands_and_thirteen_results"),lines=s.split("\n");
   ok(lines.filter(x=>/Z (?:Phase .*|History .*|Chronicle .*|Expanded .*|Story .*|Regional .*|Guild .*|City .*|Hunter .*).*smoke passed/.test(x)).length===13,"history all thirteen actual smoke messages");
   outcomes.push({lane:r.lane,standalone_smoke_programs:13,scope:"independent Java 21 model programs; not native gameplay"});
  }else if(r.lane==="delivery"){
   const s=field("head_base_bindings_and_five_results");ok(s.split("\n").filter(x=>/Z PASS: /.test(x)).length===5,"delivery five actual checkpoints");
   ok(s.includes("OLD_SHA: "+BASE)&&s.includes("NEW_SHA: "+HEAD),"delivery original head/base environment");
   ok(s.includes("packlib.py git blob: 30975695503c6c91a8e39ff98be6fd88c225478c")&&s.includes("patch_automobility.py git blob: f27c0d6c30d84d1767613b17f83eeb331c5e3f44"),"delivery actual shared-library identities");
   outcomes.push({lane:r.lane,checkpoints:5,scope:"Windows published-pack install/update/rollback/resync/missing-addon repair with exact head/base definitions"});
  }else{
   ok(v.size===410690&&v.sha256==="a45df2125c26219974aba7507ffc9afe7b83acc941a386af3faacb1cc0056fde"&&v.mod.version==="9.5.1+1.21.1","Curios exact audited binary/version");
   ok(v.projectID===309927&&v.fileID===6529130&&v.dependencies.length===2,"Curios exact upstream IDs/dependencies");
   for(const token of ["getCuriosInventory(","getStacksHandler(","isSlotActive(","getStacks(","getSlots(","getStackInSlot(","setStackInSlot("])ok(field("complete_actual_metadata_and_signature_results").includes(token),"Curios actual javap signature "+token);
   outcomes.push({lane:r.lane,scope:"exact upstream metadata and public-signature audit only; no checkout or gameplay execution",bytes:v.size,sha256:v.sha256,version:v.mod.version});
  }
 }
 for(const s of L.source_inputs){ok(eq(G.identity(I[s.identity.git_blob]),s.identity),"whole source identity "+s.path);for(const x of s.job_spans)span(I[s.identity.git_blob],x,s.path+"/"+x.name);}
 ok(L.rows.reduce((n,r)=>n+r.original_log_identity.size_bytes,0)===4111356,"all ten original decoded UTF-8 bytes total 4,111,356");
 return {schema:1,kind:"combined157af_ten_original_logs_literal_source_outcome_proof",checks_passed:count,checks:gates,original_count:10,original_bytes:4111356,all_ten_jobs_terminal_success:true,outcomes,input_identities:identities,source_binding_scope:"Actual source/merge role is bound by original checkout literals, terminal PR metadata and the existing complete generated-merge proof. This checker hashes seven previously preserved full canonical workflows; it does not request fresh trees or artifacts.",execution_scope:"Pure text/hash/JSON analysis of fully saved originals only. No original endpoint, native execution, archive acquisition, qualification-reader factory, hosted-log framing parser or verifier replay.",whole_head_acceptance:false};
}
