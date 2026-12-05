/* Composition-only peer of root-created529b. Input actual recursive tuples and exact complete plan; no source-behavior acceptance, native execution, refs or original endpoints. Hash helper28038afa3843be48e4a18ebed257a9790242d5a4. */
function verifyModernOwnedDependencyTree(input,H){
"use strict";let checks=0;function ok(v,m){checks++;if(!v)throw new Error(m);}
const P=input.plan,base=input.baseCommit,candidate=input.candidateCommit;
ok(P.base_commit==="d21626fbcd48edea0596330955e480b6d56af0f5"&&P.base_tree==="ea792b2aea6e8f422dd05c167fe636976e3e2888","exact D216 base");
ok(P.candidate_commit==="529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc"&&P.candidate_tree==="4056a1cca7e8ade5fcc6bb9b302c625c4da26484","exact candidate");
ok(base.sha===P.base_commit&&base.tree===P.base_tree,"actual base commit tree");
ok(candidate.sha===P.candidate_commit&&candidate.tree===P.candidate_tree,"actual candidate commit tree");
ok(JSON.stringify(base.parents)===JSON.stringify(["d285f20293a1d60d08a8604749ab5467f4c59d6c"]),"actual base sole D285 parent");
ok(JSON.stringify(candidate.parents)===JSON.stringify([P.base_commit]),"actual candidate sole D216 ordered parent");
ok(JSON.stringify(P.base_ordered_parents)===JSON.stringify(base.parents)&&JSON.stringify(P.ordered_parents)===JSON.stringify(candidate.parents),"plan ordered parents exact");
function tuples(rows,label){const map=new Map();for(const r of rows){ok(typeof r.path==="string"&&!map.has(r.path),"unique "+label+" path");ok(/^[a-f0-9]{40}$/.test(r.sha),"Git identity "+label);ok(r.type==="tree"?r.mode==="040000":r.type==="commit"?r.mode==="160000":r.type==="blob"&&["100644","100755","120000"].includes(r.mode),"exact Git mode/type "+label);map.set(r.path,r);}return map;}
function equalRows(actual,expected,label){const am=tuples(actual,label),em=tuples(expected,label+" planned");ok(am.size===em.size,"complete count "+label);for(const [path,a]of am){const e=em.get(path);ok(!!e&&a.mode===e.mode&&a.type===e.type&&a.sha===e.sha,"exact tuple "+label+" "+path);}return am;}
function verifyTree(rows,expectedLeaves,expectedDirectories,root,label){
 const all=tuples(rows,label+" recursive"),leaves=rows.filter(x=>x.type!=="tree");
 const lm=equalRows(leaves,expectedLeaves,label+" leaves"),encoded=H.treeInfo(leaves);
 ok(encoded.root===root,"reencoded "+label+" root");ok(Object.keys(encoded.directories).length===941,"941 directories including root "+label);
 const apiDirs=Object.fromEntries(rows.filter(x=>x.type==="tree").map(x=>[x.path,x.sha]));apiDirs[""]=root;
 ok(Object.keys(apiDirs).length===941,"complete API directory count "+label);
 ok(Object.keys(expectedDirectories).length===941,"complete planned directory count "+label);
 for(const [path,sha]of Object.entries(encoded.directories)){ok(apiDirs[path]===sha,"API directory hash "+label+" "+path);ok(expectedDirectories[path]===sha,"planned directory hash "+label+" "+path);}
 const sorted=leaves.slice().sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
 return {leafMap:lm,leafCount:leaves.length,directoryCount:941,root:encoded.root,canonical_tuple_identity:H.identity(JSON.stringify(sorted)+"\n"),directory_map_identity:H.identity(JSON.stringify(Object.entries(encoded.directories).sort((a,b)=>a[0]<b[0]?-1:a[0]>b[0]?1:0))+"\n")};
}
const B=verifyTree(input.baseRows,P.base_leaves,P.base_directories,P.base_tree,"base");
const C=verifyTree(input.candidateRows,P.expected_leaves,P.expected_directories,P.candidate_tree,"candidate");
ok(B.leafCount===7514&&C.leafCount===7516,"exact source inventory counts");
const additions=[],replacements=[],deletions=[];let preserved=0;
for(const [path,a]of B.leafMap){const c=C.leafMap.get(path);if(!c)deletions.push(path);else if(a.sha===c.sha&&a.mode===c.mode&&a.type===c.type)preserved++;else replacements.push({path,baseline:a,candidate:c});}
for(const [path,c]of C.leafMap)if(!B.leafMap.has(path))additions.push({path,candidate:c});
ok(preserved===7511&&replacements.length===3&&additions.length===2&&deletions.length===0,"only7511 preserved/3replaced/2added/0deleted");
ok(P.preserved_leaves===preserved&&P.replacements===3&&P.additions===2&&P.deletions===0,"plan totals exact");
const map=input.sourceMap;ok(map.base_commit===P.base_commit&&map.base_tree===P.base_tree&&map.source_changes.length===4,"final source map role");
const expected=new Map(map.source_changes.map(r=>[r.path,{path:r.path,mode:r.mode,type:r.type,sha:r.candidate.git_blob}]));
const workflowPath=".github/workflows/phase6-native-owned-dependency-observation.yml";
ok(H.blob(input.workflow)==="d606262bfb9b1c91e249c0d800a72b11dd1ae3f7","exact peer-cleared complete workflow");
expected.set(workflowPath,{path:workflowPath,mode:"100644",type:"blob",sha:H.blob(input.workflow)});
ok(expected.size===5,"five reviewed changed paths");
const actualChanged=[...replacements.map(r=>r.candidate),...additions.map(r=>r.candidate)];
equalRows(actualChanged,[...expected.values()],"all actual changed paths");
equalRows(P.changes,[...expected.values()],"planned five changes");
for(const row of map.source_changes){
 const baseRow=B.leafMap.get(row.path),got=C.leafMap.get(row.path);
 ok(got.sha===row.candidate.git_blob,"final candidate source exact "+row.path);
 if(row.baseline)ok(baseRow?.sha===row.baseline.git_blob&&baseRow.mode===row.mode&&baseRow.type===row.type,"exact source baseline "+row.path);
 else ok(!baseRow,"new source absent from base "+row.path);
 ok(row.path.startsWith("addon/src/gameTest/"),"only four gameTest source changes");
}
ok(!B.leafMap.has(workflowPath),"new workflow path absent in D216");
ok(P.source_map.git_blob==="f390297dd423b7f314c8742b3185c4b17dd2081d","final source map pin");
ok(P.manifest.git_blob==="779a6c2881cb5110a44aa370a4b1a23f381d1515","final manifest pin");
const jobs=input.workflow.slice(input.workflow.indexOf("jobs:\n"));
ok(H.blob(jobs)==="6b800ac282df75c0c1107a619b84a821da42ec89"&&H.utf8(jobs).length===7257,"whole original jobs exact");
const protectedSummary={};
for(const [name,prefix]of [["production","addon/src/main/"],["client_test","addon/src/clientTest/"],["workflows",".github/workflows/"]]){
 let count=0;for(const [path,b]of B.leafMap)if(path.startsWith(prefix)){count++;const c=C.leafMap.get(path);ok(!!c&&b.sha===c.sha&&b.mode===c.mode&&b.type===c.type,"complete protected "+name+" "+path);}protectedSummary[name]=count;
}
delete B.leafMap;delete C.leafMap;
return {schema:1,status:"clear_composition_only",checks,base_commit:base,candidate_commit:candidate,base:B,candidate:C,preserved_leaves:preserved,additions,replacements,deletions,exact_source_map:P.source_map,exact_source_manifest:P.manifest,whole_jobs:H.identity(jobs),protected_leaf_counts:protectedSummary,scope:"Independent verification of root-created commit/tree composition. The source author is this reviewer; source behavior/API was separately reviewed by CI and is not independently cleared by this tree receipt.",limits:["No refs, original log/archive endpoints, native execution or acceptance claim.","All actual complete recursive API leaf tuples and every directory hash/root were compared with plan and independently reencoded.","Runtime/installed Mixin application and diagnostic interpretation remain pending."]};
}
