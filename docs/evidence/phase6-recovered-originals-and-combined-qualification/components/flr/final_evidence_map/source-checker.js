(function verifyFbbSuccessReader(H,I){
"use strict";
const checks=[];const ok=(label,value)=>{if(!value)throw Error(label);checks.push(label);};
const same=(a,b)=>{if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,k)=>same(v,b[k]));if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return same(x,y)&&x.every(k=>same(a[k],b[k]));};
const D=JSON.parse(I.derivation),B=I.base,C=I.current;
const baseline={producer:"b559dd772624301269aa3ca93fa6b7ba63a80620",workflow:"c62fbbdb7123db75e424b6a53d1512f50003634a",spec:"813a952af29d08803c6ce5a6ff522a6994b8fb70",decoder:"ab24c7792ca185731af94d8cbd5c90a5dbc3cc70"};
const frozen={producer:"3f42ea2e26be80877aeaca1b055c8fc53373f5d3",workflow:"532c7b84615f34b7098af559d4840612477f2f35",spec:"cc13faf9ecf39c52f5894336650122a4f5b63689",decoder:"755ecf538775e93305e257c54b5e5c50b7174224"};
ok("four complete frozen artifacts",D.artifacts.length===4&&same(D.artifacts.map(a=>a.key).sort(),Object.keys(frozen).sort()));
let spans=0;
for(const a of D.artifacts){
 ok("fixed baseline "+a.key,H.blob(B[a.key])===baseline[a.key]&&same(H.identity(B[a.key]),a.base));
 ok("fixed candidate "+a.key,H.blob(C[a.key])===frozen[a.key]&&same(H.identity(C[a.key]),a.candidate));
 let s=B[a.key];
 for(const [n,e]of a.edits.entries()){
  ok("sequential original span "+a.key+"/"+n,e.index===n&&Number.isSafeInteger(e.index_utf16)&&e.index_utf16>=0&&s.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);
  s=s.slice(0,e.index_utf16)+e.after+s.slice(e.index_utf16+e.before.length);spans++;
 }
 ok("whole indexed forward "+a.key,s===C[a.key]);
 for(const [n,e]of [...a.edits].reverse().entries()){
  ok("sequential reverse span "+a.key+"/"+n,s.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);
  s=s.slice(0,e.index_utf16)+e.before+s.slice(e.index_utf16+e.after.length);
 }
 ok("whole indexed reverse "+a.key,s===B[a.key]);
}
ok("exact twenty-four indexed spans",spans===24);
ok("exact per-artifact span counts",same(Object.fromEntries(D.artifacts.map(a=>[a.key,a.edits.length])),{producer:7,workflow:6,spec:1,decoder:10}));
const paths={producer:"reader.py",workflow:"reader-workflow.yml",spec:"fixed-spec.json",decoder:"decoder.js"};
const sections=I.patch.split(/(?=^diff --git )/m).filter(Boolean);ok("four unified sections",sections.length===4);
function applyPatch(src,section,reverse,key){
 const L=src.split("\n");ok("original LF "+key+"/"+reverse,L.pop()==="");
 const P=section.split("\n"),out=[];let cursor=0,h=0;
 for(let i=0;i<P.length;i++){
  if(!P[i].startsWith("@@"))continue;
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(P[i]);ok("unified header "+key+"/"+reverse+"/"+h,!!m);
  const start=Number(m[reverse?3:1]),count=Number(m[reverse?4:2]),targetCount=Number(m[reverse?2:4]);
  const at=count?start-1:start;ok("nonoverlap unified "+key+"/"+reverse+"/"+h,at>=cursor&&at<=L.length);
  out.push(...L.slice(cursor,at));cursor=at;let consumed=0,emitted=0;
  while(i+1<P.length&&!P[i+1].startsWith("@@")&&!P[i+1].startsWith("diff --git ")){
   const line=P[++i];if(line===""&&i===P.length-1)break;
   const kind=line[0],body=line.slice(1);ok("unified operation "+key+"/"+reverse+"/"+h,[" ","+","-"].includes(kind));
   if(kind===" "||kind===(reverse?"+":"-")){ok("unified exact source line "+key+"/"+reverse+"/"+h,L[cursor]===body);cursor++;consumed++;}
   if(kind===" "||kind===(reverse?"-":"+")){out.push(body);emitted++;}
  }
  i--;ok("unified counts "+key+"/"+reverse+"/"+h,consumed===count&&emitted===targetCount);h++;
 }
 out.push(...L.slice(cursor));return{text:out.join("\n")+"\n",hunks:h};
}
let hunks=0;const hunkCounts={};
for(const [i,a]of D.artifacts.entries()){
 const sec=sections[i],p=paths[a.key];ok("unified artifact path "+a.key,sec.startsWith("diff --git a/"+p+" b/"+p+"\n")&&sec.includes("--- a/"+p+"\n+++ b/"+p+"\n"));
 const f=applyPatch(B[a.key],sec,false,a.key),r=applyPatch(C[a.key],sec,true,a.key);
 ok("whole unified forward "+a.key,f.text===C[a.key]);ok("whole unified reverse "+a.key,r.text===B[a.key]);
 ok("unified same count "+a.key,f.hunks===r.hunks);hunks+=f.hunks;hunkCounts[a.key]=f.hunks;
}
ok("eighteen exact unified hunks",hunks===18&&same(hunkCounts,{producer:5,workflow:7,spec:1,decoder:5}));
function pyDefs(x){
 const lines=x.split("\n"),out={};
 for(let i=0;i<lines.length;i++){const m=/^def (\w+)\(/.exec(lines[i]);if(!m)continue;let j=i+1;while(j<lines.length&&(lines[j]===""||/^\s/.test(lines[j])))j++;out[m[1]]=lines.slice(i,j).join("\n");}
 return out;
}
const bp=pyDefs(B.producer),cp=pyDefs(C.producer);
ok("eighteen complete Python definitions",Object.keys(bp).length===18&&same(Object.keys(bp),Object.keys(cp)));
const unchangedPython=[];for(const name of Object.keys(bp)){if(name==="main")continue;ok("complete unchanged Python "+name,bp[name]===cp[name]);unchangedPython.push(name);}
let normalizedMain=cp.main;
for(const e of [...D.artifacts.find(a=>a.key==="producer").edits].reverse()){
 if(!normalizedMain.includes(e.after))continue;
 ok("main replacement unique "+e.label,normalizedMain.split(e.after).length===2);
 normalizedMain=normalizedMain.replace(e.after,e.before);
}
ok("entire main identical after declared tag/prose reversal",normalizedMain===bp.main);
const pyClass=(x,name)=>{const a=x.indexOf("class "+name+"(");let b=x.indexOf("\n\n",a);return x.slice(a,b);};
for(const name of ["InspectionError","NoRedirect"])ok("unchanged Python class "+name,pyClass(B.producer,name)===pyClass(C.producer,name));
const pSelected=x=>x.slice(x.indexOf("SELECTED = ("),x.indexOf("\n\ndef capture_binding",x.indexOf("SELECTED = (")));
ok("whole original Python selection tuple exact",pSelected(B.producer)===pSelected(C.producer));
function jsBlocks(x){
 const ms=[...x.matchAll(/^function (\w+)\(/gm)],out={};
 for(let n=0;n<ms.length;n++){let end=n+1<ms.length?ms[n+1].index:x.indexOf("\nreturn Object.freeze(",ms[n].index);ok("JS block terminator "+ms[n][1],end>ms[n].index);out[ms[n][1]]=x.slice(ms[n].index,end);}
 return out;
}
const bj=jsBlocks(B.decoder),cj=jsBlocks(C.decoder);ok("nineteen decoder functions",Object.keys(bj).length===19&&same(Object.keys(bj),Object.keys(cj)));
const changedJS=["validateReceipt","parseHostedLog","originalReportBytes","derivedObserverBytes"],unchangedJS=[];
for(const name of Object.keys(bj)){
 if(changedJS.includes(name)){
  let normalized=cj[name];
  for(const e of [...D.artifacts.find(a=>a.key==="decoder").edits].reverse()){
   if(e.after.length>500||!normalized.includes(e.after))continue;
   normalized=normalized.replace(e.after,e.before);
  }
  ok("whole decoder function after declared fixed-outcome/tag reversal "+name,normalized===bj[name]);
 }else{ok("complete unchanged decoder "+name,bj[name]===cj[name]);unchangedJS.push(name);}
}
const framePrefix=x=>x.slice(x.indexOf("function parseHostedLog("),x.indexOf(' const receipt=U.strictJson',x.indexOf("function parseHostedLog(")));
ok("entire hosted framing/control prefix exact",framePrefix(B.decoder)===framePrefix(C.decoder)&&framePrefix(C.decoder).length>3000);
for(const name of ["LIMITS","SELECTED","ORDER","SHA1"]) {
 const re=new RegExp("^const "+name+"=.*$","m");
 ok("whole decoder constant unchanged "+name,re.exec(B.decoder)?.[0]===re.exec(C.decoder)?.[0]&&!!re.exec(C.decoder));
}
const s=JSON.parse(C.spec),bs=JSON.parse(B.spec);
ok("decoder exact fixed pending spec",same(JSON.parse(/^const FIXED_SPEC=(.*);$/m.exec(C.decoder)[1]),s));
function pyLiteral(x){let out="",quoted=false,escape=false;for(let i=0;i<x.length;){const c=x[i];if(quoted){out+=c;i++;if(escape)escape=false;else if(c==="\\")escape=true;else if(c==='"')quoted=false;continue;}if(c==='"'){quoted=true;out+=c;i++;continue;}const m=/^(True|False|None)\b/.exec(x.slice(i));if(m){out+={True:"true",False:"false",None:"null"}[m[1]];i+=m[1].length;}else{out+=c;i++;}}ok("Python literal closed",!quoted);return JSON.parse(out);}
const fixed=pyLiteral(/FIXED = (\{[\s\S]*?\n\})\n\ndef validate_spec/.exec(C.producer)[1]),fixedExpected={...s};delete fixedExpected.ready;delete fixedExpected.original_full_job_log;
ok("producer exact fixed validation fields",same(fixed,fixedExpected));
const pCan=JSON.parse(/CANONICAL_SOURCES = (\{[\s\S]*?\n\})\n\nclass/.exec(C.producer)[1]),canonical=JSON.parse(/^const CANONICAL=(.*);$/m.exec(C.decoder)[1]),oldCanonical=JSON.parse(/^const CANONICAL=(.*);$/m.exec(B.decoder)[1]);
ok("thirteen complete source pins",Object.keys(pCan).length===13&&Object.keys(canonical).length===13);
ok("producer decoder source pins agree",same(pCan,Object.fromEntries(Object.entries(canonical).map(([p,id])=>[p,id.git_blob]))));
let sourceBytes=0,unchangedPins=0;
for(const [path,id]of Object.entries(canonical)){
 const raw=I.sources[path],computed=H.identity(raw),row=I.sourceRows.find(x=>x.path===path);
 ok("full current source rehash "+path,computed.git_blob===id.git_blob&&computed.size_bytes===id.bytes&&computed.sha256===id.sha256);
 ok("actual narrow source tuple "+path,!!row&&row.type==="file"&&row.sha===id.git_blob&&row.size===id.bytes);
 sourceBytes+=computed.size_bytes;if(same(oldCanonical[path],id))unchangedPins++;
}
ok("exact current source closure total",sourceBytes===511731&&unchangedPins===10);
ok("same controller and plugin",canonical["addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java"].git_blob==="9c03297a85015a7ebb4d254cb79bd24179e1bca1"&&canonical["addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailProtocolObservationPlugin.java"].git_blob==="69947259eb21e97670531d2ce70f5a6081900d31");
ok("new helper and mixin pins only",canonical["addon/src/clientTest/java/com/huntersandgates/test/client/RailPassengerProtocolObservation.java"].git_blob==="82befc2dcc658bed7f300a4f5a72642295687cb1"&&canonical["addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailNativeProtocolObservationMixin.java"].git_blob==="87b2b8dc610abf87df364d934b1272f2353c27ba");
ok("executed diagnostic workflow pinned",canonical[s.source_workflow].git_blob==="5edc59260b60c10c67cfd71adde8630f5ed07acc");
const w=C.workflow,step=w.indexOf("      - name: Preserve complete original report, retained watchdog and whole observer section\n"),marker="        run: |\n",start=w.indexOf(marker,step)+marker.length,end=w.indexOf("      - name: Retain complete original ferry ZIP",start);
ok("workflow producer embedding bounds",step>=0&&start>step&&end>start);
const embedded=w.slice(start,end).split("\n").map(line=>line.startsWith("          ")?line.slice(10):line).join("\n");
ok("whole embedded producer exact",embedded===C.producer);
ok("whole workflow external spec exact",same(JSON.parse(/TERMINAL_SPEC_JSON: >-\n        (.+)\n/.exec(w)[1]),s));
ok("distinct helper branch and path",w.includes("branches: ['"+s.helper_branch+"']")&&s.helper_branch==="diagnostic/phase6-ferry-clamp-originals-20261205"&&D.helper_workflow===".github/workflows/phase6-ferry-clamp-originals.yml");
ok("ready remains false throughout",s.ready===false&&D.ready===false);
for(const token of ["timeout-minutes: 15","permissions:\n  contents: read\n  actions: read","cancel-in-progress: false","retention-days: 90","persist-credentials: false","fetch-depth: 1","path: ferry-current-visit-originals/"])
 ok("whole original workflow gate "+token,w.includes(token)&&B.workflow.includes(token));
ok("only one original ZIP call",C.producer.split('zip_identity = download_original(OUT / "original.zip")').length===2);
ok("original archive bounds exact",C.producer.includes("MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512"));
ok("receipt and aggregate limits exact",C.producer.includes('require(len(summary_raw) <= 1 << 20, "Inspection receipt exceeds portable bound")')&&C.producer.includes("PORTABLE_TOTAL = 4 << 20"));
const selected=JSON.parse(/^const SELECTED=(.*);$/m.exec(C.decoder)[1]);
ok("only original report and conditional watchdog selections",same(selected,[["result.json","original-result.json.gz",16777216,"original_report",null],["diagnostic-watchdog-modern-smoke.txt","original-watchdog-modern-smoke.txt",1048576,"original_watchdog",null]]));
ok("same whole original parent and generic replay",cp.derive_protocol_export===bp.derive_protocol_export&&cj.replayWholeSection===bj.replayWholeSection&&cp.derive_protocol_export.includes('document["section"] = original[key]')&&cp.derive_protocol_export.includes('key = "native_rail_protocol_observation"'));
ok("original failure-status Boolean remains factual",C.producer.includes('result_summary["failure_status_matches"] = original.get("status") == "failed"')&&C.decoder.includes('summary.failure_status_matches===(report.status==="failed")'));
ok("both former failure-only receipt checks spec-bound",C.decoder.includes("r.original_job_conclusion===s.job_conclusion")&&C.decoder.includes("scope.original_job===s.job_conclusion")&&!C.decoder.includes('original_job_conclusion==="failure"')&&!C.decoder.includes('scope.original_job==="failure"'));
ok("exact neutral paired receipt tag",C.producer.includes('"kind": "original_ferry_clamp_report_custody_only"')&&C.decoder.includes('r.kind==="original_ferry_clamp_report_custody_only"'));
ok("exact neutral paired transport tag",C.decoder.split("verified_original_ferry_clamp_report_transport").length===4&&!C.decoder.includes("verified_original_failed_ferry"));
ok("no inferred acceptance in unchanged transport",C.producer.includes('"native_acceptance_granted": False')&&C.decoder.includes("native_acceptance_granted:false")&&C.decoder.includes('r.native_acceptance_granted===false'));
ok("unchanged strict utility and gzip dependencies",C.decoder.includes('utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"')&&C.decoder.includes('gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"'));
function diff(a,b,path="",out=[]){if(same(a,b))return out;if(a&&b&&typeof a==="object"&&typeof b==="object"){for(const k of new Set([...Object.keys(a),...Object.keys(b)]))diff(a[k],b[k],path?path+"."+k:k,out);}else out.push(path);return out;}
const allowed=["source_commit","source_tree","event_head","source_parent","source_branch","source_workflow","run_id","run_conclusion","job_id","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256","helper_branch","helper_parent","original_full_job_log.git_blob","original_full_job_log.bytes","original_full_job_log.sha256","original_full_job_log.retrieval_receipt_blob"];
ok("only twenty fixed metadata leaf changes",same(diff(bs,s).sort(),allowed.sort()));
const metadataPins={terminal:"2557e542ff37dae347777d79f4c511da270182a0",artifact:"757f4693a083228619df4102eea05e4388ac17de",custody:"1faee4612e544ddf97dc04977249024a61e5a421",sourceBinding:"2e828120be2bd9151ad338b7475a164a7d13943a"};
const parsed={};for(const [k,id]of Object.entries(metadataPins)){ok("saved immutable metadata "+k,H.blob(I.metadata[k])===id);parsed[k]=JSON.parse(I.metadata[k]);}
const run=parsed.terminal.run,job=(parsed.terminal.jobs.jobs||parsed.terminal.jobs).find(x=>x.id===s.job_id),artifact=parsed.artifact.artifacts.artifacts.find(x=>x.id===s.artifact_id);
ok("actual source commit tree and ordered parent",I.commit.sha===s.source_commit&&I.commit.tree.sha===s.source_tree&&same(I.commit.parents.map(p=>p.sha),[s.source_parent]));
ok("original and helper roles remain push source",s.source_commit===s.event_head&&s.source_event==="push"&&s.source_role==="push_head"&&s.helper_parent===s.source_commit);
ok("actual original successful terminal run",run.id===s.run_id&&run.run_attempt===s.run_attempt&&run.status==="completed"&&run.conclusion===s.run_conclusion&&run.conclusion==="success"&&run.event===s.source_event&&run.head_sha===s.event_head&&run.head_branch===s.source_branch&&run.path===s.source_workflow);
ok("actual original successful terminal job",job.id===s.job_id&&job.run_id===s.run_id&&job.name===s.job_name&&job.status==="completed"&&job.conclusion===s.job_conclusion&&job.conclusion==="success");
for(const n of [7,8,9,10])ok("actual saved original step success "+n,job.steps.find(x=>x.number===n)?.conclusion==="success");
ok("actual unexpired original artifact identity",artifact.id===s.artifact_id&&artifact.name===s.artifact_name&&artifact.size_in_bytes===s.artifact_bytes&&artifact.digest==="sha256:"+s.artifact_sha256&&artifact.expired===false&&artifact.workflow_run.id===s.run_id&&artifact.workflow_run.head_sha===s.event_head&&artifact.workflow_run.head_branch===s.source_branch);
ok("saved artifact acquisition state distinct",parsed.artifact.original_zip_requests===0);
const custody=parsed.custody;
ok("original log provenance exact without log request",custody.run_id===s.run_id&&custody.job_id===s.job_id&&custody.source_commit===s.source_commit&&custody.source_tree===s.source_tree&&custody.original.git_blob===s.original_full_job_log.git_blob&&custody.original.size_bytes===s.original_full_job_log.bytes&&custody.original.sha256===s.original_full_job_log.sha256&&custody.full_git_readback_exact===true&&custody.retry_allowed===false);
ok("producer never uses saved log pointer as acquisition",!C.producer.includes("original_full_job_log")&&!C.producer.includes("/logs"));
ok("root source receipt agrees",parsed.sourceBinding.source===s.source_commit&&parsed.sourceBinding.tree===s.source_tree&&same(parsed.sourceBinding.ordered_parents,[s.source_parent])&&parsed.sourceBinding.actual_run===s.run_id&&parsed.sourceBinding.actual_job===s.job_id);
new Function("return ("+C.decoder.trim()+");");
ok("decoder syntax compilation only",true);
return {schema:1,kind:"fixed_fbb_success_ferry_reader_static_preservation_proof",result:"PASS",checks:checks.length,check_labels:checks,artifact_identities:Object.fromEntries(Object.keys(frozen).map(k=>[k,H.identity(C[k])])),baseline_identities:Object.fromEntries(Object.keys(baseline).map(k=>[k,H.identity(B[k])])),derivation:H.identity(I.derivation),patch:H.identity(I.patch),indexed_spans:spans,unified_hunks:hunks,complete_unchanged_python:unchangedPython,complete_unchanged_js:unchangedJS,complete_framing_prefix:H.identity(framePrefix(C.decoder)),current_source_count:13,current_source_bytes:sourceBytes,unchanged_source_pins:unchangedPins,metadata_identities:Object.fromEntries(Object.keys(metadataPins).map(k=>[k,H.identity(I.metadata[k])])),ready:false,original_requests:0,factory_invoked:false,actual_or_synthetic_reader_log_parsed:false,limitations:["Pure static whole-source/metadata reconstruction; no Python/JVM/native execution and no accepted transport example.","Only two outcome predicates changed from literal failure to the exact fixed specification's job conclusion. Neutral receipt/result tags are paired; no acceptance is inferred.","Original report bytes and status remain authoritative; failure_status_matches keeps its original Boolean meaning.","Saved log custody is independently rehashed; the complete 1,694,498-byte original job log was not fetched or rehashed by this author.","The saved metadata snapshot had no original ZIP request. Root owns future one-shot budget, ready-only fill, concrete source tree and hosted result binding.","Missing, oversized, aggregate-omitted, stale and strict-parse-unavailable fields remain explicit. Success does not guarantee future member or observation presence."]};
})
