function(I,H){
 const checks=[];function gate(label,ok){if(!ok)throw Error(label);checks.push(label);}
 const expected={baseHelper:"2df0418a150d7c4fb1a154fd1a015adc22fca466",threadHelper:"70588b5b9351d49b1c4da0ca257b5d70f1d1315f",
  baseTransit:"48c24b1671b01ea92fdc3a420f92bc0c83766e48",helper:"5ec8fcef1238577d08e899420fa7e8dca94e80b6",transit:"f14036dea84663e9c38dd83cbbaea23a77581dd4",
  threadDelta:"1ceea2a3c9c414dbd4595ec093d66093115fc350",delta:"2ca281d1797d5657896eed7c032b1adbefd5e5a1",combined:"4a74074f16ec7b932d95d4f996eadfa71173ae06",
  correction:"40082dd0d1f49865c8fd7be11fb1b779bf167f4e",priorHelper:"ca48f59af77c1fc8d9b0f6ab032fff00831e5033",priorTransit:"e5a2987d814d58917aaa578fb44d7c6368905343",
  patch:"17b715b18f5e2eaa7854139d120dfca1350ebbb5",projectionScript:"97399be7f41235f96d0c348fa6a48738b4596e8b",projection:"2539c0d898de29dbcef996456dddf6360d5853fe"};
 for(const[k,id]of Object.entries(expected))gate("whole_identity:"+k,H.blob(I[k])===id);
 const applied=[];
 function spans(record,before,after,label){
  gate(label+":before_identity",H.blob(before)===record.before.git_blob);
  gate(label+":after_identity",H.blob(after)===record.after.git_blob);
  let raw=before;
  for(const[e,x]of record.edits.entries()){
   gate(label+":span_before:"+e,raw.slice(x.at,x.at+x.before.length)===x.before);
   raw=raw.slice(0,x.at)+x.after+raw.slice(x.at+x.before.length);
  }
  gate(label+":whole_forward",raw===after);
  for(let e=record.edits.length-1;e>=0;e--){
   const x=record.edits[e];gate(label+":span_after:"+e,raw.slice(x.at,x.at+x.after.length)===x.after);
   raw=raw.slice(0,x.at)+x.before+raw.slice(x.at+x.after.length);
  }
  gate(label+":whole_reverse",raw===before);applied.push({label,spans:record.edits.length});
 }
 const td=JSON.parse(I.threadDelta);spans(td,I.baseHelper,I.threadHelper,"inherited_thread_only");
 for(const[group,bases]of[["delta",[I.threadHelper,I.baseTransit]],["combined",[I.baseHelper,I.baseTransit]],["correction",[I.priorHelper,I.priorTransit]]]){
  const d=JSON.parse(I[group]);gate(group+":two_files",d.files.length===2);
  d.files.forEach((f,i)=>spans(f,bases[i],i?I.transit:I.helper,group+":"+i));
 }
 function parsePatch(raw){
  const lines=raw.trimEnd().split("\n"),files=[];let f;
  for(let i=0;i<lines.length;i++){
   if(lines[i].startsWith("diff --git ")){f={hunks:[]};files.push(f);}
   else if(lines[i].startsWith("+++ b/"))f.path=lines[i].slice(6);
   else if(lines[i].startsWith("@@ ")){
    const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);gate("unified_header:"+files.length+":"+f.hunks.length,!!m);
    const h={oldStart:+m[1],oldCount:+m[2],newStart:+m[3],newCount:+m[4],lines:[]};f.hunks.push(h);
    while(i+1<lines.length&&!lines[i+1].startsWith("@@ ")&&!lines[i+1].startsWith("diff --git "))h.lines.push(lines[++i]);
   }
  }
  return files;
 }
 function applyPatch(before,file,reverse){
  const lines=before.slice(0,-1).split("\n"),out=[];let cursor=0;
  for(const[hx,h]of file.hunks.entries()){
   const old=h.lines.filter(x=>reverse?x[0]!=="-":x[0]!=="+").map(x=>x.slice(1)),
    next=h.lines.filter(x=>reverse?x[0]!=="+":x[0]!=="-").map(x=>x.slice(1)),
    at=(reverse?h.newStart:h.oldStart)-1;
   gate("hunk_count:"+file.path+":"+hx+":"+reverse,old.length===(reverse?h.newCount:h.oldCount)&&next.length===(reverse?h.oldCount:h.newCount));
   gate("hunk_context:"+file.path+":"+hx+":"+reverse,at>=cursor&&lines.slice(at,at+old.length).join("\n")===old.join("\n"));
   out.push(...lines.slice(cursor,at),...next);cursor=at+old.length;
  }
  return out.concat(lines.slice(cursor)).join("\n")+"\n";
 }
 const patch=parsePatch(I.patch);gate("two_combined_unified_files",patch.length===2);
 for(let i=0;i<2;i++){
  const b=i?I.baseTransit:I.baseHelper,a=i?I.transit:I.helper;
  gate("unified_full_forward:"+i,applyPatch(b,patch[i],false)===a);
  gate("unified_full_reverse:"+i,applyPatch(a,patch[i],true)===b);
 }
 function method(s){
  const a=s.indexOf("    private void continueRailRiderInput("),b=s.indexOf("    /** Native entry may leave",a);
  gate("full_rider_method_bound:"+H.blob(s).slice(0,8),a>=0&&b>a);return s.slice(a,b);
 }
 const original=method(I.baseTransit),modified=method(I.transit);let normalized=modified;const normalizedSteps=[];
 function replace(label,b,a){
  gate("normalization_unique:"+label,normalized.indexOf(b)>=0&&normalized.indexOf(b)===normalized.lastIndexOf(b));
  normalized=normalized.replace(b,a);normalizedSteps.push(label);
 }
 replace("signature","Ride ride,Leg leg,RailBoardingControllerObservation.Frame frame","Ride ride,Leg leg");
 replace("observer_entry","        var trace=RailBoardingControllerObservation.riderBegin(railControllerObservation,frame);\n        boolean returned=false;\n        try{\n","");
 replace("observer_finally","        returned=true;\n        }finally{RailBoardingControllerObservation.riderEnd(trace,returned);}\n","");
 for(let n=1;n<=13;n++)replace("return_site_"+n,"{returned=RailBoardingControllerObservation.riderReturn(trace,"+n+");return;}","return;");
 replace("getter_argument","RailBoardingControllerObservation.riderRequested(trace,leg.vehicle)","leg.vehicle");
 replace("getter_attempt","        RailBoardingControllerObservation.riderAttempt(trace,0);\n","");
 replace("getter_normal","        RailBoardingControllerObservation.riderTest(trace,0,riding==null);\n","");
 replace("local_attempt","        RailBoardingControllerObservation.riderAttempt(trace,4);\n","");
 replace("local_normal","        RailBoardingControllerObservation.riderTest(trace,4,local==null);\n","");
 replace("finite_point","        RailBoardingControllerObservation.riderFinite(trace);\n","");
 replace("forward_point","        RailBoardingControllerObservation.riderForward(trace);\n","");
 const observedOffset='(RailBoardingControllerObservation.riderAttempt(trace,1)&&RailBoardingControllerObservation.riderTest(trace,1,RailBoardingControllerObservation.riderCar(trace,riding.leftInt())!=door.car))\n                ||(RailBoardingControllerObservation.riderAttempt(trace,2)&&RailBoardingControllerObservation.riderTest(trace,2,riding.right()==null))\n                ||(RailBoardingControllerObservation.riderAttempt(trace,3)&&RailBoardingControllerObservation.riderTest(trace,3,riding.right().left()==null))';
 replace("lazy_offset_guards",observedOffset,"riding.leftInt()!=door.car||riding.right()==null||riding.right().left()==null");
 const observedFinite=[["x",0,5],["y",1,6],["z",2,7]].map(([axis,n,site])=>"(RailBoardingControllerObservation.riderAttempt(trace,"+site+")&&!RailBoardingControllerObservation.riderTest(trace,"+site+",Double.isFinite(RailBoardingControllerObservation.riderNumber(trace,"+n+",local."+axis+"))))").join("\n                ||");
 replace("lazy_finite_guards",observedFinite,"!Double.isFinite(local.x)||!Double.isFinite(local.y)||!Double.isFinite(local.z)");
 gate("whole_original_rider_method_exact_after_only_transparent_scaffolding",normalized===original);
 const count=(s,p)=>s.split(p).length-1;
 for(const[p,n]of[["getRidingVehicleCarNumberAndOffset(",1],["riding.right()",3],["riding.right().left()",2],["riding.leftInt()",1],["leg.vehicle",3],["return;",16]]){
  gate("original_call_count:"+p,count(original,p)===n);gate("candidate_call_count:"+p,count(modified,p)===n);
 }
 const lambda=s=>s.slice(s.indexOf("        CustomResourceLoader.getVehicleById("),s.indexOf("        var target=targets.stream()"));
 gate("complete_original_resource_callback_exact",lambda(original)===lambda(modified));
 const inputs="        mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(false);leg.railRiderInputRequests++;\n";
 gate("first_forward_after_original_inputs_and_increment",modified.includes(inputs+"        RailBoardingControllerObservation.riderForward(trace);\n        recordRailRiderInput"));
 function declaration(src,name){
  const re=new RegExp("^    (?:private |public |protected |static |final |synchronized )*[^\\n;={}]*\\b"+name+"\\([^;{}]*\\)\\s*\\{","m");
  const m=re.exec(src);gate("declaration_found:"+name+":"+H.blob(src).slice(0,7),!!m);
  const start=m.index,open=start+m[0].lastIndexOf("{");let depth=1,state="",escape=false;
  for(let p=open+1;p<src.length;p++){
   const c=src[p],n=src[p+1];
   if(state==="line"){if(c==="\n")state="";continue;}
   if(state==="block"){if(c==="*"&&n==="/"){state="";p++;}continue;}
   if(state==="\""||state==="'"){if(escape){escape=false;continue;}if(c==="\\"){escape=true;continue;}if(c===state)state="";continue;}
   if(c==="/"&&n==="/"){state="line";p++;continue;}if(c==="/"&&n==="*"){state="block";p++;continue;}
   if(c==="\""||c==="'"){state=c;continue;}if(c==="{")depth++;if(c==="}"&&--depth===0)return src.slice(start,p+1);
  }
  throw Error("unclosed "+name);
 }
 const protectedNames=["RailBoardingControllerObservation","create","step","current","admitted","find","admit","scope","accepts","begin","failed","text","number","freeze","immutable","fragments","postureScope","posture","close","appendFrozen","inc","error","changed"],protectedBodies=[];
 for(const n of protectedNames){
  const a=declaration(I.threadHelper,n),b=declaration(I.helper,n);
  gate("whole_protected_helper_declaration:"+n,a===b);protectedBodies.push({name:n,identity:H.identity(a)});
 }
 gate("complete_existing_complete_method_preserved_except_completion_flag",
  declaration(I.helper,"complete").replace("            frame.completed=true;\n","")===declaration(I.threadHelper,"complete"));
 let snapshot=declaration(I.helper,"snapshot").replace(/^        out\.put\("rider_[^\n]*\n/gm,"")
  .replace('data.put("rows",rows);data.put("rider_input_prefix",riderPrefix(context.riderPrefix));all.add(data);','data.put("rows",rows);all.add(data);');
 gate("complete_existing_snapshot_preserved_except_four_metadata_and_prefix",snapshot===declaration(I.threadHelper,"snapshot"));
 for(const[n,type]of[["riderRequested","long"],["riderCar","int"],["riderNumber","double"],["riderTest","boolean"]]){
  const body=declaration(I.helper,n);gate("identity_return:"+n,body.includes("return value;")&&body.includes("catch(Throwable"));
 }
 for(const n of["riderAttempt","riderReturn"])gate("always_true_no_throw:"+n,declaration(I.helper,n).includes("return true;"));
 gate("exact_default_off_configuration_preserved",declaration(I.helper,"create")===declaration(I.baseHelper,"create"));
 gate("argument_zero_not_missing",I.helper.includes("trace.requestedObserved,trace.requestedObserved?Long.toString(trace.requested):null"));
 gate("null_argument_mutually_exclusive_partition",I.helper.includes("prefix.nullRequests[trace.requested==0?0:trace.requested==trace.priorRequested?1:2]++"));
 gate("null_partition_requires_normal_null_and_argument",I.helper.includes("if((trace.normal&1)!=0&&(trace.truth&1)!=0&&trace.requestedObserved)"));
 gate("freeze_does_not_claim_normal_completion",I.helper.includes("if(forward){prefix.frozen=true;prefix.firstForward=prefix.lastPoint;}\n            else{\n                prefix.incomplete--;"));
 gate("scope_checks_before_prefix_mutation",I.helper.includes("Context context=observation.accepts(trace.scope);\n            if(context==null||context.riderPrefix!=trace.prefix)return;"));
 gate("completed_existing_frame_required",I.helper.includes('if(!frame.completed||!"local_check".equals(frame.point)||!frame.evaluated||!frame.result)return null;'));
 const projection=eval("("+I.projectionScript+")")(I.helper,I.priorProjection,H);
 gate("whole_projection_replayed_exact",JSON.stringify(projection,null,2)+"\n"===I.projection);
 gate("full_parent_fits",projection.cases[0].bound.bytes===65459&&projection.cases[0].actual_parent_added_bytes===65437);
 gate("escaped_inherited_value_refuses",projection.cases.at(-1).allowed===false);
 return {schema:1,kind:"bounded_pre_first_input_author_static_proof",status:"source_proposal_only",checks:checks.length,all_passed:true,checked:checks,
  inputs:Object.fromEntries(Object.keys(I).map(k=>[k,H.identity(I[k])])),applied,
  complete_unified_hunks:patch.map(x=>({path:x.path,hunks:x.hunks.length})),
  original_rider_method:H.identity(original),normalized_original:H.identity(normalized),normalization_steps:normalizedSteps,protected_helper_declarations:protectedBodies,
  projection:{actual_parent_bytes:65437,conservative_bound:65459,line_bound:364,byte_limit:65536,line_limit:512},
  limits:"Static text/source/serialization checks only. No Java compilation, native execution, new observation, parser factory, original endpoint or launch."};
}
