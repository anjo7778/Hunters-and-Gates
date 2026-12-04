(function verifySlowTickObservation(inputs) {
 const checks=[]; function test(name,body){try{if(body()!==true)throw Error("false");checks.push({name,pass:true});}catch(e){checks.push({name,pass:false,error:String(e)});}}
 const {helper,probe,base,mixin,applyPatch,patch,replacements}=inputs;
 let reversed=probe;for(const edit of [...replacements].reverse()){if(reversed.split(edit.after).length!==2)throw Error("nonunique reverse");reversed=reversed.replace(edit.after,edit.before);}
 test("all_five_probe_edits_reverse_to_complete_original",()=>reversed===base&&replacements.length===5);
 test("four_unified_probe_hunks_reconstruct_both_directions",()=>{
  const path="addon/src/clientTest/java/com/huntersandgates/test/client/ModernRuntimeCostProbe.java";
  const f=applyPatch(base,patch,path),r=applyPatch(probe,patch,path,true);
  return f.text===probe&&r.text===base&&f.hunks===4;
 });
 test("original_tick_lifecycle_descriptor_is_unchanged",()=>mixin.includes('tickServer(Ljava/util/function/BooleanSupplier;)V')&&mixin.includes('@At("HEAD")')&&mixin.includes('@At("RETURN")')&&!mixin.includes("ModernSlowTickObservation"));
 test("original_elapsed_timestamp_precedes_sampler_clear",()=>probe.includes('long elapsed = Math.max(0, System.nanoTime() - tick.began);\n        ModernSlowTickObservation.endTick(tick.session.index, tick.began);\n        TICK.remove();'));
 test("snapshot_copy_occurs_before_cost_lock",()=>probe.includes('var slowTicks = ModernSlowTickObservation.snapshot();\n        synchronized (LOCK)'));
 test("one_bounded_jvm_request_site_no_world_or_native_work_api",()=>{
  return (helper.match(/threads\.getThreadInfo\(/g)||[]).length===1&&helper.includes('threads.getThreadInfo(value.thread.threadId(), MAX_FRAMES)')
   &&!/\b(getChunk|loadChunk|setBlock|executeBlocking|tickServer)\s*\(/.test(helper)
   &&!helper.includes("import net.minecraft")&&!helper.includes(".join(")&&!helper.includes(".setThreadCpuTimeEnabled(")&&!helper.includes(".setThreadContentionMonitoringEnabled(");
 });
 test("exact_diagnostic_opt_in_and_daemon",()=>helper.includes('"huntersgates.modernSlowTickObservation"')&&helper.includes('!Boolean.getBoolean("huntersgates.modernSmoke") || !Boolean.getBoolean(PROPERTY)')&&helper.includes("sampler.setDaemon(true)")&&helper.includes('new Thread(null, ModernSlowTickObservation::run, "HG-slow-active-tick-observer", 0L, false)'));
 test("no_jvm_stack_request_while_store_lock_is_held",()=>{
  let at=0;while((at=helper.indexOf("synchronized (STORE)",at))>=0){const start=helper.indexOf("{",at);let depth=1,i=start+1;while(depth&&i<helper.length){if(helper[i]==="{")depth++;else if(helper[i]==="}")depth--;i++;}if(helper.slice(start,i).includes("getThreadInfo"))return false;at=i;}return true;
 });
 const FIRST=4,TAIL=12,MAX=64;const first=[],tail=[];let evicted=0;
 for(let i=1;i<=MAX;i++){if(first.length<FIRST)first.push(i);else{if(tail.length===TAIL){tail.shift();evicted++;}tail.push(i);}}
 test("finite_retention_model_preserves_first4_latest12_after64_accepts",()=>first.join(",")==="1,2,3,4"&&tail[0]===53&&tail.at(-1)===64&&first.length+tail.length===16&&evicted===48);
 function eligible(age,count,sinceFirst){return age>=2e9&&count<2&&(count!==1||sinceFirst>=8e9);}
 test("second_sample_wait_and_per_tick_cap_model",()=>!eligible(1999999999,0,0)&&eligible(2e9,0,0)&&!eligible(10e9,1,7999999999)&&eligible(10e9,1,8e9)&&!eligible(100e9,2,99e9));
 function current(running,slot,held,alive){return running&&slot===held&&alive;}
 const a={},b={};
 test("stale_or_finished_or_dead_token_models_reject",()=>current(true,a,a,true)&&!current(true,b,a,true)&&!current(false,a,a,true)&&!current(true,a,a,false));
 let slot=null,running=true;const published=a;running=false;slot=null;slot=published;if(!running&&slot===published)slot=null;
 test("close_before_late_publication_model_releases_reference",()=>slot===null&&helper.includes('if (!running) ACTIVE.compareAndSet(slot, value, null)'));
 const raw=Array.from({length:64},(_,i)=>("frame"+i+":").padEnd(300,"x"));let chars=0,frames=[];
 for(const value of raw){const text=value.slice(0,192);if(chars+text.length>4096)break;frames.push(text);chars+=text.length;}
 test("worst_long_frame_text_model_stays_under4096_with_explicit_omission",()=>frames.length===21&&chars===4032&&64-frames.length===43);
 test("missing_native_frame_and_return_bookkeeping_do_not_claim_active_body",()=>helper.includes('if (returnHook) { RETURN_HOOK.incrementAndGet(); return; }')&&helper.includes('if (!nativeTick) {')&&helper.includes('DEEP_NO_TICK_FRAME.incrementAndGet()'));
 test("finish_only_interrupts_observer_and_never_joins",()=>helper.includes('Thread sampler = worker;\n        if (sampler != null)')&&helper.includes("sampler.interrupt()")&&!helper.includes("thread.interrupt()")&&!helper.includes(".join("));
 return {schema:1,scope:"V8 static source reconstruction and finite-state/cap arithmetic models only; not Java execution, JVM concurrency proof, native qualification or a timing-overhead benchmark.",checks,pass:checks.every(x=>x.pass)};
})
