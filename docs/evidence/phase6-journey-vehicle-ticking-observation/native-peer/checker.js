// Independent pure-text/hash/source checker. No Java, Mixin, native, original endpoint, decoder or accepted-log execution.
// I is the immutable raw-input bundle named by the final source manifest and peer binding; H is the preserved hash utility 28038afa3843be48e4a18ebed257a9790242d5a4.
(function checkJourneyVehiclePeer(H,I){
function javaMethods(text){
 const results=[];const re=/^[ \t]*(?:(?:public|private|protected|static|final|synchronized|abstract|default)\s+)*(?:[A-Za-z_$][\w$]*(?:\s*<[^;{}\n]+>)?(?:\[\])?\s+)?([A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*(?:throws\s+[^{}]+)?\{/gm;
 let m;while((m=re.exec(text))){const name=m[1];if(/\brecord\s/.test(m[0]))continue;if(["if","for","while","switch","catch","try","new","synchronized"].includes(name))continue;const open=re.lastIndex-1;let depth=1,quote=null,block=false,line=false,escape=false,i=open+1;
 for(;i<text.length&&depth;i++){const c=text[i],n=text[i+1];if(line){if(c==="\n")line=false;continue;}if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}if(quote){if(escape){escape=false;continue;}if(c==="\\"){escape=true;continue;}if(c===quote)quote=null;continue;}if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}if(c==='"'||c==="'"){quote=c;continue;}if(c==="{")depth++;if(c==="}")depth--;}
 if(depth)throw Error("unclosed "+name);results.push({name,start:m.index,end:i,text:text.slice(m.index,i)});
 }
 return results;
}
const check=(function independentJourneyVehiclePeer(H,I,javaMethods){
"use strict";
let assertions=0;const groups={},identities=[],protectedDefinitions=[],handlers=[];
function check(group,label,value){assertions++;groups[group]=(groups[group]||0)+1;if(!value)throw Error(group+": "+label);}
function count(text,needle){return text.split(needle).length-1;}
function identity(label,raw,expected){const got=H.identity(raw);check("identities",label,JSON.stringify(got)===JSON.stringify(expected));identities.push({label,...got});}
function roundtrip(label,B,C,edits){
 let s=B;for(let i=0;i<edits.length;i++){const e=edits[i];check("indexed",label+" forward "+i,s.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);s=s.slice(0,e.index_utf16)+e.after+s.slice(e.index_utf16+e.before.length);}
 check("indexed",label+" complete forward",s===C);
 for(let i=edits.length-1;i>=0;i--){const e=edits[i];check("indexed",label+" reverse "+i,s.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);s=s.slice(0,e.index_utf16)+e.before+s.slice(e.index_utf16+e.after.length);}
 check("indexed",label+" complete reverse",s===B);
}
check("scope","fixed parent",I.D.base_commit==="286959d27d47b25adcb912190cd5af2ab163de9c"&&I.M.base_commit===I.D.base_commit);
check("scope","seven final files",I.D.files.length===7&&I.M.files.length===7&&I.map.length===7);
check("scope","eleven full spans",I.D.files.reduce((n,f)=>n+f.edits.length,0)===11);
for(let i=0;i<I.D.files.length;i++){
 const f=I.D.files[i],m=I.M.files[i],row=I.map[i],C=I.C[f.key],B=I.B[f.key];
 check("scope","client test path "+f.key,f.path.startsWith("addon/src/clientTest/"));
 check("scope","map "+f.key,row.path===f.path&&row.mode==="100644"&&row.type==="blob"&&row.sha===f.candidate.git_blob);
 check("scope","manifest "+f.key,m.path===f.path&&JSON.stringify(m.baseline)===JSON.stringify(f.baseline)&&JSON.stringify(m.candidate)===JSON.stringify(f.candidate));
 identity(f.key+" candidate",C,f.candidate);
 const parent=f.path.slice(0,f.path.lastIndexOf("/")),actual=I.dirs[parent].filter(r=>r.path===f.path);
 if(f.baseline){identity(f.key+" baseline",B,f.baseline);check("actual_baseline","same original source leaf "+f.key,actual.length===1&&actual[0].sha===f.baseline.git_blob&&actual[0].size===f.baseline.size_bytes&&actual[0].type==="file");}
 else check("actual_baseline","new source absent "+f.key,B===""&&actual.length===0);
 roundtrip(f.key,B,C,f.edits);
}
const parts=I.patch.split(/(?=^diff --git )/m).filter(Boolean);let hunkCount=0;
check("unified","seven complete sections",parts.length===7);
for(let fidx=0;fidx<parts.length;fidx++){
 const f=I.D.files[fidx],ls=parts[fidx].split("\n");
 check("unified","exact path "+f.key,ls[0]==="diff --git a/"+f.path+" b/"+f.path);
 const parsed=[];for(let i=0;i<ls.length;i++){
  if(!ls[i].startsWith("@@"))continue;
  const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(ls[i]);
  check("unified","hunk syntax "+f.key,!!m);
  const oldStart=+m[1],oldCount=m[2]===undefined?1:+m[2],newStart=+m[3],newCount=m[4]===undefined?1:+m[4],body=[];
  for(i++;i<ls.length&&!ls[i].startsWith("@@");i++){
   if(i===ls.length-1&&ls[i]==="")break;
   check("unified","legal line "+f.key,/^[ +\-]/.test(ls[i]));
   body.push(ls[i]);
  }
  i--;parsed.push({oldStart,oldCount,newStart,newCount,body});
 }
 hunkCount+=parsed.length;
 for(const reverse of [false,true]){
  const source=reverse?I.C[f.key]:I.B[f.key],expected=reverse?I.B[f.key]:I.C[f.key];
  const original=source===""?[]:source.split("\n");
  if(source!=="")check("unified","source terminal LF "+f.key,original.pop()==="");
  let cursor=0;const out=[];
  for(const h of parsed){
   const start=reverse?h.newStart:h.oldStart,at=start===0?0:start-1;
   check("unified","ordered "+f.key,at>=cursor&&at<=original.length);out.push(...original.slice(cursor,at));cursor=at;
   let consumed=0,produced=0;
   for(const l of h.body){
    let op=l[0];if(reverse&&op!==" ")op=op==="+"?"-":"+";
    const text=l.slice(1);
    if(op!=="+"){check("unified","exact source line "+f.key,original[cursor]===text);cursor++;consumed++;}
    if(op!=="-"){out.push(text);produced++;}
   }
   check("unified","old/new count "+f.key,consumed===(reverse?h.newCount:h.oldCount)&&produced===(reverse?h.oldCount:h.newCount));
  }
  out.push(...original.slice(cursor));check("unified","whole "+f.key+" "+reverse,(out.length?out.join("\n")+"\n":"")===expected);
 }
}
check("unified","eleven hunks",hunkCount===11);
roundtrip("final owner guard",I.oldHelper,I.C.helper,I.guard.edits);
identity("old helper",I.oldHelper,I.guard.baseline);
identity("new helper delta",I.C.helper,I.guard.candidate);
check("scope","one guard span",I.guard.edits.length===1);
check("scope","shortcircuit no unscoped allocation",I.C.helper.includes("if ((!live(w) || level != w.world) && previous == null) return null;"));
roundtrip("corrected manager method wrapper",I.oldLifecycle,I.C.lifecycleMixin,I.lifeDelta.edits);
check("scope","two lifecycle spans",I.lifeDelta.edits.length===2);
check("scope","no unproven callback descriptor",!I.C.lifecycleMixin.includes("LevelCallback")&&!I.C.lifecycleMixin.includes("WrapOperation"));
const permitted={movement:new Set(["arm","snapshotLocked","close"]),road:new Set(["appendJourney","observe"])};
for(const key of ["movement","road"]){
 const before=javaMethods(I.B[key]),after=javaMethods(I.C[key]);
 check("preserved","same declaration count "+key,before.length===after.length);
 for(let i=0;i<before.length;i++){
  check("preserved","declaration order "+key+"/"+i,before[i].name===after[i].name);
  if(before[i].text===after[i].text)protectedDefinitions.push({key,name:before[i].name,identity:H.identity(before[i].text)});
  else check("preserved","only scoped bridge definition "+key+"/"+before[i].name,permitted[key].has(before[i].name));
 }
}
check("preserved","all existing source reconstructed",protectedDefinitions.length===98);
const oldConfig=JSON.parse(I.B.config),newConfig=JSON.parse(I.C.config);
const three=["JourneyVehicleTickMixin","JourneyVehicleLifecycleMixin","JourneyVehicleRoadLookupMixin"];
check("preserved","only config append",JSON.stringify({...newConfig,mixins:newConfig.mixins.filter(x=>!three.includes(x))})===JSON.stringify(oldConfig));
check("preserved","three additions exactly",three.every(x=>newConfig.mixins.filter(v=>v===x).length===1));
const expectedCalls={
 hg$originalWorldOwner:"time",hg$originalManagerReceiver:"manager",hg$originalSubjectRemoved:"receiver",
 hg$originalDiscardPolicy:"level,entity",hg$originalFrozen:"manager,entity",hg$originalEntityRange:"manager,chunkKey",
 hg$originalNonPassengerMethod:"entity",hg$originalEntityTick:"entity",hg$originalTickingStart:"entity",
 hg$originalTickingEnd:"entity",hg$originalRegisteredLookup:"level,entityId"
};
for(const key of ["serverMixin","lifecycleMixin","lookupMixin"]){
 const methods=javaMethods(I.C[key]).filter(m=>m.name.startsWith("hg$"));
 for(const m of methods){
  check("original_calls","known handler "+m.name,Object.prototype.hasOwnProperty.call(expectedCalls,m.name));
  check("original_calls","exactly one original forwarding "+m.name,count(m.text,"original.call(")===1&&m.text.includes("original.call("+expectedCalls[m.name]+")"));
  check("original_calls","no replacement/catch "+m.name,!/\bcatch\s*\(/.test(m.text)&&!m.text.includes("cancel(")&&!m.text.includes("setReturnValue"));
  if(m.name!=="hg$originalManagerReceiver")check("original_calls","finally cleanup "+m.name,m.text.includes("finally{")&&m.text.includes("returned=true;"));
  if(["hg$originalSubjectRemoved","hg$originalDiscardPolicy","hg$originalFrozen","hg$originalEntityRange","hg$originalRegisteredLookup"].includes(m.name))
   check("original_calls","actual value returned "+m.name,m.text.includes("return value;"));
  handlers.push({file:key,name:m.name,original_arguments:expectedCalls[m.name],identity:H.identity(m.text)});
 }
}
check("original_calls","eleven handlers",handlers.length===11);
const sm=I.C.serverMixin,lm=I.C.lifecycleMixin,um=I.C.lookupMixin,helper=I.C.helper;
check("ABI","three native isRemoved sites required",sm.includes('target="Lnet/minecraft/world/entity/Entity;isRemoved()Z"')&&sm.includes("remap=false,require=3,allow=3"));
check("ABI","five ordinary single-site native wrappers",count(sm,"remap=false,require=1,allow=1")===7);
check("ABI","two immutable argument captures",count(sm,"@Local(argsOnly=true) Entity loopEntity")===2&&!sm.includes("LocalRef"));
check("ABI","four static predicate handlers",count(sm,"private static boolean hg$")===4);
check("ABI","no guessed lambda name",!sm.includes("lambda$"));
check("ABI","manager own erased methods",lm.includes('method="startTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V"')&&lm.includes('method="stopTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V"'));
check("ABI","lookup exact signature/ordinal",um.includes('diagnostics(Lnet/minecraft/server/level/ServerLevel;Ljava/util/UUID;)Ljava/util/Map;')&&um.includes("ordinal=0")&&um.includes("@Local(argsOnly=true) UUID vehicleId"));
for(const [sha,raw]of Object.entries(I.natives))check("primary","native/full-source "+sha,H.blob(raw)===sha);
const level=I.natives["8ea26a88f5885242ee58dd0bfa5c877827b977b0"],manager=I.natives["dfccad50c90b20bdf41183165cb35688b4fff020"],road=I.natives["33be2c873a69e71acb3f0742ea6096b9e16545f8"];
const lambda=level.split("\n").slice(399,426).join("\n"),nonpass=javaMethods(level).find(m=>m.name==="tickNonPassenger").text;
check("primary","native three removals",count(lambda,".isRemoved()")===3);
check("primary","native one range",count(lambda,".inEntityTickingRange(")===1);
check("primary","native one discard/frozen",count(lambda,"this.shouldDiscardEntity(")===1&&count(lambda,".isEntityFrozen(")===1);
check("primary","source captures",level.includes("ProfilerFiller profilerfiller = this.getProfiler();")&&level.includes("TickRateManager tickratemanager = this.tickRateManager();"));
check("primary","manager one original invocation",count(javaMethods(level).find(m=>m.name==="tick").text,"this.entityManager.tick();")===1);
check("primary","entity tick one and increment before cancellable pre",count(nonpass,"p_8648_.tick();")===1&&nonpass.indexOf("++p_8648_.tickCount;")<nonpass.indexOf("fireEntityTickPre")&&nonpass.indexOf("fireEntityTickPre")<nonpass.indexOf("p_8648_.tick();"));
check("primary","manager own bound",manager.includes("class PersistentEntitySectionManager<T extends EntityAccess>"));
const start=javaMethods(manager).find(m=>m.name==="startTicking"),stop=javaMethods(manager).find(m=>m.name==="stopTicking");
check("primary","original start whole callback body",start.text.includes("void startTicking(T ")&&count(start.text,"this.callbacks.onTickingStart(")===1);
check("primary","original stop whole callback body",stop.text.includes("void stopTicking(T ")&&count(stop.text,"this.callbacks.onTickingEnd(")===1);
const diag=javaMethods(road).find(m=>m.name==="diagnostics").text;
check("primary","two lookup sites preserved",count(diag,"level.getEntity(")===2&&diag.indexOf("level.getEntity(vehicle.entityId())")<diag.indexOf("level.getEntity(driver.blockingVehicle())"));
check("actual_baseline","original production road leaf",I.dirs["addon/src/main/java/com/huntersandgates/transport/vehicle"].some(r=>r.path.endsWith("/RoadTrafficServer.java")&&r.sha==="33be2c873a69e71acb3f0742ea6096b9e16545f8"));
let boundSelections=0;
for(const s of I.sourceBinding.selections){
 const raw=I.natives[s.source.git_blob];if(raw===undefined)continue;
 identity("selection original "+s.label,raw,s.source);
 const lines=raw.split("\n"),text=lines.slice(s.first_line-1,s.last_line).join("\n")+"\n",before=lines.slice(0,s.first_line-1).join("\n")+(s.first_line>1?"\n":"");
 check("literal","whole selected lines "+s.label,text===s.text);
 check("literal","selected bytes "+s.label,H.utf8(before).length===s.start_utf8_byte&&s.start_utf8_byte+H.utf8(text).length===s.end_utf8_byte);
 identity("selected span "+s.label,text,s.selection);boundSelections++;
}
check("literal","ten full-original-bound selections",boundSelections===10);
const api={};for(const s of I.primary.sources){identity("pinned API "+s.name,s.content,s.identity);api[s.name]=s.content;}
check("primary","fifteen primary implementations",I.primary.sources.length===15);
for(const tag of I.primary.tags)identity("tag metadata "+tag.url,tag.raw_content,tag.raw_identity);
check("primary","correct fixed API commits",I.primary.sources.every(s=>s.url.includes(s.url.includes("MixinExtras")?"b78912113b5b037dfd27d4b651231fd6895243bb":"5c563d94c8612b8cdaa876dc6c7b47d51cd59b97")));
check("API_semantics","pattern parse uses Java Pattern",api.MemberMatcher.includes("pattern = Pattern.compile(matcher.group(3));")&&api.MemberMatcher.includes(".matcher(args[i]).find()"));
check("API_semantics","pattern unlimited selector",/getMaxMatchCount\(\)\s*\{\s*return Integer.MAX_VALUE;/.test(api.MemberMatcher));
check("API_semantics","selector nonremappable",api.MemberMatcher.includes("This selector is not remappable"));
check("API_semantics","static broadens eligible target kinds",api.TargetSelectors.includes("this.isStatic || !Bytecode.isStatic(target)"));
check("API_semantics","WrapOperation static modifier route",api.WrapOperationInjector.includes("this.checkTargetModifiers(target, false);"));
check("API_semantics","argument-only target signature",api.LocalVariableDiscriminator.includes("if (!argsOnly)")&&api.LocalVariableDiscriminator.includes("Bytecode.getArgsSize(target.arguments)")&&api.LocalVariableDiscriminator.includes("Type argType = target.arguments[arg++];"));
check("API_semantics","implicit local exact cardinality",api.LocalVariableDiscriminator.includes("if (count == 1)")&&api.LocalVariableDiscriminator.includes("throw new InvalidImplicitDiscriminatorException"));
check("API_semantics","aggregate under/over checks",api.InjectionInfo.includes("this.injectedCallbackCount < this.requiredCallbackCount")&&api.InjectionInfo.includes("this.injectedCallbackCount > this.maxCallbackCount"));
check("API_semantics","late operation delegates final checks",api.MixinExtrasLateInjectionInfo.includes("public void latePostInject()")&&api.MixinExtrasLateInjectionInfo.includes("super.postInject();"));
check("API_semantics","WrapMethod primary declaration",H.blob(I.wrapmethod)==="d5231961315150a6ddd6068cb99dea9263328dad"&&I.wrapmethod.includes("int require() default -1;")&&I.wrapmethod.includes("int allow() default -1;"));
for(const [label,needle]of [
 ["thread/watch identity","w != null && w == watched && !w.closed && Thread.currentThread() == w.thread"],
 ["actual body references","(body == s.boarded || body == s.held) && body.level() == w.world"],
 ["manager identity","manager != w.manager || manager == null"],
 ["nested mask and bounded depth","boolean matched = live(w) && level == w.world && depth <= ACTIVE_LIMIT;"],
 ["normal/abrupt separation","if (returned) count.normal++; else count.abrupt++;"],
 ["no false on abrupt","call.value = returned ? value : null;"],
 ["scope capacity","if (s.active.size() >= ACTIVE_LIMIT) { s.refusals++; return null; }"],
 ["subject ref cleanup","void clearReferences() { boarded = null; held = null; }"],
 ["watch ref cleanup","w.player = null; w.world = null; w.thread = null; w.manager = null;"],
 ["never adopts lookup","call.resultSameHeld = lookupResult == s.held;"],
 ["mixed held reference count","if (s.held != body) s.heldReferenceChanges++;"],
 ["one retained subject","Subject subject;"],
 ["first/latest/longest finite","new Call[]{s.first, s.previous, s.latest, s.longest, s.secondLongest}"]
])check("lifecycle",label,helper.includes(needle));
check("lifecycle","no native lookup/predicate/future callback added",!/\.(?:getEntity|isRemoved|isEntityFrozen|inEntityTickingRange|shouldDiscardEntity|getChunk|join|thenApply|whenComplete|addTicket|setPos|teleportTo)\s*\(/.test(helper));
check("lifecycle","reference declaration fields bounded",count(helper,"Entity boarded, held;")===1&&count(helper,"Object manager;")===1&&!/Entity\s+lookupResult\s*;/.test(helper));
check("lifecycle","exact caps constant",helper.includes("ACTIVE_LIMIT = 2, REFERENCE_LIMIT = 3;"));
check("payload","parent whole refusal method unchanged",javaMethods(I.B.movement).find(m=>m.name==="snapshot").text===javaMethods(I.C.movement).find(m=>m.name==="snapshot").text);
check("payload","parent unchanged hard limits",I.C.movement.includes("PAYLOAD_BYTES = 65_536, PAYLOAD_LINES = 2_048;"));
return{schema:1,kind:"independent_static_journey_vehicle_source_api_call_peer_proof",passed:true,assertions,groups,source_parent:I.D.base_commit,source_manifest:H.identity(JSON.stringify(I.M,null,2)+"\n"),source_candidates:I.D.files.map(f=>({path:f.path,...f.candidate})),indexed_spans:11,unified_hunks:hunkCount,protected_declarations:protectedDefinitions.length,original_forwarding_handlers:handlers.length,full_native_selections_verified:boundSelections,primary_release_files_verified:I.primary.sources.length,identities,protectedDefinitions,handlers,limits:["Pure text/hash reconstruction and source/API review; no Java/Mixin/native or decoder-factory execution.","Historical individually matched ServerLevel/manager source, not installed class equivalence.","Announced library version literals reused from preserved source-binding/CI receipt; full original 865326 log was not fetched in this peer.","Projection and runtime byte/line overflow behavior are distinct; actual installed application remains a hosted gate."]};
});
return check(H,I,javaMethods);
})
