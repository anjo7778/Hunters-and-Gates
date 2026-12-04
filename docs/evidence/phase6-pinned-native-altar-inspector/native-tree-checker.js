(function check(plan, candidateCommit, candidateTree, baseCommit, baseTree, H) {
  const require=(x,m)=>{if(!x)throw new Error(m);};
  const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
  const key=x=>x.path+"\0"+x.mode+"\0"+x.type+"\0"+x.sha;
  const leafRows=t=>t.tree.filter(x=>x.type!=="tree").map(tuple);
  require(candidateTree.truncated===false&&baseTree.truncated===false,"truncated API tree");
  require(candidateCommit.sha===plan.candidate_commit&&candidateCommit.tree.sha===plan.expected_tree,"candidate binding");
  require(candidateCommit.parents.length===1&&candidateCommit.parents[0].sha===plan.base_commit,"ordered sole parent");
  require(baseCommit.sha===plan.base_commit&&baseCommit.tree.sha===plan.base_tree,"base binding");
  require(candidateTree.sha===plan.expected_tree&&baseTree.sha===plan.base_tree,"API roots");
  const c=leafRows(candidateTree),b=leafRows(baseTree),cm=new Map(c.map(x=>[x.path,x])),bm=new Map(b.map(x=>[x.path,x]));
  require(cm.size===c.length&&bm.size===b.length,"duplicate leaf paths");
  require(c.length===7501&&b.length===7500&&plan.expected_leaves.length===c.length,"leaf counts");
  for(const e of plan.expected_leaves)require(cm.has(e.path)&&key(cm.get(e.path))===key(e),"planned leaf "+e.path);
  const removed=b.filter(e=>!cm.has(e.path)),replaced=b.filter(e=>cm.has(e.path)&&key(e)!==key(cm.get(e.path))),added=c.filter(e=>!bm.has(e.path));
  require(removed.length===0&&replaced.length===0&&added.length===1,"base preservation");
  require(plan.elements.length===1&&key(added[0])===key(plan.elements[0]),"one planned addition");
  require(added[0].path===".github/workflows/phase6-native-altar-class-inspection.yml"&&added[0].sha==="a7184191c62b8efead5b3d7c1afa92c35e7fa36e"&&added[0].mode==="100644"&&added[0].type==="blob","exact wrapper");
  const ci=H.treeInfo(c),bi=H.treeInfo(b);
  require(ci.root===plan.expected_tree&&bi.root===plan.base_tree,"independent encoded roots");
  require(Object.keys(ci.directories).length===941&&Object.keys(plan.expected_directories).length===941,"directory counts");
  for(const[path,sha]of Object.entries(ci.directories))require(plan.expected_directories[path]===sha,"planned directory "+path);
  function verifyDirs(t,info){const rows=t.tree.filter(x=>x.type==="tree");require(rows.length+1===Object.keys(info.directories).length,"API directory count");for(const d of rows)require(d.mode==="040000"&&info.directories[d.path]===d.sha,"API directory "+d.path);}
  verifyDirs(candidateTree,ci);verifyDirs(baseTree,bi);
  return {passed:true,candidate:plan.candidate_commit,candidate_tree:ci.root,ordered_parents:candidateCommit.parents.map(x=>x.sha),base:plan.base_commit,base_tree:bi.root,base_leaves:b.length,actual_leaves:c.length,preserved:b.length,added,removed:[],replacements:[],candidate_directories:Object.keys(ci.directories).length,base_directories:Object.keys(bi.directories).length,all_candidate_and_base_directories_reencoded:true,existing_workflows_preserved:b.filter(x=>x.path.startsWith(".github/workflows/")).length,addon_main_leaves_preserved:b.filter(x=>x.path.startsWith("addon/src/main/")).length,changed_directories:Object.keys(ci.directories).filter(path=>ci.directories[path]!==bi.directories[path])};
})