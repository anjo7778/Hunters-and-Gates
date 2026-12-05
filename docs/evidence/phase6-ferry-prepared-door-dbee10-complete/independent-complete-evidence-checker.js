(function(){
"use strict";
const FIXED={
  "report": "cab499bd58c555e492650f26ea9956b8b4c9335b",
  "derived": "5b217f6b35f10c68b4b334434741ca0db1c757a7",
  "watchdog": "5f47f528588b1e07a0be0910eabdd23506df7455",
  "inspection": "a55c5736c33ce008e29fcc21f6806719646c5ca0",
  "recovery": "621effdb3d843927f48751e436bcd2cf0853c447",
  "log": "3da1cc5bfde22d3ac0cbfc8ebebfe35af8c35da7",
  "terminal": "cd5aecae7b9fb83571eebca4515696e2dc5c8e78",
  "controller": "06401be5cef3dd683d76f5e42554ac73b7f3319e",
  "bound": "cd5f1e4a1c1cc9766ab30df8a62739d0c923ae31",
  "observation": "146847ae46ff09d739fa357ed28f76659174cc56",
  "protocol_source": "fcf7087caa02dc143dee0aefa073ee182eb6638c",
  "approach": "c6efb9b63eae6a4a19d939bb70f09158f75ec603",
  "watchdog_source": "9f45488951617244f11d0ed01b9bdb815af89581"
};
const SOURCE="dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c";
function canonical(v){if(Array.isArray(v))return "["+v.map(canonical).join(",")+"]";if(v&&typeof v==="object")return "{"+Object.keys(v).sort().map(k=>JSON.stringify(k)+":"+canonical(v[k])).join(",")+"}";return JSON.stringify(v);}
function topValues(text){
 let i=0;const out={};function ws(){while(/\s/.test(text[i]||"")&&i<text.length)i++;}
 function str(){const begin=i++;while(i<text.length){const c=text[i++];if(c==="\\")i++;else if(c==='"')return text.slice(begin,i);}throw Error("unterminated JSON string");}
 function val(){ws();if(text[i]==='"'){str();return;}if(text[i]==="{"||text[i]==="["){const open=text[i++],close=open==="{"?"}":"]";ws();if(text[i]===close){i++;return;}while(i<text.length){if(open==="{"){str();ws();if(text[i++]!==":")throw Error("colon");}val();ws();if(text[i]===close){i++;return;}if(text[i++]!==",")throw Error("comma");ws();}throw Error("container");}const begin=i;while(i<text.length&&!/[\s,}\]]/.test(text[i]))i++;if(begin===i)throw Error("scalar");}
 ws();if(text[i++]!=="{")throw Error("root");ws();while(text[i]!=="}"){const key=JSON.parse(str());ws();if(text[i++]!==":")throw Error("root colon");ws();const start=i;val();const end=i;if(Object.prototype.hasOwnProperty.call(out,key))throw Error("duplicate root key");out[key]={start,end,raw:text.slice(start,end)};ws();if(text[i]==="}")break;if(text[i++]!==",")throw Error("root comma");ws();}i++;ws();if(i!==text.length)throw Error("trailing");return out;
}
function verify(inputs,G){
 const checks=[],identities={};const check=(name,condition,detail)=>{if(!condition)throw Error("CHECK_FAILED "+name);checks.push({name,pass:true,...(detail===undefined?{}:{detail})});};
 for(const [key,sha]of Object.entries(FIXED)){check("complete input available: "+key,typeof inputs[key]==="string");identities[key]=G.identity(inputs[key]);check("Git identity: "+key,identities[key].git_blob===sha);}
 const r=JSON.parse(inputs.report),d=JSON.parse(inputs.derived),ins=JSON.parse(inputs.inspection),recovery=JSON.parse(inputs.recovery),terminal=JSON.parse(inputs.terminal);
 const wait=r.native_waits.coastal_ferry,prep=r.native_journey_observations.coastal_ferry_leg1_fresh_ferry_window,p=r.native_rail_protocol_observation;
 const lines=inputs.log.split("\n");
 const parse=(marker)=>lines.flatMap((line,i)=>{const at=line.indexOf(marker);if(at<0)return[];const start=line.indexOf("{",at+marker.length);if(start<0)return[];return[{line:i+1,value:JSON.parse(line.slice(start))}];});
 const boarding=parse("Native passenger boarding diagnostic "),timetable=parse("Native passenger timetable diagnostic "),consolePrep=parse("HG_FERRY_FRESH_OPENING ");
 check("source and original failed status",r.source_commit===SOURCE&&r.status==="failed");
 check("native schedule failure and leg1",r.error==="Disposable city fixture watchdog: native-schedule deadline exceeded"&&r.current_step==="walk through the actual native open doors for coastal_ferry leg 1");
 check("terminal run binding",terminal.run.id===47471492426&&terminal.run.head_sha===SOURCE&&terminal.run.event==="push"&&terminal.run.run_attempt===1&&terminal.run.conclusion==="failure");
 const job=terminal.jobs.jobs.find(j=>j.id===145520865885);check("terminal job binding",job&&job.name==="rendered-coastal-ferry"&&job.conclusion==="failure");
 check("native step failed, strict skipped, collection/upload succeeded",job.steps.find(s=>s.number===7).conclusion==="failure"&&job.steps.find(s=>s.number===8).conclusion==="skipped"&&[9,10].every(n=>job.steps.find(s=>s.number===n).conclusion==="success"));
 check("no accepted reader replay",ins.native_acceptance_granted===false&&ins.strict_replay.executed===false&&ins.strict_replay.status==="not_requested");
 check("all members CRC and post hashes preserved",ins.all_member_crcs_checked===true&&ins.all_original_member_hashes_unchanged_after_inspection===true&&ins.original_zip_hash_unchanged_after_inspection===true);
 check("four complete recovery frames, zero omissions",recovery.complete_frames===4&&recovery.omissions.length===0);
 check("whole derived value equals complete original report",d.section_key==="native_rail_protocol_observation"&&d.section_present===true&&canonical(d.section)===canonical(p));
 check("derived source/report binding",d.source_commit===SOURCE&&d.original_report.git_blob===FIXED.report);
 for(const [key,name]of [["report","whole_original_report"],["watchdog","whole_original_watchdog"],["derived","whole_derived_protocol_value"]])check("recovery identity "+key,canonical(recovery[name])===canonical(identities[key]));
 check("complete five preparation rows with zero omission",prep.events_total===5&&prep.events_omitted===0&&prep.history_limit===8&&prep.history.length===5);
 check("complete five console rows equal report history",consolePrep.length===5&&canonical(consolePrep.map(x=>x.value))===canonical(prep.history));
 const phases=["supported_goal_prepared","same_goal_entry_pad_recentering","actual_entry_pad_restored","actual_crouched_hold","positive_same_vehicle_closure"];
 check("exact preparation phase order",canonical(prep.history.map(x=>x.phase))===canonical(phases));
 check("actual ticks and same original identity",canonical(prep.history.map(x=>x.client_tick))==="[1541,1543,1544,1544,1580]"&&prep.history.every(x=>x.preparation===1&&x.native_vehicle==="-3954317312335540787"&&x.car===0&&x.same_current_actor&&x.same_current_world));
 check("supported closed hold never released in complete history",prep.history.at(-1).positive_closure_observed===true&&prep.history.at(-1).observed_door_multiplier===-1&&prep.history.every(x=>x.fresh_window_released===false&&x.actual_standing_release===false));
 check("all 212 original boarding and timetable rows parse",boarding.length===212&&timetable.length===212&&boarding.every((x,i)=>x.value.sample===i+1));
 check("all 212 complete native progress rows remain unmounted",wait.progress.length===212&&wait.schedule_revalidations===212&&wait.progress.every(x=>x.riding_native_vehicle===""));
 check("all original timetable rows match report progression",wait.progress.every((x,i)=>x.native_millis===timetable[i].value.native_millis&&x.server_tick===timetable[i].value.server_tick));
 check("native clock advances monotonically",wait.progress.every((x,i)=>i===0||x.native_millis>wait.progress[i-1].native_millis));
 check("frozen entry and deadline",wait.entry_native_millis===1796440923146&&wait.deadline_native_millis===1796441361596&&wait.budget_millis===438450&&wait.rotation_millis===438449&&wait.residual_millis===0);
 check("both original component sidings inactive at entry",wait.schedules.length===2&&wait.schedules.every(s=>s.active_at_entry===false));
 const budgetParts=wait.schedules.map(s=>({vehicle:s.vehicle,maximum_gap_millis:s.maximum_gap_millis,circuit_millis:s.circuit_millis,stop_grace_plus_quantum:wait.stop_grace_millis+wait.quantum_millis,total:s.maximum_gap_millis+s.circuit_millis+wait.stop_grace_millis+wait.quantum_millis}));
 check("exact one-rotation arithmetic",budgetParts[0].total===272086&&budgetParts[1].total===166363&&budgetParts.reduce((s,x)=>s+x.total,0)===wait.rotation_millis&&Math.ceil(wait.rotation_millis/50)*50===wait.budget_millis);
 const b=n=>boarding[n-1].value,A="-3954317312335540787",B="4373146753300915184";
 check("closed stopped A sampled before first eligible window",b(19).fleet.some(v=>v.vehicle===A&&v.door_multiplier===-1&&v.moving===false&&v.route===wait.native_route)&&b(19).selected==="none");
 check("first A opening actually eligible",b(20).selected===A&&b(21).selected===A&&b(20).counts[5]===1&&b(21).counts[5]===1);
 check("wrong-route later A not selected",b(47).selected==="none"&&b(48).selected==="none"&&b(47).fleet.some(v=>v.vehicle===A&&v.route==="3507863179053775743"&&v.door_multiplier===1));
 check("other original B opening rejected by retained selection",b(105).selected==="none"&&b(105).counts[5]===1&&b(105).fleet.some(v=>v.vehicle===B&&v.door_multiplier===1&&v.moving===false&&v.native_doors_open===true));
 check("all samples 21 through 212 retain settled actual position",boarding.slice(20).every(x=>canonical(x.value.player)===canonical(b(21).player)&&x.value.on_ground===true));
 check("protocol is explicitly nonterminal retained state",p.snapshot_kind==="current_retained_nonterminal_state"&&p.snapshot_is_terminal===false&&p.observation_closed===false);
 check("one protocol context, no context/error omission",p.contexts_total===1&&p.contexts.length===1&&p.contexts_dropped===0&&p.local_start_contexts_dropped===0&&p.guide_contexts_dropped===0&&p.observer_errors===0);
 check("actual local start counts and no captured floor",p.local_start_calls_total===1018&&p.local_start_returns_observed===1018&&p.local_start_observations.length===1);
 const start=p.local_start_observations[0];
 check("original canMount/box count distinction",start.returns_observed===1018&&start.can_mount_true_calls===1018&&start.can_mount_returns===1018&&start.box_contains_returns===202&&start.box_contains_true===0&&start.first_floor_match_call==="not_observed"&&start.exceptional_returns===0);
 check("retained call detail and identity scope",start.retained_calls.length===2&&start.intermediate_call_details_omitted===1016&&start.retained_calls.every(x=>x.native_before.native_vehicle==="0"&&x.native_after.native_vehicle==="0"&&x.arguments.vehicle===A));
 check("no captured packet/guide/admission event in retained snapshot",p.calls_total===0&&p.events_total===1&&p.first_events.length===1&&p.last_events.length===0&&p.guide_observations.length===0);
 check("ticket and protocol same actual player/leg",p.contexts[0].player==="2c6c04d7-358b-3034-a651-77d6014b06da"&&p.contexts[0].ticket==="ae55c61d-693e-4464-8d51-878d4a20bf02"&&p.contexts[0].leg===1&&p.contexts[0].selected_vehicle===A);
 check("only completed ticket frame plus creation",canonical(Object.keys(r.screenshots).sort())==='["coastal_ferry_ticket","creation"]');
 check("last completed check is departure, no native ride completion",r.checks.at(-1)==="wait for the paid coastal_ferry leg 1 departure"&&Object.keys(r.journeys).length===0);
 check("watchdog exact reason and no post-timeout query scope",r.watchdog.reason==="native-schedule"&&r.watchdog.evidence_scope==="last completed report; no post-timeout world queries"&&inputs.watchdog.includes("reason=native-schedule\n"));
 check("watchdog server stack is next-tick wait at this instant",inputs.watchdog.includes("at net.minecraft.server.MinecraftServer.waitUntilNextTick:826"));
 check("source freezes only one fair rotation",inputs.bound.includes("then one complete fair siding")&&inputs.bound.includes("rotation=Math.addExact(rotation,Math.addExact(maximumGap(schedule),circuitWithGrace));"));
 check("source complete open selector remains original",inputs.controller.includes("boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&vehicle.persistentVehicleData.checkCanOpenDoors();")&&inputs.controller.includes("if(!origin||!destination||!route||!open||ride.charter&&vehicle.getId()!=ride.charterAircraft)continue;"));
 check("source prepares only after full current open selection",inputs.controller.includes("if(ferry&&!guideFerryPreparation(ride,leg,selected))return false;")&&inputs.controller.includes("if(!prepared.held||!prepared.closed)return false;"));
 check("source closure currently requires already-held body",inputs.controller.includes("if(!ferryContextMatches(ride,leg,prepared)||!prepared.held||prepared.closed||prepared.released"));
 check("source retains same prepared identity through absent current door",inputs.controller.includes("prepared.support!=null&&!prepared.released")&&inputs.controller.includes("selected=doors.stream().filter(door->sameRailDoor(prepared.door,door))"));
 check("source full support and actual posture release retained",inputs.controller.includes("if(!ferrySupportMatches(prepared)){resetFerryPreparation(ride,leg,\"support_lost_before_standing_release\");return false;}")&&inputs.controller.includes("if(mc.player.isShiftKeyDown()||mc.player.isCrouching()||mc.options.keyShift.isDown())return false;"));
 check("source current snapshot is not terminal native proof",inputs.protocol_source.includes('out.put("snapshot_is_terminal",false);')&&inputs.protocol_source.includes("next existing 15-second memory/report point"));
 const top=topValues(inputs.report);for(const [key,x]of Object.entries(top))check("exact top-level value parse: "+key,canonical(JSON.parse(x.raw))===canonical(r[key]));
 return {schema:1,kind:"independent_complete_dbee_ferry_evidence_checks_v1",native_acceptance_granted:false,behavior_model_or_native_execution:false,inputs:identities,checks,count:checks.length,facts:{source:SOURCE,run:47471492426,job:145520865885,preparation_phases:phases,preparation_total:5,preparation_omitted:0,boarding_samples:212,unmounted_progress:212,entry_native_millis:wait.entry_native_millis,deadline_native_millis:wait.deadline_native_millis,rotation_parts:budgetParts,rotation_millis:wait.rotation_millis,budget_millis:wait.budget_millis,last_report_native_millis:wait.progress.at(-1).native_millis,last_report_remaining_millis:wait.deadline_native_millis-wait.progress.at(-1).native_millis,protocol_snapshot_nanos:p.snapshot_captured_nanos,protocol_is_terminal:false,protocol_calls:0,local_starts:1018,box_returns:202,box_true:0,first_floor_match:"not_observed",snapshot_age_at_watchdog_nanos:null,snapshot_age_reason:"No common terminal capture nano value is exported; no exact age is inferred from integer memory elapsed fields."},scope:"Static rehash, whole original JSON/value comparison, actual literal chronology and source relationship checks only. No native behavior simulation, original endpoint, artifact acquisition, reader/parser factory or ref action."};
}
return {verify,topValues,canonical,FIXED};
})()