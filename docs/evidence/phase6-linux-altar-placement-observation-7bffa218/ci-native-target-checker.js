function inspectAltarTargets(javap,mixin,helper,fixture,baselineFixture){
 const need=(v,m)=>{if(!v)throw Error(m);};
 const lines=javap.split("\n"),cp=new Map(),methods=[];
 lines.forEach((text,i)=>{const p=/^\s+#(\d+)\s+=\s+(?:InterfaceMethodref|Methodref)\s+.*?\/\/\s+(.+)$/.exec(text);if(p)cp.set(+p[1],p[2]);if(/^  (?:private|public|protected)\b.*\);\s*$/.test(text)){const match=/\b([A-Za-z_$][\w$]*)\(/.exec(text);if(match)methods.push({name:match[1],header:text,line:i+1,index:i});}});
 const method=name=>{const rows=methods.filter(x=>x.name===name);need(rows.length===1,"unique native method "+name);const r=rows[0],n=methods.find(x=>x.index>r.index),end=n?n.index:lines.length;const body=lines.slice(r.index,end),descriptor=body.find(x=>/^\s+descriptor: /.test(x))?.trim().slice("descriptor: ".length);const calls=[];for(let j=0;j<body.length;j++){const m=/^\s+(\d+):\s+(invoke\w+)\s+#(\d+)/.exec(body[j]);if(m)calls.push({offset:+m[1],opcode:m[2],constant_pool:+m[3],target:cp.get(+m[3])??null,line:r.line+j,literal:body[j].trim()});}return{header:r.header,line:r.line,descriptor,private_static:body.some(x=>x.includes("ACC_PRIVATE, ACC_STATIC")),calls};};
 const spawn=method("spawnSet"),spot=method("findSpot");
 need(spawn.descriptor==="(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/server/level/ServerLevel;)I"&&spawn.private_static,"spawnSet native ABI");
 need(spot.descriptor==="(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;IILjava/util/List;)Lnet/minecraft/world/phys/Vec3;"&&spot.private_static,"findSpot native ABI");
 const targets=[
 {method:"spawnSet",name:"findSpot",suffix:"fr/saruki/slrdungeons/dungeon/DivineAltars.findSpot:"+spot.descriptor,offsets:[55]},
 {method:"spawnSet",name:"spawnAltar",suffix:"fr/saruki/slrdungeons/dungeon/DivineAltars.spawnAltar:(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/nbt/CompoundTag;",offsets:[73]},
 {method:"findSpot",name:"blockPosition",suffix:"fr/saruki/slrdungeons/entity/mob/DungeonMobEntity.blockPosition:()Lnet/minecraft/core/BlockPos;",offsets:[1]},
 {method:"findSpot",name:"firstReachable",suffix:"fr/saruki/slrdungeons/dungeon/DivineAltars.firstReachable:(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Ljava/util/List;Ljava/util/List;)Lnet/minecraft/core/BlockPos;",offsets:[134,280]}
 ].map(t=>{const found=(t.method==="spawnSet"?spawn:spot).calls.filter(x=>x.target===t.suffix);need(JSON.stringify(found.map(x=>x.offset))===JSON.stringify(t.offsets),"exact native call offsets "+t.name);const dot=t.suffix.indexOf("."),colon=t.suffix.indexOf(":",dot);const at="L"+t.suffix.slice(0,dot)+";"+t.suffix.slice(dot+1,colon)+t.suffix.slice(colon+1);need(mixin.includes('target="'+at+'"'),"matching annotation "+t.name);return{method:t.method,operation:t.name,annotation_target:at,compiled_count:found.length,sites:found};});
 need(mixin.includes('@WrapMethod(method="spawnSet'+spawn.descriptor+'",require=1)'),"exact spawnSet wrapper");
 need((mixin.match(/original\.call\(/g)||[]).length===6,"one original per six handlers");
 need((mixin.match(/@WrapOperation\(/g)||[]).length===5&&(mixin.match(/@WrapMethod\(/g)||[]).length===1,"wrapper counts");
 need((mixin.match(/require=1/g)||[]).length===6,"required target hooks");
 need(mixin.includes('ordinal=0')&&mixin.includes('ordinal=1'),"separate original reachability ordinals");
 const forbidden=["getChunk(","getChunkNow(","getBlockState(","getEntity(","clip(","hasLineOfSight(","getPersistentData(","DivineAltars.","GodDominion.","teleportTo(","setPos(","setTarget(","setDeltaMovement(","doHurtTarget("];
 const present=forbidden.filter(x=>helper.includes(x));need(present.length===0,"helper repeats native/world/authority/mutation call "+present.join(","));
 need((fixture.match(/raidBody\.doHurtTarget\(boss\)/g)||[]).length===(baselineFixture.match(/raidBody\.doHurtTarget\(boss\)/g)||[]).length,"original melee call count");
 need((fixture.match(/raidBody\.doHurtTarget\(boss\)/g)||[]).length===2,"two original melee sites");
 return{native_class_header:lines.slice(0,9),spawnSet:{header:spawn.header,line:spawn.line,descriptor:spawn.descriptor},findSpot:{header:spot.header,line:spot.line,descriptor:spot.descriptor},operation_bindings:targets,static_wrappers:1,operation_wrappers:5,original_calls:6,require_one_annotations:6,fixture_original_melee_sites:2,helper_forbidden_calls_found:present,limits:"Static complete pinned disassembly/source matching only; no new class/JAR inspection, Java compilation or runtime injection claim."};
}
