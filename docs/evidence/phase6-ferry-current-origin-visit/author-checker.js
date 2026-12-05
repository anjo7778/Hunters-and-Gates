(function(){
"use strict";
function applyPatch(input,patch,reverse){
 const lines=input.slice(0,-1).split("\n"),rows=patch.split("\n");if(!input.endsWith("\n"))throw Error("missing LF");
 let output=[],cursor=0,hunks=0;
 for(let i=0;i<rows.length;i++){
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(rows[i]);if(!m)continue;
  hunks++;const start=Number(reverse?m[3]:m[1])-1,expectedOld=Number(reverse?m[4]:m[2]),expectedNew=Number(reverse?m[2]:m[4]);
  if(start<cursor)throw Error("overlapping hunk");output.push(...lines.slice(cursor,start));cursor=start;let oldCount=0,newCount=0;
  for(i++;i<rows.length&&!rows[i].startsWith("@@ ");i++){
   const row=rows[i];if(row===""&&i===rows.length-1)break;let type=row[0],text=row.slice(1);
   if(reverse)type=type==="+"?"-":type==="-"?"+":type;
   if(type===" "||type==="-"){if(lines[cursor++]!==text)throw Error("patch old mismatch");oldCount++;}
   if(type===" "||type==="+"){output.push(text);newCount++;}
   if(![" ","+","-"].includes(type))throw Error("patch marker");
  }
  if(oldCount!==expectedOld||newCount!==expectedNew)throw Error("patch counts");i--;
 }
 output.push(...lines.slice(cursor));return{content:output.join("\n")+"\n",hunks};
}
function definition(source,start){
 let state="code",depth=0,opened=false;
 for(let i=start;i<source.length;i++){
  const c=source[i],n=source[i+1];
  if(state==="line"){if(c==="\n")state="code";continue;}
  if(state==="block"){if(c==="*"&&n==="/"){state="code";i++;}continue;}
  if(state==="string"||state==="char"){if(c==="\\"){i++;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}
  if(c==="/"&&n==="/"){state="line";i++;continue;}if(c==="/"&&n==="*"){state="block";i++;continue;}
  if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}
  if(c==="{"){depth++;opened=true;}else if(c==="}"&&opened&&--depth===0)return source.slice(start,i+1);
 }
 throw Error("unclosed declaration");
}
function verify(base,candidate,derivationText,patch,G){
 const checks=[];const check=(name,ok,detail)=>{if(!ok)throw Error("CHECK_FAILED "+name);checks.push({name,pass:true,...(detail===undefined?{}:{detail})});};
 check("exact base",G.identity(base).git_blob==="06401be5cef3dd683d76f5e42554ac73b7f3319e");
 check("exact candidate",G.identity(candidate).git_blob==="9c03297a85015a7ebb4d254cb79bd24179e1bca1");
 const d=JSON.parse(derivationText);check("exact indexed artifact",G.identity(derivationText).git_blob==="4d50bb280841d2ef5b860d717d68c1e2086485b0");
 check("exact unified artifact",G.identity(patch).git_blob==="e35a16be491d068ca73464567b933669ae4efb81");
 check("fourteen spans",d.spans.length===14);
 let forward=base;for(const [i,e]of d.spans.entries()){check("indexed forward span "+(i+1),forward.slice(e.start,e.start+e.before.length)===e.before);forward=forward.slice(0,e.start)+e.after+forward.slice(e.start+e.before.length);}
 check("indexed full forward exact",forward===candidate);
 let reverse=candidate;for(const [i,e]of d.spans.slice().reverse().entries()){check("indexed reverse span "+(i+1),reverse.slice(e.start,e.start+e.after.length)===e.after);reverse=reverse.slice(0,e.start)+e.before+reverse.slice(e.start+e.after.length);}
 check("indexed full reverse exact",reverse===base);
 const pf=applyPatch(base,patch,false),pr=applyPatch(candidate,patch,true);
 check("twelve strict unified hunks forward",pf.hunks===12&&pf.content===candidate);
 check("twelve strict unified hunks reverse",pr.hunks===12&&pr.content===base);
 const oldLines=base.split("\n"),selector=oldLines.slice(536,584).join("\n")+"\n";
 check("complete original eligible-open fleet loop byte exact",candidate.includes(selector),G.identity(selector));
 check("original eligible list construction appears once",candidate.split("List<Door> doors=new ArrayList<>();").length-1===1);
 check("closed callback does not add to original open list",candidate.split("doors.add(new Door(").length-1===base.split("doors.add(new Door(").length-1);
 const tailStart="    /** Native client entry can precede its ordinary position packet.",tail=base.slice(base.indexOf(tailStart));
 check("whole rail AIR native-wait suffix exact",candidate.endsWith(tail),G.identity(tail));
 const ctorHead="    public RenderedModernTransitJourneys(",ctor=definition(base,base.indexOf(ctorHead));check("constructor exact",candidate.includes(ctor),G.identity(ctor));
 const changed=new Set(["abandonEndpointExploration","walkIntoVehicle","resetFerryPreparation","holdFerryPreparation","observePreparedFerryClosure","guideFerryPreparation","recordFerryPreparation"]);
 const protectedDefinitions=[];
 const re=/^    (?:public|private|protected)\s+(?:static\s+)?(?:final\s+)?[\w<>,?\[\]. ]+\s+([A-Za-z_$][\w$]*)\(/gm;
 for(const m of base.matchAll(re)){
  const name=m[1];if(changed.has(name))continue;
  const block=definition(base,m.index);check("protected complete definition: "+name,candidate.includes(block));
  protectedDefinitions.push({name,...G.identity(block)});
 }
 const release=definition(base,base.indexOf("    private boolean releaseFerryEntry("));
 check("complete standing release and entry predicates exact",candidate.includes(release),G.identity(release));
 const originalGuide=definition(base,base.indexOf("    private boolean guideFerryPreparation("));
 const guideSuffix=originalGuide.slice(originalGuide.indexOf("        var supports=railSupports();var body=mc.player.getBoundingBox();"));
 const newGuide=definition(candidate,candidate.indexOf("    private boolean guideFerryPreparation(Ride ride,Leg leg,Door door,boolean currentEligible,Double closedMultiplier)"));
 check("complete original support recovery planner and path suffix exact",newGuide.endsWith(guideSuffix),G.identity(guideSuffix));
 check("real closure no longer erased by recenter",!candidate.includes("prepared.held=false;prepared.closed=false;")&&!candidate.includes("prepared.closed=false"));
 const ferrySection=candidate.slice(candidate.indexOf("    private boolean ferryContextMatches("),candidate.indexOf("    /** Native client entry can precede its ordinary position packet."));
 check("actual Ferry closure has one assignment site",ferrySection.split("prepared.closed=true;").length-1===1);
 check("actual visit opening has one assignment site",ferrySection.split("prepared.openingObserved=true;").length-1===1);
 check("actual observed multiplier is the only closure input",candidate.includes("if(scan.current!=null&&scan.current.multiplier<=0)")&&candidate.includes("if(closedMultiplier!=null&&closedMultiplier<=0)recordFerryVisitClosure")&&candidate.includes("prepared.released||multiplier>0)return;"));
 check("separate non-open collector binds stopped paid itinerary",candidate.includes("if(extra.getThisPlatformId()!=leg.originPlatform||extra.getNextPlatformId()!=leg.destinationPlatform")&&candidate.includes("||extra.getThisRouteId()!=leg.nativeRoute&&extra.getNextRouteId()!=leg.nativeRoute")&&candidate.includes("||vehicle.isMoving()||ride.charter&&vehicle.getId()!=ride.charterAircraft)return;"));
 check("closed candidate retained only for actual nonpositive multiplier",candidate.includes("if(candidate.multiplier<=0){")&&candidate.includes("nearestClosed=candidate;"));
 check("real cached native model box and transform retained",candidate.includes("var cache=model.getCachedVehicleResource(car,cars.size());if(cache==null)return;")&&candidate.includes("&&RenderVehicleHelper.canOpenDoors(box,pose,ignored->{}))"));
 check("new preparation range and height match original",candidate.includes("if(distance<=64*64&&Math.abs(target.y-mc.player.getY())<=2\n                            &&RenderVehicleHelper.canOpenDoors"));
 check("collector current matching uses exact native door comparator",candidate.includes("if(sameRailDoor(expected,candidate.door))current=candidate;"));
 check("collector admits only synchronous same-thread current callback",candidate.includes("if(!collecting||Thread.currentThread()!=thread)return;")&&candidate.includes("if(!scan.collecting||Thread.currentThread()!=scan.thread||!ferryVisitScanMatches(ride,leg,scan))return;"));
 check("collector closed and detached before reconciliation",candidate.includes("ferryScan.collecting=false;leg.ferryVisitScan=null;\n            reconcileFerryVisit"));
 check("collector cleared by existing failure cleanup",candidate.includes("if(leg.ferryVisitScan!=null)leg.ferryVisitScan.collecting=false;leg.ferryVisitScan=null;"));
 check("paid actor world journey leg collector identity exact",candidate.includes("scan.player==mc.player&&scan.level==mc.level&&scan.ticket!=null&&scan.ticket.equals(ride.ticket)")&&candidate.includes("scan.journey.equals(ride.name)&&scan.leg==ride.legs.indexOf(leg)+1;"));
 check("visit generation and context required before current-list use",candidate.includes("scan.preparation!=prepared.sequence")&&candidate.includes("boolean eligible=doors.stream().anyMatch(door->sameRailDoor(prepared.door,door));"));
 check("no revalidation expires visit instead of reserving rotation",candidate.includes("if(!eligible&&scan.current==null){\n            resetFerryPreparation(ride,leg,\"current_origin_visit_not_revalidated\");return;"));
 check("previous observed window expires on loss of eligibility",candidate.includes("if(prepared.openingObserved&&!eligible){\n            resetFerryPreparation(ride,leg,\"current_eligible_opening_ended\");return;"));
 check("fresh opening requires both real closure and original current eligible list",candidate.includes("if(eligible&&prepared.closed&&!prepared.openingObserved){"));
 const reset=definition(candidate,candidate.indexOf("    private void resetFerryPreparation("));
 check("reset clears stale forward and jump before later callback return",reset.includes("mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);"));
 check("approach-only call returns without final entry input",candidate.includes("guideFerryPreparation(ride,leg,approach.door,false,approach.multiplier<=0?approach.multiplier:null);\n                    return false;"));
 check("only original eligible caller uses true authorization",candidate.split("guideFerryPreparation(ride,leg,door,true,null)").length-1===1&&candidate.includes("if(ferry&&!guideFerryPreparation(ride,leg,selected))return false;"));
 check("approach cannot use already released entry",newGuide.includes("if(prepared.released&&!currentEligible)return false;\n        if(prepared.released)return releaseFerryEntry"));
 check("fresh support release requires current eligibility and observed current opening",newGuide.includes("if(!currentEligible||!prepared.openingObserved)return false;\n            if(!prepared.held||!prepared.closed)return false;"));
 check("release call sites otherwise unchanged",candidate.split("releaseFerryEntry(").length===base.split("releaseFerryEntry(").length);
 check("native floor/packet/teleport direct invocation inventory unchanged",
  ["VehicleRidingMovement.startRiding(","updateRidingEntity(","teleportTo(","sendPositionUpdateTime","nativeWait("].every(s=>candidate.split(s).length===base.split(s).length));
 check("last-eight and first-eight event bounds unchanged",candidate.includes("if(leg.ferryPreparationHistory.size()==8)leg.ferryPreparationHistory.removeFirst();")&&candidate.includes("if(leg.ferryPreparationEvents<=8)LOG.info"));
 check("new fact labels visit evidence without changing existing flags",candidate.includes('facts.put("current_visit_opening_observed",prepared.openingObserved);')&&candidate.includes('facts.put("crouched_hold_observed",prepared.held);facts.put("positive_closure_observed",prepared.closed);'));
 return {schema:1,kind:"ferry_current_origin_visit_full_source_static_proof_v1",base:G.identity(base),candidate:G.identity(candidate),derivation:G.identity(derivationText),patch:G.identity(patch),checks,check_count:checks.length,protected_definitions:protectedDefinitions,protected_definition_count:protectedDefinitions.length,whole_eligible_loop:G.identity(selector),whole_rail_air_native_wait_suffix:G.identity(tail),whole_original_support_path_suffix:G.identity(guideSuffix),runtime_status:"not compiled or executed",scope:"Whole source identity/reversibility and concrete static source relationships only. No JVM, native fixture, behavior-model simulation, synthetic accepted log or original endpoint. Callback data is not a native authority acknowledgement."};
}
return {verify,applyPatch,definition};
})()