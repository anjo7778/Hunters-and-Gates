function(I,G){
 const checks=[];const ok=(v,label,detail)=>{if(!v)throw Error(label);checks.push({label,...(detail===undefined?{}:{detail})});};
 const pin=(key,expected)=>{const id=G.identity(I[key]);ok(id.git_blob===expected,"complete input "+key,id);return id;};
 const pins={
  base_transit:"3e85d43bf1396765eb5caf9db348184867248830",base_world:"6a5ec0ddbdc4179ba86cc8b8fc0a4601d8e58aa6",base_watchdog:"09def248a2eb5d7f361f6bad4f92a55024d8cf60",
  helper:"2df0418a150d7c4fb1a154fd1a015adc22fca466",transit:"48c24b1671b01ea92fdc3a420f92bc0c83766e48",world:"37dd9dd1db03858a50a639d3e721d33f04b7d922",watchdog:"2463c834d44120840a6cbc40218e873d90739f9b",
  derivation:"533a87f1d9c82f81f2a92c39487fc013665b6542",patch:"2f4657de8670e48a9550d585a599234fd638a906",
  projection:"82e7dfd07a65ba33d8023e74e77881fd35d0f715",projection_script:"0539f522716aec766043ed0e4a7aae016a08a965",
  source_map:"d06f9da6cb8da896b57dfe83150b286f524b2ee5",native_timetable:"146847ae46ff09d739fa357ed28f76659174cc56",
  base_build:"f3d3563f8cc2d8e3a286c07c6cd86de7cd098240",root_build:"9c99e214c7f5239e92788a16d50f51444d50dccf",
  root_forward_derivation:"27eab58e68a249b5aeb2782685e5b0a598ca9db7",root_forward_peer:"ba7e11619b5e0461da175e72e6fb7aca52678062",root_wrapper:"c98d08af8c4aa9dca644272957901d8fdc1e25c8"
 };const ids={};for(const[k,v]of Object.entries(pins))ids[k]=pin(k,v);
 const roles={"RailBoardingControllerObservation.java":"helper","RenderedModernTransitJourneys.java":"transit","RenderedModernWorldSmoke.java":"world","CityFixtureWatchdog.java":"watchdog"};
 const D=JSON.parse(I.derivation);ok(D.files.length===4,"four source files");
 let spanCount=0;for(const f of D.files){
  const role=roles[f.path.split("/").pop()];ok(!!role,"exact source path "+f.path);
  const base=role==="helper"?"":I["base_"+role],next=I[role];
  ok(f.candidate.git_blob===ids[role].git_blob&&f.candidate.size_bytes===ids[role].size_bytes,"candidate identity "+role);
  if(role!=="helper")ok(f.base.git_blob===ids["base_"+role].git_blob,"base identity "+role);else ok(f.base===null,"new helper only");
  let forward=base;for(const e of f.edits){ok(forward.slice(e.at,e.at+e.before.length)===e.before,"indexed old span "+role+"/"+e.label);forward=forward.slice(0,e.at)+e.after+forward.slice(e.at+e.before.length);spanCount++;}
  ok(forward===next,"whole indexed forward "+role);
  for(const e of [...f.edits].reverse()){ok(forward.slice(e.at,e.at+e.after.length)===e.after,"indexed new span "+role+"/"+e.label);forward=forward.slice(0,e.at)+e.before+forward.slice(e.at+e.after.length);}
  ok(forward===base,"whole indexed reverse "+role);
 }
 ok(spanCount===24,"24 exact indexed spans");
 function parsePatch(patch){
  const lines=patch.split("\n");const files=[];let f=null,i=0;
  while(i<lines.length){const l=lines[i];
   if(l.startsWith("diff --git ")){const m=/^diff --git a\/(.+) b\/(.+)$/.exec(l);ok(m&&m[1]===m[2],"patch header");f={path:m[1],hunks:[]};files.push(f);i++;continue;}
   if(l.startsWith("@@")){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(l);ok(!!m,"hunk header");
    const h={oldStart:+m[1],oldCount:+m[2],newStart:+m[3],newCount:+m[4],rows:[]};i++;
    while(i<lines.length&&!lines[i].startsWith("@@")&&!lines[i].startsWith("diff --git ")&&/^[ +\-]/.test(lines[i])){h.rows.push(lines[i++]);}
    ok(h.rows.filter(x=>x[0]!=="+").length===h.oldCount&&h.rows.filter(x=>x[0]!=="-").length===h.newCount,"hunk exact counts "+f.path);
    f.hunks.push(h);continue;
   }i++;
  }return files;
 }
 function applyPatch(text,file,reverse){
  const input=text===""?[]:text.slice(0,-1).split("\n");let pos=0,out=[];
  for(const h of file.hunks){const start=(reverse?h.newStart:h.oldStart);const count=(reverse?h.newCount:h.oldCount);const at=count===0?start:start-1;
   ok(at>=pos,"ordered unified hunk "+file.path);out.push(...input.slice(pos,at));pos=at;
   for(const r of h.rows){let tag=r[0];if(reverse)tag=tag==="+"?"-":tag==="-"?"+":tag;const value=r.slice(1);
    if(tag!=="+" ){ok(input[pos]===value,"unified exact old line "+file.path+"/"+pos);pos++;}
    if(tag!=="-")out.push(value);
   }
  }out.push(...input.slice(pos));return out.length?out.join("\n")+"\n":"";
 }
 const parsed=parsePatch(I.patch);ok(parsed.length===4,"four unified files");
 let hunks=0;for(const f of parsed){const role=roles[f.path.split("/").pop()],base=role==="helper"?"":I["base_"+role];
  ok(applyPatch(base,f,false)===I[role],"whole unified forward "+role);ok(applyPatch(I[role],f,true)===base,"whole unified reverse "+role);hunks+=f.hunks.length;}
 ok(hunks===20,"20 complete unified hunks");
 function maskJava(s){
  let out="",mode="code";for(let i=0;i<s.length;i++){const c=s[i],n=s[i+1];
   if(mode==="line"){if(c==="\n"){mode="code";out+="\n";}else out+=" ";continue;}
   if(mode==="block"){if(c==="*"&&n==="/"){out+="  ";i++;mode="code";}else out+=c==="\n"?"\n":" ";continue;}
   if(mode==="string"||mode==="char"){if(c==="\\"){out+="  ";i++;}else if(c===(mode==="string"?'"':"'")){out+=" ";mode="code";}else out+=c==="\n"?"\n":" ";continue;}
   if(c==="/"&&n==="/"){out+="  ";i++;mode="line";}else if(c==="/"&&n==="*"){out+="  ";i++;mode="block";}else if(c==='"'){out+=" ";mode="string";}else if(c==="'"){out+=" ";mode="char";}else out+=c;
  }ok(out.length===s.length,"Java lexical mask length");return out;
 }
 function methods(s){
  const mask=maskJava(s),re=/\b(?:public|protected|private|static)\s+[^;{}=]*?\([^;{}]*?\)\s*(?:throws\s+[^;{]+)?\{/g,found=[];let m;
  while(m=re.exec(mask)){const open=re.lastIndex-1,header=mask.slice(m.index,open);if(/\b(record|class|interface)\b/.test(header))continue;
   let depth=1,p=open+1;for(;p<mask.length&&depth;p++){if(mask[p]==="{")depth++;if(mask[p]==="}")depth--;}
   ok(depth===0,"balanced complete definition");const names=[...header.matchAll(/(\w+)\s*\(/g)],name=names.at(-1)?.[1];if(!name)continue;
   found.push({name,start:m.index,end:p,text:s.slice(m.index,p)});re.lastIndex=p;
  }return found;
 }
 const allowed={transit:new Set(["walkIntoVehicle","observeRailBoarding"]),world:new Set(["RenderedModernWorldSmoke","plan","armNextStep","fail","report"]),watchdog:new Set(["finish","timedOut"])};
 const protectedCounts={};for(const role of ["transit","world","watchdog"]){
  const original=methods(I["base_"+role]),current=I[role];let exact=0;
  for(const m of original){if(current.includes(m.text)){ok(true,"complete original definition exact "+role+"/"+m.name);exact++;}
   else ok(allowed[role].has(m.name),"only explicitly changed definition "+role+"/"+m.name);}
  protectedCounts[role]={extracted:original.length,exact};
 }
 const sourceContains=(k,literal,label)=>ok(I[k].includes(literal),label||("source clause "+literal.slice(0,70)));
 sourceContains("transit","boolean controllerEvaluated=leg.vehicle!=0;\n        boolean controllerLocal=controllerEvaluated&&VehicleRidingMovement.isRiding(controllerRequested=leg.vehicle);","same lazy two field reads and one native call");
 const nativeCount=s=>(s.match(/VehicleRidingMovement\.isRiding\(/g)||[]).length;
 ok(nativeCount(I.transit)===nativeCount(I.base_transit),"whole original local isRiding call-site count");
 sourceContains("transit",'if(rail)observeRailController(ride,leg,"local_check",controllerEvaluated,controllerRequested,controllerLocal);\n        if(controllerLocal){',"normal result capture before unchanged branch");
 sourceContains("transit",'observeRailGuide(ride,leg,null,"invalidate_no_current_eligible_door",null,null,null);\n                observeRailController(ride,leg,"selected_null_before_clear",controllerEvaluated,controllerRequested,controllerLocal);\n                invalidateRailPath',"selected null capture after original guide before clear");
 sourceContains("transit","leg.railObserver.read(player,controllerRequested=leg.vehicle),railServerPosture(player,!trigger.isEmpty()),reason,trigger,\n                    controllerRequested,controllerScope","original server argument evaluation and read-before-posture");
 ok((I.transit.match(/leg\.railObserver\.read\(/g)||[]).length===1,"sole original posture native read");
 sourceContains("transit",'sample.put("client_vehicle_ids",MinecraftClientData.getInstance().vehicles.stream().limit(64).map(v->Long.toString(v.getId())).toList());\n            if(controllerObserved!=null)observeRailControllerReading(ride,leg,sample,controllerObserved);',"bridge after every original sample field");
 sourceContains("transit",'if(!observed.triggerClient().isEmpty())sample.put("trigger_client",observed.triggerClient());\n                controllerObserved=observed;',"normal private result only after original server fields");
 sourceContains("transit","long requestedVehicle,RailBoardingControllerObservation.Scope controllerScope){}","private result carries primitive request and opaque scope");
 sourceContains("helper","String journey,UUID ticket,int leg,long requested,","posture signature matches existing consumption inputs");
 sourceContains("transit","ride.name,ride.ticket,ride.legs.indexOf(leg)+1,observed.requestedVehicle(),reading.serverTick(),reading.nativeMillis(),reading.observedAtNanos(),reading.ridingVehicle()","posture call exact arguments");
 sourceContains("native_timetable",'String riding=requestedVehicle!=0&&simulator.isRiding(player.getUUID(),requestedVehicle)?Long.toString(requestedVehicle):"";',"requested zero source-proven not queried");
 for(const needle of [
  '!Boolean.getBoolean("huntersgates.railBoardingControllerObservation")','!Boolean.getBoolean("huntersgates.modernSmoke")',
  'MAX_CONTEXTS=4,MAX_ROWS=6,MAX_CAPTURE=131072','MAX_BYTES=65536,MAX_LINE=512,TEXT_LIMIT=48,MODEL_LIMIT=128',
  'FRAGMENT_UNITS=256,MAX_FRAGMENTS=32','if(context.points>MAX_CAPTURE)','if(contexts.size()==MAX_CONTEXTS)',
  'scope.owner!=owner||scope.stepContext!=stepContext||scope.step!=step',
  'if(ticket==null||!scope.journey.equals(journey)||!scope.ticket.equals(ticket.toString())||scope.leg!=leg)',
  'Thread.currentThread().getId()!=clientThread','List.copyOf(parts)',
  'throw new IllegalArgumentException("Non-scalar observation value")',
  'observation.stepContext=null;observation.contexts.clear();',
  'observation.publication.close(observation.owner)',
  'out.put("native_query_evaluated",requested!=0);',
  'out.put("native_query_result",requested==0?null:ridingVehicle.equals(expected));',
  'parentBytes>MAX_BYTES||maxLine+66>MAX_LINE','refusal.put("serialization_refused",true)',
  'json.getBytes(StandardCharsets.UTF_8).length+12L*lines+64>1536||maxLine+80>MAX_LINE',
  'rows.add(List.of(Long.toString(row.id),row.fragments))',
  'Character.isHighSurrogate(json.charAt(end-1))','Character.isLowSurrogate(json.charAt(end))',
  'Double.isNaN(value)?"nonfinite:NaN":value>0?"nonfinite:+Infinity":"nonfinite:-Infinity"'
 ])sourceContains("helper",needle);
 ok(!/net\.minecraft|CompletableFuture|java\.lang\.Thread\s|Throwable\s+\w+\s*;/.test(I.helper),"helper has no native/future/thread/Throwable retained declaration");
 for(const needle of [
  'private final AtomicReference<RailControllerPublication> railControllerObservation',
  'state.phase()!=Phase.ACTIVE','version<=this.version',
  'json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+2L*lines+64<=65536',
  'maxLine+66<=512','closeCharterObservation();\n        closeRailControllerObservation();',
  'failed.add("rail_boarding_controller_observation",JsonParser.parseString(controllerJson));'
 ])sourceContains("watchdog",needle);
 const oldSlot=I.base_watchdog.slice(I.base_watchdog.indexOf("    static final class FrozenObservation"),I.base_watchdog.indexOf("    private void monitor()"));
 ok(I.watchdog.includes(oldSlot),"complete original charter slot and accessors exact",{bytes:G.utf8(oldSlot).length});
 for(const needle of [
  'RailBoardingControllerObservation.create(watchdog,!FERRY_ONLY&&orderProbe==null)',
  'transitJourneys.railControllerObservation(railControllerObservation)',
  'RailBoardingControllerObservation.step(railControllerObservation,stepToken)',
  'RailBoardingControllerObservation.appendFrozen(evidence,watchdog)'
 ])sourceContains("world",needle);
 ok((I.world.match(/RailBoardingControllerObservation\.close\(railControllerObservation\)/g)||[]).length===2,"only existing success/failure close bridges");
 const forwards=JSON.parse(I.root_forward_derivation).derivations.find(x=>x.base.git_blob===ids.base_build.git_blob);
 ok(!!forwards,"root diagnostic forwarding derivation");
 ok(I.base_build.slice(0,forwards.utf16_offset)+forwards.inserted+I.base_build.slice(forwards.utf16_offset)===I.root_build,"root diagnostic full forward");
 ok(I.root_build.slice(0,forwards.utf16_offset)+I.root_build.slice(forwards.utf16_offset+forwards.inserted.length)===I.base_build,"root diagnostic full inverse");
 sourceContains("root_build","systemProperty 'huntersgates.railBoardingControllerObservation', providers.gradleProperty('railBoardingControllerObservation').getOrElse('false')","exact default false JVM forward");
 const at=I.root_build.indexOf("systemProperty 'huntersgates.railBoardingControllerObservation'");
 ok(I.root_build.lastIndexOf("modernClientSmoke {",at)>I.root_build.lastIndexOf("modernTerrainCalibration {",at),"forward inside actual modernClientSmoke run configuration");
 sourceContains("root_wrapper","-PrailBoardingControllerObservation=true","explicit diagnostic opt-in");
 const runProjection=eval("("+I.projection_script+")");const projected=runProjection(I.helper,G);
 ok(JSON.stringify(projected,null,2)+"\n"===I.projection,"complete seven-case projection exact static replay");
 const fit=projected.cases.find(x=>x.name==="full_24_role_ascii");
 ok(fit.rows===24&&fit.allowed&&fit.actual_parent_added_bytes===62289&&fit.actual_parent_max_line_utf16===300,"all24 role ASCII parent round trip");
 const line=projected.cases.find(x=>x.name==="single_row_line_refusal");
 ok(!line.allowed&&line.bound.bytes<65536&&line.bound.line>512,"independent escaped line-only refusal");
 ok(projected.cases.find(x=>x.name==="single_row_surrogate_and_nonfinite").all_decoded_fields_preserved,"surrogate/nonfinite lossless passing case");
 ok(projected.posture.copies===44&&projected.posture.actual_all_copy_added_bytes===37224,"all44 original retained posture appearances");
 ok(projected.combined_new_component_and_posture_upper_bytes===133120,"separate combined addition bound");
 const map=JSON.parse(I.source_map);ok(map.changes.length===4&&map.source_counts.replace===3&&map.source_counts.add===1&&map.source_counts.delete===0,"final source map exact scope");
 for(const change of map.changes){const role=roles[change.path.split("/").pop()];ok(change.candidate.git_blob===ids[role].git_blob,"map source identity "+role);}
 return {schema:"phase6.rail-controller-author-static-proof.v1",status:"PASS",scope:"Pure text/hash/reversible-source/serialization-model checks only; no Java compilation, native application, hosted execution, original acquisition, ref or tree action.",
   source_parent:"f205fd1c8b3f6332983616c77af81b6957345a85",inputs:ids,span_count:spanCount,unified_hunk_count:hunks,protected_definition_counts:protectedCounts,
   checks_passed:checks.length,check_groups:["18 complete authenticated inputs","24-span whole forward/reverse","20-hunk whole forward/reverse","115 complete unchanged extracted definitions","original lazy evaluation and server argument/order","scalar lifecycle/default-off/finite retention","seven-case complete parent serialization replay","44 original retained posture appearances","root default-false JVM forwarding"],ordered_check_labels_sha256:G.identity(checks.map(x=>x.label).join("\n")+"\n").sha256,source_frozen:true};
}
