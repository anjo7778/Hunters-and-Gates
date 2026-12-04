(function verifyEvidenceCheckpoint(H, plan, candidateCommit, candidateTree, parentCommit, parentTree) {
  const expected = {
    candidate: "4ff5aa6272bdf494510c57d86bb2926c21dec2ae",
    candidateTree: "710d61dbbeb20c528ca52c972c36dc8ef2992466",
    parent: "40269b0bc495097153ccbdf3a19a5235267fd663",
    parentTree: "63d44ccb5fb0a0823747740b01db22f2dca70232",
    baseLeaves: 7376, additions: 102, finalLeaves: 7478
  };
  function must(value, message) { if (!value) throw Error(message); }
  const tuple = x => JSON.stringify([x.path,x.mode,x.type,x.sha]);
  function inventory(entries, label) {
    const result = new Map();
    for (const x of entries) {
      must(x && typeof x.path==="string" && !result.has(x.path), label+" duplicate/invalid path");
      result.set(x.path,x);
    }
    return result;
  }
  must(candidateCommit.sha===expected.candidate && candidateCommit.tree.sha===expected.candidateTree, "candidate identity");
  must(parentCommit.sha===expected.parent && parentCommit.tree.sha===expected.parentTree, "parent identity");
  must(candidateCommit.parents.length===1 && candidateCommit.parents[0].sha===expected.parent, "ordered sole parent");
  must(plan.parent===expected.parent && plan.base_tree===expected.parentTree &&
       plan.candidate_commit===expected.candidate && plan.expected_tree===expected.candidateTree, "plan identities");
  must(candidateTree.sha===expected.candidateTree && parentTree.sha===expected.parentTree, "tree API identities");
  must(candidateTree.truncated===false && parentTree.truncated===false, "incomplete recursive tree");
  const cAll=inventory(candidateTree.tree,"candidate"), bAll=inventory(parentTree.tree,"base");
  const c=candidateTree.tree.filter(x=>x.type!=="tree"), b=parentTree.tree.filter(x=>x.type!=="tree");
  const cm=inventory(c,"candidate leaves"), bm=inventory(b,"base leaves");
  const em=inventory(plan.expected_leaves,"expected leaves"), am=inventory(plan.elements,"addition elements");
  must(c.length===expected.finalLeaves && b.length===expected.baseLeaves &&
       em.size===expected.finalLeaves && am.size===expected.additions, "leaf counts");
  must(plan.preserved===expected.baseLeaves && plan.adds===expected.additions &&
       plan.identical_duplicates.length===0, "plan counts");
  for (const [path,x] of bm) must(cm.has(path) && tuple(cm.get(path))===tuple(x),"changed or removed base: "+path);
  const additions=c.filter(x=>!bm.has(x.path));
  must(additions.length===expected.additions,"actual addition count");
  for (const x of additions) {
    must(x.path.startsWith("docs/evidence/phase6-") && x.type==="blob" && x.mode==="100644","non-doc addition: "+x.path);
    must(am.has(x.path) && tuple(am.get(x.path))===tuple(x),"undeclared addition: "+x.path);
  }
  for (const [path,x] of am) must(!bm.has(path) && cm.has(path) && tuple(cm.get(path))===tuple(x),"invalid declared addition: "+path);
  for (const [path,x] of em) must(cm.has(path) && tuple(cm.get(path))===tuple(x),"expected tuple mismatch: "+path);
  function encode(leaves, all, expectedSha) {
    const calculated=H.treeInfo(leaves);
    must(calculated.root===expectedSha,"Git root mismatch");
    let directoryRows=0;
    for (const x of all.values()) if(x.type==="tree") {
      directoryRows++;
      must(x.mode==="040000" && calculated.directories[x.path]===x.sha,"directory hash mismatch: "+x.path);
    }
    must(Object.keys(calculated.directories).length===directoryRows+1,"extra/missing calculated directories");
    return {root:calculated.root,directories_including_root:directoryRows+1};
  }
  const baseEncoding=encode(b,bAll,expected.parentTree), candidateEncoding=encode(c,cAll,expected.candidateTree);
  const planEncoding=H.treeInfo(plan.expected_leaves);
  must(planEncoding.root===expected.candidateTree,"expected-leaf Git root mismatch");
  const workflows=b.filter(x=>x.path.startsWith(".github/workflows/"));
  const production=b.filter(x=>x.path.startsWith("addon/src/main/"));
  return {result:"PASS",candidate:expected.candidate,parent:expected.parent,
    parent_tree:baseEncoding,candidate_tree:candidateEncoding,expected_leaves_reencoded_root:planEncoding.root,
    preserved_leaves:b.length,added_leaves:additions.length,total_leaves:c.length,
    removed_or_replaced_leaves:0,all_actual_and_expected_tuples_equal:true,
    all_prior_workflow_leaves_unchanged:workflows.length,all_prior_addon_main_leaves_unchanged:production.length,
    additions_only_docs_evidence:true,additions_bytes:additions.reduce((sum,x)=>sum+(x.size||0),0)};
})
