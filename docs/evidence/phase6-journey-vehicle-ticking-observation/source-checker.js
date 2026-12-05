(function checkVehicleSources(H,baseline,candidate,derivationText,patch,inputs){
"use strict";
const checks=[];function ok(n,v){if(!v)throw Error(n);checks.push(n);}
const D=JSON.parse(derivationText);
ok("exact source parent",D.base_commit==="286959d27d47b25adcb912190cd5af2ab163de9c");ok("seven files",D.files.length===7);
ok("eleven indexed spans",D.files.reduce((n,f)=>n+f.edits.length,0)===11);
const known={movement:"98e4ffb586fa52cd987bf8ef0c918957eeec6984",road:"53eb8e1421d3dca9e3e43497d2fc31f6c650c41b",config:"82e0a5fe82d6b9d38091b5b1d04aefb65fe6548e"};
for(const f of D.files){
 ok("clientTest only "+f.key,f.path.startsWith("addon/src/clientTest/"));
 const B=baseline[f.key],C=candidate[f.key];
 ok("candidate full identity "+f.key,JSON.stringify(H.identity(C))===JSON.stringify(f.candidate));
 if(f.baseline){ok("baseline full identity "+f.key,JSON.stringify(H.identity(B))===JSON.stringify(f.baseline));ok("fixed baseline "+f.key,f.baseline.git_blob===known[f.key]);}
 else ok("new file empty baseline "+f.key,B==="");
 let text=B;
 for(const [i,e] of f.edits.entries()){ok("indexed forward span "+f.key+"/"+i,text.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);text=text.slice(0,e.index_utf16)+e.after+text.slice(e.index_utf16+e.before.length);}
 ok("whole indexed forward "+f.key,text===C);
 for(const [i,e] of [...f.edits].reverse().entries()){ok("indexed reverse span "+f.key+"/"+i,text.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);text=text.slice(0,e.index_utf16)+e.before+text.slice(e.index_utf16+e.after.length);}
 ok("whole indexed reverse "+f.key,text===B);
}
const sections=patch.split(/(?=^diff --git )/m).filter(Boolean);
ok("seven patch file sections",sections.length===7);let totalHunks=0;
for(const [fi,part] of sections.entries()){
 const f=D.files[fi],P=part.split("\n");ok("patch path "+f.key,P[0]==="diff --git a/"+f.path+" b/"+f.path);
 function apply(src,reverse){
  const L=src===""?[]:src.split("\n");if(src!=="")ok("terminal LF "+f.key+" "+reverse,L.pop()==="");
  let cursor=0;const out=[];let hunks=0;
  for(let i=0;i<P.length;i++){
   if(!P[i].startsWith("@@"))continue;
   const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(P[i]);ok("hunk syntax "+f.key+" "+reverse+" "+i,!!m);
   const start=+(reverse?m[3]:m[1]),take=+(reverse?m[4]:m[2]),give=+(reverse?m[2]:m[4]),at=start===0?0:start-1;
   ok("hunk ordered "+f.key+" "+reverse+" "+i,at>=cursor&&at<=L.length);
   out.push(...L.slice(cursor,at));cursor=at;let used=0,added=0;
   for(i++;i<P.length&&!P[i].startsWith("@@");i++){
    if(i===P.length-1&&P[i]==="")break;
    let op=P[i][0],line=P[i].slice(1);if(reverse){if(op==="+")op="-";else if(op==="-")op="+";}
    ok("patch opcode "+f.key+" "+reverse+" "+i,op===" "||op==="+"||op==="-");
    if(op!=="+"){ok("exact patch source "+f.key+" "+reverse+" "+i,L[cursor]===line);cursor++;used++;}
    if(op!=="-"){out.push(line);added++;}
   }
   ok("hunk count "+f.key+" "+reverse+" "+hunks,used===take&&added===give);hunks++;i--;
  }
  out.push(...L.slice(cursor));if(!reverse)totalHunks+=hunks;
  return out.length?out.join("\n")+"\n":"";
 }
 ok("whole unified forward "+f.key,apply(baseline[f.key],false)===candidate[f.key]);
 ok("whole unified reverse "+f.key,apply(candidate[f.key],true)===baseline[f.key]);
}
ok("eleven full unified hunks",totalHunks===11);
function maskJava(raw){
 let out="",state="code";
 for(let i=0;i<raw.length;i++){const c=raw[i],n=raw[i+1];
  if(state==="code"){
   if(c==='"'||c==="'"){state=c;out+=" ";}
   else if(c==="/"&&n==="/"){state="line";out+="  ";i++;}
   else if(c==="/"&&n==="*"){state="block";out+="  ";i++;}
   else out+=c;
  }else if(state==="line"){if(c==="\n"){state="code";out+="\n";}else out+=" ";}
  else if(state==="block"){if(c==="*"&&n==="/"){state="code";out+="  ";i++;}else out+=c==="\n"?"\n":" ";}
  else{if(c==="\\"){out+="  ";i++;}else if(c===state){state="code";out+=" ";}else out+=c==="\n"?"\n":" ";}
 }
 return out;
}
function definitions(raw){
 const masked=maskJava(raw),re=/(?:^|\n)[ \t]*(?:public|protected|private)\s+(?:(?:static|final|synchronized)\s+)*[^;{}=]+?\b([A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*(?:throws[^{};]+)?\{/g;
 const defs=[];let m;
 while((m=re.exec(masked))){
  const brace=re.lastIndex-1;let depth=1,end=brace+1;
  for(;end<masked.length&&depth;end++){if(masked[end]==="{")depth++;else if(masked[end]==="}")depth--;}
  ok("balanced declaration "+m[1],depth===0);
  let start=m.index;if(raw[start]==="\n")start++;
  const header=masked.slice(start,brace).trim().replace(/\s+/g," ");
  defs.push({name:m[1],header,text:raw.slice(start,end)});re.lastIndex=end;
 }
 return defs;
}
const protectedDefinitions=[];
for(const key of ["movement","road"]){
 const B=definitions(baseline[key]),C=definitions(candidate[key]);ok("declaration count unchanged "+key,B.length===C.length);
 let changed=0;
 for(const [di,d] of B.entries()){const found=C[di];ok("original declaration remains "+key+"/"+di+"/"+d.header,!!found&&found.header===d.header);
  if(found.text===d.text)protectedDefinitions.push({file:key,header:d.header,identity:H.identity(d.text),preservation:"byte-identical"});
  else{changed++;protectedDefinitions.push({file:key,header:d.header,preservation:"only declared passive bridge; whole inverse independently exact"});}
 }
 ok("only expected bridged definitions "+key,changed===(key==="movement"?3:2));
}
const M=candidate.movement,R=candidate.road,F=candidate.helper;
const config=JSON.parse(candidate.config),baseConfig=JSON.parse(baseline.config);
ok("exact prior four registrations",JSON.stringify(config.mixins.slice(0,4))===JSON.stringify(baseConfig.mixins));
ok("exact three new registrations",JSON.stringify(config.mixins.slice(4))===JSON.stringify(["JourneyVehicleTickMixin","JourneyVehicleLifecycleMixin","JourneyVehicleRoadLookupMixin"]));
const cfgA={...config,mixins:[]},cfgB={...baseConfig,mixins:[]};ok("all other config fields exact",JSON.stringify(cfgA)===JSON.stringify(cfgB));
ok("original plugin identity",H.blob(inputs.plugin)==="d5b1f091577e4aabc40fbaf5f23a3ca89350d659");
for(const s of ["huntersgates.modernSmoke","huntersgates.journeyMovementChunkObservation","hunter_society"])ok("unchanged optional gate "+s,inputs.plugin.includes(s));
ok("parent payload limits unchanged",M.includes("PAYLOAD_BYTES = 65_536, PAYLOAD_LINES = 2_048"));
ok("parent whole payload serialization retained",M.includes("String json = new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(out);"));
ok("parent hard byte line refusal retained",M.includes("if (bytes > PAYLOAD_BYTES || lines > PAYLOAD_LINES)"));
ok("new section before original bound",M.indexOf('out.put("vehicle_ticking"')<M.indexOf("if (bytes > PAYLOAD_BYTES"));
ok("helper same flag",F.includes('Boolean.getBoolean("huntersgates.modernSmoke")')&&F.includes('Boolean.getBoolean("huntersgates.journeyMovementChunkObservation")'));
ok("two active three native references",F.includes("ACTIVE_LIMIT = 2, REFERENCE_LIMIT = 3"));
ok("fixed nine site counters",F.includes('private static final String[] RETURNS = {"entity", "void", "void", "boolean", "boolean",\n            "boolean", "boolean", "void", "void"};'));
ok("bounded completion retention",F.includes("new Call[]{s.first, s.previous, s.latest, s.longest, s.secondLongest}"));
ok("active cap enforced",F.includes("if (s.active.size() >= ACTIVE_LIMIT) { s.refusals++; return null; }"));
ok("lifecycle manager equality",F.includes("if (manager != w.manager || manager == null)"));
ok("thread identity",F.includes("Thread.currentThread() == w.thread"));
ok("held subject reference scope",F.includes("(body == s.boarded || body == s.held) && body.level() == w.world"));
ok("no UUID-based subject adoption",F.includes("A different same-UUID lookup result is compared but never adopted."));
ok("lookup fixed current vehicle and entity IDs",F.includes("!s.vehicleId.equals(vehicleId) || !s.entityId.equals(entityId)"));
ok("nested owner mask restored",F.includes("finally { restore(scope); }"));
ok("owner scope bounded",F.includes("depth <= ACTIVE_LIMIT"));
ok("native site owner required",F.includes("if (!owner(w)) return null;"));
ok("carrier isRemoved not attributed",F.includes("if (receiver != loopEntity) return null;"));
ok("references cleared",F.includes("boarded = null; held = null;")&&F.includes("w.player = null; w.world = null; w.thread = null; w.manager = null;"));
ok("not-invoked distinct from false",F.includes('c.put("entered", count.entered)')&&F.includes('c.put("false_returns", count.falseReturns)')&&F.includes('c.put("last_boolean_return", count.lastBoolean)'));
ok("abrupt versus return",F.includes("if (returned) count.normal++; else count.abrupt++;"));
ok("nullable boolean return",F.includes("call.value = returned ? value : null"));
ok("completed plus omission",F.includes('out.put("completed_calls_not_retained", Math.max(0, s.completed - kept.size()))'));
ok("prior subject omission",F.includes('out.put("previous_subjects_not_retained", Math.max(0, w.subjectsBegun - 1))'));
ok("snapshot no fresh entity reads",!F.slice(F.indexOf("public static Map<String,Object> snapshot")).match(/\.(getUUID|level|getX|getY|getZ|getEntity|getChunk|isRemoved|isEntityFrozen|inEntityTickingRange)\(/));
for(const banned of [/\bgetEntity\s*\(/,/\bgetChunk\s*\(/,/\bgetChunkFuture\s*\(/,/\baddRegionTicket\s*\(/,/\bsetChunkForced\s*\(/,/\bthen[A-Z]\w*\s*\(/,/\bwhenComplete\s*\(/,/\bjoin\s*\(/,/\bmanagedBlock\s*\(/,/\bteleport\w*\s*\(/,/\bsetPos\w*\s*\(/,/\bsetDeltaMovement\s*\(/,/\bsetGameTime\s*\(/,/\bisRemoved\s*\(/,/\bisEntityFrozen\s*\(/,/\binEntityTickingRange\s*\(/])ok("helper no operation "+String(banned),!banned.test(maskJava(F)));
const callSites=[];
for(const key of ["serverMixin","lifecycleMixin","lookupMixin"]){
 const defs=definitions(candidate[key]);
 for(const d of defs){
  const calls=(d.text.match(/\boriginal\.call\(/g)||[]).length;ok("one original operation "+d.name,calls===1);
  ok("no catch of original "+d.name,!/\bcatch\s*\(/.test(d.text));
  if(d.name!=="hg$originalManagerReceiver")ok("finally cleanup "+d.name,d.text.includes("finally{"));
  callSites.push({file:key,handler:d.name,original_call_count:calls,definition:H.identity(d.text)});
 }
}
ok("eleven forwarding handlers",callSites.length===11);
ok("exact pinned descriptor literal",candidate.serverMixin.includes(inputs.selectorJavaLiteral));
ok("four narrowed selectors",(candidate.serverMixin.match(/method=hg\$vehicleEligibility/g)||[]).length===4);
ok("removed aggregate exact three",candidate.serverMixin.includes("remap=false,require=3,allow=3"));
ok("no ordinal hiding in eligibility",!candidate.serverMixin.includes("ordinal="));
ok("unique Entity argument capture",(candidate.serverMixin.match(/@Local\(argsOnly=true\) Entity loopEntity/g)||[]).length===2);
ok("static predicate handlers",(candidate.serverMixin.match(/private static boolean hg\$original/g)||[]).length===4);
ok("exact fixed registration lookup",candidate.lookupMixin.includes('target="Lnet/minecraft/server/level/ServerLevel;getEntity(Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;",ordinal=0'));
ok("diagnostics UUID method capture",candidate.lookupMixin.includes("@Local(argsOnly=true) UUID vehicleId"));
ok("existing source two diagnostics UUID lookups",(inputs.traffic.slice(inputs.traffic.indexOf("public static Map<String,String> diagnostics"),inputs.traffic.indexOf("/** Loaded-only collision")).match(/level\.getEntity\(/g)||[]).length===2);
ok("first lookup is original registration",inputs.traffic.includes("Entity raw=level.getEntity(vehicle.entityId());"));
const S=inputs.serverLevel.split("\n"),eligibility=S.slice(399,426).join("\n"),manager=inputs.entityManager;
ok("source captured profiler",inputs.serverLevel.includes("ProfilerFiller profilerfiller = this.getProfiler();"));
ok("source captured tick manager",inputs.serverLevel.includes("TickRateManager tickratemanager = this.tickRateManager();"));
for(const [needle,count] of [[".isRemoved()",3],["this.shouldDiscardEntity(",1],[".isEntityFrozen(",1],[".inEntityTickingRange(",1]])ok("original eligibility count "+needle,eligibility.split(needle).length-1===count);
ok("second global range is position predicate",inputs.serverLevel.split(".inEntityTickingRange(").length-1===2);
ok("owner original manager invocation",inputs.serverLevel.includes("        this.entityManager.tick();"));
ok("exact erased generic bound",manager.includes("class PersistentEntitySectionManager<T extends EntityAccess>"));


const guard=JSON.parse(inputs.helperGuardDelta);ok("single owner guard edit",guard.edits.length===1);
ok("pre-guard helper identity",JSON.stringify(H.identity(inputs.helperPreGuard))===JSON.stringify(guard.baseline));
ok("final helper identity",JSON.stringify(H.identity(candidate.helper))===JSON.stringify(guard.candidate));
const ge=guard.edits[0],gb=inputs.helperPreGuard;
ok("guard original span",gb.slice(ge.index_utf16,ge.index_utf16+ge.before.length)===ge.before);
ok("guard complete forward",gb.slice(0,ge.index_utf16)+ge.after+gb.slice(ge.index_utf16+ge.before.length)===candidate.helper);
ok("guard corrected span",candidate.helper.slice(ge.index_utf16,ge.index_utf16+ge.after.length)===ge.after);
ok("guard complete reverse",candidate.helper.slice(0,ge.index_utf16)+ge.before+candidate.helper.slice(ge.index_utf16+ge.after.length)===gb);
ok("unscoped guard exact",ge.after==="            if ((!live(w) || level != w.world) && previous == null) return null;");

ok("two original manager method wrappers",(candidate.lifecycleMixin.match(/@WrapMethod\(/g)||[]).length===2);
ok("no callback ABI target",!candidate.lifecycleMixin.includes("LevelCallback")&&!candidate.lifecycleMixin.includes("@WrapOperation"));
ok("exact original manager method descriptors",candidate.lifecycleMixin.includes('method="startTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V"')&&candidate.lifecycleMixin.includes('method="stopTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V"'));
const delta=JSON.parse(inputs.lifecycleDelta);
ok("two lifecycle-only correction spans",delta.edits.length===2);
ok("old lifecycle identity",JSON.stringify(H.identity(inputs.lifecycleOld))===JSON.stringify(delta.supersedes_only));
ok("corrected lifecycle identity",JSON.stringify(H.identity(candidate.lifecycleMixin))===JSON.stringify(delta.corrected));
let corrected=inputs.lifecycleOld;
for(const [i,e] of delta.edits.entries()){ok("lifecycle correction forward "+i,corrected.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);corrected=corrected.slice(0,e.index_utf16)+e.after+corrected.slice(e.index_utf16+e.before.length);}
ok("lifecycle full correction",corrected===candidate.lifecycleMixin);
for(const [i,e] of [...delta.edits].reverse().entries()){ok("lifecycle correction reverse "+i,corrected.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);corrected=corrected.slice(0,e.index_utf16)+e.before+corrected.slice(e.index_utf16+e.after.length);}
ok("lifecycle old full restoration",corrected===inputs.lifecycleOld);
for(const [key,sha] of Object.entries({movement:"78508af7bbdd063e65d55f117c8c87765bef8a77",road:"9522db4133bb700a66edba92a4c1aa8e70c7b3f4",config:"8c8f220af1f898e49f019323e84520fa8dc1c65e",serverMixin:"0467fbbc1320e8741163a9eba3f68f0bad69aa84",lookupMixin:"7ab644243ccd4fd865a0d1a2942b9e4553cb34ad"}))ok("other five source bytes unchanged across both narrow corrections "+key,H.blob(candidate[key])===sha);

ok("one start callback",manager.split("this.callbacks.onTickingStart(").length-1===1);
ok("one end callback",manager.split("this.callbacks.onTickingEnd(").length-1===1);
ok("native real tick conditional",S.slice(765,782).join("\n").includes("p_8648_.tick();"));
ok("native tick starts before optional cancellation",S.slice(765,782).join("\n").indexOf("p_8648_.tickCount++")<S.slice(765,782).join("\n").indexOf("fireEntityTickPre"));
ok("source not callback replacement",!candidate.serverMixin.includes("Consumer")&&!candidate.serverMixin.includes("EntityTickList"));
ok("historical ServerLevel input",H.blob(inputs.serverLevel)==="8ea26a88f5885242ee58dd0bfa5c877827b977b0");
ok("historical entity-manager input",H.blob(inputs.entityManager)==="dfccad50c90b20bdf41183165cb35688b4fff020");
const hist=JSON.parse(inputs.historicalMap);
for(const sha of ["8ea26a88f5885242ee58dd0bfa5c877827b977b0","dfccad50c90b20bdf41183165cb35688b4fff020"])ok("individual historical match "+sha,hist.members.some(x=>x.identity.git_blob===sha&&x.individual_historical_size_sha256_matched===true));
ok("whole historical archive not recovered",hist.historical_archive_recovered===false);
const api=JSON.parse(inputs.selectorBundle);for(const s of api.sources)ok("primary selector full source "+s.name,JSON.stringify(H.identity(s.content))===JSON.stringify(s.identity));
ok("exact WrapMethod declaration",H.blob(inputs.wrapMethod)==="d5231961315150a6ddd6068cb99dea9263328dad");
ok("WrapMethod requires allows",inputs.wrapMethod.includes("int require() default -1;")&&inputs.wrapMethod.includes("int allow() default -1;"));
return{schema:1,kind:"frozen_journey_vehicle_source_static_proof",passed:true,checks_passed:checks.length,checks,source_parent:D.base_commit,files:D.files.map(f=>({path:f.path,baseline:f.baseline,candidate:f.candidate})),derivation:H.identity(derivationText),patch:H.identity(patch),indexed_spans:11,unified_hunks:totalHunks,forwarding_handlers:callSites,protected_definitions:protectedDefinitions,protected_definition_count:protectedDefinitions.length,fully_byte_identical_definition_count:protectedDefinitions.filter(x=>x.preservation==="byte-identical").length,limits:"Static full-source/hash/reversal/callsite checks only. No Java/Gson/Mixin/native/runtime execution or synthetic accepted observation. Existing parent complete payload guard, not a projection, enforces65,536bytes/2,048lines.",input_bindings:{server_level:H.identity(inputs.serverLevel),entity_manager:H.identity(inputs.entityManager),road_traffic:H.identity(inputs.traffic),historical_source_map:H.identity(inputs.historicalMap),selector_primary_bundle:H.identity(inputs.selectorBundle),wrap_method:H.identity(inputs.wrapMethod)}};
})