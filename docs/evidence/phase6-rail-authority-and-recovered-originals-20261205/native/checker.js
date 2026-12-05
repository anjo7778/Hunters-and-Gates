function checkRailNative(input,manifest){
 const H=new Function("return (\n"+input.hash_utility+"\n)")();
 let checks=0;const findings=[];function check(ok,label){checks++;if(!ok)throw Error(label);}
 function eq(a,b,label){check(a===b,label);}
 function identity(raw,wanted,label){const got=H.identity(raw);for(const k of["git_blob","size_bytes","sha256"])eq(got[k],wanted[k],label+"/"+k);return got;}
 function javaMask(source){
 let out="",mode="code";for(let i=0;i<source.length;i++){const c=source[i],n=source[i+1];
  if(mode==="line"){if(c==="\n"){out+="\n";mode="code";}else out+=" ";continue;}
  if(mode==="block"){if(c==="*"&&n==="/"){out+="  ";i++;mode="code";}else out+=c==="\n"?"\n":" ";continue;}
  if(mode==="string"||mode==="char"){if(c==="\\"){out+="  ";i++;continue;}if(c===(mode==="string"?'"':"'"))mode="code";out+=c==="\n"?"\n":" ";continue;}
  if(c==="/"&&n==="/"){out+="  ";i++;mode="line";continue;}if(c==="/"&&n==="*"){out+="  ";i++;mode="block";continue;}
  if(c==='"'||c==="'"){out+=" ";mode=c==='"'?"string":"char";continue;}out+=c;
 }return out;
}
function declarations(source){
 const mask=javaMask(source),out=[];
 const re=/\b(public|private|protected)\s+(?:(?:static|final|synchronized|abstract)\s+)*[\w<>?,.\[\]\s]+?\s+([\w$]+)\s*\([^{};]*\)\s*\{/g;
 let m;while((m=re.exec(mask))){const open=m.index+m[0].lastIndexOf("{");let depth=1,j=open+1;for(;j<mask.length&&depth;j++){if(mask[j]==="{")depth++;if(mask[j]==="}")depth--;}if(depth)throw Error("unbalanced declaration");
 const signature=source.slice(m.index,open).replace(/\s+/g," ").trim();out.push({name:m[2],signature,start:m.index,end:j,body:source.slice(m.index,j)});re.lastIndex=j;}
 return out;
}
function nativeBlock(text,prefix){
 const start=text.indexOf(prefix);if(start<0)throw Error("native block absent "+prefix);
 const firstEnd=text.indexOf("\n",start);const tail=text.slice(firstEnd+1),m=/^[^\s].*code_sha256=/m.exec(tail);return{start,end:m?firstEnd+1+m.index:text.length,text:text.slice(start,m?firstEnd+1+m.index:text.length).replace(/\n+$/,"\n")};
}

function applyUnified(base, patch, path, reverse) {
  const ls=patch.match(/[^\n]*\n|[^\n]+$/g)||[];
  const header="diff --git a/"+path+" b/"+path+"\n";
  const start=ls.indexOf(header); if(start<0)throw new Error("missing patch path "+path);
  let end=ls.findIndex((l,i)=>i>start&&l.startsWith("diff --git "));if(end<0)end=ls.length;
  const src=base.match(/[^\n]*\n|[^\n]+$/g)||[],out=[];let cursor=0,hunks=0;
  for(let i=start+1;i<end;i++){
    const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(ls[i]);if(!m)continue;
    hunks++;
    const oldStart=Number(m[1]),oldN=m[2]===undefined?1:Number(m[2]),newStart=Number(m[3]),newN=m[4]===undefined?1:Number(m[4]);
    const pos=reverse?(newN===0?newStart:newStart-1):(oldN===0?oldStart:oldStart-1);
    if(pos<cursor)throw new Error("overlap "+path);out.push(...src.slice(cursor,pos));cursor=pos;
    let a=0,b=0;const rows=[];
    while(a<oldN||b<newN){
      i++;if(i>=end)throw new Error("short hunk "+path);
      const op=ls[i][0];if(![" ","+","-"].includes(op))throw new Error("hunk row "+path+":"+i);
      let value=ls[i].slice(1);
      if(ls[i+1]&&ls[i+1].startsWith("\\ No newline at end of file")){if(!value.endsWith("\n"))throw new Error("no newline marker");value=value.slice(0,-1);i++;}
      rows.push([op,value]);if(op!="+")a++;if(op!="-")b++;
    }
    if(a!==oldN||b!==newN)throw new Error("counts "+path);
    for(const [originalOp,value] of rows){const op=reverse?(originalOp==="+"?"-":originalOp==="-"?"+":" "):originalOp;
      if(op!=="+"){if(src[cursor]!==value)throw new Error("context mismatch "+path+":"+cursor);cursor++;}
      if(op!=="-")out.push(value);
    }
  }
  out.push(...src.slice(cursor));return {text:out.join(""),hunks};
}
 for(const record of manifest.inputs)identity(input[record.key],record,"complete input "+record.key);
 const map=JSON.parse(input.source_map),derivation=JSON.parse(input.derivation),binding=JSON.parse(input.source_binding);
 eq(map.ready,false,"preparation only");eq(map.files.length,6,"six files");
 const sourceKeys=["new_guard","new_mutation","new_plugin","new_config","new_helper","new_protocol"];
 const byBlob=new Map(Object.entries(input).map(([k,v])=>[H.identity(v).git_blob,v]));
 let spans=0,hunks=0;
 function indexed(source,record,reverse){
  const lines=source.match(/[^\n]*\n|[^\n]+$/g)||[];let cursor=0;const out=[];
  for(const span of record.spans){
   const at=reverse?span.after_line_index:span.before_line_index,old=reverse?span.after:span.before,next=reverse?span.before:span.after;
   const oldLines=old.match(/[^\n]*\n|[^\n]+$/g)||[];check(at>=cursor,"indexed order");
   eq(lines.slice(at,at+oldLines.length).join(""),old,"indexed full source span");
   out.push(lines.slice(cursor,at).join(""),next);cursor=at+oldLines.length;
  }out.push(lines.slice(cursor).join(""));return out.join("");
 }
 for(let i=0;i<map.files.length;i++){
  const file=map.files[i],after=input[sourceKeys[i]],before=file.before_git_blob?byBlob.get(file.before_git_blob):"";
  identity(after,file,file.path);check(typeof before==="string","complete baseline");
  const d=derivation.files.find(x=>x.path===file.path);check(!!d,"derivation path");
  identity(before,d.before,"before "+file.path);identity(after,d.after,"after "+file.path);
  eq(indexed(before,d,false),after,"full indexed forward "+file.path);
  eq(indexed(after,d,true),before,"full indexed reverse "+file.path);
  const forward=applyUnified(before,input.patch,file.path,false),reverse=applyUnified(after,input.patch,file.path,true);
  eq(forward.text,after,"full unified forward "+file.path);eq(reverse.text,before,"full unified reverse "+file.path);
  eq(forward.hunks,d.unified_hunks,"full hunk count");spans+=d.spans.length;hunks+=forward.hunks;
 }
 eq(spans,28,"all indexed spans");eq(hunks,25,"all unified hunks");
 const changed=new Set(["select","endNative","beginStart","startCanMount","startBoxContains","endStart","nativeClear","beginRejection","openAdmission","endAdmission","end","append","currentSnapshot","finishAndSnapshot"]);
 const originals=declarations(input.base_protocol),finals=declarations(input.new_protocol);let protectedCount=0;
 for(const original of originals){
  const match=finals.filter(x=>x.signature===original.signature);eq(match.length,1,"original signature preserved "+original.signature);
  if(!changed.has(original.name)){eq(match[0].body,original.body,"complete protected declaration "+original.signature);protectedCount++;}
 }
 const pluginChanged=new Set(["onLoad","shouldApplyMixin"]);
 for(const original of declarations(input.base_plugin))if(!pluginChanged.has(original.name)){
  const match=declarations(input.new_plugin).find(x=>x.signature===original.signature);
  check(!!match,"plugin original signature");eq(match.body,original.body,"protected plugin "+original.name);protectedCount++;
 }
 function one(key,name){const rows=declarations(input[key]).filter(x=>x.name===name);eq(rows.length,1,"unique declaration "+key+"/"+name);return rows[0].body;}
 const parent=input.new_protocol,helper=input.new_helper,guard=input.new_guard,mutation=input.new_mutation;
 eq((guard.match(/original\.call\(/g)||[]).length,2,"two original guard operation forwards");
 eq((mutation.match(/original\.call\(/g)||[]).length,2,"two original authority method forwards");
 check(guard.includes('@Mixin(targets="com.huntersandgates.transport.service.MtrTicketGuard",remap=false)'),"fully dotted exact guard target");
 check(!guard.includes("transport/service/MtrTicketGuard"),"no mixed target spelling");
 check(guard.includes('ordinal=1)')&&guard.includes('target="Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;"'),"exact original simulator Optional ordinal");
 check(guard.includes('target="Lorg/mtr/core/data/VehicleRidingEntity;isOnVehicle()Z"'),"unique original on-vehicle descriptor");
 for(const name of["huntersgates$simulator","huntersgates$onVehicle"]){
  const body=one("new_guard",name);eq((body.match(/original\.call\(/g)||[]).length,1,"once guard "+name);
  check(body.indexOf("original.call(")<body.indexOf("try{RailPassenger"),"original before observer catch "+name);
 }
 for(const [name,args,begin]of[["huntersgates$ride","player,vehicle","beginRide(this,player,vehicle)"],["huntersgates$stopRiding","player","beginStopRiding(this,player)"]]){
  const body=one("new_mutation",name);eq((body.match(/original\.call\(/g)||[]).length,1,"once mutation "+name);
  check(body.includes("original.call("+args+")")&&body.includes(begin),"actual original mutation args "+name);
  check(body.includes("finally{")&&body.includes("endMutation(capture,returned)")&&body.includes("cancelIfPending(capture)"),"mutation finally "+name);
 }
 check(mutation.includes('method="ride(Ljava/util/UUID;J)V",require=1,allow=1'),"ride descriptor count");
 check(mutation.includes('method="stopRiding(Ljava/util/UUID;)V",require=1,allow=1'),"remove descriptor count");
 const mutationBody=one("new_helper","beginMutation");
 check(mutationBody.includes("!context.player.equals(player.toString())"),"armed UUID equality");
 check(mutationBody.includes("simulatorAmbiguous||simulator==null||simulator!=receiver"),"same existing native receiver");
 check(!mutationBody.includes("context.vehicle!=vehicle"),"all actual assignment arguments retained");
 check(one("new_helper","beginStopRiding").includes('beginMutation(receiver,player,"stopRiding",null)'),"remove has no invented vehicle argument");
 check(mutationBody.includes('vehicle==null?player.toString():player+"|"+vehicle'),"operation-specific actual argument text");
 for(const name of["cancelIfPending","unavailable"]){const body=one("new_helper",name);check(body.includes("try{")&&body.includes("catch(Throwable ignored)"),"no-throw external cleanup "+name);}
 check(!/net\.minecraft|org\.mtr|CompletableFuture|\.getNow\(|\.thenApply\(|\.thenAccept\(|\.submit\(|\.execute\(/.test(helper),"pure helper no native/future/world work");
 check(!helper.includes("RailPassengerProtocolObservation."),"no child-to-parent callback or inverted lock");
 check(helper.includes("private static Object simulator;"),"one opaque current native reference");
 check(one("new_helper","current").includes("context==currentContext&&session==currentSession"),"current context and session gate");
 check(one("new_helper","admissionSimulator").includes('simulator=null;simulatorAdmission=0;simulatorAmbiguous=true;'),"different receiver disables binding");
 check(one("new_helper","select").includes("abandonPending();simulator=null;simulatorAmbiguous=false;"),"selection releases old binding/captures");
 check(one("new_helper","clearSelection").includes("simulator=null;simulatorAmbiguous=false;"),"invalid selection releases binding");
 check(one("new_helper","finishAndSnapshot").includes("closed=true;simulator=null;"),"close before terminal copy");
 check(one("new_helper","finishAndSnapshot").includes("finally{abandonPending();currentContext=0;currentSession=0;CONTEXTS.clear();}"),"terminal reference cleanup even copy failure");
 check(one("new_helper","complete").includes("if(!live(token)||context==null)"),"late completion cannot reopen context");
 check(one("new_helper","complete").includes('token.kind>=9?"observed_write"'),"clear write not claimed as move return");
 check(one("new_helper","retain").includes('token.completion.equals("normal")'),"first attached requires original normal completion");
 check(one("new_helper","row").includes("return Map.copyOf(row)"),"frozen record maps");
 check(one("new_helper","snapshot").includes("List.copyOf(encodedRecords)")&&one("new_helper","recordText").includes("disableHtmlEscaping()"),"immutable compact scalar records");
 check(one("new_helper","recordText").includes("for(String key:RECORD_COMMON)values.add(row.get(key))"),"explicit missing columns stay null");
 check(helper.includes('"completion_unobserved"')&&helper.includes('"unobserved"'),"unobserved distinct from false");
 check(parent.includes("journey,next.leg,next.selectedVehicle,next.selectedCar,model)"),"original already-held labels reach child truncation");
 const start=one("new_protocol","beginStart");
 check(start.indexOf("capture=new Start(previous)")<start.indexOf("Context scope=client(vehicle,false)"),"nested start mask precedes scope test");
 check(start.includes("scope!=active")&&start.includes("scope.session!=session"),"selected start exact current context");
 check(start.includes("capture.boundaryFrame=true"),"empty mask remains distinct at capture refusal");
 check(one("new_protocol","openAdmission").includes("ADMISSION.set(capture)")&&one("new_protocol","openAdmission").includes("if(BOUNDARY_ENABLED&&call!=null)"),"nested null admission mask not inherited");
 for(const name of["endNative","endAdmission","end"])check(one("new_protocol",name).includes("finally{cancelBoundary(call);}"),"generic capture cleanup "+name);
 check(one("new_protocol","endStart").includes("else if(capture.previous==null)START.remove();else START.set(capture.previous)"),"start finally restores parent scope");
 check(one("new_protocol","endAdmission").includes("else if(capture.previous==null)ADMISSION.remove();else ADMISSION.set(capture.previous)"),"admission finally restores parent scope");
 check(parent.includes('String kind=!(FERRY_ENABLED||BOUNDARY_ENABLED)?'),"old generic clear profile preserved; only opt-in distinguishes sites");
 for(const [name,site]of[["huntersgates$gangwayClear",0],["huntersgates$emptyClampClear",1]])
  check(one("native_mixin",name).includes("nativeClear("+site+",vehicle"),"unchanged actual clear site "+site);
 check(input.native_mixin.includes("opcode=Opcodes.PUTSTATIC,ordinal=0,shift=At.Shift.AFTER")&&input.native_mixin.includes("opcode=Opcodes.PUTSTATIC,ordinal=1,shift=At.Shift.AFTER"),"after original zero-write ordinals exact");
 check(parent.includes("OUTPUT_BYTES=128*1024")&&helper.includes("OUTPUT_BYTES=32768"),"both original and new byte caps");
 check(one("new_helper","bounded").includes('Map.of("native_rail_protocol_observation",Map.of("rail_admission_boundaries",out))'),"actual nesting measured");
 check(helper.includes("CONTEXT_LIMIT=2,ROLE_LIMIT=24,ACTIVE_PER_KIND=2")&&helper.includes('out.put("active_kind_limit",9)'),"bounded roles and owned pending state");
 check(input.new_plugin.includes('boundary=!ferry&&Boolean.getBoolean("huntersgates.railAdmissionBoundaryObservation")'),"Ferry excludes new mixins");
 check(input.new_plugin.includes('if(mixin.equals(PREFIX+"RailAdmissionBoundaryObservationMixin")||mixin.equals(PREFIX+"RailSimulatorRideObservationMixin"))return boundary;'),"only new two plugin targets gated");
 const oldConfig=JSON.parse(input.base_config),config=JSON.parse(input.new_config);
 eq(JSON.stringify(config.client),JSON.stringify(oldConfig.client),"original client targets exact");
 eq(JSON.stringify(config.mixins.slice(0,-2)),JSON.stringify(oldConfig.mixins),"original common targets exact");
 eq(config.plugin,oldConfig.plugin,"same installed plugin registration");
 for(const value of["int require() default -1;","int allow() default -1;"])check(input.wrap_method_primary.includes(value),"primary WrapMethod field "+value);
 const allow=nativeBlock(input.native_disassembly,"com/huntersandgates/transport/service/MtrTicketGuard.allowPacket(").text;
 eq((allow.match(/java\/util\/Optional\.orElse:/g)||[]).length,8,"retained eight original Optional sites");
 eq((allow.match(/VehicleRidingEntity\.isOnVehicle:\(\)Z/g)||[]).length,1,"one on-vehicle site");
 check(allow.includes("  76 invokevirtual")&&allow.includes(" 286 invokevirtual"),"retained native operand offsets");
 for(const [prefix,code]of[["org/mtr/core/simulation/Simulator.ride(","a062864f80551b2c279f67ce2a9acb9d72917070deffe0766468ccac79007bd2"],["org/mtr/core/simulation/Simulator.stopRiding(","2f4b6158426915bf0e50dcc9bdaef66ace4f66f3bb1063f417640e45899a961e"]])
  check(nativeBlock(input.native_disassembly,prefix).text.includes(code),"full retained mutation body "+prefix);
 const update=nativeBlock(input.native_disassembly,"org/mtr/core/data/Vehicle.lambda$updateRidingEntities$1(").text;
 check(update.includes("Simulator.ride:(Ljava/util/UUID;J)V")&&update.includes("Simulator.stopRiding:(Ljava/util/UUID;)V"),"actual put/remove branch callsites");
 for(const span of binding.spans){eq(input[span.input].slice(span.start_utf16,span.end_utf16),span.text,"complete literal "+span.label);identity(span.text,span,"literal "+span.label);}
 const directories=[...JSON.parse(input.client_directory),...JSON.parse(input.mixin_directory),...JSON.parse(input.resource_directory),...JSON.parse(input.transport_directory)];
 for(const file of map.files){
  const entry=directories.find(x=>x.path===file.path);
  if(file.before_git_blob){check(!!entry,"actual base path");eq(entry.sha,file.before_git_blob,"actual unchanged baseline tuple "+file.path);}
  else check(!entry,"new path absent in saved actual narrow directory "+file.path);
 }
 const preservedPaths=[
  ["native_mixin","addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailNativeProtocolObservationMixin.java"],
  ["admission_mixin","addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailTicketAdmissionObservationMixin.java"],
  ["guard","addon/src/main/java/com/huntersandgates/transport/service/MtrTicketGuard.java"]];
 for(const[key,path]of preservedPaths){const entry=directories.find(x=>x.path===path);check(!!entry,"preserved actual source path "+path);eq(entry.sha,H.identity(input[key]).git_blob,"preserved actual source tuple "+key);}
 const rootBuild=JSON.parse(input.root_build_derivation);eq(rootBuild.inserted_bytes,452,"root shared default-off forwarding bytes");eq(rootBuild.derivations[0].base.git_blob,H.identity(input.base_build).git_blob,"root shared f205 build base");
 const projection=new Function("return ("+input.projection_script+")")()(H,input.new_helper,input.old_ferry_protocol).proof;
 eq(JSON.stringify(projection),JSON.stringify(JSON.parse(input.projection_proof)),"whole reproducible serialization projection");
 return{schema:1,kind:"native_rail_boundary_static_source_preservation",checks,spans,hunks,protected_complete_declarations:protectedCount,literal_spans:binding.spans.length,input_bodies:manifest.inputs.length,
  source_map:H.identity(input.source_map),source_inputs:sourceKeys.map(k=>({key:k,...H.identity(input[k])})),projection_checks:projection.checks,
  result:"PASS",limits:"Static complete-source and serialization checks only; no Java compilation, installed Mixin application, native call, packet, replay, original endpoint or accepted runtime result. Root-approved native put/remove observation is separate from any behavior correction."};
}