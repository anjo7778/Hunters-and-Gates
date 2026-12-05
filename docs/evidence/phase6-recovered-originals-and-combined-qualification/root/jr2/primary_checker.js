function verifyEd600RecoveredJourney(inputs,literal,H){
 "use strict";
 const checks=[];function check(name,ok,detail){checks.push({name,pass:!!ok,...(detail===undefined?{}:{detail})});if(!ok)throw Error(name);}
 const same=(a,b)=>{if(a===b)return true;if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return false;if(Array.isArray(a)!==Array.isArray(b))return false;const ak=Object.keys(a),bk=Object.keys(b);return ak.length===bk.length&&ak.every(k=>Object.prototype.hasOwnProperty.call(b,k)&&same(a[k],b[k]));};
 const ident=(raw,id,label)=>{const got=H.identity(raw);check(label+".bytes",got.size_bytes===id.size_bytes);check(label+".sha256",got.sha256===id.sha256);check(label+".git",got.git_blob===id.git_blob);};
 const expected={report:"6b4fd4e9cbeeb78589b7c910c4a3b43d35e1c02f",watchdog:"84ff4731010678a53e4a253f0b867055f676ef00",derived:"f7a447d197998ce196d5b68db60fd6f341394bf5",inspection:"ed3f015bdbd98ff8c9204c9beda83560f94a3362",recovery:"dfb7c5dde45275b8bb3e34c1ccff3685da30577c",ci_timeline:"75e4c7370d10c749f25405b7ada1193209493aff"};
 check("complete_input_count",literal.complete_saved_inputs.length===6);
 for(const x of literal.complete_saved_inputs){check("fixed."+x.key,x.git_blob===expected[x.key]);ident(inputs[x.key],x,"input."+x.key);}
 check("source_input_count",literal.full_source_inputs.length===15);
 for(const x of literal.full_source_inputs)ident(inputs.sources[x.key],x,"source."+x.key);
 const r=JSON.parse(inputs.report),d=JSON.parse(inputs.derived),rec=JSON.parse(inputs.recovery),ins=JSON.parse(inputs.inspection);
 const pointer=(obj,path)=>path.split("/").slice(1).reduce((a,k)=>a[k.replace(/~1/g,"/").replace(/~0/g,"~")],obj);
 for(const x of literal.report_selections){
  const raw=inputs.report.slice(x.utf16_start,x.utf16_end);
  check("report_span."+x.pointer,raw===x.text);
  check("report_utf8_start."+x.pointer,H.utf8(inputs.report.slice(0,x.utf16_start)).length===x.utf8_start);
  check("report_utf8_end."+x.pointer,H.utf8(inputs.report.slice(0,x.utf16_end)).length===x.utf8_end);
  ident(raw,x.selection_identity,"report_selection."+x.pointer);
  check("report_pointer."+x.pointer,same(JSON.parse(raw),pointer(r,x.pointer)));
 }
 check("selected_report_span_count",literal.report_selections.length===36);
 for(const x of literal.source_selections){
  const raw=inputs.sources[x.key],selection=raw.slice(x.utf16_start,x.utf16_end);
  check("source_span."+x.key+"."+x.first_line,selection===x.text);
  check("source_line."+x.key+"."+x.first_line,raw.slice(0,x.utf16_start).split("\n").length===x.first_line);
  check("source_utf8."+x.key+"."+x.first_line,H.utf8(raw.slice(0,x.utf16_start)).length===x.utf8_start&&H.utf8(raw.slice(0,x.utf16_end)).length===x.utf8_end);
  ident(selection,x.selection_identity,"source_selection."+x.key+"."+x.first_line);
 }
 check("source_span_count",literal.source_selections.length===12);
 check("whole_watchdog_literal",literal.whole_original_watchdog_text===inputs.watchdog);
 check("whole_derived_literal",literal.whole_derived_observer_document===inputs.derived);
 check("source_commit",r.source_commit==="ed600a3db3aa4094b83d755060bef2c96b2bcdf4");
 check("failed_actual_status",r.status==="failed");
 check("original_current_step",r.current_step==="wait for a real empty charter aircraft with open doors");
 check("original_failure",r.error==="Disposable city fixture watchdog: total deadline exceeded");
 check("fixture_and_original_total",r.fixture==="modern_complete"&&r.fixture_total_limit_millis===4500000);
 check("completed_checks",r.checks.length===993&&new Set(r.checks).size===993);
 check("last_completed_check",r.checks.at(-1)==="filter actual private_charter departures");
 check("no_charter_transaction_in_report",!Object.prototype.hasOwnProperty.call(r.ticket_transactions,"private_charter"));
 check("no_charter_journey_receipt_in_report",!Object.prototype.hasOwnProperty.call(r.journeys,"private_charter_journey"));
 check("prior_flight_paid_receipt",r.journeys.passenger_flight_journey.paid===5&&r.journeys.passenger_flight_journey.arrival_tick===64906&&r.journeys.passenger_flight_journey.gold_after===908308);
 check("derived_whole_value",d.section_key==="journey_movement_chunk_observation"&&d.section_present===true&&same(d.section,r.journey_movement_chunk_observation));
 check("derived_original_identity",d.original_report.git_blob===expected.report&&d.original_report.bytes===1536975&&d.original_report.sha256===literal.complete_saved_inputs.find(x=>x.key==="report").sha256);
 check("recovery_original_one_acquisition",rec.original_zip_attempts===1&&rec.independent_second_zip_download===false);
 check("recovery_complete_four_frames",rec.frames.length===4&&rec.aggregate_omissions.length===0&&rec.all_declared_exports_accounted_for===true);
 check("recovery_strict_report_and_replay",rec.raw_report_parse.state==="strict_utf8_json_parsed"&&rec.whole_derived_observer_replay.whole_value_replayed_from_original===true);
 check("inspection_exact_source",ins.source===r.source_commit&&ins.source_tree===literal.source.tree&&ins.source_parent===literal.source.ordered_parents[0]&&ins.source_role==="push_head");
 check("inspection_complete_crc_hash",ins.inspection_complete===true&&ins.all_member_crcs_checked===true&&ins.all_original_member_hashes_unchanged_after_inspection===true&&ins.original_zip_hash_unchanged_after_inspection===true);
 const w=r.watchdog;
 check("watchdog_exact_total",w.reason==="total"&&w.total_elapsed_ms===4500017&&w.total_limit_ms===4500000);
 check("watchdog_step_fields",w.step_sequence===993&&w.step_elapsed_ms===5049&&w.step_limit_ms===240000);
 check("watchdog_freshness_literal",w.evidence_scope==="last completed report; no post-timeout world queries");
 for(const [k,v] of Object.entries({reason:"total",step_sequence:993,step_elapsed_ms:5049,total_elapsed_ms:4500017,step_limit_ms:240000,total_limit_ms:4500000}))check("watchdog_text."+k,inputs.watchdog.split("\n").includes(k+"="+v));
 const threads=inputs.watchdog.split(/\n(?=thread_id=)/),server=threads.find(x=>/name=Server thread state=RUNNABLE/.test(x));
 check("actual_server_thread_present",typeof server==="string");
 check("actual_server_wait_until_next_tick",server.includes("net.minecraft.server.MinecraftServer.waitUntilNextTick:826")&&server.includes("net.minecraft.util.thread.BlockableEventLoop.waitForTasks:142"));
 check("no_current_process_unloads_stack",!server.includes("ChunkMap.processUnloads"));
 const n=r.native_waits.private_charter;
 check("one_current_native_wait",Object.keys(r.native_waits).length===1);
 check("charter_78_native_reads",n.progress.length===78&&n.schedule_revalidations===78);
 check("native_clock_policy",n.policy==="finite_native_air_rotation_v1"&&n.native_transport_mode==="AIRPLANE"&&n.quantum_millis===50);
 check("entry_clock",n.entry_server_tick===65143&&n.entry_native_millis===1796456559621);
 check("frozen_native_bound",n.budget_millis===2050250&&n.budget_ticks===41005&&n.deadline_native_millis===1796458609871);
 check("original_nested_air_limits",n.stall_wall_limit_millis===240000&&n.boarding_wall_limit_millis===2700000&&n.fixture_total_limit_millis===2700000);
 check("entry_and_progress_wall",n.entry_wall_delay_millis===0&&n.progress[0].wall_elapsed_millis===0&&n.boarding_wall_elapsed_millis===388280);
 const last=n.progress.at(-1);
 check("last_retained_read",last.server_tick===72908&&last.native_millis===1796456947871&&last.wall_elapsed_millis===388279);
 for(let i=0;i<n.progress.length;i++){const q=n.progress[i],prev=i?n.progress[i-1]:q;
  check("progress."+i+".monotone",q.server_tick>=prev.server_tick&&q.native_millis>=prev.native_millis&&q.wall_elapsed_millis>=prev.wall_elapsed_millis);
  check("progress."+i+".tick_relation",q.native_millis-n.entry_native_millis===(q.server_tick-n.entry_server_tick)*50);
  check("progress."+i+".no_selected_riding_string",q.riding_native_vehicle==="");
  check("progress."+i+".bounded_fleet",q.native_fleet.length>=2&&q.native_fleet.length<=4);
  for(const f of q.native_fleet)check("progress."+i+".compact."+f.vehicle,same(Object.keys(f).sort(),["models","on_route","path_sections","siding","vehicle"]));
 }
 check("last_remaining_native_deadline",n.deadline_native_millis-last.native_millis===1662000);
 check("native_elapsed",last.native_millis-n.entry_native_millis===388250);
 const gap=s=>Math.max(s.departures[0]+s.repeat_millis-s.departures.at(-1),...s.departures.slice(1).map((v,i)=>v-s.departures[i]));
 let rotation=0,residual=0,active=0;
 for(const q of n.schedules){check("schedule.max_gap."+q.siding,gap(q)===q.maximum_gap_millis);rotation+=gap(q)+q.circuit_millis+10050;if(q.active_at_entry){residual=q.circuit_millis+10050;active++;}check("schedule.fixed_mode."+q.siding,q.max_vehicles===2&&q.manual===false&&q.repeat_infinitely===false&&q.use_real_time===false);}
 check("saved_native_budget_arithmetic",active===1&&rotation===1742527&&residual===307712&&Math.ceil((rotation+residual)/50)*50===2050250);
 check("entry_vs_final_fleet",n.entry_fleet.length===3&&n.final_fleet.length===2);
 check("two_fleet_transitions",literal.actual_fleet_membership_transitions.length===2&&literal.actual_fleet_membership_transitions[1].index===28);
 for(const f of n.final_fleet)check("last_fleet_ineligible_sample."+f.vehicle,f.on_route===false&&f.current_platform==="0"&&f.next_platform==="0"&&f.current_route==="0"&&f.next_route==="0"&&f.door_multiplier===-1);
 check("last_fleet_one_per_siding",new Set(n.final_fleet.map(f=>f.siding)).size===2);
 check("frozen_schedule_revalidation",same(n.schedules.map(({active_at_entry,...x})=>x),n.final_schedules.map(({active_at_capture,...x})=>x)));
 const m=r.journey_movement_chunk_observation,v=m.vehicle_ticking;
 check("movement_counter_limits",m.counters.movements===8440&&m.counters.movement_returns===8440&&m.counters.movement_abrupt===0&&m.counters.requests===5407&&m.counters.request_returns===5407&&m.counters.request_abrupt===0);
 check("movement_capture_state",m.active_movements.length===0&&m.active_requests.length===0&&m.counters.observer_errors===0);
 check("movement_retention",m.retained_completed_requests.length===5&&m.completed_requests_not_retained===5402);
 for(const q of m.retained_completed_requests){check("retained_request_return."+q.request_id,q.normal_return===true&&q.state==="normal_return");const a=literal.arithmetic.movement_request_intervals.find(x=>x.request_id===q.request_id);check("retained_request_arithmetic."+q.request_id,a.whole_request_elapsed_nanos===q.elapsed_nanos_at_snapshot&&(a.managed_block_elapsed_nanos===null||a.managed_block_elapsed_nanos===q.original_managed_block.ended_nanos-q.original_managed_block.began_nanos));}
 for(const [id,total,wait,gapN] of [[3963,50573591345,168110,50572660777],[4795,28501632435,55545575,28445880192]]){
  const q=m.retained_completed_requests.find(x=>x.request_id===id);
  check("long_request."+id,q.elapsed_nanos_at_snapshot===total&&q.original_managed_block.ended_nanos-q.original_managed_block.began_nanos===wait&&q.original_join.began_nanos-q.original_managed_block.ended_nanos===gapN);
  check("actual_future_reference."+id,q.future.factory_is_scheduled_future===true&&q.original_managed_block.actual_local_is_factory_future===true&&q.original_join.receiver_is_factory_future===true);
  check("long_request_flight_context."+id,q.movement.last_published_fixture_step.startsWith("passenger_flight leg 1 native movement checkpoint "));
 }
 check("latest_movement_before_charter",m.retained_completed_requests.filter(q=>q.request_id===5406||q.request_id===5407).every(q=>q.movement.last_published_fixture_step==="native doors and destination alighting for passenger_flight leg 1"));
 check("road_subject_not_charter",v.subject.ordinal===2&&v.subject.state==="closed"&&v.subject.close_reason==="original_road_completion_checks_passed"&&v.subject.entity_uuid==="a5268e4d-2a10-313b-a56d-d284cfd85898");
 check("road_subject_reference_coverage",v.subject.held_observations===2542&&v.subject.held_reference_changes===0&&v.previous_subjects_not_retained===1);
 check("road_close_age",m.snapshot_nanos-v.subject.closed_nanos===3750651828238);
 const site=name=>v.original_sites.find(x=>x.site===name);
 check("road_actual_range_true",site("entity_ticking_range").true_returns===4444&&site("entity_ticking_range").false_returns===0);
 check("road_actual_tick_returns",site("original_entity_tick").normal_returns===4444&&site("original_entity_tick").abrupt_unwinds===0);
 check("road_lookup_only_totals",site("diagnostics_uuid_lookup").normal_returns===54&&site("diagnostics_uuid_lookup").nonnull_entity_returns===54&&!v.retained_completed_calls.some(x=>x.site==="diagnostics_uuid_lookup"));
 check("road_scope_refusal_limit",v.active_scope_refusals===7&&site("native_ticking_end").entered===8&&site("native_ticking_end").normal_returns===1&&site("native_ticking_end").abrupt_unwinds===0);
 const tokens={
  transit:['nativeWaitFor("wait for a real empty charter aircraft with open doors",()->charterOffer(ride))','nativeWait(ride,leg);','if(leg.nativeReading==null)return false;','if(offer.available()){ride.charterAircraft=offer.aircraft();return true;}','PrivateAirService.offer(player,ride.origin.id(),ride.destination.id())'],
  private_air:['aircraft.vehicleExtraData.getDoorMultiplier()<=0','riders(aircraft)!=0||!state.passengers(record).isEmpty()||reservation(state,aircraft.getId())!=null','Offer offer=offer(player,origin,destination);','!PlayerGuildFunds.spend(player,offer.fare())'],
  air_timetable:['require(!vehicles.isEmpty()&&vehicles.size()<=2','frozen.equals(normalized)','facts.put("fixture_total_limit_millis",2700000)','String riding=requestedVehicle!=0&&simulator.isRiding'],
  watchdog:['last completed report; no post-timeout world queries','totalStart'],
 };
 for(const [key,list] of Object.entries(tokens))for(let i=0;i<list.length;i++)check("source_semantic_token."+key+"."+i,inputs.sources[key].includes(list[i]),list[i]);
 check("all_interpretation_limits_true",Object.values(literal.interpretation_limits).every(x=>x===true));
 return{schema:1,kind:"ed600_recovered_jr2_charter_source_decision_static_proof",scope:"Actual saved UTF8/JSON identity, whole derived-value equality, literal offsets, captured-clock arithmetic and exact source predicates only. No native execution, original acquisition, decoder factory, behavioral test or causal simulation.",checks:checks.length,all_passed:true,decision:"No additional supported source correction; preserve actual TOTAL failure and unresolved actual Offer/service history.",arithmetic:literal.arithmetic,results:checks};
}
