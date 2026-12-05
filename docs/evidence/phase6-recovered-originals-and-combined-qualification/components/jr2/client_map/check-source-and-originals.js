(function verifyEd600RecoveredWitness(H,I){
"use strict";
const checks=[];function ok(n,v){if(!v)throw Error(n);checks.push(n);}
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const B=JSON.parse(I.binding),R=JSON.parse(I.report),D=JSON.parse(I.derived),P=JSON.parse(I.recovery);
for(const key of ["report","watchdog","derived","inspection","recovery"])ok("whole saved original/custody identity "+key,same(H.identity(I[key]),B.actual_original[key]));
ok("fixed report identity",B.actual_original.report.git_blob==="6b4fd4e9cbeeb78589b7c910c4a3b43d35e1c02f"&&B.actual_original.report.size_bytes===1536975&&B.actual_original.report.sha256==="81b56c6775a489783dceb0f41ed4ad7c21693851396f4e6447c44951b0e704f9");
ok("actual ED600 source",R.source_commit===B.actual_original.source&&R.source_commit==="ed600a3db3aa4094b83d755060bef2c96b2bcdf4");
ok("actual original run/job",B.actual_original.run_id===47490471534&&B.actual_original.job_id===145581813559);
ok("root recovery four frames and no omissions",P.frames.length===4&&P.aggregate_omissions.length===0&&P.all_declared_exports_accounted_for===true);
ok("root recovered whole derived value with strict parse and no acceptance",P.whole_derived_observer_replay.whole_value_replayed_from_original===true&&P.raw_report_parse.state==="strict_utf8_json_parsed"&&P.native_acceptance===false);
ok("whole derived labels exact",D.kind==="derived_whole_journey_movement_report_section"&&D.section_key==="journey_movement_chunk_observation"&&D.section_present===true&&D.source_commit===R.source_commit&&D.original_report.git_blob===B.actual_original.report.git_blob);
function deep(a,b){if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return Object.is(a,b);if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>deep(v,b[i]));const x=Object.keys(a).sort(),y=Object.keys(b).sort();return same(x,y)&&x.every(k=>deep(a[k],b[k]));}
ok("ordinary JSON analysis views agree on the whole movement value",deep(R.journey_movement_chunk_observation,D.section));
function slice(raw,s){return raw.slice(s.start_utf16,s.end_utf16)===s.literal&&H.utf8(raw.slice(0,s.start_utf16)).length===s.start_utf8&&same(H.identity(s.literal),s.identity);}
for(const [n,s]of B.report_selections.entries())ok("exact original report UTF8 slice "+n,slice(I.report,s));
for(const [n,s]of B.watchdog_selections.entries())ok("exact original watchdog UTF8 slice "+n,slice(I.watchdog,s));
for(const [path,id]of Object.entries(B.selected_complete_source_identities))ok("complete ED600 source identity "+path,typeof I.sources[path]==="string"&&same(H.identity(I.sources[path]),id));
for(const [n,s]of B.source_selections.entries()){const raw=I.sources[s.path];ok("exact ED600 source span "+n,slice(raw,s)&&raw.split("\n").slice(s.start_line-1,s.end_line).join("\n")===s.literal);}
ok("all forty report/two watchdog/twenty-one source selections accounted",B.report_selections.length===40&&B.watchdog_selections.length===2&&B.source_selections.length===21&&Object.keys(B.selected_complete_source_identities).length===10);
const m=R.journey_movement_chunk_observation,v=m.vehicle_ticking,w=R.native_waits.private_charter;
ok("original total failure and exact step",R.status==="failed"&&R.error==="Disposable city fixture watchdog: total deadline exceeded"&&R.current_step==="wait for a real empty charter aircraft with open doors");
ok("outer deadline exact",R.fixture_total_limit_millis===4500000&&R.watchdog.reason==="total"&&R.watchdog.step_sequence===993&&R.watchdog.step_elapsed_ms===5049&&R.watchdog.total_elapsed_ms===4500017&&R.watchdog.step_limit_ms===240000&&R.watchdog.total_limit_ms===4500000);
ok("outer last-completed-report limit literal",R.watchdog.evidence_scope==="last completed report; no post-timeout world queries");
ok("watchdog dump exact total metadata",I.watchdog.includes("reason=total\nstep=wait for a real empty charter aircraft with open doors\nstep_sequence=993\nstep_elapsed_ms=5049\ntotal_elapsed_ms=4500017\nstep_limit_ms=240000\ntotal_limit_ms=4500000"));
const server=B.watchdog_selections[1].literal;
ok("actual selected server stack is next-tick wait",server.includes("thread_id=2701 name=Server thread")&&server.includes("BlockableEventLoop.waitForTasks:142")&&server.includes("MinecraftServer.waitUntilNextTick:826")&&!server.includes("ServerChunkCache.getChunk")&&!server.includes("processUnloads"));
ok("watchdog bounds and observed selected thread counts",I.watchdog.includes("limits=candidates 512, threads 64, frames 48, characters 131072")&&I.watchdog.includes("observed_thread_count=26\nselected_thread_count=26"));
ok("parent and vehicle snapshots remain nonterminal",m.snapshot_state==="current_retained_nonterminal_state"&&v.state==="current_retained_nonterminal_state"&&m.closed_nanos===0&&v.closed_nanos===0);
ok("movement cutoff and vehicle snapshot exactly agree",m.snapshot_nanos===4693204893418&&m.observation_cutoff_nanos===m.snapshot_nanos&&v.snapshot_nanos===m.snapshot_nanos);
ok("only last of two road subjects retained",v.subjects_begun===2&&v.previous_subjects_not_retained===1&&v.subject.ordinal===2);
const road=R.native_journey_observations.border_taxi_road;
ok("retained subject matches exact border taxi ticket and native identities",road.mode==="TAXI"&&road.ticket===v.subject.ticket_uuid&&road.native_vehicle===v.subject.vehicle_uuid&&road.native_entity===v.subject.entity_uuid);
ok("last road subject completed and closed",v.subject.state==="closed"&&v.subject.close_reason==="original_road_completion_checks_passed"&&v.subject.closed_nanos===942553065180);
ok("taxi completion assertion present",R.checks.includes("verify actual border_taxi alighting at the generated destination"));
ok("actual held-reference coverage",v.subject.held_observations===2542&&v.subject.held_reference_changes===0&&v.subject.last_held_same_boarded_reference===true&&v.subject.boarded_identity_hash_diagnostic===v.subject.last_held_identity_hash_diagnostic);
ok("vehicle close age arithmetic",m.snapshot_nanos-v.subject.closed_nanos===3750651828238);
ok("vehicle last-held age arithmetic",m.snapshot_nanos-v.subject.last_held_observed_nanos===3756557052976);
ok("current manager timestamp does not refresh closed subject",v.original_manager_receiver.last_observed_nanos===4693182606773&&m.snapshot_nanos-v.original_manager_receiver.last_observed_nanos===22286645&&v.subject.closed_nanos<v.original_manager_receiver.last_observed_nanos);
ok("one original manager reference observed",v.original_manager_receiver.binding_state==="original_receiver_observed"&&v.original_manager_receiver.observations===70955&&v.original_manager_receiver.different_receiver_observations===0);
ok("world observation counters bounded to original owner scope",v.original_world_tick.entered===70955&&v.original_world_tick.normal_returns===70955&&v.original_world_tick.abrupt_unwinds===0);
const sites=Object.fromEntries(v.original_sites.map(x=>[x.site,x]));
ok("all nine native site rows",v.original_sites.length===9);
ok("fifty-four original scoped UUID calls returned nonnull",sites.diagnostics_uuid_lookup.entered===54&&sites.diagnostics_uuid_lookup.normal_returns===54&&sites.diagnostics_uuid_lookup.nonnull_entity_returns===54&&sites.diagnostics_uuid_lookup.null_entity_returns===0&&sites.diagnostics_uuid_lookup.abrupt_unwinds===0);
ok("lookup reference equality rows were not retained",v.retained_completed_calls.every(x=>x.site!=="diagnostics_uuid_lookup")&&v.active_calls.length===0);
ok("actual ticking start/end entries and observed returns",sites.native_ticking_start.entered===7&&sites.native_ticking_start.normal_returns===7&&sites.native_ticking_end.entered===8&&sites.native_ticking_end.normal_returns===1&&sites.native_ticking_end.abrupt_unwinds===0);
ok("eligibility reports actual false/true returns",sites.subject_is_removed.false_returns===8888&&sites.subject_is_removed.true_returns===0&&sites.discard_policy.false_returns===4444&&sites.discard_policy.true_returns===0&&sites.entity_frozen.false_returns===4444&&sites.entity_frozen.true_returns===0&&sites.entity_ticking_range.true_returns===4444&&sites.entity_ticking_range.false_returns===0);
ok("actual original tick methods returned",sites.tick_nonpassenger.normal_returns===4444&&sites.original_entity_tick.normal_returns===4444);
ok("native site entered/return/refusal accounting",v.original_sites.reduce((n,x)=>n+x.entered,0)===31177&&v.original_sites.reduce((n,x)=>n+x.normal_returns,0)===31170&&v.original_sites.reduce((n,x)=>n+x.abrupt_unwinds,0)===0&&v.active_scope_refusals===7);
ok("vehicle retained-calls accounting",v.completed_calls===31170&&v.retained_completed_calls.length===5&&v.completed_calls_not_retained===31165&&v.observer_errors===0&&v.scope_refusals===0&&v.owner_scope_refusals===0);
ok("vehicle limits remain original",v.limits.active_calls===2&&v.limits.native_references===3&&v.limits.retained_subjects===1&&v.limits.payload==="inside_unchanged_parent_65536_bytes_2048_lines");
ok("movement counters and omissions exact",m.counters.movements===8440&&m.counters.movement_returns===8440&&m.counters.movement_abrupt===0&&m.counters.requests===5407&&m.counters.request_returns===5407&&m.counters.request_abrupt===0&&m.counters.observer_errors===0&&m.active_movements.length===0&&m.active_requests.length===0&&m.completed_requests_not_retained===5402&&m.retained_completed_requests.length===5);
ok("movement original payload bounds preserved",m.limits.payload_bytes===65536&&m.limits.payload_lines===2048);
const q3963=m.retained_completed_requests.find(x=>x.request_id===3963),q4795=m.retained_completed_requests.find(x=>x.request_id===4795);
for(const q of [q3963,q4795])ok("retained flight request actual future reference correlation "+q.request_id,q.normal_return===true&&q.future.factory_is_scheduled_future===true&&q.original_managed_block.actual_local_is_factory_future===true&&q.original_join.receiver_is_factory_future===true&&q.movement.last_published_fixture_step.startsWith("passenger_flight"));
ok("longest retained request elapsed and measured call gap are separate",q3963.ended_nanos-q3963.began_nanos===50573591345&&q3963.original_managed_block.ended_nanos-q3963.original_managed_block.began_nanos===168110&&q3963.original_join.began_nanos-q3963.original_managed_block.ended_nanos===50572660777);
ok("second retained request elapsed and measured call gap are separate",q4795.ended_nanos-q4795.began_nanos===28501632435&&q4795.original_managed_block.ended_nanos-q4795.original_managed_block.began_nanos===55545575&&q4795.original_join.began_nanos-q4795.original_managed_block.ended_nanos===28445880192);
ok("last requests are completed flight alighting observations",m.retained_completed_requests.filter(x=>x.request_id===5406||x.request_id===5407).every(x=>x.movement.last_published_fixture_step==="native doors and destination alighting for passenger_flight leg 1"&&x.normal_return===true));
ok("charter retained native rows and fixed entry",w.progress.length===78&&w.schedule_revalidations===78&&w.entry_server_tick===65143&&w.entry_native_millis===1796456559621&&w.deadline_native_millis===1796458609871&&w.budget_millis===2050250&&w.residual_millis===307712);
let prior=w.entry_native_millis;
for(const row of w.progress){if(row.native_millis<prior||(row.native_millis-w.entry_native_millis)!==(row.server_tick-w.entry_server_tick)*50||row.riding_native_vehicle!=="")throw Error("native charter row relation");prior=row.native_millis;}
ok("all seventy-eight original charter clock rows nonregressing with exact tick relation and empty riding ID",true);
ok("last original charter row arithmetic",w.progress.at(-1).server_tick===72908&&w.progress.at(-1).wall_elapsed_millis===388279&&w.progress.at(-1).native_millis-w.entry_native_millis===388250&&w.deadline_native_millis-w.progress.at(-1).native_millis===1662000);
ok("nested AIR wall bound remains separate",w.fixture_total_limit_millis===2700000&&w.boarding_wall_limit_millis===2700000&&R.fixture_total_limit_millis===4500000);
ok("runtime is retained non-active snapshot with no reopen samples",R.runtime_cost.active_ticks===0&&R.runtime_cost.active_transport_passes===0&&R.runtime_cost.unbalanced_contexts===0&&R.runtime_cost.observer_errors===0&&R.runtime_cost.totals.last_game_tick===72947&&R.runtime_cost.windows.reopen.server_ticks.count===0);
ok("latest memory sample retains its older elapsed clock",R.memory.length===180&&R.memory.at(-1).elapsed_seconds===4486&&R.memory.at(-1).gc_millis===37085);
function body(name){const p=Object.keys(I.sources).find(p=>p.endsWith("/"+name));if(!p)throw Error("source missing "+name);return I.sources[p];}
const watch=body("CityFixtureWatchdog.java"),vehicle=body("JourneyVehicleTickingObservation.java"),movement=body("JourneyMovementChunkObservation.java"),roadSource=body("RenderedModernRoadJourneys.java"),traffic=body("RoadTrafficServer.java"),world=body("RenderedModernWorldSmoke.java");
ok("source watchdog copies prior report and changes only outer failure record",watch.includes("JsonObject failed = JsonParser.parseString(latestReport).getAsJsonObject();")&&watch.includes('details.addProperty("evidence_scope", "last completed report; no post-timeout world queries")'));
ok("source native progress refreshes stall baseline only after actual advance",watch.includes("long progressedAt=old.entry()>=0&&current>old.current()?observedAt:previous.stepStart();")&&watch.includes("if(old.entry()>=0&&current==old.current())return true;"));
ok("source outer total clock unchanged and expiry priority",watch.includes("long totalElapsed = now - totalStart;")&&watch.includes('String reason = totalElapsed > totalLimit ? "total"'));
ok("source actual held body re-read and identity checked",roadSource.includes("AutomobileEntity auto=(AutomobileEntity)p.getVehicle();")&&roadSource.includes("require(auto.getUUID().equals(ride.entity)&&ticket.vehicle().equals(ride.vehicle)")&&roadSource.includes("JourneyVehicleTickingObservation.held(p,auto,ride.ticket,ride.vehicle,ride.entity,now,false);"));
ok("source original diagnostics lookup remains fresh",traffic.includes("Entity raw=level.getEntity(vehicle.entityId());")&&traffic.includes('result.put("nativeTicks",Integer.toString(auto.tickCount));'));
ok("source observation release follows original completion guards",roadSource.indexOf("JourneyVehicleTickingObservation.release(p,ride.ticket);")>roadSource.indexOf('require(PlayerGuildFunds.balance(p)==ride.goldAfter,"A road journey charged native gold again after its ticket purchase")'));
ok("source lifecycle labels are manager methods",body("JourneyVehicleLifecycleMixin.java").includes("Original manager methods, not direct callback acknowledgements")&&body("JourneyVehicleLifecycleMixin.java").includes('method="stopTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V"'));
ok("source entries increment before bounded refusal",vehicle.includes("Site count = s.sites[site]; count.entered++;")&&vehicle.includes("if (s.active.size() >= ACTIVE_LIMIT) { s.refusals++; return null; }"));
ok("source only retained calls carry lookup reference equality",vehicle.includes('result.put("same_latest_held_reference", call.resultSameHeld);')&&vehicle.includes("new Call[]{s.first, s.previous, s.latest, s.longest, s.secondLongest}"));
ok("source global snapshot step does not refresh subject observations",vehicle.includes('out.put("last_published_fixture_step", step);')&&vehicle.includes('context.put("last_held_observed_nanos", s.heldObservedNanos);'));
ok("source observer terminal close occurs on actual fixture publication only",movement.includes('if (terminal) close("existing_fixture_terminal_report");')&&world.includes('JourneyMovementChunkObservation.snapshot(step==null?"startup":step.name,"passed".equals(status)||"failed".equals(status))'));
ok("source actual parent payload fallback unchanged",movement.includes("if (bytes > PAYLOAD_BYTES || lines > PAYLOAD_LINES)")&&movement.includes('"snapshot_state", "payload_bound"'));
return{
 schema:1,kind:"independent-ed600-recovered-witness-proof",status:"clear",checks_count:checks.length,checks,
 binding:H.identity(I.binding),original_report:B.actual_original.report,original_watchdog:B.actual_original.watchdog,whole_derived:B.actual_original.derived,
 exact_literal_counts:{report:40,watchdog:2,source_spans:21,complete_source_bodies:10},
 arithmetic:B.computed,
 interpretation_limits:["Ordinary JSON object-view comparison is supplemental to root's strict whole-value replay; exact original text and selected number lexemes remain preserved separately.","Observed lifecycle method entries beyond active-call capacity have no measured return classification; they are not false or abrupt native outcomes.","The last road subject is closed and does not observe private-charter aircraft eligibility.","The watchdog outer failure time and current step do not refresh nested original evidence.","No measured flight request duration is relabeled as time inside managedBlock; no unobserved intervening cause is inferred.","No source behavior correction, runtime efficacy or combined qualification is established."],
 actions:{new_original_log_requests:0,new_original_artifact_requests:0,source_changes:0,ref_changes:0,native_runtime_calls:0}
};
})