/* Static exact-byte correction check; no Java, Mixin or native execution. */
(function verifyDamageReceiverCorrection(input,H){
"use strict";
const need=(x,m)=>{if(!x)throw Error(m);};
const {base,candidate,patch,log,native}=input;
for(const [key,sha] of Object.entries({base:"855e0603988d1868ca9dc88269c931f3b04547ca",candidate:"5a8edbf6afb883758439fd82180f24b4938ef502",patch:"bf39458276b506780cb419ef6d68128b0709629e",log:"6f22f5bd3e1251d02ea4f5b78371371dafdacec1",native:"c48795b91ae36dc307f2dc1285c16fb3746b7f61"}))need(H.blob(input[key])===sha,"identity "+key);
const old="huntersgates$observeBaseHurt(Monster receiver,DamageSource source,float amount,Operation<Boolean> original)";
const next="huntersgates$observeBaseHurt(DungeonMobEntity receiver,DamageSource source,float amount,Operation<Boolean> original)";
need(base.split(old).length===2&&candidate.split(next).length===2,"unique handler");
need(base.replace(old,next)===candidate&&candidate.replace(next,old)===base,"entire replacement/reversal");
const match=/@@ -(\d+),(\d+) \+(\d+),(\d+) @@\n([\s\S]*)/.exec(patch);need(match&&patch.match(/^@@/gm).length===1,"one hunk");
const rows=match[5].split("\n");need(rows.pop()==="","patch final newline");
const before=rows.filter(x=>x[0]!="+").map(x=>x.slice(1));
const after=rows.filter(x=>x[0]!="-").map(x=>x.slice(1));
need(rows.every(x=>" +-".includes(x[0]))&&before.length===+match[2]&&after.length===+match[4],"hunk rows");
function apply(text,at,remove,add){const lines=text.split("\n");need(lines.slice(at-1,at-1+remove.length).join("\n")===remove.join("\n"),"hunk context");lines.splice(at-1,remove.length,...add);return lines.join("\n");}
need(apply(base,+match[1],before,after)===candidate&&apply(candidate,+match[3],after,before)===base,"strict hunk reconstruction");
const expected="(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/damagesource/DamageSource;FLcom/llamalad7/mixinextras/injector/wrapoperation/Operation;)Z";
const errors=log.split("\n").map((text,i)=>({line:i+1,text})).filter(x=>x.text.includes("observeBaseHurt")&&x.text.includes("Expected signature: "+expected));
need(errors.length>0,"actual expected signature");
const method=native.split("\n").slice(2757,2895).join("\n");
need(method.includes("74: aload_0")&&method.includes("77: invokespecial #592")&&method.includes("Method net/minecraft/world/entity/monster/Monster.hurt:(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),"actual special call");
need(method.includes("0     183     0  this   Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;"),"receiver slot");
return {schema:1,static_only:true,input_identities:Object.fromEntries(Object.entries(input).map(([k,v])=>[k,H.identity(v)])),whole_file_forward_reverse:true,strict_patch_forward_reverse:true,hunks:1,changed_bytes:9,all_other_bytes_preserved:true,expected_runtime_signature:expected,first_literal_error:errors[0],native_literal:method.slice(method.indexOf("        74: aload_0"),method.indexOf("        82: iload")),receiver_lvt:"0     183     0  this   Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;",native_runtime_not_run:true};
})