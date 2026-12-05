function checkFbbReaderPair(G,I){
"use strict";
const checks=[];function ok(label,pass,detail){checks.push({label,ok:!!pass,...(detail===undefined?{}:{detail})});if(!pass)throw Error(label);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));}
const pins={producer:"3f42ea2e26be80877aeaca1b055c8fc53373f5d3",workflow:"532c7b84615f34b7098af559d4840612477f2f35",spec:"cc13faf9ecf39c52f5894336650122a4f5b63689",decoder:"755ecf538775e93305e257c54b5e5c50b7174224",baseline_producer:"b559dd772624301269aa3ca93fa6b7ba63a80620",baseline_workflow:"c62fbbdb7123db75e424b6a53d1512f50003634a",baseline_spec:"813a952af29d08803c6ce5a6ff522a6994b8fb70",baseline_decoder:"ab24c7792ca185731af94d8cbd5c90a5dbc3cc70",derivation:"79e5a095a1821d1ffc8df51f2e96a70a88e555ea",patch:"4a169fdd9fe16ca3bd8b938723348ee4edaa3a6d",artifact_metadata:"757f4693a083228619df4102eea05e4388ac17de",terminal:"2557e542ff37dae347777d79f4c511da270182a0",original_custody:"1faee4612e544ddf97dc04977249024a61e5a421",changed_helper:"82befc2dcc658bed7f300a4f5a72642295687cb1",changed_mixin:"87b2b8dc610abf87df364d934b1272f2353c27ba",changed_wrapper:"5edc59260b60c10c67cfd71adde8630f5ed07acc"};
const identities={};for(const[k,sha]of Object.entries(pins)){identities[k]=G.identity(I[k]);ok("complete immutable body "+k,identities[k].git_blob===sha);}
const D=JSON.parse(I.derivation),S=JSON.parse(I.spec),BS=JSON.parse(I.baseline_spec);
const counts={producer:7,workflow:6,spec:1,decoder:10},hunkCounts={producer:5,workflow:7,spec:1,decoder:5};
ok("exact four artifact derivation and readyfalse",same(D.artifacts.map(a=>a.key),Object.keys(counts))&&D.ready===false&&D.source_commit===S.source_commit&&D.helper_parent===S.source_commit&&D.helper_workflow===".github/workflows/phase6-ferry-clamp-originals.yml");
const reversals=[];
for(const a of D.artifacts){
 const before=I["baseline_"+a.key],after=I[a.key];
 ok(a.key+" complete identities agree derivation",same(G.identity(before),a.base)&&same(G.identity(after),a.candidate));
 ok(a.key+" exact indexed span count",a.edits.length===counts[a.key]);
 let current=before;
 for(let n=0;n<a.edits.length;n++){const e=a.edits[n];ok(a.key+" indexed forward span "+n,e.index===n&&Number.isInteger(e.index_utf16)&&e.index_utf16>=0&&current.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);current=current.slice(0,e.index_utf16)+e.after+current.slice(e.index_utf16+e.before.length);}
 ok(a.key+" whole indexed forward",current===after);
 for(let n=a.edits.length-1;n>=0;n--){const e=a.edits[n];ok(a.key+" indexed reverse span "+n,current.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);current=current.slice(0,e.index_utf16)+e.before+current.slice(e.index_utf16+e.after.length);}
 ok(a.key+" whole indexed reverse",current===before);reversals.push({key:a.key,path:a.path,indexed_spans:a.edits.length});
}
function parsePatch(raw){
 const lines=raw.split("\n");if(lines.pop()!=="")throw Error("patch terminal LF");const files=[];let i=0;
 while(i<lines.length){const f=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);if(!f||f[1]!==f[2])throw Error("patch file header");if(/^index /.test(lines[i]))i++;if(lines[i++]!=="--- a/"+f[1]||lines[i++]!=="+++ b/"+f[2])throw Error("patch path binding");const hunks=[];
  while(i<lines.length&&!lines[i].startsWith("diff --git ")){const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(lines[i++]);if(!h)throw Error("patch hunk header");const hunk={oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],lines:[]};while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){if(!/^[ +\-]/.test(lines[i]))throw Error("patch body marker");hunk.lines.push(lines[i++]);}hunks.push(hunk);
  }files.push({path:f[1],hunks});
 }return files;
}
function applyPatch(text,hunks,reverse){const input=text.split("\n");if(input.pop()!=="")throw Error("source terminal LF");const out=[];let pos=0;
 for(const original of hunks){const h=reverse?{oldStart:original.newStart,oldCount:original.newCount,newStart:original.oldStart,newCount:original.oldCount,lines:original.lines.map(s=>s[0]==="+"?"-"+s.slice(1):s[0]==="-"?"+"+s.slice(1):s)}:original;const start=h.oldCount===0?h.oldStart:h.oldStart-1;if(start<pos||start>input.length)throw Error("patch old offset");out.push(...input.slice(pos,start));pos=start;if(out.length!==(h.newCount===0?h.newStart:h.newStart-1))throw Error("patch new offset");let oldN=0,newN=0;for(const l of h.lines){const mark=l[0],body=l.slice(1);if(mark!=="+"&&input[pos++]!==body)throw Error("patch full context mismatch");if(mark!=="+")oldN++;if(mark!=="-"){out.push(body);newN++;}}if(oldN!==h.oldCount||newN!==h.newCount)throw Error("patch hunk counts");
 }out.push(...input.slice(pos));return out.join("\n")+"\n";
}
const patches=parsePatch(I.patch);ok("four exact unified patch paths",same(patches.map(p=>p.path),D.artifacts.map(a=>a.path)));
for(let i=0;i<patches.length;i++){const a=D.artifacts[i],p=patches[i];ok(a.key+" exact unified hunk count",p.hunks.length===hunkCounts[a.key]);ok(a.key+" complete unified forward",applyPatch(I["baseline_"+a.key],p.hunks,false)===I[a.key]);ok(a.key+" complete unified reverse",applyPatch(I[a.key],p.hunks,true)===I["baseline_"+a.key]);reversals[i].unified_hunks=p.hunks.length;}
function segments(s,kind){const re=kind==="js"?/^function ([A-Za-z_]\w*)\(/gm:/^def ([A-Za-z_]\w*)\(/gm;const ms=[...s.matchAll(re)],r={};for(let i=0;i<ms.length;i++)r[ms[i][1]]=s.slice(ms[i].index,i+1<ms.length?ms[i+1].index:s.length);return r;}
function pythonBodies(s){
 const lines=s.split("\n"),starts=[];let offset=0;
 for(let i=0;i<lines.length;i++){const m=/^def ([A-Za-z_]\w*)\(/.exec(lines[i]);if(m)starts.push({name:m[1],line:i,offset});offset+=lines[i].length+1;}
 const result={};for(const f of starts){let j=f.line+1;while(j<lines.length&&(lines[j]===""||/^\s/.test(lines[j])))j++;result[f.name]=lines.slice(f.line,j).join("\n")+(j<lines.length?"\n":"");}return result;
}
const oldJS=segments(I.baseline_decoder,"js"),newJS=segments(I.decoder,"js"),oldPY=pythonBodies(I.baseline_producer),newPY=pythonBodies(I.producer);
ok("nineteen complete top-level JS function segments",same(Object.keys(oldJS),Object.keys(newJS))&&Object.keys(oldJS).length===19);
const changedJS=["validateReceipt","parseHostedLog","originalReportBytes","derivedObserverBytes"],preservedJS=[];
for(const name of Object.keys(oldJS).filter(n=>!changedJS.includes(n))){ok("unchanged complete JS segment "+name,oldJS[name]===newJS[name]);preservedJS.push({name,identity:G.identity(oldJS[name])});}
ok("seventeen complete inherited producer function segments",Object.keys(oldPY).length===18&&same(Object.keys(oldPY),Object.keys(newPY))&&Object.keys(oldPY).filter(k=>k!=="main").every(k=>oldPY[k]===newPY[k]));
function once(s,a,b){if(s.split(a).length!==2)throw Error("single span required "+a);return s.replace(a,b);}
let receipt=newJS.validateReceipt;
for(const[a,b]of [
 ['r.kind==="original_ferry_clamp_report_custody_only"','r.kind==="original_failed_ferry_fresh_opening_report_custody_only"'],
 ['r.original_job_conclusion===s.job_conclusion','r.original_job_conclusion==="failure"'],
 ['"ORIGINAL_OUTCOME_NO_REPLAY"','"ORIGINAL_FAILURE_NO_REPLAY"'],
 ['scope.original_job===s.job_conclusion','scope.original_job==="failure"']
])receipt=once(receipt,a,b);
ok("complete receipt logic reverses after four exact label/conclusion edits",receipt===oldJS.validateReceipt);
for(const name of changedJS.filter(x=>x!=="validateReceipt"))ok("complete "+name+" reverses after sole neutral kind",once(newJS[name],"verified_original_ferry_clamp_report_transport","verified_original_failed_ferry_fresh_opening_report_transport")===oldJS[name]);
const parserPrefix=s=>s.slice(s.indexOf("function parseHostedLog("),s.indexOf(' return {schema:1,kind:',s.indexOf("function parseHostedLog(")));
const prefix=parserPrefix(I.decoder);ok("complete inner transport/control prefix unchanged",prefix.length>3000&&prefix===parserPrefix(I.baseline_decoder));
const constants=["LIMITS","SELECTED","ORDER","SHA1"];
for(const name of constants){const get=s=>s.split("\n").find(x=>x.startsWith("const "+name+"="));ok("exact decoder constant "+name,get(I.decoder)===get(I.baseline_decoder));}
const fixed=s=>JSON.parse(s.match(/^const FIXED_SPEC=(.*);$/m)[1]),canonical=s=>JSON.parse(s.match(/^const CANONICAL=(.*);$/m)[1]);
const C=canonical(I.decoder),BC=canonical(I.baseline_decoder);
ok("entire decoder FIXED_SPEC equals pending spec",same(fixed(I.decoder),S)&&same(fixed(I.baseline_decoder),BS));
ok("ready remains false and exact success pair",S.ready===false&&S.run_terminal_required===true&&S.run_conclusion==="success"&&S.job_conclusion==="success");
const env=I.workflow.match(/^      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)$/m);ok("whole compact workflow spec semantically identical",!!env&&same(JSON.parse(env[1]),S));
const start=I.workflow.indexOf("          "+I.producer.split("\n")[0]),end=I.workflow.indexOf("      - name: Retain complete original ferry ZIP",start);
ok("whole embedded producer exact",start>0&&end>start&&I.workflow.slice(start,end).split("\n").map(s=>s.startsWith("          ")?s.slice(10):s).join("\n")===I.producer);
const pyMap=JSON.parse(I.producer.match(/^CANONICAL_SOURCES = (\{[\s\S]*?\n\})$/m)[1]);
const pyFixed=JSON.parse(I.producer.match(/^FIXED = (\{[\s\S]*?\n\})$/m)[1].replace(/: True\b/g,": true").replace(/: False\b/g,": false"));
ok("all producer fixed fields equal exact spec with same JSON types",Object.entries(pyFixed).every(([k,v])=>same(v,S[k])&&typeof v===typeof S[k]));
ok("thirteen producer/decoder source paths and identities paired",Object.keys(C).length===13&&same(Object.keys(C).sort(),Object.keys(pyMap).sort())&&Object.entries(C).every(([path,id])=>pyMap[path]===id.git_blob));
const apiRows=[0,1,2,3].flatMap(n=>JSON.parse(I["directory"+n])),apiMap=new Map(apiRows.map(x=>[x.path,x]));
const sourceRows=[];for(const[path,id]of Object.entries(C)){const a=apiMap.get(path);ok("fresh immutable source path "+path,a?.type==="file"&&a.sha===id.git_blob&&a.size===id.bytes);sourceRows.push({path,...id});}
const changedPaths={
 "addon/src/clientTest/java/com/huntersandgates/test/client/RailPassengerProtocolObservation.java":"changed_helper",
 "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailNativeProtocolObservationMixin.java":"changed_mixin",
 ".github/workflows/phase6-ferry-native-floor-clamp-observation.yml":"changed_wrapper"
};
for(const[path,key]of Object.entries(changedPaths)){const id=G.identity(I[key]);ok("complete changed source triple "+key,same(C[path],{bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob}));}
const preserved=Object.keys(C).filter(p=>!changedPaths[p]);
ok("ten prior source triples remain byte-value exact",preserved.length===10&&preserved.every(p=>same(C[p],BC[p])));
ok("unchanged raw report status comparison remains a fact not a success gate",I.producer.includes('result_summary["failure_status_matches"] = original.get("status") == "failed"')&&I.decoder.includes('summary.failure_status_matches===(report.status==="failed")'));
ok("paired neutral receipt and three parser/accessor tags",I.producer.includes('"kind": "original_ferry_clamp_report_custody_only"')&&I.decoder.split("verified_original_ferry_clamp_report_transport").length===4&&!I.decoder.includes('original_job_conclusion==="failure"')&&!I.decoder.includes('scope.original_job==="failure"'));
ok("whole protocol/raw/gzip preservation source unchanged",oldPY.derive_protocol_export===newPY.derive_protocol_export&&oldJS.replayWholeSection===newJS.replayWholeSection&&oldJS.reportBytesFromFrame===newJS.reportBytesFromFrame&&oldJS.derivedSectionBytesFromFrame===newJS.derivedSectionBytesFromFrame&&oldJS.rawFrame===newJS.rawFrame);
ok("unchanged reader refusal and custody-only limits",I.decoder.includes("native_acceptance_granted:false")&&I.decoder.includes("original_zip_bytes_independently_verified_by_this_parser:false")&&I.workflow.includes("retention-days: 90")&&I.workflow.includes("cancel-in-progress: false"));
const commit=JSON.parse(I.source_commit),terminal=JSON.parse(I.terminal),artifactDoc=JSON.parse(I.artifact_metadata),custody=JSON.parse(I.original_custody);
const run=terminal.run,job=terminal.jobs.jobs.find(j=>j.id===S.job_id),artifact=artifactDoc.artifacts.artifacts.find(a=>a.id===S.artifact_id);
ok("actual source commit/tree and soleF174 parent",commit.sha===S.source_commit&&commit.tree.sha===S.source_tree&&same(commit.parents.map(x=>x.sha),[S.source_parent])&&S.source_parent==="f17427ed6250b529999c92a4d1f3759df0da42cc"&&S.helper_parent===S.source_commit&&S.event_head===S.source_commit);
ok("saved terminal exact push run identity and success",run.id===S.run_id&&run.run_attempt===S.run_attempt&&run.head_sha===S.event_head&&run.head_branch===S.source_branch&&run.path===S.source_workflow&&run.event===S.source_event&&run.status==="completed"&&run.conclusion===S.run_conclusion);
ok("saved exact successful job and two original successful steps",job?.id===S.job_id&&job.run_id===S.run_id&&job.name===S.job_name&&job.status==="completed"&&job.conclusion===S.job_conclusion&&job.steps.find(x=>x.number===7)?.conclusion==="success"&&job.steps.find(x=>x.number===8)?.conclusion==="success");
ok("saved unrequested artifact exact immutable metadata",artifactDoc.original_zip_requests===0&&artifact?.id===S.artifact_id&&artifact.name===S.artifact_name&&artifact.size_in_bytes===S.artifact_bytes&&artifact.digest==="sha256:"+S.artifact_sha256&&artifact.expired===false&&artifact.workflow_run.id===S.run_id&&artifact.workflow_run.head_sha===S.source_commit&&artifact.workflow_run.head_branch===S.source_branch);
ok("saved original log custody and complete identity bound without refetch",custody.run_id===S.run_id&&custody.job_id===S.job_id&&custody.source_commit===S.source_commit&&custody.source_tree===S.source_tree&&custody.full_git_readback_exact===true&&S.original_full_job_log.git_blob===custody.original.git_blob&&S.original_full_job_log.bytes===custody.original.size_bytes&&S.original_full_job_log.sha256===custody.original.sha256&&S.original_full_job_log.retrieval_receipt_blob===pins.original_custody);
const binding={source:{commit:commit.sha,tree:commit.tree.sha,ordered_parents:commit.parents.map(x=>x.sha)},spec:S,canonical_sources:sourceRows,original_metadata:{terminal_blob:pins.terminal,run:{id:run.id,head_sha:run.head_sha,event:run.event,run_attempt:run.run_attempt,status:run.status,conclusion:run.conclusion,path:run.path,head_branch:run.head_branch},job:{id:job.id,run_id:job.run_id,name:job.name,status:job.status,conclusion:job.conclusion,steps:job.steps.map(x=>({number:x.number,name:x.name,status:x.status,conclusion:x.conclusion}))},artifact_blob:pins.artifact_metadata,artifact,original_log_custody_blob:pins.original_custody},fresh_api_response_identities:Object.fromEntries(["source_commit","directory0","directory1","directory2","directory3"].map(k=>[k,G.identity(I[k])])),fresh_api_identity_scope:"Computed identities of fully read fresh narrow responses. These raw API response bodies are not individually uploaded by this peer; selected source tuples and complete saved terminal/artifact/custody blobs bind this scope."};
const proof={schema:1,kind:"fbb_original_reader_independent_decoder_pairing_proof",passed:true,checks_count:checks.length,checks,inputs:identities,reversals,counts:{indexed_spans:24,unified_hunks:18,unchanged_complete_js_segments:preservedJS.length,unchanged_complete_producer_segments:17,canonical_sources:13,prior_source_triples_unchanged:10,changed_source_bodies_rehashed:3},unchanged_js_segments:preservedJS,complete_parser_control_prefix:G.identity(prefix),source_binding:binding,scope:"Pure V8 source/text/hash comparison only. No decoder factory, parser, actual or synthetic hosted log, original artifact/log endpoint, native runtime or reference action was executed. Producer/custody semantic peer is complementary. Helper candidate/tree/run and original acquisition remain root-owned and pending."};
return JSON.stringify(proof,null,2)+"\n";
}