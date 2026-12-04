(function checkWindowsRetention(input,H) {
  const need=(v,m)=>{if(!v)throw Error(m);};
  const tuple=({path,mode,type,sha})=>({path,mode,type,sha});
  const sort=x=>x.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
  const eq=(a,b)=>JSON.stringify(sort(a))===JSON.stringify(sort(b));
  const p=input.plan,b=input.baseTree,c=input.candidateTree;
  need(!b.truncated&&!c.truncated,"complete recursive APIs");
  const bl=b.tree.filter(x=>x.type!=="tree").map(tuple),cl=c.tree.filter(x=>x.type!=="tree").map(tuple);
  need(eq(cl,p.expected_leaves),"all actual leaf tuples equal plan");
  const bi=H.treeInfo(bl),ci=H.treeInfo(cl);
  need(bi.root===b.sha&&ci.root===c.sha&&ci.root===p.expected_tree,"Git roots");
  const dirs=(api,reconstructed)=>{
    const actual={...Object.fromEntries(api.tree.filter(x=>x.type==="tree").map(x=>[x.path,x.sha])),"":api.sha};
    need(JSON.stringify(Object.entries(actual).sort())===JSON.stringify(Object.entries(reconstructed.directories).sort()),"all directory objects");
    return Object.keys(actual).length;
  };
  const bd=dirs(b,bi),cd=dirs(c,ci);
  need(JSON.stringify(Object.entries(ci.directories).sort())===JSON.stringify(Object.entries(p.expected_directories).sort()),"all planned directories");
  const bm=new Map(bl.map(x=>[x.path,x])),cm=new Map(cl.map(x=>[x.path,x]));
  const changed=cl.filter(x=>JSON.stringify(x)!==JSON.stringify(bm.get(x.path)));
  const deleted=bl.filter(x=>!cm.has(x.path));
  need(deleted.length===0&&eq(changed,p.elements),"exact delta");
  const sourceChanges=changed.filter(x=>!x.path.startsWith(".github/workflows/"));
  need(eq(sourceChanges,input.sourceMap)&&sourceChanges.length===5,"exact final five-source map");
  const prod=bl.filter(x=>x.path.startsWith("addon/src/main/"));
  const wf=bl.filter(x=>x.path.startsWith(".github/workflows/"));
  for(const x of [...prod,...wf])need(JSON.stringify(x)===JSON.stringify(cm.get(x.path)),"protected "+x.path);
  const canonicalMatch=input.canonicalScript.match(/^CANONICAL = json\.loads\(r'''([\s\S]*?)'''\)/m);
  need(!!canonicalMatch,"canonical literal");
  const canonical=JSON.parse(canonicalMatch[1]);
  need(Object.keys(canonical).length===50,"canonical50 count");
  const fifty=Object.entries(canonical).map(([path,sha])=>{
    need(bm.get(path)?.sha===sha&&cm.get(path)?.sha===sha,"canonical50 "+path);
    return tuple(cm.get(path));
  });
  const journey=bl.filter(x=>x.path.endsWith("/RenderedModernTransitJourneys.java"));
  need(journey.length===1&&journey[0].sha==="11acf67e99fc799ce3a67b1ddc10859eefd2dac5"&&JSON.stringify(journey[0])===JSON.stringify(cm.get(journey[0].path)),"journey preserved");
  const commit=input.candidateCommit,bc=input.baseCommit;
  need(commit.sha===p.candidate_commit&&commit.tree.sha===p.expected_tree&&JSON.stringify(commit.parents.map(x=>x.sha))===JSON.stringify(p.ordered_parents),"candidate parent and tree");
  need(commit.parents.length===1&&commit.parents[0].sha===p.base_commit&&bc.sha===p.base_commit&&bc.tree.sha===p.base_tree&&b.sha===p.base_tree,"sole base binding");
  const regex=/^          SPEC = json\.loads\(r'''([^\n]*?)'''\)$/m;
  const os=input.template.match(regex),ns=input.workflow.match(regex);
  need(!!os&&!!ns&&input.workflow.replace(ns[0],os[0])===input.template,"only SPEC changed");
  const old=JSON.parse(os[1]),now=JSON.parse(ns[1]);
  need(old.ready===false&&old.reviewed_correction_sources===null&&Object.keys(old).length===2&&now.ready===true&&Object.keys(now).length===2,"filled ready fields");
  const correction=JSON.parse(input.workflow.match(/^          CORRECTION = json\.loads\(r'''([^\n]*?)'''\)$/m)[1]);
  need(JSON.stringify(correction)===JSON.stringify(now.reviewed_correction_sources)&&Object.keys(correction).length===5,"exact correction literal");
  for(const f of input.sourceFiles){
    const id=H.identity(f.source),r=correction[f.path];
    need(!!r&&r.git_blob===id.git_blob&&r.bytes===id.size_bytes&&r.sha256===id.sha256&&cm.get(f.path)?.sha===id.git_blob,"filled source bytes "+f.path);
  }
  need(!input.workflow.includes("npcCoreTargetAssignments"),"no CORE observer property");
  need(H.blob(input.template)==="cd766c7a26fe95fd54a1cebd3d5560619f1c9473"&&H.blob(input.workflow)==="c06cc96a1213abd4767066023a6982969190d1f2","workflow identities");
  return {schema:1,verdict:"clear on complete tree/ordered-parent/fill scope",candidate:commit.sha,tree:ci.root,ordered_parents:commit.parents.map(x=>x.sha),base_tree:bi.root,base_leaves:bl.length,leaves:cl.length,base_directories:bd,directories:cd,preserved:bl.length-changed.filter(x=>bm.has(x.path)).length,replacements:changed.filter(x=>bm.has(x.path)).length,additions:changed.filter(x=>!bm.has(x.path)).length,deletions:deleted.length,all_expected_leaf_tuples:true,all_actual_and_planned_directory_hashes:true,production_unchanged:prod.length,existing_workflows_unchanged:wf.length,canonical50:fifty,journey,changes:changed,filled_workflow:H.identity(input.workflow),template:H.identity(input.template),only_spec_line_filled:true,filled_source_bytes_all_match:true,no_core_target_observer_property:true,scope:"Static remote API/tree/Git reencoding and exact source/spec reversal only. No branch/ref/run/native/Java action or efficacy/qualification claim."};
})
