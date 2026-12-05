/* Pure V8 checker of saved D216 original text and literal scope selections. No native, observer, parser factory, endpoint or reference operation. */
(function checkD216SavedScope(G,I,L){
const expected={"landmark_async":{"size_bytes":11525,"sha256":"f5419d593146fd0a8723858ec5e4f013df060ac7d0a0e68e08f15b8b59b7690f","git_blob":"b99dd603917bf08eb2d2abeacbd0ecdc2d4a34f8"},"landmark_failure":{"size_bytes":86658,"sha256":"abbc374bc7732bc1c9570c8d4f3694f83cd9e4e2795cd3c3b44bb552921b7761","git_blob":"a4d4f6c663ad3be5a6e5919c6fef20b76a7be70c"},"signal_async":{"size_bytes":7794,"sha256":"b3d7ad4fc82583f5cbb2b7cf2f084171ddc656f450677297001a996ece374d3f","git_blob":"3b71fe518ee949512c9166839ba9d5e5fed6a79c"},"xml":{"size_bytes":133292,"sha256":"02ec0c66e57aeed783c45995bf66daeec9c256a04be61e09fd302a1fb5cadb0c","git_blob":"d7635d338a031e3946c024521fb127149e05f2ed"},"helper":{"size_bytes":35661,"sha256":"040f0b8e3c6fd6000aa31a1ead24738e682c2569189554e31c92efd86b15d8ae","git_blob":"59d7a30842d3322d06ce0ea763815a80081d99d2"}};

const checks=[];function need(v,n){if(!v)throw new Error("D216_SAVED_SCOPE_"+n);checks.push(n);}
for(const[k,id]of Object.entries(expected)){const x=G.identity(I[k]);need(x.git_blob===id.git_blob&&x.sha256===id.sha256&&x.size_bytes===id.size_bytes,"original_identity_"+k);}
need(L.selections.length===13,"thirteen_literal_selections");
for(const s of L.selections){const raw=I[s.source_role];need(raw.slice(s.start_utf16,s.end_utf16_exclusive)===s.text,"literal_text_"+s.label);need(G.utf8(raw.slice(0,s.start_utf16)).length===s.start_utf8_byte&&G.utf8(raw.slice(0,s.end_utf16_exclusive)).length===s.end_utf8_byte_exclusive,"literal_utf8_bounds_"+s.label);need(raw.slice(0,s.start_utf16).split("\n").length===s.start_line&&raw.slice(0,s.end_utf16_exclusive).split("\n").length===s.end_line,"literal_lines_"+s.label);const id=G.identity(s.text);need(id.git_blob===s.identity.git_blob&&id.sha256===s.identity.sha256&&id.size_bytes===s.identity.size_bytes,"literal_hash_"+s.label);}
const a=JSON.parse(I.landmark_async),f=JSON.parse(I.landmark_failure),c=JSON.parse(I.signal_async),s=f.snapshots[0];
need([a,c,f].every(x=>x.source_commit==="d21626fbcd48edea0596330955e480b6d56af0f5"),"exact_D216_source");
const rows=[...I.xml.matchAll(/<testcase\b[^>]*?(?:\/>|>[\s\S]*?<\/testcase>)/g)].map(x=>x[0]);
need((I.xml.match(/<testcase\b/g)||[]).length===rows.length,"all_complete_XML_records_selected");
const pairs=new Set(rows.map(r=>/\bclassname="([^"]*)"/.exec(r)[1]+"\0"+/\bname="([^"]*)"/.exec(r)[1]));
const counts={records:rows.length,pairs:pairs.size,failures:rows.filter(x=>/<failure\b/.test(x)).length,errors:rows.filter(x=>/<error\b/.test(x)).length,skips:rows.filter(x=>/<skipped\b/.test(x)).length};
need(counts.records===1111&&counts.pairs===1102&&counts.failures===1&&counts.errors===0&&counts.skips===0,"exact_XML_inventory");
need(rows.filter(x=>/<failure\b/.test(x)).every(x=>x.includes("native_landmark_waits_and_finishes_with_its_original_ticket")),"only_landmark_XML_failure");
need(rows.some(x=>x.includes("coldfullsignalheadsstaygenerateduntilnativeentitytickingthencyclenormally")&&!/<failure|<error|<skipped/.test(x)),"actual_cold_signal_XML_pass");
need(a.matching_landmark_ready_returns===2300&&a.first_landmark_ready.returned===false&&a.latest_landmark_ready.returned===false,"count_and_retained_readiness_values_only");
need(a.near_fixture_old_checks===0&&a.outside_old_checks===1&&a.original_calls.old_region.original_entries===0&&a.original_region_join_calls===0,"actual_old_filter_counters");
need(I.helper.includes("Math.abs((long)x-scope.x)<=2&&Math.abs((long)z-scope.z)<=2")&&I.helper.includes("if(!near(scope,position.x,position.z)){scope.oldOutside++;continue;}"),"exact_spatial_exclusion");
need(I.helper.includes("if(old==null||old.worker!=owner)continue;")&&I.helper.includes("var old=OLD.get();if(old==null||old.scopes.length==0)return null;"),"REGION_and_join_require_observed_old_context");
need(I.helper.includes('call.kind==SCAN?"same held storage worker; parent old-region future membership not observed"'),"shared_scan_has_no_parent_membership_claim");
need(a.current_latest_original_futures.find(x=>x.kind==="entity_ticking").terminal_future_state==="pending_at_read","actual_center_ticking_future_pending");
need(a.current_latest_original_futures.some(x=>x.kind==="scan_chunk"&&x.terminal_future_state==="pending_at_read"&&x.parent_old_call_sequence===0),"pending_shared_scan_without_old_link");
need(f.original_observation_bound===2300&&f.original_test_timeout_ticks===2400&&f.snapshot_reads_are_not_atomic===true,"original_bound_and_racing_snapshot");
need(s.center_existing_dependency_cache.cells_scanned===529&&!s.center_existing_dependency_cache.scan_truncated&&s.center_existing_dependency_cache.incomplete_examples_omitted===33,"actual_dependency_snapshot_bounds");
const first=s.center_existing_dependency_cache.first_incomplete_examples[0];need(first.x===381247&&first.z===381247&&first.started_work==="minecraft:biomes"&&a.chunk_x===381250&&a.chunk_z===381250,"first_incomplete_dependency_outside_filter");
const frames=s.actual_worldgen_pool_workers.workers.flatMap(x=>x.frames||[]);
need(frames.some(x=>x.includes("isOldChunkAround"))&&frames.some(x=>x.includes("lambda$createOldDataForRegion$0")),"actual_native_waiting_stack_paths");
need(s.work_boundary_before.center_generation_work.layer_size_before===0&&s.work_boundary_before.center_generation_work.started_work==="minecraft:structure_references","actual_center_layer_state");
const elapsed=(BigInt(a.terminal.nano)-BigInt(a.admission_return_nano)).toString(),signalElapsed=(BigInt(c.terminal.nano)-BigInt(c.admission_return_nano)).toString();
need(elapsed==="868803313"&&a.terminal.game_time-a.admission_counters.game_time===2299,"actual_landmark_observed_elapsed");
need(signalElapsed==="354303050"&&c.terminal.game_time-c.admission_counters.game_time===765,"actual_signal_observed_elapsed");
need(c.latest_signal_operands.entity_ticking===true&&c.latest_signal_operands.entities_loaded===true&&c.current_latest_original_futures.find(x=>x.kind==="entity_ticking").terminal_future_state==="completed_normally_at_read","actual_signal_latest_readiness");
need(a.errors===0&&a.wrong_thread===0&&a.shared_hook_errors_since_arm===0,"reported_observer_errors_zero_with_scope_limits");
return {schema:1,kind:"independent_D216_saved_scope_proof",all_passed:true,checks:checks.length,check_names:checks,inputs:expected,XML:counts,observed_intervals:{landmark_nanos:elapsed,landmark_native_game_ticks:2299,signal_nanos:signalElapsed,signal_native_game_ticks:765},scope:"Exact original identity/literal extraction and static helper scope only. The retained first/latest false values are not a tally of every readiness return. No pending future is promoted to permanent noncompletion and no excluded call is assigned to a particular dependency."};
})
