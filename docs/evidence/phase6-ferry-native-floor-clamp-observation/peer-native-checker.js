function independentlyCheckF174Clamp(H,I){
const javaMethods=function javaMethods(text){
 const results=[];const re=/^[ \t]*(?:(?:public|private|protected|static|final|synchronized|abstract|default)\s+)*(?:[A-Za-z_$][\w$]*(?:\s*<[^;{}\n]+>)?(?:\[\])?\s+)?([A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*(?:throws\s+[^{}]+)?\{/gm;
 let m;while((m=re.exec(text))){const name=m[1];if(/\brecord\s/.test(m[0]))continue;if(["if","for","while","switch","catch","try","new","synchronized"].includes(name))continue;const open=re.lastIndex-1;let depth=1,quote=null,block=false,line=false,escape=false,i=open+1;
 for(;i<text.length&&depth;i++){const c=text[i],n=text[i+1];if(line){if(c==="\n")line=false;continue;}if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}if(quote){if(escape){escape=false;continue;}if(c==="\\"){escape=true;continue;}if(c===quote)quote=null;continue;}if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}if(c==='"'||c==="'"){quote=c;continue;}if(c==="{")depth++;if(c==="}")depth--;}
 if(depth)throw Error("unclosed "+name);results.push({name,start:m.index,end:i,text:text.slice(m.index,i)});
 }
 return results;
};
const baseCheck=(function checkFerryClamp(H,I,javaMethods){
"use strict";
let count=0;const groups={},protectedMethods=[],identities=[];
function ok(g,n,v){count++;groups[g]=(groups[g]||0)+1;if(!v)throw Error(g+": "+n);}
function occurrences(s,n){return s.split(n).length-1;}
function ident(n,s,id){const a=H.identity(s);ok("identities",n,JSON.stringify(a)===JSON.stringify(id));identities.push({name:n,...a});}
ok("scope","base",I.D.base_commit==="f17427ed6250b529999c92a4d1f3759df0da42cc"&&I.M.base_commit===I.D.base_commit&&I.S.base_commit===I.D.base_commit);
ok("scope","two files",I.D.files.length===2&&I.S.elements.length===2&&I.M.source_files.length===2);
ok("indexed","eight spans",I.D.files.reduce((n,f)=>n+f.edits.length,0)===8);
for(let i=0;i<2;i++){
 const f=I.D.files[i],m=I.M.source_files[i],s=I.S.elements[i];
 ident("base "+i,I.B[i],f.base);ident("candidate "+i,I.C[i],f.result);
 ok("scope","manifest "+i,m.path===f.path&&JSON.stringify(m.base)===JSON.stringify(f.base)&&JSON.stringify(m.result)===JSON.stringify(f.result));
 ok("scope","map "+i,s.path===f.path&&s.sha===f.result.git_blob&&s.base_sha===f.base.git_blob&&s.mode==="100644"&&s.type==="blob"&&s.size_bytes===f.result.size_bytes&&s.sha256===f.result.sha256);
 const rows=I.actual[i].filter(x=>x.path===f.path);ok("actual_parent","leaf "+i,rows.length===1&&rows[0].sha===f.base.git_blob&&rows[0].size===f.base.size_bytes&&rows[0].type==="file");
 let work=I.B[i];
 for(const e of f.edits){ok("indexed","exact forward span",work.slice(e.at_character,e.at_character+e.before.length)===e.before);work=work.slice(0,e.at_character)+e.after+work.slice(e.at_character+e.before.length);}
 ok("indexed","full forward "+i,work===I.C[i]);
 for(const e of [...f.edits].reverse()){ok("indexed","exact reverse span",work.slice(e.at_character,e.at_character+e.after.length)===e.after);work=work.slice(0,e.at_character)+e.before+work.slice(e.at_character+e.after.length);}
 ok("indexed","full reverse "+i,work===I.B[i]);
}
const sections=I.patch.split(/(?=^diff --git )/m).filter(Boolean);ok("unified","two sections",sections.length===2);let hunkCount=0;
for(let k=0;k<2;k++){
 const lines=sections[k].split("\n"),parsed=[],f=I.D.files[k];
 ok("unified","path",lines[0]==="diff --git a/"+f.path+" b/"+f.path);
 for(let i=0;i<lines.length;i++){
  if(!lines[i].startsWith("@@"))continue;
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);ok("unified","header",!!m);
  const h={a:+m[1],n:+m[2],b:+m[3],m:+m[4],rows:[]};
  for(i++;i<lines.length&&!lines[i].startsWith("@@");i++){if(i===lines.length-1&&lines[i]==="")break;ok("unified","opcode",/^[ +\-]/.test(lines[i]));h.rows.push(lines[i]);}
  i--;parsed.push(h);
 }
 hunkCount+=parsed.length;
 for(const reverse of [false,true]){
  const source=reverse?I.C[k]:I.B[k],wanted=reverse?I.B[k]:I.C[k],inLines=source.split("\n"),out=[];ok("unified","LF",inLines.pop()==="");let cursor=0;
  for(const h of parsed){
   const at=(reverse?h.b:h.a)-1;ok("unified","ordered",at>=cursor&&at<=inLines.length);out.push(...inLines.slice(cursor,at));cursor=at;let used=0,made=0;
   for(const r of h.rows){let op=r[0];if(reverse&&op!==" ")op=op==="+"?"-":"+";const text=r.slice(1);if(op!=="+"){ok("unified","exact source",inLines[cursor]===text);cursor++;used++;}if(op!=="-"){out.push(text);made++;}}
   ok("unified","counts",used===(reverse?h.m:h.n)&&made===(reverse?h.n:h.m));
  }
  out.push(...inLines.slice(cursor));ok("unified","complete "+k+"/"+reverse,out.join("\n")+"\n"===wanted);
 }
}
ok("unified","six hunks",hunkCount===6);
const B=I.B.map(javaMethods),C=I.C.map(javaMethods);
const bridges={addFerryStartSnapshot:["        addFerryMoveSnapshot(out);\n",""],nativeClear:["        moveClear(site,originalVehicle);\n",""],finishAndSnapshot:["STARTS.clear();MOVES.clear();","STARTS.clear();"]};
for(let f=0;f<2;f++)for(const m of B[f]){
 const same=C[f].find(x=>x.name===m.name&&x.text===m.text);
 if(same){protectedMethods.push({file:f,name:m.name,identity:H.identity(m.text)});continue;}
 ok("protection","only explicit bridge "+m.name,f===0&&Object.hasOwn(bridges,m.name));
 const after=C[f].find(x=>x.name===m.name),[added,original]=bridges[m.name];
 ok("protection","exact bridge unwrap "+m.name,occurrences(after.text,added)===1&&after.text.replace(added,original)===m.text);
}
ok("protection","50 old definitions exact",protectedMethods.length===50);
const helper=I.C[0],mixin=I.C[1],method=n=>C[0].find(x=>x.name===n).text;
const newCalls=[["huntersgates$move","elapsed,vehicle,car,floors,front,back,connection,pose"],["huntersgates$clamp","floors,x,z,offsets"]];
for(const [name,args]of newCalls){
 const text=C[1].find(x=>x.name===name).text;
 ok("original_calls","exact once "+name,occurrences(text,"original.call(")===1&&text.includes("original.call("+args+");returned=true;"));
 ok("original_calls","static void "+name,text.includes("private static void "));
 ok("original_calls","finally without native catch "+name,text.includes("finally{")&&!/catch\s*\(/.test(text)&&!/cancel\(|setReturnValue/.test(text));
}
ok("original_calls","only two new forwarders",occurrences(mixin,"original.call(")===occurrences(I.B[1],"original.call(")+2);
const sig="(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V";
const csig="(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;DDLorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;)V";
ok("ABI","public overload exact",mixin.includes('@WrapMethod(method="movePlayer'+sig+'",require=1)'));
ok("ABI","private operation exact",mixin.includes("VehicleRidingMovement;clampPosition"+csig)&&mixin.includes("require=4,allow=4"));
ok("ABI","native blob",H.blob(I.native)==="30b175b7ec5d26aaae7479177706d2f1bbaee8d5");
ok("ABI","binding blob",H.blob(I.nativeBinding)==="a997bff08227a2f61d37b54ad8710eca0ba5a935");
const header="org/mtr/client/VehicleRidingMovement.movePlayer"+sig,at=I.native.indexOf(header),end=I.native.indexOf("\norg/",at+header.length),body=I.native.slice(at,end<0?undefined:end+1);
ok("ABI","method code identity",body.startsWith(header+" code_sha256=65722038ea66f52d2bc9e54aaaf5f1e9d7be485a8713c14ec4a61e05e3ea5f26 bytes=1123\n"));
const calls=body.split("\n").filter(s=>s.includes("VehicleRidingMovement.clampPosition:"));
ok("ABI","four pinned sites",JSON.stringify(calls.map(s=>+s.trim().split(/\s+/)[0]))==="[740,767,794,821]");
ok("ABI","four static matching descriptors",calls.every(s=>s.includes("invokestatic")&&s.endsWith("clampPosition:"+csig)));
ok("ABI","actual aggregate empty clear",body.includes(" 826 invokevirtual")&&body.includes(" 829 ifeq")&&body.includes("target=851")&&body.includes(" 833 invokestatic")&&body.includes(" 845 putstatic"));
for(const name of ["ObjectArrayList.size:()I","ObjectArrayList.get:(I)Ljava/lang/Object;","ObjectArrayList.isEmpty:()Z","Vec3.x:D","Vec3.y:D","Vec3.z:D"])ok("ABI","known accessor "+name,I.native.includes(name));
ok("ABI","honest pair gap",!I.native.includes("ObjectBooleanImmutablePair")&&I.M.source_scope.some(x=>x.includes("Public shaded pair accessor declarations")));
for(const f of I.upstream.primary_sources)ident("supporting upstream "+f.key,f.text,f.identity);
ok("ABI","upstream scope",I.upstream.installed_equivalence===false&&I.upstream.model_registration_equivalence===false);
const required=[
 ["scope","beginMove","if(!FERRY_ENABLED||closed)return null;"],
 ["scope","beginMove","if(previous!=null){capture=new Move(previous);MOVE.set(capture);}"],
 ["scope","beginMove","if(vehicle==0||beforeVehicle!=vehicle||beforeCar!=car)return capture;"],
 ["scope","beginMove","if(scope==null||car!=scope.selectedCar)return capture;"],
 ["scope","beginMove","if(closed||scope!=active||session==null||scope.session!=session)return capture;"],
 ["scope","beginClamp","Move capture=MOVE.get();if(capture==null||capture.context==0)return null;"],
 ["scope","endClamp","if(MOVE.get()!=capture){error();return;}"],
 ["scope","moveClear","capture.originalVehicle!=originalVehicle"],
 ["scope","moveClear","if(capture.clears.size()<2)"],
 ["scope","endMove","else if(capture.previous==null)MOVE.remove();else MOVE.set(capture.previous);"],
 ["scope","endMove","finally{if(capture!=null){capture.suppliedFloors=null;capture.firstOffsets=null;}}"],
 ["scope","endMove","session.id!=capture.session"],
 ["scope","endMove",'"context_current_at_return",active!=null&&active.id==capture.context'],
 ["retention","beginClamp","if(index>CLAMP_CALL_LIMIT){capture.clampDetailsOmitted++;return new Clamp(capture,index,null);}"],
 ["retention","beginClamp","capture.floorSnapshots.size()<CLAMP_FLOOR_SNAPSHOT_LIMIT"],
 ["retention","beginClamp",'"floor_snapshot_omitted",floorIndex<0'],
 ["retention","beginClamp","floors==capture.suppliedFloors"],
 ["retention","beginClamp","capture.floorSnapshots.indexOf(values)"],
 ["retention","beginClamp","offsets==capture.firstOffsets"],
 ["retention","endMove","if(MOVES.size()==MOVE_CONTEXT_LIMIT)"],
 ["retention","endMove","moveContextsDropped++"],
 ["retention","endMove","if((capture.clearSites&2)!=0&&calls.firstEmptyClear.isEmpty())"],
 ["retention","addFerryMoveSnapshot","List.of(calls.first,calls.latest,calls.firstEmptyClear)"],
 ["retention","endClamp",'"offset_size_delta",a.intValue()-b.intValue()'],
 ["retention","offsetPrefixComparison",'"unsupported_or_unavailable"'],
 ["retention","offsetPrefixComparison",'"shorter_retained_prefix"'],
 ["read_only","floorOperands","Math.min(size,CLAMP_FLOOR_LIMIT)"],
 ["read_only","offsetOperands","Math.min(size,CLAMP_OFFSET_LIMIT)"],
 ["read_only","floorOperands","value instanceof ObjectBooleanImmutablePair<?> pair"],
 ["read_only","floorOperands","left instanceof AABB box"],
 ["read_only","offsetOperands","value instanceof Vec3 offset"],
 ["read_only","floorOperands","List.copyOf(rows)"],
 ["read_only","offsetOperands","List.copyOf(rows)"],
 ["payload","scalar",'Double.isFinite(value)?Double.toString(value):"nonfinite"']
];
for(const [g,n,t]of required)ok(g,n+" literal "+t.slice(0,30),method(n).includes(t));
ok("scope","actual clear not re-evaluated",!method("moveClear").includes(".isEmpty(")&&!method("moveClear").includes("offset"));
ok("scope","legacy context methods exact",["select","client","server"].every(n=>B[0].find(x=>x.name===n).text===method(n)));
ok("scope","legacy actors and new value map cleanup",method("finishAndSnapshot").includes("context.session.clientActor=null;context.session.serverActor=null;")&&method("finishAndSnapshot").includes("MOVES.clear();"));
const added=C[0].filter(x=>!B[0].some(y=>y.name===x.name)).map(x=>x.text).join("\n");
ok("read_only","no extra native or world operation",!/\.(boxContains|bestPosition|clampPosition|isSprinting|getYRot|getChunk|getEntity|teleportTo|setPos|setTarget|join|whenComplete|thenApply|addTicket|setReturnValue)\s*\(/.test(added));
ok("read_only","no reflective decoding",!added.includes("getDeclared")&&!added.includes(".invoke("));
ok("retention","exact new caps",helper.includes("MOVE_CONTEXT_LIMIT=2,CLAMP_CALL_LIMIT=4,CLAMP_FLOOR_LIMIT=16,")&&helper.includes("CLAMP_FLOOR_SNAPSHOT_LIMIT=1,CLAMP_OFFSET_LIMIT=4;"));
ok("payload","original cap preserved",helper.includes("CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024;"));
ok("payload","whole current serialization exact",B[0].find(x=>x.name==="currentSnapshot").text===method("currentSnapshot"));
ok("payload","whole terminal serialization only map cleanup",B[0].find(x=>x.name==="finishAndSnapshot").text===method("finishAndSnapshot").replace("STARTS.clear();MOVES.clear();","STARTS.clear();"));
ok("payload","tuple schemas explicit",helper.includes('"clamp_floor_row_format","index|original_boolean_tag|min_x,min_y,min_z,max_x,max_y,max_z"')&&helper.includes('"clamp_offset_row_format","index|x,y,z"'));
return{schema:1,kind:"independent_f174_clamp_source_original_call_abi_scope_proof",passed:true,checks:count,groups,base_commit:I.D.base_commit,files:I.D.files.map(f=>({path:f.path,base:f.base,result:f.result})),indexed_spans:8,unified_hunks:hunkCount,unchanged_extracted_definitions:protectedMethods.length,new_original_forwarding_handlers:2,static_clamp_sites:[740,767,794,821],identities,protectedMethods,limits:["Pure text/hash/source review; no Java, native, decoder-factory, original or ref action.","Pair installed accessor declarations and installed private clamp/resource equivalence remain outside retained evidence.","Four static injection targets do not prove all four are reached by every original move.","Counters with separate exceptional-return fields describe observed completions, not only normal returns or a complete invocation history.","Serialized prefix equality cannot prove native object identity, unretained suffix equality, or distinct nonfinite-value equality.","The whole 131072-byte runtime refusal remains authoritative; projection is a separately qualified static width assessment."]};
});
const supplement=function checkProjection(H,I,out,javaMethods){
 let extra=0;function ok(name,value){extra++;if(!value)throw Error("projection/API: "+name);}
 const P=JSON.parse(I.projection),R=JSON.parse(I.actualReport),receipt=JSON.parse(I.projectionReceipt),api=JSON.parse(I.apiBinding);
 ok("actual full original report identity",H.blob(I.actualReport)==="59e4085e331b98b06654fafa7490084fcaccd381");
 ok("whole projection identity",H.blob(I.projection)==="682d479165de83a05df5e95e5f17f8f49c187859");
 ok("projection receipt identity",H.blob(I.projectionReceipt)==="772624d05dba4c136f8b4e252ccf6c5dadc76c7c");
 ok("API receipt identity",H.blob(I.apiBinding)==="644d725b8d78ff542fb7b9fad47a87fe8344e174");
 ok("full typed byte count",H.utf8(I.projection).length===120291&&receipt.projection.size_bytes===120291);
 const old=R.native_rail_protocol_observation,all=P.native_rail_protocol_observation;
 for(const key of Object.keys(old))ok("complete prior field "+key,JSON.stringify(all[key])===JSON.stringify(old[key]));
 const ms=javaMethods(I.C[0]),method=n=>ms.find(x=>x.name===n).text;
 const emitted=(n,receiver)=>[...method(n).matchAll(new RegExp(receiver+'\\.put\\("([^"]+)"',"g"))].map(x=>x[1]);
 const newTop=[...new Set(emitted("addFerryMoveSnapshot","out"))];
 ok("exact additive top-level key set",JSON.stringify(Object.keys(all).filter(k=>!Object.hasOwn(old,k)).sort())===JSON.stringify(newTop.sort()));
 const newMoveKeys=[...new Set(emitted("endMove","row"))];
 const newContextKeys=[...new Set(emitted("addFerryMoveSnapshot","row"))];
 const clampKeys=[...new Set(emitted("beginClamp","row"))];
 const endClampKeys=[...new Set(emitted("endClamp","call\\.facts"))];
 ok("two retained contexts",all.local_move_observations.length===2);
 for(const [ci,c]of all.local_move_observations.entries()){
  ok("all context field union "+ci,JSON.stringify(Object.keys(c).sort())===JSON.stringify(newContextKeys.slice().sort()));
  ok("three distinct call details "+ci,c.retained_calls.length===3&&new Set(c.retained_calls.map(x=>x.move_call)).size===3);
  for(const [mi,m]of c.retained_calls.entries()){
   ok("all move field union "+ci+":"+mi,JSON.stringify(Object.keys(m).sort())===JSON.stringify(newMoveKeys.slice().sort()));
   ok("four clamp records and one sixteen-floor prefix",m.clamps.length===4&&m.floor_snapshots.length===1&&m.floor_snapshots[0].rows.length===16);
   ok("both possible clear rows represented",m.actual_clear_sites.length===2&&m.actual_clear_sites[0].actual_zero_write_site===0&&m.actual_clear_sites[1].actual_zero_write_site===1);
   ok("full ASCII thread width",typeof m.thread==="string"&&m.thread.length===160&&/^[\x20-\x7e]+$/.test(m.thread));
   for(const [ki,c]of m.clamps.entries()){
    ok("all clamp branch field union "+ci+":"+mi+":"+ki,JSON.stringify(Object.keys(c).sort())===JSON.stringify([...new Set([...clampKeys,...endClampKeys])].sort()));
    ok("four values before and after",c.offsets_before.rows.length===4&&c.offsets_after.rows.length===4);
    ok("floor omission matches index",c.floor_snapshot_omitted===(c.floor_snapshot_index<0));
   }
  }
 }
 ok("caps match source and representation",all.local_move_context_limit===2&&all.clamp_call_limit===4&&all.clamp_floor_limit===16&&all.clamp_floor_snapshot_limit===1&&all.clamp_offset_limit===4);
 ok("whole cap unchanged",receipt.original_whole_cap===131072&&receipt.margin===10781&&I.C[0].includes("OUTPUT_BYTES=128*1024"));
 ok("projection serialization stable",JSON.stringify(P,null,2)+"\n"===I.projection);
 ok("projection is qualified",receipt.scope.some(s=>s.includes("does not assert every possible"))&&receipt.serialization.includes("Pure V8"));
 ok("pair API bound honestly",api.boundaries.some(s=>s.includes("not by retained installed declarations")));
 ok("prefix scope bound honestly",api.boundaries.some(s=>s.includes("All nonfinite doubles share")));
 const pluginID=H.identity(I.plugin);
 ok("unchanged actual plugin body",pluginID.git_blob==="69947259eb21e97670531d2ce70f5a6081900d31"&&api.guard_plugin.complete_original_text===I.plugin);
 for(const token of ['"mtr".equals(mod.getModId())','"4.1.0-beta.2".equals','Boolean.getBoolean("huntersgates.ferryProtocolObservation")',"if(!enabled)return false;"])
  ok("unchanged plugin gate "+token,I.plugin.includes(token));
 out.checks+=extra;out.groups.projection_and_api=extra;
 out.projection={identity:H.identity(I.projection),receipt:H.identity(I.projectionReceipt),actual_old_report:H.identity(I.actualReport),old_field_count:Object.keys(old).length,new_top_level_field_count:newTop.length,retained_contexts:2,distinct_retained_calls_per_context:3,clamps_per_call:4,floor_snapshots_per_call:1,floor_rows_per_snapshot:16,offset_rows_before_and_after:4,full_byte_count:120291,original_limit:131072,static_margin:10781,scope:"Complete saved F174 protocol plus a typed-ASCII branch-field union, pure V8 serialization only; not a universal Java/Gson/Unicode/future-legacy-record bound and not a realizable or accepted native episode."};
 out.supplemental={api_binding:H.identity(I.apiBinding),unchanged_plugin:pluginID};
 return out;
};
return supplement(H,I,baseCheck(H,I,javaMethods),javaMethods);
}
