function(helper,priorProjection,H){
 const check=(v,s)=>{if(!v)throw Error(s);};
 const gson=(v,p)=>JSON.stringify(v,null,p?2:undefined).replace(/[<>&='\u2028\u2029]/g,c=>"\\u"+c.charCodeAt(0).toString(16).padStart(4,"0"));
 const metric=s=>{const l=s.split("\n");return {bytes:H.utf8(s).length,lines:l.length,max_line_utf16:Math.max(...l.map(x=>x.length))};};
 const fragments=s=>{const a=[];for(let i=0;i<s.length;){let e=Math.min(s.length,i+256);if(e<s.length&&/[\uD800-\uDBFF]/.test(s[e-1])&&/[\uDC00-\uDFFF]/.test(s[e]))e--;a.push(s.slice(i,e));i=e;}check(a.length<=32,"fragment cap");return a;};
 const inherited=JSON.parse(priorProjection),base=JSON.parse(inherited.cases[0].full_emitted_component);
 const metadata=[...helper.matchAll(/out\.put\("(rider_[^"]+)",("(?:[^"\\]|\\.)*"|1)\);/g)].map(x=>[x[1],JSON.parse(x[2])]);
 check(metadata.length===4,"four prefix metadata fields");
 const keys=new Set(metadata.map(x=>x[0]));
 function prefix(row,kind){
  const max="131072",ns="-9223372036854775808";
  if(kind==="unentered")return null;
  const count=kind==="pending"?"1|0|0|1|0":kind==="abrupt"?"131072|131072|131072|0|0":"131072|131072|131072|1|1";
  const times=kind==="pending"?ns+"|||"+ns:kind==="abrupt"?ns+"|"+ns+"||"+ns:[ns,ns,ns,ns].join("|");
  const last=kind==="pending"?["1","pending","0","0","0",false,null,null,null,null,null,false]:
   [max,kind==="abrupt"?"abrupt":"first_forward","255","255","255",true,ns,"-2147483648",
    "-2.2250738585072014E-308","-2.2250738585072014E-308","-2.2250738585072014E-308",false];
  const values=[row,count,times,Array(13).fill(kind==="pending"?"0":max).join("|"),
   Array(8).fill(kind==="pending"?"0|0|0":"131072|131072|131072").join(";"),last,
   kind==="pending"?"0|0|0":"131072|131072|131072"];
  const parts=fragments(gson(values,false));
  check(gson(JSON.parse(parts.join("")),false)===gson(values,false),"static prefix roundtrip");
  check(values.length===7&&last.length===12,"prefix arities");
  return parts;
 }
 function build(kind,escalate){
  const result={};
  for(const[k,v]of Object.entries(base)){
   result[k]=JSON.parse(JSON.stringify(v));
   if(k==="small_columns")for(const [n,x]of metadata)result[n]=x;
  }
  for(const c of result.contexts){
   c.rider_input_prefix=prefix(c.role_ids[1],kind);
   if(escalate){
    // Static stress only: reproduce inherited escaped-row growth without a native value.
    for(const row of c.rows){
     const values=JSON.parse(row[1].join(""));
     function escapeModels(v){if(Array.isArray(v)){for(let i=0;i<v.length;i++){if(v[i]==="light_rail_3r_rht")v[i]="<".repeat(40);else escapeModels(v[i]);}}}
     escapeModels(values);row[1]=fragments(gson(values,false));
    }
   }
  }
  return result;
 }
 const cases=[];
 for(const[kind,stress]of[["full_width_forward",false],["pending",false],["abrupt",false],["unentered",false],["full_width_forward",true]]){
  const value=build(kind,stress),raw=gson(value,true),m=metric(raw),bound={bytes:m.bytes+2*m.lines+64,line:m.max_line_utf16+66};
  const allowed=bound.bytes<=65536&&bound.line<=512;
  const emitted=allowed?raw:gson({schema:1,serialization_refused:true,parent_component_bytes_bound:bound.bytes,parent_line_chars_bound:bound.line,
   byte_limit:65536,line_limit:512,step:value.step,publication:value.publication,transition_ns:value.transition_ns,
   closed:value.closed,normal_contexts:value.contexts.length,observer_errors:value.counts[4]},true);
  const parent=gson({rail_boarding_controller_observation:JSON.parse(emitted)},true);
  const clean=JSON.parse(raw);
  for(const k of keys)delete clean[k];for(const c of clean.contexts)delete c.rider_input_prefix;
  if(!stress)check(gson(clean,true)===gson(base,true),"all inherited full component values and order preserved");
  const record={name:kind+(stress?"_inherited_escape_stress":""),constructed_width_model_not_runtime:true,
   context_count:value.contexts.length,existing_role_rows:value.contexts.reduce((s,c)=>s+c.rows.length,0),
   prior_component_bytes:inherited.cases[0].actual_parent_added_bytes,raw:m,bound,allowed,
   actual_parent_added_bytes:H.utf8(parent).length-2,actual_parent_max_line_utf16:metric(parent).max_line_utf16,
   all_prior_values_preserved:!stress,full_emitted_component:emitted};
  if(kind==="full_width_forward"&&!stress){check(allowed,"four full-width prefixes plus24 existing rows fit");record.full_parent=parent;}
  cases.push(record);
 }
 check(cases[4].allowed===false,"inherited escaped text still explicitly refuses");
 const limitLine="private static final int MAX_BYTES=65536,MAX_LINE=512,TEXT_LIMIT=48,MODEL_LIMIT=128;";
 check(helper.includes(limitLine),"runtime byte/line guards exact");
 check(helper.includes("MAX_CONTEXTS=4,MAX_ROWS=6,MAX_CAPTURE=131072"),"context/roles/capture caps exact");
 return {schema:1,kind:"source_derived_full_existing_component_plus_prefix_width_projection",
  source:H.identity(helper),prior_projection:H.identity(priorProjection),scope:"Pure text/Gson-compatible width model, not Java/native execution or synthetic observations. Simultaneous maximum counters are conservative width assignments, not a claimed possible event history.",
  prefix_schema:{fields:["row","counts","times","returns","stages","last","null_requests"],
   counts:["entries","abrupt","omitted","incomplete","frozen"],times:["first_entry","first_finite","first_forward","last"],
   last:["entry","reason","attempt_mask","normal_mask","true_mask","requested_evaluated","requested","car","x","y","z","omitted"],
   null_requests:["zero","nonzero_equal_prior_local_query","nonzero_different_prior_local_query"],
   return_sites:metadata.find(x=>x[0]==="rider_return_sites")[1].split("|"),stage_sites:metadata.find(x=>x[0]==="rider_stage_sites")[1].split("|")},
  cases,limits:{component_bytes:65536,parent_line_utf16:512,contexts:4,role_rows:6,captures_per_context:131072,fragment_utf16:256,fragments:32},
  preservation:"Existing six roles, eleven-column row, ten-column state,44 separately bounded posture copies and all original publication/refusal code unchanged.",
  conclusion:"The complete inherited24-row ASCII component plus four full-width new prefixes fits; this is not a guarantee for arbitrary escaped or widest inherited values. Original full-value refusal remains authoritative."};
}
