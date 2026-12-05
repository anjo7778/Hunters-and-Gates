(function checkNpcPickupGuard(input,G){
  const rows=[];function check(name,ok,detail){rows.push({name,passed:!!ok,...(detail===undefined?{}:{detail})});if(!ok)throw Error(name);}
  function id(text,expected,name){const got=G.identity(text);check(name,JSON.stringify(got)===JSON.stringify(expected),got);}
  const mask=function masked(s){let out="",state="code",escape=false;for(let i=0;i<s.length;i++){const c=s[i],n=s[i+1];if(state==="line"){if(c==="\n"){state="code";out+=c;}else out+=" ";continue;}if(state==="block"){if(c==="*"&&n==="/"){out+="  ";i++;state="code";}else out+=c==="\n"?"\n":" ";continue;}if(state==="string"||state==="char"){out+=c==="\n"?"\n":" ";if(escape)escape=false;else if(c==="\\")escape=true;else if((state==="string"&&c==='"')||(state==="char"&&c==="'"))state="code";continue;}if(c==="/"&&n==="/"){out+="  ";i++;state="line";}else if(c==="/"&&n==="*"){out+="  ";i++;state="block";}else if(c==='"'||c==="'"){out+=" ";state=c==='"'?"string":"char";}else out+=c;}return out;};
  function methods(src){
    const m=mask(src), re=/\b(?:public|private|protected)\s+static\s+(?:final\s+)?[^\n;{}=]+?\s+([A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*\{/g;
    const out=[];let hit;while((hit=re.exec(m))){let end=re.lastIndex,depth=1;for(;end<m.length&&depth;end++){if(m[end]==="{")depth++;else if(m[end]==="}")depth--;}check("method_balanced:"+hit[1],depth===0);out.push({name:hit[1],text:src.slice(hit.index,end)});re.lastIndex=end;}return out;
  }
  function parsePatch(patch){
    check("patch_final_lf",patch.endsWith("\n"));const lines=patch.slice(0,-1).split("\n"),files=[];let i=0;
    while(i<lines.length){
      let m=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);check("patch_file_header",!!m&&m[1]===m[2]);const f={path:m[1],hunks:[]};files.push(f);
      if(lines[i]==="new file mode 100644")i++;
      check("patch_old_header",lines[i]==="--- a/"+f.path||lines[i]==="--- /dev/null");i++;
      check("patch_new_header",lines[i++]==="+++ b/"+f.path);
      while(i<lines.length&&!lines[i].startsWith("diff --git ")){
        const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i++]);check("patch_hunk_header",!!h);
        const x={old_start:+h[1],old_count:+h[2],new_start:+h[3],new_count:+h[4],lines:[]};
        while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){check("patch_line_prefix"," +-".includes(lines[i][0]));x.lines.push(lines[i++]);}
        check("patch_old_count",x.lines.filter(s=>s[0]!=="+").length===x.old_count);
        check("patch_new_count",x.lines.filter(s=>s[0]!=="-").length===x.new_count);
        f.hunks.push(x);
      }
    }return files;
  }
  function applyPatch(src,hunks,reverse){
    check("patch_source_lf",src===""||src.endsWith("\n"));const a=src?src.slice(0,-1).split("\n"):[],out=[];let cursor=0;
    for(const h of hunks){
      const start=reverse?h.new_start:h.old_start,count=reverse?h.new_count:h.old_count,pos=count?start-1:start;
      check("patch_position",pos>=cursor&&pos<=a.length);out.push(...a.slice(cursor,pos));cursor=pos;
      for(const l of h.lines){const c=reverse?(l[0]==="+"?"-":l[0]==="-"?"+":l[0]):l[0],s=l.slice(1);if(c!=="+"){check("patch_exact_line",a[cursor]===s);cursor++;}if(c!=="-")out.push(s);}
    }out.push(...a.slice(cursor));return out.length?out.join("\n")+"\n":"";
  }
  const d=JSON.parse(input.derivation),m=JSON.parse(input.manifest),parsed=parsePatch(input.patch),tree=new Map(input.tree.tree.filter(x=>x.type!=="tree").map(x=>[x.path,x]));
  check("base_tree",input.tree.sha===m.base_tree&&!input.tree.truncated);
  check("manifest_ready_false",m.ready===false&&m.candidate_commit===null);
  check("five_complete_files",input.files.length===5&&d.files.length===5&&parsed.length===5);
  let spans=0,hunks=0;
  for(let k=0;k<input.files.length;k++){
    const f=input.files[k],df=d.files[k],mf=m.files[k],pf=parsed[k];check("file_path:"+k,f.path===df.path&&f.path===mf.path&&f.path===pf.path);
    id(f.baseline,df.baseline,"baseline_identity:"+f.path);id(f.candidate,df.candidate,"candidate_identity:"+f.path);
    check("manifest_file_binding:"+f.path,JSON.stringify(df.baseline)===JSON.stringify(mf.baseline)&&JSON.stringify(df.candidate)===JSON.stringify(mf.candidate));
    const leaf=tree.get(f.path);check("actual_parent_leaf:"+f.path,mf.action==="add"?!leaf:leaf?.sha===mf.baseline.git_blob&&leaf.mode==="100644"&&leaf.type==="blob");
    let forward=f.baseline;for(const e of df.edits){check("indexed_exact_before:"+f.path,forward.slice(e.index,e.index+e.before.length)===e.before);forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);spans++;}
    check("full_indexed_forward:"+f.path,forward===f.candidate);
    let reverse=f.candidate;for(const e of [...df.edits].reverse()){check("indexed_exact_after:"+f.path,reverse.slice(e.index,e.index+e.after.length)===e.after);reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
    check("full_indexed_reverse:"+f.path,reverse===f.baseline);
    check("full_unified_forward:"+f.path,applyPatch(f.baseline,pf.hunks,false)===f.candidate);
    check("full_unified_reverse:"+f.path,applyPatch(f.candidate,pf.hunks,true)===f.baseline);hunks+=pf.hunks.length;
  }
  check("eleven_spans",spans===11);check("ten_hunks",hunks===10);
  const protectedMethods=[];
  for(let k=0;k<2;k++){
    const f=input.files[k],before=methods(f.baseline),after=methods(f.candidate);
    for(const method of before){const matches=after.filter(x=>x.name===method.name);check("unique_method:"+method.name,matches.length===1);
      let got=matches[0].text;
      if(k===1&&(method.name==="result"||method.name==="finish")){
        const edits=d.files[k].edits.filter(e=>e.before.includes(method.name==="result"?"call.watch.collectionReturns++":"finishDropObservation(watch,trigger)"));
        check("one_passive_method_edit:"+method.name,edits.length===1&&got.includes(edits[0].after));got=got.replace(edits[0].after,edits[0].before);
      }
      check("protected_complete_method:"+method.name,got===method.text);protectedMethods.push({file:f.path,name:method.name,bytes:G.identity(method.text).size_bytes,restored_passive_addition:k===1&&(method.name==="result"||method.name==="finish")});
    }
    check("old_method_count:"+k,before.length===(k===0?15:33));
  }
  const prod=input.files[0].candidate,helper=input.files[1].candidate,plugin=input.files[2].candidate,config=JSON.parse(input.files[3].candidate),mixin=input.files[4].candidate;
  const additions=d.files[0].edits.map(e=>e.after.replace(e.before,"")).join("\n");
  check("production_only_false",additions.includes("event.setCanPickup(TriState.FALSE)")&&!additions.includes("TriState.TRUE"));
  check("production_full_owner",additions.includes("discovery.finder().equals(npcCoreOwner(body,drop))"));
  check("production_live_exact_item",additions.includes("level.getEntity(drop.getUUID())!=drop")&&additions.includes("drop.isRemoved()||!drop.isAlive()"));
  check("production_healthy_unissued",additions.includes("!ledger.healthy()||ledger.issued()"));
  check("production_count_and_authentic",additions.includes("drop.getItem().getCount()!=1")&&additions.includes("!authentic(discovery,discovery.finder(),drop.getItem())"));
  check("no_new_physical_mutator",!/\.(?:setTarget|setOwner|setPickUpDelay|setDefaultPickUpDelay|teleportTo|setPos|discard|setItem)\s*\(/.test(additions));
  check("mixin_exact_static_descriptor",mixin.includes('fireItemPickupPre(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/entity/player/Player;)Lnet/neoforged/neoforge/event/entity/player/ItemEntityPickupEvent$Pre;'));
  check("mixin_passive_return",mixin.includes('at=@At("RETURN"),require=1')&&!/setReturnValue|cancel\(|cancellable|Operation</.test(mixin));
  check("config_new_mixin",config.mixins.at(-1)==="NativeCorePickupVerdictObservationMixin");
  check("plugin_gate_retained",plugin.includes('Boolean.getBoolean("huntersgates.npcAegisAcquisition")')&&plugin.includes('Boolean.getBoolean("huntersgates.npcCoreDamageObservation")')&&plugin.includes('mixin.endsWith(".NativeCorePickupVerdictObservationMixin")'));
  check("verdict_scoped_to_original_refs",helper.includes("item!=watch.drop||player!=watch.originalPlayer"));
  check("verdict_after_listener_result",helper.includes("event.canPickup()!=TriState.FALSE||item.hasPickUpDelay()"));
  check("no_verdict_acceptance",helper.includes('"diagnostic_only"')&&helper.includes('?"none_observed":"observed"'));
  check("verdict_caps",helper.includes("sequence>state.pre.limit")&&helper.includes("stream.skip(1).limit(9)")&&helper.includes("Math.min(8,frames.size())")&&helper.includes("getBytes(StandardCharsets.UTF_8).length>4096")&&helper.includes("line.length()>512"));
  check("actual_success_capture",helper.includes('Boolean.TRUE.equals(call.facts.get("collect.drop_same_object"))')&&helper.includes('call.watch.collectionTrue++;rememberOriginalCollection(call);'));
  check("unchanged_registration",input.registration.content.includes("NeoForge.EVENT_BUS.register(com.huntersandgates.equipment.NativeAegisDiscovery.class);"));
  id(input.registration.content,input.registration.identity,"registration_identity");check("registration_parent_leaf",tree.get("addon/src/main/java/com/huntersandgates/HuntersGates.java")?.sha===input.registration.identity.git_blob);
  for(const dep of input.dependencies){id(dep.content,dep.identity,"preserved_dependency:"+dep.path);check("dependency_parent_leaf:"+dep.path,tree.get(dep.path)?.sha===dep.identity.git_blob);check("dependency_not_changed:"+dep.path,!m.files.some(f=>f.path===dep.path));}
  for(const a of input.api){id(a.content,a.identity,"api_identity:"+a.key);}
  const hooks=input.api.find(x=>x.key==="api_hooks").content;
  check("public_static_api_exact",hooks.includes("public static ItemEntityPickupEvent.Pre fireItemPickupPre(ItemEntity itemEntity, Player player) {\n        return NeoForge.EVENT_BUS.post(new ItemEntityPickupEvent.Pre(player, itemEntity));\n    }"));
  const ip=input.api.find(x=>x.key==="api_item_patch").content;
  check("native_false_return_patch",ip.includes("if (result.isFalse()) {\n+                return;"));
  const projection=JSON.parse(input.projection);id(projection.raw_json,projection.identity,"projection_identity");check("projection_only",projection.not_runtime===true&&projection.no_synthetic_log_parsed===true);check("projection_encoding_bound",G.utf8(projection.raw_json).length<=4096&&Math.max(...projection.raw_json.split("\n").map(x=>x.length))<=512);
  return {schema:1,kind:"npc_original_pickup_guard_static_author_proof",status:"passed",base_commit:m.base_commit,base_tree:m.base_tree,source_files:m.files,counts:{indexed_spans:spans,unified_hunks:hunks,production_static_methods_preserved:15,helper_static_methods_checked:33,helper_static_methods_byte_exact:31,helper_methods_with_only_passive_addition:2},protected_methods:protectedMethods,checks:rows,scope:"Pure V8 complete-source/derivation/API text checks and encoding projection only. No JVM, compilation, Mixin application, hosted log parser, native behavior or original endpoint. Full candidate-tree/ref/acceptance remains separate."};
})
