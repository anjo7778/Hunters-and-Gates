function checkModernD216Actual(inputs,H){
 "use strict";
 let checks=0;const ensure=(v,label)=>{checks++;if(!v)throw Error(label);};
 const expected={
 recovery:"350530560994f73d1ce144252ec93ccc2f497860",inspection:"b15364c14808ccbdc87b0d2c0c64a070c8edebe1",
 xml:"d7635d338a031e3946c024521fb127149e05f2ed",source:"14ae112bff8c97aa43cdf1b723b96276fd4889b7",
 landmark_async:"b99dd603917bf08eb2d2abeacbd0ecdc2d4a34f8",signal_async:"3b71fe518ee949512c9166839ba9d5e5fed6a79c",
 landmark_failure:"a4d4f6c663ad3be5a6e5919c6fef20b76a7be70c"};
 for(const[k,sha]of Object.entries(expected))ensure(H.blob(inputs[k])===sha,"input "+k);
 const recovery=JSON.parse(inputs.recovery),inspection=JSON.parse(inputs.inspection),source=JSON.parse(inputs.source);
 ensure(source.source_commit==="d21626fbcd48edea0596330955e480b6d56af0f5","D216 source");
 ensure(inspection.source===source.source_commit&&inspection.source_parents.join()==="d285f20293a1d60d08a8604749ab5467f4c59d6c","source parent");
 ensure(recovery.frames===10&&recovery.aggregate_omissions.length===0&&recovery.all_declared_exports_accounted_for===true,"transport complete");
 ensure(recovery.original_zip_attempts===1&&recovery.original_native_log_state==="permanently failed request; not reconstructed","original custody scope");
 ensure(inspection.all_member_crcs_checked===true&&inspection.all_original_member_hashes_unchanged_after_inspection===true&&inspection.original_zip_hash_unchanged_after_inspection===true,"archive checks");
 const expectedNames={xml:"full-native.xml",source:"source.json",landmark_async:"full-landmark-async-readiness.json",signal_async:"full-cold_signal-async-readiness.json",landmark_failure:"full-landmark-failure-observation.json"};
 for(const[k,name]of Object.entries(expectedNames)){
  const row=recovery.selected_original_states.find(x=>x.name===name),id=H.identity(inputs[k]);
  ensure(row&&row.state==="complete_original_bytes_verified","complete "+name);
  ensure(row.original.bytes===id.size_bytes&&row.original.sha256===id.sha256&&row.original.git_blob===id.git_blob,"receipt "+name);
 }
 ensure(recovery.selected_original_states.filter(x=>x.state==="missing").length===7,"seven absent profile outputs");
 for(const[n,c]of [[6,"failure"],[7,"skipped"],[8,"skipped"],[9,"skipped"],[10,"success"],[11,"success"]]){
  const step=inspection.original_steps.find(x=>x.number===n);ensure(step&&step.status==="completed"&&step.conclusion===c,"step "+n);
 }
 const xml=inputs.xml,rows=[],decode=v=>v.replace(/&(quot|apos|lt|gt|amp);/g,(m,k)=>({quot:'"',apos:"'",lt:"<",gt:">",amp:"&"}[k]));
 ensure(!/<!DOCTYPE|<!ENTITY|<!\[CDATA\[/.test(xml),"limited literal XML scanner format");
 for(const m of xml.matchAll(/<testcase\b[^>]*>/g)){
  const attrs={};for(const a of m[0].matchAll(/([\w:-]+)="([^"]*)"/g))attrs[a[1]]=decode(a[2]);
  let end=m.index+m[0].length;if(!m[0].endsWith("/>")){const e=xml.indexOf("</testcase>",end);ensure(e>=end,"close");end=e+11;}
  const raw=xml.slice(m.index,end);ensure(!raw.slice(m[0].length).includes("<testcase"),"non-nested record");
  rows.push({attrs,raw});
 }
 const failed=rows.filter(x=>/<failure\b/.test(x.raw)),pairs=new Map();
 for(const r of rows){const k=r.attrs.classname+"\u0000"+r.attrs.name;pairs.set(k,(pairs.get(k)||0)+1);}
 ensure(rows.length===1111&&pairs.size===1102,"XML counts");
 ensure(failed.length===1&&(xml.match(/<failure\b/g)||[]).length===1,"one failure");
 ensure(!/<error\b|<skipped\b/.test(xml),"no XML errors/skips");
 ensure(failed[0].attrs.name==="huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket","landmark case");
 ensure(failed[0].raw.includes("Native landmark must eventually finish, rather than being deferred forever"),"original assertion");
 ensure(rows.some(x=>x.attrs.name==="coldfullsignalheadsstaygenerateduntilnativeentitytickingthencyclenormally"&&x.raw.endsWith("/>")),"cold signal normal record");
 ensure(JSON.stringify([...pairs.values()].filter(x=>x>1).sort((a,b)=>a-b))==="[3,8]","duplicates retained");
 const L=JSON.parse(inputs.landmark_async),S=JSON.parse(inputs.signal_async),F=JSON.parse(inputs.landmark_failure),f=F.snapshots[0];
 for(const q of[L,S]){ensure(q.source_commit===source.source_commit,"observer source");ensure(q.errors===0&&q.wrong_thread===0&&q.shared_hook_errors_since_arm===0&&q.binding_failure==="","captured errors");ensure(Object.values(q.original_calls).every(x=>x.unretained_new_keys===0&&x.original_throws_before_return===0),"bounded original call counters");}
 ensure((BigInt(L.terminal.nano)-BigInt(L.admission_return_nano)).toString()==="868803313","landmark nanos");
 ensure(L.terminal.game_time-L.admission_counters.game_time===2299&&L.terminal.fixture_ticks===2300&&L.terminal.builds===0,"landmark original bound");
 ensure(L.matching_landmark_ready_returns===2300&&L.first_landmark_ready.returned===false&&L.latest_landmark_ready.returned===false,"first/latest readiness only");
 ensure(L.first_native_ticket_text===L.last_native_ticket_text&&L.first_native_ticket_text.includes("slrdungeons_landmark 31 ([381250, 381250])"),"ticket retained");
 ensure(L.near_fixture_old_checks===0&&L.outside_old_checks===1&&L.original_calls.old_region.original_returns===0&&L.original_region_join_calls===0,"old context scope gap");
 ensure(L.current_latest_original_futures.length===4&&L.future_limit===8,"four of eight keys");
 const kind=k=>L.current_latest_original_futures.filter(x=>x.kind===k);
 ensure(kind("entity_ticking").length===1&&kind("entity_ticking")[0].terminal_future_state==="pending_at_read","actual center pending");
 ensure(kind("load_async")[0].terminal_future_state==="completed_normally_at_read","latest load complete");
 ensure(kind("scan_chunk").length===2&&kind("scan_chunk").filter(x=>x.terminal_future_state==="pending_at_read").length===1,"one retained scan pending");
 ensure(L.original_calls.scan_chunk.original_returns===3733&&L.original_calls.load_async.original_returns===25,"original returns");
 ensure(L.replaced_futures.pending_at_replacement===24&&L.replaced_futures.done_normally_at_replacement===3731&&L.replaced_futures.cancelled_at_replacement===0&&L.replaced_futures.exceptional_at_replacement===0,"replacement states");
 const w=L.workers.find(x=>x.role==="chunk");
 ensure(w.admission.atomic_queue_size===16838&&w.terminal.atomic_queue_size===21300&&w.run_entries===5482&&w.run_exits===5481&&w.run_throws===0,"same worker activity");
 ensure(w.terminal.shutdown_requested===false&&w.terminal.closed_bit===false,"worker open");
 ensure((BigInt(S.terminal.nano)-BigInt(S.admission_return_nano)).toString()==="354303050","signal nanos");
 ensure(S.signal_first_operand_returns===765&&S.terminal.ready_wait===164&&S.terminal.phase===2,"signal counters");
 ensure(S.first_signal_operands.entity_ticking===false&&S.first_signal_operands.entities_loaded==="not_called_by_short_circuit"&&S.latest_signal_operands.entity_ticking===true&&S.latest_signal_operands.entities_loaded===true,"signal short circuit and latest");
 ensure(S.current_latest_original_futures.find(x=>x.kind==="entity_ticking").terminal_future_state==="completed_normally_at_read","signal future complete");
 ensure(F.snapshots.length===1&&F.original_observation_bound===2300&&F.original_test_timeout_ticks===2400,"unchanged failure bound");
 ensure(f.elapsed_nanos_since_native_admission===877280903&&f.capture_nanos===20350574,"failure timing");
 ensure(f.held_region_chunks.length===25&&f.held_region_chunks.every(x=>!x.full_chunk_now&&x.visible_holder.latest_completed_generation_status==="minecraft:structure_references"),"all25 actual below FULL");
 const dep=f.center_existing_dependency_cache;
 ensure(dep.existing_cells===529&&dep.cells_scanned===529&&dep.scan_truncated===false&&dep.cell_read_errors===0,"complete bounded native cache scan");
 ensure(dep.existing_future_state_counts.pending===74&&dep.incomplete_examples_omitted===33&&dep.first_incomplete_examples.length===16,"future/example scope");
 ensure(dep.first_incomplete_examples[0].x===381247&&dep.first_incomplete_examples[0].z===381247&&dep.first_incomplete_examples[0].started_work==="minecraft:biomes","outside held-radius dependency example");
 ensure(Math.abs(dep.first_incomplete_examples[0].x-L.chunk_x)>2&&Math.abs(dep.first_incomplete_examples[0].z-L.chunk_z)>2,"excluded by near predicate; no identity inference");
 const stacks=f.actual_worldgen_pool_workers.workers.flatMap(x=>x.frames);
 ensure(stacks.some(x=>x.includes("isOldChunkAround"))&&stacks.some(x=>x.includes("createOldDataForRegion")),"actual native stack names");
 const select=JSON.parse(inputs.source_selection);ensure(select.sources.length===18&&select.selections.length===38,"source inventory");
 for(const item of select.sources){const raw=inputs.sources[item.key];ensure(typeof raw==="string"&&H.blob(raw)===item.identity.git_blob&&H.identity(raw).sha256===item.identity.sha256,"source "+item.key);}
 for(const s of select.selections){const raw=inputs.sources[s.key];ensure(raw.slice(s.utf16_start,s.utf16_end)===s.text,"source span");ensure(H.utf8(raw.slice(0,s.utf16_start)).length===s.utf8_start&&H.utf8(raw.slice(0,s.utf16_end)).length===s.utf8_end&&H.identity(s.text).sha256===s.selected_bytes_sha256,"source byte span");}
 ensure(inputs.sources.helper.includes("Math.abs((long)x-scope.x)<=2&&Math.abs((long)z-scope.z)<=2"),"actual near gate");
 ensure(inputs.sources.game_test_server.includes("public void waitUntilNextTick() {\n        this.runAllTasks();\n    }"),"native GameTest override");
 ensure(inputs.sources.minecraft_server.includes("this.managedBlock(() -> !this.haveTime());"),"ordinary server wait distinction");
 return {schema:1,kind:"D216_actual_saved_original_text_and_source_proof",checks,
  exact_inputs:Object.fromEntries(Object.entries(expected).map(([k])=>[k,H.identity(inputs[k])])),
  xml:{records:rows.length,unique_pairs:pairs.size,failures:failed.length,errors:0,skipped:0,duplicate_counts:[3,8]},
  landmark:{elapsed_nanos:"868803313",game_time_delta:2299,observation_bound:2300,retained_future_keys:4,cap:8,old_context_excluded:true},
  cold_signal:{elapsed_nanos:"354303050",readiness_polls:765,failed_waits:164,latest_both_true:true,xml_normal_record:true},
  source_selections:38,source_files:18,
  scope:"Pure V8 analysis over exact saved original text and primary source bytes. No decoder factory, synthetic hosted log, native runtime, artifact or original endpoint was invoked. Source semantics do not establish missing task/holder/old-region membership or eventual completion."};
}