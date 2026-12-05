function checkCoreGuardCapturePeer(H,I,manifestRaw){
"use strict";
const checks=[];function ok(v,k){if(!v)throw Error("CORE_GUARD_PEER_"+k);checks.push(k);}const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b),count=(s,t)=>s.split(t).length-1;
ok(H.blob(manifestRaw)==="8a52a88414fd3a799558da8acb9f10da905f3400","authenticated_inputs");
const im=JSON.parse(manifestRaw);for(const[k,id]of Object.entries(im.inputs)){ok(typeof I[k]==="string","present_"+k);ok(same(H.identity(I[k]),id),"full_identity_"+k);}
const d=JSON.parse(I.derivation),map=JSON.parse(I.source_map),contract=JSON.parse(I.contract);
const paths=["addon/src/gameTest/java/com/huntersandgates/test/EntityDepartureGameTests.java","tools/collect_addon_results.py",".github/workflows/phase6-combined157af-tournament-return-observation.yml"];
const bases=[I.base_fixture,I.base_collector,""],news=[I.fixture,I.collector,I.workflow],edits=[2,1,1];
ok(d.files.length===3&&map.files.length===3,"exact_three_paths");let spans=0;
for(let j=0;j<3;j++){const f=d.files[j],b=bases[j],n=news[j];ok(f.path===paths[j]&&f.edits.length===edits[j],"indexed_path_count_"+j);ok(f.base===null?b==="":same(H.identity(b),f.base),"base_identity_"+j);ok(same(H.identity(n),f.candidate),"candidate_identity_"+j);const mr=map.files[j];ok(mr.path===paths[j]&&mr.mode==="100644"&&mr.type==="blob"&&mr.git_blob===H.blob(n)&&mr.size_bytes===H.utf8(n).length&&mr.sha256===H.identity(n).sha256,"source_map_"+j);let v=b;for(let i=0;i<f.edits.length;i++){const e=f.edits[i];ok(v.slice(e.at,e.at+e.before.length)===e.before,"indexed_forward_context_"+j+"_"+i);v=v.slice(0,e.at)+e.after+v.slice(e.at+e.before.length);spans++;}ok(v===n,"indexed_forward_whole_"+j);for(let i=f.edits.length-1;i>=0;i--){const e=f.edits[i];ok(v.slice(e.at,e.at+e.after.length)===e.after,"indexed_reverse_context_"+j+"_"+i);v=v.slice(0,e.at)+e.before+v.slice(e.at+e.after.length);}ok(v===b,"indexed_reverse_whole_"+j);}
ok(spans===4,"four_indexed_spans");
const lines=I.patch.slice(0,-1).split("\n");let p=0,hunks=0;const parsed=[];
while(p<lines.length){const m=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[p++]);ok(!!m&&m[1]===m[2],"unified_file_header_"+parsed.length);const path=m[1];let isNew=false;if(lines[p]==="new file mode 100644"){isNew=true;p++;}ok(lines[p++]===(isNew?"--- /dev/null":"--- a/"+path),"unified_old_header_"+path);ok(lines[p++]==="+++ b/"+path,"unified_new_header_"+path);const hs=[];while(p<lines.length&&!lines[p].startsWith("diff --git ")){const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[p++]);ok(!!h,"unified_hunk_header_"+path+"_"+hs.length);const body=[];while(p<lines.length&&!lines[p].startsWith("@@ ")&&!lines[p].startsWith("diff --git ")){const x=lines[p++];ok(/^[ +\-]/.test(x),"unified_line_prefix_"+p);body.push(x);}const old=body.filter(x=>x[0]!=="+").map(x=>x.slice(1)),next=body.filter(x=>x[0]!=="-").map(x=>x.slice(1));ok(old.length===Number(h[2])&&next.length===Number(h[4]),"unified_hunk_counts_"+path+"_"+hs.length);hs.push({os:Number(h[1]),oc:Number(h[2]),ns:Number(h[3]),nc:Number(h[4]),old,next});hunks++;}parsed.push({path,isNew,hs});}
function apply(raw,hs,rev,label){ok(raw===""||raw.endsWith("\n"),"unified_final_lf_"+label);const xs=raw===""?[]:raw.slice(0,-1).split("\n"),out=[];let at=0;for(let i=0;i<hs.length;i++){const h=hs[i],before=rev?h.next:h.old,after=rev?h.old:h.next,ct=rev?h.nc:h.oc,st=rev?h.ns:h.os,index=ct?st-1:st;ok(index>=at&&same(xs.slice(index,index+ct),before),"unified_exact_context_"+label+"_"+i);out.push(...xs.slice(at,index),...after);at=index+ct;}out.push(...xs.slice(at));return out.length?out.join("\n")+"\n":"";}
ok(parsed.length===3&&hunks===4,"four_unified_hunks_three_paths");for(let j=0;j<3;j++){ok(parsed[j].path===paths[j]&&parsed[j].hs.length===edits[j],"unified_path_count_"+j);ok(apply(bases[j],parsed[j].hs,false,"forward_"+j)===news[j],"unified_forward_whole_"+j);ok(apply(news[j],parsed[j].hs,true,"reverse_"+j)===bases[j],"unified_reverse_whole_"+j);}
const a=I.base_fixture,b=I.fixture;
function guard(s){const start=s.indexOf("boolean safeReturn = ")+21;ok(start>20,"guard_found_"+s.length);return s.slice(start,s.indexOf(";\n",start));}
const oldGuard=guard(a),newGuard=guard(b),expressions=[
["guardDistanceSquared","f.actor.position().distanceToSqr(destination)"],
["guardReturnTagPresent",'f.actor.getPersistentData().contains("huntersgates:tournament_return")'],
["guardPending","EntityDepartureCleanup.pending(f.actor)"],
["guardHealth","f.actor.getHealth()"],
["guardWitnessesPresent","witnesses.stream().noneMatch(Entity::isRemoved)"]];
let stripped=newGuard;const flags=["distanceEvaluated","returnTagEvaluated","pendingEvaluated","healthEvaluated","witnessesEvaluated"];
for(const name of flags){const re=new RegExp("\\("+name+" = true\\)\\s*&&\\s*","g");ok((stripped.match(re)||[]).length===1,"one_true_flag_"+name);stripped=stripped.replace(re,"");}
let previous=-1;for(const[local,expression]of expressions){ok(count(oldGuard,expression)===1&&count(newGuard,expression)===1,"one_original_operand_"+local);const at=newGuard.indexOf(expression);ok(at>previous,"original_operand_order_"+local);previous=at;const capture="("+local+" = "+expression+")";ok(count(stripped,capture)===1,"one_primitive_assignment_"+local);stripped=stripped.replace(capture,expression);}
const normalized=x=>x.replace(/\s+/g," ");ok(normalized(stripped)===normalized(oldGuard),"original_boolean_expression_exact_after_capture_removal");
ok(b.includes("double guardDistanceSquared = Double.NaN;")&&b.includes("float guardHealth = Float.NaN;"),"original_primitive_result_types");
const tailStart='                    } finally {\n                        h.assertTrue(safeReturn,';
function testTail(s){const at=s.indexOf(tailStart),end=s.indexOf("\n    /**",at);return s.slice(at,end);}
ok(testTail(a)===testTail(b),"complete_original_finally_assertion_following_calls_and_cleanup");
ok(b.includes('"Safe departure restores only the owned return, grants no health and preserves other section occupants"'),"original_compound_message");
const protectedStart="    private static List<Object> observationPosition";const suffix=a.slice(a.indexOf(protectedStart));ok(suffix===b.slice(b.indexOf(protectedStart)),"complete_conversion_manager_fixture_lifecycle_suffix");
ok(H.utf8(suffix).length===4173,"protected_suffix_bytes_4173");
ok(a.slice(0,d.files[0].edits[0].at)===b.slice(0,d.files[0].edits[0].at),"all_prior_fixture_setup_unchanged");
ok(count(a,"h.runAfterDelay(1, () -> {")===count(b,"h.runAfterDelay(1, () -> {")&&b.includes('batch = "native_entity_departure", timeoutTicks = 100'),"original_one_tick_delay_hundred_tick_bound");
const observer=b.slice(b.indexOf("    private static void observeTournamentReturnFailure("),b.indexOf(protectedStart));
ok(!/f\.actor|actor\.|\.getUUID\(|\.getHealth\(|\.getPersistentData\(|EntityDepartureCleanup\.|witnesses\.stream\(|witness\.|\.isRemoved\(/.test(observer),"reporter_has_no_entity_guard_rereads");
ok(observer.includes('report.put("guard_completed_normally", true)')&&observer.includes('report.put("operand_reads_are_not_atomic", true)')&&observer.includes('report.put("later_short_circuited_operands_are_unobserved", true)'),"normal_return_and_nonatomic_scope_labels");
for(const flag of flags)ok(observer.includes(flag+" ? "),"explicit_unobserved_null_"+flag);
ok(observer.includes('row.put("value", evaluated ? value : null);')&&observer.includes('row.put("evaluated", evaluated);'),"row_evaluated_and_null_semantics");
ok(observer.includes('"individual witness predicate calls"'),"noneMatch_aggregate_not_individual_witness_claim");
ok(observer.indexOf("if (bytes.length > 8192 || json.lines().anyMatch(line -> line.length() > 512))")<observer.indexOf("java.nio.file.Files.write("),"whole_payload_bound_before_outputs");
ok(observer.includes('case "gametest-world" -> "full";')&&observer.includes('case "gametest-without-society" -> "without-society";')&&observer.includes('directory.resolve(profile + "-tournament-return-failure-observation.json")'),"exact_existing_writer_profiles_paths");
ok(!observer.includes("System.out")&&observer.includes('json.lines().forEach(line -> logger.error("{}", line));'),"LOGGER_literal_line_emission");
ok(count(observer,"catch (Exception | LinkageError unavailable)")===2&&observer.indexOf('"HG_NATIVE_TOURNAMENT_RETURN_FILE_UNAVAILABLE {}"')<observer.indexOf('logger.error("HG_NATIVE_TOURNAMENT_RETURN_FAILURE_BEGIN")'),"file_failure_contained_before_log_route");
const addition=d.files[1].edits[0].after;ok(d.files[1].edits[0].before===""&&I.collector.replace(addition,"")===I.base_collector,"whole_original_collector_after_one_insertion");
for(const text of ['for profile in ("full", "without-society"):', 'Path("modern-native-evidence") / f"{profile}-tournament-return-failure-observation.json"','original_bytes > 8192','len(clean) > 8192','"status": "missing"','status="omitted"','status="unavailable"','status="copied_scrubbed"','"scope": "diagnostic_only_not_acceptance"'])ok(addition.includes(text),"collector_"+text);
ok(!addition.includes(".glob(")&&!addition.includes("ET.parse")&&!addition.includes('["status"] = "pass"'),"collector_addition_no_world_glob_or_acceptance_mutation");
ok(addition.includes('scrub(source.read_text(encoding="utf-8", errors="replace")).encode("utf-8")'),"collector_labels_scrubbed_not_original_bytes");
const wd=d.workflow_derivation,canonical=I.canonical_workflow.split("\n");let made=wd.header;
for(const s of wd.sections){ok(s.start_line>=1&&s.end_line>=s.start_line,"canonical_section_"+s.label);made+=canonical.slice(s.start_line-1,s.end_line).join("\n")+"\n";}
ok(count(made,wd.artifact_name_change.before)===1,"one_artifact_name_change");made=made.replace(wd.artifact_name_change.before,wd.artifact_name_change.after);
ok(made===I.workflow,"entire_isolated_workflow_from_exact_canonical_sections");
ok((I.workflow.match(/^      - /gm)||[]).length===13,"thirteen_declared_steps");
for(const s of ['if: ${{ false }}',"timeout-minutes: 30","retention-days: 7","persist-credentials: false","cancel-in-progress: false","./gradlew --no-daemon -PfullPackRuntime=true -PwithoutSociety=true :runGameTestServer","./gradlew --no-daemon -PfullPackRuntime=true :build","path: test-results/powers/"])ok(I.workflow.includes(s),"workflow_preserves_"+s);
ok(!I.workflow.includes("gameTestFilter")&&!I.workflow.includes("runNpcAegisAcquisitionGameTest")&&!I.workflow.includes("runGodAcquisitionGameTest"),"full_absence_no_added_test_filter");
ok(contract.ready===false&&contract.source_parent===d.source_parent&&contract.source_parent===map.source_parent&&contract.current_candidate_commit===null&&contract.run_id===null&&contract.job_id===null,"ready_false_no_candidate_runtime_authority");
const head=JSON.parse(I.head_commit);ok(head.sha===d.source_parent&&head.tree.sha==="ca4794a21569a009b603cb62645822dd3f20840b"&&same(head.parents.map(x=>x.sha),["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"previously_fetched_actual_parent_identity");
ok(I.build.includes("(withoutSociety ? 'gametest-without-society' : 'gametest-world')")&&I.build.includes("gameDirectory = layout.buildDirectory.dir(gameTestDirectoryName).get().asFile"),"exact_build_game_directory_route");
const projection=JSON.parse(I.projection),record=projection.projection;ok(same(H.identity(projection.json),projection.identity),"whole_projection_identity");ok(projection.identity.size_bytes===1935&&Math.max(...projection.json.split("\n").map(s=>s.length))===191,"whole_projection_measurements");
const reportKeys=[...observer.matchAll(/report\.put\("([^"]+)"/g)].map(x=>x[1]);ok(same(reportKeys,Object.keys(record)),"every_report_field_projected");
const operandKeys=[...observer.matchAll(/operands\.put\("([^"]+)"/g)].map(x=>x[1]);ok(same(operandKeys,Object.keys(record.original_guard_operands)),"all_five_operand_rows_projected");
ok(record.source_commit.length===169&&record.original_predicates.length===5&&record.not_measured.length===5,"projection_complete_fixed_text");
const render=JSON.stringify(record,null,2).replace(/[<>&'=]/g,c=>({"<":"\\u003c",">":"\\u003e","&":"\\u0026","'":"\\u0027","=":"\\u003d"}[c]))+"\n";
ok(render===projection.json,"independent_static_ASCII_projection_reconstruction");
ok(projection.identity.size_bytes<8192&&projection.max_line_characters<512&&projection.native_execution===false,"projection_below_runtime_limits_not_native_record");

const fm=JSON.parse(I.final_manifest),fc=JSON.parse(I.final_contract),bind=JSON.parse(I.author_binding);
ok(fm.ready===false&&fm.source_parent===map.source_parent&&same(fm.changed_files,map.files),"final_manifest_exact_same_sources");
ok(fm.source_map.git_blob===H.blob(I.source_map)&&fm.indexed.git_blob===H.blob(I.derivation)&&fm.patch.git_blob===H.blob(I.patch)&&fm.projection.git_blob===H.blob(I.projection),"final_manifest_exact_review_inputs");
ok(fc.ready===false&&fc.manifest.git_blob===H.blob(I.final_manifest)&&fc.source_binding.git_blob===H.blob(I.author_binding)&&fc.rationale.git_blob===H.blob(I.author_rationale),"final_contract_bindings");
const fcOld={...fc};for(const k of ["manifest","author_proof","author_checker","source_binding","rationale"])delete fcOld[k];
ok(same(fcOld,contract),"final_contract_only_author_metadata_additions");
ok(I.logger_source.includes('LogUtils.getLogger().error("HG_NATIVE_FAILURE {}", test.getTestName(), test.getError())'),"existing_saved_LOGGER_failure_route_source");
ok(bind.source_parent.commit===map.source_parent&&bind.source_parent.tree===head.tree.sha&&same(bind.source_parent.ordered_parents,head.parents.map(x=>x.sha)),"author_binding_same_parent");
ok(same(bind.changed_paths,map.files)&&bind.logging_api.source===H.blob(I.logger_source),"author_binding_exact_sources_and_logger");

return{schema:1,kind:"independent_core_guard_capture_preservation_proof",passed:true,check_count:checks.length,checks,input_manifest:H.identity(manifestRaw),indexed_spans:spans,unified_hunks:hunks,source_files:map.files,original_guard_expression_reconstructed:true,original_guard_call_order_and_shortcircuit_preserved:true,protected_lifecycle_suffix_bytes:4173,collector_only_fixed_two_files:true,workflow_steps:13,workflow_ready:false,static_projection_bytes:1935,static_projection_max_line_characters:191,native_or_java_or_python_or_workflow_execution:false,original_endpoint_requests:0,ref_mutations:0,limits:["Static source preservation; no hosted compile or diagnostic emission demonstrated.","Normal false completion is the only reporter entry; thrown calls retain the original path and are not converted into operand observations.","No individual witness predicate outcome is captured; original noneMatch short-circuit is unchanged.","ASCII projection is not a universal escaped/non-ASCII bound; actual 8192-byte/512-character refusal remains authoritative.","Collector copies are scrubbed diagnostics, not lossless original bytes or acceptance evidence.","No failing conjunct or production repair is inferred from the previously recovered compound failure."]};
}
