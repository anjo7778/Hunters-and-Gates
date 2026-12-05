function checkCharterSource(B,H){
 const checks=[],ok=(v,n)=>{if(!v)throw Error(n);checks.push(n)},eq=(a,b,n)=>ok(a===b,n);
 eq(B.binding.source.commit,"ed600a3db3aa4094b83d755060bef2c96b2bcdf4","actual ED600 commit");
 eq(B.binding.source.tree,"c81d0623d471cf68404e5cababeb5fb76612e10e","actual ED600 tree");
 eq(JSON.stringify(B.binding.source.ordered_parents),JSON.stringify(["286959d27d47b25adcb912190cd5af2ab163de9c"]),"sole original286 parent");
 for(const s of B.binding.full_source_hash_verification){
  const raw=B.source[s.key],id=H.identity(raw);for(const k of ["size_bytes","sha256","git_blob"])eq(id[k],s[k],s.key+" complete source "+k);
  eq(s.actual_entry.sha,s.git_blob,s.key+" actual path hash");eq(s.actual_entry.size,s.size_bytes,s.key+" actual path size");eq(s.actual_entry.type,"file",s.key+" actual regular file");
 }
 for(const s of B.binding.exact_source_selections){
  const actual=B.source[s.key].split("\n").slice(s.first_line-1,s.last_line).join("\n")+"\n";eq(actual,s.text,s.key+" exact lines "+s.first_line+"-"+s.last_line);
  const id=H.identity(actual);for(const k of ["size_bytes","sha256","git_blob"])eq(id[k],s.selection_identity[k],s.key+" selection "+s.first_line+" "+k);
 }
 const t=B.source.transit,p=B.source.private_air,w=B.source.world,at=B.source.air_timetable,b=B.source.timetable_bound,wd=B.source.watchdog,portal=B.source.terminal_portal;
 const required=[
 [t,'append(flight,null);append(charter,flight);',"public flight then distinct reverse charter"],
 [t,'if(reverse!=null)pairs.add(new Candidate(reverse.destination,reverse.origin,1));',"reverse only facility pair"],
 [t,'legs.add(new Leg(route,from,to,origin.getId(),destination.getId()));',"fresh leg state"],
 [t,'h.nativeWaitFor("wait for a real empty charter aircraft with open doors",()->charterOffer(ride));',"exact original wait"],
 [t,'h.action("refresh actual private aircraft offer",()->h.click("Refresh"));',"original post-offer refresh"],
 [t,'if(leg.nativeReading==null)return false;',"no offer submit before first consumed native reading"],
 [t,'if(offer.available()){ride.charterAircraft=offer.aircraft();return true;}',"only available offer completes wait"],
 [t,'return PrivateAirService.offer(player,ride.origin.id(),ride.destination.id());',"actual server offer uses same endpoints"],
 [t,'leg.nativeObservationStep=leg.boardingStep;leg.nativePending=null;leg.nativeRequestedAt=0;',"step change preserves own observer and entry"],
 [t,'now-leg.nativeAirWaitStartedAt<2_700_000_000_000L',"original AIR wall bound"],
 [t,'airMode(ride)?5_000_000_000L:2_000_000_000L',"original observation intervals"],
 [p,'Offer offer=offer(player,origin,destination);',"reserve repeats production offer"],
 [p,'if(!offer.available())return fail(offer.message());',"reserve rejects unavailable supply"],
 [p,'offer.aircraft()!=aircraftId||offer.fare()>maximumFare',"reserve rejects stale aircraft/fare"],
 [p,'riders(aircraft)!=0||!state.passengers(record).isEmpty()||reservation(state,aircraft.getId())!=null',"actual empty/unreserved predicate"],
 [p,'aircraft.vehicleExtraData.getDoorMultiplier()<=0',"actual positive door multiplier predicate"],
 [p,'return unavailable("Wait for an empty aircraft at this airport with open doors for the selected destination.");',"aggregate unavailable message"],
 [portal,'offer.available()?List.of(new Action("Charter · "+offer.fare()+" gold","charter_buy",destination.id(),offer.aircraft()+":"+offer.fare())):List.of()',"terminal action requires same offer"],
 [w,'?2_700_000_000_000L:4_500_000_000_000L,STEP_LIMIT=240_000_000_000L;',"ordinary75min total and240s step unchanged"],
 [at,'bound=NativeTimetableBound.calculate(now,schedules)',"first native entry calculates bound"],
 [at,'frozen.equals(normalized)',"later schedule equality"],
 [b,'rotation=Math.addExact(rotation,Math.addExact(maximumGap(schedule),circuitWithGrace));',"all-siding rotation"],
 [b,'if(schedule.active()){active++;residual=circuitWithGrace;}',"active residual"],
 [b,'if(budget>MAX_BUDGET_MILLIS)',"native45min cap"],
 [wd,'String reason = totalElapsed > totalLimit ? "total"',"total-first timeout precedence"]
 ];
 for(const [raw,literal,name]of required)ok(raw.includes(literal),name);
 const append=t.slice(t.indexOf("    private void append(Ride ride,Ride reverse){"),t.indexOf("    private void appendLeg("));
 const ordered=['"select normally generated "','\"filter actual \"','h.nativeWaitFor("wait for a real empty charter aircraft with open doors"','h.action("refresh actual private aircraft offer"','"record "+ride.name+" native wallet','ui.uiAction("buy actual "','h.serverAction("verify one paid ','h.serverAction("approach the generated '];
 let pos=-1;for(const x of ordered){const q=append.indexOf(x);ok(q>pos,"source order "+x);pos=q}
 const offer=p.slice(p.indexOf("    public static Offer offer("),p.indexOf("    public static TransportService.TripResult reserve("));
 for(const absent of ["state.book(","state.register(","PlayerGuildFunds.spend(","new Vehicle(",".generatePath(",".reserve("])ok(!offer.includes(absent),"offer no direct "+absent);
 const reserve=p.slice(p.indexOf("    public static TransportService.TripResult reserve("),p.indexOf("    /** Both public passengers"));
 ok(reserve.indexOf("Offer offer=offer(")<reserve.indexOf("state.register(route)"),"fresh availability before private route registration");
 ok(reserve.indexOf("state.register(route)")<reserve.indexOf("PlayerGuildFunds.spend("),"existing reservation transaction order");
 ok(reserve.indexOf("PlayerGuildFunds.spend(")<reserve.indexOf("state.book("),"existing debit before ticket commit");
 const wait=t.slice(t.indexOf("    private boolean charterOffer("),t.indexOf("    private boolean nativeWait("));
 ok(!wait.includes("offer.message()")&&!wait.includes("nativeWaitEvidence")&&!wait.includes("LOG."),"unavailable original offer result not retained by charter wait");
 const airRecord=at.slice(at.indexOf('for(String key:List.of("vehicle"'),at.indexOf("fleet.add(Map.copyOf(record))"));
 ok(!/riders|passengers|reservation/.test(airRecord),"retained AIR fleet omits offer occupancy/reservation operands");
 eq(B.binding.ready_for_behavior_change,false,"diagnosis hold");
 return{schema:1,kind:"ed600_charter_source_order_static_proof",result:"source-bound ordering clear; runtime cause unresolved",checks:checks.length,sources:B.binding.full_source_hash_verification.map(({key,path,size_bytes,sha256,git_blob})=>({key,path,size_bytes,sha256,git_blob})),selections:B.binding.exact_source_selections.length,check_names:checks,scope:"Pure text/hash/metadata proof only; no source changes, fixture/native execution, future polling, original log/archive request, or reader/decoder factory."};
}
