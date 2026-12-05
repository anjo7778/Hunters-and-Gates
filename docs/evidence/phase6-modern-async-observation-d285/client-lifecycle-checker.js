(function reviewModernLifecycle(input,H){
  const checks=[];function ok(x,l){if(!x)throw Error(l);checks.push(l);}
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
  const manifest=input.manifest,files=input.files,d=input.derivation;
  ok(manifest.base_commit==="d285f20293a1d60d08a8604749ab5467f4c59d6c","exact actual source base");
  ok(manifest.files.length===12&&d.files.length===12,"twelve source files");
  const parsed=parsePatch(input.patch);ok(parsed.length===12,"twelve complete patch sections");
  let spans=0,hunks=0;
  for(const spec of manifest.files){
    const f=files[spec.path],delta=d.files.find(x=>x.path===spec.path),p=parsed.find(x=>x.path===spec.path);
    ok(!!f&&!!delta&&!!p,"all input forms "+spec.path);
    ok(H.blob(f.before)===spec.baseline.git_blob,"exact original "+spec.path);
    ok(H.blob(f.after)===spec.candidate.git_blob,"exact candidate "+spec.path);
    let s=f.before;for(const e of delta.edits){ok(s.slice(e.index,e.index+e.before.length)===e.before,"indexed old "+spec.path);s=s.slice(0,e.index)+e.after+s.slice(e.index+e.before.length);spans++;}
    ok(s===f.after,"whole indexed forward "+spec.path);
    for(const e of delta.edits.toReversed()){ok(s.slice(e.index,e.index+e.after.length)===e.after,"indexed new "+spec.path);s=s.slice(0,e.index)+e.before+s.slice(e.index+e.after.length);}
    ok(s===f.before,"whole indexed reverse "+spec.path);hunks+=p.hunks.length;
    ok(apply(f.before,p.hunks,false)===f.after,"whole unified forward "+spec.path);
    ok(apply(f.after,p.hunks,true)===f.before,"whole unified reverse "+spec.path);
    ok(spec.path.startsWith("addon/src/gameTest/"),"gameTest-only "+spec.path);
  }
  ok(spans===22&&hunks===17,"twenty-two indexed spans/seventeen unified hunks");
  const gp="addon/src/gameTest/java/com/huntersandgates/test/";
  const helper=files[gp+"NativeAsyncReadinessObservation.java"].after;
  const landmark=files[gp+"NativeTransportLandmarkGameTests.java"];
  const road=files[gp+"RoadFurnitureGameTests.java"];
  ok(landmark.after.includes('data.record(kind, at); call(markPending, data, kind);\n            asyncObservation = NativeAsyncReadinessObservation.arm(h, "landmark", at);\n            call(raise, null, level, data);'),"arm before same original native admission");
  ok(landmark.after.includes('admissionNanos = System.nanoTime(); // Passive elapsed observation only; never a completion or timeout condition.\n            NativeAsyncReadinessObservation.admitted(asyncObservation);'),"existing admission clock preserved");
  ok(landmark.after.includes('if (!withinOriginalBound) {\n                        NativeAsyncReadinessObservation.finish(asyncObservation, "original_landmark_bound");\n                        NativeLandmarkFailureObservation.failed('),"original bound/failure observation retained");
  ok(landmark.after.includes('return NativeAsyncReadinessObservation.ticket(asyncObservation, (String)call(ticket, get(manager, level.getChunkSource()), new ChunkPos(at).toLong()));'),"same one native ticket expression passed through");
  const oldSignal='if(!level.isPositionEntityTicking(vehicle)||!level.areEntitiesLoaded(position.toLong())){';
  const newSignal='if(!NativeAsyncReadinessObservation.signalOperand(asyncObservation[0],true,level.isPositionEntityTicking(vehicle))\n                        ||!NativeAsyncReadinessObservation.signalOperand(asyncObservation[0],false,level.areEntitiesLoaded(position.toLong()))){';
  ok(road.before.includes(oldSignal)&&road.after.includes(newSignal),"exact original left-to-right signal short-circuit wrapper");
  ok(road.after.includes('level.setChunkForced(position.x,position.z,true);phase[0]=1;'),"original forced-ticket/phase statement unchanged");
  ok(road.after.includes('NativeAsyncReadinessObservation.finish(asyncObservation[0],"original_signal_cleanup");\n            RoadFurnitureServer.clear(level);'),"passive finish before original cleanup");
  ok(helper.includes("return value;")&&helper.includes('row.put("entities_loaded",value?"selected_but_return_not_observed":"not_called_by_short_circuit");'),"truthful short-circuit operand state");
  ok(helper.includes('scope.level==level&&scope.position.equals(position)')&&helper.includes('scope.ownerThread!=Thread.currentThread()'),"exact fixture ready identity/thread scope");
  ok(helper.includes('existing.open&&existing.level==scope.level&&existing.kind.equals(kind)'),"no duplicate live same-kind fixture scope");
  ok(helper.includes('MAX_SCOPES=2,MAX_FUTURES=8,MAX_STACK=12'),"fixed scope/future/stack limits");
  ok(helper.includes('worker.owner==owner')&&helper.includes('owner==scope.entityStorage')&&helper.includes('owner==scope.chunkMap'),"exact held storage/worker owners");
  ok(helper.includes('near(scope,x,z)')&&helper.includes('x==scope.x&&z==scope.z'),"explicit near/exact coordinate filters");
  ok(helper.includes('row.future==future&&row.caller==Thread.currentThread()'),"actual original future join reference/caller link");
  ok(helper.includes('row.joinsActive>0')&&helper.includes('retained original region join is still active on this key'),"pending join identity not overwritten");
  ok(helper.includes('scope.omissions[call.kind]++')&&helper.includes('original_region_join_identity_unobserved'),"bounded omission/unlinked identities explicit");
  ok(helper.includes('no callback or exact completion-time claim')&&helper.includes('shared activity alone is not a dependency or lost-work proof'),"future timing/worker activity limits explicit");
  ok(!/\.(?:whenComplete|thenApply|thenAccept|thenCompose|supplyAsync|join|managedBlock|pollTask|setChunkForced|addTicket|loadEntities|scanChunk|loadAsync|getOrCreateOldDataForRegion)\s*\(/.test(helper),"no new native async operation/callback/join");
  ok(helper.includes('h.testInfo.addListener(new GameTestListener(){')&&helper.includes('finish(held,"test_pass")')&&helper.includes('finish(held,"test_fail")')&&helper.includes('finish(held,"test_rerun")'),"existing test lifecycle listener cleanup paths");
  ok(helper.includes('if(OLD.get()==call){if(call.previous==null)OLD.remove();else OLD.set(call.previous);}'),"nested old-call scope restored in finally");
  ok(helper.includes('if(existing!=scope)kept.add(existing)')&&helper.includes('scope.open=false;scope.level=null;scope.helper=null;scope.chunkMap=null;scope.entityManager=null;scope.entityStorage=null;'),"terminal registry/fixture refs cleared");
  ok(helper.includes('future.future=null;future.owner=null;future.caller=null;')&&helper.includes('worker.owner=null;worker.mailbox=null;worker.latestRunner=null;worker.shutdown=null;worker.mailboxStatus=null;worker.queueSize=null;'),"terminal future/worker references cleared");
  ok(helper.includes('bytes.length>32768||json.lines().anyMatch(line->line.length()>512)')&&helper.includes('HG_NATIVE_ASYNC_READINESS_UNAVAILABLE kind={} payload_bound'),"whole JSON bytes and line-length refusal explicit");
  ok(helper.includes('case "gametest-world" -> "full";')&&helper.includes('case "gametest-without-society" -> "without-society";')&&helper.includes('output.resolve(profile+"-"+scope.kind+"-async-readiness.json")'),"fixed original collector directory/profile names");
  const plugin=files[gp+"mixin/NativeAsyncReadinessPlugin.java"].after;
  ok(plugin.includes('Boolean.getBoolean("huntersgates.nativeAsyncReadinessObservation")'),"literal diagnostic mixin opt-in");
  const config=JSON.parse(files["addon/src/gameTest/resources/huntersgates.game_test.async_readiness.mixins.json"].after);
  ok(config.required&&config.mixins.length===6&&config.injectors.defaultRequire===1,"six fail-closed native mixins");
  const originalCallCounts={NativeAsyncIoObservationMixin:5,NativeAsyncMailboxObservationMixin:1,NativeAsyncEntityObservationMixin:1,NativeAsyncEntityLoadObservationMixin:1,NativeAsyncTickingObservationMixin:1};
  for(const[name,count]of Object.entries(originalCallCounts)){
    const s=files[gp+"mixin/"+name+".java"].after;
    ok((s.match(/original\.call\(/g)||[]).length===count,"original call count "+name);
    ok((s.match(/finally\{/g)||[]).length===count,"unconditional observation cleanup "+name);
    ok(!/catch\s*\(|cancellable\s*=\s*true|\.cancel\(|\.setReturnValue\(/.test(s),"native result/exception not intercepted "+name);
  }
  return{schema:1,kind:"independent_modern_lifecycle_preservation_proof",passed:true,checks:checks.length,source_files:12,indexed_spans:spans,unified_hunks:hunks,labels:checks,source_manifest:H.identity(JSON.stringify(manifest,null,2)+"\n"),scope:"Static source/lifecycle/preservation only. API/ABI peer separate; no Java/native behavior, source ref, or original request."};
})