(function review(input,G){
"use strict";
const checks=[];function need(ok,name,detail){checks.push({name,passed:!!ok,...(detail===undefined?{}:{detail})});if(!ok)throw new Error(name);}
const path="addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java";
const base=input.baseline,candidate=input.candidate,d=JSON.parse(input.derivation),m=JSON.parse(input.manifest),map=JSON.parse(input.source_map);
const ids={baseline:G.identity(base),candidate:G.identity(candidate),patch:G.identity(input.patch),derivation:G.identity(input.derivation),manifest:G.identity(input.manifest),source_map:G.identity(input.source_map)};
need(ids.baseline.git_blob==="986d661a0b758f5a9c7f1a160f7838e8338827db","exact baseline");
need(ids.candidate.git_blob==="64d51c6247e8d9c8aa1d693a2ba38b1505bb3107","exact candidate");
need(ids.patch.git_blob==="ffcbfb8a0f379203d17cf87aa1876e86bac24a25","exact patch");
need(ids.derivation.git_blob==="65ec199e1186c386afab8ae774764c9a11e716f2","exact derivation");
need(JSON.stringify(d.base)===JSON.stringify(ids.baseline),"derivation baseline identity");
need(JSON.stringify(d.candidate)===JSON.stringify(ids.candidate),"derivation candidate identity");
need(d.source_path===path&&d.source_parent==="fdd40ab7f0aa90de1e4deb5d190e5e27c6b88263","path and parent");
need(d.edits.length===3,"only three indexed changes");
let priorB=0,priorC=0,out="";
for(const [i,e] of d.edits.entries()){
 need(e.base_start>=priorB&&e.candidate_start>=priorC,"ordered indexed span "+i);
 need(base.slice(e.base_start,e.base_start+e.before.length)===e.before,"indexed before "+i);
 need(candidate.slice(e.candidate_start,e.candidate_start+e.after.length)===e.after,"indexed after "+i);
 need(base.slice(priorB,e.base_start)===candidate.slice(priorC,e.candidate_start),"unchanged gap "+i);
 out+=base.slice(priorB,e.base_start)+e.after;priorB=e.base_start+e.before.length;priorC=e.candidate_start+e.after.length;
}
out+=base.slice(priorB);need(out===candidate,"whole indexed forward");
let rev=candidate;for(const e of d.edits.slice().reverse())rev=rev.slice(0,e.candidate_start)+e.before+rev.slice(e.candidate_start+e.after.length);
need(rev===base,"whole indexed reverse");
const lines=input.patch.split("\n");const hunks=[];let i=0;
need(input.patch.startsWith("diff --git a/"+path+" b/"+path+"\n"),"single exact patch path");
while(i<lines.length){
 const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(lines[i]);
 if(!h){i++;continue;}
 const row={oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],old:[],new:[]};i++;
 while(i<lines.length&&!lines[i].startsWith("@@")&&!(i===lines.length-1&&lines[i]==="")){
  const s=lines[i++];need([" ","+","-"].includes(s[0]),"valid unified row");
  if(s[0]!="+")row.old.push(s.slice(1));if(s[0]!="-")row.new.push(s.slice(1));
 }
 need(row.old.length===row.oldCount&&row.new.length===row.newCount,"unified hunk counts");hunks.push(row);
}
need(hunks.length===3,"three unified hunks");
function apply(source,reverse){
 need(source.endsWith("\n"),"source final newline");
 const src=source.slice(0,-1).split("\n"),result=[];let at=0;
 for(const h of hunks){
  const start=(reverse?h.newStart:h.oldStart)-1,expected=reverse?h.new:h.old,replacement=reverse?h.old:h.new;
  need(start>=at,"unified ordered positions");
  need(JSON.stringify(src.slice(start,start+expected.length))===JSON.stringify(expected),"unified exact context");
  result.push(...src.slice(at,start),...replacement);at=start+expected.length;
 }
 result.push(...src.slice(at));return result.join("\n")+"\n";
}
need(apply(base,false)===candidate,"whole unified forward");
need(apply(candidate,true)===base,"whole unified reverse");
const start="        MeleeApproach npcMeleeApproach(){",end="        static List<Double> coordinates(Vec3 position)";
const bs=base.indexOf(start),cs=candidate.indexOf(start),be=base.indexOf(end,bs),ce=candidate.indexOf(end,cs);
need(bs>0&&cs===bs&&be>bs&&ce>cs,"changed method boundaries");
need(base.slice(0,bs)===candidate.slice(0,cs),"entire preceding source exact");
need(base.slice(be)===candidate.slice(ce),"entire following source exact");
need(d.edits.every(e=>e.base_start>=bs&&e.base_start+e.before.length<=be&&e.candidate_start>=cs&&e.candidate_start+e.after.length<=ce),"all edits inside sole method");
const bm=base.slice(bs,be),cm=candidate.slice(cs,ce);
need(cm.replace("int[] counts=new int[8];","int[] counts=new int[7];").replace(d.edits[1].after,"").replace(d.edits[2].after,d.edits[2].before)===bm,"whole method unwrap exact");
need(d.edits[0].before==="            int[] counts=new int[7];\n"&&d.edits[0].after==="            int[] counts=new int[8];\n","counter capacity only");
const room="                    if(!lair.bounds().contains(BlockPos.containing(player))){counts[5]++;continue;}\n";
const guard="                    if(playerOffset.x*offset.x+playerOffset.z*offset.z<=0){counts[7]++;continue;}\n";
const collision="                    if(!dungeon.noCollision(hunter.player,hunter.player.getBoundingBox().move(player.subtract(hunter.player.position())))){counts[6]++;continue;}\n";
need(cm.indexOf(room)<cm.indexOf(guard)&&cm.indexOf(guard)<cm.indexOf(collision)&&cm.includes(guard+collision),"room then primitive new filter then original collision");
need(cm.includes("Vec3 npc=boss.position().add(offset).add(0,height,0);")&&cm.includes("var player=npc.add(playerOffset);"),"offset meaning from exact construction");
need(cm.includes("var selected=candidates.stream().min(java.util.Comparator.comparingDouble(candidate->candidate.player().distanceToSqr(hunter.player.position())))"),"original nearest-prior-player selection exact");
const mf=cm.slice(cm.indexOf('facts.put("candidates",java.util.Map.of('),cm.indexOf("firstUnavailableMeleeGeometry=java.util.Map.copyOf(facts)"));
const keys=[...mf.matchAll(/"([^"]+)"/g)].map(x=>x[1]).slice(1);
need(keys.length===10&&new Set(keys).size===10,"Map.of ten unique entries",{keys});
need(cm.includes("return null;")&&cm.includes("return selected;"),"existing unavailable and selected return paths retained");
need(ids.candidate.size_bytes-ids.baseline.size_bytes===335,"exact 335 byte delta");
need(map.elements.length===1&&map.elements[0].path===path&&map.elements[0].sha===ids.candidate.git_blob&&map.elements[0].base_blob===ids.baseline.git_blob,"single exact mapped source");
need(m.source_path===path&&m.base_commit===d.source_parent&&m.baseline.git_blob===ids.baseline.git_blob&&m.candidate.git_blob===ids.candidate.git_blob,"manifest identities");
const leaf=input.parent_source_leaf;
need(leaf.path===path&&leaf.sha===ids.baseline.git_blob&&leaf.size===ids.baseline.size_bytes&&leaf.mode==="100644"&&leaf.type==="blob","baseline actual immutable fdd40 tree binding");
return {schema:1,kind:"independent_fixture_outboard_source_preservation_proof",status:"clear",inputs:ids,source_parent:d.source_parent,parent_tree:"033e9a191c22eaa45ee6f5fd6e9b49e72cdd81be",parent_binding_scope:"Reuses our prior independently fetched and completely reencoded immutable fdd40 tree; no new candidate tree or runtime claim.",source_path:path,indexed_spans:3,unified_hunks:3,checks,check_count:checks.length,preserved_prefix_bytes:G.utf8(base.slice(0,bs)).length,preserved_suffix_bytes:G.utf8(base.slice(be)).length,limits:["Source/text checks only; no JVM, compilation, GameTest, native execution, synthetic gameplay or behavior-model test.","Filtered-out candidate collision queries are intentionally not reached; all original retained-candidate predicates and all movement/attack/custody method bodies remain exact.","The dot-product inequality proves an outward relative placement at authored candidate construction only, not pickup radius, drop drift, later positions, combat efficacy or qualified custody."]};
})
