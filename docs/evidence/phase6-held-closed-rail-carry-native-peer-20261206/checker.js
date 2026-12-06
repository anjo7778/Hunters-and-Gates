function verifyHeldClosedCarryNativePeer(input,H){
 "use strict";
 const pins={baseline:"09240dc4eed5e9c862ffe8adacd934ecbe4aa81b",candidate:"e0e36c89af8370fc8d3bc1a213bb8d67c241daaf",derivation:"1264772d9fe7dcb22f3dfc1725bf8112383d0615",patch:"5f738c91838c8adddb1a0c54e0d5c101fbad26ec"};
 let checks=0;const names=[];
 const check=(v,n)=>{checks++;names.push(n);if(!v)throw Error(n);};
 const same=(a,b,n)=>check(JSON.stringify(a)===JSON.stringify(b),n);
 const ident=(a,b,n)=>same([a.git_blob,a.size_bytes,a.sha256],[b.git_blob,b.size_bytes,b.sha256],n);
 same(Object.keys(input).sort(),Object.keys(pins).sort(),"exact four complete source inputs");
 for(const [n,p]of Object.entries(pins)){const r=input[n];check(r&&typeof r.raw==="string"&&r.full_readback===true,n+" complete readback");ident(H.identity(r.raw),r.identity,n+" whole identity");check(r.identity.git_blob===p,n+" fixed pin");}
 const old=input.baseline.raw,now=input.candidate.raw,d=JSON.parse(input.derivation.raw);
 ident(d.baseline,input.baseline.identity,"derivation exact baseline");ident(d.candidate,input.candidate.identity,"derivation exact candidate");
 check(d.edits.length===5&&d.sequential_utf16_indices===true,"five sequential UTF16 spans");
 let s=old;
 for(let i=0;i<d.edits.length;i++){const e=d.edits[i];check(Number.isSafeInteger(e.at)&&e.at>=0&&s.slice(e.at,e.at+e.before.length)===e.before,"forward span "+i);s=s.slice(0,e.at)+e.after+s.slice(e.at+e.before.length);}
 check(s===now,"whole source exact forward");
 for(let i=d.edits.length-1;i>=0;i--){const e=d.edits[i];check(s.slice(e.at,e.at+e.after.length)===e.after,"inverse span "+i);s=s.slice(0,e.at)+e.before+s.slice(e.at+e.after.length);}
 check(s===old,"whole source exact inverse; all outside additions unchanged");
 function applyPatch(text,reverse){
  check(text.endsWith("\n"),"patch source final LF");
  const src=text.slice(0,-1).split("\n"),lines=input.patch.raw.split("\n"),out=[];let pos=0,hunks=0;
  for(let i=0;i<lines.length;i++){
   if(!lines[i].startsWith("@@ "))continue;
   const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(lines[i]);check(!!m,"unified hunk header");
   const start=Number(m[reverse?3:1])-1,count=Number(m[reverse?4:2]??1),outCount=Number(m[reverse?2:4]??1);
   check(start>=pos&&start<=src.length,"unified hunk monotonic start");out.push(...src.slice(pos,start));pos=start;
   let consumed=0,produced=0;
   for(i++;i<lines.length&&!lines[i].startsWith("@@ ");i++){
    const line=lines[i];if(line===""&&i===lines.length-1)break;
    const sign=line[0],body=line.slice(1);check([" ","+","-"].includes(sign),"unified line grammar");
    const take=sign===" "||sign===(reverse?"+":"-"),put=sign===" "||sign===(reverse?"-":"+");
    if(take){check(src[pos]===body,"unified complete original line");pos++;consumed++;}
    if(put){out.push(body);produced++;}
   }
   i--;check(consumed===count&&produced===outCount,"unified complete counts");hunks++;
  }
  check(hunks===5,"five unified hunks");out.push(...src.slice(pos));return out.join("\n")+"\n";
 }
 check(applyPatch(old,false)===now,"complete unified forward");check(applyPatch(now,true)===old,"complete unified inverse");
 function block(text,signature){
  const at=text.indexOf(signature);check(at>=0&&text.indexOf(signature,at+1)<0,"unique complete block "+signature);
  let start=text.indexOf("{",at),depth=0,state="code";
  for(let i=start;i<text.length;i++){
   const c=text[i],n=text[i+1];
   if(state==="line"){if(c==="\n")state="code";continue;}
   if(state==="comment"){if(c==="*"&&n==="/"){state="code";i++;}continue;}
   if(state==="string"||state==="char"){if(c==="\\"){i++;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}
   if(c==="/"&&n==="/"){state="line";i++;continue;}if(c==="/"&&n==="*"){state="comment";i++;continue;}
   if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}
   if(c==="{")depth++;else if(c==="}"&&--depth===0)return text.slice(at,i+1);
  }throw Error("unterminated block");
 }
 const protectedSignatures=[
 "    private boolean railClosedContextMatches(Ride ride,Leg leg,RailClosedApproach owner){",
 "    private boolean railClosedScanMatches(Ride ride,Leg leg,RailClosedVisitScan scan){",
 "    private void observeClosedRailVisit(Ride ride,Leg leg,VehicleExtension vehicle,boolean doorPermissionDenied){",
 "    private void resetClosedRailApproach(Leg leg){",
 "    private boolean guideClosedRailApproach(Ride ride,Leg leg,RailClosedVisitScan scan){",
 "    private boolean guideRailApproach(Ride ride,Leg leg,Door door){",
 "    private void holdRailPreparedWindow(Ride ride,Leg leg){",
 "    private void observePreparedRailClosure(Ride ride,Leg leg,VehicleExtension vehicle){",
 "    private boolean railReleaseMatches(Leg leg,Door door){",
 "    private static boolean sameRailDoor(Door a,Door b){",
 "    private static void invalidateRailPath(Leg leg){",
 "    private static boolean onRailApproachSegment(Vec3 actual,Vec3 from,Vec3 to){",
 "    private List<RailSupport> railSupports(){",
 "    private void continueRailRiderInput(Ride ride,Leg leg,RailBoardingControllerObservation.Frame frame){",
 "    private boolean nativeWait(Ride ride,Leg leg){",
 "    private static boolean boundedNativeWait(Ride ride){",
 "    private void setRailWaitingCrouch(boolean down){",
 "    private void stopWalking(){",
 "    void abandonEndpointExploration(){"
 ];
 const protectedBlocks=[];
 for(const sig of protectedSignatures){const a=block(old,sig),b=block(now,sig);check(a===b,"whole protected body exact "+sig);protectedBlocks.push({signature:sig,identity:H.identity(a)});}
 const walkSig="    private boolean walkIntoVehicle(Ride ride,Leg leg){";
 const oldWalk=block(old,walkSig),newWalk=block(now,walkSig),walkEdit=d.edits[1];
 check(newWalk.split(walkEdit.after).length===2,"one walk context addition");check(newWalk.replace(walkEdit.after,walkEdit.before)===oldWalk,"entire original walk restores after only context invalidation addition");
 const guideSig="    private boolean guideRailApproach(Ride ride,Leg leg,Door door,boolean preparationOnly){";
 const oldGuide=block(old,guideSig),newGuide=block(now,guideSig),construction=d.edits[4];
 check(newGuide.split(construction.after).length===2,"one prepared construction");check(newGuide.replace(construction.after,construction.before)===oldGuide,"entire guide restores after context arguments only");
 const reconSig="    private void reconcileClosedRailVisit(Ride ride,Leg leg,List<Door> doors,RailClosedVisitScan scan){";
 const recon=block(now,reconSig);
 check(recon.includes("if(!railClosedContextMatches(ride,leg,owner)||!railClosedScanMatches(ride,leg,scan)||scan.owner!=owner){\n            resetClosedRailApproach(leg);return;\n        }"),"invalid context and scan still reset first");
 check(recon.includes("if(scan.current==null&&doors.stream().noneMatch(door->sameRailDoor(owner.door,door))){"),"same original live-visit-loss lazy predicate");
 check(recon.includes("if(prepared!=null&&prepared==leg.railPreparedWindow&&prepared.held&&prepared.closed\n                    &&railPreparedContextMatches(ride,leg,prepared))owner.prepared=null;\n            resetClosedRailApproach(leg);return;"),"detach only exact current held closed valid preparation then original reset");
 check(!recon.includes("return true")&&!recon.includes("leg.vehicle=")&&!recon.includes("setDown"),"reconcile grants no entry identity or new input");
 const validSig="    private boolean railPreparedContextMatches(Ride ride,Leg leg,RailPreparedWindow prepared){";
 const valid=block(now,validSig);
 check(valid.includes("prepared.player==mc.player&&prepared.level==mc.level")&&valid.includes("prepared.ticket!=null&&prepared.ticket.equals(ride.ticket)")&&valid.includes("prepared.journey.equals(ride.name)&&prepared.leg==ride.legs.indexOf(leg)+1"),"exact paid and client context");
 check(newWalk.indexOf("railPreparedContextMatches")<newWalk.indexOf("holdRailPreparedWindow")&&newWalk.indexOf("holdRailPreparedWindow")<newWalk.indexOf("for(VehicleExtension vehicle:"),"context then existing support validator then unchanged fleet loop");
 check(newWalk.indexOf("holdRailPreparedWindow")<newWalk.indexOf("reconcileClosedRailVisit"),"same callback support validation precedes carry decision");
 check(newWalk.includes("boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&!(doorPermissionDenied=!vehicle.persistentVehicleData.checkCanOpenDoors());"),"original lazy native open permission exact");
 check(newWalk.includes("if(!origin||!destination||!route||!open||ride.charter&&vehicle.getId()!=ride.charterAircraft)continue;"),"original eligible-open filter exact");
 check(newWalk.includes("if(!prepared.held||!prepared.closed||!sameRailDoor(prepared.door,selected))return false;"),"existing same-body fresh-open release mandatory");
 check(newGuide.includes("if(!preparationOnly&&railReleaseMatches(leg,door)&&standing")&&newGuide.includes("if(!preparationOnly&&!leg.railHeightChangingApproach)"),"both preparation-only true-return guards unchanged");
 const additions=d.edits.map(e=>e.after).join("\n");
 check(!/startRiding|stopRiding|setPos\(|teleport|System\.nanoTime|currentTimeMillis|deadline|timeout|\.getGameTime\(|getDoorMultiplier|checkCanOpenDoors|RenderVehicleHelper|VehicleRidingMovement/.test(additions),"five added spans introduce no native query or riding/pose/clock/bound operation");
 check(now.split("new RailPreparedWindow(").length===2,"single prepared-window construction site");
 return {schema:1,status:"CLEAR_CA3_HELD_CLOSED_CARRY_NATIVE_BOUNDARY_SOURCE_ONLY",checks,check_names:names,
  baseline:input.baseline.identity,candidate:input.candidate.identity,derivation:input.derivation.identity,patch:input.patch.identity,
  protected_complete_blocks:protectedBlocks,original_walk_identity:H.identity(oldWalk),original_guide_identity:H.identity(oldGuide),
  scope:"Exact original native/entry/input/clock/bounds preservation. CI separately reviews full context/owner lifecycle. Five indexed and five unified inverses prove all unrelated source unchanged.",
  limits:["Only the exact already-held and positively closed preparation can survive a valid-context live-visit loss; the active owner/path still retires.","The added invalid-context branch may execute the existing reset earlier; this is intentional safety cleanup, not a claim that every dynamic input setter count is unchanged.","New client/paid-context field reads are intentional. No native getter or authority query was added.","No timetable, guaranteed next opening, outcome, new runtime or canonical qualification is inferred."],
  source_execution:false,original_requests:0,branch_or_ref_actions:0};
}
