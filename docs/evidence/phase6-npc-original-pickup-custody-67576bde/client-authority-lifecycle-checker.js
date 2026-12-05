(function verifyPickupGuard(input,H){
 const checks=[];function need(x,label){if(!x)throw Error(label);checks.push(label);}
 function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const ka=Object.keys(a).sort(),kb=Object.keys(b).sort();return ka.length===kb.length&&ka.every((k,i)=>k===kb[i]&&same(a[k],b[k]));}
 const manifest=JSON.parse(input.manifest),map=JSON.parse(input.map),d=JSON.parse(input.derivation);
 need(H.blob(input.manifest)==="9aeef9cae92ff5f615c21117de643ef9d4a1f28f","MANIFEST_IDENTITY");
 need(H.blob(input.map)==="176c72f97aee8d2c61e850916ae3fe0a46a850af","MAP_IDENTITY");
 need(H.blob(input.derivation)==="1ff14cb69301be71500f8ebd021a45f10c4040fe","DERIVATION_IDENTITY");
 need(H.blob(input.patch)==="0c85b68082003129e40dc630163cd690cbbfbe23","UNIFIED_IDENTITY");
 need(manifest.base_commit==="67576bde56cdad99d6653fc2a381e1e422b69bcf"&&manifest.base_tree==="78aa3dc38d8ac1043460e18a2d6c6c772b31ecc9"&&manifest.ready===false&&manifest.candidate_commit===null,"SOURCE_PENDING_PARENT");
 need(d.base_commit===manifest.base_commit&&map.base_commit===manifest.base_commit&&manifest.files.length===5&&d.files.length===5&&map.elements.length===5,"FIVE_FILE_SCOPE");
 let edits=0;const fileProof=[];
 for(const f of manifest.files){
  const a=input.files[f.path].baseline,b=input.files[f.path].candidate,df=d.files.find(x=>x.path===f.path);
  need(same(H.identity(a),f.baseline)&&same(H.identity(b),f.candidate),"COMPLETE_FILE_IDENTITIES_"+f.path);
  need(df&&same(df.baseline,f.baseline)&&same(df.candidate,f.candidate)&&df.edits.length===f.edits,"DERIVATION_BINDING_"+f.path);
  need(map.elements.some(x=>x.path===f.path&&x.mode==="100644"&&x.type==="blob"&&x.sha===f.candidate.git_blob),"TREE_ELEMENT_"+f.path);
  let forward=a;for(const e of df.edits){need(forward.slice(e.index,e.index+e.before.length)===e.before,"INDEXED_FORWARD_PREIMAGE_"+f.path+"_"+e.index);forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);}
  need(forward===b,"FULL_INDEXED_FORWARD_"+f.path);
  let reverse=b;for(const e of [...df.edits].reverse()){need(reverse.slice(e.index,e.index+e.after.length)===e.after,"INDEXED_REVERSE_PREIMAGE_"+f.path+"_"+e.index);reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
  need(reverse===a,"FULL_INDEXED_REVERSE_"+f.path);edits+=df.edits.length;
  fileProof.push({path:f.path,baseline:f.baseline,candidate:f.candidate,indexed_spans:df.edits.length});
 }
 need(edits===11,"ELEVEN_INDEXED_SPANS");
 function parsePatch(raw){
  const lines=raw.split("\n");need(lines.pop()==="","PATCH_LF_END");
  let file=null,hunk=null;const files=[];
  for(const line of lines){
   if(line.startsWith("diff --git ")){const m=/^diff --git a\/(.+) b\/(.+)$/.exec(line);need(m&&m[1]===m[2],"PATCH_PATH_PAIR");file={path:m[1],hunks:[]};files.push(file);hunk=null;}
   else if(line.startsWith("@@ ")){const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(line);need(file&&m,"PATCH_HUNK_HEADER");hunk={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],lines:[]};file.hunks.push(hunk);}
   else if(hunk){need([" ","+","-"].includes(line[0]),"PATCH_BODY_PREFIX");hunk.lines.push(line);}
   else need(file&&(/^(index |new file mode |deleted file mode |--- |\+\+\+ )/.test(line)),"PATCH_PREAMBLE");
  }
  return files;
 }
 const patches=parsePatch(input.patch);need(patches.length===5,"FIVE_UNIFIED_FILES");
 function apply(raw,p,reverse){
  need(raw===""||raw.endsWith("\n"),"SOURCE_LF_END");
  const src=raw===""?[]:raw.slice(0,-1).split("\n"),out=[];let cursor=0;
  for(const h of p.hunks){
   const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount,pos=count===0?start:start-1;
   need(pos>=cursor&&pos<=src.length,"PATCH_ORDER");out.push(...src.slice(cursor,pos));cursor=pos;
   let oldN=0,newN=0;
   for(const l of h.lines){
    const c=reverse?(l[0]==="+"?"-":l[0]==="-"?"+":" "):l[0],v=l.slice(1);
    if(c===" "||c==="-"){need(src[cursor]===v,"PATCH_EXACT_PREIMAGE");cursor++;oldN++;}
    if(c===" "||c==="+"){out.push(v);newN++;}
   }
   need(oldN===(reverse?h.newCount:h.oldCount)&&newN===(reverse?h.oldCount:h.newCount),"PATCH_COUNTS");
  }
  out.push(...src.slice(cursor));return out.length?out.join("\n")+"\n":"";
 }
 let hunks=0;
 for(const p of patches){
  const f=input.files[p.path];need(!!f,"PATCH_KNOWN_FILE");
  need(apply(f.baseline,p,false)===f.candidate,"COMPLETE_UNIFIED_FORWARD_"+p.path);
  need(apply(f.candidate,p,true)===f.baseline,"COMPLETE_UNIFIED_REVERSE_"+p.path);hunks+=p.hunks.length;
 }
 need(hunks===10,"TEN_UNIFIED_HUNKS");
 function maskJava(raw){
 let out="",state="code";for(let i=0;i<raw.length;i++){const c=raw[i],n=raw[i+1];
 if(state==="line"){if(c==="\n"){out+="\n";state="code";}else out+=" ";continue;}
 if(state==="block"){if(c==="*"&&n==="/"){out+="  ";i++;state="code";}else out+=c==="\n"?"\n":" ";continue;}
 if(state==="string"||state==="char"){if(c==="\\"){out+="  ";i++;}else if((state==="string"&&c==='"')||(state==="char"&&c==="'")){out+=" ";state="code";}else out+=c==="\n"?"\n":" ";continue;}
 if(c==="/"&&n==="/"){out+="  ";i++;state="line";}else if(c==="/"&&n==="*"){out+="  ";i++;state="block";}else if(c==='"'){out+=" ";state="string";}else if(c==="'"){out+=" ";state="char";}else out+=c;
 }if(out.length!==raw.length||!["code","line"].includes(state))throw Error("JAVA_MASK");return out;
}
 function method(raw,name){const mask=maskJava(raw),re=new RegExp("^    \\S[^\\n;{}]*\\b"+name+"\\([^;{}]*\\)\\s*\\{","m"),m=re.exec(mask);if(!m)throw Error("METHOD_"+name);let open=m.index+m[0].lastIndexOf("{"),depth=0,end=-1;for(let i=open;i<mask.length;i++){if(mask[i]==="{")depth++;else if(mask[i]==="}"&&--depth===0){end=i+1;break;}}if(end<0)throw Error("CLOSE_"+name);return raw.slice(m.index,end);}
 const prodPath="addon/src/main/java/com/huntersandgates/equipment/NativeAegisDiscovery.java",helperPath="addon/src/gameTest/java/com/huntersandgates/test/NativeCoreCollectionObservation.java";
 const prod=input.files[prodPath].candidate,base=input.files[prodPath].baseline,h=input.files[helperPath].candidate,hb=input.files[helperPath].baseline;
 const protectedProof=[];
 for(const {kind,name}of input.protectedMethods){
  const a=method(kind==="production"?base:hb,name),b=method(kind==="production"?prod:h,name);
  need(a===b,"PROTECTED_METHOD_"+kind+"_"+name);protectedProof.push({kind,name,...H.identity(a)});
 }
 need(protectedProof.length===47&&protectedProof.filter(x=>x.kind==="production").length===16,"FORTY_SEVEN_PROTECTED_METHODS");
 const subscriber=method(prod,"originalNpcCorePickup"),classify=method(prod,"reservedNpcOriginal");
 for(const s of ['event.getPlayer() instanceof ServerPlayer player','reservedNpcOriginal(player,event.getItemEntity())','event.setCanPickup(TriState.FALSE)'])need(subscriber.includes(s),"SUBSCRIBER_"+s);
 need(prod.includes("@SubscribeEvent(priority=EventPriority.NORMAL)\n    public static void originalNpcCorePickup"),"NORMAL_PUBLIC_EVENT");
 for(const s of ['!ModList.get().isLoaded("hunter_society")','drop.level() instanceof ServerLevel level','player.level()!=level','!level.getServer().isSameThread()','drop.isRemoved()','!drop.isAlive()','level.getEntity(drop.getUUID())!=drop','drop.getItem().getCount()!=1','!ledger.healthy()||ledger.issued()','!authentic(discovery,discovery.finder(),drop.getItem())','proof.hasUUID("body")','level.getEntity(proof.getUUID("body")) instanceof HunterEntity body','discovery.finder().equals(npcCoreOwner(body,drop))'])need(classify.includes(s),"AUTHORITY_"+s);
 need((classify.match(/npcCoreOwner\(/g)||[]).length===1&&!subscriber.includes("TriState.TRUE")&&!classify.includes("TriState.TRUE"),"ONE_COMPLETE_AUTHORITY_NO_TRUE");
 need(!/\.(?:setTarget|setPickUpDelay|setDefaultPickUpDelay|setItem|discard|teleport|moveTo)\(/.test(subscriber+classify),"NO_NEW_ACTOR_OR_ITEM_MUTATION");
 const pickup=method(h,"pickupPreReturned"),collection=method(h,"rememberOriginalCollection"),finish=method(h,"finishPickupVerdicts");
 for(const s of ['item!=watch.drop||player!=watch.originalPlayer','watch.thread!=Thread.currentThread()','item.level()!=state.level||player.level()!=state.level','event.getItemEntity()!=item||event.getPlayer()!=player','long sequence=++state.finalReturns','if(sequence>state.pre.limit)','event.canPickup()!=TriState.FALSE||item.hasPickUpDelay()','if(!state.firstFinalRefusal.isEmpty())return','stream.skip(1).limit(9)','Math.min(8,frames.size())'])need(pickup.includes(s),"FINAL_POINT_"+s);
 need(pickup.indexOf("long sequence=++state.finalReturns")<pickup.indexOf("event.canPickup()!=TriState.FALSE||item.hasPickUpDelay()"),"EARLY_DELAY_RETURNS_CONSUME_CAP");
 need(h.includes("final DropRows pre=new DropRows(64)")&&h.includes('if(!Boolean.getBoolean("huntersgates.npcCoreDamageObservation"))return'),"EXISTING_64_AND_DAMAGE_ARM");
 for(const s of ['!Boolean.TRUE.equals(call.facts.get("collect.drop_same_object"))','watch.thread!=Thread.currentThread()','state.firstOriginalCollection=Map.copyOf(row);state.firstCollectionNano=nano'])need(collection.includes(s),"ORIGINAL_COLLECTION_"+s);
 need(method(h,"result")===method(hb,"result").replace('call.watch.collectionReturns++;if(Boolean.TRUE.equals(value))call.watch.collectionTrue++;','call.watch.collectionReturns++;if(Boolean.TRUE.equals(value)){\n                call.watch.collectionTrue++;rememberOriginalCollection(call);\n            }'),"SINGLE_TRUE_RETURN_BRIDGE");
 need(method(h,"finish")===method(hb,"finish").replace("            finishDropObservation(watch,trigger);\n","            finishPickupVerdicts(watch,trigger);\n            finishDropObservation(watch,trigger);\n"),"SINGLE_FINISH_BRIDGE");
 need(!/\.(?:setCanPickup|setReturnValue|cancel|setTarget|setItem|discard|teleport)\(/.test(pickup+collection+finish)&&!/(?:npcCoreOwner|npcParty|collectCore)\(/.test(pickup+collection+finish),"NEW_WITNESS_PASSIVE_NO_AUTHORITY_REQUERY");
 for(const s of ['"none_observed":"observed"','state.firstCollectionNano-state.firstRefusalNano>0','"item_player_touch_frame"','state.finalVerdictErrors==0','state.finalWrongThread==0&&state.finalWrongWorld==0','length>4096||json.lines().anyMatch(line->line.length()>512)','HG_NPC_CORE_PICKUP_VERDICT_UNAVAILABLE payload_bound'])need(finish.includes(s),"MARKER_"+s);
 const mix=input.files["addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCorePickupVerdictObservationMixin.java"].candidate;
 need(mix.includes('@Mixin(value=EventHooks.class,remap=false)')&&mix.includes('at=@At("RETURN"),require=1')&&mix.includes('private static void huntersgates$pickupReturned(ItemEntity item,Player player,'),"PUBLIC_STATIC_RETURN_INJECTION");
 need(mix.includes('fireItemPickupPre(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/entity/player/Player;)Lnet/neoforged/neoforge/event/entity/player/ItemEntityPickupEvent$Pre;'),"EXACT_PUBLIC_DESCRIPTOR");
 need(mix.includes("NativeCoreCollectionObservation.pickupPreReturned(item,player,result.getReturnValue());")&&!/cancellable|setReturnValue|\.cancel\(/.test(mix),"RETURN_OBJECT_UNCHANGED");
 const plugin=input.files["addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreObservationPlugin.java"].candidate;
 need(plugin.includes('Boolean.getBoolean("huntersgates.npcAegisAcquisition")')&&plugin.includes('||mixin.endsWith(".NativeCorePickupVerdictObservationMixin")')&&plugin.includes('Boolean.getBoolean("huntersgates.npcCoreDamageObservation")'),"EXISTING_GENUINE_AND_DAMAGE_GATES");
 const configPath="addon/src/gameTest/resources/huntersgates.game_test.npc_core_damage_observation.mixins.json",oldConfig=JSON.parse(input.files[configPath].baseline),newConfig=JSON.parse(input.files[configPath].candidate);
 need(same(newConfig,{...oldConfig,mixins:[...oldConfig.mixins,"NativeCorePickupVerdictObservationMixin"]}),"ONLY_TEST_CONFIG_ADDITION");
 for(const [name,sha]of Object.entries({apiPickup:"70c69ac5a34f132214b5bf6fefd389af4f8f7629",apiHooks:"c0202f84b30303c24e14d41eeebb5f0161c31552",apiItemPatch:"71d2564a7f6dd67dea58bdc981b3ad1658bee539",ledger:"d48a7ba4b2916a7e6e3f739e5b4b3ca30ea98fe6",escrowMixin:"2a3fce0b26951a6bbd0072a1179729a4e8ecfd7d"}))need(H.blob(input[name])===sha,"PRIMARY_IDENTITY_"+name);
 need(input.apiHooks.includes("public static ItemEntityPickupEvent.Pre fireItemPickupPre(ItemEntity itemEntity, Player player) {\n        return NeoForge.EVENT_BUS.post(new ItemEntityPickupEvent.Pre(player, itemEntity));\n    }"),"DISPATCH_RETURNS_EVENT");
 need(input.apiItemPatch.includes("var result = net.neoforged.neoforge.event.EventHooks.fireItemPickupPre(this, p_32040_).canPickup();")&&input.apiItemPatch.includes("if (result.isFalse()) {\n+                return;"),"FALSE_BEFORE_NATIVE_ADD");
 need(input.ledger.includes("public boolean healthy(){return quarantined==null&&!unreadable;}"),"PUBLIC_HEALTHY_METHOD");
 need(input.escrowMixin.includes('try{boolean value=original.call(hunter,drop);NativeCoreCollectionObservation.result("returned",value);return value;}\n        finally{NativeCoreCollectionObservation.leave(scope);}'),"ORIGINAL_COLLECT_TRUE_OBSERVATION_SITE");
 need(H.utf8(input.markerProjection).length===3162&&input.markerProjectionProof.bytes===3162&&input.markerProjectionProof.max_line===181,"COMPLETE_ASCII_FIELD_UNION_SIZE");
 return{schema:1,kind:"independent_npc_pickup_guard_source_preservation_proof",status:"clear",manifest:H.identity(input.manifest),source_map:H.identity(input.map),derivation:H.identity(input.derivation),unified_patch:H.identity(input.patch),files:fileProof,indexed_spans:edits,unified_hunks:hunks,full_forward_reverse:true,protected_methods:protectedProof,ascii_marker_projection:input.markerProjectionProof,checks_count:checks.length,checks,scope:"Static V8 reconstruction and source/API review only; no native execution or accepted event/log simulation. The source guard and passive observation require actual qualification."};
})