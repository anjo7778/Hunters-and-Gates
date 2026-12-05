function checkModernConcrete(input,H){
 const checks=[];let leafTupleChecks=0,directoryChecks=0;
 function ok(v,name){checks.push({name,pass:!!v});if(!v)throw Error(name);}
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const P=JSON.parse(input.plan_raw),base=input.base,candidate=input.candidate,merge=input.merge;
 ok(eq(H.identity(input.plan_raw),{size_bytes:3291404,sha256:"89e4e5149d57a6a309e73d22e3bd5345b57d23ffaf51c8e89658037801cbb51a",git_blob:"c46609eff5f457150ba06a214a212219401dee68"}),"complete original plan body/hash");
 ok(P.base_commit==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5"&&P.base_tree==="ca4794a21569a009b603cb62645822dd3f20840b","planned exact base");
 ok(P.candidate_commit==="8ca363e3909e987d0d7e70c0f703fa570c597792"&&P.candidate_tree==="539a6baac5b2741e1cd797aff92e45b96bd4bb5d","planned exact candidate");
 ok(base.sha===P.base_commit&&base.tree.sha===P.base_tree&&eq(base.parents.map(x=>x.sha),["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"actual base commit/tree/sole ordered parent");
 ok(candidate.sha===P.candidate_commit&&candidate.tree.sha===P.candidate_tree&&eq(candidate.parents.map(x=>x.sha),[P.base_commit]),"actual candidate commit/tree/sole ordered parent");
 ok(eq(P.ordered_parents,candidate.parents.map(x=>x.sha))&&eq(P.base_ordered_parents,base.parents.map(x=>x.sha)),"plan matches actual ordered parents");
 ok(merge.sha==="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f"&&merge.tree.sha===base.tree.sha&&eq(merge.parents.map(x=>x.sha),["86bfb6838065cc5703cf5fb989d1bc70b76e7c15",base.sha]),"actual executed PR merge/head tree and ordered base/head parents");
 const normalize=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha}),sort=xs=>xs.map(normalize).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0),tupleIds={};
 function verify(which,api,expected,expectedDirs,root,expectedCount){
  ok(api.sha===root&&api.truncated===false&&Array.isArray(api.tree),which+" complete actual recursive API response");
  const leaves=api.tree.filter(x=>x.type!=="tree"),actual=sort(leaves),planned=sort(expected);
  ok(actual.length===expectedCount&&planned.length===expectedCount&&new Set(actual.map(x=>x.path)).size===expectedCount&&new Set(planned.map(x=>x.path)).size===expectedCount,which+" exact leaf count and unique paths");
  for(let i=0;i<actual.length;i++){if(!eq(actual[i],planned[i]))throw Error(which+" actual tuple differs at "+i);leafTupleChecks++;}
  ok(true,which+" every actual leaf path/mode/type/SHA matches full plan");
  const info=H.treeInfo(actual),actualDirs=Object.fromEntries(api.tree.filter(x=>x.type==="tree").map(x=>{if(x.mode!=="040000"&&x.mode!=="40000")throw Error("directory mode "+x.path);return[x.path,x.sha];}));actualDirs[""]=root;
  const names=Object.keys(info.directories).sort();
  ok(info.root===root&&names.length===941&&Object.keys(expectedDirs).length===941&&Object.keys(actualDirs).length===941,which+" every-directory count and recomputed root");
  for(const name of names){if(info.directories[name]!==actualDirs[name]||info.directories[name]!==expectedDirs[name])throw Error(which+" directory differs "+name);directoryChecks++;}
  ok(true,which+" all941 directories incl root independently reencoded and matched actual API/plan");
  tupleIds[which]={leaves:H.identity(JSON.stringify(actual)+"\n"),directories:H.identity(JSON.stringify(names.map(path=>({path,sha:info.directories[path]})))+"\n"),reencoded_root:info.root,leaf_count:actual.length,directory_count:names.length};
  return new Map(actual.map(x=>[x.path,x]));
 }
 const old=verify("base",input.base_tree,P.base_leaves,P.base_directories,P.base_tree,7532);
 const next=verify("candidate",input.candidate_tree,P.expected_leaves,P.expected_directories,P.candidate_tree,7533);
 const changed=[],removed=[],added=[];let preserved=0;
 for(const[path,tuple]of old){if(!next.has(path))removed.push(tuple);else if(!eq(tuple,next.get(path)))changed.push({before:tuple,after:next.get(path)});else preserved++;}
 for(const[path,tuple]of next)if(!old.has(path))added.push(tuple);
 const workflowPath=".github/workflows/phase6-combined157af-modern-originals.yml",workflowSha="05e1b1ad86a47bbf56d42d4b855af7d8f28e6574";
 ok(preserved===7532&&changed.length===0&&removed.length===0&&added.length===1,"exact7532 preserved/zero replaced/deleted/one addition");
 ok(eq(added,[{path:workflowPath,mode:"100644",type:"blob",sha:workflowSha}]),"sole addition is exact reviewed ready workflow");
 ok(eq(P.changes,[{path:workflowPath,mode:"100644",type:"blob",before_sha:null,sha:workflowSha}]),"exact full-plan change declaration");
 ok(P.proposed_branch==="diagnostic/phase6-combined157af-modern-originals-20261205"&&P.workflow_path===workflowPath,"fixed isolated branch/path");
 const identity=H.identity(input.ready_workflow);ok(identity.git_blob===workflowSha&&identity.size_bytes===38748,"complete actual ready workflow body");
 const entry=input.candidate_tree.tree.find(x=>x.path===workflowPath);ok(entry.size===38748,"actual added workflow size");
 ok(H.blob(input.pending_workflow)==="0a067a64fe43cbd8cdb081b7949d9750eaf35b5e"&&H.blob(input.pending_spec)==="3d1368777c1374e1c5fe7e5137f99a532622acb1","exact frozen pending artifacts");
 ok(H.blob(input.ready_spec)==="a186391393c0701d04f14ad01532b3fb9f31b75a","exact root ready spec");
 const rs=JSON.parse(input.ready_spec),ps=JSON.parse(input.pending_spec);
 ok(rs.ready===true&&ps.ready===false&&eq({...rs,ready:false},ps),"only ready spec scalar differs");
 ok(input.ready_spec.replace('"ready": true','"ready": false')===input.pending_spec&&input.ready_spec.split('"ready": true').length===2,"complete exact spec unfill");
 const readyCompact=JSON.stringify(rs),pendingCompact=JSON.stringify(ps);
 ok(input.ready_workflow.replace(readyCompact,pendingCompact)===input.pending_workflow&&input.ready_workflow.split(readyCompact).length===2,"complete exact workflow unfill; producer and all other bytes unchanged");
 ok(input.ready_workflow.includes("        "+readyCompact+"\n"),"standalone ready spec equals exact embedded spec");
 ok(rs.helper_parent===base.sha&&rs.event_head===base.sha&&rs.source_commit===merge.sha&&rs.source_tree===base.tree.sha,"concrete helper parent retains actual source roles");
 ok(rs.job_id===145615714937&&rs.artifact_id===15925531482&&rs.run_id===47501304718,"unchanged original job/run/artifact bindings");
 let sourcePins=0;for(const[path,sha]of Object.entries(input.canonical_pins)){ok(old.get(path)?.sha===sha&&next.get(path)?.sha===sha,"original source pin preserved "+path);sourcePins++;}
 ok(sourcePins===18,"all18 canonical source pins retained");
 return{schema:1,kind:"independent_current_modern_reader_concrete_tree_and_ready_fill_peer",checks_passed:checks.length,checks,leaf_tuple_checks:leafTupleChecks,directory_hash_checks:directoryChecks,complete_plan_identity:H.identity(input.plan_raw),actual:{base:{commit:base.sha,tree:base.tree.sha,ordered_parents:base.parents.map(x=>x.sha)},candidate:{commit:candidate.sha,tree:candidate.tree.sha,ordered_parents:candidate.parents.map(x=>x.sha)},executed_merge:{commit:merge.sha,tree:merge.tree.sha,ordered_parents:merge.parents.map(x=>x.sha)}},normalized_actual_tuple_and_directory_identities:tupleIds,changes:{preserved,replacements:0,deletions:0,additions:added},ready_only_fill_verified:true,canonical_pins:sourcePins,original_requests:0,ref_actions:0,native_execution:false,scope:"Independent verification of root-composed actual commit/tree and ready-only fill; source authoring and independent source peers remain separately bound. This is not artifact allocation or native qualification."};
}
