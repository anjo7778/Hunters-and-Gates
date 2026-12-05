(function verifyEd600OriginalReaderTree(H,I){
"use strict";
const checks=[];function ok(label,v){if(!v)throw Error(label);checks.push(label);}
const {P,B,C,BC,CC}=I,tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const sorted=a=>a.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0),eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const identity=(raw,e)=>{const a=H.identity(raw);return a.git_blob===e.git_blob&&a.sha256===e.sha256&&a.size_bytes===e.size_bytes;};
const expectedPlan={size_bytes:3285681,sha256:"ab09f7b475b82d826d99e5e6429ccdd8cb6aa3af72839932b28214ada5cc90d1",git_blob:"c25a53f41358eb67f5c275aac3368a6afb229ec1"};
ok("one full authenticated plan body",eq(I.planIdentity,expectedPlan));
ok("exact actual candidate commit",CC.data.sha==="4c960e1c92387357b9cbff57024a5d415d3ae9f4"&&P.candidate_commit===CC.data.sha);
ok("exact actual candidate root",CC.data.tree.sha==="67f9552f67be33bfe3e96abc1f8fafceb49bd7da"&&P.candidate_tree===CC.data.tree.sha);
ok("exact actual ED600 parent",BC.data.sha==="ed600a3db3aa4094b83d755060bef2c96b2bcdf4"&&P.base_commit===BC.data.sha);
ok("exact actual ED600 root",BC.data.tree.sha==="c81d0623d471cf68404e5cababeb5fb76612e10e"&&P.base_tree===BC.data.tree.sha);
ok("ordered sole helper parent",eq(CC.data.parents.map(x=>x.sha),[BC.data.sha])&&eq(P.ordered_parents,[BC.data.sha]));
ok("ordered sole ED600 parent",eq(BC.data.parents.map(x=>x.sha),["286959d27d47b25adcb912190cd5af2ab163de9c"])&&eq(P.base_ordered_parents,BC.data.parents.map(x=>x.sha)));
ok("actual base recursive response complete",B.truncated===false&&B.sha===P.base_tree);
ok("actual candidate recursive response complete",C.truncated===false&&C.sha===P.candidate_tree);
const bm=new Map(),cm=new Map();
for(const [label,t,map]of [["base",B,bm],["candidate",C,cm]]){
 for(const row of t.leaves){
  if(map.has(row.path))throw Error("duplicate "+label+" "+row.path);
  if(!row.path||row.path.startsWith("/")||row.path.includes("//")||row.path.split("/").some(x=>!x||x==="."||x===".."))throw Error("unsafe path");
  if(!["100644","100755"].includes(row.mode)||row.type!=="blob"||!/^[a-f0-9]{40}$/.test(row.sha))throw Error("unsupported leaf");
  map.set(row.path,tuple(row));
 }
 ok("all supported unique leaf tuples "+label,map.size===t.leaves.length);
}
ok("actual base leaf tuples match complete plan",eq(sorted(B.leaves),sorted(P.base_leaves)));
const workflowPath=".github/workflows/phase6-journey-vehicle-ticking-originals.yml";
const change={path:workflowPath,mode:"100644",type:"blob",sha:"34ee79282c55ed54c87e11ef2937bf7ea977d5a7"};
ok("one exact planned workflow addition",P.changes.length===1&&P.changes[0].before_sha===null&&eq(tuple(P.changes[0]),change));
ok("added workflow absent from base",!bm.has(workflowPath));
ok("ready workflow body identity exact",H.blob(I.readyWorkflow)===change.sha&&H.identity(I.readyWorkflow).size_bytes===37977);
const expected=new Map(bm);expected.set(workflowPath,change);const E=[...expected.values()];
ok("all actual candidate leaves equal independent composition",eq(sorted(C.leaves),sorted(E)));
ok("all complete plan candidate leaves equal independent composition",eq(sorted(P.expected_leaves),sorted(E)));
let preserved=0;const replacements=[],additions=[],deletions=[];
for(const [path,before]of bm){const after=cm.get(path);if(!after)deletions.push(path);else if(eq(before,after))preserved++;else replacements.push({path,before,after});}
for(const [path,row]of cm)if(!bm.has(path))additions.push(row);
ok("7517 original leaves all preserved",bm.size===7517&&cm.size===7518&&preserved===7517&&replacements.length===0&&deletions.length===0&&additions.length===1&&eq(additions[0],change));
ok("plan counts exact",eq(P.counts,{base_leaves:7517,candidate_leaves:7518,base_directories:941,candidate_directories:941,preserved:7517,replacements:0,additions:1,deletions:0}));
function reencode(rows){
 const root={nodes:new Map()},dirs={};
 for(const row of rows){let n=root;const p=row.path.split("/");for(let i=0;i<p.length-1;i++){let next=n.nodes.get(p[i]);if(!next){next={nodes:new Map()};n.nodes.set(p[i],next);}if(!next.nodes)throw Error("directory/leaf collision");n=next;}const name=p[p.length-1];if(n.nodes.has(name))throw Error("duplicate insertion");n.nodes.set(name,{leaf:row});}
 function encode(n,path){
  const entries=[];for(const [name,c]of n.nodes){const directory=!!c.nodes,sha=directory?encode(c,path?path+"/"+name:name):c.leaf.sha;entries.push({name,sha,mode:directory?"40000":c.leaf.mode,key:H.utf8(name+(directory?"/":""))});}
  entries.sort((a,b)=>{const n=Math.min(a.key.length,b.key.length);for(let i=0;i<n;i++)if(a.key[i]!==b.key[i])return a.key[i]-b.key[i];return a.key.length-b.key.length;});
  const bytes=[];for(const e of entries){bytes.push(...H.utf8(e.mode+" "+e.name+"\0"));for(let i=0;i<40;i+=2)bytes.push(parseInt(e.sha.slice(i,i+2),16));}
  const sha=H.object("tree",bytes);dirs[path]=sha;return sha;
 }
 return{root:encode(root,""),directories:dirs};
}
const oldTree=reencode(B.leaves),newTree=reencode(E);
for(const [label,rebuild,actual,planned,root]of [["base",oldTree.directories,B.directories,P.base_directories,P.base_tree],["candidate",newTree.directories,C.directories,P.expected_directories,P.candidate_tree]]){
 const names=Object.keys(rebuild).sort();ok("all directory paths exact "+label,eq(names,Object.keys(actual).sort())&&eq(names,Object.keys(planned).sort()));
 let n=0;for(const p of names){if(rebuild[p]!==actual[p]||rebuild[p]!==planned[p])throw Error("directory hash "+label+" "+p);n++;}
 ok("all941 directories independently reencoded "+label,n===941);
 ok("full root hash exact "+label,rebuild[""]===root);
}
const protectedAreas={};
for(const prefix of ["addon/src/main/","addon/src/clientTest/","addon/src/gameTest/","addon/src/nativeTestSupport/",".github/workflows/","tools/","docs/"]){let n=0;for(const [p,row]of bm)if(p.startsWith(prefix)){if(!eq(row,cm.get(p)))throw Error("protected "+p);n++;}protectedAreas[prefix]=n;ok("all original tuples preserved "+prefix,n>0);}
ok("pending workflow exact",H.blob(I.pendingWorkflow)==="ac07306dc94be5060717cc6e26f805c809f8e998");
ok("pending and ready spec exact",H.blob(I.pendingSpec)==="15649d229b66ad2bf8e66f6e0d412489633b39f7"&&H.blob(I.readySpec)==="0ec7fb9c24d29359e094501ff1e95213e59da89c");
const pending=JSON.parse(I.pendingSpec),ready=JSON.parse(I.readySpec);
ok("only spec ready Boolean differs",pending.ready===false&&ready.ready===true&&eq({...pending,ready:true},ready));
ok("complete spec raw false-to-true single span",I.pendingSpec.split('"ready": false').length===2&&I.pendingSpec.replace('"ready": false','"ready": true')===I.readySpec&&I.readySpec.replace('"ready": true','"ready": false')===I.pendingSpec);
ok("complete workflow raw false-to-true single span",I.pendingWorkflow.split('"ready":false').length===2&&I.pendingWorkflow.replace('"ready":false','"ready":true')===I.readyWorkflow&&I.readyWorkflow.replace('"ready":true','"ready":false')===I.pendingWorkflow);
const embeddedSpec=x=>JSON.parse(/TERMINAL_SPEC_JSON: >-\n        (.+)\n/.exec(x)[1]);
ok("both external specs equal whole workflow embedding",eq(embeddedSpec(I.pendingWorkflow),pending)&&eq(embeddedSpec(I.readyWorkflow),ready));
const step="      - name: Preserve complete original report, retained watchdog and whole observer section\n";
function embeddedProducer(w){const a=w.indexOf(step),marker="        run: |\n",start=w.indexOf(marker,a)+marker.length,end=w.indexOf("      - name: Retain complete original journey ZIP",start);if(a<0||start<=a||end<=start)throw Error("embedding bounds");return w.slice(start,end).split("\n").map(l=>l.startsWith("          ")?l.slice(10):l).join("\n");}
ok("frozen full producer identity",H.blob(I.producer)==="485469de463d32850503f3a17e6bd266317984d3"&&identity(I.producer,P.bindings.producer));
ok("unchanged full producer in pending and ready workflow",embeddedProducer(I.pendingWorkflow)===I.producer&&embeddedProducer(I.readyWorkflow)===I.producer);
ok("frozen decoder identity",H.blob(I.decoder)==="ea0a08d92d107a94302e3d1e6055b6cd97defea4"&&identity(I.decoder,P.bindings.decoder));
const fixed=JSON.parse(/^const FIXED_SPEC=(.*);$/m.exec(I.decoder)[1]),canonical=JSON.parse(/^const CANONICAL=(.*);$/m.exec(I.decoder)[1]);
ok("decoder fixed pending spec exact and ready match",eq(fixed,pending)&&eq({...fixed,ready:true},ready));
ok("ready source and role bind actual parent",ready.source_commit===BC.data.sha&&ready.event_head===BC.data.sha&&ready.source_tree===BC.data.tree.sha&&ready.source_parent===BC.data.parents[0].sha&&ready.helper_parent===BC.data.sha&&ready.source_role==="push_head"&&ready.source_event==="push");
ok("ready original exact terminal/artifact binding",ready.run_id===47490471534&&ready.job_id===145581813559&&ready.artifact_id===15923260384&&ready.artifact_bytes===14840247&&ready.artifact_sha256==="c0291037d66fa3a0b0bba00ed24207a20567baf5591a830a7c2f151114a8a411"&&ready.run_conclusion==="failure"&&ready.job_conclusion==="failure");
ok("exact proposed branch and workflow",P.proposed_branch===ready.helper_branch&&ready.helper_branch==="diagnostic/phase6-journey-vehicle-ticking-originals-20261205"&&P.workflow_path===workflowPath&&I.readyWorkflow.includes("branches: ['"+ready.helper_branch+"']"));
ok("all21 fixed canonical source pins",Object.keys(canonical).length===21);
let sourceBytes=0;const sourceFacts=[];
for(const [p,id]of Object.entries(canonical)){
 const b=bm.get(p),c=cm.get(p),raw=I.sources[p],identity=H.identity(raw);
 ok("actual parent/candidate source leaf "+p,!!b&&eq(b,c)&&b.sha===id.git_blob&&b.mode==="100644"&&b.type==="blob");
 ok("complete source bytes "+p,identity.git_blob===id.git_blob&&identity.size_bytes===id.bytes&&identity.sha256===id.sha256);
 ok("actual source API size "+p,B.leaves.find(x=>x.path===p)?.size===id.bytes&&C.leaves.find(x=>x.path===p)?.size===id.bytes);
 sourceBytes+=identity.size_bytes;sourceFacts.push({path:p,...id});
}
ok("all current source bytes total",sourceBytes===515280);
ok("ready spec and fill proof plan identities",identity(I.readySpec,P.bindings.ready_spec)&&identity(I.fillProof,P.bindings.ready_fill)&&H.blob(I.fillProof)==="76e4954c2d8d2438313b1601fbd74a6fb952ac3d");
const fill=JSON.parse(I.fillProof);
for(const [key,raw]of Object.entries({pending_spec:I.pendingSpec,ready_spec:I.readySpec,pending_workflow:I.pendingWorkflow,ready_workflow:I.readyWorkflow,producer:I.producer,decoder:I.decoder}))ok("complete ready fill binding "+key,identity(raw,fill[key]));
ok("independent source peers retained",P.bindings.producer_peer.git_blob==="1de68ac49392ac43f2bc403a115e6122a3855a74"&&P.bindings.decoder_peer.git_blob==="bb63c822ac3221bba15031ed2318d0fc3122ad62");
ok("final pending source contract exact",H.blob(I.contract)==="32ef9777ef27de4582cbec297e41a803bf3f9082"&&identity(I.contract,P.bindings.pending_contract)&&JSON.parse(I.contract).ready===false);
ok("no original/ref/runtime claim",P.ref_actions===0&&P.original_requests===0&&P.native_acceptance===false&&fill.ref_actions===0&&fill.original_requests===0&&fill.native_acceptance===false);
return{schema:1,kind:"independent_ed600_original_reader_complete_tree_proof",passed:true,checks_passed:checks.length,checks,candidate:CC.data.sha,candidate_tree:newTree.root,ordered_parents:CC.data.parents.map(x=>x.sha),base:BC.data.sha,base_tree:oldTree.root,base_ordered_parents:BC.data.parents.map(x=>x.sha),full_plan:I.planIdentity,full_plan_fetch_count:1,full_plan_body_independently_rehashed:true,counts:{base_leaves:bm.size,candidate_leaves:cm.size,base_directories:Object.keys(oldTree.directories).length,candidate_directories:Object.keys(newTree.directories).length,preserved,replacements:replacements.length,additions:additions.length,deletions:deletions.length},exact_additions:additions,protected_areas:protectedAreas,ready_workflow:H.identity(I.readyWorkflow),ready_spec:H.identity(I.readySpec),pending_workflow:H.identity(I.pendingWorkflow),pending_spec:H.identity(I.pendingSpec),producer:H.identity(I.producer),decoder:H.identity(I.decoder),fill_proof:H.identity(I.fillProof),pending_contract:H.identity(I.contract),canonical_source_count:21,canonical_source_bytes:sourceBytes,canonical_sources:sourceFacts,fresh_api_json_identities:{base_commit:BC.raw_json_identity,candidate_commit:CC.raw_json_identity,base_tree:B.raw_json_identity,candidate_tree:C.raw_json_identity},scope:"Fresh complete actual recursive APIs, complete authenticated plan, exact independent one-addition composition, UTF-8 Git-order/tree reencoding of every directory, ordered-parent identities, exact ready-only raw reversals and all21 source pins. API JSON hashes identify observed response text, not separately uploaded API blobs.",limitations:"No source behavior, Python/JVM/Mixin/native execution, reader-factory/transport parsing, original endpoint, ref or launch action. Root owns later budget and hosted metadata/log binding."};
})
