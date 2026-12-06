function(I,G){
 let count=0;const ok=(v,m)=>{count++;if(!v)throw Error(m);};const eq=(a,b,m)=>ok(a===b,m);
 const identity=(text,id,tag)=>{const got=G.identity(text);for(const k of ["git_blob","sha256","size_bytes"])eq(got[k],id[k],tag+" "+k);};
 for(const [k,v]of Object.entries(I))identity(v.content,v.identity,k);
 const D=JSON.parse(I.derivation.content),P=I.patch.content,files=D.files;
 eq(files.length,4,"four files");eq(files.reduce((n,f)=>n+f.edits.length,0),25,"25 indexed spans");
 for(const f of files){
  const base=I["base_"+f.role].content,after=I[f.role].content;identity(base,f.base,f.role+" base");identity(after,f.candidate,f.role+" final");
  let t=base;for(const e of f.edits){eq(t.slice(e.at,e.at+e.before.length),e.before,f.role+" forward "+e.label);t=t.slice(0,e.at)+e.after+t.slice(e.at+e.before.length);}eq(t,after,f.role+" whole forward");
  for(const e of [...f.edits].reverse()){eq(t.slice(e.at,e.at+e.after.length),e.after,f.role+" inverse "+e.label);t=t.slice(0,e.at)+e.before+t.slice(e.at+e.after.length);}eq(t,base,f.role+" whole inverse");
 }
 const patchFiles=[];const lines=P.split("\n");let i=0;
 while(i<lines.length&&lines[i]){
  ok(lines[i].startsWith("--- a/"),"patch old header");const path=lines[i++].slice(6);eq(lines[i++],"+++ b/"+path,"patch new header");const hs=[];
  while(i<lines.length&&lines[i].startsWith("@@ ")){const m=lines[i++].match(/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/);ok(!!m,"hunk header");const body=[];while(i<lines.length&&lines[i]&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("--- a/")){ok(" +-".includes(lines[i][0]),"hunk op");body.push(lines[i++]);}eq(body.filter(l=>l[0]!=="+").length,+m[2],"old hunk length");eq(body.filter(l=>l[0]!=="-").length,+m[4],"new hunk length");hs.push({a:+m[1],b:+m[3],body});}
  patchFiles.push({path,hs});
 }
 eq(patchFiles.length,4,"four patched files");eq(patchFiles.reduce((n,f)=>n+f.hs.length,0),15,"15 unified hunks");
 const apply=(text,hs,rev)=>{ok(text.endsWith("\n"),"patch LF");const src=text.slice(0,-1).split("\n"),out=[];let pos=0;for(const h of hs){const at=(rev?h.b:h.a)-1;ok(at>=pos,"ordered hunk");out.push(...src.slice(pos,at));pos=at;for(const line of h.body){let op=line[0];if(rev)op=op==="+"?"-":op==="-"?"+":op;if(op!=="-")out.push(line.slice(1));if(op!=="+"){eq(src[pos++],line.slice(1),"exact patch context");}}}out.push(...src.slice(pos));return out.join("\n")+"\n";};
 for(const f of files){const x=patchFiles.find(p=>p.path===f.path);ok(!!x,"patch path");eq(apply(I["base_"+f.role].content,x.hs,false),I[f.role].content,f.role+" unified forward");eq(apply(I[f.role].content,x.hs,true),I["base_"+f.role].content,f.role+" unified inverse");}
 const extract=(s,needle)=>{const a=s.indexOf(needle);ok(a>=0&&s.indexOf(needle,a+1)<0,"unique declaration "+needle);let b=s.indexOf("{",a),depth=0,mode="";for(let j=b;j<s.length;j++){const c=s[j],n=s[j+1];if(mode==="line"){if(c==="\n")mode="";continue;}if(mode==="block"){if(c==="*"&&n==="/"){mode="";j++;}continue;}if(mode==="str"||mode==="char"){if(c==="\\"){j++;continue;}if(c===(mode==="str"?'"':"'"))mode="";continue;}if(c==="/"&&n==="/"){mode="line";j++;continue;}if(c==="/"&&n==="*"){mode="block";j++;continue;}if(c==='"'){mode="str";continue;}if(c==="'"){mode="char";continue;}if(c==="{")depth++;else if(c==="}"&&--depth===0)return s.slice(a,j+1);}throw Error("declaration end");};
 const h=I.helper.content,b=I.base_helper.content,w=I.world.content,d=I.watchdog.content,bd=I.base_watchdog.content,build=I.build.content;
 const protectedHelper=["public static void arm()","public static void finish()","private static void error(Throwable failure)","private static String bounded(String value, int limit)"];
 for(const n of protectedHelper)eq(extract(h,n),extract(b,n),"helper protected "+n);
 const protectedWatchdog=["CityFixtureWatchdog(Fixture fixture, Path output, long startedAt, long totalLimit, long stepLimit)","boolean finish()","void publishReport(String json)","private void monitor()","private void terminateDisposableJvm()","private String threadDump(Timeout timeout)","static final class Deadlines"];
 for(const n of protectedWatchdog)eq(extract(d,n),extract(bd,n),"watchdog protected "+n);
 for(const x of [
 'private static final int MAX_SESSIONS = 4, MAX_REQUESTS = 64, MAX_FRAMES = 64;',
 'private static final int FIRST_SAMPLES = 4, TAIL_SAMPLES = 12, FRAME_CHARS = 192, FRAME_TEXT_CHARS = 4096;',
 'private static final long POLL_MILLIS = 1000, MIN_AGE_NANOS = 2_000_000_000L, SECOND_DELAY_NANOS = 8_000_000_000L;',
 'while (running && REQUESTS.get() < MAX_REQUESTS)',
 'if (now - value.began < MIN_AGE_NANOS) continue;',
 'if (value.requests >= 2) { PER_TICK_LIMIT.incrementAndGet(); continue; }',
 'if (value.requests == 1 && now - value.firstRequest < SECOND_DELAY_NANOS) continue;',
 'break; // At most one bounded stack request per daemon cadence.',
 'info = threads.getThreadInfo(value.thread.threadId(), MAX_FRAMES);',
 'if (chars + frame.length() > FRAME_TEXT_CHARS) break;',
 'if (FIRST.size() < FIRST_SAMPLES) FIRST.add(immutable);',
 'if (TAIL.size() == TAIL_SAMPLES) { TAIL.removeFirst(); EVICTED.incrementAndGet(); }'
 ])ok(h.includes(x)&&b.includes(x),"preserved bound/path "+x);
 eq((h.match(/threads\.getThreadInfo\(/g)||[]).length,1,"one existing stack request site");
 eq((h.match(/if \(!current\(slot, value\)\)/g)||[]).length,3,"three current checks");
 ok(h.includes('"journeys".equals(window) ? new Active(Thread.currentThread()'),"exact original current thread capture");
 ok(h.includes('value.began == began && value.thread == Thread.currentThread()')&&h.includes('&& ACTIVE.compareAndSet(slot, value, null)'),"same thread/time successful close before gap");
 ok(h.includes('running && publicFlight && value.epoch == FLIGHT_EPOCH.get()'),"gap requires phase/epoch");
 ok(h.includes('BETWEEN.get(slot) == value && ACTIVE.get(slot) == null : ACTIVE.get(slot) == value'),"separate identity guards");
 ok(h.includes('boolean confirmedBetween = value.between && runLoop && !nativeTick && !returnHook;'),"positive runloop proof");
 for(const label of ["between_ticks_confirmed","return_hook_still_observed","tick_frame_still_observed","depth_limited_between_unproven","run_loop_unobserved_between_unproven"])ok(h.includes('"'+label+'"'),"explicit classification "+label);
 ok(h.includes('if (!value.between) {\n                if (returnHook)')&&h.includes('if (!nativeTick) {\n                    NO_TICK_FRAME'),"old active gate retained");
 ok(h.includes('gap samples share the same request and retention budgets'),"shared budget scope");
 const codeOnly=h.replace(/"(?:[^"\\]|\\.)*"/g,'""').replace(/\/\*[\s\S]*?\*\/|\/\/[^\n]*/g,"");
 ok(!/\b(?:getServer|getGameTime|getLevel|overworld|server\.|world\.|join\s*\(|submit\s*\(|execute\s*\()/.test(codeOnly),"no gameplay/query/join API in code tokens");
 eq((h.match(/ThreadMXBean/g)||[]).length,(b.match(/ThreadMXBean/g)||[]).length,"same management API sites");
 const phase=extract(h,"public static void fixtureStep(String name)");
 ok(phase.includes('if (!requested || !running) return;')&&phase.includes("synchronized (STORE)")&&phase.includes("clearBetween()"),"pure closed phase bridge");
 ok(!phase.includes(".contains("),"no broad substring");
 ok(I.transit.content.includes('private final Ride flight=new Ride("passenger_flight","FLIGHT"'),"exact flight identity");
 ok(I.transit.content.includes('"select normally generated "+ride.name+" stops"')&&I.transit.content.includes('"restore normal camera after "+ride.name'),"original endpoint labels");
 ok(phase.includes('"select normally generated passenger_flight stops".equals(name)')&&phase.includes('"restore normal camera after passenger_flight".equals(name)'),"exact constructed endpoint names");
 const wb=files.find(f=>f.role==="world").edits[0];eq(wb.after.replace(wb.before,""),'        try{ModernSlowTickObservation.fixtureStep(step.name);}catch(Throwable ignored){} // Observer only; original step and failure flow remain authoritative.\n',"World contained scalar bridge");
 ok(w.indexOf("if(stepToken<0)return false;")<w.indexOf("ModernSlowTickObservation.fixtureStep(step.name)"),"accepted step precedes phase hook");
 const buildLine="systemProperty 'huntersgates.modernSlowTickObservation', providers.gradleProperty('modernSlowTickObservation').getOrElse('false')";
 eq((build.split(buildLine).length-1),1,"one default-off forward");
 ok(build.indexOf("modernClientSmoke {")<build.indexOf(buildLine)&&build.indexOf(buildLine)<build.indexOf("program",build.indexOf(buildLine)),"forward in actual client block");
 const td=extract(d,"private void timedOut(Timeout timeout)");
 ok(td.includes('if (fixture == Fixture.MODERN)')&&td.includes('if (Boolean.getBoolean("huntersgates.modernSlowTickObservation"))'),"timeout Modern/property gate");
 ok(td.includes("java.util.Map<String,Object> slowTicks"),"explicit JDK type");
 ok(td.indexOf("ModernSlowTickObservation.finish();")<td.indexOf("ModernSlowTickObservation.snapshot();"),"stop before bounded snapshot");
 ok(td.includes('if (!slowTicks.isEmpty())'),"requested snapshot gate");
 ok(td.includes('failed.add("modern_slow_tick_terminal_observation"')&&td.includes('details.addProperty("modern_slow_tick_terminal_error"'),"separate field and contained error");
 ok(td.includes("report-assembly observation point")&&td.includes("older runtime_cost publication remains unchanged"),"freshness scope");
 eq((td.match(/writeAtomically\(output\.resolve\("result\.json"\)/g)||[]).length,1,"same atomic report write");
 ok(!td.includes('failed.add("runtime_cost"')&&!td.includes("getThreadInfo(")&&!td.includes(".join("),"no old clock rewrite/fresh stack/join");
 ok(I.probe.content.includes("long elapsed = Math.max(0, System.nanoTime() - tick.began);\n        ModernSlowTickObservation.endTick"),"gap after original cost timestamp");
 ok(I.probe.content.includes("ModernSlowTickObservation.beginTick(tick.session.index,")&&I.probe.content.includes("tick.gameTick, tick.began);"),"existing scalar hook source");
 ok(I.base_world.content.includes("15_000_000_000L")&&I.base_world.content.includes('evidence.put("runtime_cost",ModernRuntimeCostProbe.snapshot())'),"existing completed client publication");
 const wd=JSON.parse(I.wrapper_derivation.content);let wt=I.wrapper.content;identity(wt,wd.candidate,"wrapper final");for(const e of [...wd.spans].reverse()){eq(wt.slice(e.offset_utf16,e.offset_utf16+e.new_text.length),e.new_text,"wrapper inverse");wt=wt.slice(0,e.offset_utf16)+e.old_text+wt.slice(e.offset_utf16+e.new_text.length);}identity(wt,wd.base,"wrapper prior reconstructed");
 let round=wt;for(const e of wd.spans){eq(round.slice(e.offset_utf16,e.offset_utf16+e.old_text.length),e.old_text,"wrapper forward");round=round.slice(0,e.offset_utf16)+e.new_text+round.slice(e.offset_utf16+e.old_text.length);}eq(round,I.wrapper.content,"wrapper whole forward");
 eq(I.wrapper.content.slice(I.wrapper.content.indexOf("jobs:")).replace(" -PmodernSlowTickObservation=true",""),wt.slice(wt.indexOf("jobs:")),"entire jobs block except flag");
 const projection=eval("("+I.projection_script.content+")")(h,d,G);eq(JSON.stringify(projection,null,2)+"\n",I.projection.content,"whole bounded model replay");
 return {schema:1,kind:"conditional_flight_gap_source_proof",status:"PASS",checks:count,selected:false,ready:false,java_compilation:false,native_execution:false,report_or_original_invocation:false,files:files.map(f=>({role:f.role,base:f.base,candidate:f.candidate,indexed_spans:f.edits.length,unified_hunks:patchFiles.find(x=>x.path===f.path).hs.length})),protected_helper_definitions:protectedHelper.length,protected_watchdog_definitions:protectedWatchdog.length,original_bounds:{sessions:4,shared_requests:64,frames:64,first:4,tail:12,frame_chars:192,frame_text_chars:4096,poll_ms:1000,min_age_ns:"2000000000",second_delay_ns:"8000000000",requests_per_interval:2},projection:{snapshot_bytes:projection.snapshot_pretty_identity.size_bytes,two_parent_appearances_bytes:projection.two_appearances_at_actual_parent_nesting.size_bytes,max_line:projection.max_parent_line,scope:projection.scope},limitations:["Static source/identity proof only; installed compilation and hook application not exercised.","Shared requests and retention can reduce later active coverage or evict active rows.","Gap stacks are instant observations, not whole-interval causation; current tokens and phase must match.","Timeout copies existing bounded rows after observer stop; copied_at is assembly time and the older runtime_cost remains untouched.","The width model is conservative and is not a new output cap or complete-report-size claim."]};
}
