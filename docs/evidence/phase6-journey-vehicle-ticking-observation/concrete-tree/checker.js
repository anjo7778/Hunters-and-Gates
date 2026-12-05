(function verifyVehicleComposition(H,P,B,C,BC,CC,sourceMapText,manifestText,wrapperText){
"use strict";
const checks=[];const ok=(n,v)=>{if(!v)throw Error(n);checks.push(n);};
const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const canonical=a=>a.map(tuple).sort((x,y)=>x.path<y.path?-1:x.path>y.path?1:0);
const equal=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const identity=x=>JSON.stringify(H.identity(x));
ok("complete base recursive API",B.truncated===false&&B.sha===P.base_tree);
ok("complete candidate recursive API",C.truncated===false&&C.sha===P.candidate_tree);
ok("exact candidate",CC.data.sha==="ed600a3db3aa4094b83d755060bef2c96b2bcdf4"&&CC.data.sha===P.candidate_commit);
ok("exact parent",BC.data.sha==="286959d27d47b25adcb912190cd5af2ab163de9c"&&BC.data.sha===P.base_commit);
ok("candidate tree from actual commit",CC.data.tree.sha===P.candidate_tree);
ok("base tree from actual commit",BC.data.tree.sha===P.base_tree);
ok("candidate ordered sole parent",equal(CC.data.parents.map(x=>x.sha),[BC.data.sha])&&equal(P.ordered_parents,[BC.data.sha]));
ok("base ordered parent",equal(BC.data.parents.map(x=>x.sha),["d285f20293a1d60d08a8604749ab5467f4c59d6c"])&&equal(P.base_ordered_parents,BC.data.parents.map(x=>x.sha)));
const bm=new Map(),cm=new Map();
for(const [name,rows,map] of [["base",B.leaves,bm],["candidate",C.leaves,cm]]){
 for(const row of rows){if(map.has(row.path))throw Error("duplicate "+name+" "+row.path);if(!row.path||row.path.startsWith("/")||row.path.includes("//")||row.path.split("/").some(x=>x===".."||x==="."))throw Error("unsafe path");if(!["100644","100755"].includes(row.mode)||row.type!=="blob"||!/^[0-9a-f]{40}$/.test(row.sha))throw Error("unsupported tuple "+row.path);map.set(row.path,tuple(row));}
 ok("all unique supported leaf tuples "+name,map.size===rows.length);
}
ok("all actual base leaves equal full plan",equal(canonical(B.leaves),canonical(P.base_leaves)));
const S=JSON.parse(sourceMapText),M=JSON.parse(manifestText);
ok("source map full identity",identity(sourceMapText)===JSON.stringify(P.source_map));
ok("manifest full identity",identity(manifestText)===JSON.stringify(P.manifest));
ok("seven reviewed sources",S.length===7&&M.files.length===7&&M.base_commit===P.base_commit);
ok("workflow exact identity",H.blob(wrapperText)==="58f4434726ae98f714bb6f289074399b48f154d2");
const changes=[...S,{path:".github/workflows/phase6-journey-vehicle-ticking-observation.yml",mode:"100644",type:"blob",sha:H.blob(wrapperText)}];
ok("all eight exact planned changes",equal(canonical(P.changes),canonical(changes)));
const expected=new Map(bm);
for(const row of changes){if(!row.path.startsWith("addon/src/clientTest/")&&!row.path.startsWith(".github/workflows/phase6-journey-vehicle-ticking-observation.yml"))throw Error("scope");expected.set(row.path,tuple(row));}
const E=[...expected.values()];
ok("all actual candidate tuples equal independent composition",equal(canonical(C.leaves),canonical(E)));
ok("all full-plan candidate tuples equal composition",equal(canonical(P.expected_leaves),canonical(E)));
let preserved=0;const replacements=[],additions=[],deletions=[];
for(const [path,old] of bm){const now=cm.get(path);if(!now)deletions.push(path);else if(equal(old,now))preserved++;else replacements.push({path,before:old,after:now});}
for(const [path,row]of cm)if(!bm.has(path))additions.push(row);
ok("exact counts",bm.size===7512&&cm.size===7517&&preserved===7509&&replacements.length===3&&additions.length===5&&deletions.length===0);
ok("plan count claims",P.preserved_leaves===preserved&&P.replacements===3&&P.additions===5&&P.deletions===0);
for(const f of M.files){ok("candidate source "+f.path,cm.get(f.path)?.sha===f.candidate.git_blob);if(f.baseline)ok("actual reviewed source baseline "+f.path,bm.get(f.path)?.sha===f.baseline.git_blob);else ok("new source absent from parent "+f.path,!bm.has(f.path));}
function reencode(rows){
 const root={nodes:new Map()},dirs={};
 for(const row of rows){let n=root;const parts=row.path.split("/");for(let i=0;i<parts.length-1;i++){let next=n.nodes.get(parts[i]);if(!next){next={nodes:new Map()};n.nodes.set(parts[i],next);}if(!next.nodes)throw Error("directory/file conflict");n=next;}const name=parts[parts.length-1];if(n.nodes.has(name))throw Error("duplicate path");n.nodes.set(name,{leaf:row});}
 function encode(n,path){
  const entries=[];
  for(const [name,child] of n.nodes){const directory=!!child.nodes;const sha=directory?encode(child,path?path+"/"+name:name):child.leaf.sha;entries.push({name,sha,mode:directory?"40000":child.leaf.mode,key:H.utf8(name+(directory?"/":""))});}
  entries.sort((a,b)=>{const n=Math.min(a.key.length,b.key.length);for(let i=0;i<n;i++)if(a.key[i]!==b.key[i])return a.key[i]-b.key[i];return a.key.length-b.key.length;});
  const bytes=[];for(const e of entries){bytes.push(...H.utf8(e.mode+" "+e.name+"\0"));for(let i=0;i<40;i+=2)bytes.push(parseInt(e.sha.slice(i,i+2),16));}
  const sha=H.object("tree",bytes);dirs[path]=sha;return sha;
 }
 return{root:encode(root,""),directories:dirs};
}
const oldTree=reencode(B.leaves),newTree=reencode(E);
function allDirs(label,rebuilt,actual,planned){
 const names=Object.keys(rebuilt).sort(),actualNames=Object.keys(actual).sort(),planNames=Object.keys(planned).sort();
 ok("all directory paths "+label,equal(names,actualNames)&&equal(names,planNames));
 let matched=0;for(const path of names){if(rebuilt[path]!==actual[path]||rebuilt[path]!==planned[path])throw Error("directory hash "+label+" "+path);matched++;}
 ok("all 941 directory hashes "+label,matched===941);return matched;
}
allDirs("base",oldTree.directories,B.directories,P.base_directories);
allDirs("candidate",newTree.directories,C.directories,P.expected_directories);
ok("base root hash",oldTree.root===P.base_tree);
ok("candidate root hash",newTree.root===P.candidate_tree);
const protectedAreas={};
for(const prefix of ["addon/src/main/","addon/src/gameTest/",".github/workflows/"]){let count=0;for(const [path,row] of bm)if(path.startsWith(prefix)){if(!equal(row,cm.get(path)))throw Error("protected area "+path);count++;}protectedAreas[prefix]=count;ok("all prior "+prefix+" tuples preserved",count>0);}
ok("20 existing workflows",protectedAreas[".github/workflows/"]===20);
ok("2654 main leaves",protectedAreas["addon/src/main/"]===2654);
ok("308 gameTest leaves",protectedAreas["addon/src/gameTest/"]===308);
ok("no prior runtime claim",P.native_acceptance===false&&P.ref_actions===0&&P.original_requests===0);
ok("intended branch",P.proposed_branch==="diagnostic/phase6-journey-vehicle-ticking-observation-20261205");
return{schema:1,kind:"independent_full_vehicle_witness_tree_composition_proof",passed:true,checks_passed:checks.length,checks,candidate:CC.data.sha,candidate_tree:newTree.root,ordered_parents:CC.data.parents.map(x=>x.sha),base:BC.data.sha,base_tree:oldTree.root,base_ordered_parents:BC.data.parents.map(x=>x.sha),counts:{base_leaves:bm.size,candidate_leaves:cm.size,base_directories:Object.keys(oldTree.directories).length,candidate_directories:Object.keys(newTree.directories).length,preserved,replacements:replacements.length,additions:additions.length,deletions:deletions.length},exact_replacements:replacements,exact_additions:additions,protected_areas:protectedAreas,source_map:H.identity(sourceMapText),manifest:H.identity(manifestText),workflow:H.identity(wrapperText),fresh_api_json_identities:{base_commit:BC.raw_json_identity,candidate_commit:CC.raw_json_identity,base_tree:B.raw_json_identity,candidate_tree:C.raw_json_identity},api_identity_scope:"Identities identify the full freshly read API JSON texts; tree JSON bodies are not claimed separately uploaded by this peer. Full authenticated plan retains every tuple/directory map; actual APIs were compared completely. All directories were independently re-encoded with mode40000, UTF8 Git byte ordering and raw20-byte SHA entries.",scope:"Concrete tree/parent/source composition only, not native qualification. No ref, launch, original log/artifact, native runtime or JVM call."};
})