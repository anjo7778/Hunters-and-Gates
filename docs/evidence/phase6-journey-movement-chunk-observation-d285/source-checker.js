(function reviewJourneyObservation(input,H){
  const checks=[];
  function ok(value,label){if(!value)throw Error(label);checks.push(label);}
  function id(raw,expected,label){ok(H.blob(raw)===expected,label+" Git identity");}
  function method(source,signature){
    const start=source.indexOf(signature);ok(start>=0&&source.indexOf(signature,start+1)<0,"unique definition "+signature);
    let p=source.indexOf("{",start),depth=0,state="code";
    for(let i=p;i<source.length;i++){
      const c=source[i],n=source[i+1];
      if(state==="line"){if(c==="\n")state="code";continue;}
      if(state==="block"){if(c==="*"&&n==="/"){state="code";i++;}continue;}
      if(state==="string"||state==="char"){if(c==="\\"){i++;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}
      if(c==="/"&&n==="/"){state="line";i++;continue;}if(c==="/"&&n==="*"){state="block";i++;continue;}
      if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}
      if(c==="{")depth++;else if(c==="}"&&--depth===0)return source.slice(start,i+1);
    }throw Error("unterminated "+signature);
  }
  function parsePatch(raw){
    const sections=raw.split(/^diff --git /m).slice(1),out=[];
    for(const section of sections){
      const lines=section.split("\n"),header=/^a\/(.+) b\/(.+)$/.exec(lines[0]);ok(header&&header[1]===header[2],"patch file header");
      const hunks=[];for(let i=1;i<lines.length;i++){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);if(!m)continue;
        const body=[];for(i++;i<lines.length&&/^[ +\-]/.test(lines[i]);i++)body.push(lines[i]);i--;
        const h={oldStart:+m[1],oldCount:+m[2],newStart:+m[3],newCount:+m[4],body};
        ok(body.filter(l=>l[0]!=="+").length===h.oldCount&&body.filter(l=>l[0]!=="-").length===h.newCount,"patch hunk counts "+header[1]);hunks.push(h);
      }out.push({path:header[1],hunks});
    }return out;
  }
  function apply(raw,hunks,reverse){
    const lines=raw?raw.split("\n").slice(0,-1):[],out=[];let cursor=0;
    for(const h of hunks){const count=reverse?h.newCount:h.oldCount,idx=(reverse?h.newStart:h.oldStart)-(count?1:0);
      ok(idx>=cursor&&idx<=lines.length,"ordered patch position");out.push(...lines.slice(cursor,idx));cursor=idx;
      for(const original of h.body){const flag=reverse?(original[0]==="+"?"-":original[0]==="-"?"+":" "):original[0],text=original.slice(1);
        if(flag!="+"){ok(lines[cursor]===text,"exact patch source line");cursor++;}if(flag!="-")out.push(text);}
    }out.push(...lines.slice(cursor));return out.length?out.join("\n")+"\n":"";
  }
  ok(input.derivation.files.length===9,"nine source files");
  const patch=parsePatch(input.patch);ok(patch.length===9,"nine patch files");
  let spans=0,hunks=0;
  for(const d of input.derivation.files){
    const f=input.files[d.path];ok(!!f,"source input "+d.path);
    if(d.before)id(f.before,d.before.git_blob,"base "+d.path);else ok(f.before==="","new file empty base "+d.path);
    id(f.after,d.after.git_blob,"candidate "+d.path);
    let value=f.before;for(const e of d.edits){ok(value.slice(e.index,e.index+e.before.length)===e.before,"indexed forward "+d.path);
      value=value.slice(0,e.index)+e.after+value.slice(e.index+e.before.length);spans++;}
    ok(value===f.after,"full indexed forward "+d.path);
    for(const e of d.edits.toReversed()){ok(value.slice(e.index,e.index+e.after.length)===e.after,"indexed reverse "+d.path);
      value=value.slice(0,e.index)+e.before+value.slice(e.index+e.after.length);}
    ok(value===f.before,"full indexed reverse "+d.path);
    const p=patch.find(x=>x.path===d.path);ok(!!p,"patch mapped "+d.path);hunks+=p.hunks.length;
    ok(apply(f.before,p.hunks,false)===f.after,"full unified forward "+d.path);
    ok(apply(f.after,p.hunks,true)===f.before,"full unified reverse "+d.path);
    ok(d.path.startsWith("addon/src/clientTest/"),"clientTest-only "+d.path);
  }
  ok(spans===11&&hunks===11,"eleven complete indexed spans/unified hunks");
  const cp="addon/src/clientTest/java/com/huntersandgates/test/client/";
  const world=input.files[cp+"RenderedModernWorldSmoke.java"],helper=input.files[cp+"JourneyMovementChunkObservation.java"].after;
  const protectedMethods=[];
  for(const line of world.before.split("\n")){
    const m=/^    (?:public|private|protected) (?:static )?[\w<>,?.\[\]]+ (\w+)\(/.exec(line);
    if(!m||["plan","report"].includes(m[1]))continue;
    const sig=line.slice(0,line.indexOf("{")+1);if(!sig.endsWith("{"))continue;
    const a=method(world.before,sig),b=method(world.after,sig);ok(a===b,"protected original definition "+m[1]);
    protectedMethods.push({name:m[1],signature:sig,identity:H.identity(a)});
  }
  ok(world.before.slice(0,world.before.indexOf("    private void plan(){"))===world.after.slice(0,world.after.indexOf("    private void plan(){")),"entire original fields/constructor/events prefix");
  const harness=world.before.slice(world.before.indexOf("        var journeyHarness="),world.before.indexOf("        roadJourneys=new"));
  ok(world.after.includes(harness),"whole original nativeWait/harness block");
  ok((world.after.match(/JourneyMovementChunkObservation\.arm\(p\)/g)||[]).length===1,"one held actor arm");
  ok((world.after.match(/JourneyMovementChunkObservation\.close\(\)/g)||[]).length===1,"one existing phase close");
  ok(world.after.includes('observerProtection.begin(p);JourneyMovementChunkObservation.arm(p);'),"original protection begin precedes arm");
  ok(world.after.includes('observerProtection.end(p);JourneyMovementChunkObservation.close();'),"original protection end precedes close");
  ok(world.after.includes('if(orderProbe!=null){planOrder();return;}')&&world.after.includes('if(FERRY_ONLY){planFerry();return;}'),"original order/FERRY branches bypass arm");
  ok(!/\.(getChunk|getChunkNow|getNow|isDone|join|managedBlock|whenComplete|thenApply|thenAccept|thenCompose|supplyAsync|execute|submit|teleport|setPos|setDeltaMovement|addTicket|setForced|tick)\s*\(/.test(helper),"no added native/future/world operation in helper");
  ok(!/new\s+(?:Thread|ThreadPoolExecutor|ScheduledThreadPoolExecutor)\s*\(|\.start\(\)|java\.lang\.reflect/.test(helper),"no observer worker/reflection");
  ok(helper.includes("player != w.player || player.level() != w.world"),"held original actor/world identity");
  ok(helper.includes("actor != w.player || level != w.world"),"position exact actor/world");
  ok(helper.includes("Thread.currentThread() == w.thread"),"armed original server thread");
  ok(helper.includes("previous.kind != SOURCE")&&helper.includes("previous.kind != CACHE")&&helper.includes("token.kind != FACTORY"),"scope-specific original cache/factory nesting");
  ok(helper.includes("previous.kind == MASK || previous.kind == WAIT"),"unscoped pumped work mask");
  ok(helper.includes("install(previous, w, null, null, r, WAIT);"),"original wait masks movement/position context");
  ok(helper.includes("r.factoryFuture == actualLocal")&&helper.includes("r.factoryFuture == future")&&helper.includes("r.scheduledFuture == result"),"direct original future reference equality");
  ok(helper.includes("r.holderReferences[i] == holder"),"direct original holder reference tokens");
  ok(helper.includes("r.clearReferences();")&&helper.includes("java.util.Arrays.fill(holderReferences, null);"),"completed holder/future references cleared");
  ok(helper.includes("w.player = null; w.world = null; w.thread = null;"),"all arm references cleared on close");
  ok(helper.includes('r.terminalState = "inflight_at_observer_close"; r.clearReferences();'),"active call refs cleared at close");
  ok(helper.includes("w.closed ? w.closedNanos : now"),"closed age capped at observation cutoff");
  ok(helper.includes("finally { restore(token); }"),"original wrapper finally restores thread scope");
  ok(helper.includes("if (!live(w)) return mask(previous);")&&helper.includes("if (!live(w)) return null;")&&helper.includes("if (!live(w)) return;"),"under-lock live rechecks before retained reference writes");
  ok(helper.includes("first_completed\", 1")&&helper.includes("latest_completed\", 2")&&helper.includes("longest_completed\", 2"),"first/latest/longest bounded retention");
  ok(helper.includes("active_scope_refusals")&&helper.includes("completed_requests_not_retained")&&helper.includes("holder_return_omissions")&&helper.includes("additional_schedule_calls_not_retained"),"bounded omissions explicitly reported");
  ok(helper.includes("bytes > PAYLOAD_BYTES || lines > PAYLOAD_LINES")&&helper.includes('"snapshot_state", "payload_bound"'),"whole serialized payload explicit fallback");
  const expectedCalls={
    "JourneyMovementPacketMixin.java":[["hg$observeOriginalMove","original.call(player,type,delta)"]],
    "JourneyMovementEntityMixin.java":[["hg$observeOriginalPositionChunk","original.call(level,x,z)"]],
    "JourneyMovementLevelMixin.java":[["hg$observeOriginalSourceRequest","original.call(source,x,z,status,create)"]],
    "JourneyMovementChunkCacheMixin.java":[["hg$scopeOriginalCache","original.call(x,z,status,create)"],["hg$scopeOriginalFactory","original.call(x,z,status,create)"],["hg$observeOriginalCacheHolder","original.call(cache,key)"],["hg$observeOriginalFactoryHolder","original.call(cache,key)"],["hg$observeOriginalSchedule","original.call(holder,status,map)"],["hg$observeOriginalJoin","original.call(future)"]]
  };
  let originalCallHandlers=0;
  for(const[name,expected]of Object.entries(expectedCalls)){
    const raw=input.files[cp+"mixin/"+name].after;
    ok(!/cancellable\s*=\s*true|\.cancel\(|\.setReturnValue\(/.test(raw),"noncancelling hooks "+name);
    for(const[fn,call]of expected){
      const marker=raw.split("\n").find(x=>x.includes(" "+fn+"("));ok(!!marker,"wrapper definition "+fn);
      const sig=marker.slice(0,marker.indexOf(fn))+fn+"(";
      const body=method(raw,sig);ok((body.match(/original\.call\(/g)||[]).length===1&&body.includes(call),"one unchanged original invocation "+fn);
      if(!fn.includes("Holder"))ok(body.includes("finally{"),"exception-safe original cleanup "+fn);
      originalCallHandlers++;
    }
  }
  const cache=input.files[cp+"mixin/JourneyMovementChunkCacheMixin.java"].after;
  ok(cache.includes('require=2,allow=2)'),"two source-bound join/holder targets");
  ok(cache.includes('@Local(ordinal=0) CompletableFuture<ChunkResult<ChunkAccess>> actualFuture'),"sole original local future capture");
  ok(cache.includes('shift=At.Shift.BEFORE')&&cache.includes('shift=At.Shift.AFTER'),"exact original wait boundaries");
  ok(!cache.includes("BooleanSupplier")||cache.match(/BooleanSupplier/g).length===2,"original wait supplier descriptor only, no replacement");
  const config=JSON.parse(input.files["addon/src/clientTest/resources/huntersgates.client_test.journey_movement_observation.mixins.json"].after);
  ok(config.required&&config.mixins.length===4&&config.injectors.defaultRequire===1,"fail-closed four-mixin config");
  const plugin=input.files[cp+"mixin/JourneyMovementMixinPlugin.java"].after;
  ok(plugin.includes('Boolean.getBoolean("huntersgates.modernSmoke")')&&plugin.includes('Boolean.getBoolean("huntersgates.journeyMovementChunkObservation")')&&plugin.includes('"hunter_society".equals(mod.getModId())'),"literal opt-in/provider gates");
  const toml=input.files["addon/src/clientTest/resources/META-INF/neoforge.mods.toml"];
  ok(toml.after.startsWith(toml.before)&&toml.after.slice(toml.before.length).includes('requiredMods=["hunter_society"]'),"unchanged original TOML plus one gated config");
  for(const[name,sha]of Object.entries(input.nativePins))id(input.native[name],sha,"native input "+name);
  ok(input.native.packet.includes("this.player.move(MoverType.PLAYER, new Vec3(d6, d7, d8));"),"actual packet source movement invocation");
  ok(input.native.entity.includes("if (this.isAddedToLevel() && !this.level.isClientSide && !this.isRemoved()) this.level.getChunk"),"original setPosRaw short-circuit target request");
  ok(input.native.level.includes("this.getChunkSource().getChunk(p_46502_, p_46503_, p_331611_, p_46505_)"),"actual Level source call");
  ok(input.native.chunkCache.includes("this.mainThreadProcessor.managedBlock(completablefuture::isDone);")&&input.native.chunkCache.includes("ChunkResult<ChunkAccess> chunkresult = completablefuture.join();"),"actual local/wait/join source sequence");
  ok(input.native.generationHolder.includes("public CompletableFuture<ChunkResult<ChunkAccess>> scheduleChunkGenerationTask(")&&input.native.holder.includes("class ChunkHolder extends GenerationChunkHolder"),"public inherited schedule source signature");
  ok(input.native.pattern.includes("@WrapMethod(method=\"tick\",require=1)")&&input.native.pattern.includes("finally{NativeCoreCollectionObservation.end(call,returned);}"),"existing pinned whole-method finally wrapper pattern");
  return{schema:1,kind:"static_journey_source_preservation_proof",scope:"Pure source/byte reconstruction and structural controls; no Java compilation, mixin application, native execution or accepted-log model.",checks:checks.length,passed:true,files:9,indexed_spans:spans,unified_hunks:hunks,original_call_handlers:originalCallHandlers,protected_original_definitions:protectedMethods,source_map:input.derivation.files.map(x=>({path:x.path,...x.after})),limits:{runtime_abi:false,future_state_query:false,extra_native_operation:false,behavior_or_acceptance_claim:false}};
})