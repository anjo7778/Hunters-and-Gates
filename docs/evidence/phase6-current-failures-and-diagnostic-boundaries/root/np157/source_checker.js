(function verifyPromotion(input, hash) {
 const checks=[];function ok(label,condition,detail){checks.push({label,pass:!!condition,...(detail===undefined?{}:{detail})});if(!condition)throw Error(label);}
 const get=key=>{if(typeof input.raw[key]!=="string")throw Error("missing "+key);return input.raw[key];};
 const sameId=(raw,id)=>{const got=hash.identity(raw);return got.git_blob===id.git_blob&&got.sha256===id.sha256&&got.size_bytes===id.size_bytes;};
 const count=(raw,text)=>raw.split(text).length-1;
 const defs=(function javaDefinitions(raw) {
 let clean="",state="code";
 for(let i=0;i<raw.length;i++){
  const c=raw[i],n=raw[i+1];
  if(state==="line"){if(c==="\n"){clean+="\n";state="code";}else clean+=" ";continue;}
  if(state==="block"){if(c==="*"&&n==="/"){clean+="  ";i++;state="code";}else clean+=c==="\n"?"\n":" ";continue;}
  if(state==="text"){if(raw.slice(i,i+3)==='"""'){clean+="   ";i+=2;state="code";}else clean+=c==="\n"?"\n":" ";continue;}
  if(state==="string"||state==="char"){if(c==="\\"){clean+="  ";i++;}else if(c===(state==="string"?'"':"'")){clean+=" ";state="code";}else clean+=c==="\n"?"\n":" ";continue;}
  if(c==="/"&&n==="/"){clean+="  ";i++;state="line";}else if(c==="/"&&n==="*"){clean+="  ";i++;state="block";}
  else if(raw.slice(i,i+3)==='"""'){clean+="   ";i+=2;state="text";}
  else if(c==='"'){clean+=" ";state="string";}else if(c==="'"){clean+=" ";state="char";}else clean+=c;
 }
 if(clean.length!==raw.length)throw Error("sanitizer length");
 let depth=0;for(const c of clean){if(c==="{")depth++;if(c==="}")depth--;if(depth<0)throw Error("braces");}if(depth!==0)throw Error("unclosed braces");
 const re=/([A-Za-z_$][\w$]*)\s*\([^(){};]*\)\s*(?:throws\s+[\w\s.,$]+)?\{/g, out=[];
 for(const m of clean.matchAll(re)){
  const name=m[1],line=clean.lastIndexOf("\n",m.index)+1,prefix=clean.slice(line,m.index);
  if(["if","for","while","switch","catch","synchronized","try"].includes(name)||/\b(return|new|throw)\b|=|->/.test(prefix))continue;
  if(!prefix.trim()&&!/^[ \t]+$/.test(prefix))continue;
  let from=clean.indexOf("{",m.index+m[0].length-1),d=1,to=from+1;
  while(d&&to<clean.length){if(clean[to]==="{")d++;else if(clean[to]==="}")d--;to++;}
  if(d)throw Error("definition braces "+name);
  out.push({name,start:line,end:to,text:raw.slice(line,to),header:raw.slice(line,from).trim()});
 }
 return out;
});
 for(const row of input.manifest.entries)ok("full_input_identity:"+row.key,sameId(get(row.key),row.identity));
 const deriv=JSON.parse(get("derivation")),map=JSON.parse(get("source_map")),binding=JSON.parse(get("binding"));
 ok("eleven_complete_sources",deriv.files.length===11&&map.entries.length===11);
 ok("twenty_eight_exact_indexed_spans",deriv.files.reduce((n,f)=>n+f.edits.length,0)===28);
 for(const f of deriv.files){
  const before=f.kind==="add"?"":get("base:"+f.path),after=get("source:"+f.path);
  ok("base_identity:"+f.path,sameId(before,f.base));ok("candidate_identity:"+f.path,sameId(after,f.candidate));
  let forward=before;for(const e of f.edits){ok("indexed_forward_span:"+f.path+":"+e.label,forward.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);forward=forward.slice(0,e.index_utf16)+e.after+forward.slice(e.index_utf16+e.before.length);}
  ok("indexed_whole_forward:"+f.path,forward===after);
  let reverse=after;for(const e of f.edits.slice().reverse()){ok("indexed_reverse_span:"+f.path+":"+e.label,reverse.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);reverse=reverse.slice(0,e.index_utf16)+e.before+reverse.slice(e.index_utf16+e.after.length);}
  ok("indexed_whole_reverse:"+f.path,reverse===before);
  const tuple=map.entries.find(e=>e.path===f.path);ok("source_map_tuple:"+f.path,tuple&&tuple.sha===f.candidate.git_blob&&tuple.size_bytes===f.candidate.size_bytes&&tuple.base_sha===(f.kind==="add"?null:f.base.git_blob));
  if(f.path.endsWith(".java")){ok("complete_java_brace_parse:"+f.path,defs(after).length>0);}
 }
 function parsePatch(raw){
  const lines=raw.split("\n"),out=[];let i=0;
  while(i<lines.length&&lines[i]){
   let m=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);if(!m||m[1]!==m[2])throw Error("patch file");let file={path:m[1],hunks:[]};
   if(lines[i]==="new file mode 100644")i++;
   if(!lines[i++].startsWith("--- ")||lines[i++]!=="+++ b/"+file.path)throw Error("patch headers");
   while(i<lines.length&&lines[i].startsWith("@@ ")){
    const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i++]);if(!h)throw Error("hunk header");
    const item={oldStart:+h[1],oldCount:+h[2],newStart:+h[3],newCount:+h[4],ops:[]};
    while(i<lines.length&&/^[ +\-]/.test(lines[i])){item.ops.push({type:lines[i][0],text:lines[i].slice(1)});i++;}
    if(item.ops.filter(x=>x.type!=="+").length!==item.oldCount||item.ops.filter(x=>x.type!=="-").length!==item.newCount)throw Error("hunk count");
    file.hunks.push(item);
   }out.push(file);
  }return out;
 }
 function applyPatch(raw,file,reverse){
  const source=raw===""?[]:raw.slice(0,-1).split("\n"),result=[];let cursor=0;
  for(const h of file.hunks){
   const start=reverse?h.newStart:h.oldStart,n=reverse?h.newCount:h.oldCount,target=start-(n?1:0);
   if(target<cursor)throw Error("overlap");result.push(...source.slice(cursor,target));cursor=target;
   for(const op of h.ops){const type=reverse?(op.type==="+"?"-":op.type==="-"?"+":" "):op.type;
    if(type!=="+"){if(source[cursor++]!==op.text)throw Error("patch context "+file.path);}
    if(type!=="-")result.push(op.text);
   }
  }result.push(...source.slice(cursor));return result.length?result.join("\n")+"\n":"";
 }
 const patches=parsePatch(get("patch"));ok("eleven_patch_files",patches.length===11);ok("twenty_one_unified_hunks",patches.reduce((n,f)=>n+f.hunks.length,0)===21);
 for(const f of patches){const d=deriv.files.find(x=>x.path===f.path),before=d.kind==="add"?"":get("base:"+f.path),after=get("source:"+f.path);ok("unified_whole_forward:"+f.path,applyPatch(before,f,false)===after);ok("unified_whole_reverse:"+f.path,applyPatch(after,f,true)===before);}
 for(const p of binding.protected_complete_definitions){
  const old=get("base:"+p.path),now=get("source:"+p.path);
  const a=defs(old).filter(x=>x.name===p.name)[p.occurrence],b=defs(now).filter(x=>x.name===p.name)[p.occurrence];
  ok("protected_complete_definition:"+p.path+":"+p.name+":"+p.occurrence,a&&b&&a.text===b.text&&sameId(a.text,p.identity));
 }
 ok("forty_seven_protected_complete_definitions",binding.protected_complete_definitions.length===47);
 for(const s of binding.native_source_selections){const raw=get("native:"+s.source_key);ok("primary_literal:"+s.source_key+":"+s.purpose,raw.slice(s.start_utf16,s.start_utf16+s.text.length)===s.text&&sameId(s.text,s.selection_identity)&&sameId(raw,s.source));}
 ok("nineteen_complete_primary_spans",binding.native_source_selections.length===19);
 const dirs=["test_dir","mixin_dir","resource_dir","meta_dir","addon_dir"].flatMap(k=>JSON.parse(get("directory:"+k)));
 for(const f of deriv.files){const row=dirs.find(x=>x.path===f.path);ok("actual_head_narrow_path:"+f.path,f.kind==="add"?!row:row&&row.type==="file"&&row.sha===f.base.git_blob&&row.size===f.base.size_bytes);}
 const root="addon/src/gameTest/java/com/huntersandgates/test/",helper=get("source:"+root+"NativeEntityPromotionObservation.java");
 const road=get("source:"+root+"NativeTransportRecoveryGameTests.java"),oldRoad=get("base:"+root+"NativeTransportRecoveryGameTests.java");
 const residence=get("source:"+root+"NativeSocietyCityLifeGameTests.java"),oldResidence=get("base:"+root+"NativeSocietyCityLifeGameTests.java");
 const oldObserver=get("base:"+root+"NativeEntityReadinessFailureObservation.java"),observer=get("source:"+root+"NativeEntityReadinessFailureObservation.java");
 const method=(raw,name)=>{const rows=defs(raw).filter(x=>x.name===name);if(rows.length!==1)throw Error("single method "+name);return rows[0].text;};
 for(const [label,a,b]of [["roadside",oldRoad,road],["residence",oldResidence,residence]]){
  for(const token of ["areEntitiesLoaded(","isPositionEntityTicking(","setChunkForced(","helper.onEachTick(","helper.assertTrue(","helper.succeed(","helper.fail("])ok("original_callsite_count:"+label+":"+token,count(a,token)===count(b,token));
  const annotations=raw=>[...raw.matchAll(/@GameTest\([^)]*\)/g)].map(m=>m[0]);
  ok("all_original_GameTest_annotations:"+label,JSON.stringify(annotations(a))===JSON.stringify(annotations(b)));
 }
 ok("roadside_original_180_bound",road.includes("if (++readyTicks[0] >= 180)")&&road.includes('helper.fail("Native recovery fixture entity chunks did not become ready");'));
 ok("residence_original_240_bound",residence.includes("boolean withinOriginalBound=++ticks[0]<240;")&&residence.includes('helper.assertTrue(withinOriginalBound,"The explicit residence fixture must finish native entity IO and enter ticking status");'));
 const rb=method(road,"entityChunksReady"),res=method(residence,"whenResidenceReady");
 for(const [name,b]of [["roadside",rb],["residence",res]]){
  const a=b.indexOf("boolean loaded"),guard=b.indexOf("if (!loaded)")<0?b.indexOf("if(!loaded)"):b.indexOf("if (!loaded)"),t=b.indexOf("boolean ticking");
  ok("original_loaded_short_circuit_before_ticking:"+name,a>=0&&a<guard&&guard<t&&b.includes("return ticking;"));
  ok("original_primitive_values_only:"+name,b.includes("loaded = level.areEntitiesLoaded(key)")||b.includes("loaded=fixture.level.areEntitiesLoaded(key)"));
  ok("guarded_loaded_and_ticking_hooks:"+name,b.includes("catch (Throwable ignored)")||b.includes("catch(Throwable ignored)"));
 }
 ok("road_arm_precedes_only_original_construction",road.indexOf('arm(helper, "roadside-recovery")')<road.indexOf("fixture = new Fixture(helper)")&&count(road,"fixture = new Fixture(helper)")===1);
 ok("road_original_footprint_watched_before_force",road.indexOf("constructionWatched(level, chunks)")<road.indexOf("level.setChunkForced(position.x, position.z, true)"));
 ok("residence_other_caller_null",residence.includes("whenResidenceReady(helper,null,(fixture,observer)->"));
 ok("residence_arm_only_hidden",residence.includes('arm(helper,"residence")')&&count(residence,"NativeEntityPromotionObservation.arm(")===1);
 ok("residence_only_existing_new_force",residence.includes("if(!fixture.level.getForcedChunks().contains(key)){")&&residence.indexOf("NativeEntityPromotionObservation.watch(promotion,fixture.level,key)")<residence.indexOf("fixture.level.setChunkForced(x,z,true);forced.add(chunk);"));
 for(const token of ["holder.getEntityTickingChunkFuture()","holder.getTickingChunkFuture()","holder.getFullChunkFuture()","map.getVisibleChunkIfPresent(key)","method.invoke(map, key)"])ok("old_observer_original_read_count:"+token,count(observer,token)===count(oldObserver,token));
 ok("old_future_label_conversion_exact",method(observer,"future")===method(oldObserver,"future"));
 ok("old_observer_fields_preserved",JSON.stringify([...oldObserver.matchAll(/(?:row|report)\.put\("([^"]+)"/g)].map(m=>m[1]))===JSON.stringify([...observer.matchAll(/(?:row|report)\.put\("([^"]+)"/g)].map(m=>m[1])));
 ok("old_observer_same_128KiB_cap",observer.includes("MAX_BYTES = 128 * 1024;")&&count(observer,"MAX_BYTES")===count(oldObserver,"MAX_BYTES"));
 ok("old_returned_future_and_label_passthrough",observer.includes("var entityFuture = holder.getEntityTickingChunkFuture();")&&observer.includes("String entityState = future(entityFuture);")&&observer.includes("visibleHolder(helper, key, visible, holder, entityFuture, entityState)"));
 ok("no_native_work_or_future_result_reads_in_helper",!/\.(?:getNow|join|complete|cancel|then[A-Z]\w*|getChunk\w*|setChunkForced|addListener|schedule[A-Z]\w*)\s*\(/.test(helper));
 const state=method(helper,"state");
 for(const token of [".isDone()",".isCancelled()",".isCompletedExceptionally()"])ok("single_terminal_flag_read:"+token,count(state,token)===1&&count(helper,token)===1);
 ok("identity_deduplicated_terminal_state",method(helper,"futureId").includes("Integer prior = ids.get(future);")&&method(helper,"futureId").includes("if (prior != null) return prior;"));
 const visible=method(helper,"visibleHolder");
 for(const token of ["scope.helper != helper","scope.info != helper.testInfo","found.firstFalse.longValue() != key","chain.holder != holder","chain.entity != future","chain.map != found.map || !chain.assigned"])ok("terminal_reference_gate:"+token,visible.includes(token));
 ok("no_snapshot_before_reference_match",visible.indexOf("if (unavailable != null)")<visible.indexOf('snapshot.put("chain", snapshot(chain))'));
 ok("no_coordinate_or_identity_hash_equality_ownership",!helper.includes("identity(holder) ==")&&!helper.includes("holderIdentity =="));
 for(const [label,token]of [["scope cap","MAX_SCOPES = 2"],["key cap","MAX_KEYS = 64"],["frame cap","MAX_FRAMES = 2"],["input cap","MAX_INPUTS = 25"],["state cap","MAX_STATES = 30"],["byte cap","MAX_BYTES = 32768"],["text cap","MAX_TEXT = 160"]])ok(label,helper.includes(token));
 for(const token of ["new Chain[MAX_FRAMES]","scope.keys.size() >= MAX_KEYS","scope.ownedFrames >= MAX_FRAMES","chain.children.size() >= MAX_INPUTS","values.size() > MAX_INPUTS","ids.size() >= MAX_STATES"])ok("bounded_reference_storage:"+token,helper.includes(token));
 ok("field_assignment_requires_original_return_reference",method(helper,"assigned").includes("test.factoryReturned && test.map == map && test.holder == holder && test.entity == value && value != null"));
 ok("original_sequence_list_association_requires_25",helper.includes("chain.lookups == MAX_INPUTS && chain.statuses == MAX_INPUTS")&&helper.includes("chain.children.size() == MAX_INPUTS && chain.inputs.size() == MAX_INPUTS"));
 ok("child_holder_references_released_on_range_exit",method(helper,"endRange").includes("for (Child child : chain.children) child.holder = null;"));
 for(const token of ["CALL.remove()","CALL.set(frame.previous)","frame.chain = null; frame.previous = null","CONSTRUCTION.remove()","CONSTRUCTION.set(token.previous)","token.scope = null; token.previous = null"])ok("scope_restoration:"+token,helper.includes(token));
 ok("all_begin_failure_paths_mask",helper.includes("maskAfterError(1, token)")&&helper.includes("maskAfterError(2, null)")&&helper.includes("maskAfterError(3, null)"));
 const finish=method(helper,"finish");ok("close_before_serialization",finish.indexOf("scope.open = false;")<finish.indexOf("scope.helper = null;")&&finish.indexOf("scope.helper = null;")<finish.indexOf("write(report, fixture, origin)"));
 for(const token of ["scope.helper = null","scope.info = null","scope.level = null","scope.map = null","scope.thread = null","scope.keys.clear()","scope.candidates[i] = null"])ok("native_reference_cleanup:"+token,finish.includes(token));
 ok("finish_no_future_poll",!/\.(?:isDone|isCancelled|isCompletedExceptionally|getNow|join)\(/.test(finish));
 ok("same_uploaded_sidecar_directory",method(helper,"write").includes('cwd.getParent().resolve("modern-native-evidence")'));
 ok("whole_output_guard_before_write",method(helper,"write").indexOf("bytes.length > MAX_BYTES")<method(helper,"write").indexOf("Files.write("));
 ok("known_current_working_directory_profiles",helper.includes('case "gametest-world" -> "full"')&&helper.includes('case "gametest-without-society" -> "without-society"'));
 const mm=get("source:"+root+"mixin/NativeEntityPromotionChunkMapMixin.java"),hm=get("source:"+root+"mixin/NativeEntityPromotionChunkHolderMixin.java"),fm=get("source:"+root+"mixin/NativeEntityPromotionFinishMixin.java");
 const forwards=[["huntersgates$entityPromotion","original.call(holder)"],["huntersgates$entityRange","original.call(holder, radius, status)"],["huntersgates$originalDependencyHolder","original.call(map, key)"],["huntersgates$originalDependencyStatus","original.call(function, distance)"],["huntersgates$originalDependencyList","original.call(values)"],["huntersgates$originalPromotion","original.call(map, future, executor, status)"],["huntersgates$originalConfirmationDelivery","original.call(receiver, action, executor)"]];
 for(const [name,call]of forwards){const body=method(mm+hm,name);ok("single_original_forward:"+name,count(body,"original.call(")===1&&body.includes(call)&&body.includes("finally")&&body.includes("catch (Throwable ignored) {}"));ok("normal_return_recorded_after_original:"+name,body.indexOf(call)<body.indexOf("returned = true;"));}
 ok("all_seven_original_forward_handlers",count(mm+hm,"original.call(")===7);
 ok("actual_two_field_writes_observed",hm.includes("opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), require = 2, allow = 2")&&hm.includes("assigned(map, (ChunkHolder)(Object)this, entityTickingChunkFuture)"));
 ok("noncancellable_finish_head",fm.includes('at = @At("HEAD"), require = 1, allow = 1')&&!fm.includes("cancellable")&&!fm.includes("setReturnValue"));
 const chunkMap=get("native:ChunkMap"),holder=get("native:ChunkHolder");
 const range=method(chunkMap,"getChunkRangeFuture"),promotion=method(holder,"scheduleFullChunkPromotion"),updates=method(holder,"updateFutures");
 ok("native_range_lookup_one_site",count(range,"this.getUpdatingChunkIfPresent(")===1);
 ok("native_range_mapper_two_sites",count(range,"p_282923_.apply(")===2);
 ok("native_range_sequence_one_site",count(range,"Util.sequence(list)")===1);
 ok("native_entity_assignment_two_sites",count(updates,"this.entityTickingChunkFuture = ")===2);
 ok("native_confirmation_one_thenRunAsync_site",count(promotion,".thenRunAsync(")===1);
 ok("original_radius_two_full_inputs",method(chunkMap,"prepareEntityTickingChunk").includes("this.getChunkRangeFuture(p_281455_, 2, p_329942_ -> ChunkStatus.FULL)"));
 for(const methodName of ["require","expect","allow"])ok("pinned_WrapMethod_field:"+methodName,get("wrap_method_api").includes("int "+methodName+"() default"));
 const build=get("source:addon/build.gradle"),oldBuild=get("base:addon/build.gradle");
 const line="            systemProperty 'huntersgates.nativeEntityPromotionObservation', providers.gradleProperty('nativeEntityPromotionObservation').getOrElse('false')";
 ok("only_default_off_build_append",build.replace("\n"+line,"")===oldBuild&&count(build,line)===1);
 const toml=get("source:addon/src/gameTest/resources/META-INF/neoforge.mods.toml"),oldToml=get("base:addon/src/gameTest/resources/META-INF/neoforge.mods.toml");
 const append='\n[[mixins]]\nconfig="huntersgates.game_test.entity_promotion_observation.mixins.json"\n';
 ok("only_config_TOML_append",toml===oldToml+append);
 const plugin=get("source:"+root+"mixin/NativeEntityPromotionPlugin.java"),config=JSON.parse(get("source:addon/src/gameTest/resources/huntersgates.game_test.entity_promotion_observation.mixins.json"));
 ok("plugin_and_helper_same_default_off_property",plugin.includes('Boolean.getBoolean("huntersgates.nativeEntityPromotionObservation")')&&helper.includes('PROPERTY = "huntersgates.nativeEntityPromotionObservation"'));
 ok("only_three_new_mixins",JSON.stringify(config.mixins)===JSON.stringify(["NativeEntityPromotionChunkMapMixin","NativeEntityPromotionChunkHolderMixin","NativeEntityPromotionFinishMixin"]));
 const replayProjection=new Function("return "+get("projection_script"))()(hash);
 ok("projection_complete_generator_replay",replayProjection.normal===get("projection_normal")&&replayProjection.errors===get("projection_error")&&replayProjection.escaped===get("projection_escaped"));
 const projected=JSON.parse(get("projection_normal")),projectionError=JSON.parse(get("projection_error"));
 const projectedChain=projected.current_chain_snapshot.chain;
 for(const key of [...method(helper,"snapshot").matchAll(/row\.put\("([^"]+)"/g)].map(m=>m[1]))ok("projection_full_chain_field:"+key,Object.hasOwn(projectedChain,key));
 for(const key of [...finish.matchAll(/report\.put\("([^"]+)"/g)].map(m=>m[1]))ok("projection_full_top_field:"+key,Object.hasOwn(projected,key));
 for(const key of [...method(helper,"futureId").matchAll(/row\.put\("([^"]+)"/g)].map(m=>m[1]))ok("projection_future_state_union:"+key,Object.hasOwn(projectionError.current_chain_snapshot.chain.unique_future_states[0],key));
 ok("projection_all_declared_caps",projected.authored_key_coverage.length===64&&projectedChain.actual_sequence_inputs.length===25&&projectedChain.actual_lookup_status_prefix.length===25&&projectedChain.unique_future_states.length===30);
 const sizes={normal:hash.identity(get("projection_normal")).size_bytes,all_error_ascii:hash.identity(get("projection_error")).size_bytes,escaping:hash.identity(get("projection_escaped")).size_bytes};
 ok("whole_populated_ascii_projection_fits",sizes.normal===29235&&sizes.normal<=32768);
 ok("max_error_and_escape_refusal_remains_explicit",sizes.all_error_ascii===34335&&sizes.escaping===59135&&sizes.all_error_ascii>32768&&sizes.escaping>32768);
 return {kind:"native_entity_promotion_source_static_proof_v1",passed:checks.length,failed:0,checks,summary:{files:11,indexed_spans:28,unified_hunks:21,protected_definitions:47,primary_spans:19,original_forward_handlers:7,projection_bytes:sizes,no_java_native_runtime_or_factory_execution:true,installed_application_pending:true,shared_composition_pending:true}};
})