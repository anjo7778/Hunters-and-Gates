(function verifyJourney286RecoveredEvidence(input,H){
"use strict";
let checks=0;function need(x,s){checks++;if(!x)throw Error("JOURNEY286_EVIDENCE_"+s);}
function eq(a,b){if(a===b)return true;if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&eq(a[k],b[k]));}
const expected={report:"30cc84550b10a05736d381687eb9887302c5c84a",watchdog:"48a7f6965162090c5ec62d016fb7b2852ff8ac2a",movementWrapper:"cd9784ef908a1be0b6fdb419dd2400afe485c394",visibilityBinding:"d14c7b077362d3d46bf02377fad2b887e2c87be9",originalLog:"865326ece447969faee1ac0250bf1d2be59363a2"};
for(const[k,sha]of Object.entries(expected))need(H.blob(input[k])===sha,"input_hash_"+k);
const report=JSON.parse(input.report),derived=JSON.parse(input.movementWrapper),literal=JSON.parse(input.literalSelections),sources=JSON.parse(input.sourceSelections),prior=input.priorLiterals;
need(report.source_commit==="286959d27d47b25adcb912190cd5af2ab163de9c"&&report.status==="failed","actual_report_source_failure");
need(report.current_step==="border_taxi travelled checkpoint 256m","actual_step");
need(eq(derived.section,report.journey_movement_chunk_observation)&&derived.section_key==="journey_movement_chunk_observation"&&derived.section_present===true,"whole_derived_value");
need(eq(derived.original_report,{bytes:H.identity(input.report).size_bytes,sha256:H.identity(input.report).sha256,git_blob:expected.report}),"derived_raw_report_identity");
const rb=H.utf8(input.report),wb=H.utf8(input.watchdog),lb=H.utf8(input.originalLog);
function exactSlice(bytes,row,name){const r=H.utf8(row.literal);need(row.byte_start_inclusive>=0&&row.byte_end_exclusive<=bytes.length&&row.byte_end_exclusive-row.byte_start_inclusive===r.length,"slice_bounds_"+name);need(r.every((v,i)=>bytes[row.byte_start_inclusive+i]===v),"slice_exact_"+name);if(row.literal_identity)need(eq(H.identity(row.literal),row.literal_identity),"slice_hash_"+name);}
for(const s of literal.report_values){exactSlice(rb,s,s.key);need(eq(JSON.parse(s.literal),report[s.key]),"whole_value_"+s.key);}
exactSlice(wb,literal.watchdog_header,"watchdog_header");exactSlice(wb,literal.complete_current_server_thread,"server_stack");
for(const row of prior.all_road_rows)exactSlice(lb,row,"road_"+row.line);
for(const row of literal.all_final_taxi_road_rows)exactSlice(lb,row,"last_road_"+row.line);
let sourceSpans=0;
for(const src of sources.sources){const raw=input.sourceTexts[src.name];need(typeof raw==="string"&&H.blob(raw)===src.git_blob,"source_hash_"+src.name);for(const s of sources.selections.filter(x=>x.name===src.name)){exactSlice(H.utf8(raw),s,src.name);const lines=raw.split("\n"),chosen=lines.slice(s.line_start-1,s.line_end).join("\n")+(s.line_end<lines.length?"\n":"");need(chosen===s.literal,"source_lines_"+src.name);sourceSpans++;}}
const w=report.watchdog;need(w.reason==="step"&&w.step_sequence===295&&w.step_elapsed_ms===240089&&w.step_limit_ms===240000&&w.total_elapsed_ms===1039199&&w.total_limit_ms===4500000,"actual_monotonic_deadline");
need(input.watchdog.includes("step_elapsed_ms=240089\n")&&input.watchdog.includes("total_elapsed_ms=1039199\n"),"watchdog_header_values");
need(literal.complete_current_server_thread.literal.includes("name=Server thread state=RUNNABLE")&&literal.complete_current_server_thread.literal.includes("ChunkMap.processUnloads:492"),"actual_stack");
need(!literal.complete_current_server_thread.literal.includes("ServerChunkCache.getChunk")&&!literal.complete_current_server_thread.literal.includes("HunterPresenceManager"),"not_old_stack");
const movement=report.journey_movement_chunk_observation;
need(movement.snapshot_state==="current_retained_nonterminal_state"&&movement.closed_nanos===0,"movement_nonterminal");
need(movement.counters.movements===200&&movement.counters.movement_returns===200&&movement.counters.movement_abrupt===0,"movement_returns");
for(const k of ["position_calls","requests","request_returns","request_abrupt","factories","schedules","holder_calls","waits","joins","active_scope_refusals","observer_errors","completed_requests","total_completed_request_nanos","max_completed_request_nanos"])need(movement.counters[k]===0,"zero_scoped_"+k);
need(movement.counters.masked_nested_scopes===1797&&movement.active_movements.length===0&&movement.active_requests.length===0&&movement.retained_completed_requests.length===0&&movement.completed_requests_not_retained===0,"movement_retention");
need(!Object.hasOwn(report,"native_waits"),"native_waits_absent");
const taxi=report.native_journey_observations.border_taxi_road,rt=report.runtime_cost;
need(taxi.observed_tick===11336&&taxi.observed_distance===222.1973194076048&&taxi.projected_progress===230.353937433753&&taxi.ticket_status==="TRAVELLING","taxi_original_values");
need(taxi.native_entity==="55e7f9d7-9f72-3917-b99c-785050a02161"&&taxi.native_vehicle==="10dabf3a-21af-33ec-a55d-f54d2a7994c4"&&taxi.player===movement.player_uuid,"taxi_actor_values");
need(rt.active_ticks===1&&rt.active_transport_passes===0&&rt.observer_errors===0&&rt.unbalanced_contexts===0&&rt.dropped_sessions===0,"runtime_counters");
need(rt.totals.server_ticks.count===11431&&rt.totals.server_ticks.sum_nanos===525536142425&&rt.totals.last_game_tick===11430,"runtime_totals");
for(const stat of ["server_ticks","transport_passes"]){need(rt.totals[stat].count===Object.values(rt.windows).reduce((n,x)=>n+x[stat].count,0),"runtime_window_count_"+stat);need(rt.totals[stat].sum_nanos===Object.values(rt.windows).reduce((n,x)=>n+x[stat].sum_nanos,0),"runtime_window_nanos_"+stat);}
need(rt.totals.transport_budget_violations===0&&rt.totals.transport_max_work_items===8&&rt.totals.transport_max_requested_budget===8,"transport_bounds");
const memory=report.memory,cm=memory.filter(x=>x.step===report.current_step),final=memory.at(-1);
need(memory.length===60&&cm.length===16&&final.elapsed_seconds===1036,"memory_counts");
const threads=input.watchdog.split(/\n(?=thread_id=)/).slice(1);
need(threads.length===34,"all_selected_threads");
const maxFrames=Math.max(...threads.map(t=>t.split("\n").filter(x=>x.startsWith("  at ")).length));
const groups=prior.stationary_counter_groups;need(groups.length===4,"four_groups");
let elapsed=0n;for(const g of groups){const selected=prior.all_road_rows.filter(x=>x.line>=g.first_line&&x.line<=g.last_line&&x.journey==="border_taxi");need(selected.length===g.samples,"group_count");need(selected.every(x=>x.native_tick_count===g.native_tick_count&&x.position===g.position&&x.signal_reason==="clear"),"group_sample_values");elapsed+=BigInt(g.emitted_timestamp_elapsed_nanos);}
const lastRoad=prior.all_road_rows.at(-1);need(lastRoad.world_tick===11437&&lastRoad.native_tick_count===1534&&lastRoad.signal_reason==="red_phase","latest_console_sample");
return{schema:1,kind:"journey286_actual_recovered_originals_static_analysis_proof",checks,originals:Object.fromEntries(Object.keys(expected).map(k=>[k,H.identity(input[k])])),exact_original_report_sections:literal.report_values.length,exact_original_road_rows:prior.all_road_rows.length,source_files:sources.sources.length,source_spans:sourceSpans,
 calculations:{original_total_remaining_millis:w.total_limit_ms-w.total_elapsed_ms,original_step_overshoot_millis:w.step_elapsed_ms-w.step_limit_ms,elapsed_before_current_step_millis:w.total_elapsed_ms-w.step_elapsed_ms,
 sampled_stationary_group_elapsed_nanos:elapsed.toString(),sampled_stationary_group_elapsed_seconds:Number(elapsed)/1e9,checkpoint_projected_shortfall_metres:256-taxi.projected_progress,
 movement_snapshot_minus_armed_nanos:movement.snapshot_nanos-movement.armed_nanos,report_road_tick_to_last_console_tick:lastRoad.world_tick-taxi.observed_tick,runtime_last_completed_tick_to_last_console_tick:lastRoad.world_tick-rt.totals.last_game_tick,
 runtime_completed_tick_seconds:rt.totals.server_ticks.sum_nanos/1e9,runtime_mean_completed_tick_millis:rt.totals.server_ticks.mean_nanos/1e6,runtime_max_completed_tick_seconds:rt.totals.server_ticks.max_nanos/1e9,
 journey_window_completed_tick_seconds:rt.windows.journeys.server_ticks.sum_nanos/1e9,transport_pass_seconds:rt.totals.transport_passes.sum_nanos/1e9,
 observed_memory_delta_seconds:final.elapsed_seconds-memory[0].elapsed_seconds,observed_memory_gc_millis_delta:final.gc_millis-memory[0].gc_millis,current_step_sample_delta_seconds:cm.at(-1).elapsed_seconds-cm[0].elapsed_seconds,current_step_sample_gc_millis_delta:cm.at(-1).gc_millis-cm[0].gc_millis,
 sampled_heap_high_water_bytes:Math.max(...memory.map(x=>x.heap_used_bytes)),sampled_heap_max_bytes:final.heap_max_bytes,thread_count:threads.length,io_named_timed_waiting_threads:threads.filter(t=>/^thread_id=\d+ name=IO-Worker-\d+ state=TIMED_WAITING/.test(t)).length,max_captured_frames_per_thread:maxFrames},
 constraints:["All computations use saved original bytes and selected primary source; no native model or fabricated acceptance input ran.","Flat counters and pose are sample facts, not every-tick call proof; no Java-object continuity or reset history is inferred.","Source excerpts distinguish whole current regenerated inputs from historical individual matches and do not claim installed bytecode identity.","No original endpoint, ZIP acquisition, behavior patch, timer or fixture-bound change was performed."]};
})