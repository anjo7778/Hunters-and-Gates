(function check(inputs,G){
 function require(ok,why){if(!ok)throw new Error(why);}
 const files=inputs.derivation.files,results=[];
 const lines=inputs.patch.split("\n");let p=0,parsed=[];
 while(p<lines.length&&lines[p]){
  require(lines[p].startsWith("diff --git "),"diff header");p++;
  const oldHeader=lines[p++],newHeader=lines[p++];
  require(oldHeader.startsWith("--- "),"old header");require(newHeader.startsWith("+++ b/"),"new header");
  const path=newHeader.slice(6);const hunks=[];
  while(p<lines.length&&lines[p].startsWith("@@ ")){
   const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[p++]);require(!!m,"range");
   const h={oldStart:+m[1],oldCount:+m[2],newStart:+m[3],newCount:+m[4],removed:[],added:[]};
   while(p<lines.length&&!lines[p].startsWith("@@ ")&&!lines[p].startsWith("diff --git ")&&lines[p]!==""){
    const l=lines[p++];require("+- ".includes(l[0]),"line prefix");
    if(l[0]!="+")h.removed.push(l.slice(1));if(l[0]!="-")h.added.push(l.slice(1));
   }
   require(h.removed.length===h.oldCount&&h.added.length===h.newCount,"hunk counts");hunks.push(h);
  }
  parsed.push({path,oldHeader,hunks});
 }
 require(parsed.length===files.length,"file count");
 for(const f of files){
  const actual=inputs.base_files[f.path]??"",candidate=inputs.candidate_files[f.path];
  require(typeof candidate==="string","candidate input");
  require(f.base?G.identity(actual).git_blob===f.base.git_blob:actual==="","base identity");
  require(G.identity(candidate).git_blob===f.output.git_blob,"candidate identity");
  let forward=actual;
  for(const e of f.edits){const at=forward.indexOf(e.old);require(at>=0&&forward.indexOf(e.old,at+1)<0,"indexed forward unique");forward=forward.slice(0,at)+e.new+forward.slice(at+e.old.length);}
  if(f.base===null)forward=f.added_text;
  require(forward===candidate,"indexed full forward");
  let reverse=candidate;
  for(const e of [...f.edits].reverse()){const at=reverse.indexOf(e.new);require(at>=0&&reverse.indexOf(e.new,at+1)<0,"indexed reverse unique");reverse=reverse.slice(0,at)+e.old+reverse.slice(at+e.new.length);}
  if(f.base===null){require(reverse===f.added_text,"zero-base addition");reverse="";}
  require(reverse===actual,"indexed full reverse");
  const entry=parsed.find(x=>x.path===f.path);require(!!entry,"patch path");
  function apply(source,inverse){
   const sourceLines=source===""?[]:source.split("\n").slice(0,-1);let out=[],cursor=0;
   for(const h of entry.hunks){
    const at=(inverse?h.newStart:h.oldStart)-1,old=inverse?h.added:h.removed,next=inverse?h.removed:h.added;
    const pos=source===""?0:at;require(pos>=cursor,"ordered range");
    require(sourceLines.slice(pos,pos+old.length).join("\n")===old.join("\n"),"whole old hunk");
    out.push(...sourceLines.slice(cursor,pos),...next);cursor=pos+old.length;
   }
   out.push(...sourceLines.slice(cursor));return out.length?out.join("\n")+"\n":"";
  }
  require(apply(actual,false)===candidate,"unified full forward");
  require(apply(candidate,true)===actual,"unified full reverse");
  results.push({path:f.path,base:f.base,output:f.output,hunks:entry.hunks.length,indexed_full_forward:true,indexed_full_reverse:true,unified_full_forward:true,unified_full_reverse:true});
 }
 return {status:"passed_exact_source_reconstruction_only",files:results,hunks:results.reduce((n,x)=>n+x.hunks,0),scope:"No Java, Mixin, native or behavioral-model execution."};
})
