(function(){
"use strict";
const need=(v,m)=>{if(!v)throw Error("FERRY_PROTOCOL_SOURCE "+m);};
function sourceLines(s){need(s===""||s.endsWith("\n"),"source final newline");return s===""?[]:s.slice(0,-1).split("\n");}
function parsePatch(text){
 need(text.endsWith("\n"),"patch final newline");
 const lines=text.slice(0,-1).split("\n"),files=[];let i=0;
 while(i<lines.length){
  const d=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);need(d&&d[1]===d[2],"diff path");
  const f={path:d[1],hunks:[]};while(i<lines.length&&!lines[i].startsWith("@@ ")){need(!lines[i].startsWith("diff --git "),"missing hunk");i++;}
  while(i<lines.length&&!lines[i].startsWith("diff --git ")){
   const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(lines[i++]);need(h,"hunk header");
   const v={oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],records:[]};
   while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){
    const s=lines[i++];need(s.length&&" +-".includes(s[0]),"hunk record");v.records.push([s[0],s.slice(1)]);
   }
   need(v.records.filter(x=>x[0]!=="+").length===v.oldCount,"old count");
   need(v.records.filter(x=>x[0]!=="-").length===v.newCount,"new count");
   f.hunks.push(v);
  }
  files.push(f);
 }
 need(new Set(files.map(x=>x.path)).size===files.length,"duplicate path");return files;
}
function applyFile(source,file,reverse=false){
 const lines=sourceLines(source),out=[];let cursor=0;
 for(const h of file.hunks){
  const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount;
  const index=count===0?start:start-1;need(index>=cursor&&index<=lines.length,"hunk position");
  out.push(...lines.slice(cursor,index));cursor=index;
  const destStart=reverse?h.oldStart:h.newStart,destCount=reverse?h.oldCount:h.newCount;
  need(out.length===(destCount===0?destStart:destStart-1),"output hunk position");
  for(const [c,s]of h.records){
   const tag=reverse?(c==="+"?"-":c==="-"?"+":c):c;
   if(tag!="+"){need(cursor<lines.length&&lines[cursor]===s,"exact context "+file.path+":"+cursor);cursor++;}
   if(tag!=="-")out.push(s);
  }
 }
 out.push(...lines.slice(cursor));return out.length?out.join("\n")+"\n":"";
}


function method(text,signature){
 const start=text.indexOf(signature);need(start>=0&&text.indexOf(signature,start+1)<0,"unique method "+signature);
 let i=text.indexOf("{",start),level=0,state="code";
 need(i>=0,"method brace");
 for(;i<text.length;i++){
  const c=text[i],n=text[i+1];
  if(state==="line"){if(c==="\n")state="code";continue;}
  if(state==="block"){if(c==="*"&&n==="/"){state="code";i++;}continue;}
  if(state==="string"||state==="char"){if(c==="\\"){i++;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}
  if(c==="/"&&n==="/"){state="line";i++;continue;}if(c==="/"&&n==="*"){state="block";i++;continue;}
  if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}
  if(c==="{")level++;else if(c==="}"&&--level===0)return text.slice(start,i+1);
 }throw Error("unterminated method "+signature);
}
function check(G,i){
 const files=parsePatch(i.patch),rows=[];
 need(files.length===4&&files.reduce((n,f)=>n+f.hunks.length,0)===14,"four files/fourteen hunks");
 need(!i.parentTree.truncated&&i.parentTree.sha===i.manifest.parent_tree,"parent API full/root");
 const leaves=i.parentTree.tree.filter(x=>x.type!=="tree").map(x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha}));
 const t=G.treeInfo(leaves);need(t.root===i.manifest.parent_tree,"actual parent reencoding");
 const apiDirs=Object.fromEntries(i.parentTree.tree.filter(x=>x.type==="tree").map(x=>[x.path,x.sha]));apiDirs[""]=i.parentTree.sha;
 need(Object.keys(apiDirs).length===Object.keys(t.directories).length,"parent directory count");for(const [k,v]of Object.entries(apiDirs))need(t.directories[k]===v,"parent directory "+k);
 for(const f of files){
  const b=i.base[f.path],c=i.candidate[f.path],entry=i.parentTree.tree.find(x=>x.path===f.path);
  need(typeof b==="string"&&typeof c==="string"&&entry?.sha===G.identity(b).git_blob,"actual parent source "+f.path);
  need(entry.mode==="100644"&&entry.type==="blob","source mode/type");
  need(applyFile(b,f)===c&&applyFile(c,f,true)===b,"whole patch forward/reverse "+f.path);
  const d=i.derivation.files.find(x=>x.path===f.path);need(d,"derivation path");
  let v=b;for(const e of d.edits){need(v.slice(e.index,e.index+e.before.length)===e.before,"indexed forward");v=v.slice(0,e.index)+e.after+v.slice(e.index+e.before.length);}need(v===c,"indexed whole forward");
  for(const e of [...d.edits].reverse()){need(v.slice(e.index,e.index+e.after.length)===e.after,"indexed reverse");v=v.slice(0,e.index)+e.before+v.slice(e.index+e.after.length);}need(v===b,"indexed whole reverse");
  need(G.identity(b).git_blob===d.base.git_blob&&G.identity(c).git_blob===d.candidate.git_blob,"derivation hashes");
  rows.push({path:f.path,base:G.identity(b),candidate:G.identity(c),hunks:f.hunks.length,edits:d.edits.length,patch_and_indexed_forward_reverse_exact:true});
 }
 for(const u of i.manifest.unchanged_bindings){const e=i.parentTree.tree.find(x=>x.path===u.path);need(e&&e.sha===u.sha&&e.mode===u.mode&&e.type===u.type,"unchanged binding "+u.path);need(!files.some(f=>f.path===u.path),"unexpected changed binding");}
 const hb=i.base[i.paths.helper],hc=i.candidate[i.paths.helper],nb=i.base[i.paths.native],nc=i.candidate[i.paths.native],pb=i.base[i.paths.plugin],pc=i.candidate[i.paths.plugin];
 const unchanged=[
 "    public static boolean enabled(","    public static void select(","    private static Context client(","    private static Context server(",
 "    private static Map<String,Object> nativeState(","    public static Call beginNative(","    public static void endNative(","    public static void nativeWrite(",
 "    private static Packet packet(","    public static Call beginPacket(","    public static Consumer<byte[]> observeDispatch(","    private static Call beginDispatch(",
 "    public static Call beginAdmission(","    public static Call beginRejection(","    public static Admission openAdmission(","    public static void admissionOperand(","    public static void endAdmission(",
 "    public static void guide(","    private static List<Object> point(","    private static List<Map<String,Object>> guideSnapshots(","    public static Call beginDisembark(","    public static Call beginClientExit(",
 "    private static Call begin(Context","    private static Call begin(long","    public static void end(","    private static void append(","    private static String shortText(","    private static Object finite(","    private static void error(","    public static void unavailable("];
 for(const m of unchanged)need(method(hb,m)===method(hc,m),"unchanged original helper "+m);
 for(const m of ["    private static void huntersgates$send(","    private static void huntersgates$stop(","    private static void huntersgates$timerArmed("])need(method(nb,m)===method(nc,m),"unchanged original native observer "+m);
 const gates=i.derivation.files.find(x=>x.path===i.paths.helper).edits[0];
 need(gates.after.includes(gates.before.replace("boolean ENABLED=","boolean RAIL_ENABLED=")),"original rail gate unchanged");
 need(pc.slice(pc.indexOf("        var mods=FMLLoader"))===pb.slice(pb.indexOf("        var mods=FMLLoader")),"native version/target plugin suffix unchanged");
 need(pc.slice(pc.indexOf("    private static final Map"),pc.indexOf("    private boolean enabled;"))===pb.slice(pb.indexOf("    private static final Map"),pb.indexOf("    private boolean enabled;")),"same five targets");
 for(const m of ["    private static void huntersgates$start(","    private static boolean huntersgates$canMount(","    private static boolean huntersgates$boxContains("]){
  const body=method(nc,m);need((body.match(/original\.call\(/g)||[]).length===1,"one original operation "+m);
 }
 need(nc.includes("try{original.call(floors,depot,siding,vehicle,car,x,y,z,yaw);returned=true;}\n        finally{RailPassengerProtocolObservation.endStart"),"full unchanged start argument forwarding and finally");
 need(method(nc,"    private static boolean huntersgates$canMount(").includes("boolean result=original.call(vehicle);\n        RailPassengerProtocolObservation.startCanMount(vehicle,result);return result;"),"canMount result/exception fidelity");
 need(method(nc,"    private static boolean huntersgates$boxContains(").includes("boolean result=original.call(box,x,y,z);\n        RailPassengerProtocolObservation.startBoxContains(box,x,y,z,result);return result;"),"box result/exception fidelity");
 need((nc.match(/opcode=Opcodes.PUTSTATIC,ordinal=0,shift=At.Shift.AFTER\),require=1,allow=1/g)||[]).length===1,"clear ordinal0 once");
 need((nc.match(/opcode=Opcodes.PUTSTATIC,ordinal=1,shift=At.Shift.AFTER\),require=1,allow=1/g)||[]).length===1,"clear ordinal1 once");
 need(!/\briding(?:Vehicle|Siding)[A-Za-z]*\s*=/.test(nc),"no shadow state assignments");
 need(hc.includes("CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024;"),"original protocol/output caps");
 need(hc.includes("START_CONTEXT_LIMIT=3;")&&hc.includes("List.of(calls.first,calls.latest,calls.firstFloorMatch)")&&hc.includes("STARTS.size()==START_CONTEXT_LIMIT"),"bounded separate three-by-three summaries");
 need(hc.includes("!capture.firstBox.isEmpty()&&(!result||!capture.firstMatchingBox.isEmpty())"),"two retained actual box rows only");
 need(hc.includes("if(previous!=null){capture=new Start(previous);START.set(capture);}")&&hc.includes("if(capture==null){capture=new Start(null);START.set(capture);}"),"nested masking and matched-scope allocation only");
 need(hc.indexOf("Context scope=client(vehicle,false);if(scope==null||car!=scope.selectedCar)return capture;")<hc.indexOf("if(capture==null){capture=new Start(null);START.set(capture);}"),"unscoped top-level return precedes new Start");
 need(hc.includes("scope==null||car!=scope.selectedCar")&&hc.includes("session.id!=capture.session"),"actual selected car/current session boundary");
 need(hc.includes("else if(capture.previous==null)START.remove();else START.set(capture.previous);"),"nested capture cleanup");
 need(hc.includes("GUIDES.clear();STARTS.clear();"),"terminal bounded reference cleanup");
 const newMethods=i.derivation.files.find(x=>x.path===i.paths.helper).edits.find(e=>e.label==="original start return observations and distinct actual clear sites").after;
 need(!/getBlockState|getChunk\(|hasChunk\(|\.isRiding\(|\.canMountOn\(|RenderVehicleHelper\.boxContains\(|getFloor|Thread\.sleep/.test(newMethods),"no added native/world predicate evaluation");
 const start=i.bytecode.slice(i.bytecode.indexOf("org/mtr/client/VehicleRidingMovement.startRiding("),i.bytecode.indexOf("org/mtr/client/VehicleRidingMovement.stopRiding()V"));
 need(start.includes("code_sha256=23c361b71d5b36bb3bf9cdce89a6394f7b75b32759a758ffc347251cfd00a06a bytes=120"),"exact retained start method");
 need((start.match(/canMountOn:\(J\)Z/g)||[]).length===1&&(start.match(/boxContains:\(Lnet\/minecraft\/world\/phys\/AABB;DDD\)Z/g)||[]).length===1,"one static invocation site each");
 need(start.includes(" 116 goto")&&start.includes("target=14"),"original floor loop remains acknowledged");
 const moveStart=i.bytecode.indexOf("org/mtr/client/VehicleRidingMovement.movePlayer(JJIL"),moveEnd=i.bytecode.indexOf("\norg/mtr/",moveStart+1),move=i.bytecode.slice(moveStart,moveEnd<0?undefined:moveEnd);
 need(move.includes("bytes=1123")&&(move.match(/putstatic[^\n]*ridingVehicleId:J/g)||[]).length===2,"two exact native zero-write sites");
 need(move.includes(" 240 putstatic")&&move.includes(" 845 putstatic"),"exact clear instruction offsets");
 return {schema:1,kind:"ferry_actual_call_source_static_proof",status:"passed",parent:i.manifest.parent,parent_tree:t.root,parent_leaves:leaves.length,parent_directories:Object.keys(t.directories).length,rows,unchanged_original_helper_methods:unchanged.length,unchanged_original_native_observer_methods:3,whole_controller_reversal_exact:true,unchanged_binding_count:i.manifest.unchanged_bindings.length,pinned_start_static_sites:{canMountOn:1,boxContains:1,box_runtime_count:"zero or multiple; original iterator continues after a match"},pinned_move_clear_sites:[240,845],native_original_calls_args_results_exceptions_static_check:true,separate_ferry_retention_and_legacy_rail_gate_static_check:true,scope:"Source/byte-preservation and retained pinned-bytecode checks only. No Java compilation, Mixin application, concurrency/runtime/behavior model, native gameplay, original retrieval or ref action."};
}
return {check};
})
