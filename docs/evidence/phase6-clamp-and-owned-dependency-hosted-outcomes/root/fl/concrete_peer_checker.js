(function verifyFerryClampTree(H,I){
"use strict";
const checks=[];function ok(label,v){if(!v)throw Error(label);checks.push(label);}
const {P,B,C,BC,CC}=I,tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const sorted=a=>a.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0),eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const identity=(text,expected)=>{const got=H.identity(text);return got.git_blob===expected.git_blob&&got.sha256===expected.sha256&&got.size_bytes===expected.size_bytes;};
ok("one complete authenticated plan body",eq(I.planIdentity,{size_bytes:3282548,sha256:"1370cb187ca6a3d9427b4ebe0daa0bd7d496c876fa818fe978110b7994a81c80",git_blob:"44449a7803b3173087dfcc42447359ca292088d2"}));
ok("exact candidate commit",CC.data.sha==="fbb9308de9db38fe532d00929ce31304e0123bad"&&P.candidate_commit===CC.data.sha);
ok("exact candidate root",CC.data.tree.sha==="38fdc7ce988efdb282c933ab0b5924b55cf6601f"&&P.candidate_tree===CC.data.tree.sha);
ok("exact source parent",BC.data.sha==="f17427ed6250b529999c92a4d1f3759df0da42cc"&&P.base_commit===BC.data.sha);
ok("exact source root",BC.data.tree.sha==="98981e0c4dbefb08c1ad7bbca6f33783a4abe552"&&P.base_tree===BC.data.tree.sha);
ok("ordered sole candidate parent",eq(CC.data.parents.map(x=>x.sha),[P.base_commit])&&eq(P.ordered_parents,[P.base_commit]));
ok("ordered sole source parent",eq(BC.data.parents.map(x=>x.sha),["dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c"])&&eq(P.base_ordered_parents,BC.data.parents.map(x=>x.sha)));
ok("complete actual base API",B.truncated===false&&B.sha===P.base_tree);
ok("complete actual candidate API",C.truncated===false&&C.sha===P.candidate_tree);
const bm=new Map(),cm=new Map();
for(const [label,tree,map] of [["base",B,bm],["candidate",C,cm]]){
 for(const row of tree.leaves){
  if(map.has(row.path))throw Error(label+" duplicate "+row.path);
  if(!row.path||row.path.startsWith("/")||row.path.includes("//")||row.path.split("/").some(s=>!s||s==="."||s===".."))throw Error("unsafe path");
  if(!["100644","100755"].includes(row.mode)||row.type!=="blob"||!/^[a-f0-9]{40}$/.test(row.sha))throw Error("unsupported leaf");
  map.set(row.path,tuple(row));
 }
 ok("all unique supported leaf tuples "+label,map.size===tree.leaves.length);
}
ok("all actual base tuples equal full plan",eq(sorted(B.leaves),sorted(P.base_leaves)));
const S=JSON.parse(I.sourceMap),M=JSON.parse(I.manifest);
ok("frozen source map",H.blob(I.sourceMap)==="aef84574f3cba59efebbf64a0b92155fd7488dbe"&&identity(I.sourceMap,P.bindings.source_map));
ok("frozen final manifest",H.blob(I.manifest)==="3b53b0d358f0a14675678f4722cedcd93794edce"&&identity(I.manifest,P.bindings.manifest));
ok("exact source ancestry",S.base_commit===P.base_commit&&M.base_commit===P.base_commit&&S.base_tree===P.base_tree&&M.base_tree===P.base_tree);
ok("two reviewed source replacements",S.elements.length===2&&M.source_files.length===2);
const workflowPath=".github/workflows/phase6-ferry-native-floor-clamp-observation.yml";
ok("fixed workflow",H.blob(I.wrapper)==="5edc59260b60c10c67cfd71adde8630f5ed07acc"&&identity(I.wrapper,P.bindings.workflow));
const changes=[...S.elements.map(tuple),{path:workflowPath,mode:"100644",type:"blob",sha:H.blob(I.wrapper)}];
ok("all three planned changes exact",eq(sorted(P.changes),sorted(changes)));
ok("wrapper absent from original source",!bm.has(workflowPath));
const expected=new Map(bm);
for(const row of changes)expected.set(row.path,tuple(row));
const E=[...expected.values()];
ok("all actual candidate tuples equal independent composition",eq(sorted(C.leaves),sorted(E)));
ok("all full-plan candidate tuples equal independent composition",eq(sorted(P.expected_leaves),sorted(E)));
let preserved=0;const replacements=[],additions=[],deletions=[];
for(const [path,before]of bm){const after=cm.get(path);if(!after)deletions.push(path);else if(eq(before,after))preserved++;else replacements.push({path,before,after});}
for(const [path,row]of cm)if(!bm.has(path))additions.push(row);
ok("exact7509 to7510 counts",bm.size===7509&&cm.size===7510&&preserved===7507&&replacements.length===2&&additions.length===1&&deletions.length===0);
ok("full plan counts exact",eq(P.counts,{base_leaves:7509,candidate_leaves:7510,base_directories:941,candidate_directories:941,preserved:7507,replacements:2,additions:1,deletions:0}));
for(let i=0;i<M.source_files.length;i++){
 const f=M.source_files[i],s=S.elements[i],pc=P.changes.find(x=>x.path===f.path);
 ok("source candidate full bytes "+i,identity(I.sourceBodies[i],f.result));
 ok("source baseline full bytes "+i,identity(I.baseBodies[i],f.base));
 ok("actual exact source candidate leaf "+i,cm.get(f.path)?.sha===f.result.git_blob&&cm.get(f.path)?.mode==="100644"&&cm.get(f.path)?.type==="blob");
 ok("actual exact source parent leaf "+i,bm.get(f.path)?.sha===f.base.git_blob&&s.base_sha===f.base.git_blob&&pc.before_sha===f.base.git_blob);
 ok("two source files within clientTest only "+i,f.path.startsWith("addon/src/clientTest/"));
}
function reencode(rows){
 const root={nodes:new Map()},dirs={};
 for(const row of rows){let n=root;const parts=row.path.split("/");for(let i=0;i<parts.length-1;i++){let next=n.nodes.get(parts[i]);if(!next){next={nodes:new Map()};n.nodes.set(parts[i],next);}if(!next.nodes)throw Error("directory/file collision");n=next;}const name=parts[parts.length-1];if(n.nodes.has(name))throw Error("duplicate insertion");n.nodes.set(name,{leaf:row});}
 function encode(n,path){
  const entries=[];for(const [name,c]of n.nodes){const dir=!!c.nodes,sha=dir?encode(c,path?path+"/"+name:name):c.leaf.sha;entries.push({name,sha,mode:dir?"40000":c.leaf.mode,key:H.utf8(name+(dir?"/":""))});}
  entries.sort((a,b)=>{const n=Math.min(a.key.length,b.key.length);for(let i=0;i<n;i++)if(a.key[i]!==b.key[i])return a.key[i]-b.key[i];return a.key.length-b.key.length;});
  const bytes=[];for(const e of entries){bytes.push(...H.utf8(e.mode+" "+e.name+"\0"));for(let i=0;i<40;i+=2)bytes.push(parseInt(e.sha.slice(i,i+2),16));}
  const sha=H.object("tree",bytes);dirs[path]=sha;return sha;
 }
 return{root:encode(root,""),directories:dirs};
}
const oldTree=reencode(B.leaves),newTree=reencode(E);
for(const [label,rebuild,actual,planned,root]of [["base",oldTree.directories,B.directories,P.base_directories,P.base_tree],["candidate",newTree.directories,C.directories,P.expected_directories,P.candidate_tree]]){
 const names=Object.keys(rebuild).sort();ok("all directory paths "+label,eq(names,Object.keys(actual).sort())&&eq(names,Object.keys(planned).sort()));
 let matched=0;for(const path of names){if(rebuild[path]!==actual[path]||rebuild[path]!==planned[path])throw Error("directory hash mismatch "+label+" "+path);matched++;}
 ok("all941 actual planned reconstructed directories "+label,matched===941);
 ok("root tree hash "+label,rebuild[""]===root);
}
const protectedAreas={};
for(const prefix of ["addon/src/main/","addon/src/gameTest/",".github/workflows/"]){
 let n=0;for(const [path,before]of bm)if(path.startsWith(prefix)){if(!eq(before,cm.get(path)))throw Error("protected area "+path);n++;}
 protectedAreas[prefix]=n;ok("all prior tuples unchanged "+prefix,n>0);
}
ok("2654 production leaves unchanged",protectedAreas["addon/src/main/"]===2654);
ok("308 gameTest leaves unchanged",protectedAreas["addon/src/gameTest/"]===308);
ok("24 existing workflows unchanged",protectedAreas[".github/workflows/"]===24);
ok("all remaining original clientTest and config preserved",B.leaves.filter(x=>x.path.startsWith("addon/src/clientTest/")).every(x=>changes.some(c=>c.path===x.path)||eq(tuple(x),cm.get(x.path))));
const jobsIndex=I.wrapper.indexOf("\njobs:\n")+1;ok("one exact jobs marker",jobsIndex>0&&I.wrapper.indexOf("\njobs:\n",jobsIndex)===-1);
const jobs=I.wrapper.slice(jobsIndex),jobsId=H.identity(jobs);
ok("whole2466-byte9stepjob preserved",jobsId.size_bytes===2466&&jobsId.git_blob==="0daf7b3b1bea5ad3c656ea30c1afe463d9a3b1d8"&&(jobs.match(/^      - /gm)||[]).length===9);
ok("frozen branch and workflow role",P.proposed_branch==="diagnostic/phase6-ferry-native-floor-clamp-observation-20261205"&&P.workflow_path===workflowPath);
ok("source peer bindings",P.bindings.source_peer.git_blob==="6a31b95515c4b15efd764bece4aa93255f595a3e"&&P.bindings.lifecycle_peer.git_blob==="d119aa1d54dfb8f4bf06c639714c0932e76ecbf5"&&P.bindings.wrapper_peer.git_blob==="f29f7448d48705dddd65b130784ac38a8d16ab7f");
ok("no prior acceptance/ref/original claim",P.native_acceptance===false&&P.ref_actions===0&&P.original_requests===0);
return{
 schema:1,kind:"independent_complete_f174_clamp_candidate_tree_proof",passed:true,checks_passed:checks.length,checks,
 candidate:CC.data.sha,candidate_tree:newTree.root,ordered_parents:CC.data.parents.map(x=>x.sha),
 base:BC.data.sha,base_tree:oldTree.root,base_ordered_parents:BC.data.parents.map(x=>x.sha),
 full_plan:I.planIdentity,full_plan_fetch_count:1,full_plan_body_independently_rehashed:true,
 counts:{base_leaves:bm.size,candidate_leaves:cm.size,base_directories:Object.keys(oldTree.directories).length,candidate_directories:Object.keys(newTree.directories).length,preserved,replacements:replacements.length,additions:additions.length,deletions:deletions.length},
 exact_replacements:replacements,exact_additions:additions,protected_areas:protectedAreas,
 source_map:H.identity(I.sourceMap),manifest:H.identity(I.manifest),workflow:H.identity(I.wrapper),whole_jobs:jobsId,
 fresh_api_json_identities:{base_commit:BC.raw_json_identity,candidate_commit:CC.raw_json_identity,base_tree:B.raw_json_identity,candidate_tree:C.raw_json_identity},
 api_scope:"Fresh full recursive API bodies were completely parsed and compared. Their JSON hashes identify observed texts, not separately uploaded API blobs. The full authenticated plan retains all leaf/directory tuples. Every directory was independently reencoded using40000 tree mode, UTF8 Git ordering and raw20-byte object IDs.",
 limits:"Complete source/tree/parent composition only. Source and native-API peers remain separate; no compile/Mixin/native/cause/acceptance claim, original endpoint, ref or launch."
};
})
