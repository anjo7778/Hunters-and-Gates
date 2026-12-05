function checkCoreDiagnosticConcreteTree(H,I){
"use strict";
let checks=0;const groups=[];function ok(v,label){checks++;if(!v)throw Error("CORE_DIAGNOSTIC_TREE_"+label);}const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b),tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha}),sort=a=>a.slice().sort((x,y)=>x.path<y.path?-1:x.path>y.path?1:0);
const PLAN={size_bytes:3292879,sha256:"396a088c8ec7328c9be99c11ad4ef400015dba221542ce9b7ec3888f676bfe63",git_blob:"ce0c3cb9885b4ee44fcdfd826764aa3a4c9688c5"};
ok(same(H.identity(I.plan),PLAN),"complete_plan_identity");
const p=JSON.parse(I.plan),bc=JSON.parse(I.parentCommit),cc=JSON.parse(I.candidateCommit),bt=JSON.parse(I.parentTree),ct=JSON.parse(I.candidateTree),sm=JSON.parse(I.sourceMap),fill=JSON.parse(I.readyFill);
const BASE="157af49f3f8073843c6bb5a89d70df3dc34ec2a5",CAND="0cc1c41f7aa546daf2376edcbe628e600a788ae8",BT="ca4794a21569a009b603cb62645822dd3f20840b",CT="8db651ddf89d7f3c54899d0b9dfac6d72e5e3211",PREV="0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b";
const wf=".github/workflows/phase6-combined157af-tournament-return-observation.yml";
ok(bc.sha===BASE&&bc.tree.sha===BT&&same(bc.parents.map(x=>x.sha),[PREV]),"actual_parent_commit_tree_ordered_parent");
ok(cc.sha===CAND&&cc.tree.sha===CT&&same(cc.parents.map(x=>x.sha),[BASE]),"actual_candidate_commit_tree_ordered_parent");
ok(p.base_commit===BASE&&p.base_tree===BT&&p.candidate_commit===CAND&&p.candidate_tree===CT,"plan_commit_roots");
ok(same(p.base_ordered_parents,[PREV])&&same(p.ordered_parents,[BASE]),"plan_ordered_parents");
ok(p.proposed_branch==="diagnostic/phase6-combined157af-tournament-return-observation-20261205"&&p.workflow_path===wf,"fixed_branch_and_workflow");
groups.push("Both actual commit objects and complete ordered parent lists match the frozen plan.");
function inspect(api,root,label){
 ok(api.sha===root&&api.truncated===false&&Array.isArray(api.tree),"complete_recursive_API_"+label);
 const seen=new Set(),leaves=[],dirs={"":root};
 for(const row of api.tree){ok(typeof row.path==="string"&&row.path.length>0&&!row.path.startsWith("/")&&!row.path.split("/").some(x=>x===""||x==="."||x==="..")&&!seen.has(row.path),"unique_safe_path_"+label+":"+row.path);seen.add(row.path);ok(/^[0-9a-f]{40}$/.test(row.sha),"sha_"+label+":"+row.path);
 if(row.type==="tree"){ok(row.mode==="040000","directory_mode_"+label+":"+row.path);dirs[row.path]=row.sha;}
 else{ok(["blob","commit"].includes(row.type)&&["100644","100755","120000","160000"].includes(row.mode),"leaf_type_mode_"+label+":"+row.path);leaves.push(tuple(row));}}
 return{leaves:sort(leaves),dirs};
}
const B=inspect(bt,BT,"parent"),C=inspect(ct,CT,"candidate");
ok(B.leaves.length===7532&&C.leaves.length===7533,"complete_leaf_counts");ok(Object.keys(B.dirs).length===941&&Object.keys(C.dirs).length===941,"complete_directory_counts_with_root");
function equalLeaves(a,b,label){const x=sort(a.map(tuple)),y=sort(b.map(tuple));ok(x.length===y.length,"leaf_vector_length_"+label);for(let i=0;i<x.length;i++)ok(same(x[i],y[i]),"leaf_tuple_"+label+":"+x[i].path);}
equalLeaves(B.leaves,p.base_leaves,"actual_parent_vs_full_plan");equalLeaves(C.leaves,p.expected_leaves,"actual_candidate_vs_full_plan");
function equalDirs(a,b,label){const ak=Object.keys(a).sort(),bk=Object.keys(b).sort();ok(same(ak,bk),"directory_set_"+label);for(const path of ak)ok(a[path]===b[path],"directory_hash_"+label+":"+path);}
equalDirs(B.dirs,p.base_directories,"actual_parent_vs_plan");equalDirs(C.dirs,p.expected_directories,"actual_candidate_vs_plan");
const BR=H.treeInfo(B.leaves),CR=H.treeInfo(C.leaves);ok(BR.root===BT&&CR.root===CT,"both_independently_reencoded_Git_roots");equalDirs(BR.directories,B.dirs,"parent_reencoding_vs_actual");equalDirs(CR.directories,C.dirs,"candidate_reencoding_vs_actual");
groups.push("Every complete actual leaf tuple and directory hash matches the plan; both trees were independently reencoded from leaf tuples using Git tree ordering and binary object encoding.");
const expectedChanges=[
{path:"addon/src/gameTest/java/com/huntersandgates/test/EntityDepartureGameTests.java",mode:"100644",type:"blob",before_sha:"4be061794c037345f35c520408aed7abbe61ceac",sha:"5b979c308d2ee20da8e22df126222bcaa487c6ea"},
{path:"tools/collect_addon_results.py",mode:"100644",type:"blob",before_sha:"51bfa843c00751b05250c4a5889e7e6470ee90e6",sha:"fdb5b6592d7d8424f95c1ff4ae8089145b3b252a"},
{path:wf,mode:"100644",type:"blob",before_sha:null,sha:"ceb8f5ebde42030cb98693bb5fe52aba5aeb7bf3"}];
ok(same(sort(p.changes),sort(expectedChanges)),"exact_three_plan_changes");
const bm=new Map(B.leaves.map(x=>[x.path,x])),cm=new Map(C.leaves.map(x=>[x.path,x]));let preserved=0,replaced=0,added=0,deleted=0;
for(const [path,row]of bm){const now=cm.get(path);if(!now){deleted++;continue;}if(same(row,now))preserved++;else replaced++;}
for(const path of cm.keys())if(!bm.has(path))added++;
ok(preserved===7530&&replaced===2&&added===1&&deleted===0,"actual_preservation_difference_counts");
const reconstructed=new Map(bm);
for(const change of expectedChanges){const before=bm.get(change.path);ok(change.before_sha===null?!before:!!before&&before.sha===change.before_sha&&before.mode===change.mode&&before.type===change.type,"expected_base_tuple_"+change.path);reconstructed.set(change.path,tuple(change));}
equalLeaves([...reconstructed.values()],C.leaves,"independent_exact_three_change_composition");
ok(same(p.counts,{base_leaves:7532,candidate_leaves:7533,base_directories:941,candidate_directories:941,preserved:7530,replacements:2,additions:1,deletions:0}),"full_plan_counts");
const production=B.leaves.filter(x=>x.path.startsWith("addon/src/main/")),workflows=B.leaves.filter(x=>x.path.startsWith(".github/workflows/"));
for(const row of production)ok(same(row,cm.get(row.path)),"every_production_leaf_preserved:"+row.path);
for(const row of workflows)ok(same(row,cm.get(row.path)),"every_preexisting_workflow_preserved:"+row.path);
groups.push("Exactly two replacements and one workflow addition; all 7,530 other leaves, every production leaf and every existing workflow are unchanged.");
ok(H.blob(I.sourceMap)==="570a1f3b3f7ed83a1a08d83ae277d735e480c10b"&&sm.source_parent===BASE,"authenticated_reviewed_source_map");
ok(H.blob(I.fixture)===expectedChanges[0].sha&&H.utf8(I.fixture).length===19016,"whole_reviewed_fixture_body");
ok(H.blob(I.collector)===expectedChanges[1].sha&&H.utf8(I.collector).length===12165,"whole_reviewed_collector_body");
ok(H.blob(I.pendingWorkflow)==="99f5b1bd49d29edf01b44b8e787c4566a9f4713e"&&H.blob(I.readyWorkflow)===expectedChanges[2].sha,"both_whole_workflow_bodies");
ok(I.pendingWorkflow.split("    if: ${{ false }}").length===2&&I.readyWorkflow.split("    if: ${{ true }}").length===2,"one_job_ready_boolean_each");
ok(I.pendingWorkflow.replace("    if: ${{ false }}","    if: ${{ true }}")===I.readyWorkflow&&I.readyWorkflow.replace("    if: ${{ true }}","    if: ${{ false }}")===I.pendingWorkflow,"whole_ready_only_forward_reverse");
ok((I.readyWorkflow.match(/^      - /gm)||[]).length===13,"complete_thirteen_step_job_preserved");
ok(H.blob(I.readyFill)==="296176a895ba0fe107543ccb05f899bb294bf60c"&&fill.ready_workflow.git_blob===H.blob(I.readyWorkflow)&&fill.original_workflow.git_blob===H.blob(I.pendingWorkflow)&&fill.fixture_unchanged.git_blob===H.blob(I.fixture)&&fill.collector_unchanged.git_blob===H.blob(I.collector),"ready_fill_matches_actual_bodies");
for(let i=0;i<2;i++)ok(sm.files[i].path===expectedChanges[i].path&&sm.files[i].git_blob===expectedChanges[i].sha,"source_peer_map_matches_candidate_"+i);
ok(p.bindings.ready_fill.git_blob===H.blob(I.readyFill),"plan_ready_fill_binding");
groups.push("Exact reviewed fixture and collector bodies and single false-to-true job-gate fill are bound; all remaining workflow bytes and 13 steps are unchanged.");
return{schema:1,kind:"independent_core_guard_diagnostic_complete_actual_tree_peer_proof",passed:true,check_count:checks,groups,plan:PLAN,plan_body_fetched_once_and_fully_rehashed:true,base:{commit:BASE,tree:BT,ordered_parents:[PREV],leaves:7532,directories_including_root:941},candidate:{commit:CAND,tree:CT,ordered_parents:[BASE],leaves:7533,directories_including_root:941},changes:expectedChanges,preserved_leaves:preserved,replacements:replaced,additions:added,deletions:deleted,all_production_leaves_preserved:production.length,all_preexisting_workflows_preserved:workflows.length,api_received_identities:Object.fromEntries(["parentCommit","candidateCommit","parentTree","candidateTree"].map(k=>[k,H.identity(I[k])])),api_identity_scope:"Complete received Git API response bytes were hashed; these fields alone do not claim that the response has been separately uploaded as a Git blob.",ready_only_reversal:true,full_tree_vectors_equal_and_independently_reencoded:true,source_peer:"145fa9dd1433e5d945646c5ef99755e2c4f112eb",source_peer_proof:"c8c0b45e251cb2797fb00c5f158687a765256575",qualifying_run:false,native_or_workflow_execution:false,original_or_artifact_requests:0,ref_actions:0};
}
