function checkJr2Producer(B,H){
 const checks=[],eq=(a,b,n)=>{if(a!==b)throw Error(n);checks.push(n)},ok=(v,n)=>{if(!v)throw Error(n);checks.push(n)};
 const d=JSON.parse(B.derivation),proofRows=[];
 for(const key of ["producer","workflow","spec"]){
  const a=d.artifacts.find(x=>x.key===key),base=B["baseline_"+key],candidate=B[key];
  for(const [label,raw,want] of [["base",base,a.base],["candidate",candidate,a.candidate]]){
   const id=H.identity(raw);for(const k of ["size_bytes","sha256","git_blob"])eq(id[k],want[k],key+":"+label+":"+k);
  }
  let f=base;
  for(const e of a.edits){eq(f.slice(e.index_utf16,e.index_utf16+e.before.length),e.before,key+":forward:"+e.index);f=f.slice(0,e.index_utf16)+e.after+f.slice(e.index_utf16+e.before.length)}
  eq(f,candidate,key+":complete-forward");
  let r=candidate;
  for(const e of [...a.edits].reverse()){eq(r.slice(e.index_utf16,e.index_utf16+e.after.length),e.after,key+":reverse:"+e.index);r=r.slice(0,e.index_utf16)+e.before+r.slice(e.index_utf16+e.after.length)}
  eq(r,base,key+":complete-reverse");
  proofRows.push({key,indexed_spans:a.edits.length,base:a.base,candidate:a.candidate});
 }
 eq(proofRows.reduce((s,r)=>s+r.indexed_spans,0),10,"10 producer/workflow/spec spans");
 const sections=B.patch.split(/(?=^diff --git )/m).filter(Boolean);
 function applyPatch(raw,sec,reverse,key){
  ok(raw.endsWith("\n"),key+":source-final-newline:"+reverse);
  const input=raw.slice(0,-1).split("\n"),lines=sec.split("\n"),out=[];let cur=0,hunks=0;
  for(let i=0;i<lines.length;i++){
   const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(lines[i]);if(!m)continue;
   const oldStart=Number(m[reverse?3:1]),oldCount=Number(m[reverse?4:2]??1),newCount=Number(m[reverse?2:4]??1);
   const start=oldCount===0?oldStart:oldStart-1;
   ok(start>=cur&&start<=input.length,key+":hunk-offset:"+reverse+":"+hunks);
   out.push(...input.slice(cur,start));cur=start;let used=0,made=0;
   for(i++;i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ");i++){
    const line=lines[i];if(line===""&&i===lines.length-1)break;
    ok([" ","+","-"].includes(line[0]),key+":hunk-line-kind:"+reverse+":"+hunks+":"+i);
    let kind=line[0];if(reverse)kind=kind==="+"?"-":kind==="-"?"+":kind;
    const value=line.slice(1);
    if(kind===" "||kind==="-"){eq(input[cur++],value,key+":hunk-source:"+reverse+":"+hunks+":"+i);used++}
    if(kind===" "||kind==="+"){out.push(value);made++}
   }
   eq(used,oldCount,key+":hunk-old-count:"+reverse+":"+hunks);eq(made,newCount,key+":hunk-new-count:"+reverse+":"+hunks);
   i--;hunks++;
  }
  out.push(...input.slice(cur));return{raw:out.join("\n")+"\n",hunks};
 }
 for(const row of proofRows){
  const a=d.artifacts.find(x=>x.key===row.key),sec=sections.find(s=>s.startsWith("diff --git a/"+a.path+" b/"+a.path+"\n"));
  ok(!!sec,row.key+":unified-section");
  const f=applyPatch(B["baseline_"+row.key],sec,false,row.key),r=applyPatch(B[row.key],sec,true,row.key);
  eq(f.raw,B[row.key],row.key+":unified-complete-forward");eq(r.raw,B["baseline_"+row.key],row.key+":unified-complete-reverse");eq(f.hunks,r.hunks,row.key+":hunk-count");
  row.unified_hunks=f.hunks;
 }
 function blocks(raw){
  const re=/^(def|class) ([A-Za-z_][A-Za-z0-9_]*)[^\n]*\n/gm,out={};let m;
  while((m=re.exec(raw))){let end=raw.length,pos=re.lastIndex;while(pos<raw.length){let n=raw.indexOf("\n",pos);if(n<0)n=raw.length;const line=raw.slice(pos,n);if(line.trim()&&!/^\s/.test(line)&&!line.startsWith("#")){end=pos;break}pos=n+1}out[m[2]]={kind:m[1],raw:raw.slice(m.index,end)}}
  return out;
 }
 const aBlocks=blocks(B.baseline_producer),bBlocks=blocks(B.producer);
 eq(Object.keys(aBlocks).sort().join(),Object.keys(bBlocks).sort().join(),"all Python definition names");
 const preserved=[];
 for(const [name,body] of Object.entries(aBlocks)){
  if(name==="main")continue;
  eq(body.raw,bBlocks[name].raw,"complete Python definition "+name);preserved.push({name,kind:body.kind,...H.identity(body.raw)});
 }
 eq(preserved.filter(x=>x.kind==="def").length,17,"17 complete preserved Python functions");
 eq(preserved.filter(x=>x.kind==="class").length,2,"2 complete preserved classes");
 let oldMain=bBlocks.main.raw;
 const me=d.artifacts.find(x=>x.key==="producer").edits.slice(3);
 for(const e of [...me].reverse()){eq(oldMain.split(e.after).length-1,1,"main single prose/tag replacement "+e.index);oldMain=oldMain.replace(e.after,e.before)}
 eq(oldMain,aBlocks.main.raw,"whole main after the sole current-episode prose reversal");
 const spec=JSON.parse(B.spec),wf=B.workflow;
 eq(spec.ready,false,"pending ready=false");
 const specLine=wf.split("\n").find(l=>l.startsWith("        {\"schema\":"));
 eq(specLine?.trim(),JSON.stringify(spec),"complete exact embedded compact spec");
 const embed=B.producer.split("\n").map((s,i,a)=>i===a.length-1&&s===""?"":"          "+s).join("\n");
 eq(wf.split(embed).length-1,1,"complete producer embedded once");
 ok(wf.includes("if: always()")&&wf.includes("retention-days: 90")&&wf.includes("path: journey-movement-originals/"),"whole custody artifact 90 days always");
 ok(wf.includes("contents: read\n  actions: read")&&wf.includes("cancel-in-progress: false"),"readonly permissions and no cancellation");
 ok(wf.includes("timeout-minutes: 15")&&wf.includes("persist-credentials: false")&&wf.includes("fetch-depth: 1"),"workflow fixed time and checkout plumbing");
 const constants=["MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512","PORTABLE_TOTAL = 4 << 20","REPORT_LIMIT = 16 << 20","PNG_LIMIT = 2 << 20"];
 for(const c of constants){ok(B.producer.includes(c)&&B.baseline_producer.includes(c),"unchanged bound "+c)}
 const selected=B.producer.slice(B.producer.indexOf("SELECTED = ("),B.producer.indexOf("\n\ndef capture_binding"));
 eq(selected,B.baseline_producer.slice(B.baseline_producer.indexOf("SELECTED = ("),B.baseline_producer.indexOf("\n\ndef capture_binding")),"complete selectors unchanged");
 ok(selected.includes('"result.json"')&&selected.includes('"diagnostic-watchdog-modern-smoke.txt"')&&!selected.includes(".png"),"report and conditional exact watchdog only");
 const fixedRaw=B.producer.match(/^FIXED = (\{[\s\S]*?^\})/m)?.[1];ok(!!fixedRaw,"FIXED literal present");
 const fixed=JSON.parse(fixedRaw.replace(/: True\b/g,": true").replace(/: False\b/g,": false"));
 for(const [k,v]of Object.entries(fixed))eq(JSON.stringify(spec[k]),JSON.stringify(v),"FIXED spec "+k);
 const canonical=JSON.parse(B.producer.match(/^CANONICAL_SOURCES = (\{[\s\S]*?^\})/m)[1]);
 eq(Object.keys(canonical).length,21,"twenty-one source pins");
 for(const p of B.source_rows){
  eq(canonical[p.path],p.git_blob,"canonical hash "+p.path);
  const pathRow=B.actual_rows.find(r=>r.path===p.path);ok(!!pathRow,"actual source path "+p.path);
  eq(pathRow.sha,p.git_blob,"actual path SHA "+p.path);eq(pathRow.size,p.size_bytes,"actual path size "+p.path);eq(pathRow.type,"file","actual path type "+p.path);
  const i=H.identity(B.source[p.path]);for(const k of ["git_blob","size_bytes","sha256"])eq(i[k],p[k],"complete source "+p.path+":"+k);
 }
 eq(B.source_rows.reduce((n,p)=>n+p.size_bytes,0),515280,"complete twenty-one-source total");
 eq(B.commit.commit,spec.source_commit,"actual source commit");eq(B.commit.tree,spec.source_tree,"actual source tree");
 eq(JSON.stringify(B.commit.ordered_parents),JSON.stringify([spec.source_parent]),"actual source sole ordered parent");
 const terminal=JSON.parse(B.terminal),metadata=JSON.parse(B.metadata),custody=JSON.parse(B.custody),run=terminal.run,job=terminal.jobs.jobs.find(j=>j.id===spec.job_id);
 eq(run.id,spec.run_id,"saved terminal run");eq(run.head_sha,spec.source_commit,"saved terminal head");eq(run.head_commit.tree_id,spec.source_tree,"saved terminal tree");
 eq(run.event,spec.source_event,"saved terminal event");eq(run.path,spec.source_workflow,"saved terminal workflow");eq(run.head_branch,spec.source_branch,"saved terminal branch");eq(run.run_attempt,spec.run_attempt,"saved terminal attempt");
 eq(run.status,"completed","saved run complete");eq(run.conclusion,spec.run_conclusion,"saved fixed run conclusion");
 ok(!!job,"saved exact job");eq(job.run_id,spec.run_id,"saved job run");eq(job.name,spec.job_name,"saved job name");eq(job.status,"completed","saved job complete");eq(job.conclusion,spec.job_conclusion,"saved fixed job conclusion");
 eq(job.steps.find(x=>x.number===7).conclusion,"failure","saved original native step7 failure");eq(job.steps.find(x=>x.number===8).conclusion,"skipped","saved original strict step8 skipped");
 const artifact=metadata.artifacts.artifacts.find(x=>x.id===spec.artifact_id);ok(!!artifact,"saved artifact found");
 for(const [a,b]of[["name","artifact_name"],["size_in_bytes","artifact_bytes"]])eq(artifact[a],spec[b],"artifact "+a);
 eq(artifact.digest,"sha256:"+spec.artifact_sha256,"artifact digest");eq(artifact.expired,false,"artifact unexpired in saved metadata");eq(metadata.original_zip_requests,0,"unrequested budget at saved metadata observation");
 eq(artifact.workflow_run.id,spec.run_id,"artifact run");eq(artifact.workflow_run.head_sha,spec.source_commit,"artifact head");eq(artifact.workflow_run.head_branch,spec.source_branch,"artifact source branch");
 eq(custody.owner,"/root","original log custody owner");eq(custody.retry_allowed,false,"original log no retry");
 eq(custody.complete_unmodified_utf8_including_bom,true,"saved original complete body");eq(custody.full_git_readback_exact,true,"saved original full readback");
 eq(spec.original_full_job_log.git_blob,custody.original.git_blob,"original log Git");eq(spec.original_full_job_log.bytes,custody.original.size_bytes,"original log bytes");eq(spec.original_full_job_log.sha256,custody.original.sha256,"original log SHA256");
 ok(B.producer.includes('result_summary["failure_status_matches"] = original.get("status") == "failed"'),"unchanged failed-report comparison remains truthful");
 eq((B.producer.match(/zip_identity = download_original\(/g)||[]).length,1,"one acquisition callsite");
 ok(!/api\([^)]*logs/.test(B.producer)&&!B.producer.includes("/logs"),"no original log endpoint");
 ok(B.producer.includes('"native_acceptance_granted": False'),"custody gives no native acceptance");
 return {schema:1,kind:"independent_ed600_journey_reader_producer_static_proof",result:"clear",checks:checks.length,artifact_roundtrips:proofRows,preserved_definitions:preserved,canonical_source_count:21,canonical_source_bytes:515280,check_names:checks,executed:"Pure V8 text, hash and metadata checks only; no producer/decoder factory, original archive/log request, Python/JVM/native run or ref action."};
}
