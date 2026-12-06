(function ad4NativeEvidenceCheck(input,H){
const labels=[],ck=(x,s)=>{if(!x)throw Error(s);labels.push(s);},same=(a,b)=>JSON.stringify(a)===JSON.stringify(b),r=input.bodies;
for(const e of input.manifest.inputs)ck(same(H.identity(r[e.key]),e.identity),"whole saved input "+e.key);
const v=JSON.parse(r.focused),p=v.original_components.native_rail_protocol_observation,n=p.rail_admission_boundaries,prior=JSON.parse(r.prior_literal),lit=JSON.parse(r.literal),gb=JSON.parse(r.guard_binding),wm=JSON.parse(r.wait_slice_manifest);
ck(v.state==="decoded"&&v.issues.length===0&&v.original_input_unchanged===true,"existing parser result decoded without issues");
ck(v.original_report_identity.git_blob==="b86c1ef913ba3dadec8a7a34f8bbab63b5d58487"&&v.original_report_identity.bytes===1653732,"exact recovered report identity");
ck(v.reported_metadata.status==="failed"&&v.reported_metadata.current_step==="wait for a real empty charter aircraft with open doors"&&v.reported_metadata.error==="Disposable city fixture watchdog: total deadline exceeded","actual charter TOTAL report outcome");
ck(n.context_limit===2&&n.role_limit===24&&n.contexts.length===2&&n.contexts_created===4&&n.contexts_dropped===2,"bounded two latest native contexts");
ck(n.closed===false&&p.observation_closed===false&&p.snapshot_is_terminal===false,"nonterminal native/parent publications");
for(const k of ["observer_errors","pending_captures","completion_unobserved","late_completions","ride_binding_unavailable","capture_refusals"])ck(n[k]===0,"native counter "+k);
ck(n.unmatched_completion_rows===4,"four unmatched completion rows, not native failures");
const events=[...p.first_events,...p.last_events];ck(p.events_total===96&&p.events_dropped===0&&events.length===96&&events.every((x,i)=>x.sequence===i+1),"all96 finite retained parent events exactly ordered");
ck(p.observer_errors===0&&p.contexts.length===4,"four parent contexts and no recorded observer errors");
const returns=events.filter(x=>x.kind==="allow_packet_return");ck(returns.length===8&&returns.every(x=>x.facts.returned_normally===true&&x.facts.original_boolean_result===true&&x.facts.operand_capture_available===true&&x.facts.operand_omissions===0),"all8 scoped original admissions normal true");
const boarding=returns.filter(x=>x.facts.evaluated_operands.original_on_vehicle===true),exit=returns.filter(x=>x.facts.evaluated_operands.original_on_vehicle===false);
ck(boarding.length===4&&boarding.every(x=>x.facts.evaluated_operands.door_multiplier===1),"all4 scoped boarding calls captured multiplier1");
ck(exit.length===4&&exit.every(x=>same(x.facts.operand_order,["original_on_vehicle"])),"all4 captured exit calls short-circuit after packet predicate");
ck(!events.some(x=>x.kind.startsWith("existing_reject")),"no rejection row among all retained scoped parent events");
const common=n.record_common_columns.split("|"),roles=n.role_order.split("|");ck(common.length===7&&roles.length===24,"native exact common/role columns");
let rows=0;
for(let i=0;i<n.contexts.length;i++){
const c=n.contexts[i],d=v.native.contexts[i],rr=v.native.rows.filter(x=>x.context_index===i),ids=c.role_calls.split("|"),byId=new Map(rr.map(x=>[x.id,x]));
ck(c.context===i+3&&c.session===1&&c.journey==="metro_transfer"&&c.leg===i+1&&c.selected_vehicle==="7438407591825996369"&&c.selected_car===0,"exact current metro context "+i);
ck(c.player==="2c6c04d7-358b-3034-a651-77d6014b06da"&&c.ticket==="70ebc989-71ca-426b-b625-66175d0ac272"&&c.context_text_truncated===false,"exact actor/ticket and text "+i);
ck(d.context_id===String(c.context)&&d.session===String(c.session)&&same(d.key,[c.journey,c.ticket,String(c.leg)])&&d.parent_context_candidates.length===1&&d.parent_context_candidates[0].metadata_consistent===true,"exact complete parent context join "+i);
ck(rr.length===15&&c.records.length===15&&ids.length===24&&byId.size===15,"15 unique retained rows and24 roles "+i);
for(let j=0;j<c.records.length;j++){const row=rr[j],cols=[...common,...n.record_kind_columns[row.fields.kind].split("|")],encoded=JSON.stringify(cols.map(k=>row.fields[k]===undefined?null:row.fields[k]));ck(encoded===c.records[j],"exact original encoded native row "+i+"/"+j);ck(row.fields.completion==="normal"&&row.fields.text_truncated===false,"retained row normal/untruncated "+row.id);ck(BigInt(row.end_ns)>=BigInt(row.begin_ns),"observed monotonic interval "+row.id);rows++;}
for(let k=0;k<ids.length;k++)if(ids[k]!=="0")ck(byId.get(ids[k])?.roles.includes(roles[k]),"source role alias "+i+"/"+roles[k]);
const get=role=>rr.find(x=>x.roles.includes(role));
ck(ids[5]==="0","no first-false role "+i);
ck(["gangway_clear","empty_clear"].every(kind=>c.kind_totals.includes(kind+"|0|0|0|0")),"zero observed move-clear totals "+i);
ck(c.kind_totals.includes("admission|2|2|0|0")&&c.kind_totals.includes("authority_mutation|3|3|0|0"),"two completed admissions and three completed mutations "+i);
const a=get("admission_first"),e=get("admission_latest"),put=get("authority_mutation_first"),remove=get("authority_mutation_latest"),start=get("start_first_attached"),send=get("nonexit_send_first"),stop=get("stop_first"),dis=get("server_disembark_first"),ce=get("client_exit_first");
ck(a.fields.guard_result===true&&a.fields.on_vehicle==="true"&&a.fields.operands.includes("13=1")&&e.fields.guard_result===true&&e.fields.on_vehicle==="false"&&same(e.fields.operands,["18=false"]),"current boarding/exit guard operands "+i);
ck(put.fields.operation==="ride"&&put.fields.arguments===c.player+"|"+c.selected_vehicle&&remove.fields.operation==="stopRiding"&&remove.fields.arguments===c.player,"actual retained map put/remove arguments "+i);
ck(put.fields.original_call===0&&remove.fields.original_call===0&&put.parent_call_role==="receiver_binding_admission_call"&&remove.parent_call_role==="receiver_binding_admission_call","receiver binding is not direct original-call correlation "+i);
ck(put.fields.same_original_simulator_reference===true&&remove.fields.same_original_simulator_reference===true&&put.fields.binding_original_admission_call===a.fields.original_call&&remove.fields.binding_original_admission_call===a.fields.original_call&&c.receiver_returns_null_changes==="2|0|0","same learned receiver with no null/change return "+i);
ck(start.fields.after_selected_local_id_car===true&&start.fields.before.split("|")[0]==="0"&&start.fields.after.split("|")[0]===c.selected_vehicle,"actual first local assignment "+i);
ck(send.fields.exit_argument===false&&send.fields.before.split("|")[3]!=="0"&&send.fields.after.split("|")[3]==="0","actual nonexit send deadline reset "+i);
ck(stop.fields.exit_argument===true&&stop.fields.before.split("|")[0]===c.selected_vehicle&&stop.fields.after.split("|")[0]==="0","actual local stop clear "+i);
ck(BigInt(start.end_ns)<BigInt(send.begin_ns)&&BigInt(send.end_ns)<BigInt(a.begin_ns)&&BigInt(a.end_ns)<BigInt(put.begin_ns)&&BigInt(put.end_ns)<BigInt(dis.begin_ns)&&BigInt(dis.end_ns)<BigInt(ce.begin_ns)&&BigInt(ce.begin_ns)<=BigInt(stop.begin_ns)&&BigInt(stop.end_ns)<=BigInt(ce.end_ns)&&BigInt(stop.end_ns)<BigInt(e.begin_ns)&&BigInt(e.end_ns)<BigInt(remove.begin_ns),"actual retained monotonic boundary order "+i);
const retainedMut=rr.filter(x=>x.fields.kind==="authority_mutation");ck(retainedMut.length===2,"only2 of3 completed mutations retained "+i);
const w=JSON.parse(r[i===0?"metro1":"metro2"]);ck(w.boarded_native_vehicle===c.selected_vehicle&&w.progress.at(-1).riding_native_vehicle===c.selected_vehicle&&w.boarded_native_millis===w.progress.at(-1).native_millis,"completed wait records selected boarded vehicle "+i);
ck(w.deadline_native_millis>w.boarded_native_millis&&w.schedule_revalidations===w.progress.length,"boarded native-time before preserved per-leg deadline "+i);
const timer=events.find(x=>x.context===c.context&&x.kind==="native_timer_armed_after_original_write"),expected=lit.observation_intervals[i];
ck(expected.attached_end_to_timer_observation_ns===(BigInt(timer.observation_nanos)-BigInt(start.end_ns)).toString()&&expected.timer_observation_to_nonexit_send_entry_ns===(BigInt(send.begin_ns)-BigInt(timer.observation_nanos)).toString(),"exact same-JVM observation arithmetic "+i);
}
ck(rows===30,"all30 retained native rows checked");
const old=prior.derived_native_rows.find(x=>x.context_key[0]==="metro_transfer"&&x.roles.includes("admission_first_false"));ck(old.id==="2678"&&old.fields.guard_result===false&&old.fields.operands.includes("13=-1"),"prior c5526 original refusal separately bound");
ck(H.identity(r.guard).git_blob===prior.inputs.guard.git_blob,"same exact guard as prior source-bound episode");
ck(H.identity(r.native_helper).git_blob===v.source_contract.native_helper&&H.identity(r.native_parent).git_blob===v.source_contract.native_parent,"actual native writer source contract exact");
const aliases={guard:"guard",helper:"native_helper",parent:"native_parent",admission_mixin:"ticket_mixin",boundary_mixin:"admission_mixin",mutation_mixin:"mutation_mixin"};let fullSpans=0,pinnedSpans=0;
for(const s of prior.source_spans){ck(H.identity(s.text).git_blob===s.git_blob&&H.identity(s.text).sha256===s.sha256&&H.identity(s.text).size_bytes===s.size_bytes,"exact retained source span "+s.label);if(s.input==="native_disassembly"){pinnedSpans++;continue;}const body=r[aliases[s.input]];ck(typeof body==="string"&&body.slice(s.start_utf16,s.end_utf16)===s.text,"current complete source span "+s.label);fullSpans++;}
ck(fullSpans===15&&pinnedSpans===11,"15 current source spans and11 retained pinned native spans");
ck(r.guard.includes("if(!rider.isOnVehicle())return true;")&&r.guard.includes("vehicle.vehicleExtraData.getDoorMultiplier()<=0")&&r.guard.includes('vehicle.vehicleExtraData.getThisRouteId()!=MtrNativeAdapter.stableId("route/"+link)&&vehicle.vehicleExtraData.getNextRouteId()!=MtrNativeAdapter.stableId("route/"+link)'),"exact packet/door/route guard semantics");
ck(r.native_helper.includes('if(kind==4&&!Boolean.FALSE.equals(facts.get("original_exit_argument")))return;')&&r.native_helper.includes("if(token==null){unmatchedCompletions++;return;}"),"unmatched observer counter preserves excluded exit-send distinction");
ck(gb.source_commit==="ad4e80d58376cf4ca5306a96729d7fa7132cdb66"&&gb.rows.some(x=>JSON.stringify(x).includes(H.identity(r.guard).git_blob)),"exact current guard tuple receipt");
ck(wm.original.git_blob===v.original_report_identity.git_blob&&wm.slices.length===2,"metro slices bind same original report");
for(let i=0;i<2;i++)ck(same(wm.slices[i].identity,H.identity(r[i===0?"metro1":"metro2"]))&&wm.slices[i].exact_slice===true&&wm.slices[i].added_newline===false,"whole exact metro slice "+i);
ck(lit.reported_metadata.status===v.reported_metadata.status&&same(lit.native_component,n)&&same(lit.parent_events,events),"whole bounded literal component copies exact");
return{schema:1,kind:"ad4_actual_native_admission_authority_evidence_proof",verdict:"NO_NATIVE_BEHAVIOR_CORRECTION_SUPPORTED",checks:labels.length,checked_labels:labels,original_report:v.original_report_identity,focused_result:H.identity(r.focused),native_rows:rows,parent_events:events.length,scoped_admissions:8,all_scoped_admissions_normal_true:true,retained_metro_contexts:2,observed_per_metro_mutations:3,retained_per_metro_mutations:2,observation_intervals:lit.observation_intervals,current_complete_source_spans:fullSpans,prior_pinned_native_spans:pinnedSpans,source_edits:0,parser_factory_invocations:0,original_endpoint_requests:0,full_report_reads_by_this_peer:0,static_getter_selected:false,scope:"Existing reviewed derived output and exact small raw original-value slices, with source/retention/clock qualifications; no new report parser or native execution."};
})