function checkRf1Pending(I,H,M){
 const counts={},ok=(g,l,v)=>{counts[g]=(counts[g]||0)+1;if(!v)throw Error(g+": "+l);},eq=(g,l,a,b)=>ok(g,l,typeof a==="string"&&typeof b==="string"?a===b:JSON.stringify(a)===JSON.stringify(b));
 for(const [key,id]of Object.entries(M.inputs)){ok("identity",key+" present",typeof I[key]==="string");eq("identity",key,H.identity(I[key]),id);}
 const d=JSON.parse(I.derivation),spec=JSON.parse(I.spec),union=JSON.parse(I.source_union);
 const stats=[];for(const f of d.files){eq("identity",f.role+" base",H.identity(I[f.role+"_base"]),f.before);eq("identity",f.role+" new",H.identity(I[f.role]),f.after);let raw=I[f.role+"_base"];for(const [n,e]of f.edits.entries()){eq("indexed",f.role+" old "+n,raw.slice(e.at,e.at+e.before.length),e.before);raw=raw.slice(0,e.at)+e.after+raw.slice(e.at+e.before.length);}eq("indexed",f.role+" forward",raw,I[f.role]);for(let n=f.edits.length-1;n>=0;n--){const e=f.edits[n];eq("indexed",f.role+" new "+n,raw.slice(e.at,e.at+e.after.length),e.after);raw=raw.slice(0,e.at)+e.before+raw.slice(e.at+e.after.length);}eq("indexed",f.role+" reverse",raw,I[f.role+"_base"]);stats.push({role:f.role,spans:f.edits.length});}
 function patch(raw,lines,reverse,role){const src=raw.split("\n");ok("patch",role+" LF",src.pop()==="");let out=[],pos=0,hunks=0;for(let n=2;n<lines.length;){if(n===lines.length-1&&lines[n]==="")break;const m=lines[n++].match(/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/);ok("patch",role+" header",!!m);const at=Number(reverse?m[3]:m[1])-1;ok("patch",role+" order",at>=pos);out.push(...src.slice(pos,at));pos=at;const old=[],next=[];while(n<lines.length&&!lines[n].startsWith("@@ ")&&!(n===lines.length-1&&lines[n]==="")){const l=lines[n++];if(!" +-".includes(l[0]))throw Error("patch tag");if(l[0]!=="+")old.push(l.slice(1));if(l[0]!=="-")next.push(l.slice(1));}eq("patch",role+" old width",old.length,Number(m[2]));eq("patch",role+" new width",next.length,Number(m[4]));const consume=reverse?next:old,give=reverse?old:next;eq("patch",role+" whole hunk",src.slice(pos,pos+consume.length),consume);pos+=consume.length;out.push(...give);hunks++;}out.push(...src.slice(pos));return {raw:out.join("\n")+"\n",hunks};}
 const sections=I.patch.split(/(?=^--- a\/)/m).filter(Boolean),hunks=[];eq("patch","four sections",sections.length,4);
 for(const f of d.files){const part=sections.find(x=>x.startsWith("--- a/"+f.path+"\n"));ok("patch",f.role+" section",!!part);const lines=part.split("\n");eq("patch",f.role+" target",lines[1],"+++ b/"+f.path);const a=patch(I[f.role+"_base"],lines,false,f.role),b=patch(I[f.role],lines,true,f.role);eq("patch",f.role+" forward",a.raw,I[f.role]);eq("patch",f.role+" reverse",b.raw,I[f.role+"_base"]);hunks.push({role:f.role,hunks:a.hunks});}
 const readPy=(name,text)=>JSON.parse(text.match(new RegExp("^"+name+" = (\\{[\\s\\S]*?\\n\\})\\n","m"))[1].replace(/\bTrue\b/g,"true").replace(/\bFalse\b/g,"false").replace(/\bNone\b/g,"null"));
 const fixed=readPy("FIXED",I.producer),pCanon=readPy("CANONICAL_SOURCES",I.producer);
 const decoderSpec=JSON.parse(I.decoder.match(/const FIXED_SPEC=(\{[^\n]*\});/)[1]),canon=JSON.parse(I.decoder.match(/const CANONICAL=(\{[^\n]*\});/)[1]);
 const oldCanon=JSON.parse(I.decoder_base.match(/const CANONICAL=(\{[^\n]*\});/)[1]);
 const compact=I.workflow.match(/TERMINAL_SPEC_JSON: >-\n        (\{[^\n]*\})/)[1];eq("copies","workflow whole spec",JSON.parse(compact),spec);eq("copies","decoder whole spec",decoderSpec,spec);
 eq("copies","FIXED count",Object.keys(fixed).length,25);for(const [k,v]of Object.entries(fixed)){eq("copies","FIXED "+k,v,spec[k]);ok("copies","FIXED type "+k,(v===null)===(spec[k]===null)&&typeof v===typeof spec[k]);}
 const embed=x=>x.trimEnd().split("\n").map(l=>"          "+l).join("\n")+"\n";
 eq("copies","full producer embedding",I.workflow.split(embed(I.producer)).length,2);
 const unknown=["run_conclusion","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256","original_full_job_log","terminal_metadata_blob","artifact_metadata_blob"];
 for(const k of unknown)eq("pending",k,spec[k],null);
 eq("pending","ready",spec.ready,false);
 const reg=JSON.parse(I.registration),job=reg.jobs.jobs.find(x=>x.id===spec.job_id);
 eq("registration","run",[spec.run_id,spec.run_attempt],[reg.run.id,reg.run.run_attempt]);
 ok("registration","job",job&&job.run_id===spec.run_id&&job.run_attempt===spec.run_attempt&&job.name===spec.job_name&&job.head_sha===spec.event_head);
 eq("registration","source",[reg.source.commit,reg.source.tree,reg.source.ordered_parents],[spec.source_commit,spec.source_tree,[spec.source_parent]]);
 eq("registration","workflow",[reg.run.head_branch,reg.run.path,reg.run.event],[spec.source_branch,spec.source_workflow,spec.source_event]);
 const registeredDelta=JSON.parse(I.registration_delta);
 for(const file of registeredDelta.files){let raw=I[file.role];eq("registration_delta",file.role+" final",H.identity(raw),file.after);
  for(const e of file.edits.slice().reverse()){eq("registration_delta",file.role+" after",raw.slice(e.at,e.at+e.after.length),e.after);raw=raw.slice(0,e.at)+e.before+raw.slice(e.at+e.after.length);}
  eq("registration_delta",file.role+" original pending",H.identity(raw),file.before);
  for(const e of file.edits){eq("registration_delta",file.role+" before",raw.slice(e.at,e.at+e.before.length),e.before);raw=raw.slice(0,e.at)+e.after+raw.slice(e.at+e.before.length);}
  eq("registration_delta",file.role+" replay",raw,I[file.role]);}
 const peer=JSON.parse(I.composition_peer);
 eq("composition_binding","exact source",[peer.candidate,peer.tree,peer.ordered_parents],[spec.source_commit,spec.source_tree,[spec.source_parent]]);
 eq("composition_binding","exact union",peer.source_union.git_blob,H.identity(I.source_union).git_blob);
 eq("composition_binding","peer verdict",peer.verdict,"CLEAR_CONCRETE_TREE");

 eq("pending","source/event",[spec.source_commit,spec.event_head,spec.helper_parent],Array(3).fill("9038074f33fff741ebacb11b3d75c119d7d33cff"));
 eq("pending","source tree",spec.source_tree,"f43c0dc9216c4a9677723c0f0363bc61a27842ed");
 eq("pending","sole parent",spec.source_parent,"ad4e80d58376cf4ca5306a96729d7fa7132cdb66");
 eq("pending","source roles",[spec.source_role,spec.source_event],["push_head","push"]);
 eq("pending","source job",spec.job_name,"rendered-journeys");
 eq("pending","helperbranch",spec.helper_branch,"diagnostic/phase6-flight-charter-originals-20261205");
 ok("pending","workflow ready guard before checkout",I.workflow.indexOf("assert spec.get('ready') is True")<I.workflow.indexOf("actions/checkout@"));
 ok("pending","workflow nonnull execution guards",I.workflow.includes("for key in ('run_id', 'run_attempt', 'job_id', 'artifact_id', 'artifact_bytes'):")&&I.workflow.includes("type(spec.get(key)) is int and spec[key] > 0"));
 ok("pending","producer validate before acquisition",I.producer.indexOf("    validate_spec()",I.producer.indexOf("def main():"))<I.producer.indexOf("    zip_identity = download_original"));
 eq("sources","39 old pins",Object.keys(oldCanon).length,39);eq("sources","42 current pins",Object.keys(canon).length,42);
 eq("sources","producer/decoder exact pins",pCanon,Object.fromEntries(Object.entries(canon).map(([p,id])=>[p,id.git_blob])));
 const delta=[];let unchanged=0,updates=0,added=0,total=0;
 for(const [path,id]of Object.entries(canon)){
  const raw=I["source:"+path],actual=H.identity(raw);eq("sources",path,{bytes:actual.size_bytes,sha256:actual.sha256,git_blob:actual.git_blob},id);total+=id.bytes;
  const old=oldCanon[path];if(old&&JSON.stringify(old)===JSON.stringify(id)){unchanged++;continue;}const row=union.files.find(x=>x.path===path);ok("sources","union "+path,row&&row.sha===id.git_blob&&row.size_bytes===id.bytes&&row.sha256===id.sha256);if(old){updates++;eq("sources","base tuple "+path,old.git_blob,row.beforeSha);}else added++;delta.push({path,before:old||null,after:id});
 }
 eq("sources","closure delta",[unchanged,updates,added,total],[34,5,3,1018542]);
 for(const path of Object.keys(oldCanon))ok("sources","no dropped pin "+path,Object.hasOwn(canon,path));
 const suffix=I.decoder.slice(I.decoder.indexOf("const SELECTED=")),oldSuffix=I.decoder_base.slice(I.decoder_base.indexOf("const SELECTED="));eq("transport","complete decoder executable suffix",suffix,oldSuffix);eq("transport","suffix bytes",H.utf8(suffix).length,24192);
 ok("transport","failure-only outcome gate preserved",suffix.includes('r.original_job_conclusion==="failure"')&&suffix.includes('scope.original_job==="failure"'));
 ok("transport","factual failure summary comparison preserved",suffix.includes('summary.failure_status_matches===(report.status==="failed")'));
 let norm=I.producer;const scopes=d.files.find(x=>x.role==="producer").edits.slice(-3);for(const e of scopes.slice().reverse()){eq("transport","unique prose replacement",norm.split(e.after).length,2);norm=norm.replace(e.after,e.before);}
 const val="def validate_spec():",tail=norm.slice(norm.indexOf(val)),oldTail=I.producer_base.slice(I.producer_base.indexOf(val));eq("transport","complete producer validation/transport with only scope-prose inverse",tail,oldTail);
 const definitions=[];const lines=I.producer_base.split("\n");for(let n=0;n<lines.length;n++){if(!/^(def|class) /.test(lines[n])||lines[n].startsWith("def main("))continue;let end=n+1;while(end<lines.length&&(lines[end]===""||/^\s/.test(lines[end])))end++;const raw=lines.slice(n,end).join("\n");ok("transport","definition "+lines[n],I.producer.includes(raw));definitions.push(lines[n]);}
 eq("transport","19 nonmain declarations",definitions.length,19);
 ok("transport","no new terminal sidecar selector",suffix.includes('const ORDER=["inspection.json",...SELECTED.map(x=>x[1]),"derived-movement-sections.json.gz"];'));
 const selected=I.producer.slice(I.producer.indexOf("SELECTED = ("),I.producer.indexOf("\ndef capture_binding"));eq("transport","same exact source selectors",selected,I.producer_base.slice(I.producer_base.indexOf("SELECTED = ("),I.producer_base.indexOf("\ndef capture_binding")));
 for(const literal of ["MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512","PORTABLE_TOTAL = 4 << 20","REPORT_LIMIT = 16 << 20","timeout=60",'"retention-days: 90"'.slice(1,-1)])ok("bounds",literal,literal==="retention-days: 90"?I.workflow.includes(literal):I.producer.includes(literal));
 eq("bounds","unchanged producer download count",(I.producer.match(/download_original\(OUT \/ "original.zip"\)/g)||[]).length,1);
 return {schema:1,kind:"rf1_conditional_reader_static_proof",state:"pass_preparation_only",ready:false,checks:Object.values(counts).reduce((a,b)=>a+b,0),groups:counts,indexed:stats,unified:hunks,source_counts:{prior:39,unchanged,updated:updates,added,current:42,full_body_bytes:total},source_delta:delta,decoder_executable_suffix:H.identity(suffix),producer_normalized_validation_transport:H.identity(tail),unchanged_nonmain_declarations:definitions,registered_identity:{run_id:spec.run_id,job_id:spec.job_id,run_attempt:spec.run_attempt,registration:H.identity(I.registration)},registration_delta:H.identity(I.registration_delta),composition_peer:H.identity(I.composition_peer),unknown_fields:unknown,limitations:"Only source preparation was executed. No producer/factory/parser/log/original/native/ref action. Exact actual terminal fill and actual-outcome compatibility remain required; failure-only inherited decoder is not clearance for an unknown success outcome. Root complete-tree provenance is a separate composition gate."};
}
