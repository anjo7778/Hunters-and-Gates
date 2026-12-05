// Independent pure V8 source/hash review; no Java/native/model or decoder execution.
(function(H,I){
function javaMethods(text){
 const results=[];const re=/^[ \t]*(?:(?:public|private|protected|static|final|synchronized|abstract|default)\s+)*(?:[A-Za-z_$][\w$]*(?:\s*<[^;{}\n]+>)?(?:\[\])?\s+)?([A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*(?:throws\s+[^{}]+)?\{/gm;
 let m;while((m=re.exec(text))){const name=m[1];if(/\brecord\s/.test(m[0]))continue;if(["if","for","while","switch","catch","try","new","synchronized"].includes(name))continue;const open=re.lastIndex-1;let depth=1,quote=null,block=false,line=false,escape=false,i=open+1;
 for(;i<text.length&&depth;i++){const c=text[i],n=text[i+1];if(line){if(c==="\n")line=false;continue;}if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}if(quote){if(escape){escape=false;continue;}if(c==="\\"){escape=true;continue;}if(c===quote)quote=null;continue;}if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}if(c==='"'||c==="'"){quote=c;continue;}if(c==="{")depth++;if(c==="}")depth--;}
 if(depth)throw Error("unclosed "+name);results.push({name,start:m.index,end:i,text:text.slice(m.index,i)});
 }
 return results;
}
return (function checkFerryClampLifecycle(H,I,javaMethods){
"use strict";
let assertions=0;const groups={},protectedDefinitions=[],identities=[];
function ck(group,label,ok){assertions++;groups[group]=(groups[group]||0)+1;if(!ok)throw Error(group+": "+label);}
function eq(a,b){return JSON.stringify(a)===JSON.stringify(b);}
function count(s,n){return s.split(n).length-1;}
function id(label,raw,expected){const got=H.identity(raw);ck("identity",label,got.git_blob===expected.git_blob&&got.size_bytes===expected.size_bytes&&got.sha256===expected.sha256);identities.push({label,...got});return got;}
const D=JSON.parse(I.derivation),M=JSON.parse(I.manifest),MAP=JSON.parse(I.map);
const fixed={
 derivation:"52e544cb7f971438b3c9b3fd4acd4a03cd598114",
 manifest:"3b53b0d358f0a14675678f4722cedcd93794edce",
 map:"aef84574f3cba59efebbf64a0b92155fd7488dbe",
 patch:"73f6f9be89bd37d67a91d7ca24ebeb5cc6b1f336",
 projection:"682d479165de83a05df5e95e5f17f8f49c187859",
 actualReport:"59e4085e331b98b06654fafa7490084fcaccd381",
 projectionReceipt:"772624d05dba4c136f8b4e252ccf6c5dadc76c7c"
};
for(const [key,sha] of Object.entries(fixed)){const got=H.identity(I[key]);ck("identity",key+" immutable Git binding",got.git_blob===sha);identities.push({label:key,...got});}
ck("scope","exact F174 parent",D.base_commit==="f17427ed6250b529999c92a4d1f3759df0da42cc"&&M.base_commit===D.base_commit&&MAP.base_commit===D.base_commit);
ck("scope","exact parent tree",M.base_tree==="98981e0c4dbefb08c1ad7bbca6f33783a4abe552"&&MAP.base_tree===M.base_tree);
ck("scope","only two files",D.files.length===2&&M.source_files.length===2&&MAP.elements.length===2&&I.actualBaseEntries.length===2);
ck("scope","eight sequential spans",D.files.reduce((n,f)=>n+f.edits.length,0)===8);
for(let i=0;i<D.files.length;i++){
 const f=D.files[i],mf=M.source_files[i],row=MAP.elements[i],B=I.base[i],C=I.current[i];
 ck("scope","client-test path "+i,f.path.startsWith("addon/src/clientTest/"));
 ck("scope","manifest path "+i,mf.path===f.path&&eq(mf.base,f.base)&&eq(mf.result,f.result));
 ck("scope","map path "+i,row.path===f.path&&row.mode==="100644"&&row.type==="blob"&&row.sha===f.result.git_blob&&row.base_sha===f.base.git_blob&&row.size_bytes===f.result.size_bytes&&row.sha256===f.result.sha256);
 id("baseline "+i,B,f.base);id("candidate "+i,C,f.result);
 const actual=I.actualBaseEntries.find(x=>x.row.path===f.path);
 ck("actual_base","exact narrow parent API leaf "+i,actual&&actual.row.type==="file"&&actual.row.sha===f.base.git_blob&&actual.row.size===f.base.size_bytes);
 let s=B;
 for(let j=0;j<f.edits.length;j++){const e=f.edits[j];ck("indexed","ordered edit number "+i+"/"+j,e.index===j);ck("indexed","exact forward source "+i+"/"+j,s.slice(e.at_character,e.at_character+e.before.length)===e.before);s=s.slice(0,e.at_character)+e.after+s.slice(e.at_character+e.before.length);}
 ck("indexed","full forward "+i,s===C);
 for(let j=f.edits.length-1;j>=0;j--){const e=f.edits[j];ck("indexed","exact reverse source "+i+"/"+j,s.slice(e.at_character,e.at_character+e.after.length)===e.after);s=s.slice(0,e.at_character)+e.before+s.slice(e.at_character+e.after.length);}
 ck("indexed","full reverse "+i,s===B);
}
const parts=I.patch.split(/(?=^diff --git )/m).filter(Boolean);let hunkCount=0;
ck("unified","two whole sections",parts.length===2);
for(let fi=0;fi<parts.length;fi++){
 const f=D.files[fi],ls=parts[fi].split("\n"),hunks=[];
 ck("unified","exact filename "+fi,ls[0]==="diff --git a/"+f.path+" b/"+f.path&&ls[1]==="--- a/"+f.path&&ls[2]==="+++ b/"+f.path);
 for(let j=3;j<ls.length;j++){
  if(j===ls.length-1&&ls[j]==="")break;
  const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(ls[j]);
  ck("unified","hunk header "+fi+"/"+j,!!m);
  const h={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],body:[]};
  for(j++;j<ls.length&&!ls[j].startsWith("@@");j++){if(j===ls.length-1&&ls[j]==="")break;ck("unified","legal hunk line "+fi+"/"+j,/^[ +\-]/.test(ls[j]));h.body.push(ls[j]);}j--;hunks.push(h);
 }
 hunkCount+=hunks.length;
 for(const reverse of [false,true]){
  const B=reverse?I.current[fi]:I.base[fi],C=reverse?I.base[fi]:I.current[fi],lines=B.split("\n"),out=[];ck("unified","terminal LF "+fi,lines.pop()==="");let cursor=0;
  for(const h of hunks){
   const start=reverse?h.newStart:h.oldStart,at=start===0?0:start-1;ck("unified","ordered hunk "+fi,at>=cursor&&at<=lines.length);out.push(...lines.slice(cursor,at));cursor=at;let consumed=0,produced=0;
   for(const line of h.body){let op=line[0];if(reverse&&op!==" ")op=op==="+"?"-":"+";const text=line.slice(1);if(op!=="+"){ck("unified","source line equality "+fi,lines[cursor]===text);cursor++;consumed++;}if(op!=="-"){out.push(text);produced++;}}
   ck("unified","exact hunk counts "+fi,consumed===(reverse?h.newCount:h.oldCount)&&produced===(reverse?h.oldCount:h.newCount));
  }
  out.push(...lines.slice(cursor));ck("unified","complete "+fi+"/"+reverse,out.join("\n")+"\n"===C);
 }
}
ck("unified","six exact hunks",hunkCount===6);
const HB=javaMethods(I.base[0]),HC=javaMethods(I.current[0]),MB=javaMethods(I.base[1]),MC=javaMethods(I.current[1]);
function method(ds,n){const matches=ds.filter(d=>d.name===n);ck("declarations","unique "+n,matches.length===1);return matches[0].text;}
const changed=new Set(["addFerryStartSnapshot","nativeClear","finishAndSnapshot"]);
for(const [label,B,C] of [["helper",HB,HC],["mixin",MB,MC]]){
 const used={};
 for(const b of B){const nth=used[b.name]||0;used[b.name]=nth+1;const c=C.filter(x=>x.name===b.name)[nth];ck("protected","old declaration retained "+label+"."+b.name+"."+nth,!!c);if(label==="helper"&&changed.has(b.name))continue;ck("protected","whole exact "+label+"."+b.name+"."+nth,b.text===c.text);protectedDefinitions.push({owner:label,name:b.name,occurrence:nth,identity:H.identity(b.text)});}
}
const bridges=[
 ["addFerryStartSnapshot","        addFerryMoveSnapshot(out);\n",""],
 ["nativeClear","        moveClear(site,originalVehicle);\n",""],
 ["finishAndSnapshot","STARTS.clear();MOVES.clear();","STARTS.clear();"]
];
for(const [name,from,to] of bridges){const c=method(HC,name),b=method(HB,name);ck("bridges","unique "+name,count(c,from)===1);ck("bridges","exact complete reversal "+name,c.replace(from,to)===b);}
ck("protected","fifty unchanged extracted original definitions",protectedDefinitions.length===50);
const newNames=HC.filter(d=>!HB.some(b=>b.name===d.name)).map(d=>d.name);
ck("scope","exact added helper declarations",eq(newNames,["Move","Clamp","Moves","beginMove","identity","runtimeType","scalar","floorOperands","offsetOperands","beginClamp","endClamp","offsetPrefixComparison","moveClear","endMove","addFerryMoveSnapshot"]));
const begin=method(HC,"beginMove"),end=method(HC,"endMove"),bc=method(HC,"beginClamp"),ec=method(HC,"endClamp"),clear=method(HC,"moveClear"),snapshot=method(HC,"addFerryMoveSnapshot"),floor=method(HC,"floorOperands"),offset=method(HC,"offsetOperands");
const snippets=[
 [begin,"if(!FERRY_ENABLED||closed)return null;","FERRY opt-in and closure"],
 [begin,"if(previous!=null){capture=new Move(previous);MOVE.set(capture);}","nested empty mask before eligibility"],
 [begin,"if(vehicle==0||beforeVehicle!=vehicle||beforeCar!=car)return capture;","actual already-attached vehicle and car"],
 [begin,"Context scope=client(vehicle,false);if(scope==null||car!=scope.selectedCar)return capture;","existing actor lookup plus selected car"],
 [begin,"if(closed||scope!=active||session==null||scope.session!=session)return capture;","current active session only"],
 [begin,"if(capture==null){capture=new Move(null);MOVE.set(capture);}","top-level allocation after scope"],
 [begin,"capture.suppliedFloors=floors;","actual supplied floor reference"],
 [begin,"System.nanoTime()","passive observation time"],
 [begin,"catch(Throwable ignored){error();return capture;}","contained entry error"],
 [end,"if(MOVE.get()!=capture){error();MOVE.remove();}","mismatched nesting explicit"],
 [end,"else if(capture.previous==null)MOVE.remove();else MOVE.set(capture.previous);","original nested scope restored"],
 [end,"if(capture==null||capture.context==0||closed||capture.arguments.isEmpty()||capture.before.isEmpty())return;","closed/incomplete entry omitted"],
 [end,"if(closed||session==null||session.id!=capture.session)return;","same session at return"],
 [end,'row.put("context_current_at_return",active!=null&&active.id==capture.context);',"former-current return explicit"],
 [end,"if(MOVES.size()==MOVE_CONTEXT_LIMIT){MOVES.remove(MOVES.keySet().iterator().next());moveContextsDropped++;}","bounded retained contexts"],
 [end,"moveReturnsObserved++;calls.returns++;if(!returned)calls.exceptions++;","normal and abrupt completion counters"],
 [end,"if((capture.clearSites&2)!=0&&calls.firstEmptyClear.isEmpty())calls.firstEmptyClear=snapshot;","actual empty-write selection only"],
 [end,"finally{if(capture!=null){capture.suppliedFloors=null;capture.firstOffsets=null;}}","all finally paths release supplied lists"],
 [bc,"if(index>CLAMP_CALL_LIMIT){capture.clampDetailsOmitted++;return new Clamp(capture,index,null);}","explicit excess clamp details"],
 [bc,"capture.floorSnapshots.indexOf(values)","serialized prefix equality only"],
 [bc,"capture.floorSnapshots.size()<CLAMP_FLOOR_SNAPSHOT_LIMIT","one retained floor snapshot"],
 [bc,'row.put("floor_snapshot_omitted",floorIndex<0);',"later distinct prefix explicit omission"],
 [bc,"capture.firstOffsets=offsets;","transient exact first offsets reference"],
 [ec,"capture.clampReturns++;if(!returned)capture.clampThrows++;","completion counts include abrupt"],
 [ec,'call.facts.put("returned_normally",returned)',"actual completion mode"],
 [ec,'call.facts.put("offset_size_delta",a.intValue()-b.intValue());',"actual size difference only"],
 [clear,"capture.originalVehicle!=originalVehicle","clear requires same original native vehicle"],
 [clear,"if(capture.clears.size()<2)","two actual zero-write rows"],
 [snapshot,"List.of(calls.first,calls.latest,calls.firstEmptyClear)","first/latest/first-empty retained"],
 [snapshot,'retained.put(((Number)row.get("move_call")).longValue(),row)',"dedup by observed call id"],
 [snapshot,'row.put("intermediate_call_details_omitted",calls.returns-retained.size())',"explicit intermediate omissions"],
 [floor,"Math.min(size,CLAMP_FLOOR_LIMIT)","bounded floor read"],
 [floor,'return Map.of("list_size",size,"omitted_count",size-retained,"rows",List.copyOf(rows));',"floor omission count"],
 [offset,"Math.min(size,CLAMP_OFFSET_LIMIT)","bounded offset read"],
 [offset,'"unsupported_count",unsupported',"unrecognized values explicit"]
];
for(const [s,n,label] of snippets)ck("lifecycle",label,s.includes(n));
ck("lifecycle","nested blocker precedes native field eligibility",begin.indexOf("if(previous!=null)")<begin.indexOf("if(vehicle==0"));
ck("lifecycle","top-level context check precedes nonnested capture",begin.indexOf("scope!=active")<begin.indexOf("capture=new Move(null)"));
ck("lifecycle","restore before retaining row",end.indexOf("MOVE.set(capture.previous)")<end.indexOf("Map<String,Object> row="));
ck("lifecycle","terminal actor cleanup before retained map clear",method(HC,"finishAndSnapshot").indexOf("context.session.clientActor=null")<method(HC,"finishAndSnapshot").indexOf("MOVES.clear()"));
ck("scope","original actor lookup unchanged",method(HB,"client")===method(HC,"client"));
ck("scope","no introduced claimed main-thread gate",!begin.includes("isSameThread")&&begin.includes("Thread.currentThread().getName()"));
ck("scope","scalar nonfinite marker preserves explicit limitation",method(HC,"scalar").includes('Double.isFinite(value)?Double.toString(value):"nonfinite"'));
ck("scope","unclassified type names bounded",method(HC,"runtimeType").includes("shortText(value.getClass().getName())"));
for(const [name,call,endcall] of [
 ["huntersgates$move","original.call(elapsed,vehicle,car,floors,front,back,connection,pose)","finally{RailPassengerProtocolObservation.endMove"],
 ["huntersgates$clamp","original.call(floors,x,z,offsets)","finally{RailPassengerProtocolObservation.endClamp"]
]){
 const s=method(MC,name);ck("forwarding","one exact original "+name,count(s,"original.call(")===1&&s.includes(call));ck("forwarding","original normal marker and finally "+name,s.includes("boolean returned=false;")&&s.includes(";returned=true;}")&&s.includes(endcall));ck("forwarding","no original exception catch "+name,!s.includes("catch(")&&!s.includes("catch ("));
}
ck("forwarding","aggregate four clamp sites",I.current[1].includes("require=4,allow=4"));
ck("bounds","original full output cap",I.current[0].includes("OUTPUT_BYTES=128*1024"));
for(const x of ["MOVE_CONTEXT_LIMIT=2,CLAMP_CALL_LIMIT=4,CLAMP_FLOOR_LIMIT=16","CLAMP_FLOOR_SNAPSHOT_LIMIT=1,CLAMP_OFFSET_LIMIT=4"])ck("bounds",x,I.current[0].includes(x));
ck("bounds","current whole serializer exact",method(HB,"currentSnapshot")===method(HC,"currentSnapshot"));
ck("bounds","both exact full record length guards",count(I.current[0],"if(encoded.length>OUTPUT_BYTES)")===2&&count(I.base[0],"if(encoded.length>OUTPUT_BYTES)")===2);
const report=JSON.parse(I.actualReport),projection=JSON.parse(I.projection),old=report.native_rail_protocol_observation,p=projection.native_rail_protocol_observation;
ck("projection","one whole wrapper",eq(Object.keys(projection),["native_rail_protocol_observation"]));
ck("projection","saved actual old protocol field count",Object.keys(old).length===37);
for(const k of Object.keys(old))ck("projection","complete original value "+k,eq(old[k],p[k]));
const added=Object.keys(p).filter(k=>!(k in old));ck("projection","thirteen added fields",added.length===13);
const fieldNames=Array.from(snapshot.matchAll(/out\.put\("([^"]+)"/g),m=>m[1]);
ck("projection","projection new field keys equal source",eq([...added].sort(),[...fieldNames].sort()));
const ctxs=p.local_move_observations;ck("projection","two retained contexts",ctxs.length===2);
let moves=0,clamps=0,floors=0,vectors=0;
for(const c of ctxs){
 ck("projection","three distinct retained calls",c.retained_calls.length===3&&new Set(c.retained_calls.map(m=>m.move_call)).size===3);
 for(const m of c.retained_calls){
  moves++;ck("projection","full bounded thread label",m.thread.length===160&&/^[\x20-\x7e]+$/.test(m.thread));
  ck("projection","one floor snapshot",m.floor_snapshots.length===1);
  ck("projection","four clamp rows",m.clamps.length===4);
  ck("projection","two actual clear row fields",m.actual_clear_sites.length===2);
  for(const f of m.floor_snapshots){ck("projection","sixteen typed floors",f.rows.length===16);floors+=f.rows.length;for(const row of f.rows)ck("projection","six coordinates and boolean in typed tuple",/^\d+\|(true|false)\|[^|]+$/.test(row)&&row.split("|")[2].split(",").length===6);}
  for(const cl of m.clamps){clamps++;for(const side of ["offsets_before","offsets_after"]){ck("projection","four offsets "+side,cl[side].rows.length===4);vectors+=cl[side].rows.length;for(const row of cl[side].rows)ck("projection","three coordinate typed offset",/^\d+\|[^|]+$/.test(row)&&row.split("|")[1].split(",").length===3);}ck("projection","explicit branch union fields",["native_y_before","different_floor_list_identity","different_offset_list_identity","offset_size_delta","retained_before_prefix_values_equal","returned_normally"].every(k=>k in cl));}
 }
}
const pi=H.identity(I.projection),pr=JSON.parse(I.projectionReceipt);
ck("projection","complete static projection exact size",pi.size_bytes===120291&&pi.size_bytes<131072&&131072-pi.size_bytes===10781);
ck("projection","original actual report binding",pr.source_actual_report.git_blob===H.blob(I.actualReport));
ck("projection","receipt identity and scope",pr.projection.git_blob===pi.git_blob&&pr.original_whole_cap===131072&&pr.margin===10781&&pr.serialization.includes("not executed"));
return {
 schema:1,kind:"independent_f174_clamp_lifecycle_preservation_static_proof",status:"clear",
 assertions,groups,base_commit:M.base_commit,base_tree:M.base_tree,source_map:H.blob(I.map),manifest:H.blob(I.manifest),
 indexed_spans:8,unified_hunks:hunkCount,protected_extracted_original_definitions:protectedDefinitions,
 exact_original_method_bridges:bridges.map(([name])=>name),identities,
 actual_parent_leaf_rows:I.actualBaseEntries,
 projection:{whole_bytes:pi.size_bytes,unchanged_cap:131072,margin:10781,old_fields_preserved:37,new_fields:13,contexts:2,moves,clamps,floor_rows:floors,offset_rows:vectors},
 limits:[
 "Source-only review; Java compilation, installed Mixin application and actual execution remain pending.",
 "Fresh narrow parent directory metadata binds the two original leaves; this is not a complete tree peer.",
 "Retained contexts are bounded; ordinary in-flight call stack depth is not given a new artificial bound.",
 "Observed completions include separately labeled normal/abrupt returns; no claim all invocations or post-close returns are captured.",
 "Floor and offset comparisons concern retained serialized prefixes; nonfinite values share one explicit marker and omitted suffixes remain unknown.",
 "Static typed-ASCII field union includes every field of the actual prior protocol value but is not a universal Gson/Unicode or future-old-record bound; the unchanged whole-record refusal remains authoritative.",
 "Native installed/API semantics are covered by complementary peer 6a31b95515c4b15efd764bece4aa93255f595a3e; supporting upstream pair/clamp bodies are not promoted to installed equivalence.",
 "No original endpoint, reader factory, synthetic accepted log, JVM/native execution, source edit or ref action."
 ]};
})(H,I,javaMethods);
})
