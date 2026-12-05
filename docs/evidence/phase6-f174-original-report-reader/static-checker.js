/* Pure V8 static F174 reader adaptation checker. Input contract: check(G, {base, candidate, canonicalInputs, terminal, artifact_metadata, tree_binding, custody}). Each base/candidate role is its complete UTF-8 string; canonicalInputs maps actual source path to complete UTF-8 string. No producer/decoder factory or hosted log execution. */
(function checkF174Reader(G,I){
"use strict";
const EXPECTED={"baselines":{"producer":{"size_bytes":28256,"sha256":"09f7b10dc43d3afdb24f5b07592199b5e95b4f1ed7f12e7354e7e0054af828b0","git_blob":"03390d1c94535eb47f521b6c2435fa82a5ee797f"},"workflow":{"size_bytes":36503,"sha256":"c0cdc9471c4e2ae42eadfaa95bf56e053147164a1c70080f5ebe0e63fb8ad01b","git_blob":"24fe404cecd840b11add4085c49aeb57413742e7"},"spec":{"size_bytes":1592,"sha256":"9706428689a5daca6e716cb5e9fbd65abdd4aca3bc0c3640fa2cf5e4b572c3ef","git_blob":"9a8525b19ad907409128018db0a4f45ee5617845"},"decoder":{"size_bytes":29382,"sha256":"5e0ecd26135992ddec3f6ec6668f9558abf03d593d8e471484024f865d6f28e3","git_blob":"623451dac831271e9cfae4d13780ba4b804beae2"}},"candidate":{"producer":{"size_bytes":28388,"sha256":"2d371dea39215414f019eb61f5f031629bcabac82645bd94ea43e5453753b9f8","git_blob":"b559dd772624301269aa3ca93fa6b7ba63a80620"},"workflow":{"size_bytes":36629,"sha256":"04d3e69026308896b1182bc7abf5800a0783bfcb45f90e62e03fe65f590f5551","git_blob":"c62fbbdb7123db75e424b6a53d1512f50003634a"},"spec":{"size_bytes":1586,"sha256":"9aed1d0067f8844f720e373a6ace853aec67bac0ca11b5c6db59692a3dcb9113","git_blob":"813a952af29d08803c6ce5a6ff522a6994b8fb70"},"decoder":{"size_bytes":29373,"sha256":"21c26011aa0cbb06236c268bc8cb9f4209e6125d4b2ef0f72c448602a42d5379","git_blob":"ab24c7792ca185731af94d8cbd5c90a5dbc3cc70"},"derivation":{"size_bytes":97057,"sha256":"5027a64da8280f8c34ef7bcbf25f4fe7d4dd211bab8c3ee670c6b2920ec320ed","git_blob":"de15ed10a5dd3dc4bb4d7cbaa915c6c196c8369c"},"patch":{"size_bytes":30542,"sha256":"d702b4068ada35754e215b91f879a46f8c9cd754f6f3d648790be8c255bf4ed7","git_blob":"26a8e93a7ab5b78eabb6a8ede4fc09646d80dc68"},"source_binding":{"size_bytes":14070,"sha256":"b26a73a42868ecd94213e5a052c2ae0837f819cc08df91b11ff1075c57d4640c","git_blob":"17909e0b3d0ae5fd7af0d862f18f43f99f9a24d1"}},"saved_inputs":{"terminal":{"size_bytes":19358,"sha256":"0283345c270d90b8e373ff2c10805e16a55020db5c612b22e04f38d63971e818","git_blob":"ab9998dee34b6be11fc973a48dfea6a4353d3095"},"artifact_metadata":{"size_bytes":1278,"sha256":"f1f97c7948525223d6efcf39c57c9521d9d052b52fb5ad885460a4b88ca0644b","git_blob":"ec6e81f7ab4499dd438a87514c7cd71fa3920771"},"tree_binding":{"size_bytes":753,"sha256":"b2493b777b4e2aed1524d494f253d6c4b56e5ade23c16521425e1dfee9b4ef79","git_blob":"6c517bc00f629873f2170f17f42109b58f3b752e"},"custody":{"size_bytes":638,"sha256":"291d8e817f1eabd474556fd6567b62f47a3ed41a77b1a05d7e170c35f420feb8","git_blob":"496f3a285788cbfbeb43f61216b08d607272b890"}}};

const checks=[];
function need(ok,label,details){if(!ok)throw new Error("F174_READER_STATIC_"+label);checks.push({label,ok:true,...(details===undefined?{}:{details})});}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return same(x,y)&&x.every(k=>same(a[k],b[k]));}
for(const [r,id] of Object.entries(EXPECTED.baselines))need(same(G.identity(I.base[r]),id),"baseline_identity_"+r);
for(const [r,id] of Object.entries(EXPECTED.candidate))need(same(G.identity(I.candidate[r]),id),"candidate_identity_"+r);
for(const [r,id] of Object.entries(EXPECTED.saved_inputs))need(same(G.identity(I[r]),id),"saved_identity_"+r);
const D=JSON.parse(I.candidate.derivation),B=JSON.parse(I.candidate.source_binding),S=JSON.parse(I.candidate.spec),S0=JSON.parse(I.base.spec);
need(same(D.files.map(f=>f.name),["producer","workflow","spec","decoder"]),"derivation_exact_roles");
let edits=0;
for(const f of D.files){
 need(same(f.before,G.identity(I.base[f.name]))&&same(f.after,G.identity(I.candidate[f.name])),"derivation_identities_"+f.name);
 let t=I.base[f.name];
 for(let n=0;n<f.edits.length;n++){const e=f.edits[n];need(Number.isSafeInteger(e.index)&&e.index>=0&&t.slice(e.index,e.index+e.before.length)===e.before,"indexed_before_"+f.name+"_"+n);t=t.slice(0,e.index)+e.after+t.slice(e.index+e.before.length);edits++;}
 need(t===I.candidate[f.name],"indexed_whole_forward_"+f.name);
 for(let n=f.edits.length-1;n>=0;n--){const e=f.edits[n];need(t.slice(e.index,e.index+e.after.length)===e.after,"indexed_after_"+f.name+"_"+n);t=t.slice(0,e.index)+e.before+t.slice(e.index+e.after.length);}
 need(t===I.base[f.name],"indexed_whole_reverse_"+f.name);
}
need(edits===18,"exact_eighteen_spans");
need(same(D.files.map(f=>f.edits.length),[6,8,1,3]),"span_distribution");
const fileNames={producer:"ferry-originals-reader.py",workflow:"ferry-originals-workflow.yml",spec:"ferry-originals-spec.json",decoder:"ferry-originals-decoder.js"};
const pl=I.candidate.patch.split("\n");need(pl.pop()==="","patch_final_LF");
let pi=0,hunkCount=0;const patchCounts={};
function applyHunks(raw,hunks,reverse,role){
 need(raw.endsWith("\n"),"patch_input_final_LF_"+role+"_"+reverse);const lines=raw.slice(0,-1).split("\n"),out=[];let cursor=0;
 for(let n=0;n<hunks.length;n++){
  const h=hunks[n],start=reverse?h.ns:h.os,count=reverse?h.nc:h.oc;let pos=start-1,used=0,written=0;
  need(pos>=cursor&&pos<=lines.length,"patch_order_"+role+"_"+reverse+"_"+n);out.push(...lines.slice(cursor,pos));
  for(const op of h.ops){const tag=reverse?(op.tag==="+"?"-":op.tag==="-"?"+":" "):op.tag;
   if(tag!=="+" ){need(lines[pos]===op.text,"patch_literal_"+role+"_"+reverse+"_"+n+"_"+used);pos++;used++;}
   if(tag!=="-"){out.push(op.text);written++;}
  }
  need(used===count&&written===(reverse?h.oc:h.nc),"patch_counts_"+role+"_"+reverse+"_"+n);cursor=pos;
 }
 out.push(...lines.slice(cursor));return out.join("\n")+"\n";
}
for(const role of Object.keys(fileNames)){
 need(pl[pi++]==="--- a/"+fileNames[role]&&pl[pi++]==="+++ b/"+fileNames[role],"patch_headers_"+role);
 const hunks=[];
 while(pi<pl.length&&!pl[pi].startsWith("--- a/")){
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(pl[pi++]);need(!!m,"patch_hunk_header_"+role+"_"+hunks.length);
  const h={os:Number(m[1]),oc:Number(m[2]),ns:Number(m[3]),nc:Number(m[4]),ops:[]};
  while(pi<pl.length&&!pl[pi].startsWith("@@ ")&&!pl[pi].startsWith("--- a/")){
   const l=pl[pi++];need(l.length>0&&[" ","+","-"].includes(l[0]),"patch_operation_"+role+"_"+pi);h.ops.push({tag:l[0],text:l.slice(1)});
  }
  hunks.push(h);hunkCount++;
 }
 patchCounts[role]=hunks.length;
 need(applyHunks(I.base[role],hunks,false,role)===I.candidate[role],"patch_whole_forward_"+role);
 need(applyHunks(I.candidate[role],hunks,true,role)===I.base[role],"patch_whole_reverse_"+role);
}
need(pi===pl.length&&hunkCount===15,"complete_fifteen_hunks");need(same(patchCounts,{producer:5,workflow:7,spec:1,decoder:2}),"hunk_distribution");
function pyDef(src,name){
 const lines=src.split("\n"),start=lines.findIndex(x=>x.startsWith("def "+name+"("));need(start>=0,"python_definition_found_"+name);
 let end=start+1;while(end<lines.length&&(lines[end]===""||/^\s/.test(lines[end])))end++;while(end>start+1&&lines[end-1]==="")end--;return lines.slice(start,end).join("\n")+"\n";
}
const P=I.candidate.producer,P0=I.base.producer,J=I.candidate.decoder,J0=I.base.decoder,W=I.candidate.workflow;
const names=[...P0.matchAll(/^def (\w+)\(/gm)].map(x=>x[1]).filter(x=>x!=="main");
need(names.length===17,"seventeen_complete_inherited_definitions");
const definitionIdentities=[];
for(const name of names){const raw=pyDef(P,name);need(raw===pyDef(P0,name),"complete_python_definition_unchanged_"+name);definitionIdentities.push({name,...G.identity(raw)});}
const noRedirect=s=>s.slice(s.indexOf("class NoRedirect("),s.indexOf("\nOPENER = "));
need(noRedirect(P)===noRedirect(P0),"complete_NoRedirect_unchanged");
const suffix=J.slice(J.indexOf("const SELECTED=")),suffix0=J0.slice(J0.indexOf("const SELECTED="));
need(suffix===suffix0,"whole_decoder_after_canonical_constants_unchanged");
need(J.match(/^const LIMITS=.*$/m)[0]===J0.match(/^const LIMITS=.*$/m)[0],"complete_decoder_limits_unchanged");
need(J.slice(J.indexOf("(function"),J.indexOf("const FIXED_SPEC="))===J0.slice(J0.indexOf("(function"),J0.indexOf("const FIXED_SPEC=")),"factory_prefix_and_limits_unchanged");
const decoderFunctionNames=[...suffix.matchAll(/^function (\w+)\(/gm)].map(x=>x[1]);need(decoderFunctionNames.length===19,"nineteen_complete_decoder_functions_preserved");
const embedded=P.slice(0,-1).split("\n").map(x=>"          "+x).join("\n")+"\n";
need(W.split(embedded).length===2,"whole_python_embedded_exactly_once");
const env=/TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/.exec(W);need(!!env&&same(JSON.parse(env[1]),S),"workflow_spec_exact");
const decoderSpec=/^const FIXED_SPEC=(.*);$/m.exec(J);need(!!decoderSpec&&same(JSON.parse(decoderSpec[1]),S),"decoder_spec_exact");
function pyObject(raw,name){const start=raw.indexOf(name+" = "),end=raw.indexOf("\n}\n",start)+2;need(start>=0&&end>start,"python_object_"+name);return JSON.parse(raw.slice(start+name.length+3,end).replace(/\bTrue\b/g,"true").replace(/\bFalse\b/g,"false").replace(/\bNone\b/g,"null"));}
const fixed=pyObject(P,"FIXED"),sf={...S};delete sf.ready;delete sf.original_full_job_log;need(same(fixed,sf),"FIXED_matches_exact_spec_fields");
const pins=pyObject(P,"CANONICAL_SOURCES"),canonical=JSON.parse(/^const CANONICAL=(.*);$/m.exec(J)[1]);
need(Object.keys(pins).length===13&&Object.keys(canonical).length===13,"exact_thirteen_source_pins");
need(same(Object.keys(pins),Object.keys(canonical)),"source_pin_order");
need(B.canonical_source_rows.length===13&&B.fresh_selected_directory_entries.length===13,"complete_thirteen_fresh_rows");
const sourceIdentities=[];
for(const [path,sha] of Object.entries(pins)){
 const raw=I.canonicalInputs[path],id=G.identity(raw),tuple={bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob};
 need(id.git_blob===sha&&same(tuple,canonical[path]),"complete_source_hash_"+path);
 const row=B.canonical_source_rows.find(x=>x.path===path),entry=B.fresh_selected_directory_entries.find(x=>x.path===path);
 need(row&&same(row,{path,...id}),"binding_whole_source_"+path);
 need(entry&&entry.ref===S.source_commit&&entry.sha===sha&&entry.type==="file"&&entry.size===id.size_bytes,"fresh_directory_entry_"+path);
 sourceIdentities.push({path,...id});
}
const c0=JSON.parse(/^const CANONICAL=(.*);$/m.exec(J0)[1]),oldPaths=Object.keys(c0),newPaths=Object.keys(canonical);
const changed=oldPaths.map((path,i)=>same(c0[path],canonical[newPaths[i]])&&path===newPaths[i]?null:{before_path:path,after_path:newPaths[i]}).filter(Boolean);
need(changed.length===2&&changed.some(x=>x.after_path.endsWith("/RenderedModernTransitJourneys.java"))&&changed.some(x=>x.after_path===S.source_workflow),"only_two_canonical_changes");
need(same(Object.keys(S),Object.keys(S0))&&S.ready===false,"all_spec_fields_preserved_ready_false");
const changedSpecKeys=new Set(["source_commit","source_tree","event_head","source_parent","source_branch","source_workflow","run_id","job_id","artifact_id","artifact_name","artifact_bytes","artifact_sha256","helper_branch","helper_parent","original_full_job_log"]);
for(const key of Object.keys(S0))if(!changedSpecKeys.has(key))need(same(S[key],S0[key]),"unchanged_spec_"+key);
need(S.original_full_job_log.scope===S0.original_full_job_log.scope,"original_log_no_request_scope_preserved");
need(S.helper_parent===S.source_commit&&S.source_commit===S.event_head&&S.source_role==="push_head"&&S.source_event==="push","exact_push_source_roles");
need(S.helper_branch==="diagnostic/phase6-ferry-current-visit-originals-20261205","fixed_helper_branch");
need(S.source_commit==="f17427ed6250b529999c92a4d1f3759df0da42cc"&&S.source_tree==="98981e0c4dbefb08c1ad7bbca6f33783a4abe552","exact_source_tree");
const T=JSON.parse(I.terminal),A=JSON.parse(I.artifact_metadata),C=JSON.parse(I.custody),TB=JSON.parse(I.tree_binding);
need(T.run.id===S.run_id&&T.run.head_sha===S.source_commit&&T.run.event==="push"&&T.run.status==="completed"&&T.run.conclusion==="failure"&&T.run.run_attempt===1&&T.run.path===S.source_workflow&&T.run.head_branch===S.source_branch,"actual_saved_terminal_run");
const job=T.jobs.find(x=>x.id===S.job_id);need(job&&job.run_id===S.run_id&&job.name===S.job_name&&job.status==="completed"&&job.conclusion==="failure","actual_saved_terminal_job");
need(job.steps.find(x=>x.number===7)?.conclusion==="success"&&job.steps.find(x=>x.number===8)?.conclusion==="failure","actual_command_success_strict_failure");
need(T.commit.sha===S.source_commit&&T.commit.tree.sha===S.source_tree&&same(T.commit.parents.map(x=>x.sha),[S.source_parent]),"saved_source_commit_and_parent");
const ar=A.artifacts.find(x=>x.id===S.artifact_id);
need(ar&&ar.size_in_bytes===S.artifact_bytes&&ar.digest==="sha256:"+S.artifact_sha256&&ar.name===S.artifact_name&&!ar.expired&&ar.workflow_run.id===S.run_id&&ar.workflow_run.head_sha===S.source_commit&&ar.workflow_run.head_branch===S.source_branch,"saved_exact_original_artifact");
need(A.artifact_body_requests===0,"saved_artifact_observation_unacquired");
need(C.owner==="/root"&&C.original_requests===1&&C.retry_allowed===false&&C.complete_utf8_saved&&C.boms_preserved&&C.exact_full_git_readback&&same(C.log,{size_bytes:S.original_full_job_log.bytes,sha256:S.original_full_job_log.sha256,git_blob:S.original_full_job_log.git_blob}),"saved_original_log_consumed_and_preserved");
need(TB.commit===S.source_commit&&TB.tree===S.source_tree&&same(TB.ordered_parents,[S.source_parent])&&TB.actual_recursive_complete&&TB.every_actual_leaf_tuple_matches_plan&&TB.every_actual_directory_reencoded,"saved_whole_source_tree_binding");
for(const r of Object.keys(EXPECTED.saved_inputs))need(same(B.saved_inputs[r],EXPECTED.saved_inputs[r]),"binding_saved_metadata_"+r);
const selectorBlock=raw=>raw.slice(raw.indexOf("REPORT_LIMIT = "),raw.indexOf("def capture_binding("));
need(selectorBlock(P)===selectorBlock(P0),"complete_report_and_watchdog_selector_block_unchanged");
need(P.match(/^MAX_ZIP,.*$/m)[0]===P0.match(/^MAX_ZIP,.*$/m)[0]&&P.match(/^PORTABLE_TOTAL.*$/m)[0]===P0.match(/^PORTABLE_TOTAL.*$/m)[0],"unchanged_all_archive_portable_bounds");
need(P.includes('items.append(derived_item)')&&P.includes('items.insert(0, ("inspection.json"')&&P.includes('original_steps": job.get("steps", [])'),"inherited_actual_steps_and_export_order");
need(W.includes("retention-days: 90")&&W.includes("if: always()")&&W.includes("persist-credentials: false")&&W.includes("cancel-in-progress: false"),"retained_workflow_custody_controls");
need(P.includes('No JVM, Gradle, native rerun, fixture collection, verifier replay, original job-log request, release or ref write.'),"no_native_replay_original_log_scope");
return {schema:1,kind:"f174_reader_static_author_proof",checks:checks.length,all_passed:true,
 source_commit:S.source_commit,source_tree:S.source_tree,helper_parent:S.helper_parent,ready:false,
 files:EXPECTED,span_counts:D.files.map(x=>({role:x.name,count:x.edits.length})),hunk_counts:patchCounts,
 whole_python_definitions_unchanged:definitionIdentities,NoRedirect:G.identity(noRedirect(P)),
 entire_decoder_suffix_unchanged:G.identity(suffix),decoder_functions:decoderFunctionNames,
 canonical_sources:sourceIdentities,saved_steps:{native_command_step7:"success",strict_step8:"failure"},
 scope:["Static complete text/hash and whole-source reversible reconstruction only.","No producer/decoder factory or accepted-log execution; no Python/JVM/native/fixture/verifier/collector/ref/original endpoint action.","Run/job/artifact/source observations are bound to saved immutable metadata; fresh final checks and launch remain root-owned.","This proof neither changes the original failure nor establishes missing actual native admission/floor/Exit facts."],
 check_results:checks};
})
