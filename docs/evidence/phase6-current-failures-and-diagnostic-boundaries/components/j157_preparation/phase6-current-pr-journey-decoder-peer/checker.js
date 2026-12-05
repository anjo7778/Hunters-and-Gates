function peerCurrentPrJourney(G,input,manifestRaw,contractRaw){
"use strict";
const checks=[];function ck(v,n){if(!v)throw Error("JOURNEY_PAIR_PEER:"+n);checks.push(n);}
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b),id=t=>G.identity(t);
ck(G.blob(manifestRaw)==="658f3d316c7585a5d446d15542c1ca1a1e8e3dd5","authenticated input manifest");
const manifest=JSON.parse(manifestRaw),src=n=>input[manifest.inputs[n].git_blob],json=n=>JSON.parse(src(n));
let totalBytes=0;
ck(Object.keys(manifest.inputs).length===48,"48 complete inputs");
for(const[n,v]of Object.entries(manifest.inputs)){ck(typeof input[v.git_blob]==="string","input present "+n);ck(eq(id(input[v.git_blob]),v),"whole input identity "+n);totalBytes+=v.size_bytes;}
const deriv=json("derivation"),counts={producer:9,decoder:5,workflow:6,spec:1},roundTrips=[];
ck(deriv.files.length===4,"four derivation files");
for(const f of deriv.files){
 const b=src("base."+f.name),c=src("candidate."+f.name);ck(eq(id(b),f.base)&&eq(id(c),f.candidate),"indexed full identities "+f.name);ck(f.edits.length===counts[f.name]&&f.edit_count===counts[f.name],"indexed count "+f.name);
 let t=b;
 for(let i=0;i<f.edits.length;i++){const e=f.edits[i];ck(Number.isInteger(e.at)&&e.at>=0&&t.slice(e.at,e.at+e.before.length)===e.before,"indexed forward "+f.name+" "+i);t=t.slice(0,e.at)+e.after+t.slice(e.at+e.before.length);}
 ck(t===c,"indexed whole forward "+f.name);
 for(let i=f.edits.length-1;i>=0;i--){const e=f.edits[i];ck(t.slice(e.at,e.at+e.after.length)===e.after,"indexed reverse "+f.name+" "+i);t=t.slice(0,e.at)+e.before+t.slice(e.at+e.after.length);}
 ck(t===b,"indexed whole reverse "+f.name);roundTrips.push({name:f.name,spans:f.edits.length,base:f.base,candidate:f.candidate});
}
const pl=src("patch").split("\n");ck(pl.pop()==="","patch final LF");let at=0;const parts=[];
while(at<pl.length){
 const h=/^--- a\/(producer\.py|workflow\.yml|spec\.json|decoder\.js)$/.exec(pl[at++]);ck(!!h,"patch original header "+at);const name=h[1];ck(pl[at++]==="+++ b/"+name,"patch current header "+name);const hunks=[];
 while(at<pl.length&&!pl[at].startsWith("--- ")){
  const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@$/.exec(pl[at++]);ck(!!m,"patch hunk header "+name+" "+at);const body=[];
  while(at<pl.length&&!pl[at].startsWith("@@ ")&&!pl[at].startsWith("--- ")){const row=pl[at++];ck(row.length>0&&" +-".includes(row[0]),"patch line prefix "+at);body.push(row);}
  const a=body.filter(x=>x[0]!=="+").map(x=>x.slice(1)),b=body.filter(x=>x[0]!=="-").map(x=>x.slice(1));ck(a.length===Number(m[2]??1)&&b.length===Number(m[4]??1),"patch old and new counts "+name+" "+hunks.length);hunks.push({oldAt:Number(m[1])-1,newAt:Number(m[3])-1,old:a,now:b});
 }parts.push({name,hunks});
}
ck(parts.length===4&&new Set(parts.map(p=>p.name)).size===4,"four unique patch files");const hunkCounts={};
for(const p of parts){
 const n=p.name.split(".")[0],b=src("base."+n),c=src("candidate."+n);
 function replay(t,reverse){const ls=t.split("\n");ck(ls.pop()==="","patch source LF "+n+" "+reverse);let cursor=0;const out=[];for(const h of p.hunks){const i=reverse?h.newAt:h.oldAt,from=reverse?h.now:h.old,to=reverse?h.old:h.now;ck(i>=cursor&&eq(ls.slice(i,i+from.length),from),"patch exact literal "+n+" "+reverse+" "+i);out.push(...ls.slice(cursor,i),...to);cursor=i+from.length;}out.push(...ls.slice(cursor));return out.join("\n")+"\n";}
 ck(replay(b,false)===c&&replay(c,true)===b,"patch whole both ways "+n);hunkCounts[n]=p.hunks.length;
}
ck(eq(hunkCounts,{producer:8,workflow:11,spec:1,decoder:3}),"23 unified hunks");
const dec=src("candidate.decoder"),base=src("base.decoder"),prod=src("candidate.producer"),wf=src("candidate.workflow"),spec=json("candidate.spec");
function constant(t,n){const m=t.match(new RegExp("^const "+n+"=(\\{[^\\n]+\\});$","m"));ck(!!m,"literal JSON "+n);return JSON.parse(m[1]);}
const fixed=constant(dec,"FIXED_SPEC"),pins=constant(dec,"CANONICAL"),oldPins=constant(base,"CANONICAL");
ck(eq(fixed,spec)&&spec.ready===false,"decoder exact pending spec");
const env=wf.match(/TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/);ck(!!env&&eq(JSON.parse(env[1]),spec),"workflow scalar spec JSON identical");
const embedded=prod.trimEnd().split("\n").map(l=>"          "+l).join("\n")+"\n";ck(wf.includes(embedded)&&wf.indexOf(embedded)===wf.lastIndexOf(embedded),"entire exact producer embedded once");
ck(wf.includes("assert spec.get('ready') is True, 'UNFILLED_TEMPLATE_NOT_RUNNABLE'"),"pending workflow cannot run");
const pyFixed=JSON.parse(prod.match(/^FIXED = (\{[\s\S]*?\n\})\n/m)[1].replace(/\bTrue\b/g,"true").replace(/\bFalse\b/g,"false")),pyPins=JSON.parse(prod.match(/^CANONICAL_SOURCES = (\{[\s\S]*?\n\})\n/m)[1]);
for(const[k,v]of Object.entries(pyFixed))ck(eq(v,spec[k]),"fixed producer field "+k);
ck(Object.keys(pins).length===21&&Object.keys(pyPins).length===21,"21 source pins");
const dirs=Object.keys(manifest.inputs).filter(n=>n.startsWith("directory.")).flatMap(n=>json(n));const canonical=[];let sourceBytes=0;
for(const[path,p]of Object.entries(pins)){
 const actual=id(src("source."+path));ck(actual.git_blob===p.git_blob&&actual.sha256===p.sha256&&actual.size_bytes===p.bytes,"complete canonical identity "+path);ck(pyPins[path]===p.git_blob,"paired producer pin "+path);
 const found=dirs.filter(x=>x.path===path);ck(found.length===1&&found[0].sha===p.git_blob&&found[0].size===p.bytes&&found[0].type==="file","actual narrow source tuple "+path);ck(found[0].url.endsWith("?ref="+spec.source_commit),"actual checkout source "+path);
 sourceBytes+=p.bytes;canonical.push({path,...actual,api_url:found[0].url});
}
ck(sourceBytes===525664,"all 525664 canonical bytes");
const onlyOld=Object.keys(oldPins).filter(p=>!(p in pins)),onlyNew=Object.keys(pins).filter(p=>!(p in oldPins));
ck(onlyOld.length===1&&onlyNew.length===1&&onlyNew[0]===".github/workflows/powers.yml"&&onlyOld[0].endsWith("journey-vehicle-ticking-observation.yml"),"one source-role replacement for actual caller");
for(const p of Object.keys(pins).filter(p=>p in oldPins))ck(eq(pins[p],oldPins[p]),"unchanged previous canonical body "+p);
function functions(t){const m=Array.from(t.matchAll(/^function (\w+)\(/gm)),out={};for(let i=0;i<m.length;i++){const stop=m[i+1]?.index??t.indexOf("\nreturn Object.freeze",m[i].index);ck(stop>m[i].index,"whole function boundary "+m[i][1]);out[m[i][1]]=t.slice(m[i].index,stop);}return out;}
const fs=functions(dec),bs=functions(base),protectedFunctions=[];ck(eq(Object.keys(fs),Object.keys(bs))&&Object.keys(fs).length===19,"same 19 complete JS function sections");
for(const n of Object.keys(fs)){if(n==="validateReceipt")continue;ck(fs[n]===bs[n],"unchanged complete function "+n);protectedFunctions.push({name:n,...id(fs[n])});}
const de=deriv.files.find(f=>f.name==="decoder").edits;let repaired=fs.validateReceipt;
for(const e of de.slice(3).reverse()){ck(repaired.includes(e.after)&&repaired.indexOf(e.after)===repaired.lastIndexOf(e.after),"unique receipt change "+e.label);repaired=repaired.replace(e.after,e.before);}
ck(repaired===bs.validateReceipt,"receipt function exact after two literal reversals");
const guard=dec.split("\n").find(l=>l.includes('"RECEIPT_SOURCE"'));ck(guard===src("pr_reference.decoder").split("\n").find(l=>l.includes('"RECEIPT_SOURCE"')),"exact reviewed PR source guard");
ck(guard.includes("same(r.source_parents,[s.base_commit,s.event_head])")&&guard.includes('r.source_checkout_role==="pull_request_test_merge"'),"ordered merge parents and role binding");
ck(dec.includes('"TERMINAL_PR_RUN_SCOPE"')&&!dec.includes('"TERMINAL_PUSH_RUN_SCOPE"'),"truthful terminal PR label");
for(const n of ["LIMITS","SELECTED","ORDER"]){const a=dec.split("\n").find(l=>l.startsWith("const "+n+"=")),b=base.split("\n").find(l=>l.startsWith("const "+n+"="));ck(a===b,"whole unchanged constant "+n);}
const begin=dec.indexOf("function parseHostedLog("),end=dec.indexOf(" return {schema:1,kind:",begin),oldBegin=base.indexOf("function parseHostedLog("),oldEnd=base.indexOf(" return {schema:1,kind:",oldBegin),prefix=dec.slice(begin,end);
ck(prefix===base.slice(oldBegin,oldEnd),"whole framing and receipt-validation prefix unchanged");
ck(id(prefix).size_bytes===3781&&id(fs.parseHostedLog).size_bytes===5530,"exact measured prefix and full parser sizes");
const selectors=[["result.json","original-result.json.gz",16777216,"original_report",null],["diagnostic-watchdog-modern-smoke.txt","original-watchdog-modern-smoke.txt",1048576,"original_watchdog",null]];
ck(dec.includes("const SELECTED="+JSON.stringify(selectors)+";"),"original whole report and optional watchdog selection unchanged");
for(const word of ["journey_movement_chunk_observation","derived-movement-sections.json.gz","derived_export_bound","INCOMPLETE_REQUIRED_TRANSPORT","NONFINAL_SHORT_CHUNK","PAYLOAD_ENCODED_BOUND"]){ck(dec.includes(word),"retained strict processing "+word);}
ck(dec.includes('utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"')&&dec.includes('gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"'),"strict original utility pins");
const head=json("head_commit"),merge=json("merge_commit");ck(head.sha===spec.event_head&&head.tree.sha===spec.source_tree&&eq(head.parents.map(x=>x.sha),["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"actual source head root and parent");
ck(merge.sha===spec.source_commit&&merge.tree.sha===spec.source_tree&&eq(merge.parents.map(x=>x.sha),spec.source_parents)&&eq(spec.source_parents,[spec.base_commit,spec.event_head]),"actual merge root and ordered parents");
ck(spec.source_commit!==spec.event_head&&spec.source_event==="pull_request"&&spec.source_checkout_role==="pull_request_test_merge"&&spec.pull_request===206,"distinct event head and test-merge checkout roles");
ck(spec.helper_parent===spec.event_head&&spec.helper_branch==="diagnostic/phase6-combined157af-journey-originals-20261205","fixed helper branch and sole parent");
const terminal=json("terminal"),run=terminal.run,job=terminal.full_job_metadata,artifact=json("artifact"),a=artifact.artifact,custody=json("custody");
ck(run.id===spec.run_id&&run.run_attempt===spec.run_attempt&&run.event===spec.source_event&&run.head_sha===spec.event_head&&run.head_branch===spec.source_branch&&run.path===spec.source_workflow,"actual saved original run identity");
ck(run.status==="completed"&&run.conclusion===spec.run_conclusion&&spec.run_terminal_required===true,"actual terminal run required");
ck(run.pull_requests.some(p=>p.number===spec.pull_request&&p.head.sha===spec.event_head&&p.base.sha===spec.base_commit),"actual saved PR binding");
ck(job.id===spec.job_id&&job.name===spec.job_name&&job.run_id===spec.run_id&&job.head_sha===spec.event_head&&job.status==="completed"&&job.conclusion===spec.job_conclusion,"actual saved terminal job");
for(const[n,c]of [[7,"failure"],[8,"skipped"],[9,"success"],[10,"success"]])ck(job.steps.find(s=>s.number===n)?.conclusion===c,"saved step status "+n+" "+c);
ck(a.id===spec.artifact_id&&a.name===spec.artifact_name&&a.size_in_bytes===spec.artifact_bytes&&a.digest==="sha256:"+spec.artifact_sha256&&a.expired===false,"saved exact original artifact metadata");
ck(a.workflow_run.id===spec.run_id&&a.workflow_run.head_sha===spec.event_head&&a.workflow_run.head_branch===spec.source_branch,"saved artifact event-head provenance");
ck(artifact.original_zip_requested===false&&artifact.original_zip_budget_allocated_by_this_agent===false,"metadata contains no author ZIP acquisition");
ck(custody.run_id===spec.run_id&&custody.job_id===spec.job_id&&custody.original_endpoint_request_count===1,"original log already consumed once");
ck(custody.direct_full_saved_blob_readback_verified===false&&custody.lossless_chunk_readback.chunks===40&&custody.lossless_chunk_readback.complete_whole_byte_and_git_identity_verified===true,"full-log versus chunk-readback boundary explicit");
ck(custody.complete_returned_original.git_blob===spec.original_full_job_log.git_blob&&custody.complete_returned_original.size_bytes===spec.original_full_job_log.bytes&&custody.complete_returned_original.sha256===spec.original_full_job_log.sha256,"fixed log identity equals saved custody");
ck(spec.original_full_job_log.lossless_chunk_manifest===custody.lossless_chunk_readback.manifest.git_blob&&spec.original_full_job_log.whole_reconstruction_proof===custody.lossless_chunk_readback.proof.git_blob,"fixed log lossless preservation route");
const powers=src("source..github/workflows/powers.yml"),modern=src("source..github/workflows/modern-world.yml");
ck(!powers.includes("huntersgates.journeyMovementChunkObservation=true")&&!modern.includes("huntersgates.journeyMovementChunkObservation=true"),"canonical caller does not enable movement opt-in");
ck(prod.includes("optional")&&prod.includes("disabled"),"optional disabled observation boundary recorded");
ck(G.blob(contractRaw)==="afe7498641bb5c6559991ab34e258e9b91d09ce9","exact pending author contract");const contract=JSON.parse(contractRaw);
ck(contract.ready===false&&contract.helper.commit===null&&contract.helper.tree===null&&contract.helper.run_id===null&&contract.helper.job_id===null,"future helper identities pending");
ck(contract.original_artifact_budget.allocation===null&&contract.original_artifact_budget.requests_by_author===0&&contract.native_acceptance_granted===false,"no allocation or native acceptance claim");
return{schema:1,kind:"independent_current_pr_journey_decoder_pairing_static_proof",result:"CLEAR",check_count:checks.length,checks,authenticated_inputs:48,authenticated_input_bytes:totalBytes,roundTrips,unified_hunks:hunkCounts,decoder_edits:5,unchanged_functions:protectedFunctions,framing_prefix:{start:"function parseHostedLog(",end_exclusive:" return {schema:1,kind:",...id(prefix)},whole_parseHostedLog:id(fs.parseHostedLog),canonical_source_count:21,canonical_source_bytes:sourceBytes,canonical,episode:{head:spec.event_head,checkout:spec.source_commit,base:spec.base_commit,run:spec.run_id,job:spec.job_id,artifact:spec.artifact_id},actions:{producer_execution:false,decoder_factory:false,hosted_log_parse:false,original_requests:0,ref_actions:0,native_execution:false},limits:["Static exact-source and saved-metadata review only.","Original numbered job-step facts are independently saved metadata, not a new decoder assertion.","Optional current report/observer/watchdog content remains unknown before root-owned recovery.","The actual future helper commit/run/job and complete saved helper log must be supplied by the caller.","No actual native acceptance, outcome or causal diagnosis is established."]};
}
