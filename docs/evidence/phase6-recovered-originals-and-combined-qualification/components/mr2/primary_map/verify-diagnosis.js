function verifyModern529Diagnosis(blobs,H){
"use strict";
const checks=[];
const check=(ok,name)=>{if(!ok)throw Error(name);checks.push(name);};
const eq=(a,b,name)=>check(JSON.stringify(a)===JSON.stringify(b),name);
const bindingSha="713e1a01df941c3fc961220dabdd8b560974aab5";
const bindingRaw=blobs[bindingSha];
check(typeof bindingRaw==="string","complete binding supplied");
eq(H.blob(bindingRaw),bindingSha,"binding full Git identity");
const b=JSON.parse(bindingRaw),named={},sources={};
for(const row of b.whole_original_inputs){
 const raw=blobs[row.git_blob];check(typeof raw==="string","complete input "+row.name);
 eq(H.identity(raw),{size_bytes:row.size_bytes,sha256:row.sha256,git_blob:row.git_blob},"full raw identity "+row.name);named[row.name]=raw;
}
for(const row of b.source_inputs){
 const raw=blobs[row.git_blob];check(typeof raw==="string","complete source "+row.name);
 eq(H.identity(raw),{size_bytes:row.size_bytes,sha256:row.sha256,git_blob:row.git_blob},"full source identity "+row.name);sources[row.name]=raw;
}
for(const span of b.selected_exact_source_spans){
 const raw=blobs[span.source_git_blob];
 eq(raw.slice(span.utf16_start,span.utf16_end),span.literal,"exact source slice "+span.label);
 eq(H.identity(span.literal),span.literal_identity,"slice identity "+span.label);
 eq(raw.split("\n").slice(span.line_start-1,span.line_end).join("\n"),span.literal,"source line slice "+span.label);
 eq(H.utf8(raw.slice(0,span.utf16_start)).length,span.byte_start,"byte start "+span.label);
 eq(H.utf8(raw.slice(0,span.utf16_end)).length,span.byte_end,"byte end "+span.label);
}
const l=JSON.parse(named.landmark),c=JSON.parse(named.cold),f=JSON.parse(named.failure),i=JSON.parse(named.inspection),r=JSON.parse(named.recovery),s=JSON.parse(named.source);
const source="529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc";
for(const [name,v] of [["landmark",l],["cold",c],["failure",f],["source",s],["recovery",r]])eq(v.source_commit,source,"actual source "+name);
eq(i.source,source,"inspection actual source");
eq(i.source_parents,["d21626fbcd48edea0596330955e480b6d56af0f5"],"sole native source parent");
eq(r.frame_count,10,"ten complete frames including inspection");
eq(r.portable_omissions,[],"no portable omission");
eq(r.selected_originals.filter(x=>x.state==="complete_original_bytes_verified").length,9,"nine whole originals");
eq(r.selected_originals.filter(x=>x.state==="missing").length,7,"seven explicit missing original paths");
eq(i.members.length,9,"nine actual original archive members");
eq(i.selected_original_exports.length,16,"sixteen fixed selectors");
eq(i.selected_original_exports.filter(x=>x.status==="missing").length,7,"seven receipt missing paths");
for(const n of [7,8,9])eq(i.original_steps.find(x=>x.number===n).conclusion,"skipped","skipped source step "+n);
eq(i.original_steps.find(x=>x.number===6).conclusion,"failure","full native step failed");
for(const n of [10,11])eq(i.original_steps.find(x=>x.number===n).conclusion,"success","custody source step "+n);
const rows=[],xml=named.xml,re=/<testcase\b([^<>]*?)(\/>|>)/g;let m;
while((m=re.exec(xml))){
 const start=m.index,bodyStart=re.lastIndex;
 const close=m[2]==="/>"?bodyStart:xml.indexOf("</testcase>",bodyStart);
 check(close>=bodyStart,"XML complete testcase close "+rows.length);
 const body=m[2]==="/>"?"":xml.slice(bodyStart,close);
 check(!body.includes("<testcase"),"XML testcase is not nested "+rows.length);
 const attrs=Object.fromEntries(Array.from(m[1].matchAll(/([a-zA-Z_:][\w:.-]*)="([^"]*)"/g),x=>[x[1],x[2]]));
 const end=m[2]==="/>"?bodyStart:close+11;
 rows.push({attributes:attrs,body,start,end,literal:xml.slice(start,end)});re.lastIndex=end;
}
eq(rows.length,1111,"all XML records counted");
eq(new Set(rows.map(x=>x.attributes.classname+"\u0000"+x.attributes.name)).size,1102,"unique XML class/name pairs");
const failures=rows.filter(x=>/<failure\b/.test(x.body)),errors=rows.filter(x=>/<error\b/.test(x.body)),skipped=rows.filter(x=>/<skipped\b/.test(x.body));
eq(failures,b.xml_result_summary.failed_records,"both exact original failure records and offsets");
eq(failures.length,2,"two failures");eq(errors.length,0,"zero XML errors");eq(skipped.length,0,"zero XML skips");
const cold=rows.find(x=>x.attributes.name==="coldfullsignalheadsstaygenerateduntilnativeentitytickingthencyclenormally");
check(cold&&cold.body==="","cold signal exact passing XML record");
eq(rows.filter(x=>!/<(?:failure|error|skipped)\b/.test(x.body)).length,1109,"passing XML records retain duplicates");
eq(l.terminal.fixture_ticks,2300,"landmark original observation bound reached");
eq(l.terminal.game_test_tick,2299,"landmark original GameTest tick");
eq(l.terminal.builds,0,"landmark zero builds");
eq(l.matching_landmark_ready_returns,2300,"ready callback count");
eq(l.first_landmark_ready.returned,false,"first retained ready result false");
eq(l.latest_landmark_ready.returned,false,"latest retained ready result false");
eq(l.first_native_ticket_text,l.last_native_ticket_text,"first/latest native ticket text equal");
for(const [name,v] of [["landmark",l],["cold",c]]){
 eq(v.binding_failure,"","no binding failure "+name);
 for(const key of ["errors","wrong_thread","shared_hook_errors_since_arm"])eq(v[key],0,"zero captured "+name+" "+key);
 check(v.current_latest_original_futures.length<=v.future_limit,"within current-key cap "+name);
 eq(v.first_unretained_request,{},"no retained omission example "+name);
 for(const [kind,q] of Object.entries(v.original_calls)){
  eq(q.unretained_new_keys,0,"no omitted request keys "+name+" "+kind);
  eq(q.original_throws_before_return,0,"no captured original method throw "+name+" "+kind);
  eq(q.original_entries,q.original_returns,"original request entry/return count "+name+" "+kind);
 }
}
const d=l.owned_dependency_context;
eq([d.original_center_full_task_returns,d.task_replacements,d.dependency_entries,d.dependency_returns,d.dependency_throws,d.owned_old_checks,d.admitted_old_checks],[1,0,1,0,0,1,1],"owned task/dependency/old-call counts");
eq([l.near_fixture_old_checks,l.outside_old_checks,l.old_check_returns,l.old_check_throws],[0,1,0,0],"outside call admitted by exact owned context");
const old=l.first_old_check_entry;
eq([old.x,old.z,old.radius,old.sequence],[381247,381247,7,1],"actual old-check operands");
eq(old.dependency_context.origin,"actual_owned_center_task_dependency","actual reference provenance tag");
eq(old.dependency_context.phase,"biomes","actual owned phase");
eq(old.dependency_context.task_identity_hint,d.first_task_return.task_identity_hint,"printed task hint consistency");
eq([l.original_region_join_calls,l.original_region_join_returns,l.original_region_join_throws,l.original_region_join_identity_unobserved],[4,3,0,0],"original region join accounting");
const region=l.current_latest_original_futures.find(x=>x.kind==="old_region");
eq([region.current_x,region.current_z,region.key_replacements,region.parent_old_call_sequence],[11914,11914,3,1],"fourth retained region and key replacements");
eq([region.terminal_future_state,region.joins_active_at_snapshot,region.joins_started,region.joins_returned,region.joins_threw],["pending_at_read",1,4,3,0],"current pending region with cumulative-key join counters");
eq(region.parent_dependency_context,old.dependency_context,"region actual parent context");
const minx=Math.floor((old.x-old.radius)/32),maxx=Math.floor((old.x+old.radius)/32),minz=Math.floor((old.z-old.radius)/32),maxz=Math.floor((old.z+old.radius)/32);
eq([minx,maxx,minz,maxz],[11913,11914,11913,11914],"source-derived region rectangle");
eq((maxx-minx+1)*(maxz-minz+1),4,"region rectangle cardinality");
eq(l.current_latest_original_futures.length,5,"five current future keys");
const scans=l.current_latest_original_futures.filter(x=>x.kind==="scan_chunk");
eq(scans.length,2,"two current scan caller keys");
for(const x of scans){eq(x.parent_old_call_sequence,0,"scan parent unavailable "+x.caller_id);eq(x.parent_dependency_context,{},"scan dependency unavailable "+x.caller_id);}
eq(l.original_calls.scan_chunk.original_returns,3620,"shared scan returns");
eq(l.original_calls.load_async.original_returns,25,"scoped load returns");
eq(l.replaced_futures,{pending_at_replacement:24,cancelled_at_replacement:0,done_normally_at_replacement:3621,exceptional_at_replacement:0},"replacement states");
const worker=l.workers.find(x=>x.role==="chunk");
eq([worker.admission.atomic_queue_size,worker.terminal.atomic_queue_size,worker.run_entries,worker.run_exits,worker.run_throws,worker.run_wrappers_outstanding],[18212,22561,4961,4960,0,1],"shared chunk worker exact totals");
eq([worker.admission.shutdown_requested,worker.terminal.shutdown_requested],[false,false],"shutdown false at two reads");
check(l.active_io_runner_snapshots[0].frames.some(x=>x.includes("RegionFile.write")),"actual shared writer stack");
eq(c.signal_first_operand_returns,1126,"cold actual operand calls");
eq([c.terminal.phase,c.terminal.ready_wait,c.terminal.fixture_ticks],[2,525,1727],"cold live terminal phase");
eq([c.first_signal_operands.entity_ticking,c.first_signal_operands.entities_loaded],[false,"not_called_by_short_circuit"],"cold first short circuit");
eq([c.latest_signal_operands.entity_ticking,c.latest_signal_operands.entities_loaded],[true,true],"cold latest real operands");
eq(c.current_latest_original_futures.find(x=>x.kind==="entity_ticking").terminal_future_state,"completed_normally_at_read","cold ticking future complete at read");
eq(c.original_calls.scan_chunk.original_returns,2048,"cold shared scan returns");
eq(c.terminal.fixture_ticks-c.admission_counters.fixture_ticks,1126,"cold callbacks after forced admission");
eq(c.signal_first_operand_returns-c.terminal.ready_wait,601,"cold live phase count");
const ns=(a,z)=>String(BigInt(a)-BigInt(z));
eq(ns(l.terminal.nano,l.admission_return_nano),"714683907","actual post-admission landmark interval");
eq(ns(l.terminal.nano,l.armed_nano),"714980444","actual landmark arm interval");
eq(ns(l.terminal.nano,old.entry_nano),"679715688","observed original old-call interval");
eq(ns(l.terminal.nano,region.current_first_return_nano),"92849599","last region method-return to close interval");
eq(ns(region.current_first_return_nano,region.first_return_on_key.nano),"586657243","first-to-fourth region method-return interval");
eq(l.terminal.game_time-l.admission_counters.game_time,2299,"native game-time delta");
eq(ns(c.terminal.nano,c.admission_return_nano),"947159264","cold post-admission interval");
eq(f.original_observation_bound,2300,"failure observer bound unchanged");eq(f.original_test_timeout_ticks,2400,"failure observer timeout unchanged");eq(f.original_sequence_ticks,2301,"failure sequence unchanged");
eq(f.snapshots.length,1,"one actual failure-only snapshot");
const snap=f.snapshots[0],cache=snap.center_existing_dependency_cache,work=snap.work_boundary_before.center_generation_work;
eq([snap.observation_count,snap.builds,snap.game_test_tick],[2300,0,2299],"failure snapshot original predicate state");
eq([work.target_status,work.scheduled_status_before,work.layer_size_before,work.marked_for_cancellation],["minecraft:full","minecraft:structure_references",0,false],"held task snapshot fields");
eq(String(old.dependency_context.task_identity_hint),work.task_identity_hint,"owned task printed hint matches held task snapshot");
eq([cache.existing_cells,cache.cells_scanned,cache.scan_truncated,cache.cell_read_errors],[529,529,false,0],"complete bounded existing center cache scan");
eq(cache.existing_future_state_counts,{completed_success:1107,absent:5167,pending:74},"failure cache future states");
eq(cache.first_incomplete_examples[0].started_work,"minecraft:biomes","first existing cache cell began BIOMES");
eq(cache.first_incomplete_examples[0].existing_generation_futures["minecraft:biomes"],"absent","BIOMES future not published at snapshot");
eq(snap.native_ticket.exact_native_type_and_key_matches,1,"native ticket present at failure read");
eq(f.original_ticket_identity_captured_at_admission,false,"continuous admission object identity unavailable");
eq(ns(String(snap.work_boundary_before.nano_time),l.terminal.nano),"6660006","later failure boundary follows async close");
eq(f.total_capture_nanos,15840361,"separate failure snapshot duration");
function contains(n,literal,label){check(sources[n].includes(literal),label);}
function before(n,a,z,label){const x=sources[n].indexOf(a),y=sources[n].indexOf(z);check(x>=0&&y>x,label);}
contains("production_landmark","public static final int NATIVE_HELD_RADIUS = 2;","production radius two unchanged");
contains("production_landmark","getChunkNow","production nonloading ready check");
contains("landmark_fixture","2400, 0, true","original landmark timeout");
contains("landmark_fixture","thenExecuteFor(2301, scope::observe)","original sequence bound");
contains("landmark_fixture","boolean withinOriginalBound = ticks < 2300;","original failure predicate");
contains("owned_fixture","timeoutTicks=320","original ownership timeout");
contains("owned_fixture","++ticks[0]<280","original ownership readiness bound");
contains("owned_fixture","city.level.areEntitiesLoaded(c.toLong())&&city.level.isPositionEntityTicking","original ownership short circuit operands");
contains("cold_fixture","timeoutTicks=6000","original signal timeout");
contains("cold_fixture","++readyWait[0]>=4000","original signal readiness bound");
contains("cold_fixture","setChunkForced(position.x,position.z,true)","original ordinary forced ticket");
contains("gametest_info","this.tickCount = this.level.getGameTime() - this.startTick;","test clock uses native game time");
contains("gametest_sequence","this.parent.getTick() < this.lastTick + (long)p_177560_","thenExecuteFor uses original parent tick");
contains("gametest_server","public void waitUntilNextTick() {\n        this.runAllTasks();\n    }","GameTest wait has no base pacing call");
contains("minecraft_server","this.managedBlock(() -> !this.haveTime());","ordinary base pacing is distinct");
before("generation_task","this.scheduleLayer(chunkstatus, this.needsGeneration);","this.scheduledStatus = chunkstatus;","layer call precedes status publication");
before("generation_task","p_347684_.applyStep(chunkpyramid.getStepTo(p_347483_), this.chunkMap, this.cache)","this.scheduledLayer.add(completablefuture);","applyStep precedes layer future insertion");
contains("generation_holder","p_347490_.applyStep(this, p_347491_, p_347657_).handle","holder invokes native step before completion handler installation");
contains("io_worker","this.getOrCreateOldDataForRegion(i, j).join()","native sequential region join");
contains("io_worker","this.scanChunk(p_223480_, collectfields).join();","native supplier sequential scan join");
contains("io_worker","return CompletableFuture.supplyAsync(","native region producer is asynchronous");
contains("io_worker","IOWorker.Priority.FOREGROUND.ordinal()","scan submit uses foreground priority");
contains("io_worker","IOWorker.Priority.BACKGROUND.ordinal(), this::storePendingChunk","native store uses background priority");
contains("strict_queue","for (Queue<Runnable> queue : this.queues)","priority queue ordered poll");
contains("strict_queue","this.size.incrementAndGet();","queue count includes pushed priorities");
contains("mailbox","this.pollUntil(p_18746_ -> p_18746_ == 0);","mailbox run polls at most one task");
contains("helper","if(!scope.open)return;scope.open=false;","observation closes before serialization");
contains("helper","scope.level=null;scope.helper=null;scope.chunkMap=null;scope.entityManager=null;scope.entityStorage=null;scope.centerGenerationTask=null;","native references cleared");
return {schema:1,kind:"static_saved_source_and_actual_original_diagnosis_proof",passed:true,checks:checks.length,xml_framing_checks:{complete_close:rows.length,non_nested:rows.length},check_names:checks.filter(x=>!x.startsWith("XML complete testcase close ")&&!x.startsWith("XML testcase is not nested ")),source_commit:source,counts:{xml_records:rows.length,unique_pairs:1102,failed_records:2,passed_records:1109,cold_signal_pass:true,complete_originals:9,missing_absence_paths:7,transport_omissions:0},timing:{landmark_post_admission_ns:"714683907",landmark_original_callbacks:2300,landmark_native_tick_delta:2299,old_call_observed_ns:"679715688",last_region_method_return_to_close_ns:"92849599",cold_post_admission_ns:"947159264"},interpretation_limits:["No native execution, source alteration, decoder factory, original acquisition or new acceptance.","Readiness count does not store every returned boolean; only first/latest are both false.","Join totals accumulate on a replacement key; they are not four joins on the final future.","No scan-to-region asynchronous producer reference is captured.","Snapshot state reads occur after scope closure and are not atomic.","Both failures remain; no scheduling defect or behavioral correction has been demonstrated."]};
}
