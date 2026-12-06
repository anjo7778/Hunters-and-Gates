function projectBoatObservation(helper,arrival,G){
 const checks=[],payloads={};
 function check(name,ok){if(!ok)throw Error(name);checks.push({name,pass:true});}
 function ascii(s){let out="";for(let i=0;i<s.length;i++){const n=s.charCodeAt(i);out+=n<128?s[i]:"\\u"+n.toString(16).padStart(4,"0");}return out;}
 function encode(value){const raw=ascii(JSON.stringify(value,null,2))+"\n",compact=ascii(JSON.stringify(value));return {raw,compact,bytes:G.utf8(raw).length,widest:Math.max(...raw.split("\n").map(s=>s.length))};}
 function bounded(value){const before=encode(value);let after=before;
  if(before.bytes>16384||before.widest>512)after=encode({schema:"1",kind:"native_boat_return_original_operands",state:"refused",reason:"complete_component_bound",observed_bytes:String(before.bytes),observed_line_chars:String(before.widest),byte_limit:"16384",pretty_line_limit:"512"});
  return {before,after,refused:after!==before};
 }
 const L="-9223372036854775808",N="9223372036854775807",I="-2147483648",D="-2.2250738585072014E-308";
 const fields=["vehicle_null","platform_null","platform_id_guard","moving","on_route","door_multiplier","this_platform_direct","platform_id_direct","this_platform_final","next_platform_final","this_route_final","next_route_final","previous_platform_final","platform_id_previous","stopping_point","stopping_point_finite","path_empty","path_index","path_size","completed_platform","platform_id_completed","completed_dwell","completed_end","outgoing_start","completed_stop_nonnegative_read","outgoing_stop_sequence_read","completed_stop_sequence_read","vehicle_stop_index","outgoing_stop_current_read","contains_completed_position1","contains_completed_position2","return_reason","returned"];
 const bools=new Set(["vehicle_null","platform_null","moving","on_route","stopping_point_finite","path_empty","contains_completed_position1","contains_completed_position2","returned"]);
 const doubles=new Set(["door_multiplier","stopping_point","completed_end","outgoing_start"]);
 const ints=new Set(["path_index","path_size","completed_stop_nonnegative_read","outgoing_stop_sequence_read","completed_stop_sequence_read","vehicle_stop_index","outgoing_stop_current_read"]);
 const all={};for(const k of fields)all[k]=bools.has(k)?"false":doubles.has(k)?D:ints.has(k)?I:k==="return_reason"?"final_display_metadata":L;
 function call(role,operands,normal=true,result=false){return {role,normal_return_observed:normal,result,completion:normal?"normal":"abrupt",capture_partial:false,operands};}
 function frame(destination,origin){
  return {tick:"3900",stage:"2",ordinal_this_tick:N,vehicle_reference_token:"4",native_vehicle_id_observed:false,vehicle_callback_normal_return_observed:true,capture_partial:false,head_z_observed:false,
   vehicle:{on_route_departure:"true",destination_latch_before_origin:"true",head_present_for_y:"true",head_y_read:"160.0",head_present_for_x:"true",on_route_extrema:"true",head_x_minimum_read:"1211014.0",head_x_maximum_read:"1211288.5"},
   destination,origin};
 }
 const failure="Native BOAT did not traverse path: stage=2, depot=SUCCESSFUL/6/sidings1, progress=1211014.0..1211288.5, destination=true, returned=false, airborne=false";
 function packet(rows){
  return {schema:"1",kind:"native_boat_return_original_operands",state:"captured",
   scope:"Original evaluated scalar values only; missing operand keys mean unobserved. Identity tokens are fixture-local Java reference identities, not native vehicle IDs. Row ticks may precede failure.",
   original_failure:failure,failure_tick:"3900",failure_stage:"2",minimum_on_route_head_x:"1211014.0",maximum_on_route_head_x:"1211288.5",departed_latch:false,destination_latch:true,returned_latch:false,airborne_latch:false,
   capture_tick:"3900",capture_stage:"2",observed_vehicle_callback_entries:N,observed_vehicle_entries_this_tick:N,observed_arrival_entries:N,observer_errors:N,wrong_thread:N,nested_frames:N,identity_untracked:N,counter_saturated:false,closed_before_failure:false,prior_close_reason:"abrupt_tick",origin_retention_rank:"5",
   origin_return_reasons:{initial_guard:N,doors_nonpositive:N,final_display_metadata:N,stopping_point_or_path:N,path_index:N,final_stop:N,direct_platform:N,abrupt:N,capture_unavailable:N},
   first_destination:rows[0],first_retained_origin:rows[1],latest_retained_origin:rows[2],latest_vehicle:rows[3]};
 }
 const shallow={vehicle_null:"false",platform_null:"false",platform_id_guard:N,moving:"true",return_reason:"initial_guard",returned:"false"};
 const direct={vehicle_null:"false",platform_null:"false",platform_id_guard:N,moving:"false",on_route:"true",door_multiplier:"1.0",this_platform_direct:N,platform_id_direct:N,return_reason:"direct_platform",returned:"true"};
 const deep={...all,return_reason:"final_stop",returned:"false"};
 // These are source-shape serialization models, never native observations.
 const representative=packet([
  frame(call("destination",direct,true,true),call("origin",shallow)),
  frame(call("destination",shallow),call("origin",deep)),
  frame(call("destination",shallow),call("origin",deep)),
  frame(call("destination",shallow),call("origin",shallow))
 ]);
 const wideFrame=frame(call("destination",all,false,false),call("origin",all,false,false));
 wideFrame.destination.completion="unobserved";wideFrame.origin.completion="unobserved";
 wideFrame.tick=I;wideFrame.stage=I;wideFrame.vehicle_callback_normal_return_observed=false;
 for(const k of ["head_y_read","head_x_minimum_read","head_x_maximum_read"])wideFrame.vehicle[k]=D;
 for(const k of ["on_route_departure","destination_latch_before_origin","head_present_for_y","head_present_for_x","on_route_extrema"])wideFrame.vehicle[k]="false";
 const full=packet([wideFrame,wideFrame,wideFrame,wideFrame]);
 full.failure_tick=I;full.failure_stage=I;full.capture_tick=I;full.capture_stage=I;
 full.minimum_on_route_head_x=D;full.maximum_on_route_head_x=D;full.destination_latch=false;full.origin_retention_rank="-1";
 const models={
  representative_four_roles_max_counters:representative,
  complete_max_field_union:full,
  no_captured_rows:packet([null,null,null,null]),
  outer_unicode: {...representative,original_failure:"source-only UTF16: \u0000 \u2028 \ud83d\ude80 \ud800 \udfff <>&"},
  long_original_failure:{...representative,original_failure:"x".repeat(513)}
 };
 for(const [name,model] of Object.entries(models)){
  const result=bounded(model);payloads[name]={model_scope:"SOURCE_ONLY_SERIALIZATION_MODEL_NOT_NATIVE_DATA",input:model,unbounded:G.identity(result.before.raw),emitted:G.identity(result.after.raw),bytes_before:result.before.bytes,line_before:result.before.widest,bytes_emitted:result.after.bytes,line_emitted:result.after.widest,refused:result.refused,raw:result.after.raw};
  check(name+" preserves exact logical JSON before bound",JSON.stringify(JSON.parse(result.before.raw))===JSON.stringify(model));
  check(name+" complete ASCII emitted",/^[\x00-\x7f]*$/.test(result.after.raw));
  check(name+" emitted byte bound",result.after.bytes<=16384);
  check(name+" emitted pretty-line bound",result.after.widest<=512);
  check(name+" compact log no larger than complete pretty",G.utf8(result.after.compact).length<=result.after.bytes);
  check(name+" explicit refusal iff bound exceeded",result.refused===(result.before.bytes>16384||result.before.widest>512));
 }
 check("representative with both deep origin witnesses fits",!payloads.representative_four_roles_max_counters.refused);
 check("original-operand column list below48",fields.length<=48);
 check("source bounded weak identity count",helper.includes("IDENTITIES=4"));
 check("source exact ASCII operation",helper.includes('result.append("\\\\u")')&&helper.includes("char c=text.charAt(i)"));
 const actualFields=[...new Set([...arrival.matchAll(/observed\(observation,"([^"]+)"/g)].map(x=>x[1]).concat("return_reason"))];
 check("all modeled arrival operand keys originate in exact arrival source",JSON.stringify([...fields].sort())===JSON.stringify(actualFields.sort()));
 check("long original message explicitly refused",payloads.long_original_failure.refused);
 return {schema:1,kind:"source_only_complete_boat_observation_projection",source:G.identity(helper),runtime_invoked:false,native_data_generated:false,serialization_qualification:"Models exact Gson serializeNulls/disableHtmlEscaping/two-space pretty structure then the source ASCII UTF16 pass. No Java serializer or native process was executed; runtime full-component guard remains authoritative.",field_count:fields.length,checks:checks.length,results:Object.fromEntries(Object.entries(payloads).map(([k,v])=>[k,{bytes_before:v.bytes_before,line_before:v.line_before,bytes_emitted:v.bytes_emitted,line_emitted:v.line_emitted,refused:v.refused}])),payloads,check_results:checks};
}
