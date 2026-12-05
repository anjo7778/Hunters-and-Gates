function verifyWindowsLocalCollection(H,B) {
"use strict";
let checks=0;
const ok=(v,m)=>{checks++;if(!v)throw new Error(m);};
const eq=(a,b,m)=>ok(a===b,m);
const identities={};
function text(sha){const t=B[sha];ok(typeof t==="string","missing "+sha);const id=H.identity(t);eq(id.git_blob,sha,"Git identity "+sha);identities[sha]=id;return t;}
function sameId(got,want,label){for(const k of ["size_bytes","sha256","git_blob"])eq(got[k],want[k],label+" "+k);}
const base=text("c678f5e3497408cb8939f076c4404ebe3dd35dad");
const next=text("88ff676aa52f446477830241311d58f84be0fd82");
const mb=text("2a3fce0b26951a6bbd0072a1179729a4e8ecfd7d");
const mn=text("6a4ac376ddc2f78cd6c999688727f267dbdba56c");
const manifest=JSON.parse(text("70fa29f5e62f4a55d1db91d2d97df51357d8050d"));
const map=JSON.parse(text("c5b91091ea6c3c24f320facf2b5ccc0e66c66b14"));
const derivation=JSON.parse(text("3268c0505be42c1080b590186d12a3af500d6793"));
const patch=text("6108e0abfc351ced05a7ce8d28ac312660478413");
const before={
"addon/src/main/java/com/huntersandgates/society/commerce/NpcAegisEscrow.java":base,
"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreEscrowObservationMixin.java":mb
};
const after={
"addon/src/main/java/com/huntersandgates/society/commerce/NpcAegisEscrow.java":next,
"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreEscrowObservationMixin.java":mn
};
eq(map.length,2,"only two source replacements");
eq(derivation.files.length,2,"two indexed files");
eq(manifest.base_commit,"379136595719dfe7a8f5618135f852f9fe4f321e","source parent");
eq(manifest.base_tree,"61d805185feddaf55d2967045067ee837c5722a0","source tree");
sameId(H.identity(JSON.stringify(map,null,2)+"\n"),manifest.source_map,"source map declared");
const fileProof=[];let spans=0;
function indexed(a,z,edits,label) {
 let v=a;
 for(const e of edits){eq(v.slice(e.index,e.index+e.before.length),e.before,label+" indexed old");v=v.slice(0,e.index)+e.after+v.slice(e.index+e.before.length);}
 eq(v,z,label+" full indexed forward");
 for(const e of [...edits].reverse()){eq(v.slice(e.index,e.index+e.after.length),e.after,label+" indexed new");v=v.slice(0,e.index)+e.before+v.slice(e.index+e.after.length);}
 eq(v,a,label+" full indexed reverse");
}
for(const f of derivation.files){
 ok(Object.hasOwn(before,f.path),"allowed source path");
 sameId(H.identity(before[f.path]),f.before,"before "+f.path);
 sameId(H.identity(after[f.path]),f.after,"after "+f.path);
 const row=map.filter(x=>x.path===f.path);eq(row.length,1,"unique source map row");
 eq(row[0].mode,"100644","source mode");eq(row[0].type,"blob","source type");eq(row[0].sha,f.after.git_blob,"map identity");
 const mf=manifest.files.find(x=>x.path===f.path);ok(!!mf,"manifest path");sameId(mf.before,f.before,"manifest old");sameId(mf.after,f.after,"manifest new");
 indexed(before[f.path],after[f.path],f.edits,f.path);spans+=f.edits.length;
 fileProof.push({path:f.path,before:f.before,after:f.after,indexed_spans:f.edits.length,forward_exact:true,reverse_exact:true});
}
eq(spans,5,"five source spans");
function parsePatch(p){
 const lines=p.split("\n"),files=[];let i=0;
 while(i<lines.length){
  if(lines[i]===""&&i===lines.length-1){i++;break;}
  const d=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);ok(!!d,"diff header");eq(d[1],d[2],"same file patch");
  eq(lines[i++],"--- a/"+d[1],"old patch header");eq(lines[i++],"+++ b/"+d[1],"new patch header");
  const hunks=[];
  while(i<lines.length&&lines[i].startsWith("@@ ")){
   const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@.*$/.exec(lines[i++]);ok(!!h,"hunk header");
   const body=[];while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")&&!(i===lines.length-1&&lines[i]==="")){ok(/^[ +\-]/.test(lines[i]),"hunk line");body.push(lines[i++]);}
   const old=body.filter(x=>x[0]!=="+").map(x=>x.slice(1)),neo=body.filter(x=>x[0]!=="-").map(x=>x.slice(1));
   eq(old.length,h[2]===undefined?1:Number(h[2]),"old hunk count");eq(neo.length,h[4]===undefined?1:Number(h[4]),"new hunk count");
   hunks.push({oldStart:Number(h[1]),newStart:Number(h[3]),old,neo});
  }
  ok(hunks.length>0,"nonempty hunks");files.push({path:d[1],hunks});
 }
 return files;
}
const patches=parsePatch(patch);eq(patches.length,2,"two unified files");
let hunkCount=0;
for(const f of patches){
 ok(Object.hasOwn(before,f.path),"unified allowed path");
 for(const reverse of [false,true]){
  let lines=(reverse?after[f.path]:before[f.path]).split("\n"),delta=0;
  for(const h of f.hunks){
   const a=reverse?h.neo:h.old,z=reverse?h.old:h.neo,start=(reverse?h.newStart:h.oldStart)-1+delta;
   eq(lines.slice(start,start+a.length).join("\n"),a.join("\n"),"strict hunk context "+f.path);
   lines.splice(start,a.length,...z);delta+=z.length-a.length;
  }
  eq(lines.join("\n"),reverse?before[f.path]:after[f.path],"whole unified "+(reverse?"reverse":"forward")+" "+f.path);
 }
 hunkCount+=f.hunks.length;
}
eq(hunkCount,3,"three unified hunks");
function masked(s){
 let o="",state="code";
 for(let i=0;i<s.length;i++){
  const c=s[i],n=s[i+1];
  if(state==="code"){
   if(c==="/"&&n==="/"){o+="  ";i++;state="line";}
   else if(c==="/"&&n==="*"){o+="  ";i++;state="block";}
   else if(c==='"'||c==="'"){o+=" ";state=c;}
   else o+=c;
  }else if(state==="line"){if(c==="\n"){o+="\n";state="code";}else o+=" ";}
  else if(state==="block"){if(c==="*"&&n==="/"){o+="  ";i++;state="code";}else o+=c==="\n"?"\n":" ";}
  else{if(c==="\\"){o+="  ";i++;}else if(c===state){o+=" ";state="code";}else o+=c==="\n"?"\n":" ";}
 }
 eq(o.length,s.length,"lexical mask length");return o;
}
function methods(s){
 const m=masked(s),re=/^    (?:(?:public|private|protected)\s+)?static\s+[^=\n;]+?\b([\w$]+)\s*\(/gm,out={};let hit;
 while((hit=re.exec(m))){
  let a=m.indexOf("{",re.lastIndex),depth=0,e=a;
  ok(a>=0,"method open");
  for(;e<m.length;e++){if(m[e]==="{")depth++;if(m[e]==="}"&&--depth===0)break;}
  ok(e<m.length,"method close");ok(!Object.hasOwn(out,hit[1]),"unique method "+hit[1]);
  out[hit[1]]={start:hit.index,end:e+1,text:s.slice(hit.index,e+1)};
  re.lastIndex=e+1;
 }
 return out;
}
const a=methods(base),z=methods(next),ma=methods(mb),mz=methods(mn);
eq(Object.keys(a).join("|"),Object.keys(z).join("|"),"production method inventory");
eq(Object.keys(ma).join("|"),Object.keys(mz).join("|"),"observer handler inventory");
const protectedMethods=[];
for(const n of Object.keys(a))if(n!=="tick"&&n!=="collectCore"){eq(a[n].text,z[n].text,"protected production method "+n);protectedMethods.push({method:n,...H.identity(z[n].text)});}
eq(protectedMethods.length,14,"14 untouched production methods");
const protectedHandlers=[];
for(const n of Object.keys(ma)){eq(ma[n].text,mz[n].text,"handler original bytes "+n);eq((mz[n].text.match(/original\.call\(/g)||[]).length,1,"one original forwarding expression "+n);protectedHandlers.push({method:n,...H.identity(mz[n].text)});}
eq(protectedHandlers.length,16,"16 unchanged handlers");
function hide(s,mm){for(const n of ["tick","collectCore"].sort((x,y)=>mm[y].start-mm[x].start)){const q=mm[n];s=s.slice(0,q.start)+"<"+n+">"+s.slice(q.end);}return s;}
eq(hide(base,a),hide(next,z),"all production bytes outside changed methods");
const oldSelect="if(drops.size()!=1||hunter.getTarget()!=null&&hunter.getTarget().isAlive())return;";
const newSelect="if(drops.size()!=1)return;";
const oldNav="if(hunter.distanceToSqr(drop)>4){\n                if(hunter.hasLineOfSight(drop))hunter.getNavigation().moveTo(drop,.9);";
const newNav="if(hunter.distanceToSqr(drop)>4){\n                if(hunter.getTarget()!=null&&hunter.getTarget().isAlive())return;\n                if(hunter.hasLineOfSight(drop))hunter.getNavigation().moveTo(drop,.9);";
eq(a.tick.text.split(oldSelect).length,2,"unique original drop gate");
eq(a.tick.text.split(oldNav).length,2,"unique original navigation branch");
eq(a.tick.text.replace(oldSelect,newSelect).replace(oldNav,newNav),z.tick.text,"independently constrained whole tick delta");
const oldCollect="||drop.hasPickUpDelay()||hunter.distanceToSqr(drop)>4||!hunter.hasLineOfSight(drop)\n                ||hunter.getTarget()!=null&&hunter.getTarget().isAlive())return false;";
const newCollect="||drop.hasPickUpDelay()||hunter.distanceToSqr(drop)>4||!hunter.hasLineOfSight(drop))return false;";
eq(a.collectCore.text.split(oldCollect).length,2,"unique original collection gate");
eq(a.collectCore.text.replace(oldCollect,newCollect),z.collectCore.text,"independently constrained whole collect delta");
const txStart="        var ownerId=NativeAegisDiscovery.npcCoreOwner(hunter,drop);";
eq(a.collectCore.text.slice(a.collectCore.text.indexOf(txStart)),z.collectCore.text.slice(z.collectCore.text.indexOf(txStart)),"entire authority and item-to-lot transaction exact");
const later="        // Native temporary raid bodies";
eq(a.tick.text.slice(a.tick.text.indexOf(later)),z.tick.text.slice(z.tick.text.indexOf(later)),"later canonical idle procurement exact");
const count=(s,needle)=>s.split(needle).length-1;
const counts={};
for(const n of ["tick","collectCore"]){
 counts[n]={};
 for(const needle of ["hunter.getTarget()","hunter.getTarget().isAlive()","hunter.distanceToSqr(drop)","hunter.hasLineOfSight(drop)","drop.hasPickUpDelay()","NativeAegisDiscovery.npcCoreOwner(hunter,drop)"]){
  counts[n][needle]=count(z[n].text,needle);
 }
}
eq(counts.tick["hunter.getTarget()"],2,"tick getTarget source sites");
eq(counts.tick["hunter.getTarget().isAlive()"],1,"tick isAlive source sites");
eq(counts.collectCore["hunter.getTarget()"],0,"no collect getTarget source site");
eq(counts.collectCore["hunter.getTarget().isAlive()"],0,"no collect isAlive source site");
for(const needle of ["hunter.distanceToSqr(drop)","hunter.hasLineOfSight(drop)","drop.hasPickUpDelay()","NativeAegisDiscovery.npcCoreOwner(hunter,drop)"])
 eq(count(a.tick.text+a.collectCore.text,needle),count(z.tick.text+z.collectCore.text,needle),"unchanged original sites "+needle);
for(const annotation of [
'@WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;getTarget()Lnet/minecraft/world/entity/LivingEntity;"),require=2)',
'@WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"),require=1)'
])eq(count(mn,annotation),1,"exact narrow target annotation");
const discovery=text("0229838cde9385553927c0c0aaf21b98d04b918c"),helper=text("8d8ade910ad0403b3910a8525416ce17e0cb0078"),contract=text("06a8ee1122f4a5d49fdee4687b5714e27f70edfe");
ok(discovery.includes("hunter.tickCount%20==0"),"original cadence remains in unchanged production input");
ok(helper.includes('if(key.equals("returned")&&call.phase.equals("collect"))'),"normal-return counter semantics");
ok(helper.includes("absent keys were not observed"),"missing target fields remain unknown");
ok(contract.includes("Only that helper can collect it locally after the normal pickup delay"),"local pickup policy literal");
ok(contract.includes("Procurement and restoration wait"),"separate later work policy");
const wb=text("50e5afa94e7a3f92d0e29a7b8bf2d4d391740df8"),wn=text("7028bcf94a9869d4038f13aae814b3bf8a55917a");
const wd=JSON.parse(text("21ac940bbd34447b394e83bc220ecdc23f78b1c2"));
const wc=JSON.parse(text("3efc6e37988e0df007293eeb5963071f602ca214"));
eq(wd.edits.length,3,"three workflow header edits");
indexed(wb,wn,wd.edits,"whole workflow");
const bj=wb.slice(wb.indexOf("\njobs:\n")+1),nj=wn.slice(wn.indexOf("\njobs:\n")+1);
eq(bj,nj,"complete original jobs block including jobs header");
sameId(H.identity(nj),wd.complete_jobs_block,"complete Windows job identity");
eq((nj.match(/^      - (?:uses|name):/gm)||[]).length,13,"all 13 original steps");
for(const literal of [
"runs-on: windows-latest","timeout-minutes: 40","shell: pwsh",
"JAVA_TOOL_OPTIONS: '-Xmx3g -XX:ActiveProcessorCount=4 -XX:MaxDirectMemorySize=256m'",
"JAVA_TOOL_OPTIONS: '-Xmx3g -XX:ActiveProcessorCount=4 -XX:MaxDirectMemorySize=256m -Dhuntersgates.npcCoreTargetAssignments=true -Dhuntersgates.npcCoreDamageObservation=true'",
"-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true",
":runNpcAegisAcquisitionGameTest","python tools/verify_npc_aegis_acquisition.py",
"python tools/verify_phase6_workshop_windows.py","retention-days: 7"
])ok(nj.includes(literal),"preserved Windows literal "+literal);
eq(wc.ready,false,"contract still pending");eq(wc.sole_parent,manifest.base_commit,"same actual379 source");
eq(wc.original_log_owner,"/root","original owner");eq(wc.original_zip_budget,0,"no artifact acquisition");
eq(wc.candidate_commit,null,"candidate not invented");eq(wc.run_id,null,"runtime not invented");
eq(wc.workflow_path,".github/workflows/phase6-windows-npc-local-collection.yml","new workflow path");
eq(wc.branch,"diagnostic/phase6-windows-npc-local-collection-20261205","new diagnostic branch");
const current=JSON.parse(B.actual_commit_json);
eq(current.sha,manifest.base_commit,"fresh actual commit");eq(current.tree.sha,manifest.base_tree,"fresh actual tree");
eq(current.parents.length,1,"current source sole parent");eq(current.parents[0].sha,"67576bde56cdad99d6653fc2a381e1e422b69bcf","current source ordered parent");
for(const [k,t] of [["actual_baseline",base],["actual_mixin_base",mb],["actual_workflow_base",wb],["actual_discovery",discovery],["actual_helper",helper]])eq(B[k],t,"fresh exact-ref file "+k);
const actual=JSON.parse(text("da204b7c916f08fdcdca5d79deb3ad6b02e1a169"));
const r=actual.records.find(x=>x.marker==="HG_NPC_CORE_COLLECTION").value;
eq(r.native_tick_calls,200,"actual 200 native escrow ticks");eq(r.observed_collection_returns,0,"actual zero observed normal collection returns");
eq(r.observed_collection_true_returns,0,"actual zero observed true returns");
for(const p of ["first","last"]){eq(r[p]["last_recorded_native_call"],"tick.target_alive","actual terminal predicate "+p);eq(r[p]["tick.target_alive"],true,"actual live target "+p);eq(r[p]["tick.selected_drop_same_object"],true,"actual held drop "+p);ok(!Object.hasOwn(r[p],"collect.pickup_delay"),"no observed delay "+p);ok(!Object.hasOwn(r[p],"tick.distance_squared"),"no observed distance "+p);}
return {
 schema:1,kind:"independent_exact_windows_local_collection_source_and_job_proof",status:"clear_static_scope",
 checks,source_commit:current.sha,source_tree:current.tree.sha,current_source_ordered_parents:current.parents.map(x=>x.sha),
 source_files:fileProof,source_indexed_spans:spans,source_unified_hunks:hunkCount,
 protected_production_methods:protectedMethods,protected_observer_handlers:protectedHandlers,
 exact_site_expression_counts:counts,
 local_transaction_tail_unchanged:true,all_outside_tick_collectCore_bytes_unchanged:true,later_idle_procurement_unchanged:true,
 workflow:{before:H.identity(wb),after:H.identity(wn),header_spans:3,complete_jobs:H.identity(nj),steps:13,exact_jobs_preserved:true},
 actual_scope:{native_tick_calls:200,observed_normal_collect_returns:0,first_last_stopped_before_original_distance_and_collection:true,middle_exceptional_invocation_absence_not_inferred:true,post_delay_local_opportunity_unproved:true},
 identities,
 limits:["Pure text/hash/source reconstruction only; no Java compile, Mixin application or native execution.",
"Expression counts bind source and annotation requirements, not newly executed bytecode.",
"No source commit was created by this checker; a future concrete full-tree review must bind the two replacements and added wrapper.",
"No original endpoints, artifact acquisition, native query, authority recheck, ref or launch."],
 passed:true
};
}