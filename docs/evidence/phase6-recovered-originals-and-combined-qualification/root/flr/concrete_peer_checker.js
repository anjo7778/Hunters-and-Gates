function checkFbbReaderConcreteTree(G,I){
"use strict";
const checks=[];
function ok(label,pass,detail){checks.push({label,ok:!!pass,...(detail===undefined?{}:{detail})});if(!pass)throw Error(label);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return false;const ak=Object.keys(a).sort(),bk=Object.keys(b).sort();return ak.length===bk.length&&ak.every((k,i)=>k===bk[i]&&same(a[k],b[k]));}
const tuple=e=>({path:e.path,mode:e.mode,type:e.type,sha:e.sha});
const sortRows=xs=>xs.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
const vec=xs=>G.identity(JSON.stringify(xs)+"\n");
const pins={plan:"051d3ae14345bc08f75c12f8d60270b3e5145771",pending_workflow:"532c7b84615f34b7098af559d4840612477f2f35",ready_workflow:"7e918d888db8d4ea03d5519234a03aae507cefb9",pending_spec:"cc13faf9ecf39c52f5894336650122a4f5b63689",ready_spec:"9957ada43f3bf486579375040e01a18a3321e72c",producer:"3f42ea2e26be80877aeaca1b055c8fc53373f5d3",decoder:"755ecf538775e93305e257c54b5e5c50b7174224"};
const identities={};
for(const[k,sha]of Object.entries(pins)){identities[k]=G.identity(I[k]);ok("full body exact "+k,identities[k].git_blob===sha);}
ok("complete single-fetch plan full byte/hash identity",identities.plan.size_bytes===3282078&&identities.plan.sha256==="54043df8d38f018ef4391ede95cca612be2c818c0788198e616dba51a8b8a00d");
const P=JSON.parse(I.plan),pc=JSON.parse(I.parent_commit),cc=JSON.parse(I.candidate_commit);
const expectedParent="fbb9308de9db38fe532d00929ce31304e0123bad",expectedCandidate="138c9520872a36a6a99cb189a690e37de5d80d68";
ok("fresh candidate commit/root/sole ordered parent",cc.sha===expectedCandidate&&cc.tree.sha==="dc2f5e5bf854141fed63e219439a1c64f78f2742"&&same(cc.parents.map(e=>e.sha),[expectedParent]));
ok("fresh parent commit/root/sole ordered parent",pc.sha===expectedParent&&pc.tree.sha==="38fdc7ce988efdb282c933ab0b5924b55cf6601f"&&same(pc.parents.map(e=>e.sha),["f17427ed6250b529999c92a4d1f3759df0da42cc"]));
ok("complete plan ancestry agrees with both actual commits",P.base_commit===pc.sha&&P.base_tree===pc.tree.sha&&same(P.base_ordered_parents,pc.parents.map(e=>e.sha))&&P.candidate_commit===cc.sha&&P.candidate_tree===cc.tree.sha&&same(P.ordered_parents,cc.parents.map(e=>e.sha)));
const path=".github/workflows/phase6-ferry-clamp-originals.yml";
ok("fixed workflow path/branch and one exact change",P.workflow_path===path&&P.proposed_branch==="diagnostic/phase6-ferry-clamp-originals-20261205"&&same(P.changes,[{path,mode:"100644",type:"blob",before_sha:null,sha:pins.ready_workflow}]));
ok("plan exact counts and no acceptance",same(P.counts,{base_leaves:7510,candidate_leaves:7511,base_directories:941,candidate_directories:941,preserved:7510,replacements:0,additions:1,deletions:0})&&P.native_acceptance===false&&P.ref_actions===0&&P.original_requests===0);
function tree(key,c,leafCount){
 const raw=I[key],a=JSON.parse(raw),paths=new Set();
 ok(key+" fresh complete untruncated recursive API",a.sha===c.tree.sha&&a.truncated===false&&Array.isArray(a.tree));
 for(const e of a.tree){
  if(typeof e.path!=="string"||!e.path||e.path.startsWith("/")||e.path.includes("\0")||e.path.split("/").some(v=>!v||v==="."||v==="..")||paths.has(e.path))throw Error(key+" unsafe/duplicate path");
  if(!/^[0-9a-f]{40}$/.test(e.sha)||!["tree","blob","commit"].includes(e.type))throw Error(key+" invalid SHA/type");
  if(e.type==="tree"&&e.mode!=="040000")throw Error(key+" invalid directory mode");
  if(e.type!=="tree"&&(!["100644","100755","120000","160000"].includes(e.mode)||(e.type==="commit")!==(e.mode==="160000")))throw Error(key+" invalid leaf mode/type");
  paths.add(e.path);
 }
 const leaves=sortRows(a.tree.filter(e=>e.type!=="tree")),directories={"":a.sha};
 for(const e of a.tree.filter(e=>e.type==="tree"))directories[e.path]=e.sha;
 ok(key+" exact all leaf/directory counts",leaves.length===leafCount&&Object.keys(directories).length===941,{leaves:leafCount,directories_including_root:941});
 const encoded=G.treeInfo(leaves);
 ok(key+" all directory/root hashes independently encoded",encoded.root===a.sha&&same(encoded.directories,directories),{directories_compared:941});
 return{a,leaves,directories,summary:{endpoint:"https://api.github.com/repos/anjo7778/Hunters-and-Gates/git/trees/"+a.sha+"?recursive=1",response_identity:G.identity(raw),response_identity_scope:"Computed identity of this complete fresh API response; it is not separately uploaded by this peer.",truncated:false,entries:a.tree.length,leaves:leaves.length,directories_including_root:941,root:encoded.root,leaf_tuple_vector_identity:vec(leaves),directory_vector_identity:vec(Object.entries(directories).sort((x,y)=>x[0]<y[0]?-1:x[0]>y[0]?1:0))}};
}
const b=tree("parent_tree",pc,7510),c=tree("candidate_tree",cc,7511);
ok("every parent plan leaf tuple equals actual",same(sortRows(P.base_leaves),b.leaves),{compared:7510});
ok("every candidate plan leaf tuple equals actual",same(sortRows(P.expected_leaves),c.leaves),{compared:7511});
ok("every parent plan directory/root equals actual",same(P.base_directories,b.directories),{compared:941});
ok("every candidate plan directory/root equals actual",same(P.expected_directories,c.directories),{compared:941});
const bm=new Map(b.leaves.map(e=>[e.path,e])),cm=new Map(c.leaves.map(e=>[e.path,e]));
ok("new exact workflow path absent from actual parent",!bm.has(path));
const addition={path,mode:"100644",type:"blob",sha:pins.ready_workflow},expected=sortRows([...b.leaves,addition]);
ok("full expected parent-plus-one vector equals actual candidate",same(expected,c.leaves),{compared:7511});
const encoded=G.treeInfo(expected);
ok("reconstructed full candidate all directories/root exact",encoded.root===cc.tree.sha&&same(encoded.directories,c.directories),{compared:941});
let preserved=0;const removed=[],changed=[],added=[];
for(const e of b.leaves){const q=cm.get(e.path);if(!q)removed.push(e);else if(!same(e,q))changed.push({before:e,after:q});else preserved++;}
for(const e of c.leaves)if(!bm.has(e.path))added.push(e);
ok("all7510 preserved zero replacement/delete and sole addition",preserved===7510&&changed.length===0&&removed.length===0&&same(added,[addition]));
const ca=new Map(c.a.tree.map(e=>[e.path,e])),ba=new Map(b.a.tree.map(e=>[e.path,e]));
ok("workflow API full size matches exact readback",ca.get(path)?.size===identities.ready_workflow.size_bytes);
ok("every inherited leaf size metadata preserved",b.leaves.every(e=>ba.get(e.path).size===ca.get(e.path).size),{compared:7510});
ok("no directory added or deleted",same(Object.keys(b.directories).sort(),Object.keys(c.directories).sort()));
const PS=JSON.parse(I.pending_spec),RS=JSON.parse(I.ready_spec);
ok("ready spec boolean only semantic change",PS.ready===false&&RS.ready===true&&same({...RS,ready:false},PS));
ok("ready standalone full text forward/reverse exact",I.pending_spec.split('"ready": false').length===2&&I.ready_spec===I.pending_spec.replace('"ready": false','"ready": true')&&I.ready_spec.replace('"ready": true','"ready": false')===I.pending_spec);
const env=s=>{const m=s.match(/^      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)$/m);if(!m)throw Error("spec env missing");return{raw:m[1],value:JSON.parse(m[1])};};
const pe=env(I.pending_workflow),re=env(I.ready_workflow);
ok("ready workflow exact single compact boolean edit",I.pending_workflow.split('"ready":false').length===2&&I.ready_workflow===I.pending_workflow.replace('"ready":false','"ready":true')&&I.ready_workflow.replace('"ready":true','"ready":false')===I.pending_workflow);
ok("complete workflow and standalone spec JSON equality with formatting distinction",same(pe.value,PS)&&same(re.value,RS)&&pe.raw!==I.pending_spec&&re.raw!==I.ready_spec);
const start=I.ready_workflow.indexOf("          "+I.producer.split("\n")[0]),end=I.ready_workflow.indexOf("      - name: Retain complete original ferry ZIP",start);
const embedded=I.ready_workflow.slice(start,end).split("\n").map(s=>s.startsWith("          ")?s.slice(10):s).join("\n");
ok("complete embedded Python producer unchanged",start>0&&end>start&&embedded===I.producer);
const fixed=JSON.parse(I.decoder.match(/^const FIXED_SPEC=(.*);$/m)[1]);
const canon=JSON.parse(I.decoder.match(/^const CANONICAL=(.*);$/m)[1]);
const pyCanon=JSON.parse(I.producer.match(/^CANONICAL_SOURCES = (\{[\s\S]*?\n\})$/m)[1]);
ok("exact pending decoder FIXED and producer/decoder13source map",same(fixed,PS)&&same(Object.fromEntries(Object.entries(canon).map(([p,id])=>[p,id.git_blob])),pyCanon)&&Object.keys(canon).length===13);
const canonical=[];
for(const[p,id]of Object.entries(canon)){
 const before=ba.get(p),after=ca.get(p);
 ok("actual parent and candidate canonical leaf "+p,before?.type==="blob"&&before.mode==="100644"&&before.sha===id.git_blob&&before.size===id.bytes&&after?.type===before.type&&after.mode===before.mode&&after.sha===before.sha&&after.size===before.size);
 canonical.push({path:p,...id,actual_parent_and_candidate_tuple:tuple(before),actual_api_size:before.size,scope:"Fresh actual Git tuple and size binding; this tree peer does not independently fetch all13 source bodies or recompute each SHA256."});
}
ok("filled source roles/run outcome and root-only acquisition exact",RS.source_commit===expectedParent&&RS.source_tree===pc.tree.sha&&RS.helper_parent===expectedParent&&RS.event_head===expectedParent&&RS.source_parent==="f17427ed6250b529999c92a4d1f3759df0da42cc"&&RS.source_role==="push_head"&&RS.source_event==="push"&&RS.run_id===47493625394&&RS.job_id===145591691133&&RS.run_attempt===1&&RS.run_conclusion==="success"&&RS.job_conclusion==="success"&&RS.artifact_id===15922023894&&RS.artifact_bytes===3817845&&RS.artifact_sha256==="fcc4c5cd8fa620afb3223962ba737061c4ee9adff05374a20564bb85d8739a4b");
ok("workflow does not broaden checkout or permissions on ready fill",I.ready_workflow.includes("ref: \${{ fromJSON(env.TERMINAL_SPEC_JSON).source_commit }}")&&I.ready_workflow.includes("retention-days: 90")&&I.ready_workflow.includes("cancel-in-progress: false"));
for(const[k,id]of Object.entries({producer:identities.producer,decoder:identities.decoder,ready_spec:identities.ready_spec}))ok("plan bound exact body "+k,same(P.bindings[k],id));
return JSON.stringify({schema:1,kind:"phase6_fbb_reader_independent_actual_complete_tree_proof",passed:true,checks_count:checks.length,checks,inputs:identities,candidate:{commit:cc.sha,tree:cc.tree.sha,ordered_parents:cc.parents.map(e=>e.sha)},parent:{commit:pc.sha,tree:pc.tree.sha,ordered_parents:pc.parents.map(e=>e.sha)},commit_api_responses:{parent:G.identity(I.parent_commit),candidate:G.identity(I.candidate_commit)},actual_complete_trees:{parent:b.summary,candidate:c.summary},plan:{complete_body_verified:true,single_fetch:true,retry:false,identity:identities.plan,every_base_and_candidate_leaf_and_directory_compared:true},counts:{parent_leaves:7510,candidate_leaves:7511,parent_directories_including_root:941,candidate_directories_including_root:941,preserved:7510,additions:1,replacements:0,deletions:0},sole_addition:{...addition,size_bytes:identities.ready_workflow.size_bytes,sha256:identities.ready_workflow.sha256},ready_fill:{standalone_exact_single_boolean_reversal:true,compact_workflow_exact_single_boolean_reversal:true,whole_spec_semantic_equality:true,standalone_and_compact_formatting_differ:true,whole_embedded_python:identities.producer,decoder_unchanged:identities.decoder},canonical_sources:canonical,scope:"Complete actual Git leaves/modes/types/SHAs, size metadata, every directory/root, ordered parents, exact ready-only fill and13 source bindings. No original log/ZIP request, ref, launch, parser/factory/native execution or acceptance assertion. Existing semantic source and decoder reviews remain separate; this gate verifies root's concrete composition."},null,2)+"\n";
}
