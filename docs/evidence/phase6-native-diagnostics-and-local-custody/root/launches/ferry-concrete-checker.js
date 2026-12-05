(function(){
"use strict";
function verify(input,G){
const checks=[];function ok(name,value,details){checks.push({name,pass:!!value,...(details===undefined?{}:{details})});if(!value)throw Error("TREE_PEER_FAILED: "+name);}
const c="f17427ed6250b529999c92a4d1f3759df0da42cc",p="dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c",ct="98981e0c4dbefb08c1ad7bbca6f33783a4abe552",pt="4186f83a48a7523bc63bda990b9959c6bb7f53c4";
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const ordered=xs=>xs.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
function map(xs){const m={};for(const x of xs){if(Object.hasOwn(m,x.path))throw Error("Duplicate path "+x.path);m[x.path]=tuple(x);}return m;}
function sameLeaves(a,b){const aa=ordered(a),bb=ordered(b);return eq(aa,bb);}
function dirMap(tree){const m={"":tree.sha};for(const e of tree.tree)if(e.type==="tree"){if(Object.hasOwn(m,e.path))throw Error("Duplicate directory");m[e.path]=e.sha;}return m;}
function mapMismatch(a,b){const keys=[...new Set([...Object.keys(a),...Object.keys(b)])].sort();return keys.filter(k=>a[k]!==b[k]).map(k=>({path:k,left:a[k]??null,right:b[k]??null}));}
const plan=input.plan;ok("plan immutable full bytes",eq(input.plan_identity,{size_bytes:3279987,sha256:"180f7874c3d5172c55cde795952873a8d57356f67b5f71bcd5d56ded07834153",git_blob:"ddd6370beed83567c6c75d576517e6737fe2dce9"}));
ok("candidate commit ID",input.candidate_commit.sha===c);ok("candidate commit tree",input.candidate_commit.tree.sha===ct);ok("candidate sole ordered parent",eq(input.candidate_commit.parents.map(x=>x.sha),[p]));
ok("parent commit ID",input.parent_commit.sha===p);ok("parent commit tree",input.parent_commit.tree.sha===pt);ok("parent sole ordered parent",eq(input.parent_commit.parents.map(x=>x.sha),["b0c9d0e12c1b2c04067f71e6339641b45fa64a17"]));
ok("plan source parent/tree",plan.base_commit===p&&plan.base_tree===pt);ok("plan candidate/tree",plan.candidate_commit===c&&plan.candidate_tree===ct);ok("plan candidate ordered parents",eq(plan.ordered_parents,[p]));ok("plan base ordered parents",eq(plan.base_ordered_parents,input.parent_commit.parents.map(x=>x.sha)));
const out={};
for(const role of ["parent","candidate"]){
const tr=input[role+"_tree"],sha=role==="parent"?pt:ct;ok(role+" complete recursive API",tr.sha===sha&&tr.truncated===false&&Array.isArray(tr.tree));
const leaves=tr.tree.filter(x=>x.type!=="tree").map(tuple),dm=dirMap(tr);const lm=map(leaves);ok(role+" leaf count",leaves.length===(role==="parent"?7508:7509));ok(role+" directory count",Object.keys(dm).length===941);
const expected=role==="parent"?plan.base_leaves:plan.expected_leaves,expectedDirs=role==="parent"?plan.base_directories:plan.expected_directories;
ok(role+" all actual leaf tuples equal full plan",sameLeaves(leaves,expected));ok(role+" all actual directory hashes equal full plan",mapMismatch(dm,expectedDirs).length===0);
const rebuilt=G.treeInfo(leaves);ok(role+" recomputed root",rebuilt.root===sha);const differences=mapMismatch(rebuilt.directories,dm);ok(role+" all recomputed directory hashes equal actual API",differences.length===0,{directories_checked:Object.keys(dm).length,mismatches:differences});
out[role]={leaves:leaves.length,directories:Object.keys(dm).length,leaf_tuple_identity:G.identity(JSON.stringify(ordered(leaves))+"\n"),directory_tuple_identity:G.identity(JSON.stringify(Object.entries(dm).sort((a,b)=>a[0]<b[0]?-1:a[0]>b[0]?1:0))+"\n"),root:rebuilt.root,plan_leaf_mismatches:0,plan_directory_mismatches:0,recomputed_directory_mismatches:0};out[role+"_map"]=lm;
}
const before=out.parent_map,after=out.candidate_map,add=[],replace=[],remove=[],preserved=[];
for(const [path,x]of Object.entries(before)){const y=after[path];if(!y)remove.push(x);else if(!eq(x,y))replace.push({before:x,after:y});else preserved.push(x);}
for(const [path,x]of Object.entries(after))if(!before[path])add.push(x);
const expectedSource={path:"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java",mode:"100644",type:"blob",sha:"9c03297a85015a7ebb4d254cb79bd24179e1bca1"};
const expectedWrapper={path:".github/workflows/phase6-ferry-current-origin-visit.yml",mode:"100644",type:"blob",sha:"8057afe49d5bb603e617de1fa3bef07c7e42ff2a"};
ok("exact sole source replacement",replace.length===1&&eq(replace[0].after,expectedSource)&&replace[0].before.sha==="06401be5cef3dd683d76f5e42554ac73b7f3319e"&&replace[0].before.mode==="100644"&&replace[0].before.type==="blob");
ok("exact sole new wrapper",add.length===1&&eq(add[0],expectedWrapper));ok("no deletion",remove.length===0);ok("all other 7507 leaves preserved",preserved.length===7507);
ok("plan exact two changes",sameLeaves(plan.changes,[expectedSource,expectedWrapper]));
const expectedApplied=Object.values(before).filter(x=>x.path!==expectedSource.path).concat([expectedSource,expectedWrapper]);ok("independent exact two-change reconstruction equals actual",sameLeaves(expectedApplied,Object.values(after)));
const expectedInfo=G.treeInfo(expectedApplied);ok("independent two-change root equals actual candidate",expectedInfo.root===ct);ok("independent two-change all directory hashes equal actual candidate",mapMismatch(expectedInfo.directories,dirMap(input.candidate_tree)).length===0);
ok("source bytes independently rehash",G.identity(input.source).git_blob===expectedSource.sha);ok("wrapper bytes independently rehash",G.identity(input.wrapper).git_blob===expectedWrapper.sha);
const oldWorkflows=Object.values(before).filter(x=>x.path.startsWith(".github/workflows/"));ok("every preexisting workflow preserved",oldWorkflows.every(x=>eq(x,after[x.path])));
delete out.parent_map;delete out.candidate_map;
return {schema:1,kind:"independent_complete_ferry_current_origin_visit_tree_proof",checks_passed:checks.length,checks,plan:input.plan_identity,candidate_commit:c,candidate_tree:ct,ordered_parents:[p],actual:out,changes:{preserved:preserved.length,replacements:replace,additions:add,deletions:remove},existing_workflows_preserved:oldWorkflows.length,scope:"Fresh complete actual parent/candidate commit and recursive tree APIs; full plan bytes authenticated; every leaf/mode/type/SHA tuple and every directory hash including root compared and independently Git-reencoded. No branch/ref state, native execution or runtime acceptance claimed."};
}
return {verify};
})()