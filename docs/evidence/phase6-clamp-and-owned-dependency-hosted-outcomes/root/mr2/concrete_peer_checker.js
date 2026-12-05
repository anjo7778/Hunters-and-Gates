function checkModern529bConcreteTree(G,I){
"use strict";
const checks=[];function ok(label,pass,detail){checks.push({label,ok:!!pass,...(detail===undefined?{}:{detail})});if(!pass)throw Error(label);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));if(a===null||b===null||typeof a!=="object"||typeof b!=="object")return false;const ak=Object.keys(a).sort(),bk=Object.keys(b).sort();return ak.length===bk.length&&ak.every((k,i)=>k===bk[i]&&same(a[k],b[k]));}
const expected={plan:"62fd6992a4b8d7417260f40a8269839568ff7b21",ready_workflow:"eab2e32f88d2a575e98bd142d932c61e38eb802d",ready_spec:"93676a320ac6c84eb4b840358b5a8ec60a7bcaf1",pending_workflow:"974476edbad506bf5660adfd7ff35b74f14556bc",pending_spec:"77bc51a96da8a9ab3e2bc8940952653bd0578f70",producer:"57f18da563926eb7acc5fb3e2f556d0dfbc078b1",decoder:"e99e735bf318b61d19b876e76715b316e467e796"};
const ids={};for(const[k,sha]of Object.entries(expected)){ids[k]=G.identity(I[k]);ok("complete immutable body "+k,ids[k].git_blob===sha);}
ok("full plan exact bytes and SHA256",ids.plan.size_bytes===3285800&&ids.plan.sha256==="88e42b9f7830fa3b225eeb25658e94bca3c72f7bb46e74a9251bda560f31e873");
const p=JSON.parse(I.plan),pc=JSON.parse(I.parent_commit),cc=JSON.parse(I.candidate_commit);
ok("candidate actual commit/tree/sole ordered parent",cc.sha==="757477580e0cab7cd7aa7d35a85bb9526d4ea55a"&&cc.tree.sha==="f88c8981587ed4604b66087d232c6c2810534f0e"&&same(cc.parents.map(x=>x.sha),["529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc"]));
ok("parent actual commit/tree/sole ordered parent",pc.sha==="529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc"&&pc.tree.sha==="4056a1cca7e8ade5fcc6bb9b302c625c4da26484"&&same(pc.parents.map(x=>x.sha),["d21626fbcd48edea0596330955e480b6d56af0f5"]));
ok("plan ancestry and trees exact",p.base_commit===pc.sha&&p.base_tree===pc.tree.sha&&p.candidate_commit===cc.sha&&p.candidate_tree===cc.tree.sha&&same(p.ordered_parents,cc.parents.map(x=>x.sha))&&same(p.base_ordered_parents,pc.parents.map(x=>x.sha)));
const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const sorted=xs=>xs.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
function verifyTree(key,commit,expectedLeaves,expectedDirectories,count){
 const raw=I[key],a=JSON.parse(raw);ok(key+" full nontruncated API response",a.sha===commit.tree.sha&&a.truncated===false&&Array.isArray(a.tree));
 const paths=new Set();for(const e of a.tree){if(paths.has(e.path))throw Error(key+" duplicate path "+e.path);paths.add(e.path);if(!/^[0-9a-f]{40}$/.test(e.sha))throw Error(key+" invalid object hash");}
 const leaves=sorted(a.tree.filter(x=>x.type!=="tree"));ok(key+" exact leaf count",leaves.length===count);
 for(const e of leaves){if(!["blob","commit"].includes(e.type))throw Error(key+" unsupported leaf type");if((e.type==="commit")!==(e.mode==="160000"))throw Error(key+" type/mode mismatch");}
 ok(key+" every expected leaf path/mode/type/SHA tuple",same(leaves,sorted(expectedLeaves)),{compared:leaves.length});
 const recomputed=G.treeInfo(leaves),actualDirs={"":a.sha};for(const e of a.tree.filter(x=>x.type==="tree")){if(e.mode!=="040000")throw Error(key+" directory mode");actualDirs[e.path]=e.sha;}
 ok(key+" expected directory count including root",Object.keys(actualDirs).length===941);
 ok(key+" every actual directory/root independently reencoded",same(recomputed.directories,actualDirs)&&recomputed.root===a.sha,{compared:Object.keys(actualDirs).length});
 ok(key+" every plan directory/root matches actual",same(expectedDirectories,actualDirs),{compared:Object.keys(actualDirs).length});
 return {leaves,directories:actualDirs,summary:{api_response_identity:G.identity(raw),complete_entries:a.tree.length,leaves:leaves.length,directories_including_root:Object.keys(actualDirs).length,root:recomputed.root,tuple_vector_identity:G.identity(JSON.stringify(leaves)+"\n"),directory_vector_identity:G.identity(JSON.stringify(Object.entries(actualDirs).sort((a,b)=>a[0]<b[0]?-1:a[0]>b[0]?1:0))+"\n")}};
}
const b=verifyTree("parent_tree",pc,p.base_leaves,p.base_directories,7516),c=verifyTree("candidate_tree",cc,p.expected_leaves,p.expected_directories,7517);
const bm=new Map(b.leaves.map(x=>[x.path,x])),cm=new Map(c.leaves.map(x=>[x.path,x])),added=[],removed=[],replaced=[],preserved=[];
for(const e of b.leaves){const next=cm.get(e.path);if(!next)removed.push(e);else if(!same(e,next))replaced.push({before:e,after:next});else preserved.push(e.path);}
for(const e of c.leaves)if(!bm.has(e.path))added.push(e);
const addition={path:".github/workflows/phase6-modern-owned-dependency-originals.yml",mode:"100644",type:"blob",sha:expected.ready_workflow};
ok("all 7516 prior leaves preserved",preserved.length===7516&&replaced.length===0&&removed.length===0);
ok("sole one exact workflow addition",same(added,[addition]));
ok("plan exact sole change and counts",same(p.changes,[{path:addition.path,mode:addition.mode,type:addition.type,before_sha:null,sha:addition.sha}])&&same(p.counts,{base_leaves:7516,candidate_leaves:7517,base_directories:941,candidate_directories:941,preserved:7516,replacements:0,additions:1,deletions:0}));
ok("proposed branch and path",p.proposed_branch==="diagnostic/phase6-modern-owned-dependency-originals-20261205"&&p.workflow_path===addition.path);
const ps=JSON.parse(I.pending_spec),rs=JSON.parse(I.ready_spec);
ok("only top-level ready semantic change",ps.ready===false&&rs.ready===true&&same(rs,{...ps,ready:true}));
function oneChange(before,after,beforeToken,afterToken,label){ok(label+" unique before token",before.split(beforeToken).length===2);ok(label+" unique after token",after.split(afterToken).length===2);ok(label+" complete forward",before.replace(beforeToken,afterToken)===after);ok(label+" complete reverse",after.replace(afterToken,beforeToken)===before);return {index_utf16:before.indexOf(beforeToken),before:beforeToken,after:afterToken};}
const fill={spec:oneChange(I.pending_spec,I.ready_spec,'"ready": false','"ready": true',"standalone spec ready-only"),workflow:oneChange(I.pending_workflow,I.ready_workflow,'"ready":false','"ready":true',"compact workflow ready-only")};
function envSpec(w){const m=/^      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)$/m.exec(w);if(!m)throw Error("workflow env scalar missing");return JSON.parse(m[1]);}
ok("whole pending/ready workflow embedded specs semantically exact",same(envSpec(I.pending_workflow),ps)&&same(envSpec(I.ready_workflow),rs));
const scriptStart=I.ready_workflow.indexOf("          "+I.producer.split("\n")[0]),scriptEnd=I.ready_workflow.indexOf("      - name: Retain complete original ZIP",scriptStart);
ok("complete producer block uniquely bounded",scriptStart>0&&scriptEnd>scriptStart);
const embedded=I.ready_workflow.slice(scriptStart,scriptEnd).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n");
ok("whole executable producer exact",embedded===I.producer);
const pins=JSON.parse(I.decoder.match(/^const CANONICAL=(.*);$/m)[1]),fixed=JSON.parse(I.decoder.match(/^const FIXED_SPEC=(.*);$/m)[1]);
ok("unchanged decoder fixed spec matches pending source spec",same(fixed,ps));
ok("nineteen fixed source identities",Object.keys(pins).length===19);
const pinRows=[];for(const[path,pin]of Object.entries(pins)){const old=bm.get(path),next=cm.get(path);ok("fresh original/candidate source tuple "+path,old?.type==="blob"&&old.sha===pin.git_blob&&same(old,next));pinRows.push({path,...pin,mode:old.mode});}
ok("source event and helper ancestry fixed",rs.source_commit===pc.sha&&rs.source_tree===pc.tree.sha&&rs.event_head===pc.sha&&rs.helper_parent===pc.sha&&rs.base_commit===pc.parents[0].sha&&same(rs.source_parents,pc.parents.map(x=>x.sha))&&rs.source_event==="push"&&rs.source_checkout_role==="diagnostic_push_head");
ok("fixed original IDs/ZIP bounds",rs.run_id===47488706602&&rs.job_id===145576254814&&rs.run_attempt===1&&rs.job_conclusion==="failure"&&rs.artifact_id===15919424039&&rs.artifact_bytes===42612&&rs.artifact_sha256==="bc1dbdf950294b7b49f959c8e2e60f055744d7bb5f1a10e799e6461ed808e605");
ok("unavailable original full job log remains consumed",rs.original_full_job_log.state==="retrieval_failed"&&rs.original_full_job_log.git_blob===null&&rs.original_full_job_log.bytes===null&&rs.original_full_job_log.sha256===null&&rs.original_full_job_log.original_request_count===1&&rs.original_full_job_log.endpoint_consumed===true&&rs.original_full_job_log.retry_allowed===false&&rs.original_full_job_log.retrieval_receipt_blob==="7361635afe798fe49494c10153fe6ba89a3496c8");
return {schema:1,kind:"independent_complete_modern529b_original_reader_tree_and_ready_only_proof",passed:true,checks_count:checks.length,checks,inputs:ids,actual_commit_responses:{parent:G.identity(I.parent_commit),candidate:G.identity(I.candidate_commit)},parent:{commit:pc.sha,ordered_parents:pc.parents.map(x=>x.sha),...b.summary},candidate:{commit:cc.sha,ordered_parents:cc.parents.map(x=>x.sha),...c.summary},delta:{preserved:preserved.length,replacements:replaced.length,deletions:removed.length,additions:added},ready_only:fill,source_pins:pinRows,scope:"Complete fresh actual recursive Git APIs; every leaf tuple, directory and root reencoded and compared. Complete plan byte/hash verified. Existing producer/decoder source peers remain separate. No ref, original endpoint, parser execution, native run or acceptance."};
}