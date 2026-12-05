(function verifyNpcGroundContract(input,G){
"use strict";
const checks=[]; const req=(name,ok)=>{if(!ok)throw new Error(name);checks.push(name);};
req("source commit exact",input.literal.source_commit==="67576bde56cdad99d6653fc2a381e1e422b69bcf");
req("source tree exact",input.tree.sha==="78aa3dc38d8ac1043460e18a2d6c6c772b31ecc9"&&!input.tree.truncated);
req("literal source tree exact",input.literal.source_tree===input.tree.sha);
req("15 source/doc/API inputs",input.literal.items.length===15);
let ranges=0;
for(const row of input.literal.items){const text=input.sources[row.identity.git_blob];req("full identity "+row.identity.git_blob,typeof text==="string"&&JSON.stringify(G.identity(text))===JSON.stringify(row.identity));
 if(!row.not_repository_leaf)req("actual tree path "+row.path,input.tree.tree.some(x=>x.type==="blob"&&x.path===row.path&&x.sha===row.identity.git_blob));
 const lines=text.split("\n");for(const r of row.ranges){ranges++;const raw=lines.slice(r.first_line-1,r.last_line).join("\n")+(r.last_line<lines.length?"\n":"");const start=G.utf8(lines.slice(0,r.first_line-1).join("\n")+(r.first_line>1?"\n":"")).length;
 req("literal "+row.identity.git_blob+":"+r.first_line,raw===r.literal&&start===r.start_byte&&r.end_byte===start+G.utf8(raw).length&&JSON.stringify(G.identity(raw))===JSON.stringify(r.literal_identity));}}
req("35 complete literal ranges",ranges===35);
const npc=input.sources["06a8ee1122f4a5d49fdee4687b5714e27f70edfe"];req("explicit physical original",npc.includes("The original core's physical ItemEntity records its own identity and the witnessed helper party."));req("explicit helper-only",npc.includes("Only that helper can collect it locally after the normal pickup delay while the same native party proof is still valid."));req("NPC-first acceptance",npc.includes("original NPC pickup before player acquisition"));
const disc=input.sources["5417125541833abf18c2217062576a75a232580b"];req("complete existing authority reused",disc.includes("public static UUID npcCoreOwner(HunterEntity hunter,ItemEntity drop)"));req("20 tick original cadence",disc.includes("hunter.tickCount%20==0"));req("ordinary native delay creation",disc.includes("drop.setDefaultPickUpDelay();event.getDrops().add(drop);"));
req("no runtime acceptance in design",input.analysis.includes("No negative or positive result for a changed source has yet been observed."));
return {kind:"phase6_npc_ground_core_contract_static_proof_v1",status:"passed",scope:"Literal full-input identities and exact source/doc byte ranges only; no production patch, native execution, behavioral simulation or new original acquisition.",checks,checks_count:checks.length,input_count:input.literal.items.length,literal_range_count:ranges};
})