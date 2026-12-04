(function(){
function require(ok,message){if(!ok)throw new Error(message);}
function block(text,name){
 const lines=text.split("\n"),rx=new RegExp("^  (?:public|private|protected).*\\b"+name+"\\(");
 const hits=lines.flatMap((line,i)=>rx.test(line)?[i]:[]);require(hits.length===1,"unique method "+name);
 let end=hits[0]+1;while(end<lines.length&&!/^  (?:public|private|protected|static) /.test(lines[end]))end++;
 const value=lines.slice(hits[0],end).join("\n")+"\n";
 return{first_line:hits[0]+1,last_line:end,text:value,descriptor:(value.match(/^    descriptor: (.+)$/m)||[])[1]};
}
function test(inputs,H,D){
 const {manifest,sources,bases,patch,divine}=inputs,files=[];
 require(manifest.source.length===6,"six files");require(H.blob(patch)===manifest.patch.git_blob,"patch hash");
 const chunks=patch.split(/(?=^diff --git )/m).filter(Boolean);require(chunks.length===6,"six patches");
 for(const f of manifest.source){
  const s=sources[f.name],base=bases[f.name]||"";
  require(H.blob(s)===f.git_blob,"candidate "+f.name);
  require(f.base_git_blob?H.blob(base)===f.base_git_blob:base==="","baseline "+f.name);
  const own=chunks.find(p=>p.startsWith("diff --git a/"+f.path+" b/"+f.path+"\n"));
  require(own&&D.apply(base,own)===s&&D.apply(s,own,true)===base,"full forward/reverse "+f.name);
  files.push({path:f.path,base:f.base_git_blob,candidate:f.git_blob,hunks:(own.match(/^@@ /gm)||[]).length,forward:true,reverse:true});
 }
 const native={};for(const name of["spawnSet","findSpot","firstReachable","spawnAltar"])native[name]=block(divine,name);
 const targets=[
  {method:"spawnSet",name:"findSpot",offsets:[55],descriptor:"(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;IILjava/util/List;)Lnet/minecraft/world/phys/Vec3;"},
  {method:"spawnSet",name:"spawnAltar",offsets:[73],descriptor:"(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/nbt/CompoundTag;"},
  {method:"findSpot",name:"blockPosition",offsets:[1],descriptor:"()Lnet/minecraft/core/BlockPos;"},
  {method:"findSpot",name:"firstReachable",offsets:[134,280],descriptor:"(Lnet/minecraft/server/level/ServerLevel;Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Ljava/util/List;Ljava/util/List;)Lnet/minecraft/core/BlockPos;"}
 ];
 for(const t of targets){
  const rx=new RegExp("(?:[./]|Method )"+t.name+":");
  t.literal_rows=native[t.method].text.split("\n").filter(s=>/^\s*\d+:\s+invoke/.test(s)&&rx.test(s));
  require(t.literal_rows.length===t.offsets.length&&t.literal_rows.every((r,i)=>r.includes(t.name+":"+t.descriptor)&&+r.trim().split(":")[0]===t.offsets[i]),"actual native target "+t.name);
 }
 require(native.spawnSet.descriptor==="(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/server/level/ServerLevel;)I","method descriptor");
 const calls=["original.call(boss,level)","original.call(level,boss,dx,dz,taken)","original.call(boss)","original.call(level,boss,candidates,taken)","original.call(level,boss,position)"];
 for(const c of calls)require(sources.mixin.split(c).length-1===(c.includes("candidates")?2:1),"exact argument forwarding "+c);
 require((sources.mixin.match(/original\.call\(/g)||[]).length===6,"six once-only operations");
 require((sources.mixin.match(/ordinal=0/g)||[]).length===1&&(sources.mixin.match(/ordinal=1/g)||[]).length===1,"ordinal pair");
 require((sources.fixture.match(/raidBody\.doHurtTarget\(boss\)/g)||[]).length===2,"two original fixture melee calls");
 require(sources.plugin.includes('Boolean.getBoolean("huntersgates.npcAegisAcquisition")\n                && Boolean.getBoolean("huntersgates.npcAltarPlacementObservations")'),"two-property opt-in");
 require(!/import (?:net\.solocraft|fr\.saruki|com\.huntersandgates\.test\.)/.test(sources.plugin),"optional-safe plugin");
 const config=JSON.parse(sources.config);require(config.mixins.length===1&&config.mixins[0]==="NativeSocietyDivineAltarObservationGameTests","one native mixin");
 require(sources.toml.endsWith('config="huntersgates.game_test.npc_altar_placement_observation.mixins.json"\nrequiredMods=["hunter_society", "slrdungeons"]\n'),"required mods");
 const forbidden=["getPersistentData(","getGameTime(","System.nanoTime(","getEntity(","getChunk(","getChunkNow(","hasLineOfSight(","setDeltaMovement(","teleport","setTarget(",".hurt(","doHurtTarget("];
 require(forbidden.every(x=>!sources.helper.includes(x)),"no added authority/world/clock/combat work");
 require(sources.helper.includes("MAX_SETS=64,MAX_SPOTS=4,TAIL_SETS=1,MAX_ATTACKS=401")&&sources.helper.includes("length>32768")&&sources.helper.includes("line.length()>512"),"source bounds");
 const negatives=[];
 function reject(name,fn){let rejected=false;try{fn();}catch(e){rejected=true;}require(rejected,"control "+name);negatives.push(name);}
 reject("changed original fixture assertion",()=>{
  const changed=sources.fixture.replace("Real native NPC combat is finite:","Changed finite guard:");
  require(D.apply(changed,chunks.find(p=>p.startsWith("diff --git a/"+manifest.source[0].path+" ")),true)===bases.fixture,"wrong original");
 });
 reject("wrong firstReachable return descriptor",()=>require(targets[3].literal_rows.every(r=>r.includes(")Lnet/minecraft/world/phys/Vec3;")),"wrong return"));
 reject("wrong inherited blockPosition call-site owner",()=>require(targets[2].literal_rows[0].includes("net/minecraft/world/entity/Entity.blockPosition"),"wrong owner"));
 reject("missing fallback ordinal",()=>require((sources.mixin.replace("ordinal=1","ordinal=0").match(/ordinal=1/g)||[]).length===1,"missing ordinal"));
 return{schema:1,status:"pass",scope:"Pure V8 exact-source and preserved native javap checks only; no Java compilation, transformed class or Mixin/native execution.",manifest:H.identity(JSON.stringify(manifest,null,2)+"\n"),files,hunks:files.reduce((n,f)=>n+f.hunks,0),native_input:H.identity(divine),native_methods:Object.fromEntries(Object.entries(native).map(([name,b])=>[name,{first_line:b.first_line,last_line:b.last_line,descriptor:b.descriptor,...H.identity(b.text)}])),actual_targets:targets,negative_controls:negatives};
}
return{test};
})()
