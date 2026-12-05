(function verifyOutboardCandidate(input,H){
"use strict";
function need(c,m){if(!c)throw Error(m);}
const {base,candidate,patch,derivation}=input;
need(H.blob(base)==="986d661a0b758f5a9c7f1a160f7838e8338827db","base identity");
need(H.blob(candidate)==="64d51c6247e8d9c8aa1d693a2ba38b1505bb3107","candidate identity");
need(H.blob(patch)==="ffcbfb8a0f379203d17cf87aa1876e86bac24a25","patch identity");
const d=JSON.parse(derivation);need(d.edits.length===3,"three edits");
let forward="",position=0;
for(const e of d.edits){need(base.slice(e.base_start,e.base_start+e.before.length)===e.before,"base span");forward+=base.slice(position,e.base_start)+e.after;position=e.base_start+e.before.length;}
forward+=base.slice(position);need(forward===candidate,"indexed forward");
let reverse="",cursor=0;
for(const e of d.edits){need(candidate.slice(e.candidate_start,e.candidate_start+e.after.length)===e.after,"candidate span");reverse+=candidate.slice(cursor,e.candidate_start)+e.before;cursor=e.candidate_start+e.after.length;}
reverse+=candidate.slice(cursor);need(reverse===base,"indexed reverse");
function apply(source,back){
 const src=source.split("\n");need(src.pop()==="","source newline");
 const lines=patch.split("\n"),out=[];let p=0,hunks=0;
 for(let i=0;i<lines.length;i++){
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@/.exec(lines[i]);if(!m)continue;
  const oldStart=+(back?m[3]:m[1])-1,oldCount=+(back?m[4]:m[2]),newStart=+(back?m[1]:m[3])-1,newCount=+(back?m[2]:m[4]);
  need(oldStart>=p,"hunk order");out.push(...src.slice(p,oldStart));p=oldStart;need(out.length===newStart,"new hunk start");let old=0,neu=0;
  while(i+1<lines.length&&!lines[i+1].startsWith("@@")&&/^[ +\-]/.test(lines[i+1])){
   const line=lines[++i],kind=back?(line[0]==="+"?"-":line[0]==="-"?"+":" "):line[0],text=line.slice(1);
   if(kind!="+"){need(src[p]===text,"exact hunk text");p++;old++;}
   if(kind!=="-"){out.push(text);neu++;}
  }
  need(old===oldCount&&neu===newCount,"hunk counts");hunks++;
 }
 out.push(...src.slice(p));need(hunks===3,"three hunks");return out.join("\n")+"\n";
}
need(apply(base,false)===candidate,"unified forward");need(apply(candidate,true)===base,"unified reverse");
const start="        MeleeApproach npcMeleeApproach(){",end="        static List<Double> coordinates";
const bs=base.indexOf(start),be=base.indexOf(end,bs),cs=candidate.indexOf(start),ce=candidate.indexOf(end,cs);
need(bs>=0&&be>bs&&cs===bs&&ce>cs,"method spans");
need(base.slice(0,bs)===candidate.slice(0,cs)&&base.slice(be)===candidate.slice(ce),"all outside method exact");
need(candidate.includes("if(playerOffset.x*offset.x+playerOffset.z*offset.z<=0){counts[7]++;continue;}"),"exact directional predicate");
need(candidate.includes('int[] counts=new int[8];')&&candidate.includes('"player_not_outboard",counts[7]'),"bounded diagnostic");
const oldMethod=base.slice(bs,be),newMethod=candidate.slice(cs,ce);
let restored=newMethod.replace("int[] counts=new int[8];","int[] counts=new int[7];");
restored=restored.replace(d.edits[1].after,"").replace(d.edits[2].after,d.edits[2].before);
need(restored===oldMethod,"whole method removal exact");
return {schema:1,kind:"independent_outboard_pair_filter_source_proof",base:H.identity(base),candidate:H.identity(candidate),patch:H.identity(patch),indexed_forward:true,indexed_reverse:true,unified_hunks:3,unified_forward:true,unified_reverse:true,whole_method_reversal:true,unchanged_outside_method:{prefix:H.identity(base.slice(0,bs)),suffix:H.identity(base.slice(be))},scope:"Pure V8 exact source reconstruction only; no Java/native or source behavior execution."};
})