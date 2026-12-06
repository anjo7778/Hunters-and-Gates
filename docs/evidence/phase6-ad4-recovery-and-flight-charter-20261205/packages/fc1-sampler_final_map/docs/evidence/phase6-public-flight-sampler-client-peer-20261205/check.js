function checkSamplerIntegration(I,H,M){
 const counts={},ok=(g,l,v)=>{counts[g]=(counts[g]||0)+1;if(!v)throw Error(g+": "+l);},eq=(g,l,a,b)=>ok(g,l,typeof a==="string"&&typeof b==="string"?a===b:JSON.stringify(a)===JSON.stringify(b));
 for(const [key,id]of Object.entries(M.inputs)){ok("identity",key,typeof I[key]==="string");eq("identity",key+" complete",H.identity(I[key]),id);}
 const d=JSON.parse(I.derivation),map=JSON.parse(I.map);eq("scope","unselected",[map.ready,map.selected],[false,false]);eq("scope","four files",d.files.length,4);
 const indexed=[];for(const f of d.files){
  eq("identity",f.role+" baseline",H.identity(I[f.role+"_base"]),f.base);eq("identity",f.role+" candidate",H.identity(I[f.role]),f.candidate);
  const row=map.files.find(x=>x.path===f.path);ok("scope",f.role+" path tuple",row&&row.git_blob===f.candidate.git_blob&&row.beforeSha===f.base.git_blob&&row.type==="blob"&&row.mode==="100644");
  let raw=I[f.role+"_base"];for(const [n,e]of f.edits.entries()){eq("indexed",f.role+" old "+n,raw.slice(e.at,e.at+e.before.length),e.before);raw=raw.slice(0,e.at)+e.after+raw.slice(e.at+e.before.length);}eq("indexed",f.role+" forward",raw,I[f.role]);
  for(let n=f.edits.length-1;n>=0;n--){const e=f.edits[n];eq("indexed",f.role+" new "+n,raw.slice(e.at,e.at+e.after.length),e.after);raw=raw.slice(0,e.at)+e.before+raw.slice(e.at+e.after.length);}eq("indexed",f.role+" reverse",raw,I[f.role+"_base"]);indexed.push({role:f.role,spans:f.edits.length});
 }
 function patch(raw,lines,reverse,role){
  const src=raw.split("\n");ok("unified",role+" LF",src.pop()==="");let out=[],pos=0,hunks=0;
  for(let n=2;n<lines.length;){
   if(n===lines.length-1&&lines[n]==="")break;
   const m=lines[n++].match(/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/);ok("unified",role+" header",!!m);
   const at=Number(reverse?m[3]:m[1])-1;ok("unified",role+" ordered",at>=pos);out.push(...src.slice(pos,at));pos=at;
   const old=[],next=[];while(n<lines.length&&!lines[n].startsWith("@@ ")&&!(n===lines.length-1&&lines[n]==="")){const l=lines[n++];if(l[0]!="+")old.push(l.slice(1));if(l[0]!="-")next.push(l.slice(1));if(!" +-".includes(l[0]))throw Error("patch line");}
   eq("unified",role+" old width",old.length,m[2]===undefined?1:Number(m[2]));eq("unified",role+" new width",next.length,m[4]===undefined?1:Number(m[4]));
   const take=reverse?next:old,give=reverse?old:next;eq("unified",role+" full hunk",src.slice(pos,pos+take.length),take);pos+=take.length;out.push(...give);hunks++;
  }
  out.push(...src.slice(pos));return {raw:out.join("\n")+"\n",hunks};
 }
 const parts=I.patch.split(/(?=^--- a\/)/m).filter(Boolean),unified=[];eq("unified","four files",parts.length,4);
 for(const f of d.files){const p=parts.find(x=>x.startsWith("--- a/"+f.path+"\n"));ok("unified",f.role+" section",!!p);const lines=p.split("\n");eq("unified",f.role+" target",lines[1],"+++ b/"+f.path);const a=patch(I[f.role+"_base"],lines,false,f.role),b=patch(I[f.role],lines,true,f.role);eq("unified",f.role+" full forward",a.raw,I[f.role]);eq("unified",f.role+" full reverse",b.raw,I[f.role+"_base"]);unified.push({role:f.role,hunks:a.hunks});}
 function match(s,open){let n=0,state="code";for(let k=open;k<s.length;k++){const c=s[k],x=s[k+1];if(state==="line"){if(c==="\n")state="code";continue;}if(state==="block"){if(c==="*"&&x==="/"){state="code";k++;}continue;}if(state==="string"||state==="char"){if(c==="\\"){k++;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}if(c==="/"&&x==="/"){state="line";k++;continue;}if(c==="/"&&x==="*"){state="block";k++;continue;}if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}if(c==="{")n++;if(c==="}"&&--n===0)return k;}throw Error("unbalanced");}
 function block(s,needle){const at=s.indexOf(needle);ok("literal","unique "+needle,at>=0&&s.indexOf(needle,at+1)<0);const a=s.indexOf("{",at);return s.slice(at,match(s,a)+1);}
 const worldEdit=d.files.find(x=>x.role==="world").edits;eq("world","one bridge",worldEdit.length,1);
 const arm=block(I.world,"    private boolean armNextStep()");
 ok("world","original successful token before bridge",arm.indexOf("if(stepToken<0)return false;")<arm.indexOf("ModernSlowTickObservation.fixtureStep(step.name)"));
 ok("world","bridge before original observation/report",arm.indexOf("ModernSlowTickObservation.fixtureStep(step.name)")<arm.indexOf("JourneyCharterAvailabilityObservation.step")&&arm.indexOf("RailBoardingControllerObservation.step")<arm.indexOf('report("running",null)'));
 ok("world","contained Throwable",arm.includes("try{ModernSlowTickObservation.fixtureStep(step.name);}catch(Throwable ignored){}"));
 ok("world","original flight identity",I.transit.includes('new Ride("passenger_flight","FLIGHT",Set.of(Mode.FLIGHT),1,false)'));
 ok("world","exact original generated start",I.transit.includes('h.serverAction("select normally generated "+ride.name+" stops",p->select(p,ride,reverse));'));
 ok("world","exact original generated end",I.transit.includes('h.action("restore normal camera after "+ride.name,()->{stopWalking();mc.options.hideGui=false;mc.options.setCameraType(CameraType.FIRST_PERSON);});'));
 const phase=block(I.helper,"    public static void fixtureStep(");
 for(const label of ["select normally generated passenger_flight stops","restore normal camera after passenger_flight"])ok("world",label,phase.includes('"'+label+'".equals(name)'));
 ok("world","scope is exact names",!phase.includes(".contains(")&&!phase.includes(".startsWith(")&&!phase.includes(".endsWith("));
 ok("world","phase disabled short path",phase.includes("if (!requested || !running) return;"));
 ok("world","phase no application queries",!/\b(player|world|server|future|Simulator|Mtr|ThreadMXBean)\s*[\.(]/.test(phase));
 const property="            systemProperty 'huntersgates.modernSlowTickObservation', providers.gradleProperty('modernSlowTickObservation').getOrElse('false')\n";
 eq("build","only one forward",I.build.split(property).length,2);eq("build","exact inverse",I.build.replace(property,""),I.build_base);
 const modern=block(I.build,"        modernClientSmoke ");
 ok("build","existing modern JVM target",modern.includes(property)&&modern.includes("systemProperty 'huntersgates.modernSmoke', 'true'")&&modern.includes("sourceSet = sourceSets.clientTest"));
 const oldFlags=["journeyCharterAvailabilityObservation","railProtocolObservation","railAdmissionBoundaryObservation","railBoardingControllerObservation"];
 for(const name of oldFlags)ok("build","prior flag "+name,modern.includes("providers.gradleProperty('"+name+"').getOrElse('false')"));
 const wd=d.files.find(x=>x.role==="watchdog"),oldStatement='                writeAtomically(output.resolve("result.json"), new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(failed));\n';
 let addition=wd.edits[0].after.replace(oldStatement,"").replace("Map<String,Object> slowTicks","java.util.Map<String,Object> slowTicks");
 ok("watchdog","qualified local",I.watchdog.includes("java.util.Map<String,Object> slowTicks = ModernSlowTickObservation.snapshot();"));
 eq("watchdog","only timeout additive block",I.watchdog.replace(addition,""),I.watchdog_base);
 ok("watchdog","modern and opt-in",addition.includes("if (fixture == Fixture.MODERN)")&&addition.includes('Boolean.getBoolean("huntersgates.modernSlowTickObservation")'));
 ok("watchdog","stop precedes copy",addition.indexOf("ModernSlowTickObservation.finish();")<addition.indexOf("ModernSlowTickObservation.snapshot();"));
 ok("watchdog","copy has no stack/world/future query",!/\b(getThreadInfo|getStackTrace|serverLevel|getGameTime|getPlayer|join|submit|execute)\s*\(/.test(addition));
 ok("watchdog","isolated terminal field",addition.includes('failed.add("modern_slow_tick_terminal_observation", terminalSlowTicks);')&&!addition.includes('failed.add("runtime_cost"'));
 ok("watchdog","assembly time and qualification",addition.includes('terminalSlowTicks.addProperty("copied_at", Instant.now().toString());')&&addition.includes("not a new stack sample")&&addition.includes("older runtime_cost publication remains unchanged"));
 ok("watchdog","contained failure",addition.includes('catch (Throwable error) { details.addProperty("modern_slow_tick_terminal_error", symbol(error.getClass().getName())); }'));
 const preserved=[];for(const needle of ["    private void monitor()","    private void terminateDisposableJvm()","    private String threadDump("]){const a=block(I.watchdog_base,needle),b=block(I.watchdog,needle);eq("watchdog","protected "+needle,b,a);preserved.push({name:needle,...H.identity(a)});}
 const tail="    static final class Deadlines";const at=I.watchdog_base.indexOf(tail);ok("watchdog","deadline suffix present",at>=0);eq("watchdog","complete original deadline suffix",I.watchdog.slice(I.watchdog.indexOf(tail)),I.watchdog_base.slice(at));
 for(const needle of ["    public static void arm()","    public static void finish()","    private static void error(","    private static String bounded("]){const a=block(I.helper_base,needle),b=block(I.helper,needle);eq("retention","protected "+needle,b,a);preserved.push({name:needle,...H.identity(a)});}
 for(const literal of ["MAX_SESSIONS = 4, MAX_REQUESTS = 64, MAX_FRAMES = 64","FIRST_SAMPLES = 4, TAIL_SAMPLES = 12, FRAME_CHARS = 192, FRAME_TEXT_CHARS = 4096","POLL_MILLIS = 1000, MIN_AGE_NANOS = 2_000_000_000L, SECOND_DELAY_NANOS = 8_000_000_000L"])ok("retention","unchanged limit "+literal,I.helper.includes(literal)&&I.helper_base.includes(literal));
 ok("retention","same single bounded JVM request",I.helper.split("threads.getThreadInfo(value.thread.threadId(), MAX_FRAMES)").length===2&&I.helper_base.split("threads.getThreadInfo(value.thread.threadId(), MAX_FRAMES)").length===2);
 ok("retention","two request limit and cadence",I.helper.includes("if (value.requests >= 2)")&&I.helper.includes("break; // At most one bounded stack request per daemon cadence."));
 ok("retention","bounded first4/latest12",I.helper.includes("if (FIRST.size() < FIRST_SAMPLES) FIRST.add(immutable);")&&I.helper.includes("if (TAIL.size() == TAIL_SAMPLES) { TAIL.removeFirst(); EVICTED.incrementAndGet(); }"));
 ok("retention","immutable rows/frames",I.helper.includes("Map<String, Object> immutable = Map.copyOf(row);")&&I.helper.includes('row.put("frames", List.copyOf(frames));'));
 const snapshot=block(I.helper,"    public static Map<String, Object> snapshot()");
 ok("retention","snapshot only copied arrays",snapshot.includes("first = List.copyOf(FIRST); tail = List.copyOf(TAIL);")&&!/\b(getThreadInfo|getStackTrace|getGameTime|serverLevel|join|submit)\s*\(/.test(snapshot));
 ok("retention","no report callbacks or locks in helper",!/\b(reportLock|CityFixtureWatchdog|RenderedModernWorldSmoke)\b/.test(I.helper));
 ok("retention","shared budget qualification",snapshot.includes("gap samples share the same request and retention budgets and can reduce later active coverage or evict retained active rows."));
 return {schema:1,kind:"independent_public_flight_sampler_integration_source_proof",state:"pass",checks:Object.values(counts).reduce((a,b)=>a+b,0),groups:counts,indexed,unified,protected:preserved,deadline_suffix:H.identity(I.watchdog_base.slice(at)),scope:"Independent World phase/default-off Gradle/timeout-copy/output-retention review with complete four-file reversals. Native owns complementary thread/token/classification semantics. No JVM, parser, game, original endpoint, tree or ref action. Fixed bounds are source constraints, not a universal serialized-byte or runtime-fit claim."};
}
