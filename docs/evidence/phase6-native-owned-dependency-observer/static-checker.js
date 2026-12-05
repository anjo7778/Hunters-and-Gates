/* Pure V8 static reconstruction checker. Supply complete verified raw texts through input; H is Git/SHA utility blob 28038afa3843be48e4a18ebed257a9790242d5a4. No Java, native, decoder, network or hosted-log execution. */
function verifyNativeOwnedDependency(input,H){
"use strict";
let checks=0;
function check(value,message){checks++;if(!value)throw new Error(message);}
function ident(text,expected,label){const got=H.identity(text);check(got.git_blob===expected.git_blob,label+" Git");check(got.sha256===expected.sha256,label+" SHA256");check(got.size_bytes===expected.size_bytes,label+" bytes");return got;}
function lines(text){check(text===""||text.endsWith("\n"),"complete newline input");return text===""?[]:text.slice(0,-1).split("\n");}
function applySection(raw,section,reverse){
 const source=lines(raw),out=[];let cursor=0,hunks=0,hit=false;const rows=section.split("\n");
 for(let i=0;i<rows.length;i++){
  const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(rows[i]);if(!m)continue;hit=true;hunks++;
  let oldStart=Number(m[1]),oldCount=m[2]===undefined?1:Number(m[2]),newStart=Number(m[3]),newCount=m[4]===undefined?1:Number(m[4]);
  const before=reverse?newStart:oldStart,count=reverse?newCount:oldCount;
  const offset=count===0?before:before-1;
  check(offset>=cursor&&offset<=source.length,"hunk fixed offset");out.push(...source.slice(cursor,offset));cursor=offset;
  let consumedOld=0,consumedNew=0;const next=[];
  for(i++;i<rows.length&&!rows[i].startsWith("@@ ");i++){
   const row=rows[i];if(row===""&&i===rows.length-1)break;
   check(row[0]===" "||row[0]==="-"||row[0]==="+","strict hunk row");
   const oldUses=row[0]!="+",newUses=row[0]!="-";
   if(oldUses)consumedOld++;if(newUses)consumedNew++;
   const consumes=reverse?newUses:oldUses,emits=reverse?oldUses:newUses;
   if(consumes){check(source[cursor]===row.slice(1),"literal hunk source line");cursor++;}
   if(emits)next.push(row.slice(1));
  }
  check(consumedOld===oldCount&&consumedNew===newCount,"hunk full counts");out.push(...next);i--;
 }
 check(hit,"section has hunks");out.push(...source.slice(cursor));return{raw:out.length?out.join("\n")+"\n":"",hunks};
}
const d=JSON.parse(input.derivation),map=JSON.parse(input.sourceMap),binding=JSON.parse(input.sourceBinding);
check(d.kind==="native_owned_dependency_complete_indexed_derivation","derivation kind");
check(d.base_commit==="d21626fbcd48edea0596330955e480b6d56af0f5","base source");
check(d.artifacts.length===5,"exact four source artifacts and wrapper");
let edits=0;
for(const a of d.artifacts){
 const base=input.baseline[a.key]??"",candidate=input.candidate[a.key];
 check(typeof candidate==="string","candidate present "+a.key);
 if(a.baseline)ident(base,a.baseline,"base "+a.key);else check(base==="","added file baseline absent");
 ident(candidate,a.candidate,"candidate "+a.key);
 let f=base;
 for(const e of a.edits){edits++;check(Number.isSafeInteger(e.index_utf16)&&e.index_utf16>=0,"safe fixed span");check(f.slice(e.index_utf16,e.index_utf16+e.old.length)===e.old,"forward complete span "+a.key);f=f.slice(0,e.index_utf16)+e.new+f.slice(e.index_utf16+e.old.length);}
 check(f===candidate,"full indexed forward "+a.key);
 for(const e of [...a.edits].reverse()){check(f.slice(e.index_utf16,e.index_utf16+e.new.length)===e.new,"reverse complete span "+a.key);f=f.slice(0,e.index_utf16)+e.old+f.slice(e.index_utf16+e.new.length);}
 check(f===base,"full indexed reverse "+a.key);
}
check(edits===25,"25 sequential exact indexed edits including two final refinements");
const sections=input.patch.trimEnd().split(/(?=^diff --git )/m).filter(Boolean);
check(sections.length===4,"four source diff sections");
let sourceHunks=0;
for(const a of d.artifacts.filter(a=>a.key!=="workflow")){
 const sec=sections.find(s=>s.startsWith("diff --git a/"+a.path+" b/"+a.path+"\n"));check(!!sec,"exact diff path "+a.key);
 const f=applySection(input.baseline[a.key]??"",sec.endsWith("\n")?sec:sec+"\n",false);check(f.raw===input.candidate[a.key],"full unified forward "+a.key);sourceHunks+=f.hunks;
 const r=applySection(input.candidate[a.key],sec.endsWith("\n")?sec:sec+"\n",true);check(r.raw===(input.baseline[a.key]??""),"full unified reverse "+a.key);
}
check(sourceHunks===15,"15 unified source hunks");
const wf=d.artifacts.find(a=>a.key==="workflow");
const wp=applySection(input.baseline.workflow,input.workflowPatch,false),wr=applySection(input.candidate.workflow,input.workflowPatch,true);
check(wp.raw===input.candidate.workflow&&wr.raw===input.baseline.workflow,"whole wrapper patch forward/reverse");
check(wp.hunks===1&&wf.edits.length===3,"three wrapper header spans in one unified hunk");
const baseJobs=input.baseline.workflow.slice(input.baseline.workflow.indexOf("jobs:\n"));
const jobs=input.candidate.workflow.slice(input.candidate.workflow.indexOf("jobs:\n"));
check(baseJobs===jobs,"whole jobs suffix preserved");
const jobId=ident(jobs,{git_blob:"6b800ac282df75c0c1107a619b84a821da42ec89",sha256:"2f504c6ea2c2ded35781c0afce311f9cb61d96d2c58bce45d5181402a68043ee",size_bytes:7257},"whole jobs");
check((jobs.match(/^      - (?:name:|uses:)/gm)||[]).length===10,"ten original declared steps");
check((jobs.match(/JAVA_TOOL_OPTIONS:.*nativeAsyncReadinessObservation/g)||[]).length===2,"two original runtime opt-ins");
check(!/ready:/.test(input.candidate.workflow),"ready is external contract only");
check(map.source_changes.length===4&&map.base_commit===d.base_commit,"source map scope");
for(const row of map.source_changes){const a=d.artifacts.find(a=>a.path===row.path);check(!!a&&a.key!=="workflow","source map exact member");check(JSON.stringify(row.baseline)===JSON.stringify(a.baseline)&&JSON.stringify(row.candidate)===JSON.stringify(a.candidate),"source map complete identities");}
const methodParser=(function javaMethods(text){
 const results=[];const re=/^[ \t]*(?:(?:public|private|protected|static|final|synchronized|abstract|default)\s+)*(?:[A-Za-z_$][\w$]*(?:\s*<[^;{}\n]+>)?(?:\[\])?\s+)?([A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*(?:throws\s+[^{}]+)?\{/gm;
 let m;while((m=re.exec(text))){const name=m[1];if(/\brecord\s/.test(m[0]))continue;if(["if","for","while","switch","catch","try","new","synchronized"].includes(name))continue;const open=re.lastIndex-1;let depth=1,quote=null,block=false,line=false,escape=false,i=open+1;
 for(;i<text.length&&depth;i++){const c=text[i],n=text[i+1];if(line){if(c==="\n")line=false;continue;}if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}if(quote){if(escape){escape=false;continue;}if(c==="\\"){escape=true;continue;}if(c===quote)quote=null;continue;}if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}if(c==='"'||c==="'"){quote=c;continue;}if(c==="{")depth++;if(c==="}")depth--;}
 if(depth)throw Error("unclosed "+name);results.push({name,start:m.index,end:i,text:text.slice(m.index,i)});
 }
 return results;
});
const bMethods=methodParser(input.baseline.helper),cMethods=methodParser(input.candidate.helper);
const changed=["OldCall","beginOld","endOld","request","returned","finish"];
const protectedRows=[];
for(const b of bMethods){const c=cMethods.find(c=>c.name===b.name);check(!!c,"old declaration remains "+b.name);if(!changed.includes(b.name)){check(b.text===c.text,"complete protected method or constructor "+b.name);protectedRows.push({name:b.name,identity:H.identity(b.text)});}}
check(protectedRows.length===33,"33 unchanged complete method/constructor bodies");
check(changed.every(name=>bMethods.some(m=>m.name===name)&&cMethods.some(m=>m.name===name)),"exact modified helper bodies");
for(const extra of ["DependencyCall","centerTaskReturned","beginDependency","endDependency","dependencyProvenance"])check(cMethods.some(m=>m.name===extra),"expected new observer declaration "+extra);
const tickBase=methodParser(input.baseline.ticking_mixin).find(m=>m.name==="huntersgates$ticking");
const tickNew=methodParser(input.candidate.ticking_mixin).find(m=>m.name==="huntersgates$ticking");
check(tickBase.text===tickNew.text,"original entity-ticking wrapper whole body");
const newWrap=input.candidate.owned_mixin;
check((newWrap.match(/original\.call\(/g)||[]).length===1,"one original dependency call");
check(newWrap.includes("original.call(status,generation,holder);returned=true;return value;"),"same native args and normal result");
check(newWrap.includes("finally{NativeAsyncReadinessObservation.endDependency(call,returned);}"),"exception-safe original unwind");
check(!/catch\s*\(/.test(newWrap),"new wrapper does not catch native exception");
check(newWrap.includes('method="scheduleChunkInLayer(Lnet/minecraft/world/level/chunk/status/ChunkStatus;ZLnet/minecraft/server/level/GenerationChunkHolder;)Z",require=1,allow=1'),"exact dependency selector and cardinality");
check(input.candidate.ticking_mixin.includes('method="scheduleGenerationTask(Lnet/minecraft/world/level/chunk/status/ChunkStatus;Lnet/minecraft/world/level/ChunkPos;)Lnet/minecraft/server/level/ChunkGenerationTask;"'),"exact task-return selector");
check(input.candidate.ticking_mixin.includes('at=@At("RETURN"),require=1,allow=1'),"one noncancellable normal-return hook");
check(!/cancellable\s*=\s*true|setReturnValue|cancel\(/.test(input.candidate.ticking_mixin),"task hook no native return mutation");
const h=input.candidate.helper;
for(const literal of [
 "private static final int MAX_SCOPES=2,MAX_FUTURES=8,MAX_STACK=12;",
 "if(!scope.open||scope.centerGenerationTask!=task)continue;",
 "mask=new DependencyCall(previous,previousOld,null,null,new DependencyTarget[0]);",
 "if(!nearby&&owned.isEmpty())continue;",
 "if(nearby)scope.nearOldCalls++;",
 'var held=heldWorker(scope,worker);if(held==null||!held.role.equals("chunk"))return Map.of();',
 "row.parentDependencyContext=target.dependencyContext();",
 "scope.centerGenerationTask=null;",
 "bytes.length>32768||json.lines().anyMatch(line->line.length()>512)",
 'LogUtils.getLogger().warn("HG_NATIVE_ASYNC_READINESS_UNAVAILABLE kind={} payload_bound",scope.kind)'
])check(h.includes(literal),"bound "+literal);
for(const name of ["centerTaskReturned","beginDependency","endDependency","dependencyProvenance"]){
 const text=cMethods.find(m=>m.name===name).text;
 check(!/\.(?:getChunk|getChunkNow|getChunkFuture|join|isDone|isCancelled|isCompletedExceptionally|thenApply|thenRun|thenAccept|whenComplete|supplyAsync|runAsync|schedule|tell|submit|execute|sleep|park|setChunkForced)\s*\(/.test(text),"no added native query/future action "+name);
}
check(H.blob(input.baseline.io_mixin)==="83fedfaf89216647143e41d13b3dd7f277d553a1","pinned unchanged I/O wrapper");
check(input.baseline.io_mixin===input.unchanged.io_mixin,"existing original I/O wrappers unchanged");
check(H.blob(input.baseline.plugin)==="3196bea1fd08c80e896fac3e9113c67c9b9a14e3","pinned unchanged property plugin");
check(input.baseline.plugin===input.unchanged.plugin,"existing property plugin unchanged");
check(JSON.parse(input.candidate.config).plugin===JSON.parse(input.baseline.config).plugin,"same property plugin");
const oldConfig=JSON.parse(input.baseline.config),newConfig=JSON.parse(input.candidate.config);
const stripped={...newConfig,mixins:newConfig.mixins.filter(s=>s!=="NativeAsyncOwnedDependencyObservationMixin")};
check(JSON.stringify(stripped)===JSON.stringify(oldConfig),"only one added registered mixin");
let restored=h;
for(const text of [input.compaction,input.refinement]){
 const refine=JSON.parse(text);ident(restored,refine.candidate,"refinement candidate");
 check(restored.slice(refine.edit.index_utf16,refine.edit.index_utf16+refine.edit.new.length)===refine.edit.new,"refinement exact new span");
 restored=restored.slice(0,refine.edit.index_utf16)+refine.edit.old+restored.slice(refine.edit.index_utf16+refine.edit.new.length);
 ident(restored,refine.baseline,"refinement complete baseline");
}
const projection=JSON.parse(input.projection),projectedRaw=JSON.stringify(projection.projection,null,2)+"\n";
ident(projectedRaw,projection.projected_complete_record_identity,"whole static ASCII projection");
check(H.utf8(projectedRaw).length===32660,"complete conservative projected bytes");
check(projection.projected_bytes===32660&&projection.byte_limit===32768&&projection.line_character_limit===512,"unchanged output bounds and explicit projection");
check(projectedRaw.split("\n").every(line=>line.length<=512),"static projected line limit");
check(projection.universal_fit_claim===false,"no universal Unicode fit claim");
check(projection.retained_common_explanation==="Same held owner; task reference matched at entry; actual native holder argument; synchronous call stack only","common scope explanation retained once in receipt");
check(!h.includes('"scope","Same held owner; task reference matched at entry; actual native holder argument; synchronous call stack only"'),"repeated static prose removed only");
let literalCount=0;
for(const source of binding.sources){const raw=input.primary[source.key];check(typeof raw==="string","complete primary "+source.key);ident(raw,source.identity,"primary "+source.key);}
for(const row of binding.selections){
 const raw=input.primary[row.source],ls=raw.split("\n"),prefix=ls.slice(0,row.start_line-1).join("\n")+(row.start_line>1?"\n":"");
 const text=ls.slice(row.start_line-1,row.end_line).join("\n")+(row.end_line<ls.length?"\n":"");
 check(text===row.text,"exact selected literal "+row.label);check(H.utf8(prefix).length===row.utf8_start&&H.utf8(prefix+text).length===row.utf8_end,"exact source byte span");ident(text,row.identity,"selection "+row.label);literalCount++;
}
check(literalCount===18,"18 full original spans");
for(const a of d.artifacts.filter(a=>a.key!=="owned_mixin")){
 const actualPath=a.key==="workflow"?".github/workflows/phase6-native-async-readiness-observation.yml":a.path;
 const dir=actualPath.slice(0,actualPath.lastIndexOf("/")),rows=binding.actual_source_directories[dir].entries;
 const found=rows.find(r=>r.path===actualPath);check(!!found&&found.sha===a.baseline.git_blob&&found.size===a.baseline.size_bytes,"actual D216 base leaf "+a.key);
}
for(const path of [d.artifacts.find(a=>a.key==="owned_mixin").path,wf.path]){const dir=path.slice(0,path.lastIndexOf("/"));check(!binding.actual_source_directories[dir].entries.some(r=>r.path===path),"new path absent in actual base");}
const fixture=input.primary.landmark_fixture;
const arm=fixture.indexOf('asyncObservation = NativeAsyncReadinessObservation.arm(h, "landmark", at);'),raise=fixture.indexOf("call(raise, null, level, data);");
check(arm>=0&&raise>arm&&fixture.slice(arm,raise).split("\n").length===2,"arm immediately before original native raise");
check(fixture.includes("boolean withinOriginalBound = ticks < 2300;"),"original 2300 bound remains in protected fixture");
const cm=input.primary.chunk_map;
check(cm.includes("this.pendingGenerationTasks.add(chunkgenerationtask);\n        return chunkgenerationtask;"),"native normal task return after enqueue");
check(cm.includes("this.pendingGenerationTasks.forEach(this::runGenerationTask);"),"separate native dispatch");
check(input.primary.generation_task.includes("p_347684_.applyStep(chunkpyramid.getStepTo(p_347483_), this.chunkMap, this.cache)"),"actual holder argument dispatch");
check(input.primary.generation_holder.includes("p_347490_.applyStep(this, p_347491_, p_347657_).handle"),"holder enters native map before continuation");
check(input.primary.chunk_step.includes("this.task.doWork(p_347561_, this, p_347614_, p_347449_).thenApply"),"direct task before future continuation");
check(input.primary.io_worker.includes("return CompletableFuture.supplyAsync("),"native async region boundary retained");
return {schema:1,status:"static_text_checks_passed",checks,indexed_edits:edits,source_hunks:sourceHunks,wrapper_hunks:wp.hunks,protected_method_constructor_bodies:protectedRows,primary_sources:binding.sources.map(s=>({key:s.key,identity:s.identity,origin:s.origin})),primary_literal_spans:literalCount,whole_jobs:jobId,source_changes:map.source_changes,runtime_or_installed_abi_proven:false,limits:["Pure V8 exact-byte/line/source checks only; no Java, native, decoder, original log or archive execution.","Normal task return and synchronous source path can be observed; pre-arm/replaced/unentered tasks and asynchronous scan-parent lineage remain unobserved.","Output retains original 32 KiB/512-char guards, with explicit unavailable marker on overflow; no guarantee every allowed arbitrary string fits."]};
}
