(function verifyFerryPreparedDoorRetention(base,candidate,derivationRaw,patch,planner,H){
 const checks=[];const need=(v,c)=>{if(!v)throw Error(c);checks.push(c);};const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const d=JSON.parse(derivationRaw);
 need(H.blob(base)==="80ffc0f45a90187ec178e5febd05187f184dc074","BASE_HASH");
 need(H.blob(candidate)==="06401be5cef3dd683d76f5e42554ac73b7f3319e","CANDIDATE_HASH");
 need(H.blob(planner)==="c6efb9b63eae6a4a19d939bb70f09158f75ec603","UNCHANGED_PLANNER_HASH");
 need(same(H.identity(base),d.base)&&same(H.identity(candidate),d.candidate),"INDEXED_IDENTITIES");
 need(d.path==="addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java"&&d.edits.length===5,"FIVE_FIXED_EDITS");
 let forward=base;for(const e of d.edits){need(Number.isSafeInteger(e.index)&&e.index>=0&&forward.slice(e.index,e.index+e.before.length)===e.before,"INDEXED_FORWARD_"+e.label);forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);}
 let reverse=candidate;for(const e of [...d.edits].reverse()){need(reverse.slice(e.index,e.index+e.after.length)===e.after,"INDEXED_REVERSE_"+e.label);reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
 need(forward===candidate&&reverse===base,"FULL_INDEXED_RECONSTRUCTION");
 function applyPatch(raw,reverse){
  const source=raw.split("\n");need(source.pop()==="","PATCH_SOURCE_TRAILING_NEWLINE");
  const lines=patch.split("\n");let i=0,at=0,out=[],hunks=0;
  while(i<lines.length){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);if(!m){i++;continue;}
   const start=+(reverse?m[3]:m[1])-1,oc=+(reverse?m[4]:m[2]),nc=+(reverse?m[2]:m[4]);
   need(start>=at,"PATCH_HUNK_ORDER");out.push(...source.slice(at,start));at=start;i++;let old=0,neo=0;
   while(i<lines.length&&!lines[i].startsWith("@@ ")){const line=lines[i++];if(line===""){need(i===lines.length,"PATCH_FINAL_EMPTY_LINE");break;}
    let tag=line[0],text=line.slice(1);if(![" ","-","+"].includes(tag))throw Error("PATCH_TAG");if(reverse)tag=tag==="+"?"-":tag==="-"?"+":tag;
    if(tag===" "||tag==="-"){if(source[at]!==text)throw Error("PATCH_LITERAL_"+at);at++;old++;}
    if(tag===" "||tag==="+"){out.push(text);neo++;}
   }need(old===oc&&neo===nc,"PATCH_DECLARED_COUNTS");hunks++;
  }out.push(...source.slice(at));return{raw:out.join("\n")+"\n",hunks};
 }
 const pf=applyPatch(base,false),pr=applyPatch(candidate,true);
 need(pf.raw===candidate&&pr.raw===base&&pf.hunks===5&&pr.hunks===5,"FULL_FIVE_HUNK_RECONSTRUCTION");
 function method(raw,name){
  const re=new RegExp("^    (?:public|private|protected) [^\\n(]*\\b"+name+"\\(","gm"),ms=[...raw.matchAll(re)];
  if(ms.length!==1)throw Error("METHOD_DECLARATION_"+name+"_"+ms.length);const start=ms[0].index,open=raw.indexOf("{",start);
  let depth=0,quote=null,line=false,block=false;
  for(let i=open;i<raw.length;i++){const c=raw[i],n=raw[i+1];
   if(line){if(c==="\n")line=false;continue;}
   if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}
   if(quote){if(c==="\\"){i++;continue;}if(c===quote)quote=null;continue;}
   if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}
   if(c==='"'||c==="'"){quote=c;continue;}if(c==="{")depth++;else if(c==="}"&&--depth===0)return raw.slice(start,i+1)+(raw[i+1]==="\n"?"\n":"");
  }throw Error("METHOD_END_"+name);
 }
 const names=["verifyAirPoseMath","appendJourneys","appendFerryJourneys","appendReloadVerification","append","appendLeg","select","exploreFerry","explore","releaseEndpoint","ferryContextMatches","resetFerryPreparation","resetFerryPath","ferrySupportMatches","observePreparedFerryClosure","releaseFerryEntry","guideFerryPreparation","recordFerryPreparation","continueRailRiderInput","railFloorSegment","recordRailRiderInput","guideRailApproach","holdRailPreparedWindow","observePreparedRailClosure","recordRailPreparation","observeRailGuide","railReleaseMatches","sameRailDoor","invalidateRailPath","onRailApproachSegment","railSupports","recordRailApproach","airMode","atAirDoorPad","guideAirApproach","observeRailBoarding","setRailWaitingCrouch","railClientPosture","railServerPosture","charterOffer","nativeWait","boundedNativeWait","stopWalking","nativeScene","observe","observePassenger","nativeAirRiderPose","observeMovement","observeMovementState","nativeFinalPlatformWitness","nativeCarPoseInputs","nativeVehicleObservation","sample","receipt","ready","platform","point","require"];
 const protectedMethods=names.map(name=>{const a=method(base,name),b=method(candidate,name);need(a===b,"METHOD_EXACT_"+name);return{name,...H.identity(a)};});
 const bw=method(base,"walkIntoVehicle"),cw=method(candidate,"walkIntoVehicle");
 let originalWalk=cw;for(const e of [...d.edits.slice(1,4)].reverse()){need(originalWalk.split(e.after).length===2,"WALK_UNIQUE_EDIT_"+e.label);originalWalk=originalWalk.replace(e.after,e.before);}
 need(originalWalk===bw,"WHOLE_WALK_UNWRAP_EXACT");
 const prefixEnd=base.indexOf("    private boolean walkIntoVehicle("),candidatePrefixEnd=candidate.indexOf("    private boolean walkIntoVehicle(");
 need(candidate.slice(0,candidatePrefixEnd).replace(d.edits[0].after,d.edits[0].before)===base.slice(0,prefixEnd),"WHOLE_ORIGINAL_PREFIX_EXCEPT_ONE_BOOLEAN");
 const suffix="    private void observePreparedFerryClosure(";
 need(base.slice(base.indexOf(suffix))===candidate.slice(candidate.indexOf(suffix)),"WHOLE_SUFFIX_FROM_CLOSURE_EXACT");
 const hold=method(candidate,"holdFerryPreparation"),guard=method(candidate,"ferryRecenteringGoalValid");
 const order=(raw,parts,label)=>{let last=-1;for(const p of parts){const at=raw.indexOf(p);need(at>last,label+"_"+p.slice(0,32));last=at;}};
 order(cw,["if(bounded&&!nativeWait(ride,leg))","VehicleRidingMovement.isRiding(leg.vehicle)","if(mc.player==null||mc.level==null||mc.screen!=null)","boolean recenteringFerry=ferry&&holdFerryPreparation(ride,leg);","for(VehicleExtension vehicle:MinecraftClientData.getInstance().vehicles)","Door selected=doors.stream().min","if(ferry){\n            var prepared=leg.ferryPreparation;","if(diagnostic){","if(recenteringFerry)return false;","if(selected==null){"],"ORIGINAL_WAIT_THEN_HOLD_FLEET_DIAGNOSTICS_AND_EARLY_RETURN");
 need(cw.includes("ferryContextMatches(ride,leg,prepared)&&prepared.support!=null&&!prepared.released"),"RETAIN_ONLY_CURRENT_SUPPORTED_UNRELEASED_CONTEXT");
 need(cw.includes("selected=doors.stream().filter(door->sameRailDoor(prepared.door,door))\n                        .min(Comparator.comparingDouble(Door::distance).thenComparingLong(Door::vehicle)).orElse(null);"),"FRESH_ORIGINAL_ELIGIBLE_LIST_EXACT_DOOR_ONLY");
 need(!d.edits.slice(1,4).map(e=>e.after).join("").includes("new Door("),"NO_FABRICATED_DOOR");
 order(hold,["if(!ferryContextMatches(ride,leg,prepared)||!ferrySupportMatches(prepared))","mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);","if(!atAirDoorPad(prepared.door.target))","prepared.held=false;prepared.closed=false;","if(!ferryRecenteringGoalValid(prepared))","if(mc.player.isShiftKeyDown()&&mc.player.isCrouching())","var delta=prepared.goal.subtract(mc.player.position());","mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);","mc.options.keyUp.setDown(true);","return true;","prepared.held=mc.player.isShiftKeyDown()&&mc.player.isCrouching()"],"RECENTER_INPUT_AND_AUTHORIZATION_ORDER");
 const requiredGuard=[
 "mc.level.getBlockState(mc.player.blockPosition().below()).getBlock() instanceof org.mtr.block.PlatformHelper",
 "Math.abs(mc.player.getY()-door.y)<.65",
 "new Vec3(mc.player.getX(),door.y,mc.player.getZ()).distanceToSqr(door)>1.8*1.8",
 "Math.abs(goal.y-door.y)<.65&&Math.abs(goal.y-top.maxY)<.02",
 "new Vec3(goal.x,door.y,goal.z).distanceToSqr(door)<=1.8*1.8",
 "body.minX+delta.x>=top.minX+1e-5&&body.maxX+delta.x<=top.maxX-1e-5",
 "body.minZ+delta.z>=top.minZ+1e-5&&body.maxZ+delta.z<=top.maxZ-1e-5",
 "BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,goal,mc.player.getBbWidth(),mc.player.getBbHeight())",
 "mc.level.getBlockState(BlockPos.containing(goal.add(0,-1e-5,0))).getBlock() instanceof org.mtr.block.PlatformHelper"
 ];order(guard,requiredGuard,"SAME_GOAL_GEOMETRY_AND_LOADED_QUERY_ORDER");
 need(!hold.includes("keyJump.setDown(true)")&&!guard.includes("find("),"NO_NEW_JUMP_OR_PLANNER_CALL");
 const additions=d.edits.map(e=>e.after).join("\n");
 for(const forbidden of [".teleportTo(",".setPos(",".setDeltaMovement(",".setGameTime(",".setDayTime(","setPickupDelay","getChunkSource(","setChunkForced(","addRegionTicket(","startRiding(","sendUpdate(","setDoor","new FerryPreparation("])need(!additions.includes(forbidden),"NO_NEW_MUTATOR_"+forbidden);
 need(method(candidate,"recordFerryPreparation").includes("if(leg.ferryPreparationEvents<=8)")&&method(candidate,"recordFerryPreparation").includes('"history_limit",8'),"EXISTING_EIGHT_TRANSITION_RETENTION");
 need(hold.includes('"same_goal_entry_pad_recentering"')&&hold.includes('"actual_entry_pad_restored"'),"TWO_NEW_EXISTING_BOUNDED_HISTORY_PHASES");
 return{schema:1,kind:"static_ferry_prepared_door_retention_and_actual_pad_readiness_proof",status:"passed",base_commit:"b0c9d0e12c1b2c04067f71e6339641b45fa64a17",path:d.path,baseline:H.identity(base),candidate:H.identity(candidate),planner:H.identity(planner),indexed_spans:5,unified_hunks:5,whole_forward_reverse:true,original_prefix_except_one_boolean_exact:true,whole_walk_after_removing_three_declared_deltas_exact:true,whole_suffix_from_closure_exact:true,protected_methods:protectedMethods,checks_count:checks.length,checks,interpretation:["Observed b0c9 selection churn is separate from the prospective held-position radius risk.","Current fully eligible door membership and exact identity remain required; absence holds without synthesizing a door.","Ordinary input restores actual existing pad readiness only toward the same supported goal; original release radius is unchanged.","No native execution, modelled actor simulation, Java compile, runtime convergence or admission success is claimed."]};
})