function verifyCheckpoint8Composition(H,I){
"use strict";
let checks=0;const ok=(x,m)=>{checks++;if(!x)throw Error(m);},eq=(a,b,m)=>ok(a===b,m);
const stable=x=>x===null||typeof x!=="object"?JSON.stringify(x):Array.isArray(x)?"["+x.map(stable).join(",")+"]":"{"+Object.keys(x).sort().map(k=>JSON.stringify(k)+":"+stable(x[k])).join(",")+"}";
const same=(a,b,m)=>eq(stable(a),stable(b),m);
const pins={
 base_map:"a725b5eada34878acd6ecb96d197c5256f071fc0",
 root_inventory:"7355c24751e32f283eb4ba2a0047693bbbc22515",
 frozen_state:"65e8408210ccb24d921678b975b2c39d38595dc2",
 custody:"d060870a8040284b92ac2153d9dbc3e46417775b",
 readme:"3882fae9f3dafe20c1b653462bc0824179dc2527",
 index:"c33768e94b7280ec254a50b136505a7d0d1c67c9",
 additions:"70c613e39f9f5efdb3ea80e5e5fa57d1074408e9"
};
const identities={};for(const[k,sha]of Object.entries(pins)){ok(typeof I[k]==="string","complete input "+k);identities[k]=H.identity(I[k]);eq(identities[k].git_blob,sha,"input Git hash "+k);}
const B=JSON.parse(I.base_map),R=JSON.parse(I.root_inventory),S=JSON.parse(I.frozen_state),C=JSON.parse(I.custody),X=JSON.parse(I.index),M=JSON.parse(I.additions);
const prefix="docs/evidence/phase6-native-diagnostics-and-local-custody",rp=prefix+"/README.md",xp=prefix+"/INDEX.json",ip=prefix+"/root/launches/checkpoint8-root-launch-inventory.json",base="82e82c48fc3a4d2327e47e342f221b470e407f54",freeze="2026-12-05 05:21:26 UTC";
eq(B.files.length,421,"421 base rows");eq(R.files.length,47,"47 root rows");eq(M.files.length,471,"471 additions");eq(M.tree_elements.length,471,"471 tree elements");eq(X.files.length,470,"470 indexed files");
eq(M.payload_file_count,469,"469 payloads");eq(X.indexed_payload_count,469,"index payload count");eq(X.indexed_readme_count,1,"one README");eq(X.all_additions_count_including_index,471,"index total");
for(const d of [X,M]){eq(d.base_evidence_head,base,"exact evidence base");eq(d.frozen_at_utc,freeze,"exact freeze");eq(d.phase6_complete,false,"incomplete");}
eq(S.frozen_at_utc,freeze,"frozen record time");eq(R.frozen_at_utc,freeze,"root inventory time");
same(R.base_normalized_map,identities.base_map,"root inventory base authentication");
const map=new Map(),blobIds=new Map();let total=0;
for(const f of M.files){
 ok(typeof f.path==="string"&&f.path.startsWith("docs/evidence/")&&!/[\\\x00-\x1f]/.test(f.path)&&f.path.split("/").every(x=>x!==""&&x!=="."&&x!==".."),"safe evidence path");
 ok(!map.has(f.path),"unique path");map.set(f.path,f);eq(f.mode,"100644","file mode");eq(f.type,"blob","file type");
 ok(/^[a-f0-9]{40}$/.test(f.sha)&&/^[a-f0-9]{64}$/.test(f.sha256)&&Number.isSafeInteger(f.size_bytes)&&f.size_bytes>=0,"complete identity");
 if(blobIds.has(f.sha))same(blobIds.get(f.sha),{size_bytes:f.size_bytes,sha256:f.sha256},"shared blob identity");
 else blobIds.set(f.sha,{size_bytes:f.size_bytes,sha256:f.sha256});
 total+=f.size_bytes;
}
eq(total,M.total_bytes,"mapped total");eq(total,34883099,"exact mapped bytes");eq(blobIds.size,M.unique_blob_count,"unique blob total");eq(blobIds.size,404,"404 unique blobs");
const baselinePaths=new Set(B.files.map(f=>f.path));for(const f of B.files){same(map.get(f.path),f,"whole base row preserved "+f.path);}
for(const f of R.files){ok(!baselinePaths.has(f.path),"new root path");const found=map.get(f.path);ok(found,"root entry exists");for(const[k,v]of Object.entries(f))same(found[k],v,"root field exact "+f.path+" "+k);eq(found.composition_identity_basis,"root_supplied_prior_full_hash_and_readback","root metadata basis");}
const idOf=f=>({size_bytes:f.size_bytes,sha256:f.sha256,git_blob:f.sha});
same(idOf(map.get(ip)),identities.root_inventory,"inventory itself");
same(idOf(map.get(rp)),identities.readme,"README whole identity");same(idOf(map.get(xp)),identities.index,"INDEX whole identity");
same(X.files,M.files.filter(f=>f.path!==xp),"index every payload and README exactly");
same(M.tree_elements,M.files.map(({path,mode,type,sha})=>({path,mode,type,sha})),"complete tree tuples");
ok(!X.files.some(f=>f.path===xp),"INDEX explicitly absent from own file list");same(X.excludes,[{path:xp,reason:"This index excludes its own bytes/hash to avoid circularity."}],"explicit self exclusion");
eq(X.total_indexed_file_bytes,X.files.reduce((n,f)=>n+f.size_bytes,0),"indexed byte total");
same(M.normalized_input_map,identities.base_map,"final map base identity");same(M.root_launch_inventory,identities.root_inventory,"final map inventory identity");
same(M.frozen_state,identities.frozen_state,"state identity");same(M.frozen_custody,identities.custody,"custody identity");
same(X.input_identities.normalized421,identities.base_map,"index base");same(X.input_identities.root_launch_inventory47,identities.root_inventory,"index root");
same(X.input_identities.frozen_state,identities.frozen_state,"index state");same(X.input_identities.frozen_custody,identities.custody,"index custody");
for(const [suffix,key]of [["checkpoint8-frozen-state.json","frozen_state"],["checkpoint8-frozen-custody.json","custody"]])same(idOf(map.get(prefix+"/root/launches/"+suffix)),identities[key],"included frozen original");
same(M.prior_modern_prose_relocation_policy,B.verified_composition.path_conflicts,"unchanged prior relocation policy");same(X.identity_policy.prior_modern_prose_conflicts,B.verified_composition.path_conflicts,"indexed relocation");
for(const c of B.verified_composition.path_conflicts){eq(map.get(c.original_path).sha,c.preserved_original_blob,"earlier prose remains");eq(map.get(c.incoming_retained_at).sha,c.incoming_final_blob,"later prose separately remains");}
same(X.observations.windows_isolated,S.windows_local_collection,"Windows frozen facts");eq(S.windows_local_collection.pickup_guard_exercised,false,"guard unexercised");eq(S.windows_local_collection.collection_observed,true,"collection observed");
same(S.windows_local_collection.strict_npc,{passed:1,total:1},"NPC1");same(S.windows_local_collection.windows_units,{passed:9,total:9},"units9");same(S.windows_local_collection.windows_native,{passed:55,total:55},"native55");
same(X.observations.combined_qualification,S.final_combined_qualification,"combined failure facts");eq(S.final_combined_qualification.success,16,"16 successes");eq(S.final_combined_qualification.failure,5,"5 failures");eq(S.final_combined_qualification.new_combined_source_created,false,"no combined source");
same(X.observations.pull_request,S.pull_request,"PR frozen facts");eq(S.pull_request.head,"0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b","PR head");eq(S.pull_request.base,"86bfb6838065cc5703cf5fb989d1bc70b76e7c15","PR base");eq(S.pull_request.body_identity.git_blob,"2406238e53a5d108f4b6d0df5aa10972e7fddb36","PR progress9");eq(S.pull_request.merged,false,"not merged");
const active=[S.ferry_current_origin_visit,S.journey_movement_chunk.reader,S.modern_async_readiness.reader],observed=X.observations.active_runs;
eq(observed.length,3,"three pending runs");
for(let i=0;i<3;i++){for(const k of ["commit","run_id","job_id","status"])eq(observed[i][k],active[i][k],"run field exact");eq(observed[i].last_observed_at_utc,active[i].run_status_last_observed_at_utc,"actual observation time");eq(observed[i].original_log_status,"pending_terminal","pending log");eq(observed[i].owner,"/root","root owner");}
eq(observed[0].last_observed_at_utc,"2026-12-05 05:16:50 UTC","Ferry observation");for(const i of [1,2]){eq(observed[i].last_observed_at_utc,"2026-12-05 05:20:15 UTC","reader observation");eq(observed[i].physical_zip_acquisition,"not_yet_observed_by_root","physical acquisition unknown");eq(observed[i].native_acceptance,false,"reader grants no acceptance");}
same(observed.slice(1).map(x=>x.artifact_id),[15916250395,15915677722],"exact new allocated originals");
eq(C.root_original_job_logs_consumed.length,39,"39 root consumed log budgets");eq(C.pending_root_logs.length,3,"3 pending root logs");eq(C.root_original_artifact_ZIPs_consumed.length,16,"16 original ZIP budgets");eq(C.retained_copy_artifact_ZIPs_consumed.length,2,"2 retained copies");
for(const text of ["2026-12-05 05:21:26 UTC","2026-12-05 05:16:50","2026-12-05 05:20:15","16 success and 5 failure","pickup guard was unexercised","Physical acquisition of either ZIP had not yet been observed","INDEX excludes itself expressly","469 payload paths","471 paths","03:23:48 UTC","No combined qualification, release, pack activation or Phase 6 completion is claimed"])ok(I.readme.includes(text),"README required precision "+text);
return {schema:1,kind:"independent_checkpoint8_complete_document_composition_proof",checks_passed:checks,inputs:identities,base_evidence_head:base,frozen_at_utc:freeze,counts:{base_rows:421,root_launch_rows:47,inventory_itself:1,payloads:469,README:1,INDEX:1,indexed_files:470,final_additions:471,unique_blobs:404,total_bytes:total},all_421_base_rows_exact:true,all_47_root_row_fields_exact:true,no_new_path_collision:true,prior_two_prose_relocations_preserved:true,all_new_paths_docs_evidence_only:true,INDEX_complete_and_self_excluded:true,root_supplied_identities_not_represented_as_new_body_fetches:true,no_full_plans_or_original_logs_refetched:true,no_original_endpoint_or_ref_or_native_action:true,parent_tree_preservation_scope:"Not performed by this composition proof. Root owns complete parent/candidate tree verification and CAS."};
}
