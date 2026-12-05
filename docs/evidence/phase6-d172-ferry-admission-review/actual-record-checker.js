(function reviewD172(inputs,G){
  const checks=[];function requireFact(name,value){if(!value)throw new Error(name);checks.push(name);}
  const expected={
    report:"c58fa852e3ba6a8fbd7f38257a61ff06aac4f57e",derived:"f356594bdf104c43a01e6fc6e583ef86ae51b3a3",
    job_log:"4311e2f0a5a76f7d7868fabd293374bafd5485e3",controller:"b8d399dc173ea37414ffce3f4c9c44796b6d6e2a",
    helper:"fcf7087caa02dc143dee0aefa073ee182eb6638c",guard:"2d7f455a567f906eb7713935c4848356e1dd1ef5",
    admission_mixin:"72436487192a08f1359043fcc698c80a9c5258bf",native_mixin:"7219aa1d81dd0ca139085d104e5e7080a14f20db",
    native_getter:"7d7da592af8117de8e490af5cd80b6efe30b5fc6",native_binding:"e7ba7e053d07351755125209b54ebd926d6cdda2",
    native_startup:"4529e8ac090e1f4fe6ef06049adfa8cd32d99867",native_start_move:"760f5089fa807a5b3ffe28e09603b559d86e26f0"
  };
  const identities={};for(const [k,v]of Object.entries(expected)){identities[k]=G.identity(inputs[k]);requireFact("exact_"+k,identities[k].git_blob===v);}
  const r=JSON.parse(inputs.report),d=JSON.parse(inputs.derived),o=r.native_rail_protocol_observation;
  requireFact("whole_derived_section_equals_whole_original",d.section_key==="native_rail_protocol_observation"&&d.report_parse_available===true&&d.section_present===true&&JSON.stringify(d.section)===JSON.stringify(o));
  requireFact("actual_source_and_failed_first_leg",r.source_commit==="d17238bbd54c6a75834b05249d135f6175f77d0e"&&r.status==="failed"&&r.current_step==="walk through the actual native open doors for coastal_ferry leg 1"&&r.error==="java.lang.IllegalStateException: The disposable native passenger died during boarding");
  const events=[...o.first_events,...o.last_events];
  requireFact("all_27_protocol_events_complete",o.events_total===27&&o.events_dropped===0&&o.observer_errors===0&&events.length===27&&events.every((e,i)=>e.sequence===i+1));
  requireFact("two_exact_current_session_contexts",o.contexts_total===2&&o.contexts_dropped===0&&o.contexts.length===2&&o.sessions_total===1&&o.contexts.every(c=>c.session===1&&c.player==="2c6c04d7-358b-3034-a651-77d6014b06da"&&c.ticket==="dad94531-91a6-4484-9109-72cee45db3f6"&&c.journey==="coastal_ferry"&&c.leg===1&&c.selected_car===0&&c.selected_model==="oak_boat_medium_two_level"&&c.actual_client_object_identity==="182032905"&&c.first_actual_server_object_identity==="605747826")&&events.every(e=>e.session===1&&e.context_is_current_session===true));
  const paired={};for(const e of events){if(e.call!==0)(paired[e.call]??=[]).push(e);}
  requireFact("12_actual_begin_return_pairs",o.calls_total===12&&Object.keys(paired).length===12&&Object.values(paired).every(es=>es.length===2&&es[0].kind.endsWith("_begin")&&es[1].kind===es[0].kind.replace(/_begin$/,"_return")&&es[1].facts.returned_normally===true&&es[0].context===es[1].context&&BigInt(es[0].observation_nanos)<=BigInt(es[1].observation_nanos)));
  const starts=o.local_start_observations,a=starts[0],b=starts[1];
  requireFact("all_scoped_start_counts",o.observation_profile==="FERRY"&&o.local_start_calls_total===720&&o.local_start_returns_observed===720&&o.local_start_contexts_dropped===0&&starts.length===2&&a.context===1&&b.context===2&&a.returns_observed===579&&b.returns_observed===141&&a.exceptional_returns===0&&b.exceptional_returns===0&&a.can_mount_returns===579&&a.can_mount_true_calls===579&&b.can_mount_returns===141&&b.can_mount_true_calls===141&&a.box_contains_returns===64&&a.box_contains_true===0&&b.box_contains_returns===54&&b.box_contains_true===1);
  requireFact("retained_detail_omissions_explicit",a.intermediate_call_details_omitted===577&&b.intermediate_call_details_omitted===138&&a.retained_calls.length===2&&b.retained_calls.length===3&&a.first_floor_match_call==="not_observed"&&b.first_floor_match_call===592);
  const match=b.retained_calls.find(x=>x.start_call===592);
  requireFact("actual_one_box_match_sets_local_native_id",match.returned_normally===true&&match.first_matching_box_call.original_result===true&&match.native_before.native_vehicle==="0"&&match.native_after.native_vehicle==="-5758107649280769995"&&match.native_after.native_siding==="7382767331610387937");
  const admission=paired[4][1],args=admission.facts.evaluated_operands;
  requireFact("actual_closed_target_operand_rejects",admission.facts.original_boolean_result===false&&admission.facts.operand_capture_available===true&&admission.facts.operand_omissions===0&&args.door_multiplier===-1&&args.route_available===true&&args.server_cycle==="169"&&args.departure_cycle==="27"&&args.origin_ready===true&&args.distance_squared===45.004074236669936&&args.this_platform==="601982250976205915"&&args.required_origin_platform===args.this_platform);
  const order=["server_cycle","origin_stop_present","origin_platform_present","destination_stop_present","destination_platform_present","route_available","departure_cycle","origin_ready","distance_squared","this_platform","required_origin_platform","door_multiplier"];
  requireFact("only_reached_operand_order_claimed",JSON.stringify(admission.facts.operand_order)===JSON.stringify(order)&&Object.keys(args).length===order.length);
  requireFact("actual_reject_exit_stop_sequence",paired[5][0].facts.already_selected_reason==="Wait at your departure platform for the booked service's open doors."&&paired[6][0].kind==="server_disembark_begin"&&paired[7][0].kind==="client_exit_handler_begin"&&paired[7][0].facts.actual_vehicle==="-5758107649280769995"&&paired[8][0].facts.native_vehicle==="-5758107649280769995"&&paired[8][1].facts.native_vehicle==="0"&&paired[8][1].facts.native_siding==="0");
  requireFact("exit_packet_true_is_negative_car",paired[12][0].facts.packet_car===-1&&paired[12][1].facts.original_boolean_result===true&&Object.keys(paired[12][1].facts.evaluated_operands).length===0);
  requireFact("no_scoped_direct_move_clear_event_recorded",!events.some(e=>/clear/.test(e.kind)));
  requireFact("scheduled_consumer_links_only",paired[3][0].facts.scheduled_call===2&&paired[11][0].facts.scheduled_call===10);
  const select=events.find(e=>e.sequence===2);const ns=BigInt(select.observation_nanos);
  const anchors=[{kind:"selected",nanos:select.observation_nanos},{kind:"first_box_match_return",nanos:match.return_nanos},...events.filter(e=>[3,4,10,11,12,16,22,26].includes(e.sequence)).map(e=>({kind:e.kind,call:e.call,nanos:e.observation_nanos}))].map(e=>({...e,milliseconds_after_selection:Number(BigInt(e.nanos)-ns)/1e6}));
  const wait=r.native_waits.coastal_ferry,last=wait.progress.at(-1);
  requireFact("native_wait_not_expired_and_no_retained_ack",wait.progress.length===78&&wait.progress.every(p=>p.riding_native_vehicle==="")&&wait.deadline_native_millis-last.native_millis===418300&&last.native_millis<wait.deadline_native_millis);
  requireFact("later_legs_and_pause_unreached",Object.keys(r.journeys).length===0&&Object.keys(r.screenshots).sort().join(",")==="coastal_ferry_ticket,creation"&&!Object.keys(r.native_waits).some(k=>k!=="coastal_ferry"));
  return {schema:1,kind:"actual_d172_record_consistency_review_v1",scope:"Executed pure V8 checks of preserved original bytes and arithmetic only; no behavior model, JVM, native run, original endpoint, replay or acceptance grant.",identities,checks,checks_passed:checks.length,
    actual_original_status:r.status,actual_error:r.error,protocol_event_count:events.length,context_count:o.contexts.length,start_returns:o.local_start_returns_observed,start_detail_omissions:starts.reduce((s,x)=>s+x.intermediate_call_details_omitted,0),anchors,
    floor_match_to_admission_millis:Number(BigInt(paired[4][0].observation_nanos)-BigInt(match.return_nanos))/1e6,
    timer_to_send_millis:Number(BigInt(paired[1][0].observation_nanos)-BigInt(events[2].observation_nanos))/1e6,
    native_millis_remaining_at_last_progress:wait.deadline_native_millis-last.native_millis,
    no_wire_transaction_id:"Packet field equality and ordering are retained; scheduling/consumer and server guard are not promoted to a wire-level bijection.",
    limitations:["Finite scoped first/latest/first-match details, historical selected context association and omitted already-zero calls remain explicit.","No multiplier was captured at the local floor match; actual admission -1 does not backdate closure.","No full native floor resource/cache, missing getter bodies or future correction efficacy is inferred.","Existing guard remains required; negative car true is dismount."]};
})