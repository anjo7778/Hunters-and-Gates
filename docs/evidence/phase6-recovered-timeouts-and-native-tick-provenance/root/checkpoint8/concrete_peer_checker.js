function verifyCheckpoint8ActualTrees(H,I){
"use strict";let checks=0;const ok=(v,m)=>{checks++;if(!v)throw Error(m);},eq=(a,b,m)=>ok(a===b,m),same=(a,b,m)=>eq(JSON.stringify(a),JSON.stringify(b),m);
const expected={parent:"82e82c48fc3a4d2327e47e342f221b470e407f54",parent_tree:"161d87a103e767e7b987af3475eaac133dc1ecd5",grandparent:"0d05aebf4c9de9a8aa79e3958e019ff763a9b8ec",candidate:"4716ba728a5fce0fd4668962c9a415020f6e5856",candidate_tree:"c4ca1e5d4643731b688a44aa26ae943f89a4a1a4"};
const pins={map:"70c613e39f9f5efdb3ea80e5e5fa57d1074408e9",index:"c33768e94b7280ec254a50b136505a7d0d1c67c9",readme:"3882fae9f3dafe20c1b653462bc0824179dc2527",state:"65e8408210ccb24d921678b975b2c39d38595dc2"};
const ids={};for(const[k,sha]of Object.entries(pins)){ok(typeof I[k]==="string","complete saved input "+k);ids[k]=H.identity(I[k]);eq(ids[k].git_blob,sha,"saved input identity "+k);}
const M=JSON.parse(I.map),X=JSON.parse(I.index),S=JSON.parse(I.state),P=I.parent,C=I.candidate,PC=I.parentCommit,CC=I.candidateCommit;
eq(PC.sha,expected.parent,"parent commit");eq(PC.tree.sha,expected.parent_tree,"parent commit tree");same(PC.parents.map(p=>p.sha),[expected.grandparent],"parent ordered parents");
eq(CC.sha,expected.candidate,"candidate commit");eq(CC.tree.sha,expected.candidate_tree,"candidate commit tree");same(CC.parents.map(p=>p.sha),[expected.parent],"candidate ordered sole parent");
eq(P.sha,expected.parent_tree,"parent recursive root");eq(C.sha,expected.candidate_tree,"candidate recursive root");eq(P.truncated,false,"parent API complete");eq(C.truncated,false,"candidate API complete");
eq(P.leaves.length,9423,"parent leaves");eq(C.leaves.length,9894,"candidate leaves");eq(Object.keys(P.directories).length,1201,"parent directories including root");eq(Object.keys(C.directories).length,1322,"candidate directories including root");
eq(P.api_entry_count,P.leaves.length+Object.keys(P.directories).length-1,"parent API entry accounting");eq(C.api_entry_count,C.leaves.length+Object.keys(C.directories).length-1,"candidate API entry accounting");
function tuples(rows,name){const m=new Map();for(const e of rows){ok(typeof e.path==="string"&&!m.has(e.path),"unique full leaf path "+name);ok(["100644","100755","120000","160000"].includes(e.mode),"leaf mode "+name);ok(e.type==="blob"||e.type==="commit","leaf type "+name);ok(/^[0-9a-f]{40}$/.test(e.sha),"leaf digest "+name);m.set(e.path,e);}return m;}
function eqTuple(a,b,label){ok(a&&b,label+" exists");for(const k of ["path","mode","type","sha"])eq(a[k],b[k],label+" "+k);}
const pm=tuples(P.leaves,"parent"),cm=tuples(C.leaves,"candidate"),am=tuples(M.tree_elements,"additions");
eq(am.size,471,"471 unique intended additions");eq(M.files.length,471,"471 identity rows");eq(M.file_count,471,"map declared total");eq(M.base_evidence_head,expected.parent,"additions exact base");
for(const e of M.files){eqTuple(e,am.get(e.path),"identity-map tuple");ok(e.path.startsWith("docs/evidence/"),"additions docs only");eq(e.mode,"100644","addition mode");eq(e.type,"blob","addition type");ok(!pm.has(e.path),"new path not prior replacement");}
for(const e of P.leaves)eqTuple(e,cm.get(e.path),"preserve every prior leaf");
for(const e of C.leaves){const wanted=pm.get(e.path)||am.get(e.path);eqTuple(e,wanted,"complete actual candidate leaf");}
const actualAdds=C.leaves.filter(e=>!pm.has(e.path));eq(actualAdds.length,471,"actual additions");for(const e of actualAdds)eqTuple(e,am.get(e.path),"actual exact addition");
eq(P.leaves.filter(e=>!cm.has(e.path)).length,0,"no deletion");eq(P.leaves.filter(e=>cm.get(e.path).sha!==e.sha||cm.get(e.path).mode!==e.mode||cm.get(e.path).type!==e.type).length,0,"no replacement");
const reconstructed={};
for(const [name,tree]of [["parent",P],["candidate",C]]){
 const calculated=H.treeInfo(tree.leaves);eq(calculated.root,tree.sha,"reencoded "+name+" Git root");
 eq(Object.keys(calculated.directories).length,Object.keys(tree.directories).length,"all directory count "+name);
 for(const [path,sha]of Object.entries(tree.directories))eq(calculated.directories[path],sha,"every actual directory "+name+" "+path);
 for(const path of Object.keys(calculated.directories))ok(Object.hasOwn(tree.directories,path),"no unreported directory "+name);
 const leafText=JSON.stringify(tree.leaves.slice().sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0))+"\n";
 const dirText=JSON.stringify(Object.entries(tree.directories).sort((a,b)=>a[0]<b[0]?-1:a[0]>b[0]?1:0))+"\n";
 reconstructed[name]={root:calculated.root,leaf_count:tree.leaves.length,directories_including_root:Object.keys(calculated.directories).length,all_directory_hashes_match:true,canonical_leaf_tuple_digest:H.identity(leafText),canonical_directory_pair_digest:H.identity(dirText),digest_scope:"Computed full projected API vector identities, not separately uploaded blob claims.",api_url:tree.api_url,truncated:false};
}
const intended=H.treeInfo([...P.leaves,...M.tree_elements]);eq(intended.root,expected.candidate_tree,"parent plus exact map independently reencoded root");for(const [path,sha]of Object.entries(C.directories))eq(intended.directories[path],sha,"intended directory "+path);
const prefix="docs/evidence/phase6-native-diagnostics-and-local-custody";eq(cm.get(prefix+"/README.md").sha,pins.readme,"actual README");eq(cm.get(prefix+"/INDEX.json").sha,pins.index,"actual INDEX");
const frozenPath=prefix+"/root/launches/checkpoint8-frozen-state.json";eq(cm.get(frozenPath).sha,pins.state,"actual frozen state");
eq(X.files.length,470,"INDEX470");ok(!X.files.some(f=>f.path===prefix+"/INDEX.json"),"INDEX excludes itself");
for(const f of X.files){eqTuple(f,cm.get(f.path),"INDEX exact actual leaf");const m=M.files.find(e=>e.path===f.path);eq(f.size_bytes,m.size_bytes,"INDEX size");eq(f.sha256,m.sha256,"INDEX SHA256");}
for(const d of [M,X,S])eq(d.frozen_at_utc,"2026-12-05 05:21:26 UTC","frozen time");
eq(S.ferry_current_origin_visit.status,"in_progress","earlier Ferry status retained");eq(S.ferry_current_origin_visit.run_status_last_observed_at_utc,"2026-12-05 05:16:50 UTC","earlier Ferry observation");
eq(S.journey_movement_chunk.reader.status,"queued","Journey reader queued at freeze");eq(S.modern_async_readiness.reader.status,"queued","Modern reader queued at freeze");
for(const r of [S.journey_movement_chunk.reader,S.modern_async_readiness.reader])eq(r.run_status_last_observed_at_utc,"2026-12-05 05:20:15 UTC","reader observation time");
ok(I.readme.includes("Frozen observation: 2026-12-05 05:21:26 UTC.")&&I.readme.includes("05:16:50")&&I.readme.includes("05:20:15"),"README frozen observations");
const priorNonEvidence=P.leaves.filter(e=>!e.path.startsWith("docs/evidence/")),priorWorkflows=P.leaves.filter(e=>e.path.startsWith(".github/workflows/")),priorProduction=P.leaves.filter(e=>e.path.startsWith("addon/src/main/"));
return {schema:1,kind:"independent_checkpoint8_actual_complete_git_tree_proof",checks_passed:checks,inputs:ids,expected,actual_commit_bindings:{parent:{sha:PC.sha,tree:PC.tree.sha,ordered_parents:PC.parents.map(x=>x.sha)},candidate:{sha:CC.sha,tree:CC.tree.sha,ordered_parents:CC.parents.map(x=>x.sha)}},reconstructed,composition:{preserved:9423,added:471,replaced:0,deleted:0,all_additions_exact_docs_evidence:true,prior_non_evidence_leaves_unchanged:priorNonEvidence.length,prior_workflows_unchanged:priorWorkflows.length,prior_production_leaves_unchanged:priorProduction.length,expected_map_root: intended.root},frozen_documents:{README:pins.readme,INDEX:pins.index,state:pins.state,frozen_at_utc:"2026-12-05 05:21:26 UTC",later_Ferry_outcome_not_inserted:true},plan_boundary:{git_blob:"700334c43340a66672fc7d330ba03f4adb9fbddc",size_bytes:4401199,sha256:"acb3eddc536289d7c3da46c406d45f56f54570870413df8ba5c4fbbf38cb3173",identity_basis:"Root supplied complete save/readback; independent full-plan fetch returned no decoded content and was not repeated.",independent_plan_body_rehashed:false,independent_basis:"Fresh complete recursive parent and candidate APIs plus authenticated471 additions; every intended tuple and directory reconstructed directly."},actions:{original_endpoints:0,native_or_jvm:0,tree_writes:0,ref_writes:0},scope:"Complete actual Git composition and frozen-document binding; no native qualification or root CAS performed."};
}
