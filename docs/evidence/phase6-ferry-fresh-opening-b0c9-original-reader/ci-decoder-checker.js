function auditFreshFerryPair(input,G){
 const checks=[];function need(n,b,d){checks.push({name:n,passed:!!b,...(d===undefined?{}:{detail:d})});if(!b)throw Error(n);}
 const d=JSON.parse(input.derivation),patchLines=input.patch.split("\n");
 function unified(source,path,reverse){
   const marker="--- a/"+path;const begin=patchLines.indexOf(marker);if(begin<0)throw Error("Missing patch path "+path);
   let end=begin+1;while(end<patchLines.length&&!patchLines[end].startsWith("--- a/"))end++;
   const rows=patchLines.slice(begin+2,end),lines=source.split("\n");if(lines.pop()!=="")throw Error("Missing final newline");
   const out=[];let cursor=0,hunks=0;
   for(let i=0;i<rows.length;i++){const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(rows[i]);if(!m)continue;
     const os=+m[reverse?3:1]-1,oc=+(m[reverse?4:2]??1),ns=+m[reverse?1:3]-1,nc=+(m[reverse?2:4]??1);
     if(os<cursor)throw Error("Overlapping hunk");out.push(...lines.slice(cursor,os));if(out.length!==ns)throw Error("Patch output coordinate");
     const before=[],after=[];let j=i+1;
     for(;j<rows.length;j++){const l=rows[j];if(l.startsWith("@@")||l.startsWith("diff --git")||l==="")break;if(l[0]==="\\")throw Error("Unsupported missing newline");if(![" ","+","-"].includes(l[0]))throw Error("Patch control");const k=reverse?(l[0]==="+"?"-":l[0]==="-"?"+":" "):l[0];if(k!=="+")before.push(l.slice(1));if(k!=="-")after.push(l.slice(1));}
     if(before.length!==oc||after.length!==nc)throw Error("Patch line counts");if(lines.slice(os,os+oc).join("\n")!==before.join("\n"))throw Error("Patch literal");out.push(...after);cursor=os+oc;i=j-1;hunks++;
   }out.push(...lines.slice(cursor));return{text:out.join("\n")+"\n",hunks};
 }
 const artifacts=[];for(const r of d.artifacts){
   const base=input["baseline_"+r.name],candidate=input[r.name];need(r.name+"_base_hash",G.identity(base).git_blob===r.base.git_blob);need(r.name+"_candidate_hash",G.identity(candidate).git_blob===r.candidate.git_blob);
   need(r.name+"_ASCII_offsets",/^[\x00-\x7f]*$/.test(base)&&/^[\x00-\x7f]*$/.test(candidate));
   let oldPos=0,newPos=0,out="",back="";
   for(const [i,e]of r.edits.entries()){
     need(r.name+"_span_"+(i+1),e.base_start>=oldPos&&e.candidate_start>=newPos&&base.slice(e.base_start,e.base_start+e.before.length)===e.before&&candidate.slice(e.candidate_start,e.candidate_start+e.after.length)===e.after);
     out+=base.slice(oldPos,e.base_start);need(r.name+"_forward_offset_"+(i+1),out.length===e.candidate_start);out+=e.after;oldPos=e.base_start+e.before.length;
     back+=candidate.slice(newPos,e.candidate_start);need(r.name+"_reverse_offset_"+(i+1),back.length===e.base_start);back+=e.before;newPos=e.candidate_start+e.after.length;
   }
   out+=base.slice(oldPos);back+=candidate.slice(newPos);need(r.name+"_whole_indexed_both_directions",out===candidate&&back===base);
   const f=unified(base,r.path,false),b=unified(candidate,r.path,true);need(r.name+"_whole_unified_both_directions",f.text===candidate&&b.text===base&&f.hunks===r.unified_hunks&&b.hunks===r.unified_hunks);
   artifacts.push({name:r.name,indexed_spans:r.edits.length,unified_hunks:f.hunks,base:G.identity(base),candidate:G.identity(candidate)});
 }
 function jsFunctions(s){const matches=[...s.matchAll(/^function (\w+)\(/gm)],out={};for(let i=0;i<matches.length;i++){const end=i+1<matches.length?matches[i+1].index:s.indexOf("return Object.freeze(",matches[i].index);out[matches[i][1]]=s.slice(matches[i].index,end);}return out;}
 const nf=jsFunctions(input.decoder),bf=jsFunctions(input.baseline_decoder),unchanged=Object.keys(nf).filter(k=>nf[k]===bf[k]);
 need("fourteen_complete_inherited_JS_blocks",unchanged.length===14);
 const prefix=s=>{const start=s.indexOf("function parseHostedLog("),end=s.indexOf(" return {schema:1,kind:",start);if(start<0||end<start)throw Error("Framing source bounds");return s.slice(start,end);};
 need("complete_3781_byte_parser_control_prefix_exact",prefix(input.decoder).length===3781&&prefix(input.decoder)===prefix(input.baseline_decoder));
 for(const name of ["validateReceipt","originalReportBytes","derivedObserverBytes"])need(name+"_only_kind_literal",nf[name].replaceAll("fresh_opening","protocol")===bf[name]);
 const line=(s,name)=>new RegExp("^const "+name+"=(.*);$","m").exec(s)?.[1];
 need("all_limits_exact",line(input.decoder,"LIMITS")===line(input.baseline_decoder,"LIMITS"));
 const spec=JSON.parse(input.spec),fixed=JSON.parse(line(input.decoder,"FIXED_SPEC")),canonical=JSON.parse(line(input.decoder,"CANONICAL")),oldCanonical=JSON.parse(line(input.baseline_decoder,"CANONICAL"));
 need("decoder_fixed_spec_exact",JSON.stringify(spec)===JSON.stringify(fixed)&&spec.ready===false);
 const wl=input.workflow.split("\n"),specLine=wl.findIndex(x=>x.trim()==="TERMINAL_SPEC_JSON: >-"),embeddedSpec=JSON.parse(wl[specLine+1].trim());
 need("workflow_embedded_spec_exact",JSON.stringify(spec)===JSON.stringify(embeddedSpec));
 const ps=wl.findIndex(x=>x.trim()===input.producer.split("\n")[0]),pe=wl.findIndex((x,i)=>i>ps&&x.startsWith("      - name:")),embedded=wl.slice(ps,pe).map(x=>x.slice(10)).join("\n")+"\n";
 need("whole_embedded_producer_exact",ps>=0&&pe>ps&&embedded===input.producer);
 const pyMap=JSON.parse(input.producer.slice(input.producer.indexOf("CANONICAL_SOURCES = {")+20,input.producer.indexOf("\n}\n",input.producer.indexOf("CANONICAL_SOURCES = {"))+2));
 need("all_13_source_paths_and_Git_pins_pair",Object.keys(canonical).length===13&&Object.keys(pyMap).length===13&&Object.entries(canonical).every(([k,v])=>pyMap[k]===v.git_blob));
 const newPaths=["addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java",".github/workflows/phase6-ferry-fresh-opening.yml","addon/src/clientTest/java/com/huntersandgates/test/client/CityFixtureWatchdog.java"];
 const newSources=[input.controller,input.runtime_workflow,input.watchdog];
 for(let i=0;i<newPaths.length;i++){const id=G.identity(newSources[i]);need("new_pin_"+i,JSON.stringify(canonical[newPaths[i]])===JSON.stringify({bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob}));}
 const unchangedPaths=Object.keys(canonical).filter(x=>!newPaths.includes(x));need("ten_prior_canonical_pins_exact",unchangedPaths.length===10&&unchangedPaths.every(k=>JSON.stringify(canonical[k])===JSON.stringify(oldCanonical[k])));
 const selected=JSON.parse(line(input.decoder,"SELECTED"));
 need("exact_two_selected_originals",JSON.stringify(selected)===JSON.stringify([["result.json","original-result.json.gz",16777216,"original_report",null],["diagnostic-watchdog-modern-smoke.txt","original-watchdog-modern-smoke.txt",1048576,"original_watchdog",null]]));
 need("raw_report_never_reserialized_for_export",input.producer.includes("raw = read_bounded(destination / original_name, limit)")&&input.producer.includes('payload = gzip.compress(raw, compresslevel=9, mtime=0) if compress else raw'));
 need("whole_protocol_value_unchanged",input.producer.includes('document["section"] = original[key]')&&nf.replayWholeSection===bf.replayWholeSection);
 need("no_new_native_or_replay_gate",input.producer.includes('"strict_replay": {"status": "not_requested", "executed": False')&&input.decoder.includes('r.strict_replay.executed===false'));
 const binding=JSON.parse(input.root_binding),terminal=JSON.parse(input.terminal),job=terminal.jobs.find(x=>x.id===spec.job_id),artifact=binding.artifact_metadata.artifacts[0];
 need("saved_actual_source_run_job_artifact_binding",binding.head===spec.source_commit&&binding.run_id===spec.run_id&&binding.job_id===spec.job_id&&binding.attempt===spec.run_attempt&&artifact.id===spec.artifact_id&&artifact.size_in_bytes===spec.artifact_bytes&&artifact.digest==="sha256:"+spec.artifact_sha256&&artifact.name===spec.artifact_name);
 need("saved_actual_terminal_step_boundary",terminal.commit===spec.source_commit&&terminal.tree===spec.source_tree&&JSON.stringify(terminal.ordered_parents)===JSON.stringify([spec.source_parent])&&terminal.run.status==="completed"&&terminal.run.conclusion==="failure"&&job?.status==="completed"&&job.conclusion==="failure"&&job.steps.find(x=>x.number===7)?.conclusion==="failure"&&job.steps.find(x=>x.number===8)?.conclusion==="skipped");
 return{schema:1,status:"STATIC_FROZEN_DECODER_PAIR_CLEAR",artifacts,unchanged_JS_blocks:unchanged,complete_framing_prefix_bytes:3781,canonical_paths:13,checks,scope:"Pure V8 exact source/delta reconstruction and saved immutable metadata comparison. No decoder factory, synthetic/actual hosted-log parse, original endpoint, Java/native execution or ref action."};
}
