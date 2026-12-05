function verifyCoreCopyTree(G,I){
 const expected={"candidate":"2786674341941aba3e95801310f30eb64a465c82","tree":"edd87b3b6689c7cfeaa3cf975d52de8f9c9cbf3f","parent":"2f55bbd39bd1bc94c6801091b17ec2b9d2c8a619","parent_tree":"dbc761736a5849722f130fad26b00f6d31a50eb6","grandparent":"157af49f3f8073843c6bb5a89d70df3dc34ec2a5","path":".github/workflows/phase6-combined157af-core-absence-log.yml","workflow":"e2b20127706655780bc2475cda426bc130bd236e","spec":"1d315e13b1484916797e7644f71c411e352f4f2c","plan":"c04a02aa5ff2759acc0e8bf36cd35cd5ef5910ad"};
 let checked=0;const gates=[];function ok(v,name,record=false){checked++;if(!v)throw Error(name);if(record)gates.push(name);}
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const fingerprint={};for(const[k,v]of Object.entries(I))if(typeof v==="string")fingerprint[k]=G.identity(v);
 ok(fingerprint.plan.git_blob===expected.plan&&fingerprint.plan.size_bytes===3291920&&fingerprint.plan.sha256==="4f26b10ad7fe7369c0704bb3c61d42a17a4febebbd1dbf507336b71dc0af3993","complete immutable plan hash and bytes",true);
 const plan=JSON.parse(I.plan),pc=JSON.parse(I.parent_commit),cc=JSON.parse(I.candidate_commit),pt=JSON.parse(I.parent_tree),ct=JSON.parse(I.candidate_tree);
 ok(pc.sha===expected.parent&&pc.tree.sha===expected.parent_tree,"actual parent commit/tree",true);
 ok(cc.sha===expected.candidate&&cc.tree.sha===expected.tree,"actual candidate commit/tree",true);
 ok(eq(pc.parents.map(x=>x.sha),[expected.grandparent]),"actual parent ordered parents",true);
 ok(eq(cc.parents.map(x=>x.sha),[expected.parent]),"actual candidate sole ordered parent",true);
 ok(plan.base_commit===pc.sha&&plan.base_tree===pc.tree.sha&&plan.candidate_commit===cc.sha&&plan.candidate_tree===cc.tree.sha,"plan commit/tree roles",true);
 ok(eq(plan.base_ordered_parents,[expected.grandparent])&&eq(plan.ordered_parents,[expected.parent]),"plan ordered parents",true);
 const normalize=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
 const order=a=>a.slice().sort((x,y)=>x.path<y.path?-1:x.path>y.path?1:0);
 const tuples=(tree,n,root)=>{
  ok(tree.sha===root&&tree.truncated===false&&Array.isArray(tree.tree),n+" full untruncated actual API",true);
  const paths=new Set();
  for(const r of tree.tree){ok(typeof r.path==="string"&&!paths.has(r.path),n+" unique path "+r.path);paths.add(r.path);ok(/^[0-9a-f]{40}$/.test(r.sha),n+" SHA "+r.path);ok(["blob","tree","commit"].includes(r.type),n+" type "+r.path);if(r.type==="tree")ok(r.mode==="040000",n+" directory mode "+r.path);}
  return order(tree.tree.filter(x=>x.type!=="tree").map(normalize));
 };
 const a=tuples(pt,"parent",expected.parent_tree),b=tuples(ct,"candidate",expected.tree);
 ok(a.length===7533&&b.length===7534,"exact actual leaf counts",true);
 const av=order(plan.base_leaves.map(normalize)),bv=order(plan.expected_leaves.map(normalize));
 ok(av.length===a.length&&bv.length===b.length,"complete plan leaf counts",true);
 for(let n=0;n<a.length;n++)ok(eq(a[n],av[n]),"every parent tuple "+a[n].path);
 for(let n=0;n<b.length;n++)ok(eq(b[n],bv[n]),"every candidate tuple "+b[n].path);
 gates.push("All 7,533 parent and 7,534 candidate mode/type/path/SHA tuples equal the complete plan");
 const ma=new Map(a.map(e=>[e.path,e])),mb=new Map(b.map(e=>[e.path,e]));
 let preserved=0;const removed=[],replaced=[],added=[];
 for(const e of a){const v=mb.get(e.path);if(!v)removed.push(e);else if(!eq(e,v))replaced.push({before:e,after:v});else preserved++;}
 for(const e of b)if(!ma.has(e.path))added.push(e);
 ok(preserved===7533&&removed.length===0&&replaced.length===0,"every old source/workflow/evidence leaf preserved exactly",true);
 ok(eq(added,[{path:expected.path,mode:"100644",type:"blob",sha:expected.workflow}]),"sole exact diagnostic workflow addition",true);
 const tiA=G.treeInfo(a),tiB=G.treeInfo(b);
 for(const [name,actual,calc,planned,root] of [["parent",pt,tiA,plan.base_directories,expected.parent_tree],["candidate",ct,tiB,plan.expected_directories,expected.tree]]){
  ok(calc.root===root,name+" independently reencoded Git root",true);
  const dirs={"":root};for(const e of actual.tree.filter(x=>x.type==="tree"))dirs[e.path]=e.sha;
  ok(Object.keys(dirs).length===941&&Object.keys(calc.directories).length===941&&Object.keys(planned).length===941,name+" all 941 directories including root",true);
  for(const path of Object.keys(dirs)){ok(calc.directories[path]===dirs[path],name+" actual directory reencoding "+path);ok(planned[path]===dirs[path],name+" plan directory equality "+path);}
 }
 ok(eq(plan.counts,{base_leaves:7533,candidate_leaves:7534,base_directories:941,candidate_directories:941,preserved:7533,replacements:0,additions:1,deletions:0}),"plan exact counts",true);
 ok(fingerprint.ready_workflow.git_blob===expected.workflow&&fingerprint.ready_workflow.size_bytes===41959,"full ready workflow identity",true);
 ok(fingerprint.pending_workflow.git_blob==="5b26813d44e15a363b6bd12f35808a08c275f4af","reviewed pending workflow identity",true);
 ok((I.pending_workflow.match(/"ready":false/g)||[]).length===1,"one pending compact readiness scalar",true);
 ok(I.pending_workflow.replace('"ready":false','"ready":true')===I.ready_workflow&&I.ready_workflow.replace('"ready":true','"ready":false')===I.pending_workflow,"whole workflow readiness flip forward/reverse exact",true);
 ok(fingerprint.ready_spec.git_blob===expected.spec&&fingerprint.pending_spec.git_blob==="4e8471cadf88150fde418ec11aa9b41d48929ddf","whole ready/pending standalone spec identities",true);
 ok((I.pending_spec.match(/"ready": false/g)||[]).length===1,"one pending pretty readiness scalar",true);
 ok(I.pending_spec.replace('"ready": false','"ready": true')===I.ready_spec&&I.ready_spec.replace('"ready": true','"ready": false')===I.pending_spec,"whole standalone spec readiness flip forward/reverse exact",true);
 const rs=JSON.parse(I.ready_spec),ps=JSON.parse(I.pending_spec);
 ok(rs.ready===true&&ps.ready===false&&eq({...rs,ready:false},ps),"only semantic property is ready",true);
 const em=I.ready_workflow.match(/      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/);
 ok(!!em&&eq(JSON.parse(em[1]),rs),"whole embedded compact and pretty standalone specs semantically identical",true);
 ok(fingerprint.producer.git_blob==="2da14360a3f6dc6f89012c7b0d191f36b692754c"&&fingerprint.decoder.git_blob==="e72a639de82282d5cb7a5df418905aa8010754f1","reviewed producer/decoder unchanged",true);
 ok(I.producer.endsWith("\n"),"producer exact terminal LF");
 const embedded=I.producer.slice(0,-1).split("\n").map(s=>"          "+s).join("\n")+"\n";
 ok(I.ready_workflow.includes(embedded)&&I.ready_workflow.indexOf(embedded)===I.ready_workflow.lastIndexOf(embedded),"complete Python producer exact single embedding",true);
 const sourceRows=JSON.parse(I.source_rows);
 ok(sourceRows.length===9,"exact nine canonical custody input paths",true);
 for(const row of sourceRows){const raw=I["source:"+row.git_blob];ok(typeof raw==="string","source body present "+row.path);ok(eq(G.identity(raw),{size_bytes:row.size_bytes,sha256:row.sha256,git_blob:row.git_blob}),"source whole identity "+row.path);ok(ma.get(row.path)?.sha===row.git_blob&&mb.get(row.path)?.sha===row.git_blob&&ma.get(row.path)?.mode==="100644"&&mb.get(row.path)?.type==="blob","source exact actual parent/candidate leaf "+row.path);}
 ok(rs.helper_parent===expected.parent&&rs.event_head===expected.parent&&rs.source_commit===expected.parent,"outer custody source and sole helper parent exact",true);
 ok(rs.source_tree===expected.parent_tree&&rs.run_terminal_required===true&&rs.run_conclusion==="success"&&rs.job_conclusion==="success"&&rs.job_id===145630525250&&rs.run_id===47506073178&&rs.run_attempt===1,"successful original custody run/job fixed",true);
 ok(rs.artifact_id===15927006543&&rs.artifact_bytes===3564668&&rs.artifact_sha256==="a3d980ac8f815450d3c4ddd63495cb8ae9bb1147a25437c0576bc32dadf3f80e"&&rs.forbidden_original_artifact_id===15925202216,"new retained-copy versus permanently spent original",true);
 const original=rs.first_inspection_spec;
 ok(original.source_commit==="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f"&&original.event_head===expected.grandparent&&eq(original.source_parents,["86bfb6838065cc5703cf5fb989d1bc70b76e7c15",expected.grandparent]),"inner original PR merge and head ordered roles",true);
 ok(original.original_full_job_log.endpoint_consumed===true&&original.original_full_job_log.retry_allowed===false&&original.original_full_job_log.git_blob===null,"spent unavailable native Actions log remains unavailable",true);
 ok(rs.retained_member_name==="gametest-without-society/logs/latest.log"&&rs.retained_member_identity.bytes===9740984&&rs.retained_member_identity.git_blob==="ef2d89628bf3bb9ee319a8cea94f1f79bbea7fd9","fixed exact retained file-log identity",true);
 return {schema:1,kind:"independent_core157af_retained_log_concrete_actual_tree_and_ready_only_proof",checks_passed:checked,gates,input_fingerprints:fingerprint,complete_plan_read_and_hash_verified:true,actual_API_scope:"Fresh complete recursive tree responses and fresh immutable commit metadata; no branch/ref/original endpoints.",counts:{base_leaves:a.length,candidate_leaves:b.length,preserved,replacements:replaced.length,additions:added.length,deletions:removed.length,base_directories:941,candidate_directories:941},actual_normalized_vectors:{parent:G.identity(JSON.stringify(a)+"\n"),candidate:G.identity(JSON.stringify(b)+"\n")},reencoded:{parent:tiA.root,candidate:tiB.root},addition:added[0],source_pins:sourceRows.map(x=>({path:x.path,git_blob:x.git_blob})),source_and_decoder_semantic_peers:["420b737f49d3420e810ea125bf37823c8fbe9b44","67805dce5735393227ec425a11de7238b11f6725"],limitations:["This is an independent concrete composition/ready-only review, not a native or acquisition result.","One direct saved ready-workflow blob read did not produce an accepted full body. No retry was made. The complete ready body was instead derived by the single reviewed literal readiness flip, hashed to the exact candidate leaf SHA, and compared in full both ways.","Standalone spec is pretty JSON and workflow scalar compact JSON; equality is semantic, not whitespace byte equality. Each complete original body reverses exactly.","Raw API response fingerprints are observed text identities; normalized actual leaf/directory vectors equal the complete durable plan, which supports lossless reconstruction of all compared tuples.","Root retains fresh original metadata, budget allocation, ref creation, launch and original acquisition."],ref_actions:0,original_requests:0,native_execution:false};
}
