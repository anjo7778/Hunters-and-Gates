((input,G)=>{
  const checks=[];
  const check=(name,ok,detail)=>{if(!ok)throw Error(name);checks.push({name,pass:true,...(detail===undefined?{}:{detail})});};
  const identity=(s,want,label)=>{check(label+".identity",G.blob(s)===want.git_blob&&G.utf8(s).length===want.size_bytes&&G.sha256(G.utf8(s))===want.sha256);};
  const count=(s,part)=>s.split(part).length-1;
  check("two.source.files",input.derivation.files.length===2&&Object.keys(input.files).length===2);
  check("five.indexed.spans",input.derivation.total_spans===5);
  for(const file of input.derivation.files){
    const got=input.files[file.path];check(file.path+".exists",!!got);
    identity(got.before,file.before,file.path+".before");identity(got.after,file.after,file.path+".after");
    let s=got.before;
    for(const [n,e] of file.edits.entries()){
      check(file.path+".forward.span."+n,s.slice(e.index,e.index+e.before.length)===e.before);
      s=s.slice(0,e.index)+e.after+s.slice(e.index+e.before.length);
    }
    check(file.path+".forward.whole",s===got.after);
    for(let n=file.edits.length-1;n>=0;n--){
      const e=file.edits[n];check(file.path+".reverse.span."+n,s.slice(e.index,e.index+e.after.length)===e.after);
      s=s.slice(0,e.index)+e.before+s.slice(e.index+e.after.length);
    }
    check(file.path+".reverse.whole",s===got.before);
  }
  function parsePatch(text){
    const lines=text.split("\n");check("patch.final.LF",lines.pop()==="");
    let i=0;const files=[];
    while(i<lines.length){
      const m=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);check("patch.file.header."+files.length,!!m&&m[1]===m[2]);
      const path=m[1];check(path+".minus.header",lines[i++]==="--- a/"+path);check(path+".plus.header",lines[i++]==="+++ b/"+path);
      const f={path,hunks:[]};
      while(i<lines.length&&!lines[i].startsWith("diff --git ")){
        const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i++]);check(path+".hunk.header."+f.hunks.length,!!h);
        const row={oldStart:+h[1],oldCount:+h[2],newStart:+h[3],newCount:+h[4],lines:[]};
        while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){
          const line=lines[i++];check(path+".hunk.line."+i,/^[ +\-]/.test(line));row.lines.push({op:line[0],text:line.slice(1)});
        }
        check(path+".hunk.oldCount."+f.hunks.length,row.lines.filter(l=>l.op!=="+").length===row.oldCount);
        check(path+".hunk.newCount."+f.hunks.length,row.lines.filter(l=>l.op!=="-").length===row.newCount);
        f.hunks.push(row);
      }
      files.push(f);
    }return files;
  }
  function apply(text,file,reverse){
    check(file.path+".text.final.LF."+reverse,text.endsWith("\n"));
    const a=text.slice(0,-1).split("\n"),out=[];let cursor=0;
    for(const[hno,h]of file.hunks.entries()){
      const start=(reverse?h.newStart:h.oldStart)-1;
      check(file.path+".ordered.hunk."+reverse+"."+hno,start>=cursor&&start<=a.length);
      out.push(...a.slice(cursor,start));cursor=start;
      for(const[n,l]of h.lines.entries()){
        const op=reverse?(l.op==="+"?"-":l.op==="-"?"+":" "):l.op;
        if(op!=="+"){check(file.path+".exact.hunk."+reverse+"."+hno+"."+n,a[cursor]===l.text);cursor++;}
        if(op!=="-")out.push(l.text);
      }
    }
    out.push(...a.slice(cursor));return out.join("\n")+"\n";
  }
  const patches=parsePatch(input.patch);check("patch.two.files",patches.length===2);
  check("patch.three.hunks",patches.reduce((n,f)=>n+f.hunks.length,0)===3);
  for(const f of patches){
    const s=input.files[f.path];check(f.path+".patch.forward.whole",apply(s.before,f,false)===s.after);
    check(f.path+".patch.reverse.whole",apply(s.after,f,true)===s.before);
  }
  function mask(s){
    return s.replace(/\/\*[\s\S]*?\*\/|\/\/[^\n]*|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'/g,m=>m.replace(/[^\n]/g," "));
  }
  function methods(s){
    const masked=mask(s),out=[];
    const re=/^    (?:(?:public|private|protected|static|final)\s+)+[\w.$<>?,\[\]]+\s+([\w$]+)\s*\(/gm;
    let m;while((m=re.exec(masked))){
      let begin=masked.indexOf("{",re.lastIndex);check("method.open."+m[1],begin>=0);
      let depth=1,end=begin+1;for(;end<masked.length&&depth;end++){if(masked[end]==="{")depth++;else if(masked[end]==="}")depth--;}
      check("method.close."+m[1],depth===0);out.push({name:m[1],start:m.index,end,text:s.slice(m.index,end)});
      re.lastIndex=end;
    }return out;
  }
  const p="addon/src/main/java/com/huntersandgates/society/commerce/NpcAegisEscrow.java";
  const mp="addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreEscrowObservationMixin.java";
  const prod=input.files[p],mix=input.files[mp];
  const before=methods(prod.before),after=methods(prod.after);
  check("production.method.names",JSON.stringify(before.map(m=>m.name))===JSON.stringify(after.map(m=>m.name)));
  for(const m of before.filter(m=>!["tick","collectCore"].includes(m.name)))
    check("protected.production.method."+m.name,after.find(a=>a.name===m.name)?.text===m.text);
  function without(s,arr,names){for(const m of arr.filter(x=>names.includes(x.name)).sort((a,b)=>b.start-a.start))s=s.slice(0,m.start)+"<"+m.name+">"+s.slice(m.end);return s;}
  check("all.production.outside.two.methods",without(prod.before,before,["tick","collectCore"])===without(prod.after,after,["tick","collectCore"]));
  const oldTick=before.find(m=>m.name==="tick").text,newTick=after.find(m=>m.name==="tick").text;
  const oldCollect=before.find(m=>m.name==="collectCore").text,newCollect=after.find(m=>m.name==="collectCore").text;
  const tx="        var ownerId=NativeAegisDiscovery.npcCoreOwner(hunter,drop);if(ownerId==null)return false;";
  check("whole.collection.transaction.unchanged",oldCollect.slice(oldCollect.indexOf(tx))===newCollect.slice(newCollect.indexOf(tx)));
  check("local.gates.exact",newCollect.startsWith("    public static boolean collectCore(HunterEntity hunter,ItemEntity drop){\n        if(hunter==null||drop==null||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread()\n                ||drop.hasPickUpDelay()||hunter.distanceToSqr(drop)>4||!hunter.hasLineOfSight(drop))return false;\n"));
  const nav="            if(hunter.distanceToSqr(drop)>4){\n                if(hunter.getTarget()!=null&&hunter.getTarget().isAlive())return;\n                if(hunter.hasLineOfSight(drop))hunter.getNavigation().moveTo(drop,.9);\n                return;\n            }\n            collectCore(hunter,drop);return;";
  check("remote.navigation.live.target.refusal.exact",newTick.includes(nav));
  check("sole.original.drop.selection.exact",newTick.includes("            if(drops.size()!=1)return;\n            var drop=drops.getFirst();\n"+nav.slice(0,nav.indexOf("\n            collectCore"))));
  const split="        // Native temporary raid bodies do not claim the canonical home-body";
  check("later.lease.work.procurement.exact",oldTick.slice(oldTick.indexOf(split))===newTick.slice(newTick.indexOf(split)));
  const calls=[
    ["getTarget()","hunter.getTarget()",4,2],
    ["target.isAlive()","hunter.getTarget().isAlive()",2,1],
    ["distanceToSqr","hunter.distanceToSqr(drop)",2,2],
    ["hasLineOfSight","hunter.hasLineOfSight(drop)",2,2],
    ["hasPickUpDelay","drop.hasPickUpDelay()",1,1],
    ["npcCoreOwner","NativeAegisDiscovery.npcCoreOwner(hunter,drop)",3,3]
  ];
  for(const[label,needle,b,a]of calls){
    check("original.callsite.count."+label,count(oldTick+oldCollect,needle)===b,{count:b});
    check("candidate.callsite.count."+label,count(newTick+newCollect,needle)===a,{count:a});
  }
  check("no.collection.target.requery",!newCollect.includes("getTarget")&&!newCollect.includes("isAlive"));
  check("mixin.remaining.getTarget.required",mix.after.includes('@WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;getTarget()Lnet/minecraft/world/entity/LivingEntity;"),require=2)'));
  check("mixin.remaining.isAlive.required",mix.after.includes('@WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"),require=1)'));
  const bm=methods(mix.before),am=methods(mix.after);
  check("observer.method.names",JSON.stringify(bm.map(m=>m.name))===JSON.stringify(am.map(m=>m.name)));
  for(const m of bm)check("protected.observer.body."+m.name,am.find(a=>a.name===m.name)?.text===m.text);
  check("no.new.observer.original.call",count(mix.before,"original.call(")===count(mix.after,"original.call("));
  check("observer.two.annotation.edits.only",input.derivation.files.find(f=>f.path===mp).edits.length===2&&input.derivation.files.find(f=>f.path===mp).edits.every(e=>e.before.startsWith("@WrapOperation(")&&e.after.startsWith("@WrapOperation(")));
  return {schema:1,kind:"source_only_exact_reversal_and_local_collection_policy_proof",base_commit:input.derivation.base_commit,checks_passed:checks.length,files:2,indexed_spans:5,unified_hunks:3,protected_production_methods:before.filter(m=>!["tick","collectCore"].includes(m.name)).map(m=>m.name),protected_observer_methods:bm.map(m=>m.name),callsite_counts:calls.map(([label,needle,b,a])=>({label,before:b,after:a})),limits:["Source method invocation counts only; no compiled class or Mixin execution.","No fabricated gameplay/log result, actor simulation, deadline or guard relaxation beyond the explicitly authorized local target eligibility change.","The unchanged authority/transaction and remaining navigation target gate are exact source preservation, not runtime efficacy."],checks};
})