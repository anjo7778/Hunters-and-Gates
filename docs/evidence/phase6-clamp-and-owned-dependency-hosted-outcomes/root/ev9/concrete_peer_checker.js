function checkCP9ActualTrees(H,I){
"use strict";
let checks=0;const groups={};function ok(g,n,v){checks++;groups[g]=(groups[g]||0)+1;if(!v)throw Error(g+": "+n);}
const A=I.additions,INDEX=I.index,base=I.baseTree,candidate=I.candidateTree,B=I.baseCommit,C=I.candidateCommit;
const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const canonical=rows=>rows.map(tuple).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
ok("identity","addition map full body",H.blob(I.additionsRaw)==="48294e6ed0a42b6a47cc5011eb12283b3d349a90");
ok("identity","INDEX full body",H.blob(I.indexRaw)==="d12bc1fc4945c466ce6bf9ed3b2c495f136161f2");
ok("identity","README full body",H.blob(I.readme)==="21f2ad62b73ad56d272a94936525874cb315420a");
ok("scope","exact parent",B.sha==="4716ba728a5fce0fd4668962c9a415020f6e5856"&&B.tree.sha==="c4ca1e5d4643731b688a44aa26ae943f89a4a1a4");
ok("scope","exact candidate",C.sha==="f3eedea4032c66d25ece204d203d94562146e706"&&C.tree.sha==="f3bfd51b266c64313ba1faf6712b4c624fa1f4a4");
ok("scope","actual sole ordered parent",C.parents.length===1&&C.parents[0].sha===B.sha);
ok("scope","map parent",A.base_evidence_head===B.sha&&INDEX.base_evidence_head===B.sha);
ok("scope","frozen complete false",A.phase6_complete===false&&INDEX.phase6_complete===false&&A.frozen_at_utc===INDEX.frozen_at_utc);
ok("scope","single unavailable plan no identity claim",I.planFetch.requests===1&&I.planFetch.verified_full_body===false&&I.planFetch.retry===false);
const treeResults=[];
for(const [role,t,commit,wantLeaves,wantDirs]of [["base",base,B,9894,1322],["candidate",candidate,C,10202,1378]]){
 ok("complete_api",role+" exact root and not truncated",t.truncated===false&&t.sha===commit.tree.sha&&Array.isArray(t.tree));
 const seen=new Set();for(const row of t.tree){ok("complete_api",role+" unique path",!seen.has(row.path));seen.add(row.path);ok("complete_api",role+" sane path",typeof row.path==="string"&&row.path.length>0&&!row.path.startsWith("/")&&!row.path.split("/").some(x=>!x||x==="."||x==="..")&&!row.path.includes("\0"));ok("complete_api",role+" valid SHA",/^[0-9a-f]{40}$/.test(row.sha));ok("complete_api",role+" native type/mode",(row.type==="tree"&&row.mode==="040000")||(row.type==="blob"&&["100644","100755","120000"].includes(row.mode))||(row.type==="commit"&&row.mode==="160000"));}
 const leaves=t.tree.filter(x=>x.type!=="tree"),dirs=t.tree.filter(x=>x.type==="tree"),encoded=H.treeInfo(leaves);
 ok("counts",role+" leaves",leaves.length===wantLeaves);
 ok("counts",role+" directory count",dirs.length+1===wantDirs&&Object.keys(encoded.directories).length===wantDirs);
 ok("tree_encoding",role+" root",encoded.root===t.sha&&encoded.directories[""]===t.sha);
 for(const d of dirs)ok("tree_encoding",role+" every actual directory",encoded.directories[d.path]===d.sha);
 const actualDirSet=new Set(["",...dirs.map(x=>x.path)]);for(const p of Object.keys(encoded.directories))ok("tree_encoding",role+" no unlisted inferred directory",actualDirSet.has(p));
 treeResults.push({role,root:encoded.root,leaves:leaves.length,directories_including_root:wantDirs,complete_recursive_response:t.response_identity,canonical_leaf_tuple_identity:H.identity(JSON.stringify(canonical(leaves))+"\n"),canonical_directory_identity:H.identity(JSON.stringify(Object.entries(encoded.directories).sort((a,b)=>a[0]<b[0]?-1:a[0]>b[0]?1:0))+"\n")});
}
const before=base.tree.filter(x=>x.type!=="tree"),after=candidate.tree.filter(x=>x.type!=="tree"),beforeMap=new Map(before.map(x=>[x.path,x])),afterMap=new Map(after.map(x=>[x.path,x]));
ok("additions","exact308 tuples and files",A.tree_elements.length===308&&A.files.length===308&&A.payload_file_count===306);
ok("additions","unique map paths",new Set(A.tree_elements.map(x=>x.path)).size===308&&new Set(A.files.map(x=>x.path)).size===308);
const expected=before.map(tuple),addPaths=new Set();
for(const added of A.tree_elements){
 const files=A.files.filter(x=>x.path===added.path);
 ok("additions","docs evidence only",added.path.startsWith("docs/evidence/")&&added.mode==="100644"&&added.type==="blob");
 ok("additions","not replacement",!beforeMap.has(added.path));
 ok("additions","actual tuple",afterMap.has(added.path)&&eq(tuple(afterMap.get(added.path)),tuple(added)));
 ok("additions","file metadata joins exact tuple",files.length===1&&eq(tuple(files[0]),tuple(added))&&Number.isSafeInteger(files[0].size_bytes)&&files[0].size_bytes>=0&&/^[0-9a-f]{64}$/.test(files[0].sha256));
 ok("additions","actual byte size",afterMap.get(added.path).size===files[0].size_bytes);
 expected.push(tuple(added));addPaths.add(added.path);
}
let preserved=0,removed=0,replaced=0;for(const x of before){const y=afterMap.get(x.path);if(!y)removed++;else if(!eq(tuple(x),tuple(y)))replaced++;else preserved++;ok("preservation","every existing tuple",!!y&&eq(tuple(x),tuple(y)));}
ok("preservation","all9894 exact0delete0replace",preserved===9894&&removed===0&&replaced===0);
ok("composition","complete expected tuple array",eq(canonical(expected),canonical(after)));
const extra=after.filter(x=>!beforeMap.has(x.path));ok("composition","exact additive set",extra.length===308&&extra.every(x=>addPaths.has(x.path)));
const encodedExpected=H.treeInfo(expected);
ok("composition","composed root exactly actual candidate",encodedExpected.root===candidate.sha);
ok("composition","composed every actual directory",candidate.tree.filter(x=>x.type==="tree").every(x=>encodedExpected.directories[x.path]===x.sha));
ok("inventory","INDEX307 excludes only itself",INDEX.files.length===307&&INDEX.indexed_file_count===307&&INDEX.all_additions_count_including_index===308&&INDEX.indexed_payload_count===306&&INDEX.indexed_readme_count===1&&INDEX.excludes.length===1);
const ixRows=A.files.filter(x=>x.sha===H.blob(I.indexRaw)),readRows=A.files.filter(x=>x.sha===H.blob(I.readme));
ok("inventory","exact actual INDEX and README identity",ixRows.length===1&&readRows.length===1&&ixRows[0].path===INDEX.excludes[0].path&&ixRows[0].size_bytes===H.utf8(I.indexRaw).length&&ixRows[0].sha256===H.identity(I.indexRaw).sha256&&readRows[0].size_bytes===H.utf8(I.readme).length&&readRows[0].sha256===H.identity(I.readme).sha256);
const indexMap=new Map(INDEX.files.map(x=>[x.path,x]));ok("inventory","unique index paths",indexMap.size===307&&!indexMap.has(ixRows[0].path));
for(const f of A.files.filter(x=>x.path!==ixRows[0].path)){const q=indexMap.get(f.path);ok("inventory","every INDEX metadata row exact",!!q&&eq(f,q));}
ok("inventory","total addition bytes",A.total_bytes===A.files.reduce((n,f)=>n+f.size_bytes,0));
ok("inventory","unique contents count",A.unique_blob_count===new Set(A.files.map(x=>x.sha)).size);
ok("scope","evidence only warning",I.readme.includes("not a production integration branch")&&I.readme.includes("Phase 6 remains incomplete.")&&I.readme.includes("114-byte tool error")&&I.readme.includes("not native evidence"));
return{schema:1,kind:"independent_checkpoint9_actual_complete_tree_composition_peer",passed:true,checks,groups,base_commit:B.sha,base_tree:B.tree.sha,candidate_commit:C.sha,candidate_tree:C.tree.sha,ordered_candidate_parents:C.parents.map(x=>x.sha),actual_trees:treeResults,change_counts:{preserved,replacements:replaced,deletions:removed,additions:extra.length},all_additions_under:"docs/evidence/",full_plan_scope:I.planFetch,alternative_basis:"Explicit root-authorized complete actual immutable parent/candidate recursive API responses plus independently fetched/rehashed exact308-addition map; no full-plan body hash is claimed.",inputs:{additions:H.identity(I.additionsRaw),index:H.identity(I.indexRaw),readme:H.identity(I.readme),base_commit_response:H.identity(I.baseCommitRaw),candidate_commit_response:H.identity(I.candidateCommitRaw)},document_counts:{payload:306,readme:1,index:1,total:308,unique_blob_count:A.unique_blob_count,total_bytes:A.total_bytes,frozen_at_utc:A.frozen_at_utc},limits:["Complete tree composition and identity review only; underlying native/evidence meanings are not rerun or independently requalified here.","All old source/workflow/runtime leaves are preserved. Inherited non-document differences remain and this evidence branch is not a production integration branch.","All308 added Git blob IDs and sizes are bound to the actual candidate and exact addition/INDEX metadata. This reviewer did not freshly reread every payload body or assert every supplied payload SHA256 from independent body reads.","Full-plan request returned Transport closed; no retry, full-plan body comparison or inferred full-plan hash verification.","No original log/artifact/JAR, native operation, execution or ref change."]};
}
