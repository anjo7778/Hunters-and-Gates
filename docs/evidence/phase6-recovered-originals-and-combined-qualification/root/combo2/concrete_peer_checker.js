(function verifyCombinedSourceTree(H,I){
"use strict";
const checks=[];function ok(label,value){if(!value)throw Error(label);checks.push(label);}
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const sorted=rows=>rows.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
const objectEntries=o=>Object.entries(o).sort((a,b)=>a[0]<b[0]?-1:a[0]>b[0]?1:0);
const shaPattern=/^[0-9a-f]{40}$/;
const fixed={
 candidate:"157af49f3f8073843c6bb5a89d70df3dc34ec2a5",candidateTree:"ca4794a21569a009b603cb62645822dd3f20840b",
 base:"0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b",baseTree:"86a2c743b6e956c8dd612bd84610eecc2d14b7ae",
 baseParent:"7bffa218beb0731a061711d7f33fb78bca28f635",
 plan:{size_bytes:3299612,sha256:"319fbaf3eac1d4a2b3be4c6032f5aa604e30faa4791e54920ab140120819d09b",git_blob:"13fd0e6c3ef3f5fe4bc1aaedd0cb2ae945352472"},
 inventory:{size_bytes:34920,sha256:"5aa4980384f866f711351870f15ad2e73812732fc82d538fe232be1ceeb71f01",git_blob:"382f6ebcdedfa7a8c97a341e3290e42818a587af"},
 readme:{size_bytes:6040,sha256:"dc6a0ffeb57d00cc72feeba44271f95b0715fd1908c0f1083db756dbe0bb3ca5",git_blob:"d07ca1da561272fb786c2766bec78c99511721ea"},
 baseReadme:{size_bytes:3648,sha256:"e2b9a64b081ce0a7125624bed39eafb51c94f08f32b9857451a4500b280d2dd9",git_blob:"8324a7670b6058e4c2cfbdd0224e8b5a8ddd09c8"},
 inventoryPath:"docs/evidence/phase6-native-closeout-source-review/20261205-combined-source-composition.json",
 readmePath:"docs/evidence/phase6-native-closeout-source-review/README.md"
};
for(const name of ["plan","inventory","readme","baseReadme"])ok("complete "+name+" body size/SHA256/Git object identity",eq(H.identity(I[name]),fixed[name]));
ok("exactly one complete plan fetch",I.planFetchCount===1);
const P=JSON.parse(I.plan),V=JSON.parse(I.inventory),B=I.baseTree,C=I.candidateTree,BC=I.baseCommit,CC=I.candidateCommit;
ok("actual base commit identity",BC.data.sha===fixed.base);
ok("actual base root identity",BC.data.tree.sha===fixed.baseTree);
ok("actual base ordered sole parent",eq(BC.data.parents.map(x=>x.sha),[fixed.baseParent]));
ok("actual candidate commit identity",CC.data.sha===fixed.candidate);
ok("actual candidate root identity",CC.data.tree.sha===fixed.candidateTree);
ok("actual candidate ordered sole parent",eq(CC.data.parents.map(x=>x.sha),[fixed.base]));
ok("plan base commit/root/parents match actual",P.base_commit===fixed.base&&P.base_tree===fixed.baseTree&&eq(P.base_ordered_parents,[fixed.baseParent]));
ok("plan candidate commit/root/parents match actual",P.candidate_commit===fixed.candidate&&P.candidate_tree===fixed.candidateTree&&eq(P.ordered_parents,[fixed.base]));
ok("both actual recursive API responses complete",B.truncated===false&&C.truncated===false);
ok("actual recursive tree root identities",B.sha===fixed.baseTree&&C.sha===fixed.candidateTree);
function validateRows(rows,label){
 const seen=new Set();
 for(const x of rows){
  if(typeof x.path!=="string"||!x.path||x.path.startsWith("/")||x.path.endsWith("/")||x.path.split("/").some(p=>!p||p==="."||p==="..")||/[\0\r\n\\]/.test(x.path))throw Error(label+" unsafe path");
  if(seen.has(x.path))throw Error(label+" duplicate path");seen.add(x.path);
  if(x.type!=="blob"||!["100644","100755"].includes(x.mode)||!shaPattern.test(x.sha))throw Error(label+" invalid tuple");
 }
 return new Map(rows.map(x=>[x.path,tuple(x)]));
}
const bm=validateRows(B.leaves,"actual base"),cm=validateRows(C.leaves,"actual candidate");
validateRows(P.base_leaves,"plan base");validateRows(P.expected_leaves,"plan expected");
ok("complete actual base tuples equal complete plan base",eq(sorted(B.leaves),sorted(P.base_leaves)));
ok("complete actual candidate tuples equal complete plan expected",eq(sorted(C.leaves),sorted(P.expected_leaves)));
ok("actual expected complete leaf counts",B.leaves.length===7504&&C.leaves.length===7532);
ok("inventory ready and outcome ready remain false",V.ready===false&&V.outcome_ready===false);
ok("inventory source baseline and shared D285 tree",V.baseline.head===fixed.base&&V.baseline.actual_test_merge==="d285f20293a1d60d08a8604749ab5467f4c59d6c"&&V.baseline.shared_tree===fixed.baseTree);
ok("inventory historical merge ordered roles preserved",eq(V.baseline.merge_ordered_parents,["86bfb6838065cc5703cf5fb989d1bc70b76e7c15",fixed.base]));
ok("inventory self-reference fields intentionally unfilled",["commit","tree","ordered_parents","source_peer","tree_peer","qualification"].every(k=>V.combined_candidate[k]===null));
ok("inventory forty-six unique source rows",Array.isArray(V.source_elements)&&V.source_elements.length===46);
const sources=validateRows(V.source_elements,"source inventory");
ok("source inventory paths confined to declared source/resource areas",[...sources.keys()].every(p=>p.startsWith("addon/src/main/")||p.startsWith("addon/src/gameTest/")||p.startsWith("addon/src/clientTest/")));
let sourceAdd=0,sourceReplace=0;
for(const x of V.source_elements){
 const before=bm.get(x.path);
 if(before){if(before.sha!==x.baseline_sha||x.operation!=="replace"||before.mode!==x.mode||before.type!==x.type||before.sha===x.sha)throw Error("source replacement baseline mismatch "+x.path);sourceReplace++;}
 else{if(x.baseline_sha!==null||x.operation!=="add")throw Error("source addition mismatch "+x.path);sourceAdd++;}
 if(x.baseline_D285_sha!==x.baseline_sha)throw Error("shared-tree source baseline mismatch "+x.path);
 if(!eq(cm.get(x.path),tuple(x)))throw Error("actual source tuple mismatch "+x.path);
}
ok("all forty-six source rows match actual candidate with exact baseline roles",sourceAdd===27&&sourceReplace===19);
ok("inventory source accounting",V.counts.unique_source_paths===46&&V.counts.replacements===19&&V.counts.additions===27&&V.counts.deletions===0);
const sourceAreas={production:0,gameTest:0,clientTest:0};
for(const p of sources.keys()){if(p.startsWith("addon/src/main/"))sourceAreas.production++;else if(p.startsWith("addon/src/gameTest/"))sourceAreas.gameTest++;else if(p.startsWith("addon/src/clientTest/"))sourceAreas.clientTest++;}
ok("inventory source area accounting",sourceAreas.production===2&&sourceAreas.gameTest===25&&sourceAreas.clientTest===19&&V.counts.production_paths===2&&V.counts.gameTest_paths===25&&V.counts.clientTest_paths===19);
ok("declared document paths/base exact",V.closeout_documents.inventory_path===fixed.inventoryPath&&V.closeout_documents.readme_path===fixed.readmePath&&V.closeout_documents.readme_base===fixed.baseReadme.git_blob);
ok("inventory file is a new leaf",!bm.has(fixed.inventoryPath));
ok("README original leaf exact",eq(bm.get(fixed.readmePath),{path:fixed.readmePath,mode:"100644",type:"blob",sha:fixed.baseReadme.git_blob}));
ok("complete original README byte prefix preserved",I.readme.startsWith(I.baseReadme)&&H.utf8(I.baseReadme).length===3648&&eq(Array.from(H.utf8(I.readme).slice(0,3648)),Array.from(H.utf8(I.baseReadme))));
ok("README append only and exact expected length",H.utf8(I.readme).length-H.utf8(I.baseReadme).length===2392);
const declared=V.source_elements.map(x=>({path:x.path,mode:x.mode,type:x.type,before_sha:x.baseline_sha,sha:x.sha}));
declared.push({path:fixed.inventoryPath,mode:"100644",type:"blob",before_sha:null,sha:fixed.inventory.git_blob});
declared.push({path:fixed.readmePath,mode:"100644",type:"blob",before_sha:fixed.baseReadme.git_blob,sha:fixed.readme.git_blob});
const byPath=a=>a.slice().sort((x,y)=>x.path<y.path?-1:x.path>y.path?1:0);
const changeFields=x=>({path:x.path,mode:x.mode,type:x.type,before_sha:x.before_sha??null,sha:x.sha});
ok("forty-eight unique intended change paths",declared.length===48&&new Set(declared.map(x=>x.path)).size===48);
ok("independently derived forty-eight changes equal complete plan map",eq(byPath(declared.map(changeFields)),byPath(P.changes.map(changeFields))));
const expected=new Map(bm);
for(const x of declared)expected.set(x.path,tuple(x));
ok("independent source plus document overlay equals every actual candidate tuple",eq(sorted([...expected.values()]),sorted(C.leaves)));
const actualChanges=[],removed=[];
for(const [path,b]of bm){const c=cm.get(path);if(!c)removed.push(path);else if(!eq(b,c))actualChanges.push({...c,before_sha:b.sha});}
for(const [path,c]of cm)if(!bm.has(path))actualChanges.push({...c,before_sha:null});
ok("complete actual changes equal exact forty-eight intended map",eq(byPath(actualChanges.map(changeFields)),byPath(declared.map(changeFields))));
ok("no deleted base paths",removed.length===0);
const additions=actualChanges.filter(x=>x.before_sha===null).length,replacements=actualChanges.length-additions,preserved=bm.size-replacements;
ok("actual 7484 preserved / 20 replacements / 28 additions / zero deletions",preserved===7484&&replacements===20&&additions===28&&actualChanges.length===48);
ok("root plan counts independently reproduced",eq(P.counts,{base_leaves:7504,candidate_leaves:7532,base_directories:941,candidate_directories:941,preserved:7484,replacements:20,additions:28,deletions:0}));
function reencode(rows){
 const root={nodes:new Map()},directories={};
 for(const row of rows){
  let node=root;const parts=row.path.split("/");
  for(let i=0;i<parts.length-1;i++){
   let next=node.nodes.get(parts[i]);if(!next){next={nodes:new Map()};node.nodes.set(parts[i],next);}
   if(!next.nodes)throw Error("directory/leaf collision");node=next;
  }
  const name=parts[parts.length-1];if(node.nodes.has(name))throw Error("duplicate tree entry");
  node.nodes.set(name,{leaf:row});
 }
 function encode(node,path){
  const entries=[];
  for(const [name,child]of node.nodes){
   const directory=!!child.nodes;
   const sha=directory?encode(child,path?path+"/"+name:name):child.leaf.sha;
   entries.push({name,sha,mode:directory?"40000":child.leaf.mode,key:H.utf8(name+(directory?"/":""))});
  }
  entries.sort((a,b)=>{const n=Math.min(a.key.length,b.key.length);for(let j=0;j<n;j++)if(a.key[j]!==b.key[j])return a.key[j]-b.key[j];return a.key.length-b.key.length;});
  const bytes=[];
  for(const e of entries){for(const b of H.utf8(e.mode+" "+e.name+"\0"))bytes.push(b);for(let j=0;j<40;j+=2)bytes.push(parseInt(e.sha.slice(j,j+2),16));}
  const sha=H.object("tree",bytes);directories[path]=sha;return sha;
 }
 return{root:encode(root,""),directories};
}
const be=reencode(B.leaves),ce=reencode([...expected.values()]);
for(const [label,actual,encoded,plan,root]of [["base",B,be,P.base_directories,fixed.baseTree],["candidate",C,ce,P.expected_directories,fixed.candidateTree]]){
 ok(label+" independently reencoded root exact",encoded.root===root);
 ok(label+" every actual directory equals raw Git reencoding",eq(objectEntries(actual.directories),objectEntries(encoded.directories)));
 ok(label+" every plan directory equals independent reencoding",eq(objectEntries(plan),objectEntries(encoded.directories)));
 ok(label+" complete 941 directories including root",Object.keys(actual.directories).length===941&&Object.keys(encoded.directories).length===941&&actual.directories[""]===root);
 for(const [path,sha]of Object.entries(actual.directories))if(!shaPattern.test(sha))throw Error(label+" invalid directory identity "+path);
}
ok("base and candidate directory path sets identical",eq(Object.keys(B.directories).sort(),Object.keys(C.directories).sort()));
const protectedCounts={};
for(const [name,predicate]of [
 ["canonical_workflows",p=>p.startsWith(".github/workflows/")],
 ["production_outside_inventory",p=>p.startsWith("addon/src/main/")&&!sources.has(p)],
 ["gameTest_outside_inventory",p=>p.startsWith("addon/src/gameTest/")&&!sources.has(p)],
 ["clientTest_outside_inventory",p=>p.startsWith("addon/src/clientTest/")&&!sources.has(p)],
 ["nativeTestSupport",p=>p.startsWith("addon/src/nativeTestSupport/")],
 ["tools",p=>p.startsWith("tools/")],
 ["existing_evidence_outside_readme",p=>p.startsWith("docs/evidence/")&&p!==fixed.readmePath],
 ["unrelated_sans_named_paths",p=>/sans/i.test(p)&&!sources.has(p)],
 ["unrelated_phase4_or_7_named_paths",p=>/phase[_-]?[47]/i.test(p)&&!sources.has(p)]
]){
 const rows=B.leaves.filter(x=>predicate(x.path));for(const x of rows)if(!eq(tuple(x),cm.get(x.path)))throw Error("protected tuple changed "+x.path);
 protectedCounts[name]=rows.length;ok(name+" complete matching base subset preserved",true);
}
const baseWorkflows=B.leaves.filter(x=>x.path.startsWith(".github/workflows/"));
const candidateWorkflows=C.leaves.filter(x=>x.path.startsWith(".github/workflows/"));
ok("all canonical workflows and runtime environment bytes exact with no diagnostic workflow imported",eq(sorted(baseWorkflows),sorted(candidateWorkflows)));
ok("inventory enables no workflow or runtime flags",V.opt_in_policy.canonical_workflows_changed===false&&V.opt_in_policy.diagnostic_launch_workflows_carried===false&&V.opt_in_policy.runtime_flags_added_by_inventory===false);
for(const x of V.inherited_support_to_preserve){
 const b=bm.get(x.path),c=cm.get(x.path);
 ok("explicit inherited support exact: "+x.path,!!b&&b.sha===x.sha&&eq(b,c)&&!sources.has(x.path));
}
ok("explicit inherited support inventory has nine paths",V.inherited_support_to_preserve.length===9);
ok("only declared gameTest registration conflict uses reviewed combined choice",V.conflict_resolution.path==="addon/src/gameTest/resources/META-INF/neoforge.mods.toml"&&sources.get(V.conflict_resolution.path).sha===V.conflict_resolution.choice&&V.conflict_resolution.choice==="37c2d3769b1c4aaf84cbd14974fd9f57039f778b"&&V.counts.cross_lane_path_conflicts===1&&V.counts.unresolved_text_merge_conflicts===0);
ok("reviewed WorldSmoke coexistence choice exact",sources.get("addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java").sha===V.client_coexistence.WorldSmoke.choice);
ok("reviewed client TOML coexistence choice exact",sources.get("addon/src/clientTest/resources/META-INF/neoforge.mods.toml").sha===V.client_coexistence.client_TOML.choice);
ok("inventory retains full fresh canonical qualification requirement",V.qualification.fresh_canonical_jobs===21&&V.qualification.fresh_source_head_merge_and_base_roles_required===true&&V.qualification.isolated_outcomes_do_not_qualify_combined_source===true);
ok("old original request budgets explicitly spent",V.qualification.old_21_original_budgets==="All spent; never retry.");
ok("Modern failure and diagnosis hold retained",V.isolated_outcomes.modern.result==="failure"&&V.isolated_outcomes.modern.new_behavior_correction===false&&V.isolated_outcomes.modern.decision_hold==="5102c70cfe1537d23f402e5519a1c3d158efd91c");
ok("Journey terminal failure and pending original report at frozen inventory retained",V.isolated_outcomes.journey.status_at_audit.includes("terminal failure")&&V.isolated_outcomes.journey.whole_report_recovery===null);
ok("README expressly withholds combined acceptance and release",I.readme.includes("pending composition and qualification record")&&I.readme.includes("all 21 fresh canonical qualification jobs")&&I.readme.includes("No publication, release digest, pack activation or final acceptance is claimed"));
ok("plan itself claims no acceptance or actions",P.native_acceptance===false&&P.ref_actions===0&&P.original_requests===0&&P.workflow_path===null);
ok("plan source inventory and README bindings exact",eq(P.bindings.source_inventory,fixed.inventory)&&eq(P.bindings.closeout_readme,fixed.readme));
return{
 schema:1,kind:"independent-combined-source-complete-tree-composition-proof",status:"clear",checks_count:checks.length,checks,
 candidate:{commit:fixed.candidate,tree:fixed.candidateTree,ordered_parents:[fixed.base]},
 base:{commit:fixed.base,tree:fixed.baseTree,ordered_parents:[fixed.baseParent]},
 authenticated_inputs:{plan:fixed.plan,inventory:fixed.inventory,readme:fixed.readme,base_readme:fixed.baseReadme},
 actual_api_response_text_identities:{base_commit:BC.raw_json_identity,candidate_commit:CC.raw_json_identity,base_recursive_tree:B.raw_json_identity,candidate_recursive_tree:C.raw_json_identity},
 reconstructed_counts:{base_leaves:7504,candidate_leaves:7532,base_directories:941,candidate_directories:941,source_paths:46,document_paths:2,preserved,replacements,additions,deletions:0},
 source_area_counts:sourceAreas,protected_counts:protectedCounts,exact_changes:byPath(declared.map(changeFields)),
 readme_preservation:{original_prefix_bytes:3648,append_bytes:2392,total_bytes:6040},
 plan_fetch:{attempts:1,complete_body_recovered:true,full_size_sha256_git_independently_verified:true,no_retry:true},
 scope:"Independent complete immutable composition and qualification-hold verification. Exact 46 source/resource tuples follow the authenticated source inventory and its separate prior source peers; this check does not re-prove every Java body or confer runtime/Mixin/native acceptance. Frozen outcome prose is preserved as authored, not refreshed to later outcomes.",
 qualification:{ready:false,outcome_ready:false,combined_native_acceptance:false,fresh_canonical_jobs_required:21,isolated_outcomes_do_not_qualify_combined:true},
 actions:{source_edits:0,ref_actions:0,original_log_requests:0,original_artifact_requests:0,native_or_runtime_execution:0}
};
})