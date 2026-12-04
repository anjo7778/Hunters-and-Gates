function checkCompleteGitTree(tree, hash) {
 if(tree.truncated!==false)throw Error("Truncated tree");
 const byPath=new Map(),directories=new Map([["",{children:new Map()}]]);
 for(const e of tree.tree){
  if(typeof e.path!=="string"||!e.path||e.path.startsWith("/")||e.path.endsWith("/")||e.path.split("/").some(p=>!p||p==="."||p==="..")||byPath.has(e.path))throw Error("Invalid/duplicate path");
  if(!/^[a-f0-9]{40}$/.test(e.sha))throw Error("Invalid object identity");
  byPath.set(e.path,e);
  if(e.type==="tree"){if(e.mode!=="040000")throw Error("Tree mode");directories.set(e.path,{children:new Map()});}
  else if(e.type==="blob"){if(!["100644","100755","120000"].includes(e.mode))throw Error("Blob mode");}
  else if(e.type==="commit"){if(e.mode!=="160000")throw Error("Gitlink mode");}
  else throw Error("Unknown type");
 }
 for(const e of tree.tree){const pos=e.path.lastIndexOf("/"),parent=pos<0?"":e.path.slice(0,pos),name=e.path.slice(pos+1),d=directories.get(parent);if(!d)throw Error("Missing parent");d.children.set(name,e);}
 const order=[...directories.keys()].sort((a,b)=>b.split("/").length-a.split("/").length||b.length-a.length);
 const computed=new Map();
 const compare=(a,b)=>{const x=hash.utf8(a.name+(a.type==="tree"?"/":"")),y=hash.utf8(b.name+(b.type==="tree"?"/":""));for(let i=0;i<Math.min(x.length,y.length);i++)if(x[i]!==y[i])return x[i]-y[i];return x.length-y.length;};
 for(const path of order){
  const children=[...directories.get(path).children].map(([name,e])=>({name,...e})).sort(compare),payload=[];
  for(const e of children){const mode=e.type==="tree"?"40000":e.mode,oid=e.type==="tree"?computed.get(e.path):e.sha;if(!oid||oid!==e.sha)throw Error("Child tree mismatch "+e.path);payload.push(...hash.utf8(mode+" "+e.name+"\0"));for(let i=0;i<40;i+=2)payload.push(parseInt(oid.slice(i,i+2),16));}
  const id=hash.sha1([...hash.utf8("tree "+payload.length+"\0"),...payload]);
  if(path?byPath.get(path).sha!==id:tree.sha!==id)throw Error("Tree hash mismatch "+path);
  computed.set(path,id);
 }
 return {root:computed.get(""),directory_objects:computed.size,leaf_entries:tree.tree.filter(e=>e.type!=="tree").length,paths:byPath};
}