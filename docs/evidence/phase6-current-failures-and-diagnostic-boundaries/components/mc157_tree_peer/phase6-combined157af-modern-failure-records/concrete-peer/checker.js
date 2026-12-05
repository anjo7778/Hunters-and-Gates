function checkModernRetainedConcrete(input,H){
 const checks=[];let leafTupleChecks=0,directoryChecks=0;
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 function ok(value,name){checks.push({name,pass:!!value});if(!value)throw Error(name);}
 const P=JSON.parse(input.plan_raw),base=input.base,candidate=input.candidate;
 ok(eq(H.identity(input.plan_raw),{size_bytes:3291945,sha256:"e111b2d0c56577de1306d52862e6a993594f98a139ff72e741d64186def8b386",git_blob:"27501e5c763cdac92ddce74bd0483d5a453a071c"}),"complete full plan bytes/SHA256/Git identity");
 ok(P.base_commit==="8ca363e3909e987d0d7e70c0f703fa570c597792"&&P.base_tree==="539a6baac5b2741e1cd797aff92e45b96bd4bb5d","exact planned custody parent/tree");
 ok(P.candidate_commit==="252e76b7c04b2842fcf3bb3fc4406b6e1d64a7f4"&&P.candidate_tree==="345cd54dc1b6d2b6da151543451f6affc5b37e26","exact planned candidate/tree");
 ok(base.sha===P.base_commit&&base.tree.sha===P.base_tree&&eq(base.parents.map(x=>x.sha),["157af49f3f8073843c6bb5a89d70df3dc34ec2a5"]),"fresh actual custody parent commit/tree/sole ordered parent");
 ok(candidate.sha===P.candidate_commit&&candidate.tree.sha===P.candidate_tree&&eq(candidate.parents.map(x=>x.sha),[P.base_commit]),"fresh actual candidate commit/tree/sole ordered parent");
 ok(eq(P.base_ordered_parents,base.parents.map(x=>x.sha))&&eq(P.ordered_parents,candidate.parents.map(x=>x.sha)),"full plan ordered parents equal fresh actual commits");
 const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
 const sorted=xs=>xs.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
 const identities={};
 function verify(which,api,planned,plannedDirs,root,count){
  ok(api.sha===root&&api.truncated===false&&Array.isArray(api.tree),which+" complete untruncated actual recursive tree");
  const actual=sorted(api.tree.filter(x=>x.type!=="tree")),expected=sorted(planned);
  ok(actual.length===count&&expected.length===count&&new Set(actual.map(x=>x.path)).size===count&&new Set(expected.map(x=>x.path)).size===count,which+" exact unique leaf counts");
  for(let i=0;i<actual.length;i++){if(!eq(actual[i],expected[i]))throw Error(which+" leaf path/mode/type/SHA "+i);leafTupleChecks++;}
  ok(true,which+" every complete actual leaf tuple equals full plan");
  const recoded=H.treeInfo(actual);
  const apiDirs={};for(const d of api.tree.filter(x=>x.type==="tree")){if(d.mode!=="040000"&&d.mode!=="40000")throw Error(which+" directory mode");if(Object.hasOwn(apiDirs,d.path))throw Error(which+" duplicate directory");apiDirs[d.path]=d.sha;}apiDirs[""]=root;
  const paths=Object.keys(recoded.directories).sort();
  ok(recoded.root===root&&paths.length===941&&Object.keys(apiDirs).length===941&&Object.keys(plannedDirs).length===941,which+" all directory counts and reconstructed root");
  for(const path of paths){if(recoded.directories[path]!==apiDirs[path]||recoded.directories[path]!==plannedDirs[path])throw Error(which+" directory "+path);directoryChecks++;}
  ok(true,which+" every directory including root independently reencoded and equal actual API/full plan");
  identities[which]={leaf_count:count,directory_count:941,reencoded_root:recoded.root,normalized_leaves:H.identity(JSON.stringify(actual)+"\n"),normalized_directories:H.identity(JSON.stringify(paths.map(path=>({path,sha:recoded.directories[path]})))+"\n"),identity_scope:"Normalized complete actual tuple identities are computed audit identities, not separate uploaded-body claims."};
  return new Map(actual.map(x=>[x.path,x]));
 }
 const prior=verify("parent",input.base_tree,P.base_leaves,P.base_directories,P.base_tree,7533);
 const next=verify("candidate",input.candidate_tree,P.expected_leaves,P.expected_directories,P.candidate_tree,7534);
 const changes=[],removed=[],added=[];let preserved=0;
 for(const[path,row]of prior){if(!next.has(path))removed.push(row);else if(!eq(row,next.get(path)))changes.push({before:row,after:next.get(path)});else preserved++;}
 for(const[path,row]of next)if(!prior.has(path))added.push(row);
 const path=".github/workflows/phase6-combined157af-modern-failure-records.yml",sha="3f4aad163b5f6270eb09fb2fb736e0774c05457e";
 ok(preserved===7533&&changes.length===0&&removed.length===0&&added.length===1,"all7533 parent leaves preserved/no replacements or deletions");
 ok(eq(added,[{path,mode:"100644",type:"blob",sha}]),"exact one100644 ready workflow addition");
 ok(eq(P.changes,[{path,mode:"100644",type:"blob",before_sha:null,sha}]),"complete change declaration matches actual tree difference");
 ok(eq(P.counts,{base_leaves:7533,candidate_leaves:7534,base_directories:941,candidate_directories:941,preserved:7533,replacements:0,additions:1,deletions:0}),"complete exact planned counts");
 ok(P.proposed_branch==="diagnostic/phase6-combined157af-modern-failure-records-20261205"&&P.workflow_path===path,"fixed proposed branch and workflow path");
 ok(H.blob(input.ready_workflow)===sha&&H.identity(input.ready_workflow).size_bytes===46428&&input.candidate_tree.tree.find(x=>x.path===path).size===46428,"actual new workflow body and API size");
 ok(H.blob(input.pending_workflow)==="b2ef6345e01257a51de067f428eefdcc40af0373"&&H.blob(input.pending_spec)==="74670af55906888a273e8a23e9fbdab0494b6533","exact independently peer-reviewed pending workflow/spec");
 ok(H.blob(input.ready_spec)==="cc72fd9e956746ce9b0e0988eece17b305187848","exact ready specification");
 const ready=JSON.parse(input.ready_spec),pending=JSON.parse(input.pending_spec);
 ok(ready.ready===true&&pending.ready===false&&eq({...ready,ready:false},pending),"only top-level ready scalar changes; all nested first-spec fields exact");
 const marker='\n  "ready": true,\n',unmarker='\n  "ready": false,\n';
 ok(input.ready_spec.split(marker).length===2&&input.ready_spec.replace(marker,unmarker)===input.pending_spec,"complete spec byte reversal at unique top-level ready marker");
 const compact=JSON.stringify(ready),before=JSON.stringify(pending);
 ok(input.ready_workflow.split(compact).length===2&&input.ready_workflow.replace(compact,before)===input.pending_workflow,"complete embedded-workflow ready-only byte reversal");
 ok(input.ready_workflow.includes("        "+compact+"\n"),"ready standalone spec and exact workflow spec embedding agree");
 ok(ready.helper_parent===base.sha&&ready.source_commit===base.sha&&ready.event_head===base.sha&&ready.source_tree===base.tree.sha&&eq(ready.source_parents,base.parents.map(x=>x.sha)),"actual new helper parent versus successful custody source roles");
 ok(ready.base_commit==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5"&&ready.source_event==="push"&&ready.run_id===47506750258&&ready.job_id===145632653573&&ready.artifact_id===15926916846,"fixed successful prior custody source/run/job/copy");
 ok(ready.forbidden_original_artifact_id===15925531482&&ready.first_inspection_spec.artifact_id===15925531482&&ready.first_inspection_spec.job_id===145615714937&&ready.first_inspection_spec.source_commit==="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f"&&ready.first_inspection_spec.event_head===ready.base_commit,"nested failed native source and forbidden original remain distinct");
 ok(ready.first_inspection_spec.ready===true&&eq(ready.first_inspection_spec,pending.first_inspection_spec),"already-ready historical first-inspection spec untouched");
 let pins=0;for(const[p,s]of Object.entries(input.canonical_pins)){ok(prior.get(p)?.sha===s&&next.get(p)?.sha===s,"fixed canonical source preserved "+p);pins++;}
 ok(pins===11,"all11 fixed canonical sources remain exact");
 const F=JSON.parse(input.root_fill);
 ok(H.blob(input.root_fill)==="8a4fbb39655e648ee1cef730477bafd65c88709b"&&eq(F.before_spec,H.identity(input.pending_spec))&&eq(F.after_spec,H.identity(input.ready_spec))&&eq(F.before_workflow,H.identity(input.pending_workflow))&&eq(F.after_workflow,H.identity(input.ready_workflow)),"root ready-only receipt independently matches full actual bytes");
 ok(F.producer_unchanged==="7620305206c3cdf1b41968371682b06d4da72b66"&&F.decoder_unchanged==="721e3143d776b6713fa7e2d28f64a6043204b542"&&eq(F.changed_properties,["ready"])&&F.changed_scalar_count_per_body===1,"root fill retains exact frozen producer/decoder and one ready scalar");
 ok(P.bindings.reviewed_pending_contract==="398ed9b4ed4acbd4afb506ed868f62880e307762"&&P.bindings.producer_peer==="135dc724ef6caa3ba859f7abb88eb0ae0084d74a"&&P.bindings.decoder_peer==="f039f3db5ac3916d482b453f0bd4f4d6004426ad"&&P.bindings.ready_fill===H.blob(input.root_fill),"full plan binds actual final content peers/contract/fill");
 return {schema:1,kind:"independent_modern_retained_failure_reader_concrete_tree_ready_peer",checks_passed:checks.length,checks,actual_leaf_tuple_checks:leafTupleChecks,actual_directory_hash_checks:directoryChecks,complete_plan:H.identity(input.plan_raw),actual:{parent:{commit:base.sha,tree:base.tree.sha,ordered_parents:base.parents.map(x=>x.sha)},candidate:{commit:candidate.sha,tree:candidate.tree.sha,ordered_parents:candidate.parents.map(x=>x.sha)}},complete_normalized_actual_identities:identities,changes:{preserved,replacements:0,deletions:0,additions:added},ready_fill:{root_receipt:H.blob(input.root_fill),ready_workflow:H.identity(input.ready_workflow),ready_spec:H.identity(input.ready_spec),only_top_level_ready_changed:true,complete_workflow_and_spec_roundtrip:true,nested_first_spec_unchanged:true},canonical_source_pins:pins,source_authoring_scope:"The author of the already independently peer-reviewed reader source independently verifies root's concrete complete tree composition here; this is not a new independent review of its own source semantics.",original_or_copy_requests:0,ref_actions:0,native_execution:false,allocation_granted:false,native_acceptance:false};
}
