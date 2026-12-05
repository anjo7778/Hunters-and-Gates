/* Pure V8 exact-source preservation proof; no fixture, Java, game, clock or native execution. */
(function verifyFerryPreparation(input,H){
"use strict";const need=(x,m)=>{if(!x)throw Error(m);},same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const before=input.before,after=input.after,d=JSON.parse(input.indexed),m=JSON.parse(input.manifest);
need(H.blob(before)==="b8d399dc173ea37414ffce3f4c9c44796b6d6e2a"&&H.blob(after)==="80ffc0f45a90187ec178e5febd05187f184dc074","exact frozen source");
need(same(H.identity(before),d.base)&&same(H.identity(after),d.candidate)&&d.edits.length===10,"indexed identities");
function applyIndex(s,reverse){let at=0,out="";for(const e of d.edits){const n=reverse?e.after_offset_utf16:e.before_offset_utf16,old=reverse?e.new:e.old,value=reverse?e.old:e.new;need(n>=at&&s.slice(n,n+old.length)===old,"indexed exact span");out+=s.slice(at,n)+value;at=n+old.length;}return out+s.slice(at);}
need(applyIndex(before,false)===after&&applyIndex(after,true)===before,"complete indexed reversal");
const lines=input.patch.split("\n"),hunks=[];let current=null;
for(const line of lines){
 const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(line);
 if(h){current={oldStart:+h[1],oldCount:+h[2],newStart:+h[3],newCount:+h[4],lines:[]};hunks.push(current);continue;}
 if(current&&line.length&&[" ","+","-"].includes(line[0]))current.lines.push(line);
}
need(hunks.length===10,"ten unified hunks");
function applyPatch(text,reverse){
 need(text.endsWith("\n"),"source LF");const source=text.slice(0,-1).split("\n"),result=[];let cursor=0;
 for(const h of hunks){
  const at=(reverse?h.newStart:h.oldStart)-1,consume=[],produce=[];
  for(const line of h.lines){if(line[0]===" "||line[0]===(reverse?"+":"-"))consume.push(line.slice(1));if(line[0]===" "||line[0]===(reverse?"-":"+"))produce.push(line.slice(1));}
  need(consume.length===(reverse?h.newCount:h.oldCount)&&produce.length===(reverse?h.oldCount:h.newCount),"hunk counts");
  need(at>=cursor&&same(source.slice(at,at+consume.length),consume),"complete original hunk");
  result.push(...source.slice(cursor,at),...produce);cursor=at+consume.length;
 }
 result.push(...source.slice(cursor));return result.join("\n")+"\n";
}
need(applyPatch(before,false)===after&&applyPatch(after,true)===before,"complete unified patch reversal");
function range(raw,start,end){const a=raw.indexOf(start);need(a>=0,"protected start");const b=end===null?raw.length:raw.indexOf(end,a+start.length);need(b>a,"protected end");return raw.slice(a,b);}
const protectedSpans=[
 ["complete_original_rail_air_native_wait_and_remaining_suffix","    /** Native client entry can precede its ordinary position packet.",null],
 ["all_original_purchase_placement_leg_acceptance_pause_and_endpoint_actions","    private record RailBoardingObservation(","    /** Failure cleanup is queued on the actual server; no shared native future is cancelled. */"],
 ["original_observer_selection","        if(RailPassengerProtocolObservation.enabled()){","        if(rail){observeRailBoarding"],
 ["original_rail_native_rider_ack_branch","            if(rail&&bounded&&","        if(ferry&&leg.ferryPreparation"],
 ["original_rail_null_selection","            if(rail){\n                observeRailGuide","            if(ferry){\n                var prepared=leg.ferryPreparation;"],
 ["original_rail_prepared_selector_and_guide","        if(rail){\n            var prepared=leg.railPreparedWindow;","        leg.vehicle=selected.vehicle;leg.nativeModel=selected.model;\n        leg.door=Map.of"],
 ["original_air_approach_and_final_input","        if(airMode(ride)){\n            if(atAirDoorPad(selected.target)){","    private record RailSupport"]
];
const spans=[];
for(const [label,start,end]of protectedSpans){
 if(label==="original_rail_native_rider_ack_branch"){
  const a=range(before,start,"        if(mc.player==null||mc.level==null||mc.screen!=null)"),b=range(after,start,end);
  need(a===b,label);spans.push({label,...H.identity(a)});continue;
 }
 if(label==="original_rail_null_selection"){
  const a=range(before,start,"            if(!airMode(ride)||!guideAirApproach"),b=range(after,start,end);
  need(a===b,label);spans.push({label,...H.identity(a)});continue;
 }
 const a=range(before,start,end),b=range(after,start,end);need(a===b,label);spans.push({label,...H.identity(a)});
}
const railLine='        boolean rail=ride.filter.equals("RAIL")||ride.filter.equals("METRO");\n';
need(before.includes(railLine)&&after.includes(railLine),"original rail mode boolean");
const select='boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&vehicle.persistentVehicleData.checkCanOpenDoors();';
const admission='if(!origin||!destination||!route||!open||ride.charter&&vehicle.getId()!=ride.charterAircraft)continue;';
for(const statement of [select,admission])need(before.includes(statement)&&after.includes(statement),"unchanged selector");
need(H.blob(input.planner)==="c6efb9b63eae6a4a19d939bb70f09158f75ec603","unchanged actual planner");
const ferry=range(after,"    /** Ferry preparation stays on ordinary loaded support","    /** Native client entry");
need((ferry.match(/prepared\.closed=true;/g)||[]).length===1&&ferry.includes("if(multiplier<=0)")&&ferry.includes("vehicle.getId()!=prepared.door.vehicle"),"positive same-body closure only");
need((ferry.match(/prepared\.released=true;/g)||[]).length===1&&ferry.includes("if(!prepared.held||!prepared.closed)return false;"),"held closed release gate");
need(ferry.includes("prepared.level==mc.level")&&ferry.includes("prepared.ticket.equals(ride.ticket)")&&ferry.includes("prepared.leg==ride.legs.indexOf(leg)+1")&&ferry.includes("!sameRailDoor(prepared.door,door)"),"actor world paid-leg exact-door identity");
need(ferry.includes("prepared.goal.subtract(mc.player.position()).horizontalDistanceSqr()<.01")&&ferry.includes("mc.player.isShiftKeyDown()&&mc.player.isCrouching()")&&ferry.includes("!mc.options.keyUp.isDown()&&!mc.options.keyJump.isDown()"),"actual supported hold");
need(ferry.includes("if(leg.ferryPreparationHistory.size()==8)")&&ferry.includes("if(leg.ferryPreparationEvents<=8)")&&ferry.includes('"events_omitted",Math.max(0,leg.ferryPreparationEvents-8)'),"finite truthful receipts");
for(const phrase of ["client_or_paid_context_invalidated","native_local_attachment_observed","eligible_open_door_lost","selected_door_or_context_changed","held_support_or_context_invalidated","support_lost_before_standing_release","entry_pad_or_posture_invalidated"])need(after.includes('"'+phrase+'"'),"reset "+phrase);
need(after.includes("for(var leg:ride.legs){leg.railPreparedWindow=null;leg.ferryPreparation=null;}"),"existing failure cleanup");
for(const token of [".teleportTo(", ".setPos(", ".setPosRaw(", ".startRiding(", ".stopRiding(", ".sendUpdate(", "huntersgates$requestChunk(", ".addTicket(", ".removeTicket("]){
 const count=s=>s.split(token).length-1;need(count(before)===count(after),"no added forbidden action "+token);
}
need(m.files.length===1&&m.files[0].path===d.path&&same(m.files[0].candidate,H.identity(after)),"one-file manifest");
return{schema:1,kind:"ferry_only_preparation_static_preservation_proof",source:H.identity(after),base:H.identity(before),indexed_derivation:H.identity(input.indexed),patch:H.identity(input.patch),indexed_spans:10,unified_hunks:10,complete_forward_reverse:true,protected_spans:spans,original_rail_mode_and_current_open_selector_exact:true,all_original_rail_air_native_wait_and_pause_bytes_retained:true,unchanged_planner:H.identity(input.planner),positive_closure_only:true,actual_actor_world_paid_context_and_exact_door_bound:true,reset_lifecycle_explicit:true,history_limit:8,maximum_logged_phase_transitions_per_leg:8,all_added_gameplay_guidance_is_ferry_only:true,no_new_position_or_native_authority_or_chunk_ticket_action:true,scope:"Pure V8 source and patch verification only. No compiled Java, Mixin, native execution, synthetic gameplay acceptance or original endpoint."};
})
