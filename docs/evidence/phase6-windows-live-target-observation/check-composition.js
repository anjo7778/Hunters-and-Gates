(function(){
"use strict";
const need=(v,m)=>{if(!v)throw Error("WINDOWS_TARGET_COMPOSITION "+m);};
function sourceLines(s){need(s===""||s.endsWith("\n"),"source final newline");return s===""?[]:s.slice(0,-1).split("\n");}
function parsePatch(text){
 need(text.endsWith("\n"),"patch final newline");
 const lines=text.slice(0,-1).split("\n"),files=[];let i=0;
 while(i<lines.length){
  const d=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);need(d&&d[1]===d[2],"diff path");
  const f={path:d[1],hunks:[]};while(i<lines.length&&!lines[i].startsWith("@@ ")){need(!lines[i].startsWith("diff --git "),"missing hunk");i++;}
  while(i<lines.length&&!lines[i].startsWith("diff --git ")){
   const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(lines[i++]);need(h,"hunk header");
   const v={oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],records:[]};
   while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){
    const s=lines[i++];need(s.length&&" +-".includes(s[0]),"hunk record");v.records.push([s[0],s.slice(1)]);
   }
   need(v.records.filter(x=>x[0]!=="+").length===v.oldCount,"old count");
   need(v.records.filter(x=>x[0]!=="-").length===v.newCount,"new count");
   f.hunks.push(v);
  }
  files.push(f);
 }
 need(new Set(files.map(x=>x.path)).size===files.length,"duplicate path");return files;
}
function applyFile(source,file,reverse=false){
 const lines=sourceLines(source),out=[];let cursor=0;
 for(const h of file.hunks){
  const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount;
  const index=count===0?start:start-1;need(index>=cursor&&index<=lines.length,"hunk position");
  out.push(...lines.slice(cursor,index));cursor=index;
  const destStart=reverse?h.oldStart:h.newStart,destCount=reverse?h.oldCount:h.newCount;
  need(out.length===(destCount===0?destStart:destStart-1),"output hunk position");
  for(const [c,s]of h.records){
   const tag=reverse?(c==="+"?"-":c==="-"?"+":c):c;
   if(tag!="+"){need(cursor<lines.length&&lines[cursor]===s,"exact context "+file.path+":"+cursor);cursor++;}
   if(tag!=="-")out.push(s);
  }
 }
 out.push(...lines.slice(cursor));return out.length?out.join("\n")+"\n":"";
}
function check(G,input){
 const current=parsePatch(input.patch),prior=parsePatch(input.priorPatch),rows=[];
 need(current.length===6&&current.reduce((n,f)=>n+f.hunks.length,0)===12,"six files/twelve hunks");
 for(const f of current){
  const base=input.base[f.path]??"",candidate=input.candidate[f.path];
  need(typeof candidate==="string","candidate missing");
  need(applyFile(base,f)===candidate,"forward "+f.path);
  need(applyFile(candidate,f,true)===base,"reverse "+f.path);
  const beforeEntry=input.parentTree.tree.find(x=>x.path===f.path);
  need(base===""?!beforeEntry:beforeEntry?.sha===G.identity(base).git_blob&&beforeEntry?.mode==="100644"&&beforeEntry?.type==="blob","parent source "+f.path);
  const original=prior.find(x=>x.path===f.path);need(original,"prior patch path");
  need(applyFile(input.priorBase[f.path]??"",original)===input.priorCandidate[f.path],"prior forward "+f.path);
  need(applyFile(input.priorCandidate[f.path],original,true)===(input.priorBase[f.path]??""),"prior reverse "+f.path);
  if(f.path!==input.npcPath)need(candidate===input.priorCandidate[f.path]&&JSON.stringify(f)===JSON.stringify(original),"unchanged observer "+f.path);
  rows.push({path:f.path,base:base===""?null:G.identity(base),candidate:G.identity(candidate),hunks:f.hunks.length,forward_exact:true,reverse_exact:true,reused_prior_observer_bytes:f.path!==input.npcPath});
 }
 const npc=input.candidate[input.npcPath],base=input.base[input.npcPath],old=input.priorBase[input.npcPath],previous=input.priorCandidate[input.npcPath];
 need(base.split(input.oldCall).length===2&&base.replace(input.oldCall,input.newCall)===npc,"single current arm extension");
 need(old.split(input.oldCall).length===2&&old.replace(input.oldCall,input.newCall)===previous,"prior arm extension");
 need(previous.split(input.placementBefore).length===2&&previous.replace(input.placementBefore,input.placementAfter)===npc,"commuting composition");
 need(npc.replace(input.newCall,input.oldCall)===base,"whole current caller preservation");
 need(input.parentCommit.sha==="333fb42b5c18312a88e1e7d1d9249a1efce7fe25"&&input.parentCommit.tree.sha==="2975be1ce61fe52ab91483f32fdf7ef2bffcf431","parent identity");
 need(JSON.stringify(input.parentCommit.parents.map(x=>x.sha))===JSON.stringify(["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"ordered parent");
 need(input.parentTree.truncated===false&&input.parentTree.sha===input.parentCommit.tree.sha,"complete tree");
 const leaves=input.parentTree.tree.filter(x=>x.type!=="tree"),tree=G.treeInfo(leaves);
 need(tree.root===input.parentCommit.tree.sha,"reencoded parent root");
 const dirs=input.parentTree.tree.filter(x=>x.type==="tree");
 for(const d of dirs)need(tree.directories[d.path]===d.sha,"directory "+d.path);
 need(Object.keys(tree.directories).length===dirs.length+1,"all directories");
 return {schema:1,kind:"strict_source_composition_not_behavior_model",parent:input.parentCommit.sha,parent_tree:tree.root,ordered_parent:input.parentCommit.parents.map(x=>x.sha),parent_leaves:leaves.length,parent_directories:dirs.length+1,files:rows,hunks:12,unchanged_five_observer_files:true,one_time_pair_location_preserved:true,only_current_caller_change:"33-byte already-held boss/player/helpers argument extension at the existing arm call",two_composition_orders_equal:true,exact_forward_reverse:true,no_runtime_execution:true};
}
return{parsePatch,applyFile,check};
})()