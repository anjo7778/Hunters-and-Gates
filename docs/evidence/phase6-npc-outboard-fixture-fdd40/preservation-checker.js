(function verifyNpcOutboard(base,candidate,derivationRaw,patch,H){
 const need=(x,c)=>{if(!x)throw Error(c);},same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const derivation=JSON.parse(derivationRaw);
 need(H.blob(base)==="986d661a0b758f5a9c7f1a160f7838e8338827db"&&H.blob(candidate)==="64d51c6247e8d9c8aa1d693a2ba38b1505bb3107","FIXED_SOURCE_HASH");
 need(same(H.identity(base),derivation.base)&&same(H.identity(candidate),derivation.candidate)&&derivation.edits.length===3,"DERIVATION_IDENTITIES");
 function applyIndexed(raw,reverse){let s=raw;for(let i=derivation.edits.length-1;i>=0;i--){const e=derivation.edits[i],p=reverse?e.candidate_start:e.base_start,b=reverse?e.after:e.before,a=reverse?e.before:e.after;need(s.slice(p,p+b.length)===b,"INDEXED_LITERAL");s=s.slice(0,p)+a+s.slice(p+b.length);}return s;}
 need(applyIndexed(base,false)===candidate&&applyIndexed(candidate,true)===base,"FULL_INDEXED_FORWARD_REVERSE");
 function applyPatch(raw,reverse){
  const source=raw.split("\n");need(source.pop()==="","SOURCE_NEWLINE");const lines=patch.split("\n");let i=0,at=0,out=[],hunks=0;
  while(i<lines.length){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);if(!m){i++;continue;}const start=+(reverse?m[3]:m[1])-1,oc=+(reverse?m[4]:m[2]),nc=+(reverse?m[2]:m[4]);need(start>=at,"HUNK_ORDER");out.push(...source.slice(at,start));at=start;i++;let old=0,neo=0;
   while(i<lines.length&&!lines[i].startsWith("@@ ")){const l=lines[i++];if(l===""){need(i===lines.length,"BLANK_PATCH");break;}let tag=l[0],text=l.slice(1);need([" ","-","+"].includes(tag),"PATCH_TAG");if(reverse)tag=tag==="+"?"-":tag==="-"?"+":tag;if(tag===" "||tag==="-"){need(source[at]===text,"PATCH_CONTEXT");at++;old++;}if(tag===" "||tag==="+"){out.push(text);neo++;}}
   need(old===oc&&neo===nc,"HUNK_COUNTS");hunks++;
  }out.push(...source.slice(at));return{raw:out.join("\n")+"\n",hunks};
 }
 const forward=applyPatch(base,false),reverse=applyPatch(candidate,true);need(forward.raw===candidate&&reverse.raw===base&&forward.hunks===3&&reverse.hunks===3,"FULL_UNIFIED_FORWARD_REVERSE");
 const head="        MeleeApproach npcMeleeApproach(){",tail="        static List<Double> coordinates(";
 const bStart=base.indexOf(head),bEnd=base.indexOf(tail,bStart),cStart=candidate.indexOf(head),cEnd=candidate.indexOf(tail,cStart);
 need(bStart>0&&bEnd>bStart&&cStart===bStart&&cEnd>cStart,"METHOD_SCOPE");
 need(base.slice(0,bStart)===candidate.slice(0,cStart)&&base.slice(bEnd)===candidate.slice(cEnd),"ALL_OTHER_SOURCE_EXACT");
 for(const e of derivation.edits)need(e.base_start>=bStart&&e.base_start+e.before.length<=bEnd&&e.candidate_start>=cStart&&e.candidate_start+e.after.length<=cEnd,"ONLY_ONE_METHOD");
 const bm=base.slice(bStart,bEnd),cm=candidate.slice(cStart,cEnd);
 const newFilter="                    // Keep the supporting entrant outboard of this authored NPC/boss pair.\n                    // This changes no native pickup rule or later custody requirement.\n                    if(playerOffset.x*offset.x+playerOffset.z*offset.z<=0){counts[7]++;continue;}\n";
 need(cm.includes(newFilter),"EXACT_FILTER");
 let unwrapped=cm.replace("int[] counts=new int[8];","int[] counts=new int[7];").replace(newFilter,"").replace('"player_collision",counts[6],\n                        "player_not_outboard",counts[7],"candidate_pairs",0));','"player_collision",counts[6],"candidate_pairs",0));');
 need(unwrapped===bm,"ENTIRE_METHOD_REVERSES");
 const playerRoom='if(!lair.bounds().contains(BlockPos.containing(player))){counts[5]++;continue;}';
 const playerCollision='if(!dungeon.noCollision(hunter.player,hunter.player.getBoundingBox().move(player.subtract(hunter.player.position())))){counts[6]++;continue;}';
 need(cm.indexOf(playerRoom)<cm.indexOf(newFilter)&&cm.indexOf(newFilter)<cm.indexOf(playerCollision),"ORIGINAL_ROOM_FILTER_COLLISION_ORDER");
 const ranking='var selected=candidates.stream().min(java.util.Comparator.comparingDouble(candidate->candidate.player().distanceToSqr(hunter.player.position())))\n                .orElse(null);';
 need(bm.includes(ranking)&&cm.includes(ranking),"ORIGINAL_RANKING");
 function vectors(raw){return [...raw.matchAll(/new Vec3\(([-.\d]+),([-.\d]+),([-.\d]+)\)/g)].map(m=>m.slice(1).map(Number));}
 const offsets=vectors(bm.slice(bm.indexOf("for(var offset:List.of("),bm.indexOf("Vec3 npc=")));
 const playerOffsets=vectors(bm.slice(bm.indexOf("for(var playerOffset:List.of("),bm.indexOf("var player=npc.add")));
 const heights=bm.match(/height:new double\[\]\{([^}]+)\}/)[1].split(",").map(Number);
 need(offsets.length===8&&playerOffsets.length===8&&heights.length===3&&offsets.concat(playerOffsets).flat().every(Number.isFinite),"AUTHORED_LITERAL_SETS");
 let retained=0,rejected=0,minNpc=Infinity,minPlayer=Infinity,maxPlayer=0;
 for(const height of heights)for(const n of offsets)for(const p of playerOffsets){
  minNpc=Math.min(minNpc,Math.hypot(n[0],n[2]));
  if(p[0]*n[0]+p[2]*n[2]<=0){rejected++;continue;}
  retained++;const distance=Math.hypot(n[0]+p[0],n[2]+p[2]);minPlayer=Math.min(minPlayer,distance);maxPlayer=Math.max(maxPlayer,distance);
 }
 return {schema:1,kind:"static_fixture_only_outboard_candidate_source_proof",status:"passed",source_parent:derivation.source_parent,path:derivation.source_path,baseline:H.identity(base),candidate:H.identity(candidate),indexed_spans:3,unified_hunks:3,whole_source_forward_reverse:true,only_changed_method:"npcMeleeApproach",all_other_source_byte_exact:true,entire_changed_method_reverses_exactly:true,original_player_room_check_before_filter:true,original_collision_check_and_nearest_ranking_after_filter:true,
  authored_geometry:{scope:"Algebra on original literal offset sets at candidate construction, before actual world room/collision/line-of-sight rejection. This is not native simulation or observed later body/drop geometry.",npc_offsets:offsets,player_offsets:playerOffsets,heights,potential_pairs:heights.length*offsets.length*playerOffsets.length,retained_by_outboard_relation:retained,rejected_by_outboard_relation:rejected,minimum_authored_npc_horizontal_distance:minNpc,minimum_retained_authored_player_horizontal_distance:minPlayer,maximum_retained_authored_player_horizontal_distance:maxPlayer,new_counter:"player_not_outboard counts only original in-room player candidates rejected by this new relation"},
  preserved:["Original authored coordinates and candidate enumeration bounds","Original lair/room, NPC three-block reach, NPC collision and eye-ray checks","Original player-room and player collision predicates","Original nearest-prior-player ordering among remaining candidates","Every original movement/teleport/input invocation outside candidate construction","Original native boss/altar/helper combat, target clearing and all delay/live-target/authority/custody gates","Original actor/drop/item/funds identity, phase0 bounds and terminal cleanup","Current passive b212 drop witness and all other files remain separate unchanged source"],
  limitations:["Outboard describes the candidate pair relative to the then-read boss position. It is not an independently pinned native pickup-envelope exclusion.","No actual NPC/boss/participant position after movement, death or drop physics is forced or guaranteed by this predicate.","Native live-target combat and ordinary collection must still satisfy the existing finite validation; this source proof grants no efficacy or pass.","No native/JVM/runtime/original endpoint/ref operation occurred."]};
})
