"""Independently verify approved, immutable native AIR boarding waits.

Original max-two native pools may be lazily populated by MTR. They are never
represented as one-car sidings and cannot extend the original frozen deadline.
Native finite pools may retire a completed aircraft before the final save; the
boarded body must instead match the original active boarding fleet, route, model
and native alighting record. Final-save fleet equality is checked on reopen.
Synthetic unit fixtures do not accept an actual rendered/paid flight.
"""
import math
from verify_city_smoke import finite_vector, integer, mapping, require, digest
from verify_native_timetable import identity, _long_sum, QUANTUM, STOP_GRACE, STALL_LIMIT, TOTAL_LIMIT, MAX_PROGRESS, LONG_MAX

POLICY="finite_native_air_rotation_v1"
SCHEDULE={"siding","depot","native_transport_mode","manual","max_vehicles","repeat_infinitely","use_real_time","models","circuit_millis","repeat_millis","departures","maximum_gap_millis","serves_itinerary","routes"}
COMPACT={"vehicle","siding","on_route","path_sections","models"}
FULL=COMPACT|{"head","current_platform","next_platform","current_route","next_route","door_multiplier"}

def _models(value):
    require(type(value) is list and 1<=len(value)<=16 and all(type(x) is str and 1<=len(x)<=256 and x.strip()==x and not any(ord(c)<32 for c in x) for x in value),"Invalid original AIR car definitions")
    return tuple(value)

def _schedules(value,active_key,origin,destination,route):
    require(type(value) is list and 1<=len(value)<=64,"Missing or oversized complete AIR component")
    frozen=[];ids=set();previous=None;active=[];rotation=0;slot_count=route_count=platform_count=0;serves_any=False;definitions={}
    for supplied in value:
        row=mapping(supplied,"Native AIR siding")
        require(set(row)==SCHEDULE|{active_key},"AIR siding fields missing or unknown")
        sid=identity(row.get("siding"),"Original AIR siding");depot=identity(row.get("depot"),"Original AIR depot")
        require(previous is None or int(sid)>previous,"AIR component siding order/membership changed");previous=int(sid)
        require(sid not in ids,"Duplicate AIR siding");ids.add(sid)
        require(row.get("native_transport_mode")=="AIRPLANE" and row.get("manual") is False and row.get("repeat_infinitely") is False and row.get("use_real_time") is False,"Not an original finite automatic AIR service")
        integer(row.get("max_vehicles"),2,2,"Original AIR max-two capacity");_models(row.get("models"))
        require(type(row.get(active_key)) is bool and type(row.get("serves_itinerary")) is bool,"Invalid AIR occupancy/itinerary flags")
        circuit=integer(row.get("circuit_millis"),1,LONG_MAX,"Original AIR full circuit")
        repeat=integer(row.get("repeat_millis"),1,LONG_MAX,"Original AIR finite repeat")
        slots=row.get("departures");require(type(slots) is list and 1<=len(slots)<=128,"Missing or oversized AIR departure table")
        slot_count+=len(slots);require(slot_count<=4096,"AIR component departure bound exceeded")
        slots=[integer(x,0,LONG_MAX,"Original AIR departure slot") for x in slots]
        require(all(a<b for a,b in zip(slots,slots[1:])),"AIR departure slots reordered or duplicated")
        wrap=_long_sum(slots[0],repeat,context="AIR timetable wrap")-slots[-1];require(wrap>0,"AIR slots do not fit finite repeat")
        gap=max([wrap,*[b-a for a,b in zip(slots,slots[1:])]])
        require(row.get("maximum_gap_millis")==gap and type(row["maximum_gap_millis"]) is int,"AIR maximum gap omits original departure")
        allowance=_long_sum(circuit,STOP_GRACE,QUANTUM,context="AIR full circuit allowance")
        rotation=_long_sum(rotation,gap,allowance,context="Complete AIR fair rotation")
        if row[active_key]:active.append((sid,allowance))
        routes=row.get("routes");require(type(routes) is list and 1<=len(routes)<=256,"Missing original AIR routes")
        route_count+=len(routes);require(route_count<=256,"AIR route evidence bound exceeded")
        serves=False;seen=set()
        for supplied_route in routes:
            definition=mapping(supplied_route,"Original AIR route");require(set(definition)=={"route","platforms"},"AIR route identity incomplete")
            rid=identity(definition.get("route"),"Original AIR route ID");require(rid not in seen,"Duplicate AIR route");seen.add(rid)
            platforms=definition.get("platforms");require(type(platforms) is list and 2<=len(platforms)<=64,"Missing original AIR platform sequence")
            platform_count+=len(platforms);require(platform_count<=4096,"AIR platform evidence bound exceeded")
            for x in platforms:identity(x,"Original AIR platform")
            if rid in definitions:require(definitions[rid]==platforms,"Native AIR route definitions disagree")
            definitions[rid]=platforms
            if rid==route and any(a==origin and b==destination for a,b in zip(platforms,platforms[1:])):serves=True
        require(row["serves_itinerary"]==serves,"AIR service does not match actual adjacent paid platforms")
        serves_any|=serves;frozen.append({k:v for k,v in row.items() if k!=active_key})
    require(len(active)<=1 and serves_any,"Opposing AIR occupancy or no native route to booked destination")
    return frozen,active,rotation

def _fleet(value,schedules,active_key,known,*,compact):
    require(type(value) is list and 1<=len(value)<=128,"Missing or oversized actual AIR fleet")
    by_side={x["siding"]:x for x in schedules};counts={x:0 for x in by_side};active={x:0 for x in by_side};seen=set();previous=None;rows={}
    for supplied in value:
        body=mapping(supplied,"Actual native AIR body");require(set(body)==(COMPACT if compact else FULL),"AIR body fields missing or unknown")
        vid=identity(body.get("vehicle"),"Actual native AIR vehicle");sid=identity(body.get("siding"),"Actual native AIR siding")
        require(previous is None or int(vid)>previous,"AIR body identity order changed");previous=int(vid)
        require(vid not in seen and sid in by_side,"Duplicated or foreign native AIR vehicle");seen.add(vid);counts[sid]+=1
        require(counts[sid]<=2,"Original AIR pool exceeds max-two capacity")
        require(_models(body.get("models"))==_models(by_side[sid]["models"]),"AIR body replaced original car definitions")
        integer(body.get("path_sections"),2,131072,"Original AIR native path")
        require(type(body.get("on_route")) is bool,"AIR body lacks actual occupancy")
        active[sid]+=int(body["on_route"])
        require(known.setdefault(vid,sid)==sid and len(known)<=4096,"AIR identity rebound to a foreign siding or exceeded bound")
        if not compact:
            finite_vector(body.get("head"),3,"Actual native AIR head")
            for key in ("current_platform","next_platform","current_route","next_route"):identity(body.get(key),"Native AIR "+key,zero=True)
            doors=body.get("door_multiplier");require(type(doors) in (int,float) and math.isfinite(doors) and -1<=doors<=1,"Invalid native AIR door state")
        rows[vid]=body
    require(all(1<=n<=2 for n in counts.values()) and sum(active.values())<=1,"Missing original AIR pool or opposing aircraft")
    if active_key:
        require(all(active[sid]==int(row[active_key]) for sid,row in by_side.items()),"Native AIR schedule and actual occupancy disagree")
    return rows

def validate(value,leg,ticket_start,*,offer_before_purchase=False):
    wait=mapping(value,"Frozen native AIR wait")
    for key,expected in {"schema":1,"quantum_millis":QUANTUM,"stop_grace_millis":STOP_GRACE,"stall_wall_limit_millis":STALL_LIMIT,"fixture_total_limit_millis":TOTAL_LIMIT}.items():
        require(type(wait.get(key)) is int and wait[key]==expected,"AIR wait changed its "+key+" contract")
    require(wait.get("policy")==POLICY and wait.get("native_transport_mode")=="AIRPLANE" and leg.get("mode")=="FLIGHT","Paid AIR leg lacks approved native AIR policy")
    digest(wait.get("plan_fingerprint"),"Frozen original AIR plan")
    for key in ("origin_platform","destination_platform","native_route"):
        require(wait.get(key)==identity(leg.get(key),"Paid AIR "+key),"AIR observation differs from actual paid platforms/route")
    origin,destination,route=(wait[k] for k in ("origin_platform","destination_platform","native_route"));require(origin!=destination,"AIR platforms identical")
    # A finite scheduled or chartered body may finish its circuit before the
    # later world-save snapshot. Bind boarding to its contemporaneous native
    # fleet below; saved-to-reopened fleet equality belongs to the reload gate.
    vehicle=identity(leg.get("native_vehicle"),"Actual boarded aircraft")
    alighting=mapping(leg.get("alighting"),"Actual native AIR alighting")
    require(alighting.get("destination_platform")==destination and alighting.get("native_vehicle")==vehicle,"AIR wait differs from actual destination/vehicle")
    boarding=integer(leg.get("start_tick"),ticket_start,LONG_MAX,"Actual AIR boarding tick")
    # Private charter observes the empty/open offer before the actual purchase.
    # One original entry/deadline/history must span that purchase and boarding.
    # Ordinary public flights still begin their observation after purchase.
    entry_tick=integer(wait.get("entry_server_tick"),0 if offer_before_purchase else ticket_start,
                       ticket_start if offer_before_purchase else boarding,"AIR wait entry tick")
    entry=integer(wait.get("entry_native_millis"),0,LONG_MAX,"AIR entry clock")
    integer(wait.get("component_section_count"),1,131072,"Original complete AIR component")
    frozen,active,rotation=_schedules(wait.get("schedules"),"active_at_entry",origin,destination,route)
    final,final_active,_=_schedules(wait.get("final_schedules"),"active_at_capture",origin,destination,route)
    require(final==frozen,"Frozen original AIR component/schedules/models/capacity changed")
    known={};initial=_fleet(wait.get("entry_fleet"),wait["schedules"],"active_at_entry",known,compact=False)
    residual=active[0][1] if active else 0;total=_long_sum(rotation,residual,context="AIR frozen allowance")
    budget=_long_sum(total,QUANTUM-1,context="AIR quantization")//QUANTUM*QUANTUM
    require(0<budget<=TOTAL_LIMIT,"AIR native budget exceeds approved 45-minute cap")
    deadline=_long_sum(entry,budget,context="Frozen AIR deadline")
    for key,expected in {"rotation_millis":rotation,"residual_millis":residual,"budget_millis":budget,"budget_ticks":budget//QUANTUM,"deadline_native_millis":deadline}.items():
        require(type(wait.get(key)) is int and wait[key]==expected,"AIR "+key+" does not follow its original frozen timetable")
    progress=wait.get("progress");require(type(progress) is list and 1<=len(progress)<=MAX_PROGRESS,"Missing or oversized native AIR observations")
    require(type(wait.get("schedule_revalidations")) is int and wait["schedule_revalidations"]==len(progress),"Each AIR observation must revalidate source schedules")
    previous_tick,previous_native,previous_wall=entry_tick,entry,0;last_advance_wall=0;last_fleet=None
    for index,supplied in enumerate(progress):
        sample=mapping(supplied,"Actual native AIR progress")
        require(set(sample)=={"server_tick","native_millis","wall_elapsed_millis","riding_native_vehicle","native_fleet"},"AIR observation fields missing or unknown")
        tick=integer(sample.get("server_tick"),previous_tick,boarding,"Actual AIR server tick")
        native=integer(sample.get("native_millis"),previous_native,deadline,"Observed native AIR clock")
        wall=integer(sample.get("wall_elapsed_millis"),previous_wall,TOTAL_LIMIT,"AIR wait wall duration")
        require((native-entry)%QUANTUM==0 and abs(native-entry-(tick-entry_tick)*QUANTUM)<=QUANTUM,"AIR clock differs from actual 50ms server ticks")
        if index==0:require((tick,native,wall)==(entry_tick,entry,0),"AIR wait lost original entry")
        require(wall-last_advance_wall<=STALL_LIMIT,"Late AIR observation revived unchanged 240-second clock-stall guard")
        if native>previous_native:last_advance_wall=wall
        current=_fleet(sample.get("native_fleet"),wait["schedules"],None,known,compact=True)
        if index==0:require({v:{k:x[k] for k in COMPACT} for v,x in initial.items()}==current,"AIR first observation differs from frozen entry fleet")
        require(sample.get("riding_native_vehicle")== (vehicle if index==len(progress)-1 else ""),"AIR boarding missing actual native witness or observed earlier")
        previous_tick,previous_native,previous_wall=tick,native,wall;last_fleet=current
    completed=_fleet(wait.get("final_fleet"),wait["final_schedules"],"active_at_capture",known,compact=False)
    require({v:{k:x[k] for k in COMPACT} for v,x in completed.items()}==last_fleet,"AIR final observation differs from actual boarded fleet")
    require(vehicle in completed and completed[vehicle]["on_route"] and any(x["siding"]==completed[vehicle]["siding"] and x["serves_itinerary"] for x in final),"Boarded aircraft not active on original paid itinerary")
    require(leg.get("native_model") in completed[vehicle]["models"],"Boarded AIR model differs from actual native car definitions")
    require(len(final_active)==1 and final_active[0][0]==completed[vehicle]["siding"],"AIR boarded vehicle differs from sole active siding")
    require(completed[vehicle]["next_platform"]==destination and route in (completed[vehicle]["current_route"],completed[vehicle]["next_route"]),"Actual boarded AIR body differs from paid route/destination")
    require(wait.get("boarded_native_vehicle")==vehicle and type(wait.get("boarded_server_tick")) is int and wait["boarded_server_tick"]==previous_tick and type(wait.get("boarded_native_millis")) is int and wait["boarded_native_millis"]==previous_native,"AIR boarding differs from final native observation")
    require(type(wait.get("boarding_wall_limit_millis")) is int and wait["boarding_wall_limit_millis"]==TOTAL_LIMIT,"AIR boarding changed approved 45-minute wall cap")
    delay=integer(wait.get("entry_wall_delay_millis"),0,TOTAL_LIMIT,"AIR initial server-observation delay")
    actual_wall=integer(wait.get("boarding_wall_elapsed_millis"),0,TOTAL_LIMIT,"Actual AIR boarding wall duration")
    require(abs(actual_wall-previous_wall-delay)<=1,"AIR wall duration omits initial native observation delay")
    return {"budget_millis":budget,"progress_samples":len(progress),"sidings":len(frozen),"observed_native_identities":len(known)}
