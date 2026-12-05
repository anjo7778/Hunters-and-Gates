(async function readPartitionedTrees(config,fetchGit,cacheRaw,H){
 const repo="https://api.github.com/repos/anjo7778/Hunters-and-Gates";
 if(config.repository!=="anjo7778/Hunters-and-Gates"||config.roots.length!==2)throw Error("fixed repository/two roots required");
 const containers=new Set(["","docs","docs/evidence","addon","addon/src"]);
 const forbidden=new Set(config.roots.map(r=>r.tree));
 const nodes=new Map(),receipts=[],queue=[];let active=0,ordinal=0;
 const maxRequests=512,maxParallel=4,maxContentBytes=2000000,maxEntries=8000;
 const validSha=s=>typeof s==="string"&&/^[0-9a-f]{40}$/.test(s);
 function namesafe(path){return typeof path==="string"&&path!==""&&!path.startsWith("/")&&!path.includes("\0")&&!path.split("/").some(x=>!x||x==="."||x==="..");}
 function flatHash(entries){
  const rows=entries.map(x=>({name:x.path,type:x.type,mode:x.type==="tree"?"40000":x.mode,sha:x.sha})).sort((a,b)=>{const x=H.utf8(a.name+(a.type==="tree"?"/":"")),y=H.utf8(b.name+(b.type==="tree"?"/":""));for(let i=0;i<Math.min(x.length,y.length);i++)if(x[i]!==y[i])return x[i]-y[i];return x.length-y.length;});
  const bytes=[];for(const r of rows){bytes.push(...H.utf8(r.mode+" "+r.name+"\0"));for(let i=0;i<40;i+=2)bytes.push(parseInt(r.sha.slice(i,i+2),16));}return H.object("tree",bytes);
 }
 function pump(){while(active<maxParallel&&queue.length){const task=queue.shift();active++;task().finally(()=>{active--;pump();});}}
 function read(sha,recursive,path){
  if(!validSha(sha))throw Error("invalid requested tree");
  if(recursive&&forbidden.has(sha))throw Error("forbidden whole recursive root");
  const key=sha+":"+recursive;if(nodes.has(key))return nodes.get(key);
  const number=++ordinal;if(number>maxRequests)throw Error("metadata request bound");
  const request={number,sha,recursive,path,url:repo+"/git/trees/"+sha+(recursive?"?recursive=1":"")};
  const promise=new Promise((resolve,reject)=>{queue.push(async()=>{
   try{
    await cacheRaw(number,{request,phase:"intent"});
    const response=await fetchGit({url:request.url});
    await cacheRaw(number,{request,phase:"raw_response",response});
    const content=response?.structuredContent?.content;
    if(response?.isError||typeof content!=="string")throw Error("missing full text response "+key);
    const contentBytes=H.utf8(content).length;
    if(contentBytes>maxContentBytes)throw Error("partition content bound "+key);
    let value;try{value=JSON.parse(content);}catch(error){throw Error("non-JSON metadata "+key);}
    if(!value||value.sha!==sha||value.truncated!==false||!Array.isArray(value.tree)||value.tree.length>maxEntries)throw Error("incomplete or mismatched tree "+key);
    if(new Set(value.tree.map(x=>x.path)).size!==value.tree.length)throw Error("duplicate paths "+key);
    for(const x of value.tree){
     if(!namesafe(x.path)||!validSha(x.sha)||(!recursive&&x.path.includes("/")))throw Error("invalid path/hash "+key);
     if(x.type==="tree"){if(x.mode!=="040000"&&x.mode!=="40000")throw Error("tree mode "+key);}
     else if(x.type==="blob"){if(!["100644","100755","120000"].includes(x.mode))throw Error("blob mode "+key);}
     else if(x.type==="commit"){if(x.mode!=="160000")throw Error("gitlink mode "+key);}
     else throw Error("unknown Git type "+key);
    }
    let computed;
    if(recursive){
     const leaves=value.tree.filter(x=>x.type!=="tree").map(x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha}));
     const encoded=H.treeInfo(leaves),actual={"":sha};
     for(const x of value.tree.filter(x=>x.type==="tree"))actual[x.path]=x.sha;
     if(encoded.root!==sha||Object.keys(actual).length!==Object.keys(encoded.directories).length||!Object.entries(actual).every(([p,s])=>encoded.directories[p]===s))throw Error("recursive subtree Merkle mismatch "+key);
     computed=encoded.root;
    }else{computed=flatHash(value.tree);if(computed!==sha)throw Error("nonrecursive tree Merkle mismatch "+key);}
    const receipt={...request,content_bytes:contentBytes,entry_count:value.tree.length,returned_sha:value.sha,truncated:value.truncated,computed_sha:computed,complete:true};
    receipts.push(receipt);await cacheRaw(number,{request,phase:"verified",receipt});
    resolve(value);
   }catch(error){await cacheRaw(number,{request,phase:"failure",error:String(error)});reject(error);}
  });pump();});nodes.set(key,promise);return promise;
 }
 async function one(root){
  if(!validSha(root.tree))throw Error("root SHA");
  const leaves=[],directories=new Map();
  function directory(path,sha){if(directories.has(path)&&directories.get(path)!==sha)throw Error("conflicting directory "+path);directories.set(path,sha);}
  async function walk(sha,path){
   const recursive=!containers.has(path),value=await read(sha,recursive,path);directory(path,sha);
   if(recursive){
    for(const x of value.tree){const p=path?path+"/"+x.path:x.path;if(x.type==="tree")directory(p,x.sha);else leaves.push({path:p,mode:x.mode,type:x.type,sha:x.sha});}
    return;
   }
   const children=[];
   for(const x of value.tree){const p=path?path+"/"+x.path:x.path;if(x.type==="tree")children.push({path:p,sha:x.sha});else leaves.push({path:p,mode:x.mode,type:x.type,sha:x.sha});}
   const result=await Promise.allSettled(children.map(x=>walk(x.sha,x.path)));
   const failures=result.map((x,i)=>x.status==="rejected"?{path:children[i].path,error:String(x.reason)}:null).filter(Boolean);
   if(failures.length)throw Error(JSON.stringify(failures));
  }
  await walk(root.tree,"");
  if(new Set(leaves.map(x=>x.path)).size!==leaves.length)throw Error("duplicate global leaves");
  leaves.sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
  const computed=H.treeInfo(leaves),actual=Object.fromEntries(directories);
  if(computed.root!==root.tree||Object.keys(computed.directories).length!==directories.size||!Object.entries(actual).every(([p,sha])=>computed.directories[p]===sha))throw Error("complete root reconstruction mismatch");
  return {label:root.label,tree:root.tree,leaves,directories:actual,computed_root:computed.root,leaf_count:leaves.length,directory_count:directories.size};
 }
 const results=await Promise.allSettled(config.roots.map(one));
 const failures=results.map((r,i)=>r.status==="rejected"?{root:config.roots[i],error:String(r.reason)}:null).filter(Boolean);
 if(failures.length)throw Error("partitioned reader failed: "+JSON.stringify(failures));
 receipts.sort((a,b)=>a.number-b.number);
 return {kind:"complete_partitioned_tree_metadata_read_v1",roots:results.map(x=>x.value),receipts,requests:ordinal,limits:{maxRequests,maxParallel,maxContentBytes,maxEntries,forbidden_whole_recursive_roots:[...forbidden]},actions:{ref_actions:0,commit_creation:0,tree_creation:0,original_requests:0,native_execution:false}};
})
