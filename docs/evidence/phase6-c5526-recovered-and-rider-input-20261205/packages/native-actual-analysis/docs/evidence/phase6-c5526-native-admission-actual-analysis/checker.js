function verifyC5526ActualNative(H,I){
"use strict";
const EXPECTED={"report":{"size_bytes":881236,"sha256":"f8baf9a1fb77a4c4a90ccff888d5d242fce5e101c967eef00547065ee9dbc102","git_blob":"c10a599bf4ac7f2e117463e99beceb2f9af0cfbf"},"derived":{"size_bytes":343837,"sha256":"1c3c3be817d310231a76266dc5a8f162084c8203fae167225b4750d51286e490","git_blob":"3567746561743b69ac169ca64e49a0c2a5a4b9b4"},"custody":{"size_bytes":3527,"sha256":"10299ce48abb79283aa4fa844a1c024ac9fd877c2b75814e1aec59b3aaafef9e","git_blob":"3127005084b11d86481c762946eb0bea16b00ca1"},"guard":{"size_bytes":8402,"sha256":"8913b8e48823c95978c62e8a433d9d6d3aea935417a71cb24cfd82db9a732542","git_blob":"2d7f455a567f906eb7713935c4848356e1dd1ef5"},"native_disassembly":{"size_bytes":159786,"sha256":"254b66a8e3fd6c2458b1397972d46610578ebfb3a860ad03235635496baf2460","git_blob":"30b175b7ec5d26aaae7479177706d2f1bbaee8d5"},"helper":{"size_bytes":31802,"sha256":"620546afb83f459d41a776b7926573eda29cfb3c53131406d6e3fc160a9dc4a4","git_blob":"69953c987e45ccec72e859372326875db6fd88bd"},"parent":{"size_bytes":64627,"sha256":"78a84fa6b18d0ed0fe09d6caf3522c6ca01b6126920678c2b8ba0f81d84a60d4","git_blob":"e8b763fb13f8b6d934776aee0b91d63b4056c632"},"admission_mixin":{"size_bytes":11429,"sha256":"6d1e30f816647cc2e6bed04b5cbf0d57a3c3e8f8142d60c68a90f99e356d7861","git_blob":"72436487192a08f1359043fcc698c80a9c5258bf"},"native_mixin":{"size_bytes":10289,"sha256":"418b0fbe121c97d813d0e0178c60c7598214a37794cd5d17c21e07c6fe53c976","git_blob":"87b2b8dc610abf87df364d934b1272f2353c27ba"},"boundary_mixin":{"size_bytes":1839,"sha256":"762eb7c5f1a3d39b6e9b34093a96232ec9ea022f6da3df30ed482cec6b9ed09d","git_blob":"fe6c4225c6a822ad851e24bd97267ede279a3c1b"},"mutation_mixin":{"size_bytes":2042,"sha256":"96ac119755fed5ffd138b13ca10f9d23f1108df943dd575693f26c97d29bf5af","git_blob":"6d60bb436bb3d74c3ff3c5b1348697c89fa13a1b"},"source_binding":{"size_bytes":75156,"sha256":"f45c14f30745a0a45eb9e0cf9f86c4a50d7d094d633ab21ac7e9c013ff463b85","git_blob":"4fdd72600409871728e11e958f3cc714ce587d52"},"contract":{"size_bytes":22304,"sha256":"b39a4210110b5dd114351ad441c54d620f1890342a484089e64647f9afa38fa3","git_blob":"0f8fc98ed63944815d222d3273309040a0e4f43e"},"literal":{"size_bytes":169588,"sha256":"43212bb2166285bf9ff178837d0dba678faeb1a38e07b534b9876fce11dc9257","git_blob":"b379c81f17284431c08bf0db61b1ab8201087d5d"}};
let checks=0;const categories={};function ok(value,label){checks++;categories[label]=(categories[label]||0)+1;if(!value)throw new Error("FAIL "+label);}
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const get=(root,path)=>path.split("/").slice(1).reduce((x,k)=>x[k],root);
for(const[key,id]of Object.entries(EXPECTED)){ok(typeof I[key]==="string","full_input_body");ok(eq(H.identity(I[key]),id),"whole_input_identity");}
const r=JSON.parse(I.report),d=JSON.parse(I.derived),L=JSON.parse(I.literal),contract=JSON.parse(I.contract),p=r.native_rail_protocol_observation,b=p.rail_admission_boundaries;
ok(r.source_commit==="c5526fa75a0f7e34846b0f512a47be13b93b1da6"&&r.status==="failed"&&r.schema===1,"actual_failed_source");
ok(r.current_step==="walk through the actual native open doors for metro_transfer leg 1"&&r.error==="java.lang.IllegalStateException: Disposable rail observer lost its validated waiting platform height; original client/server posture and nearby bodies recorded","actual_failure_boundary");
ok(r.checks.length===786,"prior_checks_not_acceptance");
ok(d.state==="decoded"&&d.issues.length===0&&d.original_input_unchanged===true,"existing_decoded_result_only");
ok(d.original_report_identity.git_blob===EXPECTED.report.git_blob&&d.original_report_identity.sha256===EXPECTED.report.sha256&&d.original_report_identity.bytes===EXPECTED.report.size_bytes,"derived_complete_original_identity");
for(const s of L.original_report_selected_values)ok(eq(get(r,s.path),s.value),"exact_original_field_selection");
for(const s of L.source_spans){const raw=I[s.input];ok(raw.slice(s.start_utf16,s.end_utf16)===s.text,"literal_source_byte_span");ok(eq(H.identity(s.text),{size_bytes:s.size_bytes,sha256:s.sha256,git_blob:s.git_blob}),"literal_source_identity");ok(raw.slice(0,s.start_utf16).split("\n").length===s.start_line,"literal_source_line");}
ok(b.schema===1&&b.kind==="rail_admission_boundaries_v1"&&!b.output_cap_exceeded&&!b.snapshot_unavailable,"normal_native_component");
ok(b.closed===true&&b.pending_captures===0&&b.completion_unobserved===0&&b.late_completions===0&&b.capture_refusals===0&&b.ride_binding_unavailable===0&&b.observer_errors===0,"recorded_native_completion_and_error_bounds");
ok(b.context_limit===2&&b.role_limit===24&&b.active_per_kind===2&&b.output_bytes_limit===32768&&p.output_bytes_limit===131072,"unchanged_component_bounds");
ok(b.contexts_created===3&&b.contexts_dropped===1&&b.contexts.length===2&&b.calls_created===2688,"context_retention");
ok(p.contexts_total===3&&p.contexts_dropped===0&&p.calls_total===34&&p.events_total===74&&p.events_dropped===0&&p.observer_errors===0&&p.observation_closed===true,"parent_retention");
ok(b.record_common_columns===contract.common_columns.join("|")&&b.role_order===contract.role_order.join("|"),"source_bound_columns_roles");
for(const kind of contract.kinds)ok(b.record_kind_columns[kind.kind]===kind.columns.join("|"),"source_bound_kind_columns");
const common=b.record_common_columns.split("|"),roleNames=b.role_order.split("|"),rows=d.native.rows;
ok(rows.length===29&&d.native.contexts.length===2,"decoded_finite_rows");
const seen=new Set();
for(const row of rows){
 ok(!seen.has(row.id),"unique_native_row");seen.add(row.id);
 ok(Number.isSafeInteger(row.fields.id)&&Number.isSafeInteger(row.fields.original_call)&&String(row.fields.id)===row.id,"exact_safe_row_call_ids");
 const context=b.contexts[row.context_index];ok(String(context.context)===row.context_id&&String(context.session)===row.session&&eq([context.journey,context.ticket,String(context.leg)],row.context_key),"context_metadata_identity");
 ok(!context.context_text_truncated&&row.context_text_truncated===false&&row.join_key_complete===true,"complete_context_identity");
 const columns=[...common,...b.record_kind_columns[row.fields.kind].split("|")];
 const expectedRecord=JSON.stringify(columns.map(key=>row.fields[key]===undefined?null:row.fields[key]));
 ok(context.records.includes(expectedRecord)&&get(r,row.reference)===expectedRecord,"derived_fields_exact_original_encoded_record");
 const ids=context.role_calls.split("|");ok(ids.length===24&&eq(ids.flatMap((id,i)=>id===row.id?[roleNames[i]]:[]),row.roles),"exact_shared_role_aliases");
 const parentContext=p.contexts.find(c=>String(c.id)===row.context_id&&String(c.session)===row.session);
 ok(parentContext&&parentContext.player===context.player&&parentContext.ticket===context.ticket&&parentContext.journey===context.journey&&parentContext.leg===context.leg&&parentContext.selected_vehicle===context.selected_vehicle&&parentContext.selected_car===context.selected_car,"exact_parent_context_join");
 const snapshot=L.derived_native_rows.find(x=>x.id===row.id&&x.context_id===row.context_id);
 ok(snapshot&&eq(snapshot.fields,row.fields)&&eq(snapshot.roles,row.roles)&&eq(snapshot.parent_call_refs,row.parent_call_refs)&&snapshot.parent_call_role===row.parent_call_role,"exact_selected_derived_row");
}
const metro=b.contexts.find(c=>c.journey==="metro_transfer"),ret=b.contexts.find(c=>c.journey==="return_train");
ok(metro.context===3&&metro.session===1&&metro.ticket==="6e06d009-dca6-4ccd-b139-c6f1a932e07c"&&metro.player==="2c6c04d7-358b-3034-a651-77d6014b06da"&&metro.selected_vehicle==="5763343161344690827"&&metro.selected_car===0,"actual_metro_identity");
ok(metro.captures_created===110&&metro.records.length===14&&metro.created_captures_without_retained_role===96,"metro_complete_retention_accounting");
ok(ret.captures_created===1364&&ret.records.length===15&&ret.created_captures_without_retained_role===1349,"other_context_retention_accounting");
ok(metro.receiver_returns_null_changes==="2|0|0"&&metro.receiver_state==="bound_original_return","actual_original_receiver_binding");
const total=Object.fromEntries(metro.kind_totals.map(s=>{const[k,...v]=s.split("|");return[k,v];}));
const expectedTotals={start:["99","99","0","0"],admission:["2","2","0","0"],authority_mutation:["1","1","0","0"],stop:["1","1","0","0"],nonexit_send:["1","1","0","0"],scheduling:["2","2","0","0"],segment:["2","2","0","0"],server_disembark:["1","1","0","0"],client_exit:["1","1","0","0"],gangway_clear:["0","0","0","0"],empty_clear:["0","0","0","0"]};
for(const[k,v]of Object.entries(expectedTotals))ok(eq(total[k],v),"actual_kind_totals");
const by=id=>rows.find(x=>x.id===id&&x.context_id==="3"),first=by("2599"),deny=by("2678"),exitAdmission=by("2684"),mutation=by("2685"),stop=by("2681"),send=by("2674"),clientExit=by("2680"),disembark=by("2679");
ok(first.fields.before.startsWith("0|0|0|")&&first.fields.after.startsWith(metro.selected_vehicle+"|4264847881388930270|0|")&&first.fields.after_selected_local_id_car===true,"actual_local_attachment_transition");
ok(first.fields.can_mount==="1|1|"+metro.selected_vehicle+"|true"&&first.fields.box_contains==="3|1|false|false","actual_original_start_operands");
ok(deny.fields.original_call===26&&deny.fields.completion==="normal"&&deny.fields.guard_result===false&&deny.fields.original_reject_calls===1&&deny.fields.last_original_reject_vehicle===metro.selected_vehicle&&deny.fields.last_original_reject_reason==="Wait at your departure platform for the booked service's open doors.","actual_first_rejection");
ok(eq(deny.roles,["admission_first","admission_first_false"])&&deny.fields.operand_capture_available===true&&deny.fields.operand_omissions===0,"rejection_roles_and_coverage");
const operands=["18=true","4=2107","0=true","1=true","2=true","3=true","5=true","6=1854","7=true","8=15.684391282503167","9=-8871092428451730219","14=-8871092428451730219","13=-1"];
ok(eq(deny.fields.operands,operands)&&deny.fields.on_vehicle==="true"&&deny.fields.simulator_return==="bound_original_return","exact_ordered_guard_operands");
ok(2107>=1854&&15.684391282503167<64*64&&(-1)<=0,"observed_guard_short_circuit");
ok(I.guard.includes("vehicle.vehicleExtraData.getDoorMultiplier()<=0||destination==null||vehicle.vehicleExtraData.getNextPlatformId()!=destination.getId()"),"source_original_guard_order");
ok(!deny.fields.operands.some(x=>/^(10|11|12|15|16|17)=/.test(x)),"later_route_operands_unobserved");
ok(exitAdmission.fields.packet.split("|")[2]==="-1"&&exitAdmission.fields.guard_result===true&&exitAdmission.fields.on_vehicle==="false"&&eq(exitAdmission.fields.operands,["18=false"]),"actual_exit_short_circuit");
ok(mutation.fields.operation==="stopRiding"&&mutation.fields.arguments===metro.player&&mutation.fields.same_original_simulator_reference===true&&mutation.fields.binding_original_admission_call===26&&mutation.fields.original_call===0&&mutation.parent_call_role==="receiver_binding_admission_call"&&eq(mutation.roles,["authority_mutation_first","authority_mutation_latest"]),"actual_native_remove_not_packet_join");
ok(!rows.some(x=>x.context_id==="3"&&x.fields.kind==="authority_mutation"&&x.fields.operation==="ride"),"no_captured_current_metro_put_with_scope_limits");
ok(stop.fields.exit_argument===true&&stop.fields.before.startsWith(metro.selected_vehicle+"|")&&stop.fields.after.startsWith("0|0|0|")&&stop.fields.completion==="normal","actual_original_stop_clear");
ok(disembark.fields.actual_vehicle_argument===metro.selected_vehicle&&disembark.fields.original_connection_present===true&&clientExit.fields.actual_vehicle_argument===metro.selected_vehicle,"actual_exit_arguments");
ok(BigInt(disembark.begin_ns)>BigInt(deny.begin_ns)&&BigInt(disembark.end_ns)<BigInt(deny.end_ns),"disembark_inside_admission_interval");
ok(BigInt(stop.begin_ns)>BigInt(clientExit.begin_ns)&&BigInt(stop.end_ns)<BigInt(clientExit.end_ns),"local_stop_inside_client_exit_interval");
ok(send.fields.exit_argument===false&&send.fields.before.split("|")[3]==="1796486635450"&&send.fields.after.split("|")[3]==="0","actual_nonexit_timer_reset");
for(const row of rows.filter(x=>x.context_id==="3"))ok(row.fields.completion==="normal"&&row.fields.text_truncated===false,"actual_metro_completed_untruncated_rows");
ok(I.native_disassembly.includes("org/mtr/core/data/VehicleExtraData.getDoorMultiplier:()I")&&!I.native_disassembly.includes("\norg/mtr/core/data/VehicleExtraData.getDoorMultiplier("),"door_getter_invocation_bound_but_definition_absent");
ok(!I.native_disassembly.includes("\norg/mtr/client/VehicleRidingMovement.getRidingVehicleCarNumberAndOffset("),"old_cache_getter_definition_unavailable_in_selected_bytecode");
ok(I.native_disassembly.includes("org/mtr/client/VehicleRidingMovement.isRiding(J)Z code_sha256=d528988f87e2d5ddfffe2ac6a836b9e48bfb986fd03b33aaa2a7641766e0a048 bytes=14"),"exact_local_id_predicate_binding");
const events=[...p.first_events,...p.last_events],exitSends=events.filter(e=>e.kind==="native_send_update_begin"&&e.facts.original_exit_argument===true);
ok(exitSends.length===3&&b.unmatched_completion_rows===3,"excluded_exit_updates_and_unmatched_return_count");
for(const e of exitSends)ok(events.some(v=>v.context===e.context&&v.call===e.call&&v.kind==="native_send_update_return"&&v.facts.returned_normally===true),"original_exit_update_return");
ok(I.helper.includes('if(kind==4&&!Boolean.FALSE.equals(facts.get("original_exit_argument")))return;')&&I.helper.includes('if(token==null){unmatchedCompletions++;return;}'),"unmatched_return_source_limit");
const timer=events.find(e=>e.context===3&&e.kind==="native_timer_armed_after_original_write");
ok(timer&&timer.facts.send_position_update_time==="1796486635450"&&timer.facts.original_move_vehicle===metro.selected_vehicle,"original_post_write_timer_observation");
const delta=(a,z)=>(BigInt(z)-BigInt(a)).toString();
const durations={
 attachedEnd_to_timer_ns:delta(first.end_ns,timer.observation_nanos),
 attachedEnd_to_nonexitBegin_ns:delta(first.end_ns,send.begin_ns),
 timer_to_nonexitBegin_ns:delta(timer.observation_nanos,send.begin_ns),
 nonexitBegin_to_admissionBegin_ns:delta(send.begin_ns,deny.begin_ns),
 admissionBegin_to_clientExitBegin_ns:delta(deny.begin_ns,clientExit.begin_ns),
 admissionEnd_to_clientExitBegin_ns:delta(deny.end_ns,clientExit.begin_ns),
 clientExitBegin_to_localStopEnd_ns:delta(clientExit.begin_ns,stop.end_ns),
 localStopEnd_to_nativeStopEnd_ns:delta(stop.end_ns,mutation.end_ns),
 localStopEnd_to_componentSnapshot_ns:delta(stop.end_ns,d.native.snapshot_ns)
};ok(eq(durations,L.observation_deltas_ns),"exact_monotonic_observation_deltas");
ok(r.rail_boarding_controller_observation.contexts.length===0&&eq(r.rail_boarding_controller_observation.counts,["0","0","0","51030","0","0"]),"separate_empty_controller_boundary");
return {schema:1,kind:"c5526_actual_native_admission_authority_static_proof",result:"CLEAR",checks,check_categories:categories,original_report:EXPECTED.report,existing_derived:EXPECTED.derived,source_commit:r.source_commit,actual_status:r.status,failure:r.error,metro_context:3,retained_native_rows:29,metro_rows:14,metro_captures:110,metro_unretained_captures:96,first_reject_original_call:26,rejecting_original_operand:"door_multiplier=-1 satisfies original <=0 guard after earlier conditions pass",actual_native_mutation:"stopRiding(UUID) normal, shared first/latest roles, bound receiver; binding call is not packet identity",observation_deltas_ns:durations,controller_scope:"Empty contexts, wrong_thread=51030; interpretation delegated separately",source_limits:"Retained pinned native disassembly; no new installed-class equivalence. Scalar source/record values preserve long strings and original short-circuit order.",behavior_change_supported:false,parser_factory_invocations:0,native_execution:false,original_endpoint_requests:0,source_edits:0,ref_actions:0};
}