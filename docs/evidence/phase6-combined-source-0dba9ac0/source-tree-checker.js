(function auditCombinedSourceTree(input,H) {
"use strict";
const expect={candidateCommit:"0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b",candidateTree:"86a2c743b6e956c8dd612bd84610eecc2d14b7ae",parentCommit:"7bffa218beb0731a061711d7f33fb78bca28f635",parentTree:"eb93802788290244bbd828dc177cac9c4586bbc6",windowsCommit:"3b57cfdccd01494fa69d46bc200b4dfaf1a92c15",windowsTree:"c66fa7b6f45fd2bd9ce85f01254e54f0087ec9e7",plan:"082a90b1e8593341f6a75d280fa0bd527e130404",windowsMap:"1b238caba20b9e0addabb7c8043ced8dc90d75ce",airMap:"b3c6b7e53394b83a255ea9695286301d6de25053"};
const ok=(test,message)=>{if(!test)throw Error(message);};
const tuple=e=>({path:e.path,mode:e.mode,type:e.type,sha:e.sha});
const same=(a,b)=>!!a&&!!b&&a.path===b.path&&a.mode===b.mode&&a.type===b.type&&a.sha===b.sha;
const mapping=(entries,label)=>{const m=new Map();for(const e of entries){ok(e&&typeof e.path==="string"&&e.path.length>0&&!m.has(e.path),label+" duplicate/empty path");ok(/^[0-9a-f]{40}$/.test(e.sha),label+" invalid sha");m.set(e.path,tuple(e));}return m;};
const sort=a=>a.slice().sort((x,y)=>x.path<y.path?-1:x.path>y.path?1:0);
function validateTree(api,sha,label){
 ok(api.sha===sha&&api.truncated===false&&Array.isArray(api.tree),label+" identity/truncation");
 const all=mapping(api.tree,label);
 for(const e of api.tree)ok(e.type==="tree"?(e.mode==="040000"):(e.type==="blob"&&["100644","100755","120000"].includes(e.mode)),label+" unsupported mode/type");
 const leaves=sort(api.tree.filter(e=>e.type!=="tree").map(tuple));
 const encoded=H.treeInfo(leaves);
 ok(encoded.root===sha,label+" reconstructed root");
 const dirs={"":sha};
 for(const e of api.tree)if(e.type==="tree")dirs[e.path]=e.sha;
 ok(Object.keys(dirs).length===Object.keys(encoded.directories).length,label+" directory count");
 for(const [path,id]of Object.entries(dirs))ok(encoded.directories[path]===id,label+" reconstructed directory "+path);
 return {leaves,map:mapping(leaves,label+" leaves"),directories:dirs,leaf_count:leaves.length,directory_count:Object.keys(dirs).length};
}
for(const [key,sha,tree,parent]of [["candidate",expect.candidateCommit,expect.candidateTree,expect.parentCommit],["parent",expect.parentCommit,expect.parentTree,null],["windows",expect.windowsCommit,expect.windowsTree,expect.parentCommit]]){
 const c=input.commits[key];ok(c.sha===sha&&c.tree.sha===tree,key+" commit/tree binding");
 if(parent)ok(c.parents.length===1&&c.parents[0].sha===parent,key+" ordered sole parent");
}
ok(H.blob(input.planRaw)===expect.plan,"plan blob hash");
ok(H.blob(input.windowsMapRaw)===expect.windowsMap,"Windows source map hash");
ok(H.blob(input.airMapRaw)===expect.airMap,"AIR source map hash");
const plan=JSON.parse(input.planRaw),winMap=JSON.parse(input.windowsMapRaw),airMap=JSON.parse(input.airMapRaw);
ok(plan.candidate.commit===expect.candidateCommit&&plan.candidate.tree===expect.candidateTree&&plan.candidate.ordered_parents.length===1&&plan.candidate.ordered_parents[0]===expect.parentCommit,"plan candidate");
ok(plan.baseline.commit===expect.parentCommit&&plan.baseline.tree===expect.parentTree,"plan baseline");
const candidate=validateTree(input.trees.candidate,expect.candidateTree,"candidate");
const parent=validateTree(input.trees.parent,expect.parentTree,"parent");
const windows=validateTree(input.trees.windows,expect.windowsTree,"successful Windows source");
ok(candidate.leaf_count===7504&&candidate.directory_count===941&&parent.leaf_count===7500&&parent.directory_count===941,"expected tree counts");
const pm=mapping(plan.expected.leaves,"plan leaves");
ok(pm.size===candidate.map.size,"planned leaf count");
for(const [path,e]of candidate.map)ok(same(e,pm.get(path)),"planned leaf mismatch "+path);
ok(Object.keys(plan.expected.directory_hashes).length===candidate.directory_count,"plan directory count");
for(const [path,id]of Object.entries(candidate.directories))ok(plan.expected.directory_hashes[path]===id,"planned directory mismatch "+path);
const replacements=[],additions=[],deletions=[],preserved=[];
for(const [path,e]of parent.map){const next=candidate.map.get(path);if(!next)deletions.push(e);else if(same(e,next))preserved.push(e);else replacements.push({before:e,after:next});}
for(const [path,e]of candidate.map)if(!parent.map.has(path))additions.push(e);
ok(preserved.length===7497&&replacements.length===3&&additions.length===4&&deletions.length===0,"exact delta counts");
ok(winMap.length===5&&airMap.length===2,"component source counts");
const allowed=mapping([...winMap,...airMap],"seven component files");
const plannedChanges=mapping(plan.changes,"plan changes");
const actualChanges=mapping([...replacements.map(e=>e.after),...additions],"actual changes");
ok(allowed.size===7&&plannedChanges.size===7&&actualChanges.size===7,"change set sizes");
for(const [path,e]of allowed){ok(same(e,plannedChanges.get(path))&&same(e,actualChanges.get(path)),"component tuple mismatch "+path);}
for(const e of winMap)ok(same(e,windows.map.get(e.path))&&same(e,candidate.map.get(e.path)),"Windows successful-source mismatch "+e.path);
const identities={};
for(const [path,e]of allowed){ok(typeof input.sources[path]==="string","missing source bytes "+path);const id=H.identity(input.sources[path]);ok(id.git_blob===e.sha,"source Git blob mismatch "+path);const api=input.trees.candidate.tree.find(x=>x.path===path);ok(api.size===id.size_bytes,"source size mismatch "+path);identities[path]=id;}
const protectedCounts={};
for(const [label,predicate,count]of [
 ["canonical_workflows",p=>p.startsWith(".github/workflows/"),19],
 ["clientTest",p=>p.startsWith("addon/src/clientTest/"),124]
]){
 const original=parent.leaves.filter(e=>predicate(e.path)),current=candidate.leaves.filter(e=>predicate(e.path));
 ok(original.length===count&&current.length===count,label+" count");
 for(const e of original)ok(same(e,candidate.map.get(e.path)),label+" changed "+e.path);
 protectedCounts[label]=count;
}
const productionBase=parent.leaves.filter(e=>e.path.startsWith("addon/src/main/"));
const productionCurrent=candidate.leaves.filter(e=>e.path.startsWith("addon/src/main/"));
ok(productionBase.length===2653&&productionCurrent.length===2654,"production leaf count");
const productionChanges=[...replacements.map(e=>e.after),...additions].filter(e=>e.path.startsWith("addon/src/main/"));
ok(productionChanges.length===2&&productionChanges.every(e=>airMap.some(a=>same(a,e))),"production scope");
const gameChanges=[...replacements.map(e=>e.after),...additions].filter(e=>e.path.startsWith("addon/src/gameTest/"));
ok(gameChanges.length===5&&gameChanges.every(e=>winMap.some(a=>same(a,e))),"gameTest scope");
ok([...replacements.map(e=>e.after),...additions].every(e=>e.path.startsWith("addon/src/main/")||e.path.startsWith("addon/src/gameTest/")),"non-source change");
const docs=parent.leaves.filter(e=>e.path.startsWith("docs/"));
for(const e of docs)ok(same(e,candidate.map.get(e.path)),"documentation changed");
const mainLinkagePaths=["addon/src/main/resources/huntersgates.society.mixins.json","addon/src/main/resources/META-INF/neoforge.mods.toml"];
const unchangedLinkage=[];
for(const path of mainLinkagePaths){const before=parent.map.get(path);if(before){ok(same(before,candidate.map.get(path)),"optional linkage changed");unchangedLinkage.push(before);}}
return {schema:1,kind:"independent_combined_source_complete_tree_proof",candidate:plan.candidate,parent:plan.baseline,method:"Fresh immutable commit/recursive tree API reads; all leaf tuples, all root-inclusive directory Git objects reconstructed in V8; complete source map and seven fetched text blobs independently hashed.",counts:{candidate_leaves:candidate.leaf_count,candidate_directories:candidate.directory_count,parent_leaves:parent.leaf_count,parent_directories:parent.directory_count,preserved:preserved.length,replacements:replacements.length,additions:additions.length,deletions:deletions.length,production_before:productionBase.length,production_after:productionCurrent.length,...protectedCounts},checks:{ordered_sole_parent:true,all_three_recursive_trees_not_truncated:true,all_three_tree_roots_and_every_directory_reencoded:true,all_7504_planned_leaf_tuples_exact:true,all_941_planned_directory_hashes_exact:true,exact_seven_component_files:true,all_five_windows_files_match_actual_successful_windows_tree:true,seven_source_blob_hashes_and_sizes:true,all_other_parent_leaves_preserved:true,no_documentation_or_workflow_change:true,no_diagnostic_observer_or_wrapper_added:true,no_evidence_branch_source_overlay:true},replacements,additions,successful_windows_source:{commit:expect.windowsCommit,tree:expect.windowsTree,leaf_count:windows.leaf_count,directory_count:windows.directory_count,exact_files:winMap},presence_source:airMap,source_identities:identities,unchanged_optional_linkage:unchangedLinkage,native_acceptance_granted:false,limitations:["Static source/tree composition only; no compile, Mixin application, native execution or new qualified final-source result is inferred.","The five Windows source files match the independently fetched successful isolated source tree; that run did not contain the new AIR production guards and is not qualification of this combined candidate.","Historical CORE and Linux failures remain historical observations; separate diagnostic success does not establish a repair or waive any final-source gate.","No branch/ref, original Actions log endpoint, artifact acquisition, rerun or native command was invoked by this review."]};
})