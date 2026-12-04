(function verifyAltarCandidate(G, plan, baselineCommit, candidateCommit, baselineTree, candidateTree, manifest, pendingWrapper, filledWrapper, canonical50) {
  const need=(condition,message)=>{if(!condition)throw Error(message)};
  const same=(a,b,message)=>need(JSON.stringify(a)===JSON.stringify(b),message);
  const leaf=(x)=>[x.path,x.mode,x.type,x.sha];
  const tupleMap=(rows)=>{const m=new Map();for(const r of rows){need(Array.isArray(r)&&r.length===4&&!m.has(r[0]),"invalid/duplicate tuple");m.set(r[0],r);}return m;};
  const compareMaps=(a,b,label)=>{need(a.size===b.size,label+" size");for(const [p,row]of a)same(row,b.get(p),label+" "+p);};
  const verifyTree=(api,expected,expectedDirectories,sha,label)=>{
    need(api.sha===sha&&api.truncated===false&&Array.isArray(api.tree),label+" complete API");
    const leaves=api.tree.filter(x=>x.type!=="tree"), tuples=leaves.map(leaf);
    compareMaps(tupleMap(tuples),tupleMap(expected),label+" exact leaves");
    const actualDirs={"":sha};for(const e of api.tree.filter(x=>x.type==="tree")){need(e.mode==="040000"&&!Object.prototype.hasOwnProperty.call(actualDirs,e.path),label+" directory");actualDirs[e.path]=e.sha;}
    const built=G.treeInfo(leaves);
    need(built.root===sha,label+" root reconstruction");
    need(Object.keys(built.directories).length===Object.keys(actualDirs).length&&Object.keys(actualDirs).length===Object.keys(expectedDirectories).length,label+" directory count");
    for(const[p,h]of Object.entries(built.directories))need(h===actualDirs[p]&&h===expectedDirectories[p],label+" directory "+p);
    return {map:tupleMap(tuples),count:leaves.length,directories:Object.keys(actualDirs).length,root:built.root};
  };
  need(plan.candidate.commit==="69f28eadadcbcaa1a00efe3118b73f1858f7c572"&&plan.candidate.tree==="cf1b36a1319b57f14a556840b6c6991f10ab94c9","candidate plan");
  need(baselineCommit.sha===plan.baseline.commit&&baselineCommit.tree.sha===plan.baseline.tree,"baseline commit binding");
  need(candidateCommit.sha===plan.candidate.commit&&candidateCommit.tree.sha===plan.candidate.tree,"candidate commit binding");
  same(candidateCommit.parents.map(p=>p.sha),[plan.baseline.commit],"ordered sole parent");
  need(manifest.base_head===plan.baseline.commit&&manifest.base_tree===plan.baseline.tree,"source manifest base");
  const b=verifyTree(baselineTree,plan.baseline.leaves,plan.baseline.directories,plan.baseline.tree,"baseline");
  const c=verifyTree(candidateTree,plan.expected.leaves,plan.expected.directories,plan.candidate.tree,"candidate");
  need(b.count===7500&&c.count===7505&&b.directories===941&&c.directories===941,"full counts");
  const changes=new Map(plan.changes.map(e=>[e.path,leaf(e)]));need(changes.size===7,"seven planned deltas");
  for(const s of manifest.source){
    same(c.map.get(s.path),[s.path,"100644","blob",s.git_blob],"candidate source "+s.path);
    same(changes.get(s.path),c.map.get(s.path),"planned source "+s.path);
    if(s.base_git_blob)same(b.map.get(s.path),[s.path,"100644","blob",s.base_git_blob],"source baseline "+s.path);
    else need(!b.map.has(s.path),"new source absent "+s.path);
  }
  const workflowPath=".github/workflows/phase6-linux-altar-observation.yml",workflowSha="31628d4c0fbbe5d0fc76a8316b11ed2be4c16e67";
  need(plan.candidate.path===workflowPath&&!b.map.has(workflowPath),"new exact workflow path");
  same(changes.get(workflowPath),[workflowPath,"100644","blob",workflowSha],"planned wrapper");
  need(G.blob(filledWrapper)===workflowSha&&G.blob(pendingWrapper)==="ecf5a49eec83deaff965457ae6e9c39c73cf8788","wrapper blob identities");
  const projected=new Map(b.map);for(const [p,v]of changes)projected.set(p,v);compareMaps(projected,c.map,"entire delta projection");
  const added=[],replaced=[],removed=[];let preserved=0;
  for(const[p,row]of b.map){const after=c.map.get(p);if(!after)removed.push(row);else if(JSON.stringify(row)===JSON.stringify(after))preserved++;else replaced.push({before:row,after});}
  for(const[p,row]of c.map)if(!b.map.has(p))added.push(row);
  need(preserved===7498&&replaced.length===2&&added.length===5&&removed.length===0,"delta counts");
  const production=[...b.map.values()].filter(r=>r[0].startsWith("addon/src/main/"));
  const workflows=[...b.map.values()].filter(r=>r[0].startsWith(".github/workflows/"));
  need(production.length===2653&&workflows.length===19,"protected inventories");
  for(const r of [...production,...workflows])same(c.map.get(r[0]),r,"protected "+r[0]);
  need(Object.keys(canonical50).length===50,"frozen canonical inventory");
  for(const[p,v]of Object.entries(canonical50)){
    const h=typeof v==="string"?v:v.git_blob??v.sha;
    need(typeof h==="string"&&b.map.get(p)?.[3]===h&&c.map.get(p)?.[3]===h,"canonical identity "+p);
  }
  const specPattern=/SPEC = json.loads\(r'''([^\n]*)'''\)/g;
  const oldMatches=[...pendingWrapper.matchAll(specPattern)],newMatches=[...filledWrapper.matchAll(specPattern)];
  need(oldMatches.length===1&&newMatches.length===1,"unique literal spec");
  const oldSpec=JSON.parse(oldMatches[0][1]),spec=JSON.parse(newMatches[0][1]);
  same(oldSpec,{ready:false,reviewed_observer_sources:null},"pending spec");
  const sources={};for(const s of manifest.source)sources[s.path]={git_blob:s.git_blob,bytes:s.size_bytes,sha256:s.sha256};
  same(spec,{ready:true,reviewed_observer_sources:sources},"filled exact source map");
  need(filledWrapper.replace(newMatches[0][1],oldMatches[0][1])===pendingWrapper,"only spec literal changed");
  const canonicalMatch=filledWrapper.match(/CANONICAL = json.loads\(r'''([^\n]*)'''\)/);
  need(canonicalMatch,"canonical source binding");const wrapperCanonical=JSON.parse(canonicalMatch[1]);
  for(const[p,v]of Object.entries(wrapperCanonical))need(b.map.get(p)?.[3]===v.git_blob&&c.map.get(p)?.[3]===v.git_blob,"wrapper canonical "+p);
  need(filledWrapper.includes("branches: ['diagnostic/phase6-linux-altar-observation-20261204']")&&filledWrapper.includes("github.ref == 'refs/heads/diagnostic/phase6-linux-altar-observation-20261204'"),"branch only");
  need((filledWrapper.match(/JAVA_TOOL_OPTIONS: '-Dhuntersgates\.npcAltarPlacementObservations=true'/g)||[]).length===1,"dedicated property");
  const journey="addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java";
  need(b.map.get(journey)?.[3]==="11acf67e99fc799ce3a67b1ddc10859eefd2dac5","accepted journey baseline");same(c.map.get(journey),b.map.get(journey),"journey unchanged");
  return {
    base:{commit:baselineCommit.sha,tree:b.root,leaves:b.count,directories:b.directories},
    candidate:{commit:candidateCommit.sha,tree:c.root,ordered_parents:candidateCommit.parents.map(p=>p.sha),leaves:c.count,directories:c.directories},
    full_plan_leaf_tuple_equality:true,all_directory_hashes_reencoded:true,
    delta:{preserved,added,replaced,removed},
    protected:{production_leaves:production.length,canonical_workflows:workflows.length,canonical_verifier_import_asset_workflow_entries:Object.keys(canonical50).length,all_unchanged:true},
    source_map:spec.reviewed_observer_sources,
    filled_wrapper:{path:workflowPath,git_blob:workflowSha,exact_spec_reversal:true,pending_ready:false,filled_ready:true,other_bytes_unchanged:true,canonical_source_count:Object.keys(wrapperCanonical).length},
    journey:{path:journey,git_blob:c.map.get(journey)[3],unchanged:true},
    scope:"Complete fresh immutable API tree/commit and literal source-binding checks. No YAML/Python/JVM/native execution, original logs/archives, launch or ref mutation."
  };
})