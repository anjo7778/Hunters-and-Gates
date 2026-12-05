async function composeCandidate(o){
const U=eval("("+load("p6.unpack_src")+")"),H=eval(load("p6.git_helpers").raw),save=eval("("+load("p6.save_src")+")"),repo="anjo7778/Hunters-and-Gates",api="https://api.github.com/repos/"+repo;
const parse=r=>{let v=U(r);return typeof v.content==="string"?JSON.parse(v.content):v;};
const CP13_PREFIX="docs/evidence/phase6-rail-authority-and-recovered-originals-20261205/";
const PARENT_COMMIT="682c65f1b5ffbb3500d5eb33261ba314f9a913fc",PARENT_TREE="bde54aec38113ba5c35ef8b5ba4e6b66d6fbeaf5",PARENT_PARENT="1e3567f3a65934cd07c76aa8c74f1759e95d120e";
const PROJECTION={size_bytes:2272403,sha256:"bcdbbfadf4091d3e1bc552b1226c3fea4f13258993e8d2abde2553d5702ec48d",git_blob:"124b568f6f84e7c46afc36545c3472b26d2f1812"};
const READER_BLOB="cc1ec3ec41977d7e23a5f573e48f1d7bf431bf84";
if(o.baseCommit!==PARENT_COMMIT||o.baseTree!==PARENT_TREE||JSON.stringify(o.expectedBaseParents)!==JSON.stringify([PARENT_PARENT]))throw Error("fixed CP13 parent");
if(typeof o.prefix!=="string"||!o.prefix.startsWith("p6.cp13.")||load(o.prefix+".execution_started")!==undefined)throw Error("fresh CP13 execution namespace required");
if(!Array.isArray(o.changes)||o.changes.length===0||o.changes.some(c=>c.beforeSha!==null||!c.path.startsWith(CP13_PREFIX)))throw Error("CP13 evidence additions only");
for(const name of ["utf8","sha256","blob","treeInfo"])if(typeof H[name]!=="function")throw Error("reviewed Git helper "+name);
const identify=raw=>({size_bytes:H.utf8(raw).length,sha256:H.sha256(H.utf8(raw)),git_blob:H.blob(raw)});
const projectionRaw=load(o.parentProjectionKey),readerSource=load(o.partitionReaderKey);
if(typeof projectionRaw!=="string"||JSON.stringify(identify(projectionRaw))!==JSON.stringify(PROJECTION))throw Error("exact retained parent projection required");
if(typeof readerSource!=="string"||H.blob(readerSource)!==READER_BLOB)throw Error("exact reviewed partition reader required");
const projection=JSON.parse(projectionRaw);
if(projection.schema!==1||projection.kind!=="complete_actual_partitioned_tree_vector"||projection.complete!==true||projection.tree!==PARENT_TREE||projection.computed_root!==PARENT_TREE||projection.partition_reader!==READER_BLOB||!Array.isArray(projection.leaves)||projection.leaf_count!==projection.leaves.length||projection.directory_count!==Object.keys(projection.directories).length)throw Error("retained parent projection envelope");
store(o.prefix+".execution_started",{parent:PARENT_COMMIT,parent_tree:PARENT_TREE,projection:PROJECTION,partition_reader:READER_BLOB,automatic_restart:false});
async function saveDocument(key,raw,kind){
 const identity=identify(raw);
 if(identity.size_bytes<=4500000){await save(key,raw);if(load(key).identity.git_blob!==identity.git_blob)throw Error("saved document identity");return{identity,full_readback:true,chunk_reconstruction_verified:false,transport:null};}
 const response=await tools.mcp__codex_apps__github_create_blob({repository_full_name:repo,content:raw,encoding:"utf-8"});
 store(key+".create_response",response);
 const created=U(response);if(response.isError||created.sha!==identity.git_blob)throw Error("large document create identity");
 const parts=[];let at=0,byteOffset=0,reassembled="";
 while(at<raw.length){
  let end=at,bytes=0;
  while(end<raw.length){const first=raw.charCodeAt(end),paired=first>=0xd800&&first<=0xdbff&&end+1<raw.length&&raw.charCodeAt(end+1)>=0xdc00&&raw.charCodeAt(end+1)<=0xdfff;const width=paired?2:1,n=paired?4:first<0x80?1:first<0x800?2:3;if(bytes+n>262144)break;bytes+=n;end+=width;}
  if(end===at)throw Error("chunk progress");
  const part=raw.slice(at,end),partKey=key+".part."+String(parts.length).padStart(4,"0");
  if(H.utf8(part).length>262144)throw Error("chunk byte bound");
  await save(partKey,part);
  const saved=load(partKey),readback=typeof saved.raw==="string"?saved.raw:saved.content;
  if(readback!==part||saved.identity.git_blob!==H.blob(part))throw Error("chunk full readback");
  parts.push({index:parts.length,utf16_start:at,utf16_end:end,byte_start:byteOffset,identity:saved.identity});
  reassembled+=readback;byteOffset+=H.utf8(readback).length;at=end;
 }
 if(reassembled!==raw||JSON.stringify(identify(reassembled))!==JSON.stringify(identity))throw Error("whole chunk reconstruction");
 const manifest={schema:1,kind:"lossless_large_text_document_chunks",document_kind:kind,whole_identity:identity,whole_blob_created:true,direct_whole_blob_readback:false,maximum_chunk_bytes:262144,parts,whole_reconstructed_from_full_chunk_readbacks:true};
 await save(key+".chunk_manifest",JSON.stringify(manifest,null,2)+"\n");
 const transport=load(key+".chunk_manifest").identity;
 store(key,{raw,identity,sha:identity.git_blob,full_readback:false,chunk_reconstruction_verified:true,transport});
 return{identity,full_readback:false,chunk_reconstruction_verified:true,transport};
}
async function freshCommit(sha,label){
 const request={url:api+"/git/commits/"+sha,sha,label};
 store(o.prefix+"."+label+".intent",request);
 const response=await tools.mcp__codex_apps__github_fetch({url:request.url});
 store(o.prefix+"."+label+".raw_response",response);
 let value,error=null;try{value=parse(response);if(response.isError||!value||value.sha!==sha||!Array.isArray(value.parents)||!value.tree)throw Error("incomplete commit metadata");}catch(e){error=String(e);}
 await saveDocument(o.prefix+"."+label+".receipt",JSON.stringify({schema:1,request,response,parsed_identity_valid:error===null,error})+"\n","complete_commit_metadata_response");
 if(error!==null)throw Error(error);
 return value;
}
const bc=await freshCommit(o.baseCommit,"base_commit");store(o.prefix+".base_commit",bc);
if(bc.sha!==o.baseCommit||bc.tree.sha!==o.baseTree||JSON.stringify(bc.parents.map(x=>x.sha))!==JSON.stringify(o.expectedBaseParents))throw Error("base metadata");
const vectorTree=v=>({sha:v.tree,truncated:false,tree:[...v.leaves,...Object.entries(v.directories).filter(([path])=>path!=="").map(([path,sha])=>({path,mode:"040000",type:"tree",sha}))]});
const bt=vectorTree(projection);
const flat=t=>t.tree.filter(x=>x.type!=="tree").map(({path,mode,type,sha})=>({path,mode,type,sha})).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
const verifyDirs=(tree,leaves)=>{const d=H.treeInfo(leaves);if(d.root!==tree.sha||Object.keys(d.directories).length!==tree.tree.filter(x=>x.type==="tree").length+1)throw Error("whole root/directories count");for(const e of tree.tree.filter(x=>x.type==="tree"))if(d.directories[e.path]!==e.sha)throw Error("directory "+e.path);return d;};
const base=flat(bt),bd=verifyDirs(bt,base),byPath=new Map(base.map(x=>[x.path,x]));
if(new Set(o.changes.map(x=>x.path)).size!==o.changes.length)throw Error("duplicate change");
for(const c of o.changes){if(c.mode!=="100644"||c.type!=="blob"||!/^[a-f0-9]{40}$/.test(c.sha))throw Error("declared tuple");const old=byPath.get(c.path);if(c.beforeSha===null){if(old)throw Error("addition exists "+c.path);}else if(!old||old.sha!==c.beforeSha||old.mode!==c.mode||old.type!==c.type)throw Error("original mismatch "+c.path);byPath.set(c.path,{path:c.path,mode:c.mode,type:c.type,sha:c.sha});}
const expected=[...byPath.values()].sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0),ed=H.treeInfo(expected),tuples=o.changes.map(({path,mode,type,sha})=>({path,mode,type,sha}));
let createdTree=null,stagedTree=bt.sha;const stagedLeaves=new Map(base.map(x=>[x.path,x])),batchReceipts=[];
for(let offset=0;offset<tuples.length;offset+=200){
 const batch=tuples.slice(offset,offset+200);for(const row of batch)stagedLeaves.set(row.path,row);
 const expectedStage=H.treeInfo([...stagedLeaves.values()]).root;
 const response=U(await tools.mcp__codex_apps__github_create_tree({repository_full_name:repo,base_tree_sha:stagedTree,tree_elements:batch}));
 store(o.prefix+".tree_batch_response."+String(batchReceipts.length).padStart(3,"0"),response);
 if(response.sha!==expectedStage)throw Error("incremental create_tree did not return the exact expected root at offset "+offset+": "+String(response.error||response.sha));
 const receipt={schema:1,kind:"incremental_exact_tree_batch",offset,count:batch.length,base_tree:stagedTree,expected_tree:expectedStage,actual_tree:response.sha,complete_creation_response:response,exact_expected_root:true,ref_actions:0};
 await save(o.prefix+".tree_batch."+String(batchReceipts.length).padStart(3,"0"),JSON.stringify(receipt,null,2)+"\n");
 batchReceipts.push({offset,count:batch.length,base_tree:stagedTree,tree:response.sha,receipt:load(o.prefix+".tree_batch."+String(batchReceipts.length).padStart(3,"0")).identity});
 stagedTree=response.sha;createdTree=response;
}
store(o.prefix+".created_tree",createdTree);if(!createdTree||createdTree.sha!==ed.root)throw Error("created root");
await save(o.prefix+".incremental_tree_receipts",JSON.stringify({schema:1,kind:"complete_incremental_tree_creation_receipts",base_tree:bt.sha,final_tree:ed.root,maximum_batch_leaves:200,total_leaves:tuples.length,batches:batchReceipts,all_expected_intermediate_roots_exact:true,ref_actions:0},null,2)+"\n");
o.bindings={...o.bindings,incremental_tree_creation:load(o.prefix+".incremental_tree_receipts").identity};
const createdCommit=U(await tools.mcp__codex_apps__github_create_commit({repository_full_name:repo,tree_sha:ed.root,parent_sha:bc.sha,message:o.message}));store(o.prefix+".created_commit",createdCommit);
const partitionConfig={repository:repo,roots:[{label:"parent",tree:bt.sha},{label:"candidate",tree:ed.root}],purpose:"CP13 complete metadata via bounded immutable subtrees; never request either whole recursive root."};
const partitionRecords=new Map();let partitionResult=null,partitionError=null,partitionReceipt=null;
async function cachePartition(number,event){
 const recordKey=String(number).padStart(4,"0")+":"+event.phase,key=o.prefix+".partition.request."+recordKey;
 if(partitionRecords.has(recordKey)||load(key)!==undefined)throw Error("partition receipt overwrite");
 partitionRecords.set(recordKey,event);store(key,event);
}
async function readActualPartition(){
 try{partitionResult=await (eval(readerSource))(partitionConfig,args=>tools.mcp__codex_apps__github_fetch(args),cachePartition,H);return partitionResult;}
 catch(error){partitionError=String(error);throw error;}
 finally{
  const records=[...partitionRecords.entries()].sort((a,b)=>a[0]<b[0]?-1:a[0]>b[0]?1:0).map(([key,event])=>({key,...event}));
  partitionReceipt=await saveDocument(o.prefix+".partition.complete_responses",JSON.stringify({schema:1,kind:"complete_CP13_partition_metadata_responses",reader_blob:READER_BLOB,config:partitionConfig,records,reader_complete:partitionResult!==null,error:partitionError,summary:partitionResult?{receipts:partitionResult.receipts,requests:partitionResult.requests,limits:partitionResult.limits,roots:partitionResult.roots.map(({label,tree,computed_root,leaf_count,directory_count})=>({label,tree,computed_root,leaf_count,directory_count}))}:null,ref_actions:0,original_requests:0})+"\n","complete_partition_metadata_responses");
 }
}
const actual=await Promise.allSettled([freshCommit(createdCommit.sha,"candidate_commit"),readActualPartition()]);
for(const r of actual)if(r.status!=="fulfilled")throw Error("candidate actual metadata "+String(r.reason));
const cc=actual[0].value,partition=actual[1].value;store(o.prefix+".actual_commit",cc);
if(partition.kind!=="complete_partitioned_tree_metadata_read_v1"||partition.roots.length!==2||partition.requests>512)throw Error("partition result envelope");
const actualParent=partition.roots.find(x=>x.label==="parent"),actualCandidate=partition.roots.find(x=>x.label==="candidate");
if(!actualParent||!actualCandidate||actualParent.tree!==bt.sha||actualCandidate.tree!==ed.root)throw Error("partition roots");
const actualBaseTree=vectorTree(actualParent),actualBase=flat(actualBaseTree),actualBaseDirs=verifyDirs(actualBaseTree,actualBase);
if(JSON.stringify(actualBase)!==JSON.stringify(base)||Object.keys(actualBaseDirs.directories).length!==Object.keys(bd.directories).length||!Object.entries(bd.directories).every(([path,sha])=>actualBaseDirs.directories[path]===sha))throw Error("fresh partition parent differs from retained projection");
const ct=vectorTree(actualCandidate);
if(cc.sha!==createdCommit.sha||cc.tree.sha!==ed.root||JSON.stringify(cc.parents.map(x=>x.sha))!==JSON.stringify([bc.sha])||ct.sha!==ed.root||ct.truncated)throw Error("candidate metadata");
o.bindings={...o.bindings,retained_parent_projection:PROJECTION,base_commit_metadata:load(o.prefix+".base_commit.receipt").identity,candidate_commit_metadata:load(o.prefix+".candidate_commit.receipt").identity,partitioned_metadata:partitionReceipt};
const got=flat(ct),gd=verifyDirs(ct,got);if(JSON.stringify(got)!==JSON.stringify(expected))throw Error("complete actual candidate tuple mismatch");
const changed=new Set(o.changes.map(x=>x.path)),preserved=base.filter(x=>!changed.has(x.path));
const counts={base_leaves:base.length,candidate_leaves:got.length,base_directories:Object.keys(bd.directories).length,candidate_directories:Object.keys(gd.directories).length,preserved:preserved.length,replacements:o.changes.filter(x=>x.beforeSha!==null).length,additions:o.changes.filter(x=>x.beforeSha===null).length,deletions:0};
const plan={schema:2,leaf_tuple_format:"complete_git_tuple_arrays_v1",leaf_tuple_columns:["path","mode","type","sha"],kind:o.kind,base_commit:bc.sha,base_tree:bc.tree.sha,base_ordered_parents:bc.parents.map(x=>x.sha),candidate_commit:cc.sha,candidate_tree:cc.tree.sha,ordered_parents:cc.parents.map(x=>x.sha),proposed_branch:o.branch,workflow_path:o.workflow,base_leaves:base.map(x=>[x.path,x.mode,x.type,x.sha]),expected_leaves:expected.map(x=>[x.path,x.mode,x.type,x.sha]),base_directories:bd.directories,expected_directories:gd.directories,changes:o.changes.map(c=>({path:c.path,mode:c.mode,type:c.type,before_sha:c.beforeSha,sha:c.sha})),counts,bindings:o.bindings,all_actual_leaf_tuples_and_directories_verified:true,ref_actions:0,original_requests:0,native_acceptance:false,scope:o.scope};
const fullPlanPersistence=await saveDocument(o.prefix+".full_plan",JSON.stringify(plan)+"\n","complete_CP13_candidate_plan");
await save(o.prefix+".root_tree_proof",JSON.stringify({schema:1,kind:"root_complete_actual_candidate_tree_proof",candidate_commit:cc.sha,candidate_tree:cc.tree.sha,ordered_parents:cc.parents.map(x=>x.sha),base_commit:bc.sha,base_tree:bc.tree.sha,base_ordered_parents:bc.parents.map(x=>x.sha),full_plan:load(o.prefix+".full_plan").identity,full_plan_persistence:fullPlanPersistence,leaf_tuple_format:plan.leaf_tuple_format,leaf_tuple_columns:plan.leaf_tuple_columns,counts,declared_changes:plan.changes,all_actual_APIs_complete:true,every_leaf_tuple_compared:true,every_directory_and_root_reencoded:true,every_undeclared_leaf_unchanged:true,ref_actions:0,original_requests:0,native_acceptance:false,scope:o.scope},null,2)+"\n");
return{prefix:o.prefix,commit:cc.sha,tree:cc.tree.sha,counts,plan:load(o.prefix+".full_plan").identity,rootProof:load(o.prefix+".root_tree_proof").sha};
}