function checkCheckpoint10ConcreteTree(G,I){
"use strict";
const checks=[];
function ok(label,pass,detail){checks.push({label,ok:!!pass,...(detail===undefined?{}:{detail})});if(!pass)throw Error(label);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return false;const ak=Object.keys(a).sort(),bk=Object.keys(b).sort();return ak.length===bk.length&&ak.every((k,i)=>k===bk[i]&&same(a[k],b[k]));}
const tuple=e=>({path:e.path,mode:e.mode,type:e.type,sha:e.sha});
const sortRows=xs=>xs.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
const vectorIdentity=xs=>G.identity(JSON.stringify(xs)+"\n");
const pins={
 final_map:"c74194cd57f2651fc99ce39bb48bae8300d448cd",
 index:"e61ca987ac4bcb7a6558768c32e7a01b5b95fb62",
 readme:"d2b501ee97af48e801e5a8f843fa5ccbf24d3f0d",
 normalized:"5d0c922e9c9cd9b42a2a300cd30c845cb5f77be0",
 state:"fba0c66c6cdf3e1fceeea8a5d53c7d9fe623eea5"
};
const identities={};
for(const[k,sha]of Object.entries(pins)){identities[k]=G.identity(I[k]);ok("complete immutable metadata body "+k,identities[k].git_blob===sha);}
const m=JSON.parse(I.final_map),ix=JSON.parse(I.index),n=JSON.parse(I.normalized),state=JSON.parse(I.state);
const pc=JSON.parse(I.parent_commit),cc=JSON.parse(I.candidate_commit);
ok("actual candidate commit/tree and sole ordered parent",cc.sha==="3d6f3f45e55fa3fd3fbf371180d596c60db4fdcb"&&cc.tree.sha==="aec2d9f38e419800c2e2f5489adcfde038d8c65a"&&same(cc.parents.map(e=>e.sha),["f3eedea4032c66d25ece204d203d94562146e706"]));
ok("actual parent commit/tree and sole ordered parent",pc.sha==="f3eedea4032c66d25ece204d203d94562146e706"&&pc.tree.sha==="f3bfd51b266c64313ba1faf6712b4c624fa1f4a4"&&same(pc.parents.map(e=>e.sha),["4716ba728a5fce0fd4668962c9a415020f6e5856"]));
ok("frozen map exact base and time",m.base_evidence_head===pc.sha&&m.base_evidence_tree===pc.tree.sha&&m.frozen_at_utc==="2026-12-05 07:39:03 UTC");
ok("174 complete expected map entries",m.files_count===174&&m.files.length===174&&m.total_mapped_bytes===14860434);
ok("170 original normalized rows and provenance intact",n.files.length===170&&same(m.files.slice(0,170),n.files)&&same(ix.files.slice(0,170),n.files));
ok("frozen map grants no acceptance or ref action",m.phase6_complete===false&&m.native_acceptance===false&&m.candidate_commit===null&&m.candidate_tree===null&&m.ref_action===null);
const expectedAdditions=sortRows(m.files),additionPaths=new Set();
for(const e of m.files){
 if(additionPaths.has(e.path)||!e.path.startsWith("docs/evidence/")||e.path.split("/").some(v=>!v||v==="."||v==="..")||e.path.includes("\0"))throw Error("unsafe or duplicate addition path");
 if(e.mode!=="100644"||e.type!=="blob"||!/^[0-9a-f]{40}$/.test(e.sha)||!/^[0-9a-f]{64}$/.test(e.sha256)||!Number.isInteger(e.size_bytes)||e.size_bytes<0)throw Error("invalid complete addition identity");
 additionPaths.add(e.path);
}
ok("all additions are unique docs/evidence blobs",additionPaths.size===174);
ok("addition byte metadata sum exact",m.files.reduce((a,e)=>a+e.size_bytes,0)===14860434);
const prefix="docs/evidence/phase6-clamp-and-owned-dependency-hosted-outcomes",indexPath=prefix+"/INDEX.json";
const indexedMapRows=m.files.filter(e=>e.path!==indexPath);
ok("INDEX lists every other path and excludes itself",ix.files.length===173&&same(ix.files,indexedMapRows)&&!ix.files.some(e=>e.path===indexPath)&&m.index_self_excluded===true&&m.indexed_other_paths===173);
ok("INDEX preserves entire frozen state",same(ix.frozen_state,state));
ok("map README and INDEX body hashes exact",m.files.find(e=>e.path===prefix+"/README.md")?.sha===pins.readme&&m.files.find(e=>e.path===indexPath)?.sha===pins.index);
function inspectTree(key,commit,leafCount,dirCount){
 const raw=I[key],a=JSON.parse(raw);
 ok(key+" complete untruncated actual API",a.sha===commit.tree.sha&&a.truncated===false&&Array.isArray(a.tree));
 const paths=new Set();
 for(const e of a.tree){
  if(typeof e.path!=="string"||!e.path||e.path.startsWith("/")||e.path.includes("\0")||e.path.split("/").some(v=>!v||v==="."||v==="..")||paths.has(e.path))throw Error(key+" unsafe/duplicate path");
  if(!/^[0-9a-f]{40}$/.test(e.sha)||!["tree","blob","commit"].includes(e.type))throw Error(key+" invalid object tuple");
  if(e.type==="tree"&&e.mode!=="040000")throw Error(key+" invalid directory mode");
  if(e.type!=="tree"&&(!["100644","100755","120000","160000"].includes(e.mode)||(e.type==="commit")!==(e.mode==="160000")))throw Error(key+" invalid leaf type/mode");
  paths.add(e.path);
 }
 const leaves=sortRows(a.tree.filter(e=>e.type!=="tree"));
 const directories={"":a.sha};for(const e of a.tree.filter(e=>e.type==="tree"))directories[e.path]=e.sha;
 ok(key+" exact complete leaf count",leaves.length===leafCount,{compared:leafCount});
 ok(key+" exact directory count including root",Object.keys(directories).length===dirCount,{compared:dirCount});
 const encoded=G.treeInfo(leaves);
 ok(key+" every actual directory/root independently encoded",same(encoded.directories,directories)&&encoded.root===a.sha,{compared:dirCount});
 return {leaves,directories,api:a,summary:{endpoint:"https://api.github.com/repos/anjo7778/Hunters-and-Gates/git/trees/"+a.sha+"?recursive=1",response_identity:G.identity(raw),response_identity_scope:"Computed from the full fresh API response; raw response is not separately uploaded by this peer.",truncated:false,entries:a.tree.length,leaves:leaves.length,directories_including_root:dirCount,root:encoded.root,tuple_vector_identity:vectorIdentity(leaves),directory_vector_identity:vectorIdentity(Object.entries(directories).sort((x,y)=>x[0]<y[0]?-1:x[0]>y[0]?1:0))}};
}
const b=inspectTree("parent_tree",pc,10202,1378),c=inspectTree("candidate_tree",cc,10376,1401);
const bm=new Map(b.leaves.map(e=>[e.path,e])),cm=new Map(c.leaves.map(e=>[e.path,e]));
for(const e of expectedAdditions)if(bm.has(e.path))throw Error("expected addition collides with parent "+e.path);
ok("all174 expected paths absent from parent",expectedAdditions.length===174);
const expected=sortRows([...b.leaves,...expectedAdditions]);
ok("all10376 expected complete leaf tuples equal actual candidate",same(expected,c.leaves),{compared:10376});
const reconstructed=G.treeInfo(expected);
ok("all1401 reconstructed directories/root equal actual candidate",same(reconstructed.directories,c.directories)&&reconstructed.root===cc.tree.sha,{compared:1401});
const removed=[],replaced=[],added=[];let preserved=0;
for(const e of b.leaves){const now=cm.get(e.path);if(!now)removed.push(e);else if(!same(now,e))replaced.push({before:e,after:now});else preserved++;}
for(const e of c.leaves)if(!bm.has(e.path))added.push(e);
ok("all10202 parent leaves preserved with zero replacements/deletions",preserved===10202&&removed.length===0&&replaced.length===0);
ok("all174 additions match full map and no extras",same(added,expectedAdditions),{compared:174});
const candidateApi=new Map(c.api.tree.map(e=>[e.path,e])),parentApi=new Map(b.api.tree.map(e=>[e.path,e]));
let matchedSizes=0,preservedSizes=0;
for(const e of m.files){const a=candidateApi.get(e.path);if(a.size!==e.size_bytes)throw Error("added API size differs "+e.path);matchedSizes++;}
for(const e of b.api.tree.filter(e=>e.type!=="tree")){const a=candidateApi.get(e.path);if(e.size!==a.size)throw Error("parent size metadata differs "+e.path);preservedSizes++;}
ok("all174 mapped byte lengths match candidate API size metadata",matchedSizes===174);
ok("all10202 preserved leaf size metadata unchanged",preservedSizes===10202);
const newDirs=Object.keys(c.directories).filter(p=>!(p in b.directories)).sort();
ok("exact23 new directories under docs/evidence",newDirs.length===23&&newDirs.every(p=>p.startsWith("docs/evidence/")));
const nonDocs=b.leaves.filter(e=>!e.path.startsWith("docs/"));
ok("every existing non-doc path unchanged",nonDocs.every(e=>same(cm.get(e.path),e)),{compared:nonDocs.length});
const planFailure=JSON.parse(I.plan_failure);
ok("single full-plan attempt failed without body and no retry",planFailure.attempt_count===1&&planFailure.retry_count===0&&planFailure.complete_body_received===false&&planFailure.requested_git_blob==="d30b8d8a5abe2cf5b30c51031019480e0148d2fa"&&planFailure.error_text.includes("Transport closed"));
const proof={schema:1,kind:"phase6_checkpoint10_independent_complete_tree_proof",passed:true,checks_count:checks.length,checks,
 candidate:{commit:cc.sha,tree:cc.tree.sha,ordered_parents:cc.parents.map(e=>e.sha)},parent:{commit:pc.sha,tree:pc.tree.sha,ordered_parents:pc.parents.map(e=>e.sha)},
 input_metadata:identities,actual_commits:{parent:{identity:G.identity(I.parent_commit),endpoint:"https://api.github.com/repos/anjo7778/Hunters-and-Gates/git/commits/"+pc.sha},candidate:{identity:G.identity(I.candidate_commit),endpoint:"https://api.github.com/repos/anjo7778/Hunters-and-Gates/git/commits/"+cc.sha}},
 actual_complete_trees:{parent:b.summary,candidate:c.summary},
 counts:{base_leaves:10202,candidate_leaves:10376,base_directories_including_root:1378,candidate_directories_including_root:1401,preserved:10202,additions:174,replacements:0,deletions:0,new_directories:23,mapped_addition_bytes:14860434},
 expected_additions:expectedAdditions,new_directory_paths:newDirs,
 frozen_at_utc:m.frozen_at_utc,
 plan_body_verification:{available:false,expected_identity_supplied_by_root:{git_blob:"d30b8d8a5abe2cf5b30c51031019480e0148d2fa",size_bytes:4662805,sha256:"8f2314a1f38dceb89998cd1e039c93b1e157b70d733aab0e6ac0b7c0c1070ebb"},supplied_identity_independently_verified:false,attempt:planFailure,fallback:"Authorized reconstruction from complete fresh actual parent/candidate Git APIs plus exact frozen174 map. No full-plan body/hash verification is claimed."},
 scope:"Complete actual Git tuple, size-metadata, directory/root and ancestry comparison. Existing and added payload bodies were not all fetched or SHA256-rehashed by this tree peer; immutable map/body evidence remains separately scoped. All inherited source/workflows are preserved, not promoted as an integration overlay. No refs, originals, native runtime or acceptance actions."
};
return JSON.stringify(proof,null,2)+"\n";
}