function verifyRiderCandidate(I,G){
const expected={"plan":{"size_bytes":3297025,"sha256":"5fde9cecdfa348047923bede14cbf07adfe27d70363a6f589976a4896c0a0cc5","git_blob":"06f465f2bf641e3a2a2fa635a620626ac425058f"},"changes":{"size_bytes":1707,"sha256":"81ebb44fb368e56925eae795f3533620cd4d15aafde074f5435fb651eae6c634","git_blob":"71ebba8d6c132ca766f7e9c5b008544fba41ff30"},"parentCommit":{"size_bytes":1238,"sha256":"40c721ebc2cd6ac90c200e6bff147c14d24af8455b62fe7c521bde63e1a74a5e","git_blob":"53da7e9dd481e73708a39361683dd500b353fb61"},"candidateCommit":{"size_bytes":1238,"sha256":"05f8a756c51134d22a9a59062293768ff8a98c07601f3ba34d3e62d5c159e34e","git_blob":"9e58a3fcd0fa6b85d92f605fca11805ee2c0252e"},"parentTree":{"size_bytes":2431770,"sha256":"77249e7b2e81b3ddcaf4efb5865a7aa63ade9fa7f8007a1de5a5f7fcc36ffa31","git_blob":"53e3f40c3e40eb2518b854052a2cd410ff1e58e9"},"candidateTree":{"size_bytes":2432036,"sha256":"116900457803e3d3aa46224f3b5c5c911514e5cf02232819a2f3e10d63747803","git_blob":"196b359d20122a9e9ef0e2e1b2fb08e25b234f4e"},"helper":{"size_bytes":31775,"sha256":"a016d74a09f5e541f18662be8fa711fcc802e31511873f4651ea7c851dc145e0","git_blob":"5ec8fcef1238577d08e899420fa7e8dca94e80b6"},"transit":{"size_bytes":165831,"sha256":"75d977f839521752c374be3a3ccb4b37cc12f62ab852af640d60315ebd33af36","git_blob":"f14036dea84663e9c38dd83cbbaea23a77581dd4"},"wrapper":{"size_bytes":2369,"sha256":"a3a3f23c27d44325da1ad0f15fb32ddbe14c89581303c125e99068343874b517","git_blob":"dd7b569c7c7618d6c29168c8df91d3fe64426e29"},"wrapperBase":{"size_bytes":2406,"sha256":"9b1ca9af852004da4fea591de49f75191b813c47dde26ec404134f96361174f7","git_blob":"c98d08af8c4aa9dca644272957901d8fdc1e25c8"},"wrapperDelta":{"size_bytes":1463,"sha256":"ffb203a6ace48b57b1078f54347316910fb067db226dae1f1fab259fa77a7b72","git_blob":"4f179767f10d1ff559b5aee915526041b7f236fe"}},checks=[];
const ck=(n,v)=>{if(!v)throw Error(n);checks.push(n);};
for(const[k,id]of Object.entries(expected))ck("complete_input_"+k,JSON.stringify(G.identity(I[k]))===JSON.stringify(id));
const p=JSON.parse(I.plan),d=JSON.parse(I.changes),bc=JSON.parse(I.parentCommit),cc=JSON.parse(I.candidateCommit),bt=JSON.parse(I.parentTree),ct=JSON.parse(I.candidateTree);
const sort=a=>a.map(x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha})).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
ck("expected_parent_commit",bc.sha==="c5526fa75a0f7e34846b0f512a47be13b93b1da6");
ck("expected_parent_tree",bc.tree.sha==="6ecc300e4ea175bbc49881cb1e4c173f1090a40a");
ck("parent_ordered_parents",eq(bc.parents.map(x=>x.sha),["f205fd1c8b3f6332983616c77af81b6957345a85"]));
ck("expected_candidate_commit",cc.sha==="ad4e80d58376cf4ca5306a96729d7fa7132cdb66");
ck("expected_candidate_tree",cc.tree.sha==="15c459566f0d7ca062353745132aa289043fa442");
ck("candidate_sole_ordered_parent",eq(cc.parents.map(x=>x.sha),[bc.sha]));
const sets={};
for(const[label,t,c]of[["parent",bt,bc],["candidate",ct,cc]]){
 ck(label+"_complete_tree",t.sha===c.tree.sha&&t.truncated===false&&Array.isArray(t.tree));
 ck(label+"_unique_paths",new Set(t.tree.map(x=>x.path)).size===t.tree.length);
 ck(label+"_entry_tuples",t.tree.every(x=>typeof x.path==="string"&&/^[0-9a-f]{40}$/.test(x.sha)&&(["blob","tree","commit"].includes(x.type))));
 const leaves=sort(t.tree.filter(x=>x.type!=="tree")),calc=G.treeInfo(leaves),actualDirs=Object.fromEntries([["",t.sha],...t.tree.filter(x=>x.type==="tree").map(x=>[x.path,x.sha])]);
 ck(label+"_root_reencoded",calc.root===t.sha);
 ck(label+"_all_directory_modes",t.tree.filter(x=>x.type==="tree").every(x=>x.mode==="040000"));
 ck(label+"_all_directories_reencoded",Object.keys(calc.directories).length===Object.keys(actualDirs).length&&Object.entries(actualDirs).every(([path,sha])=>calc.directories[path]===sha));
 sets[label]={leaves,dirs:calc.directories,root:calc.root};
}
const b=sets.parent.leaves,c=sets.candidate.leaves,bm=new Map(b.map(x=>[x.path,x])),cm=new Map(c.map(x=>[x.path,x]));
ck("7539_parent_leaves",b.length===7539);ck("7540_candidate_leaves",c.length===7540);
ck("941_parent_dirs",Object.keys(sets.parent.dirs).length===941);ck("941_candidate_dirs",Object.keys(sets.candidate.dirs).length===941);
ck("three_declared_changes",d.changes.length===3&&new Set(d.changes.map(x=>x.path)).size===3);
const known=[
 ["addon/src/clientTest/java/com/huntersandgates/test/client/RailBoardingControllerObservation.java","2df0418a150d7c4fb1a154fd1a015adc22fca466","5ec8fcef1238577d08e899420fa7e8dca94e80b6"],
 ["addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java","48c24b1671b01ea92fdc3a420f92bc0c83766e48","f14036dea84663e9c38dd83cbbaea23a77581dd4"],
 [".github/workflows/phase6-journey-rider-input.yml",null,"dd7b569c7c7618d6c29168c8df91d3fe64426e29"]
];
for(const[path,before,after]of known){
 const row=d.changes.find(x=>x.path===path);ck("declared_"+path,row&&row.mode==="100644"&&row.type==="blob"&&row.beforeSha===before&&row.sha===after);
 ck("actual_before_"+path,before===null?!bm.has(path):bm.get(path)?.sha===before&&bm.get(path).mode==="100644"&&bm.get(path).type==="blob");
 ck("actual_after_"+path,eq(cm.get(path),{path,mode:"100644",type:"blob",sha:after}));
}
const changed=new Set(known.map(x=>x[0])),preserved=b.filter(x=>!changed.has(x.path));
ck("7537_undeclared_leaves",preserved.length===7537);
ck("all_7537_exact_unchanged",preserved.every(x=>eq(cm.get(x.path),x)));
ck("no_deleted_parent_path",b.every(x=>cm.has(x.path)));
ck("only_one_added_path",c.filter(x=>!bm.has(x.path)).length===1&&c.filter(x=>!bm.has(x.path))[0].path===known[2][0]);
ck("exactly_two_replaced_paths",b.filter(x=>!eq(cm.get(x.path),x)).length===2);
const expectedLeaves=sort(b.map(x=>{const row=d.changes.find(y=>y.path===x.path);return row?{path:row.path,mode:row.mode,type:row.type,sha:row.sha}:x;}).concat(d.changes.filter(x=>x.beforeSha===null).map(({path,mode,type,sha})=>({path,mode,type,sha}))));
ck("all_expected_actual_tuples",eq(expectedLeaves,c));
ck("plan_parent_metadata",p.base_commit===bc.sha&&p.base_tree===bt.sha&&eq(p.base_ordered_parents,bc.parents.map(x=>x.sha)));
ck("plan_candidate_metadata",p.candidate_commit===cc.sha&&p.candidate_tree===ct.sha&&eq(p.ordered_parents,cc.parents.map(x=>x.sha)));
ck("all_plan_parent_tuples",eq(sort(p.base_leaves),b));ck("all_plan_candidate_tuples",eq(sort(p.expected_leaves),c));
for(const[label,key]of[["parent","base_directories"],["candidate","expected_directories"]])ck("all_plan_"+label+"_dirs",Object.keys(p[key]).length===Object.keys(sets[label].dirs).length&&Object.entries(p[key]).every(([path,sha])=>sets[label].dirs[path]===sha));
ck("plan_exact_changes",eq(p.changes.map(x=>[x.path,x.mode,x.type,x.before_sha,x.sha]),d.changes.map(x=>[x.path,x.mode,x.type,x.beforeSha,x.sha])));
const counts={base_leaves:b.length,candidate_leaves:c.length,base_directories:941,candidate_directories:941,preserved:preserved.length,replacements:2,additions:1,deletions:0};
ck("plan_counts",eq(p.counts,counts));
ck("branch",p.proposed_branch===d.branch&&d.branch==="diagnostic/phase6-journey-rider-input-20261205");
ck("workflow_path",p.workflow_path===known[2][0]&&d.workflow===known[2][0]);
const workflows=b.filter(x=>x.path.startsWith(".github/workflows/")&&x.type==="blob");
ck("21_parent_workflows",workflows.length===21);
ck("all21_workflows_preserved",workflows.every(x=>eq(cm.get(x.path),x)));
ck("existing_wrapper_is_actual_parent_leaf",workflows.some(x=>x.sha===G.identity(I.wrapperBase).git_blob));
ck("exact_final_source_bodies",G.identity(I.helper).git_blob===known[0][2]&&G.identity(I.transit).git_blob===known[1][2]&&G.identity(I.wrapper).git_blob===known[2][2]);
const wd=JSON.parse(I.wrapperDelta);let wf=I.wrapperBase;
for(const e of wd.spans){ck("wrapper_forward_"+e.label,wf.slice(e.at,e.at+e.before.length)===e.before);wf=wf.slice(0,e.at)+e.after+wf.slice(e.at+e.before.length);}
ck("whole_wrapper_derivation",wf===I.wrapper);
let wr=I.wrapper;for(const e of [...wd.spans].reverse()){ck("wrapper_reverse_"+e.label,wr.slice(e.at,e.at+e.after.length)===e.after);wr=wr.slice(0,e.at)+e.before+wr.slice(e.at+e.after.length);}
ck("whole_wrapper_reverse",wr===I.wrapperBase);
const jobs=I.wrapper.slice(I.wrapper.indexOf("jobs:\n"));ck("entire_original_job",jobs===I.wrapperBase.slice(I.wrapperBase.indexOf("jobs:\n"))&&G.identity(jobs).size_bytes===2112);
return {schema:1,kind:"independent_complete_actual_rider_input_candidate_tree_proof",checks_passed:checks.length,checks,inputs:expected,parent_commit:bc.sha,parent_tree:bt.sha,parent_ordered_parents:bc.parents.map(x=>x.sha),candidate_commit:cc.sha,candidate_tree:ct.sha,candidate_ordered_parents:cc.parents.map(x=>x.sha),counts,exact_changes:d.changes,complete_api_tree_entries:{parent:bt.tree.length,candidate:ct.tree.length},parent_workflows_preserved:workflows.length,whole_jobs:G.identity(jobs),every_leaf_tuple_compared:true,every_directory_and_root_reencoded:true,plan_fully_read_once_and_rehashed:true,ref_actions:0,original_requests:0,native_execution:false};
}
