function checkEd600JourneyReaderPair(G,I){
"use strict";
const checks=[];function ok(label,pass,detail){checks.push({label,ok:!!pass,...(detail===undefined?{}:{detail})});if(!pass)throw Error(label);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));}
const pins={producer:"485469de463d32850503f3a17e6bd266317984d3",workflow:"ac07306dc94be5060717cc6e26f805c809f8e998",spec:"15649d229b66ad2bf8e66f6e0d412489633b39f7",decoder:"ea0a08d92d107a94302e3d1e6055b6cd97defea4",baseline_producer:"664dd8e89578aed3ddc2db70605c567f5f456da3",baseline_workflow:"48cbcf3410e9686365fd71986a66728c17f0694f",baseline_spec:"6728b330d09787e97211c6335489f6ae87dd4c14",baseline_decoder:"69d6530cba77a84ca5b676af1a0f1d20f46366f0",derivation:"9f3a1676a438c713a09b0e15111212d717baed05",patch:"e4115f106353347b82820967a3f429f46963bd26",source_closure:"b359d22684d118b39baa04b1d89cef6308fb0311",source_binding:"55ee9b731f71cfbc1a10db2fd996241a148b3d65",contract:"2280fb13a2cb11ebb01e107d8a9cbecb225151a4",artifact_metadata:"e473fdf20c9857e0e633a40f0f3dff9f7b34b389",terminal:"c4151ed4ff8ec067f019b8f85d461bfc2d49ccc9",original_custody:"9662fd576c2500cf44bedb23cb29b131064e4df8"};
const identities={};for(const[k,sha]of Object.entries(pins)){identities[k]=G.identity(I[k]);ok("complete immutable body "+k,identities[k].git_blob===sha);}
const D=JSON.parse(I.derivation),S=JSON.parse(I.spec),BS=JSON.parse(I.baseline_spec),closure=JSON.parse(I.source_closure),C=JSON.parse(I.contract);
const spans={producer:4,workflow:5,spec:1,decoder:3},hunks={producer:4,workflow:6,spec:1,decoder:2};
ok("four exact artifacts fixed source and pending helper",same(D.artifacts.map(a=>a.key),Object.keys(spans))&&D.ready===false&&D.source_commit===S.source_commit&&D.helper_parent===S.source_commit&&D.helper_workflow===".github/workflows/phase6-journey-vehicle-ticking-originals.yml");
const reversals=[];
for(const a of D.artifacts){
 let current=I["baseline_"+a.key];ok(a.key+" base/candidate complete identities",same(G.identity(current),a.base)&&same(G.identity(I[a.key]),a.candidate));ok(a.key+" span count",a.edits.length===spans[a.key]);
 for(let n=0;n<a.edits.length;n++){const e=a.edits[n];ok(a.key+" forward span "+n,e.index===n&&Number.isInteger(e.index_utf16)&&e.index_utf16>=0&&current.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);current=current.slice(0,e.index_utf16)+e.after+current.slice(e.index_utf16+e.before.length);}
 ok(a.key+" complete indexed forward",current===I[a.key]);
 for(let n=a.edits.length-1;n>=0;n--){const e=a.edits[n];ok(a.key+" reverse span "+n,current.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);current=current.slice(0,e.index_utf16)+e.before+current.slice(e.index_utf16+e.after.length);}
 ok(a.key+" complete indexed reverse",current===I["baseline_"+a.key]);reversals.push({key:a.key,path:a.path,indexed_spans:a.edits.length});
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

const patches=parsePatch(I.patch);ok("four exact unified paths",same(patches.map(p=>p.path),D.artifacts.map(a=>a.path)));
for(let i=0;i<patches.length;i++){const a=D.artifacts[i],p=patches[i];ok(a.key+" unified hunk count",p.hunks.length===hunks[a.key]);ok(a.key+" complete unified forward",applyPatch(I["baseline_"+a.key],p.hunks,false)===I[a.key]);ok(a.key+" complete unified reverse",applyPatch(I[a.key],p.hunks,true)===I["baseline_"+a.key]);reversals[i].unified_hunks=p.hunks.length;}
const de=D.artifacts.find(a=>a.key==="decoder").edits;
ok("decoder changes only comment FIXED_SPEC CANONICAL declarations",de.length===3&&de[0].before.startsWith("/* Pure V8")&&de[0].after.startsWith("/* Pure V8")&&de[0].before===I.baseline_decoder.split("\n")[0]&&de[0].after===I.decoder.split("\n")[0]&&de[1].before.startsWith("const FIXED_SPEC=")&&de[1].after.startsWith("const FIXED_SPEC=")&&de[2].before.startsWith("const CANONICAL=")&&de[2].after.startsWith("const CANONICAL="));
const suffix=I.decoder.slice(I.decoder.indexOf("const SELECTED=")),baseSuffix=I.baseline_decoder.slice(I.baseline_decoder.indexOf("const SELECTED="));
ok("complete24192-byte SELECTED-through-footer executable suffix exact",suffix===baseSuffix&&G.identity(suffix).size_bytes===24192);
function jsSegments(s){const starts=[...s.matchAll(/^function (\w+)\(/gm)],out={};for(let i=0;i<starts.length;i++)out[starts[i][1]]=s.slice(starts[i].index,i+1<starts.length?starts[i+1].index:s.length);return out;}
const js=jsSegments(I.decoder),bjs=jsSegments(I.baseline_decoder),functionProof=[];
ok("nineteen complete named decoder segments",Object.keys(js).length===19&&same(Object.keys(js),Object.keys(bjs)));
for(const[k,v]of Object.entries(js)){ok("unchanged complete decoder segment "+k,v===bjs[k]);functionProof.push({name:k,...G.identity(v)});}
function pyBodies(s){const l=s.split("\n"),out={};for(let i=0;i<l.length;i++){const m=/^def (\w+)\(/.exec(l[i]);if(!m)continue;let j=i+1;while(j<l.length&&(l[j]===""||/^\s/.test(l[j])))j++;out[m[1]]=l.slice(i,j).join("\n")+"\n";}return out;}
const py=pyBodies(I.producer),bpy=pyBodies(I.baseline_producer);ok("all18 producer definitions retained",Object.keys(py).length===18&&same(Object.keys(py),Object.keys(bpy)));
for(const[k,v]of Object.entries(py))if(k!=="main")ok("unchanged complete inherited Python function "+k,v===bpy[k]);
const mainEdit=D.artifacts.find(a=>a.key==="producer").edits[3];
ok("whole main function only current episode prose changed",py.main.replace(mainEdit.after,mainEdit.before)===bpy.main);
const fixed=s=>JSON.parse(s.match(/^const FIXED_SPEC=(.*);$/m)[1]),canonical=s=>JSON.parse(s.match(/^const CANONICAL=(.*);$/m)[1]);
const canon=canonical(I.decoder),oldCanon=canonical(I.baseline_decoder),pyCanon=JSON.parse(I.producer.match(/^CANONICAL_SOURCES = (\{[\s\S]*?\n\})$/m)[1]);
ok("whole pending FIXED_SPEC equals standalone",same(fixed(I.decoder),S)&&same(fixed(I.baseline_decoder),BS)&&S.ready===false);
ok("producer and decoder exact21 source map",Object.keys(canon).length===21&&same(Object.fromEntries(Object.entries(canon).map(([p,id])=>[p,id.git_blob])),pyCanon));
const pf=JSON.parse(I.producer.match(/^FIXED = (\{[\s\S]*?\n\})$/m)[1].replace(/\bTrue\b/g,"true").replace(/\bFalse\b/g,"false").replace(/\bNone\b/g,"null"));
ok("every producer fixed scalar matches exact standalone spec",Object.keys(pf).every(k=>same(pf[k],S[k]))&&Object.keys(pf).length===Object.keys(S).length-2);
const env=I.workflow.match(/^      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)$/m);ok("complete compact workflow spec JSON identical",!!env&&same(JSON.parse(env[1]),S));
const begin=I.workflow.indexOf("          "+I.producer.split("\n")[0]),end=I.workflow.indexOf("      - name: Retain complete original journey ZIP",begin);
ok("whole embedded producer exact",begin>0&&end>begin&&I.workflow.slice(begin,end).split("\n").map(l=>l.startsWith("          ")?l.slice(10):l).join("\n")===I.producer);
const sc=JSON.parse(I.source_commit);ok("fresh actual original commit tree and sole parent",sc.sha===S.source_commit&&sc.tree.sha===S.source_tree&&same(sc.parents.map(p=>p.sha),[S.source_parent]));
const actual=new Map(),directories=[];
for(let n=0;n<7;n++){const raw=I["directory"+n],rows=JSON.parse(raw);ok("fresh narrow source directory "+n,Array.isArray(rows)&&rows.length>0);for(const r of rows)if(Object.hasOwn(canon,r.path)){if(actual.has(r.path))throw Error("duplicate current source path");actual.set(r.path,r);}directories.push({key:"directory"+n,response_identity:G.identity(raw),scope:"Complete fresh narrow directory API; raw API text not separately uploaded by this peer."});}
const sourceProof=[];let changedIndex=0,oldSame=0;
for(const[path,id]of Object.entries(canon)){
 const row=actual.get(path),unchanged=oldCanon[path]&&same(oldCanon[path],id);ok("actual canonical path/hash/size "+path,row?.type==="file"&&row.sha===id.git_blob&&row.size===id.bytes);
 const rowProof={path,...id,actual_api:{type:row.type,sha:row.sha,size:row.size},unchanged_baseline_tuple:!!unchanged};
 if(unchanged)oldSame++;else{const body=I["changed_source"+changedIndex++],bid=G.identity(body);ok("fresh complete changed/new source "+path,same({bytes:bid.size_bytes,sha256:bid.sha256,git_blob:bid.git_blob},id));rowProof.fresh_full_body=bid;}
 sourceProof.push(rowProof);
}
ok("thirteen unchanged tuples and eight freshly rehashed changes/additions",actual.size===21&&oldSame===13&&changedIndex===8);
const closureMap=Object.fromEntries(closure.candidate_reader_pins.map(({path,...id})=>[path,id]));
ok("all21 declaration tuples agree complete author closure",same(closureMap,canon)&&closure.count===21&&closure.total_source_utf8_bytes===515280&&Object.values(canon).reduce((n,id)=>n+id.bytes,0)===515280&&closure.source_commit===S.source_commit&&closure.source_tree===S.source_tree&&same(closure.ordered_source_parents,[S.source_parent]));
ok("whole movement writer retains nested vehicle_ticking",I.changed_source0.includes('out.put("vehicle_ticking", JourneyVehicleTickingObservation.snapshot(w.step, w.stepNanos, now));'));
ok("whole parent key and recursive value replay preserved",py.derive_protocol_export.includes('key = "journey_movement_chunk_observation"')&&py.derive_protocol_export.includes('document["section"] = original[key]')&&js.replayWholeSection.includes('same(document.section,report[row.section_key])'));
const selectedLine=s=>s.match(/^const SELECTED=(.*);$/m)[0],orderLine=s=>s.match(/^const ORDER=(.*);$/m)[0],limitsLine=s=>s.match(/^const LIMITS=(.*);$/m)[0];
ok("complete selectors order and caps unchanged",selectedLine(I.decoder)===selectedLine(I.baseline_decoder)&&orderLine(I.decoder)===orderLine(I.baseline_decoder)&&limitsLine(I.decoder)===limitsLine(I.baseline_decoder));
ok("whole-section omission and strict parse refusal preserved",js.validateReceipt.includes('derived.reason==="derived_export_bound"')&&js.validateReceipt.includes('reason==="compressed_export_bound"')&&js.validateReceipt.includes('state:"strict_parse_unavailable"')&&js.parseHostedLog.includes('all_declared_exports_accounted_for:true'));
ok("fixed failure identity remains failure without inferred report acceptance",S.run_conclusion==="failure"&&S.job_conclusion==="failure"&&js.validateReceipt.includes('r.original_job_conclusion==="failure"')&&js.validateReceipt.includes('scope.original_job==="failure"')&&js.validateReceipt.includes('summary.failure_status_matches===(report.status==="failed")')&&js.parseHostedLog.includes("native_acceptance_granted:false"));
ok("strict/gzip dependency IDs unchanged",I.decoder.includes('utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"')&&I.decoder.includes('gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"')&&same(C.dependencies,{strict_utilities:"7852e040beff662ebf95dbcabb83d4003375c934",git_hash_helper:"28038afa3843be48e4a18ebed257a9790242d5a4",gzip32_wrapper:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a",pako:"1a98d5055b5c8a0c21914c063dfada51e235115f"}));
const T=JSON.parse(I.terminal),run=T.run,job=T.jobs.jobs.find(j=>j.id===S.job_id);
ok("saved exact terminal run failure binding",run.id===S.run_id&&run.run_attempt===S.run_attempt&&run.head_sha===S.source_commit&&run.event===S.source_event&&run.head_branch===S.source_branch&&run.path===S.source_workflow&&run.status==="completed"&&run.conclusion===S.run_conclusion);
ok("saved exact terminal job failure binding",job?.run_id===S.run_id&&job.name===S.job_name&&job.status==="completed"&&job.conclusion===S.job_conclusion);
ok("independent saved metadata actual native7failure strict8skipped",job.steps.find(s=>s.number===7)?.conclusion==="failure"&&job.steps.find(s=>s.number===8)?.conclusion==="skipped");
const A=JSON.parse(I.artifact_metadata),art=A.artifacts.artifacts.find(a=>a.id===S.artifact_id);
ok("saved exact unrequested artifact identity",A.original_zip_requests===0&&art?.name===S.artifact_name&&art.size_in_bytes===S.artifact_bytes&&art.digest==="sha256:"+S.artifact_sha256&&art.expired===false&&art.workflow_run.id===S.run_id&&art.workflow_run.head_sha===S.event_head&&art.workflow_run.head_branch===S.source_branch);
const custody=JSON.parse(I.original_custody);
ok("saved original log provenance only full identity",custody.owner==="/root"&&custody.run_id===S.run_id&&custody.job_id===S.job_id&&custody.source_commit===S.source_commit&&custody.full_git_readback_exact===true&&custody.retry_allowed===false&&same(custody.original,{size_bytes:S.original_full_job_log.bytes,sha256:S.original_full_job_log.sha256,git_blob:S.original_full_job_log.git_blob}));
ok("pending helper contract contains no invented candidate/run/log",C.ready===false&&C.helper.branch===S.helper_branch&&C.helper.workflow_path===D.helper_workflow&&same(C.helper.ordered_parents,[S.source_commit])&&["commit","tree","run_id","job_id","log_identity"].every(k=>C.helper[k]===null));
ok("actual episode prose attributes root observation and preserves prior-cause boundary",I.producer.includes("Root's saved ED600 log records a total deadline")&&I.producer.includes("without transferring the prior286 taxi-timeout cause")&&I.producer.includes('"original_steps": job.get("steps", [])'));
ok("unchanged retained fullZIP90day and no replay",I.workflow.includes("retention-days: 90")&&I.workflow.includes("cancel-in-progress: false")&&I.producer.includes('status": "not_requested", "executed": False'));
return JSON.stringify({schema:1,kind:"phase6_ed600_journey_reader_independent_decoder_pairing_proof",passed:true,checks_count:checks.length,checks,identities,reconstruction:reversals,decoder_change_scope:"Exactly three first-line-comment/FIXED_SPEC/CANONICAL spans; no executable decoder logic changed.",complete_unchanged_suffix:{from:"const SELECTED=",to:"end of decoder including final closure and LF",identity:G.identity(suffix)},complete_named_decoder_segments:functionProof,unchanged_python_functions:17,main_change_scope:"One current-episode explanatory string; complete remaining function bytes exact.",sources:sourceProof,source_binding:{actual_commit:sc.sha,actual_tree:sc.tree.sha,ordered_parents:sc.parents.map(p=>p.sha),fresh_commit_response:G.identity(I.source_commit),fresh_narrow_directories:directories,unchanged_tuple_count:13,fresh_changed_or_added_body_count:8,canonical_count:21},custody_boundary:{original_run:S.run_id,original_job:S.job_id,source:S.source_commit,artifact:S.artifact_id,original_steps_independently_saved:{native7:"failure",strict8:"skipped"},numbered_steps_not_new_decoder_gate:true,saved_job_summary_does_not_repeat_head_or_attempt:true,source_and_attempt_bound_by_saved_run:true,hosted_full_job_API_checks_remain_required:true,original_log_provenance_only:true},scope:"Static source/pairing/reversal/identity review. No decoder factory, accepted/synthetic log parser, native runtime, original log/ZIP, ref or launch was executed. Actual full report/watchdog availability, transported bytes, nested snapshot freshness and runtime meaning remain pending."},null,2)+"\n";
}
