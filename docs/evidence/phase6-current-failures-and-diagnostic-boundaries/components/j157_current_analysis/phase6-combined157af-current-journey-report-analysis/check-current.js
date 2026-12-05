(function verify(H,input,indexJson){
 const checks=[];const assert=(ok,label)=>{if(!ok)throw Error(label);checks.push(label);};
 const get=(id)=>{const raw=input[id];assert(typeof raw==="string","input present "+id);assert(H.blob(raw)===id,"whole Git identity "+id);return raw;};
 const literal=JSON.parse(get("9aac882761ef6f426cbcde23e342d6753856d022"));
 const report=get("b82e18e0264134183dc032c0ffa3aa0257d36a34"),watchdog=get("a72cd0b8d571dcec719bd8e83d48a34c7b32e68b"),derived=JSON.parse(get("0aa00e5d45f4716cf8de2b6abd474ef9523d9ea2")),log=get("3d247c54022142eb176142462fa9a66d558c1e1a");
 const p=JSON.parse(report),indexed=indexJson(report);assert(indexed.nodes===39439,"whole report lexical node count");
 const byteMap=(raw,rows)=>{const bounds=Array.from(new Set([0,...rows.flatMap(x=>[x.start_utf16,x.end_utf16])])).sort((a,b)=>a-b);let last=0,b=0;const map=new Map([[0,0]]);for(const n of bounds){b+=H.utf8(raw.slice(last,n)).length;map.set(n,b);last=n;}return map;};
 const slices=(raw,rows,label,withPointer)=>{const bytes=byteMap(raw,rows);const lineStarts=[0];if(!withPointer)for(let i=0;i<raw.length;i++)if(raw[i]==="\n")lineStarts.push(i+1);for(const [i,row]of rows.entries()){assert(raw.slice(row.start_utf16,row.end_utf16)===row.literal,label+" exact slice "+i);const id=H.identity(row.literal);assert(id.git_blob===row.git_blob&&id.sha256===row.sha256&&id.size_bytes===row.size_bytes,label+" slice hashes "+i);assert(bytes.get(row.start_utf16)===row.start_byte&&bytes.get(row.end_utf16)===row.end_byte,label+" UTF8 offsets "+i);if(withPointer){const pos=indexed.spans.get(row.pointer);assert(pos&&pos.start===row.start_utf16&&pos.end===row.end_utf16,label+" exact whole pointer "+i);}else{assert(lineStarts[row.first_line-1]===row.start_utf16&&(lineStarts[row.last_line]??raw.length)===row.end_utf16,label+" inclusive lines "+i);}}};
 slices(report,literal.report_selections,"report",true);slices(log,literal.job_log_selections,"job log",false);
 assert(watchdog===literal.watchdog_literal,"complete watchdog retained");
 for(const row of literal.source_selections){const raw=get(row.git_blob);const id=H.identity(raw);assert(id.size_bytes===row.size_bytes&&id.sha256===row.sha256,"source identity "+row.key);slices(raw,row.selections,"source "+row.key,false);}
 assert(p.source_commit==="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f","actual test-merge report source");
 assert(p.status==="failed"&&p.error==="Disposable city fixture watchdog: total deadline exceeded","literal total failure");
 assert(p.current_step==="wait for a real empty charter aircraft with open doors","actual current step");
 assert(p.watchdog.reason==="total"&&p.watchdog.total_elapsed_ms===4500046&&p.watchdog.total_limit_ms===4500000,"total deadline operands");
 assert(p.watchdog.step_elapsed_ms===3939&&p.watchdog.step_limit_ms===240000&&p.watchdog.step_sequence===993,"progress-age operands");
 assert(p.recorded_at==="2026-12-05T10:18:11.509340508Z","outer report rewrite timestamp");
 assert(watchdog.includes("recorded_at=2026-12-05T10:18:11.525609191Z\n"),"watchdog thread-snapshot timestamp");
 assert(watchdog.includes("name=Server thread state=TIMED_WAITING")&&watchdog.includes("at net.minecraft.server.MinecraftServer.waitUntilNextTick:826"),"observed current server stack");
 assert(!Object.hasOwn(p,"journey_movement_chunk_observation")&&derived.section_present===false&&derived.report_parse_available===true,"observer section explicitly absent");
 assert(derived.original_report.git_blob===H.blob(report)&&derived.original_report.sha256===H.identity(report).sha256,"whole derived origin identity");
 const waits=[["private_charter",p.native_waits.private_charter],...Object.entries(p.journeys).flatMap(([name,v])=>Array.isArray(v.legs)?v.legs.map((l,i)=>[name+"/"+i,l.native_wait]):[])];
 assert(waits.length===6,"all six retained native waits");let rowCount=0,completedWall=0;
 const summaries=waits.map(([name,w])=>{assert(w.progress.length===w.schedule_revalidations,name+" all retained revalidations");assert(w.progress.length<4096,name+" under original progress cap");assert(w.deadline_native_millis-w.entry_native_millis===w.budget_millis,name+" fixed deadline arithmetic");
 for(const [i,row]of w.progress.entries()){rowCount++;assert(row.native_millis>=w.entry_native_millis&&(row.native_millis-w.entry_native_millis)%50===0,name+" quantum "+i);assert(Math.abs(row.native_millis-w.entry_native_millis-(row.server_tick-w.entry_server_tick)*50)<=50,name+" tick relation "+i);assert(row.native_millis<=w.deadline_native_millis,name+" retained read within native deadline "+i);if(i)assert(row.server_tick>=w.progress[i-1].server_tick&&row.native_millis>=w.progress[i-1].native_millis&&row.wall_elapsed_millis>=w.progress[i-1].wall_elapsed_millis,name+" monotonic "+i);}
 const first=w.progress[0],last=w.progress.at(-1);if(name!=="private_charter"){assert(w.boarded_native_vehicle===last.riding_native_vehicle&&last.riding_native_vehicle!=="",name+" retained riding identity");completedWall+=last.wall_elapsed_millis;}
 return{name,rows:w.progress.length,budget_millis:w.budget_millis,native_elapsed_millis:last.native_millis-first.native_millis,wall_elapsed_millis:last.wall_elapsed_millis,remaining_native_millis:w.deadline_native_millis-last.native_millis,boarded_native_vehicle:w.boarded_native_vehicle??null};});
 assert(rowCount===1177&&completedWall===2487749,"all-row and completed boarding totals");
 const w=p.native_waits.private_charter;assert(w.progress.length===5&&w.entry_server_tick===71400&&w.progress.at(-1).server_tick===71803,"current five charter readings");
 assert(w.budget_millis===2327350&&w.residual_millis===584814&&w.rotation_millis===1742527,"current entry-bound schedule facts");
 assert(w.deadline_native_millis-w.progress.at(-1).native_millis===2307200,"last retained charter native remainder");
 assert(!Object.hasOwn(w,"boarded_native_vehicle")&&w.progress.every(x=>x.riding_native_vehicle===""),"current retained charter not boarded");
 assert(Object.keys(p.ticket_transactions).length===4&&!Object.hasOwn(p.ticket_transactions,"private_charter")&&!Object.hasOwn(p.journeys,"private_charter_journey"),"retained charter has no purchase or completed journey");
 const flight=p.journeys.passenger_flight_journey.legs[0];assert(flight.origin_platform===w.destination_platform&&flight.destination_platform===w.origin_platform&&flight.native_route===w.native_route,"actual reversed endpoints and same native route");
 assert(w.final_fleet.some(v=>v.vehicle===flight.native_vehicle),"same public aircraft is in retained charter fleet");
 assert(w.schedules.every(s=>s.serves_itinerary===true&&s.routes.some(r=>r.route===w.native_route&&r.platforms.some((v,i)=>i>0&&r.platforms[i-1]===w.origin_platform&&v===w.destination_platform))),"retained route definitions contain requested adjacent charter pair");
 assert(p.runtime_cost.totals.server_ticks.count===71896&&p.runtime_cost.totals.server_ticks.sum_nanos===691292535828,"runtime active-call scope totals");
 assert(p.runtime_cost.observer_errors===0&&p.runtime_cost.unbalanced_contexts===0&&p.runtime_cost.active_ticks===0&&p.runtime_cost.active_transport_passes===0,"retained runtime observation counters");
 assert(p.memory.length===180&&p.memory[0].elapsed_seconds===1800&&p.memory.at(-1).elapsed_seconds===4490,"bounded rolling memory history");
 assert(p.checks.length===993&&Object.keys(p.reload).length===0,"reported checks and unreached reload state");
 const source=(name)=>get(literal.source_selections.find(x=>x.key===name).git_blob);
 assert(source("world").indexOf("sampleMemory();")<source("world").indexOf("if(step.done.getAsBoolean())"),"periodic report before callback order");
 assert(source("world").includes("System.nanoTime()-memorySampleAt>=15_000_000_000L")&&source("world").includes("if(memorySamples.size()==180)memorySamples.removeFirst();"),"original report cadence and memory cap");
 assert(source("watchdog").includes("JsonParser.parseString(latestReport)")&&source("watchdog").includes("last completed report; no post-timeout world queries"),"outer terminal rewrite semantics");
 assert(source("watchdog").includes("current>old.current()?observedAt:previous.stepStart()")&&source("watchdog").includes("long totalElapsed = now - totalStart;"),"native progress changes step reference only");
 assert(source("transit").includes('if(leg.nativeProgress.size()==1)LOG.info("Native passenger frozen timetable {}"')&&source("transit").includes('facts.put("final_fleet",reading.fleet());'),"first logged table versus latest completed report read");
 const start=literal.job_log_selections.find(x=>x.first_line===10251).literal,fail=literal.job_log_selections.find(x=>x.first_line===10254).literal;
 const ns=t=>{const m=/^(.*?)(?:\.(\d+))?Z$/.exec(t);return BigInt(Date.parse(m[1]+"Z"))*1000000n+BigInt((m[2]??"").padEnd(9,"0"));};
 const stamp=x=>/^\d{4}-\d\d-\d\dT[^ ]+Z/.exec(x)[0];const delta=ns(stamp(fail))-ns(stamp(start));assert(delta===35197100800n,"exact logged charter wait interval");
 const firstLine=literal.job_log_selections.find(x=>x.first_line===10252).literal;const marker="Native passenger frozen timetable ";const frozen=JSON.parse(firstLine.slice(firstLine.indexOf(marker)+marker.length));
 assert(frozen.progress.length===1&&frozen.entry_native_millis===w.entry_native_millis&&frozen.deadline_native_millis===w.deadline_native_millis,"first logged table is first read");
 assert(JSON.stringify(frozen.progress[0])===JSON.stringify(w.progress[0]),"first logged progress carried unchanged");
 return{schema:1,kind:"current_journey_saved_original_literal_and_source_proof",checks:checks.length,all_checks_passed:true,report_nodes:indexed.nodes,report_selected_whole_values:literal.report_selections.length,source_files:literal.source_selections.length,source_spans:literal.source_selections.reduce((n,x)=>n+x.selections.length,0),log_selected_whole_lines:literal.job_log_selections.length,retained_wait_rows:rowCount,completed_boarding_wall_millis:completedWall,charter_logged_wait_nanoseconds:delta.toString(),waits:summaries,scope:"Static exact-byte/lexical/source/arithmetic validation of saved originals only. No original endpoint, reader factory, game/native execution, new world query or behavior simulation. Snapshot and call-coverage limitations remain explicit."};
})