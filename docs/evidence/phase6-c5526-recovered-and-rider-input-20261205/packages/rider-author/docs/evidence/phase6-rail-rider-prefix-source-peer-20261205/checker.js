(function railRiderPrefixIndependentSourcePeer(input){
"use strict";
const H=new Function("return (\n"+input.utility+"\n)")();
const checks=[];
function ck(ok,label){if(!ok)throw new Error(label);checks.push(label);}
function same(a,b){return JSON.stringify(a)===JSON.stringify(b);}
const expectedUtility="28038afa3843be48e4a18ebed257a9790242d5a4";
ck(H.identity(input.utility).git_blob===expectedUtility,"hash utility");
const identities={};
for(const row of input.manifest.inputs){
 const raw=input.bodies[row.key];ck(typeof raw==="string","complete input "+row.key);
 const id=H.identity(raw);ck(same(id,row.identity),"full identity "+row.key);identities[row.key]=id;
}
function raw(key){if(typeof input.bodies[key]!=="string")throw Error("missing "+key);return input.bodies[key];}
function endBlock(s,open){
 let depth=0,mode="code";
 for(let i=open;i<s.length;i++){
  const c=s[i],n=s[i+1];
  if(mode==="line"){if(c==="\n")mode="code";continue;}
  if(mode==="block"){if(c==="*"&&n==="/"){mode="code";i++;}continue;}
  if(mode==="string"||mode==="char"){if(c==="\\"){i++;continue;}if(c===(mode==="string"?'"':"'"))mode="code";continue;}
  if(c==="/"&&n==="/"){mode="line";i++;continue;}
  if(c==="/"&&n==="*"){mode="block";i++;continue;}
  if(c==='"'){mode="string";continue;}
  if(c==="'"){mode="char";continue;}
  if(c==="{")depth++;
  if(c==="}"&&--depth===0)return i+1;
 }
 throw Error("unbalanced");
}
function defs(s){
 const re=/^    (?:(?:public|private|protected|static|final|synchronized)\s+)*(?:[\w$<>?.,[\] ]+\s+)?([A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*(?:throws\s+[^{]+)?\{/gm;
 const out=[];let m;
 while((m=re.exec(s))){const end=endBlock(s,re.lastIndex-1);out.push({name:m[1],start:m.index,end,text:s.slice(m.index,end)});re.lastIndex=end;}
 return out;
}
function callEnd(s,open){let dep=0,q=null;for(let i=open;i<s.length;i++){const c=s[i];if(q){if(c==="\\")i++;else if(c===q)q=null;continue;}if(c==='"'||c==="'"){q=c;continue;}if(c==="(")dep++;else if(c===")"&&--dep===0)return i;}throw Error("call not closed");}
function splitArgs(s){let dep=0,q=null,start=0,out=[];for(let i=0;i<s.length;i++){const c=s[i];if(q){if(c==="\\")i++;else if(c===q)q=null;continue;}if(c==='"'||c==="'"){q=c;continue;}if("([{".includes(c))dep++;else if(")]}".includes(c))dep--;else if(c===","&&dep===0){out.push(s.slice(start,i));start=i+1;}}out.push(s.slice(start));return out;}
function unwrap(s,name,idx){const prefix="RailBoardingControllerObservation."+name+"(";let at;while((at=s.indexOf(prefix))!==-1){const open=at+prefix.length-1,end=callEnd(s,open),args=splitArgs(s.slice(open+1,end));if(args.length<=idx)throw Error(name);s=s.slice(0,at)+args[idx]+s.slice(end+1);}return s;}
function compactJava(s){let out="",quote=null;for(let i=0;i<s.length;i++){const c=s[i];if(quote){out+=c;if(c==="\\"){out+=s[++i];continue;}if(c===quote)quote=null;continue;}if(c==='"'||c==="'"){quote=c;out+=c;}else if(!/\s/.test(c))out+=c;}return out;}
function roundTrip(file,before,after,prefix){
 ck(same(H.identity(before),file.before),prefix+" before identity");
 ck(same(H.identity(after),file.after),prefix+" after identity");
 let s=before;
 for(const [i,e] of file.edits.entries()){
  ck(Number.isSafeInteger(e.at)&&e.at>=0,prefix+" integer offset "+i);
  ck(s.slice(e.at,e.at+e.before.length)===e.before,prefix+" original span "+i);
  s=s.slice(0,e.at)+e.after+s.slice(e.at+e.before.length);
 }
 ck(s===after,prefix+" full forward");
 for(const [i,e] of [...file.edits].reverse().entries()){
  ck(s.slice(e.at,e.at+e.after.length)===e.after,prefix+" reverse span "+i);
  s=s.slice(0,e.at)+e.before+s.slice(e.at+e.after.length);
 }
 ck(s===before,prefix+" full reverse");
}
const d=JSON.parse(raw("candidate_delta")),td=JSON.parse(raw("thread_delta")),ad=JSON.parse(raw("argument_delta"));
ck(d.files.length===2&&d.files[0].edits.length===18&&d.files[1].edits.length===7,"25 final indexed spans");
ck(d.source_commit==="c5526fa75a0f7e34846b0f512a47be13b93b1da6","exact source episode");
ck(d.inherited_thread_delta===identities.thread_delta.git_blob,"thread delta binding");
const hp="addon/src/clientTest/java/com/huntersandgates/test/client/RailBoardingControllerObservation.java";
const tp="addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java";
ck(d.files[0].path===hp&&d.files[1].path===tp,"exact two source paths");
roundTrip(d.files[0],raw("thread_helper"),raw("candidate_helper"),"final helper");
roundTrip(d.files[1],raw("baseline_transit"),raw("candidate_transit"),"final Transit");
ck(td.edits.length===3,"three separately indexed inherited thread edits");
roundTrip(td,raw("baseline_helper"),raw("thread_helper"),"thread ownership");
ck(ad.files.length===2&&ad.files[0].edits.length===11&&ad.files[1].edits.length===1,"12 requested argument correction spans");
roundTrip(ad.files[0],raw("superseded_helper"),raw("candidate_helper"),"argument helper correction");
roundTrip(ad.files[1],raw("superseded_transit"),raw("candidate_transit"),"argument Transit correction");
const oldT=defs(raw("baseline_transit")),newT=defs(raw("candidate_transit"));
const oldH=defs(raw("thread_helper")),newH=defs(raw("candidate_helper"));
ck(oldT.length===88&&newT.length===88,"complete matched Transit declarations");
let protectedT=0,protectedH=0;
for(const def of oldT){
 if(["walkIntoVehicle","continueRailRiderInput","observeRailController"].includes(def.name))continue;
 ck(newT.some(x=>x.name===def.name&&x.text===def.text),"protected Transit declaration "+def.name+" "+protectedT++);
}
for(const def of oldH){
 if(["complete","snapshot"].includes(def.name))continue;
 ck(newH.some(x=>x.name===def.name&&x.text===def.text),"protected helper declaration "+def.name+" "+protectedH++);
}
ck(protectedT===85&&protectedH===27,"112 complete original declarations exact");
function method(list,name){const a=list.filter(x=>x.name===name);if(a.length!==1)throw Error("nonunique "+name);return a[0].text;}
const old=method(oldT,"continueRailRiderInput"),now=method(newT,"continueRailRiderInput");
let stripped=now
 .replace(",RailBoardingControllerObservation.Frame frame","")
 .replace("        var trace=RailBoardingControllerObservation.riderBegin(railControllerObservation,frame);\n        boolean returned=false;\n        try{\n","")
 .replace("        }finally{RailBoardingControllerObservation.riderEnd(trace,returned);}\n","")
 .replace(/^[ \t]*RailBoardingControllerObservation\.(?:riderAttempt|riderTest|riderFinite|riderForward)\(trace[^;\n]*\);\n/gm,"")
 .replace(/^[ \t]*returned=true;\n/gm,"")
 .replace(/\{returned=RailBoardingControllerObservation\.riderReturn\(trace,\d+\);return;\}/g,"return;")
 .replace(/RailBoardingControllerObservation\.riderAttempt\(trace,\d+\)&&/g,"");
for(const [name,index] of [["riderRequested",1],["riderCar",1],["riderNumber",2],["riderTest",2]])stripped=unwrap(stripped,name,index);
for(const expr of ["riding.leftInt()!=door.car","riding.right()==null","riding.right().left()==null","!Double.isFinite(local.x)","!Double.isFinite(local.y)","!Double.isFinite(local.z)"]){
 const token="("+expr+")";ck(stripped.split(token).length===2,"single inert group "+expr);stripped=stripped.replace(token,expr);
}
ck(compactJava(stripped)===compactJava(old),"entire original rider method after only observer erasure and inert grouping");
const counts=[];
for(const [token,want] of [["VehicleRidingMovement.getRidingVehicleCarNumberAndOffset(",1],["riding.right()",3],["riding.right().left()",2],["riding.leftInt()",1],["leg.vehicle",3]]){
 const a=old.split(token).length-1,b=now.split(token).length-1;
 ck(a===b&&a===want,"original evaluation count "+token);counts.push({token,count:a});
}
const marked=[...now.matchAll(/riderReturn\(trace,(\d+)\)/g)].map(x=>Number(x[1]));
ck(same(marked,Array.from({length:13},(_,i)=>i+1)),"13 normal outer return labels in original order");
ck((old.match(/\breturn;/g)||[]).length===16&&(now.match(/\breturn;/g)||[]).length===16,"13 outer plus three resource lambda returns");
const lambdaStart="        CustomResourceLoader.getVehicleById(",lambdaEnd="\n        var target=targets.stream()";
const oldLambda=old.slice(old.indexOf(lambdaStart),old.indexOf(lambdaEnd)),newLambda=now.slice(now.indexOf(lambdaStart),now.indexOf(lambdaEnd));
ck(oldLambda===newLambda,"complete resource callback exact including native reads and three returns");
ck(!now.includes("catch(")&&!now.includes("catch ("),"no catch around original native operations");
ck(!now.includes("synchronized"),"no observer monitor around original native operations");
ck(now.includes("mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(false);leg.railRiderInputRequests++;\n        RailBoardingControllerObservation.riderForward(trace);"),"forward observation after all three original input operations");
ck(now.includes("recordRailRiderInput(ride,leg,\"ordinary_native_rider_input_requested\",local,target);\n        returned=true;"),"normal completion flag follows original receipt");
ck(now.includes("getRidingVehicleCarNumberAndOffset(RailBoardingControllerObservation.riderRequested(trace,leg.vehicle))"),"original offset argument captured at existing evaluation");
const candidateH=raw("candidate_helper");
for(const name of ["riderTest","riderRequested","riderCar","riderNumber"]){
 const body=method(newH,name);
 ck(body.includes("return value;")&&body.includes("catch(Throwable"),"no-throw identity tap "+name);
}
for(const name of ["riderAttempt","riderReturn"]){
 const body=method(newH,name);
 ck(body.includes("return true;")&&body.includes("catch(Throwable"),"no-throw always true marker "+name);
}
const begin=method(newH,"riderBegin"),end=method(newH,"riderFinish");
for(const [label,fragment] of [
 ["completed original scalar frame","if(!frame.completed||!\"local_check\".equals(frame.point)||!frame.evaluated||!frame.result)return null;"],
 ["original first local-true row","prefix=new RiderPrefix(context.roles[1].id)"],
 ["entry bound and incomplete exclusion","prefix.entries>=MAX_CAPTURE||prefix.incomplete!=0"],
 ["frozen exclusion","if(prefix.frozen)return null;"],
 ["exact original-query scalar copied","new RiderTrace(observation,frame.scope,prefix,frame.requested)"]
])ck(begin.includes(fragment),label);
for(const [label,fragment] of [
 ["current scope required","Context context=observation.accepts(trace.scope);"],
 ["same prefix reference","context==null||context.riderPrefix!=trace.prefix"],
 ["single completed observation","if(trace.committed)return;"],
 ["freeze preserves incomplete","if(forward){prefix.frozen=true;prefix.firstForward=prefix.lastPoint;}\n            else{\n                prefix.incomplete--;"],
 ["only normal null result categorized","if((trace.normal&1)!=0&&(trace.truth&1)!=0&&trace.requestedObserved)"],
 ["actual zero versus earlier captured argument","prefix.nullRequests[trace.requested==0?0:trace.requested==trace.priorRequested?1:2]++;"],
 ["explicit argument evaluation and value","trace.requestedObserved,trace.requestedObserved?Long.toString(trace.requested):null"],
 ["immutable retained row","prefix.last=immutable(Arrays.asList("],
 ["throwable cleanup containment","catch(Throwable error){try{observation.error(error);}catch(Throwable ignored){}}"]
])ck(end.includes(fragment),label);
ck(method(newH,"complete").replace("            frame.completed=true;\n","")===method(oldH,"complete"),"complete changes only finished-frame marker");
ck(candidateH.includes("MAX_CONTEXTS=4,MAX_ROWS=6,MAX_CAPTURE=131072")&&candidateH.includes("MAX_BYTES=65536,MAX_LINE=512"),"original caps unchanged");
ck(candidateH.includes("final int[] returns=new int[13],nullRequests=new int[3];")&&candidateH.includes("final int[][] stages=new int[8][3];"),"fixed scalar counters");
ck(method(newH,"riderPrefix").includes("prefix.last,riderCounts(prefix.nullRequests)"),"seven-field final prefix");
ck(method(newH,"create").includes('!Boolean.getBoolean("huntersgates.railBoardingControllerObservation")'),"default-off condition unchanged");
ck(!/net\.minecraft|org\.mtr|CompletableFuture|VehicleRidingMovement|MinecraftClientData/.test(candidateH),"helper retains no native imports, calls or futures");
const walk=method(newT,"walkIntoVehicle"),bridge=method(newT,"observeRailController");
ck(walk.includes('boolean controllerLocal=controllerEvaluated&&VehicleRidingMovement.isRiding(controllerRequested=leg.vehicle);'),"earlier lazy original argument unchanged");
ck(walk.includes('if(rail)controllerFrame=observeRailController(ride,leg,"local_check",controllerEvaluated,controllerRequested,controllerLocal);'),"only original completed frame carried");
ck(walk.includes("continueRailRiderInput(ride,leg,controllerFrame);return false;"),"single changed private caller");
ck((raw("candidate_transit").match(/continueRailRiderInput\(/g)||[]).length===2,"private method has one call site");
ck(bridge.includes("RailBoardingControllerObservation.complete(railControllerObservation,frame,state);\n            return frame;"),"existing frame returns after original scalar complete");
ck(bridge.includes("if(railControllerObservation==null)return null;")&&bridge.endsWith("return null;\n    }"),"disabled and refused frame paths return null");
const thread=method(newH,"step");
ck(thread.indexOf("if(!observation.publication.bind")<thread.indexOf("if(observation.clientThread==-1)observation.clientThread=currentThread;"),"client thread bound only after original pure slot accepts");
ck(thread.indexOf("observation.clientThread!=currentThread")<thread.indexOf("observation.stepContext=null;"),"foreign thread does not replace step context");
const world=raw("world"),watchdog=raw("watchdog");
ck((world.match(/RailBoardingControllerObservation\.step\(/g)||[]).length===1,"one unchanged world step bridge");
ck(world.includes("private void tick(ClientTickEvent.Post e)")&&world.includes("RailBoardingControllerObservation.step(railControllerObservation,stepToken);"),"source-bound accepted client tick ownership");
ck(world.includes("if(stepToken<0)return false;"),"original deadline admission precedes step bridge");
for(const token of ["private volatile String json;","this.owner!=owner||this.context!=context||this.step!=step||version<=this.version","json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+2L*lines+64<=65536","if(this.owner==owner){closed=true;context=null;}"])
 ck(watchdog.includes(token),"preserved pure publication "+token);
const projection=JSON.parse(raw("projection")),prior=JSON.parse(raw("prior_projection"));
ck(same(projection.source,identities.candidate_helper)&&same(projection.prior_projection,identities.prior_projection),"projection exact source and inherited input");
const replay=(new Function("return ("+raw("projection_script")+")"))()(candidateH,raw("prior_projection"),H);
ck(same(replay,projection),"whole source-derived text projection replay");
function gson(v,pretty){return JSON.stringify(v,null,pretty?2:undefined).replace(/[<>&='\u2028\u2029]/g,c=>"\\u"+c.charCodeAt(0).toString(16).padStart(4,"0"));}
function metric(s){const a=s.split("\n");return {bytes:H.utf8(s).length,lines:a.length,max_line_utf16:Math.max(...a.map(x=>x.length))};}
const base=JSON.parse(prior.cases[0].full_emitted_component);
const projectionSummary=[];
for(const model of projection.cases){
 const emitted=JSON.parse(model.full_emitted_component),m=metric(model.full_emitted_component);
 const parent=gson({rail_boarding_controller_observation:emitted},true);
 ck(H.utf8(parent).length-2===model.actual_parent_added_bytes,"actual parent byte model "+model.name);
 ck(metric(parent).max_line_utf16===model.actual_parent_max_line_utf16,"actual parent line model "+model.name);
 ck(model.context_count===4&&model.existing_role_rows===24,"all existing contexts and rows "+model.name);
 if(model.allowed){
  ck(same(m,model.raw),"complete emitted width "+model.name);
  ck(m.bytes+2*m.lines+64===model.bound.bytes&&m.max_line_utf16+66===model.bound.line,"unchanged runtime metric "+model.name);
  ck(model.bound.bytes<=65536&&model.bound.line<=512,"runtime accepts static width "+model.name);
  ck(emitted.contexts.length===4,"four emitted contexts "+model.name);
  const cleaned=JSON.parse(model.full_emitted_component);
  for(const key of ["rider_prefix_schema","rider_prefix_encoding","rider_return_sites","rider_stage_sites"])delete cleaned[key];
  for(let i=0;i<cleaned.contexts.length;i++){
   const ctx=emitted.contexts[i],prefix=ctx.rider_input_prefix;
   ck(ctx.rows.length===6&&ctx.role_ids.length===6,"original six complete rows "+model.name+" "+i);
   ck(same(ctx.rows,base.contexts[i].rows)&&same(ctx.role_ids,base.contexts[i].role_ids),"old rows and roles exact "+model.name+" "+i);
   if(prefix!==null){
    ck(Array.isArray(prefix)&&prefix.length<=32&&prefix.every(p=>p.length<=256),"new prefix fragments "+model.name+" "+i);
    const v=JSON.parse(prefix.join(""));
    ck(v.length===7&&v[5].length===12,"final prefix and last tuple arity "+model.name+" "+i);
    ck(v[0]===ctx.role_ids[1],"first-local-true row binding "+model.name+" "+i);
    ck(v[1].split("|").length===5&&v[2].split("|").length===4&&v[3].split("|").length===13&&v[4].split(";").length===8&&v[6].split("|").length===3,"all scalar counter columns "+model.name+" "+i);
    if(model.name==="pending")ck(v[5][5]===false&&v[5][6]===null,"pending argument unavailable "+i);
    if(model.name==="full_width_forward")ck(v[1].split("|")[3]==="1"&&v[1].split("|")[4]==="1","forward frozen incomplete "+i);
   }
   delete cleaned.contexts[i].rider_input_prefix;
  }
  ck(same(cleaned,base),"entire inherited component preserved "+model.name);
 }else{
  ck(emitted.serialization_refused===true&&!Object.prototype.hasOwnProperty.call(emitted,"contexts"),"explicit whole-value refusal "+model.name);
  ck(model.bound.bytes>65536||model.bound.line>512,"refusal metric exceeds original cap "+model.name);
  ck(m.bytes+2*m.lines+64<=65536&&m.max_line_utf16+66<=512,"refusal itself fits "+model.name);
 }
 projectionSummary.push({name:model.name,allowed:model.allowed,bound:model.bound,parent_bytes:model.actual_parent_added_bytes});
}
ck(projection.cases[0].bound.bytes===65459&&projection.cases[0].actual_parent_added_bytes===65437&&65536-projection.cases[0].bound.bytes===77,"77-byte conservative ordinary-fit reserve");
ck(projection.cases.at(-1).allowed===false&&projection.cases.at(-1).actual_parent_added_bytes===444,"escaped expansion remains refused");
if(input.literal){
 for(const span of input.literal.spans){
  const s=raw(span.input),selected=s.slice(span.start_utf16,span.end_utf16);
  ck(selected===span.text,"complete literal "+span.label);
  ck(same(H.identity(selected),span.identity),"literal identity "+span.label);
 }
}
return {
 schema:1,kind:"independent_rail_rider_prefix_static_peer",status:"PASS",checks:checks.length,
 checked_labels:checks,inputs:identities,
 derivations:{final_spans:25,argument_correction_spans:12,inherited_thread_spans:3,whole_forward_reverse:true},
 preserved_declarations:{transit:protectedT,helper:protectedH},
 native_evaluations:counts,original_body_after_observer_erasure:true,resource_lambda_identity:H.identity(oldLambda),
 projection:projectionSummary,source_only:true,native_or_report_execution:false
};
})
