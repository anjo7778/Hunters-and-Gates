function verifyComposition(input){
 const H=new Function("return (\n"+input.hash_utility+"\n)")();
 let checks=0;function check(ok,label){checks++;if(!ok)throw Error(label);}
 function eq(a,b,label){check(a===b,label);}
 function same(a,b,label){eq(JSON.stringify(a),JSON.stringify(b),label);}
 const p=JSON.parse(input.plan),d=JSON.parse(input.declaration),bc=JSON.parse(input.base_commit),cc=JSON.parse(input.candidate_commit),bt=JSON.parse(input.base_tree),ct=JSON.parse(input.candidate_tree);
 eq(H.identity(input.plan).git_blob,"6d1962ade16589ae9809f76b9f4ef884eae49fdc","complete original plan body");
 eq(H.identity(input.plan).size_bytes,3296258,"complete plan bytes");
 eq(H.identity(input.declaration).git_blob,"c82a762dbfbb1f8e6bdbd9a3c2219702bb878d43","source declaration");
 eq(bc.sha,p.base_commit,"actual base commit");eq(cc.sha,p.candidate_commit,"actual candidate commit");
 eq(bc.tree.sha,p.base_tree,"actual base tree");eq(cc.tree.sha,p.candidate_tree,"actual candidate tree");
 same(bc.parents.map(x=>x.sha),p.base_ordered_parents,"base ordered parents");
 same(cc.parents.map(x=>x.sha),p.ordered_parents,"candidate ordered parents");
 same(p.ordered_parents,[p.base_commit],"sole parent");same(p.base_ordered_parents,["157af49f3f8073843c6bb5a89d70df3dc34ec2a5"],"base sole parent");
 function actual(tree,expectedRoot,expectedLeaves,expectedDirectories,label){
  eq(tree.truncated,false,label+" untruncated");eq(tree.sha,expectedRoot,label+" API root");
  const seen=new Set(),leaves=[],dirs={"":tree.sha};
  for(const row of tree.tree){check(!seen.has(row.path),label+" unique path");seen.add(row.path);
   check(/^[0-9a-f]{40}$/.test(row.sha),label+" full SHA");
   if(row.type==="tree"){eq(row.mode,"040000",label+" directory mode");dirs[row.path]=row.sha;}
   else{check(["100644","100755","120000","160000"].includes(row.mode),label+" valid leaf mode");
    check(row.type==="blob"||row.type==="commit",label+" valid leaf type");leaves.push(row);}
  }
  eq(leaves.length,expectedLeaves.length,label+" all leaves count");
  const want=new Map(expectedLeaves.map(x=>[x.path,x]));eq(want.size,expectedLeaves.length,label+" unique planned leaves");
  for(const row of leaves){const w=want.get(row.path);check(!!w,label+" planned exact path");
   for(const key of["mode","type","sha"])eq(row[key],w[key],label+" exact tuple "+key);}
  const rebuilt=H.treeInfo(leaves);eq(rebuilt.root,tree.sha,label+" recomputed whole root");
  eq(Object.keys(dirs).length,Object.keys(rebuilt.directories).length,label+" every actual directory");
  eq(Object.keys(dirs).length,Object.keys(expectedDirectories).length,label+" every planned directory");
  for(const[path,sha]of Object.entries(dirs)){eq(rebuilt.directories[path],sha,label+" rebuilt actual directory");eq(expectedDirectories[path],sha,label+" planned actual directory");}
  return {leaves,byPath:new Map(leaves.map(x=>[x.path,x])),directories:dirs};
 }
 const base=actual(bt,p.base_tree,p.base_leaves,p.base_directories,"base"),next=actual(ct,p.candidate_tree,p.expected_leaves,p.expected_directories,"candidate");
 const changes=new Map(p.changes.map(x=>[x.path,x]));eq(changes.size,12,"twelve declared changed paths");eq(d.changes.length,12,"source declaration twelve");
 let preserved=0,replacements=0,additions=0,deletions=0;
 for(const old of base.leaves){const fresh=next.byPath.get(old.path),change=changes.get(old.path);check(!!fresh,"no deleted path");
  if(!fresh){deletions++;continue;}
  if(change){eq(change.before_sha,old.sha,"replacement baseline");for(const key of["mode","type","sha"])eq(fresh[key],change[key],"replacement tuple");replacements++;}
  else{for(const key of["mode","type","sha"])eq(fresh[key],old[key],"preserved exact tuple");preserved++;}
 }
 for(const row of next.leaves)if(!base.byPath.has(row.path)){const change=changes.get(row.path);check(!!change,"every added path declared");eq(change.before_sha,null,"addition absence");for(const key of["mode","type","sha"])eq(row[key],change[key],"addition tuple");additions++;}
 for(const row of d.changes){const c=changes.get(row.path);check(!!c,"declaration path");for(const key of["mode","type","sha"])eq(row[key],c[key],"declared source tuple");eq(row.beforeSha,c.before_sha,"declared source before");}
 const counts={base_leaves:base.leaves.length,candidate_leaves:next.leaves.length,base_directories:Object.keys(base.directories).length,candidate_directories:Object.keys(next.directories).length,preserved,replacements,additions,deletions};
 same(counts,p.counts,"all declared totals");same(counts,{base_leaves:7534,candidate_leaves:7539,base_directories:941,candidate_directories:941,preserved:7527,replacements:7,additions:5,deletions:0},"required complete totals");
 const native=JSON.parse(input.native_map);eq(H.identity(input.native_map).git_blob,p.bindings.native_map,"frozen six native sources");
 for(const file of native.files){const c=changes.get(file.path);check(!!c,"native source present");eq(c.sha,file.git_blob,"native final source");eq(c.before_sha,file.before_git_blob,"native base");}
 const fixture=JSON.parse(input.fixture_derivation);eq(H.identity(input.fixture_derivation).git_blob,p.bindings.fixture_derivation,"frozen controller derivation");
 for(const file of fixture.files){const c=changes.get(file.path);check(!!c,"controller source present");eq(c.sha,file.candidate.git_blob,"controller final source");eq(c.before_sha,file.base?.git_blob??null,"controller base");}
 const build=JSON.parse(input.build_derivation).derivations[0];
 eq(changes.get("addon/build.gradle").sha,build.result.git_blob,"exact reviewed shared build");eq(changes.get("addon/build.gradle").before_sha,build.base.git_blob,"exact shared build baseline");
 const wrapper=JSON.parse(input.wrapper_peer);eq(H.identity(input.wrapper_peer).git_blob,p.bindings.wrapper_peer,"independent full-job wrapper peer");eq(wrapper.status,"CLEAR","wrapper clear");
 eq(changes.get(p.workflow_path).sha,wrapper.inputs.candidate.git_blob,"exact reviewed whole workflow");
 eq(H.identity(input.build_peer).git_blob,p.bindings.build_peer,"independent shared build peer");
 eq(H.identity(input.authority_scope).git_blob,p.bindings.authority_scope,"root explicit put/remove scope adjustment");
 const allWorkflows=base.leaves.filter(x=>x.path.startsWith(".github/workflows/"));
 eq(allWorkflows.length,20,"twenty preexisting workflow leaves");
 const canonical=allWorkflows.filter(x=>x.path!==".github/workflows/phase6-combined157af-journey-charter-observation.yml");
 eq(canonical.length,19,"nineteen canonical workflows");
 for(const row of allWorkflows)same(next.byPath.get(row.path),row,"complete existing workflow tuple");
 for(const row of base.leaves.filter(x=>x.path.startsWith("addon/src/main/")))same(next.byPath.get(row.path),row,"all production source tuple");
 return{schema:1,kind:"independent_root_composition_peer",result:"CLEAR",checks,plan:H.identity(input.plan),declaration:H.identity(input.declaration),
  base_commit:bc.sha,base_tree:bc.tree.sha,base_ordered_parents:bc.parents.map(x=>x.sha),candidate_commit:cc.sha,candidate_tree:cc.tree.sha,ordered_parents:cc.parents.map(x=>x.sha),counts,
  canonical_workflows:canonical,all_preexisting_workflows_preserved:true,all_actual_leaf_and_directory_roots_recomputed:true,changes:p.changes,
  input_identities:Object.entries(input).map(([key,raw])=>({key,...H.identity(raw)})),
  limitations:"Independent review of root's concrete Git composition, separate from this agent's source authorship. Source semantics remain independently peer-reviewed by Client; hosted compile/injection/native behavior and acceptance remain unproved. No ref, branch, launch, original log/ZIP/copy or native action."};
}