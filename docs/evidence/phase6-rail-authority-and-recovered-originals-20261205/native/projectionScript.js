function projectRailBoundary(H,helper,oldProtocolRaw){
  const meta={"roles":["start_first","start_latest","start_first_attached","admission_first","admission_latest","admission_first_false","authority_mutation_first","authority_mutation_latest","gangway_clear_first","gangway_clear_latest","empty_clear_first","empty_clear_latest","stop_first","stop_latest","nonexit_send_first","nonexit_send_latest","scheduling_first","scheduling_latest","segment_first","segment_latest","server_disembark_first","server_disembark_latest","client_exit_first","client_exit_latest"],"operands":["origin_stop_present","origin_platform_present","destination_stop_present","destination_platform_present","server_cycle","route_available","departure_cycle","origin_ready","distance_squared","this_platform","next_platform","this_route","next_route","door_multiplier","required_origin_platform","required_destination_platform","expected_this_route","expected_next_route","original_on_vehicle"],"kinds":["start","admission","authority_mutation","stop","nonexit_send","scheduling","segment","server_disembark","client_exit","gangway_clear","empty_clear"],"roleKinds":[0,0,0,1,1,1,2,2,9,9,10,10,3,3,4,4,5,5,6,6,7,7,8,8]};
  const {roles,operands,kinds,roleKinds}=meta;
  const captureLiteral=k=>{const m=helper.match(new RegExp('out\\.put\\("'+k+'","([^"]*)"\\);'));if(!m)throw Error("source metadata "+k);return m[1];};
  function make(wide=false){
 const long="-9223372036854775808",integer="-2147483648",double="-1.7976931348623157E308",uuid="ffffffff-ffff-ffff-ffff-ffffffffffff";
 const state=[long,long,integer,long,integer,double,double,double,double].join("|");
 let next=1;const contexts=[];
 for(let c=0;c<2;c++){
  const records=[];
  for(let s=0;s<24;s++){
   const k=roleKinds[s];let r={id:next++,original_call:999999999999999,kind:kinds[k],nanos:`${long}|${long}`,threads:wide?["z".repeat(160),"z".repeat(160)]:["Render thread","Server thread"],completion:"normal"};
   if(k===0)Object.assign(r,{arguments:[long,long,long,integer,double,double,double,double].join("|"),before:state,after:state,after_selected_local_id_car:true,can_mount:[long,long,long,"false"].join("|"),box_contains:[long,long,"false","false"].join("|")});
   if(k===1)Object.assign(r,{packet:[long,long,integer,uuid,double,double,double,integer].join("|"),packet_summary_available:true,original_reject_calls:999999999999999,last_original_reject_vehicle:long,last_original_reject_reason:wide?"z".repeat(160):"Wait at your departure platform for the booked service's open doors.",guard_result:false,operand_capture_available:true,operand_omissions:999999999999999,operands:operands.map((x,i)=>i+"="+([0,1,2,3,5,7,18].includes(i)?"false":i===8?double:long)),simulator_return:"ambiguous_different_original_reference",on_vehicle:"false"});
   if(k===2)Object.assign(r,{arguments:uuid+"|"+long,same_original_simulator_reference:true,receiver_identity_hash:integer,binding_original_admission_call:999999999999999});
   if(k===3||k===4)Object.assign(r,{before:state,after:state,exit_argument:k===3});
   if(k===5)Object.assign(r,{packet:[long,long,integer,uuid,double,double,double,integer].join("|"),packet_summary_available:true});
   if(k===6)r.scheduled_call_and_segment_bytes=long+"|"+integer;
   if(k===7||k===8)r.actual_vehicle_argument=long;
   if(k===7)r.original_connection_present=true;
   if(k===9||k===10)Object.assign(r,{after:state,clear_site:k===9?0:1,original_move_vehicle:long});
   r.text_truncated=false;records.push(r);
  }
  contexts.push({context:999999999999999,session:999999999999999,player:uuid,ticket:uuid,journey:wide?"z".repeat(160):"metro_transfer",leg:2147483647,selected_vehicle:long,selected_car:2147483647,model:wide?"z".repeat(160):"mtr:metro_test_vehicle",context_text_truncated:false,role_calls:records.map(r=>r.id),records,kind_totals:kinds.map(k=>[k,long,long,long,long].join("|")),captures_created:999999999999999,created_captures_without_retained_role:999999999999999,receiver_state:"ambiguous_different_original_reference",receiver_identity_hash:integer,receiver_returns_null_changes:[long,long,long].join("|")});
 }
 const out={schema:1,kind:"rail_admission_boundaries_v1",closed:true,snapshot_nanos:long,contexts,contexts_created:999999999999999,contexts_dropped:999999999999999,calls_created:999999999999999,capture_refusals:999999999999999,pending_captures:18,completion_unobserved:999999999999999,late_completions:999999999999999,unmatched_completion_rows:999999999999999,ride_binding_unavailable:999999999999999,observer_errors:999999999999999,context_limit:2,role_limit:24,active_per_kind:2,active_kind_limit:9,output_bytes_limit:32768,role_order:roles,operand_name_order:operands,tuple_fields:captureLiteral("tuple_fields"),scope:captureLiteral("scope"),limits:captureLiteral("limits")};
 return out;
}
  const common=JSON.parse("["+helper.match(/String\[\] RECORD_COMMON=\{([^}]+)\}/)[1]+"]");
  const block=helper.match(/String\[\]\[\] RECORD_COLUMNS=\{([\s\S]*?)\n    \};/)[1];
  const columns=[...block.matchAll(/\{([^}]+)\}/g)].map(m=>JSON.parse("["+m[1]+"]"));
  const byKind=Object.fromEntries(kinds.map((k,i)=>[k,columns[i]]));
  let checks=0;function check(ok,name){checks++;if(!ok)throw Error(name);}
  check(common.includes("text_truncated"),"retained truncation column");
  check(columns.length===11&&roles.length===24&&operands.length===19,"complete source column dimensions");
  const encodedNumber=n=>"__int64:"+n+"__";
  const textNumber=v=>typeof v==="string"&&v.startsWith("__int64:")?v.slice(8,-2):String(v);
  const compact=value=>JSON.stringify(value).replace(/"__int64:(\d+)__"/g,"$1");
  const pretty=value=>JSON.stringify(value,null,2).replace(/"__int64:(\d+)__"/g,"$1")
    .replace(/[<>&='\u2028\u2029]/g,c=>"\\u"+c.charCodeAt(0).toString(16).padStart(4,"0"));
  function caseValue(mode){
    const value=make(mode==="escaped");
    for(const context of value.contexts){
      if(mode==="escaped"){context.journey="\u0001".repeat(160);context.model="\u0001".repeat(160);}
      for(const record of context.records){
        if(record.kind==="authority_mutation"){
          record.operation=record.id%2===0?"ride":"stopRiding";
          if(record.operation==="stopRiding")record.arguments=record.arguments.split("|")[0];
        }
        if(record.kind==="gangway_clear"||record.kind==="empty_clear")record.completion="observed_write";
        if(mode==="escaped"){
          record.threads=["\u0001".repeat(160),"\u0001".repeat(160)];
          if(record.last_original_reject_reason)record.last_original_reject_reason="\u0001".repeat(160);
        }
        if(mode==="wide_counter"){
          record.id=encodedNumber(String(9223372036854770000n+BigInt(record.id)));
          record.original_call=encodedNumber("9223372036854775807");
          for(const k of ["original_reject_calls","operand_omissions","binding_original_admission_call"])
            if(k in record)record[k]=encodedNumber("9223372036854775807");
        }
        for(const k of common)check(k in record,"complete common "+record.kind+"/"+k);
        for(const k of byKind[record.kind])check(k in record,"complete kind "+record.kind+"/"+k);
      }
      context.role_calls=context.records.map(r=>textNumber(r.id)).join("|");
      context.records=context.records.map(record=>compact([...common,...byKind[record.kind]].map(k=>record[k]??null)));
      if(mode==="wide_counter")for(const k of["context","session","captures_created","created_captures_without_retained_role"])context[k]=encodedNumber("9223372036854775807");
    }
    value.role_order=roles.join("|");value.operand_name_order=operands.join("|");
    value.record_common_columns=common.join("|");value.record_kind_columns=Object.fromEntries(Object.entries(byKind).map(([k,v])=>[k,v.join("|")]));
    for(const k of ["tuple_fields","scope","limits","records_encoding"])value[k]=captureLiteral(k);
    if(mode==="wide_counter")for(const k of["contexts_created","contexts_dropped","calls_created","capture_refusals","completion_unobserved","late_completions","unmatched_completion_rows","ride_binding_unavailable","observer_errors"])value[k]=encodedNumber("9223372036854775807");
    return value;
  }
  const artifacts={},sizes={};
  for(const mode of["ordinary","wide_counter","escaped"]){
    const value=caseValue(mode),raw=pretty({native_rail_protocol_observation:{rail_admission_boundaries:value}});
    const identity=H.identity(raw);sizes[mode]={...identity,limit:32768,refused:identity.size_bytes>32768};
    artifacts[mode]=raw;
    check(value.contexts.length===2&&value.contexts.every(c=>c.role_calls.split("|").length===24&&c.records.length===24),"two contexts full distinct 24 role union "+mode);
    for(const c of value.contexts)for(const record of c.records){const arr=JSON.parse(record);check(Array.isArray(arr)&&arr.length===common.length+byKind[arr[2]].length,"parse-once exact columns "+mode);}
  }
  check(!sizes.ordinary.refused,"full ordinary field union fits");
  check(sizes.escaped.refused,"escaped refusal exercised");
  const fallback={schema:1,kind:"rail_admission_boundaries_v1",closed:true,output_cap_exceeded:true,attempted_bytes:sizes.escaped.size_bytes,output_bytes_limit:32768,calls_created:999999999999999,observer_errors:999999999999999};
  artifacts.fallback=pretty({native_rail_protocol_observation:{rail_admission_boundaries:fallback}});
  sizes.fallback={...H.identity(artifacts.fallback),limit:32768,refused:false};
  check(sizes.fallback.size_bytes<32768,"bounded fallback fits");
  const original=JSON.parse(oldProtocolRaw).section;
  const ordinaryValue=JSON.parse(artifacts.ordinary).native_rail_protocol_observation.rail_admission_boundaries;
  artifacts.prior_complete_union=pretty({native_rail_protocol_observation:{...original,rail_admission_boundaries:ordinaryValue}});
  sizes.prior_complete_union={...H.identity(artifacts.prior_complete_union),limit:131072,refused:H.identity(artifacts.prior_complete_union).size_bytes>131072};
  const restored=JSON.parse(artifacts.prior_complete_union).native_rail_protocol_observation;
  delete restored.rail_admission_boundaries;
  check(JSON.stringify(restored)===JSON.stringify(original),"complete prior section preserved");
  return {proof:{schema:1,kind:"static_complete_scalar_serialization_projection",checks,source:H.identity(helper),prior:H.identity(oldProtocolRaw),sizes,
    scope:"Static JavaScript field/serialization projection, not Java/Gson execution or native acceptance. Compact inner JSON has HTML escaping disabled; outer projection matches Gson's HTML/control escaping for these chosen scalar cases. Ordinary case populates all 48 distinct role records and every source-known field. Long-counter and escaping cases exercise refusal as indicated. Prior complete Ferry section is a conservative preserved data union, not a claim that Ferry and rail profiles can run together. Runtime nested 32 KiB and whole 128 KiB guards remain authoritative."},artifacts};
}