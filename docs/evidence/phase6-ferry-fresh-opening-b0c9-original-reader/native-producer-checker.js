(function verifyFerryFreshProducer(i,H){
 const need=(x,m)=>{if(!x)throw Error(m);},same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const ids={producer:"42c452f03e17ccd491523336d13a2047efacd462",workflow:"b79b68ba7eea826430e5feeb9b45414ccd6fc727",spec:"eab057a2ff0e2a1677e4b7ea0add231ffe0a2934",base_producer:"025612d33a23cb1207ccc45da551cccbab915cc9",base_workflow:"f98dbbbd8bad53afa662d61aca2faee344285e26",base_spec:"21ac10c2aea7734bc79a81026d740476651ddf3c",derivation:"2d0058a04c1fe4dc6a68e19b56614c3b8f57efa0",patch:"35959dd6859859050ac44549ff6b7dbb8cb000a1"};
 for(const[k,id]of Object.entries(ids))need(H.blob(i[k])===id,"input "+k);
 const delta=JSON.parse(i.derivation),checks=[];
 function indexed(base,edits,reversed){
  let at=0,out="";
  for(const e of edits){const p=reversed?e.candidate_start:e.base_start,a=reversed?e.after:e.before,b=reversed?e.before:e.after;need(p>=at&&base.slice(p,p+a.length)===a,"indexed exact");out+=base.slice(at,p)+b;at=p+a.length;}
  return out+base.slice(at);
 }
 function applyPatch(source,patch,reverse){
  const a=source.split("\n");need(a.pop()==="","source final newline");const p=patch.split("\n");need(p.pop()==="","patch final newline");
  let cursor=0,out=[],hunks=0,n=0;
  while(n<p.length){
   if(!p[n].startsWith("@@ ")){need(hunks===0,"nonhunk tail");n++;continue;}
   const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(p[n++]);need(h,"header");
   const start=Number(h[reverse?3:1])-1,oldN=Number(h[reverse?4:2]??1),newN=Number(h[reverse?2:4]??1);
   need(start>=cursor,"ordered hunks");out.push(...a.slice(cursor,start));cursor=start;let take=0,give=0;
   while(n<p.length&&!p[n].startsWith("@@ ")){const line=p[n++];let c=line[0];need(" +-".includes(c),"hunk line");if(reverse)c=c==="+"?"-":c==="-"?"+":c;const v=line.slice(1);if(c!=="+"){need(a[cursor]===v,"hunk source "+cursor);cursor++;take++;}if(c!=="-"){out.push(v);give++;}}
   need(take===oldN&&give===newN,"hunk counts");hunks++;
  }
  out.push(...a.slice(cursor));return{value:out.join("\n")+"\n",hunks};
 }
 const sections=i.patch.split(/(?=^diff --git )/m).filter(Boolean);
 for(const name of["producer","workflow","spec"]){
  const d=delta.artifacts.find(x=>x.name===name),base=i["base_"+name],candidate=i[name];need(d&&H.blob(base)===d.base.git_blob&&H.blob(candidate)===d.candidate.git_blob,"derivation binding");
  need(indexed(base,d.edits,false)===candidate&&indexed(candidate,d.edits,true)===base,"whole indexed "+name);
  const patch=sections.find(x=>x.startsWith("diff --git a/"+d.path+" b/"+d.path+"\n"));need(patch,"patch file");
  const f=applyPatch(base,patch,false),r=applyPatch(candidate,patch,true);need(f.value===candidate&&r.value===base,"whole unified "+name);
  checks.push({name,base:H.identity(base),candidate:H.identity(candidate),indexed_spans:d.edits.length,unified_hunks:f.hunks,forward_reverse_exact:true});
 }
 function block(src,name,kind="def"){
  const lines=src.split("\n"),start=lines.findIndex(x=>x.startsWith(kind+" "+name+(kind==="def"?"(":kind==="class"?"(":"")));
  need(start>=0,"block "+name);let end=start+1;
  while(end<lines.length&&(!lines[end]||/^[ \t]/.test(lines[end])))end++;
  return lines.slice(start,end).join("\n");
 }
 const fnNames=[...i.base_producer.matchAll(/^def (\w+)\(/gm)].map(m=>m[1]).filter(x=>x!=="main");
 for(const n of fnNames)need(block(i.base_producer,n)===block(i.producer,n),"unchanged function "+n);
 need(fnNames.length===17,"shared functions");need(block(i.base_producer,"NoRedirect","class")===block(i.producer,"NoRedirect","class"),"redirect unchanged");
 const mainEdits=delta.artifacts.find(x=>x.name==="producer").edits.filter(e=>e.base_start>=i.base_producer.indexOf("def main():"));
 need(mainEdits.length===2&&mainEdits[0].before.startsWith('    summary = {"schema": 1, "kind": '),"only two main documentary edits");
 need(mainEdits[1].before.trim().startsWith('"Original process step7 success'),"main scope edit");
 const spec=JSON.parse(i.spec),fixed=JSON.parse(i.producer.match(/FIXED = (\{[\s\S]*?\n\})/)[1].replace(/\bTrue\b/g,"true").replace(/\bFalse\b/g,"false"));
 for(const[k,v]of Object.entries(fixed))need(same(spec[k],v),"fixed "+k);
 need(spec.ready===false,"unfilled");
 const embeddedSpec=JSON.parse(i.workflow.match(/TERMINAL_SPEC_JSON: >-\n        ([^\n]+)/)[1]);need(same(embeddedSpec,spec),"workflow spec");
 const startMarker="      - name: Preserve complete original report, retained watchdog and whole observer section\n";
 const start=i.workflow.indexOf(startMarker);need(start>=0,"fixed producer step");const run=i.workflow.indexOf("        run: |\n",start)+"        run: |\n".length,next=i.workflow.indexOf("      - name:",run);
 const embedded=i.workflow.slice(run,next).split("\n");need(embedded.pop()==="","embedded final newline");
 need(embedded.every(x=>!x||x.startsWith("          ")),"embedded indentation");
 need(embedded.map(x=>x?x.slice(10):x).join("\n")+"\n"===i.producer,"complete embedded producer");
 const pins=JSON.parse(i.producer.match(/CANONICAL_SOURCES = (\{[\s\S]*?\n\})/)[1]);need(Object.keys(pins).length===13,"thirteen pins");
 for(const [path,sha]of Object.entries(pins)){const p=i.pin_checks.find(x=>x.path===path);need(p&&p.sha===sha,"actual source pin "+path);}
 const source=JSON.parse(i.source_commit),term=JSON.parse(i.terminal),binding=JSON.parse(i.binding);
 need(source.sha===spec.source_commit&&source.tree.sha===spec.source_tree&&same(source.parents.map(x=>x.sha),[spec.source_parent]),"source API");
 const a=binding.artifact_metadata.artifacts[0];
 need(binding.head===spec.source_commit&&binding.run_id===spec.run_id&&binding.job_id===spec.job_id&&binding.attempt===spec.run_attempt,"binding run");
 need(a.id===spec.artifact_id&&a.size_in_bytes===spec.artifact_bytes&&a.digest==="sha256:"+spec.artifact_sha256&&a.name===spec.artifact_name,"binding artifact");
 need(same(spec.original_full_job_log.git_blob,binding.full_original_log.git_blob)&&spec.original_full_job_log.bytes===binding.full_original_log.size_bytes&&spec.original_full_job_log.sha256===binding.full_original_log.sha256,"spent log provenance");
 const job=term.jobs.find(x=>x.id===spec.job_id);need(job&&job.conclusion==="failure","saved terminal job");
 need(job.steps.find(x=>x.number===7).conclusion==="failure"&&job.steps.find(x=>x.number===8).conclusion==="skipped","actual native/strict status");
 need(i.producer.includes('MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512')&&i.producer.includes('PORTABLE_TOTAL = 4 << 20'),"limits");
 need(i.producer.includes('("result.json", "original-result.json.gz", 16777216, "original_report", None, True),')&&i.producer.includes('("diagnostic-watchdog-modern-smoke.txt", "original-watchdog-modern-smoke.txt", 1048576, "original_watchdog", None, False),'),"fixed selectors");
 need(i.producer.includes('if member is None or member["directory"]:\n            row.update({"status": "missing"'),"manifest conditional");
 need((i.producer.match(/zip_identity = download_original\(/g)||[]).length===1&&!i.producer.includes("/logs"),"one original/no log endpoint");
 need(i.workflow.includes("retention-days: 90")&&i.workflow.includes("contents: read")&&i.workflow.includes("actions: read")&&i.workflow.includes("persist-credentials: false"),"read-only custody");
 need(H.blob(i.watchdog_source)==="9f45488951617244f11d0ed01b9bdb815af89581"&&H.blob(i.world_source)==="5f88e379828f77953f1d3787cb11d54bd2a48624","writer input pins");
 need(i.watchdog_source.includes('MODERN("huntersgates.modernSmoke", "modern-smoke")')&&i.watchdog_source.includes('String diagnostic = "diagnostic-watchdog-" + fixture.label + ".txt";')&&i.watchdog_source.includes('writeAtomically(output.resolve(diagnostic), threadDump(timeout))'),"watchdog writer");
 need(i.world_source.includes('mc.gameDirectory.toPath().resolve("modern-evidence")')&&i.world_source.includes('CityFixtureWatchdog.Fixture.MODERN,output'),"writer output directory");
 return{schema:1,kind:"independent_b0c9_ferry_original_reader_producer_proof",artifacts:checks,unchanged_functions:fnNames,unchanged_NoRedirect:true,main_change_scope:"Only receipt kind and documentary scope strings; all source/run/job/artifact/download/selection/postcheck/export operations exact.",complete_workflow_embedding:true,fixed_spec_exact:true,ready:false,source_api:{sha:source.sha,tree:source.tree.sha,parents:source.parents.map(x=>x.sha)},actual_source_pins:i.pin_checks,original_binding:{git_blob:H.blob(i.binding),run:spec.run_id,job:spec.job_id,attempt:spec.run_attempt,artifact:spec.artifact_id,bytes:spec.artifact_bytes,sha256:spec.artifact_sha256},saved_terminal:{git_blob:H.blob(i.terminal),native_step7:"failure",strict_step8:"skipped"},whole_original_report_gzip_unchanged:true,whole_derived_protocol_function_unchanged:true,optional_watchdog:{path:"diagnostic-watchdog-modern-smoke.txt",raw_bytes:1048576,writer_source:"9f45488951617244f11d0ed01b9bdb815af89581",absent_member_explicit:true,existence_not_assumed_from_log:true},decoder_scope:"Paired fixed selectors/spec read for agreement; CI owns independent full decoder/framing review. No parser/factory or accepted log was executed.",scope:"Static source and exact reconstruction only; no original ZIP/log request, JVM/native/replay, ref or launch."};
})