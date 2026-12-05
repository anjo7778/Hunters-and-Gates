function verifyArsenal(inputs,G){
 const project=function project(helper){
 const text="X".repeat(128),context="C".repeat(48),n="9223372036854775807",d="-1.7976931348623157E308",seq=n;
 const state=()=>({phase:context,last_cast_context:context,completed_outcomes:"-2147483648",game_test_tick:n,game_time:n,server_tick:"-2147483648",nano:"-9223372036854775808",body_tick:"-2147483648",health:d,alive:false,removed:false,removal_reason:"UNLOADED_WITH_PLAYER",same_level_reference:false,position:[d,d,d]});
 const entity=()=>({same_original_body:false,class:text,uuid:"f".repeat(36),entity_id:"-2147483648"});
 const base=(kind,i)=>({sequence:seq,kind,kind_entry:n,phase:context,last_cast_context:context,completed_outcomes:"-2147483648"});
 const death=i=>({...base("server_player_die",i),before:state(),source:{class:text,message_id:text,direct:entity(),causing:entity()},normal_return:false,completion:"active_at_scope_close",after:state(),event_call_entries:n,event_normal_returns:n,event_abrupt:n,event_canceled_returns:n,event_uncanceled_returns:n,first_event_canceled_return:false,last_event_canceled_return:false,source_reference_bound:false});
 const removal=i=>({...base("entity_set_removed",i),supplied_reason:"UNLOADED_WITH_PLAYER",prior_stored_reason:"UNLOADED_WITH_PLAYER",actual_stored_reason:"UNLOADED_WITH_PLAYER",null_to_nonnull:false,normal_return:false,completion:"active_at_scope_close",before:state(),after:state(),within_death_sequence:n});
 const counts={};for(const m of helper.matchAll(/counts\.put\("([^"]+)",/g))counts[m[1]]=m[1]==="counter_overflow"?false:n;
 const row={schema:1,kind:"arsenal_player_lifecycle_observation_v1",source_commit:text,enabled:false,close_reason:context,original_body:{uuid:"f".repeat(36),entity_id:"-2147483648",class:text,dimension:text},original_test_timeout_ticks:25000,original_outcome_delay_ticks:110,original_quiet_delay_ticks:590,setup_ticks_before_arm:61};
 for(const k of ["pre_arm_history","state_scope","event_scope","removal_scope","cleanup_scope"]){const m=helper.match(new RegExp('row\\.put\\("'+k+'","([^"]*)"\\)'));if(!m)throw new Error(k);row[k]=m[1];}
 Object.assign(row,{initial:state(),first_callback_observed_unwell:state(),latest_captured_cast_entry:state(),terminal_before_cleanup:state(),counts,death_records:Array.from({length:5},(_,i)=>death(i)),removal_records:Array.from({length:2},(_,i)=>removal(i)),death_retained:n,death_details_not_retained:n,removal_retained:n,removal_details_not_retained:n,first_death_sequence:n,first_uncanceled_event_sequence:n,first_unwell_normal_return_sequence:n,first_abrupt_death_sequence:n,first_actual_removal_sequence:n,first_death_stack:Array(16).fill(text),death_stack_attempted:false,death_stack_available:false,death_stack_more:false,death_stack_truncated_frames:"-2147483648",first_actual_removal_stack:Array(16).fill(text),removal_stack_attempted:false,removal_stack_available:false,removal_stack_more:false,removal_stack_truncated_frames:"-2147483648",limits:{utf8_bytes:32768,line_chars:512,call_capture_per_kind:64,boundary_reads:80000,cast_entries:128,stack_frames:16,text_chars:128,context_chars:48}});
 for(const k of ["capture_scope","not_observed_scope"]){const m=helper.match(new RegExp('row\\.put\\("'+k+'","([^"]*)"\\)'));if(!m)throw new Error(k);row[k]=m[1];}
 return {row,text:JSON.stringify(row,null,2)+"\n"};
};
 const checks=[];
 function ok(name,condition){if(!condition)throw new Error("CHECK FAILED: "+name);checks.push(name);}
 const by={};for(const x of inputs){ok("unique input "+x.key,!by[x.key]);by[x.key]=x.content;const a=G.identity(x.content);for(const k of ["size_bytes","sha256","git_blob"])ok(x.key+" full "+k,a[k]===x.identity[k]);}
 const get=k=>{ok("present "+k,typeof by[k]==="string");return by[k];};
 const deriv=JSON.parse(get("derivation")),manifest=JSON.parse(get("manifest")),map=JSON.parse(get("source_map"));
 ok("exact source parent",deriv.source_parent==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5");
 ok("three replacements and six additions",deriv.files.length===9&&deriv.files.filter(f=>f.base!==null).length===3);
 ok("exact eighteen sequential spans",deriv.files.reduce((n,f)=>n+f.edits.length,0)===18);
 const baseKeys={fixture:"source_fixture",build:"source_build_base",toml:"source_toml"};
 const originals={},candidates={},fileInfos={};
 for(const f of deriv.files){
  const base=f.base?get(baseKeys[f.role]):"",candidate=get("new_"+f.role);originals[f.path]=base;candidates[f.path]=candidate;fileInfos[f.role]={path:f.path,base,candidate};
  if(f.base)ok("base identity "+f.role,JSON.stringify(G.identity(base))===JSON.stringify(f.base));
  ok("candidate identity "+f.role,JSON.stringify(G.identity(candidate))===JSON.stringify(f.candidate));
  let v=base;
  for(let i=0;i<f.edits.length;i++){const e=f.edits[i];ok(f.role+" indexed forward slice "+i,v.slice(e.at,e.at+e.before.length)===e.before);v=v.slice(0,e.at)+e.after+v.slice(e.at+e.before.length);}
  ok(f.role+" complete indexed forward",v===candidate);
  for(let i=f.edits.length-1;i>=0;i--){const e=f.edits[i];ok(f.role+" indexed reverse slice "+i,v.slice(e.at,e.at+e.after.length)===e.after);v=v.slice(0,e.at)+e.before+v.slice(e.at+e.after.length);}
  ok(f.role+" complete indexed reverse",v===base);
  const m=map.files.find(x=>x.path===f.path);ok(f.role+" complete source-map tuple",!!m&&m.mode==="100644"&&m.type==="blob"&&m.sha===f.candidate.git_blob&&m.size===f.candidate.size_bytes&&m.sha256===f.candidate.sha256);
 }
 function applyPatch(patch,sources,reverse){
  const blocks=patch.split(/(?=^diff --git )/m).filter(Boolean),out={};let hunks=0;
  for(const block of blocks){
   const lines=block.split("\n");ok("patch terminal LF",lines.pop()==="");
   const head=lines[0].match(/^diff --git a\/(.+) b\/(.+)$/);ok("patch path identity",!!head&&head[1]===head[2]);const path=head[1];
   ok("patch expected unique path "+path,Object.hasOwn(sources,path)&&!Object.hasOwn(out,path));
   const src=sources[path],sourceLines=src?src.slice(0,-1).split("\n"):[];ok("patch full LF source",!src||src.endsWith("\n"));
   let cursor=0,output=[],i=1;
   while(i<lines.length&&!lines[i].startsWith("@@ ")){ok("allowed patch metadata",/^(?:new file mode 100644|--- (?:a\/|\/dev\/null)|\+\+\+ b\/)/.test(lines[i]));i++;}
   while(i<lines.length){
    const h=lines[i++].match(/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/);ok("unified hunk header",!!h);hunks++;
    const oldStart=Number(h[1]),oldCount=Number(h[2]),newStart=Number(h[3]),newCount=Number(h[4]),before=[],after=[];
    while(i<lines.length&&!lines[i].startsWith("@@ ")){const l=lines[i++];ok("unified legal line",/^[ +\-]/.test(l));if(l[0]!=="+")before.push(l.slice(1));if(l[0]!=="-")after.push(l.slice(1));}
    ok("hunk old count",before.length===oldCount);ok("hunk new count",after.length===newCount);
    const from=reverse?after:before,to=reverse?before:after,start=reverse?newStart:oldStart,count=reverse?newCount:oldCount,at=count?start-1:start;
    ok("ordered hunk position",at>=cursor&&at<=sourceLines.length);
    output.push(...sourceLines.slice(cursor,at));
    for(let j=0;j<from.length;j++)ok("unified exact source line "+path+" "+(at+j),sourceLines[at+j]===from[j]);
    output.push(...to);cursor=at+from.length;
   }
   output.push(...sourceLines.slice(cursor));out[path]=output.length?output.join("\n")+"\n":"";
  }
  ok("twelve unified hunks",hunks===12);return out;
 }
 const patch=get("patch"),forward=applyPatch(patch,originals,false),reverse=applyPatch(patch,candidates,true);
 ok("all nine patch files",Object.keys(forward).length===9&&Object.keys(reverse).length===9);
 for(const f of deriv.files){ok(f.role+" full unified forward",forward[f.path]===candidates[f.path]);ok(f.role+" full unified reverse",reverse[f.path]===originals[f.path]);}
 const fixture=get("new_fixture"),old=get("source_fixture"),helper=get("new_helper"),death=get("new_death_mixin"),removal=get("new_removal_mixin"),finish=get("new_finish_mixin"),build=get("new_build"),toml=get("new_toml"),plugin=get("new_plugin"),config=JSON.parse(get("new_config"));
 function count(s,needle){return s.split(needle).length-1;}
 function body(s,signature){
  const start=s.indexOf(signature);ok("unique Java signature "+signature,start>=0&&s.indexOf(signature,start+1)<0);
  const open=s.indexOf("{",start);let depth=0,mode="",escape=false;
  for(let i=open;i<s.length;i++){const c=s[i],n=s[i+1];
   if(mode==="line"){if(c==="\n")mode="";continue;}
   if(mode==="block"){if(c==="*"&&n==="/"){mode="";i++;}continue;}
   if(mode==="string"||mode==="char"){if(escape){escape=false;continue;}if(c==="\\"){escape=true;continue;}if((mode==="string"&&c==='"')||(mode==="char"&&c==="'"))mode="";continue;}
   if(c==="/"&&n==="/"){mode="line";i++;continue;}if(c==="/"&&n==="*"){mode="block";i++;continue;}
   if(c==='"'){mode="string";continue;}if(c==="'"){mode="char";continue;}
   if(c==="{")depth++;else if(c==="}"&&--depth===0)return s.slice(start,i+1);
  }throw Error("unclosed Java body "+signature);
 }
 const protectedSignatures=["Trial(GameTestHelper h)","FamilyProgress progress()","void reserve()","void opponent()","void arrow()"];
 for(const sig of protectedSignatures)ok("complete original protected fixture body "+sig,body(fixture,sig)===body(old,sig));
 for(const token of ["fixture.player.tick();","fixture.player.doTick();","HunterAbilityRegistry.cast(fixture.player,skill.name())","h.onEachTick(","h.runAfterDelay(","h.assertTrue(","h.succeed()","fixture.player.setPos(","fixture.player.setDeltaMovement(","fixture.player.invulnerableTime=0","fixture.player.hurt(","PowerCombat.clear(","witness.discard()","fixture.close()"])
  ok("unchanged original fixture occurrence count "+token,count(fixture,token)===count(old,token));
 for(const literal of [
 'timeoutTicks=25000','later(110,this::verifyOutcome)','else later(590,this::next)',
 'boolean nativeCastReturned=HunterAbilityRegistry.cast(fixture.player,skill.name());',
 'boolean nativeCooldown=AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id);',
 'boolean paid=nativeCooldown&&(checkedMana=HunterMana.current(fixture.player))==before-(checkedCost=HunterMana.cost(fixture.player,skill.cost()));',
 'finally {h.assertTrue(paid,originalMessage);}',
 'catch(RuntimeException|Error failure){close();throw failure;}'
 ])ok("preserved exact original literal "+literal,old.includes(literal)&&fixture.includes(literal));
 const originalMessage=old.split("\n").find(x=>x.includes('String originalMessage='));ok("whole original failure message line",fixture.split("\n").includes(originalMessage));
 ok("original setup returns before arm before power assignment",fixture.includes("fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);armObservation();PowerProfiles.assignForTest"));
 ok("original tick then doTick order with boundary-only calls",fixture.includes('observe("tick_entry",null);fixture.player.tick();observe("tick_return_doTick_entry",null);fixture.player.doTick();observe("doTick_return",null);'));
 ok("cleanup starts only after observer close",fixture.includes("void close(){if(closed)return;closed=true;closeObservation();if(witness!=null)witness.discard();if(fixture!=null){PowerCombat.clear(fixture.player);fixture.close();}}"));
 for(const sig of ["void armObservation()","void observe(String phase,String ability)","void closeObservation()"])ok("fixture bridge outer Throwable guard "+sig,body(fixture,sig).includes("catch(Throwable ignored){}"));
 ok("close bridge drops fixture token",body(fixture,"void closeObservation()").includes("finally{lifecycleObservation=null;}"));
 const dm=body(death,"private void huntersgates$arsenalDeath"),de=body(death,"private boolean huntersgates$arsenalDeathEvent"),rm=body(removal,"private void huntersgates$arsenalRemoval"),fm=body(finish,"private void huntersgates$arsenalTestFinished");
 ok("original die once actual source",count(dm,"original.call(")===1&&dm.includes("try{original.call(source);returned=true;}"));
 ok("die finally observer cannot mask original",dm.includes("finally{try{ArsenalPlayerLifecycleObservation.endDeath(token,returned);}catch(Throwable ignored){}}"));
 ok("die begin observer cannot skip original",dm.includes("try{token=ArsenalPlayerLifecycleObservation.beginDeath((ServerPlayer)(Object)this,source);}catch(Throwable ignored){}"));
 ok("original event once actual args and Boolean",count(de,"original.call(")===1&&de.includes("try{canceled=original.call(entity,source);returned=true;return canceled;}"));
 ok("event finally preserves abrupt and returned Boolean",de.includes("finally{try{ArsenalPlayerLifecycleObservation.endDeathEvent(token,returned,canceled);}catch(Throwable ignored){}}"));
 ok("original removal once actual reason",count(rm,"original.call(")===1&&rm.includes("try{original.call(reason);returned=true;}"));
 ok("actual removal field before and after original",rm.includes("beginRemoval((Entity)(Object)this,reason,this.removalReason)")&&rm.includes("endRemoval(token,this.removalReason,returned)"));
 ok("removal finally observer cannot mask original",rm.includes("finally{try{ArsenalPlayerLifecycleObservation.endRemoval(token,this.removalReason,returned);}catch(Throwable ignored){}}"));
 ok("removal exact shadow field",removal.includes("@Shadow private Entity.RemovalReason removalReason;"));
 ok("noncanceling original finish RETURN",finish.includes('@Inject(method="finish()V",at=@At("RETURN"),require=1,allow=1)')&&!finish.includes("cancellable"));
 ok("finish exact receiver observer guard",fm.includes("try{ArsenalPlayerLifecycleObservation.testFinished((GameTestInfo)(Object)this);}catch(Throwable ignored){}"));
 const descriptor="die(Lnet/minecraft/world/damagesource/DamageSource;)V";
 ok("whole die method and event exact method selector",count(death,descriptor)===2);
 ok("exact event invocation descriptor",death.includes('target="Lnet/neoforged/neoforge/common/CommonHooks;onLivingDeath(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)Z",remap=false'));
 ok("exact removal descriptor",removal.includes('method="setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"'));
 ok("all four source-bound hook counts fail closed",count(death,"require=1,allow=1")===2&&count(removal,"require=1,allow=1")===1&&count(finish,"require=1,allow=1")===1);
 for(const x of [death,removal,finish])for(const forbidden of ["setReturnValue(","cancel()","catch(RuntimeException","throw new ","addFreshEntity(","runAfterDelay(","getEntitiesOfClass("])ok("hook absence "+forbidden,!x.includes(forbidden));
 const hooks=get("source_common_hooks");
 ok("exact original synchronous public cancellation body",body(hooks,"public static boolean onLivingDeath(LivingEntity entity, DamageSource src)")===
 'public static boolean onLivingDeath(LivingEntity entity, DamageSource src) {\n        return NeoForge.EVENT_BUS.post(new LivingDeathEvent(entity, src)).isCanceled();\n    }');
 const sp=get("source_serverplayer_patch");
 ok("release-linked ServerPlayer die exact public context",sp.includes("     public void die(DamageSource p_9035_) {"));
 ok("release-linked original event invocation",sp.includes("+        if (net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this, p_9035_)) return;"));
 ok("cancelable death event source",get("source_living_death_event").includes("implements ICancellableEvent"));
 const entity=get("source_entity"),nativeRemoval=body(entity,"public final void setRemoved(Entity.RemovalReason p_146876_)");
 for(const literal of ["if (this.removalReason == null)","this.removalReason = p_146876_;","this.levelCallback.onRemove(p_146876_);"])ok("native actual removal field source "+literal,nativeRemoval.includes(literal));
 ok("original removal field exists",entity.includes("private Entity.RemovalReason removalReason;"));
 ok("original public held test identity",get("source_game_test_helper").includes("public final GameTestInfo testInfo;"));
 ok("full original finish body",body(get("source_game_test_info"),"private void finish()").includes("this.done = true;"));
 ok("old fixture setup 61 tick gap",get("source_formation").includes("61")&&helper.includes('row.put("setup_ticks_before_arm",61)'));
 const hChecks=[
 ['one active exact scope','private static volatile Scope active;'],
 ['one per-kind TLS','private static final ThreadLocal<Call> DEATH=new ThreadLocal<>(), REMOVAL=new ThreadLocal<>();'],
 ['exact public test binding','helper=h;test=h.testInfo;actor=p;level=h.getLevel();owner=Thread.currentThread();'],
 ['exact actor reference','s.actor==entity&&valid(s)'],
 ['live active scope','if(s==null||s.closed||active!=s)return false;'],
 ['owner thread','if(s.owner!=Thread.currentThread())'],
 ['actual level','s.actor.level()!=s.level'],
 ['same supplied DamageSource reference','call.source!=source'],
 ['no borrowed nested event','call==null||call.nested!=0||call.nestingOverflow'],
 ['same current death token','DEATH.get()!=call'],
 ['same current removal token','REMOVAL.get()!=call'],
 ['finite death capture','if(s.deathEntries>MAX_CALLS)'],
 ['finite removal capture','if(s.removalEntries>MAX_CALLS)'],
 ['finite boundary reads','if(s.boundaries>MAX_BOUNDARIES)'],
 ['finite cast reads','if(s.castEntries<=MAX_CAST_ENTRIES)'],
 ['clear capture before original cleanup','s.closed=true;active=null;'],
 ['exact original finish identity','s.test==test'],
 ['normal versus abrupt event','}else plus(s,call.row,"event_abrupt");'],
 ['actual cancellation counted separately','canceled?"event_canceled_returns":"event_uncanceled_returns"'],
 ['actual stored transition','boolean transition=call.prior==null&&actual!=null;'],
 ['first true removal transition only','if(transition&&s.firstRemoval==null)'],
 ['first callback unwell label','"first_callback_observed_unwell"'],
 ['pre-arm unknown explicit','"pre_arm_history"'],
 ['incomplete active close explicit','"active_at_scope_close"'],
 ['completion gaps explicit','"death_completion_unobserved"'],
 ['completion gaps explicit removal','"removal_completion_unobserved"'],
 ['nested overflow explicit','call.nestingOverflow=true'],
 ['saturating counters','if(value==Long.MAX_VALUE){s.counterOverflow=true;return value;}'],
 ['actual source refs dropped','call.scope=null;call.source=null;call.row=null;call.prior=null;call.stack=null;'],
 ['held body/test/world refs dropped','s.helper=null;s.test=null;s.actor=null;s.level=null;s.owner=null;'],
 ['stack bound','limit(MAX_FRAMES+1)'],
 ['frame truncation count','if(frame.length()>MAX_TEXT)call.stackTruncated++;'],
 ['byte and line refusal','if(bytes.length>MAX_BYTES||tooLong)'],
 ['explicit unavailable fallback','"unavailable_serialization_bound"'],
 ['sidecar fixed directory','resolve("modern-native-evidence")'],
 ['profile file name','profile+"-arsenal-player-lifecycle-observation.json"'],
 ['LOGGER path','LogUtils.getLogger().info("HG_ARSENAL_PLAYER_LIFECYCLE_BEGIN")'],
 ['no event proof promoted to death','"event_scope"'],
 ['latest within cap qualification','"capture_scope"'],
 ['not observed qualification','"not_observed_scope"']
 ];
 for(const [name,needle] of hChecks)ok("helper "+name,helper.includes(needle));
 for(const forbidden of ["setHealth(","heal(","setPos(","teleport","setDeltaMovement(","setInvulnerable(",".tick();",".doTick();",".hurt(",".die(",".setRemoved(",".discard(","EVENT_BUS.post(","EVENT_BUS.addListener(","runAfterDelay(","onEachTick(","getEntitiesOfClass(","getEntity(","UUID.fromString(",".join(",".getNow(","thenRun","thenAccept","System.out"])
  ok("observer no native mutation/query/callback "+forbidden,!helper.includes(forbidden)||forbidden==="getEntity("&&count(helper,"getEntity(")===1&&helper.includes("source.getEntity()"));
 ok("first/latest retained rows at most5 and2",helper.includes("addUnique(deaths,s.firstDeath);addUnique(deaths,s.firstUncanceled);addUnique(deaths,s.firstDeadReturn);")&&helper.includes("addUnique(deaths,s.firstAbruptDeath);addUnique(deaths,s.latestDeath);")&&helper.includes("addUnique(removals,s.firstRemoval);addUnique(removals,s.latestRemoval);"));
 ok("actual removal provenance before optional state sample",helper.indexOf('call.row.put("actual_stored_reason",reason(actual));')<helper.indexOf("s.firstRemoval=call.row;s.removalStackAttempted=true;")&&helper.indexOf("s.firstRemoval=call.row;s.removalStackAttempted=true;")<helper.indexOf('call.row.put("after",snapshot(s));'));
 ok("separate test-only compile source config",toml.includes('config="huntersgates.game_test.arsenal_player_lifecycle_observation.mixins.json"'));
 ok("default off plugin and helper",plugin.includes('Boolean.getBoolean("huntersgates.arsenalPlayerLifecycleObservation")')&&helper.includes('Boolean.getBoolean("huntersgates.arsenalPlayerLifecycleObservation")'));
 ok("gameTest JVM property explicit",body(build,"gameTestServer {").includes("systemProperty 'huntersgates.arsenalPlayerLifecycleObservation', providers.gradleProperty('arsenalPlayerLifecycleObservation').getOrElse('false')"));
 ok("GameTest source set exact",body(build,"gameTestServer {").includes("sourceSet = sourceSets.gameTest"));
 ok("same GameTest working directory selector",body(build,"gameTestServer {").includes("gameDirectory = layout.buildDirectory.dir(gameTestDirectoryName).get().asFile"));
 ok("no other run gains property",count(build,"huntersgates.arsenalPlayerLifecycleObservation")===1);
 ok("strict same mixin engine config",config.required===true&&config.minVersion==="0.8"&&config.compatibilityLevel==="JAVA_21"&&config.injectors.defaultRequire===1);
 ok("exact three hooks only",JSON.stringify(config.mixins)===JSON.stringify(["ArsenalPlayerDeathObservationMixin","ArsenalPlayerRemovalObservationMixin","ArsenalPlayerTestFinishObservationMixin"]));
 ok("plugin maps exact new class",config.plugin==="com.huntersandgates.test.mixin.ArsenalPlayerLifecycleObservationPlugin");
 for(const f of deriv.files){if(f.role==="build")continue;const dir=f.path.slice(0,f.path.lastIndexOf("/")),key=dir.endsWith("/gametest")?"metadata_fixture_dir":dir.endsWith("/test/mixin")?"metadata_mixin_dir":dir.endsWith("/META-INF")?"metadata_toml_dir":"metadata_resource_dir";const rows=JSON.parse(get(key));const found=rows.find(x=>x.path===f.path);if(f.base)ok("actual parent source tuple "+f.role,!!found&&found.type==="file"&&found.sha===f.base.git_blob&&found.size===f.base.size_bytes);else ok("new source path absent "+f.role,!found);}
 ok("frozen manifest has no runtime identity",manifest.ready===false&&manifest.candidate===null&&manifest.tree===null&&manifest.run===null&&manifest.job===null&&manifest.native_execution===false);

 const projected=project(helper),projectionText=get("projection"),pr=projected.row;
 ok("complete projection byte-identical",projected.text===projectionText);
 ok("complete projection plain ASCII",/^[\x00-\x7f]*$/.test(projectionText));
 ok("complete projection 31988B",G.identity(projectionText).size_bytes===31988);
 ok("complete projection under unchanged32KiB",G.identity(projectionText).size_bytes<=32768);
 ok("complete projection maximum line153",Math.max(...projectionText.split("\n").map(x=>x.length))===153);
 ok("complete projection under unchanged512line",projectionText.split("\n").every(x=>x.length<=512));
 function keysOf(s,receiver){return [...new Set([...s.matchAll(new RegExp(receiver+'\\.put\\("([^"]+)",',"g"))].map(m=>m[1]))].sort();}
 function keyEq(name,a,b){ok(name,JSON.stringify([...new Set(a)].sort())===JSON.stringify(Object.keys(b).sort()));}
 keyEq("projection whole report field union",keysOf(body(helper,"private static Map<String,Object> report("),"row"),pr);
 keyEq("projection all counter fields",keysOf(body(helper,"private static Map<String,Object> report("),"counts"),pr.counts);
 const stateKeys=keysOf(body(helper,"private static Map<String,Object> snapshot("),"row");
 for(const k of ["initial","first_callback_observed_unwell","latest_captured_cast_entry","terminal_before_cleanup"])keyEq("projection full retained state "+k,stateKeys,pr[k]);
 const baseKeysProjection=keysOf(body(helper,"private static Map<String,Object> baseRow("),"row");
 const deathKeys=[...baseKeysProjection,...keysOf(body(helper,"public static Object beginDeath("),"row")];
 const removalKeys=[...baseKeysProjection,...keysOf(body(helper,"public static Object beginRemoval("),"row")];
 ok("projection has all five possible distinct death records",pr.death_records.length===5);
 ok("projection has both possible distinct removal records",pr.removal_records.length===2);
 for(let i=0;i<pr.death_records.length;i++){
  const r=pr.death_records[i];keyEq("complete death field union "+i,deathKeys,r);
  for(const k of ["before","after"])keyEq("death state field union "+i+k,stateKeys,r[k]);
  keyEq("actual supplied source full field union "+i,keysOf(body(helper,"private static Map<String,Object> sourceFacts("),"row"),r.source);
  for(const k of ["direct","causing"])keyEq("actual supplied cause entity full scalar field union "+i+k,keysOf(body(helper,"private static Map<String,Object> causeEntity("),"row"),r.source[k]);
 }
 for(let i=0;i<pr.removal_records.length;i++){
  const r=pr.removal_records[i];keyEq("complete removal field union "+i,removalKeys,r);
  for(const k of ["before","after"])keyEq("removal state field union "+i+k,stateKeys,r[k]);
 }
 ok("projection both sixteen-frame stacks",pr.first_death_stack.length===16&&pr.first_actual_removal_stack.length===16);
 ok("projection all stack frames maximum128",pr.first_death_stack.every(s=>s.length===128)&&pr.first_actual_removal_stack.every(s=>s.length===128));
 ok("projection source and context caps",pr.death_records.every(r=>r.phase.length===48&&r.last_cast_context.length===48&&r.source.message_id.length===128));
 ok("runtime caps exact",helper.includes("MAX_BYTES=32*1024, MAX_LINE=512, MAX_TEXT=128, MAX_CONTEXT=48")&&helper.includes("MAX_CALLS=64, MAX_BOUNDARIES=80000, MAX_CAST_ENTRIES=128, MAX_FRAMES=16"));
 const fallback={schema:1,kind:"arsenal_player_lifecycle_observation_v1",status:"unavailable_serialization_bound",actual_utf8_bytes:"2147483647",max_utf8_bytes:32768,line_bound_exceeded:false,scope:"Complete lifecycle history unavailable; no death/removal absence or acceptance claim"};
 keyEq("fallback complete field union",keysOf(body(helper,"private static void emit("),"fallback"),fallback);
 const fallbackText=JSON.stringify(fallback,null,2)+"\n";
 ok("fallback itself bounded",G.identity(fallbackText).size_bytes<=32768&&fallbackText.split("\n").every(s=>s.length<=512));

 return {projection:{size_bytes:31988,max_line_chars:153,retained_death_records:5,retained_removal_records:2,retained_body_states:4,stacks:2,frames_per_stack:16,scope:"Plain ASCII field union with maximum bounded strings and conservatively quoted scalar widths; arbitrary escaping or Unicode may trigger authoritative runtime unavailable fallback."},schema:1,kind:"arsenal_lifecycle_full_static_author_proof",status:"PASS_WITHOUT_NATIVE_EXECUTION",checks:checks.length,checks_passed:checks,inputs:inputs.map(x=>({key:x.key,...x.identity})),source_files:deriv.files.map(f=>({role:f.role,path:f.path,base:f.base,candidate:f.candidate})),indexed_spans:18,unified_hunks:12,exact_protected_fixture_bodies:protectedSignatures.length,source_limits:["Current regenerated Entity/Player sources are not individually historical or installed-bytecode equivalence.","Official release-linked ServerPlayer patch/public event source is not installed-JAR equality.","No JVM/compiler/Mixin/Gradle/producer/parser/original acquisition was executed by this checker."]};
}