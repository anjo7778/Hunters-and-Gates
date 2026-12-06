(function(I,H){
let gates=0;const ck=(name,v)=>{if(!v)throw Error(name);gates++;}, same=(a,b)=>JSON.stringify(a)===JSON.stringify(b), tuple=e=>({path:e.path,mode:e.mode,type:e.type,sha:e.sha}), sort=a=>a.slice().sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0), norm=a=>sort(a.map(tuple));
const E={"plan":{"size_bytes":3299363,"sha256":"afa501b95f4bcbaad3ec2af2a6efd35dce3f40d8ebf49d4c796b19fb84deecd5","git_blob":"1a9952494f4a8df79b8948c464bcc6faa0848d43"},"root_proof":{"size_bytes":3638,"sha256":"56a2120ea1fb6d41227357c1670de746668db703d90930dae772fcba6d5e9384","git_blob":"281abbe10349975e747cfc48d3c66460d47a7bf0"},"union":{"size_bytes":4882,"sha256":"2cc9989a927cfb2f007f5f17810cd282fa8ba2f2f79ff52390164f2f83e0df57","git_blob":"f581a91303a1012b93736fbe6dfbc0604820ced0"},"candidate_commit":{"size_bytes":1230,"sha256":"0e3cc30fe8739a760959fd299ef10ce2c0ded7e2ddd7b639a7449efec782e708","git_blob":"7b184b4959e82f2a1eb4ab0ef2b7539e1506bc08"},"parent_commit":{"size_bytes":1238,"sha256":"05f8a756c51134d22a9a59062293768ff8a98c07601f3ba34d3e62d5c159e34e","git_blob":"9e58a3fcd0fa6b85d92f605fca11805ee2c0252e"},"actual_parent_tree":{"size_bytes":2432036,"sha256":"116900457803e3d3aa46224f3b5c5c911514e5cf02232819a2f3e10d63747803","git_blob":"196b359d20122a9e9ef0e2e1b2fb08e25b234f4e"},"actual_candidate_tree":{"size_bytes":2432310,"sha256":"e39d1bb5c41cab128b7986c6c685f7c73fc705be1811ad06876b0c980a3c323f","git_blob":"4e1ce02559d54c5b33301253cf3b43268383b171"},"service":{"size_bytes":22902,"sha256":"9d6cc28dbeb117c199663162d250b5f893b61859c47cdd3c6921c337bcbdbf19","git_blob":"f61ad89330e192bd3a483a2dc801cd69fbb734e6"},"offer_helper":{"size_bytes":26576,"sha256":"ade74e7425544760e2a09c1968042d7028ef79d73b3b555ac84812678598e3eb","git_blob":"d0233eff24a49df5fe9d6d4456c0ecd818f4ba8c"},"transit":{"size_bytes":166117,"sha256":"bc9f69fb711a3fa88cea4e44581fe786b31de32534fa44822af7b1c5dbc08984","git_blob":"a55c80e21fcf5bb0a85456c9d67cdae8fafbed87"},"sampler":{"size_bytes":22107,"sha256":"90bbf1584910c0be16c7494a7c7a5d697cde28cda3a445c4364e81b2a4eb8d34","git_blob":"af646ba4f1d3cbf61b0d08145afc2912322e151e"},"world":{"size_bytes":58243,"sha256":"3dd2600c36f23ade775d3c489cd9d35c8e99d1299e1be0c261c991621e1f5a70","git_blob":"6d5b5b06f58ade59914fe70a767f36197294a423"},"build":{"size_bytes":72020,"sha256":"abefc6457a67a2780237562a93e6c8676d7fe1519de10a98995cbf9ab9b93887","git_blob":"b1f431953a5b49d5bac512632f17d335a1914977"},"watchdog":{"size_bytes":29598,"sha256":"40e378106efd7d273740468c029cd22560e7fc573268c646b0f16a609f6f88a3","git_blob":"51b81ffbce4cef0592883dd8b83452911d64b19b"},"wrapper":{"size_bytes":2435,"sha256":"d19b8a722a1eaa0726eedd7cdc2ce58c0823ed28fe8a39210e1fc612b453a721","git_blob":"00aeefc2c8a5ec2b62976f37fdcbbae9bb2eb803"}};
for(const[k,id]of Object.entries(E))ck("identity "+k,same(H.identity(I[k]),id));
const p=JSON.parse(I.plan),u=JSON.parse(I.union),rp=JSON.parse(I.root_proof),bc=JSON.parse(I.parent_commit),cc=JSON.parse(I.candidate_commit),bt=JSON.parse(I.actual_parent_tree),ct=JSON.parse(I.actual_candidate_tree);
ck("known candidate",p.candidate_commit==="9038074f33fff741ebacb11b3d75c119d7d33cff"&&p.candidate_tree==="f43c0dc9216c4a9677723c0f0363bc61a27842ed");
ck("known parent",p.base_commit==="ad4e80d58376cf4ca5306a96729d7fa7132cdb66"&&p.base_tree==="15c459566f0d7ca062353745132aa289043fa442");
ck("actual candidate commit",cc.sha===p.candidate_commit&&cc.tree.sha===p.candidate_tree);
ck("candidate actual ordered parents",same(cc.parents.map(x=>x.sha),[p.base_commit])&&same(p.ordered_parents,[p.base_commit]));
ck("actual parent commit",bc.sha===p.base_commit&&bc.tree.sha===p.base_tree);
ck("parent actual ordered parents",same(bc.parents.map(x=>x.sha),["c5526fa75a0f7e34846b0f512a47be13b93b1da6"])&&same(p.base_ordered_parents,bc.parents.map(x=>x.sha)));
ck("complete actual parent tree",bt.truncated===false&&bt.sha===p.base_tree&&Array.isArray(bt.tree));
ck("complete actual candidate tree",ct.truncated===false&&ct.sha===p.candidate_tree&&Array.isArray(ct.tree));
const bl=norm(bt.tree.filter(e=>e.type!=="tree")),cl=norm(ct.tree.filter(e=>e.type!=="tree"));
ck("actual parent leaf count",bl.length===7540);ck("actual candidate leaf count",cl.length===7541);
ck("complete parent tuple vector equals plan",same(bl,norm(p.base_leaves)));
ck("complete candidate tuple vector equals plan",same(cl,norm(p.expected_leaves)));
const bmap=new Map(bl.map(e=>[e.path,e])),cmap=new Map(cl.map(e=>[e.path,e]));
ck("unique actual parent paths",bmap.size===bl.length);ck("unique actual candidate paths",cmap.size===cl.length);
const bi=H.treeInfo(bl),ci=H.treeInfo(cl);ck("actual parent root reencoded",bi.root===p.base_tree);ck("actual candidate root reencoded",ci.root===p.candidate_tree);
let directoryChecks=0;
for(const[tree,info,plan]of[[bt,bi,p.base_directories],[ct,ci,p.expected_directories]]){
 const dirs=tree.tree.filter(e=>e.type==="tree"),dm=new Map(dirs.map(e=>[e.path,e.sha]));dm.set("",tree.sha);
 ck("all directory count",dm.size===941&&Object.keys(info.directories).length===941&&Object.keys(plan).length===941);
 for(const[path,sha]of dm){ck("actual directory mode/hash "+path,path===""||dirs.find(e=>e.path===path).mode==="040000");ck("reencoded directory "+path,info.directories[path]===sha);ck("plan directory "+path,plan[path]===sha);directoryChecks++;}
}
const add=[],replace=[],deleted=[],preserved=[];
for(const e of cl){const before=bmap.get(e.path);if(!before)add.push(e);else if(same(e,before))preserved.push(e.path);else replace.push({before,after:e});}
for(const e of bl)if(!cmap.has(e.path))deleted.push(e);
ck("exact mutation counts",add.length===1&&replace.length===7&&deleted.length===0&&preserved.length===7533);
ck("root counts",same(p.counts,{base_leaves:7540,candidate_leaves:7541,base_directories:941,candidate_directories:941,preserved:7533,replacements:7,additions:1,deletions:0}));
ck("source union is same parent",u.base_commit===p.base_commit&&u.base_tree===p.base_tree&&same(u.base_ordered_parents,p.base_ordered_parents));
ck("exact eight declared paths",u.files.length===8&&new Set(u.files.map(e=>e.path)).size===8&&p.changes.length===8);
const changed=sort([...add.map(after=>({path:after.path,mode:after.mode,type:after.type,sha:after.sha,before_sha:null})),...replace.map(({before,after})=>({path:after.path,mode:after.mode,type:after.type,sha:after.sha,before_sha:before.sha}))]);
const normalizeChanges=a=>sort(a.map(e=>({path:e.path,mode:e.mode,type:e.type,sha:e.sha,before_sha:e.before_sha??e.beforeSha??null})));
ck("actual mutations exactly declared plan",same(changed,normalizeChanges(p.changes)));
ck("actual mutations exactly source union",same(changed,normalizeChanges(u.files)));
const sourceBySha=new Map(Object.entries(I).filter(([k])=>["service","offer_helper","transit","sampler","world","build","watchdog","wrapper"].includes(k)).map(([k,raw])=>[H.identity(raw).git_blob,{key:k,identity:H.identity(raw)}]));
for(const f of u.files){const v=sourceBySha.get(f.sha);ck("declared source body "+f.path,!!v&&v.identity.size_bytes===f.size_bytes&&v.identity.sha256===f.sha256);const actual=cmap.get(f.path);ck("actual source tuple "+f.path,same(tuple(f),actual));if(f.beforeSha)ck("exact source base "+f.path,bmap.get(f.path)?.sha===f.beforeSha);else ck("addition absent at parent "+f.path,!bmap.has(f.path));}
const workflows=a=>a.filter(e=>e.path.startsWith(".github/workflows/")&&/\.(ya?ml)$/.test(e.path));
const bw=workflows(bl),cw=workflows(cl);ck("22 parent workflows",bw.length===22);ck("23 candidate workflows",cw.length===23);
for(const w of bw)ck("existing workflow exact "+w.path,same(w,cmap.get(w.path)));
ck("sole added workflow",add[0].path===".github/workflows/phase6-flight-charter-observations.yml"&&add[0].sha==="00aeefc2c8a5ec2b62976f37fdcbbae9bb2eb803"&&add[0].mode==="100644"&&add[0].type==="blob");
ck("reviewed workflow exact whole body",H.identity(I.wrapper).git_blob===add[0].sha);
ck("declared branch/path",p.proposed_branch==="diagnostic/phase6-flight-charter-observations-20261205"&&p.workflow_path===add[0].path);
ck("binding source map identity",p.bindings.source_manifest.git_blob===E.union.git_blob&&p.bindings.source_manifest.sha256===E.union.sha256&&p.bindings.source_manifest.size_bytes===E.union.size_bytes);
ck("root proof full plan identity",rp.full_plan.git_blob===E.plan.git_blob&&rp.full_plan.sha256===E.plan.sha256&&rp.full_plan.size_bytes===E.plan.size_bytes);
ck("root proof actual identity/counts",rp.candidate_commit===p.candidate_commit&&rp.candidate_tree===p.candidate_tree&&same(rp.counts,p.counts));
return{schema:1,kind:"independent_fc1_complete_actual_composition_proof",verdict:"CLEAR_CONCRETE_TREE",gates,actual_leaf_tuple_comparisons:bl.length+cl.length,directory_hash_comparisons:directoryChecks,base_commit:bc.sha,base_tree:bi.root,base_ordered_parents:bc.parents.map(e=>e.sha),candidate_commit:cc.sha,candidate_tree:ci.root,ordered_parents:cc.parents.map(e=>e.sha),counts:{base_leaves:bl.length,candidate_leaves:cl.length,base_directories:941,candidate_directories:941,additions:add.length,replacements:replace.length,deletions:deleted.length,unchanged_parent_leaves:preserved.length,parent_workflows:bw.length,candidate_workflows:cw.length},actual_changes:changed,complete_vector_identities:{parent:H.identity(JSON.stringify(bl)+"\n"),candidate:H.identity(JSON.stringify(cl)+"\n")},inputs:E,limits:"Complete fresh immutable Git commit/tree metadata plus full stored plan and reviewed source bodies; no source/ref/tree mutation, native run, original endpoint or artifact acquisition. Source-semantic peer is separate from this concrete composition gate."};
})
