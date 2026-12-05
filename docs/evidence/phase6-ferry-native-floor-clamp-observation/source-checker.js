function checkF174ClampSource(G,I){
 "use strict";
 const checks=[];function ok(label,value,detail){checks.push({label,ok:!!value,...(detail===undefined?{}:{detail})});if(!value)throw Error(label);}
 const D=JSON.parse(I.derivation),M=JSON.parse(I.manifest),S=JSON.parse(I.map),P=JSON.parse(I.projection);
 const expectedInputs={baseHelper:"fcf7087caa02dc143dee0aefa073ee182eb6638c",baseMixin:"7219aa1d81dd0ca139085d104e5e7080a14f20db",helper:"82befc2dcc658bed7f300a4f5a72642295687cb1",mixin:"87b2b8dc610abf87df364d934b1272f2353c27ba",derivation:"52e544cb7f971438b3c9b3fd4acd4a03cd598114",patch:"73f6f9be89bd37d67a91d7ca24ebeb5cc6b1f336",manifest:"3b53b0d358f0a14675678f4722cedcd93794edce",map:"aef84574f3cba59efebbf64a0b92155fd7488dbe",installed:"30b175b7ec5d26aaae7479177706d2f1bbaee8d5",installedBinding:"a997bff08227a2f61d37b54ad8710eca0ba5a935",plugin:"69947259eb21e97670531d2ce70f5a6081900d31",upstreamRiding:"14e4e5f1a7cdc69b7c094ac0a30cde84576356e3",actualReport:"59e4085e331b98b06654fafa7490084fcaccd381"};
 const inputIdentities={};
 for(const [name,sha]of Object.entries(expectedInputs)){inputIdentities[name]=G.identity(I[name]);ok("frozen full input "+name,inputIdentities[name].git_blob===sha);}

 const bases=[I.baseHelper,I.baseMixin],next=[I.helper,I.mixin],paths=M.source_files.map(f=>f.path);
 ok("exact two replacement source files",D.files.length===2&&S.elements.length===2&&M.change_counts.replacements===2&&M.change_counts.additions===0&&M.change_counts.deletions===0);
 let spanCount=0;
 for(let f=0;f<D.files.length;f++){
  const d=D.files[f];ok("base identity "+f,JSON.stringify(G.identity(bases[f]))===JSON.stringify(d.base));
  ok("result identity "+f,JSON.stringify(G.identity(next[f]))===JSON.stringify(d.result));
  ok("map/result tuple "+f,S.elements[f].path===d.path&&S.elements[f].sha===d.result.git_blob&&S.elements[f].mode==="100644"&&S.elements[f].type==="blob");
  let v=bases[f];
  for(const [j,e]of d.edits.entries()){spanCount++;ok("indexed before "+f+":"+j,v.slice(e.at_character,e.at_character+e.before.length)===e.before);v=v.slice(0,e.at_character)+e.after+v.slice(e.at_character+e.before.length);}
  ok("whole indexed forward "+f,v===next[f]);
  for(let j=d.edits.length-1;j>=0;j--){const e=d.edits[j];ok("indexed after "+f+":"+j,v.slice(e.at_character,e.at_character+e.after.length)===e.after);v=v.slice(0,e.at_character)+e.before+v.slice(e.at_character+e.after.length);}
  ok("whole indexed reverse "+f,v===bases[f]);
  const a=I.actualEntries.find(r=>r.path===d.path);ok("fresh exact parent leaf "+f,a&&a.ref===M.base_commit&&a.sha===d.base.git_blob&&a.size===d.base.size_bytes);
 }
 ok("eight complete indexed edits",spanCount===8);
 function applyPatch(base,patch,reverse){
  const rows=patch.split("\n"),B=base.split("\n");ok("patch base final LF",B.pop()==="");const out=[];let cursor=0,hunks=0;
  for(let i=0;i<rows.length;i++){
   const match=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(rows[i]);if(!match)continue;
   const start=Number(match[reverse?3:1])-1,expectedOld=Number(match[reverse?4:2]),expectedNew=Number(match[reverse?2:4]);
   ok("patch ordered start "+hunks,start>=cursor);out.push(...B.slice(cursor,start));cursor=start;let old=0,now=0;hunks++;
   for(i++;i<rows.length&&!rows[i].startsWith("@@ ")&&!rows[i].startsWith("diff --git ");i++){
    const row=rows[i];if(row===""){i--;break;}let mark=row[0];if(!" +-".includes(mark)){i--;break;}
    if(reverse)mark=mark==="+"?"-":mark==="-"?"+":mark;
    const text=row.slice(1);
    if(mark!=="+"){ok("patch literal line "+hunks+":"+old,B[cursor]===text);cursor++;old++;}
    if(mark!=="-"){out.push(text);now++;}
   }
   i--;ok("patch declared counts "+hunks,old===expectedOld&&now===expectedNew);
  }
  out.push(...B.slice(cursor));return {text:out.join("\n")+"\n",hunks};
 }
 const patchFiles=I.patch.split(/(?=^diff --git )/m).filter(Boolean);ok("two unified file patches",patchFiles.length===2);
 let hunks=0;
 for(let f=0;f<2;f++){
  ok("unified paths "+f,patchFiles[f].startsWith("diff --git a/"+paths[f]+" b/"+paths[f]+"\n--- a/"+paths[f]+"\n+++ b/"+paths[f]+"\n"));
  const forward=applyPatch(bases[f],patchFiles[f],false),reverse=applyPatch(next[f],patchFiles[f],true);
  ok("whole unified forward "+f,forward.text===next[f]);ok("whole unified reverse "+f,reverse.text===bases[f]);hunks+=forward.hunks;
 }
 ok("six complete unified hunks",hunks===6);
 function masked(source){
  let out="",mode="code";
  for(let i=0;i<source.length;i++){
   const c=source[i],n=source[i+1];if(mode==="line"){out+=c==="\n"?"\n":" ";if(c==="\n")mode="code";continue;}
   if(mode==="block"){if(c==="*"&&n==="/"){out+="  ";i++;mode="code";}else out+=c==="\n"?"\n":" ";continue;}
   if(mode==="string"||mode==="char"){if(c==="\\"){out+="  ";i++;}else{out+=c==="\n"?"\n":" ";if(c===(mode==="string"?'"':"'"))mode="code";}continue;}
   if(c==="/"&&n==="/"){out+="  ";i++;mode="line";}else if(c==="/"&&n==="*"){out+="  ";i++;mode="block";}
   else if(c==='"'||c==="'"){out+=" ";mode=c==='"'?"string":"char";}else out+=c;
  }
  return out;
 }
 function definitions(source){
  const mask=masked(source),re=/^    (?:public|private|protected)\s+[^\n]*?\b([A-Za-z_$][A-Za-z0-9_$]*)\s*\(/gm,found=[];
  for(const m of mask.matchAll(re)){let p=m.index+m[0].lastIndexOf("("),depth=0,end=-1;
   for(let j=p;j<mask.length;j++){if(mask[j]==="(")depth++;if(mask[j]===")"&&--depth===0){end=j+1;break;}}
   if(end<0)throw Error("parameters");let open=mask.indexOf("{",end),semi=mask.indexOf(";",end);if(open<0||semi>=0&&semi<open)continue;
   depth=0;for(let j=open;j<mask.length;j++){if(mask[j]==="{")depth++;if(mask[j]==="}"&&--depth===0){found.push({name:m[1],text:source.slice(m.index,j+1),start:m.index,end:j+1});break;}}
  }
  return found;
 }
 const exceptions=new Set(["addFerryStartSnapshot","nativeClear","finishAndSnapshot"]);
 const protectedDefs=[];
 for(const d of definitions(I.baseHelper)){if(exceptions.has(d.name))continue;ok("protected helper definition "+d.name,I.helper.includes(d.text));protectedDefs.push({name:d.name,identity:G.identity(d.text)});}
 for(const d of definitions(I.baseMixin)){ok("protected mixin definition "+d.name,I.mixin.includes(d.text));protectedDefs.push({name:d.name,identity:G.identity(d.text)});}
 const oldDefs=definitions(I.baseHelper),newDefs=definitions(I.helper);
 const byName=(defs,name)=>defs.find(x=>x.name===name).text;
 ok("snapshot bridge only",byName(newDefs,"addFerryStartSnapshot").replace("        addFerryMoveSnapshot(out);\n","")===byName(oldDefs,"addFerryStartSnapshot"));
 ok("actual clear bridge only",byName(newDefs,"nativeClear").replace("        moveClear(site,originalVehicle);\n","")===byName(oldDefs,"nativeClear"));
 ok("terminal retained-map cleanup only",byName(newDefs,"finishAndSnapshot").replace("STARTS.clear();MOVES.clear();","STARTS.clear();")===byName(oldDefs,"finishAndSnapshot"));
 const newMove=byName(definitions(I.mixin),"huntersgates$move"),newClamp=byName(definitions(I.mixin),"huntersgates$clamp");
 ok("move original once",newMove.split("original.call(").length===2&&newMove.includes("original.call(elapsed,vehicle,car,floors,front,back,connection,pose);returned=true;"));
 ok("clamp original once",newClamp.split("original.call(").length===2&&newClamp.includes("original.call(floors,x,z,offsets);returned=true;"));
 ok("move original finally",newMove.includes("finally{RailPassengerProtocolObservation.endMove(call,returned,"));
 ok("clamp original finally",newClamp.includes("finally{RailPassengerProtocolObservation.endClamp(call,returned,offsets);}"));
 ok("new native original exceptions not caught",!newMove.includes("catch(")&&!newClamp.includes("catch("));
 ok("four static sites require and allow",I.mixin.includes('target="Lorg/mtr/client/VehicleRidingMovement;clampPosition(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;DDLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;)V"),require=4,allow=4)'));
 const installed=I.installed.split("\n"),moveHead=installed.findIndex(s=>s.startsWith("org/mtr/client/VehicleRidingMovement.movePlayer(JJI"));
 let moveEnd=moveHead+1;while(moveEnd<installed.length&&!/^org\//.test(installed[moveEnd]))moveEnd++;
 const nativeBody=installed.slice(moveHead,moveEnd).join("\n")+"\n";
 ok("exact pinned move code",nativeBody.includes("code_sha256=65722038ea66f52d2bc9e54aaaf5f1e9d7be485a8713c14ec4a61e05e3ea5f26 bytes=1123"));
 const sites=[...nativeBody.matchAll(/^\s*(\d+) invokestatic\s+\S+\s+org\/mtr\/client\/VehicleRidingMovement\.clampPosition:\(Lorg\/mtr\/libraries\/it\/unimi\/dsi\/fastutil\/objects\/ObjectArrayList;DDLorg\/mtr\/libraries\/it\/unimi\/dsi\/fastutil\/objects\/ObjectArrayList;\)V/gm)].map(m=>Number(m[1]));
 ok("exact installed four call offsets",JSON.stringify(sites)==="[740,767,794,821]");
 for(const token of ["826 invokevirtual","833 invokestatic","845 putstatic","org/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList.isEmpty:()Z"])ok("original aggregate/clear "+token,nativeBody.includes(token));
 ok("private installed clamp body unavailable",!/^org\/mtr\/client\/VehicleRidingMovement\.clampPosition\(/m.test(I.installed));
 for(const [name,pattern]of [["list size","ObjectArrayList.size:()I"],["list get","ObjectArrayList.get:(I)Ljava/lang/Object;"],["Vec3 x","Vec3.x:D"],["Vec3 y","Vec3.y:D"],["Vec3 z","Vec3.z:D"]])ok("saved operand accessor "+name,I.installed.includes(pattern));
 for(const field of ["minX","minY","minZ","maxX","maxY","maxZ"])ok("existing observed AABB field "+field,I.baseHelper.includes("box."+field));
 for(const token of ["ObjectBooleanImmutablePair<AABB>","floorOrDoorway.left()","floorOrDoorway.rightBoolean()"])ok("upstream supporting pair "+token,I.upstreamRiding.includes(token));
 for(const token of ['"mtr".equals(mod.getModId())','"4.1.0-beta.2".equals','Boolean.getBoolean("huntersgates.ferryProtocolObservation")',"if(!enabled)return false;"])ok("unchanged plugin gate "+token,I.plugin.includes(token));
 const bm=byName(newDefs,"beginMove"),bc=byName(newDefs,"beginClamp"),em=byName(newDefs,"endMove"),ec=byName(newDefs,"endClamp"),clear=byName(newDefs,"moveClear");
 for(const token of ["if(!FERRY_ENABLED||closed)return null;","if(previous!=null){capture=new Move(previous);MOVE.set(capture);}","if(vehicle==0||beforeVehicle!=vehicle||beforeCar!=car)return capture;","car!=scope.selectedCar","closed||scope!=active||session==null||scope.session!=session"])ok("exact move arming gate "+token,bm.includes(token));
 ok("nested masking before current scope lookup",bm.indexOf("MOVE.set(capture)")<bm.indexOf("Context scope=client"));
 ok("unscoped top-level allocates no frame before gate",bm.indexOf("if(capture==null){capture=new Move(null)")>bm.indexOf("scope!=active"));
 ok("actual clear original vehicle binding",clear.includes("capture.originalVehicle!=originalVehicle"));
 ok("no re-evaluated clear predicate",!clear.includes(".isEmpty(")&&!clear.includes("offsets.size(")&&!clear.includes("floors.size("));
 ok("finally clears both original supplied refs",em.includes("finally{if(capture!=null){capture.suppliedFloors=null;capture.firstOffsets=null;}}"));
 ok("finally token restore and closed return",em.includes("MOVE.get()!=capture")&&em.includes("MOVE.remove()")&&em.includes("MOVE.set(capture.previous)")&&em.includes("capture.context==0||closed"));
 ok("post-close capture not retained",em.includes("if(closed||session==null||session.id!=capture.session)return;"));
 ok("same current move token on return",ec.includes("if(MOVE.get()!=capture){error();return;}"));
 ok("live payload snapshots no raw refs",em.includes('row.put("arguments",capture.arguments)')&&em.includes('row.put("floor_snapshots",List.copyOf(capture.floorSnapshots))')&&!em.includes('row.put("suppliedFloors"'));
 for(const token of ["MOVE_CONTEXT_LIMIT=2","CLAMP_CALL_LIMIT=4","CLAMP_FLOOR_LIMIT=16","CLAMP_FLOOR_SNAPSHOT_LIMIT=1","CLAMP_OFFSET_LIMIT=4","OUTPUT_BYTES=128*1024"])ok("unchanged or new finite bound "+token,I.helper.includes(token));
 ok("floor capture bounded before get",I.helper.includes("retained=Math.min(size,CLAMP_FLOOR_LIMIT)")&&I.helper.includes("for(int i=0;i<retained;i++)"));
 ok("offset capture bounded",I.helper.includes("retained=Math.min(size,CLAMP_OFFSET_LIMIT)"));
 ok("clamp details bounded before list inspection",bc.indexOf("index>CLAMP_CALL_LIMIT")<bc.indexOf("floorOperands(floors)"));
 ok("changed prefix retention omission explicit",bc.includes("floorIndex<0&&capture.floorSnapshots.size()<CLAMP_FLOOR_SNAPSHOT_LIMIT")&&bc.includes('row.put("floor_snapshot_omitted",floorIndex<0)'));
 ok("first/latest/actual-empty only",I.helper.includes("List.of(calls.first,calls.latest,calls.firstEmptyClear)")&&I.helper.includes("if((capture.clearSites&2)!=0&&calls.firstEmptyClear.isEmpty())"));
 ok("existing starts/context/event limits preserved",I.helper.includes("CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024")&&I.helper.includes("START_CONTEXT_LIMIT=3"));
 const additions=D.files.flatMap(f=>f.edits.map(e=>e.after.replace(e.before,""))).join("\n"),code=masked(additions);
 for(const bad of ["getChunk(","getBlockState(","boxContains(","bestPosition(","isSprinting(","getYRot(","setDeltaMovement(","teleportTo(","setTarget(","setInvulnerable(","setReturnValue(","System.currentTimeMillis(","Thread.sleep(",".join("])ok("no new forbidden operation "+bad,!code.includes(bad));
 ok("runtime observer catch path preserved",bc.includes("catch(Throwable ignored){error();return null;}")&&em.includes("catch(Throwable ignored){error();}")&&ec.includes("catch(Throwable ignored){error();}"));
 ok("serialized finite scalar preserves round-trip text",I.helper.includes('Double.isFinite(value)?Double.toString(value):"nonfinite"'));
 ok("prefix scope preserves explicit unknown type",I.helper.includes('return "unsupported_or_unavailable";')&&I.helper.includes('"shorter_retained_prefix"'));
 const originalProtocol=JSON.parse(I.actualReport).native_rail_protocol_observation;
 for(const key of Object.keys(originalProtocol))ok("projection preserves complete old key "+key,JSON.stringify(P.native_rail_protocol_observation[key])===JSON.stringify(originalProtocol[key]));
 ok("projection two contexts",P.native_rail_protocol_observation.local_move_observations.length===2);
 for(const [i,c]of P.native_rail_protocol_observation.local_move_observations.entries()){
  ok("projection three distinct details "+i,c.retained_calls.length===3);
  for(const [j,m]of c.retained_calls.entries()){
   ok("projection full call/floor bounds "+i+":"+j,m.clamps.length===4&&m.floor_snapshots.length===1&&m.floor_snapshots[0].rows.length===16);
   for(const [k,c]of m.clamps.entries())ok("projection full offset bounds "+i+":"+j+":"+k,c.offsets_before.rows.length===4&&c.offsets_after.rows.length===4);
  }
 }
 const projectionBytes=G.utf8(I.projection).length;ok("typed ASCII field-union with complete actual old value below unchanged cap",projectionBytes<=131072,{projection_bytes:projectionBytes,limit:131072});
 return {schema:1,kind:"f174_passive_clamp_exact_source_static_proof",passed:true,check_count:checks.length,checks,base_commit:M.base_commit,input_identities:inputIdentities,source_files:M.source_files,indexed_edits:spanCount,unified_hunks:hunks,protected_definitions:protectedDefs,installed_move_span:G.identity(nativeBody),projection_identity:G.identity(I.projection),limitations:["Static text/hash/source review only; no Java compilation, Mixin application, native operation, fake/synthetic accepted log or original endpoint.","Projection is a pure-V8 typed ASCII field union plus the complete saved actual F174 protocol value; it is not a universal Gson/Unicode/arbitrary-old-record size bound. Original runtime 131072-byte refusal remains authoritative.","Tuple text preserves finite double representations; all nonfinite values use the explicit marker. Prefix equality compares retained serialized representations, not exact nonfinite identity, object identity or unretained suffixes.","The private installed clamp method body and installed resource identity remain unavailable. Public shaded pair accessor use is supported by immutable upstream source, not installed declarations; hosted compile/application and observed actual types remain gates.","Same currently armed context is checked at original move entry; separately recorded controller visit timestamps/identities supply visit correlation. No independent native or authority query is added."]};
}
