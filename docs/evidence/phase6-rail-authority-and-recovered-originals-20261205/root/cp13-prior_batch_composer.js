async function composeCandidate(o){
const U=eval("("+load("p6.unpack_src")+")"),H=eval(load("p6.git_helpers").raw),save=eval("("+load("p6.save_src")+")"),repo="anjo7778/Hunters-and-Gates",api="https://api.github.com/repos/"+repo;
const parse=r=>{let v=U(r);return typeof v.content==="string"?JSON.parse(v.content):v;};
const initial=await Promise.allSettled([tools.mcp__codex_apps__github_fetch({url:api+"/git/commits/"+o.baseCommit}),tools.mcp__codex_apps__github_fetch({url:api+"/git/trees/"+o.baseTree+"?recursive=1"})]);
for(const r of initial)if(r.status!=="fulfilled")throw Error("initial actual API "+String(r.reason));
const bc=parse(initial[0].value),bt=parse(initial[1].value);store(o.prefix+".base_commit",bc);
if(bc.sha!==o.baseCommit||bc.tree.sha!==o.baseTree||JSON.stringify(bc.parents.map(x=>x.sha))!==JSON.stringify(o.expectedBaseParents)||bt.sha!==o.baseTree||bt.truncated)throw Error("base metadata");
const flat=t=>t.tree.filter(x=>x.type!=="tree").map(({path,mode,type,sha})=>({path,mode,type,sha})).sort((a,b)=>a.path.localeCompare(b.path));
const verifyDirs=(tree,leaves)=>{const d=H.treeInfo(leaves);if(d.root!==tree.sha||Object.keys(d.directories).length!==tree.tree.filter(x=>x.type==="tree").length+1)throw Error("whole root/directories count");for(const e of tree.tree.filter(x=>x.type==="tree"))if(d.directories[e.path]!==e.sha)throw Error("directory "+e.path);return d;};
const base=flat(bt),bd=verifyDirs(bt,base),byPath=new Map(base.map(x=>[x.path,x]));
if(new Set(o.changes.map(x=>x.path)).size!==o.changes.length)throw Error("duplicate change");
for(const c of o.changes){if(c.mode!=="100644"||c.type!=="blob"||!/^[a-f0-9]{40}$/.test(c.sha))throw Error("declared tuple");const old=byPath.get(c.path);if(c.beforeSha===null){if(old)throw Error("addition exists "+c.path);}else if(!old||old.sha!==c.beforeSha||old.mode!==c.mode||old.type!==c.type)throw Error("original mismatch "+c.path);byPath.set(c.path,{path:c.path,mode:c.mode,type:c.type,sha:c.sha});}
const expected=[...byPath.values()].sort((a,b)=>a.path.localeCompare(b.path)),ed=H.treeInfo(expected),tuples=o.changes.map(({path,mode,type,sha})=>({path,mode,type,sha}));
let createdTree=null,stagedTree=bt.sha;const stagedLeaves=new Map(base.map(x=>[x.path,x])),batchReceipts=[];
for(let offset=0;offset<tuples.length;offset+=200){
 const batch=tuples.slice(offset,offset+200);for(const row of batch)stagedLeaves.set(row.path,row);
 const expectedStage=H.treeInfo([...stagedLeaves.values()]).root;
 const response=U(await tools.mcp__codex_apps__github_create_tree({repository_full_name:repo,base_tree_sha:stagedTree,tree_elements:batch}));
 store(o.prefix+".tree_batch_response."+String(batchReceipts.length).padStart(3,"0"),response);
 if(response.sha!==expectedStage)throw Error("incremental create_tree did not return the exact expected root at offset "+offset+": "+String(response.error||response.sha));
 const receipt={schema:1,kind:"incremental_exact_tree_batch",offset,count:batch.length,base_tree:stagedTree,expected_tree:expectedStage,actual_tree:response.sha,complete_creation_response:response,exact_expected_root:true,ref_actions:0};
 await save(o.prefix+".tree_batch."+String(batchReceipts.length).padStart(3,"0"),JSON.stringify(receipt,null,2)+"\n");
 batchReceipts.push({offset,count:batch.length,base_tree:stagedTree,tree:response.sha,receipt:load(o.prefix+".tree_batch."+String(batchReceipts.length).padStart(3,"0")).identity});
 stagedTree=response.sha;createdTree=response;
}
store(o.prefix+".created_tree",createdTree);if(!createdTree||createdTree.sha!==ed.root)throw Error("created root");
await save(o.prefix+".incremental_tree_receipts",JSON.stringify({schema:1,kind:"complete_incremental_tree_creation_receipts",base_tree:bt.sha,final_tree:ed.root,maximum_batch_leaves:200,total_leaves:tuples.length,batches:batchReceipts,all_expected_intermediate_roots_exact:true,ref_actions:0},null,2)+"\n");
o.bindings={...o.bindings,incremental_tree_creation:load(o.prefix+".incremental_tree_receipts").identity};
const createdCommit=U(await tools.mcp__codex_apps__github_create_commit({repository_full_name:repo,tree_sha:ed.root,parent_sha:bc.sha,message:o.message}));store(o.prefix+".created_commit",createdCommit);
const actual=await Promise.allSettled([tools.mcp__codex_apps__github_fetch({url:api+"/git/commits/"+createdCommit.sha}),tools.mcp__codex_apps__github_fetch({url:api+"/git/trees/"+ed.root+"?recursive=1"})]);for(const r of actual)if(r.status!=="fulfilled")throw Error("candidate actual API "+String(r.reason));
const cc=parse(actual[0].value),ct=parse(actual[1].value);store(o.prefix+".actual_commit",cc);
if(cc.sha!==createdCommit.sha||cc.tree.sha!==ed.root||JSON.stringify(cc.parents.map(x=>x.sha))!==JSON.stringify([bc.sha])||ct.sha!==ed.root||ct.truncated)throw Error("candidate metadata");
const got=flat(ct),gd=verifyDirs(ct,got);if(JSON.stringify(got)!==JSON.stringify(expected))throw Error("complete actual candidate tuple mismatch");
const changed=new Set(o.changes.map(x=>x.path)),preserved=base.filter(x=>!changed.has(x.path));
const counts={base_leaves:base.length,candidate_leaves:got.length,base_directories:Object.keys(bd.directories).length,candidate_directories:Object.keys(gd.directories).length,preserved:preserved.length,replacements:o.changes.filter(x=>x.beforeSha!==null).length,additions:o.changes.filter(x=>x.beforeSha===null).length,deletions:0};
const plan={schema:1,kind:o.kind,base_commit:bc.sha,base_tree:bc.tree.sha,base_ordered_parents:bc.parents.map(x=>x.sha),candidate_commit:cc.sha,candidate_tree:cc.tree.sha,ordered_parents:cc.parents.map(x=>x.sha),proposed_branch:o.branch,workflow_path:o.workflow,base_leaves:base,expected_leaves:expected,base_directories:bd.directories,expected_directories:gd.directories,changes:o.changes.map(c=>({path:c.path,mode:c.mode,type:c.type,before_sha:c.beforeSha,sha:c.sha})),counts,bindings:o.bindings,all_actual_leaf_tuples_and_directories_verified:true,ref_actions:0,original_requests:0,native_acceptance:false,scope:o.scope};
await save(o.prefix+".full_plan",JSON.stringify(plan)+"\n");
await save(o.prefix+".root_tree_proof",JSON.stringify({schema:1,kind:"root_complete_actual_candidate_tree_proof",candidate_commit:cc.sha,candidate_tree:cc.tree.sha,ordered_parents:cc.parents.map(x=>x.sha),base_commit:bc.sha,base_tree:bc.tree.sha,base_ordered_parents:bc.parents.map(x=>x.sha),full_plan:load(o.prefix+".full_plan").identity,counts,declared_changes:plan.changes,all_actual_APIs_complete:true,every_leaf_tuple_compared:true,every_directory_and_root_reencoded:true,every_undeclared_leaf_unchanged:true,ref_actions:0,original_requests:0,native_acceptance:false,scope:o.scope},null,2)+"\n");
return{prefix:o.prefix,commit:cc.sha,tree:cc.tree.sha,counts,plan:load(o.prefix+".full_plan").identity,rootProof:load(o.prefix+".root_tree_proof").sha};
}