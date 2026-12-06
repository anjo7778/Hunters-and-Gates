function auditAd4Timing(input,G){
 let checks=0;function check(c,m){if(!c)throw Error(m);checks++;}
 for(const [key,item] of Object.entries(input.bodies))check(G.blob(item.content)===item.identity.git_blob,"body "+key);
 const r=JSON.parse(input.bodies.report.content),m=JSON.parse(input.bodies.milestone_spans.content),w=JSON.parse(input.bodies.warning_spans.content);
 check(r.schema===1&&r.status==="failed","original failure");check(r.error==="Disposable city fixture watchdog: total deadline exceeded","error");
 check(r.current_step==="wait for a real empty charter aircraft with open doors","step");check(r.fixture_total_limit_millis===4500000,"total bound");
 check(r.watchdog.reason==="total"&&r.watchdog.total_elapsed_ms===4500074&&r.watchdog.step_elapsed_ms===1878,"watchdog actual");
 check(m.count===994&&m.rows.length===994,"all milestone rows");check(m.original.git_blob==="46fea3144f26ede0b8b30ca195f62cdc3ef56d00"&&m.whole_fetch_forbidden,"saved log boundary");
 function ns(s){const q=/^(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)\.(\d+)Z$/.exec(s);if(!q)throw Error("timestamp");return BigInt(Date.parse(q[1]+"Z"))*1000000n+BigInt((q[2]+"000000000").slice(0,9));}
 const marker="Modern verification: ", marks=m.rows.map(x=>({label:x.line.slice(x.line.indexOf(marker)+marker.length),utc:x.line.split(" ")[0]}));
 const find=s=>marks.find(x=>x.label===s),intervals=[];
 for(const name of ["international_train","return_train","metro_transfer","passenger_flight"]){const a=find("select normally generated "+name+" stops"),b=find("restore normal camera after "+name);check(!!a&&!!b,"markers "+name);intervals.push({journey:name,start:a.utc,end:b.utc,log_marker_interval_ns:String(ns(b.utc)-ns(a.utc))});}
 const waits=[];for(const name of ["international_train_journey","return_train_journey","metro_transfer_journey","passenger_flight_journey"]){
  r.journeys[name].legs.forEach((l,i)=>{const v=l.native_wait,q=v.progress,a=q[0],b=q[q.length-1];
   check(a.native_millis===v.entry_native_millis&&a.server_tick===v.entry_server_tick,"entry "+name+i);
   check(b.native_millis===v.boarded_native_millis&&b.server_tick===v.boarded_server_tick&&b.riding_native_vehicle!=="","boarded "+name+i);
   check(b.native_millis-a.native_millis===50*(b.server_tick-a.server_tick),"50 ms interval "+name+i);
   for(let j=1;j<q.length;j++)check(q[j].server_tick>=q[j-1].server_tick&&q[j].native_millis>=q[j-1].native_millis,"progress monotonic");
   waits.push({journey:name,leg:i+1,observations:q.length,native_elapsed_ms:b.native_millis-a.native_millis,observed_wall_elapsed_ms:b.wall_elapsed_millis,budget_millis:v.budget_millis});
  });
 }
 const c=r.journey_charter_availability_observation;check(c.offers.length===2&&c.readings.length===1,"bounded charter rows");check(c.counts.offer_submit_attempts==="5578"&&c.counts.reading_submit_attempts==="56","charter counts");
 check(c.offers.every(x=>x[8][0]===false)&&c.available_summary===null,"retained unavailable");check(c.offers[1][3][6]===null,"last join unobserved");
 const offerSpan=String(BigInt(c.offers[1][3][4])-BigInt(c.offers[0][2]));check(offerSpan==="279722649526","exact offer span");
 const cw=r.native_waits.private_charter;check(Object.keys(r.native_waits).length===1,"only current charter wait");check(cw.progress.length===54&&cw.progress.at(-1).wall_elapsed_millis===267815,"older publication");
 check(cw.budget_millis===2050250&&cw.fixture_total_limit_millis===2700000,"AIR bound distinct");check(BigInt(c.readings[0][8][1])-BigInt(c.readings[0][8][3])===277900n,"later native advance");
 const f=r.native_journey_observations.metro_transfer_leg1_fresh_rail_window.history;check(JSON.stringify(f.map(x=>x.phase))===JSON.stringify(["supported_goal_prepared","actual_crouched_hold","positive_same_vehicle_closure","fresh_same_door_revalidated"]),"four phases");check(JSON.stringify(f.map(x=>x.client_tick))==="[35104,35106,35118,59049]","phase ticks");
 const rc=r.runtime_cost;check(!Object.hasOwn(rc,"slow_active_ticks"),"no slow stack series");check(rc.totals.server_ticks.sum_nanos===502053309322&&rc.totals.server_ticks.count===72768,"cost scope totals");check(rc.totals.server_ticks.max_nanos===11258422447&&rc.totals.transport_passes.sum_nanos===3518467562,"cost maxima and transport");
 const mem=r.memory.filter(x=>x.elapsed_seconds>=3513&&x.elapsed_seconds<=4204),a=mem[0],b=mem.at(-1);check(mem.length===47&&b.gc_millis-a.gc_millis===17476&&b.gc_collections-a.gc_collections===439,"GC bracket");
 const board=find("verify authenticated native boarding for passenger_flight leg 1"),ex=find("passenger_flight leg 1 native client disembarked"),fw=w.rows.filter(x=>x.pattern==="Can't keep up!"&&ns(x.line.split(" ")[0])>=ns(board.utc)&&ns(x.line.split(" ")[0])<=ns(ex.utc));
 check(fw.length===8&&fw.reduce((s,x)=>s+Number(/Running (\d+)ms/.exec(x.line)[1]),0)===547256,"flight warning inventory");check(String(ns(ex.utc)-ns(board.utc))==="682000310700","flight marker span");
 check(r.journeys.passenger_flight_journey.legs[0].arrival_tick-r.journeys.passenger_flight_journey.legs[0].start_tick===2697,"flight native ticks");check(input.bodies.watchdog.content.includes("DungeonResetProcedure.execute:36")&&input.bodies.watchdog.content.includes("GL30C.glBindVertexArray"),"single stack point");
 return {schema:1,kind:"actual_ad4_timing_budget_source_audit",checks,passed:true,report:input.bodies.report.identity,milestones:input.bodies.milestone_spans.identity,journey_marker_intervals:intervals,native_waits:waits,completed_boarding_observed_wall_sum_ms:waits.reduce((s,v)=>s+v.observed_wall_elapsed_ms,0),charter_offer_observation_span_ns:offerSpan,flight:{log_marker_span_ns:"682000310700",native_game_ticks:2697,nominal_native_ms:134850,warning_count:8,warning_reported_behind_ms_sum:547256,gc_bracket_seconds:691,gc_reported_ms_delta:17476,gc_collections_delta:439},scope:"JSON facts and source/literal checks only; no reviewed parser invocation, original endpoint or runtime; wall marker intervals, native ticks, observation timestamps and aggregate costs remain distinct; no cause or gameplay repair established"};
}
