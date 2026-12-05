(function verifyReceiverCorrection(input,H){
"use strict";const ok=(v,m)=>{if(!v)throw new Error(m)};
const{base,candidate,patch,derivation,log,javap,parentTreeProof,wrapperBase,wrapperCandidate,wrapperDerivation}=input;
ok(H.blob(base)==="855e0603988d1868ca9dc88269c931f3b04547ca"&&H.blob(candidate)==="5a8edbf6afb883758439fd82180f24b4938ef502","source identities");
ok(derivation.edits.length===1,"one edit");const e=derivation.edits[0];
ok(base.indexOf(e.old)===e.offset_utf16&&base.indexOf(e.old,e.offset_utf16+1)<0,"unique old");
ok(base.slice(0,e.offset_utf16)+e.new+base.slice(e.offset_utf16+e.old.length)===candidate,"indexed forward");
ok(candidate.slice(e.offset_utf16,e.offset_utf16+e.new.length)===e.new&&candidate.slice(0,e.offset_utf16)+e.old+candidate.slice(e.offset_utf16+e.new.length)===base,"indexed reverse");
ok(H.utf8(candidate).length-H.utf8(base).length===9,"exact nine bytes");
const ls=patch.trimEnd().split("\n"),header=ls.findIndex(x=>x.startsWith("@@ ")),m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(ls[header]);ok(m,"one hunk");
const old=[],next=[];for(const line of ls.slice(header+1)){ok(/^[ +\-]/.test(line),"patch line");if(line[0]!=="+")old.push(line.slice(1));if(line[0]!=="-")next.push(line.slice(1));}
ok(old.length===Number(m[2])&&next.length===Number(m[4]),"hunk counts");const a=base.slice(0,-1).split("\n"),b=candidate.slice(0,-1).split("\n"),start=Number(m[1])-1;
ok(a.slice(start,start+old.length).join("\n")===old.join("\n")&&b.slice(Number(m[3])-1,Number(m[3])-1+next.length).join("\n")===next.join("\n"),"hunk contexts");
ok([...a.slice(0,start),...next,...a.slice(start+old.length)].join("\n")+"\n"===candidate,"full patch forward");
ok([...b.slice(0,start),...old,...b.slice(start+next.length)].join("\n")+"\n"===base,"full patch reverse");
const target='target="Lnet/minecraft/world/entity/monster/Monster;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"';
ok(base.includes(target)&&candidate.includes(target),"unchanged target owner");
ok(candidate.includes("try{value=original.call(receiver,source,amount);normal=true;return value;}")&&candidate.includes("finally{NativeCoreDamageObservation.baseHurtReturned(receiver,source,normal,value);}"),"same original forwarding and finally");
ok(candidate.includes("import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;"),"existing receiver import");
ok(log.includes("Expected signature: "+derivation.expected_runtime_handler_descriptor),"actual expected handler descriptor");
ok(javap.includes("77: invokespecial #592")&&javap.includes("Method net/minecraft/world/entity/monster/Monster.hurt:(Lnet/minecraft/world/damagesource/DamageSource;F)Z")&&javap.includes("0     183     0  this   Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;"),"pinned special call and this local");
ok(parentTreeProof.candidate_commit===derivation.parent_commit&&parentTreeProof.candidate_tree===derivation.parent_tree&&parentTreeProof.actual_changes.some(x=>x.path===derivation.path&&x.sha===H.blob(base)),"previous complete actual parent binding");
let w=wrapperBase;for(const x of wrapperDerivation.changes){ok(w.slice(x.index,x.index+x.from.length)===x.from,"wrapper forward site");w=w.slice(0,x.index)+x.to+w.slice(x.index+x.from.length);}ok(w===wrapperCandidate,"wrapper forward");
for(const x of [...wrapperDerivation.changes].reverse()){ok(w.slice(x.index,x.index+x.to.length)===x.to,"wrapper reverse site");w=w.slice(0,x.index)+x.from+w.slice(x.index+x.to.length);}ok(w===wrapperBase,"wrapper reverse");
const job=s=>s.slice(s.indexOf("jobs:\n"));ok(job(wrapperCandidate)===job(wrapperBase),"entire Windows job exact");
return{schema:1,kind:"single_receiver_source_and_complete_wrapper_preservation",source:H.identity(candidate),source_base:H.identity(base),patch:H.identity(patch),indexed_derivation:H.identity(JSON.stringify(derivation,null,2)+"\n"),one_parameter_only:true,byte_delta:9,complete_source_forward_reverse:true,complete_patch_forward_reverse:true,target_owner_unchanged:true,native_original_call_arguments_return_finally_unchanged:true,actual_error_descriptor_matches:true,pinned_invokespecial_this_binding:true,wrapper:H.identity(wrapperCandidate),wrapper_base:H.identity(wrapperBase),wrapper_three_metadata_edits_only:true,whole_job:H.identity(job(wrapperCandidate)),whole_job_byte_exact:true,scope:"Pure V8 exact-source proof; no compilation, Mixin application, native execution or original request."};
})