(function verifyModernOwnedDependency(inputs,G){
"use strict";
const checks=[];function ok(name,v,detail){if(!v)throw Error("MODERN_DEPENDENCY_PEER_FAILED "+name);checks.push({name,pass:true,...(detail===undefined?{}:{detail})});}
function identity(text,id,name){const got=G.identity(text);ok(name+" bytes",got.size_bytes===id.size_bytes);ok(name+" SHA256",got.sha256===id.sha256);ok(name+" Git",got.git_blob===id.git_blob);return got;}
const d=JSON.parse(inputs.derivation),m=JSON.parse(inputs.map),a=JSON.parse(inputs.api);
ok("exact D216 base",d.base_commit==="d21626fbcd48edea0596330955e480b6d56af0f5"&&m.base_commit===d.base_commit);
ok("four source changes",m.source_changes.length===4);
ok("five derivative artifacts including wrapper",d.artifacts.length===5);
let indexed=0;const roundtrips=[];
for(const f of d.artifacts){
 const before=inputs.baseline[f.key]??"",after=inputs.candidate[f.key];
 if(f.baseline)identity(before,f.baseline,f.key+" baseline");else ok(f.key+" exact addition",before==="");
 identity(after,f.candidate,f.key+" candidate");let text=before;
 for(const e of f.edits){ok(f.key+" forward old span "+indexed,text.slice(e.index_utf16,e.index_utf16+e.old.length)===e.old);text=text.slice(0,e.index_utf16)+e.new+text.slice(e.index_utf16+e.old.length);indexed++;}
 ok(f.key+" full forward",text===after);
 for(const e of [...f.edits].reverse()){ok(f.key+" reverse new span "+e.label,text.slice(e.index_utf16,e.index_utf16+e.new.length)===e.new);text=text.slice(0,e.index_utf16)+e.old+text.slice(e.index_utf16+e.new.length);}
 ok(f.key+" full reverse",text===before);roundtrips.push({key:f.key,spans:f.edits.length,baseline:f.baseline,candidate:f.candidate});
}
ok("25 sequential indexed spans",indexed===25);
function exactLines(s){ok("complete LF text",s===""||s.endsWith("\n"));return s===""?[]:s.slice(0,-1).split("\n");}
function applyUnified(raw,section,reverse){
 const lines=exactLines(raw),out=[];let consumed=0,hunks=0;const pl=section.split("\n");let i=pl.findIndex(x=>x.startsWith("@@ "));ok("unified contains hunk",i>=0);
 while(i<pl.length&&pl[i].startsWith("@@ ")){
  const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(pl[i++]);ok("hunk header",!!h);
  const oldStart=+h[reverse?3:1],oldCount=h[reverse?4:2]===undefined?1:+h[reverse?4:2],newCount=h[reverse?2:4]===undefined?1:+h[reverse?2:4];
  const start=oldCount===0?oldStart:oldStart-1;ok("ordered hunk offset",start>=consumed&&start<=lines.length);
  out.push(...lines.slice(consumed,start));consumed=start;let oldN=0,newN=0;
  while(i<pl.length&&!pl[i].startsWith("@@ ")&&!pl[i].startsWith("diff --git ")){
   const line=pl[i++];if(line===""&&i===pl.length)break;ok("ordinary unified line",[" ","+","-"].includes(line[0]));let op=line[0];if(reverse)op=op==="+"?"-":op==="-"?"+":" ";const body=line.slice(1);
   if(op!="+"){ok("exact unified source line",lines[consumed]===body);consumed++;oldN++;}
   if(op!="-"){out.push(body);newN++;}
  }
  ok("unified old count",oldN===oldCount);ok("unified new count",newN===newCount);hunks++;
 }
 out.push(...lines.slice(consumed));return {text:out.length?out.join("\n")+"\n":"",hunks};
}
const sections=inputs.patch.split(/(?=^diff --git )/m).filter(s=>s.startsWith("diff --git "));ok("four complete source patch sections",sections.length===4);let hunks=0;
for(const f of d.artifacts.filter(f=>f.key!=="workflow")){
 const sec=sections.find(s=>s.includes("+++ b/"+f.path+"\n"));ok("unique patch path "+f.key,!!sec&&sections.filter(s=>s.includes("+++ b/"+f.path+"\n")).length===1);
 const forward=applyUnified(inputs.baseline[f.key]??"",sec,false),reverse=applyUnified(inputs.candidate[f.key],sec,true);
 ok("whole unified forward "+f.key,forward.text===inputs.candidate[f.key]);ok("whole unified reverse "+f.key,reverse.text===(inputs.baseline[f.key]??""));hunks+=forward.hunks;
}
ok("15 source unified hunks",hunks===15);
for(const row of m.source_changes){const f=d.artifacts.find(x=>x.path===row.path);ok("map exact "+row.path,!!f&&JSON.stringify(row.baseline)===JSON.stringify(f.baseline)&&JSON.stringify(row.candidate)===JSON.stringify(f.candidate));ok("test-only source path "+row.path,row.path.startsWith("addon/src/gameTest/"));}
const jobs=inputs.candidate.workflow.slice(inputs.candidate.workflow.indexOf("jobs:\n")),baseJobs=inputs.baseline.workflow.slice(inputs.baseline.workflow.indexOf("jobs:\n"));
ok("entire original jobs exact",jobs===baseJobs);ok("whole jobs7257B",G.identity(jobs).size_bytes===7257&&G.identity(jobs).git_blob==="6b800ac282df75c0c1107a619b84a821da42ec89");
for(const f of d.artifacts){
 const path=f.key==="workflow"?".github/workflows/phase6-native-async-readiness-observation.yml":f.path,dir=path.slice(0,path.lastIndexOf("/")),rows=inputs.directories[dir];
 if(f.baseline){const x=rows.find(x=>x.path===path);ok("fresh D216 baseline leaf "+f.key,!!x&&x.sha===f.baseline.git_blob&&x.size===f.baseline.size_bytes&&x.type==="file");}
 else ok("fresh D216 source addition absent",!rows.some(x=>x.path===path));
}
const workflow=d.artifacts.find(x=>x.key==="workflow");ok("new workflow absent in D216",!inputs.directories[".github/workflows"].some(x=>x.path===workflow.path));
function method(raw,name){
 const n=name.replace(/[.*+?^${}()|[\]\\]/g,"\\$&"),re=new RegExp("^[ \\t]*(?:(?:public|private|protected|static|final|synchronized|abstract|default)\\s+)*(?:[A-Za-z_$][\\w$]*(?:\\s*<[^;{}\\n]+>)?(?:\\[\\])?\\s+)?"+n+"\\s*\\([^;{}]*\\)\\s*(?:throws\\s+[^{}]+)?\\{","gm");
 const matches=[...raw.matchAll(re)];ok("unique declaration "+name,matches.length===1);
 const found=matches[0],open=found.index+found[0].length-1;let i=open+1,depth=1,mode="",escaped=false;
 for(;i<raw.length&&depth;i++){const c=raw[i],next=raw[i+1];if(mode==="line"){if(c==="\n")mode="";continue;}if(mode==="block"){if(c==="*"&&next==="/"){mode="";i++;}continue;}if(mode){if(escaped){escaped=false;continue;}if(c==="\\"){escaped=true;continue;}if(c===mode)mode="";continue;}if(c==="/"&&next==="/"){mode="line";i++;continue;}if(c==="/"&&next==="*"){mode="block";i++;continue;}if(c==='"'||c==="'"){mode=c;continue;}if(c==="{")depth++;else if(c==="}")depth--;}
 ok("closed declaration "+name,depth===0);return raw.slice(found.index,i);
}
const protectedNames=["Scope","Worker","Request","Join","Run","arm","testStructureLoaded","testPassed","testFailed","testAddedForRerun","worker","field","near","heldWorker","state","bounded","observationError","clock","progress","admitted","ticket","landmarkReady","signalOperand","requestAt","tickingRequest","beginJoin","endJoin","beginRun","endRun","entityStatus","workerState","runnerStack","NativeAsyncReadinessObservation"];
const protectedBodies=protectedNames.map(n=>{const b=method(inputs.baseline.helper,n),c=method(inputs.candidate.helper,n);ok("protected complete body "+n,b===c);return{name:n,identity:G.identity(b)};});
ok("original ticking wrapper full body",method(inputs.baseline.ticking_mixin,"huntersgates$ticking")===method(inputs.candidate.ticking_mixin,"huntersgates$ticking"));
const wrapper=inputs.candidate.owned_mixin,h=inputs.candidate.helper;
ok("one original dependency call",(wrapper.match(/original\.call\(/g)||[]).length===1);
ok("exact original arguments result and finally",wrapper.includes("boolean value=original.call(status,generation,holder);returned=true;return value;")&&wrapper.includes("finally{NativeAsyncReadinessObservation.endDependency(call,returned);}"));
ok("no native exception catch",!/\bcatch\s*\(/.test(wrapper));
ok("exact private dependency selector",wrapper.includes("scheduleChunkInLayer(Lnet/minecraft/world/level/chunk/status/ChunkStatus;ZLnet/minecraft/server/level/GenerationChunkHolder;)Z"));
ok("one exact target method",wrapper.includes("require=1,allow=1"));
ok("only source-derived phase literals",wrapper.includes('status==ChunkStatus.BIOMES?"biomes":status==ChunkStatus.NOISE?"noise":null'));
ok("normal task return only",inputs.candidate.ticking_mixin.includes('at=@At("RETURN"),require=1,allow=1')&&!/cancellable\s*=\s*true|setReturnValue|\.cancel\(/.test(inputs.candidate.ticking_mixin));
ok("original normal task identity passed",inputs.candidate.ticking_mixin.includes("centerTaskReturned(this,position,result.getReturnValue(),status==ChunkStatus.FULL)"));
for(const n of ["centerTaskReturned","beginDependency","endDependency","dependencyProvenance"]){const text=method(h,n);ok("no added native/future action "+n,!/\.(?:getChunk|getChunkNow|getChunkFuture|getPos|getNow|join|isDone|isCancelled|isCompletedExceptionally|thenApply|thenRun|thenAccept|whenComplete|supplyAsync|runAsync|schedule|tell|submit|execute|sleep|park|setChunkForced)\s*\(/.test(text));}
ok("normal task null/FULL guards",h.includes("if(!full||position==null||task==null)return;"));
ok("held map and original center fields",h.includes("scope.chunkMap==map&&position.x==scope.x&&position.z==scope.z"));
ok("actual task reference gate",h.includes("!scope.open||scope.centerGenerationTask!=task"));
ok("nested empty mask retains no unrelated refs",h.includes("new DependencyCall(previous,previousOld,null,null,new DependencyTarget[0])"));
ok("mask before phase decision",h.indexOf("DEPENDENCY.set(mask);OLD.remove();")<h.indexOf("if(phase==null||task==null||holder==null)return mask;"));
ok("matched dependency restores only its frame",h.includes("if(DEPENDENCY.get()==call)")&&h.includes("DEPENDENCY.set(call.previous)")&&h.includes("OLD.set(call.previousOld)"));
ok("only held chunk worker provenance",h.includes('held==null||!held.role.equals("chunk")'));
ok("near remains original2",method(h,"near")===method(inputs.baseline.helper,"near"));
ok("outside scope admitted only exact owned context",h.includes("if(!nearby&&owned.isEmpty())continue;"));
ok("region exact original old frame",h.includes("if(old==null||old.worker!=owner)continue;")&&h.includes("provenance=old.provenance.get(i)"));
ok("returned future carries captured provenance",h.includes("row.parentDependencyContext=target.dependencyContext();"));
ok("shared scan retains no causal parent claim",h.includes("same held storage worker; parent old-region future membership not observed"));
ok("scope close clears task",h.includes("scope.centerGenerationTask=null;"));
ok("unchanged retained limits",h.includes("MAX_SCOPES=2,MAX_FUTURES=8,MAX_STACK=12")&&h.includes("bytes.length>32768||json.lines().anyMatch(line->line.length()>512)"));
ok("unchanged unavailable marker",h.includes("HG_NATIVE_ASYNC_READINESS_UNAVAILABLE kind={} payload_bound"));
const priorConfig=JSON.parse(inputs.baseline.config),newConfig=JSON.parse(inputs.candidate.config);
ok("same optional plugin",priorConfig.plugin===newConfig.plugin);
ok("sole added mixin registration",JSON.stringify(newConfig.mixins.filter(x=>x!=="NativeAsyncOwnedDependencyObservationMixin"))===JSON.stringify(priorConfig.mixins)&&newConfig.mixins.filter(x=>x==="NativeAsyncOwnedDependencyObservationMixin").length===1);
for(const s of a.sources)identity(inputs.primary[s.key],s.identity,"primary "+s.key);
let literalCount=0;for(const s of a.selections){const raw=inputs.primary[s.source],ls=raw.split("\n"),prefix=ls.slice(0,s.start_line-1).join("\n")+(s.start_line>1?"\n":""),text=ls.slice(s.start_line-1,s.end_line).join("\n")+(s.end_line<ls.length?"\n":"");ok("source span "+s.label,text===s.text);ok("source UTF8 bounds "+s.label,G.utf8(prefix).length===s.utf8_start&&G.utf8(prefix+text).length===s.utf8_end);identity(text,s.identity,"source literal "+s.label);literalCount++;}
ok("13 primary sources and18spans",a.sources.length===13&&literalCount===18);
ok("historical archive not claimed",a.whole_historical_archive_recovered===false&&a.installed_native_class_identity_claim===false);
const delta=JSON.parse(inputs.compaction);identity(inputs.pre_compaction,delta.baseline,"pre-compaction");identity(h,delta.candidate,"final helper");const e=delta.edit;
ok("sole serialization delta old span",inputs.pre_compaction.slice(e.index_utf16,e.index_utf16+e.old.length)===e.old);
ok("sole serialization delta full forward",inputs.pre_compaction.slice(0,e.index_utf16)+e.new+inputs.pre_compaction.slice(e.index_utf16+e.old.length)===h);
ok("sole serialization delta full reverse",h.slice(0,e.index_utf16)+e.old+h.slice(e.index_utf16+e.new.length)===inputs.pre_compaction);
const p=JSON.parse(inputs.projection),projection=JSON.stringify(p.projection,null,2)+"\n";identity(projection,p.projected_complete_record_identity,"complete static ASCII projection");
ok("static projection explicit non-runtime",p.kind==="static_serialization_projection_not_a_runtime_record"&&p.universal_fit_claim===false);
ok("static projection bound math",p.projected_bytes===32660&&G.utf8(projection).length===32660&&p.byte_limit===32768&&p.longest_ascii_line===225&&p.line_character_limit===512);
return {kind:"independent_modern_dependency_source_api_peer_proof",result:"CLEAR_STATIC_ONLY",check_count:checks.length,checks,indexed_spans:indexed,source_hunks:hunks,full_roundtrips:roundtrips,protected_bodies:protectedBodies,whole_jobs:G.identity(jobs),source_count:a.sources.length,literal_count:literalCount,static_projection_bytes:32660,compiled_or_native_executed:false};
})
