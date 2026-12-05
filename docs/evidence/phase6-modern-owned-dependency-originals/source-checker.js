(function verifyModern529Reader(H,I){
"use strict";
const checks=[];const ok=(label,value)=>{if(!value)throw Error(label);checks.push(label);};
const same=(a,b)=>{if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,k)=>same(v,b[k]));if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return same(x,y)&&x.every(k=>same(a[k],b[k]));};
const D=JSON.parse(I.derivation),B=I.base,C=I.current;
const baseline={producer:"b9986cad540290428010816872ecb997fa1be5d9",workflow:"c187a6f94c61a8fad18f4161ea6cc08980b026bb",spec:"a283539a9d169da0f93e1f3fc91cc4cbd57e0ab5",decoder:"42dbf4fcbbd9ec234f1cfdbd48aaef8d12b94abe"};
const frozen={producer:"57f18da563926eb7acc5fb3e2f556d0dfbc078b1",workflow:"974476edbad506bf5660adfd7ff35b74f14556bc",spec:"77bc51a96da8a9ab3e2bc8940952653bd0578f70",decoder:"e99e735bf318b61d19b876e76715b316e467e796"};
ok("four complete artifacts",D.artifacts.length===4&&same(D.artifacts.map(x=>x.key).sort(),Object.keys(frozen).sort()));
let spans=0;
for(const a of D.artifacts){
 ok("fixed baseline "+a.key,H.blob(B[a.key])===baseline[a.key]&&same(H.identity(B[a.key]),a.baseline));
 ok("fixed candidate "+a.key,H.blob(C[a.key])===frozen[a.key]&&same(H.identity(C[a.key]),a.candidate));
 let s=B[a.key];for(const [n,e]of a.edits.entries()){ok("forward original span "+a.key+"/"+n,Number.isSafeInteger(e.index_utf16)&&e.index_utf16>=0&&s.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);s=s.slice(0,e.index_utf16)+e.after+s.slice(e.index_utf16+e.before.length);spans++;}
 ok("whole indexed forward "+a.key,s===C[a.key]);
 for(const [n,e]of [...a.edits].reverse().entries()){ok("reverse candidate span "+a.key+"/"+n,s.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);s=s.slice(0,e.index_utf16)+e.before+s.slice(e.index_utf16+e.after.length);}
 ok("whole indexed reverse "+a.key,s===B[a.key]);
}
ok("exact14 indexed spans",spans===14);
ok("exact per-artifact span counts",same(Object.fromEntries(D.artifacts.map(a=>[a.key,a.edits.length])),{spec:1,producer:5,decoder:3,workflow:5}));
const paths={producer:"reader.py",workflow:"reader-workflow.yml",spec:"fixed-spec.json",decoder:"decoder.js"};
const sections=I.patch.split(/(?=^diff --git )/m).filter(Boolean);ok("four unified sections",sections.length===4);let hunks=0;
function applyPatch(src,section,reverse,key){
 const L=src.split("\n");ok("original LF "+key+"/"+reverse,L.pop()==="");
 const P=section.split("\n"),out=[];let cursor=0,h=0;
 for(let i=0;i<P.length;i++){
  if(!P[i].startsWith("@@"))continue;
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(P[i]);ok("unified header "+key+"/"+reverse+"/"+h,!!m);
  const start=Number(m[reverse?3:1]),count=Number(m[reverse?4:2]),targetCount=Number(m[reverse?2:4]);
  const at=count?start-1:start;ok("nonoverlap unified "+key+"/"+reverse+"/"+h,at>=cursor&&at<=L.length);out.push(...L.slice(cursor,at));cursor=at;
  let consumed=0,emitted=0;
  while(i+1<P.length&&!P[i+1].startsWith("@@")&&!P[i+1].startsWith("diff --git ")){
   const line=P[++i];if(line===""&&i===P.length-1)break;
   const kind=line[0],body=line.slice(1);ok("unified operation "+key+"/"+reverse+"/"+h,[" ","+","-"].includes(kind));
   if(kind===" "||kind===(reverse?"+":"-")){ok("unified exact source line "+key+"/"+reverse+"/"+h,L[cursor]===body);cursor++;consumed++;}
   if(kind===" "||kind===(reverse?"-":"+")){out.push(body);emitted++;}
  }i--;ok("unified counts "+key+"/"+reverse+"/"+h,consumed===count&&emitted===targetCount);h++;
 }
 out.push(...L.slice(cursor));return{text:out.join("\n")+"\n",hunks:h};
}
for(const [i,a]of D.artifacts.entries()){
 const sec=sections[i],p=paths[a.key];ok("unified artifact path "+a.key,sec.startsWith("diff --git a/"+p+" b/"+p+"\n")&&sec.includes("--- a/"+p+"\n+++ b/"+p+"\n"));
 const f=applyPatch(B[a.key],sec,false,a.key),r=applyPatch(C[a.key],sec,true,a.key);
 ok("whole unified forward "+a.key,f.text===C[a.key]);ok("whole unified reverse "+a.key,r.text===B[a.key]);ok("unified same count "+a.key,f.hunks===r.hunks);hunks+=f.hunks;
}
ok("nineteen full unified hunks",hunks===19);
function pyDefs(x){const lines=x.split("\n"),out={};for(let i=0;i<lines.length;i++){const m=/^def (\w+)\(/.exec(lines[i]);if(!m)continue;let j=i+1;while(j<lines.length&&(lines[j]===""||/^\s/.test(lines[j])))j++;out[m[1]]=lines.slice(i,j).join("\n");}return out;}
const bp=pyDefs(B.producer),cp=pyDefs(C.producer);ok("all Python definitions preserved",same(Object.keys(bp),Object.keys(cp)));
const exactFunctions=[];for(const name of Object.keys(bp)){if(name==="main")continue;ok("complete unchanged Python "+name,bp[name]===cp[name]);exactFunctions.push(name);}
let normalizedMain=cp.main;
for(const a of D.artifacts.find(a=>a.key==="producer").edits.filter(e=>e.label.endsWith("scope"))){ok("main metadata prose present "+a.label,normalizedMain.includes(a.after));normalizedMain=normalizedMain.replace(a.after,a.before);}
ok("main executable/control code exact after source prose reversal",normalizedMain===bp.main);
const noRedirect=x=>x.slice(x.indexOf("class NoRedirect("),x.indexOf("\nOPENER =",x.indexOf("class NoRedirect(")));
ok("complete NoRedirect definition exact",noRedirect(B.producer)===noRedirect(C.producer));
const selection=x=>x.slice(x.indexOf("SELECTED = ("),x.indexOf("\ndef export_frames",x.indexOf("SELECTED = (")));
ok("entire Python16 selector tuple exact",selection(B.producer)===selection(C.producer));
const decodeTail=x=>x.slice(x.indexOf("const SELECTED="));
ok("entire decoder SELECTED-through-footer byte exact",decodeTail(B.decoder)===decodeTail(C.decoder));
ok("all decoder executable functions unchanged",(decodeTail(C.decoder).match(/^function /gm)||[]).length===15);
const decoderLimits=x=>/^const LIMITS=(.*);$/m.exec(x)[0];
ok("whole original decoder limits unchanged",decoderLimits(B.decoder)===decoderLimits(C.decoder));
const logFixed=/^const FIXED_SPEC=(.*);$/m.exec(C.decoder);const canonical=JSON.parse(/^const CANONICAL=(.*);$/m.exec(C.decoder)[1]);
const s=JSON.parse(C.spec),bs=JSON.parse(B.spec);
ok("decoder fixed spec exact",same(JSON.parse(logFixed[1]),s));
function pyLiteral(x){let out="",quoted=false,escape=false;for(let i=0;i<x.length;){const c=x[i];if(quoted){out+=c;i++;if(escape)escape=false;else if(c==="\\")escape=true;else if(c==='"')quoted=false;continue;}if(c==='"'){quoted=true;out+=c;i++;continue;}const m=/^(True|False|None)\b/.exec(x.slice(i));if(m){out+={True:"true",False:"false",None:"null"}[m[1]];i+=m[1].length;}else{out+=c;i++;}}ok("Python literal closed",!quoted);return JSON.parse(out);}
const fixed=pyLiteral(/FIXED = (\{[\s\S]*?\n\})\n\ndef validate_spec/.exec(C.producer)[1]),expected={...s};delete expected.ready;
ok("producer exact fixed spec except ready",same(fixed,expected));
const pCan=JSON.parse(/CANONICAL_SOURCES = (\{[\s\S]*?\n\})\n\nclass/.exec(C.producer)[1]);
ok("nineteen canonical pins",Object.keys(canonical).length===19&&Object.keys(pCan).length===19);
ok("producer decoder canonical agreement",same(pCan,Object.fromEntries(Object.entries(canonical).map(([p,id])=>[p,id.git_blob]))));
const selected=JSON.parse(/^const SELECTED=(.*);$/m.exec(C.decoder)[1]);ok("exact sixteen selections",selected.length===16);
ok("complete original native XML remains selected",selected.some(x=>x[0]==="full-native.xml"&&x[1]==="original-full-native.xml.gz"&&x[2]===8388608&&x[4]==="utf8_xml"));
ok("original receipt and async original bounds",selected.find(x=>x[0]==="source.json")[2]===8388608&&selected.filter(x=>x[0].endsWith("-async-readiness.json")).every(x=>x[2]===32768)&&selected.filter(x=>x[0].endsWith("-landmark-failure-observation.json")).every(x=>x[2]===131072));
const w=C.workflow,step=w.indexOf("      - name: Preserve complete original Modern XML and async observations\n"),m="        run: |\n",start=w.indexOf(m,step)+m.length,end=w.indexOf("      - name: Retain complete original ZIP",start);
ok("embedded producer bounds",step>=0&&start>step&&end>start);
const embedded=w.slice(start,end).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n");
ok("whole producer embedding exact",embedded===C.producer);
ok("whole compact external spec exact",same(JSON.parse(/TERMINAL_SPEC_JSON: >-\n        (.+)\n/.exec(w)[1]),s));
ok("distinct helper path and branch",D.workflow_path===".github/workflows/phase6-modern-owned-dependency-originals.yml"&&D.proposed_branch===s.helper_branch&&w.includes("branches: ['"+s.helper_branch+"']"));
ok("ready remains false",s.ready===false);
for(const token of ["timeout-minutes: 15","permissions:\n  contents: read\n  actions: read","cancel-in-progress: false","retention-days: 90","persist-credentials: false","fetch-depth: 1","path: modern-async-original-inspection/"])ok("unchanged workflow gate "+token,w.includes(token)&&B.workflow.includes(token));
ok("API-only credentials declaration retained",w.includes("GH_TOKEN: "+"$"+"{{ github.token }}")&&w.includes("      - name: Preserve complete original Modern XML and async observations\n        shell: python {0}\n        env:\n"));
ok("original archive bound line exact",C.producer.includes("MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024"));
ok("receipt and aggregate limits exact",C.producer.includes('require(len(summary_raw) <= 1 << 20, "Inspection receipt exceeds portable bound")')&&C.producer.includes("PORTABLE_TOTAL = 4 << 20"));
ok("one original download call",C.producer.split('zip_identity = download_original(OUT / "original.zip")').length-1===1);
ok("unchanged gzip32 and utility bindings",C.decoder.includes('utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"')&&C.decoder.includes('gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"'));
function diff(a,b,path="",out=[]){if(same(a,b))return out;if(a&&b&&typeof a==="object"&&typeof b==="object"){for(const k of new Set([...Object.keys(a),...Object.keys(b)]))diff(a[k],b[k],path?path+"."+k:k,out);}else out.push(path);return out;}
const allowed=["source_commit","source_tree","event_head","base_commit","source_branch","source_workflow","run_id","job_id","artifact_id","artifact_name","artifact_bytes","artifact_sha256","helper_branch","helper_parent","original_full_job_log.retrieval_receipt_blob","original_full_job_log.scope","original_full_job_log.consumed_receipt_blob","source_parents.0","terminal_metadata_blob"];
const actualDiff=diff(bs,s).sort();ok("only19 declared spec leaves changed",same(actualDiff,allowed.sort()));
const run=I.terminal.run,job=(I.terminal.jobs.jobs||I.terminal.jobs).find(x=>x.id===s.job_id),artifact=I.artifactMetadata.artifacts.artifacts.find(x=>x.id===s.artifact_id);
ok("fixed actual source head tree parent",I.commit.sha===s.source_commit&&I.commit.tree.sha===s.source_tree&&same(I.commit.parents.map(x=>x.sha),s.source_parents)&&s.source_parents.length===1&&s.source_parents[0]===s.base_commit);
ok("actual source and helper role",s.source_commit===s.event_head&&s.helper_parent===s.source_commit&&s.source_checkout_role==="diagnostic_push_head");
ok("saved original run binding",run.id===s.run_id&&run.head_sha===s.event_head&&run.event===s.source_event&&run.path===s.source_workflow&&run.head_branch===s.source_branch&&run.run_attempt===1&&run.status==="completed"&&run.conclusion==="failure");
ok("saved original job binding",job&&job.run_id===s.run_id&&job.name===s.job_name&&job.status==="completed"&&job.conclusion==="failure");
for(const req of s.required_job_steps){const matches=job.steps.filter(x=>x.number===req.number);ok("saved exact original step "+req.number,matches.length===1&&Object.entries(req).every(([k,v])=>matches[0][k]===v));}
ok("saved original artifact binding",artifact&&artifact.name===s.artifact_name&&artifact.size_in_bytes===s.artifact_bytes&&artifact.digest==="sha256:"+s.artifact_sha256&&!artifact.expired&&artifact.workflow_run.id===s.run_id&&artifact.workflow_run.head_sha===s.event_head&&artifact.workflow_run.head_branch===s.source_branch);
ok("original ZIP unrequested at saved observation",I.artifactMetadata.artifact_body_requested===false&&I.artifactMetadata.original_zip_budget_consumed===false);
const f=I.retrievalFailure,l=s.original_full_job_log;
ok("corrected original log permanently unavailable",f.original_log_available===false&&f.requests===1&&f.budget_spent===true&&f.retry_allowed===false&&f.response_kind==="tool_error_text_not_a_job_log"&&f.error==="Transport closed");
ok("received114-byte error exactly preserved",same(H.identity(I.errorBody),f.received_response)&&H.identity(I.errorBody).size_bytes===114);
ok("no false original log identity",l.state==="retrieval_failed"&&l.git_blob===null&&l.bytes===null&&l.sha256===null&&l.endpoint_consumed===true&&l.retry_allowed===false&&l.original_request_count===1);
ok("corrected failure and consumed links",l.retrieval_receipt_blob===H.blob(I.retrievalFailureText)&&l.consumed_receipt_blob===f.consumed&&f.supersedes_incorrect_log_classification==="d19b214fa886faa039601a2007614d54be696dd4");
ok("nineteen fresh narrow path rows",I.actualRows.length===19);
for(const [path,id]of Object.entries(canonical)){
 const rows=I.actualRows.filter(x=>x.path===path);ok("actual source path "+path,rows.length===1&&rows[0].type==="file"&&rows[0].sha===id.git_blob&&rows[0].size===id.bytes);
 const body=I.sourceBodies[path],found=H.identity(body);ok("full original source bytes "+path,found.size_bytes===id.bytes&&found.sha256===id.sha256&&found.git_blob===id.git_blob);
}
const sourceChanges=I.sourceMap.source_changes;ok("exact four current observer changes",sourceChanges.length===4);
for(const row of sourceChanges)ok("current changed source "+row.path,canonical[row.path]?.git_blob===row.candidate.git_blob);
const oldCan=JSON.parse(/^const CANONICAL=(.*);$/m.exec(B.decoder)[1]);
const unchanged=Object.keys(oldCan).filter(p=>same(oldCan[p],canonical[p])),replaced=Object.keys(oldCan).filter(p=>canonical[p]&&!same(oldCan[p],canonical[p])),removed=Object.keys(oldCan).filter(p=>!canonical[p]),added=Object.keys(canonical).filter(p=>!oldCan[p]);
ok("exact source closure delta",unchanged.length===14&&replaced.length===3&&removed.length===1&&added.length===2);
return{schema:1,kind:"modern529_fixed_original_reader_static_proof",passed:true,checks_passed:checks.length,checks,artifact_identities:Object.fromEntries(Object.keys(C).map(k=>[k,H.identity(C[k])])),baselines:Object.fromEntries(Object.keys(B).map(k=>[k,H.identity(B[k])])),indexed_spans:spans,unified_hunks:hunks,unchanged_complete_python_definitions:exactFunctions,unchanged_decoder_suffix:H.identity(decodeTail(C.decoder)),unchanged_decoder_functions:15,source_closure_delta:{unchanged,replaced,removed,added},source_pin_count:19,original_selector_count:16,changed_spec_leaves:actualDiff,source_commit:s.source_commit,source_tree:s.source_tree,source_parents:s.source_parents,helper_parent:s.helper_parent,source_only_bindings:true,decoder_factory_executed:false,accepted_log_tests:0,original_requests:0,native_or_jvm_runs:0,scope:"Pure immutable-text/hash/full reconstruction/source-metadata checks. No hosted execution, reader factory, accepted/fabricated transport fixture, original endpoint, ref or qualification."};
})