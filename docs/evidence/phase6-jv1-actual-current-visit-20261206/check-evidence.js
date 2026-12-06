function checkJV1ActualEvidence(H,i){
 const checks=[];function must(name,condition){checks.push({name,pass:!!condition});if(!condition)throw Error(name);}
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 for(const [role,sha] of Object.entries({log:"264b62a5b8a9fab83bd7bb32f6172ef0a8a972cb",source:"2824b62d6e7771bae2fde96ce0e8d3b32f73e105",terminalRaw:"72591af4b801858720b6806674109a50783302fb",sourceBindingRaw:"288805f9518094905d9118ad2f29b7118353a3c6",custodyRaw:"cc198703dd5554143377b7e7e05499f194a4eb4e"}))must(role+" complete immutable identity",H.blob(i[role])===sha);
 const t=i.terminal,s=i.sourceBinding,c=i.custody,p=i.packet,f=p.facts,v=p.fleet[0];
 for(const q of [t.run,t.job]){must("terminal status "+q.id,q.status==="completed");must("terminal conclusion "+q.id,q.conclusion==="failure");must("terminal source "+q.id,q.head_sha==="91f54766fb9a1f56582fb7d42d179747603873be");must("attempt "+q.id,q.run_attempt===1);}
 must("run/job binding",t.run.id===47607612953&&t.job.id===145949715242&&t.job.run_id===t.run.id);
 must("push source binding",s.event==="push"&&s.run_id===t.run.id&&s.job_id===t.job.id&&s.source_code.git_blob===H.blob(i.source));
 for(const [n,outcome] of [[7,"success"],[8,"failure"],[9,"success"],[10,"success"]])must("actual step "+n,t.job.steps.find(x=>x.number===n)?.conclusion===outcome);
 must("single unchanged root custody",c.original_endpoint_requests===1&&c.whole_body_unmodified&&c.full_readback_exact&&c.original.git_blob===H.blob(i.log));
 must("outer captured schema",i.outer.status==="captured"&&i.outer.schema===1&&i.outer.kind==="original_height_guard_current_visit_v1");
 must("complete ordered fragments",i.outer.compact_json_fragments.join("")===i.joined);
 must("66 bounded ASCII fragments",i.outer.compact_json_fragments.length===66&&i.outer.compact_json_fragments.every(x=>typeof x==="string"&&x.length<=128&&!/[^\x00-\x7f]/.test(x)));
 must("joined exact derived identity",H.blob(i.joined)==="5452d9d7cc03afb5dcabee80611544613bdf6520");
 must("current sequence",p.sequence==="2014"&&i.outer.sequence===p.sequence);
 must("current payload shape",p.schema===1&&p.kind==="original_height_guard_current_visit_v1"&&p.fleet.length===1&&p.resources.length===0);
 for(const key of ["fleet_omitted","resources_seen","resources_omitted","callbacks_seen_in_scope","callbacks_excluded_before_freeze","owner_filter_original_calls","owner_filter_true_returns","current_observer_errors"])must("zero current "+key,p[key]==="0");
 must("one seen fleet",p.fleet_seen==="1");
 must("unsaturated unclipped current",p.current_counter_saturated===false&&p.current_text_truncated===false);
 must("matching itinerary aggregates",v.origin===true&&v.destination===true&&v.route===true);
 must("positive stationary permission denied",v.multiplier_return==="1.0"&&v.moving_return===false&&v.permission_return===false&&v.open===false);
 must("current native ID unobserved",!Object.hasOwn(v,"original_vehicle_id"));
 must("main next route unobserved",!Object.hasOwn(v,"next_route_return"));
 must("closed scope original gates pass",v.closed_scan_context===true&&v.closed_collecting===true&&v.closed_wrong_thread===false);
 must("closed itinerary same observed returns",v.closed_origin_return===v.origin_return&&v.closed_destination_return===v.destination_return&&v.closed_this_route_return===v.this_route_return&&!Object.hasOwn(v,"closed_next_route_return"));
 must("closed moving false positive multiplier rejection",v.closed_moving_return===false&&v.closed_multiplier_return==="1.0"&&v.closed_return==="itinerary_motion_multiplier_gate");
 must("source main open branch replay",Number(v.multiplier_return)>0&&!v.moving_return&&!v.permission_return);
 must("source closed rejection replay",!(Number(v.closed_multiplier_return)<=0));
 must("entry current context valid",f.entry_context_matches===true&&f.entry_screen_present===false);
 must("entry retained lower path",f.entry.path[0]==="7"&&f.entry.path[1]==="3"&&f.entry.path[2][1]==="84.0"&&f.entry.path[3][1]==="84.0"&&f.entry.path[4][1]==="85.0"&&f.entry.path[5]===true&&f.entry.path[6]===false&&f.entry.prepared===null);
 must("scan retained owner but no candidates",f.scan_before_original_close[0]!==null&&f.scan_before_original_close[1]===null&&f.scan_before_original_close[2]===null&&f.scan_before_original_close[3]===true);
 must("original current counts",eq(f.original_counts,["1","1","1","0","0","0"]));
 for(const [key,value] of Object.entries({reconcile_owner_absent:false,reconcile_context:true,reconcile_scan_context:true,reconcile_owner_changed:false,reconcile_current_absent:true,reconcile_no_open_same_door:true}))must("reconcile "+key,f[key]===value);
 must("actual same-callback reset",f.actual_owner_reset.sequence===p.sequence&&f.actual_owner_reset.reason==="reconcile_current_visit_gate"&&eq(f.actual_owner_reset,p.latest_owner_reset));
 must("empty unrestricted open selections",eq(f.before_owner_restriction,["0","0","0",false,null])&&eq(f.after_owner_restriction,["0","0","0",false,null]));
 must("closed handler actual false reason",f.closed_guide_scan_context===true&&f.closed_guide_owner_absent===true&&f.closed_return==="no_candidate"&&f.closed_handled===false);
 must("current inner guide unobserved",!Object.hasOwn(f,"closed_inner_guide_return"));
 must("actual postreset state",f.height_branch_before_original_clear.owner===null&&f.height_branch_before_original_clear.approach===null&&eq(f.height_branch_before_original_clear.path,["0","0",null,null,null,true,false]));
 must("first guide prior preparation",p.first_guide.sequence==="1995"&&p.first_guide.preparation_only===true&&p.first_guide.return_site==="release_posture"&&p.first_guide.normal_return===false);
 must("latest guide prior ordinary input",p.latest_guide.sequence==="2013"&&p.latest_guide.preparation_only===true&&p.latest_guide.return_site==="ordinary_path_input"&&p.latest_guide.normal_return===false);
 for(const x of [p.first_guide,p.latest_guide,p.latest_owner_reset])must("summary fidelity "+x.sequence,eq(x.capture_flags,["0",false,false,false]));
 must("trigger exact height predicate",p.trigger_client.client_tick===38316&&p.trigger_client.position[1]===84&&p.trigger_client.validated_platform[1]===85&&p.trigger_client.position[1]<p.trigger_client.validated_platform[1]-.65);
 must("trigger no forward jump after clear",p.trigger_client.forward_key===false&&p.trigger_client.jump_key===false&&p.trigger_client.crouch_key===true);
 const b=i.packetBinding;
 must("packet raw source slice",i.log.slice(b.utf16_start,b.utf16_end)===i.packetLiteral);
 must("packet raw identity",H.blob(i.packetLiteral)===b.literal.git_blob);
 for(const e of i.literals.spans){must("literal exact slice "+e.first_line,i.log.slice(e.utf16_start,e.utf16_end)===e.raw);must("literal full identity "+e.first_line,H.blob(e.raw)===e.literal_identity.git_blob);}
 for(const e of i.sourceSpans){const r=i.source.split("\n").slice(e.first_line-1,e.last_line).join("\n")+"\n";must("exact source span "+e.id,H.sha256(H.utf8(r))===e.span_sha256);}
 for(const literal of [
  'boolean open=railVisitNumber(visit,visitFleet,"multiplier_return",extra.getDoorMultiplier())>0&&!railVisitBoolean(visit,visitFleet,"moving_return",vehicle.isMoving())&&railVisitBoolean(visit,visitFleet,"permission_return",vehicle.persistentVehicleData.checkCanOpenDoors());',
  '||railVisitBoolean(visit,visitFleet,"closed_moving_return",vehicle.isMoving())||!(railVisitNumber(visit,visitFleet,"closed_multiplier_return",extra.getDoorMultiplier())<=0))',
  '||railVisitFact(visit,"reconcile_current_absent",scan.current==null)&&railVisitFact(visit,"reconcile_no_open_same_door",doors.stream().noneMatch(door->sameRailDoor(owner.door,door))))',
  'if(door==null)return railVisitClosedReturn(visit,"no_candidate",false);',
  'boolean heightLost=mc.player.getY()<anchor.y-.65;',
  'if(heightLost)recordRailVisitFailure(ride,leg,visit,leg.railForcedClient);',
  'if(multiplier<=0){',
  'prepared.closed=true;',
  'return a!=null&&b!=null&&a.vehicle==b.vehicle&&a.car==b.car&&a.model.equals(b.model)',
  '&&a.box.equals(b.box)&&a.target.equals(b.target);'
 ])must("exact original source expression "+checks.length,i.source.includes(literal));
 must("failure text not watchdog",i.log.includes("HUNTERS_GATES_MODERN_SMOKE_FAILED at walk through the actual native open doors for metro_transfer leg 1")&&i.log.includes("Disposable rail observer lost its validated waiting platform height")&&!i.log.includes("HUNTERS_GATES_CITY_WATCHDOG_FAILED"));
 const nearby=i.nearby;
 must("four supported original phases",eq(nearby.filter(x=>x.kind==="supported_approach").map(x=>[x.value.phase,x.value.client_posture.client_tick]),[["selected_door_observed",38297],["firm_support_before_path_release",38297],["ordinary_path_input_requested",38299],["airborne_path_input_requested",38312]]));
 const later=nearby.find(x=>x.first_line===7075).value;
 must("trigger exact copied downstream",eq(later.trigger_client,p.trigger_client));
 must("later independent clocks",later.server_tick===38317&&later.client_tick===38318&&later.native_millis===1796532947403);
 return {schema:1,kind:"JV1_actual_log_and_source_branch_proof",status:"OBSERVED_CLASSIFICATION_GAP_NO_COUNTERFACTUAL_SUCCESS",passed:checks.length,checks,derived_decoding:"Consumes the already decoded packet/outer objects; does not reparse the packet, instantiate any report parser/factory, fetch originals, or execute native code.",limitations:["Current fleet ID/geometry equivalence is unobserved.","The cause and duration of the native permission false are unbound.","Prospective owner-current-only correction is not implemented or validated by this proof."],original_endpoints:0,native_processes:0,source_mutations:0};
}
