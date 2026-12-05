(function verifyFerryFreshOpeningReader(input,H){
 function req(ok,code){if(!ok)throw Error(code);}
 function same(a,b){return JSON.stringify(a)===JSON.stringify(b);}
 function fact(raw){return H.identity(raw);}
 function afterEdits(raw,edits,reverse){
  let out=raw;
  for(let i=edits.length-1;i>=0;i--){const e=edits[i],at=reverse?e.candidate_start:e.base_start,before=reverse?e.after:e.before,after=reverse?e.before:e.after;req(Number.isSafeInteger(at)&&at>=0&&out.slice(at,at+before.length)===before,"INDEXED_MATCH");out=out.slice(0,at)+after+out.slice(at+before.length);}
  return out;
 }
 function applyPatch(raw,part,reverse){
  const lines=part.split("\n"),source=raw.split("\n");req(source.pop()==="","TRAILING_NEWLINE");let out=[],at=0,hunks=0,i=0;
  while(i<lines.length){
   const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);if(!m){i++;continue;}
   const start=+(reverse?m[3]:m[1])-1,oldCount=+(reverse?m[4]:m[2]),newCount=+(reverse?m[2]:m[4]);req(start>=at,"HUNK_ORDER");out.push(...source.slice(at,start));at=start;i++;let old=0,neo=0;
   while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){
    const l=lines[i++];if(l===""){req(i===lines.length,"EMPTY_PATCH_ROW");break;}let tag=l[0],text=l.slice(1);req(" +-".includes(tag),"PATCH_TAG");if(reverse)tag=tag==="+"?"-":tag==="-"?"+":tag;
    if(tag===" "||tag==="-"){req(source[at]===text,"PATCH_ORIGINAL_LINE");at++;old++;}
    if(tag===" "||tag==="+"){out.push(text);neo++;}
   }
   req(old===oldCount&&neo===newCount,"HUNK_COUNTS");hunks++;
  }
  out.push(...source.slice(at));return {raw:out.join("\n")+"\n",hunks};
 }
 function pyFunctions(raw){
  const lines=raw.split("\n"),out={};
  for(let i=0;i<lines.length;i++){const m=/^def ([A-Za-z_]\w*)\(/.exec(lines[i]);if(!m)continue;let e=i+1;while(e<lines.length&&(lines[e]===""||/^[ \t]/.test(lines[e])))e++;while(e>i+1&&lines[e-1]==="")e--;out[m[1]]=lines.slice(i,e).join("\n");}return out;
 }
 function jsFunctions(raw){
  const lines=raw.split("\n"),out={};
  for(let i=0;i<lines.length;i++){const m=/^function ([A-Za-z_]\w*)\(/.exec(lines[i]);if(!m)continue;let e=i;if(!lines[i].endsWith("}")){e=i+1;while(e<lines.length&&lines[e]!=="}")e++;req(e<lines.length,"JS_FUNCTION_END");}out[m[1]]=lines.slice(i,e+1).join("\n");}return out;
 }
 function between(raw,a,b){const st=raw.indexOf(a),end=raw.indexOf(b,st+a.length);req(st>=0&&end>st,"SPAN_ANCHORS");return raw.slice(st,end);}
 function jsonMatch(raw,pattern){const m=pattern.exec(raw);req(m,"JSON_SPAN");return JSON.parse(m[1].replace(/\bTrue\b/g,"true").replace(/\bFalse\b/g,"false").replace(/\bNone\b/g,"null"));}
 const derivation=JSON.parse(input.derivation),results=[];
 req(derivation.ready===false&&derivation.artifacts.length===4,"DERIVATION_SCOPE");
 const patchParts=input.patch.split(/(?=^diff --git )/m).filter(Boolean);req(patchParts.length===4,"PATCH_PARTS");
 for(let i=0;i<derivation.artifacts.length;i++){
  const row=derivation.artifacts[i],base=input.base[row.name],candidate=input.final[row.name];
  req(typeof base==="string"&&typeof candidate==="string"&&/^[\x00-\x7f]*$/.test(base+candidate),"ASCII_OFFSETS");
  req(same(fact(base),row.base)&&same(fact(candidate),row.candidate),"ARTIFACT_HASH");
  req(afterEdits(base,row.edits,false)===candidate&&afterEdits(candidate,row.edits,true)===base,"WHOLE_INDEXED_REVERSAL");
  req(patchParts[i].startsWith("diff --git a/"+row.path+" b/"+row.path+"\n"),"PATCH_PATH");
  const f=applyPatch(base,patchParts[i],false),r=applyPatch(candidate,patchParts[i],true);
  req(f.raw===candidate&&r.raw===base&&f.hunks===row.unified_hunks&&r.hunks===row.unified_hunks,"WHOLE_UNIFIED_REVERSAL");
  results.push({name:row.name,base:row.base,candidate:row.candidate,indexed_spans:row.edits.length,unified_hunks:f.hunks,forward_exact:true,reverse_exact:true});
 }
 const P=input.final.producer,W=input.final.workflow,D=input.final.decoder,S=JSON.parse(input.final.spec);
 req(S.ready===false&&S.source_commit==="b0c9d0e12c1b2c04067f71e6339641b45fa64a17"&&S.source_role==="push_head"&&S.source_commit===S.event_head&&S.helper_parent===S.source_commit,"FIXED_PENDING_SOURCE");
 req(same(S,jsonMatch(W,/^        (\{"schema":[^\n]+)$/m))&&same(S,jsonMatch(D,/^const FIXED_SPEC=(.+);$/m)),"SPEC_EMBEDDINGS");
 const bodyStart=W.indexOf('          """Inspect'),bodyEnd=W.indexOf("\n      - name: Retain",bodyStart);req(bodyStart>0&&bodyEnd>bodyStart,"WORKFLOW_BODY_SPAN");
 const embedded=W.slice(bodyStart,bodyEnd).split("\n").map(l=>{req(l===""||l.startsWith("          "),"WORKFLOW_BODY_INDENT");return l.slice(10);}).join("\n")+"\n";
 req(embedded===P,"COMPLETE_PRODUCER_EMBEDDING");
 const fixed=jsonMatch(P,/FIXED = (\{[\s\S]*?\n\})\n\n/); // Python True converted below by caller-neutral lexical replacement
 const wanted={...S};delete wanted.ready;delete wanted.original_full_job_log;
 req(same(fixed,wanted),"PRODUCER_FIXED_SPEC");
 const sources=jsonMatch(P,/CANONICAL_SOURCES = (\{[\s\S]*?\n\})/),canonical=jsonMatch(D,/^const CANONICAL=(.+);$/m);
 req(Object.keys(sources).length===13&&Object.keys(canonical).length===13&&input.canonicalSources.length===13,"CANONICAL_13");
 for(const row of input.canonicalSources){const id=fact(row.raw);req(sources[row.path]===id.git_blob&&same(canonical[row.path],{bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob}),"CANONICAL_BYTES");}
 const bpf=pyFunctions(input.base.producer),cpf=pyFunctions(P),sharedPython=[];
 req(same(Object.keys(bpf),Object.keys(cpf)),"PY_FUNCTION_SET");
 for(const name of Object.keys(bpf))if(name!=="main"){req(bpf[name]===cpf[name],"UNCHANGED_PY_"+name);sharedPython.push(name);}
 const bjf=jsFunctions(input.base.decoder),cjf=jsFunctions(D),changedJs=new Set(["fail","validateReceipt","parseHostedLog","originalReportBytes","derivedObserverBytes"]),sharedJs=[];
 req(same(Object.keys(bjf),Object.keys(cjf)),"JS_FUNCTION_SET");
 for(const name of Object.keys(bjf))if(!changedJs.has(name)){req(bjf[name]===cjf[name],"UNCHANGED_JS_"+name);sharedJs.push(name);}
 req(cjf.validateReceipt.replace("original_failed_ferry_fresh_opening_report_custody_only","original_failed_ferry_protocol_report_custody_only")===bjf.validateReceipt,"RECEIPT_LOGIC_ONLY_KIND");
 for(const name of ["originalReportBytes","derivedObserverBytes"])req(cjf[name].replace("verified_original_failed_ferry_fresh_opening_report_transport","verified_original_failed_ferry_protocol_report_transport")===bjf[name],"ACCESSOR_ONLY_KIND");
 const climit=cjf.parseHostedLog.split("\n").find(l=>l.startsWith("  limitations:")),blimit=bjf.parseHostedLog.split("\n").find(l=>l.startsWith("  limitations:"));
 req(climit&&blimit&&cjf.parseHostedLog.replace("verified_original_failed_ferry_fresh_opening_report_transport","verified_original_failed_ferry_protocol_report_transport").replace(climit,blimit)===bjf.parseHostedLog,"PARSE_LOGIC_ONLY_KIND_SCOPE");
 const framing=between(D," function begin(text,omitted,line){"," const receipt=U.strictJson");
 req(framing===between(input.base.decoder," function begin(text,omitted,line){"," const receipt=U.strictJson"),"FRAMING_EXACT");
 req(D.match(/^const LIMITS=.*$/m)[0]===input.base.decoder.match(/^const LIMITS=.*$/m)[0],"LIMITS_EXACT");
 const ps=P.match(/SELECTED = \(([\s\S]*?)\n\)/)[1];req(ps.includes('"result.json", "original-result.json.gz", 16777216')&&ps.includes('"diagnostic-watchdog-modern-smoke.txt", "original-watchdog-modern-smoke.txt", 1048576, "original_watchdog", None, False'),"WATCHDOG_FIXED_SELECTOR");
 req(same(jsonMatch(D,/^const SELECTED=(.+);$/m),[["result.json","original-result.json.gz",16777216,"original_report",null],["diagnostic-watchdog-modern-smoke.txt","original-watchdog-modern-smoke.txt",1048576,"original_watchdog",null]]),"PAIRED_SELECTIONS");
 const metadata=JSON.parse(input.metadata),terminal=JSON.parse(input.terminal);
 req(metadata.head===S.source_commit&&metadata.run_id===S.run_id&&metadata.job_id===S.job_id&&metadata.attempt===S.run_attempt&&metadata.event===S.source_event&&metadata.conclusion===S.job_conclusion,"SAVED_METADATA_SOURCE");
 const art=metadata.artifact_metadata.artifacts.find(a=>a.id===S.artifact_id);
 req(art&&art.size_in_bytes===S.artifact_bytes&&art.digest==="sha256:"+S.artifact_sha256&&art.name===S.artifact_name&&art.workflow_run.id===S.run_id&&art.workflow_run.head_sha===S.event_head&&art.workflow_run.head_branch===S.source_branch,"SAVED_ARTIFACT_BINDING");
 req(terminal.commit===S.source_commit&&terminal.tree===S.source_tree&&same(terminal.ordered_parents,[S.source_parent]),"SAVED_ORDERED_PARENT_TREE");
 return {schema:1,kind:"static_unlaunched_ferry_fresh_opening_reader_preservation_proof",status:"passed",ready:false,artifacts:results,complete_indexed_and_unified_forward_reverse:true,complete_embedded_python_equal:true,fixed_specs_equal:true,canonical_original_sources:13,shared_python_functions:sharedPython,shared_javascript_functions:sharedJs,unchanged_framing_bytes:H.utf8(framing).length,unchanged_limits:true,receipt_and_parse_logic_changes_only_kind_and_scope:true,watchdog_manifest_conditional:true,saved_metadata_binding:true,scope:"Static exact-byte and source binding only; no Python/YAML runtime, factory/log invocation, native acceptance, original acquisition, reference write, or source efficacy claim."};
})
