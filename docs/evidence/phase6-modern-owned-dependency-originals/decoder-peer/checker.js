function checkModern529bDecoder(G,I){
 "use strict";const checks=[];function ok(label,value,detail){checks.push({label,ok:!!value,...(detail===undefined?{}:{detail})});if(!value)throw Error(label);}
 const expected={decoder:"e99e735bf318b61d19b876e76715b316e467e796",base_decoder:"42dbf4fcbbd9ec234f1cfdbd48aaef8d12b94abe",producer:"57f18da563926eb7acc5fb3e2f556d0dfbc078b1",workflow:"974476edbad506bf5660adfd7ff35b74f14556bc",spec:"77bc51a96da8a9ab3e2bc8940952653bd0578f70",derivation:"a601a81bae607f94b2c3048a20d6a438b93c3fe0",source_map:"f390297dd423b7f314c8742b3185c4b17dd2081d",terminal:"6bd285168bf9f0e0a26046171f516b4f1f28f3eb",spent_log:"7361635afe798fe49494c10153fe6ba89a3496c8"};
 const inputIds={};for(const [k,sha]of Object.entries(expected)){inputIds[k]=G.identity(I[k]);ok("complete immutable input "+k,inputIds[k].git_blob===sha);}
 function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return false;const ak=Object.keys(a).sort(),bk=Object.keys(b).sort();return ak.length===bk.length&&ak.every((k,i)=>k===bk[i]&&same(a[k],b[k]));}
 const deriv=JSON.parse(I.derivation),baseTexts={},rewrites=[];
 for(const a of deriv.artifacts){
  const current=I[a.key];ok("candidate full identity "+a.key,same(G.identity(current),a.candidate));
  let prior=current;
  for(let i=a.edits.length-1;i>=0;i--){const e=a.edits[i];ok("reverse span "+a.key+":"+i,prior.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);prior=prior.slice(0,e.index_utf16)+e.before+prior.slice(e.index_utf16+e.after.length);}
  ok("full reconstructed baseline identity "+a.key,same(G.identity(prior),a.baseline));baseTexts[a.key]=prior;
  if(a.key==="decoder")ok("independently fetched decoder baseline exact",prior===I.base_decoder);
  let restored=prior;for(const [i,e]of a.edits.entries()){ok("forward span "+a.key+":"+i,restored.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);restored=restored.slice(0,e.index_utf16)+e.after+restored.slice(e.index_utf16+e.before.length);}
  ok("full forward exact "+a.key,restored===current);rewrites.push({key:a.key,spans:a.edits.length,baseline:a.baseline,candidate:a.candidate});
 }
 ok("four exact artifacts/fourteen spans",rewrites.length===4&&rewrites.reduce((n,x)=>n+x.spans,0)===14);
 const de=deriv.artifacts.find(a=>a.key==="decoder");ok("decoder three metadata/comment spans",de.edits.length===3&&de.edits[0].index_utf16===0&&de.edits[1].label==="matching fixed original spec"&&de.edits[2].label==="matching nineteen full source identities");
 const at=I.decoder.indexOf("const SELECTED="),oldAt=I.base_decoder.indexOf("const SELECTED=");ok("full selected-through-footer preservation",at>0&&oldAt>0&&I.decoder.slice(at)===I.base_decoder.slice(oldAt));
 const tailId=G.identity(I.decoder.slice(at));ok("complete preserved tail byte size",tailId.size_bytes===18456);
 const names=[...I.decoder.slice(at).matchAll(/^function ([A-Za-z0-9_]+)\(/gm)].map(m=>m[1]);ok("fifteen inherited whole top-level functions",names.length===15);
 function jsonConst(text,name){const m=new RegExp("^const "+name+"=(.*);$","m").exec(text);if(!m)throw Error(name);return JSON.parse(m[1]);}
 const spec=JSON.parse(I.spec),fixed=jsonConst(I.decoder,"FIXED_SPEC"),pins=jsonConst(I.decoder,"CANONICAL"),selected=jsonConst(I.decoder,"SELECTED");
 ok("decoder exact ready-false spec",same(spec,fixed)&&spec.ready===false);
 ok("nineteen full source pins",Object.keys(pins).length===19);
 const producerPins=JSON.parse(I.producer.match(/^CANONICAL_SOURCES = (\{[\s\S]*?^\})/m)[1]);
 ok("producer and decoder source path vector",same(Object.keys(pins),Object.keys(producerPins)));
 for(const [path,pin]of Object.entries(pins)){
  ok("producer source Git identity "+path,producerPins[path]===pin.git_blob);
  const rehash=I.canonical_rehash.find(x=>x.path===path);ok("independently rehashed full canonical "+path,rehash&&same(pin,{bytes:rehash.identity.size_bytes,sha256:rehash.identity.sha256,git_blob:rehash.identity.git_blob}));
 }
 const changes=JSON.parse(I.source_map).source_changes;
 for(const c of changes)ok("final four-source map binding "+c.path,same(pins[c.path],{bytes:c.candidate.size_bytes,sha256:c.candidate.sha256,git_blob:c.candidate.git_blob}));
 const oldPins=jsonConst(I.base_decoder,"CANONICAL"),delta={unchanged:[],changed:[],added:[],removed:[]};
 for(const k of Object.keys(pins))if(!(k in oldPins))delta.added.push(k);else(same(pins[k],oldPins[k])?delta.unchanged:delta.changed).push(k);
 for(const k of Object.keys(oldPins))if(!(k in pins))delta.removed.push(k);
 ok("canonical selection-only delta counts",delta.unchanged.length===14&&delta.changed.length===3&&delta.added.length===2&&delta.removed.length===1);
 ok("sixteen original selectors unchanged",selected.length===16&&same(selected,jsonConst(I.base_decoder,"SELECTED")));
 const env=I.workflow.match(/^      TERMINAL_SPEC_JSON: >-\n        (\{.*\})$/m);ok("workflow exact spec embedding",env&&same(JSON.parse(env[1]),spec));
 const first=I.producer.split("\n")[0],start=I.workflow.indexOf("          "+first),end=I.workflow.indexOf("\n      - name: Retain complete original ZIP",start);
 ok("complete producer block delimiters",start>=0&&end>start);
 const embedded=I.workflow.slice(start,end+1).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n");ok("complete executable producer embedding",embedded===I.producer);
 const py=I.producer.match(/^FIXED = (\{[\s\S]*?^\})/m)[1].replace(/"(?:\\.|[^"\\])*"|\b(?:True|False|None)\b/g,t=>t[0]==='"'?t:t==="True"?"true":t==="False"?"false":"null");
 const pyFixed=JSON.parse(py),withoutReady={...spec};delete withoutReady.ready;ok("producer FIXED matches whole pending spec",same(pyFixed,withoutReady));
 ok("same unchanged runtime limits literal",I.decoder.match(/^const LIMITS=.*$/m)[0]===I.base_decoder.match(/^const LIMITS=.*$/m)[0]);
 for(const fragment of ['utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"','gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"','logBytes:16*1024*1024','payloadTotal:4*1024*1024','memberBytes:32*1024*1024','zipBytes:128*1024*1024','expandedBytes:512*1024*1024','members:1024'])ok("unchanged utility/cap "+fragment,I.decoder.includes(fragment));
 ok("strict expected filled spec required",I.decoder.includes('s.ready===true&&same(s,{...FIXED_SPEC,ready:true})'));
 ok("full source ancestry asserted",I.decoder.includes('same(r.source_parents,[s.base_commit])'));
 ok("native acceptance prohibited",I.decoder.includes('r.native_acceptance_granted===false')&&I.decoder.includes('r.strict_replay.executed===false'));
 ok("exact required numbered-step metadata enforcement",I.decoder.includes("for(const required of s.required_job_steps)")&&I.decoder.includes('FIXED_FULL_FAILURE_SKIPPED_ABSENCE_AND_CUSTODY_STEPS'));
 ok("original log permanently unavailable in spec",spec.original_full_job_log.state==="retrieval_failed"&&spec.original_full_job_log.git_blob===null&&spec.original_full_job_log.bytes===null&&spec.original_full_job_log.sha256===null&&spec.original_full_job_log.original_request_count===1&&spec.original_full_job_log.endpoint_consumed===true&&spec.original_full_job_log.retry_allowed===false);
 const receipt=JSON.parse(I.spent_log);ok("corrected receipt confirms no original log",receipt.original_log_available===false&&receipt.budget_spent===true&&receipt.requests===1&&receipt.response_kind==="tool_error_text_not_a_job_log"&&receipt.received_response.size_bytes===114);
 const terminal=JSON.parse(I.terminal),job=terminal.jobs.jobs.find(x=>x.id===spec.job_id);
 ok("saved terminal run/source bindings",terminal.run.id===spec.run_id&&terminal.run.run_attempt===spec.run_attempt&&terminal.run.head_sha===spec.source_commit&&terminal.run.head_branch===spec.source_branch&&terminal.run.path===spec.source_workflow&&terminal.run.event==="push"&&terminal.run.status==="completed"&&terminal.run.conclusion==="failure");
 ok("saved terminal source tree/ordered parent",terminal.commit.sha===spec.source_commit&&terminal.commit.tree.sha===spec.source_tree&&same(terminal.commit.parents.map(x=>x.sha),spec.source_parents));
 ok("saved terminal selected job",job&&job.run_id===spec.run_id&&job.name===spec.job_name&&job.status==="completed"&&job.conclusion==="failure");
 for(const required of spec.required_job_steps){const match=job.steps.filter(x=>x.number===required.number);ok("saved exact job step "+required.number,match.length===1&&Object.entries(required).every(([k,v])=>match[0][k]===v));}
 ok("original artifact and helper roles are fixed",spec.artifact_id===15919424039&&spec.artifact_bytes===42612&&spec.artifact_sha256==="bc1dbdf950294b7b49f959c8e2e60f055744d7bb5f1a10e799e6461ed808e605"&&spec.helper_parent===spec.source_commit&&spec.source_checkout_role==="diagnostic_push_head");
 return {schema:1,kind:"independent_modern529b_decoder_pairing_and_preservation_proof",passed:true,check_count:checks.length,checks,input_identities:inputIds,reconstructed_artifacts:rewrites,whole_preserved_decoder_tail:tailId,inherited_function_names:names,canonical_selection_delta:delta,canonical_rehash:I.canonical_rehash,scope:["Independent static complete decoder read, exact three-span reversal and whole18,456-byte retained SELECTED-through-footer preservation; no decoder factory or actual/synthetic accepted log executed.","Producer/archive implementation is a separate peer scope. This proof verifies its complete embedding/FIXED/source pairing and fourteen-artifact-span preservation only.","All nineteen saved source bodies were independently rehashed; concrete actual candidate tree/ref/source-path readback remains root's separate gate.","Original full job-log request is consumed and yielded only a114-byte tool error. No original log bytes are claimed or reacquired. Saved terminal metadata binds the failure/skipped/custody step vector.","No artifact or original endpoint acquisition, native work, source modification, refs or acceptance inference."]};
}
