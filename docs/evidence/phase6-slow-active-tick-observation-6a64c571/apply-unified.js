function applyUnifiedExact(source, patch, path, reverse = false) {
 const blocks = patch.split(/(?=^diff --git )/m).filter(Boolean);
 const block = blocks.find(x => x.startsWith("diff --git a/"+path+" b/"+path+"\n"));
 if(!block) throw Error("path missing");
 const lines=block.split("\n"), original=source.slice(0,-1).split("\n"); if(!source.endsWith("\n")) throw Error("newline");
 const result=[];let consumed=0,hunks=0;
 for(let k=0;k<lines.length;k++){
  const m=/^@@ -(\d+),?(\d*) \+(\d+),?(\d*) @@/.exec(lines[k]); if(!m)continue;
  hunks++;const at=Number(reverse?m[3]:m[1])-1;
  if(at<consumed)throw Error("overlap");result.push(...original.slice(consumed,at));consumed=at;
  const old=[],neu=[];
  for(k=k+1;k<lines.length && !lines[k].startsWith("@@ ");k++){
   const line=lines[k];if(!line)break;
   if(line[0]===" "){old.push(line.slice(1));neu.push(line.slice(1));}
   else if(line[0]==="-")old.push(line.slice(1));
   else if(line[0]==="+")neu.push(line.slice(1));
   else throw Error("unexpected patch line");
  }k--;
  const expected=reverse?neu:old,replacement=reverse?old:neu;
  if(old.length!==Number(m[2]||1)||neu.length!==Number(m[4]||1))throw Error("hunk counts");
  if(original.slice(consumed,consumed+expected.length).join("\n")!==expected.join("\n"))throw Error("context mismatch");
  consumed+=expected.length;result.push(...replacement);
 }
 result.push(...original.slice(consumed)); return {text:result.join("\n")+"\n",hunks};
}
