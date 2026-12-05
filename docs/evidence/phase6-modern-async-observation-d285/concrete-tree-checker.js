function verifyConcreteModernTree(plan,actualBase,actualCandidate,commits,sourceMap,H){
 let checks=0;
 function assert(ok,label){checks++;if(!ok)throw Error(label);}
 function tuple(e){return [e.path,e.mode,e.type,e.sha].join("\0");}
 function leavesEqual(actual,expected,label){
   assert(actual.length===expected.length,label+" length");
   const map=new Map(actual.map(e=>[e.path,tuple(e)]));assert(map.size===actual.length,label+" no duplicates");
   for(const e of expected)assert(map.get(e.path)===tuple(e),label+" tuple "+e.path);
 }
 function dirsEqual(actual,expected,label){
   assert(Object.keys(actual).length===Object.keys(expected).length,label+" count");
   for(const[path,sha]of Object.entries(expected))assert(actual[path]===sha,label+" directory "+path);
 }
 assert(plan.base_commit==="d285f20293a1d60d08a8604749ab5467f4c59d6c","fixed source parent");
 assert(plan.candidate_commit==="d21626fbcd48edea0596330955e480b6d56af0f5","fixed candidate");
 assert(commits.base.sha===plan.base_commit&&commits.candidate.sha===plan.candidate_commit,"actual commit identities");
 assert(commits.base.tree===plan.base_tree&&commits.candidate.tree===plan.candidate_tree,"actual commit tree fields");
 assert(JSON.stringify(commits.base.ordered_parents)===JSON.stringify(["86bfb6838065cc5703cf5fb989d1bc70b76e7c15","0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"actual D285 ordered merge parents");
 assert(JSON.stringify(commits.candidate.ordered_parents)===JSON.stringify([plan.base_commit]),"actual sole D285 candidate parent");
 assert(JSON.stringify(plan.base_ordered_parents)===JSON.stringify(commits.base.ordered_parents),"plan original ordered parents");
 assert(JSON.stringify(plan.ordered_parents)===JSON.stringify(commits.candidate.ordered_parents),"plan candidate ordered parent");
 assert(actualBase.api_truncated===false&&actualCandidate.api_truncated===false,"both recursive API trees complete");
 assert(actualBase.sha===plan.base_tree&&actualCandidate.sha===plan.candidate_tree,"actual recursive tree identities");
 leavesEqual(actualBase.leaves,plan.base_leaves,"base");
 leavesEqual(actualCandidate.leaves,plan.expected_leaves,"candidate");
 assert(actualBase.leaves.length===7504&&actualCandidate.leaves.length===7514,"complete leaf counts");
 const baseReencoded=H.treeInfo(actualBase.leaves),candidateReencoded=H.treeInfo(actualCandidate.leaves);
 assert(baseReencoded.root===plan.base_tree,"base root independently reencoded");
 assert(candidateReencoded.root===plan.candidate_tree,"candidate root independently reencoded");
 dirsEqual(baseReencoded.directories,actualBase.directories,"base all API directories");
 dirsEqual(candidateReencoded.directories,actualCandidate.directories,"candidate all API directories");
 dirsEqual(baseReencoded.directories,plan.base_directories,"base all plan directories");
 dirsEqual(candidateReencoded.directories,plan.expected_directories,"candidate all plan directories");
 assert(Object.keys(baseReencoded.directories).length===941&&Object.keys(candidateReencoded.directories).length===941,"941 directories including root each");
 const bm=new Map(actualBase.leaves.map(e=>[e.path,e])),cm=new Map(actualCandidate.leaves.map(e=>[e.path,e]));
 const additions=[],replacements=[],removals=[],preserved=[];
 for(const e of actualBase.leaves){const n=cm.get(e.path);if(!n)removals.push(e);else if(tuple(e)!==tuple(n))replacements.push(n);else preserved.push(e);}
 for(const e of actualCandidate.leaves)if(!bm.has(e.path))additions.push(e);
 assert(preserved.length===7501&&replacements.length===3&&additions.length===10&&removals.length===0,"exact preservation/change counts");
 const expected=[...sourceMap.elements,{path:".github/workflows/phase6-native-async-readiness-observation.yml",mode:"100644",type:"blob",sha:"b4ebbb4fcbd658996ecc7475de16a2426f205538"}];
 leavesEqual([...replacements,...additions],expected,"only reviewed changes");
 leavesEqual(plan.changes,expected,"plan exact reviewed changes");
 for(const e of [...replacements,...additions])assert(e.path.startsWith("addon/src/gameTest/")||e.path===".github/workflows/phase6-native-async-readiness-observation.yml","test-only source/one wrapper "+e.path);
 assert(cm.get("addon/src/gameTest/java/com/huntersandgates/test/NativeAsyncReadinessObservation.java").sha==="59d7a30842d3322d06ce0ea763815a80081d99d2","final five-counter helper");
 assert(plan.source_manifest.git_blob==="d3f6f44f6472a65b88c654c888c4f574d7062c2f"&&plan.source_map.git_blob==="c78c3614329be73f4fa80ae041dd217a09ea0ae2","final source bindings");
 const categories={production_main:0,original_workflows:0,client_test:0,evidence:0};
 for(const e of actualBase.leaves){let k=null;if(e.path.startsWith("addon/src/main/"))k="production_main";else if(e.path.startsWith(".github/workflows/"))k="original_workflows";else if(e.path.startsWith("addon/src/clientTest/"))k="client_test";else if(e.path.startsWith("docs/evidence/"))k="evidence";if(k){assert(tuple(cm.get(e.path))===tuple(e),"protected "+e.path);categories[k]++;}}
 return {schema:1,kind:"independent_complete_concrete_modern_tree_proof",pass:true,checks,commits,base:{leaves:actualBase.leaves.length,directories:Object.keys(baseReencoded.directories).length,root:baseReencoded.root,tuples:H.identity(JSON.stringify(actualBase.leaves)),directory_hashes:H.identity(JSON.stringify(baseReencoded.directories))},candidate:{leaves:actualCandidate.leaves.length,directories:Object.keys(candidateReencoded.directories).length,root:candidateReencoded.root,tuples:H.identity(JSON.stringify(actualCandidate.leaves)),directory_hashes:H.identity(JSON.stringify(candidateReencoded.directories))},preserved_leaves:preserved.length,additions,replacements,removals,protected_categories:categories,full_api_and_plan_leaf_tuple_comparison:true,all_directory_hashes_and_root_reencoded:true,ordered_parent_check:true,source_identity_only:true,runtime_acceptance:false};
}
